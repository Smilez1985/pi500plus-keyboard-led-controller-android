#!/usr/bin/env python3
"""Lokale Prüfungen für pi500plus-keyboard-led-controller-android.

Prüft, was ohne Android-SDK-Build lokal messbar ist:
  - alle XML-Dateien wohlgeformt
  - i18n-Parität: strings.xml (EN) und values-de/strings.xml haben dieselben Schlüssel
  - Launcher-Icons: jede Dichte vorhanden und exakt die richtige Kantenlänge,
    adaptive XML vorhanden, Hintergrundfarbe #0D0E12
  - keine Keystore-/Secret-Dateien im Repo
  - versionCode/versionName vorhanden
Exit 0 = alles grün, 1 = Befund(e).
"""
import re
import struct
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

REPO = Path(sys.argv[1]).resolve()
RES = REPO / "android/app/src/main/res"
APP = REPO / "android/app/src/main"
fails = []
checks = 0


def ok(name, cond, detail=""):
    global checks
    checks += 1
    if cond:
        print(f"  ok    {name}" + (f" ({detail})" if detail else ""))
    else:
        print(f"  FEHLER {name}" + (f" -- {detail}" if detail else ""))
        fails.append(name)


print("== XML wohlgeformt")
xmls = sorted(APP.rglob("*.xml"))
bad = []
for x in xmls:
    try:
        ET.parse(x)
    except Exception as e:  # noqa: BLE001
        bad.append(f"{x}: {e}")
ok("alle XML-Dateien", not bad, f"{len(xmls)} Dateien" if not bad else "; ".join(bad))

print("== String-Escapes (aapt2)")
esc_bad = []
for sf in RES.glob("values*/strings.xml"):
    txt = sf.read_text(encoding="utf-8")
    for m in re.finditer(r'<string name="([^"]+)">(.*?)</string>', txt, re.S):
        name, body = m.group(1), m.group(2)
        for i, ch in enumerate(body):
            if ch == "'" and (i == 0 or body[i - 1] != "\\"):
                esc_bad.append(f"{sf.name}:{name}: unescaped apostrophe")
            if ch == "\\":
                nxt = body[i + 1] if i + 1 < len(body) else ""
                if nxt == "u":
                    if not re.match(r"[0-9a-fA-F]{4}", body[i + 2:i + 6]):
                        esc_bad.append(f"{sf.name}:{name}: bad \\u escape")
                elif nxt not in ("n", "t", "r", "'", '"', "\\", "@", "?", " "):
                    esc_bad.append(f"{sf.name}:{name}: bad escape \\{nxt}")
ok("aapt2-Strings heil (Apostroph/Escapes)", not esc_bad, "; ".join(esc_bad[:4]) if esc_bad else "")

print("== i18n-Parität (EN <-> DE)")
en = ET.parse(RES / "values/strings.xml").getroot()
de = ET.parse(RES / "values-de/strings.xml").getroot()
en_keys = {e.get("name") for e in en.findall("string")}
de_keys = {e.get("name") for e in de.findall("string")}
only_en = sorted(en_keys - de_keys)
only_de = sorted(de_keys - en_keys)
ok("gleiche Schlüssel in EN und DE", not only_en and not only_de,
   f"{len(en_keys)} Schlüssel" if not only_en and not only_de
   else f"nur EN: {only_en}; nur DE: {only_de}")

print("== Launcher-Icons")
# PNG-Kopf lesen: Signatur + IHDR-Breite/Höhe
def png_size(p: Path):
    d = p.read_bytes()[:24]
    if d[:8] != b"\x89PNG\r\n\x1a\n":
        return None
    w, h = struct.unpack(">II", d[16:24])
    return w, h

for d, px in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):
    for name in ("ic_launcher.png", "ic_launcher_round.png"):
        p = RES / f"mipmap-{d}/{name}"
        ok(f"mipmap-{d}/{name} = {px}px", p.is_file() and png_size(p) == (px, px),
           str(png_size(p)) if p.is_file() else "fehlt")

fg = RES / "drawable-nodpi/ic_launcher_foreground.png"
ok("adaptiver Vordergrund 432px", fg.is_file() and png_size(fg) == (432, 432))
for a in ("ic_launcher.xml", "ic_launcher_round.xml"):
    p = RES / "mipmap-anydpi-v26" / a
    ok(f"adaptive XML {a}", p.is_file())
colors = ET.parse(RES / "values/colors.xml").getroot()
bg = [c.text for c in colors.findall("color") if c.get("name") == "ic_launcher_background"]
ok("Hintergrundfarbe #0D0E12", bg == ["#0D0E12"], str(bg))

print("== Keystore / Secrets")
import subprocess
tracked = subprocess.run(["git", "-C", str(REPO), "ls-files"], capture_output=True, text=True).stdout.splitlines()
leaks = [f for f in tracked if re.search(r"(\.jks|\.p12|\.keystore|^keystore)", f)]
ok("kein Keystore im Repo", not leaks, str(leaks))

print("== Version")
gradle = (REPO / "android/app/build.gradle.kts").read_text()
vc = re.search(r"versionCode\s*=\s*(\d+)", gradle)
vn = re.search(r"versionName\s*=\s*(\"[^\"]+\"|\w+)", gradle)
ok("versionCode/versionName gesetzt", bool(vc and vn),
   f"{vn.group(1)} / {vc.group(1)}" if vc and vn else "")

print("== AIDL")
aidls = sorted((APP / "aidl").rglob("*.aidl")) if (APP / "aidl").is_dir() else []
if aidls:
    ok("buildFeatures.aidl aktiv", "aidl = true" in gradle, f"{len(aidls)} AIDL-Datei(en)")
    # AIDL verlangt bei Array-Parametern eine Richtung (in/out/inout)
    bad_aidl = []
    for a in aidls:
        for line in a.read_text().splitlines():
            m = re.search(r"\w+\s+\w+\s*\(([^)]*)\)", line)
            if not m or not m.group(1).strip():
                continue
            for param in m.group(1).split(","):
                toks = param.strip().split()
                if len(toks) < 2:
                    continue
                if toks[-2].endswith("[]") and toks[0] not in ("in", "out", "inout"):
                    bad_aidl.append(f"{a.name}: {line.strip()}")
    ok("AIDL-Array-Parameter mit Richtung (in/out/inout)", not bad_aidl, "; ".join(bad_aidl))
else:
    ok("keine AIDL-Dateien", True)

print()
if fails:
    print(f"LOKALE PRUEFUNG: ROT -- {len(fails)} Befund(e): {', '.join(fails)}")
    sys.exit(1)
print(f"LOKALE PRUEFUNG: GRUEN -- {checks} Prüfungen")
