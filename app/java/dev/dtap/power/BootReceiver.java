package dev.dtap.power;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/** Touch drivers forget the wake gesture on reboot, so switch it on again. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) return;
        if (!c.getSharedPreferences("p", 0).getBoolean("wake", false)) return;
        PendingResult r = goAsync();
        new Thread(() -> {
            Log.i("DoubleTapPower", Root.wake(c, "boot"));
            r.finish();
        }).start();
    }
}
