package com.moto.resolutionmaster;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class TempRootActivity extends BaseActivity {

    private TextView tvStatus;
    private TextView tvRootIdentity;
    private TextView tvFirmware;
    private TextView tvKernel;
    private TextView tvProfile;
    private TextView tvCompatibility;
    private TextView tvProvider;
    private TextView tvCertificate;
    private TextView tvLog;
    private Button btnAction;
    private Button btnCheckRoot;
    private Button btnPower;
    private Button btnTouch;

    private final StringBuilder mLog = new StringBuilder();
    private TempRootHelper.State mState;
    private int mGeneration;
    private boolean mAwaitingProvider;
    private boolean mWasRoot;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_temp_root);

        tvStatus = findViewById(R.id.tv_temp_root_status);
        tvRootIdentity = findViewById(R.id.tv_temp_root_root_identity);
        tvFirmware = findViewById(R.id.tv_temp_root_firmware);
        tvKernel = findViewById(R.id.tv_temp_root_kernel);
        tvProfile = findViewById(R.id.tv_temp_root_profile);
        tvCompatibility = findViewById(R.id.tv_temp_root_compatibility);
        tvProvider = findViewById(R.id.tv_temp_root_provider);
        tvCertificate = findViewById(R.id.tv_temp_root_certificate);
        tvLog = findViewById(R.id.tv_temp_root_log);
        btnAction = findViewById(R.id.btn_temp_root_action);
        btnCheckRoot = findViewById(R.id.btn_temp_root_check);
        btnPower = findViewById(R.id.btn_temp_root_power);
        btnTouch = findViewById(R.id.btn_temp_root_touch);

        findViewById(R.id.btn_back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        btnAction.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handleAction();
            }
        });
        btnCheckRoot.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                appendLog("Ручная проверка su...");
                ShellHelper.invalidateRootCache();
                refreshState(true);
            }
        });
        findViewById(R.id.btn_temp_root_provider_page).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ShellHelper.openUrl(TempRootActivity.this, TempRootHelper.PROVIDER_URL);
            }
        });
        findViewById(R.id.btn_temp_root_copy_log).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ShellHelper.copyToClipboard(TempRootActivity.this, mLog.toString(), "Temp Root log");
                LocalizationHelper.toast(TempRootActivity.this, "Журнал скопирован", Toast.LENGTH_SHORT).show();
            }
        });
        btnPower.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mState != null && mState.root) {
                    startActivity(new Intent(TempRootActivity.this, PowerActivity.class));
                }
            }
        });
        btnTouch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mState != null && mState.root) {
                    startActivity(new Intent(TempRootActivity.this, TouchRateActivity.class));
                }
            }
        });
        appendLog("Экран открыт. Автоматический запуск эксплойта отсутствует.");
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mAwaitingProvider) {
            appendLog("Возврат из Shark. Повторная проверка uid=0...");
            ShellHelper.invalidateRootCache();
        }
        mAwaitingProvider = false;
        refreshState(true);
    }

    @Override
    protected void onDestroy() {
        mGeneration++;
        super.onDestroy();
    }

    private void handleAction() {
        if (mState == null || mState.root || !mState.kernelSupported) return;
        if (!mState.provider.installed || !mState.provider.versionSupported) {
            ShellHelper.openUrl(this, TempRootHelper.PROVIDER_URL);
            return;
        }
        if (!mState.provider.launchable) return;
        if (!mState.provider.signatureTrusted) {
            showProviderTrustDialog();
            return;
        }
        LocalizationHelper.dialogBuilder(this)
            .setTitle("Запуск Shark")
            .setMessage("Откроется внешний провайдер Shark. Запуск Temp Root выполняется только после вашего действия в Shark.\n\nПеред One-Click Root выполните read-only probe, если он доступен в вашей версии Shark. Shark не передаёт результат probe в наше приложение.\n\nCVE-2026-98260 использует уязвимость ядра: возможны kernel panic и перезагрузка. OTA может закрыть уязвимость; после любого обновления не запускайте Shark до новой проверки профиля. После завершения вернитесь в LenovoMotorolovichY70 для проверки uid=0.")
            .setPositiveButton("Открыть Shark", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    if (TempRootHelper.launchProvider(TempRootActivity.this)) {
                        mAwaitingProvider = true;
                        appendLog("Shark запущен. Ожидание возврата и проверки Root.");
                    } else {
                        appendLog("Запуск Shark отклонён проверкой совместимости.");
                        refreshState(false);
                    }
                }
            })
            .setNegativeButton("Отмена", null)
            .show();
    }

    private void showProviderTrustDialog() {
        if (mState == null) return;
        final TempRootHelper.ProviderInfo provider = mState.provider;
        String title = provider.signaturePinned ? "Сертификат Shark изменился" : "Доверие сертификату Shark";
        String message = "Проверьте SHA-256 сертификата установленного Shark и подтвердите его только для полученного из доверенного источника APK.\n\n"
            + (provider.certificateSha256.isEmpty() ? "Сертификат не удалось прочитать" : provider.certificateSha256)
            + "\n\nПри обновлении с тем же сертификатом повторное подтверждение не потребуется.";
        LocalizationHelper.dialogBuilder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("Доверять сертификат", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    if (TempRootHelper.trustProviderCertificate(TempRootActivity.this)) {
                        appendLog("Сертификат Shark подтверждён пользователем: " + provider.certificateSha256);
                    } else {
                        appendLog("Не удалось подтвердить сертификат Shark.");
                    }
                    refreshState(false);
                }
            })
            .setNegativeButton("Отмена", null)
            .show();
    }

    private void refreshState(final boolean checkRoot) {
        final int generation = ++mGeneration;
        btnAction.setEnabled(false);
        btnCheckRoot.setEnabled(false);
        tvStatus.setText("Проверка системы и провайдера...");
        tvStatus.setTextColor(0xFF06B6D4);
        new Thread(new Runnable() {
            @Override
            public void run() {
                final TempRootHelper.State state = TempRootHelper.readState(TempRootActivity.this, checkRoot);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (generation != mGeneration || isFinishing() || isDestroyed()) return;
                        mState = state;
                        renderState(state, checkRoot);
                    }
                });
            }
        }).start();
    }

    private void renderState(TempRootHelper.State state, boolean rootChecked) {
        tvFirmware.setText("Прошивка: " + state.firmware);
        tvKernel.setText("Kernel: " + state.kernel);
        tvProfile.setText(state.kernelSupported
            ? "Профиль: " + state.profileLabel + " ✓"
            : "Профиль отсутствует. Запуск Temp Root заблокирован для этого kernel.");
        tvProfile.setTextColor(state.kernelSupported ? 0xFF10B981 : 0xFFEF4444);
        if (tvCompatibility != null) {
            tvCompatibility.setText(LocalizationHelper.t(TempRootHelper.getCompatibilityNotice(state)));
            boolean knownUnsupportedFirmware = state.firmware != null
                && state.firmware.contains("A171WWH.15-55");
            tvCompatibility.setTextColor(knownUnsupportedFirmware ? 0xFFEF4444
                : (state.kernelSupported ? 0xFFF59E0B : 0xFF9CA3AF));
        }

        if (!state.provider.installed) {
            tvProvider.setText("Shark: не установлен • требуется версия 2.0+ (90+)");
            tvProvider.setTextColor(0xFFF59E0B);
        } else if (!state.provider.versionSupported) {
            tvProvider.setText("Shark: " + state.provider.versionName + " (" + state.provider.versionCode
                + ") • требуется обновление до 90+");
            tvProvider.setTextColor(0xFFF59E0B);
        } else if (!state.provider.launchable) {
            tvProvider.setText("Shark: " + state.provider.versionName + " • launcher недоступен");
            tvProvider.setTextColor(0xFFEF4444);
        } else {
            tvProvider.setText("Shark: " + state.provider.versionName + " ("
                + state.provider.versionCode + (state.provider.signatureTrusted ? ") • готов ✓" : ") • требуется доверие"));
            tvProvider.setTextColor(state.provider.signatureTrusted ? 0xFF10B981 : 0xFFF59E0B);
        }
        if (!state.provider.installed) {
            tvCertificate.setText("SHA-256 сертификата: провайдер не установлен");
            tvCertificate.setTextColor(0xFF6B7280);
        } else {
            tvCertificate.setText("SHA-256: " + (state.provider.certificateSha256.isEmpty()
                ? "не удалось прочитать" : state.provider.certificateSha256)
                + (state.provider.signatureTrusted ? " • доверен ✓" : " • требуется подтверждение"));
            tvCertificate.setTextColor(state.provider.signatureTrusted ? 0xFF10B981 : 0xFFF59E0B);
        }

        if (state.root) {
            tvStatus.setText("Temp Root подтверждён ✓ • Root-функции разблокированы");
            tvStatus.setTextColor(0xFF10B981);
            tvRootIdentity.setText(state.rootIdentity + "\nRoot действует до полной перезагрузки. OTA может убрать совместимость Temp Root.");
            tvRootIdentity.setTextColor(0xFF10B981);
        } else {
            tvStatus.setText(state.kernelSupported
                ? "Root не подтверждён • провайдер можно запустить"
                : "Root не подтверждён • kernel не поддерживается");
            tvStatus.setTextColor(state.kernelSupported ? 0xFFF59E0B : 0xFFEF4444);
            tvRootIdentity.setText("Root-функции заблокированы до подтверждения uid=0 через su.");
            tvRootIdentity.setTextColor(0xFF9CA3AF);
        }

        if (state.root) {
            btnAction.setText("Root подтверждён ✓");
            btnAction.setEnabled(false);
        } else if (!state.kernelSupported) {
            btnAction.setText("Kernel не поддерживается");
            btnAction.setEnabled(false);
        } else if (!state.provider.installed) {
            btnAction.setText("Установить Shark");
            btnAction.setEnabled(true);
        } else if (!state.provider.versionSupported) {
            btnAction.setText("Обновить Shark");
            btnAction.setEnabled(true);
        } else if (!state.provider.launchable) {
            btnAction.setText("Shark недоступен");
            btnAction.setEnabled(false);
        } else if (!state.provider.signatureTrusted) {
            btnAction.setText(state.provider.signaturePinned
                ? "Проверить новый сертификат" : "Подтвердить сертификат Shark");
            btnAction.setEnabled(true);
        } else {
            btnAction.setText("Открыть Shark для Temp Root");
            btnAction.setEnabled(true);
        }
        btnCheckRoot.setEnabled(true);
        btnPower.setEnabled(state.root);
        btnTouch.setEnabled(state.root);
        btnAction.setAlpha(btnAction.isEnabled() ? 1.0f : 0.45f);
        btnPower.setAlpha(state.root ? 1.0f : 0.40f);
        btnTouch.setAlpha(state.root ? 1.0f : 0.40f);

        appendLog("Прошивка: " + state.firmware);
        appendLog("Kernel: " + state.kernel + " → "
            + (state.kernelSupported ? state.profileLabel : "не поддерживается"));
        appendLog("Провайдер: " + (state.provider.installed
            ? state.provider.versionName + " (" + state.provider.versionCode + ")"
            : "не установлен"));
        if (rootChecked) {
            appendLog(state.root ? "su: " + state.rootIdentity : "su: uid=0 не подтверждён");
        }
        if (state.root && !mWasRoot) {
            LocalizationHelper.toast(this, "Root подтверждён. Root-функции доступны.", Toast.LENGTH_LONG).show();
        }
        mWasRoot = state.root;
    }

    private void appendLog(String message) {
        String timestamp = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
        mLog.append('[').append(timestamp).append("] ").append(message).append('\n');
        if (mLog.length() > 16000) {
            mLog.delete(0, mLog.length() - 12000);
        }
        tvLog.setText(mLog.toString());
    }
}
