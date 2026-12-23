package com.moto.resolutionmaster;

import android.content.Context;
import android.os.SystemClock;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Locale;

public final class RootRefreshHelper {
    private static final String PREFS = "root_refresh_patch";
    private static final String KEY_ACTIVE = "active";
    private static final String KEY_RATE = "rate";
    private static final String DEX_TARGET = "/data/local/tmp/refresh-root.dex";
    private static final String CONTROL_DIR = "/data/local/tmp/lenovo_refresh_root";
    private static final String PID_FILE = CONTROL_DIR + "/pid";
    private static final String HELPER_CLASS = "com.moto.resolutionmaster.rootrefresh.RefreshRoot";

    private RootRefreshHelper() {}

    public static final class Result {
        public final boolean success;
        public final String message;

        Result(boolean success, String message) {
            this.success = success;
            this.message = message;
        }
    }

    public static boolean isMarkedActive(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ACTIVE, false);
    }

    public static float getMarkedRate(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getFloat(KEY_RATE, 0.0f);
    }

    public static boolean isActuallyRunning(Context context) {
        if (!ShellHelper.isRootAvailable()) return false;
        return processState(context).contains("running");
    }

    public static Result start(Context context, float rate) {
        if (!supportedRate(rate)) return new Result(false, "Сначала выберите фиксированные 60, 90, 120 или 144 Гц");
        if (!ShellHelper.isRootAvailable()) return new Result(false, "Для Root-удержания требуется подтверждённый su");
        Result previous = stop(context);
        if (!previous.success && isActuallyRunning(context)) {
            return new Result(false, "Прежний Root daemon не остановлен; повторный запуск отменён");
        }
        if (!extractHelper(context)) return new Result(false, "Не удалось установить refresh-root.dex");
        String init = "rm -rf " + CONTROL_DIR + "; mkdir -p " + CONTROL_DIR
            + "; printf '%.1f' > " + CONTROL_DIR + "/rate";
        if (!ShellHelper.runCommand(context, String.format(Locale.US, init, rate))) {
            return new Result(false, "Не удалось подготовить Root control directory");
        }
        String launch = "nohup env CLASSPATH=" + DEX_TARGET + " app_process /system/bin "
            + HELPER_CLASS + " daemon " + CONTROL_DIR + " > " + CONTROL_DIR + "/log 2>&1 & echo $! > " + PID_FILE;
        if (!ShellHelper.runCommand(context, launch)) return new Result(false, "Root daemon не запустился");
        SystemClock.sleep(1400L);
        if (!processState(context).contains("running")) {
            return new Result(false, "Root daemon завершился: " + readLog(context));
        }
        Result readback = readback(context, rate);
        if (!readback.success) {
            stop(context);
            return readback;
        }
        saveState(context, true, rate);
        return new Result(true, "Root-удержание активно: " + Math.round(rate) + " Гц");
    }

    public static Result onRateChanged(Context context, float rate) {
        if (!isMarkedActive(context)) return new Result(true, "");
        if (rate <= 0.0f) return stop(context);
        return update(context, rate);
    }

    public static Result update(Context context, float rate) {
        if (!supportedRate(rate)) return new Result(false, "Неподдерживаемая частота Root-удержания");
        if (!ShellHelper.isRootAvailable()) return new Result(false, "Root недоступен; daemon остановится после перезагрузки");
        if (!processState(context).contains("running")) {
            saveState(context, false, rate);
            return new Result(false, "Root daemon не запущен");
        }
        String command = String.format(Locale.US, "printf '%.1f' > %s/rate", rate, CONTROL_DIR);
        if (!ShellHelper.runCommand(context, command)) return new Result(false, "Не удалось обновить целевую частоту");
        SystemClock.sleep(1000L);
        Result readback = readback(context, rate);
        if (readback.success) saveState(context, true, rate);
        return readback;
    }

    public static Result stop(Context context) {
        float previousRate = getMarkedRate(context);
        if (!ShellHelper.isRootAvailable()) {
            return new Result(false, "Root недоступен; остановка и restore не подтверждены");
        }
        boolean wasRunning = processState(context).contains("running");
        ShellHelper.runCommand(context, "touch " + CONTROL_DIR + "/stop");
        SystemClock.sleep(wasRunning ? 1700L : 100L);
        boolean stopped = !processState(context).contains("running");
        String log = readLog(context);
        if (!stopped) {
            ShellHelper.runCommand(context, "kill $(cat " + PID_FILE + ") 2>/dev/null");
            SystemClock.sleep(600L);
            stopped = !processState(context).contains("running");
        }
        ShellHelper.runCommand(context, "rm -f " + CONTROL_DIR + "/stop " + PID_FILE);
        if (stopped) saveState(context, false, previousRate);
        boolean restored = log.contains("event=restored") || log.contains("event=restored_after_error");
        if (!stopped) return new Result(false, "Root daemon не остановился; восстановите specs перезагрузкой");
        if (wasRunning && !restored) return new Result(false, "Daemon остановлен, но восстановление specs не подтверждено");
        return new Result(true, "Root-удержание остановлено, исходные specs восстановлены");
    }

    private static Result readback(Context context, float rate) {
        String output = runHelper(context, "status");
        if (output == null || !output.contains("result=ok")) {
            return new Result(false, "SurfaceFlinger specs недоступны: " + String.valueOf(output));
        }
        String expected = String.format(Locale.US, "%.1f,%.1f", rate, rate);
        String[] fields = {"primaryPhysical=", "primaryRender=", "appPhysical=", "appRender="};
        for (String field : fields) {
            if (!output.contains(field + expected)) {
                return new Result(false, "Readback не подтвердил " + Math.round(rate) + " Гц: " + output);
            }
        }
        return new Result(true, "SurfaceFlinger подтвердил " + Math.round(rate) + " Гц");
    }

    private static String processState(Context context) {
        String command = "if [ -f " + PID_FILE + " ] && kill -0 $(cat " + PID_FILE
            + ") 2>/dev/null; then echo running; else echo stopped; fi";
        return ShellHelper.runCommandWithOutput(context, command);
    }

    private static String readLog(Context context) {
        String output = ShellHelper.runCommandWithOutput(context,
            "tail -n 30 " + CONTROL_DIR + "/log 2>/dev/null");
        return output == null || output.trim().isEmpty() ? "журнал пуст" : output.trim();
    }

    private static String runHelper(Context context, String arguments) {
        return ShellHelper.runCommandWithOutput(context,
            "CLASSPATH=" + DEX_TARGET + " app_process /system/bin " + HELPER_CLASS + " " + arguments);
    }

    private static boolean extractHelper(Context context) {
        try {
            ShellHelper.runCommand(context, "rm -f " + DEX_TARGET);
            InputStream input = context.getAssets().open("refresh-root.dex");
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            try (InputStream stream = input) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = stream.read(buffer)) != -1) output.write(buffer, 0, count);
            }
            return ShellHelper.writeShellFile(context, output.toByteArray(), DEX_TARGET);
        } catch (Throwable error) {
            return false;
        }
    }

    private static boolean supportedRate(float rate) {
        return rate == 60.0f || rate == 90.0f || rate == 120.0f || rate == 144.0f;
    }

    private static void saveState(Context context, boolean active, float rate) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ACTIVE, active).putFloat(KEY_RATE, rate).apply();
    }
}
