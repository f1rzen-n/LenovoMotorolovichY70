package com.moto.resolutionmaster;

import android.content.DialogInterface;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

public class HistoryActivity extends BaseActivity {

    private LinearLayout container;
    private TextView tvEmpty;
    private TextView tvStatus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);
        findViewById(R.id.btn_back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { finish(); }
        });
        container = findViewById(R.id.layout_history_entries);
        tvEmpty = findViewById(R.id.tv_history_empty);
        tvStatus = findViewById(R.id.tv_history_status);
        findViewById(R.id.btn_history_clear).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { confirmClear(); }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshEntries();
    }

    private void refreshEntries() {
        container.removeAllViews();
        container.addView(tvEmpty);
        List<HistoryHelper.Entry> entries = HistoryHelper.getEntries(this);
        tvEmpty.setVisibility(entries.isEmpty() ? View.VISIBLE : View.GONE);
        for (final HistoryHelper.Entry entry : entries) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(24, 20, 24, 20);
            card.setBackgroundResource(R.drawable.card_bg);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            params.setMargins(0, 0, 0, 16);
            container.addView(card, params);

            TextView title = new TextView(this);
            title.setText(entry.module + (entry.undone ? " • откачено" : ""));
            title.setTextColor(getColor(entry.undone ? R.color.text_muted : R.color.text_primary));
            title.setTextSize(16f);
            title.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
            card.addView(title);

            TextView details = new TextView(this);
            details.setText(entry.details + "\n" + HistoryHelper.formatTime(entry.timestamp));
            details.setTextColor(getColor(R.color.text_secondary));
            details.setTextSize(13f);
            details.setPadding(0, 8, 0, 0);
            card.addView(details);

            if (!entry.undone && entry.undoType != null && !entry.undoType.isEmpty()) {
                Button undo = new Button(this);
                undo.setText("Отменить операцию");
                undo.setTextColor(0xFFFFFFFF);
                undo.setBackgroundResource(R.drawable.btn_primary);
                undo.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        v.setEnabled(false);
                        undo(entry.id);
                    }
                });
                card.addView(undo);
            }
        }
        MaterialMotionHelper.apply(container);
    }

    private void undo(final String id) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final HistoryHelper.UndoResult result = HistoryHelper.undo(HistoryActivity.this, id);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        LocalizationHelper.toast(HistoryActivity.this, result.message, Toast.LENGTH_LONG).show();
                        tvStatus.setText(result.message);
                        refreshEntries();
                    }
                });
            }
        }).start();
    }

    private void confirmClear() {
        LocalizationHelper.dialogBuilder(this)
            .setTitle("Очистить историю")
            .setMessage("Удалить журнал операций? Текущие системные настройки не изменятся.")
            .setPositiveButton("Очистить", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    HistoryHelper.clear(HistoryActivity.this);
                    refreshEntries();
                }
            })
            .setNegativeButton("Отмена", null)
            .show();
    }
}
