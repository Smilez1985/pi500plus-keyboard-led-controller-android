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

## Status: 2026-12-23 — 0.32.13 released as pre-release (effect fixes: press colours, Alphas Mods, gradients, Digital Rain tempo, preview race); open: 8.1 look, 8.3 release 1.0.0, stage 9, 10.7; afterwards delete old v0.* releases

### Stage 8 — Polish and first version

- [ ] **8.1 Look**: transitions, selection states, launcher icon, dark/light.
      Done: clicking through without dead corners; nothing looks like a terminal.
- [ ] **8.3 Release 1.0.0**: version, tag, changelog section. **Before**: copy the latest
      `Colors.json` from the device into `assets/presets/Colors.json`.
      Done: changelog has `## [1.0.0] - date`, roadmap is emptied.
      **Before**: delete old `v0.*` pre-releases only **after** `v1.0.0`.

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

### Later (after V1, not part of a stage)

- Keymap editing (VIA/Vial) and unlock/lock on user action.
- Presets (Fn+F4 cycle) read/write/reorder.
- USB host API path without root (once `claimInterface` with `usbhid` is measured).
- Upstream check: is there a newer firmware at `raspberrypi/keyboard-firmware` than
  the manifest knows?
- **Functional effects** (idea by smilez, 23.12.): own tab where an effect (e.g.
  Breathing, warm gradient, Gradient Up/Down) is bound to an action — CPU temperature,
  CPU load, RAM usage, dB meter/microphone, bass/treble, oscilloscope — cycled through
  by a key combination (e.g. Shift+Tab). Check after 1.0 first: sensible? feasible
  (sensors/access)? then plan.
