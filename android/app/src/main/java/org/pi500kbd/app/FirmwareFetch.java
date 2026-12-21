package org.pi500kbd.app;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/**
 * 5.4a: fetches a UF2 into the app cache and verifies size and sha256 against the
 * manifest. A mismatch deletes the file and throws — nothing unverified reaches flash.
 */
public final class FirmwareFetch {

    public interface Progress {
        void onProgress(int percent);
    }

    public static final class FetchException extends Exception {
        public FetchException(String message) {
            super(message);
        }
    }

    private FirmwareFetch() {
    }

    public static String sha256Hex(byte[] data) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] d = md.digest(data);
        StringBuilder sb = new StringBuilder();
        for (byte b : d) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    public static String sha256Hex(File f) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        java.io.FileInputStream in = new java.io.FileInputStream(f);
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) {
            md.update(buf, 0, n);
        }
        in.close();
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    private static void downloadOne(String url, File tmp, Progress p) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.connect();
        if (conn.getResponseCode() != 200) {
            throw new FetchException("HTTP " + conn.getResponseCode());
        }
        long total = conn.getContentLengthLong();
        long read = 0;
        InputStream in = conn.getInputStream();
        FileOutputStream fos = new FileOutputStream(tmp);
        byte[] buf = new byte[16384];
        int n;
        int lastPct = -1;
        while ((n = in.read(buf)) > 0) {
            fos.write(buf, 0, n);
            read += n;
            if (p != null && total > 0) {
                int pct = (int) (read * 100 / total);
                if (pct != lastPct) {
                    lastPct = pct;
                    p.onProgress(pct);
                }
            }
        }
        fos.close();
        in.close();
        conn.disconnect();
    }

    /** Returns a verified file from the cache (downloads if needed). */
    public static File fetch(Context ctx, FirmwareManifest.FileRef ref, String layout, Progress p)
            throws Exception {
        File dir = new File(ctx.getCacheDir(), "firmware");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        File out = new File(dir, layout + "-" + ref.sha256 + ".uf2");
        if (out.exists() && out.length() == ref.size) {
            try {
                if (sha256Hex(out).equalsIgnoreCase(ref.sha256)) {
                    if (p != null) {
                        p.onProgress(100);
                    }
                    return out;
                }
            } catch (Exception ignored) {
            }
            //noinspection ResultOfMethodCallIgnored
            out.delete();
        }
        File tmp = new File(dir, out.getName() + ".part");
        // Try primary URL, then the mirror; each twice (DNS/network blips are common).
        java.util.List<String> urls = new java.util.ArrayList<>();
        urls.add(ref.url);
        if (ref.mirror != null && !ref.mirror.isEmpty()) {
            urls.add(ref.mirror);
        }
        Exception lastError = null;
        boolean done = false;
        for (String u : urls) {
            for (int attempt = 0; attempt < 2 && !done; attempt++) {
                try {
                    downloadOne(u, tmp, p);
                    done = true;
                } catch (Exception e) {
                    lastError = e;
                    //noinspection ResultOfMethodCallIgnored
                    tmp.delete();
                    try {
                        Thread.sleep(800);
                    } catch (InterruptedException ignored) {
                    }
                }
            }
            if (done) {
                break;
            }
        }
        if (!done) {
            throw lastError == null ? new FetchException("Download fehlgeschlagen") : lastError;
        }
        long read = tmp.length();
        if (read != ref.size) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            throw new FetchException("Größe " + read + " ≠ " + ref.size);
        }
        String sha = sha256Hex(tmp);
        if (!sha.equalsIgnoreCase(ref.sha256)) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            throw new FetchException("sha256 " + sha + " ≠ " + ref.sha256);
        }
        if (!tmp.renameTo(out)) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            throw new FetchException("Umbenennen fehlgeschlagen");
        }
        return out;
    }
}
