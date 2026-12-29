package dev.dtap.power;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/** Runs assets/wake.sh in a root shell. */
final class Root {
    static String wake(Context c, String mode) {
        try (InputStream in = c.getAssets().open("wake.sh")) {
            return run("MODE=" + mode + "\n" + read(in));
        } catch (Exception e) {
            return "Could not get root: " + e.getMessage();
        }
    }

    static String run(String script) {
        try {
            Process p = new ProcessBuilder("su").redirectErrorStream(true).start();
            try (OutputStream o = p.getOutputStream()) {
                o.write((script + "\nexit\n").getBytes("UTF-8"));
            }
            String out = read(p.getInputStream());
            int code = p.waitFor();
            return code == 0 ? out : out + "\nRoot shell ended with code " + code + " (was root denied?)";
        } catch (Exception e) {
            return "Could not get root: " + e.getMessage();
        }
    }

    private static String read(InputStream in) throws java.io.IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
        return b.toString("UTF-8");
    }
}
