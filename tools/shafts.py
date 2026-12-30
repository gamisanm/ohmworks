"""Shaft art for 2.5.0: the texture the shaft renderer maps onto its eight faces, and the shaft's item model.

usage: python -I tools/shafts.py

Texture layout (16x16, textures/block/shaft.png), read by client/ShaftRenderer.java:
- v 1..5   a plain face of the shaft; u runs along the shaft, column 0 is the joint groove between two shafts
- v 6..10  the face with the keyway (a dark slot), so the turning shows
- u 0..6,  v 10..16  the shaft's end (hub with its bore), mapped as a disc around (3, 13)
- u 7..10, v 10..13  the side of a bearing collar
- u 10..16, v 10..16 the face of a bearing collar, a ring with four bolts, mapped as a disc around (13, 13)

textures/block/pulley.png: the side of a pulley, a disc of radius 7.5 around (8, 8) (rim, six spokes, hub);
u 0..16 of row 0 is not used. The pulley's rim uses the collar side of shaft.png.

textures/block/belt.png: u runs along the belt, one block per 16 pixels, column 15 the laced joint; v 2..14 the
leather face with a stitch line near each edge, v 0..1 the cut edge (the belt's thickness).
"""
import json
import os
import sys

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
VOLT = os.path.join(os.path.dirname(ROOT), 'voltworks', 'tools')
sys.path.insert(0, VOLT)
from pixel import METAL  # noqa: E402

ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'ohmworks')
T = METAL['steel']  # 0 outline .. 5 highlight


def texture():
    img = np.zeros((16, 16, 4), np.uint8)

    def put(x, y, tone):
        img[y, x, :3] = T[tone]
        img[y, x, 3] = 255

    # plain face: lit edge, body, shaded edge; a joint groove at column 0
    for x in range(16):
        for y, tone in zip(range(0, 6), (2, 4, 3, 3, 2, 1)):
            put(x, y, tone)
    for y in range(1, 5):
        put(0, y, 1)
    # a little wear along the face, fixed so every shaft looks the same
    for x, y in ((4, 2), (9, 3), (12, 2), (6, 3)):
        put(x, y, 4 if y == 2 else 2)
    # keyway face: the slot down the middle
    for x in range(16):
        for y, tone in zip(range(6, 10), (3, 0, 1, 3)):
            put(x, y, tone)
    for y in range(6, 10):
        put(0, y, 1)
    # the shaft's end: a disc with a highlight and the bore
    for y in range(10, 16):
        for x in range(0, 7):
            d = np.hypot(x + 0.5 - 3.5, y + 0.5 - 13)
            if d <= 3.0:
                put(x, y, 4 if (x + y) < 12 else 3 if d < 2.2 else 2)
    for x, y in ((3, 12), (3, 13), (2, 13), (2, 12)):
        put(x, y, 0)
    # collar side: darker steel, a bolt line
    for x in range(7, 10):
        for y, tone in zip(range(10, 13), (3, 2, 1)):
            put(x, y, tone)
    put(8, 11, 4)
    # collar face: a ring, outer edge dark, four bolts
    for y in range(10, 16):
        for x in range(10, 16):
            d = np.hypot(x + 0.5 - 13, y + 0.5 - 13)
            put(x, y, 1 if d > 2.7 else 3 if d > 1.4 else 2)
    for x, y in ((11, 11), (14, 11), (11, 14), (14, 14)):
        put(x, y, 4)
    Image.fromarray(img, 'RGBA').save(os.path.join(ASSETS, 'textures', 'block', 'shaft.png'))


LEATHER = [np.array(c) for c in ((34, 19, 11), (62, 36, 19), (95, 57, 31), (122, 77, 43), (148, 98, 58), (178, 128, 82))]


def belt_texture():
    img = np.zeros((16, 16, 4), np.uint8)
    img[..., 3] = 255
    rng = np.random.default_rng(7)
    for y in range(16):
        for x in range(16):
            tone = 3 if 3 <= y <= 12 else 2
            if y in (0, 15):
                tone = 0
            elif y in (1, 14):
                tone = 1
            elif rng.random() < 0.12:
                tone = 2  # grain
            elif rng.random() < 0.05:
                tone = 4
            img[y, x, :3] = LEATHER[tone]
    for x in range(0, 16, 3):  # stitches
        img[2, x, :3] = LEATHER[5]
        img[13, x, :3] = LEATHER[5]
    for y in range(1, 15):  # the laced joint: a dark gap, a lit lip, two steel laces
        img[y, 15, :3] = LEATHER[0]
        img[y, 14, :3] = LEATHER[4]
    for y in (5, 6, 9, 10):
        img[y, 14, :3] = T[4]
        img[y, 15, :3] = T[2]
    Image.fromarray(img, 'RGBA').save(os.path.join(ASSETS, 'textures', 'block', 'belt.png'))


def pulley_texture():
    img = np.zeros((16, 16, 4), np.uint8)
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - 8, y + 0.5 - 8
            d = np.hypot(dx, dy)
            if d > 7.9:
                tone = 1
            elif d > 6.3:
                tone = 3 if dx + dy < 0 else 2  # rim, lit from the top left
            elif d > 2.4:
                ang = np.arctan2(dy, dx) % (np.pi / 3)
                off = min(ang, np.pi / 3 - ang)
                tone = (4 if dy < 0 else 3) if d * np.sin(off) < 0.85 else 0  # six spokes on a dark web
            elif d > 1.1:
                tone = 4
            else:
                tone = 0  # the bore
            img[y, x, :3] = T[tone]
            img[y, x, 3] = 255
    Image.fromarray(img, 'RGBA').save(os.path.join(ASSETS, 'textures', 'block', 'pulley.png'))


def box(frm, to, faces, rot=None):
    e = {'from': frm, 'to': to, 'faces': faces}
    if rot is not None:
        e['rotation'] = {'angle': rot, 'axis': 'y', 'origin': [8, 8, 8]}
    return e


def item_model():
    """A short upright shaft: two crossed square bars make the octagon, a bearing collar at each end."""
    side = {'texture': '#shaft', 'uv': [1, 0, 5, 16]}
    key = {'texture': '#shaft', 'uv': [6, 0, 10, 16]}
    end = {'texture': '#shaft', 'uv': [1, 11, 5, 15]}
    collar_side = {'texture': '#shaft', 'uv': [7, 10, 10, 13]}
    collar_face = {'texture': '#shaft', 'uv': [10, 10, 16, 16]}
    elements = []
    for rot in (None, 45):
        elements.append(box([6.6, 0, 6.6], [9.4, 16, 9.4], {
            'north': key if rot is None else side, 'south': side, 'east': side, 'west': side,
            'up': end, 'down': end}, rot))
    for y0, y1 in ((0, 2.5), (13.5, 16)):
        for rot in (None, 45):
            elements.append(box([5.4, y0, 5.4], [10.6, y1, 10.6], {
                'north': collar_side, 'south': collar_side, 'east': collar_side, 'west': collar_side,
                'up': collar_face, 'down': collar_face}, rot))
    model = {
        'parent': 'block/block',
        'gui_light': 'front',
        'textures': {'shaft': 'ohmworks:block/shaft', 'particle': 'ohmworks:block/shaft'},
        'elements': elements,
        'display': {
            'gui': {'rotation': [30, 45, 0], 'translation': [0, 0, 0], 'scale': [0.9, 0.9, 0.9]},
            'ground': {'rotation': [0, 0, 0], 'translation': [0, 3, 0], 'scale': [0.4, 0.4, 0.4]},
            'fixed': {'rotation': [0, 0, 45], 'translation': [0, 0, 0], 'scale': [0.7, 0.7, 0.7]},
            'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.4, 0.4, 0.4]},
            'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 3, 0], 'scale': [0.3, 0.3, 0.3]},
        },
    }
    with open(os.path.join(ASSETS, 'models', 'item', 'shaft.json'), 'w', encoding='utf-8') as fh:
        json.dump(model, fh, indent=2)


if __name__ == '__main__':
    texture()
    item_model()
    belt_texture()
    pulley_texture()
    print('shaft, belt and pulley textures and the shaft item model written')
