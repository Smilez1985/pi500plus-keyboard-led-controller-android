# Recon: How the 45 VialRGB effects behave (QMK) — and what "via own preset" means

> Language: [Deutsch](qmk-effects-recon.md) | English

Status: 20.12.2026. Sources: `vial-kb/vial-qmk` branch `vial`,
`quantum/rgb_matrix/animations/*.h` and `quantum/rgb_matrix/animations/runners/*.h`
(all 46 files downloaded to `/tmp/qmk` and read). Firmware setting of our
test: `speed = 255`, `rgb_matrix_config.hsv` = global hue/saturation/brightness.

## Core finding

- **No QMK effect reads per-key colours.** Everything computes from `rgb_matrix_config.hsv`
  (one global colour) — per-key colours exist only in direct mode (effect 1).
  Therefore a firmware effect can never colour "the preset" by itself.
- **Many effects are stateful** (own buffer across frames): PIXEL_RAIN,
  PIXEL_FRACTAL, RAINDROPS, JELLYBEAN_RAINDROPS, DIGITAL_RAIN, TYPING_HEATMAP.
  A reproduction must keep the buffer and **change only individual LEDs per tick** —
  exactly what was missing in 0.9.0 (`EffectPreview` rolled everything anew every frame ⇒ flickering).
- **Key-reactive effects** (SOLID_REACTIVE*, SPLASH*, TYPING_HEATMAP) react to
  `g_last_hit_tracker` (key + timestamp): dark at rest (except SOLID_REACTIVE),
  a wave/decay on press, duration ≈ 255 ms (`offset = tick`).
- Time base: `time = scale16by8(g_rgb_timer, speed/4 + 1)` → at speed 255 about `ms/4`
  (8-bit, wraps ~1 s); `sin_cos` runner: `time = scale16by8(ms, speed/4)`.

## Table per effect (ID = VialRGB order)

| # | Name | QMK behaviour | In the engine (SoftwareEffect) |
|---|---|---|---|
| 0 | OFF | everything 0 | off |
| 1 | Direct | per-key buffer | preset unchanged |
| 2 | Solid Color | all LEDs = config.hsv | preset unchanged |
| 3 | Alphas Mods | alphas = hsv, mods = hsv with h+speed (≈ h‑1) | like QMK (mods flag 1) |
| 4 | Gradient Up Down | h = base + (64·y)>>5 | like QMK, via preset hue |
| 5 | Gradient Left Right | h = base + (64·x)>>5 | like QMK, via preset hue |
| 6 | Breathing | v = scale8(abs(sin8(time/2)-128)·2, v) | like QMK |
| 7 | Band Sat | s = scale8(max(0, s − |scale8(x,228)+28−time|·8), s) | like QMK |
| 8 | Band Val | v like 7 | like QMK |
| 9–12 | Band Pinwheel/Spiral Sat/Val | angle/distance instead of x (`atan2_8`) | like QMK |
| 13 | Cycle All | h = time | like QMK |
| 14 | Cycle Left Right | h = x − time | like QMK |
| 15 | Cycle Up Down | h = y − time | like QMK |
| 16 | Rainbow Moving Chevron | h += |y−32| + (x − time) | like QMK |
| 17/18 | Cycle Out In / Dual | h = 3·dist/2 + time | like QMK |
| 19/20 | Cycle Pinwheel / Spiral | h = atan2 or dist − time − atan2 | like QMK |
| 21 | Dual Beacon | h += (dy·cos + dx·sin)/128 | like QMK |
| 22 | Rainbow Beacon | like 21 with factor 2 | like QMK |
| 23 | Rainbow Pinwheels | h += (dy·3·cos + (56−|dx|)·3·sin)/128 | like QMK |
| 24 | Raindrops | **state**: every 10 ms (at speed 255) ONE random LED changes its hue slightly; others stay | state, one LED/tick, hue ±9 around preset hue |
| 25 | Jellybean Raindrops | **state**: every ~5 ms a random LED to a random colour (h random, s 127..255) | state, one LED/tick to the colour of a random preset LED |
| 26 | Hue Breathing | h += scale8(abs(sin8(time/2)-128)·2, 12) | like QMK |
| 27 | Hue Pendulum | h += scale8(abs(sin8(time) + x − 128)·2, 12) | like QMK |
| 28 | Hue Wave | h += scale8(|x − time|, 24) | like QMK |
| 29 | Typing Heatmap | **state + keys**: heat buffer (rise 32 + neighbours ≤40 units, decay 1/25 ms); colour: h = 170−qsub8(val,85), v = scale8(val·3, v); dark without keys | state + real keys (InputListener), preset hue/sat, brightness from heat |
| 30 | Digital Rain | **state**: columns with falling drops (drop_ticks 28, decay), colour green/white with boost | state, drops fall, pixels in preset colour with brightness val·3 |
| 31 | Solid Reactive Simple | **keys**: dark at rest; hit bright, decays ~255 ms | keys; only the hit LED (and neighbours decaying) in preset colour |
| 32 | Solid Reactive | **keys**: rest = base colour; hit shifts hue by up to 64 | like QMK via preset hue |
| 33–38 | Solid Reactive Wide/Multiwide/Cross/Multicross/Nexus/Multinexus | variants with dx/dy range around the hit | like 32 with distance to the hit |
| 39 | Splash | **keys**: dark at rest; wave from the hit (dist), colour random | keys; wave via preset colours |
| 40 | Multisplash | like 39, all hits at the same time | like 39, all hits |
| 41 | Solid Splash | **keys**: like 39, but colour = config.hsv | like 39 via preset colours |
| 42 | Solid Multisplash | like 41, all hits | like 41 |
| 43 | Pixel Rain | **state**: every 65 ms (320−speed) ONE random LED is set: 50 % off, otherwise random colour (s 127..255), v = config.v; rest stays | state, every 65 ms one LED: off or in its preset colour |
| 44 | Pixel Fractal | **state**: cell grid, every ~187 ms set cells spread outwards (centre: 25 % new cell) | state, like QMK, colour = preset colour of the LED |

## What that meant for 0.9.0 (failure picture)

`EffectPreview` (from 0.7.0) was an *approximation for a still image* and recomputed every
frame from the time — for state effects (24, 25, 30, 43, 44) and key effects
(29, 31–42) that produced random flickering ("epileptic seizure"). The reproduction in
`SoftwareEffect.Engine` now keeps **buffers** like the firmware, changes per tick only
the LEDs intended for it and reacts to real key presses (`InputListener`,
Linux keycode → VIA keycode → LED index via the keymap).

Honest limits:
- The colour choice for state effects via a preset is an **interpretation**: QMK uses
  random colours; via a preset we take the preset colour of the respective LED
  (or, for Jellybean, the colour of a random preset LED).
- Speed is fixed at 255 (as with the app's firmware calls); the
  tick lengths are taken from the QMK constants and mapped to the ~16–33 ms render clock.
