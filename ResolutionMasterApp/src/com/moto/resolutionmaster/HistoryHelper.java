package com.moto.resolutionmaster;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class HistoryHelper {

    private static final String PREFS = "operation_history";
    private static final String KEY_ENTRIES = "entries";
    private static final int MAX_ENTRIES = 50;
    private static final ThreadLocal<Boolean> UNDOING = new ThreadLocal<>();

    private HistoryHelper() {}

    public static final class Entry {
        public String id;
        public long timestamp;
        public String module;
        public String details;
        public String undoType;
        public String undoData;
        public boolean undone;
    }

    public static final class UndoResult {
        public final boolean success;
        public final String message;
        UndoResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }
    }

    public static synchronized void record(Context context, String module, String details, String undoType, String undoData) {
        if (Boolean.TRUE.equals(UNDOING.get())) return;
        try {
            JSONArray array = readArray(context);
            JSONArray updated = new JSONArray();
            JSONObject entry = new JSONObject();
            entry.put("id", System.nanoTime() + "-" + System.currentTimeMillis());
            entry.put("timestamp", System.currentTimeMillis());
            entry.put("module", module);
            entry.put("details", details);
            entry.put("undoType", undoType);
            entry.put("undoData", undoData);
            updated.put(entry);
            for (int i = 0; i < array.length() && i < MAX_ENTRIES - 1; i++) updated.put(array.getJSONObject(i));
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_ENTRIES, updated.toString()).apply();
        } catch (Throwable ignored) {}
    }

    public static void recordDisplay(Context context, int width, int height, int density, float refresh, float fontScale) {
        try {
            JSONObject data = new JSONObject();
            data.put("width", width);
            data.put("height", height);
            data.put("density", density);
            data.put("refresh", refresh);
            data.put("fontScale", fontScale);
            record(context, "Дисплей", width + "×" + height + " • " + density + " DPI • " + refresh + " Гц",
                "display", data.toString());
        } catch (Throwable ignored) {}
    }

    public static void recordTouch(Context context, int previousMode) {
        record(context, "Тач", "Предыдущий профиль: " + TouchRateHelper.getModeLabel(previousMode),
            "touch", String.valueOf(previousMode));
    }

    public static void recordPower(Context context, boolean previousState) {
        record(context, "Питание", "Bypass до операции: " + (previousState ? "Вкл" : "Выкл"),
            "power", String.valueOf(previousState));
    }

    public static void recordNfc(Context context) {
        record(context, "NFC", "Возврат маршрутов к стоковой конфигурации", "nfc", "");
    }

    public static void recordGameScale(Context context, String packageName, float previousRatio) {
        try {
            JSONObject data = new JSONObject();
            data.put("package", packageName);
            data.put("ratio", previousRatio);
            record(context, "Game Downscale", packageName + " • предыдущий масштаб " + previousRatio,
                "game_scale", data.toString());
        } catch (Throwable ignored) {}
    }

    public static List<Entry> getEntries(Context context) {
        List<Entry> entries = new ArrayList<>();
        try {
            JSONArray array = readArray(context);
            for (int i = 0; i < array.length(); i++) {
                JSONObject object = array.getJSONObject(i);
                Entry entry = new Entry();
                entry.id = object.optString("id");
                entry.timestamp = object.optLong("timestamp");
                entry.module = object.optString("module");
                entry.details = object.optString("details");
                entry.undoType = object.optString("undoType");
                entry.undoData = object.optString("undoData");
                entry.undone = object.optBoolean("undone", false);
                entries.add(entry);
            }
        } catch (Throwable ignored) {}
        return entries;
    }

    public static UndoResult undo(Context context, String id) {
        Entry target = null;
        for (Entry entry : getEntries(context)) {
            if (entry.id.equals(id)) {
                target = entry;
                break;
            }
        }
        if (target == null) return new UndoResult(false, "Запись не найдена");
        if (target.undone) return new UndoResult(false, "Откат уже выполнен");
        UNDOING.set(true);
        try {
            boolean success;
            String message;
            if ("display".equals(target.undoType)) {
                JSONObject data = new JSONObject(target.undoData);
                boolean resolution = DisplayManagerHelper.setResolution(context,
                    data.getInt("width"), data.getInt("height"), data.getInt("density"));
                boolean refresh = DisplayManagerHelper.setRefreshRate(context, (float) data.getDouble("refresh"));
                boolean font = DisplayManagerHelper.setFontScale(context, (float) data.optDouble("fontScale", 1.0));
                success = resolution && refresh && font;
                message = success ? "Параметры дисплея восстановлены" : "Часть параметров дисплея не восстановлена";
            } else if ("touch".equals(target.undoType)) {
                TouchRateHelper.ApplyResult result = TouchRateHelper.applyMode(context,
                    Integer.parseInt(target.undoData), true);
                success = result.success;
                message = result.message;
            } else if ("nfc".equals(target.undoType)) {
                success = NfcFixHelper.revertToStock(context);
                message = success ? "NFC восстановлен" : "Не удалось восстановить NFC";
            } else if ("power".equals(target.undoType)) {
                boolean state = Boolean.parseBoolean(target.undoData);
                success = PowerHelper.setBypassCharging(context, state);
                message = success ? "Состояние Bypass восстановлено" : "Не удалось восстановить Bypass";
            } else if ("game_scale".equals(target.undoType)) {
                JSONObject data = new JSONObject(target.undoData);
                String packageName = data.getString("package");
                if (!GameProfileHelper.isValidPackage(packageName)) {
                    return new UndoResult(false, "Некорректное имя пакета");
                }
                GameDownscaleHelper.ApplyResult result = GameDownscaleHelper.setAppDownscale(context,
                    packageName, (float) data.getDouble("ratio"), false);
                success = result.success;
                message = result.message;
            } else {
                return new UndoResult(false, "Этот тип операции не поддерживает откат");
            }
            if (success) markUndone(context, id);
            return new UndoResult(success, message);
        } catch (Throwable error) {
            return new UndoResult(false, error.getMessage() == null ? error.toString() : error.getMessage());
        } finally {
            UNDOING.remove();
        }
    }

    public static String exportJson(Context context) {
        return readArray(context).toString();
    }

    public static String formatTime(long timestamp) {
        return new SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.US).format(new Date(timestamp));
    }

    public static void clear(Context context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_ENTRIES).apply();
    }

    private static void markUndone(Context context, String id) {
        try {
            JSONArray array = readArray(context);
            for (int i = 0; i < array.length(); i++) {
                JSONObject object = array.getJSONObject(i);
                if (id.equals(object.optString("id"))) object.put("undone", true);
            }
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_ENTRIES, array.toString()).apply();
        } catch (Throwable ignored) {}
    }

    private static JSONArray readArray(Context context) {
        try {
            String value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_ENTRIES, "[]");
            return new JSONArray(value);
        } catch (Throwable ignored) {
            return new JSONArray();
        }
    }
}
