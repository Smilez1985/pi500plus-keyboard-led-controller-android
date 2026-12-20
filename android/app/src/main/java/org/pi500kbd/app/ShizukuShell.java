package org.pi500kbd.app;

import android.content.pm.PackageManager;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

import rikka.shizuku.Shizuku;

/**
 * Root shell access through Shizuku (preferred) or Magisk su (fallback).
 *
 * Shizuku on this device runs as root (u:r:magisk:s0), so a granted Shizuku
 * permission equals root for the commands the app needs (pinctrl, mount, hidraw).
 */
public final class ShizukuShell {

    public static final int REQUEST_CODE = 4001;
    private static final long TIMEOUT_SECONDS = 20;

    public static final class Result {
        public final int exitCode;
        public final String stdout;
        public final String stderr;
        public final boolean viaShizuku;

        Result(int exitCode, String stdout, String stderr, boolean viaShizuku) {
            this.exitCode = exitCode;
            this.stdout = stdout;
            this.stderr = stderr;
            this.viaShizuku = viaShizuku;
        }

        public String combined() {
            String s = stdout + (stderr.isEmpty() ? "" : stderr);
            return s.trim();
        }
    }

    private ShizukuShell() {
    }

    public static boolean isShizukuAvailable() {
        try {
            return Shizuku.pingBinder();
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean hasPermission() {
        try {
            return Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    public static void requestPermission() {
        try {
            Shizuku.requestPermission(REQUEST_CODE);
        } catch (Throwable ignored) {
            // Shizuku not running or too old -- status page shows that honestly.
        }
    }

    public static void addPermissionListener(Shizuku.OnRequestPermissionResultListener listener) {
        try {
            Shizuku.addRequestPermissionResultListener(listener);
        } catch (Throwable ignored) {
        }
    }

    public static void removePermissionListener(Shizuku.OnRequestPermissionResultListener listener) {
        try {
            Shizuku.removeRequestPermissionResultListener(listener);
        } catch (Throwable ignored) {
        }
    }

    /** Runs a shell command. Uses Shizuku when permitted, otherwise Magisk su. */
    public static Result exec(String command) {
        boolean viaShizuku = false;
        try {
            if (isShizukuAvailable() && hasPermission()) {
                viaShizuku = true;
                Process p = Shizuku.newProcess(
                        new String[]{"/system/bin/sh", "-c", command}, null, null);
                return collect(p, viaShizuku);
            }
            Process p = new ProcessBuilder("su", "-c", command).start();
            return collect(p, false);
        } catch (Throwable t) {
            String msg = t.getClass().getSimpleName()
                    + (t.getMessage() == null ? "" : ": " + t.getMessage());
            return new Result(-1, "", msg, viaShizuku);
        }
    }

    private static Result collect(Process p, boolean viaShizuku) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ByteArrayOutputStream err = new ByteArrayOutputStream();
            Thread tOut = pump(p.getInputStream(), out);
            Thread tErr = pump(p.getErrorStream(), err);
            boolean done = p.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!done) {
                p.destroy();
                return new Result(-2, "", "timeout", viaShizuku);
            }
            tOut.join(1000);
            tErr.join(1000);
            return new Result(p.exitValue(),
                    new String(out.toByteArray(), StandardCharsets.UTF_8),
                    new String(err.toByteArray(), StandardCharsets.UTF_8),
                    viaShizuku);
        } catch (Exception e) {
            return new Result(-1, "", e.toString(), viaShizuku);
        }
    }

    private static Thread pump(InputStream in, ByteArrayOutputStream out) {
        Thread t = new Thread(() -> {
            byte[] buf = new byte[4096];
            try {
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                }
            } catch (Exception ignored) {
            }
        });
        t.setDaemon(true);
        t.start();
        return t;
    }
}
