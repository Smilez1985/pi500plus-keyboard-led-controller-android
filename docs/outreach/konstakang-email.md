# Draft: e-mail to KonstaT (KonstaKANG) — NOT sent yet

Status: Entwurf (21.12.2026). Wird erst überarbeitet und abgeschickt, wenn 1.0.0 als
Latest-Release steht. Absender: Smilez1985.

---

Subject: Pi 500+ keyboard LED + firmware app for your LineageOS 24 builds (open source)

Hi KonstaT,

first of all, huge thanks for your LineageOS 24 (Android 17) builds for the
Raspberry Pi 5 / 500+ — running it on a Pi 500+ with an NVMe SSD works remarkably well.

Since the Pi 500+ mechanical keyboard's RGB LEDs and firmware updates can't be
configured natively under Android out of the box, I built a dedicated open-source
Android app for your builds:

https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android

It uses Shizuku/root to talk directly to the keyboard's Vial/QMK raw-HID interface
(per-key RGB colours, all 45 QMK effects, key-press colours, a global shortcut, a
background service, and an in-app firmware updater to 1.20+ via pinctrl without
rebooting).

If you think this would be helpful for other Pi 500+ users running your builds, I'd be
thrilled if you'd consider mentioning or linking it in your FAQ / device notes.

Best regards,
Smilez1985
