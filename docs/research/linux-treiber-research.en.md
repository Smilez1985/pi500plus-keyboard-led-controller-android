# Linux driver/tool research — Pi 500+ keyboard (LED, keymap, firmware)

> Language: [Deutsch](linux-treiber-research.md) | English

Status: 20.12.2026. Android ↔ Linux comparison (what can be adopted, what has to be built ourselves): see `android-vs-linux.md`.
Sources cloned locally: `raspberrypi/rpi-keyboard-config`,
`raspberrypi/keyboard-firmware`, `wobbo/rpi500plus-led` (all GitHub, as of 20.12.2026).

> **Rules for this file**
> - This is research and inventory, not a contract. What applies is stated in
>   `../blaupause/design.md`.
> - Measured values carry number and origin; what was only read and not measured on the
>   device is listed as "source: code" and not as a measurement.
> - "Adopt" means: target picture for the Android app. What comes in V1 and what later
>   is in the roadmap.

---

## 1. Where the Linux tool comes from

| Part | Origin |
|---|---|
| Tool + library | `github.com/raspberrypi/rpi-keyboard-config` — officially from Raspberry Pi, **BSD-3-Clause**, author Mathew Blowers. Debian package `rpi-keyboard-config` (Raspberry Pi OS), `Depends: libhidapi-hidraw0`, Python ≥ 3.8 |
| Scope | `cli.py` 1207 lines, `keyboard.py` 1055, `keycodes.py` 702, `game.py` 351, `hid.py` 297, `switch_matrix.py` 131, `effects.py` 96, `random_leds.py` 69 |
| Transport layer | `hid.py`: thin `ctypes` wrapper around `libhidapi-hidraw.so.0` (hidapi over the Linux `hidraw`) |
| udev rules | `debian/99-rpi-keyboard.rules`: `hidraw*` with `idVendor=2e8a`, `idProduct=0010` (Pi 500) / `0011` (Pi 500+) → `MODE=0660, GROUP=plugdev, TAG+="uaccess"` |
| GUI (community) | `github.com/wobbo/rpi500plus-led` — GTK4/Adwaita (907 lines of Python), Debian package, **only calls the CLI `rpi-keyboard-config` via `subprocess`**. No protocol knowledge of its own |
| Firmware | `github.com/raspberrypi/keyboard-firmware` — RP2040 firmware as UF2 + `rpi-keyboard-fw-update`. Versions `< 1.20` from QMK, `≥ 1.20` from Vial-QMK (`raspberrypi/vial-qmk`). Versions in `keyboard/versions.txt`: 1.00 (1.1), 1.11, 1.20 |
| General Vial | Desktop app (Win/Linux/macOS), web `vial.rocks` (WebHID, desktop Chrome only) |

**No Android counterpart found.** WebHID is not available on Android Chrome.

Third-party confirmations: Core-Electronics guide ("How To Customise Your Pi 500+
RGB Keyboard"), `sensor-network.io` blog post, Adafruit blog (20.04.2026) about
`rpi500plus-led`.

## 2. How the tool talks to the keyboard

### 2.1 Device and interface (source: code, confirmed on the device)

- USB **VID `0x2e8a`**, **PID `0x0010`** (Pi 500) / **`0x0011`** (Pi 500+).
- The HID interface searched for has **Usage Page `0xFF60`**, **Usage `0x61`** and
  serial `vial:f64c2b3c` (QMK "Raw HID"). At FW 1.20 on our device: interface 1.1
  → `/dev/hidraw3`, report descriptor `06 60 ff 09 61 …` (32 bytes in/out, no report ID field).
- Model from the product string: `"Pi 500 Keyboard"` → PI500, `"Pi 500+ Keyboard"` →
  PI500PLUS; variant from `(ISO)` / `(ANSI)` / `(JIS)`.
- Opened via `hid_open_path`, then flush the buffer (read with a 500 ms timeout until empty).

### 2.2 Message format (source: code, confirmed on the device)

- **Request**: report ID `0x00` + command bytes, padded to **32 bytes** → 33 bytes
  via `hid_write`. On the Android `hidraw` the same applies: **33 bytes with `0x00` in front**
  (measured 20.12.2026: repeated 33-byte requests reply reliably; a
  32-byte write without ID remained unanswered in several attempts).
- **Reply**: 32 bytes; byte 0 = command, byte 1 = subcommand (where present).
  `_send_check_command` repeats up to 5× until `cmd`/`subcmd` of the reply match.
- Multi-byte values: `uint16` sometimes little/big — when in doubt look it up in the original (noted per command below).

### 2.3 Command table (source: `keyboard.py`)

**VIA (first byte = command)**

| Byte | Name | Payload / reply |
|---|---|---|
| `0x01` | GET_PROTOCOL_VERSION | reply: `>H` in `[1:3]` → 9 expected (min. 9) |
| `0x02` | GET_KEYBOARD_VALUE | sub: `0x01` uptime (`>I`), `0x02` layout options, `0x03` switch matrix state |
| `0x03` | SET_KEYBOARD_VALUE | — |
| `0x04` | DYNAMIC_KEYMAP_GET_KEYCODE | `>BBB` layer,row,col → reply `>BBBH` in `[1:6]` |
| `0x05` | DYNAMIC_KEYMAP_SET_KEYCODE | — |
| `0x06` | DYNAMIC_KEYMAP_RESET | keymap back to factory |
| `0x07` | LIGHTING_SET_VALUE | sub + data (see VialRGB) |
| `0x08` | LIGHTING_GET_VALUE | sub + data (see VialRGB) |

**Vial (`0xFE` + sub)**

| Sub | Name | Reply / payload |
|---|---|---|
| `0x00` | VIAL_GET_KEYBOARD_ID | `<IQB` from byte 0: protocol version (6), UID (8 bytes), VialRGB flag (bit 0) |
| `0x01` | VIAL_GET_SIZE | definition size |
| `0x02` | VIAL_GET_DEFINITION | keymap definition |
| `0x05` | VIAL_GET_UNLOCK_STATUS | `(unlocked, unlock_in_progress, keys)` |
| `0x06` | VIAL_UNLOCK_START | start unlock (safety prompt: hold keys) |
| `0x07` | VIAL_UNLOCK_POLL | progress |
| `0x08` | VIAL_LOCK | lock |

Vial security: some of the commands (e.g. switch matrix/key watch) are only allowed in
the unlocked state; otherwise the tool asks for an unlock. Important for the app:
unlock only when the user triggers it.

**VialRGB (read via `0x08` / write via `0x07`)**

| Sub | Name | Content |
|---|---|---|
| `0x40` | GET_INFO | `<HB` from `[2:5]`: protocol version (1), max. brightness (255) |
| `0x41` | GET_MODE / SET_MODE | effect mode, speed, colour |
| `0x42` | GET_SUPPORTED | 15 `uint16` effect IDs per query, list ends with `0xFFFF` |
| `0x42` | DIRECT_FASTSET | `<H start_idx><B count>` + `count × 3` bytes **HSV** → max. **9 LEDs** per packet |
| `0x43` | GET_NUMBER_LEDS | `<H` from `[2:4]` (on the device: 85) |
| `0x44` | GET_LED_INFO | argument: LED index (1 byte); reply `<BBBBB` from `[2:7]`: x (0–224), y (0–64), flags, row, col |

**Raspberry Pi own commands (`0xFC` + sub)**

| Sub | Name | Content |
|---|---|---|
| `0x01` | GET_VERSION | byte 2 = major, byte 3: high nibble = minor, low nibble = patch (on the device: `fc 01 01 20` → 1.20) |
| `0x02` | RESET_EEPROM | RPi EEPROM area back to factory (presets + direct LEDs) |
| `0x03` / `0x04` | GET/SET_CURRENT_MODE_INDEX | running preset index |
| `0x05` / `0x06` | GET/SET_MODE | preset content (flags, effect, speed, fixed hue, start animation, hue, sat) |
| `0x07` / `0x08` | GET/SET_HUE | global hue 0–255 |
| `0x09` / `0x0A` | GET/SET_BRIGHTNESS | global brightness 0–255 |
| `0x0B` / `0x0C` | GET_CURRENT / GET_SAVED_DIRECT_LEDS | read direct LED table |
| `0x0D` / `0x0E` | SAVE / LOAD_DIRECT_LEDS | save direct LEDs to flash / fetch them |

### 2.4 Effects (source: `effects.py`)

45 VialRGB effects, IDs from 0: OFF, Direct, Solid Color, Alphas Mods, Gradient Up Down,
Gradient Left Right, Breathing, Band Sat/Val, Band Pinwheel Sat/Val, Band Spiral Sat/Val,
Cycle All/Left Right/Up Down, Rainbow Moving Chevron, Cycle Out In/Out In Dual/Pinwheel/Spiral,
Dual Beacon, Rainbow Beacon, Rainbow Pinwheels, Raindrops, Jellybean Raindrops,
Hue Breathing/Pendulum/Wave, Typing Heatmap, Digital Rain, Solid Reactive (simple,
Wide, Multiwide, Cross, Multicross, Nexus, Multinexus), Splash, Multisplash,
Solid Splash, Solid Multisplash, Pixel Rain, Pixel Fractal. Plus `0xFFFF` = skip.

Presets: effect + speed + flags + fixed hue + start animation (`0x00` none, `0x01`
B_NO_FADE, `0x02` B_FADE_VAL, `0x03` W_NO_FADE, `0x04` W_FADE_SAT) + hue + sat.
With **Fn+F4** the keyboard itself cycles through the presets; Fn+F3/Fn+Shift+F3 and
Fn+F6/Fn+F5 change hue and brightness respectively (in the firmware).

### 2.5 What the CLI can do (source: `cli.py`)

- `info` (with `--ascii` layout picture), `get-version`, `list-effects`, `list-keycodes`
- `leds clear|set|get|save|load`, `led set`, `hue [0-255]`, `brightness [0-255]`,
  `effect`, `preset …`, `random-leds`, `game` (Flappy Bird on the key LEDs)
- `key get-all|get|set|watch` (dynamic keymap), `reset-keymap`, `reset-presets`
- `unlock` / `lock`

### 2.6 What the firmware update script does (source: `rpi-keyboard-fw-update`)

1. Read model/variant from device tree and USB (`rpi-boardrev-ext` bit 29 →
   Pi 500+; country code → layout; otherwise product string), version from `bcdDevice`.
2. Target from `versions.txt`; same version → abort ("already up to date").
3. `pinctrl set 121 op pn dl; set 118 op pn dh; set 121 dh; set 118 dl`
   (RUN=GPIO 121, BOOTSEL=GPIO 118; `pinctrl` knows the names `KEYB_RUN`/`KEYB_BOOTSEL`).
4. Wait for the udev drive of the RP2040 BOOTSEL (`2e8a:0003`, label `RPI-RP2`).
5. Mount vfat, copy UF2, `sync`, umount. Optionally `-w`: `flash_nuke.uf2`
   beforehand and wait for it to reappear.
6. No intermediate-step concept; settings (brightness/colour) live in a
   flash area outside the firmware and survive the update.

### 2.7 Runtime behaviour and permissions under Linux

- Needs write permission on `hidraw` → udev rule (0660, `plugdev`/`uaccess`) or `sudo`.
- All state changes (mode, direct LEDs, keymap) land in the keyboard's EEPROM/flash
  as far as explicitly saved (`save`, `set_preset`, `set_keycode`);
  direct colours without `save` apply until the next power-on ("temporary").

## 3. What was measured on our device (Android 17, Pi 500+)

- FW 1.11: **no** `0xFF60` interface (only 2 interfaces: boot keyboard, system/consumer)
  → `rpi-keyboard-config` aborts with "incompatible firmware".
- FW 1.20 (flashed via `pinctrl` + UF2, 20.12.2026): 3 interfaces, interface 1.1 =
  Raw HID (`0xFF60`/`0x61`) → **`hidraw3`**; permissions `system:system 0660` (root needed).
- Protocol read directly: VIA 9, RPi version 1.20, Vial 6 with VialRGB flag,
  VialRGB v1 / max. brightness 255, **85 LEDs**, hue 255, brightness 255.
- `/vendor/bin/pinctrl` exists on the Android and lists `KEYB_BOOTSEL/GPIO18` (118)
  and `KEYB_RUN/GPIO21` (121). Root via Shizuku (Magisk, context `u:r:magisk:s0`).
- `usb_storage`, `vfat` and `mount` are present → the Linux update path runs
  unchanged (most likely block device after BOOTSEL: new `/dev/block/sdX1`).
- No udev on Android → permissions are not set automatically; the app opens
  `hidraw` as root.

## 4. What we adopt (target picture: everything)

The app reproduces the Linux tool completely — protocol, functions and
firmware update. None of it is left out; the order is in the roadmap.

| Linux function | Android implementation | Status |
|---|---|---|
| Device discovery (`0xFF60`/`0x61`, VID/PID, product string → model/variant) | USB/`hidraw` detection via root; read the report descriptor and check for `0xFF60 0x61` | V1 |
| Message format 32 bytes + counter-check | identical, directly on `hidraw` (re-measured) | V1 |
| LED count/geometry (`0x43`, `0x44`) | identical | V1 |
| Hue/brightness (`0xFC 0x07–0x0A`) | identical | V1 |
| Direct-fastset (`0x07/0x42`, 9 LEDs/packet) | identical | V1 |
| Effects (45) + set mode (`0x08/0x41`) | identical, list from `effects.py` | V1 |
| Presets (read/write, index, start animation) | identical | later |
| Direct LEDs save/load/delete (EEPROM) | identical | later |
| Keymap read/write/reset (VIA/Vial) | identical, keycode table from `keycodes.py` | later |
| Switch matrix/key watch + unlock/lock (Vial security) | identical, unlock only on user action | later |
| Keymap ASCII art, games, random LEDs | gimmick, only when everything else is done | optional |
| Firmware update (GPIO 118/121 → BOOTSEL → vfat → UF2) | identical, plus manifest with sha256 and `requires` chain | V1 |
| GUI (GTK4) | own Android UI; the GUI's feature set is a subset of the CLI | V1 (LED) |

**What we do differently:**

- **No libhidapi** — Android has no `libhidapi-hidraw`; the app talks to `hidraw`
  directly (root). The protocol layer stays 1:1 the same.
- **Manifest with versions/checksums/intermediate steps** instead of "flash whatever is
  in `versions.txt`".
- **Shizuku/root** as the permission path, because Android has neither udev nor `plugdev`.
- **No Pi reboot** during the firmware update (only RP2040 reset of the keyboard).
