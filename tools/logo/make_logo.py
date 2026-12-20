#!/usr/bin/env python3
"""Generate the Pi 500+ Keyboard LED app icon (trademark-free).

Design: a neutral stylised glowing RGB keycap above a white glowing keyboard
with RGB ambient light on a dark #0D0E12 background. No brand logos.
Renders 1024x1024 PNG via cairosvg.
"""
from pathlib import Path
import cairosvg

OUT = Path(__file__).resolve().parent

# ---------------------------------------------------------------- keyboard ----
KB_W = 760.0
KB_X0 = (1024 - KB_W) / 2
KB_Y0 = 610.0
KEY_H = 46.0
GAP = 7.0
ROW_GAP = 10.0

rows = [
    (0.72, [1] + [1] * 13 + [1]),                               # function row
    (1.0, [1] * 13 + [2.0]),                                   # number row + backspace
    (1.0, [1.5] + [1] * 12 + [1.5]),                           # tab row
    (1.0, [1.75] + [1] * 11 + [2.25]),                         # caps row + enter
    (1.0, [1.25] + [1] * 11 + [2.75]),                         # shift row
    (1.0, [1.25, 1.25, 1.25] + [6.25] + [1.25, 1.25, 1.25]),   # space bar row
]

keys = []
y = KB_Y0
for k_scale, widths in rows:
    h = KEY_H * k_scale
    units = sum(widths)
    unit = (KB_W - (len(widths) - 1) * GAP) / units
    x = KB_X0
    for w in widths:
        kw = w * unit
        keys.append((x, y, kw, h))
        x += kw + GAP
    y += h + ROW_GAP

keys_svg = "\n".join(
    f'<rect x="{x:.1f}" y="{yy:.1f}" width="{w:.1f}" height="{h:.1f}" rx="9" ry="9"/>'
    for (x, yy, w, h) in keys
)

# ---------------------------------------------------------------- keycap ------
KEY_TOP = (386.0, 168.0, 252.0, 252.0)      # x, y, w, h
KEY_INNER = (420.0, 202.0, 184.0, 184.0)    # inner top face outline

svg = f'''<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="1024" viewBox="0 0 1024 1024">
  <defs>
    <linearGradient id="bg" x1="0" y1="0" x2="0" y2="1">
      <stop offset="0" stop-color="#13141c"/>
      <stop offset="1" stop-color="#0d0e12"/>
    </linearGradient>
    <radialGradient id="vignette" cx="0.5" cy="0.42" r="0.68">
      <stop offset="0" stop-color="#232434" stop-opacity="0.85"/>
      <stop offset="1" stop-color="#0d0e12" stop-opacity="0"/>
    </radialGradient>
    <linearGradient id="rgb" x1="0" y1="0" x2="1" y2="1">
      <stop offset="0.00" stop-color="#ff2d55"/>
      <stop offset="0.16" stop-color="#ff8a1f"/>
      <stop offset="0.32" stop-color="#ffe600"/>
      <stop offset="0.48" stop-color="#38e56f"/>
      <stop offset="0.64" stop-color="#1fe6ff"/>
      <stop offset="0.80" stop-color="#4f6bff"/>
      <stop offset="1.00" stop-color="#c33cff"/>
    </linearGradient>
    <linearGradient id="rgb2" x1="1" y1="0" x2="0" y2="1">
      <stop offset="0.00" stop-color="#ff2d55"/>
      <stop offset="0.33" stop-color="#ffe600"/>
      <stop offset="0.66" stop-color="#1fe6ff"/>
      <stop offset="1.00" stop-color="#c33cff"/>
    </linearGradient>
    <linearGradient id="key" x1="0" y1="0" x2="0" y2="1">
      <stop offset="0" stop-color="#ffffff"/>
      <stop offset="1" stop-color="#dfe3ee"/>
    </linearGradient>
    <linearGradient id="skirt" x1="0" y1="0" x2="0" y2="1">
      <stop offset="0" stop-color="#1d1f29"/>
      <stop offset="1" stop-color="#12131a"/>
    </linearGradient>
    <radialGradient id="spillRed"><stop offset="0" stop-color="#ff2d55" stop-opacity="0.95"/><stop offset="1" stop-color="#ff2d55" stop-opacity="0"/></radialGradient>
    <radialGradient id="spillYellow"><stop offset="0" stop-color="#ffe600" stop-opacity="0.95"/><stop offset="1" stop-color="#ffe600" stop-opacity="0"/></radialGradient>
    <radialGradient id="spillCyan"><stop offset="0" stop-color="#1fe6ff" stop-opacity="0.95"/><stop offset="1" stop-color="#1fe6ff" stop-opacity="0"/></radialGradient>
    <radialGradient id="spillGreen"><stop offset="0" stop-color="#38e56f" stop-opacity="0.95"/><stop offset="1" stop-color="#38e56f" stop-opacity="0"/></radialGradient>
    <radialGradient id="spillViolet"><stop offset="0" stop-color="#c33cff" stop-opacity="0.95"/><stop offset="1" stop-color="#c33cff" stop-opacity="0"/></radialGradient>
    <filter id="glowLogo" x="-50%" y="-50%" width="200%" height="200%">
      <feGaussianBlur stdDeviation="22" result="b1"/>
      <feGaussianBlur in="SourceGraphic" stdDeviation="8" result="b2"/>
      <feMerge>
        <feMergeNode in="b1"/><feMergeNode in="b1"/><feMergeNode in="b2"/><feMergeNode in="SourceGraphic"/>
      </feMerge>
    </filter>
    <filter id="glowKey" x="-30%" y="-60%" width="160%" height="220%">
      <feGaussianBlur stdDeviation="9" result="b"/>
      <feMerge><feMergeNode in="b"/><feMergeNode in="SourceGraphic"/></feMerge>
    </filter>
    <filter id="rgbSpill" x="-60%" y="-120%" width="220%" height="340%">
      <feGaussianBlur stdDeviation="38"/>
    </filter>
    <filter id="rgbSpillSmall" x="-60%" y="-120%" width="220%" height="340%">
      <feGaussianBlur stdDeviation="18"/>
    </filter>
  </defs>

  <!-- background (adaptive background layer colour is #0D0E12) -->
  <rect x="0" y="0" width="1024" height="1024" rx="230" ry="230" fill="url(#bg)"/>
  <rect x="0" y="0" width="1024" height="1024" rx="230" ry="230" fill="url(#vignette)"/>

  <!-- ambient RGB spill -->
  <g filter="url(#rgbSpill)" opacity="0.55">
    <circle cx="300" cy="330" r="170" fill="url(#spillRed)"/>
    <circle cx="512" cy="260" r="170" fill="url(#spillYellow)"/>
    <circle cx="724" cy="330" r="170" fill="url(#spillCyan)"/>
    <circle cx="390" cy="510" r="160" fill="url(#spillGreen)"/>
    <circle cx="636" cy="510" r="160" fill="url(#spillViolet)"/>
    <ellipse cx="512" cy="790" rx="420" ry="80" fill="url(#spillCyan)"/>
  </g>

  <!-- keycap: glowing RGB top face with skirt -->
  <polygon points="386,390 638,390 682,470 342,470" fill="url(#skirt)"/>
  <polygon points="386,390 638,390 682,470 342,470" fill="none" stroke="url(#rgb)" stroke-width="5" opacity="0.65"
           filter="url(#glowKey)"/>
  <g filter="url(#glowLogo)">
    <rect x="{KEY_TOP[0]}" y="{KEY_TOP[1]}" width="{KEY_TOP[2]}" height="{KEY_TOP[3]}" rx="52" ry="52" fill="url(#rgb)"/>
  </g>
  <rect x="{KEY_TOP[0]}" y="{KEY_TOP[1]}" width="{KEY_TOP[2]}" height="{KEY_TOP[3]}" rx="52" ry="52" fill="url(#rgb)" opacity="0.95"/>
  <rect x="{KEY_INNER[0]}" y="{KEY_INNER[1]}" width="{KEY_INNER[2]}" height="{KEY_INNER[3]}" rx="34" ry="34"
        fill="none" stroke="#ffffff" stroke-opacity="0.55" stroke-width="7"/>
  <rect x="424" y="206" width="120" height="26" rx="13" fill="#ffffff" opacity="0.28"/>

  <!-- keyboard RGB spill -->
  <g filter="url(#rgbSpillSmall)" opacity="0.9" fill="url(#rgb2)">
    {keys_svg}
  </g>

  <!-- white glowing keyboard -->
  <g filter="url(#glowKey)" fill="url(#key)">
    {keys_svg}
  </g>

  <!-- RGB rim-light line on the keyboard top edge -->
  <rect x="{KB_X0 - 10:.0f}" y="{KB_Y0 - 22:.0f}" width="{KB_W + 20:.0f}" height="10" rx="5" fill="url(#rgb)" filter="url(#glowKey)" opacity="0.9"/>
</svg>
'''

(OUT / "logo.svg").write_text(svg)
cairosvg.svg2png(bytestring=svg.encode(), write_to=str(OUT / "logo-1024.png"),
                 output_width=1024, output_height=1024)
print("wrote", OUT / "logo-1024.png")
