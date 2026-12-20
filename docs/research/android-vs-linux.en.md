# Android versus Linux — what can be taken over from the Linux template directly and what we build ourselves

> Language: [Deutsch](android-vs-linux.md) | English

Status: 20.12.2026. Measured on the Raspberry Pi 500+ with LineageOS (Android 17,
kernel 6.18.62-g6a08ef0fe6e1-v8-16k, aarch64). Sources, unless named otherwise:
code of `raspberrypi/rpi-keyboard-config` and `raspberrypi/keyboard-firmware`,
Android documentation and measurements via Shizuku/root on the device.

> **Rules for this file**
> - Research and inventory, not a contract. What applies is stated in
>   `../blaupause/design.md`.
> - "Measured" means: looked up on the device with a command. "Source: web/docs" means:
>   read, not measured here. "Open" means: not measured.
> - The comparison applies to the Pi 500+ with the LineageOS-KonstaKANG kernel;
>   other Android builds can differ in permissions and modules (named below).

---

## 1. Short answer

Android is Linux at its core, and **the entire kernel side is present unchanged and
is not touched by us at all**: `hid`, `hidraw`, `usbhid`, `hid_generic`,
`usb_storage`, `vfat` are built in (measured in `/proc/config.gz`), the device
appears the same way as `/dev/hidraw3` with the same report descriptors as under
Raspberry Pi OS, and `/proc/device-tree` and `/sys` look identical.

What is missing is **the userspace environment of the Linux template**: udev, `bash`,
`udevadm`, `lsblk`, Python, `libhidapi-hidraw`, udisks automount, systemd. None of
that affects the device protocol; it affects the tools around it. Therefore:

- **Adopt directly:** firmware images (unchanged), protocol and command codes,
  GPIO numbers and the BOOTSEL sequence, sysfs paths, effect list, keycode values,
  check criteria (VIA ≥ 9, Vial ≥ 4, firmware ≥ 1.20).
- **Build ourselves:** the protocol client in Java (replaces `libhidapi` + Python),
  root access via Shizuku UserService (replaces udev/group), update orchestration
  with `/sys` polling instead of `udevadm`/`lsblk`, manifest/sha256/`requires` chain,
  UI, pattern storage, restore at start.
- **Not needed at all:** kernel drivers, firmware change, QMK build, kernel modules,
  own udev rules.

## 2. Measured comparison (20.12.2026)

| Component | Linux template (Raspberry Pi OS) | Android on the Pi 500+ | Verdict |
|---|---|---|---|
| Kernel driver for the keyboard | `usbhid` + `hid-generic` + `hidraw`; no Pi special drivers | `CONFIG_HID=y`, `CONFIG_HIDRAW=y`, `CONFIG_USB_HID=y`, `CONFIG_HID_GENERIC=y` (from `/proc/config.gz`); modules `hid_generic`, `usbhid`, `hid_multitouch` in `/sys/module` | **identical, adopt = do nothing** |
| hidraw nodes | `/dev/hidraw*`, created by the kernel | `/dev/hidraw0…4` (major 503), `hidraw3` = Vial interface (report descriptor `06 60 ff 09 61 …`) | **identical** |
| Find the device | hidapi enumerate: VID `2e8a`, PID `0011`, serial `vial:f64c2b3c`, Usage Page `0xFF60`, Usage `0x61` | The same values in `/sys/class/hidraw/hidraw*/device/uevent` (`HID_ID`, `HID_UNIQ`, `HID_PHYS`) and in the `report_descriptor`; the file is `r--r--r--` → **readable even by the app without root** | adopt as `/sys` search instead of hidapi |
| Access permission on `/dev/hidraw*` | udev rule `99-rpi-keyboard.rules`: `0660 GROUP=plugdev TAG+=uaccess` | ueventd rule `/system/etc/ueventd.rc:78`: `/dev/hidraw* 0660 system system` (measured in the file); the group `system` is not reachable by an app | **equivalent mechanism, but not usable for apps** → root/Shizuku (measured) or USB host API (open) |
| SELinux | not active | `getenforce` = **Permissive** (measured); `CONFIG_SECURITY_SELINUX=y` | no hurdle here; open for enforcing builds |
| Transport API | `libhidapi-hidraw.so.0` (C, ctypes wrapper) | No `libhidapi*` in `/system/lib64` or `/vendor/lib64` (measured) | **build ourselves**: `open`/`read`/`write` on the hidraw FD (file I/O, write 33 bytes with report ID `0x00`, read 32 bytes — measured on the device) |
| Message format | 33-byte report, reply 32 bytes, `cmd`/`subcmd` comparison, max. 5 repetitions | unchanged (verified on the device via `hidraw3`: VIA 9, Vial 6, 85 LEDs) | **adopt 1:1** |
| GPIO / BOOTSEL | `pinctrl set 121 op pn dl; set 118 op pn dh; set 121 dh; set 118 dl` (`KEYB_RUN`, `KEYB_BOOTSEL`) | `/vendor/bin/pinctrl` present and knows both: `118: … // KEYB_BOOTSEL/GPIO18`, `121: … // KEYB_RUN/GPIO21` (measured) | **adopt 1:1** |
| RP2040 BOOTSEL drive | udev/udisks mount `RPI-RP2` automatically, the script uses `lsblk` + `udevadm info` | no automount, no `lsblk`, no `udevadm`; but the `usb_storage` module is there, the device appears as `/dev/block/sdb1` (measured during the 1.11→1.20 flash), `vfat` in the kernel (`CONFIG_VFAT_FS=y`), `/system/bin/mount` + `umount` + `sync` work | **method new (Java + `/sys/block` polling), procedure the same** |
| Firmware files | `/usr/lib/firmware/raspberrypi/keyboard/*.uf2` + `versions.txt` (Debian package) | No `/usr/lib/firmware` provided → UF2+manifest into the APK asset or from GitHub (sha256-secured) | **build ourselves** (manifest/download) |
| Update script | `bash`, `getopts`, `lsusb -v`, `udevadm`, `lsblk` | no `bash`, no `lsusb`, no `udevadm`, no `lsblk` (measured: `command -v` finds none of them, only `sh`/toybox) | **reimplement in Java; the procedure as template** |
| Protocol tool | Python `rpi-keyboard-config` (BSD-3) + `RPiKeyboardConfig` package | no `python`/`python3` (measured) | **port to Java**; take over the data (effects, keycodes) |
| Device/board detection | `/proc/device-tree/model`, `chosen/rpi-boardrev-ext`, `chosen/rpi-country-code`; USB product string | `/proc/device-tree/model` = "Raspberry Pi 500 Rev 1.0", `rpi-boardrev-ext` readable (measured) | **identical** |
| Cleaning up the Linux permissions | udev rule + `plugdev` | not applicable; root opens `/dev/hidraw*` (measured on the device by a Shizuku-capable path: `chmod`/open as root) | — |
| Restoring settings after login | systemd user service (`wobbo/rpi500plus-led`) | no systemd → `BOOT_COMPLETED` receiver + start hook in the app | **build ourselves** (Android way) |
| USB host view of the app | n/a | feature `android.hardware.usb.host` present (measured `pm list features`); `/dev/bus/usb/*` is `root:usb 0660`, access only via `UsbManager`; `claimInterface(force=true)` detaches the kernel driver (source: Android docs/web) | **open**: whether the detach works on the Vial interface (1.1) without disturbing the keyboard (interface 0) is **not measured** |

## 3. What is adopted directly (detail)

1. **Firmware images** — `pi500plus-keyboard-fw-iso.uf2` (and ANSI/JIS) unchanged,
   SHA-256 from the upstream repo (`ab2dc1fd…` for ISO 1.20), checksum in the manifest.
   No recompilation, no QMK/Vial build needed.
2. **Device identity** — VID `0x2e8a`, PID `0x0011` (500+; `0x0010` = 500),
   Usage Page `0xFF60`, Usage `0x61`, serial `vial:f64c2b3c`, bootloader `2e8a:0003`.
3. **Protocol** — VIA `0x01–0x08`, Vial `0xFE` (sub `0x00` info, `0x05–0x08` unlock),
   VialRGB `0x40–0x44` (direct-fastset `<H start><B count>` + 3×HSV, max. 9 LEDs/packet),
   RPi `0xFC 0x01–0x0E` (version, presets, hue, brightness, save direct LEDs).
4. **Check criteria** — VIA protocol ≥ 9, Vial protocol ≥ 4, firmware version ≥ 1.20;
   VialRGB flag bit 0; LED geometry via `0x44` (x, y, flags, row, col).
5. **GPIO** — numbers `118` (BOOTSEL) and `121` (RUN), order of the four `pinctrl` calls,
   fallback reset `121 dl; 121 dh`, waiting times (BOOTSEL device ≤ 20 s).
6. **Data** — 45 effect names/IDs, VIA keycode table (702 lines of `keycodes.py` as
   a value table), switch matrix ISO/ANSI/JIS and the Pi 500→500+ conversion,
   preset structure (flags, speed, fixed hue, start animation `0x00–0x04`, hue, sat).
7. **Error semantics of the original** — no keyboard found = named abort,
   "unable to open device" instead of silently continuing, sha256 check before every flash.

## 4. What we have to build ourselves (detail)

| Part | Why the template does not provide it | Android path (decided) |
|---|---|---|
| hidraw I/O in Java | no `libhidapi`, no Python | `FileInputStream`/`FileOutputStream` on the FD (root via Shizuku UserService), 33-byte write / 32-byte read as measured on the device |
| Root bridge | Android apps have no `plugdev`; the udev rule does not apply | Shizuku permission + **UserService** (runs as root); `su` as fallback (stage 1 built) |
| Persistent HID channel | Linux starts a process per call — irrelevant there, under Android Shizuku binds per call | the same UserService will later keep the hidraw FD open (planned stage 2.5) |
| Device search | hidapi `hid_enumerate` is missing | scan `/sys/class/hidraw/*/device/report_descriptor` + `uevent` for `0660ff0961`/`2e8a`/`0011` (readable without root) |
| Device version/variant | `lsusb -v` is missing | `/sys/bus/usb/devices/<n>/bcdDevice`, `product`, `/proc/device-tree/chosen/rpi-boardrev-ext` |
| Update procedure | `udevadm`, `lsblk`, `bash` are missing | poll `/sys/bus/usb/devices` and `/sys/block` in a loop; `mount -t vfat`; `cp`; `sync`; `umount`; success only when `bcdDevice` = target and `0xFF60` present |
| Manifest, download, chain | no Debian package, no guaranteed access to `versions.txt` | `firmware/manifest.json` (version, URL, size, sha256, `requires`), bundled in the APK, updatable from the repo |
| Interface, patterns, storage | GTK4/GNOME integration is not transferable | own Android UI (`KeyboardView`), `PatternStore` (JSON), restore at start |
| Notification/state | systemd service | `BOOT_COMPLETED` receiver, app start |
| Without root | Linux needs the `plugdev` group (no root!) | **open**: USB host API + `claimInterface(force=true)` — measure first, then decide |

## 5. What is not needed

- No kernel driver, no kernel patch, no modules: `hidraw` is built in.
- No change to the keyboard firmware (the RP2040 firmware remains Raspberry Pi's
  official Vial-QMK build).
- No own QMK build, no `libhidapi` port, no Python runtime, no udev/init.
- No udev rule change: the system rule (`0660 system system`) exists; apps
  never get into the `system` group anyway, hence the root path.

## 6. Open (not measured)

- USB host API path without root: whether `claimInterface(force=true)` on Vial interface 1.1
  detaches the kernel driver and the keyboard keeps typing on boot interface 0.
- SELinux **enforcing** (a different LineageOS build): whether the UserService context
  may open `hidraw` and write `pinctrl`; here SELinux is permissive.
- Whether other kernel builds have `hidraw`/`vfat`/`usb_storage` all built in
  (here: yes; `CONFIG_HIDRAW=y` etc. read from `/proc/config.gz`).
- Whether `ueventd.rc` on other Android versions contains the same `hidraw` rule.
