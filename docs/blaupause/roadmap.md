# Roadmap

> Sprache: Deutsch | [English](roadmap.en.md)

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

## Stand: 2026-12-22 — 0.32.0 als Pre-Release veröffentlicht (7.3, 7b.1–3, 8.5–8.7, 8.9; 0.30.0/0.31.0 ohne eigenen Tag); offen: 8.1 Optik, 8.8 Non-Root-USB-Host, 8.3 Release 1.0.0, 9, 10.7/10.8; danach alte v0.*-Releases löschen

### Etappe 4 — Licht V1 (hell, Farbe, Effekt)


### Etappe 5 — Firmware-Update

### Etappe 7 — Galerie (alles Fertige mitnehmen)

- [x] **7.1** Effekt-Galerie: 44 Kacheln mit gemaltem Vorschaubild (0.29.1).
- [x] **7.3** Farbmuster-Kacheln in der Galerie, „Duplizieren" öffnet den Editor
      mit den Farben (0.32.0).

### Etappe 7b — Presets (Anforderungen smilez 22.12. 19:51)

- [x] **7b.1** Preset laden = nur was im Preset steht: hat ein Preset keine
      Druckfarben, werden die Druckfarben geleert (das „nicht löschen" aus 0.31.0
      zurücknehmen). Fertig: Wechsel von Preset mit Druckfarben auf eines ohne →
      Druckfarben weg.
- [x] **7b.2** Leeres Preset „blank" steht in der Preset-Auswahl und leert alles (0.32.0).
- [x] **7b.3** Übergang beim Preset-Wechsel: erst kurz blank, dann das Ziel-Preset;
      in der Vorschau fällt „blank" von oben über das Bild, danach materialisiert
      sich das Preset (Fade-in oder Tasten ploppen in Presetfarbe). Klein, hübsch,
      sparsam — nur Vorschau-Animation, Tastatur bekommt den Endzustand (oder wenige
      Frames).

### Etappe 8 — Feinschliff und erste Fassung

- [ ] **8.1 Optik**: Übergänge, Auswahlzustände, Launcher-Icon, dunkel/hell.
      Fertig: durchklicken ohne tote Ecken; nichts sieht nach Terminal aus.
- [x] **8.2 README + Screenshots** DE/EN (0.31.0, `README-de.md`) — erledigt.
- [x] **8.4 Automatisches GitHub-Release** bei Tag-Push — erledigt (0.22.0).
- [x] **8.5** Tempo-Regler (Speed 0–255) (0.32.0) statt fest 128 für Firmware-Effekt
      (`0xFC/0x06` Byte speed) und Software-Engine (`SoftwareEffect.SPEED`).
- [x] **8.6** Hinweis-Satz im Muster-Tab unter der Farbwahl: eigenes Preset = App
      rechnet (läuft, solange App/Dienst aktiv), Standard = Tastatur selbst.
- [x] **8.7** Bottom-Navigation `labelVisibilityMode="labeled"` (alle vier Namen).
- [ ] **8.8 Non-Root-USB-Host** (`UsbManager.requestPermission` + `claimInterface`)
      für reine LED-Steuerung ohne Shizuku — **vor v1.0** (smilez 22.12.);
      am Gerät messen, ob `usbhid` der Tastatur unberührt bleibt; Root bleibt für
      `pinctrl`-Flash und `/dev/input/event*`.
- [ ] **8.10 Dev-Logging restlos entfernen** (vor 1.0.0): `DevLog` samt Aufrufen im
      Eingabepfad (`InputListener`, `InputRuntime`) und alle übrigen Diagnose-`Log.*`
      löschen — kein Tasten-Logging im Release; App bleibt ohne Log funktionsfähig.
      Fertig: kein `android.util.Log`/`DevLog` mehr in `app/src/main` (auch keine
      ungenutzte Hilfsmethode/Log-Strings), `javac`- und Gerätetest grün; Eingabetest
      im Info-Tab zeigt nur live am Bildschirm, nichts in Log/Datei.
- [x] **8.9** Lokale Java-Kompilierprüfung in `ci/lokal.sh`
      (`ci/javac_pruefen.py`, javac gegen `android.jar` + Gradle-Caches + R-Stubs;
      0.32.0).
- [ ] **8.3 Release 1.0.0**: Version, Tag, Changelog-Abschnitt.
      Fertig: Changelog hat `## [1.0.0] - Datum`, Roadmap ist geleert.
      **Vorher**: letzte 0.x (0.32.0 mit 7b + 8.5–8.7) als **Pre-Release** taggen
      (`isPrerelease=true`) und stehen lassen; alte `v0.*`-Releases erst **nach**
      `v1.0.0` löschen.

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
- [ ] **9.4 Verteilung an die Zielgruppe**: Texte liegen als Entwurf unter
      `docs/outreach/` (Mail an KonstaT, Forum-Post im Raspberry-Pi-Forum). Absenden
      erst, wenn 1.0.0 als Latest-Release steht; Texte vorher gemeinsam überarbeiten.
- [ ] **9.5 IzzyOnDroid und F-Droid vorschlagen** (erst wenn die App feature-complete
      und getestet ist): IzzyOnDroid liest GitHub-Releases (Auto-Update über Tags),
      F-Droid baut aus dem Quelltext selbst. Fertig: Eintrag/Einreichung je Kanal
      online oder begründete Ablehnung notiert.
- [ ] **9.6 ShizuStore-Weg (`awesome-shizuku`)**: PR bei `timschneeb/awesome-shizuku`
      nach Format `* [Name](link) - Beschreibung <250 Z. \`MIT\`` mit Tag `Root`.
      Achtung: CONTRIBUTING verlangt **Reife/Few months** und warnt vor
      AI-Vibecoding-Clones — deshalb bewusst erst nach Reichweite/Nutzungszeit.
      Danach „Get it on ShizuStore“-Badge (Slug = Eintragsname, von shizustore.com
      kopieren). ShizuStore ist die App-Store-App (GPL-3.0, ~917 Stars), die die
      awesome-shizuku-Liste (~11,4k Stars) indexiert — nicht dasselbe Repo.
- [ ] **9.7 System-App-Option**: (a) KonstaT fragen, ob er die App mit seinem
      Plattform-Schlüssel signiert und opt-in ins ROM aufnimmt (dann `android.uid.system`
      möglich, `hidraw` ohne Root); (b) Alternative ohne Plattform-Schlüssel: einmalig
      per Shizuku/Root eine ueventd-Regel für `/dev/hidraw*` setzen (Gruppe/0666) —
      danach braucht nur noch das Firmware-Update (`pinctrl`) Root.

### Etappe 10 — Druckfarben & Dauerbetrieb

- [ ] **10.7 Firmware-Wunsch `key_colors` abschicken**: Issue-Text liegt bereit unter
      `docs/issues/key_colors-upstream.md` — bei `raspberrypi/vial-qmk` einstellen.
      Fertig: Issue ist online (Link hier notiert).

- [ ] **10.8 AppFunction/Broadcast-Hook fürs Agenten-Mesh** (Hinweis Admin, 21.12.):
      Die App nimmt per Broadcast/AppFunction Statusmeldungen an (z. B. „CI grün/rot“,
      „DeepSeek-Peak/Off-Peak“) und zeigt sie auf einer Tastenreihe (F1–F12) an.
      Fertig: ein Broadcast setzt die Reihe farbig, ein zweiter nimmt sie zurück.### Später (nach V1, nicht Teil einer Etappe)

- Keymap-Bearbeitung (VIA/Vial) und Unlock/Lock auf Nutzeraktion.
- Presets (Fn+F4-Zyklus) lesen/schreiben/umsortieren.
- USB-Host-API-Weg ohne Root (sobald `claimInterface` mit `usbhid` gemessen ist).
- Upstream-Prüfung: gibt es bei `raspberrypi/keyboard-firmware` eine neuere
  Firmware als das Manifest kennt?
