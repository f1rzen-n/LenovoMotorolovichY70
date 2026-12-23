package com.moto.resolutionmaster;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class AodActivity extends BaseActivity {

    private boolean mUpdatingUI = false;

    private Button btnBack;
    private TextView tvAodStateBadge;
    private TextView tvAodMasterSub;
    private Switch swAodMaster;
    private Switch swAodSmartFade;
    private LinearLayout layoutAodSettings;
    private TextView tvAodTimeoutVal;
    private Button btnAod5s;
    private Button btnAod10s;
    private Button btnAod15s;
    private Button btnAod30s;
    private Button btnAod60s;
    private Switch swAodKeepCharging;

    private Switch swAodInactivity;
    private Switch swAodWallpaper;
    private Switch swAodDozeNotif;
    private Switch swAodTap;
    private Switch swAodDoubleTap;
    private Switch swAodPickup;
    private TextView tvAodFirmwareNote;
    private Button btnOpenMotoAod;
    private Button btnOpenMotoLockscreen;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_aod);

        btnBack = findViewById(R.id.btn_back);
        if (btnBack != null) {
            btnBack.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    finish();
                }
            });
        }

        setupControls();
    }

    @Override
    protected void onResume() {
        super.onResume();
        AodTimeoutHelper.ensureServiceRunning(this);
        updateUI();
        refreshSecureStatesAsync();
    }

    private void refreshSecureStatesAsync() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final boolean changed = AodTimeoutHelper.syncSecureBoolsFromSystem(
                    AodActivity.this,
                    AodTimeoutHelper.SECURE_DOZE_ALWAYS_ON,
                    AodTimeoutHelper.SECURE_INACTIVITY_DETECTION,
                    AodTimeoutHelper.SECURE_AOD_WALLPAPER,
                    AodTimeoutHelper.SECURE_DOZE_ENABLED,
                    AodTimeoutHelper.SECURE_TAP_GESTURE,
                    AodTimeoutHelper.SECURE_DOUBLE_TAP,
                    AodTimeoutHelper.SECURE_PICK_UP
                );
                if (changed) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (!isFinishing() && !isDestroyed()) {
                                updateUI();
                            }
                        }
                    });
                }
            }
        }).start();
    }

    private boolean hasSecureAccess() {
        return ShellHelper.hasWriteSecureSettings(this)
            || ShellHelper.isShizukuPermissionGranted()
            || ShellHelper.isRootAvailable();
    }

    private void setupControls() {
        tvAodStateBadge = findViewById(R.id.tv_aod_state_badge);
        tvAodMasterSub = findViewById(R.id.tv_aod_master_sub);
        swAodMaster = findViewById(R.id.sw_aod_master);
        swAodSmartFade = findViewById(R.id.sw_aod_smart_fade);
        layoutAodSettings = findViewById(R.id.layout_aod_settings);
        tvAodTimeoutVal = findViewById(R.id.tv_aod_timeout_val);
        btnAod5s = findViewById(R.id.btn_aod_5s);
        btnAod10s = findViewById(R.id.btn_aod_10s);
        btnAod15s = findViewById(R.id.btn_aod_15s);
        btnAod30s = findViewById(R.id.btn_aod_30s);
        btnAod60s = findViewById(R.id.btn_aod_60s);
        swAodKeepCharging = findViewById(R.id.sw_aod_keep_charging);

        swAodInactivity = findViewById(R.id.sw_aod_inactivity);
        swAodWallpaper = findViewById(R.id.sw_aod_wallpaper);
        swAodDozeNotif = findViewById(R.id.sw_aod_doze_notif);
        swAodTap = findViewById(R.id.sw_aod_tap);
        swAodDoubleTap = findViewById(R.id.sw_aod_double_tap);
        swAodPickup = findViewById(R.id.sw_aod_pickup);
        tvAodFirmwareNote = findViewById(R.id.tv_aod_firmware_note);
        btnOpenMotoAod = findViewById(R.id.btn_open_moto_aod);
        btnOpenMotoLockscreen = findViewById(R.id.btn_open_moto_lockscreen);
        applyFirmwareSupportVisibility();

        if (swAodMaster != null) {
            swAodMaster.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton buttonView, final boolean isChecked) {
                    if (mUpdatingUI) return;
                    if (!hasSecureAccess()) {
                        updateUI();
                        showSecureSettingsDialog();
                        return;
                    }
                    new Thread(new Runnable() {
                        @Override
                        public void run() {
                            if (isChecked) {
                                AodTimeoutHelper.enableAlwaysOnPermanent(AodActivity.this);
                            } else {
                                AodTimeoutHelper.setAodCompletelyDisabled(AodActivity.this);
                            }
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    updateUI();
                                    LocalizationHelper.toast(AodActivity.this,
                                        isChecked ? "♾️ Always On Display включён" : "⛔ Always On Display полностью отключён",
                                        Toast.LENGTH_SHORT).show();
                                }
                            });
                        }
                    }).start();
                }
            });
        }

        if (swAodSmartFade != null) {
            swAodSmartFade.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton buttonView, final boolean isChecked) {
                    if (mUpdatingUI) return;
                    if (!hasSecureAccess()) {
                        updateUI();
                        showSecureSettingsDialog();
                        return;
                    }
                    new Thread(new Runnable() {
                        @Override
                        public void run() {
                            if (isChecked && !ShellHelper.isRootAvailable()
                                    && !ShellHelper.isShizukuPermissionGranted()) {
                                runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        updateUI();
                                        showFadeBackendDialog();
                                    }
                                });
                                return;
                            }
                            final boolean started = AodTimeoutHelper.setEnabled(AodActivity.this, isChecked);
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    updateUI();
                                    LocalizationHelper.toast(AodActivity.this,
                                        isChecked && !started
                                            ? "Не удалось запустить службу AOD"
                                            : (isChecked ? "🌙 Умное затухание AOD включено" : "Умное затухание AOD остановлено"),
                                        Toast.LENGTH_SHORT).show();
                                }
                            });
                        }
                    }).start();
                }
            });
        }

        View.OnClickListener durationListener = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int secs = 15;
                int id = v.getId();
                if (id == R.id.btn_aod_5s) secs = 5;
                else if (id == R.id.btn_aod_10s) secs = 10;
                else if (id == R.id.btn_aod_15s) secs = 15;
                else if (id == R.id.btn_aod_30s) secs = 30;
                else if (id == R.id.btn_aod_60s) secs = 60;

                AodTimeoutHelper.setTimeoutSeconds(AodActivity.this, secs);
                updateUI();
                LocalizationHelper.toast(AodActivity.this, "AOD гаснет через " + secs + " сек", Toast.LENGTH_SHORT).show();
            }
        };

        if (btnAod5s != null) btnAod5s.setOnClickListener(durationListener);
        if (btnAod10s != null) btnAod10s.setOnClickListener(durationListener);
        if (btnAod15s != null) btnAod15s.setOnClickListener(durationListener);
        if (btnAod30s != null) btnAod30s.setOnClickListener(durationListener);
        if (btnAod60s != null) btnAod60s.setOnClickListener(durationListener);

        if (swAodKeepCharging != null) {
            swAodKeepCharging.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                    if (mUpdatingUI) return;
                    AodTimeoutHelper.setKeepOnWhileCharging(AodActivity.this, isChecked);
                    updateUI();
                }
            });
        }

        bindSecureSwitch(swAodInactivity, AodTimeoutHelper.SECURE_INACTIVITY_DETECTION, "Авто-отключение AOD при неактивности");
        bindSecureSwitch(swAodWallpaper, AodTimeoutHelper.SECURE_AOD_WALLPAPER, "Обои на экране AOD");
        bindSecureSwitch(swAodDozeNotif, AodTimeoutHelper.SECURE_DOZE_ENABLED, "Пробуждение Doze при уведомлениях");
        bindSecureSwitch(swAodTap, AodTimeoutHelper.SECURE_TAP_GESTURE, "Показ AOD по одиночному тапу");
        bindSecureSwitch(swAodDoubleTap, AodTimeoutHelper.SECURE_DOUBLE_TAP, "Показ по двойному тапу");
        bindSecureSwitch(swAodPickup, AodTimeoutHelper.SECURE_PICK_UP, "Пробуждение при поднятии");

        if (btnOpenMotoAod != null) {
            btnOpenMotoAod.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (!AodTimeoutHelper.openMotoAmbientSettings(AodActivity.this)) {
                        LocalizationHelper.toast(AodActivity.this, "Системный экран AOD не найден", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }

        if (btnOpenMotoLockscreen != null) {
            btnOpenMotoLockscreen.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (!AodTimeoutHelper.openMotoLockScreenPersonalize(AodActivity.this)) {
                        LocalizationHelper.toast(AodActivity.this, "Настройки экрана блокировки не найдены", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }

        updateUI();
    }

    private void bindSecureSwitch(Switch sw, final String key, final String label) {
        if (sw == null) return;
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, final boolean isChecked) {
                if (mUpdatingUI) return;
                if (!hasSecureAccess()) {
                    updateUI();
                    showSecureSettingsDialog();
                    return;
                }
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        final boolean ok = AodTimeoutHelper.putSecureBool(AodActivity.this, key, isChecked);
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                updateUI();
                                LocalizationHelper.toast(AodActivity.this,
                                    ok ? (label + ": " + (isChecked ? "Вкл ✓" : "Выкл"))
                                       : "Ошибка записи (проверьте Shizuku)",
                                    Toast.LENGTH_SHORT).show();
                            }
                        });
                    }
                }).start();
            }
        });
    }

    private void updateUI() {
        mUpdatingUI = true;
        try {
            boolean smartEnabled = AodTimeoutHelper.isEnabled(this);
            boolean sysAodOn = AodTimeoutHelper.isSystemAodOn(this);
            String error = smartEnabled ? AodTimeoutHelper.getLastError(this) : null;

            if (tvAodStateBadge != null) {
                if (error != null) {
                    String message = AodTimeoutHelper.ERROR_FADE_UNAVAILABLE.equals(error)
                        ? "Нужен Shizuku/Root"
                        : (AodTimeoutHelper.ERROR_SERVICE_UNAVAILABLE.equals(error)
                            ? "Служба не запущена" : "Ошибка записи");
                    tvAodStateBadge.setText(LocalizationHelper.t(message));
                    tvAodStateBadge.setTextColor(0xFFEF4444);
                } else if (smartEnabled) {
                    tvAodStateBadge.setText("Умный: " + AodTimeoutHelper.getTimeoutSeconds(this) + "с ✓");
                    tvAodStateBadge.setTextColor(0xFFC084FC);
                } else if (sysAodOn) {
                    tvAodStateBadge.setText("Постоянный ВКЛ");
                    tvAodStateBadge.setTextColor(0xFF10B981);
                } else {
                    tvAodStateBadge.setText("Выключен");
                    tvAodStateBadge.setTextColor(0xFFEF4444);
                }
            }

            if (swAodMaster != null) swAodMaster.setChecked(sysAodOn || smartEnabled);
            if (tvAodMasterSub != null) {
                if (error != null) {
                    String message = AodTimeoutHelper.ERROR_FADE_UNAVAILABLE.equals(error)
                        ? "Анимация недоступна: подключите Shizuku или Root"
                        : (AodTimeoutHelper.ERROR_SERVICE_UNAVAILABLE.equals(error)
                            ? "Служба не запущена. Проверьте ограничения фоновой работы"
                            : "Не удалось записать doze_always_on. Проверьте доступ");
                    tvAodMasterSub.setText(LocalizationHelper.t(message));
                } else {
                    tvAodMasterSub.setText(sysAodOn || smartEnabled
                        ? "Активен • Переключите для полного отключения (0)"
                        : "Полностью отключён (doze_always_on = 0)");
                }
            }
            if (swAodSmartFade != null) swAodSmartFade.setChecked(smartEnabled);

            if (layoutAodSettings != null) {
                layoutAodSettings.setVisibility(smartEnabled ? View.VISIBLE : View.GONE);
            }

            int currentSecs = AodTimeoutHelper.getTimeoutSeconds(this);
            if (tvAodTimeoutVal != null) {
                tvAodTimeoutVal.setText(currentSecs == 15
                    ? "Время до затухания: 15 сек (Рекомендуемое)"
                    : ("Время до затухания: " + currentSecs + " сек"));
            }
            updateDurationButton(btnAod5s, currentSecs == 5);
            updateDurationButton(btnAod10s, currentSecs == 10);
            updateDurationButton(btnAod15s, currentSecs == 15);
            updateDurationButton(btnAod30s, currentSecs == 30);
            updateDurationButton(btnAod60s, currentSecs == 60);

            if (swAodKeepCharging != null) {
                swAodKeepCharging.setChecked(AodTimeoutHelper.isKeepOnWhileCharging(this));
            }

            if (swAodInactivity != null) swAodInactivity.setChecked(AodTimeoutHelper.getSecureBoolFast(this, AodTimeoutHelper.SECURE_INACTIVITY_DETECTION, false));
            if (swAodWallpaper != null) swAodWallpaper.setChecked(AodTimeoutHelper.getSecureBoolFast(this, AodTimeoutHelper.SECURE_AOD_WALLPAPER, false));
            if (swAodDozeNotif != null) swAodDozeNotif.setChecked(AodTimeoutHelper.getSecureBoolFast(this, AodTimeoutHelper.SECURE_DOZE_ENABLED, false));
            if (swAodTap != null) swAodTap.setChecked(AodTimeoutHelper.getSecureBoolFast(this, AodTimeoutHelper.SECURE_TAP_GESTURE, false));
            if (swAodDoubleTap != null) swAodDoubleTap.setChecked(AodTimeoutHelper.getSecureBoolFast(this, AodTimeoutHelper.SECURE_DOUBLE_TAP, false));
            if (swAodPickup != null) swAodPickup.setChecked(AodTimeoutHelper.getSecureBoolFast(this, AodTimeoutHelper.SECURE_PICK_UP, false));
        } finally {
            mUpdatingUI = false;
        }
    }

    private void applyFirmwareSupportVisibility() {
        View[] rows = new View[] {
            findViewById(R.id.row_aod_inactivity),
            findViewById(R.id.row_aod_wallpaper),
            findViewById(R.id.row_aod_doze_notif),
            findViewById(R.id.row_aod_tap),
            findViewById(R.id.row_aod_double_tap),
            findViewById(R.id.row_aod_pickup)
        };
        View[] leadingDivs = new View[] {
            null,
            findViewById(R.id.div_aod_wallpaper),
            findViewById(R.id.div_aod_doze_notif),
            findViewById(R.id.div_aod_tap),
            findViewById(R.id.div_aod_double_tap),
            findViewById(R.id.div_aod_pickup)
        };
        boolean[] supported = new boolean[] {
            AodTimeoutHelper.isAodInactivitySupported(),
            AodTimeoutHelper.isAodWallpaperSupported(this),
            AodTimeoutHelper.isDozeNotifSupported(),
            AodTimeoutHelper.isDozeTapSupported(),
            AodTimeoutHelper.isDozeDoubleTapSupported(),
            AodTimeoutHelper.isDozePickupSupported(this)
        };
        String[] labels = new String[] {
            "карман",
            "обои AOD",
            "уведомления Doze",
            "одиночный тап",
            "двойной тап",
            "поднятие смартфона"
        };

        StringBuilder hiddenList = new StringBuilder();
        boolean anyPrevVisible = false;
        for (int i = 0; i < rows.length; i++) {
            boolean ok = supported[i];
            if (rows[i] != null) {
                rows[i].setVisibility(ok ? View.VISIBLE : View.GONE);
            }
            if (leadingDivs[i] != null) {
                leadingDivs[i].setVisibility(ok && anyPrevVisible ? View.VISIBLE : View.GONE);
            }
            if (ok) {
                anyPrevVisible = true;
            } else {
                if (hiddenList.length() > 0) hiddenList.append(", ");
                hiddenList.append(labels[i]);
            }
        }

        if (tvAodFirmwareNote != null) {
            if (hiddenList.length() > 0) {
                tvAodFirmwareNote.setText("Скрыты AOSP-пункты, отключённые прошивкой Moto (используются фирменные датчики / требуется Root RRO): " + hiddenList.toString() + ". Жесты настраиваются в «Экран блокировки Moto».");
                tvAodFirmwareNote.setVisibility(View.VISIBLE);
            } else {
                tvAodFirmwareNote.setVisibility(View.GONE);
            }
        }
    }

    private void updateDurationButton(Button btn, boolean isSelected) {
        if (btn == null) return;
        if (isSelected) {
            btn.setBackgroundResource(R.drawable.btn_purple);
            btn.setTextColor(0xFFFFFFFF);
        } else {
            btn.setBackgroundResource(R.drawable.btn_chip);
            btn.setTextColor(0xFFD1D5DB);
        }
    }

    private void showFadeBackendDialog() {
        LocalizationHelper.dialogBuilder(this)
            .setTitle("Для анимации нужен Shizuku или Root")
            .setMessage("Плавное затухание AOD использует SurfaceControl через Shizuku или Root. Подключите Shizuku на главном экране и повторите включение.")
            .setPositiveButton("Понятно", null)
            .show();
    }

    private void showSecureSettingsDialog() {
        LocalizationHelper.dialogBuilder(this)
            .setTitle("Требуются права доступа")
            .setMessage("Для управления Always On Display приложению требуется Shizuku, Root или разрешение WRITE_SECURE_SETTINGS.\n\nПодключите Shizuku на главном экране или предоставьте права через ADB.")
            .setPositiveButton("Понятно", null)
            .show();
    }
}
