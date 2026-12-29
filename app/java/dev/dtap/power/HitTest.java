package dev.dtap.power;

import android.appwidget.AppWidgetHostView;
import android.view.View;
import android.view.ViewGroup;

/** Answers "is there something tappable here?" so double taps on icons, widgets or PIN keys are left alone. */
final class HitTest {
    static boolean occupied(View root, float x, float y, boolean launcher) {
        return scan(root, x, y, 0.5f * root.getWidth() * root.getHeight(), launcher);
    }

    private static boolean scan(View v, float x, float y, float big, boolean launcher) {
        if (v.getVisibility() != View.VISIBLE || v.getAlpha() < 0.05f) return false;
        if (x < 0 || y < 0 || x >= v.getWidth() || y >= v.getHeight()) return false;
        if ((v.isClickable() || v.isLongClickable()) && (float) v.getWidth() * v.getHeight() < big) return true;
        if (launcher) {
            String n = v.getClass().getName();
            if (v instanceof AppWidgetHostView || n.contains("AllApps") || n.contains("AppsContainer")
                    || n.endsWith(".Folder") || n.contains("AndroidComposeView")) return true;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = g.getChildCount() - 1; i >= 0; i--) {
                View c = g.getChildAt(i);
                if (c != null && scan(c, x + g.getScrollX() - c.getX(), y + g.getScrollY() - c.getY(), big, launcher))
                    return true;
            }
        }
        return false;
    }

    /** True while the PIN / pattern / password screen is up. */
    static boolean bouncerShown(View v) {
        if (v.getVisibility() != View.VISIBLE || v.getAlpha() < 0.05f) return false;
        if (v.getWidth() > 0 && v.getClass().getName().contains("SecurityContainer")) return true;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            if (g.getChildCount() > 0 && "keyguard_bouncer_container".equals(idName(v))) return true;
            for (int i = 0; i < g.getChildCount(); i++) {
                View c = g.getChildAt(i);
                if (c != null && bouncerShown(c)) return true;
            }
        }
        return false;
    }

    private static String idName(View v) {
        try {
            return v.getId() == View.NO_ID ? "" : v.getResources().getResourceEntryName(v.getId());
        } catch (Throwable t) {
            return "";
        }
    }
}
