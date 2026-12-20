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

> **Status:** 0.6.0 — Shizuku/root access, keyboard detection, KeyboardView preview
> with physical ISO key shapes and DE/EN captions, light page with palette,
> paint-style picker, live preview on the real keyboard, apply & save, global on/off,
> undo/cancel and own presets with JSON export/import; four tabs, English/German,
> signed release APK, trademark-free app icon.
> LED control and firmware update are next; the plan lives in
> [`docs/blaupause/`](docs/blaupause) (design and roadmap are in German; the app itself
> is multilingual: English and German at least).

## What it will do

- **Light** — on/off, brightness, colour, and any of the 45 built-in firmware effects.
- **Patterns** — a visual keyboard preview where you tap keys (single or multi-select),
  pick a colour, and apply it. Save your patterns locally or in the keyboard's flash.
  All built-in effects plus a set of ready-made colour patterns are included and can
  be duplicated and edited.
- **Firmware** — a dedicated *Check for firmware update* menu item. The app knows the
  installed version, compares it with the latest release from
  `raspberrypi/keyboard-firmware`, handles required intermediate steps if a release
  ever needs them, and flashes the keyboard over BOOTSEL — without rebooting the Pi.
- **Info** — Shizuku/root status, keyboard identity, protocol versions.

## How it talks to the keyboard

The keyboard is a USB HID device (`2e8a:0011`). Firmware 1.20 and later expose a Vial
raw-HID interface (usage page `0xFF60`), which the app drives through `hidraw` using
the VIA / Vial / VialRGB / Raspberry Pi command set with 32-byte reports — the same
protocol the Linux tool uses. The full protocol and the research behind it are in
[`docs/research/linux-treiber-research.md`](docs/research/linux-treiber-research.md).

Firmware 1.11 and older have no such interface, so the firmware update is a
prerequisite for LED control — which is why the updater is built into the app.

## Requirements

- Raspberry Pi 500+ running Android (tested on LineageOS with Android 17, kernel 6.18)
- **Shizuku** running (as root via Magisk) or `su` — needed for `/dev/hidraw*`,
  `/vendor/bin/pinctrl` and mounting the RP2040 bootloader drive
- Keyboard firmware 1.20+ (the app updates it itself)

## Documentation

| Document | Language | Content |
|---|---|---|
| [`docs/blaupause/design.md`](docs/blaupause/design.md) | German | The blueprint: what, how, why |
| [`docs/blaupause/roadmap.md`](docs/blaupause/roadmap.md) | German | What is still missing, in single achievable steps |
| [`docs/blaupause/changelog.md`](docs/blaupause/changelog.md) | German | Released versions only (no "Unreleased") |
| [`docs/research/linux-treiber-research.md`](docs/research/linux-treiber-research.md) | German | Linux tool and protocol research |

## Building

The Android project lives in [`android/`](android) (Gradle, Java, Material 3).
Before every push, `sh ci/lokal.sh` runs the local checks (XML, EN/DE string parity,
icon assets, version, Gradle configuration and the repository secret/identity scan).
Every push to `main` runs the `build-apk` GitHub Actions workflow, which builds
the debug APK and a release APK signed with the project's own release keystore
(stored only as GitHub Secrets — never in the repository) and uploads both as
artifacts. Local builds need a JDK 21 and an Android SDK on an x86_64 host.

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
