package org.pi500kbd.app;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Light presets: one JSON file per user preset in the app's files dir; built-in presets
 * ship as assets (presets/*.json) and cannot be overwritten. The same file format is
 * used for export and import (Storage Access Framework).
 *
 * Format: {"format":"pi500kbd-preset","version":1,"name":"...",
 *          "hsv":[h,s,v, ...],           255 values (85 LEDs, HSV 0..255)
 *          "press":[[idx,h,s,v], ...]}   optional press colours
 */
public final class PatternStore {

    public static final String FORMAT = "pi500kbd-preset";
    private final File dir;
    private final android.content.res.AssetManager assets;

    public PatternStore(Context context) {
        dir = new File(context.getFilesDir(), "presets");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        assets = context.getApplicationContext().getAssets();
    }

    /** Built-in preset names (from assets/presets). */
    public List<String> builtins() {
        List<String> names = new ArrayList<>();
        try {
            String[] list = assets.list("presets");
            if (list != null) {
                for (String n : list) {
                    if (n.endsWith(".json")) {
                        names.add(n.substring(0, n.length() - 5));
                    }
                }
            }
        } catch (Exception ignored) {
        }
        Collections.sort(names);
        return names;
    }

    /** User presets only (files in the app's presets dir). */
    public List<String> listUser() {
        List<String> names = new ArrayList<>();
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                String n = f.getName();
                if (n.endsWith(".json")) {
                    names.add(n.substring(0, n.length() - 5));
                }
            }
        }
        Collections.sort(names);
        return names;
    }

    /** All presets: built-ins first (sorted), then user presets (sorted). */
    public List<String> list() {
        List<String> all = new ArrayList<>();
        List<String> b = builtins();
        List<String> u = listUser();
        // a user file with the same name wins over the built-in of that name
        for (String n : b) {
            if (!u.contains(n)) {
                all.add(n);
            }
        }
        all.addAll(u);
        return all;
    }

    /** True when the name is a shipped preset the user has not copied/replaced. */
    public boolean isBuiltin(String name) {
        String clean = sanitize(name);
        if (new File(dir, clean + ".json").exists()) {
            return false;
        }
        return builtins().contains(clean);
    }

    public boolean save(String name, int[] hsv) {
        return save(name, hsv, null);
    }

    /** Saves a user preset; refuses built-in names (they must not be overwritten). */
    public boolean save(String name, int[] hsv, Map<Integer, int[]> press) {
        String clean = sanitize(name);
        if (isBuiltin(clean)) {
            return false;
        }
        try (FileOutputStream out = new FileOutputStream(new File(dir, clean + ".json"))) {
            out.write(toJson(clean, hsv, press).getBytes(StandardCharsets.UTF_8));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private String readPresetText(String name) {
        String clean = sanitize(name);
        File f = new File(dir, clean + ".json");
        if (f.exists()) {
            try (FileInputStream in = new FileInputStream(f)) {
                return readAll(in);
            } catch (Exception ignored) {
            }
        }
        try (InputStream in = assets.open("presets/" + clean + ".json")) {
            return readAll(in);
        } catch (Exception e) {
            return null;
        }
    }

    public int[] load(String name) {
        String text = readPresetText(name);
        return text == null ? null : parse(text);
    }

    /** Press colours stored in the preset (idx -> {h,s,v}); empty map when none. */
    public Map<Integer, int[]> loadPress(String name) {
        String text = readPresetText(name);
        Map<Integer, int[]> out = new java.util.HashMap<>();
        if (text != null) {
            parsePressInto(text, out);
        }
        return out;
    }

    public boolean export(String name, OutputStream os) {
        String text = readPresetText(name);
        if (text == null) {
            return false;
        }
        try {
            os.write(text.getBytes(StandardCharsets.UTF_8));
            os.flush();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Parses an imported file, stores it under its own name and returns that name (null on error). */
    public String importFrom(InputStream is, String fallbackName) {
        try {
            String text = readAll(is);
            int[] hsv = parse(text);
            if (hsv == null) {
                return null;
            }
            Map<Integer, int[]> press = new java.util.HashMap<>();
            parsePressInto(text, press);
            String name = fallbackName;
            try {
                String n = new JSONObject(text).optString("name", "");
                if (n != null && !n.trim().isEmpty()) {
                    name = n.trim();
                }
            } catch (Exception ignored) {
            }
            if (name == null || name.trim().isEmpty()) {
                name = "Imported";
            }
            name = sanitize(name);
            if (isBuiltin(name)) {
                name = sanitize(name + " (eigen)");
            }
            return save(name, hsv, press) ? name : null;
        } catch (Exception e) {
            return null;
        }
    }

    public static String toJson(String name, int[] hsv) throws Exception {
        return toJson(name, hsv, null);
    }

    public static String toJson(String name, int[] hsv, Map<Integer, int[]> press) throws Exception {
        JSONObject root = new JSONObject();
        root.put("format", FORMAT);
        root.put("version", 1);
        root.put("name", name);
        JSONArray arr = new JSONArray();
        for (int v : hsv) {
            arr.put(v);
        }
        root.put("hsv", arr);
        if (press != null && !press.isEmpty()) {
            JSONArray pa = new JSONArray();
            List<Integer> keys = new ArrayList<>(press.keySet());
            Collections.sort(keys);
            for (int idx : keys) {
                int[] c = press.get(idx);
                if (c == null || c.length < 3) {
                    continue;
                }
                JSONArray e = new JSONArray();
                e.put(idx);
                e.put(c[0]);
                e.put(c[1]);
                e.put(c[2]);
                pa.put(e);
            }
            root.put("press", pa);
        }
        return root.toString();
    }

    public static int[] parse(String text) {
        try {
            JSONObject root = new JSONObject(text);
            if (!FORMAT.equals(root.optString("format"))) {
                return null;
            }
            JSONArray arr = root.optJSONArray("hsv");
            if (arr == null || arr.length() < 3) {
                return null;
            }
            int[] out = new int[arr.length()];
            for (int i = 0; i < arr.length(); i++) {
                out[i] = arr.getInt(i);
            }
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    /** Reads the optional "press" array into the given map. */
    public static void parsePressInto(String text, Map<Integer, int[]> out) {
        try {
            JSONObject root = new JSONObject(text);
            JSONArray pa = root.optJSONArray("press");
            if (pa == null || out == null) {
                return;
            }
            for (int i = 0; i < pa.length(); i++) {
                JSONArray e = pa.getJSONArray(i);
                if (e.length() >= 4) {
                    out.put(e.getInt(0), new int[]{e.getInt(1), e.getInt(2), e.getInt(3)});
                }
            }
        } catch (Exception ignored) {
        }
    }

    public static String sanitize(String name) {
        String s = name == null ? "" : name.trim();
        s = s.replaceAll("[^A-Za-z0-9 _-]", "_");
        if (s.isEmpty()) {
            s = "Preset";
        }
        return s.length() > 60 ? s.substring(0, 60) : s;
    }

    private static String readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}
