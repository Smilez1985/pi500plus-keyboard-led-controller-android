# Feature request: per-key base colours for RGB matrix effects (key_colors-like)

*(Issue text for https://github.com/raspberrypi/vial-qmk — English, for upstream.)*

## Summary

VialRGB direct mode stores per-key colours in `g_direct_mode_colors[]`
(`quantum/vialrgb.c`), but only the DIRECT effect uses them
(`quantum/rgb_matrix/animations/vialrgb_direct_anim.h`). All other RGB-matrix effects
take their colour from `rgb_matrix_config.hsv` (a single global hue/sat/value), so a
per-key pattern (e.g. "own preset" with mixed colours) cannot be animated by the
firmware.

A community QMK module pattern ("key_colors": per-key and per-layer base colours that
effects can use) exists outside this fork, but not in `raspberrypi/vial-qmk`.

## Request

Add a small optional feature (or document an existing one) so that effects can use the
per-key direct colours as their base, e.g.:

- a flag in `rpi_rgb_mode_t` (per-key base colour on/off), or
- a keycode / VialRGB setting that makes the active effect colour each LED from
  `g_direct_mode_colors[i]` (hue/sat) with the effect's brightness wave applied.

Effects that would immediately benefit: `SOLID_SPLASH`, `SOLID_MULTISPLASH`,
`PIXEL_RAIN`, `PIXEL_FRACTAL`, `SOLID_REACTIVE*`, `TYPING_HEATMAP`, `RAINDROPS`.

## Why

The Pi 500+ keyboard firmware (1.20, Vial-QMK) is used from Android/Linux host tools
that let users build per-key colour presets (`rpi-keyboard-config`, our Android app).
With the requested option those presets could be combined with firmware effects without
a host process animating frames over Direct-Fastset.

## References

- `quantum/vialrgb.c` (`fast_set_leds`, `g_direct_mode_colors`)
- `quantum/rgb_matrix/animations/vialrgb_direct_anim.h`
- `quantum/rgb_matrix/animations/pixel_rain_anim.h`, `solid_splash_anim.h`
- Our recon: `docs/research/qmk-effects-recon.en.md` (this repository)
