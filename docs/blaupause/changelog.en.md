# Changelog

> Language: [Deutsch](changelog.md) | English

> **Rules for this file**
> - Structure following [keepachangelog.com](https://keepachangelog.com/de/1.1.0/): one
>   section per version `## [x.y.z] - YYYY-MM-DD`, newest on top, groups **Added**,
>   **Changed**, **Deprecated**, **Removed**, **Fixed**, **Security** — only what applies,
>   one line per item, in the user's language.
> - **Deviation from keepachangelog:** There is **no** section `[Unreleased]` and
>   nothing "Unpublished". What is done but does not yet have a version is in the
>   roadmap. Here is only what has been **shipped** — with version and date.
> - A section is created at release time, not before. If a version is corrected
>   afterwards, it gets a new version; a published one is not rewritten.
> - Every version names its comparison link at the end (`[x.y.z]: …`).
> - History, reasons and measured values: `design.md`.


## [0.32.14] - 2026-12-26

Freeform window layout (8.1b).

### Added

- **Single-column Light layout for narrow or flat windows**: below 760 dp width or 960 dp height (measured) the Light tab switches to a single-column, scrollable variant — keyboard preview (height from aspect ratio), "Tasten antippen, dann Farbe wählen", colour palette 6×2 right below, then recently mixed, mix own colour, and only below that brightness/global hue; the two-column layout only remains from `layout-w760dp-h960dp`.
- **Width scaling `ScaledFrame`**: below 480 dp window width the content is scaled uniformly down to 0.875 (keys ~24 px, mouse-usable); below that it reflows instead of shrinking further. Scrollbars are always visible.
- **Manifest minimum size** `<layout minWidth=420dp minHeight=520dp>` for the freeform window (not enforced via `am task resize`; interactive dragging still open).

[0.32.14]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.14

## [0.32.13] - 2026-12-23

Effect fixes: press colours, formulas, tempo.

### Fixed

- **Press colours no longer end a firmware effect**: a key press with a press colour switched the keyboard to DIRECT mode (preset colours) via `ensureDirect()` — Alphas Mods, Gradient Up Down, Solid Reactive & co. "went out" on the first key press. Press colours now apply only while the keyboard shows the DIRECT effect.
- **Alphas Mods over own preset**: modifier keys got `h + 255` (practically the same colour, no visible effect) instead of `h + tempo` as in QMK.
- **Gradient Up Down**: QMK formula `scale * (y >> 4)` instead of `(scale * y) >> 5`.
- **Digital Rain**: the drop tick follows the tempo slider (16 ms at 128, 8 ms at 255, slower below). QMK itself ignores `speed` for DIGITAL_RAIN — the firmware stays unchanged, the software animation (preview, own preset) honours the slider.
- **Preview over own preset**: the saved state (preset 7/index) is read in the same thread that switches to DIRECT (race on reset fixed); "Reset" / leaving the tab restarts a previously kept software mix.

[0.32.13]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.13

## [0.32.12] - 2026-12-23

Switch for the status row and a skill in the repo (10.8 addendum).

### Added

- **Switch in the Info tab**: "Allow F1–F12 status row by broadcast" (default: on). When off, `STATUS_SET` is refused (`fehler: Status-Zeile ist aus (Info-Tab)`) and an active row is taken back.
- **Skill `skills/broadcast/SKILL.md`** in the repo: explains for agents/LLMs how to set and take back the F1–F12 row via broadcast (call, extras, answers, error cases, limits).

[0.32.12]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.12

## [0.32.11] - 2026-12-23

Status row on F1–F12 for the agent mesh (10.8).

### Added

- **Status row via broadcast** (10.8): `am broadcast -a org.pi500kbd.action.STATUS_SET --es color '#22CC22'` colours F1–F12 (also `colors=#RRGGBB,…` for up to twelve keys individually); `am broadcast -a org.pi500kbd.action.STATUS_CLEAR` takes the row back and restores the previous colours plus the firmware effect or software mix. The light stays off if it was off; app UI actions (Apply, effect preview) end the row.

[0.32.11]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.11

## [0.32.10] - 2026-12-23

Short quick guide in the Light tab.

### Added

- **Quick guide above the keyboard** (Light tab): two lines for LED colours (select key(s) > pick a colour > Apply & save > next) and press colours (switch Press colour on > select key(s) > pick a colour > Apply & save > next … >> switch Press colour off), plus the reminder to save the preset. German and English.

### Removed

- **CapsLock/mute press-colour indicator (from 0.32.8) removed again**: the firmware repaints its CapsLock indicator (white) every frame and overwrites the press colour right after the key is released; same for mute (Fn+F10). Periodically re-sending the single LED would be effort without clean benefit (flicker, USB load) — reverted; the listener reads only the keyboard interfaces again (not consumer control). White while CapsLock is on stays.

[0.32.10]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.10

## [0.32.9] - 2026-12-23

Reactive variants distinguishable, preview leaves the preset alone, "#" labelled.

### Fixed

- **Solid reactive family separated per QMK** (32–38): 32 `SOLID_REACTIVE` stays base colour at rest and only shifts hue (±64) on a hit. 33/34 WIDE/MULTIWIDE, 35/36 CROSS/MULTICROSS and 37/38 NEXUS/MULTINEXUS are now splash-style (dark at rest, a hit lights the neighbourhood): WIDE with `dist*5`, CROSS with cross distance (`min(|dx|,|dy|)*16`), NEXUS with radius 72, `dy/4` hue offset, multi variants with all hits at once. Before, 32–38 were identical.
- **Preview no longer changes the saved preset**: leaving the Patterns tab without "Keep" discards the preview automatically (including the direct buffer from `cachedDirect`); before, the last animation frame stayed on the keyboard.
- **Reload preset**: button "Reload" next to the preset selection reloads the chosen preset (previously only possible via blank → preset, because the spinner emits no event for the same entry).
- **"#" key labelled**: HID 0x32 (ISO key next to Enter) now shows the German "#" (was missing from the QWERTZ table).

### Changed

- **`Colors.json` asset updated to the latest state** from the work device (72 press colours). Design rule: copy the latest `Colors.json` from the device into the asset before every build; end users cannot change the built-in preset.

[0.32.9]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.9

## [0.32.8] - 2026-12-23

CapsLock and mute indicators use the press colour.

### Added

- **New built-in default preset "Colors"** (replaces "Bunt"): similar colours but with **72 press colours** instead of 61 (asset `assets/presets/Colors.json`; `Bunt.json` removed as asset). Own saved presets are untouched.
- **CapsLock/mute state in press colour**: while CapsLock is active the Caps key is held in its press colour (instead of the fixed white firmware indicator), likewise the mute key (Fn+F10, `KEY_MUTE` from the consumer-control interface) while muted. Switching off restores the base colour; without a press colour the previous behaviour stays. For this the key listener also reads the consumer-control interface (`event7`); system control stays excluded.

[0.32.8]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.8

## [0.32.7] - 2026-12-23

Key-reactive software effects (Splash & co.) now keep working in the service.

### Fixed

- **Service mix reacts to real key presses**: `LightingService` subscribes to `InputHub` and feeds key hits into the software engine (evdev code → keycode → LED, serialised on the main handler). Before, the engine only got hits from the preview in the Patterns tab; after "Keep", splash/solid splash (39–42), heatmap, reactive, pixel rain & co. stayed dark — only the press colours were visible.
- **Patterns tab on the shared reader**: the effect preview now uses `InputHub` as well instead of its own `InputListener` (two readers stole key events from each other) and posts hits to the engine via the main handler.
- **Keyboard preview shows QWERTZ again** with the German UI: when Android's physical keymap is still US QWERTY (no German hw keymap configured, `KEYCODE_Y` → "y"), `OsKeyLabels` falls back to the built-in German table instead of showing QWERTY.
- **Press-colour base protected during software mix**: animation/mix frames (`sendDirectLeds(frame, false)`) no longer overwrite the base colours (`cachedDirect`). Before, a dark splash frame became the "base"; typing that key afterwards restored it to black (e.g. "7" and "Z") although the preset has them coloured.

[0.32.7]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.7

## [0.32.6] - 2026-12-22

Non-root USB host (8.8): LED control without Shizuku/root via `UsbManager`.

### Added

- **USB access to the keyboard** (`UsbHid`): finds the keyboard via `UsbManager` (2e8a:0011/0010), selects the Vial interface (32-byte interrupt IN + 32-byte interrupt OUT, interface 1), asks for USB permission with `requestPermission` and claims only that interface (`claimInterface(vial, true)`); VIA/Vial commands go through `bulkTransfer` (33-byte report → 32-byte reply).
- **Transport switch in `Keyboard`**: USB first, root hidraw as fallback (`hidOpen`/`hidExchange`); `canControl()` checks USB permission **or** Shizuku, used by Light/Patterns/service restore and firmware detection.
- **Info tab**: line "USB: allowed/missing/not found", button "Allow USB access"; the protocol line says `USB (UsbManager)` instead of `/dev/hidraw*`.

### Fixed (draft)

- `UsbHid` drain hung with `timeout = 0` (infinite) — now short timeout, at most four packets.

### Measured on the device

- With interface 1 claimed: **usbhid stays bound to `3-2:1.0` (boot keyboard) and `3-2:1.2` (system/consumer)** — `hidraw2`/`hidraw5` and `event5`–`event8` remain; only the Vial `hidraw` (interface 1) disappears while the app accesses it. Typing is unaffected.
- VIA reply over USB: "VIA 9 · Vial 6 · VialRGB 1 (max 255) · 85 LEDs · USB (UsbManager)"; colour write test ("All" + colour) reports "Preview sent to the keyboard".

[0.32.6]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.6

## [0.32.5] - 2026-12-22

Dev logging removed completely (8.10) — the app writes no system logs any more.

### Removed

- **All logging from the app code**: `DevLog` including its input-path callers (`InputListener`, `InputRuntime`) and all diagnostic `Log.*` in `Keyboard` and `FirmwareFetch` are gone; `app/src/main` contains no `android.util.Log` and no `DevLog`. No key logging, no log strings, no helper methods — no feature lost (`javac` and device test green). `buildFeatures.buildConfig` removed again.
- Roadmap cleaned up: everything done has left `roadmap.md`/`roadmap.en.md` and is recorded in the changelog.

[0.32.5]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.5

## [0.32.4] - 2026-12-22

Second countdown in the keyboard input test.

### Added

- **Info tab "Test keyboard input (8 s)"**: now shows a second-by-second countdown from 8 to 0 ("7 s remaining …") with the pressed keys below; at the end "Input test finished". Still screen-only — no log, no file.

[0.32.4]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.4

## [0.32.3] - 2026-12-22

Shortcut capture and stuck press colours fixed.

### Fixed

- **One shared key reader** (`InputHub`): the service runtime and the shortcut dialog used to share the same descriptor and steal key events from each other — the capture dialog "did not take" input and key-ups got lost. Now a single `InputListener` reads and fans out to all subscribers.
- **Keyboard event nodes are discovered dynamically** (device name contains "Keyboard", not "Control") instead of fixed `/dev/input/event5`/`event8` — node numbers change after re-enumeration (USB reset, firmware flash).
- **Dedupe no longer drops key-ups**: only identical (code + direction) duplicates within 60 ms are filtered; a fast press→release keeps its up.
- **Watchdog for lost key-ups**: without up and without auto-repeat a key's press colour returns to its base colour after 1.5 s (auto-repeat keeps it alive).
- **No key logging in release builds**: key events are logged only in debug builds via `DevLog` (`BuildConfig.DEBUG`); release APKs stay silent. The dev logging will be removed completely before 1.0.0 (roadmap 8.10).

[0.32.3]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.3

## [0.32.2] - 2026-12-22

Small polish follow-ups (8.1).

### Fixed

- **Pattern names in the English locale** translated: Rainbow, Warm gradient, Wave, Zones, Checkerboard (`pattern_names` array in `values/` and `values-de/`; selection works by index instead of by name).
- **Placeholder line removed from the Info page** ("Permissions and device details will appear here.") together with the unused placeholder leftovers (`PlaceholderFragment`, `fragment_placeholder.xml`, four `*_placeholder` strings).

[0.32.2]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.2

## [0.32.1] - 2026-12-22

Clearer Patterns tab: two sub-tabs.

### Changed

- **Patterns tab split into two sub-tabs**: **Colour patterns** (the 5 pattern tiles with "Duplicate") and **Effects** (44 effect tiles plus "No effect — only the colours" as a short button top left). The colour row now holds only "Colour: firmware default" and "Colour: own preset…"; preview, keep/reset, hint and tempo slider stay above for both sub-tabs.

[0.32.1]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.1

## [0.32.0] - 2026-12-22

Duplicate colour patterns, preset "blank" with transition, tempo slider, hint, pre-release.

### Added

- **Duplicate from the gallery** (7.3): the 5 colour patterns appear as tiles with a preview in the Patterns tab; "Duplicate" opens the light editor with the colours, tapping the name uses the pattern as the colour for an effect.
- **Empty preset "blank"** (7b.2) at the end of the preset selection: switches all LEDs off and clears the press colours.
- **Transition on preset switch** (7b.3): in the preview "blank" wipes from above over the old picture, then the keys pop in the preset colour; the keyboard gets the end state.
- **Tempo slider 0–255** (8.5) in the Patterns tab for the firmware effect and software frames.
- **Hint sentence** under the colour choice in the Patterns tab (8.6): own preset = the app computes (runs while app/service is active), default = the keyboard itself.
- **Labelled bottom navigation** (8.7).

### Changed

- **Loading a preset loads only what is in it** (7b.1): a preset without press colours clears the press colours (import too).
- **"No effect — only the colours"** is short and sits left of "Colour: firmware default".

### Fixed

- **Colour pattern previews**: rows from the keymap (`row`) instead of the raw y coordinate — clean rows, no shifted/missing tiles.

[0.32.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.32.0

## [0.31.0] - 2026-12-22

Press colours in presets, built-in preset "Bunt", preset dropdown, README DE/EN.

### Added

- **Press colours in preset JSON** (`"press":[[idx,h,s,v],…]`): saved/exported, applied on load/import; own presets no longer shadow the built-in one (names get "(1)", "(2)" …).
- **Built-in preset "Bunt"** as app asset (`assets/presets/Bunt.json`); built-in presets are read-only.
- **Preset dropdown** above the keyboard; "Load preset" button removed.
- **README** cleaned up for 0.31.0, `README-de.md`, fresh EN/DE screenshots.

### Fixed

- Press colours are not wiped when loading a preset without press colours.

## [0.30.0] - 2026-12-22

- **Key labels from the OS layout** (`KeyCharacterMap`): preview shows QWERTZ/QWERTY/Cyrillic etc. as Android does.

[0.31.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.31.0
[0.30.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.30.0

## [0.20.0] - 2026-12-21

Flashing firmware from the app (5.5, 5.6) and re-flashing the same version.

### Added

- **`FirmwareFlasher`**: runs the proven path as a detached root script — verify UF2
  sha256, `pinctrl` (121 RUN, 118 BOOTSEL), wait for USB `2e8a:0003`, find the new `sd`
  block device, mount vfat at `/data/local/tmp/rpi-rp2`, copy `FW.UF2`, `sync`, `umount`,
  wait for `2e8a:0011` with the target `bcdDevice`, keyboard reset via GPIO 121 if
  needed. Log at `/data/local/tmp/pi500kbd-flash.log`.
- **UI**: after a successful download the button becomes **"Flash now"**; progress (last
  log line) appears in the result text and ends with `ERFOLG` or `FEHLGESCHLAGEN: …`
  (5.6 error path via the log line).
- **Re-flash**: when the keyboard is already on the latest version the button offers
  "… re-flash" (same flow, same sha check) — also for repair. **Verified on device**:
  re-flash of 1.20 via the app (`ERFOLG: Firmware 0120 aktiv`), afterwards the app finds
  the keyboard at its new `hidraw4` (was `hidraw3`).
- **`INTERNET`** permission in the manifest (download needs network).
- **Mirror + retry**: manifest field `mirror` (jsDelivr mirror of the same file, verified
  identical sha256); `FirmwareFetch` tries primary URL and mirror twice each.
- **Own name resolution as fallback**: if the system resolver fails (measured: the app
  uid cannot resolve, the root shell can), `FirmwareFetch` queries the active network's
  DNS servers itself via UDP (A record) and fetches the file over a TLS socket with SNI
  and `Host` header from the IP (Content-Length and chunked).
- **`ACCESS_NETWORK_STATE`** permission (read the active network's DNS servers).
- **Clear message without network**: when the app detects restricted networking mode
  (EPERM / unresolved), it shows an explanatory text instead of the raw exception.
- **Display after flash**: after `ERFOLG` the app re-detects the keyboard
  (`Keyboard.detect`) and repaints the values.

### Fixed

- **Private IP in source** (local CI finding): the DNS fallback briefly carried a
  hard-coded private router address; replaced by public resolvers and the commit was
  amended so the address is not in the history.

- **Root helper as third path**: when the device blocks network for the app uid
  (restricted networking mode, measured with `restricted_networking_mode=1`),
  `/system/bin/curl` in the Shizuku root context fetches the UF2 to `/data/local/tmp`
  and the app copies it into its cache (`chown` to its uid); size and sha256 checks stay
  the same. No manual whitelisting needed on other devices.
### Fixed

- **After flashing**, the firmware update resets the keyboard's emulated EEPROM
  (measured after 1.20→1.11→1.20: preset index 0, effect OFF, light off). After the
  flash the app re-applies the remembered state (`LastState`, firmware effect).

[0.20.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.20.0

## [0.19.0] - 2026-12-21

Fetch and verify the UF2 (5.4a).

### Added

- **`FirmwareFetch`**: downloads the UF2 from the manifest URL via HTTPS into the app
  cache (`cache/firmware/<layout>-<sha256>.uf2`, progress in percent), checks **size and
  sha256** against the manifest and deletes on mismatch (`FetchException`).
- **"Update"** on the firmware tab downloads the first planned step and reports
  "UF2 verified: … (size + sha256 ok)" or the error.
- Unit tests for `sha256Hex` ("abc" and empty).

[0.19.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.19.0

## [0.18.0] - 2026-12-21

Firmware update foundations (5.1–5.4): manifest, version compare, planner, check UI.

### Added

- **`assets/firmware/manifest.json`**: release 1.20 for ISO/ANSI/JIS with URL, size,
  sha256 and `requires` field (values from `raspberrypi/keyboard-firmware`).
- **`FirmwareManifest`**: parser, version compare (`1.20` > `1.11`), state
  (up to date / update / no connection) and `requires` chain planner (recursive, cycle
  and error detection); **unit tests** (`FirmwareManifestTest`, run in CI via
  `testDebugUnitTest`).
- **Firmware screen**: button "Check firmware update" shows the result and the steps
  (e.g. "Update available: 1.20 (installed 1.11) — steps: 1.20") without flashing;
  menu item "Check firmware update" opens the tab. On device: "Up to date: 1.20 is the
  newest version".

### Fixed

- Unit tests needed `org.json` on the test classpath (the `android.jar` stub throws
  "Method not mocked"); `testImplementation("org.json:json:20240303")` added.

[0.18.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.18.0

## [0.17.0] - 2026-12-21

Snapshot (10.6) and light-off against the background mix.

### Added

- **Snapshot on "Keep" of a software mix**: the current frame is also written to the
  keyboard as direct LEDs (`0xFC/0x0D`, index 7) — after a reboot without the service the
  colours glow as a still image.

### Fixed

- **Light on/off stayed on, shortcut had no effect**: the background software mix kept
  sending frames (incl. `ensureDirect`) and switched the light on again. Switching off now
  stops the mix first; switching on restarts a remembered mix (`LastState` mode=mix).

[0.17.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.17.0

## [0.16.0] - 2026-12-20

Background service (10.5): shortcut, press colours and software mix keep running with the app closed.

### Added

- **`LightingService`** (foreground service, `specialUse`, with notification): owns the
  `InputRuntime` (light on/off shortcut, press colours) and plays a software mix (effect
  over own preset, 60 ms frames) even when the activity is closed.
- **`BootReceiver`** (`BOOT_COMPLETED`): restarts the service after reboot and resumes a
  remembered mix (`LastState` mode=mix).
- "Keep" of a software mix starts the service mix; "Reset" stops it.

[0.16.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.16.0

## [0.15.0] - 2026-12-20

Latency measured (10.4) and key handling prepared for the background service.

### Changed

- **`InputRuntime`**: keyboard listener, light on/off shortcut and press colours are
  bundled in one class (`start(context)`/`stop()`, no UI dependency) — a foreground
  service (10.5) can own it later.
- **`Keyboard.ensureDirect()`**: direct mode is set only when it does not already hold
  (saves two HID commands per keystroke); `UserService.inputRead` waits with `poll()`
  instead of a 4 ms sleep.

### Measured

- **10.4 latency key press → press colour at the LED** (app view: key event until the
  single-LED fastset with echo): **6–7 ms** average (first press 19 ms) — target
  < 30 ms met.

[0.15.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.15.0

## [0.14.1] - 2026-12-20

### Changed

- **Press colour visible in the preview**: keys with a press colour now show their caption
  **bold, underlined and in the press colour** (before the press colour was stored but
  not visible).
- **Press colour stays visible for at least 250 ms** (also on a short tap); key handler
  with in-memory caches (keymap, press colours, direct buffer) and a serial queue — no
  prefs read and no full `readDirectLeds` per keystroke any more.

[0.14.1]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.14.1

## [0.14.0] - 2026-12-20

Press colours (10.3). Tested on the Pi 500+.

### Added

- **Press colours**: a second colour per key — while held the LED shows the press colour,
  after release its base colour again (`PressColours` in the prefs, `Keyboard.sendSingleLed`
  = Direct-Fastset with 1 LED, `MainActivity.handlePressColour` on the input listener;
  Linux keycode → VIA keycode → LED via the keymap). Toggle "Press colour" on the light
  page: any colour choice sets the press colour of the selected keys; long press clears
  all press colours.

### Fixed

- `InputListener` retries `inputOpen` while the Shizuku service is still binding on app
  start (before, the listener gave up for good).
- `handlePressColour` loads the keymap (`Keyboard.detect()`) if not yet detected.

[0.14.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.14.0

## [0.13.0] - 2026-12-20

Remember state (4.5) and measured latency (2.5).

### Added

- **Remember state**: "Keep" remembers the last state (`LastState`: effect or
  effect+preset, "Apply" = Direct). At app start, a remembered firmware effect is
  applied again (`MainActivity.restoreLastState`), and the pattern tab opens it
  again as a preview.

### Measured

- **2.5 Latency**: 100 direct-fastset packets over the open `hidraw` FD: 2.54 ms per packet
  (max 10.1 ms), one frame (10 packets) 25.4 ms — under the requirement of 5 ms/packet.

[0.13.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.13.0

## [0.12.0] - 2026-12-20

RAINDROPS visible via own preset.

### Fixed

- **RAINDROPS in custom mode**: The hit LED (trigger ~18 ms, QMK at speed 128)
  now briefly switches off (v = 0) and returns to its preset colour after 180 ms —
  before, only the hue changed minimally and was not visible over a colourful preset.
  The firmware default colour keeps the QMK behaviour (hue nudge).

[0.12.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.12.0

## [0.11.0] - 2026-12-20

Pattern tab: "No effect" and clean switching between previews.

### Added

- **"No effect — only the colours"** as the first entry in the effect list: switches to
  Direct (only per-key colours/preset, no effect) — in both colour modes.

### Fixed

- **Overlapping previews when switching quickly**: The send thread of each preview
  unconditionally scheduled the next tick → when switching, two (or more) tick chains
  ran in parallel (double frame rate, "disco"). Now a generation counter
  (`softwareGen`) guards ticks and sends; `stopAnimation()` also terminates the
  software loop; when switching to the firmware default, the engine is recreated with the
  right base.

[0.11.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.11.0

## [0.10.0] - 2026-12-20

Effect engine modelled on QMK (no more flickering). Tested on the Pi 500+.

### Changed

- **`SoftwareEffect.Engine`** replaces the still-image approximation (`EffectPreview`): all 45
  VialRGB effects are reproduced from the QMK sources (`vial-qmk/quantum/rgb_matrix/
  animations/*.h`) — stateful effects (Pixel Rain, Pixel Fractal, Raindrops,
  Jellybean, Digital Rain, Typing Heatmap) keep their buffer and change per tick only
  the LEDs intended; key-reactive effects (Solid Reactive\*, Splash\*) react to
  real key presses (InputListener, Linux code → VIA code → LED).
- **QMK speed 128** (default) for firmware effect and software frames — previously 255
  (maximum, felt like "disco").
- **Frame synchronisation**: direct mode once at start, then strictly one frame per
  send (next tick 20 ms after sending); the preview shows exactly the frame that
  is on the keyboard.

### Fixed

- Splash wave: `tick − dist` as `uint16_t` (underflow → 255 → no light) correctly
  reproduced; previously all LEDs lit up instead of the wave.
- Recon document [`docs/research/qmk-effects-recon.md`](research/qmk-effects-recon.md)
  with a table of all 45 effects.

[0.10.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.10.0

## [0.9.0] - 2026-12-20

Effect via own preset (software animation). Tested on the Pi 500+.

### Added

- **Colour in the pattern tab: default (firmware) or own preset** — instead of individual
  colour swatches you choose one of the stored presets (e.g. "Bunt"). The effect
  (e.g. Solid Splash, Pixel Rain, Gradient …) is then **laid over the preset colours**:
  `SoftwareEffect` applies the effect's motion (hue offset,
  saturation/brightness wave) to the preset's HSV values; the app sends the
  frames (60 ms) via direct-fastset. The preset remains unchanged.
- **Keep** remembers effect + preset in the app prefs (`mix_effect`, `mix_preset`);
  **Reset** stops the animation and restores the previous colours.

### Fixed

- Software preview did not start (race: `previewActive` was set asynchronously,
  the first tick aborted).
- Two compile errors in the intermediate state (duplicate `selectColor` method, raw
  apostrophe in `strings.xml`).

[0.9.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.9.0

## [0.8.0] - 2026-12-20

Brightness, global hue and selection buttons. Tested on the Pi 500+.

### Added

- **Brightness** — slider on the Light page; reads `0xFC/0x09`, writes `0xFC/0x0A`
  (0–255) and changes the keyboard immediately (measured on the device: 255 → 114).
- **Hue global** — rainbow bar (`0xFC/0x07`/`0xFC/0x08`); affects
  firmware effects that use the global hue (measured: value 41).
- **All / None** — selection buttons below the preview (All selects 85 LEDs).
- README updated (state 0.7.0/0.8.0, screenshots of the four tabs).

[0.8.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.8.0

## [0.7.0] - 2026-12-20

Firmware effects, keyboard shortcut and colour aids. Tested on the Pi 500+.

### Added

- **Pattern tab: firmware effects** — list of the 44 effects (VialRGB); tapping is a
  **preview** on the keyboard (preset 7), "Keep" saves the index, "Reset"
  restores the previous state. Effect colour selectable: **default (firmware)**
  or own colour (hue), without overwriting your own key colours.
- **Animated effect preview** in the pattern tab — `EffectPreview` recomputes the effect logic
  (Gradient, Breathing, Band, Cycle, Spiral, Rain …) from the LED geometry, in
  the colour that the effect actually uses (default = global hue, otherwise own colour).
- **Keyboard shortcut light on/off** — default **Ctrl+Alt+F6**, changeable via
  "Shortcut: …" on the Light page (recording dialog); works via an input listener
  (`/dev/input/event5`/`event8`, without `EVIOCGRAB`).
- **Eyedropper** — pick up the colour of a key from the preview and apply it to the selection.
- **Colour history** — the last 10 self-mixed colours ("Recently mixed"),
  tapping applies them.

### Fixed

- Crash when opening the pattern tab (`requireView()` in `onCreateView`).

[0.7.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.7.0

## [0.6.0] - 2026-12-20

Light control: on/off, undo, cancel, own presets with file export/import.
Tested on the Pi 500+.

### Added

- **Light on/off** — a dedicated button switches globally between effect OFF and DIRECT,
  without changing the direct LED buffer or a preset; the state is read from the keyboard
  when opening (effect 0 = off).
- **Undo / Cancel** — *Undo* restores the state before the last
  colour change; *Cancel* brings back the stored direct LEDs (`0xFC/0x0E`)
  and the stored preset index and clears the selection.
- **Own presets** — `PatternStore` creates one JSON file per preset
  (`files/presets/<name>.json`, format `pi500kbd-preset` v1 with 255 HSV values);
  buttons "Save as preset", "Load preset", "Export", "Import"
  (Android file picker).
- **Clear selection after "Apply"** — the next colour choice only affects newly
  tapped keys.

### Fixed

- **White stayed dark / "Send failed" / "Saving failed"** —
  the cause was a reply queue desync in the `hidraw` buffer: stale reports made
  every reply lag one behind, `0xFC/0x06` (SET_MODE) no longer got a matching
  reply. `UserService.hidExchange` now opens non-blocking, discards
  stale reports before every command and waits up to 400 ms for the reply.

[0.6.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.6.0

## [0.5.0] - 2026-12-20

Light control with palette, paint palette and instant preview. Tested on the Pi 500+.

### Added

- **Real state in the picture** — the Light page reads the direct LED colours from the
  keyboard (`0xFC/0x0B`) and shows them as HSV: v=0 black/off, s=0 white (light only).
- **Colour palette** to the right of the preview: 12 square fields (52 dp, tightly
  packed), White/Red/Orange/Yellow/Lime/Green/Cyan/Blue/Violet/Magenta/Pink/Off.
- **Paint palette** — hue bar (`HueBarView`) and saturation/brightness field
  (`ColorPickerView`, as in a paint program) with marker and mix field preview.
- **Instant preview on the real keyboard** — choosing a colour colours the selected
  keys in the preview and immediately on the keyboard (direct mode preset 7,
  direct-fastset `0x07/0x42`, 9 LEDs per packet; while dragging throttled to 150 ms).
- **"Apply"** saves the direct LEDs (`0xFC/0x0D`) and the preset index
  (`0xFC/0x04`, save=1) in the keyboard's EEPROM.

### Fixed

- Crash when opening the Light page (`int[]`→`float[]` copy in `setHsvState`).
- Crash in `InfoFragment` when the tab was left during the background thread
  (`getString` on a detached fragment).
- Save order: `saveLighting` saves the direct LEDs first, then the
  preset index — previously `setCurrentPresetIndex(7, save=1)` reloaded the old values.

[0.5.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.5.0

## [0.4.0] - 2026-12-20

Stage 3: preview (KeyboardView). Installed and tested on the Pi 500+.

### Added

- **`KeyboardView`** — draws the 85 LEDs from the hardware geometry with the
  physical key shapes of the Pi 500+ ISO layout: space bar 6.25 u, Backspace 2 u,
  Tab 1.5 u, Caps Lock 1.75 u, left/right Shift 1.25/1.75 u, Ctrl/GUI/Alt left
  1.25 u, ISO Enter as one continuous rounded L shape (radius 0.18 u);
  uniform gap 0.14 u; 16 u × 6 rows.
- **Key labelling DE/EN** — `KeyLabels` generates the labels from the
  VIA keymap (`0x04`): German QWERTZ (Ü Ö Ä ß ´ + # <, Space …), English QWERTY;
  chosen via the system language, text contrast according to the brightness of the key background.
- **Light page** with preview and selection: tapping finds the key under the finger
  (hit test), sets a white selection frame and shows "Selected: N".
- **HSV → RGB** per LED (state 0–255 as in the protocol); test state "all LEDs red".

[0.4.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.4.0

## [0.3.0] - 2026-12-20

Stage 2: detection. Installed and tested on the Pi 500+.

### Added

- **Keyboard detection** — USB device `2e8a:0011`/`0010` via sysfs: model, layout
  (ISO/ANSI/JIS), firmware version from `bcdDevice` (BCD). Firmware page with button
  "Detect keyboard" shows e.g. "Keyboard: Pi 500+ Keyboard (ISO) / Firmware: 1.20".
- **Find hidraw dynamically** — scan all `/sys/class/hidraw/hidraw*/device/report_descriptor`
  for usage page `0xFF60`/`0x61` + `uevent` for `2E8A`/`0011` (no fixed
  `hidraw3`).
- **Protocol info** — VIA protocol (9), Vial info (6, UID, VialRGB flag), VialRGB
  (1, max. 255), LED count (85) on the Firmware and Info pages.
- **LED geometry** — `0x08/0x44` for all LEDs (x, y, flags, row, col), cached in
  memory (`Keyboard.getLeds()`).

### Changed

- **UserService keeps the hidraw FD open** (`hidOpen`/`hidExchange`/`hidClose` via
  AIDL) — no new process per report.

[0.3.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.3.0

## [0.2.0] - 2026-12-20

Stage 1: Shizuku + root. Installed and tested on the Pi 500+.

### Added

- **Shizuku integration** — `dev.rikka.shizuku:api/provider:13.1.5`, `API_V23` permission
  and `ShizukuProvider` in the manifest; permission request at app start and via button.
- **Root via Shizuku UserService** — `IUserService` (AIDL) + `UserService`, started by Shizuku
  as root (`uid=0`, context `u:r:magisk:s0`); `ShizukuShell` binds it and
  falls back to `su` without Shizuku.
- **Info page** — icon, status lines (Shizuku running, permission granted,
  root command `uid=0` via Shizuku/su), buttons "Request Shizuku permission" and
  "Test root command (id)"; texts in English and German.

### Changed

- `minSdk 24` (required by the Shizuku library); signature V2+V3 (V1 only up to 0.1.1).

[0.2.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.2.0

## [0.1.1] - 2026-12-20

### Added

- **App icon (launcher icon)** — brand-free stylised RGB keycap above
  a white glowing keyboard with RGB spill light; adaptive icon (foreground
  in the 66-dp safe zone, largest corner radius 130.1 px) with an own background layer
  `#0D0E12`, plus legacy mipmaps mdpi–xxxhdpi (`tools/logo/` generates them).
- **Logo in the app** — on the Info page (`drawable-nodpi/logo.png`).

### Changed

- **Name carries "LED Controller"** — app label "Pi 500+ Tastatur LED Controller"
  (English "Pi 500+ Keyboard LED Controller"), APK file
  `pi500plus-keyboard-led-controller-<version>-<buildtype>.apk`.
- `tools/logo/` now contains only the own generator scripts and `logo.svg`;
  the Raspberry Pi SVG is removed (trademark law, preparation for F-Droid/IzzyOnDroid
  and KonstaKANG).

[0.1.1]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.1.1

## [0.1.0] - 2026-12-20

First version: app scaffolding, shipped signed.

### Added

- **Android scaffolding** — `android/` with a Gradle project (Java, Material 3,
  compileSdk 35, minSdk 23, package `org.pi500kbd.app`); `MainActivity` with four
  destinations (Light, Patterns, Firmware, Info) and placeholder pages.
- **Multilingualism** — all texts from `strings.xml`, English as default,
  German in `values-de/`.
- **Build workflow** — `build-apk` on GitHub Actions (JDK 21, Gradle 8.9) builds
  the debug and release APK and uploads both as an artifact.
- **Signed release** — own release keystore (PKCS12, RSA 2048, alias
  `pi500key`), only as GitHub secrets (`SIGNING_KEYSTORE_BASE64`,
  `SIGNING_KEY_ALIAS`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_PASSWORD`); the
  workflow decodes `keystore.p12` before the build and deletes it afterwards.
  Checked: `apksigner verify` reports V1 + V2 + V3 = true, signer
  `CN=Smilez1985`; APK installed via `pm install` on the Pi 500+ and started.
- **Documentation** — blueprint (`docs/blaupause`: Design, Roadmap, Changelog) and
  research on the Linux tool/protocol (`docs/research/linux-treiber-research.md`).

[0.1.0]: https://github.com/Smilez1985/pi500plus-keyboard-led-controller-android/releases/tag/v0.1.0
