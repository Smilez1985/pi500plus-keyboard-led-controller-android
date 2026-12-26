# Recon: Freeform-Fenster — wann bricht das Licht-Layout, was muss ein Breakpoint/Skalierung leisten

> Sprache: Deutsch | [English](fenster-layout-recon.en.md)

Stand: 26.12.2026. Gerät: Pi 500+, LineageOS/Android 17, 1920×1080 bei **160 dpi** (1 dp = 1 px).
Gemessen am laufenden 0.32.13 mit `am task resize <task-id> 0 28 <rechts> <unten>`, danach
`dumpsys window windows` (Konfiguration `w<N>dp h<N>dp`) und Screenshot.

## Befund

- Das Fenster ist frei skalierbar (Freeform). Vollbild = `Rect(0,28–1920,1024)` = **1920×996 dp**;
  die App bekommt bei jeder Änderung eine neue Konfiguration (`w…dp h…dp`) — und wird ohne
  `configChanges` neu aufgebaut (sichtbar: kurz „Tastatur wird erkannt…“).
- Die Fensterverwaltung erlaubt bis `mMinSizeOfResizeableTaskDp=220` (Systemkonstante
  `dumpsys window displays`) — die Systemgrenze ist also viel kleiner als das, was die
  Oberfläche verkraftet.

## Gemessen (Licht-Tab, zweispaltiges Layout von 0.32.13)

| Fenstergröße (px = dp) | Was passiert |
|---|---|
| 1920×996 (Vollbild) | alles sichtbar (heute) |
| 1920×960 | alles sichtbar (Kürzel-Knopf endet über der Bottom-Nav) |
| 1920×940 | **Kürzel-Knopf von der Bottom-Nav überdeckt** |
| 1920×920, 1920×900 | Kürzel-Knopf weg, ab 900 auch Pipette-Knopf überdeckt |
| 1100×900 | linke Spalte zu kurz: Pipette/Kürzel hinter der Nav |
| 955×996 | zweispaltig geht (linke Spalte ~ 520 px) |
| 800×996 | linke Spalte ~ 360 px: Pipette passt, Kürzel fehlt (Höhe, s. o.) |
| 760×996 | linke Spalte ~ 320 px: Pipette (292 px) passt gerade noch |
| 700×996 | **gekippt**: „Neu laden“ bricht in 3 Zeilen, „Tastatur wird erkannt…“ links abgeschnitten, Pipette-Knopf angeschnitten |

**Ergebnis:** Das zweispaltige Licht-Layout braucht ≈ **Breite ≥ 760 dp und Höhe ≥ 960 dp**
(Fensterhöhe inkl. Toolbar + Bottom-Nav). Darunter werden Bedienelemente unerreichbar —
ohne Scrollen links (die linke Spalte hat keinen ScrollView) und ohne Skalierung.

## Zielgröße der Einspalt-Fassung (Concept smilez, 26.12.)

Einspaltig, oben „above the fold“ und ohne Scrollen sichtbar:

```
Tastaturvorschau  (volle Breite, Höhe ~ Breite / 2,56 — Seitenverhältnis der LED-Geometrie)
Tasten antippen, dann Farbe wählen        (light_caption)
Farbpalette  (6×2 Felder à 52 dp + 3 dp Rand = 348 dp breit)
```

Zuletzt gemischt, Eigene Farbe mischen (Hue-Bar + SV-Feld), **danach Helligkeit und
Farbton global** (Wunsch smilez 26.12.: „die Helligkeitsregler wandern unter Farben
mischen“), dann die Knöpfe — alles scrollbar.

## Skalierung / Mindestgröße

- **Zeigerziel-Minimum:** WCAG 2.2, SC 2.5.8 „Target Size (Minimum)“: **24×24 CSS px**
  für Zeigegeräte (Maus); Android/Material nennt 48 dp für Finger — hier zählt die Maus.
  Quelle: w3.org/WAI/WCAG22/Understanding/target-size-minimum.html (gelesen 26.12.2026).
- Kleinste Fläche im einspaltigen Entwurf ist die **Tastenkappe** der Vorschau:
  Innenbreite 456 dp (480 − 2×12 Rand) ÷ 16,4 Welteinheiten = **27,8 px** bei Maßstab 1.
  Bei Maßstab 0,875 sind es 24,3 px → knapp über 24 px.
- Daraus: **Bühnenbreite 480 dp, Mindestmaßstab 0,875 → Mindestfensterbreite 420 dp.**
  Farbfelder (52 dp → 45,5 px) und Knöpfe (min. 40 dp → 35 px) liegen darüber.
- **Höhe:** „above the fold“ = Titel (≈40) + Tastatur (≈178 bei 456 dp Breite) + Caption
  (≈28) + Palette-Kopf (≈30) + Palette (2×58 = 116) + Ränder (≈24) ≈ **416 dp**;
  dazu Toolbar (≈64) und Bottom-Nav (≈84) → **Mindesthöhe ≈ 520 dp** (zu prüfen nach dem
  Einbau).
- Skaliert wird nur die Breite: `s = min(1, Fensterbreite / 480 dp)`, nie unter 0,875.
  Höher als nötig wird nicht skaliert; zu flache Fenster scrollen.
- Manifest: `<layout android:minWidth="420dp" android:minHeight="520dp"/>` unter
  `<activity>` (Attribute im SDK 35 bestätigt: `minWidth/minHeight/defaultWidth/
  defaultHeight/gravity`). **Ob der Freeform-WM die Mindestwerte durchsetzt, ist auf
  diesem ROM noch nicht gemessen** — wird nach dem Einbau mit `am task resize` geprüft
  (Versuch unter 420×520 gesetzt, dann `dumpsys window` lesen).

## Was der Breakpoint-Umschalter (Ressourcen-Qualifier) kann

- `-w<N>dp` = verfügbare **Breite**, `-h<N>dp` = verfügbare **Höhe** (beides Fenster,
  nicht Bildschirm). Reihenfolge im Ordnernamen: `layout-w760dp-h960dp`.
- Standard `layout/` = **einspaltig** (schmal); `layout-w760dp-h960dp/fragment_light.xml` =
  **zweispaltig** (heute). Umschalten übernimmt das System, kostet aber einen
  Activity-Neubau (Konfigurationswechsel). `layout-land` ist der falsche Qualifier für
  Freeform (Orientierung ändert sich beim Ziehen nicht).

## Gemessen nach dem Einbau (Build b744700, 26.12.2026)

- 700×996: einspaltige Fassung; Tastaturvorschau (Höhe nach Seitenverhältnis, ~264 px
  bei 676 px Breite), Caption und Farbpalette (6×2) vollständig sichtbar.
- 420×560: Maßstab 0,875; „above the fold“ Tastatur + Caption + Palette sichtbar,
  der Rest scrollt (Scrollbalken sichtbar). Farbfelder ~45 px, Knöpfe ~35 px, Tasten
  ~24 px (Maus).
- 300×400 (unter der geplanten Mindestgröße): `am task resize` **nimmt es an** — die
  Manifest-Werte `<layout minWidth/minHeight>` werden über diesen Shell-Weg nicht
  erzwungen. Die App bleibt benutzbar (Skalierung klemmt bei 0,875, Rest scrollt),
  aber Palette ist nicht mehr „above the fold“. Ob das **interaktive Ziehen** am
  Fensterrand die Mindestgröße beachtet, ist offen (von Hand prüfen).
- Breit (≥ w760dp und h960dp) schaltet das System wieder auf das zweispaltige Layout
  (`layout-w760dp-h960dp/`).
