"""Blocky 3D title images for the Ohmworks mod page, in the colours of the voltage classes.

The letters are our own 5x7 pixel font (not the Minecraft font). Each title is a transparent PNG: a front face with a
vertical gradient and a faint per-pixel texture, a darker extrusion below it, a black outline and a soft shadow.
An optional subtitle goes underneath in the same font, smaller and white.

Usage: python titles.py OUT_DIR
"""
import os
import sys

import numpy as np
from PIL import Image, ImageFilter

FONT = {
    'A': [".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"],
    'B': ["####.", "#...#", "#...#", "####.", "#...#", "#...#", "####."],
    'C': [".####", "#....", "#....", "#....", "#....", "#....", ".####"],
    'D': ["####.", "#...#", "#...#", "#...#", "#...#", "#...#", "####."],
    'E': ["#####", "#....", "#....", "####.", "#....", "#....", "#####"],
    'F': ["#####", "#....", "#....", "####.", "#....", "#....", "#...."],
    'G': [".####", "#....", "#....", "#.###", "#...#", "#...#", ".###."],
    'H': ["#...#", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"],
    'I': ["#####", "..#..", "..#..", "..#..", "..#..", "..#..", "#####"],
    'J': ["....#", "....#", "....#", "....#", "#...#", "#...#", ".###."],
    'K': ["#...#", "#..#.", "#.#..", "##...", "#.#..", "#..#.", "#...#"],
    'L': ["#....", "#....", "#....", "#....", "#....", "#....", "#####"],
    'M': ["#...#", "##.##", "#.#.#", "#.#.#", "#...#", "#...#", "#...#"],
    'N': ["#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#", "#...#"],
    'O': [".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."],
    'P': ["####.", "#...#", "#...#", "####.", "#....", "#....", "#...."],
    'Q': [".###.", "#...#", "#...#", "#...#", "#.#.#", "#..#.", ".##.#"],
    'R': ["####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#"],
    'S': [".####", "#....", "#....", ".###.", "....#", "....#", "####."],
    'T': ["#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#.."],
    'U': ["#...#", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."],
    'V': ["#...#", "#...#", "#...#", "#...#", ".#.#.", ".#.#.", "..#.."],
    'W': ["#...#", "#...#", "#...#", "#.#.#", "#.#.#", "##.##", "#...#"],
    'X': ["#...#", "#...#", ".#.#.", "..#..", ".#.#.", "#...#", "#...#"],
    'Y': ["#...#", "#...#", ".#.#.", "..#..", "..#..", "..#..", "..#.."],
    'Z': ["#####", "....#", "...#.", "..#..", ".#...", "#....", "#####"],
    '0': [".###.", "#...#", "#..##", "#.#.#", "##..#", "#...#", ".###."],
    '1': ["..#..", ".##..", "..#..", "..#..", "..#..", "..#..", ".###."],
    '2': [".###.", "#...#", "....#", "...#.", "..#..", ".#...", "#####"],
    '3': ["####.", "....#", "....#", ".###.", "....#", "....#", "####."],
    '4': ["...#.", "..##.", ".#.#.", "#..#.", "#####", "...#.", "...#."],
    '5': ["#####", "#....", "####.", "....#", "....#", "#...#", ".###."],
    '6': [".###.", "#....", "#....", "####.", "#...#", "#...#", ".###."],
    '7': ["#####", "....#", "...#.", "..#..", ".#...", ".#...", ".#..."],
    '8': [".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###."],
    '9': [".###.", "#...#", "#...#", ".####", "....#", "....#", ".###."],
    '&': [".##..", "#..#.", "#.#..", ".#...", "#.#.#", "#..#.", ".##.#"],
    '-': [".....", ".....", ".....", "####.", ".....", ".....", "....."],
    '.': [".....", ".....", ".....", ".....", ".....", ".....", "..#.."],
    '!': ["..#..", "..#..", "..#..", "..#..", "..#..", ".....", "..#.."],
    '?': [".###.", "#...#", "....#", "...#.", "..#..", ".....", "..#.."],
    "'": ["..#..", "..#..", ".....", ".....", ".....", ".....", "....."],
    ' ': [".....", ".....", ".....", ".....", ".....", ".....", "....."],
    # a lightning bolt, for the decorations either side of a title
    '~': ["...##", "..##.", ".##..", "#####", "..##.", ".##..", "##..."],
}
NARROW = {'I': ["###", ".#.", ".#.", ".#.", ".#.", ".#.", "###"], ' ': ["...", "...", "...", "...", "...", "...", "..."],
          '.': [".", ".", ".", ".", ".", ".", "#"], '!': ["#", "#", "#", "#", "#", ".", "#"],
          "'": ["#", "#", ".", ".", ".", ".", "."], '-': ["...", "...", "...", "###", "...", "...", "..."]}


def grid(text):
    """The text as a 7-row boolean grid, one empty column between letters."""
    cols = []
    for i, ch in enumerate(text.upper()):
        glyph = NARROW.get(ch) or FONT[ch]
        if i:
            cols.append([False] * 7)
        for c in range(len(glyph[0])):
            cols.append([glyph[r][c] == '#' for r in range(7)])
    return np.array(cols, dtype=bool).T


def hexrgb(h):
    h = h.lstrip('#')
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], dtype=float)


def render(text, top, bottom, side, cell=12, depth=None, seed=7, bolts=None):
    """One blocky title: RGBA image of the text, the face shading from `top` to `bottom`, extruded in `side`."""
    g = text if isinstance(text, np.ndarray) else grid(text)
    rows, cols = g.shape
    depth = depth or max(3, int(cell * 1.5))
    outline = max(2, cell // 3)
    pad = outline + cell
    w, h = cols * cell + 2 * pad, rows * cell + depth + 2 * pad + cell // 2
    face = np.zeros((h, w), dtype=bool)
    for r in range(rows):
        for c in range(cols):
            if g[r, c]:
                face[pad + r * cell:pad + (r + 1) * cell, pad + c * cell:pad + (c + 1) * cell] = True
    rgb = np.zeros((h, w, 3))
    alpha = np.zeros((h, w))
    # the extrusion, darker towards its bottom
    sidecol = hexrgb(side)
    for k in range(depth, 0, -1):
        m = np.zeros_like(face)
        m[k:, :] = face[:-k, :]
        shade = 1.0 - 0.35 * k / depth
        rgb[m] = sidecol * shade
        alpha[m] = 255
    # the face: a vertical gradient with a light upper band and a darker lower band, like a lit block
    t, b = hexrgb(top), hexrgb(bottom)
    rng = np.random.default_rng(seed)
    y0, y1 = pad, pad + rows * cell
    for y in range(y0, y1):
        f = (y - y0) / max(1, y1 - y0 - 1)
        col = t * (1 - f) + b * f
        rgb[y][face[y]] = col
    # per-pixel-cell texture and bevel
    for r in range(rows):
        for c in range(cols):
            if not g[r, c]:
                continue
            ys, xs = pad + r * cell, pad + c * cell
            block = rgb[ys:ys + cell, xs:xs + cell]
            block *= 1 + rng.uniform(-0.05, 0.05)
            e = max(1, cell // 6)
            if r == 0 or not g[r - 1, c]:
                block[:e, :] = np.minimum(255, block[:e, :] * 1.25 + 20)
            if r == rows - 1 or not g[r + 1, c]:
                block[-e:, :] *= 0.82
    alpha[face] = 255
    img = Image.fromarray(np.dstack([np.clip(rgb, 0, 255), alpha]).astype(np.uint8), 'RGBA')
    # black outline around face and extrusion
    sil = Image.fromarray((alpha > 0).astype(np.uint8) * 255, 'L')
    ring = sil.filter(ImageFilter.MaxFilter(outline * 2 + 1))
    out = Image.new('RGBA', img.size, (0, 0, 0, 0))
    shadow = Image.new('RGBA', img.size, (0, 0, 0, 0))
    shadow.putalpha(ring.filter(ImageFilter.GaussianBlur(cell * 0.6)).point(lambda v: v * 0.55))
    out.alpha_composite(shadow, (cell // 3, cell // 2))
    black = Image.new('RGBA', img.size, (12, 10, 16, 255))
    black.putalpha(ring)
    out.alpha_composite(black)
    out.alpha_composite(img)
    return out.crop(out.getbbox())


def compose(title, subtitle=None, bolt=None, cell=12):
    """A title, lightning bolts either side in `bolt` colours, and a smaller white subtitle under it."""
    top, bottom, side = title[1], title[2], title[3]
    main = render(title[0], top, bottom, side, cell=cell)
    parts = [main]
    if bolt:
        left = render('~', bolt[0], bolt[1], bolt[2], cell=cell)
        right = left.transpose(Image.FLIP_LEFT_RIGHT)
        gap = cell * 2
        row = Image.new('RGBA', (left.width + main.width + right.width + 2 * gap, max(left.height, main.height)))
        row.alpha_composite(left, (0, (row.height - left.height) // 2))
        row.alpha_composite(main, (left.width + gap, 0))
        row.alpha_composite(right, (left.width + gap + main.width + gap, (row.height - right.height) // 2))
        parts = [row]
    if subtitle:
        sub = render(subtitle, '#FFFFFF', '#C8D0DC', '#4A5260', cell=max(4, cell // 2), depth=max(2, cell // 4))
        parts.append(sub)
    width = max(p.width for p in parts)
    height = sum(p.height for p in parts) + (cell // 2 if subtitle else 0)
    canvas = Image.new('RGBA', (width, height))
    y = 0
    for p in parts:
        canvas.alpha_composite(p, ((width - p.width) // 2, y))
        y += p.height + cell // 2
    return canvas


YELLOW_BOLT = ('#FFF6A0', '#FFC400', '#8A5A00')
TITLES = [
    # file, (text, face top, face bottom, extrusion), subtitle
    ('01_workshop', ('WORKSHOP', '#FFD9A8', '#C8742F', '#5E3014'), 'STEAM AND SHAFTS'),
    ('02_machine_shop', ('MACHINE SHOP', '#D8FFB0', '#3FBF2A', '#1C5E14'), 'CLASS I - II'),
    ('03_substation', ('SUBSTATION', '#FFE0A8', '#FF8A1F', '#7A3A08'), 'CLASS III'),
    ('04_power_station', ('POWER STATION', '#FFB8A8', '#E0302A', '#6A1010'), 'CLASS IV'),
    ('05_the_grid', ('THE GRID', '#ECCFFF', '#9A40FF', '#44107A'), 'CLASS V'),
    ('06_resonance_tower', ('RESONANCE TOWER', '#E6FCFF', '#38B8FF', '#0C4A7A'), 'THE FINALE'),
    ('07_and_more', ('AND MORE', '#C8FFEE', '#2FC8A0', '#0E5A48'), None),
    ('08_compatibility', ('COMPATIBILITY', '#F4F7FA', '#8A98A8', '#3A4450'), None),
    ('09_faq', ('FAQ', '#F4F7FA', '#8A98A8', '#3A4450'), None),
    ('10_links', ('LINKS', '#D8DCFF', '#5865F2', '#232A80'), None),
]


def main(out):
    os.makedirs(out, exist_ok=True)
    for name, title, sub in TITLES:
        compose(title, sub, YELLOW_BOLT).save(os.path.join(out, name + '.png'))
    logo = compose(('OHMWORKS', '#FFF6B8', '#FFB000', '#7A4200'), None, YELLOW_BOLT, cell=22)
    logo.save(os.path.join(out, '00_logo.png'))
    print('written to', out)


if __name__ == '__main__':
    main(sys.argv[1])
