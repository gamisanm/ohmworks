"""Ohmworks 2.4.0: the machine window's own frame. Only the frames change; what is inside stays as it was.

usage: <voltworks venv python> -I tools/gui_frame.py

Reads the vanilla-style original kept in tools/art/gui/machine.png (copied there on the first run) and writes
textures/gui/machine.png: the window, the side panel and the two tabs get a steel frame, beveled, with a dark
outline and rivets in the corners. The light grey inside stays, the dark labels need it.
"""
import os
import shutil

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEX = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'ohmworks', 'textures', 'gui', 'machine.png')
ORIG = os.path.join(ROOT, 'tools', 'art', 'gui', 'machine.png')

OUTLINE = (24, 27, 34)
LIT = [(168, 180, 198), (124, 137, 158)]   # the frame's two outer rows on the top and left
SHADE = [(84, 94, 112), (60, 68, 84)]       # on the bottom and right
INNER_TOP, INNER_BOTTOM = (44, 50, 62), (96, 106, 124)  # a dark groove round the inside
RIVET, RIVET_DARK = (214, 220, 230), (40, 44, 54)

# (x, y, width, height) of each framed piece in the texture
PIECES = [(0, 0, 176, 166), (0, 168, 68, 84), (68, 188, 22, 22), (90, 188, 22, 22)]


def frame(img, x0, y0, w, h, rivets):
    a = np.array(img)
    solid = a[y0:y0 + h, x0:x0 + w, 3] > 0

    def run(y, x, dy, dx):
        n = 0
        while 0 <= y < h and 0 <= x < w and solid[y, x]:
            n += 1
            y, x = y + dy, x + dx
        return n

    for y in range(h):
        for x in range(w):
            if not solid[y, x]:
                continue
            up, left, down, right = run(y, x, -1, 0), run(y, x, 0, -1), run(y, x, 1, 0), run(y, x, 0, 1)
            d = min(up, left, down, right) - 1
            if d > 3:
                continue
            lit = min(up, left) <= min(down, right)
            if d == 0:
                c = OUTLINE
            elif d in (1, 2):
                c = (LIT if lit else SHADE)[d - 1]
            else:
                c = INNER_TOP if lit else INNER_BOTTOM
            a[y0 + y, x0 + x, :3] = c
    if rivets:
        for rx, ry in ((2, 2), (w - 4, 2), (2, h - 4), (w - 4, h - 4)):
            a[y0 + ry, x0 + rx, :3] = RIVET
            a[y0 + ry + 1, x0 + rx + 1, :3] = RIVET_DARK
            a[y0 + ry, x0 + rx + 1, :3] = LIT[1]
            a[y0 + ry + 1, x0 + rx, :3] = LIT[1]
    return Image.fromarray(a, 'RGBA')


def cool(img):
    """Every plain grey (the window, slots, panels) leans a little to steel blue; coloured icons stay."""
    a = np.array(img).astype(int)
    grey = (a[..., 3] > 0) & (a[..., 0] == a[..., 1]) & (a[..., 1] == a[..., 2]) & (a[..., 0] > 20)
    for ch, k in ((0, 0.96), (1, 0.985), (2, 1.04)):
        a[..., ch] = np.where(grey, np.clip(a[..., ch] * k, 0, 255), a[..., ch])
    return Image.fromarray(a.astype(np.uint8), 'RGBA')


def main():
    if not os.path.exists(ORIG):
        os.makedirs(os.path.dirname(ORIG), exist_ok=True)
        shutil.copy(TEX, ORIG)
    img = cool(Image.open(ORIG).convert('RGBA'))
    for x, y, w, h in PIECES:
        img = frame(img, x, y, w, h, rivets=w > 40)
    img.save(TEX)
    print('frames', len(PIECES))


if __name__ == '__main__':
    main()
