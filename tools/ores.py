"""Ohmworks 2.3.x: ore overlays that read from a distance. Each speck of mineral gets a dark rim (as vanilla ores
have) and a stronger colour, so light metals stand out on grey stone and dark ones on deepslate.

usage: python -I tools/ores.py [--preview OUT.png]

The original overlays are kept in tools/art/ores/ (copied there on the first run), so a rerun gives the same result.
"""
import os
import shutil
import sys

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEX = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'ohmworks', 'textures', 'block')
SRC = os.path.join(ROOT, 'tools', 'art', 'ores')


def ores():
    return sorted(f[:-4] for f in os.listdir(TEX) if f.endswith('_ore.png'))


def enhance(img):
    a = np.array(img.convert('RGBA')).astype(float)
    alpha = a[..., 3] > 0
    rgb = a[..., :3]
    # stronger colour: away from grey, a little brighter
    grey = rgb.mean(-1, keepdims=True)
    rgb = np.clip(grey + (rgb - grey) * 1.45 + 10, 0, 255)
    mean = rgb[alpha].mean(0) if alpha.any() else np.array([128, 128, 128])
    rim_colour = np.clip(mean * 0.32, 0, 255)
    # the rim: the empty pixels touching a speck; np.roll wraps round the edges, so the tile stays seamless
    grow = np.zeros_like(alpha)
    for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        grow |= np.roll(np.roll(alpha, dy, 0), dx, 1)
    rim = grow & ~alpha
    out = np.zeros_like(a)
    out[alpha, :3] = rgb[alpha]
    out[alpha, 3] = 255
    if mean.mean() < 85:  # a dark mineral: a pale halo, a dark rim would vanish on deepslate
        out[rim, :3] = (175, 175, 182)
        out[rim, 3] = 120
    else:
        out[rim, :3] = rim_colour
        out[rim, 3] = 235
    return Image.fromarray(out.astype(np.uint8), 'RGBA')


def main():
    os.makedirs(SRC, exist_ok=True)
    names = ores()
    for name in names:
        src = os.path.join(SRC, name + '.png')
        if not os.path.exists(src):
            shutil.copyfile(os.path.join(TEX, name + '.png'), src)
        enhance(Image.open(src)).save(os.path.join(TEX, name + '.png'))
    print(len(names), 'ores:', ' '.join(names))
    if '--preview' in sys.argv:
        preview(names, sys.argv[sys.argv.index('--preview') + 1])


def preview(names, path):
    """Before and after, on stone and on deepslate (taken from the old copper of the mod: plain grey tones)."""
    z = 6
    stone = Image.new('RGBA', (16, 16), (125, 125, 125, 255))
    deep = Image.new('RGBA', (16, 16), (70, 70, 76, 255))
    img = Image.new('RGBA', (len(names) * (16 * z + 4), 4 * (16 * z + 4)), (40, 40, 40, 255))
    for i, name in enumerate(names):
        before = Image.open(os.path.join(SRC, name + '.png')).convert('RGBA')
        after = Image.open(os.path.join(TEX, name + '.png')).convert('RGBA')
        for r, (bg, ore) in enumerate(((stone, before), (stone, after), (deep, before), (deep, after))):
            t = bg.copy()
            t.alpha_composite(ore)
            img.paste(t.resize((16 * z, 16 * z), Image.NEAREST), (i * (16 * z + 4), r * (16 * z + 4)))
    img.save(path)


if __name__ == '__main__':
    main()
