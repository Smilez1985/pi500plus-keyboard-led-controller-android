# Pi 500+ Keyboard LED Controller for Android

**Language:** English · [Deutsch](README-de.md)

<p align="center">
  <img src="tools/logo/logo-1024.png" width="144" height="144" alt="Pi 500+ Keyboard LED Controller app icon: a glowing RGB keycap above a white glowing keyboard" />
</p>

An Android app for the **Raspberry Pi 500+** (LineageOS / Android on Raspberry Pi 5)
that controls the RGB backlight of the built-in mechanical keyboard, lets you build
your own colour patterns key by key, and updates the keyboard firmware.

It is the Android counterpart to the Linux tools
[`raspberrypi/rpi-keyboard-config`](https://github.com/raspberrypi/rpi-keyboard-config)
and [`wobbo/rpi500plus-led`](https://github.com/wobbo/rpi500plus-led) — with a touch-first
UI instead of a terminal.

> **Status:** 0.32.1 — keyboard detection, per-key colour preview, light page with
> palette and paint-style picker, live preview on the real keyboard, apply & save,
> global on/off, undo/cancel, own presets as JSON (with press colours) incl.
> export/import, built-in default preset "Colors", colour history, pipette,
> press colours, all 45 firmware effects (gallery with previews, preview/keep/reset,
> default or own-preset colour, speed setting), global keyboard shortcut
> (Ctrl+Alt+F6, changeable), background service, **in-app firmware update and
> downgrade** (1.20 / 1.11 / 1.10, sha256-checked), four tabs, English and German
> (switchable in the menu), signed release APK, trademark-free app icon.
> The plan lives in [`docs/blaupause/`](docs/blaupause) (design and roadmap are
> in German and English: `*.md` German, `*.en.md` English).

## Screenshots

| Light | Patterns |
|---|---|
| ![Light tab](docs/screenshots/light.png) | ![Patterns tab](docs/screenshots/patterns.png) |

| Info | Firmware |
|---|---|
| ![Info tab](docs/screenshots/info.png) | ![Firmware tab](docs/screenshots/firmware.png) |

Screenshots from the Pi 500+ itself (0.32.1, English UI). German screenshots: [README-de.md](README-de.md).

## What it does today (0.32.1)

- **Light** — brightness and global hue sliders on top; the keyboard is the canvas: tap keys (single or multi-select), pick a
  colour from the 12-swatch palette or mix your own with the hue bar and the
  saturation/value field (like in a paint program). The selected keys change at once on
  the preview *and* on the real keyboard; **Apply & save** stores them in the keyboard's
  EEPROM. Also on this tab: **Undo**, **Cancel** (back to the saved state), global
  **Light on/off**, **Pipette** (take the colour of a key), **Recently mixed** (last 10
  colours), own presets as JSON files with export/import, the **shortcut** for
  light on/off (default Ctrl+Alt+F6, changeable), and **press colours**: a second colour
  per key that shows while the key is held (toggle "Press colour"; keys with a press
  colour show their caption bold and underlined in that colour).
- **Patterns** — two sub-tabs. **Colour patterns**: five built-in patterns (rainbow,
  warm gradient, wave, zones, checkerboard) as tiles with preview; tapping one uses it
  as the colour source, **Duplicate** opens it in the Light editor. **Effects**: the
  44 built-in firmware effects (solid, gradients, breathing, bands, cycles, spiral,
  rain, reactive, splash …) plus **No effect — only the colours**. Tapping an effect
  previews it on the keyboard and in an animated keyboard picture; **Keep** stores it,
  **Reset** restores the state before the preview; a **Tempo** slider sets the speed.
  Colour source: firmware default, or one of your saved presets — the effect is then
  laid over the preset colours as a software animation. Loading a preset also brings a
  short transition (blank → preset)
- **Firmware** — *Check for firmware update* (manifest with sha256 and `requires`
  steps), *Update* downloads the UF2 and verifies size + sha256, *Flash now* writes it
  over BOOTSEL via `/vendor/bin/pinctrl` without rebooting the Pi; *Re-flash* repairs.
  A version dropdown offers 1.20 (recommended) and the older versions 1.11 / 1.10
  (no RGB control); "factory state" marks whichever version this keyboard had on first
  start. A downgrade asks first. After flashing the app re-applies the
  last saved lighting state.
- **Info** — logo, Shizuku/root status with test button, keyboard identity, protocol
  versions, keyboard input test (8 s countdown, shows key presses on screen only).
- **Status row** (10.8) — one broadcast colours the F1–F12 row (e.g. green/red for CI), a
  second takes it back and restores the previous colours plus the effect. Can be switched
  off in the Info tab ("Allow F1–F12 status row by broadcast"); agent guide in
  `skills/broadcast/SKILL.md`.
- **Planned** — polish (8.1), distribution texts (9.x), upstream issue about
  `key_colors` (10.7).

## How to use

The app has four tabs at the bottom: **Light**, **Patterns**, **Firmware**, **Info**.
Everything you change is first a *preview* — nothing is written to the keyboard's memory
until you press the save button of that tab.

### First start

1. Allow the USB access dialog for the keyboard (or open **Info** and press
   "Allow USB access"). LED control then works without root. For the shortcut listener,
   press colours and the firmware update, grant Shizuku/root access as well (or press
   "Request Shizuku permission" on **Info**).
2. **Info** shows whether Shizuku runs, the permission is granted and the root command
   works ("uid=0 …"). The same page shows keyboard model, firmware, VIA/Vial protocol
   versions, LED count and the `hidraw` device.

### Setting key colours (Light tab)

1. The picture of the keyboard is your canvas. **Tap a key** to select it — tap it again
   to deselect. Use **All** / **None** to select all 85 keys or clear the selection.
2. Pick a colour: tap one of the square **palette** swatches, or mix your own in
   **Base colour** (hue bar + saturation/brightness field, like in a paint program).
   The selected keys show the new colour in the picture *and* on the real keyboard at
   once.
3. Press **Apply & save** ("Übernehmen"). This writes the colours into the keyboard, so
   they survive unplugging and rebooting. **If you do not press Apply, the colour is
   only a preview** — picking another key or colour replaces it.
4. **Undo** takes back the last colour change; **Cancel** reloads what is saved in the
   keyboard (throws all unsaved changes away).
5. On the right: **Brightness** and **Global hue** sliders (hue affects firmware
   effects that use the default colour), **Pipette** (tap it, then tap a coloured key
   to copy that colour), **Recently mixed** (your last 10 own colours — handy if you
   forgot a key), and the own-colour mixer.

### Press colour (a second colour while a key is held)

1. Tap the button **Press colour: off** so it reads **Press colour: ON**.
2. Select the keys you want (as above) and pick a colour from the palette or mixer.
   The colour is now stored as the *press colour* of those keys — the main colour is
   not changed.
3. Press the key on the keyboard: it shows its press colour for at least a quarter of
   a second, then returns to its normal colour. In the picture, keys that have a press
   colour show their caption bold and underlined in that colour.
4. Long-press the **Press colour** button to clear all press colours.
5. With press colours active the **pipette** reads the press colour of the tapped key.

### Saving and reusing colour presets

- **Save as preset**: type a name — or pick an existing preset from the list and confirm
  "Overwrite …?" to replace it.
- **Load preset** applies a saved preset to the keyboard; **Export** / **Import** write
  and read `.json` files through Android's file picker.
- **Pipette** picks the colour of any key you tap; **Recently mixed** keeps the last 10
  self-mixed colours.

### Effects (Patterns tab)

1. Tap an effect in the list. It is previewed on the keyboard and in the animated
   keyboard picture: the caption says "Preview: … — keep or reset".
2. **Keep** stores it in the keyboard (it then runs in the keyboard itself, also without
   the app); **Reset** restores the state before the preview.
3. **Colour** decides which colours the effect uses:
   - **Standard (firmware)** — the effect's own colours,
   - **own preset…** — your own saved preset (e.g. "Bunt", "Regenbogen"). The effect is
     then animated by the app over your preset colours (runs while the app or its
     background service is active).
4. **No effect — only the colours** switches the effect off: the keyboard shows just
   your per-key colours.

### Light on/off and shortcut

- The **Light off / Light on** button on the Light tab switches the whole backlight off
  and back on without touching your colours.
- **Shortcut** (default **Ctrl+Alt+F6**, changeable): press the recorded combination on
  the keyboard to toggle the light while the app (or background service) runs.
- You can also toggle light, keep working with press colours and the shortcut when the
  app is closed: a small foreground service keeps them alive (notification "Pi 500+
  LED controller active"). After a reboot the service starts again.

### Status row on F1–F12 (broadcast, 10.8)

For automation (e.g. CI or agent status) the function-key row can be coloured by
broadcast — without opening the app:

```sh
# whole row green
am broadcast -a org.pi500kbd.action.STATUS_SET --es color '#22CC22'
# single keys: F1 green, F2 red, the rest unchanged (empty item = unchanged)
am broadcast -a org.pi500kbd.action.STATUS_SET --es colors '#22CC22,#CC2222,,,,,,,,,,'
# take it back (previous colours and effect/mix return)
am broadcast -a org.pi500kbd.action.STATUS_CLEAR
```

The answer is in the output of `am broadcast` (`result=0, data="gesetzt"` /
`"zurueck"`; `result=1, data="fehler: …"` on problems). If the light is off it stays
off. An action in the light editor or an effect preview in the app ends the status row.

### Updating the keyboard firmware (Firmware tab)

1. **Check firmware update** compares the keyboard's firmware with the bundled manifest
   and shows whether an update is available (plus the steps needed, in case intermediate
   versions are required).
2. **Update** downloads the UF2 and verifies size and SHA-256; the button then becomes
   **Flash now**.
3. **Flash now** puts the keyboard into its bootloader (BOOTSEL), copies the file and
   restarts the keyboard — the Pi itself is not rebooted. Do not unplug the keyboard
   while it flashes (it takes a few seconds).
4. **Re-flash** flashes the same version again (repair). The version dropdown also lets
   you pick 1.11 (factory state) or 1.10 — these have no RGB control (no Vial), the app
   warns before a downgrade. After flashing, the keyboard's stored settings are reset;
   the app re-applies your last lighting state.

## How it talks to the keyboard

The keyboard is a USB HID device (`2e8a:0011`). Firmware 1.20 and later expose a Vial
raw-HID interface (usage page `0xFF60`), which the app drives through `hidraw` with a
33-byte request (report id `0x00` + 32 bytes) and a 32-byte reply, using the VIA /
Vial / VialRGB / Raspberry Pi command set — the same protocol the Linux tool uses. The
`hidraw` node is looked up at runtime from the report descriptor (not hard-coded), and
the root-side Shizuku UserService keeps the file descriptor open and discards stale
replies before every command. The full protocol and the research behind it are in
[`docs/research/linux-treiber-research.md`](docs/research/linux-treiber-research.md)
and [`docs/research/android-vs-linux.md`](docs/research/android-vs-linux.md).

Firmware 1.11 and older have no such interface, so the firmware update is a
prerequisite for LED control — which is why the updater is built into the app.

## Privacy

**No keystrokes are ever logged or stored.** The app reads `/dev/input/event*` in memory
solely for the configurable shortcut (default Ctrl+Alt+F6: light on/off) and the per-key
press colours; each press is mapped to its LED and discarded at once — no text, no
history, no files, no network. The keyboard input test on the Info page only shows the
last presses on screen for 8 seconds and writes nothing to logs or files. Release
builds contain no key logging at all.

## Requirements

- Raspberry Pi 500+ running Android 7+ (minSdk 24; tested on LineageOS with Android 17,
  kernel 6.18)
- USB access to the keyboard (system dialog on first start) — enough for LED control
  without root; **Shizuku** (as root via Magisk) or `su` is additionally needed for
  `/dev/input/event*` (shortcut listener, press colours) and `/vendor/bin/pinctrl`
  (firmware update); grant the Shizuku permission when the app asks for it
- Keyboard firmware 1.20+ for RGB control (older firmware 1.11/1.10 has no raw-HID
  interface — the app offers the in-app update on first start)

## Documentation

Every document exists in German and English (language line at the top of each file).

| Document | Language | Content |
|---|---|---|
| Blueprint | [Deutsch](docs/blaupause/design.md) · [English](docs/blaupause/design.en.md) | What, how, why |
| Roadmap | [Deutsch](docs/blaupause/roadmap.md) · [English](docs/blaupause/roadmap.en.md) | What is still missing, in single achievable steps |
| Changelog | [Deutsch](docs/blaupause/changelog.md) · [English](docs/blaupause/changelog.en.md) | Released versions only (no "Unreleased") |
| Linux tool & protocol research | [Deutsch](docs/research/linux-treiber-research.md) · [English](docs/research/linux-treiber-research.en.md) | Linux tool and protocol research |
| Android vs Linux | [Deutsch](docs/research/android-vs-linux.md) · [English](docs/research/android-vs-linux.en.md) | What Android reuses from the Linux side and what had to be built |
| QMK effects recon | [Deutsch](docs/research/qmk-effects-recon.md) · [English](docs/research/qmk-effects-recon.en.md) | How the 45 VialRGB effects behave (QMK sources) |
| Persistence recon | [Deutsch](docs/research/persistenz-recon.md) · [English](docs/research/persistenz-recon.en.md) | What stays after app close / reboot (firmware NVM, slots, options) |

## Building

The Android project lives in [`android/`](android) (Gradle, Java, Material 3).
Before every push, `sh ci/lokal.sh` runs the local checks (XML, EN/DE string parity,
icon assets, version, Gradle configuration and the repository secret/identity scan).
Every push to `main` runs the `build-apk` GitHub Actions workflow, which builds
the debug APK and a release APK signed with the project's own release keystore
(stored only as GitHub Secrets — never in the repository) and uploads both as
artifacts as `pi500plus-keyboard-led-controller-<version>-<buildtype>.apk`.
Tagged releases (`v*`) carry the signed APK under *Releases*. Local builds need a
JDK 21 and an Android SDK on an x86_64 host (aapt2 is not available for aarch64).
The app icon is generated by `tools/logo/make_logo.py` and `make_icons.py`.

## Credits

- [`raspberrypi/rpi-keyboard-config`](https://github.com/raspberrypi/rpi-keyboard-config)
  (BSD-3-Clause) — protocol reference
- [`raspberrypi/keyboard-firmware`](https://github.com/raspberrypi/keyboard-firmware) —
  the official firmware images and updater
- [`vial-kb/vial-qmk`](https://github.com/vial-kb/vial-qmk) — Vial / VialRGB protocol
- [`wobbo/rpi500plus-led`](https://github.com/wobbo/rpi500plus-led) — inspiration for the
  desktop GUI

## License

MIT — see [`LICENSE`](LICENSE).

## Built with

Developed and tested on the Pi 500+ itself (LineageOS 24, Android 17) with our own
Android CI runner (`ci-runner`) — build, unit tests and the signed release APK run
through GitHub Actions from that same device.
