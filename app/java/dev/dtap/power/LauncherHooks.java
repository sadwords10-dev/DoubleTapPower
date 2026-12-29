package dev.dtap.power;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.view.MotionEvent;
import android.view.View;

import java.util.Map;
import java.util.WeakHashMap;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;

/** Home screen: double tap on an empty spot asks SystemUI to turn the screen off. */
final class LauncherHooks {
    private static final Map<Activity, Object> SEEN = new WeakHashMap<>();
    private static final Object NOT_HOME = new Object();

    static void install(final String pkg) {
        XposedHelpers.findAndHookMethod(Activity.class, "dispatchTouchEvent", MotionEvent.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                try {
                    onTouch((Activity) p.thisObject, (MotionEvent) p.args[0], pkg);
                } catch (Throwable t) {
                    Hooks.log("launcher touch", t);
                }
            }
        });
    }

    private static void onTouch(Activity a, MotionEvent e, String pkg) {
        Object o = SEEN.get(a);
        if (o == null) {
            o = isHome(a, pkg) ? new TapDetector(a.getResources().getDisplayMetrics().density) : NOT_HOME;
            SEEN.put(a, o);
        }
        if (o == NOT_HOME) return;
        if (!((TapDetector) o).onEvent(e.getActionMasked(), e.getX(), e.getY(), e.getEventTime())) return;
        View root = a.getWindow().getDecorView();
        if (HitTest.occupied(root, e.getX(), e.getY(), true)) return;
        // The PendingIntent proves to SystemUI which app is asking; an extra could be faked, its creator cannot.
        PendingIntent id = PendingIntent.getBroadcast(a, 0, new Intent("dev.dtap.power.ID").setPackage(pkg),
                PendingIntent.FLAG_IMMUTABLE);
        a.sendBroadcast(new Intent(Hooks.ACTION_SLEEP).setPackage(Hooks.SYSTEMUI)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND).putExtra("id", id));
    }

    private static boolean isHome(Activity a, String pkg) {
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(pkg);
        for (ResolveInfo r : a.getPackageManager().queryIntentActivities(home, 0)) {
            String n = r.activityInfo.targetActivity != null ? r.activityInfo.targetActivity : r.activityInfo.name;
            if (n.equals(a.getClass().getName())) return true;
        }
        return false;
    }
}
