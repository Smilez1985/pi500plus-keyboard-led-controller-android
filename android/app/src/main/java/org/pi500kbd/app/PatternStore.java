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

/**
 * One JSON file per custom light preset in the app's files dir; the same file
 * format is used for export and import (Storage Access Framework).
 *
 * Format: {"format":"pi500kbd-preset","version":1,"name":"...","hsv":[h,s,v, ...]}
 * (255 values: HSV 0..255 for 85 LEDs).
 */
public final class PatternStore {

    public static final String FORMAT = "pi500kbd-preset";
    private final File dir;

    public PatternStore(Context context) {
        dir = new File(context.getFilesDir(), "presets");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
    }

    public List<String> list() {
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

    public boolean save(String name, int[] hsv) {
        String clean = sanitize(name);
        try (FileOutputStream out = new FileOutputStream(new File(dir, clean + ".json"))) {
            out.write(toJson(clean, hsv).getBytes(StandardCharsets.UTF_8));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public int[] load(String name) {
        File f = new File(dir, sanitize(name) + ".json");
        try (FileInputStream in = new FileInputStream(f)) {
            return parse(readAll(in));
        } catch (Exception e) {
            return null;
        }
    }

    public boolean export(String name, OutputStream os) {
        File f = new File(dir, sanitize(name) + ".json");
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) {
                os.write(buf, 0, n);
            }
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
            return save(name, hsv) ? name : null;
        } catch (Exception e) {
            return null;
        }
    }

    public static String toJson(String name, int[] hsv) throws Exception {
        JSONObject root = new JSONObject();
        root.put("format", FORMAT);
        root.put("version", 1);
        root.put("name", name);
        JSONArray arr = new JSONArray();
        for (int v : hsv) {
            arr.put(v);
        }
        root.put("hsv", arr);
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
