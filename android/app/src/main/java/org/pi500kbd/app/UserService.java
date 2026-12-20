package org.pi500kbd.app;

import android.content.Context;
import android.os.RemoteException;
import android.os.SystemClock;
import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;
import android.system.StructPollfd;

import androidx.annotation.Keep;

import java.io.ByteArrayOutputStream;
import java.io.FileDescriptor;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Root-side helper started by Shizuku as a UserService.
 * Runs in the Shizuku server (which is root on this device), so commands run as uid 0
 * and /dev/hidraw* can be opened.
 */
public class UserService extends IUserService.Stub {

    private static final long TIMEOUT_SECONDS = 20;

    private FileDescriptor hidFd;
    private final Map<String, FileDescriptor> inputFds = new HashMap<>();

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
            hidFd = Os.open(path, OsConstants.O_RDWR | OsConstants.O_NONBLOCK, 0);
            return 0;
        } catch (Throwable t) {
            hidFd = null;
            return -1;
        }
    }

    @Override
    public byte[] hidExchange(byte[] report) {
        if (hidFd == null || report == null) {
            return null;
        }
        try {
            // Drop stale replies that may be queued (another process or an earlier unmatched read).
            byte[] drain = new byte[64];
            while (true) {
                try {
                    int d = Os.read(hidFd, drain, 0, drain.length);
                    if (d <= 0) {
                        break;
                    }
                } catch (ErrnoException e) {
                    break;
                }
            }
            Os.write(hidFd, report, 0, report.length);
            byte[] buf = new byte[32];
            long deadline = SystemClock.elapsedRealtime() + 400;
            while (SystemClock.elapsedRealtime() < deadline) {
                try {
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
                    if (e.errno != OsConstants.EAGAIN) {
                        return null;
                    }
                }
                try {
                    Thread.sleep(5);
                } catch (InterruptedException ignored) {
                    return null;
                }
            }
            return null;
        } catch (Throwable t) {
            return null;
        }
    }

    @Override
    public int inputOpen(String path) {
        try {
            FileDescriptor fd = Os.open(path, OsConstants.O_RDONLY | OsConstants.O_NONBLOCK, 0);
            FileDescriptor old = inputFds.put(path, fd);
            if (old != null) {
                try {
                    Os.close(old);
                } catch (Throwable ignored) {
                }
            }
            return 0;
        } catch (Throwable t) {
            return -1;
        }
    }

    @Override
    public long inputRead(String path, int timeoutMs) {
        FileDescriptor fd;
        synchronized (inputFds) {
            fd = inputFds.get(path);
        }
        if (fd == null) {
            return -2;
        }
        byte[] buf = new byte[24];   // struct input_event on 64-bit: 16 timeval + u16 type + u16 code + s32 value
        long deadline = SystemClock.elapsedRealtime() + timeoutMs;
        while (true) {
            // wait without busy polling: poll() returns the moment an event arrives
            int left = (int) Math.max(1, deadline - SystemClock.elapsedRealtime());
            try {
                StructPollfd fds = new StructPollfd();
                fds.fd = fd;
                fds.events = (short) OsConstants.POLLIN;
                int pr = Os.poll(new StructPollfd[]{fds}, left);
                if (pr == 0) {
                    return -1;
                }
                if (pr < 0) {
                    return -2;
                }
            } catch (Throwable t) {
                return -2;
            }
            try {
                int n = Os.read(fd, buf, 0, 24);
                if (n == 24) {
                    int type = (buf[16] & 0xFF) | ((buf[17] & 0xFF) << 8);
                    int code = (buf[18] & 0xFF) | ((buf[19] & 0xFF) << 8);
                    int value = (buf[20] & 0xFF) | ((buf[21] & 0xFF) << 8)
                            | ((buf[22] & 0xFF) << 16) | ((buf[23] & 0xFF) << 24);
                    return ((long) type << 32) | ((long) code << 16) | (value & 0xFFFF);
                }
                return -2;
            } catch (ErrnoException e) {
                if (e.errno != OsConstants.EAGAIN) {
                    return -2;
                }
            } catch (Throwable t) {
                return -2;
            }
            if (SystemClock.elapsedRealtime() >= deadline) {
                return -1;
            }
        }
    }

    @Override
    public void inputClose(String path) {
        FileDescriptor fd;
        synchronized (inputFds) {
            fd = inputFds.remove(path);
        }
        if (fd != null) {
            try {
                Os.close(fd);
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public void hidClose() {
        closeHid();
    }

    private void closeHid() {
        if (hidFd != null) {
            try {
                Os.close(hidFd);
            } catch (Throwable ignored) {
            }
            hidFd = null;
        }
    }
}
