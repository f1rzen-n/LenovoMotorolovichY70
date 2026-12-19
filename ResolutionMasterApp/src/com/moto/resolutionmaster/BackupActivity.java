package com.moto.resolutionmaster;

import android.app.Activity;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class BackupActivity extends BaseActivity {

    private static final int REQUEST_EXPORT = 301;
    private static final int REQUEST_IMPORT = 302;

    private Button btnExport;
    private Button btnImport;
    private Button btnRecent;
    private TextView tvStatus;
    private TextView tvDetails;
    private BackupHelper.BackupInfo pendingImport;
    private Uri recentBackupUri;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_backup);
        findViewById(R.id.btn_back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { finish(); }
        });
        btnExport = findViewById(R.id.btn_backup_export);
        btnImport = findViewById(R.id.btn_backup_import);
        btnRecent = findViewById(R.id.btn_backup_recent);
        tvStatus = findViewById(R.id.tv_backup_status);
        tvDetails = findViewById(R.id.tv_backup_details);
        btnExport.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { startExport(); }
        });
        btnImport.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { startImport(); }
        });
        btnRecent.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (recentBackupUri != null) importFrom(recentBackupUri);
            }
        });
        tvDetails.setText("Экспортируются только настройки этого приложения. Системные разделы, Root-файлы, токены и пароли не включаются. Импорт объединяет значения без очистки существующих профилей.");
    }

    private void startExport() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "LenovoMotorolovichY70-" + timestamp() + ".json");
        startActivityForResult(intent, REQUEST_EXPORT);
    }

    private void startImport() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, REQUEST_IMPORT);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) {
            tvStatus.setText("Операция отменена");
            return;
        }
        Uri uri = data.getData();
        if (requestCode == REQUEST_EXPORT) exportTo(uri);
        else if (requestCode == REQUEST_IMPORT) importFrom(uri);
    }

    private void exportTo(final Uri uri) {
        recentBackupUri = uri;
        setBusy(true, "Создание резервной копии...");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try (OutputStream stream = getContentResolver().openOutputStream(uri, "wt")) {
                    if (stream == null) throw new IllegalStateException("Cannot open destination");
                    BackupHelper.writeBackup(BackupActivity.this, stream);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            setBusy(false, "Резервная копия создана ✓");
                        }
                    });
                } catch (final Throwable error) {
                    showError(error);
                }
            }
        }).start();
    }

    private void importFrom(final Uri uri) {
        setBusy(true, "Проверка резервной копии...");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try (InputStream stream = getContentResolver().openInputStream(uri)) {
                    if (stream == null) throw new IllegalStateException("Cannot open backup");
                    final BackupHelper.BackupInfo info = BackupHelper.readBackup(stream);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            setBusy(false, "Файл проверен");
                            pendingImport = info;
                            confirmImport(info);
                        }
                    });
                } catch (final Throwable error) {
                    showError(error);
                }
            }
        }).start();
    }

    private void confirmImport(BackupHelper.BackupInfo info) {
        LocalizationHelper.dialogBuilder(this)
            .setTitle("Импорт настроек")
            .setMessage("Файлов настроек: " + info.fileCount + "\nЗначений: " + info.keyCount
                + "\nВерсия приложения: " + info.data.optString("appVersion", "unknown")
                + "\nСоздано: " + info.data.optString("createdUtc", "unknown")
                + "\n\nИмпорт объединит настройки с текущими. Перед перезаписью значений создайте отдельный экспорт.")
            .setPositiveButton("Импортировать", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) { restorePending(); }
            })
            .setNegativeButton("Отмена", null)
            .show();
    }

    private void restorePending() {
        if (pendingImport == null) return;
        setBusy(true, "Восстановление настроек...");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final int restored = BackupHelper.restoreBackup(BackupActivity.this, pendingImport);
                    pendingImport = null;
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            setBusy(false, "Импортировано значений: " + restored + " ✓");
                        }
                    });
                } catch (final Throwable error) {
                    showError(error);
                }
            }
        }).start();
    }

    private void showError(final Throwable error) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                setBusy(false, "Ошибка: " + (error.getMessage() == null ? error.toString() : error.getMessage()));
            }
        });
    }

    private void setBusy(boolean busy, String status) {
        btnExport.setEnabled(!busy);
        btnImport.setEnabled(!busy);
        btnRecent.setEnabled(!busy && recentBackupUri != null);
        btnRecent.setAlpha(btnRecent.isEnabled() ? 1.0f : 0.4f);
        tvStatus.setText(status);
    }

    private String timestamp() {
        return new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
    }
}
