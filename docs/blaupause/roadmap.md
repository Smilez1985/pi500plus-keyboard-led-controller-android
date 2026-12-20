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

## Stand: 2026-12-20 — 0.6.0 veröffentlicht; offen: Etappe 4 (Helligkeit, globaler Hue, Firmware-Effekte, Zustand merken), 2.5, 6.2b, Etappe 5 (Firmware), 7 (Galerie), 8, 9, 10 (Tastenkürzel & Druckfarben)

### Etappe 2 — Erkennung (Rest)

- [ ] **2.5 Latenz des persistenten HID-Helfers messen** — der UserService hält den
      `hidraw`-FD offen (gebaut in 0.3.0); gemessen fehlt noch: 10 Pakete (85 LEDs,
      ein Frame) im Zug, unter 5 ms je Paket. Fertig: Messwert notiert, Ergebnis
      entweder bestätigt oder Kanal angepasst.

### Etappe 4 — Licht V1 (hell, Farbe, Effekt)

- [ ] **4.1 Helligkeit**: lesen (`0xFC/0x09`), Slider, schreiben (`0xFC/0x0A`).
      Fertig: Slider verändert die Tastatur sofort.
- [ ] **4.2 Globaler Hue**: lesen/schreiben (`0xFC/0x07/0x08`) mit Regler (der
      Per-Tasten-Farbwähler der Licht-Seite ist gebaut). Fertig: globaler Hue ändert
      die Tastatur sofort.
- [ ] **4.3 Firmware-Effekte**: Liste der 45 Effekte (IDs/Name DE/EN aus `effects.py`);
      anwenden über Preset 7: `0xFC/0x06` mit flags=0xFF, effect=ID, speed, fixed_hue=0,
      hue/sat 255, dann `0xFC/0x04 [7,0]`; zurück zu Direct = `setDirectMode(false)`.
      Fertig: Wellen-Effekt läuft sichtbar, Rückkehr zu Direct stellt die Farben wieder her.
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

### Etappe 6 — Eigene Muster (Rest)

- [ ] **6.2b Auswahl schnell**: „Alle“/„Keine“-Knöpfe neben der Vorschau
      (Tippen wählt aus/ab, Presets/Export/Import/Abbrechen sind gebaut in 0.6.0).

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
- [ ] **8.3 Release 1.0.0**: Version, Tag, Changelog-Abschnitt.
      Fertig: Changelog hat `## [1.0.0] - Datum`, Roadmap ist geleert.
- [ ] **8.4 GitHub-Release automatisch per Actions** (Hinweis smilez, 20.12.):
      bei Tag-Push (`v*`) ein richtiges GitHub Release unter „Releases“ mit der
      signierten APK als Asset anlegen (Workflow-Job, z. B. `softprops/action-gh-release`),
      damit Besucher die `.apk` direkt in der Seitenleiste anklicken können, ohne
      in den Actions-Artefakten zu suchen. Fertig: Tag `v1.0.0` pushen erzeugt das
      Release mit angehängter APK; nachgeprüft per `gh release view`.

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

### Etappe 10 — Tastenkürzel & Druckfarben

- [ ] **10.1 Eingabe-Listener** (Root, `/dev/input/event*` der Tastatur — welches Gerät,
      wird gemessen; **ohne EVIOCGRAB**, die Tastatur tippt normal weiter): liest
      `EV_KEY`/`EV_SYN`, erkennt gedrückte/gelöste Tasten an den Linux-Keycodes.
      Fertig: Log zeigt Key-Down/Key-Up der echten Tastatur.
- [ ] **10.2 Tastenkürzel Licht an/aus**: Standard **Strg+Alt+F6**, in der App änderbar
      (Aufnahme-Dialog: nächste Kombination wird übernommen). Wirkt auch im Hintergrund
      (Foreground-Service + `BOOT_COMPLETED`), schaltet wie der „Licht aus/an“-Knopf
      (Effekt OFF ↔ DIRECT). Fertig: Kombination am Gerät getestet, geändert und erneut
      getestet.
- [ ] **10.3 Druckfarben (Switch colour on press)**: pro Taste zwei Farben — Basisfarbe
      (aus dem aktuellen Zustand/Muster) und Druckfarbe; Key-Down → Direct-Fastset nur
      für diese LED auf Druckfarbe, Key-Up → zurück auf Basis; „Druckfarbe“-Schalter
      und Farbwahl für die ausgewählten Tasten in der UI. Fertig: Taste leuchtet beim
      Drücken in der zweiten Farbe, danach wieder in der ersten.
- [ ] **10.4 Latenz messen** (Tastendruck → LED): Ziel < 30 ms; sonst Kanal anpassen
      (Batch-Reader im UserService statt Binder-Aufruf je Event).

### Später (nach V1, nicht Teil einer Etappe)

- Keymap-Bearbeitung (VIA/Vial) und Unlock/Lock auf Nutzeraktion.
- Presets (Fn+F4-Zyklus) lesen/schreiben/umsortieren.
- Eigene Software-Animationen (Loop über Direct-Fastset).
- USB-Host-API-Weg ohne Root (sobald `claimInterface` mit `usbhid` gemessen ist).
- Upstream-Prüfung: gibt es bei `raspberrypi/keyboard-firmware` eine neuere
  Firmware als das Manifest kennt?
