package com.moto.resolutionmaster;

import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AodTimeoutService extends Service {

    private static final String TAG = "AodTimeoutService";
    private static final String CHANNEL_ID = "aod_timeout_channel";
    private static final int NOTIF_ID = 2002;

    private static final long FADE_DURATION_MS = 800L;
    private static final long FADE_START_DELAY_MS = 2000L;
    private static volatile boolean sRunning = false;
    private static volatile boolean sStartRequested = false;

    private Handler mHandler;
    private PowerManager mPowerManager;
    private ExecutorService mAodExecutor;
    private PowerManager.WakeLock mWakeLock;
    private AodFadeHelper mFadeHelper;
    private long mFadeGeneration;
    private long mDisableAtElapsed;
    private Runnable mDisableRunnable;
    private boolean mIsReceiverRegistered = false;
    private boolean mScreenOffHandled = false;
    private volatile boolean mStopped = false;

    public static boolean isRunning() {
        return sRunning;
    }

    public static boolean start(Context context) {
        if (sRunning || sStartRequested) return true;
        Intent intent = new Intent(context, AodTimeoutService.class);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent);
            } else {
                context.startService(intent);
            }
            sStartRequested = true;
            return true;
        } catch (Throwable t) {
            try {
                context.startService(intent);
                sStartRequested = true;
                return true;
            } catch (Throwable fallbackError) {
                sStartRequested = false;
                Log.e(TAG, "Unable to start AOD service", fallbackError);
                AodTimeoutHelper.setLastError(context, AodTimeoutHelper.ERROR_SERVICE_UNAVAILABLE);
                return false;
            }
        }
    }

    public static void stop(Context context) {
        sStartRequested = false;
        Intent intent = new Intent(context, AodTimeoutService.class);
        try { context.stopService(intent); } catch (Throwable ignored) {}
    }

    private final Runnable mFadeRunnable = new Runnable() {
        @Override
        public void run() {
            if (mPowerManager != null && !mPowerManager.isInteractive()) {
                startFade();
            } else {
                PowerManager.WakeLock wakeLock = mWakeLock;
                mWakeLock = null;
                releaseWakeLock(wakeLock);
            }
        }
    };

    private void scheduleFade() {
        if (mScreenOffHandled || mStopped) return;
        boolean keepOnCharging = AodTimeoutHelper.isKeepOnCharging(this);
        boolean charging = isDeviceCharging(this);
        Log.d(TAG, "Charging check: keep=" + keepOnCharging + ", charging=" + charging);
        if (keepOnCharging && charging) {
            Log.d(TAG, "Device is charging; skipping AOD fade.");
            return;
        }

        int timeoutSec = AodTimeoutHelper.getTimeoutSeconds(this);
        if (timeoutSec <= 0) timeoutSec = AodTimeoutHelper.DEFAULT_TIMEOUT_SEC;
        mScreenOffHandled = true;
        mWakeLock = mPowerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,
            "resolutionmaster:aod-fade");
        mWakeLock.setReferenceCounted(false);
        mWakeLock.acquire(timeoutSec * 1000L + 10000L);
        mDisableAtElapsed = SystemClock.elapsedRealtime() + timeoutSec * 1000L;
        mHandler.removeCallbacks(mFadeRunnable);
        mHandler.postDelayed(mFadeRunnable, FADE_START_DELAY_MS);
        Log.d(TAG, "Screen off. Fade starts in 2s, AOD off in " + timeoutSec + "s");
    }

    private void startFade() {
        final long generation = mFadeGeneration;
        final PowerManager.WakeLock wakeLock = mWakeLock;
        final AodFadeHelper helper = new AodFadeHelper(this);
        mFadeHelper = helper;
        Log.i(TAG, "Starting SurfaceControl AOD fade");
        mAodExecutor.execute(new Runnable() {
            @Override
            public void run() {
                helper.start((int) FADE_DURATION_MS, new AodFadeHelper.Listener() {
                    @Override
                    public void onFinished(final AodFadeHelper finishedHelper, final boolean started) {
                        mHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                onFadeFinished(finishedHelper, started, generation, wakeLock);
                            }
                        });
                    }
                });
            }
        });
    }

    private void onFadeFinished(AodFadeHelper helper, boolean started,
                                long generation, PowerManager.WakeLock wakeLock) {
        if (mStopped || generation != mFadeGeneration || mFadeHelper != helper
                || mPowerManager.isInteractive()) {
            stopFade(helper, wakeLock);
            return;
        }
        if (!started) {
            mFadeHelper = null;
            AodTimeoutHelper.setLastError(this, AodTimeoutHelper.ERROR_FADE_UNAVAILABLE);
            Log.w(TAG, "SurfaceControl fade unavailable; disabling AOD without animation");
        }
        scheduleDisableAod(started ? helper : null, generation, wakeLock);
    }

    private void scheduleDisableAod(final AodFadeHelper helper, final long generation,
                                    final PowerManager.WakeLock wakeLock) {
        long delayMs = Math.max(0L, mDisableAtElapsed - SystemClock.elapsedRealtime());
        mDisableRunnable = new Runnable() {
            @Override
            public void run() {
                mDisableRunnable = null;
                if (mStopped || generation != mFadeGeneration) return;
                if (mPowerManager.isInteractive()) {
                    cancelFade();
                    return;
                }
                disableAod(helper, wakeLock);
            }
        };
        mHandler.postDelayed(mDisableRunnable, delayMs);
        Log.i(TAG, "AOD off scheduled in " + delayMs + "ms");
    }

    private void cancelFade() {
        mFadeGeneration++;
        mHandler.removeCallbacks(mFadeRunnable);
        if (mDisableRunnable != null) {
            mHandler.removeCallbacks(mDisableRunnable);
            mDisableRunnable = null;
        }
        AodFadeHelper helper = mFadeHelper;
        mFadeHelper = null;
        PowerManager.WakeLock wakeLock = mWakeLock;
        mWakeLock = null;
        if (helper != null) stopFade(helper, wakeLock);
        else releaseWakeLock(wakeLock);
    }

    private void stopFade(final AodFadeHelper helper, final PowerManager.WakeLock wakeLock) {
        Thread thread = new Thread(new Runnable() {
            @Override
            public void run() {
                helper.stop();
                releaseWakeLock(wakeLock);
            }
        }, "aod-fade-cancel");
        thread.setDaemon(true);
        thread.start();
    }

    private void releaseWakeLock(PowerManager.WakeLock wakeLock) {
        if (wakeLock == null) return;
        try {
            if (wakeLock.isHeld()) wakeLock.release();
        } catch (Throwable t) {
            Log.w(TAG, "WakeLock release failed: " + t.getMessage());
        }
    }

    private void disableAod(final AodFadeHelper helper, final PowerManager.WakeLock wakeLock) {
        if (mAodExecutor == null) {
            releaseWakeLock(wakeLock);
            return;
        }
        mAodExecutor.execute(new Runnable() {
            @Override
            public void run() {
                boolean ok = AodTimeoutHelper.putSecureBoolVerified(
                    AodTimeoutService.this, AodTimeoutHelper.SECURE_DOZE_ALWAYS_ON, false);
                Log.i(TAG, "AOD disable write/readback: " + ok);
                if (ok) {
                    AodTimeoutHelper.setAwaitingUserPresent(AodTimeoutService.this, true);
                    if (helper != null) AodTimeoutHelper.clearLastError(AodTimeoutService.this);
                } else {
                    AodTimeoutHelper.setLastError(AodTimeoutService.this, AodTimeoutHelper.ERROR_WRITE_FAILED);
                    AodTimeoutHelper.putSecureBoolVerified(
                        AodTimeoutService.this, AodTimeoutHelper.SECURE_DOZE_ALWAYS_ON, true);
                }
                if (helper != null && !ok) helper.stop();
                releaseWakeLock(wakeLock);
            }
        });
    }

    private void restoreAod() {
        if (mAodExecutor == null) return;
        AodTimeoutHelper.setAwaitingUserPresent(this, false);
        mAodExecutor.execute(new Runnable() {
            @Override
            public void run() {
                boolean ok = AodTimeoutHelper.putSecureBoolVerified(
                    AodTimeoutService.this, AodTimeoutHelper.SECURE_DOZE_ALWAYS_ON, true);
                if (!ok) {
                    AodTimeoutHelper.setLastError(AodTimeoutService.this, AodTimeoutHelper.ERROR_WRITE_FAILED);
                    Log.w(TAG, "Unable to restore AOD");
                }
            }
        });
    }

    private final BroadcastReceiver mScreenReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || intent.getAction() == null) return;
            String action = intent.getAction();

            if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                scheduleFade();
            } else if (Intent.ACTION_SCREEN_ON.equals(action)) {
                mScreenOffHandled = false;
                cancelFade();
                Log.d(TAG, "Screen on; AOD restore waits for user present");
            } else if (Intent.ACTION_USER_PRESENT.equals(action)) {
                mScreenOffHandled = false;
                cancelFade();
                restoreAod();
                Log.d(TAG, "User present. Restored AOD for next lock.");
            }
        }
    };

    private boolean isDeviceCharging(Context context) {
        try {
            IntentFilter ifilter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            Intent batteryStatus = context.registerReceiver(null, ifilter);
            if (batteryStatus != null) {
                int status = batteryStatus.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                Log.d(TAG, "Battery sticky status=" + status);
                return status == BatteryManager.BATTERY_STATUS_CHARGING ||
                       status == BatteryManager.BATTERY_STATUS_FULL;
            }
            Log.w(TAG, "Battery sticky broadcast is null");
        } catch (Throwable t) {
            Log.w(TAG, "Unable to read battery status", t);
        }
        return false;
    }

    private boolean isUserPresent() {
        if (mPowerManager == null || !mPowerManager.isInteractive()) return false;
        KeyguardManager keyguard = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
        return keyguard == null || !keyguard.isKeyguardLocked();
    }

    private void restoreAodIfAllowed() {
        if (!AodTimeoutHelper.isAwaitingUserPresent(this) || isUserPresent()) {
            restoreAod();
        } else {
            Log.d(TAG, "Keeping AOD off until user present");
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        sRunning = true;
        sStartRequested = false;
        mStopped = false;
        mHandler = new Handler(Looper.getMainLooper());
        mPowerManager = (PowerManager) getSystemService(Context.POWER_SERVICE);
        mAodExecutor = Executors.newSingleThreadExecutor();

        createNotificationChannel();
        startForegroundNotification();

        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(mScreenReceiver, filter);
        mIsReceiverRegistered = true;

        restoreAodIfAllowed();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                LocalizationHelper.t("Умное затухание AOD"),
                NotificationManager.IMPORTANCE_MIN
            );
            channel.setDescription(LocalizationHelper.t("Фоновый таймер экономии заряда Always On Display"));
            channel.enableVibration(false);
            channel.setShowBadge(false);
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.createNotificationChannel(channel);
            }
        }
    }

    private void startForegroundNotification() {
        try {
            Intent appIntent = new Intent(this, MainMenuActivity.class);
            PendingIntent pi = PendingIntent.getActivity(
                this, 0, appIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0)
            );

            Notification.Builder builder;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                builder = new Notification.Builder(this, CHANNEL_ID);
            } else {
                builder = new Notification.Builder(this);
            }

            builder.setSmallIcon(R.drawable.ic_cat_aod)
                   .setContentTitle(LocalizationHelper.t("Умное затухание AOD"))
                   .setContentText(LocalizationHelper.t("Таймер: " + AodTimeoutHelper.getTimeoutSeconds(this) + " сек"))
                   .setContentIntent(pi)
                   .setOngoing(true);

            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIF_ID, builder.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(NOTIF_ID, builder.build());
            }
        } catch (Throwable t) {
            Log.e(TAG, "startForeground error", t);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (mPowerManager != null && !mPowerManager.isInteractive()) {
            scheduleFade();
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        sRunning = false;
        sStartRequested = false;
        mStopped = true;
        cancelFade();
        if (mIsReceiverRegistered) {
            try {
                unregisterReceiver(mScreenReceiver);
            } catch (Throwable ignored) {}
            mIsReceiverRegistered = false;
        }
        restoreAodIfAllowed();
        if (mAodExecutor != null) {
            mAodExecutor.shutdown();
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
