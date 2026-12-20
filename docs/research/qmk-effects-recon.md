# Recon: Wie sich die 45 VialRGB-Effekte verhalten (QMK) — und was „über eigenes Preset“ bedeutet

> Sprache: Deutsch | [English](qmk-effects-recon.en.md)

Stand: 20.12.2026. Quellen: `vial-kb/vial-qmk` Branch `vial`,
`quantum/rgb_matrix/animations/*.h` und `quantum/rgb_matrix/animations/runners/*.h`
(alle 46 Dateien nach `/tmp/qmk` geladen und gelesen). Firmware-Einstellung unseres
Tests: `speed = 255`, `rgb_matrix_config.hsv` = globaler Farbton/Sättigung/Helligkeit.

## Kern-Befund

- **Kein QMK-Effekt liest Per-Tasten-Farben.** Alles rechnet aus `rgb_matrix_config.hsv`
  (eine globale Farbe) — Per-Tasten-Farben gibt es nur im Direct-Modus (Effekt 1).
  Deshalb kann ein Firmware-Effekt niemals von selbst „das Preset bunt“ färben.
- **Viele Effekte sind zustandsbehaftet** (eigener Puffer über Frames): PIXEL_RAIN,
  PIXEL_FRACTAL, RAINDROPS, JELLYBEAN_RAINDROPS, DIGITAL_RAIN, TYPING_HEATMAP.
  Ein Nachbau muss den Puffer behalten und **nur einzelne LEDs pro Tick** ändern —
  genau das fehlte in 0.9.0 (`EffectPreview` würfelte jeden Frame alles neu ⇒ Flackern).
- **Key-reaktive Effekte** (SOLID_REACTIVE*, SPLASH*, TYPING_HEATMAP) reagieren auf
  `g_last_hit_tracker` (Taste + Zeitstempel): im Ruhezustand dunkel (außer SOLID_REACTIVE),
  beim Druck eine Welle/Abklingung, Dauer ≈ 255 ms (`offset = tick`).
- Zeitbasis: `time = scale16by8(g_rgb_timer, speed/4 + 1)` → bei speed 255 ca. `ms/4`
  (8-Bit, wrappt ~1 s); `sin_cos`-Läufer: `time = scale16by8(ms, speed/4)`.

## Tabelle je Effekt (ID = VialRGB-Reihenfolge)

| # | Name | QMK-Verhalten | Im Engine (SoftwareEffect) |
|---|---|---|---|
| 0 | OFF | alles 0 | aus |
| 1 | Direct | Per-Tasten-Puffer | Preset unverändert |
| 2 | Solid Color | alle LEDs = config.hsv | Preset unverändert |
| 3 | Alphas Mods | Alphas = hsv, Mods = hsv mit h+speed (≈ h‑1) | wie QMK (Mods-Flag 1) |
| 4 | Gradient Up Down | h = base + (64·y)>>5 | wie QMK, über Preset-Hue |
| 5 | Gradient Left Right | h = base + (64·x)>>5 | wie QMK, über Preset-Hue |
| 6 | Breathing | v = scale8(abs(sin8(time/2)-128)·2, v) | wie QMK |
| 7 | Band Sat | s = scale8(max(0, s − |scale8(x,228)+28−time|·8), s) | wie QMK |
| 8 | Band Val | v wie 7 | wie QMK |
| 9–12 | Band Pinwheel/Spiral Sat/Val | Winkel/Distanz statt x (`atan2_8`) | wie QMK |
| 13 | Cycle All | h = time | wie QMK |
| 14 | Cycle Left Right | h = x − time | wie QMK |
| 15 | Cycle Up Down | h = y − time | wie QMK |
| 16 | Rainbow Moving Chevron | h += |y−32| + (x − time) | wie QMK |
| 17/18 | Cycle Out In / Dual | h = 3·dist/2 + time | wie QMK |
| 19/20 | Cycle Pinwheel / Spiral | h = atan2 oder dist − time − atan2 | wie QMK |
| 21 | Dual Beacon | h += (dy·cos + dx·sin)/128 | wie QMK |
| 22 | Rainbow Beacon | wie 21 mit Faktor 2 | wie QMK |
| 23 | Rainbow Pinwheels | h += (dy·3·cos + (56−|dx|)·3·sin)/128 | wie QMK |
| 24 | Raindrops | **Zustand**: jede 10 ms (bei speed 255) wechselt EINE zufällige LED ihren Hue leicht; andere bleiben | Zustand, eine LED/Tick, Hue ±9 um Preset-Hue |
| 25 | Jellybean Raindrops | **Zustand**: jede ~5 ms eine zufällige LED auf Zufallsfarbe (h random, s 127..255) | Zustand, eine LED/Tick auf die Farbe einer zufälligen Preset-LED |
| 26 | Hue Breathing | h += scale8(abs(sin8(time/2)-128)·2, 12) | wie QMK |
| 27 | Hue Pendulum | h += scale8(abs(sin8(time) + x − 128)·2, 12) | wie QMK |
| 28 | Hue Wave | h += scale8(|x − time|, 24) | wie QMK |
| 29 | Typing Heatmap | **Zustand + Tasten**: Heat-Buffer (Anstieg 32 + Nachbarn ≤40 Einheiten, Abklingung 1/25 ms); Farbe: h = 170−qsub8(val,85), v = scale8(val·3, v); ohne Tasten dunkel | Zustand + echte Tasten (InputListener), Preset-Hue/-Sat, Helligkeit aus Heat |
| 30 | Digital Rain | **Zustand**: Spalten mit fallenden Tropfen (drop_ticks 28, decay), Farbe grün/weiß mit Boost | Zustand, Tropfen fallen, Pixel in Preset-Farbe mit Helligkeit val·3 |
| 31 | Solid Reactive Simple | **Tasten**: dunkel im Ruhezustand; Treffer hell, klingt ~255 ms ab | Tasten; nur die getroffene LED (und Nachbarn abklingend) in Preset-Farbe |
| 32 | Solid Reactive | **Tasten**: Ruhe = Grundfarbe; Treffer verschiebt Hue um bis zu 64 | wie QMK über Preset-Hue |
| 33–38 | Solid Reactive Wide/Multiwide/Cross/Multicross/Nexus/Multinexus | Varianten mit dx/dy-Reichweite um den Treffer | wie 32 mit Distanz zum Treffer |
| 39 | Splash | **Tasten**: Ruhe dunkel; Welle vom Treffer (dist), Farbe zufällig | Tasten; Welle über Preset-Farben |
| 40 | Multisplash | wie 39, alle Treffer gleichzeitig | wie 39, alle Treffer |
| 41 | Solid Splash | **Tasten**: wie 39, aber Farbe = config.hsv | wie 39 über Preset-Farben |
| 42 | Solid Multisplash | wie 41, alle Treffer | wie 41 |
| 43 | Pixel Rain | **Zustand**: alle 65 ms (320−speed) wird EINE zufällige LED gesetzt: 50 % aus, sonst Zufallsfarbe (s 127..255), v = config.v; Rest bleibt | Zustand, alle 65 ms eine LED: aus oder in ihrer Preset-Farbe |
| 44 | Pixel Fractal | **Zustand**: Zellgitter, alle ~187 ms breiten sich gesetzte Zellen nach außen aus (Mitte: 25 % neue Zelle) | Zustand, wie QMK, Farbe = Preset-Farbe der LED |

## Was das für 0.9.0 hieß (Fehlerbild)

`EffectPreview` (aus 0.7.0) war eine *Annäherung fürs Standbild* und rechnete jeden
Frame neu aus der Zeit — für Zustandseffekte (24, 25, 30, 43, 44) und Tasteneffekte
(29, 31–42) ergab das zufälliges Flackern („epileptischer Anfall“). Der Nachbau in
`SoftwareEffect.Engine` führt jetzt wie die Firmware **Puffer**, ändert pro Tick nur
die dafür vorgesehenen LEDs und reagiert auf echte Tastendrücke (`InputListener`,
Linux-Keycode → VIA-Keycode → LED-Index über das Keymap).

Ehrliche Grenzen:
- Die Farbwahl bei Zustandseffekten über ein Preset ist eine **Auslegung**: QMK nimmt
  Zufallsfarben; über ein Preset nehmen wir die Preset-Farbe der jeweiligen LED
  (bzw. bei Jellybean die Farbe einer zufälligen Preset-LED).
- Geschwindigkeit ist fest 255 (wie bei den Firmware-Aufrufen der App); die
  Tick-Längen sind aus den QMK-Konstanten übernommen und auf ~16–33 ms Render-Takt
  abgebildet.
