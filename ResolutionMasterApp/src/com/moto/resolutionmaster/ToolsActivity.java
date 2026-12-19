package com.moto.resolutionmaster;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

public class ToolsActivity extends BaseActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tools);
        findViewById(R.id.btn_back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { finish(); }
        });
        bind(R.id.btn_tools_backup, BackupActivity.class);
        bind(R.id.btn_tools_diagnostics, DiagnosticsActivity.class);
        bind(R.id.btn_tools_history, HistoryActivity.class);
        bind(R.id.btn_tools_game_profiles, GameProfileActivity.class);
    }

    private void bind(int id, final Class<?> target) {
        findViewById(id).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(ToolsActivity.this, target));
            }
        });
    }
}
