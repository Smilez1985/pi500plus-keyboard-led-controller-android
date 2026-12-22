#!/usr/bin/env python3
"""8.9: lokale Java-Kompilierpruefung -- javac gegen android.jar, die Gradle-Caches
und selbst erzeugte R-Stubs. Faengt Compile-Fehler, bevor GitHub Actions sie sieht.

Die APK baut weiter nur GitHub Actions (aapt2 ist x86_64, die Sandbox aarch64).
Hier wird nur javac ueber alle Hauptquellen laufen gelassen.

Exitcode 0 = uebersetzt sauber, 1 = Fehler, 2 = Voraussetzungen fehlen.
"""
import os
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile

REPO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
APP = os.path.join(REPO, "android", "app", "src", "main")
ANDROID_JAR = "/opt/android-sdk/platforms/android-35/android.jar"
GRADLE_CACHE = os.path.expanduser("~/.gradle/caches/modules-2/files-2.1")


def r_java(package, types):
    """types: dict type -> set(names)."""
    lines = ["package %s;" % package, "public final class R {"]
    for typ in sorted(types):
        lines.append("  public static final class %s {" % typ)
        for name in sorted(types[typ]):
            lines.append("    public static final int %s = 0;" % name.replace(".", "_"))
        lines.append("  }")
    lines.append("}")
    return "\n".join(lines) + "\n"


def parse_res(res_dir, out_types):
    for root, _dirs, files in os.walk(res_dir):
        kind = os.path.basename(root)
        for fn in files:
            path = os.path.join(root, fn)
            if fn.endswith(".xml"):
                text = open(path, encoding="utf-8", errors="replace").read()
                for m in re.finditer(r'@\+id/([A-Za-z0-9_]+)', text):
                    out_types.setdefault("id", set()).add(m.group(1))
                if kind.startswith("values"):
                    for m in re.finditer(r'<string\s+name="([^"]+)"', text):
                        out_types.setdefault("string", set()).add(m.group(1))
                    for m in re.finditer(r'<string-array\s+name="([^"]+)"', text):
                        out_types.setdefault("array", set()).add(m.group(1))
                    for m in re.finditer(r'<plurals\s+name="([^"]+)"', text):
                        out_types.setdefault("plurals", set()).add(m.group(1))
                    for m in re.finditer(r'<(color|dimen|bool|integer|style|attr)\s+name="([^"]+)"', text):
                        typ = m.group(1)
                        if typ == "attr":
                            typ = "attr"
                        out_types.setdefault(typ, set()).add(m.group(2))
                    for m in re.finditer(r'<item\s+type="([^"]+)"\s+name="([^"]+)"', text):
                        out_types.setdefault(m.group(1), set()).add(m.group(2))
                else:
                    base = fn[:-4]
                    out_types.setdefault(kind.split("-")[0], set()).add(base)
    return out_types


def material_r():
    types = {}
    for root, _dirs, files in os.walk(GRADLE_CACHE):
        for fn in files:
            if fn.endswith(".aar") and fn.startswith("material-"):
                path = os.path.join(root, fn)
                with zipfile.ZipFile(path) as z:
                    txt = z.read("R.txt").decode("utf-8", "replace")
                for line in txt.splitlines():
                    parts = line.split()
                    if len(parts) >= 3 and parts[0] == "int":
                        types.setdefault(parts[1], set()).add(parts[2])
                return types
    return types


AIDL_STUB = """package org.pi500kbd.app;
public interface IUserService extends android.os.IInterface {
    String exec(String command) throws android.os.RemoteException;
    int getUid() throws android.os.RemoteException;
    int hidOpen(String path) throws android.os.RemoteException;
    byte[] hidExchange(byte[] report) throws android.os.RemoteException;
    void hidClose() throws android.os.RemoteException;
    int inputOpen(String path) throws android.os.RemoteException;
    long inputRead(String path, int timeoutMs) throws android.os.RemoteException;
    void inputClose(String path) throws android.os.RemoteException;
    void destroy() throws android.os.RemoteException;
    abstract class Stub extends android.os.Binder implements IUserService {
        public static IUserService asInterface(android.os.IBinder b) { return null; }
        public android.os.IBinder asBinder() { return this; }
    }
}
"""


def main():
    if not os.path.isfile(ANDROID_JAR):
        print("FEHLER: android.jar fehlt: %s" % ANDROID_JAR)
        return 2
    if not os.path.isdir(GRADLE_CACHE):
        print("FEHLER: Gradle-Cache fehlt: %s" % GRADLE_CACHE)
        return 2
    javac = shutil.which("javac")
    if not javac:
        print("FEHLER: javac nicht gefunden")
        return 2
    tmp = tempfile.mkdtemp(prefix="javac-pruef-")
    try:
        jars = [ANDROID_JAR]
        n_aar = 0
        # Shizuku-API ist (noch) nicht im Gradle-Cache: einmal nachladen und merken
        shizuku_jar = None
        for root, _dirs, files in os.walk(GRADLE_CACHE):
            for fn in files:
                if "shizuku" in root and fn.endswith(".aar"):
                    with zipfile.ZipFile(os.path.join(root, fn)) as z:
                        dest = os.path.join(tmp, "shizuku")
                        os.makedirs(dest, exist_ok=True)
                        z.extract("classes.jar", dest)
                        shizuku_jar = os.path.join(dest, "classes.jar")
        if shizuku_jar is None:
            cache = os.path.expanduser("~/.cache/javac-pruef/shizuku-api-13.1.5.aar")
            if not os.path.isfile(cache):
                import urllib.request
                os.makedirs(os.path.dirname(cache), exist_ok=True)
                url = ("https://repo1.maven.org/maven2/dev/rikka/shizuku/api/13.1.5/"
                       "api-13.1.5.aar")
                try:
                    urllib.request.urlretrieve(url, cache)
                except Exception as e:  # noqa: BLE001
                    print("FEHLER: Shizuku-API nicht ladbar: %s" % e)
                    return 2
            with zipfile.ZipFile(cache) as z:
                dest = os.path.join(tmp, "shizuku")
                os.makedirs(dest, exist_ok=True)
                z.extract("classes.jar", dest)
                shizuku_jar = os.path.join(dest, "classes.jar")
        jars.append(shizuku_jar)
        for root, _dirs, files in os.walk(GRADLE_CACHE):
            for fn in files:
                path = os.path.join(root, fn)
                if fn.endswith(".jar") and not fn.endswith(("-sources.jar", "-javadoc.jar")):
                    if not fn.startswith(("gradle-", "kotlin-")):
                        jars.append(path)
                elif fn.endswith(".aar"):
                    try:
                        with zipfile.ZipFile(path) as z:
                            if "classes.jar" in z.namelist():
                                dest = os.path.join(tmp, "aar%d" % n_aar)
                                os.makedirs(dest, exist_ok=True)
                                z.extract("classes.jar", dest)
                                jars.append(os.path.join(dest, "classes.jar"))
                                n_aar += 1
                    except zipfile.BadZipFile:
                        pass
        src = os.path.join(tmp, "src")
        os.makedirs(src)
        app_types = parse_res(os.path.join(APP, "res"), {})
        pkg_dir = os.path.join(src, "org", "pi500kbd", "app")
        os.makedirs(pkg_dir)
        open(os.path.join(pkg_dir, "R.java"), "w").write(r_java("org.pi500kbd.app", app_types))
        open(os.path.join(pkg_dir, "IUserService.java"), "w").write(AIDL_STUB)
        # AGP generates BuildConfig (buildFeatures.buildConfig = true); a debug stub for javac
        open(os.path.join(pkg_dir, "BuildConfig.java"), "w").write(
            "package org.pi500kbd.app;\npublic final class BuildConfig {\n"
            "  public static final boolean DEBUG = false;\n}\n")
        mat_types = material_r()
        mat_dir = os.path.join(src, "com", "google", "android", "material")
        os.makedirs(mat_dir, exist_ok=True)
        open(os.path.join(mat_dir, "R.java"), "w").write(
            r_java("com.google.android.material", mat_types))
        sources = [os.path.join(src, "org", "pi500kbd", "app", "R.java"),
                   os.path.join(src, "org", "pi500kbd", "app", "IUserService.java"),
                   os.path.join(src, "org", "pi500kbd", "app", "BuildConfig.java"),
                   os.path.join(mat_dir, "R.java")]
        java_dir = os.path.join(APP, "java")
        for root, _dirs, files in os.walk(java_dir):
            for fn in files:
                if fn.endswith(".java"):
                    sources.append(os.path.join(root, fn))
        out = os.path.join(tmp, "out")
        os.makedirs(out)
        cmd = [javac, "-nowarn", "-proc:none", "-source", "17", "-target", "17",
               "-classpath", os.pathsep.join(jars), "-d", out] + sorted(sources)
        print("  javac: %d Quellen, %d Jars (%d AARs), %d R-Typen" % (
            len(sources), len(jars), n_aar, len(app_types)))
        res = subprocess.run(cmd, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
        out_text = res.stdout.strip()
        if res.returncode != 0:
            print(out_text)
            print("LOKALE JAVA-PRUEFUNG: FEHLER")
            return 1
        print("  ok    alle Hauptquellen uebersetzen (javac, 0 Fehler)")
        print("LOKALE JAVA-PRUEFUNG: GRUEN")
        return 0
    finally:
        shutil.rmtree(tmp, ignore_errors=True)


if __name__ == "__main__":
    sys.exit(main())
