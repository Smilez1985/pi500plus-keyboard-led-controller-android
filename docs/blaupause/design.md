# Design — Pi 500+ Keyboard LED für Android

> **Regeln dieser Datei**
> - Dies ist das Baugerüst: **was** die App ist, **wie** es gebaut ist und **warum** so.
>   Was hier steht, gilt; was hier nicht steht, ist nicht entschieden.
> - Jede Entscheidung trägt ihren Grund. Ein Grund ist entweder gemessen oder
>   nachvollziehbar benannt — beides wird nicht verwechselt.
> - Messwerte stehen mit Zahl und Herkunft (Gerät, Befehl, Datum). Nicht Gemessenes
>   heißt „offen", nie „geht".
> - Unentschiedenes steht am Ende unter **Offen** — nicht im Fließtext versteckt.
> - Ändert sich eine Entscheidung, wird sie hier ersetzt. Die Historie dazu steht
>   im Changelog; Angekündigtes, das noch nicht released ist, in der Roadmap.

---

## 1. Zweck

Eine Android-App für den **Raspberry Pi 500+** (LineageOS/Android auf Pi 5), die die
RGB-Beleuchtung der eingebauten Tastatur steuert und die Tastatur-Firmware aktualisiert.

Die App ist das Android-Gegenstück zu `raspberrypi/rpi-keyboard-config` (CLI/Python)
und der GUI `wobbo/rpi500plus-led` (GTK4) unter Raspberry Pi OS.

## 2. Baugerüst

### 2.1 Gerät und Voraussetzungen (gemessen, 20.12.2026)

| Punkt | Wert |
|---|---|
| Host | Raspberry Pi 500 Rev 1.0, LineageOS mit Android 17, Kernel 6.18 (aarch64) |
| Tastatur | USB `2e8a:0011` „Pi 500+ Keyboard (ISO)", RP2040 |
| Firmware-Pfad | `bcdDevice` = `0111` (1.11) vor dem Update, `0120` (1.20) danach |
| Vial-Interface | USB-Interface 1.1, Usage Page `0xFF60`, Usage `0x61` → `hidraw3` (nach FW 1.20); 32-Byte-Reports ohne Report-ID |
| LEDs | 85 Stück, HSV (h, s, v) je 0–255 |
| Rechte | `/dev/hidraw3` ist `system:system 0660`; `/dev/gpiochip*` root-only |
| Root | Magisk installiert, Shizuku-Dienst läuft als `root` (`u:r:magisk:s0`), SELinux permissive |

Vor FW 1.20 hat die Tastatur **kein** `0xFF60`-Interface (nur Boot-Keyboard und
System/Consumer) — jede LED-Steuerung setzt das Firmware-Update voraus.

### 2.2 Technik

- **Sprache/Bau**: Java, Gradle, wie `ci-runner` (Android-Plugin 8.7.3, compileSdk 35,
  minSdk 24; Build per GitHub Actions, JDK 21, Gradle 8.9). Keine UI-Abhängigkeit
  außer dem Framework; Shizuku-API (`dev.rikka.shizuku:api`, `:provider`) als einzige
  Fremdbibliothek.
- **Rechte**: Die App beantragt **Shizuku**-Berechtigung (`Shizuku.requestPermission`)
  und führt Root-Befehle über `Shizuku.newProcess` aus (Dienst läuft als root).
  Fällt Shizuku aus, ist direkter `su`-Weg (Magisk) der Rückfall.
- **Kein USB-Host-API in V1**: Der Root-Weg über `hidraw` entspricht exakt dem
  Linux-Werkzeug (1:1 dieselben 32-Byte-Reports). USB-Host-API ohne Root ist später
  möglich (siehe Roadmap), aber nicht Voraussetzung.
- **Aufbau** (Paket `org.pi500kbd.app`):
  - `MainActivity` — Status, Menüpunkt **„Firmware Update prüfen"**, LED-Bedienung
  - `ShizukuShell` — Berechtigung + Befehlsausführung
  - `FirmwareManifest` / `FirmwarePlan` — Versionen, Ziel, Zwischenschritt-Kette
  - `FirmwareUpdater` — BOOTSEL → UF2 → Prüfung
  - `Keyboard` — VIA/Vial/VialRGB/RPi-Protokoll auf `hidraw`

## 3. Firmware-Update

### 3.1 Wann

Nur wenn nötig: aktuelle Version (aus `bcdDevice`, nach Update zusätzlich `0xFC/0x01`)
≠ Zielversion. „Prüfen" ist jederzeit über den eigenen Menüpunkt aufrufbar und ändert
nichts. Kein automatisches Flashen im Hintergrund; das Update startet der Nutzer.

### 3.2 Quelle und Ziel

- Quelle der Firmware: `raspberrypi/keyboard-firmware` (einzige offizielle Quelle;
  es gibt dort **keine** GitHub-Releases/Tags, Stand 20.12.2026: `versions.txt` = 1.20,
  letzter Commit 2025-09-24).
- Die App hält ein **Manifest** (`firmware/manifest.json` im Repo, im APK als Asset
  gebündelt): je Release Version, Dateien (Modell/Layout → URL, Größe, sha256) und
  optionale `requires`-Liste. Die App lädt das Manifest der App-Repo-`main`; ohne Netz
  gilt die gebündelte Fassung.
- Layout wird aus dem Produktstring gelesen (`(ISO)`, `(ANSI)`, `(JIS)`), das Modell
  aus der USB-PID (`0011` = 500+, `0010` = 500).

### 3.3 Zwischenschritte

Ein Release kann `requires: [x.y]` tragen: „dieses Release darf erst installiert
werden, wenn mindestens x.y installiert war". Der Planer geht rekursiv:

```
plan(ziel):
  schritte = []
  für r in ziel.requires (aufsteigend):
    wenn aktuell < r: schritte += plan(r)
  schritte += ziel
```

Damit wird aus 1.19 → 1.26 mit `1.26.requires = [1.21]` automatisch
`[1.21, 1.26]`. Für den Stand 20.12.2026 ist die Kette leer: **1.11 → 1.20 ist ein
Schritt** (so macht es auch `rpi-keyboard-fw-update`; Historie: 1.1 → 1.11 → 1.20).

### 3.4 Ablauf je Schritt (auf Android verifiziert, 20.12.2026)

1. UF2 prüfen: Struktur (UF2-Magic, Family `0xe48bff56`, vollständige Blockfolge) und
   sha256 gegen das Manifest.
2. `pinctrl set 121 op pn dl; set 118 op pn dh; set 121 dh; set 118 dl`
   (`KEYB_RUN` = GPIO 121, `KEYB_BOOTSEL` = GPIO 118; `/vendor/bin/pinctrl` existiert
   auf dem Android und kennt die Namen).
3. Warten auf USB `2e8a:0003` (RP2040-BOOTSEL), dann auf ein **neues** `/sys/block/sd*`.
4. `mount -t vfat` der Partition nach `/data/local/tmp/rpi-rp2`, UF2 als `FW.UF2`
   kopieren, `sync`, `umount`.
5. Warten auf `2e8a:0011` mit `bcdDevice` = Zielversion. Sonst einmal Tastatur-Reset
   (`pinctrl set 121 op pn dl; … dh`). Erst dann gilt der Schritt als Erfolg.
6. Wiederholen bis alle Schritte durch sind; danach Interfaces prüfen (`0xFF60` muss da
   sein) und Firmware-Version über `0xFC/0x01` gegenlesen.

### 3.5 Sicherheit

- **Kein Reboot des Pi.** Das Update setzt nur den RP2040 der Tastatur zurück; der Host,
  Android und laufende Prozesse bleiben unberührt. Ein CI-Lauf im `ci-runner` wird nicht
  gestört.
- Rollback-Datei (1.11) liegt im Ablageordner der Werkzeuge; Wiederherstellung ist
  derselbe Weg mit der alten UF2. Der RP2040-ROM-Bootloader ist immer erreichbar.
- Schlägt ein Schritt fehl, bleibt die App bei der Diagnose stehen und behauptet keinen
  Erfolg: Zustand = vorherige/neue Version, was gemessen wurde, was nicht.

## 4. LED-Steuerung (Protokoll)

Transport: `hidraw` des `0xFF60`-Interfaces; Report 32 Byte, optional mit `0x00` davor.
Antwort wird auf die Befehlsbytes geprüft (wie `_send_check_command`).

| Bereich | Befehle |
|---|---|
| VIA | `0x01` Protokollversion (9), `0x04/0x05/0x06` dynamische Keymap |
| Vial | `0xFE 0x00` Info (Protokoll 6, UID, VialRGB-Flag), Unlock/Lock |
| VialRGB | `0x08 0x40` Info, `0x08 0x43` LED-Anzahl (85), `0x08 0x44` LED-Info (x, y, flags, row, col), `0x08 0x41` Modus, `0x07 0x42` Direct-Fastset |
| RPi | `0xFC 0x01` Version, `0x03–0x0A` Preset/Hue/Brightness, `0x0B–0x0E` Direct-LEDs lesen/speichern/laden |

- Direct-Fastset: `<H start_idx><B anzahl>` + `anzahl × 3` Byte HSV, max. **9 LEDs**
  pro Paket (Payload ≤ 29 Byte).
- LEDs: 85, Geometrie per `0x44` (x 0–224, y 0–64); Effekte: 45 (Firmware-Effekte
  oder eigene Software-Animationen).
- Farben sind HSV (0–255), nicht RGB.

## 5. Offen

- Ob die App die Keymap-Funktionen (VIA/Vial) mitbringt oder nur LEDs — V1: LEDs.
- Manifest-Pflege bei neuen Upstream-Versionen (automatisch erzeugen oder von Hand).
- USB-Host-API-Weg ohne Root (Eigenes Interface 1.1 claimen; ob `usbhid`-Detach auf
  diesem Kernel sauber funktioniert, ist nicht gemessen).
- Verhalten, wenn mehrere Tastaturen/500+ am selben Host hängen.
