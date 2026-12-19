package com.moto.resolutionmaster;

import android.app.Application;
import android.content.Context;

public class ResolutionMasterApplication extends Application {

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocalizationHelper.wrap(base));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        LocalizationHelper.initialize(this);
    }
}
