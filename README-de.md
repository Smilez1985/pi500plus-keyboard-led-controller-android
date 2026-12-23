# Pi 500+ Keyboard LED Controller für Android

**Sprache:** Deutsch · [English](README.md)

<p align="center">
  <img src="tools/logo/logo-1024.png" width="144" height="144" alt="App-Symbol des Pi 500+ Keyboard LED Controller: eine leuchtende RGB-Tastenkappe über einer weiß leuchtenden Tastatur" />
</p>

Eine Android-App für den **Raspberry Pi 500+** (LineageOS / Android auf Raspberry Pi 5),
die die RGB-Hintergrundbeleuchtung der eingebauten mechanischen Tastatur steuert,
eigene Farbmuster Taste für Taste aufbauen lässt und die Tastatur-Firmware aktualisiert.

Sie ist das Android-Gegenstück zu den Linux-Werkzeugen
[`raspberrypi/rpi-keyboard-config`](https://github.com/raspberrypi/rpi-keyboard-config)
und [`wobbo/rpi500plus-led`](https://github.com/wobbo/rpi500plus-led) — mit einer
auf Berührung ausgelegten Oberfläche statt eines Terminals.

> **Stand:** 0.32.1 — Tastaturerkennung, Farbvorschau pro Taste, Lichtseite mit
> Palette und Farbmischung wie im Malprogramm, Live-Vorschau auf der echten Tastatur,
> Übernehmen & speichern, globales Ein/Aus, Rückgängig/Abbrechen, eigene Presets als
> JSON (mit Druckfarben) inkl. Export/Import, eingebautes Standard-Preset „Colors“,
> Farbverlauf der zuletzt gemischten Farben, Pipette, Druckfarben, alle 45
> Firmware-Effekte (Galerie mit Vorschauen, Vorschau/Behalten/Zurücksetzen, Farbe
> nach Firmware-Standard oder eigenem Preset, Geschwindigkeit einstellbar), globales
> Tastaturkürzel (Strg+Alt+F6, änderbar), Hintergrunddienst, **Firmware-Update und
> Downgrade direkt in der App** (1.20 / 1.11 / 1.10, mit sha256 geprüft), vier Tabs,
> Deutsch und Englisch (im Menü umschaltbar), signiertes Release-APK,
> markenfreies App-Symbol.
> Der Plan liegt in [`docs/blaupause/`](docs/blaupause) (Entwurf und Fahrplan
> auf Deutsch und Englisch: `*.md` deutsch, `*.en.md` englisch).

## Screenshots

| Licht | Muster |
|---|---|
| ![Licht-Tab](docs/screenshots/de/light.png) | ![Muster-Tab](docs/screenshots/de/patterns.png) |

| Info | Firmware |
|---|---|
| ![Info-Tab](docs/screenshots/de/info.png) | ![Firmware-Tab](docs/screenshots/de/firmware.png) |

Aufnahmen direkt vom Pi 500+ (0.32.1, deutsche Oberfläche). Englische Screenshots: [README.md](README.md).

## Was die App heute kann (0.32.1)

- **Licht** — oben Regler für Helligkeit und globalen Farbton; die Tastatur ist die
  Leinwand: Tasten antippen (einzeln oder mehrere), eine Farbe aus der Palette mit
  12 Feldern wählen oder mit Farbtonbalken und Sättigungs-/Helligkeitsfeld selbst
  mischen (wie in einem Malprogramm). Die ausgewählten Tasten wechseln die Farbe
  sofort in der Vorschau *und* auf der echten Tastatur; **Übernehmen & speichern**
  legt sie im EEPROM der Tastatur ab. Ebenfalls auf diesem Tab: **Rückgängig**,
  **Abbrechen** (zurück zum gespeicherten Stand), global **Licht an/aus**,
  **Pipette** (Farbe einer Taste aufnehmen), **Zuletzt gemischt** (die letzten 10
  Farben), eigene Presets als JSON-Dateien mit Export/Import, das **Kürzel** für
  Licht an/aus (Standard Strg+Alt+F6, änderbar) und **Druckfarben**: eine zweite
  Farbe je Taste, die erscheint, solange die Taste gedrückt ist (Schalter
  „Druckfarbe“; Tasten mit Druckfarbe zeigen ihre Beschriftung fett und unterstrichen
  in dieser Farbe).
- **Muster** — zwei Unterreiter. **Farbmuster**: fünf eingebaute Muster (Regenbogen,
  Verlauf warm, Welle, Zonen, Schachbrett) als Kacheln mit Vorschau; Antippen nutzt
  das Muster als Farbquelle, **Duplizieren** öffnet es im Licht-Editor. **Effekte**:
  die 44 eingebauten Firmware-Effekte (einfarbig, Verläufe, Atmen, Bänder, Kreisläufe,
  Spirale, Regen, reaktiv, Spritzer …) plus **Kein Effekt — nur die Farben**. Ein
  angetippter Effekt wird auf der Tastatur und in einem animierten Tastaturbild
  gezeigt; **Behalten** speichert ihn, **Zurücksetzen** stellt den Stand vor der
  Vorschau wieder her; ein **Tempo**-Regler stellt die Geschwindigkeit ein.
  Farbquelle: Firmware-Standard oder eines der eigenen Presets — der Effekt wird dann
  als Software-Animation über die Preset-Farben gelegt. Preset-Laden zeigt einen
  kurzen Übergang (blank → Preset)
- **Firmware** — *Firmware Update prüfen* (Manifest mit sha256 und
  `requires`-Schritten), *Aktualisieren* lädt die UF2-Datei herunter und prüft Größe
  und sha256, *Jetzt flashen* schreibt sie über BOOTSEL mittels
  `/vendor/bin/pinctrl`, ohne den Pi neu zu starten; *Erneut flashen* repariert.
  Eine Versionsauswahl bietet 1.20 (empfohlen) sowie die älteren Fassungen 1.11 / 1.10
  (ohne RGB-Steuerung); „Werkzustand“ markiert die Version, die diese Tastatur beim
  ersten Start hatte. Ein Downgrade fragt vorher nach. Nach dem Flashen stellt die
  App den zuletzt gespeicherten Beleuchtungszustand wieder her.
- **Info** — Logo, Shizuku-/Root-Status mit Testknopf, Tastatur-Identität,
  Protokollversionen, Eingabetest der Tastatur (8-s-Countdown, zeigt Tastendrücke nur am Bildschirm).
- **Status-Zeile** (10.8) — ein Broadcast färbt die F1–F12-Reihe (z. B. grün/rot für CI), ein zweiter nimmt sie zurück und stellt die vorherigen Farben samt Effekt wieder her. Abschaltbar im Inforeiter („Status-Zeile F1–F12 per Broadcast erlauben“); Anleitung für Agenten unter `skills/broadcast/SKILL.md`.
- **Geplant** — Feinschliff (8.1), Veröffentlichungstexte (9.x), Upstream-Issue zu `key_colors` (10.7).

## Bedienung

Die App hat vier Tabs unten: **Licht**, **Muster**, **Firmware**, **Info**.
Alles, was geändert wird, ist zunächst eine *Vorschau* — in den Speicher der Tastatur
geschrieben wird erst, wenn der Speicherknopf des jeweiligen Tabs gedrückt wird.

### Erster Start

1. USB-Zugriff auf die Tastatur erlauben, wenn danach gefragt wird (oder **Info**
   öffnen und „USB-Zugriff erlauben“ drücken) — damit funktioniert die LED-Steuerung
   ohne Root. Für Kürzel-Listener, Druckfarben und Firmware-Update zusätzlich
   Shizuku/Root erlauben (oder auf **Info** „Shizuku-Berechtigung anfordern“ drücken).
2. **Info** zeigt, ob Shizuku läuft, die Berechtigung erteilt ist und der Root-Befehl
   funktioniert („uid=0 …“). Dieselbe Seite zeigt Tastaturmodell, Firmware,
   VIA-/Vial-Protokollversionen, LED-Anzahl und das `hidraw`-Gerät.

### Tastenfarbe setzen (Tab Licht)

1. Das Bild der Tastatur ist die Leinwand. **Eine Taste antippen**, um sie
   auszuwählen — noch einmal antippen, um die Auswahl aufzuheben. Mit **Alle** /
   **Keine** werden alle 85 Tasten ausgewählt oder die Auswahl geleert.
2. Farbe wählen: eines der quadratischen Felder der **Palette** antippen oder in der
   **Grundfarbe** selbst mischen (Farbtonbalken + Sättigungs-/Helligkeitsfeld, wie im
   Malprogramm). Die ausgewählten Tasten zeigen die neue Farbe sofort im Bild *und*
   auf der echten Tastatur.
3. **Übernehmen & speichern** („Übernehmen“) drücken. Damit werden die Farben in der
   Tastatur abgelegt und überleben so auch Abstecken und Neustart. **Ohne Übernehmen
   bleibt die Farbe nur eine Vorschau** — eine andere Taste oder Farbe ersetzt sie.
4. **Rückgängig** nimmt die letzte Farbänderung zurück; **Abbrechen** lädt, was in der
   Tastatur gespeichert ist (und verwirft alle ungespeicherten Änderungen).
5. Rechts: Regler **Helligkeit** und **Farbton global** (der Farbton wirkt auf
   Firmware-Effekte, die die Standardfarbe nutzen), **Pipette** (antippen, dann eine
   gefärbte Taste antippen, um deren Farbe zu übernehmen), **Zuletzt gemischt** (die
   letzten 10 selbst gemischten Farben — praktisch, wenn man eine Taste vergessen hat)
   und die eigene Farbmischung.

### Druckfarbe (eine zweite Farbe, solange eine Taste gehalten wird)

1. Der Knopf **Druckfarbe: aus** antippen, sodass **Druckfarbe: EIN** erscheint.
2. Die gewünschten Tasten auswählen (wie oben) und eine Farbe aus Palette oder
   Mischung nehmen. Die Farbe ist nun die *Druckfarbe* dieser Tasten — die
   Hauptfarbe bleibt unverändert.
3. Die Taste auf der Tastatur drücken: sie zeigt ihre Druckfarbe mindestens eine
   Viertelsekunde und kehrt dann zu ihrer normalen Farbe zurück. Im Bild zeigen Tasten
   mit Druckfarbe ihre Beschriftung fett und unterstrichen in dieser Farbe.
4. Den Knopf **Druckfarbe** lange gedrückt halten, um alle Druckfarben zu löschen.
5. Bei aktiven Druckfarben liest die **Pipette** die Druckfarbe der angetippten Taste.

### Farbeinstellungen speichern und wiederverwenden

- **Als Preset speichern**: einen Namen eingeben — oder ein vorhandenes Preset aus der
  Liste wählen und „… überschreiben?“ bestätigen, um es zu ersetzen.
- **Preset laden** überträgt ein gespeichertes Preset auf die Tastatur; **Exportieren**
  / **Importieren** schreiben und lesen `.json`-Dateien über die Dateiauswahl von
  Android.
- Die **Pipette** nimmt die Farbe jeder angetippten Taste auf; **Zuletzt gemischt**
  merkt sich die letzten 10 selbst gemischten Farben.

### Effekte (Tab Muster)

1. Einen Effekt in der Liste antippen. Er wird auf der Tastatur und im animierten
   Tastaturbild vorgestellt: die Beschriftung lautet „Vorschau: … — behalten oder
   zurücksetzen“.
2. **Behalten** speichert ihn in der Tastatur (dort läuft er dann auch ohne die App);
   **Zurücksetzen** stellt den Stand vor der Vorschau wieder her.
3. **Farbe** bestimmt, welche Farben der Effekt nutzt:
   - **Standard (Firmware)** — die eigenen Farben des Effekts,
   - **eigenes Preset…** — ein selbst gespeichertes Preset (z. B. „Bunt“,
     „Regenbogen“). Der Effekt wird dann von der App über die Preset-Farben gelegt
     (läuft, solange die App oder ihr Hintergrunddienst aktiv ist).
4. **Kein Effekt — nur die Farben** schaltet den Effekt ab: die Tastatur zeigt nur die
   Farben je Taste.

### Licht an/aus und Kürzel

- Der Knopf **Licht aus / Licht an** im Tab Licht schaltet die gesamte
  Hintergrundbeleuchtung ab und wieder ein, ohne die Farben anzutasten.
- **Kürzel** (Standard **Strg+Alt+F6**, änderbar): die aufgezeichnete Kombination auf
  der Tastatur drücken, um das Licht umzuschalten, während die App (oder der
  Hintergrunddienst) läuft.
- Licht, Druckfarben und Kürzel lassen sich auch dann umschalten bzw. nutzen, wenn die
  App geschlossen ist: ein kleiner Vordergrunddienst hält sie am Leben (Meldung
  „Pi 500+ LED-Controller aktiv“). Nach einem Neustart startet der Dienst wieder.

### Status-Zeile auf F1–F12 (Broadcast, 10.8)

Für Automatisierung (z. B. CI- oder Agenten-Status) lässt sich die F-Tasten-Reihe per
Broadcast einfärben — ohne die App zu öffnen:

```sh
# ganze Reihe grün
am broadcast -a org.pi500kbd.action.STATUS_SET --es color '#22CC22'
# einzelne Tasten: F1 grün, F2 rot, Rest wie zuvor (leere Stelle = unverändert)
am broadcast -a org.pi500kbd.action.STATUS_SET --es colors '#22CC22,#CC2222,,,,,,,,,,'
# zurücknehmen (vorherige Farben und Effekt/Mix kommen wieder)
am broadcast -a org.pi500kbd.action.STATUS_CLEAR
```

Die Antwort steht in der Ausgabe von `am broadcast` (`result=0, data="gesetzt"` /
`"zurueck"`; `result=1, data="fehler: …"` bei Problemen). Ist das Licht aus, bleibt es
aus. Eine Aktion im Licht-Editor oder eine Effekt-Vorschau in der App beendet die
Status-Zeile.

### Tastatur-Firmware aktualisieren (Tab Firmware)

1. **Firmware Update prüfen** vergleicht die Firmware der Tastatur mit dem
   mitgelieferten Manifest und zeigt, ob ein Update verfügbar ist (samt der nötigen
   Schritte, falls Zwischenversionen erforderlich sind).
2. **Aktualisieren** lädt die UF2-Datei herunter und prüft Größe und SHA-256; danach
   wird der Knopf zu **Jetzt flashen**.
3. **Jetzt flashen** versetzt die Tastatur in ihren Bootloader (BOOTSEL), kopiert die
   Datei und startet die Tastatur neu — der Pi selbst wird nicht neu gestartet. Die
   Tastatur während des Flashens nicht abstecken (es dauert ein paar Sekunden).
4. **Erneut flashen** schreibt dieselbe Version noch einmal (Reparatur). Über die
   Versionsauswahl lassen sich auch 1.11 (Werkzustand) oder 1.10 wählen — diese haben
   keine RGB-Steuerung (kein Vial), die App warnt vor einem Downgrade. Nach dem Flashen
   sind die in der Tastatur gespeicherten Einstellungen zurückgesetzt; die App stellt
   den zuletzt gespeicherten Beleuchtungszustand wieder her.

## Wie die App mit der Tastatur spricht

Die Tastatur ist ein USB-HID-Gerät (`2e8a:0011`). Firmware 1.20 und neuer bietet eine
Vial-Raw-HID-Schnittstelle (Usage Page `0xFF60`), die die App über `hidraw` mit einer
33-Byte-Anfrage (Report-ID `0x00` + 32 Bytes) und einer 32-Byte-Antwort bedient — mit
dem Befehlssatz von VIA / Vial / VialRGB / Raspberry Pi, also demselben Protokoll, das
das Linux-Werkzeug nutzt. Der `hidraw`-Knoten wird zur Laufzeit aus dem
Report-Deskriptor ermittelt (nicht fest verdrahtet), und der Shizuku-UserService auf
der Root-Seite hält den Dateideskriptor offen und verwirft veraltete Antworten vor
jedem Befehl. Das vollständige Protokoll und die Untersuchungen dazu stehen in
[`docs/research/linux-treiber-research.md`](docs/research/linux-treiber-research.md)
und [`docs/research/android-vs-linux.md`](docs/research/android-vs-linux.md).

Firmware 1.11 und älter haben keine solche Schnittstelle; das Firmware-Update ist
deshalb Voraussetzung für die LED-Steuerung — und darum ist der Aktualisierer in die
App eingebaut.

## Datenschutz

**Es werden niemals Tastenanschläge protokolliert oder gespeichert.** Die App liest
`/dev/input/event*` nur im Arbeitsspeicher — ausschließlich für das einstellbare
Tastenkürzel (Standard Strg+Alt+F6: Licht an/aus) und die Druckfarben je Taste; jeder
Anschlag wird seiner LED zugeordnet und sofort verworfen — kein Text, kein Verlauf,
keine Dateien, kein Netzwerk. Der Tastatur-Eingabetest auf der Info-Seite zeigt die
letzten Anschläge 8 Sekunden lang nur auf dem Bildschirm und schreibt nichts in Logs
oder Dateien. Release-Fassungen enthalten keinerlei Tasten-Logging.

## Voraussetzungen

- Raspberry Pi 500+ mit Android 7+ (minSdk 24; getestet auf LineageOS mit Android 17,
  Kernel 6.18)
- **Shizuku** läuft (als Root über Magisk) oder `su` — nötig für `/dev/hidraw*`,
  `/dev/input/event*` (Kürzel-Listener) und `/vendor/bin/pinctrl` (Firmware-Update);
  die Shizuku-Berechtigung erteilen, wenn die App danach fragt
- Tastatur-Firmware 1.20+ für die RGB-Steuerung (ältere Firmware 1.11/1.10 hat keine
  Raw-HID-Schnittstelle — die App bietet das Update direkt in der App beim ersten
  Start an)

## Dokumentation

Jedes Dokument gibt es auf Deutsch und Englisch (Sprachzeile oben in jeder Datei).

| Dokument | Sprache | Inhalt |
|---|---|---|
| Blaupause | [Deutsch](docs/blaupause/design.md) · [English](docs/blaupause/design.en.md) | Was, wie, warum |
| Fahrplan | [Deutsch](docs/blaupause/roadmap.md) · [English](docs/blaupause/roadmap.en.md) | Was noch fehlt, in einzelnen machbaren Schritten |
| Änderungsprotokoll | [Deutsch](docs/blaupause/changelog.md) · [English](docs/blaupause/changelog.en.md) | Nur veröffentlichte Fassungen (kein „Unreleased“) |
| Linux-Werkzeug & Protokoll-Recherche | [Deutsch](docs/research/linux-treiber-research.md) · [English](docs/research/linux-treiber-research.en.md) | Untersuchung von Linux-Werkzeug und Protokoll |
| Android gegen Linux | [Deutsch](docs/research/android-vs-linux.md) · [English](docs/research/android-vs-linux.en.md) | Was Android von der Linux-Seite übernimmt und was neu gebaut werden musste |
| QMK-Effekt-Recherche | [Deutsch](docs/research/qmk-effects-recon.md) · [English](docs/research/qmk-effects-recon.en.md) | Wie sich die 45 VialRGB-Effekte verhalten (QMK-Quellen) |
| Persistenz-Recherche | [Deutsch](docs/research/persistenz-recon.md) · [English](docs/research/persistenz-recon.en.md) | Was nach App-Schluss bzw. Neustart bleibt (Firmware-NVM, Slots, Optionen) |

## Bauen

Das Android-Projekt liegt in [`android/`](android) (Gradle, Java, Material 3).
Vor jedem Push führt `sh ci/lokal.sh` die lokalen Prüfungen aus (XML, Gleichstand der
EN/DE-Zeichenketten, Symbol-Dateien, Version, Gradle-Konfiguration sowie die Suche nach
Geheimnissen und Personenbezug im Repository). Jeder Push auf `main` startet den
GitHub-Actions-Workflow `build-apk`, der das Debug-APK und ein Release-APK baut, das
mit dem eigenen Release-Keystore des Projekts signiert ist (nur als GitHub Secrets
hinterlegt — nie im Repository), und beide als Artefakte
`pi500plus-keyboard-led-controller-<version>-<buildtype>.apk` hochlädt. Getaggte
Fassungen (`v*`) tragen das signierte APK unter *Releases*. Lokale Builds brauchen ein
JDK 21 und ein Android SDK auf einem x86_64-Host (aapt2 gibt es nicht für aarch64).
Das App-Symbol wird von `tools/logo/make_logo.py` und `make_icons.py` erzeugt.

## Danksagung

- [`raspberrypi/rpi-keyboard-config`](https://github.com/raspberrypi/rpi-keyboard-config)
  (BSD-3-Clause) — Protokollreferenz
- [`raspberrypi/keyboard-firmware`](https://github.com/raspberrypi/keyboard-firmware) —
  die offiziellen Firmware-Images und der Aktualisierer
- [`vial-kb/vial-qmk`](https://github.com/vial-kb/vial-qmk) — Vial-/VialRGB-Protokoll
- [`wobbo/rpi500plus-led`](https://github.com/wobbo/rpi500plus-led) — Anregung für die
  Desktop-GUI

## Lizenz

MIT — siehe [`LICENSE`](LICENSE).

## Gebaut mit

Entwickelt und getestet direkt auf dem Pi 500+ (LineageOS 24, Android 17) mit unserem
eigenen Android-CI-Runner (`ci-runner`) — Build, Unit-Tests und das signierte
Release-APK laufen über GitHub Actions von demselben Gerät aus.
