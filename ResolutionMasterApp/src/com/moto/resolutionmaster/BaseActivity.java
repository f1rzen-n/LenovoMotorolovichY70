package com.moto.resolutionmaster;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;

public class BaseActivity extends Activity {

    private View mLocalizedRoot;
    private ViewTreeObserver.OnGlobalLayoutListener mLocalizationListener;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocalizationHelper.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LocalizationHelper.initialize(this);
    }

    @Override
    public void setContentView(int layoutResID) {
        super.setContentView(layoutResID);
        installLocalization();
    }

    @Override
    public void setContentView(View view) {
        super.setContentView(view);
        installLocalization();
    }

    @Override
    public void setContentView(View view, ViewGroup.LayoutParams params) {
        super.setContentView(view, params);
        installLocalization();
    }

    @Override
    protected void onResume() {
        super.onResume();
        localizeNow();
    }

    @Override
    protected void onDestroy() {
        if (mLocalizedRoot != null && mLocalizationListener != null) {
            try {
                mLocalizedRoot.getViewTreeObserver().removeOnGlobalLayoutListener(mLocalizationListener);
            } catch (Throwable ignored) {}
        }
        mLocalizedRoot = null;
        mLocalizationListener = null;
        super.onDestroy();
    }

    private void installLocalization() {
        mLocalizedRoot = getWindow().getDecorView();
        mLocalizationListener = new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                if (mLocalizedRoot != null) {
                    LocalizationHelper.localizeViewTree(mLocalizedRoot);
                    MaterialMotionHelper.apply(mLocalizedRoot);
                }
            }
        };
        mLocalizedRoot.getViewTreeObserver().addOnGlobalLayoutListener(mLocalizationListener);
        applyAdaptiveLayout();
        MaterialMotionHelper.apply(mLocalizedRoot);
        localizeNow();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        applyAdaptiveLayout();
    }

    @Override
    public void startActivity(Intent intent) {
        super.startActivity(intent);
        overridePendingTransition(R.anim.m3_shared_axis_in, R.anim.m3_shared_axis_out);
    }

    @Override
    public void finish() {
        super.finish();
        if (!isChangingConfigurations()) {
            overridePendingTransition(R.anim.m3_shared_axis_back_in, R.anim.m3_shared_axis_back_out);
        }
    }

    private void applyAdaptiveLayout() {
        View content = findViewById(android.R.id.content);
        if (content == null) return;
        int padding = getResources().getDimensionPixelSize(R.dimen.material_content_padding);
        content.setPadding(padding, 0, padding, 0);
    }

    private void localizeNow() {
        if (mLocalizedRoot == null) return;
        mLocalizedRoot.post(new Runnable() {
            @Override
            public void run() {
                if (mLocalizedRoot != null) LocalizationHelper.localizeViewTree(mLocalizedRoot);
            }
        });
    }
}
