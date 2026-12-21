# Pi 500+ Keyboard LED Controller for Android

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

> **Status:** 0.24.0 — keyboard detection, KeyboardView preview with physical ISO key
> shapes and DE/EN captions, light page with palette, paint-style picker, live preview
> on the real keyboard, apply & save, global on/off, undo/cancel, own presets with
> JSON export/import, colour history and pipette, firmware effects in the Patterns tab
> with preview/keep/reset and default-or-own colour, global keyboard shortcut
> (Ctrl+Alt+F6, changeable); four tabs (Firmware is still a placeholder), English and
> German, signed release APK, trademark-free app icon.
> Still missing: brightness/global hue, firmware update inside the app, the pattern
> gallery; the plan lives in [`docs/blaupause/`](docs/blaupause) (design and roadmap are
> in German; the app itself is multilingual: English and German at least).

## Screenshots

| Light | Patterns (effects) |
|---|---|
| ![Light tab](docs/screenshots/light.png) | ![Patterns tab](docs/screenshots/patterns.png) |

| Info | Firmware (placeholder) |
|---|---|
| ![Info tab](docs/screenshots/info.png) | ![Firmware tab](docs/screenshots/firmware.png) |

Screenshots from the Pi 500+ itself (0.7.0 screenshots, German UI; the app has an English UI too).

## What it does today (0.24.0)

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
- **Patterns** — the 44 built-in firmware effects (solid, gradients, breathing, bands,
  cycles, spiral, rain, reactive, splash …). Tapping an effect previews it on the
  keyboard and in an animated keyboard picture; **Keep** stores it, **Reset** restores
  the state before the preview. Colour source: firmware default, or one of your saved
  presets — the effect is then laid over the preset colours as a software animation
- **Firmware** — placeholder. Planned: *Check for firmware update* menu item, install
  the latest release from `raspberrypi/keyboard-firmware` with required intermediate
  steps, flash over BOOTSEL via `/vendor/bin/pinctrl` — without rebooting the Pi.
- **Info** — logo, Shizuku/root status with test button, keyboard identity, protocol
  versions, keyboard input test (shows key presses for 8 s).
- **Planned** — firmware update inside the app (stage 5), pattern gallery (stage 7),
  software mix running in the background (stage 10.5) and a snapshot option (10.6).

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

## Requirements

- Raspberry Pi 500+ running Android 7+ (minSdk 24; tested on LineageOS with Android 17,
  kernel 6.18)
- **Shizuku** running (as root via Magisk) or `su` — needed for `/dev/hidraw*`,
  `/dev/input/event*` (shortcut listener) and later `/vendor/bin/pinctrl` for the
  firmware update; grant the Shizuku permission when the app asks for it
- Keyboard firmware 1.20+ (1.11 has no raw-HID interface; the updater inside the app is
  still on the roadmap)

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
