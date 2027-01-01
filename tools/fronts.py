"""Ohmworks 2.1.0: bigger machine fronts. A PixelLab icon (transparent) on one common dark panel with a steel rim.

usage:
  python -I tools/fronts.py sheet CANDIDATES_DIR OUT.png NAME...   compose every candidate i21_<name>_<k>, for picking
  python -I tools/fronts.py apply CANDIDATES_DIR NAME=K ...        write <name>_front.png and the pulsing
                                                                   <name>_front_active.png (+ .mcmeta) into the mod

The picked icons are copied to tools/art/fronts/<name>.png, so a rerun of apply needs no candidates:
  python -I tools/fronts.py apply - NAME ...
"""
import json
import os
import sys

from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ART = os.path.join(ROOT, 'tools', 'art', 'fronts')
OUT = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'ohmworks', 'textures', 'block')
sys.path.insert(0, os.path.join(os.path.dirname(ROOT), 'voltworks', 'tools'))


def rgb(h):
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)


def panel():
    img = Image.new('RGBA', (16, 16), rgb('1b2331'))
    for y in range(2, 14):  # a faint glow from the top
        shade = 0x22 - (y - 2)
        for x in range(2, 14):
            img.putpixel((x, y), (shade, shade + 8, shade + 20, 255))
    for i in range(16):
        for (x, y) in ((i, 0), (i, 15), (0, i), (15, i)):
            img.putpixel((x, y), rgb('0f1720'))
    for i in range(1, 15):
        img.putpixel((i, 1), rgb('b5c1c9'))
        img.putpixel((1, i), rgb('a3afb7'))
        img.putpixel((i, 14), rgb('5b646c'))
        img.putpixel((14, i), rgb('6b757d'))
    for (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13)):
        img.putpixel((x, y), rgb('8a959d'))
    return img


def compose(icon):
    base = panel()
    icon = icon.convert('RGBA')
    if icon.size != (16, 16):
        icon = icon.resize((16, 16), Image.NEAREST)
    # keep the outer frame: the icon is drawn inside it
    inner = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    inner.paste(icon.crop((1, 1, 15, 15)), (1, 1))
    base.alpha_composite(inner)
    return base


def sheet(cand, out, names):
    z, cols = 6, 4
    img = Image.new('RGBA', (140 + cols * (16 * z + 8), len(names) * (16 * z + 8)), (70, 70, 80, 255))
    d = ImageDraw.Draw(img)
    for r, n in enumerate(names):
        y = r * (16 * z + 8)
        d.text((4, y + 40), n, fill=(255, 255, 255))
        files = [os.path.join(cand, 'i21_%s_%d.png' % (n, k)) for k in range(3)]
        tiles = [compose(Image.open(f)) for f in files if os.path.exists(f)]
        if os.path.exists(os.path.join(OUT, n + '_front.png')):
            tiles.append(Image.open(os.path.join(OUT, n + '_front.png')).convert('RGBA').crop((0, 0, 16, 16)))
        for c, t in enumerate(tiles):
            img.alpha_composite(t.resize((16 * z, 16 * z), Image.NEAREST), (140 + c * (16 * z + 8), y))
            d.text((140 + c * (16 * z + 8) + 2, y + 2), 'now' if c == len(tiles) - 1 else str(c), fill=(255, 255, 0))
    img.save(out)


def apply(cand, picks):
    from pixellab_tint import pulse
    os.makedirs(ART, exist_ok=True)
    for pick in picks:
        name, _, k = pick.partition('=')
        art = os.path.join(ART, name + '.png')
        if cand != '-':
            Image.open(os.path.join(cand, 'i21_%s_%s.png' % (name, k))).convert('RGBA').save(art)
        front = compose(Image.open(art))
        front.save(os.path.join(OUT, name + '_front.png'))
        frames = pulse(front)
        strip = Image.new('RGBA', (16, 16 * len(frames)))
        for i, f in enumerate(frames):
            strip.paste(f, (0, i * 16))
        strip.save(os.path.join(OUT, name + '_front_active.png'))
        with open(os.path.join(OUT, name + '_front_active.png.mcmeta'), 'w', encoding='utf-8') as fh:
            json.dump({'animation': {'frametime': 6, 'interpolate': True}}, fh, indent=2)
        print('front', name, len(frames), 'frames')


if __name__ == '__main__':
    if sys.argv[1] == 'sheet':
        sheet(sys.argv[2], sys.argv[3], sys.argv[4:])
    else:
        apply(sys.argv[2], sys.argv[3:])
