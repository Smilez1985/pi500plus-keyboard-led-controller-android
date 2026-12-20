#!/usr/bin/env python3
"""Derive Android launcher icons (legacy mipmaps + adaptive foreground) from logo.svg."""
import re
from pathlib import Path
import cairosvg
from PIL import Image

BASE = Path(__file__).resolve().parent
SVG = (BASE / "logo.svg").read_text()

# --- foreground for adaptive icon: transparent, content inside the safe zone ---
inner = SVG.split("</defs>", 1)[1].rsplit("</svg>", 1)[0]
inner = re.sub(r'<rect x="0" y="0" width="1024" height="1024" rx="230" ry="230"[^>]*/>\s*', '', inner)
defs = "<defs>" + SVG.split("<defs>", 1)[1].split("</defs>", 1)[0] + "</defs>"
fg_svg = ('<svg xmlns="http://www.w3.org/2000/svg" width="432" height="432" viewBox="0 0 432 432">'
          + defs
          + '<g transform="translate(32,32) scale(0.36)">' + inner + "</g></svg>")
cairosvg.svg2png(bytestring=fg_svg.encode(), write_to=str(BASE / "ic_launcher_foreground.png"),
                 output_width=432, output_height=432)

# --- legacy icons ---
src = Image.open(BASE / "logo-1024.png").convert("RGBA")
for d, px in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):
    out = BASE / f"mipmap-{d}"
    out.mkdir(exist_ok=True)
    src.resize((px, px), Image.LANCZOS).save(out / "ic_launcher.png")
    src.resize((px, px), Image.LANCZOS).save(out / "ic_launcher_round.png")
print("icons written")
