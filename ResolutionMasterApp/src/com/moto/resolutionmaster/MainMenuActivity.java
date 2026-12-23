package com.moto.resolutionmaster;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.database.ContentObserver;
import android.graphics.Point;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import rikka.shizuku.Shizuku;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class MainMenuActivity extends BaseActivity {

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService mStatusExecutor = Executors.newSingleThreadExecutor();
    private final AtomicInteger mStatusGeneration = new AtomicInteger();
    private final Runnable mStatusRefresh = new Runnable() {
        @Override
        public void run() {
            updateStatus();
        }
    };

    // Top Header & Privilege Button
    private Button btnHeaderPrivilege;
    private Button btnLanguage;

    // HUD Views
    private TextView tvMenuRes;
    private TextView tvMenuDpi;
    private TextView tvMenuFps;
    private TextView tvMenuShizuku;
    private TextView tvMenuSecure;

    // HUD Row 2 & Row 3
    private TextView tvHudOled;
    private TextView tvHudAod;
    private TextView tvHudPower;
    private TextView tvHudNfc;
    private TextView tvHudAudio;
    private TextView tvHudNet;
    private TextView tvHudTouch;
    private TextView tvHudGames;
    private TextView tvHudIms;
    private TextView tvHudTweaks;

    // Category Cards
    private LinearLayout cardMenuDisplay;
    private LinearLayout cardMenuEyecare;
    private LinearLayout cardMenuAod;
    private LinearLayout cardMenuPower;
    private LinearLayout cardMenuNet;
    private LinearLayout cardMenuAudio;
    private LinearLayout cardMenuDebloat;
    private LinearLayout cardMenuNfc;
    private LinearLayout cardMenuTweaks;
    private LinearLayout cardMenuGameDownscale;
    private LinearLayout cardMenuTouch;
    private LinearLayout cardMenuTempRoot;
    private LinearLayout cardMenuTools;
    private LinearLayout cardMenuIms;

    // Subtitle Status TextViews
    private TextView tvSubDisplay;
    private TextView tvSubEyecare;
    private TextView tvSubAod;
    private TextView tvSubPower;
    private TextView tvSubNet;
    private TextView tvSubAudio;
    private TextView tvSubDebloat;
    private TextView tvSubNfc;
    private TextView tvSubTweaks;
    private TextView tvSubGameDownscale;
    private TextView tvSubTouch;
    private TextView tvSubTempRoot;
    private TextView tvSubIms;

    private final ContentObserver mSettingsObserver =
        new ContentObserver(new Handler(Looper.getMainLooper())) {
            @Override
            public void onChange(boolean selfChange, Uri uri) {
                scheduleStatusUpdate();
            }
        };

    private final Shizuku.OnBinderReceivedListener mBinderReceivedListener =
        new Shizuku.OnBinderReceivedListener() {
            @Override
            public void onBinderReceived() {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        scheduleStatusUpdate();
                    }
                });
            }
        };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main_menu);

        initViews();
        setupClickListeners();

        try {
            Shizuku.addBinderReceivedListenerSticky(mBinderReceivedListener);
        } catch (Throwable ignored) {}

        try {
            getContentResolver().registerContentObserver(
                Settings.System.getUriFor("peak_refresh_rate"), false, mSettingsObserver);
            getContentResolver().registerContentObserver(
                Settings.System.getUriFor("min_refresh_rate"), false, mSettingsObserver);
            getContentResolver().registerContentObserver(
                Settings.Global.getUriFor("display_size_forced"), false, mSettingsObserver);
            getContentResolver().registerContentObserver(
                Settings.Secure.getUriFor("display_density_forced"), false, mSettingsObserver);
            getContentResolver().registerContentObserver(
                Settings.Secure.getUriFor("doze_always_on"), false, mSettingsObserver);
            getContentResolver().registerContentObserver(
                Settings.System.getUriFor(Settings.System.FONT_SCALE), false, mSettingsObserver);
            getContentResolver().registerContentObserver(
                Settings.Secure.getUriFor("night_display_activated"), false, mSettingsObserver);
            getContentResolver().registerContentObserver(
                Settings.Secure.getUriFor("reduce_bright_colors_activated"), false, mSettingsObserver);
            getContentResolver().registerContentObserver(
                Settings.Secure.getUriFor("clock_seconds"), false, mSettingsObserver);
        } catch (Throwable ignored) {}
    }

    @Override
    protected void onResume() {
        super.onResume();
        AodTimeoutHelper.ensureServiceRunning(this);
        updateStatus();
    }

    @Override
    protected void onDestroy() {
        try {
            getContentResolver().unregisterContentObserver(mSettingsObserver);
        } catch (Throwable ignored) {}
        try {
            Shizuku.removeBinderReceivedListener(mBinderReceivedListener);
        } catch (Throwable ignored) {}
        mHandler.removeCallbacks(mStatusRefresh);
        mStatusGeneration.incrementAndGet();
        mStatusExecutor.shutdownNow();
        super.onDestroy();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        updateStatus();
    }

    private void initViews() {
        btnHeaderPrivilege = findViewById(R.id.btn_header_privilege);
        btnLanguage = findViewById(R.id.btn_language);

        // HUD
        tvMenuRes = findViewById(R.id.tv_menu_res);
        tvMenuDpi = findViewById(R.id.tv_menu_dpi);
        tvMenuFps = findViewById(R.id.tv_menu_fps);
        tvMenuShizuku = findViewById(R.id.tv_menu_shizuku);
        tvMenuSecure = findViewById(R.id.tv_menu_secure);

        tvHudOled = findViewById(R.id.tv_hud_oled);
        tvHudAod = findViewById(R.id.tv_hud_aod);
        tvHudPower = findViewById(R.id.tv_hud_power);
        tvHudNfc = findViewById(R.id.tv_hud_nfc);
        tvHudAudio = findViewById(R.id.tv_hud_audio);
        tvHudNet = findViewById(R.id.tv_hud_net);
        tvHudTouch = findViewById(R.id.tv_hud_touch);
        tvHudGames = findViewById(R.id.tv_hud_games);
        tvHudIms = findViewById(R.id.tv_hud_ims);
        tvHudTweaks = findViewById(R.id.tv_hud_tweaks);

        // Category Cards
        cardMenuDisplay = findViewById(R.id.card_menu_display);
        cardMenuEyecare = findViewById(R.id.card_menu_eyecare);
        cardMenuAod = findViewById(R.id.card_menu_aod);
        cardMenuPower = findViewById(R.id.card_menu_power);
        cardMenuNet = findViewById(R.id.card_menu_net);
        cardMenuAudio = findViewById(R.id.card_menu_audio);
        cardMenuDebloat = findViewById(R.id.card_menu_debloat);
        cardMenuNfc = findViewById(R.id.card_menu_nfc);
        cardMenuTweaks = findViewById(R.id.card_menu_tweaks);
        cardMenuGameDownscale = findViewById(R.id.card_menu_gamedownscale);
        cardMenuTouch = findViewById(R.id.card_menu_touch);
        cardMenuTempRoot = findViewById(R.id.card_menu_temproot);
        cardMenuTools = findViewById(R.id.card_menu_tools);
        cardMenuIms = findViewById(R.id.card_menu_ims);

        // Subtitles
        tvSubDisplay = findViewById(R.id.tv_sub_display);
        tvSubEyecare = findViewById(R.id.tv_sub_eyecare);
        tvSubAod = findViewById(R.id.tv_sub_aod);
        tvSubPower = findViewById(R.id.tv_sub_power);
        tvSubNet = findViewById(R.id.tv_sub_net);
        tvSubAudio = findViewById(R.id.tv_sub_audio);
        tvSubDebloat = findViewById(R.id.tv_sub_debloat);
        tvSubNfc = findViewById(R.id.tv_sub_nfc);
        tvSubTweaks = findViewById(R.id.tv_sub_tweaks);
        tvSubGameDownscale = findViewById(R.id.tv_sub_gamedownscale);
        tvSubTouch = findViewById(R.id.tv_sub_touch);
        tvSubTempRoot = findViewById(R.id.tv_sub_temproot);
        tvSubIms = findViewById(R.id.tv_sub_ims);
    }

    private void setupClickListeners() {
        // 1. Display
        if (cardMenuDisplay != null) {
            cardMenuDisplay.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(MainMenuActivity.this, MainActivity.class));
                }
            });
        }

        // 2. Eye Care
        if (cardMenuEyecare != null) {
            cardMenuEyecare.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(MainMenuActivity.this, EyeCareActivity.class));
                }
            });
        }

        // 3. AOD
        if (cardMenuAod != null) {
            cardMenuAod.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(MainMenuActivity.this, AodActivity.class));
                }
            });
        }

        // 4. Power
        if (cardMenuPower != null) {
            cardMenuPower.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(MainMenuActivity.this, PowerActivity.class));
                }
            });
        }

        // 6. Network Speed
        if (cardMenuNet != null) {
            cardMenuNet.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(MainMenuActivity.this, NetworkSpeedActivity.class));
                }
            });
        }

        // 7. Audio
        if (cardMenuAudio != null) {
            cardMenuAudio.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(MainMenuActivity.this, AudioActivity.class));
                }
            });
        }

        // 8. Debloater
        if (cardMenuDebloat != null) {
            cardMenuDebloat.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(MainMenuActivity.this, DebloatActivity.class));
                }
            });
        }

        // 9. NFC Fix
        if (cardMenuNfc != null) {
            cardMenuNfc.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(MainMenuActivity.this, NfcFixActivity.class));
                }
            });
        }

        // 10. SystemUI Tweaks & Hidden RETEU
        if (cardMenuTweaks != null) {
            cardMenuTweaks.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(MainMenuActivity.this, SystemTweaksActivity.class));
                }
            });
        }

        // 11. Per-App Game Downscale
        if (cardMenuGameDownscale != null) {
            cardMenuGameDownscale.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(MainMenuActivity.this, GameDownscaleActivity.class));
                }
            });
        }

        // Tools: backup, diagnostics, history and game profiles
        if (cardMenuTools != null) {
            cardMenuTools.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(MainMenuActivity.this, ToolsActivity.class));
                }
            });
        }

        // Temp Root provider integration
        if (cardMenuTempRoot != null) {
            cardMenuTempRoot.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(MainMenuActivity.this, TempRootActivity.class));
                }
            });
        }

        // 12. Touch Polling Rate (Root)
        if (cardMenuTouch != null) {
            cardMenuTouch.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(MainMenuActivity.this, TouchRateActivity.class));
                }
            });
        }

        // IMS / VoWiFi / 5G SA Tuner
        if (cardMenuIms != null) {
            cardMenuIms.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(MainMenuActivity.this, ImsTunerActivity.class));
                }
            });
        }

        // Language switch
        if (btnLanguage != null) {
            btnLanguage.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    LocalizationHelper.toggleLanguage(MainMenuActivity.this);
                    recreate();
                }
            });
        }

        // Top Privilege Button Click
        if (btnHeaderPrivilege != null) {
            btnHeaderPrivilege.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showPrivilegeActionDialog();
                }
            });
        }

        // Footer Author Click
        View layoutFooterAuthor = findViewById(R.id.layout_footer_author);
        TextView tvAppAuthor = findViewById(R.id.tv_app_author);
        View.OnClickListener authorClickListener = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ShellHelper.openUrl(MainMenuActivity.this, "https://4pda.to/forum/index.php?showtopic=1121132&view=findpost&p=145909028");
            }
        };
        if (tvAppAuthor != null) tvAppAuthor.setOnClickListener(authorClickListener);
        if (layoutFooterAuthor != null) layoutFooterAuthor.setOnClickListener(authorClickListener);
    }

    private void scheduleStatusUpdate() {
        if (isFinishing() || isDestroyed()) return;
        mHandler.removeCallbacks(mStatusRefresh);
        mHandler.postDelayed(mStatusRefresh, 200L);
    }

    private void updateStatus() {
        if (btnLanguage != null) {
            btnLanguage.setText(LocalizationHelper.getToggleLabel(this));
        }
        // 1. Resolution & DPI
        Point realSize = DisplayManagerHelper.getCurrentResolution(this);
        int currentDpi = DisplayManagerHelper.getCurrentDensity(this);
        int physicalDpi = DisplayManagerHelper.NATIVE_DENSITY;

        float fontScale = DisplayManagerHelper.getFontScale(this);
        if (tvMenuRes != null) {
            tvMenuRes.setText(realSize.x + " × " + realSize.y);
        }
        if (tvMenuDpi != null) {
            String dpiText = currentDpi + " DPI";
            if (currentDpi == physicalDpi) {
                dpiText += " (Сток)";
            }
            dpiText += String.format(java.util.Locale.US, " • Шрифт %.2f×", fontScale);
            tvMenuDpi.setText(dpiText);
            tvMenuDpi.setTextColor(Math.abs(fontScale - 1.0f) >= 0.01f ? 0xFFC084FC : 0xFF3B82F6);
        }

        // 2. Refresh Rate
        float currentFps = DisplayManagerHelper.getCurrentRefreshRate(this);
        float configuredFps = DisplayManagerHelper.getConfiguredRefreshRate(this);
        if (tvMenuFps != null) {
            String fpsStr;
            if (configuredFps > 0) {
                boolean matches = DisplayManagerHelper.ratesMatch(currentFps, configuredFps);
                fpsStr = String.format(java.util.Locale.US, "%.0f → %.0f Гц", configuredFps, currentFps);
                if (matches) fpsStr += " (Фикс.)";
                tvMenuFps.setTextColor(matches ? 0xFF10B981 : 0xFFF59E0B);
            } else {
                fpsStr = String.format(java.util.Locale.US, "%.0f Гц (Авто)", currentFps);
                tvMenuFps.setTextColor(0xFF06B6D4);
            }
            tvMenuFps.setText(LocalizationHelper.t(fpsStr));
        }

        // 3. Shizuku Status
        if (tvMenuShizuku != null) {
            if (ShellHelper.isShizukuPermissionGranted()) {
                tvMenuShizuku.setText("Shizuku: Подключен ✓");
                tvMenuShizuku.setTextColor(0xFF10B981);
            } else if (ShellHelper.isShizukuRunning()) {
                tvMenuShizuku.setText("Shizuku: Требует доступ");
                tvMenuShizuku.setTextColor(0xFFF59E0B);
            } else {
                tvMenuShizuku.setText("Shizuku: Не запущен");
                tvMenuShizuku.setTextColor(0xFF9E9E9E);
            }
        }

        // 4. Secure Settings / Tiles
        boolean hasSecure = ShellHelper.hasWriteSecureSettings(this);
        if (tvMenuSecure != null) {
            if (hasSecure) {
                tvMenuSecure.setText("Тайлы шторки: Активны ✓");
                tvMenuSecure.setTextColor(0xFF10B981);
            } else {
                tvMenuSecure.setText("Тайлы шторки: Требуют права");
                tvMenuSecure.setTextColor(0xFFF59E0B);
            }
        }

        // 5. HUD Row 2: OLED / AOD / Power / NFC
        boolean dcActive = EyeCareHelper.isDcDimmingActive(this);
        boolean night = EyeCareHelper.isNightLightActive(this);
        boolean extraDim = EyeCareHelper.isExtraDimActive(this);
        boolean bf = EyeCareHelper.isBlackFloorActive(this);
        boolean rgb = EyeCareHelper.isCustomOledRgbActive(this);
        if (tvHudOled != null) {
            StringBuilder oledParts = new StringBuilder();
            if (dcActive) oledParts.append("DC ✓");
            if (night) { if (oledParts.length() > 0) oledParts.append(" • "); oledParts.append("Ночь"); }
            if (extraDim) { if (oledParts.length() > 0) oledParts.append(" • "); oledParts.append("ExtraDim"); }
            if (bf) { if (oledParts.length() > 0) oledParts.append(" • "); oledParts.append("Анти-шлейф"); }
            if (rgb) { if (oledParts.length() > 0) oledParts.append(" • "); oledParts.append("RGB"); }
            if (oledParts.length() > 0) {
                tvHudOled.setText("OLED: " + oledParts.toString());
                tvHudOled.setTextColor(0xFF10B981);
            } else {
                tvHudOled.setText("OLED: Сток (DC Выкл)");
                tvHudOled.setTextColor(0xFF9E9E9E);
            }
        }

        if (tvHudAod != null) {
            boolean aodEnabled = AodTimeoutHelper.isEnabled(this);
            boolean sysAod = AodTimeoutHelper.isSystemAodOn(this);
            if (aodEnabled) {
                tvHudAod.setText("AOD: " + AodTimeoutHelper.getTimeoutSeconds(this) + "с ✓");
                tvHudAod.setTextColor(0xFFC084FC);
            } else if (sysAod) {
                tvHudAod.setText("AOD: Постоянный");
                tvHudAod.setTextColor(0xFF10B981);
            } else {
                tvHudAod.setText("AOD: Выкл");
                tvHudAod.setTextColor(0xFF9E9E9E);
            }
        }

        PowerHelper.BatteryInfo hudBatInfo = PowerHelper.getBatteryInfo(this);
        if (tvHudPower != null) {
            boolean bypass = PowerHelper.isBypassChargingActive(this);
            if (bypass) {
                tvHudPower.setText("Bypass: Вкл ✓ • " + hudBatInfo.level + "%");
                tvHudPower.setTextColor(0xFF10B981);
            } else {
                tvHudPower.setText(String.format(java.util.Locale.US, "АКБ: %d%% • %.1f°C", hudBatInfo.level, hudBatInfo.temperature));
                tvHudPower.setTextColor(0xFF9E9E9E);
            }
        }

        // 6. HUD Row 3 instant fields (Audio / Net)
        SilentScheduleHelper.ScheduleProfile activeSched = SilentScheduleHelper.findActiveProfile(this);
        int enabledSchedules = 0;
        for (SilentScheduleHelper.ScheduleProfile sp : SilentScheduleHelper.loadProfiles(this)) {
            if (sp.enabled) enabledSchedules++;
        }
        if (tvHudAudio != null) {
            if (activeSched != null) {
                tvHudAudio.setText("Тихий: " + activeSched.name + " ✓");
                tvHudAudio.setTextColor(0xFFC084FC);
            } else if (enabledSchedules > 0) {
                tvHudAudio.setText("Расписания: " + enabledSchedules + " вкл ✓");
                tvHudAudio.setTextColor(0xFF10B981);
            } else {
                boolean safeAudio = AudioHelper.isSafeVolumeBypassed(this);
                tvHudAudio.setText(safeAudio ? "Звук: Без лимита ✓" : "Звук: Сток (" + AudioHelper.getMediaVolumePercent(this) + "%)");
                tvHudAudio.setTextColor(safeAudio ? 0xFF10B981 : 0xFF9E9E9E);
            }
        }

        boolean netActiveNow = NetworkSpeedHelper.isActiveNow(this);
        if (tvHudNet != null) {
            tvHudNet.setText(netActiveNow ? "Сеть-оверлей: Вкл ✓" : "Сеть-оверлей: Выкл");
            tvHudNet.setTextColor(netActiveNow ? 0xFF10B981 : 0xFF9E9E9E);
        }

        // 7. Update Top Privilege Button (fast non-blocking initially, confirmed asynchronously below)
        updatePrivilegeButton(mLastRootAvailable);

        // 8. Update Subtitles in Category List
        if (tvSubDisplay != null) {
            tvSubDisplay.setText(String.format(java.util.Locale.US,
                "%d × %d • %d DPI • %.0f Гц • Шрифт %.2f×",
                realSize.x, realSize.y, currentDpi, currentFps, fontScale));
        }

        if (tvSubEyecare != null) {
            String text = "DC Dimming: " + (dcActive ? "Вкл ✓" : "Выкл");
            if (night) text += " • Ночной: Вкл";
            if (extraDim) text += " • ExtraDim";
            if (bf) text += " • Анти-шлейф: Вкл";
            if (rgb) text += " • RGB: Кастом";
            tvSubEyecare.setText(text);
            tvSubEyecare.setTextColor((dcActive || rgb || night || extraDim || bf) ? 0xFF10B981 : 0xFF06B6D4);
        }

        if (tvSubAod != null) {
            boolean aod = AodTimeoutHelper.isEnabled(this);
            boolean sysAod = AodTimeoutHelper.isSystemAodOn(this);
            if (aod) {
                tvSubAod.setText("Умное затухание: " + AodTimeoutHelper.getTimeoutSeconds(this) + " сек ✓");
                tvSubAod.setTextColor(0xFFC084FC);
            } else if (sysAod) {
                tvSubAod.setText("Режим: Постоянный (Вкл)");
                tvSubAod.setTextColor(0xFF10B981);
            } else {
                tvSubAod.setText("Режим: Полностью отключён (Выкл)");
                tvSubAod.setTextColor(0xFF9E9E9E);
            }
        }

        if (tvSubPower != null) {
            PowerHelper.BatteryInfo bInfo = PowerHelper.getBatteryInfo(this);
            String pText = bInfo.isBypassActive ? "Bypass: ВКЛЮЧЕН ⚡" : ("Батарея: " + bInfo.level + "% • " + String.format("%.1f°C", bInfo.temperature));
            tvSubPower.setText(pText);
            tvSubPower.setTextColor(bInfo.isBypassActive ? 0xFF8B5CF6 : 0xFF10B981);
        }

        if (tvSubNet != null) {
            boolean netActive = NetworkSpeedHelper.isActiveNow(this);
            int offset = NetworkSpeedHelper.getOverlayOffsetDp(this);
            tvSubNet.setText(netActive ? ("Оверлей активен ✓ • " + offset + " dp") : "Оверлей отключён");
            tvSubNet.setTextColor(netActive ? 0xFF10B981 : 0xFF9E9E9E);
        }

        if (tvSubAudio != null) {
            int vol = AudioHelper.getMediaVolumePercent(this);
            boolean safe = AudioHelper.isSafeVolumeBypassed(this);
            String audioSub = "Громкость: " + vol + "%";
            if (safe) audioSub += " • Обход лимита ✓";
            if (activeSched != null) audioSub += " • Активно: " + activeSched.name;
            else if (enabledSchedules > 0) audioSub += " • Профилей: " + enabledSchedules;
            tvSubAudio.setText(audioSub);
        }

        // Check Root, Bypass hardware state, NFC, Tweaks & GameDownscale Async (never block UI thread with shell/su)
        final int statusRequest = mStatusGeneration.incrementAndGet();
        try {
            mStatusExecutor.execute(new Runnable() {
            @Override
            public void run() {
                if (statusRequest != mStatusGeneration.get()) return;
                final boolean isRoot = ShellHelper.isRootAvailable();
                final boolean liveBypass = PowerHelper.refreshLiveBypassStatus(MainMenuActivity.this);
                final NfcFixHelper.RoutingInfo nfcInfo = NfcFixHelper.getLiveRoutingInfo(MainMenuActivity.this);
                final boolean hideNavBar = SystemTweaksHelper.isHideNavBarEnabled(MainMenuActivity.this);
                final boolean clockSec = SystemTweaksHelper.isClockSecondsEnabled(MainMenuActivity.this);
                final int downscaledCount = GameDownscaleHelper.countDownscaledApps(MainMenuActivity.this);
                final boolean downscaleReady = GameDownscaleHelper.isDirectBinderAvailable(MainMenuActivity.this)
                    || GameDownscaleHelper.isShellDownscaleAvailable();
                final int imsCount = ImsTunerHelper.countEnabledSims(MainMenuActivity.this);
                final boolean imsPriv = isRoot || ShellHelper.isShizukuPermissionGranted();
                final int desiredTouch = TouchRateHelper.getDesiredMode(MainMenuActivity.this);
                final TempRootHelper.State tempRootState = TempRootHelper.readState(MainMenuActivity.this, false);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (statusRequest != mStatusGeneration.get() || isFinishing() || isDestroyed()) return;
                        mLastRootAvailable = isRoot;
                        updatePrivilegeButton(isRoot);

                        PowerHelper.BatteryInfo asyncBatInfo = PowerHelper.getBatteryInfo(MainMenuActivity.this);
                        if (tvHudPower != null) {
                            if (liveBypass) {
                                tvHudPower.setText("Bypass: Вкл ✓ • " + asyncBatInfo.level + "%");
                                tvHudPower.setTextColor(0xFF10B981);
                            } else {
                                tvHudPower.setText(String.format(java.util.Locale.US,
                                    "АКБ: %d%% • %.1f°C%s",
                                    asyncBatInfo.level, asyncBatInfo.temperature,
                                    isRoot ? "" : " (Bypass: Root)"));
                                tvHudPower.setTextColor(0xFF9E9E9E);
                            }
                        }
                        if (tvSubPower != null) {
                            String pText = liveBypass ? "Bypass: ВКЛЮЧЕН ⚡" : ("Батарея: " + asyncBatInfo.level + "% • " + String.format("%.1f°C", asyncBatInfo.temperature));
                            tvSubPower.setText(pText);
                            tvSubPower.setTextColor(liveBypass ? 0xFF8B5CF6 : 0xFF10B981);
                        }

                        if (tvHudNfc != null) {
                            if (nfcInfo.status == NfcFixHelper.NfcStatus.FIXED_100_PERCENT) {
                                tvHudNfc.setText("NFC: Исправлен ✓");
                                tvHudNfc.setTextColor(0xFF10B981);
                            } else {
                                tvHudNfc.setText("NFC: Сток");
                                tvHudNfc.setTextColor(0xFF9E9E9E);
                            }
                        }
                        if (tvSubNfc != null) {
                            tvSubNfc.setText(nfcInfo.getDisplayStatus());
                            tvSubNfc.setTextColor(nfcInfo.getStatusColor());
                        }
                        if (tvSubTweaks != null) {
                            tvSubTweaks.setText(hideNavBar
                                ? "Полоса жестов скрыта ✓ • Control Center / Скрытые RETEU"
                                : "Control Center • Статус-бар • Скрытые разделы RETEU");
                            tvSubTweaks.setTextColor(hideNavBar ? 0xFF10B981 : 0xFF06B6D4);
                        }
                        if (tvSubGameDownscale != null) {
                            if (downscaledCount > 0) {
                                tvSubGameDownscale.setText("Активно для приложений: " + downscaledCount + " ✓");
                                tvSubGameDownscale.setTextColor(0xFF10B981);
                            } else {
                                tvSubGameDownscale.setText(downscaleReady
                                    ? "Shizuku Downscale готов ✓ (без Root)"
                                    : "Требуется Shizuku или Root");
                                tvSubGameDownscale.setTextColor(downscaleReady ? 0xFF8B5CF6 : 0xFFF59E0B);
                            }
                        }
                        if (tvHudGames != null) {
                            if (downscaledCount > 0) {
                                tvHudGames.setText("Игры: " + downscaledCount + " прил. ✓");
                                tvHudGames.setTextColor(0xFF10B981);
                            } else {
                                tvHudGames.setText("Игры: Сток");
                                tvHudGames.setTextColor(0xFF9E9E9E);
                            }
                        }
                        if (tvHudTouch != null) {
                            if (isRoot && desiredTouch != TouchRateHelper.MODE_STOCK) {
                                tvHudTouch.setText("Тач: " + TouchRateHelper.getModeLabel(desiredTouch) + " ✓");
                                tvHudTouch.setTextColor(0xFF10B981);
                            } else if (isRoot) {
                                tvHudTouch.setText("Тач: Сток ~130 Гц");
                                tvHudTouch.setTextColor(0xFF06B6D4);
                            } else {
                                tvHudTouch.setText("Тач: Сток (Root для 300+)");
                                tvHudTouch.setTextColor(0xFFF59E0B);
                            }
                        }
                        if (tvHudIms != null) {
                            if (imsCount > 0) {
                                tvHudIms.setText("IMS / VoWiFi: " + imsCount + " SIM ✓");
                                tvHudIms.setTextColor(0xFF10B981);
                            } else {
                                tvHudIms.setText("IMS / VoWiFi: Сток");
                                tvHudIms.setTextColor(0xFF9E9E9E);
                            }
                        }
                        if (tvHudTweaks != null) {
                            if (hideNavBar) {
                                tvHudTweaks.setText("Твики: Панель скрыта ✓");
                                tvHudTweaks.setTextColor(0xFF10B981);
                            } else if (clockSec) {
                                tvHudTweaks.setText("Твики: Секунды в часах ✓");
                                tvHudTweaks.setTextColor(0xFF06B6D4);
                            } else {
                                tvHudTweaks.setText("Твики: Сток");
                                tvHudTweaks.setTextColor(0xFF9E9E9E);
                            }
                        }
                        if (tvSubTouch != null) {
                            if (isRoot && desiredTouch != TouchRateHelper.MODE_STOCK) {
                                tvSubTouch.setText("Профиль: " + TouchRateHelper.getModeLabel(desiredTouch) + " ✓");
                                tvSubTouch.setTextColor(0xFF10B981);
                            } else if (isRoot) {
                                tvSubTouch.setText("Root активен • Сток ~130 Гц (готов к 300+ Гц)");
                                tvSubTouch.setTextColor(0xFF06B6D4);
                            } else {
                                tvSubTouch.setText("🔒 Требуется Root (тестер Гц доступен без Root)");
                                tvSubTouch.setTextColor(0xFFF59E0B);
                            }
                        }
                        if (tvSubTempRoot != null) {
                            if (isRoot) {
                                tvSubTempRoot.setText("Root подтверждён ✓ • Root-функции доступны");
                                tvSubTempRoot.setTextColor(0xFF10B981);
                            } else if (tempRootState.kernelSupported) {
                                tvSubTempRoot.setText(tempRootState.provider.isReady()
                                    ? "Kernel поддержан • Shark готов"
                                    : "Kernel поддержан • Требуется Shark 2.0+");
                                tvSubTempRoot.setTextColor(0xFFF59E0B);
                            } else {
                                tvSubTempRoot.setText("Kernel не поддерживается • Диагностика и журнал");
                                tvSubTempRoot.setTextColor(0xFFEF4444);
                            }
                        }
                        if (tvSubIms != null) {
                            if (imsCount > 0) {
                                tvSubIms.setText("Патч активен для SIM: " + imsCount + " ✓");
                                tvSubIms.setTextColor(0xFF10B981);
                            } else if (imsPriv) {
                                tvSubIms.setText("Готов к разблокировке VoWiFi / 5G SA ✓");
                                tvSubIms.setTextColor(0xFF06B6D4);
                            } else {
                                tvSubIms.setText("Требуется Shizuku или Root");
                                tvSubIms.setTextColor(0xFFF59E0B);
                            }
                        }
                    }
                });
            }
            });
        } catch (java.util.concurrent.RejectedExecutionException ignored) {}
    }

    private volatile boolean mLastRootAvailable = false;

    private void updatePrivilegeButton(boolean isRoot) {
        if (btnHeaderPrivilege == null) return;

        boolean isShizukuPerm = ShellHelper.isShizukuPermissionGranted();
        boolean isShizukuRunning = ShellHelper.isShizukuRunning();

        if (isShizukuPerm) {
            btnHeaderPrivilege.setText("🛡️ Shizuku: Активен ✓");
            btnHeaderPrivilege.setBackgroundResource(R.drawable.btn_badge_shizuku);
        } else if (isRoot) {
            btnHeaderPrivilege.setText("⚡ Root: Активен ✓");
            btnHeaderPrivilege.setBackgroundResource(R.drawable.btn_badge_root);
        } else if (isShizukuRunning) {
            btnHeaderPrivilege.setText("⚠️ Shizuku: Дать доступ");
            btnHeaderPrivilege.setBackgroundResource(R.drawable.btn_badge_warning);
        } else if (ShellHelper.isShizukuInstalled(this)) {
            btnHeaderPrivilege.setText("⚡ Запустить Shizuku");
            btnHeaderPrivilege.setBackgroundResource(R.drawable.btn_badge_warning);
        } else {
            btnHeaderPrivilege.setText("📥 Скачать Shizuku");
            btnHeaderPrivilege.setBackgroundResource(R.drawable.btn_badge_download);
        }
    }

    private void showPrivilegeActionDialog() {
        final boolean isShizukuPerm = ShellHelper.isShizukuPermissionGranted();
        final boolean isShizukuRunning = ShellHelper.isShizukuRunning();
        final boolean isInstalled = ShellHelper.isShizukuInstalled(this);
        final boolean isRoot = mLastRootAvailable;

        AlertDialog.Builder builder = LocalizationHelper.dialogBuilder(this);

        if (isShizukuPerm) {
            builder.setTitle("Shizuku подключен ✓");
            builder.setMessage("Приложение имеет полный доступ через Shizuku. Все функции переключения разрешения, герцовки, AOD, NFC и оверлеев работают в 1 клик.");
            builder.setPositiveButton("Открыть Shizuku", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    ShellHelper.openShizuku(MainMenuActivity.this);
                }
            });
            builder.setNegativeButton("Закрыть", null);
        } else if (isRoot) {
            builder.setTitle("Root-доступ активен ⚡");
            builder.setMessage("Обнаружен прямой доступ SuperUser. Все системные настройки и фиксы применяются с наивысшим приоритетом.");
            builder.setPositiveButton("Отлично", null);
        } else if (isShizukuRunning) {
            builder.setTitle("Предоставить доступ Shizuku");
            builder.setMessage("Служба Shizuku запущена в системе, но этому приложению ещё не выдан доступ.\n\nНажмите кнопку ниже, чтобы подтвердить запрос разрешения.");
            builder.setPositiveButton("Запросить доступ", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    ShellHelper.requestShizukuPermission();
                }
            });
            builder.setNegativeButton("Отмена", null);
        } else if (isInstalled) {
            builder.setTitle("Запуск службы Shizuku");
            builder.setMessage("Приложение Shizuku установлено на вашем телефоне, но служба ещё не запущена.\n\nЗапустите Shizuku через «Беспроводную отладку» (Wireless Debugging) в настройках разработчика.");
            builder.setPositiveButton("Открыть Shizuku", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    ShellHelper.openShizuku(MainMenuActivity.this);
                }
            });
            builder.setNegativeButton("Позже", null);
        } else {
            builder.setTitle("Установка Shizuku");
            builder.setMessage("Shizuku позволяет применять все оптимизации (разрешение, 144 Гц, фикс NFC, AOD) без компьютера и без Root-прав.\n\nРекомендуется скачать и установить Shizuku.");
            builder.setPositiveButton("Скачать с GitHub", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    ShellHelper.openUrl(MainMenuActivity.this, "https://github.com/RikkaApps/Shizuku/releases");
                }
            });
            builder.setNeutralButton("Google Play", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    ShellHelper.openUrl(MainMenuActivity.this, "https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api");
                }
            });
            builder.setNegativeButton("Отмена", null);
        }

        builder.show();
    }
}
