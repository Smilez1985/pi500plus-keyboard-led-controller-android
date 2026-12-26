# Changelog

> Sprache: Deutsch | [English](changelog.en.md)

> **Regeln dieser Datei**
> - Aufbau nach [keepachangelog.com](https://keepachangelog.com/de/1.1.0/): je Fassung
>   ein Abschnitt `## [x.y.z] - JJJJ-MM-TT`, neueste oben, Gruppen **Added**,
>   **Changed**, **Deprecated**, **Removed**, **Fixed**, **Security** — nur was zutrifft,
>   je Punkt eine Zeile, in der Sprache des Nutzers.
> - **Abweichung von keepachangelog:** Es gibt **keinen** Abschnitt `[Unreleased]` und
>   nichts „Unpublished". Was fertig ist, aber noch keine Fassung hat, steht in der
>   Roadmap. Hier steht nur, was **ausgeliefert** ist — mit Version und Datum.
> - Ein Abschnitt entsteht beim Release, nicht vorher. Wird eine Fassung nachträglich
>   korrigiert, bekommt sie eine neue Fassung; eine veröffentlichte wird nicht umgeschrieben.
> - Jede Fassung nennt am Ende ihren Vergleichslink (`[x.y.z]: …`).
> - Historie, Begründungen und Messwerte: `design.md`.

---

## [0.32.14] - 2026-12-26

Fenster-Layout für Freeform-Fenster (8.1b).

### Added

- **Einspaltiges Licht-Layout für schmale oder flache Fenster**: unter 760 dp Breite oder 960 dp Höhe (gemessen) wechselt der Licht-Tab auf eine einspaltige, scrollbare Fassung — Tastaturvorschau (Höhe nach Seitenverhältnis), „Tasten antippen, dann Farbe wählen“, Farbpalette 6×2 direkt darunter, danach Zuletzt gemischt, Eigene Farbe mischen und erst darunter Helligkeit/Farbton global; das zweispaltige Layout gilt nur noch ab `layout-w760dp-h960dp`.
- **Breitenskalierung `ScaledFrame`**: unter 480 dp Fensterbreite wird der Inhalt gleichmäßig bis 0,875 verkleinert (Tastenkappen ~24 px, mit der Maus bedienbar); darunter reflowt er statt weiter zu schrumpfen. Scrollbalken sind dauerhaft sichtbar.
- **Manifest-Mindestgröße** `<layout minWidth=420dp minHeight=520dp>` fürs Freeform-Fenster (über `am task resize` nicht erzwungen; interaktives Ziehen noch offen).

[0.32.14]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.14

## [0.32.13] - 2026-12-23

Effekt-Fehler behoben: Druckfarben, Formeln, Tempo.

### Fixed

- **Druckfarben beenden keinen Firmware-Effekt mehr**: Ein Tastendruck mit Druckfarbe schaltete die Tastatur per `ensureDirect()` in den DIRECT-Modus (Preset-Farben) — Alphas Mods, Gradient Up Down, Solid Reactive & Co. „gingen beim ersten Tastendruck aus“. Druckfarben wirken jetzt nur, wenn die Tastatur im DIRECT-Effekt steht.
- **Alphas Mods über eigenes Preset**: Die Modifier-Tasten bekamen `h + 255` (praktisch dieselbe Farbe, kein sichtbarer Effekt) statt `h + Tempo` wie in QMK.
- **Gradient Up Down**: QMK-Formel `scale * (y >> 4)` statt `(scale * y) >> 5`.
- **Digital Rain**: Der Tropfen-Takt folgt dem Tempo-Regler (16 ms bei 128, 8 ms bei 255, langsamer bei kleinerem Wert). QMK selbst ignoriert `speed` bei DIGITAL_RAIN — die Firmware bleibt unverändert, die Software-Animation (Vorschau, eigenes Preset) gehorcht dem Regler.
- **Vorschau über eigenes Preset**: Ausgangszustand (Preset 7/Index) wird im selben Thread gelesen, der auf DIRECT umschaltet (vorher Race beim Zurücksetzen); „Zurücksetzen“ / Tab-Verlassen startet einen zuvor behaltenen Software-Mix wieder.

[0.32.13]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.13

## [0.32.12] - 2026-12-23

Schalter für die Status-Zeile und ein Skill im Repo (10.8-Nachtrag).

### Added

- **Schalter im Info-Tab**: „Status-Zeile F1–F12 per Broadcast erlauben“ (Standard: an). Ausgeschaltet wird ein `STATUS_SET` abgelehnt (`fehler: Status-Zeile ist aus (Info-Tab)`) und eine gerade aktive Zeile zurückgenommen.
- **Skill `skills/broadcast/SKILL.md`** im Repo: beschreibt für Agenten/LLMs, wie die F1–F12-Reihe per Broadcast gesetzt und zurückgenommen wird (Aufruf, Extras, Antworten, Fehlerfälle, Grenzen).

[0.32.12]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.12

## [0.32.11] - 2026-12-23

Status-Zeile auf F1–F12 für das Agenten-Mesh (10.8).

### Added

- **Status-Zeile per Broadcast** (10.8): `am broadcast -a org.pi500kbd.action.STATUS_SET --es color '#22CC22'` färbt F1–F12 (auch `colors=#RRGGBB,…` für bis zu zwölf Tasten einzeln); `am broadcast -a org.pi500kbd.action.STATUS_CLEAR` nimmt die Reihe zurück und stellt die vorherigen Farben samt Firmware-Effekt bzw. Software-Mix wieder her. Das Licht bleibt aus, wenn es aus war; Oberflächen-Aktionen der App (Übernehmen, Effekt-Vorschau) beenden die Zeile.
[0.32.11]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.11

## [0.32.10] - 2026-12-23

Kurze Schnellanleitung im Licht-Tab.

### Added

- **Quickguide über der Tastatur** (Licht-Tab): zwei Zeilen für LED-Farben (Taste/n markieren > Farbe wählen > Übernehmen > weiter) und Druckfarben (Druckfarben einschalten > markieren > Farbe wählen > Übernehmen > weiter … >> Druckfarben ausschalten) plus Hinweis, das Preset zu speichern. Deutsch und Englisch.

### Removed

- **CapsLock-/Mute-Druckfarben-Anzeige (aus 0.32.8) wieder entfernt**: Die Firmware schreibt ihre CapsLock-Anzeige in jedem Frame neu (weiß) und überschreibt die Druckfarbe sofort nach dem Loslassen der Taste; beim Mute (Fn+F10) ebenso. Das zyklische Nachschieben per Einzel-LED wäre Aufwand ohne sauberen Nutzen (Flackern, USB-Last) — daher zurückgebaut; der Listener liest wieder nur die Tastatur-Interfaces (nicht Consumer-Control). Weiß bei aktivem CapsLock bleibt.

[0.32.10]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.10

## [0.32.9] - 2026-12-23

Reactive-Varianten unterscheidbar, Vorschau lässt das Preset in Ruhe, „#“ beschriftet.

### Fixed

- **Solid-Reactive-Familie nach QMK getrennt** (32–38): 32 `SOLID_REACTIVE` bleibt Ruhe = Basisfarbe und verschiebt beim Treffer nur den Farbton (±64). 33/34 WIDE/MULTIWIDE, 35/36 CROSS/MULTICROSS und 37/38 NEXUS/MULTINEXUS sind jetzt Splash-artig (dunkel in Ruhe, Treffer leuchtet die Nachbarschaft): WIDE mit `dist*5`, CROSS mit Kreuz-Abstand (`min(|dx|,|dy|)*16`), NEXUS mit Radius 72, `dy/4`-Farbtonversatz und Multi-Varianten mit allen Treffern gleichzeitig. Vorher waren 32–38 identisch.
- **Vorschau verändert das gespeicherte Preset nicht mehr**: Beim Verlassen des Muster-Tabs ohne „Behalten“ wird die Vorschau automatisch zurückgenommen (inkl. Direct-Puffer aus `cachedDirect`); vorher blieb der letzte Animationsframe auf der Tastatur liegen.
- **Preset neu laden**: Knopf „Neu laden“ neben der Preset-Auswahl lädt das gewählte Preset erneut (vorher ging das nur über den Umweg blank → Preset, weil der Spinner beim gleichen Eintrag kein Ereignis liefert).
- **„#“-Taste beschriftet**: HID 0x32 (ISO-Taste neben Enter) hat jetzt die deutsche Beschriftung „#“ (fehlte in der QWERTZ-Tabelle).

### Changed

- **`Colors.json` im Asset auf den neuesten Stand** vom Arbeitsgerät übernommen (72 Druckfarben). Regel im Design: vor jedem Build das neueste `Colors.json` vom Gerät ins Asset übernehmen; Endnutzer können das eingebaute Preset nicht ändern.

[0.32.9]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.9

## [0.32.8] - 2026-12-23

CapsLock- und Mute-Anzeige nutzen die Druckfarbe.

### Added

- **Neues eingebautes Standard-Preset „Colors“** (ersetzt „Bunt“): ähnliche Farben, aber mit **72 Druckfarben** statt 61 (Asset `assets/presets/Colors.json`; `Bunt.json` als Asset entfernt). Eigene gespeicherte Presets bleiben unberührt.
- **CapsLock-/Mute-Zustand in Druckfarbe**: Solange CapsLock aktiv ist, wird die Caps-Taste in ihrer Druckfarbe gehalten (statt der festen weißen Firmware-Anzeige), ebenso die Mute-Taste (Fn+F10, `KEY_MUTE` vom Consumer-Control-Interface) solange Stummgeschaltet ist. Beim Ausschalten kehrt die Basisfarbe zurück; ohne gesetzte Druckfarbe bleibt das bisherige Verhalten. Der Tastatur-Listener liest dafür zusätzlich das Consumer-Control-Interface (`event7`), System-Control bleibt außen vor.

[0.32.8]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.8

## [0.32.7] - 2026-12-23

Tastenreaktive Software-Effekte (Splash & Co.) laufen jetzt auch im Dienst weiter.

### Fixed

- **Dienst-Mix reagiert auf echte Tastendrücke**: `LightingService` meldet sich am `InputHub` und gibt Key-Hits an den Software-Engine weiter (evdev-Code → Keycode → LED, im Main-Handler serialisiert). Vorher bekam der Engine nur die Vorschau im Muster-Tab Hits; nach „Behalten“ blieben Splash/Solid Splash (39–42), Heatmap, Reactive, Pixel Rain & Co. dunkel — sichtbar waren nur noch die Druckfarben.
- **Muster-Tab am gemeinsamen Leser**: die Effekt-Vorschau nutzt jetzt ebenfalls `InputHub` statt eines eigenen `InputListener` (zwei Leser stahlen sich gegenseitig die Tastenereignisse) und gibt Hits über den Main-Handler an den Engine.
- **Tastatur-Vorschau zeigt wieder QWERTZ** bei deutscher Oberfläche: liefert Androids physische Tastaturbelegung noch das US-QWERTY (keine deutsche Hardware-Keymap eingestellt, `KEYCODE_Y` → „y“), fällt `OsKeyLabels` auf die eingebaute deutsche Tabelle zurück, statt QWERTY anzuzeigen.
- **Druckfarben-Basis bei Software-Mix geschützt**: Animations-/Mix-Frames (`sendDirectLeds(frame, false)`) überschreiben nicht mehr die Basisfarben (`cachedDirect`). Vorher wurde ein dunkles Splash-Frame zur „Basisfarbe“; wer danach eine Taste drückte, bekam sie nach dem Loslassen schwarz zurück (z. B. „7“ und „Z“) — obwohl das Preset sie farbig hat.

[0.32.7]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.7

## [0.32.6] - 2026-12-22

Non-Root-USB-Host (8.8): LED-Steuerung ohne Shizuku/Root über `UsbManager`.

### Added

- **USB-Zugriff auf die Tastatur** (`UsbHid`): findet die Tastatur über `UsbManager` (2e8a:0011/0010), wählt das Vial-Interface (32-Byte-Interrupt-IN + 32-Byte-Interrupt-OUT, Interface 1), fordert mit `requestPermission` die USB-Berechtigung an und beansprucht nur dieses Interface (`claimInterface(vial, true)`); VIA/Vial-Befehle laufen über `bulkTransfer` (33-Byte-Report → 32 Byte Antwort).
- **Transport-Weiche in `Keyboard`**: USB zuerst, Root-hidraw als Rückfall (`hidOpen`/`hidExchange`); `canControl()` prüft USB-Berechtigung **oder** Shizuku, Licht/Muster/Dienst-Restore und Firmware-Erkennung nutzen das.
- **Info-Tab**: Zeile „USB: erlaubt/fehlt/nicht gefunden“, Knopf „USB-Zugriff erlauben“; die Protokollzeile nennt `USB (UsbManager)` statt `/dev/hidraw*`.

### Fixed (Entwurf)

- `UsbHid`-Drain blockierte bei `timeout = 0` (unendlich) — jetzt kurzer Timeout, höchstens vier Pakete.

### Gemessen am Gerät

- Mit beanspruchtem Interface 1: **usbhid bleibt an `3-2:1.0` (Boot-Tastatur) und `3-2:1.2` (System/Consumer) gebunden** — `hidraw2`/`hidraw5` und `event5`–`event8` bleiben; nur das Vial-`hidraw` (Interface 1) verschwindet, solange die App zugreift. Tippen bleibt unberührt.
- VIA-Antwort über USB: „VIA 9 · Vial 6 · VialRGB 1 (max 255) · 85 LEDs · USB (UsbManager)“; Farb-Schreibtest („Alle“ + Farbe) meldet „Vorschau an die Tastatur gesendet“.

[0.32.6]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.6

## [0.32.5] - 2026-12-22

Dev-Logging vollständig entfernt (8.10) — die App schreibt keine System-Logs mehr.

### Removed

- **Gesamtes Logging aus dem App-Code**: `DevLog` samt Aufrufen im Eingabepfad (`InputListener`, `InputRuntime`) und alle Diagnose-`Log.*` in `Keyboard` und `FirmwareFetch` sind gelöscht; `app/src/main` enthält kein `android.util.Log` und kein `DevLog` mehr. Kein Tasten-Logging, keine Log-Strings, keine Hilfsmethoden — ohne Funktionsverlust (`javac`- und Gerätetest grün). `buildFeatures.buildConfig` wieder entfernt.
- Roadmap bereinigt: alles Erledigte ist aus `roadmap.md`/`roadmap.en.md` entfernt und steht im Changelog.

[0.32.5]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.5

## [0.32.4] - 2026-12-22

Sekunden-Countdown im Tastatur-Eingabetest.

### Added

- **Info-Tab „Tastatur-Eingabe testen (8 s)“**: zeigt jetzt einen Sekunden-Countdown von 8 auf 0 („noch 7 s …“), die gedrückten Tasten darunter; am Ende „Eingabetest beendet“. Weiterhin nur Bildschirmanzeige — kein Log, keine Datei.

[0.32.4]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.4

## [0.32.3] - 2026-12-22

Kürzel-Aufnahme und hängende Druckfarben behoben.

### Fixed

- **Ein gemeinsamer Tastenleser** (`InputHub`): Dienst-Laufzeit und Kürzel-Dialog haben sich bisher denselben hidraw-/`/dev/input`-Deskriptor geteilt und sich gegenseitig Tastenereignisse weggenommen — die Kürzel-Aufnahme „nahm" keine Eingabe an, und Key-Ups gingen verloren. Jetzt liest genau ein `InputListener`, verteilt an alle Abnehmer.
- **Tastatur-Ereignisknoten werden dynamisch gesucht** (Gerätename enthält „Keyboard", ohne „Control") statt fest `/dev/input/event5`/`event8` — nach Neu-Enumerierung (USB-Reset, Firmware-Flash) stimmen die Nummern wieder.
- **Dedupe verwirft kein Key-Up mehr**: nur identische (Code + Richtung) Doppelungen innerhalb 60 ms werden gefiltert; ein schnelles Drücken→Loslassen verliert sein Up nicht mehr.
- **Wächter für verlorene Key-Ups**: ohne Up und ohne Auto-Repeat wird die Druckfarbe einer Taste nach 1,5 s auf ihre Basisfarbe zurückgesetzt (Auto-Repeat hält sie am Leben).
- **Kein Tasten-Logging im Release**: Key-Events werden nur noch in Debug-Builds über `DevLog` protokolliert (`BuildConfig.DEBUG`); Release-APKs sind still. Das Dev-Logging wird vor 1.0.0 komplett entfernt (Roadmap 8.10).

[0.32.3]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.3

## [0.32.2] - 2026-12-22

Kleine Optik-Nachträge (8.1).

### Fixed

- **Muster-Namen im englischen Locale** übersetzt: Rainbow, Warm gradient, Wave, Zones, Checkerboard (`pattern_names`-Array in `values/` und `values-de/`; Auswahl läuft über den Index statt über den Namen).
- **Platzhalterzeile auf der Info-Seite entfernt** („Permissions and device details will appear here.“) samt der ungenutzten Platzhalter-Reste (`PlaceholderFragment`, `fragment_placeholder.xml`, vier `*_placeholder`-Strings).

[0.32.2]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.2

## [0.32.1] - 2026-12-22

Muster-Tab übersichtlicher: zwei Unterreiter.

### Changed

- **Muster-Tab in zwei Unterreiter geteilt**: **Farbmuster** (die 5 Muster-Kacheln mit „Duplizieren“) und **Effekte** (44 Effekt-Kacheln plus „Kein Effekt — nur die Farben“ kompakt links oben). Die Farbwahl-Reihe enthält nur noch „Farbe: Standard (Firmware)“ und „Farbe: eigenes Preset…“; Vorschau, Behalten/Zurücksetzen, Hinweis und Tempo-Regler bleiben für beide Reiter oben.

[0.32.1]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.1

## [0.32.0] - 2026-12-22

Farbmuster duplizieren, Preset „blank" mit Übergang, Tempo-Regler, Hinweis, Vorabfassung.

### Added

- **Duplizieren aus der Galerie** (7.3): die 5 Farbmuster stehen im Muster-Tab als Kacheln mit Vorschaubild; „Duplizieren" öffnet den Licht-Editor mit den Farben, tippen auf den Namen nutzt das Muster als Farbe für einen Effekt.
- **Leeres Preset „blank"** (7b.2) am Ende der Preset-Auswahl: setzt alle LEDs auf aus und leert die Druckfarben.
- **Übergang beim Preset-Wechsel** (7b.3): in der Vorschau wischt „blank" von oben über das alte Bild, dann ploppen die Tasten in der Presetfarbe auf; die Tastatur bekommt den Endzustand.
- **Tempo-Regler 0–255** (8.5) im Muster-Tab für Firmware-Effekt und Software-Frames.
- **Hinweis-Satz** unter der Farbwahl im Muster-Tab (8.6): eigenes Preset = App rechnet (läuft, solange App/Dienst aktiv sind), Standard = Tastatur selbst.
- **Beschriftete Bottom-Navigation** (8.7).

### Changed

- **Preset laden lädt nur, was im Preset steht** (7b.1): ein Preset ohne Druckfarben leert die Druckfarben (Import ebenso).
- **„Kein Effekt — nur die Farben"** ist kurz und steht links neben „Farbe: Standard (Firmware)".

### Fixed

- **Vorschaubilder der Farbmuster**: Zeilen aus der Keymap (`row`) statt der rohen y-Koordinate — saubere Reihen, keine verschobenen/fehlenden Kacheln.

[0.32.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.0

## [0.31.0] - 2026-12-22

Druckfarben im Preset, Standard-Preset „Bunt“, Preset-Dropdown, README DE/EN.

### Added

- **Druckfarben im Preset-JSON** (`"press":[[idx,h,s,v],…]`): beim Speichern/Export mitgeschrieben, beim Laden/Import übernommen; eigenes Preset, das `Bunt` verdeckt, überdeckt das Standard-Preset nicht mehr (Namen erhalten „(1)“, „(2)“ …).
- **Standard-Preset „Bunt“** als App-Asset (`assets/presets/Bunt.json`, 85 Farben + Druckfarben); Standard-Presets sind schreibgeschützt.
- **Preset-Dropdown** über der Tastatur (unter „Licht“); Knopf „Preset laden“ entfernt.
- **README** auf 0.31.0 bereinigt, `README-de.md`, frische Screenshots EN/DE (0.31.0).

### Fixed

- Druckfarben werden beim Laden eines Presets ohne Druckfarben nicht mehr gelöscht.

## [0.30.0] - 2026-12-22

- **Tastatur-Beschriftung aus dem OS-Layout** (`KeyCharacterMap`): die Vorschau zeigt QWERTZ/QWERTY/kyrillisch usw. wie Android selbst; Sonderzeichen aus der eingebauten Tabelle.

[0.31.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.31.0
[0.30.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.30.0

## [0.29.0] - 2026-12-21

Hinweis bei alter Firmware, Doppel-Animation behoben.

### Added

- **Erster Start mit Firmware < 1.20**: Die App erkennt es (`Keyboard.detect` → `bcdDevice`)
  und zeigt einmal je Firmware-Version einen Dialog: „Tastatur-Firmware 1.11 ist zu alt —
  die RGB-Beleuchtung lässt sich erst ab 1.20 steuern …“ mit **„Firmware jetzt
  aktualisieren“** (öffnet den Firmware-Tab) und „Später“.
- **Doppel-Animation**: Startet eine Effekt-Vorschau, wird ein evtl. im Hintergrunddienst
  laufender Mix (`LightingService.stopMix`) vorher beendet — vorher liefen zwei
  Animationen gleichzeitig (Vorschau + Dienst-Mix nach „Behalten“) und die LEDs
  flackerten unkontrolliert, besonders bei schnellem Durchklicken.
- **Galerie-Kacheln** auf feste Bildhöhe (52 dp) gesetzt — vorher wurden die
  Vorschaubilder auf volle Breite gestreckt.

[0.29.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.29.0

## [0.28.0] - 2026-12-21

Sprache im Menü, Preset-Dropdown, Druckfarben-Fix, Effekt-Galerie mit Bildern (7.1).

### Added

- **Sprache manuell** (Überlaufmenü → „Sprache“): Systemsprache (Vorgabe), Deutsch, English
  – sofort wirksam (`AppLanguage`, `attachBaseContext`).
- **Preset-Dropdown unter der Tastatur** (Licht-Tab): „Preset:“ zeigt die gespeicherten
  Presets (derzeit „Bunt“) und lädt das gewählte; aktualisiert sich nach Speichern und
  Import.
- **Effekt-Galerie (7.1)**: Muster-Tab zeigt die 44 Effekte als Kacheln (2 Spalten) mit
  gemaltem Vorschaubild (`EffectThumb`, aus der LED-Geometrie) und Namen.

### Fixed

- **Druckfarbe blieb manchmal hängen**: Ein schneller zweiter Anschlag las die eigene
  Druckfarbe als „Basisfarbe“ (weil die 250-ms-Rückstellung noch offen war) und die Taste
  blieb in der Druckfarbe. Jetzt bleibt die gemerkte Basisfarbe über die Druck-Sitzung
  erhalten, eine offene Rückstellung wird beim erneuten Anschlag abgebrochen, und die
  Rückstellung läuft über einen eigenen Scheduler statt über den Main-Looper.

[0.28.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.28.0

## [0.27.0] - 2026-12-21

„Empfohlen“ ist die neueste Version (per Manifest übersteuerbar); Hinweis zum Downgrade.

### Added

- **Manifest-Feld `recommended`** (Vorgabe = `latest`): „empfohlen“ ist damit immer die
  neueste Version; hat eine neue Fassung bekannte Probleme, kann sie auf eine ältere
  gesetzt werden, ohne sie aus der Liste zu nehmen. `evaluate` und die Vorschlagsliste
  richten sich nach `recommended` (empfohlene steht oben). Unit-Test: `latest 1.21` +
  `recommended 1.20` → 1.20 gilt als aktuell, 1.11 bekommt ein Update angeboten.
- **Hinweis im Firmware-Tab**: „Jede aufgeführte Version lässt sich jederzeit flashen —
  nach oben wie nach unten (Downgrade inklusive). Versionen unter 1.20 haben keine
  RGB-Steuerung.“

[0.27.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.27.0

## [0.26.0] - 2026-12-21

„Werkszustand“ richtet sich nach der Firmware, die beim ersten Start erkannt wurde.

### Changed

- **`FirstSeen`**: beim ersten Erkennen der Tastatur wird deren Firmware-Version in den
  Prefs gespeichert (`first_firmware`); nur dieser Stand bekommt im Dropdown
  „(Werkszustand …)“. Ein Gerät, das schon mit 1.20 ausgeliefert wurde, zeigt dann
  „1.20 (empfohlen, Werkszustand)“, ein Gerät mit 1.11 wie unseres weiterhin
  „1.11 (Werkszustand, keine RGB-Steuerung)“. Frühere Stände ohne Marke heißen „älter“.

[0.26.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.26.0

## [0.25.0] - 2026-12-21

Firmware-Liste: nur 1.11 ist Werkszustand; README mit Bedienungsanleitung.

### Fixed

- **Dropdown-Beschriftung**: Nur **1.11** trägt „(Werkszustand, keine RGB-Steuerung)“
  (so wurde der Pi 500+ ausgeliefert, am Gerät gemessen vor dem Update); **1.10** heißt
  jetzt „(älter, keine RGB-Steuerung)“.

### Added

- **README „How to use“**: Schritt-für-Schritt-Erklärung aller Funktionen — erste
  Schritte mit Shizuku, Tasten auswählen und färben, **Übernehmen** (und warum eine
  Farbe sonst nur Vorschau bleibt), Rückgängig/Abbrechen, Helligkeit/globaler Farbton,
  Pipette, Farbhistorie, Druckfarben, Presets speichern/überschreiben/exportieren,
  Effekte mit Behalten/Zurücksetzen und Farbquelle, Licht an/aus + Kürzel, Hintergrund-
  dienst, Firmware-Update/Flash/Downgrade.
- README-Abschnitte „Firmware“ und „Planned“ auf den Stand 0.25.0 gebracht.

[0.25.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.25.0

## [0.24.0] - 2026-12-21

Pipette liest die Druckfarbe, Presets überschreibbar; Roadmap/Entwürfe ergänzt.

### Fixed

- **Pipette im Druckfarben-Modus**: Bei aktivem Schalter „Druckfarbe“ liest die Pipette
  jetzt die **Druckfarbe** der angetippten Taste (`PressColours.get`) statt der
  Hauptfarbe; hat die Taste keine, meldet sie „Diese Taste hat keine Druckfarbe“.
- **Bestehendes Preset überschreiben**: „Als Preset speichern“ zeigt zuerst die
  vorhandenen Presets plus „Neues Preset…“; bei einer vorhandenen folgt der Dialog
  „… überschreiben?“ — kein Neuanlegen mehr nötig.

### Changed

- README: Abschnitt „Built with“ (entwickelt/getestet auf dem Pi 500+ mit eigenem
  ci-runner).
- Roadmap um 9.4–9.7 (Texte/Verteilung, IzzyOnDroid/F-Droid, ShizuStore-Weg,
  System-App-Option) und 10.8 (AppFunction/Broadcast-Hook) erweitert; Entwürfe für
  KonstaT-Mail und Forum-Post unter `docs/outreach/` abgelegt (noch nicht abgeschickt).

[0.24.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.24.0

## [0.23.0] - 2026-12-21

Licht an/aus bleibt aus, wenn es aus ist (Press-Colour-Bug).

### Fixed

- **Tasten mit Druckfarbe schalteten das Licht wieder ein**: Nach „Licht aus“ (Effekt OFF)
  rief jeder Tastendruck mit Druckfarbe `ensureDirect()` → Preset 7 zurück auf DIRECT;
  damit war das Licht wieder an, und das Kürzel schaltete beim nächsten Druck wieder aus.
  Log-Beleg: `press latency 6–9 ms` bei jedem Tastendruck, ohne Fehlerzeilen.
  Fix: `Keyboard.lightingOff` (gesetzt von `setLightingOn(false)`, zurückgesetzt von
  `setLightingOn(true)`/`applyEffect`/`setDirectMode` und beim Lesen von `currentEffect()`);
  `ensureDirect()` liefert bei ausgeschaltetem Licht `false`, `handlePressColour` kehrt
  dann sofort zurück.

[0.23.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.23.0

## [0.22.0] - 2026-12-21

Eingebaute Farbmuster (7.2) und automatisches GitHub-Release bei Tag-Push (8.4).

### Added

- **`PatternLibrary`**: fünf eingebaute Muster, aus der LED-Geometrie erzeugt
  (Regenbogen, Verlauf warm, Welle, Zonen, Schachbrett) — im Muster-Tab unter
  „Farbe: eigenes Preset…“ ganz oben mit ★ wählbar; sie wirken wie eigene Presets
  (Effekt darüber, Behalten/Zurücksetzen). Unit-Tests prüfen HSV-Bereiche.
- **Workflow**: `on: push: tags: v*` baut die APK und legt per `gh release create`
  ein GitHub-Release mit der signierten APK an (`release`-Job, `contents: write`).

[0.22.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.22.0

## [0.21.0] - 2026-12-21

Firmware-Manager: Versions-Dropdown mit 1.20 / 1.11 / 1.10 und Direkt-Flash.

### Added

- **Manifest um 1.11 und 1.10 erweitert** (Commit-gepinnte URLs + jsDelivr-Spiegel, Größe,
  sha256; Hashes aus `raspberrypi/keyboard-firmware` berechnet).
- **Dropdown im Firmware-Tab** („1.20 (empfohlen)“, „1.11 (Werkszustand, keine
  RGB-Steuerung)“, „1.10 …“) und Knopf **„Ausgewählte Version flashen“**: Downgrade fragt
  nach („RGB-Steuerung ist unter 1.20 nicht verfügbar. Trotzdem flashen?“), dann wie beim
  Update Download (geprüft) → Flash → Log.
- **Ehrlicher Zustand nach Flash**: Firmware-Flashen setzt das emulierte EEPROM zurück
  (gemessen 1.20→1.11→1.20: Preset 0, Effekt OFF, Licht aus) — die App wendet danach den
  gemerkten Zustand (`LastState`) wieder an.
- **Härtung**: URLs werden vor der Übergabe an die Root-Shell gegen eine Zeichen-Allowlist
  geprüft (`isSafeUrl`), Flash-Parameter (Pfad, Ziel-`bcd`, sha256) gegen Muster
  (`safeParams`) — Tests dafür.

### Verified on device

- 1.20 → 1.11 → 1.20 komplett per Dropdown in der App: `ERFOLG: Firmware 0111 aktiv`
  (Gerät `3-2 0011 0111`, kein `hidraw` 0xFF60), danach `ERFOLG: Firmware 0120 aktiv`
  (Gerät `3-2 0011 0120`, VIAL-Interface wieder da).

[0.21.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.21.0

## [0.20.0] - 2026-12-21

Firmware flashen aus der App (5.5, 5.6) und Neu-Flashen der gleichen Version.

### Added

- **`FirmwareFlasher`**: führt den erprobten Weg als abgekoppeltes Skript mit Root aus —
  UF2-sha256 prüfen, `pinctrl` (121 RUN, 118 BOOTSEL), warten auf USB `2e8a:0003`,
  neues `sd`-Blockgerät finden, vfat nach `/data/local/tmp/rpi-rp2` mounten, `FW.UF2`
  kopieren, `sync`, `umount`, warten auf `2e8a:0011` mit Ziel-`bcdDevice`, notfalls
  Tastatur-Reset per GPIO 121. Protokoll nach `/data/local/tmp/pi500kbd-flash.log`.
- **UI**: nach erfolgreichem Download wird der Knopf zu **„Jetzt flashen“**; der
  Fortschritt (letzte Log-Zeile) erscheint im Ergebnis-Text, endet mit `ERFOLG` oder
  `FEHLGESCHLAGEN: …` (5.6 Fehlerpfad über die Log-Zeile). Danach wird die Tastatur neu
  erkannt.
- **Erneut flashen**: ist die Tastatur schon auf der neuesten Version, zeigt der Knopf
  „… erneut flashen“ an (gleicher Ablauf, gleiche sha-Prüfung) — auch zur Reparatur.
- **`INTERNET`-Berechtigung** im Manifest (Download braucht Netz).
- **Mirror + Wiederholung**: Manifest-Feld `mirror` (jsDelivr-Spiegel derselben Datei,
  geprüft mit identischem sha256); `FirmwareFetch` versucht die Haupt-URL und den Spiegel
  je zweimal — eine DNS-Flaute der Fritzbox (gemessen: „Unable to resolve host
  raw.githubusercontent.com“) bricht den Download nicht mehr ab.

- **`ACCESS_NETWORK_STATE`**-Berechtigung (DNS-Server des aktiven Netzes lesen).
- **Klare Meldung ohne Netz**: erkennt die App „eingeschränkter Netzwerkmodus" (EPERM /
  Unresolved), zeigt sie einen erklärenden Text statt der rohen Ausnahme.
- **Anzeige nach Flash**: nach `ERFOLG` erkennt die App die Tastatur neu (`Keyboard.detect`)
  und zeichnet die Werte (neues `hidrawN` — am Gerät `hidraw3` → `hidraw4`) neu.

- **Root-Helfer als dritter Weg**: blockiert das Gerät das Netz für die App-uid
  (eingeschränkter Netzwerkmodus, gemessen mit `restricted_networking_mode=1`), holt
  `/system/bin/curl` im Shizuku-Root-Kontext die UF2 nach `/data/local/tmp` und die App
  kopiert sie in ihren Cache (`chown` auf ihre uid); Größe- und sha256-Prüfung bleibt
  dieselbe. Damit braucht es keine Handfreigabe auf fremden Geräten.
### Fixed

- **Nach dem Flashen** setzt ein Firmware-Update das emulierte EEPROM der Tastatur zurück
  (gemessen nach 1.20→1.11→1.20: Preset-Index 0, Effekt OFF, Licht aus). Die App wendet
  nach dem Flash den gemerkten Zustand (`LastState`, Firmware-Effekt) wieder an.

[0.20.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.20.0

## [0.19.0] - 2026-12-21

UF2 beschaffen und prüfen (5.4a).

### Added

- **`FirmwareFetch`**: lädt die UF2 der Manifest-URL per HTTPS in den App-Cache
  (`cache/firmware/<layout>-<sha256>.uf2`, Fortschritt in Prozent), prüft **Größe und
  sha256** gegen das Manifest und löscht bei Abweichung (`FetchException`) — nichts
  Ungeprüftes erreicht den Flash. Ein bereits geprüfter Cache-Treffer wird wiederverwendet.
- **„Aktualisieren“** im Firmware-Tab lädt den ersten Plan-Schritt und meldet
  „UF2 geprüft: … (Größe + sha256 ok)“ bzw. den Fehlergrund. Geflasht wird noch nicht
  (Etappe 5.5).
- Unit-Tests für `sha256Hex` („abc“ und leer).

[0.19.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.19.0

## [0.18.0] - 2026-12-21

Firmware-Update-Grundlagen (5.1–5.4): Manifest, Versionsvergleich, Planer, Prüfen-UI.

### Added

- **`assets/firmware/manifest.json`**: Release 1.20 für ISO/ANSI/JIS mit URL, Größe,
  sha256 und `requires`-Feld (Werte aus `raspberrypi/keyboard-firmware`).
- **`FirmwareManifest`**: Parser, Versionsvergleich (`1.20` > `1.11`), Zustand
  (aktuell/Update/keine Verbindung) und `requires`-Ketten-Planer (rekursiv, Zyklus- und
  Fehlererkennung); **Unit-Tests** (`FirmwareManifestTest`, laufen im CI mit
  `testDebugUnitTest`).
- **Firmware-Bildschirm**: Knopf „Firmware Update prüfen“ zeigt Ergebnis und Schritte
  (z. B. „Update verfügbar: 1.20 (installiert 1.11) — Schritte: 1.20“), ohne zu flashen;
  Menüpunkt „Firmware Update prüfen“ öffnet den Tab. „Aktualisieren“ ist sichtbar, aber
  noch deaktiviert (Etappe 5.5). Am Gerät: „Aktuell: 1.20 ist die neueste Version“.

### Fixed

- Unit-Tests brauchten `org.json` auf dem Test-Classpath (der `android.jar`-Stub wirft
  „Method not mocked“); `testImplementation("org.json:json:20240303")` ergänzt.

[0.18.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.18.0

## [0.17.0] - 2026-12-21

Snapshot (10.6) und Licht-aus gegen den Hintergrund-Mix.

### Added

- **Snapshot beim „Behalten“ eines Software-Mixes**: der aktuelle Frame wird zusätzlich
  per `0xFC/0x0D` als Direct-LEDs in die Tastatur geschrieben (Index 7) — nach einem
  Neustart ohne Dienst leuchten die Farben als Standbild.

### Fixed

- **Licht an/aus blieb an, Kürzel wirkte nicht**: Der gestartete Software-Mix im
  Hintergrunddienst schickte weiter Frames (inkl. `ensureDirect`) und drehte das Licht
  wieder ein. Beim Ausschalten wird der Mix jetzt zuerst gestoppt; beim Einschalten wird
  ein gemerkter Mix (`LastState` mode=mix) wieder gestartet.

[0.17.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.17.0

## [0.16.0] - 2026-12-20

Hintergrunddienst (10.5): Kürzel, Druckfarben und Software-Mix laufen bei geschlossener App weiter.

### Added

- **`LightingService`** (Foreground-Service, `specialUse`, mit Benachrichtigung): besitzt
  den `InputRuntime` (Kürzel Licht an/aus, Druckfarben) und spielt einen Software-Mix
  (Effekt über eigenes Preset, 60-ms-Frames) ab, auch wenn die Activity geschlossen ist.
- **`BootReceiver`** (`BOOT_COMPLETED`): startet den Dienst nach dem Neustart wieder und
  nimmt einen gemerkten Mix (`LastState` mode=mix) wieder auf.
- „Behalten“ eines Software-Mixes startet den Dienst-Mix; „Zurücksetzen“ stoppt ihn.

[0.16.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.16.0

## [0.15.0] - 2026-12-20

Latenz gemessen (10.4) und Tastenhaltung für den Hintergrunddienst vorbereitet.

### Changed

- **`InputRuntime`**: Tastatur-Listener, Kürzel Licht an/aus und Druckfarben sind in einer
  Klasse gebündelt (`start(context)`/`stop()`, ohne UI-Abhängigkeit) — ein
  Foreground-Service (10.5) kann sie später übernehmen.
- **`Keyboard.ensureDirect()`**: Direct-Modus wird nur gesetzt, wenn er nicht schon gilt
  (spart zwei HID-Kommandos je Tastendruck); `UserService.inputRead` wartet mit `poll()`
  statt 4-ms-Schlaf.

### Measured

- **10.4 Latenz Anschlag → Druckfarbe an der LED** (App-Sicht: Tastenereignis bis
  Einzel-LED-Fastset mit Echo): **6–7 ms** im Mittel (erster Druck 19 ms) — Ziel < 30 ms
  erfüllt.

[0.15.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.15.0

## [0.14.1] - 2026-12-20

### Changed

- **Druckfarbe sichtbar in der Vorschau**: Tasten mit einer Druckfarbe zeigen ihr Kürzel
  jetzt **fett, unterstrichen und in der Druckfarbe** (vorher war die Druckfarbe nur
  gespeichert, nicht sichtbar).
- **Druckfarbe bleibt mindestens 250 ms sichtbar** (auch beim kurzen Tippen); Tastenhandler
  mit In-Memory-Caches (Keymap, Druckfarben, Direct-Puffer) und serieller Abarbeitung —
  kein Prefs-Lesen und kein voller `readDirectLeds` mehr je Tastendruck.

[0.14.1]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.14.1

## [0.14.0] - 2026-12-20

Druckfarben (10.3). Auf dem Pi 500+ geprüft.

### Added

- **Druckfarben**: pro Taste eine zweite Farbe — beim Drücken leuchtet die LED in der
  Druckfarbe, beim Loslassen wieder in ihrer Basisfarbe (`PressColours` in den Prefs,
  `Keyboard.sendSingleLed` = Direct-Fastset mit 1 LED, `MainActivity.handlePressColour`
  am Input-Listener; Linux-Keycode → VIA-Keycode → LED über das Keymap).
  Schalter „Druckfarbe“ auf der Licht-Seite: jede Farbwahl setzt die Druckfarbe der
  ausgewählten Tasten; Langdruck löscht alle Druckfarben.

### Fixed

- `InputListener` wiederholt `inputOpen`, wenn der Shizuku-Dienst beim App-Start noch
  bindet (vorher gab der Listener endgültig auf).
- `handlePressColour` lädt die Keymap nach (`Keyboard.detect()`), falls noch nicht
  erkannt.

[0.14.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.14.0

## [0.13.0] - 2026-12-20

Zustand merken (4.5) und Latenz gemessen (2.5).

### Added

- **Zustand merken**: „Behalten“ merkt den letzten Zustand (`LastState`: Effekt bzw.
  Effekt+Preset, „Übernehmen“ = Direct). Beim App-Start wird ein gemerkter Firmware-Effekt
  erneut angewendet (`MainActivity.restoreLastState`), und der Muster-Tab öffnet ihn
  wieder als Vorschau.

### Measured

- **2.5 Latenz**: 100 Direct-Fastset-Pakete über den offenen `hidraw`-FD: 2,54 ms je Paket
  (max 10,1 ms), ein Frame (10 Pakete) 25,4 ms — unter der Vorgabe von 5 ms/Paket.

[0.13.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.13.0

## [0.12.0] - 2026-12-20

RAINDROPS über eigenes Preset sichtbar.

### Fixed

- **RAINDROPS im Custom-Modus**: Die getroffene LED (Trigger ~18 ms, QMK bei Speed 128)
  schaltet jetzt kurz aus (v = 0) und kommt nach 180 ms auf ihre Preset-Farbe zurück —
  vorher änderte sich nur der Hue minimal und war über einem bunten Preset nicht zu
  sehen. Firmware-Standardfarbe behält das QMK-Verhalten (Hue-Nudge).

[0.12.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.12.0

## [0.11.0] - 2026-12-20

Muster-Tab: „Kein Effekt“ und sauberer Wechsel zwischen Vorschauen.

### Added

- **„Kein Effekt — nur die Farben“** als erster Eintrag der Effektliste: schaltet auf
  Direct (nur Per-Tasten-Farben/Preset, kein Effekt) — in beiden Farbmodi.

### Fixed

- **Überlappende Vorschauen beim schnellen Wechseln**: Der Send-Thread jeder Vorschau
  plante den nächsten Tick bedingungslos neu → beim Wechsel liefen zwei (oder mehr)
  Tick-Ketten parallel (doppelte Frame-Rate, „Disco“). Jetzt schützt ein
  Generationszähler (`softwareGen`) Ticks und Sends; `stopAnimation()` beendet die
  Software-Schleife mit; beim Wechsel auf Firmware-Standard wird die Engine mit der
  richtigen Basis neu erzeugt.

[0.11.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.11.0

## [0.10.0] - 2026-12-20

Effekt-Engine nach QMK-Vorlage (kein Flackern mehr). Auf dem Pi 500+ geprüft.

### Changed

- **`SoftwareEffect.Engine`** ersetzt die Standbild-Näherung (`EffectPreview`): alle 45
  VialRGB-Effekte sind aus den QMK-Quellen nachgebildet (`vial-qmk/quantum/rgb_matrix/
  animations/*.h`) — zustandsbehaftete Effekte (Pixel Rain, Pixel Fractal, Raindrops,
  Jellybean, Digital Rain, Typing Heatmap) führen ihren Puffer und ändern pro Tick nur
  die vorgesehenen LEDs; key-reaktive Effekte (Solid Reactive\*, Splash\*) reagieren auf
  echte Tastendrücke (InputListener, Linux-Code → VIA-Code → LED).
- **QMK-Speed 128** (Standard) für Firmware-Effekt und Software-Frames — vorher 255
  (Maximum, wirkte wie „Disco“).
- **Frame-Synchronisation**: Direct-Modus einmal beim Start, dann strikt ein Frame pro
  Sendung (nächster Tick 20 ms nach dem Senden); Vorschau zeigt genau den Frame, der
  auf der Tastatur liegt.

### Fixed

- Splash-Welle: `tick − dist` als `uint16_t` (Unterlauf → 255 → kein Licht) korrekt
  nachgebildet; zuvor leuchteten alle LEDs statt der Welle.
- Recon-Dokument [`docs/research/qmk-effects-recon.md`](research/qmk-effects-recon.md)
  mit Tabelle aller 45 Effekte.

[0.10.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.10.0

## [0.9.0] - 2026-12-20

Effekt über eigenes Preset (Software-Animation). Auf dem Pi 500+ geprüft.

### Added

- **Farbe im Muster-Tab: Standard (Firmware) oder eigenes Preset** — statt einzelner
  Farbfelder wählt man eines der gespeicherten Presets (z. B. „Bunt“). Der Effekt
  (z. B. Solid Splash, Pixel Rain, Gradient …) wird dann **über die Preset-Farben**
  gelegt: `SoftwareEffect` übernimmt die Bewegung des Effekts (Farbton-Versatz,
  Sättigungs-/Helligkeitswelle) auf die HSV-Werte des Presets; die App schickt die
  Frames (60 ms) per Direct-Fastset. Das Preset bleibt unverändert.
- **Behalten** merkt sich Effekt + Preset in den App-Prefs (`mix_effect`, `mix_preset`);
  **Zurücksetzen** stoppt die Animation und stellt die vorherigen Farben her.

### Fixed

- Software-Vorschau startete nicht (Race: `previewActive` wurde asynchron gesetzt,
  der erste Tick brach ab).
- Zwei Compile-Fehler im Zwischenstand (doppelte `selectColor`-Methode, roher
  Apostroph in `strings.xml`).

[0.9.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.9.0

## [0.8.0] - 2026-12-20

Helligkeit, globaler Farbton und Auswahl-Knöpfe. Auf dem Pi 500+ geprüft.

### Added

- **Helligkeit** — Slider auf der Licht-Seite; liest `0xFC/0x09`, schreibt `0xFC/0x0A`
  (0–255) und ändert die Tastatur sofort (am Gerät gemessen: 255 → 114).
- **Farbton global** — Regenbogen-Leiste (`0xFC/0x07`/`0xFC/0x08`); wirkt auf
  Firmware-Effekte, die den globalen Farbton nutzen (gemessen: Wert 41).
- **Alle / Keine** — Auswahl-Knöpfe unter der Vorschau (Alle wählt 85 LEDs).
- README aktualisiert (Stand 0.7.0/0.8.0, Screenshots der vier Tabs).

[0.8.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.8.0

## [0.7.0] - 2026-12-20

Firmware-Effekte, Tastenkürzel und Farbhilfen. Auf dem Pi 500+ geprüft.

### Added

- **Muster-Tab: Firmware-Effekte** — Liste der 44 Effekte (VialRGB); Antippen ist
  **Vorschau** auf der Tastatur (Preset 7), „Behalten“ speichert den Index, „Zurücksetzen“
  stellt den vorherigen Zustand wieder her. Effektfarbe wählbar: **Standard (Firmware)**
  oder eigene Farbe (Hue), ohne die eigenen Tasten-Farben zu überschreiben.
- **Animierte Effekt-Vorschau** im Muster-Tab — `EffectPreview` rechnet die Effekt-Logik
  (Gradient, Breathing, Band, Cycle, Spiral, Rain …) aus der LED-Geometrie nach, in
  der Farbe, die der Effekt tatsächlich nutzt (Standard = globaler Hue, sonst eigene Farbe).
- **Tastenkürzel Licht an/aus** — Standard **Strg+Alt+F6**, änderbar über
  „Kürzel: …“ auf der Licht-Seite (Aufnahme-Dialog); wirkt per Eingabe-Listener
  (`/dev/input/event5`/`event8`, ohne `EVIOCGRAB`).
- **Pipette** — Farbe einer Taste aus der Vorschau aufnehmen und auf die Auswahl anwenden.
- **Farbhistorie** — die letzten 10 selbst gemischten Farben („Zuletzt gemischt“),
  Antippen wendet sie an.

### Fixed

- Absturz beim Öffnen des Muster-Tabs (`requireView()` in `onCreateView`).

[0.7.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.7.0

## [0.6.0] - 2026-12-20

Licht-Steuerung: an/aus, rückgängig, abbrechen, eigene Presets mit Datei-Export/-Import.
Auf dem Pi 500+ geprüft.

### Added

- **Licht an/aus** — eigener Knopf schaltet global zwischen Effekt OFF und DIRECT um,
  ohne den Direct-LED-Puffer oder ein Preset zu verändern; Zustand wird beim Öffnen
  aus der Tastatur gelesen (Effekt 0 = aus).
- **Rückgängig / Abbrechen** — *Rückgängig* stellt den Zustand vor der letzten
  Farbänderung wieder her; *Abbrechen* holt die gespeicherten Direct-LEDs (`0xFC/0x0E`)
  und den gespeicherten Preset-Index zurück und leert die Auswahl.
- **Eigene Presets** — `PatternStore` legt je Preset eine JSON-Datei an
  (`files/presets/<name>.json`, Format `pi500kbd-preset` v1 mit 255 HSV-Werten);
  Knöpfe „Als Preset speichern“, „Preset laden“, „Exportieren“, „Importieren“
  (Android-Dateiauswahl).
- **Auswahl leeren nach „Übernehmen“** — die nächste Farbwahl trifft nur neu
  angetippte Tasten.

### Fixed

- **Weiß blieb dunkel / „Senden fehlgeschlagen“ / „Speichern fehlgeschlagen“** —
  Ursache war ein Antwort-Queue-Desync im `hidraw`-Puffer: veraltete Reports ließen
  jede Antwort eins hinterherlaufen, `0xFC/0x06` (SET_MODE) bekam keine passende
  Antwort mehr. `UserService.hidExchange` öffnet jetzt nicht-blockierend, verwirft
  vor jedem Kommando veraltete Reports und wartet bis 400 ms auf die Antwort.

[0.6.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.6.0

## [0.5.0] - 2026-12-20

Licht-Steuerung mit Palette, Malpalette und Sofort-Vorschau. Auf dem Pi 500+ geprüft.

### Added

- **Echter Zustand im Bild** — die Licht-Seite liest die direkten LED-Farben aus der
  Tastatur (`0xFC/0x0B`) und zeigt sie als HSV: v=0 schwarz/aus, s=0 weiß (nur Licht).
- **Farbpalette** rechts neben der Vorschau: 12 quadratische Felder (52 dp, eng
  gesetzt), Weiß/Rot/Orange/Gelb/Limette/Grün/Cyan/Blau/Violett/Magenta/Pink/Aus.
- **Malpalette** — Farbton-Leiste (`HueBarView`) und Sättigungs-/Helligkeitsfeld
  (`ColorPickerView`, wie im Malprogramm) mit Marker und Mischfeld-Vorschau.
- **Sofort-Vorschau auf der echten Tastatur** — Farbe wählen färbt die ausgewählten
  Tasten in der Vorschau und sofort an der Tastatur (Direct-Modus Preset 7,
  Direct-Fastset `0x07/0x42`, 9 LEDs/Paket; während des Ziehens auf 150 ms gedrosselt).
- **„Übernehmen“** speichert die Direct-LEDs (`0xFC/0x0D`) und den Preset-Index
  (`0xFC/0x04`, save=1) im EEPROM der Tastatur.

### Fixed

- Absturz beim Öffnen der Licht-Seite (`int[]`→`float[]`-Kopie in `setHsvState`).
- Absturz in `InfoFragment`, wenn der Tab während des Hintergrund-Threads verlassen
  wurde (`getString` auf abgetrenntem Fragment).
- Speicher-Reihenfolge: `saveLighting` speichert erst die Direct-LEDs, dann den
  Preset-Index — vorher lud `setCurrentPresetIndex(7, save=1)` die alten Werte zurück.

[0.5.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.5.0

## [0.4.0] - 2026-12-20

Etappe 3: Vorschau (KeyboardView). Auf dem Pi 500+ installiert und geprüft.

### Added

- **`KeyboardView`** — zeichnet die 85 LEDs aus der Hardware-Geometrie mit den
  physischen Tastenformen der Pi-500+-ISO-Belegung: Leertaste 6,25 u, Backspace 2 u,
  Tab 1,5 u, Caps Lock 1,75 u, linke/rechte Shift 1,25/1,75 u, Ctrl/GUI/Alt links
  1,25 u, ISO-Enter als eine durchgehende gerundete L-Form (Radius 0,18 u);
  einheitlicher Abstand 0,14 u; 16 u × 6 Reihen.
- **Tastenbeschriftung DE/EN** — `KeyLabels` erzeugt die Beschriftung aus dem
  VIA-Keymap (`0x04`): Deutsch QWERTZ (Ü Ö Ä ß ´ + # <, Leer …), Englisch QWERTY;
  Wahl über die Systemsprache, Textkontrast nach Helligkeit des Tastenhintergrunds.
- **Licht-Seite** mit Vorschau und Auswahl: Tippen findet die Taste unter dem Finger
  (Hit-Test), setzt einen weißen Auswahlrahmen und zeigt „Ausgewählt: N“.
- **HSV → RGB** pro LED (Zustand 0–255 wie im Protokoll); Testzustand „alle LEDs rot“.

[0.4.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.4.0

## [0.3.0] - 2026-12-20

Etappe 2: Erkennung. Auf dem Pi 500+ installiert und geprüft.

### Added

- **Tastatur-Erkennung** — USB-Gerät `2e8a:0011`/`0010` über sysfs: Modell, Layout
  (ISO/ANSI/JIS), Firmware-Version aus `bcdDevice` (BCD). Firmware-Seite mit Knopf
  „Tastatur erkennen“ zeigt z. B. „Tastatur: Pi 500+ Keyboard (ISO) / Firmware: 1.20“.
- **hidraw dynamisch finden** — alle `/sys/class/hidraw/hidraw*/device/report_descriptor`
  auf Usage Page `0xFF60`/`0x61` + `uevent` auf `2E8A`/`0011` absuchen (kein festes
  `hidraw3`).
- **Protokoll-Info** — VIA-Protokoll (9), Vial-Info (6, UID, VialRGB-Flag), VialRGB
  (1, max. 255), LED-Anzahl (85) auf Firmware- und Info-Seite.
- **LED-Geometrie** — `0x08/0x44` für alle LEDs (x, y, Flags, Row, Col), im Speicher
  gecacht (`Keyboard.getLeds()`).

### Changed

- **UserService hält den hidraw-FD offen** (`hidOpen`/`hidExchange`/`hidClose` über
  AIDL) — kein neuer Prozess pro Report.

[0.3.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.3.0

## [0.2.0] - 2026-12-20

Etappe 1: Shizuku + Root. Auf dem Pi 500+ installiert und geprüft.

### Added

- **Shizuku-Anbindung** — `dev.rikka.shizuku:api/provider:13.1.5`, `API_V23`-Permission
  und `ShizukuProvider` im Manifest; Berechtigungsabfrage beim App-Start und per Knopf.
- **Root über Shizuku UserService** — `IUserService` (AIDL) + `UserService`, von Shizuku
  als root gestartet (`uid=0`, Kontext `u:r:magisk:s0`); `ShizukuShell` bindet ihn und
  fällt ohne Shizuku auf `su` zurück.
- **Info-Seite** — Symbol, Statuszeilen (Shizuku läuft, Berechtigung erteilt,
  Root-Befehl `uid=0` über Shizuku/su), Knöpfe „Shizuku-Berechtigung anfordern“ und
  „Root-Befehl testen (id)“; Texte auf Englisch und Deutsch.

### Changed

- `minSdk 24` (von der Shizuku-Bibliothek verlangt); Signatur V2+V3 (V1 nur bis 0.1.1).

[0.2.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.2.0

## [0.1.1] - 2026-12-20

### Added

- **App-Symbol (Launcher-Icon)** — markenfreie stilisierte RGB-Tastenkappe über
  einer weiß leuchtenden Tastatur mit RGB-Streulicht; adaptives Icon (Vordergrund
  in der 66-dp-Safe-Zone, größter Eckradius 130,1 px) mit eigenem Hintergrund-Layer
  `#0D0E12`, dazu Legacy-Mipmaps mdpi–xxxhdpi (`tools/logo/` erzeugt sie).
- **Logo in der App** — auf der Info-Seite (`drawable-nodpi/logo.png`).

### Changed

- **Name trägt „LED Controller“** — App-Label „Pi 500+ Tastatur LED Controller“
  (Englisch „Pi 500+ Keyboard LED Controller“), APK-Datei
  `pi500plus-keyboard-led-controller-<version>-<buildtype>.apk`.
- `tools/logo/` enthält nur noch die eigenen Generator-Skripte und `logo.svg`;
  das Raspberry-Pi-SVG ist entfernt (Markenrecht, Vorbereitung F-Droid/IzzyOnDroid
  und KonstaKANG).

[0.1.1]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.1.1

## [0.1.0] - 2026-12-20

Erste Fassung: Gerüst der App, signiert ausgeliefert.

### Added

- **Android-Gerüst** — `android/` mit Gradle-Projekt (Java, Material 3,
  compileSdk 35, minSdk 23, Paket `org.pi500kbd.app`); `MainActivity` mit vier
  Zielen (Licht, Muster, Firmware, Info) und Platzhalter-Seiten.
- **Mehrsprachigkeit** — alle Texte aus `strings.xml`, Englisch als Standard,
  Deutsch in `values-de/`.
- **Build-Workflow** — `build-apk` auf GitHub Actions (JDK 21, Gradle 8.9) baut
  Debug- und Release-APK und lädt beide als Artefakt hoch.
- **Signiertes Release** — eigener Release-Keystore (PKCS12, RSA 2048, Alias
  `pi500key`), nur als GitHub-Secrets (`SIGNING_KEYSTORE_BASE64`,
  `SIGNING_KEY_ALIAS`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_PASSWORD`); der
  Workflow dekodiert `keystore.p12` vor dem Build und löscht ihn danach.
  Geprüft: `apksigner verify` meldet V1 + V2 + V3 = true, Signer
  `CN=Smilez1985`; APK per `pm install` auf dem Pi 500+ installiert und gestartet.
- **Dokumentation** — Blaupause (`docs/blaupause`: Design, Roadmap, Changelog) und
  Recherche zum Linux-Tool/Protokoll (`docs/research/linux-treiber-research.md`).

[0.1.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.1.0
