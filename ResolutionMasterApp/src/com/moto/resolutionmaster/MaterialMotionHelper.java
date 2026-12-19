package com.moto.resolutionmaster;

import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

public final class MaterialMotionHelper {

    private static final Map<View, Boolean> ATTACHED = Collections.synchronizedMap(new WeakHashMap<View, Boolean>());

    private MaterialMotionHelper() {}

    public static void apply(View view) {
        if (view == null) return;
        if (view instanceof Button && view.isClickable() && !ATTACHED.containsKey(view)) {
            ATTACHED.put(view, true);
            view.setOnTouchListener(new View.OnTouchListener() {
                @Override
                public boolean onTouch(View target, MotionEvent event) {
                    if (!target.isEnabled()) return false;
                    if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                        target.setPivotX(target.getWidth() / 2f);
                        target.setPivotY(target.getHeight() / 2f);
                        target.animate().cancel();
                        target.animate().scaleX(0.97f).scaleY(0.97f).setDuration(100L).start();
                    } else if (event.getActionMasked() == MotionEvent.ACTION_UP
                        || event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                        target.animate().cancel();
                        target.animate().scaleX(1f).scaleY(1f).setDuration(360L)
                            .setInterpolator(new OvershootInterpolator(0.65f)).start();
                    }
                    return false;
                }
            });
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) apply(group.getChildAt(i));
        }
    }
}
