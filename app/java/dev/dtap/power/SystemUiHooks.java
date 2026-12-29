package dev.dtap.power;

import android.app.Application;
import android.app.KeyguardManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.MotionEvent;
import android.view.View;

import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/** Status bar and lock screen double taps, plus the one place that actually turns the screen off. */
final class SystemUiHooks {
    private static Context ctx;
    private static TapDetector taps;
    private static View lastRoot;
    private static boolean startedAwake;
    private static BlackScreen black;
    private static final Set<String> LOGGED = new HashSet<>();

    static void install() {
        XposedHelpers.findAndHookMethod(Application.class, "onCreate", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                if (ctx != null) return;
                try {
                    start((Application) p.thisObject);
                } catch (Throwable t) {
                    Hooks.log("SystemUI start", t);
                }
            }
        });
        // Called once per event on a window's root view, on every Android version and vendor skin.
        XposedHelpers.findAndHookMethod(View.class, "dispatchPointerEvent", MotionEvent.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                if (ctx == null) return;
                try {
                    onTouch((View) p.thisObject, (MotionEvent) p.args[0]);
                } catch (Throwable t) {
                    Hooks.log("SystemUI touch", t);
                }
            }
        });
        deoptimizeCallers();
    }

    /** ART may have inlined dispatchPointerEvent into its callers, which would bypass the hook. */
    private static void deoptimizeCallers() {
        try {
            Method deopt = XposedBridge.class.getDeclaredMethod("deoptimizeMethod", Member.class);
            deopt.setAccessible(true);
            Class<?> stage = Class.forName("android.view.ViewRootImpl$ViewPostImeInputStage");
            for (Method m : stage.getDeclaredMethods())
                if (m.getName().equals("processPointerEvent") || m.getName().equals("onProcess")) deopt.invoke(null, m);
        } catch (Throwable t) {
            Hooks.log("deoptimize unavailable", t);
        }
    }

    private static void start(Application app) {
        ctx = app;
        taps = new TapDetector(app.getResources().getDisplayMetrics().density);
        black = new BlackScreen(app);
        BroadcastReceiver r = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                try {
                    PendingIntent id = i.getParcelableExtra("id");
                    if (id != null && isDefaultHome(id.getCreatorPackage())) sleep();
                } catch (Throwable t) {
                    Hooks.log("sleep request", t);
                }
            }
        };
        IntentFilter f = new IntentFilter(Hooks.ACTION_SLEEP);
        if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(r, f, Context.RECEIVER_EXPORTED);
        else app.registerReceiver(r, f);
        try {
            Settings.Global.putString(app.getContentResolver(), Hooks.KEY_ACTIVE, "" + System.currentTimeMillis());
        } catch (Throwable t) {
            Hooks.log("active marker", t);
        }
        Hooks.log("SystemUI ready");
    }

    private static boolean isDefaultHome(String pkg) {
        ResolveInfo r = ctx.getPackageManager().resolveActivity(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0);
        return pkg != null && r != null && pkg.equals(r.activityInfo.packageName);
    }

    private static void onTouch(View root, MotionEvent e) {
        String n = root.getClass().getName();
        boolean bar = n.contains("StatusBarWindowView");
        if (!bar && !n.contains("NotificationShadeWindowView") && !n.contains("WindowRootView")) {
            if (LOGGED.add(n)) Hooks.log("other SystemUI window: " + n);
            return;
        }
        int action = e.getActionMasked();
        if (root != lastRoot) {
            taps.reset();
            lastRoot = root;
        }
        if (action == MotionEvent.ACTION_DOWN) {
            // Taps on an always-on display must wake the phone, never put it back to sleep.
            startedAwake = ctx.getSystemService(PowerManager.class).isInteractive();
        }
        if (!startedAwake) {
            taps.reset();
            return;
        }
        if (!taps.onEvent(action, e.getX(), e.getY(), e.getEventTime())) return;
        if (bar && e.getRawY() <= statusBarHeight() * 1.2f) {
            sleep();
        } else if (ctx.getSystemService(KeyguardManager.class).isKeyguardLocked()
                && !HitTest.bouncerShown(root) && !HitTest.occupied(root, e.getX(), e.getY(), false)) {
            sleep();
        }
    }

    private static int statusBarHeight() {
        int id = ctx.getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id != 0 ? ctx.getResources().getDimensionPixelSize(id)
                : (int) (24 * ctx.getResources().getDisplayMetrics().density);
    }

    private static void sleep() {
        if (Settings.Global.getInt(ctx.getContentResolver(), Hooks.KEY_SLEEP, 1) == 0) return;
        if (Settings.Global.getInt(ctx.getContentResolver(), Hooks.KEY_BLACK, 0) == 1 && black.show()) return;
        powerOff(ctx);
    }

    static void powerOff(Context c) {
        PowerManager pm = c.getSystemService(PowerManager.class);
        long now = SystemClock.uptimeMillis();
        try {
            XposedHelpers.callMethod(pm, "goToSleep", now, 4 /* same as the power button */, 0);
        } catch (Throwable t) {
            XposedHelpers.callMethod(pm, "goToSleep", now);
        }
    }
}
