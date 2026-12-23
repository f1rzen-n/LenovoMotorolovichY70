package com.moto.resolutionmaster;

import android.content.Context;
import android.graphics.Point;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.SystemClock;
import android.util.Log;
import android.view.Display;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

final class AodFadeHelper {

    interface Listener {
        void onFinished(AodFadeHelper helper, boolean started);
    }

    private static final String TAG = "AodFadeHelper";
    private static final String HELPER_PATH = "/data/local/tmp/rm-aod-fade.dex";
    private static final String MAIN_CLASS = "com.moto.resolutionmaster.aod.AodFade";

    private final Context mContext;
    private final CountDownLatch mReady = new CountDownLatch(1);
    private final Object mLock = new Object();
    private volatile boolean mFadeReady;
    private boolean mClosed;
    private Process mProcess;
    private String mControlDir;

    AodFadeHelper(Context context) {
        mContext = context.getApplicationContext();
    }

    boolean start(int durationMs, final Listener listener) {
        boolean started = false;
        try {
            if (Build.VERSION.SDK_INT < 29) return false;
            if (!ShellHelper.isRootAvailable() && !ShellHelper.isShizukuPermissionGranted()) return false;
            byte[] dex = readAsset();
            if (dex == null || !ShellHelper.writeShellFile(mContext, dex, HELPER_PATH)) return false;

            mControlDir = "/data/local/tmp/rm-aod-fade-" + android.os.Process.myPid()
                + "-" + SystemClock.elapsedRealtime();
            if (!ShellHelper.runCommand(mContext, "mkdir -p " + mControlDir
                    + " && rm -f " + mControlDir + "/stop " + mControlDir + "/cancel")) {
                return false;
            }

            DisplayManager displays = (DisplayManager) mContext.getSystemService(Context.DISPLAY_SERVICE);
            Display display = displays != null ? displays.getDisplay(Display.DEFAULT_DISPLAY) : null;
            if (display == null) return false;
            Point size = new Point();
            display.getRealSize(size);

            Process process = ShellHelper.startCommandProcess(mContext,
                "CLASSPATH=" + HELPER_PATH + " app_process /system/bin " + MAIN_CLASS
                    + " " + mControlDir + " " + size.x + " " + size.y + " " + durationMs);
            if (process == null) return false;
            synchronized (mLock) {
                mProcess = process;
            }
            readStream(process.getInputStream(), false);
            readStream(process.getErrorStream(), true);
            mReady.await(8L, TimeUnit.SECONDS);
            started = mFadeReady;
            return started;
        } catch (Throwable t) {
            Log.e(TAG, "Unable to start SurfaceControl fade", t);
            return false;
        } finally {
            if (!started) stop();
            if (listener != null) listener.onFinished(this, started);
        }
    }

    void stop() {
        final Process process;
        synchronized (mLock) {
            if (mClosed && mProcess == null) return;
            mClosed = true;
            process = mProcess;
            mProcess = null;
        }
        mReady.countDown();
        if (mControlDir != null) {
            ShellHelper.writeShellFile(mContext, "stop".getBytes(StandardCharsets.UTF_8),
                mControlDir + "/stop");
        }
        if (process != null) {
            Thread waiter = new Thread(new Runnable() {
                @Override
                public void run() {
                    try { process.waitFor(); } catch (Throwable ignored) {}
                }
            }, "aod-fade-wait");
            waiter.setDaemon(true);
            waiter.start();
            try {
                waiter.join(800L);
                if (waiter.isAlive()) {
                    process.destroy();
                    waiter.join(500L);
                }
            } catch (Throwable t) {
                try { process.destroy(); } catch (Throwable ignored) {}
            }
        }
        if (mControlDir != null) {
            ShellHelper.runCommand(mContext, "rm -f " + mControlDir + "/stop "
                + mControlDir + "/cancel; rmdir " + mControlDir);
        }
    }

    private void readStream(final InputStream stream, final boolean errorStream) {
        Thread thread = new Thread(new Runnable() {
            @Override
            public void run() {
                try (java.io.BufferedReader reader = new java.io.BufferedReader(
                        new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if ("result=faded".equals(line)) {
                            mFadeReady = true;
                            mReady.countDown();
                        } else if (line.startsWith("result=error")) {
                            mReady.countDown();
                        }
                        if (errorStream) Log.w(TAG, line);
                        else Log.d(TAG, line);
                    }
                } catch (Throwable ignored) {
                } finally {
                    mReady.countDown();
                }
            }
        }, errorStream ? "aod-fade-stderr" : "aod-fade-stdout");
        thread.setDaemon(true);
        thread.start();
    }

    private byte[] readAsset() {
        try (InputStream input = mContext.getAssets().open("aod-fade.dex");
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            return output.toByteArray();
        } catch (Throwable t) {
            Log.e(TAG, "Unable to read aod-fade.dex", t);
            return null;
        }
    }
}
