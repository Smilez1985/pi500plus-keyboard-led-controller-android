# Draft: Raspberry Pi forum post (LineageOS 24.0 / Pi 500+ thread) — NOT posted yet

Status: Entwurf (21.12.2026). Wird erst überarbeitet und abgeschickt, wenn 1.0.0 als
Latest-Release steht.

---

**Title:** Pi 500+ keyboard RGB + firmware update under Android (open-source app)

Hi everyone,

if you run Android (e.g. KonstaKANG's LineageOS 24 for Raspberry Pi 5) on a Pi 500+,
the mechanical keyboard's RGB lighting and firmware can't be configured natively.
I wrote an open-source Android app for that:

https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android

What it does:

- talks to the keyboard's Vial/QMK raw-HID interface via Shizuku (root) — per-key
  RGB colours, all 45 QMK effects, key-press colours, presets (export/import), a
  global light on/off shortcut (default Ctrl+Alt+F6), background service
- in-app firmware updater: checks against a manifest with sha256, downloads the UF2
  (with a root helper fallback when Android restricts the app's network), flashes via
  pinctrl/BOOTSEL without rebooting the Pi, and can also re-flash or switch between
  1.20 / 1.11 / 1.10
- English/German UI, MIT licence, screenshots and test notes in the repository

Tested on a Pi 500+ with LineageOS 24 (Android 17) and keyboard firmware 1.20.

Feedback welcome.
