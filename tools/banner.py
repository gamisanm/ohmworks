"""The header banner of the mod page: an in-game screenshot, darkened, with the logo and the tagline on it.

Usage: python banner.py BACKGROUND.png OUT.png
"""
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import titles  # noqa: E402

W, H = 1400, 520


def main(background, out):
    bg = Image.open(background).convert('RGB')
    scale = max(W / bg.width, H / bg.height)
    bg = bg.resize((round(bg.width * scale), round(bg.height * scale)), Image.LANCZOS)
    left, top = (bg.width - W) // 2, int((bg.height - H) * 0.35)
    bg = bg.crop((left, top, left + W, top + H))
    # darker at the top and the bottom, so the title reads on any picture
    a = np.asarray(bg).astype(float)
    y = np.linspace(0, 1, H)[:, None, None]
    shade = 0.45 + 0.45 * np.sin(np.pi * np.clip(y * 1.1, 0, 1))
    shade = np.minimum(shade, 0.62 + 0.38 * y)
    bg = Image.fromarray(np.clip(a * shade, 0, 255).astype(np.uint8)).convert('RGBA')
    logo = titles.compose(('OHMWORKS', '#FFF6B8', '#FFB000', '#7A4200'), None, titles.YELLOW_BOLT, cell=20)
    tag = titles.render('BUILD YOUR OWN POWER GRID', '#FFFFFF', '#C8D0DC', '#4A5260', cell=8, depth=4)
    if logo.width > W - 80:
        f = (W - 80) / logo.width
        logo = logo.resize((int(logo.width * f), int(logo.height * f)), Image.NEAREST)
    total = logo.height + 24 + tag.height
    y0 = (H - total) // 2 - 20
    bg.alpha_composite(logo, ((W - logo.width) // 2, y0))
    bg.alpha_composite(tag, ((W - tag.width) // 2, y0 + logo.height + 24))
    bg.convert('RGB').save(out)


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])
