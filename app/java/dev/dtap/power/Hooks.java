package dev.dtap.power;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

/** Entry point: picks the right hooks for each process in the LSPosed scope. */
public class Hooks implements IXposedHookLoadPackage {
    static final String SYSTEMUI = "com.android.systemui";
    static final String ACTION_SLEEP = "dev.dtap.power.SLEEP";
    static final String KEY_SLEEP = "dtap_sleep", KEY_BLACK = "dtap_black", KEY_ACTIVE = "dtap_active";

    @Override
    public void handleLoadPackage(LoadPackageParam p) {
        try {
            if ("android".equals(p.packageName)) SystemHooks.install(p.classLoader);
            else if (SYSTEMUI.equals(p.packageName)) {
                if (SYSTEMUI.equals(p.processName)) SystemUiHooks.install();
            } else if ("com.android.settings".equals(p.packageName)) SystemHooks.installSettings();
            else if (!"dev.dtap.power".equals(p.packageName)) LauncherHooks.install(p.packageName);
        } catch (Throwable t) {
            log("failed in " + p.packageName, t);
        }
    }

    static void log(String s) { XposedBridge.log("DoubleTapPower: " + s); }

    static void log(String s, Throwable t) { log(s + ": " + t); }
}
