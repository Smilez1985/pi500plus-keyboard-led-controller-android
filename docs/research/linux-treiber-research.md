# Linux-Treiber-/Tool-Recherche — Pi 500+ Tastatur (LED, Keymap, Firmware)

> Sprache: Deutsch | [English](linux-treiber-research.en.md)

Stand: 20.12.2026. Gegenüberstellung Android ↔ Linux (was übernehmbar, was selbst zu bauen): siehe `android-vs-linux.md`.
Quellen lokal geklont: `raspberrypi/rpi-keyboard-config`,
`raspberrypi/keyboard-firmware`, `wobbo/rpi500plus-led` (alle GitHub, Stand 20.12.2026).

> **Regeln dieser Datei**
> - Das ist Recherche und Bestandsaufnahme, kein Vertrag. Was gilt, steht in
>   `../blaupause/design.md`.
> - Messwerte tragen Zahl und Herkunft; was nur gelesen und nicht am Gerät gemessen
>   wurde, steht als „Quelle: Code" und nicht als Messung.
> - „Übernehmen" heißt: Zielbild für die Android-App. Was in V1 kommt und was später,
>   steht in der Roadmap.

---

## 1. Wo das Linux-Werkzeug herkommt

| Teil | Herkunft |
|---|---|
| Werkzeug + Bibliothek | `github.com/raspberrypi/rpi-keyboard-config` — offiziell von Raspberry Pi, **BSD-3-Clause**, Autor Mathew Blowers. Debian-Paket `rpi-keyboard-config` (Raspberry Pi OS), `Depends: libhidapi-hidraw0`, Python ≥ 3.8 |
| Umfang | `cli.py` 1207 Zeilen, `keyboard.py` 1055, `keycodes.py` 702, `game.py` 351, `hid.py` 297, `switch_matrix.py` 131, `effects.py` 96, `random_leds.py` 69 |
| Transport-Schicht | `hid.py`: dünner `ctypes`-Wrapper um `libhidapi-hidraw.so.0` (hidapi über das Linux-`hidraw`) |
| udev-Regeln | `debian/99-rpi-keyboard.rules`: `hidraw*` mit `idVendor=2e8a`, `idProduct=0010` (Pi 500) / `0011` (Pi 500+) → `MODE=0660, GROUP=plugdev, TAG+="uaccess"` |
| GUI (Community) | `github.com/wobbo/rpi500plus-led` — GTK4/Adwaita (907 Zeilen Python), Debian-Paket, **ruft nur die CLI `rpi-keyboard-config` per `subprocess`**. Keine eigene Protokollkenntnis |
| Firmware | `github.com/raspberrypi/keyboard-firmware` — RP2040-Firmware als UF2 + `rpi-keyboard-fw-update`. Versionen `< 1.20` aus QMK, `≥ 1.20` aus Vial-QMK (`raspberrypi/vial-qmk`). Versionen in `keyboard/versions.txt`: 1.00 (1.1), 1.11, 1.20 |
| Allgemeines Vial | Desktop-App (Win/Linux/macOS), Web `vial.rocks` (WebHID, nur Desktop-Chrome) |

**Kein Android-Pendant gefunden.** WebHID ist auf Android-Chrome nicht verfügbar.

Bestätigungen von Dritten: Core-Electronics-Guide („How To Customise Your Pi 500+
RGB Keyboard"), `sensor-network.io`-Blogbeitrag, Adafruit-Blog (20.04.2026) über
`rpi500plus-led`.

## 2. Wie das Werkzeug mit der Tastatur spricht

### 2.1 Gerät und Interface (Quelle: Code, am Gerät bestätigt)

- USB **VID `0x2e8a`**, **PID `0x0010`** (Pi 500) / **`0x0011`** (Pi 500+).
- Gesucht wird das HID-Interface mit **Usage Page `0xFF60`**, **Usage `0x61`** und
  Serial `vial:f64c2b3c` (QMK „Raw HID"). Bei FW 1.20 auf unserem Gerät: Interface 1.1
  → `/dev/hidraw3`, Report-Descriptor `06 60 ff 09 61 …` (32 Byte in/out, kein Report-ID-Feld).
- Modell aus dem Produktstring: `"Pi 500 Keyboard"` → PI500, `"Pi 500+ Keyboard"` →
  PI500PLUS; Variante aus `(ISO)` / `(ANSI)` / `(JIS)`.
- Öffnen über `hid_open_path`, danach Puffer leeren (lesen mit 500 ms Timeout bis leer).

### 2.2 Nachrichtenformat (Quelle: Code, am Gerät bestätigt)

- **Anfrage**: Report-ID `0x00` + Befehlsbytes, auf **32 Byte** aufgefüllt → 33 Byte
  über `hid_write`. Am Android-`hidraw` gilt dasselbe: **33 Byte mit `0x00` vorn**
  (gemessen 20.12.2026: wiederholte 33-Byte-Anfragen antworten zuverlässig; ein
  32-Byte-Schreibvorgang ohne ID blieb in mehreren Versuchen unbeantwortet).
- **Antwort**: 32 Byte; Byte 0 = Befehl, Byte 1 = Subbefehl (wo vorhanden).
  `_send_check_command` wiederholt bis zu 5×, bis `cmd`/`subcmd` der Antwort passen.
- Mehrbyte-Werte: `uint16` teils little/big — im Zweifel im Original nachsehen (unten je Befehl vermerkt).

### 2.3 Befehlstabelle (Quelle: `keyboard.py`)

**VIA (erstes Byte = Befehl)**

| Byte | Name | Nutzlast / Antwort |
|---|---|---|
| `0x01` | GET_PROTOCOL_VERSION | Antwort: `>H` in `[1:3]` → 9 erwartet (mind. 9) |
| `0x02` | GET_KEYBOARD_VALUE | Sub: `0x01` Uptime (`>I`), `0x02` Layout-Optionen, `0x03` Switch-Matrix-Zustand |
| `0x03` | SET_KEYBOARD_VALUE | — |
| `0x04` | DYNAMIC_KEYMAP_GET_KEYCODE | `>BBB` layer,row,col → Antwort `>BBBH` in `[1:6]` |
| `0x05` | DYNAMIC_KEYMAP_SET_KEYCODE | — |
| `0x06` | DYNAMIC_KEYMAP_RESET | Keymap auf Werk zurück |
| `0x07` | LIGHTING_SET_VALUE | Sub + Daten (siehe VialRGB) |
| `0x08` | LIGHTING_GET_VALUE | Sub + Daten (siehe VialRGB) |

**Vial (`0xFE` + Sub)**

| Sub | Name | Antwort / Nutzlast |
|---|---|---|
| `0x00` | VIAL_GET_KEYBOARD_ID | `<IQB` ab Byte 0: Protokollversion (6), UID (8 Byte), VialRGB-Flag (Bit 0) |
| `0x01` | VIAL_GET_SIZE | Definitionsgröße |
| `0x02` | VIAL_GET_DEFINITION | Keymap-Definition |
| `0x05` | VIAL_GET_UNLOCK_STATUS | `(unlocked, unlock_in_progress, keys)` |
| `0x06` | VIAL_UNLOCK_START | Unlock starten (Sicherheitsabfrage: Tasten halten) |
| `0x07` | VIAL_UNLOCK_POLL | Fortschritt |
| `0x08` | VIAL_LOCK | sperren |

Vial-Sicherheit: Ein Teil der Befehle (z. B. Switch-Matrix/Key-Watch) ist nur im
entsperrten Zustand erlaubt; sonst fordert das Werkzeug zum Unlock auf. Wichtig für
die App: nur dann entsperren, wenn der Nutzer es auslöst.

**VialRGB (über `0x08` lesen / `0x07` schreiben)**

| Sub | Name | Inhalt |
|---|---|---|
| `0x40` | GET_INFO | `<HB` ab `[2:5]`: Protokollversion (1), max. Helligkeit (255) |
| `0x41` | GET_MODE / SET_MODE | Effekt-Modus, Tempo, Farbe |
| `0x42` | GET_SUPPORTED | 15 `uint16` Effekt-IDs je Abfrage, Liste endet mit `0xFFFF` |
| `0x42` | DIRECT_FASTSET | `<H start_idx><B count>` + `count × 3` Byte **HSV** → max. **9 LEDs** je Paket |
| `0x43` | GET_NUMBER_LEDS | `<H` ab `[2:4]` (am Gerät: 85) |
| `0x44` | GET_LED_INFO | Argument: LED-Index (1 Byte); Antwort `<BBBBB` ab `[2:7]`: x (0–224), y (0–64), Flags, Row, Col |

**Raspberry-Pi-Eigenbefehle (`0xFC` + Sub)**

| Sub | Name | Inhalt |
|---|---|---|
| `0x01` | GET_VERSION | Byte 2 = major, Byte 3: high nibble = minor, low nibble = patch (am Gerät: `fc 01 01 20` → 1.20) |
| `0x02` | RESET_EEPROM | RPi-EEPROM-Bereich auf Werk (Presets + Direct-LEDs) |
| `0x03` / `0x04` | GET/SET_CURRENT_MODE_INDEX | laufender Preset-Index |
| `0x05` / `0x06` | GET/SET_MODE | Preset-Inhalt (Flags, Effekt, Speed, Fixed-Hue, Start-Animation, Hue, Sat) |
| `0x07` / `0x08` | GET/SET_HUE | globaler Hue 0–255 |
| `0x09` / `0x0A` | GET/SET_BRIGHTNESS | globale Helligkeit 0–255 |
| `0x0B` / `0x0C` | GET_CURRENT / GET_SAVED_DIRECT_LEDS | Direct-LED-Tabelle lesen |
| `0x0D` / `0x0E` | SAVE / LOAD_DIRECT_LEDS | Direct-LEDs in Flash sichern / holen |

### 2.4 Effekte (Quelle: `effects.py`)

45 VialRGB-Effekte, IDs ab 0: OFF, Direct, Solid Color, Alphas Mods, Gradient Up Down,
Gradient Left Right, Breathing, Band Sat/Val, Band Pinwheel Sat/Val, Band Spiral Sat/Val,
Cycle All/Left Right/Up Down, Rainbow Moving Chevron, Cycle Out In/Out In Dual/Pinwheel/Spiral,
Dual Beacon, Rainbow Beacon, Rainbow Pinwheels, Raindrops, Jellybean Raindrops,
Hue Breathing/Pendulum/Wave, Typing Heatmap, Digital Rain, Solid Reactive (einfach,
Wide, Multiwide, Cross, Multicross, Nexus, Multinexus), Splash, Multisplash,
Solid Splash, Solid Multisplash, Pixel Rain, Pixel Fractal. Dazu `0xFFFF` = Skip.

Presets: Effekt + Speed + Flags + Fixed-Hue + Start-Animation (`0x00` none, `0x01`
B_NO_FADE, `0x02` B_FADE_VAL, `0x03` W_NO_FADE, `0x04` W_FADE_SAT) + Hue + Sat.
Mit **Fn+F4** schaltet die Tastatur selbst durch die Presets; Fn+F3/Fn+Shift+F3 und
Fn+F6/Fn+F5 ändern Hue bzw. Helligkeit (in der Firmware).

### 2.5 Was die CLI kann (Quelle: `cli.py`)

- `info` (mit `--ascii` Layout-Bild), `get-version`, `list-effects`, `list-keycodes`
- `leds clear|set|get|save|load`, `led set`, `hue [0-255]`, `brightness [0-255]`,
  `effect`, `preset …`, `random-leds`, `game` (Flappy Bird auf den Tasten-LEDs)
- `key get-all|get|set|watch` (Keymap dynamisch), `reset-keymap`, `reset-presets`
- `unlock` / `lock`

### 2.6 Was das Firmware-Update-Skript tut (Quelle: `rpi-keyboard-fw-update`)

1. Modell/Variante aus Device-Tree und USB lesen (`rpi-boardrev-ext` Bit 29 →
   Pi 500+; Country-Code → Layout; sonst Produktstring), Version aus `bcdDevice`.
2. Ziel aus `versions.txt`; gleiche Version → Abbruch („already up to date").
3. `pinctrl set 121 op pn dl; set 118 op pn dh; set 121 dh; set 118 dl`
   (RUN=GPIO 121, BOOTSEL=GPIO 118; `pinctrl` kennt die Namen `KEYB_RUN`/`KEYB_BOOTSEL`).
4. Warten auf udev-Laufwerk des RP2040-BOOTSEL (`2e8a:0003`, Label `RPI-RP2`).
5. vfat mounten, UF2 kopieren, `sync`, umount. Optional `-w`: vorher `flash_nuke.uf2`
   und auf erneutes Erscheinen warten.
6. Kein Zwischenschritt-Konzept; Einstellungen (Helligkeit/Farbe) liegen in einem
   Flash-Bereich außerhalb der Firmware und überleben das Update.

### 2.7 Laufzeit-Verhalten und Rechte unter Linux

- Braucht Schreibrecht auf `hidraw` → udev-Regel (0660, `plugdev`/`uaccess`) oder `sudo`.
- Alle Zustandsänderungen (Modus, Direct-LEDs, Keymap) landen im EEPROM/Flash der
  Tastatur soweit ausdrücklich gespeichert (`save`, `set_preset`, `set_keycode`);
  Direct-Farben ohne `save` gelten bis zum nächsten Einschalten („temporär").

## 3. Was auf unserem Gerät gemessen wurde (Android 17, Pi 500+)

- FW 1.11: **kein** `0xFF60`-Interface (nur 2 Interfaces: Boot-Keyboard, System/Consumer)
  → `rpi-keyboard-config` bricht mit „incompatible firmware" ab.
- FW 1.20 (per `pinctrl` + UF2 geflasht, 20.12.2026): 3 Interfaces, Interface 1.1 =
  Raw HID (`0xFF60`/`0x61`) → **`hidraw3`**; Rechte `system:system 0660` (Root nötig).
- Protokoll direkt gelesen: VIA 9, RPi-Version 1.20, Vial 6 mit VialRGB-Flag,
  VialRGB v1 / max. Helligkeit 255, **85 LEDs**, Hue 255, Helligkeit 255.
- `/vendor/bin/pinctrl` existiert auf dem Android und listet `KEYB_BOOTSEL/GPIO18` (118)
  und `KEYB_RUN/GPIO21` (121). Root über Shizuku (Magisk, Kontext `u:r:magisk:s0`).
- `usb_storage`, `vfat` und `mount` sind vorhanden → der Linux-Update-Weg läuft
  unverändert (wahrscheinlichstes Blockgerät nach BOOTSEL: neues `/dev/block/sdX1`).
- Kein udev auf Android → Rechte werden nicht automatisch gesetzt; die App öffnet
  `hidraw` als Root.

## 4. Was wir übernehmen (Zielbild: alles)

Die App bildet das Linux-Werkzeug vollständig ab — Protokoll, Funktionen und
Firmware-Update. Nichts davon wird weggelassen; die Reihenfolge steht in der Roadmap.

| Linux-Funktion | Android-Umsetzung | Status |
|---|---|---|
| Gerätefindung (`0xFF60`/`0x61`, VID/PID, Productstring → Modell/Variante) | USB-/`hidraw`-Erkennung über Root; Report-Descriptor lesen und auf `0xFF60 0x61` prüfen | V1 |
| Nachrichtenformat 32 Byte + Gegenprüfung | identisch, direkt auf `hidraw` (nachgemessen) | V1 |
| LED-Anzahl/Geometrie (`0x43`, `0x44`) | identisch | V1 |
| Hue/Brightness (`0xFC 0x07–0x0A`) | identisch | V1 |
| Direct-Fastset (`0x07/0x42`, 9 LEDs/Paket) | identisch | V1 |
| Effekte (45) + Modus setzen (`0x08/0x41`) | identisch, Liste aus `effects.py` | V1 |
| Presets (lesen/schreiben, Index, Start-Animation) | identisch | später |
| Direct-LEDs speichern/laden/löschen (EEPROM) | identisch | später |
| Keymap lesen/schreiben/zurücksetzen (VIA/Vial) | identisch, Keycode-Tabelle aus `keycodes.py` | später |
| Switch-Matrix/Key-Watch + Unlock/Lock (Vial-Sicherheit) | identisch, Unlock nur auf Nutzeraktion | später |
| Keymap-ASCII-Art, Spiele, Zufalls-LEDs | Spielerei, nur wenn alles andere steht | optional |
| Firmware-Update (GPIO 118/121 → BOOTSEL → vfat → UF2) | identisch, plus Manifest mit sha256 und `requires`-Kette | V1 |
| GUI (GTK4) | eigene Android-UI; Funktionsumfang der GUI ist Teilmenge der CLI | V1 (LED) |

**Was wir anders machen:**

- **Keine libhidapi** — Android hat keine `libhidapi-hidraw`; die App spricht `hidraw`
  direkt (Root) an. Der Protokoll-Layer bleibt 1:1 derselbe.
- **Manifest mit Versionen/Prüfsummen/Zwischenschritten** statt „flashe, was in
  `versions.txt` steht".
- **Shizuku/Root** als Rechteweg, weil es auf Android weder udev noch `plugdev` gibt.
- **Kein Pi-Reboot** beim Firmware-Update (nur RP2040-Reset der Tastatur).
