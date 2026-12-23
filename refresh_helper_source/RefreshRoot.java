package com.moto.resolutionmaster.rootrefresh;

import android.os.IBinder;
import android.os.Parcel;
import android.view.SurfaceControl;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Locale;

public final class RefreshRoot {
    private static final String DESCRIPTOR = "android.gui.ISurfaceComposer";
    private static final int TX_GET_PHYSICAL_DISPLAY_IDS = 6;
    private static final int TX_GET_PHYSICAL_DISPLAY_TOKEN = 7;

    private RefreshRoot() {}

    public static void main(String[] args) {
        try {
            if (args.length == 0) throw new IllegalArgumentException("Command required");
            IBinder token = displayToken(service());
            if ("status".equals(args[0])) {
                printSpecs(getSpecs(token));
                return;
            }
            if ("apply".equals(args[0]) && args.length == 2) {
                float rate = checkedRate(args[1]);
                Object current = getSpecs(token);
                apply(token, current, rate);
                Object updated = getSpecs(token);
                if (!matches(updated, rate)) throw new IllegalStateException("Range readback mismatch");
                printSpecs(updated);
                return;
            }
            if ("daemon".equals(args[0]) && args.length == 2) {
                daemon(token, new File(args[1]));
                return;
            }
            throw new IllegalArgumentException("Unknown command");
        } catch (Throwable error) {
            System.out.println("result=error");
            System.out.println("message=" + String.valueOf(error.getMessage()).replace('\n', ' '));
            System.exit(2);
        }
    }

    private static void daemon(IBinder token, File control) throws Exception {
        File rateFile = new File(control, "rate");
        File stopFile = new File(control, "stop");
        Object backup = copySpecs(getSpecs(token));
        int errors = 0;
        float lastRate = -1.0f;
        System.out.println("event=started");
        try {
            while (!stopFile.isFile()) {
                try {
                    float rate = checkedRate(readRate(rateFile));
                    Object current = getSpecs(token);
                    if (!matches(current, rate)) {
                        apply(token, current, rate);
                        if (!matches(getSpecs(token), rate)) {
                            throw new IllegalStateException("Daemon readback mismatch");
                        }
                        System.out.println("event=applied rate=" + rate);
                    }
                    if (lastRate != rate) {
                        System.out.println("event=target rate=" + rate);
                        lastRate = rate;
                    }
                    errors = 0;
                } catch (Throwable error) {
                    errors++;
                    System.out.println("event=retry errors=" + errors + " message="
                        + String.valueOf(error.getMessage()).replace('\n', ' '));
                    if (errors >= 5) throw error;
                }
                Thread.sleep(750L);
            }
            setSpecs(token, backup);
            System.out.println("result=ok");
            System.out.println("event=restored");
            printSpecs(getSpecs(token));
        } catch (Throwable error) {
            try {
                setSpecs(token, backup);
                System.out.println("event=restored_after_error");
            } catch (Throwable restoreError) {
                System.out.println("event=restore_failed message="
                    + String.valueOf(restoreError.getMessage()).replace('\n', ' '));
            }
            throw error;
        }
    }

    private static String readRate(File file) throws Exception {
        StringBuilder value = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) value.append(line);
        }
        return value.toString().trim();
    }

    private static float checkedRate(String raw) {
        float rate = Float.parseFloat(raw);
        if (rate < 24.0f || rate > 240.0f) throw new IllegalArgumentException("Unsupported rate " + raw);
        return rate;
    }

    private static boolean matches(Object specs, float rate) throws Exception {
        for (String rangesName : new String[]{"primaryRanges", "appRequestRanges"}) {
            Object ranges = specs.getClass().getField(rangesName).get(specs);
            for (String rangeName : new String[]{"physical", "render"}) {
                Object range = ranges.getClass().getField(rangeName).get(ranges);
                float min = range.getClass().getField("min").getFloat(range);
                float max = range.getClass().getField("max").getFloat(range);
                if (Math.abs(min - rate) > 0.6f || Math.abs(max - rate) > 0.6f) return false;
            }
        }
        return true;
    }

    private static void apply(IBinder token, Object specs, float rate) throws Exception {
        for (String rangesName : new String[]{"primaryRanges", "appRequestRanges"}) {
            Object ranges = specs.getClass().getField(rangesName).get(specs);
            for (String rangeName : new String[]{"physical", "render"}) {
                Object range = ranges.getClass().getField(rangeName).get(ranges);
                range.getClass().getField("min").setFloat(range, rate);
                range.getClass().getField("max").setFloat(range, rate);
            }
        }
        setSpecs(token, specs);
    }

    private static Object copySpecs(Object specs) throws Exception {
        Constructor<?> copy = specs.getClass().getDeclaredConstructor(specs.getClass());
        copy.setAccessible(true);
        return copy.newInstance(specs);
    }

    private static Object getSpecs(IBinder token) throws Exception {
        Method get = SurfaceControl.class.getMethod("getDesiredDisplayModeSpecs", IBinder.class);
        get.setAccessible(true);
        Object specs = get.invoke(null, token);
        if (specs == null) throw new IllegalStateException("Display specs unavailable");
        return specs;
    }

    private static void setSpecs(IBinder token, Object specs) throws Exception {
        Object array = Array.newInstance(specs.getClass(), 1);
        Array.set(array, 0, specs);
        Method set = SurfaceControl.class.getMethod("setDesiredDisplayModeSpecs", IBinder.class, array.getClass());
        set.setAccessible(true);
        Object result = set.invoke(null, token, array);
        if (!Boolean.TRUE.equals(result)) throw new IllegalStateException("setDesiredDisplayModeSpecs rejected");
    }

    private static IBinder service() throws Exception {
        Method getService = Class.forName("android.os.ServiceManager")
            .getDeclaredMethod("getService", String.class);
        getService.setAccessible(true);
        IBinder service = (IBinder) getService.invoke(null, "SurfaceFlingerAIDL");
        if (service == null) throw new IllegalStateException("SurfaceFlingerAIDL unavailable");
        return service;
    }

    private static IBinder displayToken(IBinder service) throws Exception {
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        long[] ids;
        try {
            data.writeInterfaceToken(DESCRIPTOR);
            if (!service.transact(TX_GET_PHYSICAL_DISPLAY_IDS, data, reply, 0)) {
                throw new IllegalStateException("Display IDs transaction failed");
            }
            reply.readException();
            ids = reply.createLongArray();
        } finally {
            data.recycle();
            reply.recycle();
        }
        if (ids == null || ids.length == 0) throw new IllegalStateException("No physical displays");
        System.out.println("displayId=" + ids[0] + " available=" + Arrays.toString(ids));
        data = Parcel.obtain();
        reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(DESCRIPTOR);
            data.writeLong(ids[0]);
            if (!service.transact(TX_GET_PHYSICAL_DISPLAY_TOKEN, data, reply, 0)) {
                throw new IllegalStateException("Display token transaction failed");
            }
            reply.readException();
            IBinder token = reply.readStrongBinder();
            if (token == null) throw new IllegalStateException("Display token is null");
            return token;
        } finally {
            data.recycle();
            reply.recycle();
        }
    }

    private static void printSpecs(Object specs) throws Exception {
        System.out.println("result=ok");
        System.out.println("defaultMode=" + specs.getClass().getField("defaultMode").getInt(specs));
        System.out.println("allowGroupSwitching=" + specs.getClass().getField("allowGroupSwitching").getBoolean(specs));
        printRanges(specs, "primaryRanges", "primary");
        printRanges(specs, "appRequestRanges", "app");
        System.out.println(String.format(Locale.US, "specs=%s", specs));
    }

    private static void printRanges(Object specs, String field, String prefix) throws Exception {
        Object ranges = specs.getClass().getField(field).get(specs);
        Object physical = ranges.getClass().getField("physical").get(ranges);
        Object render = ranges.getClass().getField("render").get(ranges);
        System.out.println(prefix + "Physical=" + rangeText(physical));
        System.out.println(prefix + "Render=" + rangeText(render));
    }

    private static String rangeText(Object range) throws Exception {
        return range.getClass().getField("min").getFloat(range) + ","
            + range.getClass().getField("max").getFloat(range);
    }
}
