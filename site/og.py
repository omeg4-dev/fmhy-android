# /// script
# requires-python = ">=3.11"
# dependencies = ["Pillow"]
# ///
"""One-off generator for site/static/og.png (1200x630 Open Graph card)."""

import contextlib
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
LOGO_PATH = ROOT / "app/src/main/res/drawable-nodpi/fmhy_logo_hero.png"
OUT_PATH = Path(__file__).resolve().parent / "static/og.png"

WIDTH, HEIGHT = 1200, 630
BG = (11, 11, 16)
TEXT = (236, 236, 243)
MUTED = (163, 163, 181)
ACCENT = (62, 224, 200)
TEAL = (20, 184, 166)
MAGENTA = (162, 28, 175)


def load_font(size: int, weight: int = 600) -> ImageFont.FreeTypeFont:
    inter = Path("/usr/share/fonts/inter/InterVariable.ttf")
    roboto = Path("/usr/share/fonts/TTF/Roboto-Bold.ttf")
    path = inter if inter.exists() else roboto
    font = ImageFont.truetype(str(path), size)
    if path == inter:
        with contextlib.suppress(Exception):
            font.set_variation_by_axes([32, weight])
    return font


def add_glow(base: Image.Image, box: tuple[int, int, int, int], color: tuple[int, int, int], alpha: int, blur: int) -> None:
    layer = Image.new("RGBA", base.size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(layer)
    draw.ellipse(box, fill=(*color, alpha))
    layer = layer.filter(ImageFilter.GaussianBlur(blur))
    base.alpha_composite(layer)


def main() -> None:
    canvas = Image.new("RGBA", (WIDTH, HEIGHT), (*BG, 255))

    # Teal glow left, magenta glow upper-right (matching hero direction)
    add_glow(canvas, (-80, 180, 480, 740), TEAL, alpha=110, blur=120)
    add_glow(canvas, (760, -120, 1320, 420), MAGENTA, alpha=95, blur=120)

    # Logo at 120px in top-left area
    logo = Image.open(LOGO_PATH).convert("RGBA").resize((120, 120), Image.Resampling.LANCZOS)
    pad_x, pad_y = 96, 96
    canvas.alpha_composite(logo, (pad_x, pad_y))

    draw = ImageDraw.Draw(canvas)
    title_font = load_font(64, weight=600)
    sub_font = load_font(36, weight=400)

    title_y = pad_y + 120 + 56
    draw.text((pad_x, title_y), "FMHY for Android", font=title_font, fill=(*TEXT, 255))

    sub_y = title_y + 88
    draw.text((pad_x, sub_y), "The whole FMHY wiki in your pocket.", font=sub_font, fill=(*MUTED, 255))

    # Subtle accent rule at bottom
    draw.rounded_rectangle((pad_x, HEIGHT - 84, pad_x + 72, HEIGHT - 78), radius=3, fill=(*ACCENT, 255))

    OUT_PATH.parent.mkdir(parents=True, exist_ok=True)
    canvas.convert("RGB").save(OUT_PATH, format="PNG", optimize=True)
    print(f"Wrote {OUT_PATH} ({WIDTH}x{HEIGHT})")


if __name__ == "__main__":
    main()
