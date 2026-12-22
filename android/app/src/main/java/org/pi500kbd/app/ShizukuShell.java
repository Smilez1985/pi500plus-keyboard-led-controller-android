package org.pi500kbd.app;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.IBinder;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

import rikka.shizuku.Shizuku;

/**
 * Root shell access through a Shizuku UserService (preferred) or Magisk su (fallback).
 *
 * Shizuku on this device runs as root (u:r:magisk:s0); the UserService it starts
 * therefore executes commands as uid 0. Shizuku.newProcess is private in API 13.1.5,
 * so the documented UserService path is used instead.
 */
public final class ShizukuShell {

    public static final int REQUEST_CODE = 4001;
    private static final long TIMEOUT_SECONDS = 20;
    private static final long BIND_WAIT_MS = 4000;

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

    private static IUserService service;
    private static Shizuku.UserServiceArgs userServiceArgs;
    private static boolean bound;

    private static final ServiceConnection CONNECTION = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            synchronized (ShizukuShell.class) {
                service = IUserService.Stub.asInterface(binder);
            }
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            synchronized (ShizukuShell.class) {
                service = null;
            }
        }
    };

    private ShizukuShell() {
    }

    public static void init(Context context) {
        Context app = context.getApplicationContext();
        UsbHid.init(app);
        userServiceArgs = new Shizuku.UserServiceArgs(
                new ComponentName(app.getPackageName(), UserService.class.getName()))
                .daemon(false)
                .processNameSuffix("service")
                .debuggable(false)
                .version(1);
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
            // Shizuku not running or too old -- the status page shows that honestly.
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

    private static void bindIfNeeded() {
        if (service != null || userServiceArgs == null) {
            return;
        }
        try {
            Shizuku.bindUserService(userServiceArgs, CONNECTION);
            bound = true;
        } catch (Throwable ignored) {
            // fallback below
        }
    }

    private static IUserService awaitService(long waitMs) {
        long deadline = System.currentTimeMillis() + waitMs;
        while (System.currentTimeMillis() < deadline) {
            synchronized (ShizukuShell.class) {
                if (service != null) {
                    return service;
                }
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                break;
            }
        }
        synchronized (ShizukuShell.class) {
            return service;
        }
    }

    /** Runs a shell command. Uses the Shizuku UserService when permitted, otherwise Magisk su. */
    public static Result exec(String command) {
        if (isShizukuAvailable() && hasPermission()) {
            try {
                bindIfNeeded();
                IUserService s = awaitService(BIND_WAIT_MS);
                if (s != null) {
                    String raw = s.exec(command);
                    return parseShizuku(raw);
                }
            } catch (Throwable ignored) {
                // fall through to su
            }
        }
        try {
            Process p = new ProcessBuilder("su", "-c", command).start();
            return collect(p, false);
        } catch (Throwable t) {
            String msg = t.getClass().getSimpleName()
                    + (t.getMessage() == null ? "" : ": " + t.getMessage());
            return new Result(-1, "", msg, false);
        }
    }

    /** Opens a /dev/hidraw* node inside the root-side UserService. Returns the fd or <0. */
    public static int hidOpen(String path) {
        if (!isShizukuAvailable() || !hasPermission()) {
            return -1;
        }
        try {
            bindIfNeeded();
            IUserService s = awaitService(BIND_WAIT_MS);
            if (s != null) {
                return s.hidOpen(path);
            }
        } catch (Throwable ignored) {
        }
        return -1;
    }

    /** Sends one 33-byte report (0x00 + 32) and reads one 32-byte reply; null on failure. */
    public static byte[] hidExchange(byte[] report) {
        if (!isShizukuAvailable() || !hasPermission()) {
            return null;
        }
        try {
            IUserService s = awaitService(500);
            if (s != null) {
                return s.hidExchange(report);
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static void hidClose() {
        try {
            IUserService s = awaitService(500);
            if (s != null) {
                s.hidClose();
            }
        } catch (Throwable ignored) {
        }
    }

    public static int inputOpen(String path) {
        try {
            IUserService s = awaitService(500);
            return s != null ? s.inputOpen(path) : -1;
        } catch (Throwable t) {
            return -1;
        }
    }

    public static long inputRead(String path, int timeoutMs) {
        try {
            IUserService s = awaitService(200);
            return s != null ? s.inputRead(path, timeoutMs) : -2;
        } catch (Throwable t) {
            return -2;
        }
    }

    public static void inputClose(String path) {
        try {
            IUserService s = awaitService(200);
            if (s != null) {
                s.inputClose(path);
            }
        } catch (Throwable ignored) {
        }
    }

    private static Result parseShizuku(String raw) {
        if (raw == null) {
            return new Result(-1, "", "leere Antwort", true);
        }
        int nl = raw.indexOf('\n');
        String head = nl < 0 ? raw : raw.substring(0, nl);
        String body = nl < 0 ? "" : raw.substring(nl + 1);
        int code = -1;
        if (head.startsWith("exit=")) {
            try {
                code = Integer.parseInt(head.substring(5).trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return new Result(code, body, "", true);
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
