package com.moto.resolutionmaster;

import android.content.DialogInterface;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class GameProfileActivity extends BaseActivity {

    private Spinner spApps;
    private SeekBar seekScale;
    private TextView tvScale;
    private Spinner spRefresh;
    private Spinner spTouch;
    private Spinner spBypass;
    private LinearLayout savedContainer;
    private TextView tvStatus;
    private Button btnApply;
    private final List<GameDownscaleHelper.GameAppItem> apps = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_game_profile);
        findViewById(R.id.btn_back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { finish(); }
        });
        spApps = findViewById(R.id.sp_game_profile_app);
        seekScale = findViewById(R.id.seek_game_profile_scale);
        tvScale = findViewById(R.id.tv_game_profile_scale);
        spRefresh = findViewById(R.id.sp_game_profile_refresh);
        spTouch = findViewById(R.id.sp_game_profile_touch);
        spBypass = findViewById(R.id.sp_game_profile_bypass);
        savedContainer = findViewById(R.id.layout_game_profiles_saved);
        tvStatus = findViewById(R.id.tv_game_profile_status);
        btnApply = findViewById(R.id.btn_game_profile_apply);

        setupSpinner(R.id.sp_game_profile_refresh, new String[]{"Не менять", "Авто", "60 Гц", "90 Гц", "120 Гц", "144 Гц"});
        setupSpinner(R.id.sp_game_profile_touch, new String[]{"Не менять", "Сток (0)", "300+ Гц (4)", "360 Гц (5)"});
        setupSpinner(R.id.sp_game_profile_bypass, new String[]{"Не менять", "Выкл", "Вкл"});
        seekScale.setMax(70);
        seekScale.setProgress(70);
        updateScale(100);
        seekScale.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) { updateScale(progress + 30); }
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        findViewById(R.id.btn_game_profile_save).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GameProfileHelper.Profile profile = currentProfile();
                if (profile == null) return;
                GameProfileHelper.saveProfile(GameProfileActivity.this, profile);
                tvStatus.setText("Профиль сохранён: " + profile.label);
                refreshSavedProfiles();
            }
        });
        btnApply.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { applyCurrent(); }
        });
        findViewById(R.id.btn_game_profile_delete).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GameProfileHelper.Profile profile = currentProfile();
                if (profile == null) return;
                GameProfileHelper.deleteProfile(GameProfileActivity.this, profile.packageName);
                refreshSavedProfiles();
                tvStatus.setText("Профиль удалён. Системные настройки не изменены.");
            }
        });
        findViewById(R.id.btn_game_profile_reset).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { confirmReset(); }
        });
        loadApps();
        refreshSavedProfiles();
    }

    private void setupSpinner(int id, String[] values) {
        Spinner spinner = findViewById(id);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
    }

    private void loadApps() {
        tvStatus.setText("Загрузка приложений...");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<GameDownscaleHelper.GameAppItem> loaded = GameDownscaleHelper.loadApps(GameProfileActivity.this);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        apps.clear();
                        apps.addAll(loaded);
                        List<String> labels = new ArrayList<>();
                        for (GameDownscaleHelper.GameAppItem app : apps) labels.add(app.label + "\n" + app.packageName);
                        ArrayAdapter<String> adapter = new ArrayAdapter<>(GameProfileActivity.this,
                            android.R.layout.simple_spinner_item, labels);
                        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                        spApps.setAdapter(adapter);
                        tvStatus.setText("Приложений: " + apps.size());
                    }
                });
            }
        }).start();
    }

    private GameProfileHelper.Profile currentProfile() {
        if (apps.isEmpty() || spApps.getSelectedItemPosition() < 0 || spApps.getSelectedItemPosition() >= apps.size()) {
            LocalizationHelper.toast(this, "Выберите приложение", Toast.LENGTH_SHORT).show();
            return null;
        }
        GameDownscaleHelper.GameAppItem app = apps.get(spApps.getSelectedItemPosition());
        GameProfileHelper.Profile profile = new GameProfileHelper.Profile();
        profile.packageName = app.packageName;
        profile.label = app.label;
        profile.ratio = (seekScale.getProgress() + 30) / 100f;
        profile.refreshRate = new float[]{-1, 0, 60, 90, 120, 144}[spRefresh.getSelectedItemPosition()];
        profile.touchMode = new int[]{-1, 0, 4, 5}[spTouch.getSelectedItemPosition()];
        profile.bypassMode = new int[]{-1, 0, 1}[spBypass.getSelectedItemPosition()];
        return profile;
    }

    private void applyCurrent() {
        final GameProfileHelper.Profile profile = currentProfile();
        if (profile == null) return;
        GameProfileHelper.saveProfile(this, profile);
        btnApply.setEnabled(false);
        tvStatus.setText("Применение профиля...");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final GameProfileHelper.ProfileResult result = GameProfileHelper.applyProfile(GameProfileActivity.this, profile);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        btnApply.setEnabled(true);
                        tvStatus.setText((result.success ? "Профиль применён ✓\n" : "Применено частично / есть ошибки\n") + result.message);
                        refreshSavedProfiles();
                    }
                });
            }
        }).start();
    }

    private void confirmReset() {
        final GameProfileHelper.Profile profile = currentProfile();
        if (profile == null) return;
        LocalizationHelper.dialogBuilder(this)
            .setTitle("Сброс профиля")
            .setMessage("Восстановить масштаб 100%, авто герцовку, стоковый тач и отключить Bypass для выбранного приложения? Root-операции зависят от доступа.")
            .setPositiveButton("Сбросить", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    profile.ratio = 1.0f;
                    profile.refreshRate = 0;
                    profile.touchMode = 0;
                    profile.bypassMode = 0;
                    btnApply.setEnabled(false);
                    new Thread(new Runnable() {
                        @Override
                        public void run() {
                            final GameProfileHelper.ProfileResult result = GameProfileHelper.applyProfile(GameProfileActivity.this, profile);
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    btnApply.setEnabled(true);
                                    tvStatus.setText(result.message);
                                }
                            });
                        }
                    }).start();
                }
            })
            .setNegativeButton("Отмена", null)
            .show();
    }

    private void refreshSavedProfiles() {
        savedContainer.removeAllViews();
        for (final GameProfileHelper.Profile profile : GameProfileHelper.getProfiles(this)) {
            Button button = new Button(this);
            button.setText(profile.label + " • " + Math.round(profile.ratio * 100) + "%");
            button.setBackgroundResource(R.drawable.btn_chip);
            button.setTextColor(getColor(R.color.text_primary));
            button.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) { fillProfile(profile); }
            });
            savedContainer.addView(button);
        }
        MaterialMotionHelper.apply(savedContainer);
    }

    private void fillProfile(GameProfileHelper.Profile profile) {
        for (int i = 0; i < apps.size(); i++) {
            if (apps.get(i).packageName.equals(profile.packageName)) {
                spApps.setSelection(i);
                break;
            }
        }
        seekScale.setProgress(Math.round(profile.ratio * 100) - 30);
        spRefresh.setSelection(refreshIndex(profile.refreshRate));
        spTouch.setSelection(profile.touchMode == 0 ? 1 : profile.touchMode == 4 ? 2 : profile.touchMode == 5 ? 3 : 0);
        spBypass.setSelection(profile.bypassMode < 0 ? 0 : profile.bypassMode);
        tvStatus.setText("Загружен профиль: " + profile.label);
    }

    private int refreshIndex(float value) {
        if (value == 0) return 1;
        if (value == 60) return 2;
        if (value == 90) return 3;
        if (value == 120) return 4;
        if (value == 144) return 5;
        return 0;
    }

    private void updateScale(int percent) {
        tvScale.setText("Масштаб рендера: " + percent + "%");
    }
}
