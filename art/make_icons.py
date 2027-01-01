#!/usr/bin/env python3
"""Rebuilds the launcher icon and docs/logo.png from art/pyrun-logo.jpg. Needs Pillow; run from the repo root.

Nothing is redrawn. The adaptive foreground is the artwork cut from the logo's dark tile with a soft edge that
falls entirely on plain tile background, and res/drawable/ic_launcher_background.xml continues that tile's
diagonal gradient (measured from the logo) out to the edges of the icon.
"""
from PIL import Image, ImageChops, ImageDraw

SOURCE = "art/pyrun-logo.jpg"
CENTER = 511.5
CANVAS = 874              # source pixels across the 108 dp adaptive canvas: the artwork stays in the 66 dp safe circle
FADE_FROM, FADE_TO = 265, 285  # radius in source pixels; the artwork ends at 260, the tile border starts at 293
DENSITIES = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}
TILE = (202, 202, 822, 822)    # the rounded square in the logo, without its light surround
TILE_RADIUS = 119


def radial_mask():
    mask = Image.new("L", (1024, 1024), 0)
    pixels = mask.load()
    for y in range(1024):
        for x in range(1024):
            r = ((x - CENTER) ** 2 + (y - CENTER) ** 2) ** 0.5
            t = min(1.0, max(0.0, (FADE_TO - r) / (FADE_TO - FADE_FROM)))
            pixels[x, y] = round(255 * t)
    return mask


def main():
    logo = Image.open(SOURCE).convert("RGB")

    art = logo.convert("RGBA")
    art.putalpha(radial_mask())
    canvas = Image.new("RGBA", (CANVAS, CANVAS), (0, 0, 0, 0))
    offset = (CANVAS - 1024) // 2
    canvas.paste(art, (offset, offset))
    for name, size in DENSITIES.items():
        folder = f"app/src/main/res/mipmap-{name}"
        import os
        os.makedirs(folder, exist_ok=True)
        canvas.resize((size, size), Image.LANCZOS).save(f"{folder}/ic_launcher_foreground.webp", lossless=True, quality=100, method=6)

    scale = 4
    tile = logo.crop(TILE)
    w, h = tile.size
    mask = Image.new("L", (w * scale, h * scale), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, w * scale - 1, h * scale - 1), TILE_RADIUS * scale, fill=255)
    tile = tile.convert("RGBA")
    tile.putalpha(mask.resize((w, h), Image.LANCZOS))
    tile.resize((384, 384), Image.LANCZOS).save("docs/logo.png", optimize=True)


if __name__ == "__main__":
    main()
