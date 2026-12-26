# Recon: freeform window — when the Light layout breaks, what a breakpoint/scaling has to deliver

> Language: [Deutsch](fenster-layout-recon.md) | English

As of 26.12.2026. Device: Pi 500+, LineageOS/Android 17, 1920×1080 at **160 dpi** (1 dp = 1 px).
Measured on running 0.32.13 with `am task resize <task-id> 0 28 <right> <bottom>`, then
`dumpsys window windows` (configuration `w<N>dp h<N>dp`) and screenshot.

## Finding

- The window is freely resizable (freeform). Full screen = `Rect(0,28–1920,1024)` = **1920×996 dp**;
  on every change the app gets a new configuration (`w…dp h…dp`) — and without
  `configChanges` it is rebuilt (visible: briefly "Tastatur wird erkannt…").
- The window manager allows down to `mMinSizeOfResizeableTaskDp=220` (system constant,
  `dumpsys window displays`) — the system limit is far below what the UI survives.

## Measured (Light tab, two-column layout of 0.32.13)

| Window size (px = dp) | What happens |
|---|---|
| 1920×996 (full screen) | everything visible (today) |
| 1920×960 | everything visible (Kürzel button ends above the bottom nav) |
| 1920×940 | **Kürzel button covered by the bottom nav** |
| 1920×920, 1920×900 | Kürzel button gone; from 900 also Pipette covered |
| 1100×900 | left column too short: Pipette/Kürzel behind the nav |
| 955×996 | two columns OK (left column ~ 520 px) |
| 800×996 | left column ~ 360 px: Pipette fits, Kürzel missing (height, see above) |
| 760×996 | left column ~ 320 px: Pipette (292 px) just fits |
| 700×996 | **breaks**: "Neu laden" wraps into 3 lines, "Tastatur wird erkannt…" cut off on the left, Pipette button clipped |

**Result:** the two-column Light layout needs ≈ **width ≥ 760 dp and height ≥ 960 dp**
(window height incl. toolbar + bottom nav). Below that, controls become unreachable —
no scrolling on the left (the left column has no ScrollView) and no scaling.

## Target size of the single-column variant (concept by smilez, 26.12.)

Single column, above the fold and visible without scrolling:

```
Keyboard preview  (full width, height ~ width / 2.56 — aspect of the LED geometry)
Tasten antippen, dann Farbe wählen        (light_caption)
Farbpalette  (6×2 swatches, 52 dp + 3 dp margin = 348 dp wide)
```

Recently mixed, mix own colour (hue bar + SV field), **then brightness and global hue**
(smilez 26.12.: "the brightness sliders move below colour mixing"), then the buttons —
all scrollable.

## Scaling / minimum size

- **Pointer target minimum:** WCAG 2.2, SC 2.5.8 "Target Size (Minimum)": **24×24 CSS px**
  for pointer input (mouse); Android/Material says 48 dp for fingers — here the mouse counts.
  Source: w3.org/WAI/WCAG22/Understanding/target-size-minimum.html (read 26.12.2026).
- Smallest area in the single-column design is a **key of the preview**:
  inner width 456 dp (480 − 2×12 margin) ÷ 16.4 world units = **27.8 px** at scale 1.
  At scale 0.875 that is 24.3 px → just above 24 px.
- Hence: **stage width 480 dp, minimum scale 0.875 → minimum window width 420 dp.**
  Colour swatches (52 dp → 45.5 px) and buttons (min 40 dp → 35 px) are above that.
- **Height:** "above the fold" = title (≈40) + keyboard (≈178 at 456 dp width) + caption
  (≈28) + palette heading (≈30) + palette (2×58 = 116) + margins (≈24) ≈ **416 dp**;
  plus toolbar (≈64) and bottom nav (≈84) → **minimum height ≈ 520 dp** (to be verified
  after the change).
- Only width is scaled: `s = min(1, window width / 480 dp)`, never below 0.875.
  Taller windows are not scaled up; too flat windows scroll.
- Manifest: `<layout android:minWidth="420dp" android:minHeight="520dp"/>` under
  `<activity>` (attributes confirmed in SDK 35: `minWidth/minHeight/defaultWidth/
  defaultHeight/gravity`). **Whether the freeform WM enforces the minimum on this ROM is
  not yet measured** — to be checked after the change with `am task resize` (try to set
  below 420×520, then read `dumpsys window`).

## What the resource-qualifier breakpoint can do

- `-w<N>dp` = available **width**, `-h<N>dp` = available **height** (of the window, not the
  screen). Order in the folder name: `layout-w760dp-h960dp`.
- Default `layout/` = **single column** (narrow); `layout-w760dp-h960dp/fragment_light.xml` =
  **two columns** (today). The system switches automatically, but costs an Activity
  rebuild (configuration change). `layout-land` is the wrong qualifier for freeform
  (orientation does not change while dragging).

## Measured after the change (build b744700, 26.12.2026)

- 700×996: single-column variant; keyboard preview (height from aspect, ~264 px at
  676 px width), caption and colour palette (6×2) fully visible.
- 420×560: scale 0.875; "above the fold" keyboard + caption + palette visible, the rest
  scrolls (scrollbar visible). Swatches ~45 px, buttons ~35 px, keys ~24 px (mouse).
- 300×400 (below the planned minimum): `am task resize` **accepts it** — the manifest
  values `<layout minWidth/minHeight>` are not enforced through this shell path. The app
  stays usable (scale stops at 0.875, rest scrolls), but the palette is no longer
  "above the fold". Whether **interactive dragging** honours the minimum is open
  (check by hand).
- Wide (≥ w760dp and h960dp) the system switches back to the two-column layout
  (`layout-w760dp-h960dp/`).
