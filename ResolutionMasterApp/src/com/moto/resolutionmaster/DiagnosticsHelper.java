package com.moto.resolutionmaster;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class DiagnosticsHelper {

    private DiagnosticsHelper() {}

    public static final class ReportInfo {
        public File file;
        public String summary;
    }

    public static ReportInfo createReport(Context context) throws Exception {
        File directory = new File(context.getCacheDir(), "diagnostics");
        if (!directory.exists() && !directory.mkdirs()) throw new IllegalStateException("Cannot create diagnostics directory");
        String timestamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
        File report = new File(directory, "LenovoMotorolovichY70-" + timestamp + ".zip");
        String device = buildDeviceInfo(context);
        ShellHelper.CommandResult appLog = ShellHelper.runCommandDetailed(context,
            "logcat -d --pid=" + android.os.Process.myPid() + " -t 2000", 7000L);
        ShellHelper.CommandResult eventLog = ShellHelper.runCommandDetailed(context,
            "logcat -b events -d -t 500", 7000L);
        ShellHelper.CommandResult shellProbe = ShellHelper.runCommandDetailed(context, "id", 5000L);
        ShellHelper.CommandResult timeoutProbe = ShellHelper.runCommandDetailed(context, "sleep 5", 200L);
        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(report))) {
            addEntry(zip, "device.txt", device);
            addEntry(zip, "shell-test.txt", "backend=" + shellProbe.backend + "\nexit=" + shellProbe.exitCode
                + "\ntimeoutTest=" + timeoutProbe.timedOut + "\n" + shellProbe.stdout);
            addEntry(zip, "app.log", sanitize(limit(appLog.stdout + appLog.stderr, 300000)));
            addEntry(zip, "operations.json", sanitize(HistoryHelper.exportJson(context)));
            addEntry(zip, "avc.txt", sanitize(filterAvc(eventLog.stdout)));
        }
        cleanupOldReports(directory, report);
        ReportInfo info = new ReportInfo();
        info.file = report;
        info.summary = "Отчёт создан ✓\n" + report.getName() + "\nРазмер: " + report.length()
            + " байт\nShell: " + shellProbe.backend + " • Тест таймаута: " + timeoutProbe.timedOut
            + "\nЛоги ограничены и очищены от токенов, паролей и длинных номеров.";
        return info;
    }

    public static String buildDeviceInfo(Context context) {
        String version = "unknown";
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            version = info.versionName + " (" + info.versionCode + ")";
        } catch (Throwable ignored) {}
        return "Application: " + version
            + "\nDevice: " + Build.MANUFACTURER + " " + Build.MODEL
            + "\nCodename: " + Build.DEVICE
            + "\nAndroid: " + Build.VERSION.RELEASE + " / API " + Build.VERSION.SDK_INT
            + "\nFirmware: " + Build.DISPLAY
            + "\nKernel: " + TempRootHelper.getKernelRelease()
            + "\nRoot: " + ShellHelper.isRootAvailable()
            + "\nShizuku: " + ShellHelper.isShizukuPermissionGranted()
            + "\nLanguage: " + java.util.Locale.getDefault()
            + "\nCreated: " + new Date();
    }

    public static String sanitize(String text) {
        if (text == null) return "";
        String result = text
            .replaceAll("(?i)(gh[pousr]_[A-Za-z0-9_]{12,})", "[redacted-token]")
            .replaceAll("(?i)(bearer\\s+)[A-Za-z0-9._~+/-]+", "$1[redacted]")
            .replaceAll("(?i)((?:password|passwd|token|secret|authorization)\\s*[=:]\\s*)\\S+", "$1[redacted]")
            .replaceAll("(?<!\\d)(?:\\+?\\d[\\d() .-]{8,}\\d)(?!\\d)", "[redacted-number]");
        return result;
    }

    private static String filterAvc(String text) {
        if (text == null || text.isEmpty()) return "No event log access or no entries.";
        String[] lines = text.split("\n");
        StringBuilder result = new StringBuilder();
        for (String line : lines) {
            if (line.contains("avc") || line.contains("resolutionmaster")) result.append(line).append('\n');
            if (result.length() > 120000) break;
        }
        return result.length() == 0 ? "No related AVC entries in the sampled log." : result.toString();
    }

    private static String limit(String text, int max) {
        if (text == null) return "";
        return text.length() <= max ? text : text.substring(text.length() - max);
    }

    private static void addEntry(ZipOutputStream zip, String name, String text) throws Exception {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private static void cleanupOldReports(File directory, File keep) {
        File[] files = directory.listFiles();
        if (files == null) return;
        java.util.Arrays.sort(files, new java.util.Comparator<File>() {
            @Override
            public int compare(File left, File right) {
                return Long.compare(right.lastModified(), left.lastModified());
            }
        });
        for (int i = 0; i < files.length; i++) {
            if (i >= 5 && !files[i].equals(keep)) files[i].delete();
        }
    }
}
