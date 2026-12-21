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

## Status: 2026-12-21 — 0.22.0 released (patterns 7.2, auto release 8.4); open: 7.1/7.3 gallery, 8.1-8.3 polish/1.0.0, 9, 10.7

### Stage 4 — Light V1 (brightness, colour, effect)


### Stage 5 — Firmware update

- [ ] **5.4a Obtain UF2**: use the bundled asset or download the UF2 from the
      manifest URL (HTTPS, progress, app cache), check size + sha256
      against the manifest; deviation = abort before the flash.
      Done: downloading a UF2 lands checked in the cache, a wrong sha is rejected.
### Stage 7 — Gallery (bring everything finished along)

- [ ] **7.1 Effect gallery**: all 45 firmware effects as tiles with a painted
      preview image; tapping applies. Done: 45 tiles, each tapped once and
      effect seen on the keyboard.
- [ ] **7.3 Duplicate/edit patterns** from the gallery into the editor.
      Done: tile "Duplicate" opens the editor with the colours.

### Stage 8 — Polish and first version

- [ ] **8.1 Look**: transitions, selection states, launcher icon, dark/light.
      Done: clicking through without dead corners; nothing looks like a terminal.
- [ ] **8.2 README + screenshots** in the repo. Done: an outsider understands the app
      and the installation in two minutes.
- [ ] **8.3 Release 1.0.0**: version, tag, changelog section.
      Done: changelog has `## [1.0.0] - date`, the roadmap has been cleared.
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
- [ ] **9.4 Reach the target audience**: drafts live under `docs/outreach/`
      (mail to KonstaT, Raspberry Pi forum post). Send only once 1.0.0 is the latest
      release; revise the texts together first.
- [ ] **9.5 Propose to IzzyOnDroid and F-Droid** (only when the app is feature-complete
      and tested): IzzyOnDroid reads GitHub releases (auto-update via tags), F-Droid
      builds from source. Done: entry/submission online per channel or refusal noted.
- [ ] **9.6 ShizuStore path (`awesome-shizuku`)**: PR at `timschneeb/awesome-shizuku`
      in the format `* [Name](link) - description <250 chars \`MIT\`` with tag `Root`.
      Note: CONTRIBUTING demands maturity (a few months) and warns about AI vibecoding
      clones — so only after reach/usage time. Then the "Get it on ShizuStore" badge
      (slug = entry name, copy from shizustore.com). ShizuStore is the store app
      (GPL-3.0, ~917 stars) indexing the awesome-shizuku list (~11.4k stars).
- [ ] **9.7 System app option**: (a) ask KonstaT to sign the app with his platform
      key and include it opt-in in the ROM (then `android.uid.system` is possible,
      `hidraw` without root); (b) alternative without platform key: set a ueventd rule
      for `/dev/hidraw*` once via Shizuku/root — then only the firmware update
      (`pinctrl`) needs root.

### Stage 10 — Press colours & continuous operation

- [ ] **10.7 File the `key_colors` firmware wish**: issue text is ready in
      `docs/issues/key_colors-upstream.md` — file it at `raspberrypi/vial-qmk`.
      Done: issue is online (link noted here).

- [ ] **10.8 AppFunction/Broadcast hook for the agent mesh** (Admin hint, 21.12.):
      the app accepts status broadcasts/AppFunctions (e.g. "CI green/red",
      "DeepSeek peak/off-peak") and shows them on one key row (F1–F12).
      Done: one broadcast colours the row, another clears it.### Later (after V1, not part of a stage)

- Keymap editing (VIA/Vial) and unlock/lock on user action.
- Read/write/reorder presets (Fn+F4 cycle).
- USB host API path without root (once `claimInterface` with `usbhid` has been measured).
- Upstream check: is there a newer firmware in `raspberrypi/keyboard-firmware`
  than the manifest knows?
