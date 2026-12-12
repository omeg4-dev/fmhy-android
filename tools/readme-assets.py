#!/usr/bin/env python3
"""README artwork: the button set and the screenshot gallery in .github/readme/.

Buttons are SVG with the text converted to outlines (Roboto), so they look the same on every system.
The screenshot tiles are made from the store frames in fastlane/.../phoneScreenshots (run store-frames.py first).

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
H, R = 60, 14
BTN_W = 268  # every button the same width
PAD_X, PAD_TOP, PAD_BOTTOM = 8, 3, 13  # room for the shadow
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


def icon_tile(fill: str, icon: str) -> str:
    y = (H - TILE) / 2
    return (f'<rect x="10" y="{y}" width="{TILE}" height="{TILE}" rx="11" fill="{fill}"/>'
            f'<g transform="translate(10 {y})">{icon}</g>')


# The FMHY logo, rebuilt from tools/make_icons.py on its 108x108 viewport: black disc, white triangle,
# cyan glow on the left edge (#00E5FF, peak alpha .75) and a #E040FB -> #7C4DFF glow on the upper edge (.8).
P_TOP, P_BOT, P_RIGHT = (42.5, 34.0), (42.5, 74.0), (77.1, 54.0)
CYAN, MAGENTA, PURPLE = "#00E5FF", "#E040FB", "#7C4DFF"
GLOW_DEFS = f'''
    <filter id="gc" x="-50%" y="-50%" width="200%" height="200%"><feGaussianBlur stdDeviation="3"/>
      <feComponentTransfer><feFuncA type="linear" slope="1.7"/></feComponentTransfer></filter>
    <filter id="gm" x="-50%" y="-50%" width="200%" height="200%"><feGaussianBlur stdDeviation="3"/>
      <feComponentTransfer><feFuncA type="linear" slope="1.8"/></feComponentTransfer></filter>
    <linearGradient id="edge2" gradientUnits="userSpaceOnUse" x1="{P_TOP[0]}" y1="{P_TOP[1]}" x2="{P_RIGHT[0]}" y2="{P_RIGHT[1]}">
      <stop offset="0" stop-color="{MAGENTA}"/><stop offset="1" stop-color="{PURPLE}"/></linearGradient>
    <linearGradient id="edge3" x1="0" y1="0" x2="1" y2="0">
      <stop offset="0" stop-color="{MAGENTA}"/><stop offset="1" stop-color="{PURPLE}"/></linearGradient>'''


def _pts(points) -> str:
    return " ".join(f"{x:.2f},{y:.2f}" for x, y in points)


def logo_glyph() -> str:
    import math
    dx, dy = P_RIGHT[0] - P_TOP[0], P_RIGHT[1] - P_TOP[1]
    n = math.hypot(dx, dy)
    ux, uy, nx, ny = dx / n, dy / n, dy / n, -dx / n
    a = (P_TOP[0] - ux, P_TOP[1] - uy)
    b = (P_RIGHT[0] + ux, P_RIGHT[1] + uy)
    strip = [(a[0] - nx * .5, a[1] - ny * .5), (a[0] + nx * 3, a[1] + ny * 3),
             (b[0] + nx * 3, b[1] + ny * 3), (b[0] - nx * .5, b[1] - ny * .5)]
    return (f'<rect x="{P_TOP[0] - 3}" y="{P_TOP[1] - 1}" width="3.5" height="{P_BOT[1] - P_TOP[1] + 2}" '
            f'fill="{CYAN}" filter="url(#gc)"/>'
            f'<polygon points="{_pts(strip)}" fill="url(#edge2)" filter="url(#gm)"/>'
            f'<polygon points="{_pts([P_TOP, P_BOT, P_RIGHT])}" fill="#fff"/>')


# Download arrow in the same style and footprint as the triangle (about 36 x 42 on the 108 viewport)
ARROW = ('<path d="M49 33h10a1 1 0 0 1 1 1v16h9.5a1 1 0 0 1 .7 1.7L54.7 66.3a1 1 0 0 1-1.4 0L37.8 51.7'
         'a1 1 0 0 1 .7-1.7H48V34a1 1 0 0 1 1-1zM37 70h34a2.5 2.5 0 0 1 0 5H37a2.5 2.5 0 0 1 0-5z"/>')


def arrow_glyph() -> str:
    # Same light as the logo: cyan from the left, magenta -> purple from the upper right
    return (f'<g transform="translate(-3 0)" fill="{CYAN}" filter="url(#gc)" opacity=".9">{ARROW}</g>'
            f'<g transform="translate(1.5 -2.6)" fill="url(#edge3)" filter="url(#gm)" opacity=".9">{ARROW}</g>'
            f'<g fill="#fff">{ARROW}</g>')


def disc_tile(glyph: str) -> str:
    y = (H - TILE) / 2
    k = TILE / 108
    return (f'<circle cx="{10 + TILE / 2}" cy="{y + TILE / 2}" r="{TILE / 2}" fill="#000"/>'
            # the hero logo draws the triangle ~12 % larger than the launcher viewport does
            f'<g transform="translate(10 {y}) scale({k:.5f}) translate(54 53) scale(1.12) translate(-54 -54)">'
            f'{glyph}</g>')


# Icons drawn on a 40x40 tile
ICON_DOWNLOAD = ('<path d="M20 10v14m0 0-6-6m6 6 6-6M12 29h16" fill="none" stroke="#fff" '
                 'stroke-width="3" stroke-linecap="round" stroke-linejoin="round"/>')
ICON_PLAY = ('<path d="M16 12.5 28.5 20 16 27.5Z" fill="#fff" stroke="#fff" stroke-width="2.2" '
             'stroke-linejoin="round"/>')
ICON_COFFEE = ('<path d="M11 15h15v8a6 6 0 0 1-6 6h-3a6 6 0 0 1-6-6z" fill="#1a1a1a"/>'
               '<path d="M26 17h2a3 3 0 0 1 0 6h-2" fill="none" stroke="#1a1a1a" stroke-width="2.4"/>'
               '<path d="M15 9.5c0 1.5 1.5 1.5 1.5 3M20 9.5c0 1.5 1.5 1.5 1.5 3" fill="none" stroke="#1a1a1a" '
               'stroke-width="1.8" stroke-linecap="round"/>')
ICON_HEART = ('<path d="M20 29s-9-5.4-9-11.5A4.6 4.6 0 0 1 20 15a4.6 4.6 0 0 1 9 2.5C29 23.6 20 29 20 29z" '
              'fill="#fff"/>')


def button(name: str, over: str, label: str, tile: str, border=BORDER) -> None:
    """A raised call-to-action: lighter top, inner highlight, coloured shadow, arrow at the right end.
    The canvas has room around the button for the shadow (PAD_X / PAD_TOP / PAD_BOTTOM)."""
    over_d, _ = text_path(MEDIUM, over.upper(), 10, TEXT_X, 25.5, spacing=1.1)
    label_d, _ = text_path(BOLD, label, 19, TEXT_X, 45)
    cw, ch = BTN_W + 2 * PAD_X, H + PAD_TOP + PAD_BOTTOM
    ax, ay = BTN_W - 32, H / 2
    svg = f'''<svg xmlns="http://www.w3.org/2000/svg" width="{cw}" height="{ch}" viewBox="0 0 {cw} {ch}" role="img" aria-label="{over} {label}">
  <defs>
    <linearGradient id="bg" x1="0" y1="0" x2="0" y2="1">
      <stop offset="0" stop-color="#2c2448"/><stop offset=".55" stop-color="#1d1733"/><stop offset="1" stop-color="#171229"/>
    </linearGradient>
    <linearGradient id="edge" x1="0" y1="0" x2="1" y2="0">
      <stop offset="0" stop-color="{border[0]}"/><stop offset=".5" stop-color="{border[1]}"/><stop offset="1" stop-color="{border[2]}"/>
    </linearGradient>
    <linearGradient id="shine" x1="0" y1="0" x2="0" y2="1">
      <stop offset="0" stop-color="#fff" stop-opacity=".13"/><stop offset=".65" stop-color="#fff" stop-opacity="0"/>
    </linearGradient>
    <filter id="lift" x="-10%" y="-20%" width="120%" height="160%">
      <feDropShadow dx="0" dy="5" stdDeviation="4.5" flood-color="#7c4dff" flood-opacity=".45"/>
    </filter>
{GLOW_DEFS}
  </defs>
  <g transform="translate({PAD_X} {PAD_TOP})">
    <rect x="1" y="1" width="{BTN_W - 2}" height="{H - 2}" rx="{R}" fill="url(#bg)" filter="url(#lift)"/>
    <rect x="2" y="2" width="{BTN_W - 4}" height="{H - 4}" rx="{R - 1}" fill="url(#shine)"/>
    <rect x="1" y="1" width="{BTN_W - 2}" height="{H - 2}" rx="{R}" fill="none" stroke="url(#edge)" stroke-width="2"/>
    {tile}
    <path d="{over_d}" fill="#bdb5e2"/>
    <path d="{label_d}" fill="#ffffff"/>
    <circle cx="{ax}" cy="{ay}" r="14" fill="#ffffff" fill-opacity=".09" stroke="#ffffff" stroke-opacity=".22"/>
    <path d="M{ax - 5.5} {ay}h11m-4.5-4.5 4.5 4.5-4.5 4.5" fill="none" stroke="#fff" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/>
  </g>
</svg>
'''
    (OUT / f"{name}.svg").write_text(svg)


def rounded(img: Image.Image, r: int) -> Image.Image:
    mask = Image.new("L", img.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, img.width - 1, img.height - 1), r, fill=255)
    out = img.convert("RGBA")
    out.putalpha(mask)
    return out


def screenshots() -> None:
    """One file per store frame: rounded corners and a transparent margin, so tiles placed side by side
    (no whitespace between the tags) get even gaps in light and dark mode."""
    fw, margin, radius = 420, 14, 30
    for old in OUT.glob("gallery.*"):
        old.unlink()
    for i in range(1, 9):
        f = Image.open(SHOTS / f"{i}.png").convert("RGB")
        fh = round(f.height * fw / f.width)
        tile = rounded(f.resize((fw, fh), Image.LANCZOS), radius)
        canvas = Image.new("RGBA", (fw + 2 * margin, fh + 2 * margin), (0, 0, 0, 0))
        canvas.alpha_composite(tile, (margin, margin))
        canvas.save(OUT / f"screenshot-{i}.png", optimize=True)


OUT.mkdir(parents=True, exist_ok=True)
button("download", "Latest release", "Download APK", disc_tile(arrow_glyph()))
button("fmhy", "Featured on FMHY", "View listing", disc_tile(logo_glyph()))
button("coffee", "Support on", "Buy Me a Coffee", icon_tile("#ffdd00", ICON_COFFEE))
button("kofi", "Support on", "Ko-fi", icon_tile("#ff5e5b", ICON_HEART))
screenshots()
for p in sorted(OUT.iterdir()):
    print(f"{p.relative_to(ROOT)}  {p.stat().st_size // 1024} KB")
