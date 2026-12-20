# Roadmap

> Language: [Deutsch](roadmap.md) | English

> **Rules for this file**
> - What is **missing** and what "done" means. Nothing else: no findings, no lessons,
>   no history — those are in `design.md` or in the changelog.
> - **Here** is also everything finished that is **not yet released** (on the way,
>   not yet versioned, not yet published). The changelog has no place for that:
>   it only holds what already has a version.
> - Completed items leave the file; the version that shipped them records them in the
>   changelog.
> - No dates as promises — dependencies are named as dependencies.
> - **Every step is feasible on its own and a stage goal**: small, checkable,
>   complete. A stage is done when all of its steps are done.
> - One step = one line: **what** is done and **how** you notice that it is done.

---

## Status: 2026-12-20 — 0.13.0 released (state remembered, latency measured); open: 10.3 press colours, stage 5 (firmware), 7 (gallery), 8 (polish/release 1.0.0), 9 (KonstaKANG)

### Stage 4 — Light V1 (brightness, colour, effect)


### Stage 5 — Firmware update

- [ ] **5.1 Manifest** (`firmware/manifest.json`): 1.20 for ISO/ANSI/JIS with URL,
      size, sha256 and a `requires` field; bundled in the APK as an asset.
      Done: the file is valid and is read by the app.
- [ ] **5.2 Load manifest + compare version**: from the repo (with network) or
      asset; "up to date / update available / no connection" as pure logic.
      Done: tests cover 1.11→1.20, 1.20→1.20, 1.19→1.26 with `requires:[1.21]`.
- [ ] **5.3 Planner**: `requires` chain recursively → ordered step list.
      Done: unit tests for straight and chained cases.
- [ ] **5.4 Firmware screen + menu item "Check for firmware update"**: card with
      model/version/target, button "Check", button "Update". Done: checking
      shows a result without flashing.
- [ ] **5.4a Obtain UF2**: use the bundled asset or download the UF2 from the
      manifest URL (HTTPS, progress, app cache), check size + sha256
      against the manifest; deviation = abort before the flash.
      Done: downloading a UF2 lands checked in the cache, a wrong sha is rejected.
- [ ] **5.5 Flash step via `ShizukuShell`**: check UF2 → `pinctrl` → wait
      for `2e8a:0003` and a new block device → `mount` → copy → `sync` →
      `umount` → wait for `2e8a:0011` with the target version → check `0xFF60`.
      Done: the step returns success/failure with measured values.
- [ ] **5.6 Error path**: step failed → show diagnostics, attempt a keyboard reset,
      do not report anything as success; point to the rollback file.
      Done: the error case simulated (bad sha) ends cleanly before the flash.
- [ ] **5.7 Device test**: 1.11→1.20 through the app (or the way back 1.20→1.11→1.20).
      Done: the app reports 1.20 afterwards and the LEDs are controllable.

### Stage 7 — Gallery (bring everything finished along)

- [ ] **7.1 Effect gallery**: all 45 firmware effects as tiles with a painted
      preview image; tapping applies. Done: 45 tiles, each tapped once and
      effect seen on the keyboard.
- [ ] **7.2 Built-in colour pattern collection**: gradients, waves, rainbow, zones
      as direct LED patterns, generated in the app (no third-party images needed).
      Done: the collection appears, every pattern applicable and duplicable.
- [ ] **7.3 Duplicate/edit patterns** from the gallery into the editor.
      Done: tile "Duplicate" opens the editor with the colours.

### Stage 8 — Polish and first version

- [ ] **8.1 Look**: transitions, selection states, launcher icon, dark/light.
      Done: clicking through without dead corners; nothing looks like a terminal.
- [ ] **8.2 README + screenshots** in the repo. Done: an outsider understands the app
      and the installation in two minutes.
- [ ] **8.3 Release 1.0.0**: version, tag, changelog section.
      Done: changelog has `## [1.0.0] - date`, the roadmap has been cleared.
- [ ] **8.4 GitHub release automatically via Actions** (note from smilez, 20.12.):
      on tag push (`v*`) create a proper GitHub release under "Releases" with the
      signed APK as asset (workflow job, e.g. `softprops/action-gh-release`),
      so visitors can click the `.apk` directly in the sidebar without
      searching the Actions artifacts. Done: pushing tag `v1.0.0` creates the
      release with the attached APK; verified via `gh release view`.

### Stage 9 — Path to KonstaKANG (end goal)

- [ ] **9.1 Issue at KonstaKANG** (`KonstaKANG`, LineageOS/AOSP for Raspberry Pi 5)
      proposing the finished app: Pi 500+ LED control + firmware update in
      Android, signed, open source (MIT). Done: issue with a link to the repo,
      the release APK and proof of testing on the Pi 500+.
- [ ] **9.2 PR for inclusion** (e.g. in the package list/recommendations or as a
      preinstalled app, depending on the maintainer's reply). Done: reply or
      merge; approach coordinated with the maintainer, not behind their back.
- [ ] **9.3 Transfer the signing mechanism to `ci-runner`** (own keystore,
      own secrets). Done: the `ci-runner` APK is signed as well.

### Stage 10 — Press colours & continuous operation

- [ ] **10.3 Press colours (switch colour on press)** — *started*: `PressColours` (prefs),
      `Keyboard.sendSingleLed`, `MainActivity.handlePressColour` (key down → press colour,
      key up → base colour), toggle "Press colour" on the light page. Done: key lights in
      the second colour while held, then back in the first.
- [ ] **10.4 Measure latency** (key press → LED): target < 30 ms.
- [ ] **10.5 Software mix in the background** (recon: `docs/research/persistenz-recon.en.md`):
      foreground service with notification keeps the frame loop alive when the activity
      is closed; `BOOT_COMPLETED` restarts it after reboot. Done: mix keeps running with
      activity closed; running again after reboot.
- [ ] **10.6 Snapshot option**: "write to the keyboard as a still image on exit"
      (last frame via `0xFC/0x0D` + index 7) — colours remain after reboot for sure.
      Done: toggle + test with reboot.
- [ ] **10.7 Firmware wish `key_colors`**: issue text to `raspberrypi/vial-qmk`
      (per-key base for effects). Done: issue referencing the recon.

### Later (after V1, not part of a stage)

- Keymap editing (VIA/Vial) and unlock/lock on user action.
- Read/write/reorder presets (Fn+F4 cycle).
- USB host API path without root (once `claimInterface` with `usbhid` has been measured).
- Upstream check: is there a newer firmware in `raspberrypi/keyboard-firmware`
  than the manifest knows?
