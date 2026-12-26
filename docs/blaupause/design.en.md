# Design — Pi 500+ Keyboard LED Controller for Android

> Language: [Deutsch](design.md) | English

> **Rules for this file**
> - This is the blueprint: **what** the app is, **how** it is built and **why** it is
>   built that way. What is stated here applies; what is not stated here is not decided.
> - Every decision carries its reason. A reason is either measured or
>   traceably named — the two are never confused.
> - Measured values are given with number and origin (device, command, date). What has
>   not been measured is called "open", never "works".
> - Undecided matters are listed at the end under **Open** — not hidden in the prose.
> - When a decision changes, it is replaced here. The history of it is in the
>   changelog; announced things that are not yet released, in the roadmap.

---

## 1. Purpose

An Android app for the **Raspberry Pi 500+** (LineageOS/Android on Pi 5) that controls
the RGB lighting of the built-in keyboard, allows custom colour patterns and updates
the keyboard firmware.

The app is the Android counterpart to `raspberrypi/rpi-keyboard-config` (CLI/Python)
and the GUI `wobbo/rpi500plus-led` (GTK4) under Raspberry Pi OS — but with its own
interface built for touch.

**Principle:** It is a **control program**, not a driver. The kernel already provides
`usbhid`/`hidraw`; the app talks to the keyboard through them from userspace. The
protocol is fully documented in
`../research/linux-treiber-research.md`; the Android ↔ Linux comparison
(what can be taken over directly, what is built ourselves) in
`../research/android-vs-linux.md`.

## 2. Scaffolding

### 2.1 Device and prerequisites (measured, 20.12.2026)

| Item | Value |
|---|---|
| Host | Raspberry Pi 500 Rev 1.0, LineageOS with Android 17, kernel 6.18 (aarch64) |
| Keyboard | USB `2e8a:0011` "Pi 500+ Keyboard (ISO)", RP2040 |
| Firmware path | `bcdDevice` = `0111` (1.11) before the update, `0120` (1.20) afterwards |
| Vial interface | USB interface 1.1, Usage Page `0xFF60`, Usage `0x61` → `hidraw3` (after FW 1.20); 32-byte reports without report ID |
| LEDs | 85 in total, HSV (h, s, v) each 0–255; coordinates x 0–224, y 0–64 |
| Permissions | `/dev/hidraw3` is `system:system 0660`; `/dev/gpiochip*` root-only |
| Root | Magisk installed, Shizuku service runs as `root` (`u:r:magisk:s0`), SELinux permissive |

Before FW 1.20 the keyboard has **no** `0xFF60` interface (only boot keyboard and
system/consumer) — any LED control presupposes the firmware update.

### 2.2 Technology decided

- **Language/build**: Java, Gradle, like `ci-runner` (Android plugin 8.7.3, compileSdk 35,
  minSdk 24). Built via GitHub Actions (JDK 21, Gradle 8.9), as in the neighbouring repo.
  **Layout:** The Android project lives under `android/` (`settings.gradle.kts`,
  `build.gradle.kts`, `gradle.properties`, `app/`); the repo root carries only README,
  LICENSE, `docs/` and `.github/`.
- **UI stack**: AndroidX + **Material 3** (Material Components for Android), layouts
  in XML, one `MainActivity` with fragments/pages. **No Compose** — XML + Material 3
  is enough, keeps the build small and is proven on this device.
- **Own drawing surface**: `KeyboardView` (a custom `View` with `Canvas`) draws the
  keyboard from the real LED geometry (`0x08/0x44`). That way positions, gaps and
  omitted keys (e.g. space bar, arrows) always match the hardware.
- **Permissions**: The app requests **Shizuku** permission (`Shizuku.requestPermission`)
  and runs root commands via `Shizuku.newProcess` (the service runs as root).
  If Shizuku is unavailable, the direct `su` path (Magisk) is the fallback. The
  permission state (Shizuku running yes/no, granted yes/no, root yes/no) is visible
  and honest on the start screen.
- **No USB host API in V1**: The root path via `hidraw` corresponds exactly to the
  Linux tool (1:1 the same 32-byte reports). USB host API without root is possible
  later (roadmap), but not a prerequisite.
- **Persistent HID channel, not one process per report**: A direct-fastset frame is
  85 LEDs in batches of 9 = 10 HID packets. One `Shizuku.newProcess("sh -c …")` per
  packet would be far too sluggish (sliders/lighting changes would visibly lag behind).
  Measured on the device (20.12.2026): a fork/exec of `/system/bin/sh` alone costs
  ~8 ms (20 spawns = 159 ms, without Shizuku binder and without HID work), a
  report round trip on an open FD costs **2.1 ms on average** (min 1.2, max
  4.9; 20 measurements via `0xFC/0x01`). With a spawn per packet, 10 packets would be
  > 100 ms, with an open FD ~21 ms per frame. Therefore a **long-lived
  root helper** (Shizuku `UserService` or a persistent root process, started by
  `ShizukuShell`) keeps the `hidraw` file descriptor open once; the app
  sends 32-byte reports over a local channel (LocalSocket/stdio, length prefix)
  there and back. Goal: one frame (10 packets) in well under one frame time,
  no spawns in the drawing path.
- **`hidrawN` is searched at runtime, never hard-wired**: A firmware update changes
  the interface order (1.11: `hidraw2`+`hidraw3`; after 1.20: `hidraw2`+`hidraw3` newly
  assigned as Raw HID + `hidraw4`), and another HID device appearing/disappearing
  during a reset can shift minor numbers. Measured: a pure keyboard reset via GPIO 121
  left the numbers unchanged (`hidraw3` stayed Raw HID, 20.12.2026). The detection
  nevertheless searches every `/sys/class/hidraw/hidraw*/device/report_descriptor`
  on every connect for VID `2e8a`, PID `0011` and Usage Page `0xFF60`/`0x61`
  (plus the product string for model/layout) and opens the device found.
- **Language (i18n)**: The app is **multilingual, at least English and German**.
  The default (`res/values/strings.xml`) is English, German is in
  `res/values-de/strings.xml`; the app follows the system language. No strings hard-coded
  in the code — error messages, diagnostics and stored names of default patterns
  come from resources as well. Date/numbers via Android formatters.
- **Package/structure** (package `org.pi500kbd.app`):
  - `MainActivity` — navigation: **Light**, **Patterns**, **Firmware**, **Info**
  - `ShizukuShell` — permission + command execution
  - `Keyboard` — protocol layer (VIA/Vial/VialRGB/RPi) on `hidraw`
  - `KeyboardView` — keyboard drawing surface (preview, tapping, multi-selection)
  - `Pattern` / `PatternStore` — colour patterns (85 HSV values), app-local as JSON
  - `FirmwareManifest` / `FirmwarePlan` / `FirmwareUpdater` — version, plan, flash

### 2.3 Signing and release

- **Own release keystore, no Play account, no paid certificate.** Every APK
  is signed with a self-generated developer certificate (PKCS12, RSA 2048,
  10,000 days, alias `pi500key`), with **V2 + V3 signature scheme** (0.1.1 additionally V1).
  That way
  it can be installed on Android/LineageOS normally by tapping (`pm install` without
  root hacks) and remains the same app across updates. `minSdk = 24` is required by the
  Shizuku library (`dev.rikka.shizuku:api:13.1.5`, manifest merge finding
  20.12.2026: "minSdkVersion 23 cannot be smaller than 24"). From Android 7 (API 24)
  on, the system checks V2/V3; the V1 signature is not needed there — and AGP 8.x omits
  it at `minSdk ≥ 24` (Google issue 134858541; measured: V1 = false,
  V2/V3 = true). The 0.1.1 APK was built with `minSdk 23` and carried V1+V2+V3; from
  0.1.2 on V2/V3 is active.
- **Why the same signature matters:** Shizuku remembers a granted permission per
  package and signature; Android keeps the app data (among others the stored patterns
  in the `PatternStore`) only with the same signature. Therefore the key is
  generated exactly once and never changed.
- **Where the key lives:** outside the repo (storage folder `keystore/` in shared
  storage, `0600`), **never in git**. In the GitHub repo there are only the
  secrets: `SIGNING_KEYSTORE_BASE64`, `SIGNING_KEY_ALIAS`, `SIGNING_STORE_PASSWORD`,
  `SIGNING_KEY_PASSWORD`. The workflow decodes `keystore.p12` before the build and
  deletes it afterwards (`if: always()`); `keystore.p12`/`*.jks` are in `.gitignore`.
- **Local CI before every push (smilez rule, 13.12.2026):** Before commit+push,
  `sh ci/lokal.sh` runs; only on green is it pushed. It checks everything measurable
  locally:
  XML well-formed, i18n parity EN↔DE, launcher icons (every density, adaptive XML,
  background `#0D0E12`), no keystore in the repo, version set, **repo hygiene
  (`check-secrets.sh --history`, always before every push)**, Gradle configuration
  (`--offline :app:tasks` — catches script errors in `build.gradle.kts` before the push).
  It does not build an APK (aapt2 is x86_64, sandbox aarch64); GitHub Actions builds
  afterwards. No commit while a CI run is in progress.
- **The build happens on GitHub Actions** (ubuntu x86_64, JDK 21, Gradle 8.9): the
  Android build tools (`aapt2`) exist only for x86_64 — measured in the aarch64 sandbox
  (20.12.2026): `aapt2` does not start there (ELF interpreter x86_64).
  The workflow builds `assembleDebug` and `assembleRelease` and uploads both APKs as
  an artifact.
- The same mechanism can later be adopted for `ci-runner` (only its own
  secrets there).


- **Latency measured (2.5, 20.12.2026):** 100 direct-fastset packets (`0x07/0x42`, 9 LEDs)
  over the open `hidraw` FD: **2.54 ms on average per packet**, max 10.1 ms; one frame
  (85 LEDs = 10 packets) **25.4 ms** → requirement "under 5 ms per packet" met.

## 3. Interface — clear, intuitive, beautiful

**No CLI look.** No text output, no command names in the interface. Large
tiles, clear buttons, preview instead of description. Dark Material 3 theme with
accent colour from the current lighting state; the light variant follows the system.

### 3.1 Navigation (four destinations)

| Destination | What it shows | What you do there |
|---|---|---|
| **Light** | Keyboard preview (left); on the right the colour palette (12 squares), paint palette (hue bar + saturation/brightness field), mix field, "Apply / Undo / Cancel", preset buttons (save/load/export/import); global button "Light off/on" | Tap keys, pick a colour (immediate preview on the keyboard), apply/save, manage presets, light on/off |
| **Patterns** | (planned, stage 7) Gallery: firmware effects + own patterns as tiles with preview; today a placeholder — own presets live on the Light page | Tap a pattern = apply |
| **Firmware** | Card: model, layout, installed version, latest version, state | Menu item **"Check for firmware update"**, button **"Update"** |
| **Info** | Permission state (Shizuku/root), keyboard ID, protocol version, licence | Request permission again, copy diagnostics |

**Menu item "Check for firmware update"** is additionally in the app's overflow menu (⋮) —
callable at any time from any screen, changes nothing, only shows the result
("Up to date: 1.20 = latest" / "Update available: 1.20" / "No connection").

### 3.2 Keyboard preview (the "picture")

- `KeyboardView` draws each LED as a key surface in the colour from the current
  state (HSV → RGB). Key labels DE (QWERTZ) / EN (QWERTY) from the VIA keymap
  (`0x04`), language = system language, text colour according to the brightness of the key background
  (see 3.4).
- **No third-party images needed**: The geometry comes from the keyboard itself
  (`0x08/0x44` supplies x, y, flags, row/column per LED) — that makes the preview
  exact and free of licence questions. Preview tiles of the effects are painted inside
  the app (a static still of the animation, derived from the colour recipes).
- Optionally later: own launcher icon and screenshots from the app itself.

### 3.3 Light page — operation (as of 0.6.0)

- **Brightness and global hue**: two sliders at the top right — brightness (`0xFC/0x09`
  read, `0xFC/0x0A` write) and "Hue global" (`0xFC/0x07`/`0xFC/0x08`), where the
  hue affects firmware effects with the default colour. Both are read when opening
  (measured: brightness 255→114, hue 41).
- **Selection buttons**: "All" (85 LEDs) and "None" below the preview.
- **State when opening**: the direct LED colours are read from the keyboard
  (`0xFC/0x0B`, 9 LEDs per packet) and displayed as HSV: v=0 black/off, s=0 white
  (light only). The global on/off state comes from the current preset effect
  (`0xFC/0x03` + `0xFC/0x05`: 0 = OFF → the button shows "Light on" and the preview is dimmed).
- **Selection**: Tapping a key toggles it in the selection (white frame);
  the subtitle shows "Selected: N". The "All/None" buttons are still open (6.2b).
- **Pick a colour**: palette (12 squares, 52 dp, tightly packed) or paint palette (hue bar
  `HueBarView` + saturation/brightness field `ColorPickerView`, as in a paint program).
  Every change colours the selected keys immediately in the preview **and** on the
  real keyboard: direct mode (preset 7, effect DIRECT, `0xFC/0x06` + `0xFC/0x04`
  save=0) and direct-fastset (`0x07/0x42`, 9 LEDs per packet); while dragging throttled to
  150 ms, final on release. If no key is selected, nothing happens.
- **Apply**: saves the direct LEDs (`0xFC/0x0D`) and then the preset index 7
  (`0xFC/0x04`, save=1) in the keyboard's EEPROM — the order is mandatory, because
  `setCurrentPresetIndex(7, save=1)` reloads the stored LEDs into the buffer
  (measured 20.12.2026). Afterwards the selection is cleared (next colour = new keys).
- **Undo**: restores the state before the last colour change (preview
  + keyboard). **Cancel**: loads the stored direct LEDs (`0xFC/0x0E`) and the
  stored preset index and clears the selection.
- **Light on/off**: toggles preset 7 between effect OFF (0) and DIRECT (1); the
  direct LED buffer is left untouched. No separate preset needed.
- **Own presets**: `PatternStore` creates one JSON file per preset in
  `files/presets/<name>.json` (`{"format":"pi500kbd-preset","version":1,"name":…,
  "hsv":[255 values]}`). "Save as preset", "Load preset" (takes over into preview
  and keyboard), "Export" (Android file picker, file `<name>.json`) and
  "Import" (read file, store it, load it).
- **Gallery (stage 7, built)**: the Patterns tab shows the 5 built-in colour patterns
  (`PatternLibrary`: rainbow, warm gradient, wave, zones, checkerboard) as tiles with
  a drawn preview (`EffectThumb.makePattern`) — tapping name/picture picks the pattern
  as the colour for an effect; the **"Duplicate"** button hands the colours to the
  light editor (`LightFragment.openPatternInEditor`, tab switch via
  `MainActivity.switchTab`) where they can be edited. Below: the 44 firmware effects
  as tiles with preview pictures (7.1).
- **Local Java check (8.9)**: `ci/javac_pruefen.py` compiles all main sources with
  `javac` against `android.jar`, the Gradle caches (AAR `classes.jar`) and generated
  `R` stubs (app resources + Material `R.txt`); if the Shizuku API is not cached it is
  fetched once into `~/.cache/javac-pruef/`. Runs in `ci/lokal.sh` before the Gradle
  configuration check.

### 3.3a Firmware effects, keyboard shortcuts, press colours (as of 0.14.0: all built)

- **Firmware effects**: preset 7 gets an effect ID from the
  VialRGB list via `0xFC/0x06` (0 = OFF, 1 = Direct, 2 = Solid, 4/5 = Gradient Up/Down resp.
  Left/Right, … 45 effects), plus speed; `fixed_hue = 0` uses the global hue/sat.
  Afterwards `0xFC/0x04 [7, 0]`. Back to the per-key colours: `setDirectMode(false)`.
- **Keyboard shortcut light on/off**: The app reads the key presses itself via
  `/dev/input/event*` (root, **without `EVIOCGRAB`** — the keyboard keeps typing normally;
  **one** reader `InputHub` shared by the service runtime and the shortcut dialog, event
  nodes found by device name, dedupe only for identical code+direction, 1.5 s watchdog
  for lost key-ups — 0.32.3)
  and toggles on the detected combination (default Ctrl+Alt+F6, changeable in the UI)
  the same way as the on/off button. So that it also works in the background:
  foreground service + `BOOT_COMPLETED`. No firmware change, no keymap change.
- **Press colours (switch colour on press, built in 0.14.0)**: per LED a base colour +
  optional press colour (`press_colors` in the prefs, `PressColours`; button "Press colour"
  on the light page sets it for the selection, long press clears; `sendSingleLed` sends
  1 LED per `0x07/0x42`; keys with a press colour show their caption **bold, underlined
  in the press colour**).
  The listener supplies down/up; on down a direct-fastset only for that LED
  goes to the press colour, on up back to the base colour. The base colour comes from the
  current state/pattern; the press colour is set per selected key.
  So it stays with per-key colours (direct mode); firmware effects are the
  alternative without a software loop.
  **Fix 0.32.13**: a press colour only applies while the keyboard shows the DIRECT
  effect (`Keyboard.isDirectEffect()`); before, it called `ensureDirect()` on every key
  press and so ended a running firmware effect (keyboard fell back to the preset
  colours). Effects (Alphas Mods, Gradient Up Down, Solid Reactive …) "went out" on the
  first key press because of this.
- **Built in 0.7.0:** input listener on `/dev/input/event5` and `event8` (both
  keyboard devices; `event5` supplies the keys, without `EVIOCGRAB`, deduplicated);
  pattern tab with effect list, preview/keep/reset and colour selection
  default/own hue; `EffectPreview` (approximated animation from the geometry in
  the colour that the effect uses); shortcut Ctrl+Alt+F6 (default) including recording dialog.
  Checked on the device: effect preview + reset, shortcut triggered (toast
  "Lighting is off"), eyedropper ("Colour picked"), colour history entry.
- **Open:** latency key press → LED (goal < 30 ms); shortcut in the background
  (service + `BOOT_COMPLETED`) – today only while the app is in the foreground;
  latency key→LED (10.4), background/snapshot (10.5/10.6), firmware wish (10.7).

### 3.3b Effect via own preset (software animation, 0.9.0)

- **Why software**: QMK effects (e.g. `SOLID_SPLASH`, `PIXEL_RAIN`) do not read
  per-key colours, they compute from `rgb_matrix_config.hsv` (source in
  `vial-qmk/quantum/rgb_matrix/animations/*`). A preset can therefore only be coloured
  by the app computing the animation itself and sending direct frames.
- **`SoftwareEffect.Engine`** (0.10.0): QMK reproduction of all 45 effects from the
  sources in `vial-qmk/quantum/rgb_matrix/animations/*.h` (recon:
  `docs/research/qmk-effects-recon.md`). Stateful effects (Pixel Rain,
  Fractal, Raindrops, Jellybean, Digital Rain, Typing Heatmap) keep their buffer;
  key-reactive ones (Solid Reactive\*, Splash\*) use real key presses
  (`InputListener` → VIA code → LED). Speed 128 (QMK default) for keyboard **and**
  preview, direct mode once, then one frame per send (next tick 20 ms after
  sending) — preview and keyboard show the same frame.
- **Keep** stores only the pair (effect, preset) in `pi500prefs`
  (`mix_effect`, `mix_preset`) — the firmware cannot hold a software animation;
  **Reset** stops it and restores the previous buffer.
- Checked on the device: preset "Bunt" + Gradient Left Right → preview and direct buffer
  move (chunk 0: 00 0d 1a 28 35 …), reset → buffer back to preset colours
  (00 ff ff …), keep → prefs `mix_effect=5, mix_preset=Bunt`.
- **Fixes 0.32.13** (checked against `vial-qmk`, `SoftwareEffectTest`):
  ALPHAS_MODS shifts the modifier hue by `speed` (not +255 ≈ unchanged); GRADIENT_UP_DOWN
  uses `scale * (y >> 4)` (QMK), not `(scale * y) >> 5`; the DIGITAL_RAIN tick follows the
  tempo (`digitalRainTickMs`: 16 ms at 128, 8 ms at 255, min 4 ms — QMK itself ignores
  `speed` for this effect, so the firmware stays as it is); the software preview reads
  the saved state (preset 7/index) in the same thread that switches to DIRECT (a race
  broke reset before), and "Reset" restarts a previously kept software mix.

### 3.4 App icon and logo

- **Icon (launcher):** an **own, brand-free motif** — a stylised,
  glowing RGB keycap above a white glowing keyboard with
  RGB spill light on a dark background. **No Raspberry Pi logo, no ®** — so that for
  F-Droid / IzzyOnDroid and a later inclusion in KonstaKANG no trademark problem
  arises. Generated from an own SVG (`tools/logo/`): `make_logo.py` →
  `logo.svg`/`logo-1024.png`, `make_icons.py` → legacy mipmaps (mdpi–xxxhdpi) and
  adaptive foreground image (`drawable-nodpi/ic_launcher_foreground.png`).
- **Adaptive icon safe zone:** canvas 108 dp (432 px), motif scaled 33 % smaller than
  the full version and centred so that the fixed motif bounding box
  lies completely within the **66-dp safe circle** (radius 132 px) (measured: largest
  corner radius 130.1 px) — round/squircle masks do not cut off any key corners.
- **Background** is an own adaptive icon layer (`@color/ic_launcher_background`
  = `#0D0E12`, `mipmap-anydpi-v26/ic_launcher*.xml`), so that when masking no black fringe
  shines through anywhere.
- **Key shapes and labelling (20.12.2026, after acceptance):** position data come
  from the LED geometry (`xc = (x+7.5)/15 u`, row = `row`), the widths from the
  physical Pi 500+ ISO layout: space bar 6.25 u, Backspace 2 u, Tab 1.5 u,
  Caps Lock 1.75 u, left/right Shift 1.25/1.75 u, Ctrl/GUI/Alt left 1.25 u,
  ISO Enter as **one continuous rounded L shape** (radius 0.18 u, cut-out from
  the real neighbour geometry + `gap`). Uniform gap 0.14 u horizontally and
  vertically. Labelling DE (QWERTZ) / EN (QWERTY) from the VIA keymap (`0x04`),
  chosen via the system language, text colour according to the brightness of the key background.
- **In the app** the logo is shown on the Info page (`drawable-nodpi/logo.png`).

### 3.5 Why like this

- **Tapping instead of forms**: The user sees the keyboard in front of them; they tap
  the key they mean. That is faster than matrix rows from the CLI.
- **The preview is the truth**: The preview uses the same HSV values that go to the
  keyboard — no colour offset between picture and hardware.
- **One screen per intention**: Light = "how bright/which colour", Patterns = "which
  pattern", Firmware = "update". No menu tree, no settings you have to search for.

### 3.6 State 0.31.0 and requirements of 22.12. (valid; replaces sections 3.3/3.3a where they differ)

**Built in 0.14–0.31** (earlier sections 3.3/3.3a/3.3b stay as history):
press colours (a second colour per LED while held, ≥ 250 ms minimum display, label in the
preview bold/underlined in the press colour), firmware update in the Firmware tab
(manifest 1.20/1.11/1.10 with sha256 + `requires` planner, download via app → own DNS →
root curl helper → verification, flash through `pinctrl`/BOOTSEL, `Re-flash`, dropdown
with "recommended"/"factory" = first detected firmware), light on/off, undo/cancel,
shortcut Ctrl+Alt+F6 (changeable), background service (`LightingService`, foreground +
`BOOT_COMPLETED`, software mix), effect gallery with drawn preview pictures (44 tiles),
language choice in the overflow menu (`AppLanguage`, system language by default), key
labels from the device's `KeyCharacterMap`, built-in preset `assets/presets/Colors.json` (85 colours + 72 press colours, 0.32.8 — replaces "Bunt")
(85 colours + 61 press colours), protection of built-in presets, own presets and
**press colours in the preset JSON** (`"press"`), preset choice as a **dropdown above
the keyboard** ("Preset:"), "Load preset" button removed, unique names (`Bunt(1)`,
`Bunt(2)` …).

**Requirements 22.12. — state 0.32.0 (roadmap 7b and 8):**
- **Loading a preset loads only what is in it** (7b.1, built): `PressColours.replaceAll`
  always gets the preset's values (empty = press colours gone), import included.
- **Empty preset "blank"** (7b.2, built): last entry in the preset dropdown; loading it
  switches every LED off and clears the press colours (`preset_blank_loaded`).
- **Transition on preset switch** (7b.3, built): `LightFragment.animatePresetChange` —
  260 ms of "blank" (black) wiping diagonally from the top over the old picture, then
  380 ms of the preset materialising (keys "pop" with smoothstep brightness from top to
  bottom); only the app preview animates (33 ms steps), the keyboard gets the end state
  at the end (`sendPreview`). Loading "blank" only wipes.
- **Speed slider** (8.5, built): SeekBar 0–255 in the Patterns tab, value in
  `EffectTempo` (`pi500prefs`/`effect_speed`), used for the firmware preset
  (`0xFC/0x06` speed byte), `SoftwareEffect.Engine(leds, base, speed)` and the service mix.
- **Hint sentence** under the colour choice in the Patterns tab (8.6, built),
  **bottom nav labeled** (8.7, built), local `javac` check (8.9, built).
- **Patterns tab with two sub-tabs** (0.32.1): `TabLayout` "Colour patterns" (tiles of
  the 5 patterns, tap = colour, "Duplicate" = editor) and "Effects" (44 effect tiles +
  short button "No effect — only the colours"); preview, keep/reset, colour choice,
  hint and tempo slider stay above for both.
- **Open: non-root USB host** (8.8) before v1.0.

### 3.7 Freeform window layout (8.1b, 26.12.)

- **Finding (measured 26.12.2026, `docs/research/fenster-layout-recon.en.md`):** the
  two-column Light layout needs ≈ width ≥ 760 dp and height ≥ 960 dp; below that controls
  are missing (Kürzel/Pipette behind the bottom nav, "Neu laden" wraps, cut off on the
  left). The window manager allows down to 220 dp — far too small.
- **Two layouts via resource qualifiers:** default `layout/fragment_light.xml` =
  **single column** (narrow): keyboard preview → `light_caption` ("Tasten antippen, dann
  Farbe wählen") → colour palette (6×2) — all visible without scrolling; below that,
  scrollable: recently mixed, mix own colour (hue bar + SV field), **then brightness and
  global hue** (smilez 26.12.: sliders below colour mixing), buttons, preset row, quick
  guide. `layout-w760dp-h960dp/fragment_light.xml` = the previous two-column layout.
  The switch is a configuration change (Activity rebuilt; tab survives via
  `onSaveInstanceState`, colours come from `readDirectLeds`).
- **Width scaling (hybrid of scaling and scrolling):** in the single-column variant the
  content sits in `ScaledFrame` (custom ViewGroup, design width 480 dp):
  `s = min(1, window width / 480 dp)` down to **0.875**; below that, no further shrinking.
  The `KeyboardView` is height-variable in the single-column variant (aspect 16.4:6.4 =
  width/2.5625) so preview + palette fit "above the fold". Vertical scrolling in a
  `ScrollView` with an always-visible bar.
- **Minimum window:** `<layout android:minWidth="420dp" android:minHeight="520dp"/>`
  under `<activity>` — 420 dp = 480 × 0.875, where the smallest target (a key, 27.8 px at
  1.0) still holds 24 px (WCAG 2.2 SC 2.5.8, mouse target). **Measured 26.12.2026:**
  `am task resize` does not enforce the manifest minimum (300×400 accepted; the app
  scales down to 0.875 and keeps scrolling); whether interactive dragging respects it is
  open and checked by hand.

## 4. Firmware update

### 4.1 When

Only when necessary: current version (from `bcdDevice`, after an update additionally `0xFC/0x01`)
≠ target version. "Check" is callable at any time via the own menu item and changes
nothing. No automatic flashing in the background; the user starts the update.

### 4.2 Source and target

- Source of the firmware: `raspberrypi/keyboard-firmware` (the only official source;
  there are **no** GitHub releases/tags there, as of 20.12.2026: `versions.txt` = 1.20,
  last commit 2025-09-24).
- The app keeps a **manifest** (`firmware/manifest.json` in the repo, bundled in the APK as
  an asset): per release the version, files (model/layout → URL, size, sha256) and an
  optional `requires` list. The app loads the manifest from the app repo's `main`; without
  network the bundled version applies.
- The layout is read from the product string (`(ISO)`, `(ANSI)`, `(JIS)`), the model
  from the USB PID (`0011` = 500+, `0010` = 500).

### 4.3 Intermediate steps

A release can carry `requires: [x.y]`: "this release may only be installed
once at least x.y was installed". The planner proceeds recursively:

```
plan(ziel):
  schritte = []
  für r in ziel.requires (aufsteigend):
    wenn aktuell < r: schritte += plan(r)
  schritte += ziel
```

Thus 1.19 → 1.26 with `1.26.requires = [1.21]` automatically becomes
`[1.21, 1.26]`. As of 20.12.2026 the chain is empty: **1.11 → 1.20 is one
step** (that is how `rpi-keyboard-fw-update` does it too; history: 1.1 → 1.11 → 1.20).

### 4.4 Procedure per step (verified on Android, 20.12.2026)

0. **Obtain UF2**: If the target release is present as an asset in the APK (bundled, e.g. 1.20),
   that file is used; if the update found belongs to a newer release or
   the asset is missing, the UF2 is **downloaded** from the manifest URL (HTTPS, cached in
   the app files, progress visible) and checked against the **size and
   sha256 from the manifest**. If either does not match: abort, nothing flashed,
   no "success". An update that is found is therefore always also downloadable
   and installable — without network via the bundled asset, with network also newer ones.
1. Check the UF2: structure (UF2 magic, family `0xe48bff56`, complete block sequence) and
   sha256 against the manifest.
2. `pinctrl set 121 op pn dl; set 118 op pn dh; set 121 dh; set 118 dl`
   (`KEYB_RUN` = GPIO 121, `KEYB_BOOTSEL` = GPIO 118; `/vendor/bin/pinctrl` exists
   on the Android and knows the names).
3. Wait for USB `2e8a:0003` (RP2040 BOOTSEL), then for a **new** `/sys/block/sd*`.
4. `mount -t vfat` the partition to `/data/local/tmp/rpi-rp2`, copy the UF2 as `FW.UF2`,
   `sync`, `umount`.
5. Wait for `2e8a:0011` with `bcdDevice` = target version. Otherwise one keyboard reset
   (`pinctrl set 121 op pn dl; … dh`). Only then does the step count as success.
6. Repeat until all steps are done; then check the interfaces (`0xFF60` must be there)
   and read back the firmware version via `0xFC/0x01`.

### 4.5 Safety

- **No reboot of the Pi.** The update only resets the keyboard's RP2040; the host,
  Android and running processes remain untouched. A CI run in `ci-runner` is not
  disturbed.
- Rollback file (1.11) is in the tools' storage folder; restoration is the same path
  with the old UF2. The RP2040 ROM bootloader is always reachable.
- If a step fails, the app stops at the diagnostics and does not claim
  success: state = previous/new version, what was measured, what was not.

## 5. LED control (protocol)

Transport: `hidraw` of the `0xFF60` interface; report 32 bytes, optionally with `0x00` in front.
The reply is checked against the command bytes (like `_send_check_command`).

| Area | Commands |
|---|---|
| VIA | `0x01` protocol version (9), `0x04/0x05/0x06` dynamic keymap |
| Vial | `0xFE 0x00` info (protocol 6, UID, VialRGB flag), unlock/lock |
| VialRGB | `0x08 0x40` info, `0x08 0x43` LED count (85), `0x08 0x44` LED info (x, y, flags, row, col), `0x08 0x41` mode, `0x07 0x42` direct-fastset |
| RPi | `0xFC 0x01` version, `0x03–0x0A` preset/hue/brightness, `0x0B–0x0E` direct LEDs read/save/load |

- Direct-fastset: `<H start_idx><B count>` + `count × 3` bytes HSV, max. **9 LEDs**
  per packet (payload ≤ 29 bytes).
- LEDs: 85, geometry via `0x44` (x 0–224, y 0–64); effects: 45 (firmware effects
  or own software animations).
- Colours are HSV (0–255), not RGB.
- **App state**: an own lighting model (brightness, colour, effect, pattern) stored
  locally; at start it is written to the keyboard as far as the protocol
  allows (keyboard EEPROM/flash for presets and direct LEDs).

- **Robust reply reading (measured 20.12.2026):** The `hidraw` exchange in the
  UserService opens non-blocking, **discards stale reports before every command**
  (queue desync otherwise made replies lag one behind; `0xFC/0x06`
  got no matching reply, white/saving failed) and waits up to 400 ms
  in 5 ms steps for the reply. 33-byte report with `0x00` in front, reply 32 bytes,
  `cmd`/`sub` comparison as in the Linux tool.

## 6. Open

- Whether the keymap functions (VIA/Vial) come into the app — V1: only LEDs.
- Whether "save to keyboard" also makes sense for own patterns (EEPROM space, how
  many patterns fit) — has to be measured.
- Manifest maintenance for new upstream versions (generated automatically or by hand).
- USB host API path without root (claiming own interface 1.1; whether `usbhid` detach
  works cleanly on this kernel has not been measured).
- Behaviour when several keyboards/500+ are attached to the same host.
- Whether the status receiver (10.8) should get its own permission instead of being
  open to every app on the device (then the caller has to be granted it).


## 7. Privacy

- **No keyboard logging.** `/dev/input/event*` is read in memory only, for the
  configurable shortcut (light on/off) and the per-key press colours; a press is mapped
  to its LED and discarded immediately — no text, no history, no files, no network. The
  input test on the Info page shows keys on screen for 8 s only (no log, no file).
- **Log code removed (8.10, 0.32.5)**: `DevLog`, its input-path callers and all
  `Log.*` calls are deleted from `app/src/main` — the app writes no system log any
  more, not even in debug builds; no key logging, no log strings.


## 8. Non-root USB host (8.8, 0.32.6)

- **Path**: `UsbHid` finds the keyboard via `UsbManager` (vendor 2e8a, product 0011/0010),
  chooses the **Vial interface** (exactly one 32-byte interrupt IN and one 32-byte
  interrupt OUT → interface 1) and claims only that one (`claimInterface(vial, true)`);
  commands go as 32-byte report over the OUT endpoint, replies over IN (`bulkTransfer`,
  400 ms deadline, drain at most four packets with a short timeout).
- **Permission**: `MainActivity` asks at start via `UsbManager.requestPermission`
  (PendingIntent to `org.pi500kbd.USB_PERMISSION`, non-exported receiver) and then opens
  interface + `Keyboard.detect()`; Info tab has the button "Allow USB access".
- **Maintaining the `Colors` preset**: the built-in `assets/presets/Colors.json` is
  updated from the work device (`/data/data/org.pi500kbd.app/files/presets/Colors.json`)
  before every build — otherwise colour tweaks are lost. For end users the built-in
  preset is read-only (`PatternStore.isBuiltin`); own changes land as "Colors(1)" etc.
- **Switch**: `Keyboard` tries USB first (`UsbHid.open()`), otherwise root hidraw via
  Shizuku; `canControl()` = USB permission or Shizuku permission.
- **Measured 22.12.2026**: after the claim `usbhid` stays bound to `3-2:1.0` (boot
  keyboard) and `3-2:1.2` (system/consumer); `hidraw2`/`hidraw5` and `event5`–`event8`
  remain, only the Vial `hidraw` (interface 1) disappears while the app accesses it.
  VIA/Vial over USB answers (VIA 9 · Vial 6 · VialRGB 1 · 85 LEDs); colour write test OK.
  After the app ends the kernel does not rebind `usbhid` to interface 1 by itself
  (`echo -n "3-2:1.1" > /sys/bus/usb/drivers/usbhid/bind` as root, or replug).

## 9. Status row on F1–F12 via broadcast (10.8, 0.32.11)

- **Path**: a broadcast, not an AppFunction — Android 16 AppFunctions require SDK 36
  and `androidx.appfunctions`; `compileSdk` is 35. `StatusReceiver` is declared in the
  manifest for two actions: `org.pi500kbd.action.STATUS_SET` (extras `color` and/or
  `colors`) and `org.pi500kbd.action.STATUS_CLEAR`. Because Android 8+ no longer delivers
  implicit broadcasts to manifest receivers (measured 23.12.2026: `am broadcast -a …`
  without `-n` arrived with `result=0` and no data, explicit `-n org.pi500kbd.app/.StatusReceiver`
  with `data="gesetzt"`), `LightingService` also registers the same receiver dynamically
  (`RECEIVER_EXPORTED`); the manifest entry stays for explicit calls.
- **Colour**: `color=#RRGGBB` colours the whole row; `colors=#RRGGBB,#RRGGBB,…` gives up
  to twelve colours for F1…F12 (an empty item, `-` or `_` keeps that key unchanged; both
  forms can be mixed). Short form `#RGB` is accepted. Conversion hex → HSV 0..255 (hue
  0..255 over 360°), the VialRGB scale. `StatusRow` is pure Java (no Android) and
  unit-tested: colour conversion, parsing and the mapping F1…F12 → LED index via the VIA
  keycodes `0x3A`–`0x45` from the keymap.
- **Setting** (`StatusOverlay.set`): on the first set the app remembers the twelve LED
  colours (`readDirectLeds`) and the preset raw value plus index the keyboard was on
  (`getPresetRaw`/`currentIndex`) in `pi500prefs` (`status_active`, `status_base`,
  `status_prev_index`, `status_prev_raw`). If the light is off (`currentEffect()==0`) the
  row stays dark — it never switches the light on. Then `ensureDirect()`, write the colours
  into the full frame (`sendDirectLeds(arr, true)`, so the `cachedDirect` base buffer for
  press colours follows). A running software mix in the service (`LastState.mode == mix`)
  is stopped first — otherwise every 20-ms frame would overwrite the row. A second
  `STATUS_SET` while active only changes the colours; the saved original state stays.
- **Taking it back** (`StatusOverlay.clear`): writes the remembered LED colours back,
  restores preset raw value and index (`setPresetRaw` + `setCurrentPresetIndex`; if it was
  a firmware effect ≠ DIRECT, `Keyboard.forgetDirect()` so the next `ensureDirect()`
  switches again) and restarts a service mix if `LastState.mode == mix`. Without an active
  row: "zurueck" with no change.
- **Answer**: `am broadcast` shows result code (0 = ok, 1 = error) and result data
  (`gesetzt`, `zurueck`, `fehler: <Grund>`) — the receiver sets both via `PendingResult`
  after `goAsync()`.
- **Ends by itself**: every app action that writes colours (light editor "Apply", pattern
  preview) calls `StatusOverlay.discard()` — the UI takes the colours over and the saved
  original state is dropped.
- **Switch (0.32.12)**: the Info tab has "Allow F1–F12 status row by broadcast"
  (`pi500prefs.status_allowed`, default on). Off → `STATUS_SET` answers
  `fehler: Status-Zeile ist aus (Info-Tab)`; an active row is taken back when switched
  off (`StatusOverlay.clear`). `STATUS_CLEAR` stays allowed.
- **Skill in the repo**: `skills/broadcast/SKILL.md` describes call, extras, answers,
  error cases and limits for agents/LLMs (not installed — part of the repo).
- **Limit**: exported receiver without its own permission — any app and `am broadcast`
  (shell) may set the row. Acceptable for the own device in the agent mesh; an own
  permission (`protectionLevel=normal` or signature) is listed under Open.
