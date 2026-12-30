"""The square project avatar: a blocky golden Ω (the ohm sign) in the style of the page titles.

Usage: python avatar.py OUT_DIR   (writes avatar_a.png, avatar_b.png, avatar_c.png, 400x400)
"""
import os
import sys

import numpy as np
from PIL import Image, ImageFilter

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import titles  # noqa: E402

S = 400
OMEGA = ["...#####...",
         "..##...##..",
         ".##.....##.",
         ".##.....##.",
         ".##.....##.",
         ".##.....##.",
         "..##...##..",
         "...##.##...",
         "####...####"]
BOLT = ["...##", "..##.", ".##..", "#####", "..##.", ".##..", "##..."]


def grid(rows):
    return np.array([[ch == '#' for ch in r] for r in rows], dtype=bool)


def background(kind):
    y, x = np.mgrid[0:S, 0:S] / S
    r = np.hypot(x - 0.5, y - 0.48)
    if kind == 'night':
        bg = Image.open(sys.argv[2]).convert('RGB') if len(sys.argv) > 2 else None
        if bg is not None:
            side = min(bg.size)
            bg = bg.crop(((bg.width - side) // 2, 0, (bg.width + side) // 2, side)).resize((S, S), Image.LANCZOS)
            bg = bg.filter(ImageFilter.GaussianBlur(5))
            a = np.asarray(bg).astype(float) * 0.45
            return Image.fromarray(a.astype(np.uint8)).convert('RGBA')
    top, bottom = np.array([34, 26, 58]), np.array([10, 10, 18])
    a = top * (1 - y[..., None]) + bottom * y[..., None]
    glow = np.clip(1 - r / 0.5, 0, 1)[..., None] ** 2
    tint = np.array([120, 70, 220]) if kind == 'violet' else np.array([40, 140, 230])
    a = a + glow * tint * 0.6
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)).convert('RGBA')


CLASSES = ['#3FBF2A', '#F2D02A', '#FF8A1F', '#E0302A', '#9A40FF']


def stripe(img):
    """The five class colours along the bottom, as the stripe on the machines."""
    from PIL import ImageDraw
    d = ImageDraw.Draw(img)
    h, gap, margin = 26, 6, 34
    w = (S - 2 * margin - 4 * gap) / 5
    for i, c in enumerate(CLASSES):
        x = margin + i * (w + gap)
        d.rectangle([x - 3, S - margin - h - 3, x + w + 3, S - margin + 3], fill=(12, 10, 16))
        d.rectangle([x, S - margin - h, x + w, S - margin], fill=c)
        d.rectangle([x, S - margin - h, x + w, S - margin - h + 5], fill=tuple(min(255, int(c[i2:i2 + 2], 16) + 70) for i2 in (1, 3, 5)))


def avatar(kind, bolt_colours, with_stripe=False):
    img = background(kind)
    omega = titles.render(grid(OMEGA), '#FFF6B8', '#FFB000', '#7A4200', cell=28)
    room = S - 40 - (80 if with_stripe else 0)
    f = min((S - 40) / omega.width, room / omega.height)
    omega = omega.resize((int(omega.width * f), int(omega.height * f)), Image.LANCZOS)
    ox, oy = (S - omega.width) // 2, (S - omega.height - (80 if with_stripe else 0)) // 2
    img.alpha_composite(omega, (ox, oy))
    bolt = titles.render(grid(BOLT), *bolt_colours, cell=17)
    bf = (omega.height * 0.42) / bolt.height
    bolt = bolt.resize((int(bolt.width * bf), int(bolt.height * bf)), Image.LANCZOS)
    img.alpha_composite(bolt, ((S - bolt.width) // 2, oy + int(omega.height * 0.2)))
    if with_stripe:
        stripe(img)
    return img.convert('RGB')


def main(out):
    os.makedirs(out, exist_ok=True)
    avatar('violet', ('#FFFFFF', '#B8E8FF', '#2A5A8A')).save(os.path.join(out, 'avatar_a.png'))
    avatar('blue', ('#FFFFFF', '#E8C8FF', '#5A2A8A')).save(os.path.join(out, 'avatar_b.png'))
    avatar('night', ('#FFFFFF', '#B8E8FF', '#2A5A8A')).save(os.path.join(out, 'avatar_c.png'))
    avatar('violet', ('#FFFFFF', '#B8E8FF', '#2A5A8A'), True).save(os.path.join(out, 'avatar_d.png'))
    print('written to', out)


if __name__ == '__main__':
    main(sys.argv[1])
