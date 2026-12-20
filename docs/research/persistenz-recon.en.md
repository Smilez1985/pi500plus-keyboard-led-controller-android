# Recon: What stays when the app is closed? (lighting persistence)

> Language: [Deutsch](persistenz-recon.md) | English

Status: 20.12.2026. Read-only (no device changes): firmware sources
`raspberrypi/vial-qmk` (`quantum/rpi.c`, `quantum/rpi.h`, `quantum/vialrgb.c`,
`keyboards/rpi/pi500plus/pi500plus.c`), README of `raspberrypi/keyboard-firmware`
and our own research documents.

## Summary

| What | Runs without the app? | Survives app close | Survives reboot |
|---|---|---|---|
| Firmware effect (slot 7 saved) | **yes** (RP2040 computes it itself) | **yes** | **yes** |
| Direct colours / own preset (0xFC/0x0D) | **yes** (Direct mode) | **yes** | **yes** |
| Effect over own preset (software animation) | **no** — the app computes it | only while the app runs | no |

## Evidence (firmware sources)

- **Mode slots**: `RPI_RGB_SEQUENCE_MODES_MAX = 7` (slots 0–6, Fn+F4 cycle; 0 = OFF),
  `RPI_RGB_SEQUENCE_MODE_CUSTOM_INDEX = 7` ("Custom", default DIRECT),
  `RPI_RGB_MODES_MAX = 8` (slots 0–7). `quantum/rpi.h`.
- **SET_MODE (0xFC/0x06) writes NVM/flash**: handler → `configure_rpi_rgb_mode()`
  → `nvm_rpi_set_rgb_mode()`. A slot's content (effect, speed, fixed_hue, hue, sat,
  startup animation, flags) is therefore **persistent**. `quantum/rpi.c`.
- **Active slot**: `SET_CURRENT_MODE_INDEX` (0xFC/0x04) with `save_index=1` →
  `nvm_rpi_set_rgb_mode_index()` → startup mode after power-on.
- **Direct LEDs**: `SAVE_DIRECT_LEDS` (0xFC/0x0D) → `save_rpi_direct_leds()` →
  `nvm_rpi_set_custom_led()` for all 85 LEDs (HSV); space for
  `RPI_RGB_CUSTOM_LEDS_MAX = 16*6 = 96`. Entering a DIRECT slot loads the saved LEDs
  (`load_rpi_direct_leds()`).
- **Boot**: `pi500plus.c` → `rpi_rgb_matrix_startup()` →
  `reload_rpi_rgb_mode_from_eeprom()` + `rgb_matrix_reload_from_eeprom()`, then the
  startup animation from `mode.startup_animation` (e.g. `START_ANIM_B_FADE_VAL`).
- **README keyboard-firmware**: "The current illumination mode and colour are stored in
  Flash, outside firmware area … retained when you upgrade … `-w` clears these
  settings."
- **Effects do not read per-key colours**: `vialrgb_direct_anim.h` is the only effect
  that uses `g_direct_mode_colors`; all others take `rgb_matrix_config.hsv` (see
  `qmk-effects-recon.en.md`). A per-key module like the community `key_colors`
  (e.g. `kolbenhans/qmk-vial-keycolors-omarchy` for QMK/Vial) does **not** exist in
  the `raspberrypi/vial-qmk` fork (code search `key_colors` at `org:raspberrypi`:
  0 hits).

## What the app does today (0.13.0)

- **Light → "Apply & save"**: `0xFC/0x0D` (direct LEDs), then `0xFC/0x04 [7,1]` (slot 7
  saved) → survives app close and reboot.
- **Patterns → "Keep"** (firmware effect): `applyEffect` writes slot 7 (`0xFC/0x06` →
  NVM) and sets the index with `save=1` → runs in the controller, without the app and
  after reboot. `LastState` re-applies it on app start if needed.
- **Patterns → "Keep"** (own preset + effect): only `mix_effect`/`mix_preset` in the app
  prefs; the app computes the animation (60 ms frames, Direct-Fastset). With the app
  closed the last frame stays in the Direct buffer (no further movement).

## Options for "keeps running when the app is closed" (best practice)

1. **Choose a firmware effect** (standard colour mode) — the only variant that the LED
   controller animates by itself without a host; survives closing and reboot. Already
   built.
2. **Static own pattern** — "Apply & save" stores direct LEDs + index; after boot the
   keyboard shows the pattern. Already built.
3. **Effect over own preset (software mix)** — not possible on the RP2040 while the
   firmware does not colour effects per key. Three routes:
   - **A. Foreground service + `BOOT_COMPLETED`**: the app keeps the frame loop alive in
     a foreground service (with notification) even when the activity is closed; after
     reboot a `BOOT_COMPLETED` receiver restarts the service. Limits: Android may stop
     services under memory pressure, force-stop prevents the restart; battery use; no
     replacement for firmware.
   - **B. Snapshot into the keyboard**: when leaving / "Keep" the mix, save the last
     frame via `0xFC/0x0D` as direct LEDs and set index 7 → after reboot the still image
     in the preset colours is shown (no motion, but colours are there).
   - **C. Firmware wish**: propose a `key_colors`-like module (per-key base for effects)
     to `raspberrypi/vial-qmk` — out of our hands.

## Recommendation

- **A first** (keep the stage small: service + notification + `BOOT_COMPLETED`) and say
  honestly in the UI: "runs while the service runs".
- **B as an addition** on "Keep" of a mix (toggle "write to the keyboard as a still image
  on exit"), so after a reboot the right colours are guaranteed.
- **C** as a prepared issue text (not a prerequisite).
