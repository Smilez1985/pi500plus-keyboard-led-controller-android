package org.pi500kbd.app;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Firmware manifest (5.1-5.3): parsing, version comparison and the requires chain.
 * Pure logic, no Android dependencies besides org.json — unit-tested.
 */
public final class FirmwareManifest {

    public static final class FileRef {
        public final String url;
        public final long size;
        public final String sha256;
        public final String mirror;

        FileRef(String url, long size, String sha256, String mirror) {
            this.url = url;
            this.size = size;
            this.sha256 = sha256;
            this.mirror = mirror;
        }
    }

    public static final class Release {
        public final String version;
        public final List<String> requires;
        public final Map<String, FileRef> files;

        Release(String version, List<String> requires, Map<String, FileRef> files) {
            this.version = version;
            this.requires = requires;
            this.files = files;
        }
    }

    public final String latest;
    /** Version offered for installing; normally the newest, can differ if it has known issues. */
    public final String recommended;
    public final Map<String, Release> releases;

    private FirmwareManifest(String latest, String recommended, Map<String, Release> releases) {
        this.latest = latest;
        this.recommended = recommended == null || recommended.isEmpty() ? latest : recommended;
        this.releases = releases;
    }

    public FirmwareManifest withRecommended(String version) {
        return new FirmwareManifest(latest, version, releases);
    }

    public static FirmwareManifest parse(String json) throws Exception {
        JSONObject root = new JSONObject(json);
        String latest = root.getString("latest");
        String recommended = root.optString("recommended", latest);
        Map<String, Release> map = new HashMap<>();
        JSONArray arr = root.getJSONArray("releases");
        for (int i = 0; i < arr.length(); i++) {
            JSONObject r = arr.getJSONObject(i);
            String version = r.getString("version");
            List<String> req = new ArrayList<>();
            JSONArray ra = r.optJSONArray("requires");
            if (ra != null) {
                for (int k = 0; k < ra.length(); k++) {
                    req.add(ra.getString(k));
                }
            }
            Map<String, FileRef> files = new HashMap<>();
            JSONObject f = r.getJSONObject("files");
            for (java.util.Iterator<String> it = f.keys(); it.hasNext(); ) {
                String layout = it.next();
                JSONObject o = f.getJSONObject(layout);
                files.put(layout, new FileRef(o.getString("url"), o.getLong("size"),
                        o.getString("sha256"), o.optString("mirror", "")));
            }
            map.put(version, new Release(version, req, files));
        }
        return new FirmwareManifest(latest, recommended, map);
    }

    /** Version compare: "1.20" > "1.11"; returns negative/0/positive. */
    public static int compareVersions(String a, String b) {
        String[] x = a.replaceAll("[^0-9.]", "").split("\\.");
        String[] y = b.replaceAll("[^0-9.]", "").split("\\.");
        int n = Math.max(x.length, y.length);
        for (int i = 0; i < n; i++) {
            int xi = i < x.length && !x[i].isEmpty() ? Integer.parseInt(x[i]) : 0;
            int yi = i < y.length && !y[i].isEmpty() ? Integer.parseInt(y[i]) : 0;
            if (xi != yi) {
                return xi < yi ? -1 : 1;
            }
        }
        return 0;
    }

    public enum State { UP_TO_DATE, UPDATE_AVAILABLE, NO_CONNECTION, UNKNOWN }

    /** Compares the installed version with the latest release of this manifest. */
    public State evaluate(String installed, boolean online) {
        if (!online) {
            return State.NO_CONNECTION;
        }
        if (installed == null || installed.isEmpty() || latest == null) {
            return State.UNKNOWN;
        }
        return compareVersions(installed, recommended) >= 0 ? State.UP_TO_DATE : State.UPDATE_AVAILABLE;
    }

    public static final class Step {
        public final String version;
        public final FileRef file;

        Step(String version, FileRef file) {
            this.version = version;
            this.file = file;
        }
    }

    /**
     * Ordered steps from installed to latest, honouring "requires" (recursive).
     * Returns null if a required intermediate release is missing or a cycle exists.
     */
    public List<Step> plan(String installed, String layout) {
        List<Step> out = new ArrayList<>();
        if (compareVersions(installed, latest) >= 0) {
            return out;
        }
        List<String> order = new ArrayList<>();
        Set<String> visiting = new HashSet<>();
        if (!resolve(latest, installed, layout, order, visiting)) {
            return null;
        }
        for (String v : order) {
            Release r = releases.get(v);
            out.add(new Step(v, r.files.get(layout)));
        }
        return out;
    }

    private boolean resolve(String version, String installed, String layout,
                            List<String> order, Set<String> visiting) {
        Release r = releases.get(version);
        if (r == null || r.files.get(layout) == null) {
            return false;
        }
        if (compareVersions(version, installed) <= 0) {
            return true;              // already at or above this step
        }
        if (!visiting.add(version)) {
            return false;             // cycle
        }
        for (String req : r.requires) {
            if (!resolve(req, installed, layout, order, visiting)) {
                return false;
            }
        }
        visiting.remove(version);
        if (!order.contains(version)) {
            order.add(version);
        }
        return true;
    }
}
