#!/usr/bin/env python3
"""Generate docs/screenshots/og.png for FixWhatsAppDate."""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "docs" / "screenshots" / "og.png"

FONT_REGULAR = "/system/fonts/Roboto-Regular.ttf"
FONT_VARIABLE = "/system/fonts/RobotoFlex-Regular.ttf"

W, H = 1200, 630
SCALE = 2

BG_TOP = (10, 10, 18)
BG_BOTTOM = (18, 18, 30)
DOT_COLOR = (27, 27, 42)
TITLE_COLOR = (244, 242, 255)
SUBTITLE_COLOR = (154, 150, 176)
LAVENDER = (180, 190, 254)


def load_font(size, weight):
    try:
        font = ImageFont.truetype(FONT_VARIABLE, size)
        font.set_variation_by_name(weight)
        return font
    except Exception:
        try:
            return ImageFont.truetype(FONT_REGULAR, size)
        except Exception:
            return ImageFont.load_default()


def draw_background(draw, w, h):
    for y in range(h):
        t = y / max(1, h - 1)
        color = tuple(int(BG_TOP[i] + (BG_BOTTOM[i] - BG_TOP[i]) * t) for i in range(3))
        draw.line([(0, y), (w, y)], fill=color)

    spacing = 64 * SCALE
    radius = 2 * SCALE
    for y in range(spacing // 2, h, spacing):
        for x in range(spacing // 2, w, spacing):
            draw.ellipse([x - radius, y - radius, x + radius, y + radius], fill=DOT_COLOR)


def build_icon(size):
    from gen_icons import render

    icon = render(size).convert("RGBA")
    overlay = Image.new("RGBA", icon.size, (0, 0, 0, 0))
    od = ImageDraw.Draw(overlay)
    pad = size * 0.04
    radius = size * 0.22
    od.rounded_rectangle(
        [pad, pad, size - pad, size - pad],
        radius=radius,
        outline=(58, 58, 84, 255),
        width=max(1, int(size * 0.007)),
    )
    return Image.alpha_composite(icon, overlay)


def main():
    w, h = W * SCALE, H * SCALE
    img = Image.new("RGB", (w, h), BG_TOP)
    draw = ImageDraw.Draw(img)
    draw_background(draw, w, h)

    icon_size = 200 * SCALE
    icon = build_icon(icon_size)
    icon_top = 110 * SCALE
    img.paste(icon, ((w - icon_size) // 2, icon_top), icon)

    title_font = load_font(84 * SCALE, "Bold")
    subtitle_font = load_font(30 * SCALE, "Medium")

    draw.text(
        (w // 2, 390 * SCALE),
        "FixWhatsAppDate",
        font=title_font,
        fill=TITLE_COLOR,
        anchor="mm",
    )
    draw.text(
        (w // 2, 470 * SCALE),
        "Restore WhatsApp photo dates & timestamps",
        font=subtitle_font,
        fill=SUBTITLE_COLOR,
        anchor="mm",
    )

    img = img.resize((W, H), Image.LANCZOS)
    OUT.parent.mkdir(parents=True, exist_ok=True)
    img.save(OUT, "PNG", optimize=True)
    print(f"Wrote {OUT}")


if __name__ == "__main__":
    main()
