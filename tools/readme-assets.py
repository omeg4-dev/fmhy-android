#!/usr/bin/env python3
"""README artwork: the button set and the screenshot gallery in .github/readme/.

Buttons are SVG with the text converted to outlines (Roboto), so they look the same on every system.
The gallery is composed from the store frames in fastlane/.../phoneScreenshots (run store-frames.py first).

Usage: uv run --with fonttools --with pillow tools/readme-assets.py
"""
from pathlib import Path

from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.ttLib import TTFont
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / ".github" / "readme"
SHOTS = ROOT / "fastlane/metadata/android/en-US/images/phoneScreenshots"
LOGO = ROOT / "app/src/main/res/drawable-nodpi/fmhy_logo_hero.png"
BOLD = TTFont("/usr/share/fonts/TTF/Roboto-Bold.ttf")
MEDIUM = TTFont("/usr/share/fonts/TTF/Roboto-Medium.ttf")

# Button geometry (viewBox units; shown at height 52 in the README)
W, H, R = 236, 60, 14
TILE = 40
TEXT_X = 64

# FMHY logo colours: cyan → violet → pink
BORDER = ("#5ad8ec", "#8d6cf2", "#ec6ad8")


def text_path(font: TTFont, text: str, size: float, x: float, y: float, spacing: float = 0.0) -> tuple[str, float]:
    """SVG path data for text with its baseline at y; returns (d, advance width)."""
    glyphs = font.getGlyphSet()
    cmap = font.getBestCmap()
    scale = size / font["head"].unitsPerEm
    pen = SVGPathPen(glyphs)
    cx = x
    for ch in text:
        name = cmap.get(ord(ch), ".notdef")
        glyph = glyphs[name]
        glyph.draw(TransformPen(pen, (scale, 0, 0, -scale, cx, y)))
        cx += glyph.width * scale + spacing
    return pen.getCommands(), cx - x - spacing


def logo_tile() -> str:
    """The FMHY logo as vectors: white play triangle with a cyan-to-pink glow on a black tile."""
    y = (H - TILE) / 2
    tri = "M15 11.5 30 20 15 28.5Z"
    return (f'<rect x="10" y="{y}" width="{TILE}" height="{TILE}" rx="11" fill="#000"/>'
            f'<g transform="translate(10 {y})">'
            f'<path d="{tri}" fill="none" stroke="url(#glow)" stroke-width="3.2" stroke-linejoin="round" filter="url(#blur)"/>'
            f'<path d="{tri}" fill="#fff" stroke="url(#glow)" stroke-width="1.1" stroke-linejoin="round"/></g>')


def icon_tile(fill: str, icon: str) -> str:
    y = (H - TILE) / 2
    return (f'<rect x="10" y="{y}" width="{TILE}" height="{TILE}" rx="11" fill="{fill}"/>'
            f'<g transform="translate(10 {y})">{icon}</g>')


# Icons drawn on a 40x40 tile
ICON_DOWNLOAD = ('<path d="M20 10v14m0 0-6-6m6 6 6-6M12 29h16" fill="none" stroke="#fff" '
                 'stroke-width="3" stroke-linecap="round" stroke-linejoin="round"/>')
ICON_COFFEE = ('<path d="M11 15h15v8a6 6 0 0 1-6 6h-3a6 6 0 0 1-6-6z" fill="#1a1a1a"/>'
               '<path d="M26 17h2a3 3 0 0 1 0 6h-2" fill="none" stroke="#1a1a1a" stroke-width="2.4"/>'
               '<path d="M15 9.5c0 1.5 1.5 1.5 1.5 3M20 9.5c0 1.5 1.5 1.5 1.5 3" fill="none" stroke="#1a1a1a" '
               'stroke-width="1.8" stroke-linecap="round"/>')
ICON_HEART = ('<path d="M20 29s-9-5.4-9-11.5A4.6 4.6 0 0 1 20 15a4.6 4.6 0 0 1 9 2.5C29 23.6 20 29 20 29z" '
              'fill="#fff"/>')


def button(name: str, over: str, label: str, tile: str, border=BORDER) -> None:
    over_d, _ = text_path(MEDIUM, over.upper(), 10, TEXT_X, 25.5, spacing=1.1)
    label_d, label_w = text_path(BOLD, label, 19, TEXT_X, 45)
    width = max(W, int(TEXT_X + label_w + 22))
    svg = f'''<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{H}" viewBox="0 0 {width} {H}" role="img" aria-label="{over} {label}">
  <defs>
    <linearGradient id="bg" x1="0" y1="0" x2="1" y2="1">
      <stop offset="0" stop-color="#18152a"/><stop offset="1" stop-color="#221735"/>
    </linearGradient>
    <linearGradient id="edge" x1="0" y1="0" x2="1" y2="0">
      <stop offset="0" stop-color="{border[0]}"/><stop offset=".5" stop-color="{border[1]}"/><stop offset="1" stop-color="{border[2]}"/>
    </linearGradient>
    <linearGradient id="glow" x1="0" y1="1" x2="1" y2="0">
      <stop offset="0" stop-color="#38e1ff"/><stop offset="1" stop-color="#ff3df2"/>
    </linearGradient>
    <filter id="blur" x="-50%" y="-50%" width="200%" height="200%"><feGaussianBlur stdDeviation="1.4"/></filter>
    <linearGradient id="tile" x1="0" y1="0" x2="1" y2="1">
      <stop offset="0" stop-color="#2fb8d6"/><stop offset=".55" stop-color="#7a5af0"/><stop offset="1" stop-color="#e055c8"/>
    </linearGradient>
  </defs>
  <rect x="1" y="1" width="{width - 2}" height="{H - 2}" rx="{R}" fill="url(#bg)" stroke="url(#edge)" stroke-width="2"/>
  {tile}
  <path d="{over_d}" fill="#b8b0dc"/>
  <path d="{label_d}" fill="#ffffff"/>
</svg>
'''
    (OUT / f"{name}.svg").write_text(svg)


def rounded(img: Image.Image, r: int) -> Image.Image:
    mask = Image.new("L", img.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, img.width - 1, img.height - 1), r, fill=255)
    out = img.convert("RGBA")
    out.putalpha(mask)
    return out


def gallery() -> None:
    """8 frames, 4 per row, equal gaps, rounded corners, transparent background (fits light and dark)."""
    frames = [Image.open(SHOTS / f"{i}.png").convert("RGB") for i in range(1, 9)]
    fw, gap, radius = 420, 28, 30
    fh = round(frames[0].height * fw / frames[0].width)
    cols, rows = 4, 2
    canvas = Image.new("RGBA", (cols * fw + (cols - 1) * gap, rows * fh + (rows - 1) * gap), (0, 0, 0, 0))
    for i, f in enumerate(frames):
        tile = rounded(f.resize((fw, fh), Image.LANCZOS), radius)
        canvas.alpha_composite(tile, ((i % cols) * (fw + gap), (i // cols) * (fh + gap)))
    canvas.save(OUT / "gallery.png", optimize=True)


OUT.mkdir(parents=True, exist_ok=True)
button("download", "Download the", "Android APK", icon_tile("url(#tile)", ICON_DOWNLOAD))
button("fmhy", "Featured on", "FMHY", logo_tile())
button("coffee", "Buy me a", "Coffee", icon_tile("#ffdd00", ICON_COFFEE))
button("kofi", "Support me on", "Ko-fi", icon_tile("#ff5e5b", ICON_HEART))
gallery()
for p in sorted(OUT.iterdir()):
    print(f"{p.relative_to(ROOT)}  {p.stat().st_size // 1024} KB")
