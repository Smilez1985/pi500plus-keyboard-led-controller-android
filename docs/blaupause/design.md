# Design — Pi 500+ Keyboard LED Controller für Android

> Sprache: Deutsch | [English](design.en.md)

> **Regeln dieser Datei**
> - Dies ist der Bauplan: **was** die App ist, **wie** sie gebaut ist und **warum** so.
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

Eine Android-App für den **Raspberry Pi 500+** (LineageOS/Android auf Pi 5), die
die RGB-Beleuchtung der eingebauten Tastatur steuert, eigene Farbmuster erlaubt und
die Tastatur-Firmware aktualisiert.

Die App ist das Android-Gegenstück zu `raspberrypi/rpi-keyboard-config` (CLI/Python)
und der GUI `wobbo/rpi500plus-led` (GTK4) unter Raspberry Pi OS — aber mit eigener,
für Touch gebauter Oberfläche.

**Grundsatz:** Es ist ein **Steuerungsprogramm**, kein Treiber. Der Kernel stellt
`usbhid`/`hidraw` bereits bereit; die App redet aus dem Userspace darüber mit der
Tastatur. Das Protokoll ist vollständig dokumentiert in
`../research/linux-treiber-research.md`; die Gegenüberstellung Android ↔ Linux
(was direkt übernehmbar ist, was selbst gebaut wird) in
`../research/android-vs-linux.md`.

## 2. Baugerüst

### 2.1 Gerät und Voraussetzungen (gemessen, 20.12.2026)

| Punkt | Wert |
|---|---|
| Host | Raspberry Pi 500 Rev 1.0, LineageOS mit Android 17, Kernel 6.18 (aarch64) |
| Tastatur | USB `2e8a:0011` „Pi 500+ Keyboard (ISO)", RP2040 |
| Firmware-Pfad | `bcdDevice` = `0111` (1.11) vor dem Update, `0120` (1.20) danach |
| Vial-Interface | USB-Interface 1.1, Usage Page `0xFF60`, Usage `0x61` → `hidraw3` (nach FW 1.20); 32-Byte-Reports ohne Report-ID |
| LEDs | 85 Stück, HSV (h, s, v) je 0–255; Koordinaten x 0–224, y 0–64 |
| Rechte | `/dev/hidraw3` ist `system:system 0660`; `/dev/gpiochip*` root-only |
| Root | Magisk installiert, Shizuku-Dienst läuft als `root` (`u:r:magisk:s0`), SELinux permissive |

Vor FW 1.20 hat die Tastatur **kein** `0xFF60`-Interface (nur Boot-Keyboard und
System/Consumer) — jede LED-Steuerung setzt das Firmware-Update voraus.

### 2.2 Technik entschieden

- **Sprache/Bau**: Java, Gradle, wie `ci-runner` (Android-Plugin 8.7.3, compileSdk 35,
  minSdk 24). Build per GitHub Actions (JDK 21, Gradle 8.9), wie im Nachbar-Repo.
  **Ablage:** Das Android-Projekt liegt unter `android/` (`settings.gradle.kts`,
  `build.gradle.kts`, `gradle.properties`, `app/`); die Repo-Wurzel trägt nur README,
  LICENSE, `docs/` und `.github/`.
- **UI-Stapel**: AndroidX + **Material 3** (Material Components for Android), Layouts
  in XML, eine `MainActivity` mit Fragmenten/Seiten. **Kein Compose** — XML + Material 3
  reicht, hält den Bau klein und ist auf diesem Gerät erprobt.
- **Eigene Zeichenfläche**: `KeyboardView` (eigenes `View` mit `Canvas`) zeichnet die
  Tastatur aus der echten LED-Geometrie (`0x08/0x44`). Damit stimmen Lage, Abstände und
  ausgesparte Tasten (z. B. Leertaste, Pfeile) immer mit der Hardware überein.
- **Rechte**: Die App beantragt **Shizuku**-Berechtigung (`Shizuku.requestPermission`)
  und führt Root-Befehle über `Shizuku.newProcess` aus (Dienst läuft als root).
  Fällt Shizuku aus, ist direkter `su`-Weg (Magisk) der Rückfall. Der Rechtestand
  (Shizuku läuft ja/nein, erteilt ja/nein, Root ja/nein) ist auf dem Startbildschirm
  sichtbar und ehrlich.
- **Kein USB-Host-API in V1**: Der Root-Weg über `hidraw` entspricht exakt dem
  Linux-Werkzeug (1:1 dieselben 32-Byte-Reports). USB-Host-API ohne Root ist später
  möglich (Roadmap), aber keine Voraussetzung.
- **Persistenter HID-Kanal, kein Prozess je Report**: Ein Direct-Fastset-Frame sind
  85 LEDs in 9er-Paketen = 10 HID-Pakete. Ein `Shizuku.newProcess("sh -c …")` pro
  Paket wäre viel zu träge (Slider/Lichtwechsel würden sichtbar hinterherhinken).
  Gemessen am Gerät (20.12.2026): ein Fork/Exec von `/system/bin/sh` allein kostet
  ~8 ms (20 Spawns = 159 ms, ohne Shizuku-Binder und ohne HID-Arbeit), ein
  Report-Roundtrip auf einem offenen FD kostet **2,1 ms im Mittel** (min 1,2, max
  4,9; 20 Messungen über `0xFC/0x01`). Mit Spawn pro Paket wären 10 Pakete also
  > 100 ms, mit offenem FD ~21 ms je Frame. Deshalb hält ein **langlebiger
  Root-Helfer** (Shizuku `UserService` oder dauerhafter Root-Prozess, vom
  `ShizukuShell` gestartet) den `hidraw`-Dateideskriptor einmalig offen; die App
  schickt 32-Byte-Reports über einen lokalen Kanal (LocalSocket/stdio, Länge voraus)
  hin und zurück. Ziel: ein Frame (10 Pakete) in deutlich unter einer Frame-Zeit,
  keine Spawns im Zeichenpfad.
- **`hidrawN` wird zur Laufzeit gesucht, nie fest verdrahtet**: Bei einem
  Firmware-Update ändert sich die Interface-Reihenfolge (1.11: `hidraw2`+`hidraw3`;
  nach 1.20: `hidraw2`+`hidraw3` neu belegt als Raw HID + `hidraw4`), und ein
  anderes HID-Gerät, das während eines Resets auftaucht/verschwindet, kann
  Minor-Nummern verschieben. Gemessen: ein reiner Tastatur-Reset per GPIO 121 ließ
  die Nummern unverändert (`hidraw3` blieb Raw HID, 20.12.2026). Die Erkennung sucht
  trotzdem bei jedem Verbinden alle `/sys/class/hidraw/hidraw*/device/report_descriptor`
  nach VID `2e8a`, PID `0011` und Usage Page `0xFF60`/`0x61` (plus Produktstring für
  Modell/Layout) und öffnet das gefundene Gerät.
- **Sprache (i18n)**: Die App ist **mehrsprachig, mindestens Englisch und Deutsch**.
  Standard (`res/values/strings.xml`) ist Englisch, Deutsch liegt in
  `res/values-de/strings.xml`; die App folgt der Systemsprache. Keine Texte fest im
  Code — auch Fehlermeldungen, Diagnosen und gespeicherte Namen von Standard-Mustern
  kommen aus Ressourcen. Datum/Zahlen über Android-Formatierer.
- **Paket/Struktur** (Paket `org.pi500kbd.app`):
  - `MainActivity` — Navigation: **Licht**, **Muster**, **Firmware**, **Info**
  - `ShizukuShell` — Berechtigung + Befehlsausführung
  - `Keyboard` — Protokoll-Layer (VIA/Vial/VialRGB/RPi) auf `hidraw`
  - `KeyboardView` — Zeichenfläche Tastatur (Vorschau, Antippen, Mehrfachauswahl)
  - `Pattern` / `PatternStore` — Farbmuster (85 HSV-Werte), app-lokal als JSON
  - `FirmwareManifest` / `FirmwarePlan` / `FirmwareUpdater` — Version, Plan, Flash

### 2.3 Signatur und Release

- **Eigener Release-Keystore, kein Play-Konto, kein bezahltes Zertifikat.** Jede APK
  ist mit einem selbst erzeugten Entwicklerzertifikat signiert (PKCS12, RSA 2048,
  10 000 Tage, Alias `pi500key`), mit **V2 + V3 Signature Scheme** (0.1.1 zusätzlich V1).
  Damit lässt
  sie sich auf Android/LineageOS normal per Tap installieren (`pm install` ohne
  Root-Hacks) und bleibt über Updates dieselbe App. `minSdk = 24` verlangt die
  Shizuku-Bibliothek (`dev.rikka.shizuku:api:13.1.5`, Manifest-Merge-Befund
  20.12.2026: „minSdkVersion 23 cannot be smaller than 24“). Ab Android 7 (API 24)
  prüft das System V2/V3; die V1-Signatur ist dort nicht nötig — und AGP 8.x lässt
  sie bei `minSdk ≥ 24` weg (Google-Issue 134858541; gemessen: V1 = false,
  V2/V3 = true). Die 0.1.1-APK war mit `minSdk 23` gebaut und trug V1+V2+V3; ab
  0.1.2 ist V2/V3 aktiv.
- **Warum dieselbe Signatur wichtig ist:** Shizuku merkt sich eine erteilte
  Berechtigung pro Paket und Signatur; Android behält die App-Daten (u. a.
  gespeicherte Muster im `PatternStore`) nur bei gleicher Signatur. Deshalb wird der
  Schlüssel genau einmal erzeugt und nie gewechselt.
- **Wo der Schlüssel liegt:** außerhalb des Repos (Ablageordner `keystore/` im
  gemeinsamen Speicher, `0600`), **nie im Git**. Im GitHub-Repo liegen nur die
  Secrets: `SIGNING_KEYSTORE_BASE64`, `SIGNING_KEY_ALIAS`, `SIGNING_STORE_PASSWORD`,
  `SIGNING_KEY_PASSWORD`. Der Workflow dekodiert `keystore.p12` vor dem Build und
  löscht ihn danach (`if: always()`); `keystore.p12`/`*.jks` sind in `.gitignore`.
- **Lokale CI vor jedem Push (Regel smilez, 13.12.2026):** Vor Commit+Push läuft
  `sh ci/lokal.sh`; nur bei Grün wird gepusht. Sie prüft alles lokal Messbare:
  XML wohlgeformt, i18n-Parität EN↔DE, Launcher-Icons (jede Dichte, adaptive XML,
  Hintergrund `#0D0E12`), kein Keystore im Repo, Version gesetzt, **repo-hygiene
  (`check-secrets.sh --history`, immer vor jedem Push)**, Gradle-Konfiguration
  (`--offline :app:tasks` — fängt Skriptfehler in `build.gradle.kts` vor dem Push).
  Eine APK baut sie nicht (aapt2 ist x86_64, Sandbox aarch64); GitHub Actions baut
  danach. Kein Commit, solange ein CI-Lauf läuft.
- **Bau findet auf GitHub Actions statt** (ubuntu x86_64, JDK 21, Gradle 8.9): die
  Android-Build-Werkzeuge (`aapt2`) gibt es nur für x86_64 — im aarch64-Sandkasten
  gemessen (20.12.2026): `aapt2` startet dort nicht (ELF-Interpreter x86_64).
  Der Workflow baut `assembleDebug` und `assembleRelease` und lädt beide APKs als
  Artefakt hoch.
- Derselbe Mechanismus lässt sich später für `ci-runner` übernehmen (nur eigene
  Secrets dort).


- **Latenz gemessen (2.5, 20.12.2026):** 100 Direct-Fastset-Pakete (`0x07/0x42`, 9 LEDs)
  über den offenen `hidraw`-FD: **2,54 ms im Mittel pro Paket**, max 10,1 ms; ein Frame
  (85 LEDs = 10 Pakete) **25,4 ms** → Vorgabe „unter 5 ms je Paket“ erfüllt.

## 3. Oberfläche — übersichtlich, intuitiv, schön

**Keine CLI-Optik.** Keine Textausgaben, keine Befehlsnamen in der Oberfläche. Große
Kacheln, klare Buttons, Vorschau statt Beschreibung. Dunkles Material-3-Theme mit
Akzentfarbe aus dem aktuellen Lichtzustand; helle Variante folgt dem System.

### 3.1 Navigation (vier Ziele)

| Ziel | Was es zeigt | Was man dort tut |
|---|---|---|
| **Licht** | Tastatur-Vorschau (links); rechts Farbpalette (12 Quadrate), Malpalette (Farbton-Leiste + Sättigungs-/Helligkeitsfeld), Mischfeld, „Übernehmen / Rückgängig / Abbrechen", Preset-Knöpfe (speichern/laden/exportieren/importieren); globaler Knopf „Licht aus/an" | Tasten antippen, Farbe wählen (sofortige Vorschau auf der Tastatur), übernehmen/speichern, Presets verwalten, Licht an/aus |
| **Muster** | (geplant, Etappe 7) Galerie: Firmware-Effekte + eigene Muster als Kacheln mit Vorschau; heute Platzhalter — eigene Presets liegen auf der Licht-Seite | Muster antippen = anwenden |
| **Firmware** | Karte: Modell, Layout, installierte Version, neueste Version, Zustand | Menüpunkt **„Firmware Update prüfen"**, Knopf **„Aktualisieren"** |
| **Info** | Rechtestand (Shizuku/Root), Tastatur-ID, Protokollversion, Lizenz | Berechtigung neu anfordern, Diagnose kopieren |

**Menüpunkt „Firmware Update prüfen"** steht zusätzlich im Überlaufmenü (⋮) der App —
jederzeit von jedem Bildschirm aus aufrufbar, ändert nichts, zeigt nur das Ergebnis
(„Aktuell: 1.20 = neueste" / „Update verfügbar: 1.20" / „Keine Verbindung").

### 3.2 Tastatur-Vorschau (das „Bild")

- `KeyboardView` zeichnet jedes LED als Tastenfläche mit der Farbe aus dem aktuellen
  Zustand (HSV → RGB). Tastenbeschriftung DE (QWERTZ) / EN (QWERTY) aus dem VIA-Keymap
  (`0x04`), Sprache = Systemsprache, Textfarbe nach Helligkeit des Tastenhintergrunds
  (siehe 3.4).
- **Keine fremden Bilder nötig**: Die Geometrie kommt aus der Tastatur selbst
  (`0x08/0x44` liefert x, y, Flags, Reihe/Spalte je LED) — damit ist die Vorschau
  exakt und ohne Lizenzfragen. Vorschau-Kacheln der Effekte werden app-intern gemalt
  (statisches Standbild der Animation, aus den Farbrezepten abgeleitet).
- Optional später: eigenes Launcher-Icon und Screenshots aus der App selbst.

### 3.3 Licht-Seite — Bedienung (Stand 0.6.0)

- **Helligkeit und globaler Farbton**: oben rechts zwei Regler — Helligkeit (`0xFC/0x09`
  lesen, `0xFC/0x0A` schreiben) und „Farbton global“ (`0xFC/0x07`/`0xFC/0x08`), der
  Farbton wirkt auf Firmware-Effekte mit Standard-Farbe. Beide werden beim Öffnen
  gelesen (gemessen: Helligkeit 255→114, Farbton 41).
- **Auswahl-Knöpfe**: „Alle“ (85 LEDs) und „Keine“ unter der Vorschau.
- **Zustand beim Öffnen**: die direkten LED-Farben werden aus der Tastatur gelesen
  (`0xFC/0x0B`, 9 LEDs/Paket) und als HSV dargestellt: v=0 schwarz/aus, s=0 weiß
  (nur Licht). Der globale An/Aus-Zustand kommt aus dem aktuellen Preset-Effekt
  (`0xFC/0x03` + `0xFC/0x05`: 0 = OFF → Knopf zeigt „Licht an“ und Vorschau gedimmt).
- **Auswahl**: Tippen auf eine Taste schaltet sie in der Auswahl um (weißer Rahmen);
  der Untertitel zeigt „Ausgewählt: N“. „Alle/Keine“-Knöpfe sind noch offen (6.2b).
- **Farbe wählen**: Palette (12 Quadrate, 52 dp, eng) oder Malpalette (Farbton-Leiste
  `HueBarView` + Sättigungs-/Helligkeitsfeld `ColorPickerView`, wie im Malprogramm).
  Jede Änderung färbt die ausgewählten Tasten sofort in der Vorschau **und** auf der
  echten Tastatur: Direct-Modus (Preset 7, Effekt DIRECT, `0xFC/0x06` + `0xFC/0x04`
  save=0) und Direct-Fastset (`0x07/0x42`, 9 LEDs/Paket); während des Ziehens auf
  150 ms gedrosselt, beim Loslassen final. Ist keine Taste ausgewählt, passiert nichts.
- **Übernehmen**: speichert die Direct-LEDs (`0xFC/0x0D`) und danach den Preset-Index 7
  (`0xFC/0x04`, save=1) im EEPROM der Tastatur — Reihenfolge ist Pflicht, weil
  `setCurrentPresetIndex(7, save=1)` die gespeicherten LEDs in den Puffer zurücklädt
  (gemessen 20.12.2026). Danach wird die Auswahl geleert (nächste Farbe = neue Tasten).
- **Rückgängig**: stellt den Zustand vor der letzten Farbänderung wieder her (Vorschau
  + Tastatur). **Abbrechen**: lädt die gespeicherten Direct-LEDs (`0xFC/0x0E`) und den
  gespeicherten Preset-Index und leert die Auswahl.
- **Licht an/aus**: schaltet Preset 7 zwischen Effekt OFF (0) und DIRECT (1) um; der
  Direct-LED-Puffer bleibt unangetastet. Kein eigenes Preset nötig.
- **Eigene Presets**: `PatternStore` legt je Preset eine JSON-Datei in
  `files/presets/<name>.json` an (`{"format":"pi500kbd-preset","version":1,"name":…,
  "hsv":[255 Werte]}`). „Als Preset speichern“, „Preset laden“ (übernimmt in Vorschau
  und Tastatur), „Exportieren“ (Android-Dateiauswahl, Datei `<name>.json`) und
  „Importieren“ (Datei einlesen, ablegen, laden).
- **Galerie (Etappe 7, gebaut)**: Muster-Tab zeigt oben die 5 eingebauten Farbmuster
  (`PatternLibrary`: Regenbogen, Verlauf warm, Welle, Zonen, Schachbrett) als Kacheln
  mit gemaltem Vorschaubild (`EffectThumb.makePattern`) — Tippen auf Name/Bild wählt
  das Muster als Farbe für einen Effekt, der Knopf **„Duplizieren“** gibt die Farben
  an den Licht-Editor weiter (`LightFragment.openPatternInEditor`, Tab-Wechsel über
  `MainActivity.switchTab`) und zeigt sie dort bearbeitbar an. Darunter die 44
  Firmware-Effekte als Kacheln mit Vorschaubild (7.1).
- **Lokale Java-Prüfung (8.9)**: `ci/javac_pruefen.py` übersetzt alle Hauptquellen mit
  `javac` gegen `android.jar`, die Gradle-Caches (AAR-`classes.jar`) und selbst
  erzeugte `R`-Stubs (App-Ressourcen + Material-`R.txt`); fehlt die Shizuku-API im
  Cache, wird sie einmalig nach `~/.cache/javac-pruef/` geladen. Läuft in
  `ci/lokal.sh` vor der Gradle-Konfiguration.

### 3.3a Firmware-Effekte, Tastenkürzel, Druckfarben (Stand 0.14.0: alles gebaut)

- **Firmware-Effekte**: Preset 7 bekommt per `0xFC/0x06` eine Effekt-ID aus der
  VialRGB-Liste (0 = OFF, 1 = Direct, 2 = Solid, 4/5 = Gradient Up/Down bzw.
  Left/Right, … 45 Effekte), dazu Tempo; `fixed_hue = 0` nutzt den globalen Hue/Sat.
  Danach `0xFC/0x04 [7, 0]`. Zurück zu den Per-Tasten-Farben: `setDirectMode(false)`.
- **Tastenkürzel Licht an/aus**: Die App liest die Tastendrücke selbst über
  `/dev/input/event*` (Root, **ohne `EVIOCGRAB`** — die Tastatur tippt normal weiter;
  **ein** Leser `InputHub` für Dienst-Laufzeit und Kürzel-Dialog, Ereignisknoten per
  Gerätename gesucht, Dedupe nur für identische Code+Richtung, 1,5-s-Wächter für
  verlorene Key-Ups — 0.32.3)
  und schaltet beim erkannten Kombi (Standard Strg+Alt+F6, in der UI änderbar)
  denselben Weg wie der An/Aus-Knopf. Damit es auch im Hintergrund wirkt:
  Foreground-Service + `BOOT_COMPLETED`. Kein Firmware-Umbau, keine Keymap-Änderung.
- **Druckfarben (Switch colour on press, gebaut in 0.14.0)**: pro LED Basisfarbe +
  optionale Druckfarbe (`press_colors` in den Prefs, `PressColours`; Knopf „Druckfarbe“
  auf der Licht-Seite setzt sie für die Auswahl, Langdruck löscht; `sendSingleLed`
  schickt 1 LED per `0x07/0x42`; Tasten mit Druckfarbe tragen ihr Kürzel **fett,
  unterstrichen in der Druckfarbe**).
  Der Listener liefert Down/Up; bei Down geht ein Direct-Fastset nur für diese LED
  auf die Druckfarbe, bei Up zurück auf die Basisfarbe. Die Basisfarbe kommt aus dem
  aktuellen Zustand/Muster; die Druckfarbe wird pro ausgewählter Taste gesetzt.
  Damit bleibt es bei Per-Tasten-Farben (Direct-Modus), Effekte der Firmware sind die
  Alternative ohne Software-Loop.
  **Korrektur 0.32.13**: Die Druckfarbe wirkt nur, wenn die Tastatur im DIRECT-Effekt
  steht (`Keyboard.isDirectEffect()`); vorher rief sie bei jedem Tastendruck
  `ensureDirect()` und beendete damit einen laufenden Firmware-Effekt (Tastatur wechselte
  auf die Preset-Farben). Effekte (Alphas Mods, Gradient Up Down, Solid Reactive …)
  gingen dadurch beim ersten Tastendruck „aus“.
- **Gebaut in 0.7.0:** Eingabe-Listener auf `/dev/input/event5` und `event8` (beide
  Keyboard-Geräte; `event5` liefert die Tasten, ohne `EVIOCGRAB`, dedupliziert);
  Muster-Tab mit Effekt-Liste, Vorschau/Behalten/Zurücksetzen und Farbwahl
  Standard/eigene Hue; `EffectPreview` (angenäherte Animation aus der Geometrie in
  der Farbe, die der Effekt nutzt); Kürzel Strg+Alt+F6 (Default) samt Aufnahme-Dialog.
  Am Gerät geprüft: Effekt-Vorschau + Zurücksetzen, Kürzel ausgelöst (Toast
  „Beleuchtung ist aus“), Pipette („Farbe aufgenommen“), Farbhistorie-Eintrag.
- **Vorbereitet für den Hintergrunddienst (10.5):** Tastatur-Listener, Kürzel und
  Druckfarben liegen jetzt gebündelt in `InputRuntime` (nur `start(context)`/`stop()`,
  keine UI-Abhängigkeit außer App-Context-Toast) — dieselbe Klasse kann ein
  Foreground-Service übernehmen. Weiter: `Keyboard.ensureDirect()` überspringt den
  Direct-Modus, wenn er schon gilt; `UserService.inputRead` wartet mit `poll()`
  (kein 4-ms-Schlaf mehr).
- **Latenz gemessen (10.4, 20.12.2026):** App-Sicht Tastenereignis → Einzel-LED-Fastset
  mit Echo: **6–7 ms** (erster Druck 19 ms) — Ziel < 30 ms erfüllt.
- **Offen:** Kürzel im Hintergrund
  (Service + `BOOT_COMPLETED`) – heute nur solange die App im Vordergrund ist;
  Latenz Druck→LED (10.4), Hintergrund/Snapshot (10.5/10.6), Firmware-Wunsch (10.7).

### 3.3b Effekt über eigenes Preset (Software-Animation, 0.9.0)

- **Warum Software**: QMK-Effekte (z. B. `SOLID_SPLASH`, `PIXEL_RAIN`) lesen keine
  Per-Tasten-Farben, sondern rechnen aus `rgb_matrix_config.hsv` (Quelle in
  `vial-qmk/quantum/rgb_matrix/animations/*`). Ein Preset lässt sich also nur färben,
  indem die App die Animation selbst rechnet und Direct-Frames schickt.
- **`SoftwareEffect.Engine`** (0.10.0): QMK-Nachbildung aller 45 Effekte aus den
  Quellen in `vial-qmk/quantum/rgb_matrix/animations/*.h` (Recon:
  `docs/research/qmk-effects-recon.md`). Zustandsbehaftete Effekte (Pixel Rain,
  Fractal, Raindrops, Jellybean, Digital Rain, Typing Heatmap) führen ihren Puffer;
  key-reaktive (Solid Reactive\*, Splash\*) nutzen echte Tastendrücke
  (`InputListener` → VIA-Code → LED). Speed 128 (QMK-Standard) für Tastatur **und**
  Vorschau, Direct-Modus einmal, dann ein Frame pro Sendung (nächster Tick 20 ms nach
  dem Senden) — Vorschau und Tastatur zeigen denselben Frame.
- **Behalten** speichert nur das Paar (Effekt, Preset) in `pi500prefs`
  (`mix_effect`, `mix_preset`) — die Firmware kann eine Software-Animation nicht halten;
  **Zurücksetzen** stoppt sie und stellt den vorherigen Puffer her.
- Am Gerät geprüft: Preset „Bunt“ + Gradient Left Right → Vorschau und Direct-Puffer
  wandern (Chunk 0: 00 0d 1a 28 35 …), Zurücksetzen → Puffer wieder Preset-Farben
  (00 ff ff …), Behalten → Prefs `mix_effect=5, mix_preset=Bunt`.
- **Korrekturen 0.32.13** (gegen `vial-qmk` geprüft, `SoftwareEffectTest`):
  ALPHAS_MODS verschiebt die Modifier-Farbe um `speed` (nicht +255 ≈ unverändert);
  GRADIENT_UP_DOWN rechnet `scale * (y >> 4)` (QMK), nicht `(scale * y) >> 5`;
  DIGITAL_RAIN-Takt folgt dem Tempo (`digitalRainTickMs`: 16 ms bei 128, 8 ms bei 255,
  min. 4 ms — QMK selbst ignoriert `speed` bei diesem Effekt, die Firmware bleibt also
  unverändert); im Software-Vorschau-Pfad wird der Ausgangszustand (Preset 7/Index) im
  selben Thread gelesen, der auf DIRECT umschaltet (vorher Race beim Zurücksetzen), und
  `Zurücksetzen` startet einen vorher behaltenen Software-Mix wieder.

### 3.4 App-Symbol und Logo

- **Symbol (Launcher):** ein **eigenes, markenfreies Motiv** — eine stilisierte,
  leuchtende RGB-Tastenkappe (Keycap) über einer weiß leuchtenden Tastatur mit
  RGB-Streulicht auf dunklem Grund. **Kein Raspberry-Pi-Logo, kein ®** — damit für
  F-Droid / IzzyOnDroid und eine spätere Aufnahme bei KonstaKANG kein Markenproblem
  entsteht. Erzeugt aus einem eigenen SVG (`tools/logo/`): `make_logo.py` →
  `logo.svg`/`logo-1024.png`, `make_icons.py` → Legacy-Mipmaps (mdpi–xxxhdpi) und
  adaptives Vordergrundbild (`drawable-nodpi/ic_launcher_foreground.png`).
- **Adaptive-Icon-Safe-Zone:** Leinwand 108 dp (432 px), Motiv um 33 % kleiner als
  die Vollversion skaliert und mittig zentriert, sodass die feste Motiv-Bounding-Box
  vollständig im **66-dp-Sicherheitskreis** (Radius 132 px) liegt (gemessen: größter
  Eckradius 130,1 px) — runde/Squircle-Masken schneiden keine Tastenecken ab.
- **Hintergrund** ist ein eigener Adaptive-Icon-Layer (`@color/ic_launcher_background`
  = `#0D0E12`, `mipmap-anydpi-v26/ic_launcher*.xml`), damit beim Maskieren nirgends
  ein schwarzer Rand durchblitzt.
- **Tastenformen und Beschriftung (20.12.2026, nach Abnahme):** Positionsdaten kommen
  aus der LED-Geometrie (`xc = (x+7,5)/15 u`, Reihe = `row`), die Breiten aus der
  physischen Pi-500+-ISO-Belegung: Leertaste 6,25 u, Backspace 2 u, Tab 1,5 u,
  Caps Lock 1,75 u, linke/rechte Shift 1,25/1,75 u, Ctrl/GUI/Alt links 1,25 u,
  ISO-Enter als **eine durchgehende gerundete L-Form** (Radius 0,18 u, Aussparung aus
  der echten Nachbar-Geometrie + `gap`). Einheitlicher Abstand 0,14 u waagerecht und
  senkrecht. Beschriftung DE (QWERTZ) / EN (QWERTY) aus dem VIA-Keymap (`0x04`),
  gewählt über die Systemsprache, Textfarbe nach Helligkeit des Tastenhintergrunds.
- **In der App** wird das Logo auf der Info-Seite angezeigt (`drawable-nodpi/logo.png`).

### 3.5 Warum so

- **Antippen statt Formulare**: Der Nutzer sieht die Tastatur vor sich; er tippt die
  Taste an, die er meint. Das ist schneller als Matrixzeilen aus dem CLI.
- **Vorschau ist Wahrheit**: Die Vorschau nutzt dieselben HSV-Werte, die an die
  Tastatur gehen — kein Farbversatz zwischen Bild und Hardware.
- **Ein Bildschirm pro Absicht**: Licht = „wie hell/welche Farbe", Muster = „welches
  Muster", Firmware = „Update". Kein Menübaum, keine Einstellungen, die man suchen muss.

### 3.6 Stand 0.31.0 und Anforderungen vom 22.12. (gültig, ersetzt die Abschnitte 3.3/3.3a wo sie abweichen)

**Gebaut in 0.14–0.31** (frühere Abschnitte 3.3/3.3a/3.3b bleiben als Historie stehen):
Druckfarben (pro LED eine zweite Farbe beim Halten, ≥ 250 ms Mindestanzeige, Kürzel in der
Vorschau fett/unterstrichen in der Druckfarbe), Firmware-Update im Tab Firmware
(Manifest 1.20/1.11/1.10 mit sha256 + `requires`-Planer, Download mit App-Weg → eigenem
DNS → Root-curl-Helfer → Prüfung, Flash über `pinctrl`/BOOTSEL, `Erneut flashen`,
Dropdown mit „empfohlen"/„Werkszustand" = erste erkannte Firmware), Licht an/aus,
Rückgängig/Abbrechen, Kürzel Strg+Alt+F6 (änderbar), Hintergrunddienst
(`LightingService`, Foreground + `BOOT_COMPLETED`, Software-Mix), Effekt-Galerie mit
gemalten Vorschaubildern (44 Kacheln), Sprachwahl im Überlaufmenü (`AppLanguage`,
Systemsprache als Vorgabe), Tastenbeschriftung aus der `KeyCharacterMap` des Geräts,
Standard-Preset `assets/presets/Colors.json` (85 Farben + 72 Druckfarben, 0.32.8 — ersetzt „Bunt“), Schutz der
Standard-Presets, eigene Presets und **Druckfarben im Preset-JSON** (`"press"`),
Preset-Auswahl als **Dropdown oben über der Tastatur** („Preset:"), „Preset laden"-Knopf
entfernt, eindeutige Namen (`Bunt(1)`, `Bunt(2)` …).

**Anforderungen 22.12. — Stand 0.32.0 (Roadmap 7b und 8):**
- **Preset laden = nur was im Preset steht** (7b.1, gebaut): `PressColours.replaceAll`
  immer mit dem Preset-Werten (leer = Druckfarben weg), auch beim Import.
- **Leeres Preset „blank"** (7b.2, gebaut): steht am Ende des Preset-Dropdowns; Laden
  setzt alle LEDs auf aus und leert die Druckfarben (`preset_blank_loaded`).
- **Übergang beim Preset-Wechsel** (7b.3, gebaut): `LightFragment.animatePresetChange`
  — 260 ms wischt „blank" (schwarz) von oben diagonal über das alte Bild, dann
  380 ms materialisiert sich das Preset (Tasten „ploppen" mit Smoothstep-Helligkeit
  von oben nach unten); nur die App-Vorschau animiert (33 ms Schritte), die Tastatur
  bekommt am Ende den Endzustand (`sendPreview`). Laden von „blank" wischt nur.
- **Tempo-Regler** (8.5, gebaut): SeekBar 0–255 im Muster-Tab, Wert in
  `EffectTempo` (`pi500prefs`/`effect_speed`), gilt für Firmware-Preset (`0xFC/0x06`
  Speed-Byte), `SoftwareEffect.Engine(leds, base, speed)` und den Dienst-Mix.
- **Hinweis-Satz** unter der Farbwahl im Muster-Tab (8.6, gebaut),
  **Bottom-Nav labeled** (8.7, gebaut), lokale `javac`-Prüfung (8.9, gebaut).
- **Muster-Tab mit zwei Unterreitern** (0.32.1): `TabLayout` „Farbmuster“ (Kacheln
  der 5 Muster, Tippen = Farbe, „Duplizieren“ = Editor) und „Effekte“ (44 Effekt-Kacheln
  + kurzer Knopf „Kein Effekt — nur die Farben“); Vorschau, Behalten/Zurücksetzen,
  Farbwahl, Hinweis und Tempo-Regler stehen für beide Reiter oben.
- **Offen: Non-Root-USB-Host** (8.8) vor v1.0.

### 3.7 Fenster-Layout im Freeform-Betrieb (8.1b, 26.12.)

- **Befund (gemessen 26.12.2026, `docs/research/fenster-layout-recon.md`):** das
  zweispaltige Licht-Layout braucht ≈ Breite ≥ 760 dp und Höhe ≥ 960 dp; darunter fehlen
  Bedienelemente (Kürzel/Pipette hinter der Bottom-Nav, „Neu laden“ bricht um, links
  abgeschnitten). Die Fensterverwaltung erlaubt bis 220 dp — viel zu klein.
- **Zwei Layouts über Ressourcen-Qualifier:** Standard `layout/fragment_light.xml` =
  **einspaltig** (schmal): Tastaturvorschau → `light_caption` („Tasten antippen, dann
  Farbe wählen“) → Farbpalette (6×2) — alles ohne Scrollen sichtbar; darunter scrollbar
  Zuletzt gemischt, Eigene Farbe mischen (Hue-Bar + SV-Feld), **danach Helligkeit und
  Farbton global** (Wunsch smilez 26.12.: Regler unter „Farben mischen“), Knöpfe,
  Preset-Zeile, Quickguide. `layout-w760dp-h960dp/fragment_light.xml` = das bisherige
  zweispaltige Layout. Der Wechsel ist ein Konfigurationswechsel (Activity wird neu
  gebaut; Tab bleibt über `onSaveInstanceState`, Farben kommen aus `readDirectLeds`).
- **Breitenskalierung (Hybrid aus Skalieren und Scrollen):** in der Einspalt-Fassung
  steckt der Inhalt in `ScaledFrame` (custom ViewGroup, Design-Breite 480 dp):
  `s = min(1, Fensterbreite / 480 dp)` bis **0,875**; darunter nicht weiter verkleinern.
  Die `KeyboardView` ist in der Einspalt-Fassung höhenvariabel (Seitenverhältnis
  16,4:6,4 = Breite/2,5625), damit Vorschau + Palette „above the fold“ passen.
  Gescrollt wird vertikal im `ScrollView` mit dauerhaft sichtbarem Balken.
- **Mindestfenster:** `<layout android:minWidth="420dp" android:minHeight="520dp"/>`
  unter `<activity>` — 420 dp = 480 × 0,875, bei der die kleinste Fläche (Tastenkappe,
  27,8 px bei 1,0) noch 24 px hält (WCAG 2.2 SC 2.5.8, Maus-Ziel). **Gemessen 26.12.2026:**
  `am task resize` erzwingt die Manifest-Mindestgröße nicht (300×400 werden angenommen;
  die App skaliert bis 0,875 und scrollt weiter); ob das interaktive Ziehen sie beachtet,
  ist offen und wird von Hand geprüft.

## 4. Firmware-Update

### 4.1 Wann

Nur wenn nötig: aktuelle Version (aus `bcdDevice`, nach Update zusätzlich `0xFC/0x01`)
≠ Zielversion. „Prüfen" ist jederzeit über den eigenen Menüpunkt aufrufbar und ändert
nichts. Kein automatisches Flashen im Hintergrund; das Update startet der Nutzer.

### 4.2 Quelle und Ziel

- Quelle der Firmware: `raspberrypi/keyboard-firmware` (einzige offizielle Quelle;
  es gibt dort **keine** GitHub-Releases/Tags, Stand 20.12.2026: `versions.txt` = 1.20,
  letzter Commit 2025-09-24).
- Die App hält ein **Manifest** (`firmware/manifest.json` im Repo, im APK als Asset
  gebündelt): je Release Version, Dateien (Modell/Layout → URL, Größe, sha256) und
  optionale `requires`-Liste. Die App lädt das Manifest der App-Repo-`main`; ohne Netz
  gilt die gebündelte Fassung.
- Layout wird aus dem Produktstring gelesen (`(ISO)`, `(ANSI)`, `(JIS)`), das Modell
  aus der USB-PID (`0011` = 500+, `0010` = 500).

### 4.3 Zwischenschritte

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

### 4.4 Ablauf je Schritt (auf Android verifiziert, 20.12.2026)

0. **UF2 beschaffen**: Liegt das Ziel-Release als Asset im APK (gebündelt, z. B. 1.20),
   wird die Datei genommen; gehört das gefundene Update zu einem neueren Release oder
   fehlt das Asset, wird die UF2 von der Manifest-URL **heruntergeladen** (HTTPS, in
   den App-Dateien zwischengespeichert, Fortschritt sichtbar) und gegen **Größe und
   sha256 aus dem Manifest** geprüft. Stimmt davon etwas nicht: Abbruch, nichts
   geflasht, kein „Erfolg". Ein gefundenes Update ist also immer auch herunterladbar
   und einspielbar — ohne Netz über das gebündelte Asset, mit Netz auch Neueres.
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

### 4.5 Sicherheit

- **Kein Reboot des Pi.** Das Update setzt nur den RP2040 der Tastatur zurück; der Host,
  Android und laufende Prozesse bleiben unberührt. Ein CI-Lauf im `ci-runner` wird nicht
  gestört.
- Rollback-Datei (1.11) liegt im Ablageordner der Werkzeuge; Wiederherstellung ist
  derselbe Weg mit der alten UF2. Der RP2040-ROM-Bootloader ist immer erreichbar.
- Schlägt ein Schritt fehl, bleibt die App bei der Diagnose stehen und behauptet keinen
  Erfolg: Zustand = vorherige/neue Version, was gemessen wurde, was nicht.

## 5. LED-Steuerung (Protokoll)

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
- **Zustand der App**: eigenes Lichtmodell (Helligkeit, Farbe, Effekt, Muster) lokal
  gespeichert; beim Start wird es auf die Tastatur geschrieben, soweit das Protokoll
  es hergibt (EEPROM/Flash der Tastatur für Presets und Direct-LEDs).

- **Robustes Antwortlesen (gemessen 20.12.2026):** Der `hidraw`-Austausch im
  UserService öffnet nicht-blockierend, **verwirft vor jedem Kommando veraltete
  Reports** (Queue-Desync ließ sonst Antworten eins hinterherlaufen; `0xFC/0x06`
  bekam keine passende Antwort, Weiß/Speichern schlugen fehl) und wartet bis 400 ms
  in 5-ms-Schritten auf die Antwort. 33-Byte-Report mit `0x00` vorn, Antwort 32 Byte,
  `cmd`/`sub`-Abgleich wie im Linux-Werkzeug.

## 6. Offen

- Ob die Keymap-Funktionen (VIA/Vial) in die App kommen — V1: nur LEDs.
- Ob „In Tastatur speichern" auch für eigene Muster sinnvoll ist (EEPROM-Platz, wie
  viele Muster passen) — muss gemessen werden.
- Manifest-Pflege bei neuen Upstream-Versionen (automatisch erzeugen oder von Hand).
- USB-Host-API-Weg ohne Root (eigenes Interface 1.1 claimen; ob `usbhid`-Detach auf
  diesem Kernel sauber funktioniert, ist nicht gemessen).
- Verhalten, wenn mehrere Tastaturen/500+ am selben Host hängen.
- Ob der Status-Receiver (10.8) eine eigene Berechtigung bekommen soll, statt offen für
  jede App auf dem Gerät zu sein (dann muss der Aufrufer sie erteilt bekommen).


## 7. Datenschutz

- **Keine Tastatur-Protokollierung.** `/dev/input/event*` wird nur im Speicher gelesen,
  für das einstellbare Kürzel (Licht an/aus) und die Druckfarben je Taste; ein Anschlag
  wird sofort seiner LED zugeordnet und verworfen — kein Text, kein Verlauf, keine
  Dateien, kein Netz. Der Eingabetest auf der Info-Seite zeigt Tasten 8 s lang nur auf
  dem Bildschirm an (kein Log, keine Datei).
- **Log-Code entfernt (8.10, 0.32.5)**: `DevLog` samt Aufrufen im Eingabepfad und
  alle `Log.*` sind aus `app/src/main` gelöscht — die App schreibt kein System-Log
  mehr, auch nicht im Debug-Build; kein Tasten-Logging, keine Log-Strings.


## 8. Non-Root-USB-Host (8.8, 0.32.6)

- **Weg**: `UsbHid` findet die Tastatur über `UsbManager` (Vendor 2e8a, Produkt 0011/0010),
  wählt das **Vial-Interface** (genau ein 32-Byte-Interrupt-IN und ein 32-Byte-Interrupt-OUT
  → Interface 1) und beansprucht nur dieses mit `claimInterface(vial, true)`; Befehle
  laufen als 32-Byte-Report über den OUT-Endpunkt, Antworten über den IN-Endpunkt
  (`bulkTransfer`, 400 ms Frist, Drain höchstens vier Pakete mit kurzem Timeout).
- **Berechtigung**: `MainActivity` fragt beim Start über `UsbManager.requestPermission`
  (PendingIntent auf `org.pi500kbd.USB_PERMISSION`, nicht exportierter Receiver) und
  öffnet danach Interface + `Keyboard.detect()`; im Info-Tab Knopf „USB-Zugriff erlauben“.
- **Farbpreset `Colors` pflegen**: Das eingebaute `assets/presets/Colors.json` wird vor
  jedem Build mit dem neuesten Stand vom Arbeitsgerät
  (`/data/data/org.pi500kbd.app/files/presets/Colors.json`) aktualisiert — sonst gehen
  Farbanpassungen verloren. Für Endnutzer ist das eingebaute Preset schreibgeschützt
  (`PatternStore.isBuiltin`); eigene Änderungen landen als „Colors(1)“ usw.
- **Weiche**: `Keyboard` versucht USB zuerst (`UsbHid.open()`), sonst Root-hidraw über
  Shizuku; `canControl()` = USB-Berechtigung oder Shizuku-Berechtigung.
- **Gemessen 22.12.2026**: Nach dem Claim ist `usbhid` weiter an `3-2:1.0` (Boot-Tastatur)
  und `3-2:1.2` (System/Consumer) gebunden; `hidraw2`/`hidraw5` und `event5`–`event8`
  bleiben, nur das Vial-`hidraw` (Interface 1) verschwindet, solange die App zugreift.
  VIA/Vial über USB antwortet (VIA 9 · Vial 6 · VialRGB 1 · 85 LEDs); Farb-Schreibtest OK.
  Nach App-Ende bindet der Kernel `usbhid` an Interface 1 nicht von selbst neu
  (`echo -n "3-2:1.1" > /sys/bus/usb/drivers/usbhid/bind` als Root oder Replug).

## 9. Status-Zeile auf F1–F12 per Broadcast (10.8, 0.32.11)

- **Weg**: ein Broadcast, kein AppFunction — Android-16-AppFunctions verlangen SDK 36
  und `androidx.appfunctions`; `compileSdk` ist 35. `StatusReceiver` ist im Manifest für
  zwei Actions eingetragen: `org.pi500kbd.action.STATUS_SET` (Extras `color` und/oder
  `colors`) und `org.pi500kbd.action.STATUS_CLEAR`. Weil Android 8+ implizite Broadcasts
  nicht mehr an Manifest-Empfänger zustellt (gemessen 23.12.2026: `am broadcast -a …`
  ohne `-n` kam mit `result=0` ohne Data an, explizit `-n org.pi500kbd.app/.StatusReceiver`
  mit `data="gesetzt"`), registriert `LightingService` denselben Receiver zusätzlich
  dynamisch (`RECEIVER_EXPORTED`); der Manifest-Eintrag bleibt für explizite Aufrufe.
- **Farbe**: `color=#RRGGBB` färbt die ganze Reihe; `colors=#RRGGBB,#RRGGBB,…` gibt bis
  zwölf Farben für F1…F12 (leere Stelle, `-` oder `_` lässt die Taste unverändert; die
  beiden Formen lassen sich mischen). Kurzform `#RGB` wird akzeptiert. Umrechnung Hex →
  HSV 0..255 (Hue 0..255 über 360°), also die Skala des VialRGB-Protokolls. `StatusRow`
  ist reine Java-Logik (kein Android) und unit-getestet: Farbumrechnung, Parsen und die
  Zuordnung F1…F12 → LED-Index über die VIA-Keycodes `0x3A`–`0x45` aus der Keymap.
- **Setzen** (`StatusOverlay.set`): beim ersten Setzen merkt sich die App die zwölf
  LED-Farben (`readDirectLeds`) und den Preset-Rohwert samt Index, auf dem die Tastatur
  stand (`getPresetRaw`/`currentIndex`), in `pi500prefs` (`status_active`, `status_base`,
  `status_prev_index`, `status_prev_raw`). Ist das Licht aus (`currentEffect()==0`),
  bleibt die Reihe dunkel — sie schaltet das Licht nicht an. Dann `ensureDirect()`, die
  Farben in das volle Bild schreiben (`sendDirectLeds(arr, true)`, damit der
  `cachedDirect`-Basispuffer der Druckfarben mitzieht). Läuft ein Software-Mix im Dienst
  (`LastState.mode == mix`), wird er vorher gestoppt — sonst überschriebe jeder 20-ms-Frame
  die Reihe. Ein zweiter `STATUS_SET` bei aktiver Reihe ändert nur die Farben, der
  gemerkte Ausgangszustand bleibt.
- **Zurücknehmen** (`StatusOverlay.clear`): schreibt die gemerkten LED-Farben zurück,
  stellt Preset-Rohwert und Preset-Index wieder her (`setPresetRaw` +
  `setCurrentPresetIndex`; war es ein Firmware-Effekt ≠ DIRECT, `Keyboard.forgetDirect()`,
  damit das nächste `ensureDirect()` wieder umschaltet) und startet einen Mix des Dienstes
  wieder, wenn `LastState.mode == mix`. Ohne aktive Reihe: „zurueck“ ohne Änderung.
- **Antwort**: `am broadcast` zeigt Ergebnis-Code (0 = ok, 1 = Fehler) und Result-Data
  (`gesetzt`, `zurueck`, `fehler: <Grund>`) — der Receiver setzt beides über
  `PendingResult` nach `goAsync()`.
- **Endet von selbst**: Jede Aktion der App, die Farben schreibt (Licht-Editor
  „Übernehmen“, Muster-Effekt-Vorschau), ruft `StatusOverlay.discard()` — die Oberfläche
  übernimmt die Farben, der gemerkte Ausgangszustand wird verworfen.
- **Schalter (0.32.12)**: Im Inforeiter steht „Status-Zeile F1–F12 per Broadcast
  erlauben“ (`pi500prefs.status_allowed`, Vorgabe an). Aus → `STATUS_SET` antwortet
  `fehler: Status-Zeile ist aus (Info-Tab)`; eine gerade aktive Zeile wird beim
  Ausschalten zurückgenommen (`StatusOverlay.clear`). `STATUS_CLEAR` bleibt erlaubt.
- **Skill im Repo**: `skills/broadcast/SKILL.md` beschreibt Aufruf, Extras, Antworten,
  Fehlerfälle und Grenzen für Agenten/LLMs (nicht installiert — Teil des Repos).
- **Grenze**: exportierter Receiver ohne eigene Berechtigung — jede App und `am broadcast`
  (Shell) darf die Reihe setzen. Für das eigene Gerät im Agenten-Mesh vertretbar; eine
  eigene Berechtigung (`protectionLevel=normal` oder Signatur) steht unter Offen.
