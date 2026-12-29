package dev.dtap.power;

import android.content.Context;
import android.content.res.Resources;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.InputDevice;
import android.view.KeyEvent;

import java.util.regex.Pattern;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

/** Wake side: unlocks Android's own double-tap-to-wake and accepts gesture keys the ROM ignores. */
final class SystemHooks {
    private static final int FLAG_INTERACTIVE = 0x20000000;
    private static final Pattern TOUCH = Pattern.compile(
            "touch|tpd|goodix|gt9|gt1x|fts|focal|ft5|nvt|novatek|himax|hxcommon|ilitek|ili9|synaptics|sec_ts|chsc|gcore|omnivision|atmel|gesture|(^|[-_ ])t[sp]([-_ ]|$)",
            Pattern.CASE_INSENSITIVE);

    static void install(ClassLoader cl) {
        try {
            Class<?> pms = XposedHelpers.findClass("com.android.server.power.PowerManagerService", cl);
            int n = XposedBridge.hookAllMethods(pms, "readConfigurationLocked", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    try {
                        XposedHelpers.setBooleanField(p.thisObject, "mSupportsDoubleTapWakeConfig", true);
                    } catch (Throwable t) {
                        Hooks.log("wake config field", t);
                    }
                }
            }).size();
            Hooks.log("power service hooks: " + n);
        } catch (Throwable t) {
            Hooks.log("power service", t);
        }
        try {
            Class<?> pwm = XposedHelpers.findClass("com.android.server.policy.PhoneWindowManager", cl);
            int n = XposedBridge.hookAllMethods(pwm, "interceptKeyBeforeQueueing", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    try {
                        onKey(p);
                    } catch (Throwable t) {
                        Hooks.log("gesture key", t);
                    }
                }
            }).size();
            Hooks.log("key hooks: " + n);
        } catch (Throwable t) {
            Hooks.log("key policy", t);
        }
    }

    private static void onKey(XC_MethodHook.MethodHookParam p) {
        if (p.args.length < 2 || !(p.args[0] instanceof KeyEvent) || !(p.args[1] instanceof Integer)) return;
        if (((Integer) p.args[1] & FLAG_INTERACTIVE) != 0) return;
        KeyEvent e = (KeyEvent) p.args[0];
        if (e.getAction() != KeyEvent.ACTION_DOWN || e.getRepeatCount() != 0) return;
        switch (e.getKeyCode()) {
            case KeyEvent.KEYCODE_POWER:
            case KeyEvent.KEYCODE_WAKEUP: // already wakes the phone
            case KeyEvent.KEYCODE_SLEEP:
            case KeyEvent.KEYCODE_VOLUME_UP:
            case KeyEvent.KEYCODE_VOLUME_DOWN:
                return;
        }
        InputDevice d = e.getDevice();
        if (d == null || d.isVirtual() || d.isExternal() || !TOUCH.matcher(d.getName()).find()) return;
        Context c = (Context) XposedHelpers.getObjectField(p.thisObject, "mContext");
        if (Settings.Secure.getInt(c.getContentResolver(), "double_tap_to_wake", 1) == 0) return;
        Hooks.log("wake key from " + d.getName() + " scan=" + e.getScanCode() + " key=" + e.getKeyCode());
        PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
        long now = SystemClock.uptimeMillis();
        try {
            XposedHelpers.callMethod(pm, "wakeUp", now, 4 /* WAKE_REASON_GESTURE */, "dtap:wake");
        } catch (Throwable t) {
            XposedHelpers.callMethod(pm, "wakeUp", now);
        }
        p.setResult(0); // swallow the key
    }

    /** Makes the stock "Tap to wake" switch appear in Settings. */
    static void installSettings() {
        final int id = Resources.getSystem().getIdentifier("config_supportDoubleTapWake", "bool", "android");
        if (id == 0) return;
        XposedHelpers.findAndHookMethod(Resources.class, "getBoolean", int.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                if ((Integer) p.args[0] == id) p.setResult(true);
            }
        });
    }
}
