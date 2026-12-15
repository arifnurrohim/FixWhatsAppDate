#!/usr/bin/env python3
"""Generate legacy launcher PNGs for FixWhatsApp (Catppuccin Mocha + lavender)."""
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app" / "src" / "main" / "res"

BASE = "#1e1e2e"
LAVENDER = "#b4befe"
SIZES = {
    "mdpi": 48,
    "hdpi": 72,
    "xhdpi": 96,
    "xxhdpi": 144,
    "xxxhdpi": 192,
}


def render(size):
    scale = 4
    s = size * scale
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)

    pad = s * 0.04
    radius = s * 0.22
    d.rounded_rectangle([pad, pad, s - pad, s - pad], radius=radius, fill=BASE)

    u = s / 108.0

    def p(x, y):
        return (x * u, y * u)

    w = max(1, int(round(3.5 * u)))
    # photo frame
    d.rounded_rectangle([32 * u, 31 * u, 76 * u, 69 * u], radius=5 * u,
                        outline=LAVENDER, width=w)
    # sun
    d.ellipse([41 * u, 40 * u, 49 * u, 48 * u], fill=LAVENDER)
    # mountains
    d.line([p(37, 63), p(47, 51), p(55, 60), p(61, 54), p(71, 65)],
           fill=LAVENDER, width=w, joint="curve")
    # clock badge
    d.ellipse([60 * u, 61 * u, 88 * u, 89 * u], fill=BASE, outline=LAVENDER, width=w)
    d.line([p(74, 68), p(74, 75), p(79, 78)], fill=LAVENDER, width=w, joint="curve")
    # round line caps
    for cx, cy in [(74, 68), (74, 75), (79, 78)]:
        r = w * 0.5
        d.ellipse([(cx * u) - r, (cy * u) - r, (cx * u) + r, (cy * u) + r], fill=LAVENDER)

    return img.resize((size, size), Image.LANCZOS)


def main():
    for density, size in SIZES.items():
        out_dir = RES / f"mipmap-{density}"
        out_dir.mkdir(parents=True, exist_ok=True)
        icon = render(size)
        icon.save(out_dir / "ic_launcher.png")
        round_icon = Image.new("RGBA", icon.size, (0, 0, 0, 0))
        mask = Image.new("L", icon.size, 0)
        ImageDraw.Draw(mask).ellipse([0, 0, size - 1, size - 1], fill=255)
        round_icon.paste(icon, (0, 0), mask)
        round_icon.save(out_dir / "ic_launcher_round.png")
    print("Generated launcher icons")


if __name__ == "__main__":
    main()
