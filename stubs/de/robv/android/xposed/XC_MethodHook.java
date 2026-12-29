package de.robv.android.xposed;
public abstract class XC_MethodHook extends de.robv.android.xposed.callbacks.XCallback {
    protected void beforeHookedMethod(MethodHookParam p) throws Throwable { }
    protected void afterHookedMethod(MethodHookParam p) throws Throwable { }
    public static final class MethodHookParam extends de.robv.android.xposed.callbacks.XCallback.Param {
        public java.lang.reflect.Member method; public Object thisObject; public Object[] args;
        public Object getResult() { return null; }
        public void setResult(Object o) { }
    }
    public class Unhook { }
}
