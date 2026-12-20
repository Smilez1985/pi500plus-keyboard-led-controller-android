#!/usr/bin/env python3
"""Generate the Pi 500+ Keyboard LED app icon.

Design: mirrored Raspberry Pi logo in glowing RGB colours above a white glowing
keyboard that also spills RGB light.  Renders 1024x1024 PNG via cairosvg.
"""
import re
import sys
import cairosvg
from pathlib import Path

OUT = Path(__file__).resolve().parent
logo_svg = (Path(__file__).resolve().parent / "raspberrypi.svg").read_text()
m = re.search(r'<path d="([^"]+)"', logo_svg)
PATH = m.group(1)

# ---------------------------------------------------------------- keyboard ----
KB_W = 760.0
KB_X0 = (1024 - KB_W) / 2
KB_Y0 = 610.0
KEY_H = 46.0
GAP = 7.0
ROW_GAP = 10.0

# width units per key: 1.0 = one unit key. ISO-ish rows.
rows = [
    (0.72, [1] + [1] * 13 + [1]),                      # function row
    (1.0, [1] * 13 + [2.0]),                          # number row + backspace
    (1.0, [1.5] + [1] * 12 + [1.5]),                  # tab row
    (1.0, [1.75] + [1] * 11 + [2.25]),                # caps row + enter
    (1.0, [1.25] + [1] * 11 + [2.75]),                # shift row
    (1.0, [1.25, 1.25, 1.25] + [6.25] + [1.25, 1.25, 1.25]),  # space bar row
]

keys = []
y = KB_Y0
for k_scale, widths in rows:
    h = KEY_H * k_scale
    units = sum(widths)
    unit = (KB_W - (len(widths) - 1) * GAP) / units
    x = KB_X0
    for w in widths:
        kw = w * unit if w == max(widths) else w * unit
        keys.append((x, y, kw, h))
        x += kw + GAP
    y += h + ROW_GAP

keys_svg = "\n".join(
    f'<rect x="{x:.1f}" y="{yy:.1f}" width="{w:.1f}" height="{h:.1f}" rx="9" ry="9"/>'
    for (x, yy, w, h) in keys
)
kb_bottom = y - ROW_GAP
kb_center_x = 512
kb_center_y = (KB_Y0 + kb_bottom) / 2

# ---------------------------------------------------------------- svg ---------
svg = f'''<svg xmlns="http://www.w3.org/2000/svg" width="1024" height="1024" viewBox="0 0 1024 1024">
  <defs>
    <linearGradient id="bg" x1="0" y1="0" x2="0" y2="1">
      <stop offset="0" stop-color="#191a22"/>
      <stop offset="1" stop-color="#07070b"/>
    </linearGradient>
    <radialGradient id="vignette" cx="0.5" cy="0.45" r="0.65">
      <stop offset="0" stop-color="#2b2c38" stop-opacity="0.9"/>
      <stop offset="1" stop-color="#000000" stop-opacity="0"/>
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
    <filter id="glowLogo" x="-40%" y="-40%" width="180%" height="180%">
      <feGaussianBlur stdDeviation="18" result="b1"/>
      <feGaussianBlur in="SourceGraphic" stdDeviation="6" result="b2"/>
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
    <radialGradient id="spillRed"><stop offset="0" stop-color="#ff2d55" stop-opacity="0.95"/><stop offset="1" stop-color="#ff2d55" stop-opacity="0"/></radialGradient>
    <radialGradient id="spillYellow"><stop offset="0" stop-color="#ffe600" stop-opacity="0.95"/><stop offset="1" stop-color="#ffe600" stop-opacity="0"/></radialGradient>
    <radialGradient id="spillCyan"><stop offset="0" stop-color="#1fe6ff" stop-opacity="0.95"/><stop offset="1" stop-color="#1fe6ff" stop-opacity="0"/></radialGradient>
    <radialGradient id="spillGreen"><stop offset="0" stop-color="#38e56f" stop-opacity="0.95"/><stop offset="1" stop-color="#38e56f" stop-opacity="0"/></radialGradient>
    <radialGradient id="spillViolet"><stop offset="0" stop-color="#c33cff" stop-opacity="0.95"/><stop offset="1" stop-color="#c33cff" stop-opacity="0"/></radialGradient>
  </defs>

  <!-- background -->
  <rect x="0" y="0" width="1024" height="1024" rx="230" ry="230" fill="url(#bg)"/>
  <rect x="0" y="0" width="1024" height="1024" rx="230" ry="230" fill="url(#vignette)"/>

  <!-- ambient RGB spill behind the logo and keyboard -->
  <g filter="url(#rgbSpill)" opacity="0.55">
    <circle cx="300" cy="330" r="170" fill="url(#spillRed)"/>
    <circle cx="512" cy="260" r="170" fill="url(#spillYellow)"/>
    <circle cx="724" cy="330" r="170" fill="url(#spillCyan)"/>
    <circle cx="390" cy="510" r="160" fill="url(#spillGreen)"/>
    <circle cx="636" cy="510" r="160" fill="url(#spillViolet)"/>
    <ellipse cx="512" cy="790" rx="420" ry="80" fill="url(#spillCyan)"/>
  </g>

  <!-- mirrored Raspberry Pi logo, glowing RGB -->
  <g filter="url(#glowLogo)" transform="translate(308,108) scale(17) translate(24,0) scale(-1,1)">
    <path d="{PATH}" fill="url(#rgb)"/>
  </g>
  <!-- crisp top layer for definition -->
  <g transform="translate(308,108) scale(17) translate(24,0) scale(-1,1)">
    <path d="{PATH}" fill="url(#rgb)" opacity="0.95"/>
  </g>

  <!-- keyboard RGB spill (coloured, blurred) -->
  <g filter="url(#rgbSpillSmall)" opacity="0.9" fill="url(#rgb2)">
    {keys_svg}
  </g>

  <!-- white glowing keyboard -->
  <g filter="url(#glowKey)" fill="url(#key)">
    {keys_svg}
  </g>

  <!-- subtle RGB rim-light lines on the keyboard top edge -->
  <rect x="{KB_X0 - 10:.0f}" y="{KB_Y0 - 22:.0f}" width="{KB_W + 20:.0f}" height="10" rx="5" fill="url(#rgb)" filter="url(#glowKey)" opacity="0.9"/>
</svg>
'''

(OUT / "logo.svg").write_text(svg)
cairosvg.svg2png(bytestring=svg.encode(), write_to=str(OUT / "logo-1024.png"),
                 output_width=1024, output_height=1024)
print("wrote", OUT / "logo-1024.png")
