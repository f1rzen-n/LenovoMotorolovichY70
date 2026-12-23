package com.moto.resolutionmaster;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.os.Build;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public final class TempRootHelper {

    public static final String PROVIDER_PACKAGE = "com.shark.kty";
    public static final String PROVIDER_URL = "https://github.com/CYB3R0ID694/Shark-Moto";
    public static final long MIN_PROVIDER_VERSION_CODE = 90L;
    private static final String PROVIDER_PREFS = "temp_root_provider";
    private static final String KEY_PROVIDER_CERTIFICATE = "certificate_sha256";

    private static final String KERNEL_MOTOROLA_R26 =
        "6.12.58-android16-6-gb0a9599c6c01-ab14987696-4k";
    private static final String KERNEL_MOTOROLA_R59 =
        "6.12.58-android16-6-g09eda8c8505a-ab15950084-4k";

    private static final Set<String> SUPPORTED_KERNELS = new HashSet<>(Arrays.asList(
        KERNEL_MOTOROLA_R26,
        KERNEL_MOTOROLA_R59
    ));

    private TempRootHelper() {}

    public static final class ProviderInfo {
        public boolean installed;
        public boolean versionSupported;
        public boolean launchable;
        public boolean signaturePinned;
        public boolean signatureTrusted;
        public String certificateSha256 = "";
        public long versionCode;
        public String versionName = "—";

        public boolean isReady() {
            return installed && versionSupported && launchable && signatureTrusted;
        }
    }

    public static final class State {
        public String firmware;
        public String kernel;
        public boolean kernelSupported;
        public String profileLabel;
        public ProviderInfo provider;
        public boolean root;
        public String rootIdentity = "";
    }

    public static String getKernelRelease() {
        String release = "";
        try (BufferedReader reader = new BufferedReader(new FileReader("/proc/version"))) {
            String line = reader.readLine();
            if (line != null && line.startsWith("Linux version ")) {
                String[] parts = line.split(" ");
                if (parts.length >= 3) release = parts[2].trim();
            }
        } catch (Throwable ignored) {}
        if (release.isEmpty()) {
            try {
                String value = System.getProperty("os.version", "");
                if (value != null) release = value.trim();
            } catch (Throwable ignored) {}
        }
        return release.isEmpty() ? "unknown" : release;
    }

    public static String getFirmware() {
        String display = Build.DISPLAY == null ? "" : Build.DISPLAY.trim();
        return display.isEmpty() ? Build.FINGERPRINT : display;
    }

    public static boolean isKernelSupported(String kernel) {
        return kernel != null && SUPPORTED_KERNELS.contains(kernel.trim());
    }

    public static String getProfileLabel(String kernel) {
        if (KERNEL_MOTOROLA_R59.equals(kernel)) {
            return "Motorola GKI r59 • A171WWH.15-43";
        }
        if (KERNEL_MOTOROLA_R26.equals(kernel)) {
            return "Motorola GKI r26 • initial shipping";
        }
        return "Профиль отсутствует";
    }

    public static String getCompatibilityNotice(State state) {
        String firmware = state.firmware == null ? "" : state.firmware;
        if (firmware.contains("A171WWH.15-55")) {
            return "A171WWH.15-55: профиль Temp Root отсутствует, запуск Shark заблокирован. Не используйте образы или профили от 15-43.";
        }
        if (state.kernelSupported) {
            return "Совместимость подтверждена только для " + state.profileLabel
                + ". OTA может закрыть CVE и изменить kernel: после обновления требуется новая проверка перед запуском Shark.";
        }
        return "Совместимость определяется по точному kernel, а не по названию устройства. Новые профили добавляются только после отдельной проверки источника и probe.";
    }

    public static ProviderInfo getProviderInfo(Context context) {
        ProviderInfo info = new ProviderInfo();
        try {
            PackageManager pm = context.getPackageManager();
            int flags = Build.VERSION.SDK_INT >= 28
                ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
            PackageInfo pkg = pm.getPackageInfo(PROVIDER_PACKAGE, flags);
            info.installed = true;
            info.versionCode = Build.VERSION.SDK_INT >= 28
                ? pkg.getLongVersionCode() : pkg.versionCode;
            if (pkg.versionName != null && !pkg.versionName.trim().isEmpty()) {
                info.versionName = pkg.versionName.trim();
            }
            info.versionSupported = info.versionCode >= MIN_PROVIDER_VERSION_CODE;
            info.launchable = pkg.applicationInfo != null && pkg.applicationInfo.enabled
                && pm.getLaunchIntentForPackage(PROVIDER_PACKAGE) != null;
            info.certificateSha256 = getSigningCertificateSha256(pkg);
            String pinned = context.getSharedPreferences(PROVIDER_PREFS, Context.MODE_PRIVATE)
                .getString(KEY_PROVIDER_CERTIFICATE, "");
            info.signaturePinned = pinned != null && !pinned.isEmpty();
            info.signatureTrusted = !info.certificateSha256.isEmpty()
                && info.certificateSha256.equals(pinned);
        } catch (PackageManager.NameNotFoundException ignored) {
        } catch (Throwable ignored) {}
        return info;
    }

    public static boolean trustProviderCertificate(Context context) {
        ProviderInfo info = getProviderInfo(context);
        if (!info.installed || info.certificateSha256.isEmpty()) return false;
        return context.getSharedPreferences(PROVIDER_PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_PROVIDER_CERTIFICATE, info.certificateSha256).commit();
    }

    private static String getSigningCertificateSha256(PackageInfo pkg) {
        try {
            Signature[] signatures;
            if (Build.VERSION.SDK_INT >= 28) {
                SigningInfo signingInfo = pkg.signingInfo;
                if (signingInfo == null) return "";
                signatures = signingInfo.hasMultipleSigners()
                    ? signingInfo.getApkContentsSigners() : signingInfo.getSigningCertificateHistory();
            } else {
                signatures = pkg.signatures;
            }
            if (signatures == null || signatures.length == 0) return "";
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                .digest(signatures[0].toByteArray());
            StringBuilder value = new StringBuilder(digest.length * 2);
            for (byte item : digest) value.append(String.format(java.util.Locale.US, "%02X", item & 0xFF));
            return value.toString();
        } catch (Throwable ignored) {
            return "";
        }
    }

    public static State readState(Context context, boolean checkRoot) {
        State state = new State();
        state.firmware = getFirmware();
        state.kernel = getKernelRelease();
        state.kernelSupported = isKernelSupported(state.kernel);
        state.profileLabel = getProfileLabel(state.kernel);
        state.provider = getProviderInfo(context);
        if (checkRoot) {
            state.rootIdentity = readRootIdentity(context);
            state.root = !state.rootIdentity.isEmpty();
        }
        return state;
    }

    public static String readRootIdentity(Context context) {
        if (!ShellHelper.isRootAvailable()) return "";
        String output = ShellHelper.runCommandWithOutput(context, "id");
        if (output == null) return "";
        String identity = output.trim();
        return identity.contains("uid=0(") ? identity : "";
    }

    public static boolean launchProvider(Context context) {
        if (!isKernelSupported(getKernelRelease())) return false;
        ProviderInfo info = getProviderInfo(context);
        if (!info.isReady()) return false;
        try {
            Intent intent = context.getPackageManager().getLaunchIntentForPackage(PROVIDER_PACKAGE);
            if (intent == null) return false;
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
