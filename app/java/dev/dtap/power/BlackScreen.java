package dev.dtap.power;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

import java.util.List;

import de.robv.android.xposed.XposedHelpers;

/**
 * Fallback for touchscreens without a wake gesture: lock the phone and cover it with a black, minimum
 * brightness window. The touchscreen stays powered, so a double tap can bring the display back.
 */
final class BlackScreen {
    private static final long REAL_OFF_AFTER = 30 * 60 * 1000L;
    private final Context ctx;
    private final WindowManager wm;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable timeout;
    private View view;

    BlackScreen(final Context c) {
        ctx = c;
        wm = c.getSystemService(WindowManager.class);
        timeout = () -> { hide(); SystemUiHooks.powerOff(c); };
        c.registerReceiver(new BroadcastReceiver() {
            @Override
            public void onReceive(Context x, Intent i) { hide(); }
        }, new IntentFilter(Intent.ACTION_SCREEN_OFF));
        // Never hide an incoming call or an alarm.
        c.getSystemService(AudioManager.class).registerAudioPlaybackCallback(new AudioManager.AudioPlaybackCallback() {
            @Override
            public void onPlaybackConfigChanged(List<AudioPlaybackConfiguration> l) {
                if (view != null && ringing(l)) hide();
            }
        }, main);
    }

    private static boolean ringing(List<AudioPlaybackConfiguration> l) {
        for (AudioPlaybackConfiguration a : l) {
            int u = a.getAudioAttributes().getUsage();
            if (u != AudioAttributes.USAGE_ALARM && u != AudioAttributes.USAGE_NOTIFICATION_RINGTONE) continue;
            try {
                if ((Integer) XposedHelpers.callMethod(a, "getPlayerState") != 2 /* started */) continue;
            } catch (Throwable ignored) { }
            return true;
        }
        return false;
    }

    boolean show() {
        if (view != null) return true;
        if (ringing(ctx.getSystemService(AudioManager.class).getActivePlaybackConfigurations())) return false;
        try {
            final TapDetector taps = new TapDetector(ctx.getResources().getDisplayMetrics().density);
            View v = new View(ctx) {
                @Override
                public boolean onTouchEvent(MotionEvent e) {
                    if (taps.onEvent(e.getActionMasked(), e.getX(), e.getY(), e.getEventTime())) main.post(() -> hide());
                    return true;
                }
            };
            v.setBackgroundColor(Color.BLACK);
            v.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -1,
                    2024 /* TYPE_NAVIGATION_BAR_PANEL: above the lock screen and both bars */,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                            | WindowManager.LayoutParams.FLAG_FULLSCREEN, PixelFormat.OPAQUE);
            lp.setTitle("DoubleTapPowerBlack");
            lp.screenBrightness = 0f;
            lp.buttonBrightness = 0f;
            if (Build.VERSION.SDK_INT >= 30)
                lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            else lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            // Lock first: if locking fails, fall back to a real screen off instead of an unlocked black screen.
            Object iwm = XposedHelpers.callStaticMethod(Class.forName("android.view.WindowManagerGlobal"),
                    "getWindowManagerService");
            XposedHelpers.callMethod(iwm, "lockNow", new Class<?>[]{android.os.Bundle.class}, new Object[]{null});
            wm.addView(v, lp);
            view = v;
            main.postDelayed(timeout, REAL_OFF_AFTER);
            return true;
        } catch (Throwable t) {
            Hooks.log("black screen", t);
            return false;
        }
    }

    private void hide() {
        main.removeCallbacks(timeout);
        View v = view;
        view = null;
        if (v != null) try {
            wm.removeViewImmediate(v);
        } catch (Throwable t) {
            Hooks.log("black screen removal", t);
        }
    }
}
