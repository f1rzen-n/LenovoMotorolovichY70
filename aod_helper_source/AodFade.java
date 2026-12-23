package com.moto.resolutionmaster.aod;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.IBinder;
import android.os.SystemClock;
import android.view.Surface;
import android.view.SurfaceControl;

import java.io.File;

public final class AodFade {
    private static final int LAYER = 500000;
    private static Object sPowerManager;
    private static java.lang.reflect.Method sInteractiveMethod;
    private static boolean sScreenStateErrorLogged;

    private AodFade() {}

    public static void main(String[] args) {
        SurfaceControl control = null;
        Surface surface = null;
        File controlDir = null;
        try {
            if (args.length != 4) throw new IllegalArgumentException("controlDir width height durationMs required");
            controlDir = new File(args[0]);
            int width = Integer.parseInt(args[1]);
            int height = Integer.parseInt(args[2]);
            long durationMs = Long.parseLong(args[3]);
            if (width <= 0 || height <= 0 || width > 10000 || height > 10000) {
                throw new IllegalArgumentException("Invalid display size");
            }
            if (durationMs < 200L || durationMs > 5000L) {
                throw new IllegalArgumentException("Invalid fade duration");
            }

            control = new SurfaceControl.Builder()
                .setName("LenovoMotorolovichAodFade")
                .setBufferSize(width, height)
                .setFormat(PixelFormat.RGBA_8888)
                .setOpaque(false)
                .build();
            surface = new Surface(control);
            Canvas canvas = surface.lockCanvas(null);
            canvas.drawColor(Color.BLACK);
            surface.unlockCanvasAndPost(canvas);

            SurfaceControl.Transaction transaction = new SurfaceControl.Transaction();
            transaction.setLayer(control, LAYER)
                .setAlpha(control, 0f)
                .setVisibility(control, true)
                .apply();
            System.out.println("event=started");
            System.out.flush();

            long start = SystemClock.elapsedRealtime();
            long deadline = start + durationMs;
            while (true) {
                if (shouldStop(controlDir)) {
                    System.out.println("result=cancelled");
                    return;
                }
                long now = SystemClock.elapsedRealtime();
                float alpha = Math.min(1f, (now - start) / (float) durationMs);
                transaction.setAlpha(control, alpha).apply();
                if (now >= deadline) break;
                Thread.sleep(16L);
            }
            transaction.close();
            System.out.println("result=faded");
            System.out.flush();

            while (!shouldStop(controlDir)) {
                if (isScreenOn()) {
                    System.out.println("result=screen_on");
                    return;
                }
                Thread.sleep(50L);
            }
            System.out.println("result=stopped");
        } catch (Throwable error) {
            System.out.println("result=error message=" + String.valueOf(error.getMessage()).replace('\n', ' '));
            error.printStackTrace(System.out);
            System.out.flush();
            System.exit(2);
        } finally {
            if (surface != null) surface.release();
            if (control != null) {
                new SurfaceControl.Transaction().setVisibility(control, false).apply();
                control.release();
            }
            if (controlDir != null) {
                new File(controlDir, "stop").delete();
                new File(controlDir, "cancel").delete();
                controlDir.delete();
            }
            System.out.flush();
        }
    }

    private static boolean isScreenOn() {
        try {
            if (sPowerManager == null) {
                java.lang.reflect.Method getService = Class.forName("android.os.ServiceManager")
                    .getDeclaredMethod("getService", String.class);
                getService.setAccessible(true);
                IBinder service = (IBinder) getService.invoke(null, "power");
                Class<?> stubClass = Class.forName("android.os.IPowerManager$Stub");
                java.lang.reflect.Method asInterface = stubClass.getDeclaredMethod("asInterface", IBinder.class);
                asInterface.setAccessible(true);
                sPowerManager = asInterface.invoke(null, service);
                sInteractiveMethod = Class.forName("android.os.IPowerManager")
                    .getDeclaredMethod("isInteractive");
                sInteractiveMethod.setAccessible(true);
            }
            return sPowerManager != null
                && Boolean.TRUE.equals(sInteractiveMethod.invoke(sPowerManager));
        } catch (Throwable error) {
            if (!sScreenStateErrorLogged) {
                sScreenStateErrorLogged = true;
                System.out.println("event=screen_state_unavailable message="
                    + String.valueOf(error.getMessage()).replace('\n', ' '));
                System.out.flush();
            }
            return false;
        }
    }

    private static boolean shouldStop(File controlDir) {
        return new File(controlDir, "stop").isFile() || new File(controlDir, "cancel").isFile();
    }
}
