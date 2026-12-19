package com.moto.resolutionmaster;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public final class GameProfileHelper {

    private static final String PREFS = "game_profiles";
    private static final String KEY_PROFILES = "profiles";

    private GameProfileHelper() {}

    public static final class Profile {
        public String packageName = "";
        public String label = "";
        public float ratio = 1.0f;
        public float refreshRate = -1.0f;
        public int touchMode = -1;
        public int bypassMode = -1;
    }

    public static final class ProfileResult {
        public final boolean success;
        public final String message;
        ProfileResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }
    }

    public static ProfileResult applyProfile(Context context, Profile profile) {
        boolean success = true;
        StringBuilder message = new StringBuilder();
        GameDownscaleHelper.ApplyResult scale = GameDownscaleHelper.setAppDownscale(
            context, profile.packageName, profile.ratio, false);
        success &= scale.success;
        message.append(scale.message);
        if (profile.refreshRate >= 0) {
            boolean result = DisplayManagerHelper.setRefreshRate(context, profile.refreshRate);
            success &= result;
            message.append("\nГерцовка: ").append(result ? "применена" : "ошибка применения");
        }
        if (profile.touchMode >= 0) {
            TouchRateHelper.ApplyResult result = TouchRateHelper.applyMode(context, profile.touchMode, true);
            success &= result.success;
            message.append("\nТач: ").append(result.message);
        }
        if (profile.bypassMode >= 0) {
            boolean result = PowerHelper.setBypassCharging(context, profile.bypassMode == 1);
            success &= result;
            message.append("\nBypass: ").append(result ? "применён" : "требуется Root или ошибка HAL");
        }
        return new ProfileResult(success, message.toString());
    }

    public static synchronized void saveProfile(Context context, Profile profile) {
        if (profile == null || !isValidPackage(profile.packageName)) return;
        profile.ratio = GameDownscaleHelper.normalizeRatio(profile.ratio);
        try {
            JSONArray array = readArray(context);
            JSONArray updated = new JSONArray();
            boolean replaced = false;
            for (int i = 0; i < array.length(); i++) {
                JSONObject current = array.getJSONObject(i);
                if (profile.packageName.equals(current.optString("package"))) {
                    updated.put(toJson(profile));
                    replaced = true;
                } else {
                    updated.put(current);
                }
            }
            if (!replaced) updated.put(toJson(profile));
            writeArray(context, updated);
        } catch (Throwable ignored) {}
    }

    public static List<Profile> getProfiles(Context context) {
        List<Profile> profiles = new ArrayList<>();
        try {
            JSONArray array = readArray(context);
            for (int i = 0; i < array.length(); i++) {
                JSONObject object = array.getJSONObject(i);
                Profile profile = new Profile();
                profile.packageName = object.optString("package");
                profile.label = object.optString("label", profile.packageName);
                profile.ratio = (float) object.optDouble("ratio", 1.0);
                profile.refreshRate = (float) object.optDouble("refresh", -1.0);
                profile.touchMode = object.optInt("touch", -1);
                profile.bypassMode = object.optInt("bypass", -1);
                if (isValidPackage(profile.packageName)) profiles.add(profile);
            }
        } catch (Throwable ignored) {}
        return profiles;
    }

    public static Profile getProfile(Context context, String packageName) {
        for (Profile profile : getProfiles(context)) {
            if (profile.packageName.equals(packageName)) return profile;
        }
        return null;
    }

    public static void deleteProfile(Context context, String packageName) {
        try {
            JSONArray array = readArray(context);
            JSONArray updated = new JSONArray();
            for (int i = 0; i < array.length(); i++) {
                JSONObject object = array.getJSONObject(i);
                if (!packageName.equals(object.optString("package"))) updated.put(object);
            }
            writeArray(context, updated);
        } catch (Throwable ignored) {}
    }

    public static boolean isValidPackage(String value) {
        return value != null && value.matches("[A-Za-z0-9_]+(?:\\.[A-Za-z0-9_]+)+");
    }

    private static JSONObject toJson(Profile profile) throws Exception {
        JSONObject object = new JSONObject();
        object.put("package", profile.packageName);
        object.put("label", profile.label);
        object.put("ratio", profile.ratio);
        object.put("refresh", profile.refreshRate);
        object.put("touch", profile.touchMode);
        object.put("bypass", profile.bypassMode);
        return object;
    }

    private static JSONArray readArray(Context context) {
        try {
            return new JSONArray(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_PROFILES, "[]"));
        } catch (Throwable ignored) {
            return new JSONArray();
        }
    }

    private static void writeArray(Context context, JSONArray array) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_PROFILES, array.toString()).apply();
    }
}
