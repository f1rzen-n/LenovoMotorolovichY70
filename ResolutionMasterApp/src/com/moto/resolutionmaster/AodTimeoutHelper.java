package com.moto.resolutionmaster;

import android.app.KeyguardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Resources;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.os.Build;
import android.provider.Settings;

public class AodTimeoutHelper {

    private static final String PREF_NAME = "aod_timeout_prefs";
    public static final String KEY_ENABLED = "key_aod_timeout_enabled";
    public static final String KEY_TIMEOUT_SEC = "key_aod_timeout_seconds";
    public static final String KEY_KEEP_CHARGING = "key_aod_keep_on_charging";
    private static final String KEY_LAST_ERROR = "key_aod_timeout_last_error";
    private static final String KEY_AWAIT_USER_PRESENT = "key_aod_await_user_present";

    public static final String ERROR_FADE_UNAVAILABLE = "fade_unavailable";
    public static final String ERROR_SERVICE_UNAVAILABLE = "service_unavailable";
    public static final String ERROR_WRITE_FAILED = "write_failed";

    public static final int DEFAULT_TIMEOUT_SEC = 15;

    public static final String SECURE_DOZE_ALWAYS_ON = "doze_always_on";
    public static final String SECURE_DOZE_ENABLED = "doze_enabled";
    public static final String SECURE_INACTIVITY_DETECTION = "doze_always_on_inactivity_detection";
    public static final String SECURE_AOD_WALLPAPER = "doze_always_on_wallpaper_enabled";
    public static final String SECURE_TAP_GESTURE = "doze_tap_gesture";
    public static final String SECURE_DOUBLE_TAP = "doze_pulse_on_double_tap";
    public static final String SECURE_PICK_UP = "doze_pulse_on_pick_up";

    public static boolean isEnabled(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false);
    }

    public static boolean setEnabled(Context context, boolean enabled) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, enabled).apply();

        clearLastError(context);
        if (enabled) {
            restoreAodOn(context);
            return AodTimeoutService.start(context);
        }
        AodTimeoutService.stop(context);
        return true;
    }

    public static String getLastError(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_ERROR, null);
    }

    public static void setLastError(Context context, String error) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_LAST_ERROR, error).apply();
    }

    public static void clearLastError(Context context) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().remove(KEY_LAST_ERROR).apply();
    }

    public static boolean isAwaitingUserPresent(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_AWAIT_USER_PRESENT, false);
    }

    public static void setAwaitingUserPresent(Context context, boolean awaiting) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AWAIT_USER_PRESENT, awaiting).apply();
    }

    public static boolean ensureServiceRunning(final Context context) {
        if (!isEnabled(context)) return true;
        KeyguardManager keyguard = (KeyguardManager) context.getSystemService(Context.KEYGUARD_SERVICE);
        boolean userPresent = keyguard == null || !keyguard.isKeyguardLocked();
        if (userPresent && isAwaitingUserPresent(context)) {
            final Context appContext = context.getApplicationContext();
            Thread thread = new Thread(new Runnable() {
                @Override
                public void run() {
                    restoreAodOn(appContext);
                }
            }, "aod-user-restore");
            thread.start();
        }
        if (AodTimeoutService.isRunning()) return true;
        if (ERROR_SERVICE_UNAVAILABLE.equals(getLastError(context))) {
            clearLastError(context);
        }
        return AodTimeoutService.start(context);
    }

    public static void setAodCompletelyDisabled(Context context) {
        setEnabled(context, false);
        setAodOff(context);
    }

    public static void enableAlwaysOnPermanent(Context context) {
        setEnabled(context, false);
        restoreAodOn(context);
    }

    public static boolean isSystemAodOn(Context context) {
        return getSecureBool(context, SECURE_DOZE_ALWAYS_ON, false);
    }

    public static int getTimeoutSeconds(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_TIMEOUT_SEC, DEFAULT_TIMEOUT_SEC);
    }

    public static void setTimeoutSeconds(Context context, int sec) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putInt(KEY_TIMEOUT_SEC, sec).apply();
    }

    public static boolean isKeepOnCharging(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_KEEP_CHARGING, true);
    }

    public static boolean isKeepOnWhileCharging(Context context) {
        return isKeepOnCharging(context);
    }

    public static void setKeepOnCharging(Context context, boolean keep) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_KEEP_CHARGING, keep).apply();
    }

    public static void setKeepOnWhileCharging(Context context, boolean keep) {
        setKeepOnCharging(context, keep);
    }

    public static void restoreAodOn(Context context) {
        setAwaitingUserPresent(context, false);
        putSecureBool(context, SECURE_DOZE_ALWAYS_ON, true);
    }

    public static void setDozeAlwaysOn(Context context, boolean on) {
        if (on) {
            restoreAodOn(context);
        } else {
            setAodOff(context);
        }
    }

    public static void setAodOff(Context context) {
        setAwaitingUserPresent(context, true);
        putSecureBool(context, SECURE_DOZE_ALWAYS_ON, false);
    }

    private static final String PREF_CACHE_PREFIX = "sec_cache_";

    public static boolean getSecureBoolFast(Context context, String key, boolean defVal) {
        if (context == null || key == null) return defVal;
        Boolean direct = readSecureBoolDirect(context, key);
        if (direct != null) {
            return direct;
        }
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(PREF_CACHE_PREFIX + key, defVal);
    }

    public static boolean getSecureBool(Context context, String key, boolean defVal) {
        if (context == null || key == null) return defVal;
        Boolean direct = readSecureBoolDirect(context, key);
        if (direct != null) {
            cacheSecureBool(context, key, direct);
            return direct;
        }
        // Fallback via Shizuku/Root for non-@Readable Secure keys on Android 12+ (e.g. doze_always_on_wallpaper_enabled)
        String out = ShellHelper.runCommandWithOutput(context, "settings get secure " + key);
        Boolean parsed = parseSecureBoolString(out);
        if (parsed != null) {
            cacheSecureBool(context, key, parsed);
            return parsed;
        }
        if (out != null && "null".equalsIgnoreCase(out.trim())) {
            clearCachedSecureBool(context, key);
            return defVal;
        }
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(PREF_CACHE_PREFIX + key, defVal);
    }

    public static boolean syncSecureBoolsFromSystem(Context context, String... keys) {
        if (context == null || keys == null || keys.length == 0) return false;
        StringBuilder shellCmd = new StringBuilder();
        for (String key : keys) {
            if (key == null || key.isEmpty()) continue;
            Boolean direct = readSecureBoolDirect(context, key);
            if (direct != null) {
                cacheSecureBool(context, key, direct);
            } else {
                shellCmd.append("echo ").append(key).append("=$(settings get secure ").append(key).append("); ");
            }
        }
        if (shellCmd.length() == 0) return false;
        if (!ShellHelper.isRootAvailable() && !ShellHelper.isShizukuPermissionGranted()) {
            return false;
        }
        String out = ShellHelper.runCommandWithOutput(context, shellCmd.toString());
        if (out == null || out.trim().isEmpty()) return false;

        boolean updated = false;
        android.content.SharedPreferences.Editor editor = context
            .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit();
        String[] lines = out.split("\\r?\\n");
        for (String line : lines) {
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            String k = line.substring(0, eq).trim();
            String v = line.substring(eq + 1).trim();
            Boolean parsed = parseSecureBoolString(v);
            if (parsed != null) {
                editor.putBoolean(PREF_CACHE_PREFIX + k, parsed);
                updated = true;
            } else if ("null".equalsIgnoreCase(v)) {
                editor.remove(PREF_CACHE_PREFIX + k);
                updated = true;
            }
        }
        if (updated) {
            editor.apply();
        }
        return updated;
    }

    private static Boolean readSecureBoolDirect(Context context, String key) {
        try {
            String raw = Settings.Secure.getString(context.getContentResolver(), key);
            return parseSecureBoolString(raw);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Boolean parseSecureBoolString(String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        if ("1".equals(s) || "true".equalsIgnoreCase(s)) return Boolean.TRUE;
        if ("0".equals(s) || "false".equalsIgnoreCase(s)) return Boolean.FALSE;
        return null;
    }

    private static void cacheSecureBool(Context context, String key, boolean val) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(PREF_CACHE_PREFIX + key, val).apply();
    }

    private static void clearCachedSecureBool(Context context, String key) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().remove(PREF_CACHE_PREFIX + key).apply();
    }

    public static boolean putSecureBool(Context context, String key, boolean val) {
        if (context == null || key == null) return false;
        int intVal = val ? 1 : 0;
        boolean ok = false;
        if (ShellHelper.hasWriteSecureSettings(context)) {
            try {
                if (Settings.Secure.putInt(context.getContentResolver(), key, intVal)) {
                    ok = true;
                }
            } catch (Throwable ignored) {}
        }
        if (!ok) {
            ok = ShellHelper.runCommand(context, "settings put secure " + key + " " + intVal);
        }
        if (ok) {
            cacheSecureBool(context, key, val);
        }
        return ok;
    }

    public static boolean putSecureBoolVerified(Context context, String key, boolean val) {
        if (!putSecureBool(context, key, val)) return false;
        Boolean actual = readSecureBoolDirect(context, key);
        if (actual == null) {
            actual = parseSecureBoolString(ShellHelper.runCommandWithOutput(context, "settings get secure " + key));
        }
        return actual != null && actual == val;
    }

    public static boolean openMotoAmbientSettings(Context context) {
        try {
            Intent intent = new Intent();
            intent.setComponent(new ComponentName("com.android.settings", "com.android.settings.display.AmbientDisplayAlwaysOnActivity"));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            return true;
        } catch (Throwable ignored) {}
        try {
            Intent fallback = new Intent("android.settings.AMBIENT_DISPLAY_SETTINGS");
            fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(fallback);
            return true;
        } catch (Throwable ignored) {}
        return false;
    }

    public static boolean isAodInactivitySupported() {
        return getSystemBoolConfig("config_dozeSupportsAodInactivityDetection", false);
    }

    public static boolean isAodWallpaperSupported(Context context) {
        if (context != null) {
            try {
                Resources sysUiRes = context.createPackageContext("com.android.systemui", Context.CONTEXT_IGNORE_SECURITY)
                    .getResources();
                int overrideId = sysUiRes.getIdentifier("config_dozeSupportsAodWallpaperOverride", "integer", "com.android.systemui");
                if (overrideId != 0) {
                    int val = sysUiRes.getInteger(overrideId);
                    if (val == 0) return false;
                    if (val == 1) return true;
                }
            } catch (Throwable ignored) {}
        }
        return getSystemBoolConfig("config_dozeSupportsAodWallpaper", false);
    }

    public static boolean isDozeNotifSupported() {
        return getSystemBoolConfig("config_dozeEnabled", true);
    }

    public static boolean isDozeTapSupported() {
        return !getSystemStringConfig("config_dozeTapSensorType").isEmpty();
    }

    public static boolean isDozeDoubleTapSupported() {
        return !getSystemStringConfig("config_dozeDoubleTapSensorType").isEmpty();
    }

    private static final int SENSOR_TYPE_PICK_UP_GESTURE = 25;

    public static boolean isDozePickupSupported(Context context) {
        if (context != null) {
            try {
                SensorManager sm = (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);
                if (sm != null && sm.getDefaultSensor(SENSOR_TYPE_PICK_UP_GESTURE) != null) {
                    return true;
                }
            } catch (Throwable ignored) {}
        }
        return getSystemBoolConfig("config_dozePulsePickup", false);
    }

    private static boolean getSystemBoolConfig(String resName, boolean fallback) {
        try {
            Resources sys = Resources.getSystem();
            int id = sys.getIdentifier(resName, "bool", "android");
            if (id != 0) {
                return sys.getBoolean(id);
            }
        } catch (Throwable ignored) {}
        return fallback;
    }

    private static String getSystemStringConfig(String resName) {
        try {
            Resources sys = Resources.getSystem();
            int id = sys.getIdentifier(resName, "string", "android");
            if (id != 0) {
                String v = sys.getString(id);
                return v != null ? v.trim() : "";
            }
        } catch (Throwable ignored) {}
        return "";
    }

    public static boolean openMotoLockScreenPersonalize(Context context) {
        ComponentName[] targets = new ComponentName[] {
            new ComponentName("com.android.settings", "com.android.settings.Settings$LockScreenSettingsActivity"),
            new ComponentName("com.motorola.personalize", "com.motorola.personalize.app.lockscreen.LockScreenActivity2"),
            new ComponentName("com.android.settings", "com.motorola.settings.MotoSettings$PeekDisplaySettingsActivity")
        };
        for (ComponentName cn : targets) {
            try {
                Intent intent = new Intent();
                intent.setComponent(cn);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(intent);
                return true;
            } catch (Throwable ignored) {}
        }
        return false;
    }
}
