# Roadmap

> **Regeln dieser Datei**
> - Was **fehlt** und was „fertig" heißt. Sonst nichts: keine Befunde, keine Lektionen,
>   keine Historie — die stehen in `design.md` oder im Changelog.
> - **Hier** steht auch alles Fertige, das noch **nicht released** ist (auf dem Weg,
>   noch unversioniert, noch nicht veröffentlicht). Das Changelog hat dafür keinen
>   Platz: dort steht nur, was bereits eine Fassung hat.
> - Erledigtes verlässt die Datei; die Fassung, die es ausgeliefert hat, hält es im
>   Changelog fest.
> - Keine Termine als Versprechen — Abhängigkeiten werden als Abhängigkeit benannt.
> - **Jeder Schritt ist für sich machbar und ein Etappenziel**: klein, prüfbar,
>   abgeschlossen. Eine Etappe ist fertig, wenn alle ihre Schritte fertig sind.
> - Ein Schritt = eine Zeile: **was** getan wird und **woran** man merkt, dass er fertig ist.

---

## Stand: 2026-12-20 — Blaupause und Recherche, kein Code

### Etappe 0 — Gerüst (Baubarkeit)

- [ ] **0.1 Gradle-Projekt** anlegen (Java, Material 3, compileSdk 35, minSdk 24,
      Paket `org.pi500kbd.app`). Fertig: `assembleDebug` baut ein installierbares APK.
- [ ] **0.2 GitHub-Action `build-apk`** (JDK 21, Gradle 8.9) wie im `ci-runner`.
      Fertig: jeder Push auf `main` liefert ein APK-Artefakt.
- [ ] **0.3 App-Gerüst**: `MainActivity` mit Navigation (Licht/Muster/Firmware/Info),
      Material-3-Theme, Platzhalter-Seiten. Fertig: App startet auf dem Pi 500+,
      vier Ziele sind antippbar.
- [ ] **0.4 Mehrsprachigkeit**: alle Texte in `strings.xml` (Englisch Standard,
      Deutsch in `values-de/`), keine festen Texte im Code. Fertig: Systemsprache
      wechseln ändert die Oberfläche vollständig, Englisch und Deutsch vorhanden.

- [ ] **0.5 Signierte Releases**: eigener Release-Keystore (außerhalb des Repos),
      vier GitHub-Secrets, Workflow dekodiert `keystore.p12`, baut `assembleRelease`
      mit V1+V2+V3-Signatur und löscht den Schlüssel wieder. Fertig: ein Push auf
      `main` liefert ein signiertes Release-APK, `apksigner verify` bestätigt die
      Signatur, und die App installiert per Tap auf dem Pi 500+.

### Etappe 1 — Rechte (Shizuku + Root)

- [ ] **1.1 Shizuku-Anbindung**: Abhängigkeit `dev.rikka.shizuku:api`/`:provider`,
      Berechtigungsabfrage + Dialog. Fertig: App fragt Shizuku und zeigt „erteilt".
- [ ] **1.2 `ShizukuShell`**: Root-Befehl ausführen und Ausgabe einsammeln; Rückfall
      auf `su`, wenn Shizuku fehlt. Fertig: `id` liefert `uid=0` und die App zeigt es.
- [ ] **1.3 Rechtestatus-Anzeige** auf dem Startbildschirm (Shizuku läuft/nein,
      erteilt/verweigert, Root ja/nein), mit Knopf „Erneut anfordern".
      Fertig: Zustand stimmt mit der Wirklichkeit; ohne Rechte keine Abstürze.

### Etappe 2 — Erkennung (was hängt dran?)

- [ ] **2.1 Tastatur erkennen**: VID/PID, Produktstring → Modell (500/500+), Layout
      (ISO/ANSI/JIS), Firmware-Version aus `bcdDevice`. Fertig: Karte „Tastatur:
      Pi 500+ Keyboard (ISO), Firmware 1.20" auf dem Firmware-Bildschirm.
- [ ] **2.2 `hidraw` dynamisch finden und öffnen**: alle
      `/sys/class/hidraw/hidraw*/device/report_descriptor` nach VID `2e8a`, PID `0011`
      und Usage Page `0xFF60`/`0x61` absuchen — **kein festes `hidraw3`** (nach
      Update/Reset kann es `hidraw4` sein). Puffer leeren, Testabfrage (`0x01` →
      VIA 9). Fertig: Antwort `01 00 09 …` erscheint auch nach Neu-Erkennung.
- [ ] **2.5 Persistenter HID-Helfer** (Shizuku `UserService` oder dauerhafter
      Root-Prozess) hält den `hidraw`-FD offen; Reports gehen über einen lokalen
      Kanal hin und zurück, kein Prozess-Spawn pro Paket. Fertig: 10 Pakete
      (85 LEDs) in einem Zug, messbar unter 5 ms je Paket (Vorgabe aus Messung:
      offener FD 2,1 ms/Roundtrip, Spawn ~8 ms).
- [ ] **2.3 Vial/VialRGB-Info lesen**: Protokoll 6, VialRGB-Flag, max. Helligkeit,
      LED-Anzahl (85). Fertig: Werte stehen in der Info-Seite.
- [ ] **2.4 LED-Geometrie laden** (`0x44` für 0–84): x, y, Flags, Reihe/Spalte.
      Fertig: Geometrie ist im Speicher, einmalig gecacht.

### Etappe 3 — Vorschau (das Bild)

- [ ] **3.1 `KeyboardView`**: eigenes `View`, zeichnet die 85 LEDs aus der Geometrie
      als Tastenflächen. Fertig: Vorschau zeigt die Tastaturform korrekt.
- [ ] **3.2 Farbmodell HSV → RGB**, Farben aus einem Zustand zeichnen.
      Fertig: Zustand `alle LEDs rot` zeigt eine rote Tastatur.
- [ ] **3.3 Antippen: LED unter dem Finger finden** (Hit-Test) und Auswahlrahmen.
      Fertig: Tippen auf „A" markiert genau „A".

### Etappe 4 — Licht V1 (hell, Farbe, Effekt)

- [ ] **4.1 Helligkeit**: lesen (`0xFC/0x09`), Slider, schreiben (`0xFC/0x0A`).
      Fertig: Slider verändert die Tastatur sofort.
- [ ] **4.2 Hue/Farbe**: lesen/schreiben (`0xFC/0x07/0x08`), Farbwähler.
      Fertig: Farbe ändert sich sofort an der Tastatur.
- [ ] **4.3 Effekt**: 45 Effekte (Liste), anwenden über Modus-Befehl (`0x08/0x41`).
      Fertig: Effekt wechseln wirkt sichtbar.
- [ ] **4.4 An/Aus** (Effekt OFF / Direct dunkel). Fertig: Knopf schaltet die
      Beleuchtung aus und wieder an.
- [ ] **4.5 Zustand merken**: letzter Zustand lokal gespeichert, beim Start
      wiederhergestellt. Fertig: App-Neustart stellt den Zustand wieder her.

### Etappe 5 — Firmware-Update

- [ ] **5.1 Manifest** (`firmware/manifest.json`): 1.20 für ISO/ANSI/JIS mit URL,
      Größe, sha256 und `requires`-Feld; im APK als Asset gebündelt.
      Fertig: Datei ist gültig und wird von der App gelesen.
- [ ] **5.2 Manifest laden + Version vergleichen**: aus dem Repo (mit Netz) oder
      Asset; „aktuell / Update verfügbar / keine Verbindung" als reine Logik.
      Fertig: Tests decken 1.11→1.20, 1.20→1.20, 1.19→1.26 mit `requires:[1.21]`.
- [ ] **5.3 Planer**: `requires`-Kette rekursiv → geordnete Schrittliste.
      Fertig: Unit-Tests für gerade und verkettete Fälle.
- [ ] **5.4 Bildschirm Firmware + Menüpunkt „Firmware Update prüfen"**: Karte mit
      Modell/Version/Ziel, Knopf „Prüfen", Knopf „Aktualisieren". Fertig: Prüfen
      zeigt Ergebnis, ohne zu flashen.
- [ ] **5.4a UF2 beschaffen**: gebündeltes Asset nutzen oder die UF2 von der
      Manifest-URL herunterladen (HTTPS, Fortschritt, App-Cache), Größe + sha256
      gegen das Manifest prüfen; Abweichung = Abbruch vor dem Flash.
      Fertig: Download einer UF2 landet geprüft im Cache, falsche sha wird abgelehnt.
- [ ] **5.5 Flash-Schritt über `ShizukuShell`**: UF2 prüfen → `pinctrl` → warten
      auf `2e8a:0003` und neues Blockgerät → `mount` → kopieren → `sync` →
      `umount` → auf `2e8a:0011` mit Zielversion warten → `0xFF60` prüfen.
      Fertig: Schritt liefert Erfolg/Misserfolg mit Messwerten.
- [ ] **5.6 Fehlerpfad**: Schritt fehlgeschlagen → Diagnose anzeigen, Tastatur-Reset
      versuchen, nichts als Erfolg melden; Hinweis auf Rollback-Datei.
      Fertig: Fehlerfall simuliert (schlechte sha) endet sauber vor dem Flash.
- [ ] **5.7 Gerätetest**: 1.11→1.20 durch die App (oder Rückweg 1.20→1.11→1.20).
      Fertig: App meldet danach 1.20 und LEDs sind steuerbar.

### Etappe 6 — Eigene Muster

- [ ] **6.1 Direct-Fastset senden**: 85 LED-Farben in 9er-Paketen (`0x07/0x42`).
      Fertig: ein selbst gerechnetes Muster erscheint auf der Tastatur.
- [ ] **6.2 Auswahlmodus im `KeyboardView`**: Tippen wählt aus/ab, „Alle"/„Keine",
      sichtbarer Auswahlmodus. Fertig: mehrere Tasten gleichzeitig auswählbar.
- [ ] **6.3 Farbwähler** (Farbrad oder Hue/Sättigung/Helligkeit) mit Vorschau.
      Fertig: gewählte Farbe wird auf ausgewählte Tasten angewendet.
- [ ] **6.4 `PatternStore`**: Muster als JSON app-lokal speichern/laden/umbenennen/
      löschen. Fertig: Speichern und App-Neustart behält das Muster.
- [ ] **6.5 „In Tastatur speichern"/„laden"** (`0xFC/0x0D/0x0E`), soweit das
      Protokoll es zulässt; Grenzen messen. Fertig: Muster überlebt Einschalten.

### Etappe 7 — Galerie (alles Fertige mitnehmen)

- [ ] **7.1 Effekt-Galerie**: alle 45 Firmware-Effekte als Kacheln mit gemaltem
      Vorschau-Bild; Antippen wendet an. Fertig: 45 Kacheln, jede einmal
      angetippt und Wirkung auf der Tastatur gesehen.
- [ ] **7.2 Eingebaute Farbmuster-Sammlung**: Verläufe, Wellen, Regenbogen, Zonen
      als Direct-LED-Muster, in der App erzeugt (keine fremden Bilder nötig).
      Fertig: Sammlung erscheint, jedes Muster anwendbar und duplizierbar.
- [ ] **7.3 Muster duplizieren/bearbeiten** aus der Galerie in den Editor.
      Fertig: Kachel „Duplizieren" öffnet Editor mit den Farben.

### Etappe 8 — Feinschliff und erste Fassung

- [ ] **8.1 Optik**: Übergänge, Auswahlzustände, Launcher-Icon, dunkel/hell.
      Fertig: durchklicken ohne tote Ecken; nichts sieht nach Terminal aus.
- [ ] **8.2 README + Screenshots** im Repo. Fertig: Außenstehender versteht App
      und Installation in zwei Minuten.
- [ ] **8.3 Release 0.1.0**: Version, Tag, Changelog-Abschnitt, APK im Release.
      Fertig: Changelog hat `## [0.1.0] - Datum`, Roadmap ist geleert.

### Etappe 9 — Weg zu KonstaKANG (Endziel)

- [ ] **9.1 Issue bei KonstaKANG** (`KonstaKANG`, LineageOS/AOSP für Raspberry Pi 5)
      mit der fertigen App als Vorschlag: Pi 500+ LED-Steuerung + Firmware-Update in
      Android, signiert, quelloffen (MIT). Fertig: Issue mit Link auf Repo,
      Release-APK und Testbeleg auf dem Pi 500+.
- [ ] **9.2 PR zum Aufnehmen** (z. B. in die Paketliste/Empfehlungen oder als
      vorinstallierte App, je nach Antwort des Maintainers). Fertig: Antwort oder
      Merge; Vorgehen mit dem Maintainer abgestimmt, nicht an ihm vorbei.
- [ ] **9.3 Signatur-Mechanismus auf `ci-runner` übertragen** (eigener Keystore,
      eigene Secrets). Fertig: `ci-runner`-APK ebenfalls signiert.

### Später (nach V1, nicht Teil einer Etappe)

- Keymap-Bearbeitung (VIA/Vial) und Unlock/Lock auf Nutzeraktion.
- Presets (Fn+F4-Zyklus) lesen/schreiben/umsortieren.
- Eigene Software-Animationen (Loop über Direct-Fastset).
- USB-Host-API-Weg ohne Root (sobald `claimInterface` mit `usbhid` gemessen ist).
- Upstream-Prüfung: gibt es bei `raspberrypi/keyboard-firmware` eine neuere
  Firmware als das Manifest kennt?
