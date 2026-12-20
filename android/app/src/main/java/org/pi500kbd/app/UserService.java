package org.pi500kbd.app;

import android.content.Context;
import android.os.RemoteException;
import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;

import androidx.annotation.Keep;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/**
 * Root-side helper started by Shizuku as a UserService.
 * Runs in the Shizuku server (which is root on this device), so commands run as uid 0
 * and /dev/hidraw* can be opened.
 */
public class UserService extends IUserService.Stub {

    private static final long TIMEOUT_SECONDS = 20;

    private int hidFd = -1;

    @Keep
    public UserService() {
    }

    @Keep
    public UserService(Context context) {
    }

    @Override
    public void destroy() {
        closeHid();
        System.exit(0);
    }

    @Override
    public int getUid() {
        return android.os.Process.myUid();
    }

    @Override
    public String exec(String command) throws RemoteException {
        try {
            Process p = new ProcessBuilder("/system/bin/sh", "-c", command)
                    .redirectErrorStream(true)
                    .start();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Thread reader = new Thread(() -> {
                byte[] buf = new byte[4096];
                try (InputStream in = p.getInputStream()) {
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                    }
                } catch (Exception ignored) {
                }
            });
            reader.setDaemon(true);
            reader.start();
            boolean done = p.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!done) {
                p.destroy();
                return "exit=-2\n" + new String(out.toByteArray(), StandardCharsets.UTF_8)
                        + "\ntimeout";
            }
            reader.join(1000);
            return "exit=" + p.exitValue() + "\n"
                    + new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "exit=-1\n" + e;
        }
    }

    @Override
    public int hidOpen(String path) {
        closeHid();
        try {
            hidFd = Os.open(path, OsConstants.O_RDWR, 0);
            return hidFd;
        } catch (Throwable t) {
            hidFd = -1;
            return -1;
        }
    }

    @Override
    public byte[] hidExchange(byte[] report) {
        if (hidFd < 0 || report == null) {
            return null;
        }
        try {
            Os.write(hidFd, report, 0, report.length);
            byte[] buf = new byte[32];
            int n = Os.read(hidFd, buf, 0, 32);
            if (n <= 0) {
                return null;
            }
            if (n == 32) {
                return buf;
            }
            byte[] out = new byte[n];
            System.arraycopy(buf, 0, out, 0, n);
            return out;
        } catch (ErrnoException e) {
            return null;
        } catch (Throwable t) {
            return null;
        }
    }

    @Override
    public void hidClose() {
        closeHid();
    }

    private void closeHid() {
        if (hidFd >= 0) {
            try {
                Os.close(hidFd);
            } catch (Throwable ignored) {
            }
            hidFd = -1;
        }
    }
}
