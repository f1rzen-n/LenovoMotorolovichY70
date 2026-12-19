package com.moto.resolutionmaster;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserFactory;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.TimeZone;

public final class BackupHelper {

    private static final int MAX_BACKUP_BYTES = 4 * 1024 * 1024;

    private BackupHelper() {}

    public static final class BackupInfo {
        public JSONObject data;
        public int fileCount;
        public int keyCount;
    }

    public static BackupInfo createBackup(Context context) throws Exception {
        JSONObject root = new JSONObject();
        root.put("format", "LenovoMotorolovichY70");
        root.put("schema", 1);
        root.put("application", context.getPackageName());
        root.put("appVersion", getVersionName(context));
        root.put("createdUtc", timestamp());
        root.put("device", Build.DEVICE);
        JSONObject preferences = new JSONObject();
        File directory = new File(context.getApplicationInfo().dataDir, "shared_prefs");
        File[] files = directory.listFiles();
        int keyCount = 0;
        if (files != null) {
            java.util.Arrays.sort(files, new java.util.Comparator<File>() {
                @Override
                public int compare(File left, File right) {
                    return left.getName().compareTo(right.getName());
                }
            });
            for (File file : files) {
                if (!file.isFile() || !file.getName().endsWith(".xml")) continue;
                String name = file.getName().substring(0, file.getName().length() - 4);
                if ("temp_root_provider".equals(name)) continue;
                JSONObject values = readPreferences(file);
                keyCount += values.length();
                preferences.put(name, values);
            }
        }
        root.put("preferences", preferences);
        BackupInfo info = new BackupInfo();
        info.data = root;
        info.fileCount = preferences.length();
        info.keyCount = keyCount;
        return info;
    }

    public static void writeBackup(Context context, OutputStream stream) throws Exception {
        BackupInfo info = createBackup(context);
        stream.write(info.data.toString(2).getBytes(StandardCharsets.UTF_8));
        stream.flush();
    }

    public static BackupInfo readBackup(InputStream stream) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int count;
        int total = 0;
        while ((count = stream.read(buffer)) != -1) {
            total += count;
            if (total > MAX_BACKUP_BYTES) throw new IllegalArgumentException("Backup is too large");
            output.write(buffer, 0, count);
        }
        JSONObject root = new JSONObject(output.toString(StandardCharsets.UTF_8.name()));
        if (!"LenovoMotorolovichY70".equals(root.optString("format"))
            || root.optInt("schema", -1) != 1
            || !root.has("preferences")) {
            throw new IllegalArgumentException("Unsupported backup format");
        }
        JSONObject preferences = root.getJSONObject("preferences");
        BackupInfo info = new BackupInfo();
        info.data = root;
        info.fileCount = preferences.length();
        Iterator<String> files = preferences.keys();
        while (files.hasNext()) {
            String file = files.next();
            if (!isValidPrefsFile(file)) throw new IllegalArgumentException("Invalid preferences file name");
            info.keyCount += preferences.getJSONObject(file).length();
        }
        return info;
    }

    public static int restoreBackup(Context context, BackupInfo info) throws Exception {
        JSONObject preferences = info.data.getJSONObject("preferences");
        Iterator<String> files = preferences.keys();
        int restored = 0;
        while (files.hasNext()) {
            String file = files.next();
            if (!isValidPrefsFile(file)) throw new IllegalArgumentException("Invalid preferences file name");
            JSONObject values = preferences.getJSONObject(file);
            SharedPreferences.Editor editor = context.getSharedPreferences(file, Context.MODE_PRIVATE).edit();
            Iterator<String> keys = values.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                JSONObject entry = values.getJSONObject(key);
                String type = entry.getString("type");
                Object value = entry.get("value");
                if (shouldSkip(key)) continue;
                if ("string".equals(type)) editor.putString(key, value == JSONObject.NULL ? null : value.toString());
                else if ("boolean".equals(type)) editor.putBoolean(key, entry.getBoolean("value"));
                else if ("int".equals(type)) editor.putInt(key, entry.getInt("value"));
                else if ("long".equals(type)) editor.putLong(key, entry.getLong("value"));
                else if ("float".equals(type)) editor.putFloat(key, (float) entry.getDouble("value"));
                else if ("set".equals(type)) {
                    JSONArray array = entry.getJSONArray("value");
                    HashSet<String> set = new HashSet<>();
                    for (int i = 0; i < array.length(); i++) set.add(array.getString(i));
                    editor.putStringSet(key, set);
                }
                restored++;
            }
            if (!editor.commit()) throw new IllegalStateException("Cannot restore " + file);
        }
        return restored;
    }

    private static JSONObject readPreferences(File file) throws Exception {
        JSONObject values = new JSONObject();
        XmlPullParser parser = XmlPullParserFactory.newInstance().newPullParser();
        try (InputStreamReader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            parser.setInput(reader);
            int event = parser.getEventType();
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    String tag = parser.getName();
                    String name = parser.getAttributeValue(null, "name");
                    if (name != null && !shouldSkip(name)) {
                        if ("string".equals(tag)) values.put(name, entry("string", parser.nextText()));
                        else if ("boolean".equals(tag)) values.put(name, entry("boolean",
                            Boolean.parseBoolean(parser.getAttributeValue(null, "value"))));
                        else if ("int".equals(tag)) values.put(name, entry("int",
                            Integer.parseInt(parser.getAttributeValue(null, "value"))));
                        else if ("long".equals(tag)) values.put(name, entry("long",
                            Long.parseLong(parser.getAttributeValue(null, "value"))));
                        else if ("float".equals(tag)) values.put(name, entry("float",
                            Float.parseFloat(parser.getAttributeValue(null, "value"))));
                        else if ("set".equals(tag)) values.put(name, entry("set", readSet(parser)));
                    }
                }
                event = parser.next();
            }
        }
        return values;
    }

    private static JSONArray readSet(XmlPullParser parser) throws Exception {
        JSONArray values = new JSONArray();
        int event = parser.next();
        while (!(event == XmlPullParser.END_TAG && "set".equals(parser.getName()))) {
            if (event == XmlPullParser.START_TAG && "string".equals(parser.getName())) {
                values.put(parser.nextText());
            }
            event = parser.next();
        }
        return values;
    }

    private static JSONObject entry(String type, Object value) throws Exception {
        JSONObject entry = new JSONObject();
        entry.put("type", type);
        entry.put("value", value);
        return entry;
    }

    private static boolean isValidPrefsFile(String value) {
        return value != null && value.length() <= 128 && !value.contains("..")
            && value.matches("[A-Za-z0-9_.-]+");
    }

    private static boolean shouldSkip(String key) {
        String value = key.toLowerCase(Locale.US);
        return value.contains("password") || value.contains("token")
            || value.contains("secret") || value.contains("credential") || value.contains("authorization");
    }

    private static String getVersionName(Context context) {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return info.versionName;
        } catch (Throwable ignored) {
            return "unknown";
        }
    }

    private static String timestamp() {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return format.format(new Date());
    }
}
