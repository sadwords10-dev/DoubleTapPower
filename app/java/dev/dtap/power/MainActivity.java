package dev.dtap.power;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private LinearLayout list;
    private TextView report;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(pad, pad, pad, pad);
        ScrollView s = new ScrollView(this);
        s.setFitsSystemWindows(true);
        s.addView(list);
        setContentView(s);

        text(active() ? "LSPosed module: ACTIVE" : "LSPosed module: NOT ACTIVE\nEnable it in LSPosed, tick System Framework, "
                + "System UI and your launcher, then reboot.");
        boolean wake = getSharedPreferences("p", 0).getBoolean("wake", false);
        toggle("Double tap to turn OFF\nStatus bar, lock screen, empty home screen", global(Hooks.KEY_SLEEP, 1),
                on -> root("settings put global " + Hooks.KEY_SLEEP + (on ? " 1" : " 0")));
        toggle("Double tap to turn ON\nUses the touchscreen's own wake gesture", wake, on -> {
            getSharedPreferences("p", 0).edit().putBoolean("wake", on).apply();
            wake(on ? "on" : "off");
        });
        toggle("Black screen mode (only if turning ON does not work)\nDouble tap locks the phone and shows black instead of "
                + "powering the display off, so touch keeps working. Uses more battery; really turns off after 30 minutes.",
                global(Hooks.KEY_BLACK, 0), on -> root("settings put global " + Hooks.KEY_BLACK + (on ? " 1" : " 0")));
        button("Make report", v -> wake("report"));
        button("Copy report", v -> {
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("report", report.getText()));
            Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show();
        });
        report = text("");
        report.setTextIsSelectable(true);
        report.setTextSize(12);
    }

    private boolean active() {
        try {
            long boot = System.currentTimeMillis() - SystemClock.elapsedRealtime();
            return Long.parseLong(Settings.Global.getString(getContentResolver(), Hooks.KEY_ACTIVE)) > boot - 60000;
        } catch (Exception e) {
            return false;
        }
    }

    private boolean global(String k, int def) { return Settings.Global.getInt(getContentResolver(), k, def) == 1; }

    private void wake(String mode) {
        report.setText("Working…");
        new Thread(() -> show("LSPosed module active: " + active() + "\n" + Root.wake(this, mode))).start();
    }

    private void root(String cmd) { new Thread(() -> show(Root.run(cmd))).start(); }

    private void show(String s) { runOnUiThread(() -> report.setText(s.trim().isEmpty() ? "Saved" : s.trim())); }

    private TextView text(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(16);
        t.setPadding(0, 12, 0, 24);
        list.addView(t);
        return t;
    }

    interface OnToggle { void set(boolean on); }

    private void toggle(String label, boolean on, OnToggle cb) {
        Switch w = new Switch(this);
        w.setText(label);
        w.setTextSize(16);
        w.setPadding(0, 24, 0, 24);
        w.setChecked(on);
        w.setOnCheckedChangeListener((x, v) -> cb.set(v));
        list.addView(w);
    }

    private void button(String label, View.OnClickListener l) {
        Button x = new Button(this);
        x.setText(label);
        x.setOnClickListener(l);
        list.addView(x);
    }
}
