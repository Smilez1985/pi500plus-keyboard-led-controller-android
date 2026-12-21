package org.pi500kbd.app;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.util.Log;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

import javax.net.ssl.SNIHostName;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;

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

    /** True when the OS refuses sockets/DNS for this app (restricted networking mode). */
    static boolean looksLikeNoNetworkPermission(Exception e) {
        String m = String.valueOf(e.getMessage());
        return m.contains("EPERM") || m.contains("Unable to resolve host") || m.contains("Permission denied");
    }

    private static void downloadOne(Context ctx, String url, File tmp, Progress p) throws Exception {
        Exception systemError;
        try {
            downloadWithSystemDns(url, tmp, p);
            return;
        } catch (Exception e) {
            systemError = e;
            Log.w("Pi500Kbd", "Download mit System-DNS fehlgeschlagen: " + e);
        }
        // System/DNS of the app failed (measured on the Pi 500+: app uid cannot resolve while
        // root can). Resolve with our own DNS query to the network's DNS servers and speak
        // HTTPS to the IP with SNI + Host header.
        URL u = new URL(url);
        String host = u.getHost();
        String ip = resolveOwnDns(ctx, host);
        if (ip == null) {
            if (looksLikeNoNetworkPermission(systemError)) {
                throw new FetchException("KEIN_NETZ: Eingeschränkter Netzwerkmodus");
            }
            throw systemError;
        }
        Log.i("Pi500Kbd", "eigener DNS: " + host + " -> " + ip);
        downloadWithSocket(ip, host, u.getFile(), tmp, p);
    }

    private static void downloadWithSystemDns(String url, File tmp, Progress p) throws Exception {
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

    /** Resolves host by asking the network's DNS servers directly (UDP 53, A record). */
    static String resolveOwnDns(Context ctx, String host) {
        List<String> servers = new ArrayList<>();
        try {
            ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null && cm.getActiveNetwork() != null) {
                LinkProperties lp = cm.getLinkProperties(cm.getActiveNetwork());
                if (lp != null) {
                    for (InetAddress a : lp.getDnsServers()) {
                        if (a.getHostAddress() != null && a.getHostAddress().contains(".")) {
                            servers.add(a.getHostAddress());
                        }
                    }
                }
            }
        } catch (Exception e) {
            Log.w("Pi500Kbd", "DNS-Server nicht lesbar: " + e);
        }
        if (servers.isEmpty()) {
            // public fallback resolvers; the network's own DNS servers (read above) come first
            servers.add("1.1.1.1");
            servers.add("9.9.9.9");
        }
        for (String srv : servers) {
            String ip = dnsQueryA(host, srv);
            if (ip != null) {
                return ip;
            }
        }
        return null;
    }

    static String dnsQueryA(String host, String server) {
        try {
            byte[] q = buildQuery(host);
            DatagramSocket s = new DatagramSocket();
            s.setSoTimeout(2500);
            s.send(new DatagramPacket(q, q.length, InetAddress.getByName(server), 53));
            byte[] resp = new byte[512];
            DatagramPacket rp = new DatagramPacket(resp, resp.length);
            s.receive(rp);
            s.close();
            int len = rp.getLength();
            if (len < 12) {
                return null;
            }
            int ancount = ((resp[6] & 0xFF) << 8) | (resp[7] & 0xFF);
            int pos = 12;
            pos = skipName(resp, pos) + 4;          // question
            for (int i = 0; i < ancount && pos + 10 < len; i++) {
                pos = skipName(resp, pos);
                int type = ((resp[pos] & 0xFF) << 8) | (resp[pos + 1] & 0xFF);
                int rdlen = ((resp[pos + 8] & 0xFF) << 8) | (resp[pos + 9] & 0xFF);
                pos += 10;
                if (type == 1 && rdlen == 4 && pos + 4 <= len) {
                    return (resp[pos] & 0xFF) + "." + (resp[pos + 1] & 0xFF) + "."
                            + (resp[pos + 2] & 0xFF) + "." + (resp[pos + 3] & 0xFF);
                }
                pos += rdlen;
            }
        } catch (Exception e) {
            Log.w("Pi500Kbd", "DNS-Abfrage an " + server + " fehlgeschlagen: " + e);
        }
        return null;
    }

    private static byte[] buildQuery(String host) {
        String[] parts = host.split("\\.");
        int size = 12 + 1 + host.length() + 1 + 4;
        byte[] q = new byte[size];
        q[5] = 1;                      // QDCOUNT = 1
        int p = 12;
        for (String part : parts) {
            q[p++] = (byte) part.length();
            for (int i = 0; i < part.length(); i++) {
                q[p++] = (byte) part.charAt(i);
            }
        }
        q[p++] = 0;
        q[p++] = 0;
        q[p++] = 1;                    // QTYPE A
        q[p++] = 0;
        q[p] = 1;                      // QCLASS IN
        return q;
    }

    private static int skipName(byte[] d, int pos) {
        while (pos < d.length) {
            int l = d[pos] & 0xFF;
            if (l == 0) {
                return pos + 1;
            }
            if ((l & 0xC0) == 0xC0) {
                return pos + 2;
            }
            pos += 1 + l;
        }
        return pos;
    }

    private static void downloadWithSocket(String ip, String host, String path, File tmp, Progress p)
            throws Exception {
        SSLContext sc = SSLContext.getInstance("TLS");
        sc.init(null, null, null);
        SSLSocket s = (SSLSocket) sc.getSocketFactory().createSocket();
        s.connect(new InetSocketAddress(ip, 443), 15000);
        SSLParameters sp = s.getSSLParameters();
        sp.setServerNames(java.util.Collections.singletonList(new SNIHostName(host)));
        s.setSSLParameters(sp);
        s.startHandshake();
        OutputStream o = s.getOutputStream();
        o.write(("GET " + path + " HTTP/1.1\r\nHost: " + host
                + "\r\nUser-Agent: pi500kbd\r\nAccept: */*\r\nConnection: close\r\n\r\n")
                .getBytes("US-ASCII"));
        o.flush();
        BufferedInputStream in = new BufferedInputStream(s.getInputStream());
        String status = readLine(in);
        if (status == null || !status.contains(" 200")) {
            s.close();
            throw new FetchException("HTTP " + status);
        }
        long total = -1;
        boolean chunked = false;
        String line;
        while ((line = readLine(in)) != null && !line.isEmpty()) {
            String low = line.toLowerCase();
            if (low.startsWith("content-length:")) {
                total = Long.parseLong(line.substring(15).trim());
            } else if (low.startsWith("transfer-encoding:") && low.contains("chunked")) {
                chunked = true;
            }
        }
        FileOutputStream fos = new FileOutputStream(tmp);
        long read = 0;
        int lastPct = -1;
        if (!chunked) {
            byte[] buf = new byte[16384];
            int n;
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
        } else {
            while (true) {
                String sizeLine = readLine(in);
                if (sizeLine == null) {
                    break;
                }
                int semi = sizeLine.indexOf(';');
                String hex = (semi >= 0 ? sizeLine.substring(0, semi) : sizeLine).trim();
                if (hex.isEmpty()) {
                    continue;
                }
                int chunk = Integer.parseInt(hex, 16);
                if (chunk == 0) {
                    break;
                }
                byte[] buf = new byte[chunk];
                int got = 0;
                while (got < chunk) {
                    int n = in.read(buf, got, chunk - got);
                    if (n < 0) {
                        break;
                    }
                    got += n;
                }
                fos.write(buf, 0, got);
                read += got;
                readLine(in);
            }
        }
        fos.close();
        s.close();
    }

    /**
     * A URL that is safe to put in single quotes of a root shell command: only
     * characters that occur in plain https URLs (no quote, no space, no backslash).
     */
    static boolean isSafeUrl(String u) {
        if (u == null || !(u.startsWith("https://") || u.startsWith("http://"))) {
            return false;
        }
        for (int i = 0; i < u.length(); i++) {
            char ch = u.charAt(i);
            boolean ok = (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z')
                    || (ch >= '0' && ch <= '9')
                    || ":/._-~?=&%+,;@[]!()*".indexOf(ch) >= 0;
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    /** Downloads via /system/bin/curl in the Shizuku root shell and copies into the cache. */
    private static void rootCurl(Context ctx, List<String> urls, File out) throws Exception {
        if (!ShizukuShell.isShizukuAvailable() || !ShizukuShell.hasPermission()) {
            throw new FetchException("kein Root-Dienst");
        }
        String tmp = "/data/local/tmp/pi500kbd-uf2.part";
        boolean ok = false;
        for (String u : urls) {
            if (!isSafeUrl(u)) {
                Log.w("Pi500Kbd", "URL mit unerlaubten Zeichen verworfen: " + u);
                continue;
            }
            ShizukuShell.Result r = ShizukuShell.exec(
                    "/system/bin/curl -fsSL --max-time 90 -o " + tmp + " '" + u + "'; echo rc=$?");
            if (r.combined().contains("rc=0")) {
                ok = true;
                break;
            }
        }
        if (!ok) {
            throw new FetchException("curl ohne Erfolg");
        }
        int uid = android.os.Process.myUid();
        ShizukuShell.Result mv = ShizukuShell.exec("cp " + tmp + " '" + out.getAbsolutePath()
                + "' && chown " + uid + ":" + uid + " '" + out.getAbsolutePath()
                + "' && chmod 600 '" + out.getAbsolutePath() + "' && rm -f " + tmp + "; echo rc=$?");
        if (!mv.combined().contains("rc=0")) {
            throw new FetchException("Kopie in den Cache fehlgeschlagen");
        }
    }

    private static String readLine(InputStream in) throws Exception {
        StringBuilder sb = new StringBuilder();
        int c;
        while ((c = in.read()) >= 0) {
            if (c == '\n') {
                break;
            }
            if (c != '\r') {
                sb.append((char) c);
            }
        }
        return c < 0 && sb.length() == 0 ? null : sb.toString();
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
                    downloadOne(ctx, u, tmp, p);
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
            // 3rd path: some devices block network for the app uid (restricted networking
            // mode); the Shizuku root shell is not blocked. Download with /system/bin/curl
            // there, then copy into the app cache and verify as usual.
            Log.w("Pi500Kbd", "App-Download blockiert, versuche Root-Helfer (curl)");
            try {
                rootCurl(ctx, urls, out);
                done = true;
            } catch (Exception e) {
                lastError = e;
            }
            if (!done) {
                throw lastError == null ? new FetchException("Download fehlgeschlagen") : lastError;
            }
        }
        // The root helper already wrote the final file (out); the app path uses tmp.
        File src = (tmp.exists() && tmp.length() > 0) ? tmp : out;
        long read = src.length();
        if (read != ref.size) {
            //noinspection ResultOfMethodCallIgnored
            src.delete();
            throw new FetchException("Größe " + read + " ≠ " + ref.size);
        }
        String sha = sha256Hex(src);
        if (!sha.equalsIgnoreCase(ref.sha256)) {
            //noinspection ResultOfMethodCallIgnored
            src.delete();
            throw new FetchException("sha256 " + sha + " ≠ " + ref.sha256);
        }
        if (src != out && !src.renameTo(out)) {
            //noinspection ResultOfMethodCallIgnored
            src.delete();
            throw new FetchException("Umbenennen fehlgeschlagen");
        }
        return out;
    }
}
