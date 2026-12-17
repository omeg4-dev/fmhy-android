# /// script
# requires-python = ">=3.11"
# dependencies = ["Pillow", "fonttools[woff]"]
# ///
"""One-off generator for site/static/og.png (1200x630 Open Graph card)."""

from io import BytesIO
from pathlib import Path
from fontTools.ttLib import TTFont
from PIL import Image, ImageDraw, ImageFont

SITE_DIR = Path(__file__).resolve().parent
ROOT = SITE_DIR.parent
LOGO_PATH = ROOT / "app/src/main/res/drawable-nodpi/fmhy_logo_hero.png"
FONTS_DIR = SITE_DIR / "static/fonts"
OUT_PATH = SITE_DIR / "static/og.png"

WIDTH, HEIGHT = 1200, 630
INSET = 40
PAPER = (27, 25, 22)
RULE = (58, 52, 43)
INK = (236, 228, 212)
INK_2 = (184, 173, 153)
TEAL = (62, 224, 200)
MAGENTA = (198, 75, 255)


def load_font(filename: str, size: int) -> ImageFont.FreeTypeFont:
    font = TTFont(FONTS_DIR / filename)
    font.flavor = None
    buf = BytesIO()
    font.save(buf)
    buf.seek(0)
    return ImageFont.truetype(buf, size)


def main() -> None:
    canvas = Image.new("RGBA", (WIDTH, HEIGHT), (*PAPER, 255))

    logo = Image.open(LOGO_PATH).convert("RGBA").resize((96, 96), Image.Resampling.LANCZOS)
    pad_x, pad_y = 96, 92
    canvas.alpha_composite(logo, (pad_x, pad_y))

    draw = ImageDraw.Draw(canvas)
    draw.rectangle((INSET, INSET, WIDTH - 1 - INSET, HEIGHT - 1 - INSET), outline=RULE, width=1)

    title_font = load_font("newsreader-semibold-latin.woff2", 68)
    sub_font = load_font("newsreader-regular-latin.woff2", 34)

    title_y = pad_y + 96 + 56
    draw.text((pad_x, title_y), "FMHY for Android", font=title_font, fill=(*INK, 255))

    sub_y = title_y + 92
    draw.text(
        (pad_x, sub_y),
        "All of FMHY, offline and searchable on your phone.",
        font=sub_font,
        fill=(*INK_2, 255),
    )

    mark_y = HEIGHT - 1 - INSET - 52
    draw.rectangle((pad_x, mark_y, pad_x + 27, mark_y + 1), fill=(*TEAL, 255))
    draw.rectangle((pad_x + 28, mark_y, pad_x + 55, mark_y + 1), fill=(*MAGENTA, 255))

    OUT_PATH.parent.mkdir(parents=True, exist_ok=True)
    canvas.convert("RGB").save(OUT_PATH, format="PNG", optimize=True)
    print(f"Wrote {OUT_PATH} ({WIDTH}x{HEIGHT}, {OUT_PATH.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
