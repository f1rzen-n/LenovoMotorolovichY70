package com.moto.resolutionmaster;

import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

public class DiagnosticsActivity extends BaseActivity {

    private Button btnCreate;
    private Button btnShare;
    private TextView tvDevice;
    private TextView tvStatus;
    private DiagnosticsHelper.ReportInfo report;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_diagnostics);
        findViewById(R.id.btn_back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { finish(); }
        });
        btnCreate = findViewById(R.id.btn_diagnostics_create);
        btnShare = findViewById(R.id.btn_diagnostics_share);
        tvDevice = findViewById(R.id.tv_diagnostics_device);
        tvStatus = findViewById(R.id.tv_diagnostics_status);
        btnCreate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { createReport(); }
        });
        btnShare.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { shareReport(); }
        });
        loadDeviceInfo();
    }

    private void loadDeviceInfo() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final String info = DiagnosticsHelper.buildDeviceInfo(DiagnosticsActivity.this);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!isFinishing() && !isDestroyed()) tvDevice.setText(info);
                    }
                });
            }
        }).start();
    }

    private void createReport() {
        btnCreate.setEnabled(false);
        btnShare.setEnabled(false);
        tvStatus.setText("Сбор и очистка диагностических данных...");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final DiagnosticsHelper.ReportInfo result = DiagnosticsHelper.createReport(DiagnosticsActivity.this);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing() || isDestroyed()) return;
                            report = result;
                            tvStatus.setText(result.summary);
                            btnCreate.setEnabled(true);
                            btnShare.setEnabled(true);
                            btnShare.setAlpha(1.0f);
                        }
                    });
                } catch (final Throwable error) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            btnCreate.setEnabled(true);
                            tvStatus.setText("Ошибка: " + error.getMessage());
                        }
                    });
                }
            }
        }).start();
    }

    private void shareReport() {
        if (report == null || report.file == null || !report.file.isFile()) return;
        Uri uri = Uri.parse("content://" + getPackageName() + ".diagnostics/" + report.file.getName());
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("application/zip");
        intent.putExtra(Intent.EXTRA_STREAM, uri);
        intent.putExtra(Intent.EXTRA_SUBJECT, "LenovoMotorolovichY70 diagnostics");
        intent.setClipData(ClipData.newUri(getContentResolver(), "Diagnostics", uri));
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(intent, "Поделиться диагностикой")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
    }
}
