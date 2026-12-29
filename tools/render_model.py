"""A rough preview of block models: orthographic view from the front-east-top, faces textured and shaded.

usage: python -I tools/render_model.py OUT.png MODEL...    (MODEL: a name under models/block, e.g. diesel_generator)

Only for checking shapes before the game: no rotations of elements, ohmworks textures only (others are grey),
the first frame of animated textures. The model's front is its north face, as the machines' models have it.
"""
import json
import math
import os
import sys

from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'ohmworks')
S = 16  # texture pixels per unit when drawing
SIZE = 400
SCALE = 11.0


def load_model(name):
    with open(os.path.join(ASSETS, 'models', 'block', name + '.json'), encoding='utf-8') as fh:
        model = json.load(fh)
    textures, elements = {}, None
    while True:
        textures = {**model.get('textures', {}), **textures}
        if elements is None and 'elements' in model:
            elements = model['elements']
        parent = model.get('parent', '')
        if not parent.startswith('ohmworks:'):
            break
        with open(os.path.join(ASSETS, 'models', 'block', parent.split('/')[-1] + '.json'), encoding='utf-8') as fh:
            model = json.load(fh)
    if elements is None and parent in ('block/cube', 'minecraft:block/cube'):
        elements = [{'from': [0, 0, 0], 'to': [16, 16, 16],
                     'faces': {f: {'texture': '#' + f} for f in ('down', 'up', 'north', 'south', 'west', 'east')}}]
    return textures, elements or []


def resolve(textures, ref, depth=0):
    while ref.startswith('#') and depth < 10:
        ref = textures.get(ref[1:], '')
        depth += 1
    return ref


TEX = {}


def texture(ref):
    if ref not in TEX:
        img = None
        if ref.startswith('ohmworks:'):
            p = os.path.join(ASSETS, 'textures', ref.split(':', 1)[1] + '.png')
            if os.path.exists(p):
                img = Image.open(p).convert('RGBA')
                img = img.crop((0, 0, img.width, img.width))
        if img is None:
            img = Image.new('RGBA', (16, 16), (150, 150, 150, 255))
        TEX[ref] = img.resize((16 * S, 16 * S), Image.NEAREST)
    return TEX[ref]


def auto_uv(face, f, t):
    x1, y1, z1 = f
    x2, y2, z2 = t
    return {'north': [16 - x2, 16 - y2, 16 - x1, 16 - y1], 'south': [x1, 16 - y2, x2, 16 - y1],
            'east': [16 - z2, 16 - y2, 16 - z1, 16 - y1], 'west': [z1, 16 - y2, z2, 16 - y1],
            'up': [x1, z1, x2, z2], 'down': [x1, 16 - z2, x2, 16 - z1]}[face]


def corners(face, f, t):
    """The face's corners in world units: (top-left, top-right, bottom-left) of its texture."""
    x1, y1, z1 = f
    x2, y2, z2 = t
    return {'north': ((x2, y2, z1), (x1, y2, z1), (x2, y1, z1)),
            'south': ((x1, y2, z2), (x2, y2, z2), (x1, y1, z2)),
            'east': ((x2, y2, z2), (x2, y2, z1), (x2, y1, z2)),
            'west': ((x1, y2, z1), (x1, y2, z2), (x1, y1, z1)),
            'up': ((x1, y2, z1), (x2, y2, z1), (x1, y2, z2)),
            'down': ((x1, y1, z2), (x2, y1, z2), (x1, y1, z1))}[face]


VIEW = (0.62, 0.55, -0.56)  # towards the camera: east, up, north
NORMAL = {'north': (0, 0, -1), 'south': (0, 0, 1), 'east': (1, 0, 0), 'west': (-1, 0, 0), 'up': (0, 1, 0), 'down': (0, -1, 0)}
SHADE = {'up': 1.0, 'north': 0.82, 'south': 0.82, 'east': 0.66, 'west': 0.66, 'down': 0.5}


def _basis():
    v = VIEW
    n = math.sqrt(sum(k * k for k in v))
    v = [k / n for k in v]
    fwd = [-k for k in v]
    right = [fwd[1] * 0 - fwd[2] * 1, fwd[2] * 0 - fwd[0] * 0, fwd[0] * 1 - fwd[1] * 0]  # forward x up
    rn = math.sqrt(sum(k * k for k in right))
    right = [k / rn for k in right]
    up = [right[1] * fwd[2] - right[2] * fwd[1], right[2] * fwd[0] - right[0] * fwd[2], right[0] * fwd[1] - right[1] * fwd[0]]
    if up[1] < 0:
        up = [-k for k in up]
    return v, right, up


V, RIGHT, UP = _basis()


def project(p):
    q = (p[0] - 8, p[1] - 8, p[2] - 8)
    sx = sum(a * b for a, b in zip(q, RIGHT))
    sy = sum(a * b for a, b in zip(q, UP))
    depth = sum(a * b for a, b in zip(q, V))
    return SIZE / 2 + sx * SCALE, SIZE / 2 - sy * SCALE, depth


def render(name, canvas):
    textures, elements = load_model(name)
    faces = []
    for el in elements:
        f, t = el['from'], el['to']
        for face, data in el.get('faces', {}).items():
            n = NORMAL[face]
            if n[0] * VIEW[0] + n[1] * VIEW[1] + n[2] * VIEW[2] <= 0:
                continue
            c = corners(face, f, t)
            centre = [(a + b) / 2 for a, b in zip(f, t)]
            centre = [centre[i] + n[i] * (t[i] - f[i]) / 2 for i in range(3)]
            depth = project(centre)[2]
            faces.append((depth, face, data, c, f, t))
    faces.sort(key=lambda e: e[0])
    for depth, face, data, c, f, t in faces:
        uv = data.get('uv') or auto_uv(face, f, t)
        img = texture(resolve(textures, data['texture']))
        draw_face(canvas, img, c, uv, face, SHADE[face], data.get('forge_data'))


def draw_face(canvas, img, c, uv, face, shade, glow):
    (p0, p1, p2) = [project(p)[:2] for p in c]
    if uv is None:
        uv = [0, 0, 16, 16]
    u1, v1, u2, v2 = [k * S for k in uv]
    src = img.crop((int(min(u1, u2)), int(min(v1, v2)), int(max(u1, u2)) or 1, int(max(v1, v2)) or 1))
    if u2 < u1:
        src = src.transpose(Image.FLIP_LEFT_RIGHT)
    if v2 < v1:
        src = src.transpose(Image.FLIP_TOP_BOTTOM)
    if src.width < 1 or src.height < 1:
        return
    if not glow:
        r, g, b, a = src.split()
        src = Image.merge('RGBA', [ch.point(lambda v: int(v * shade)) for ch in (r, g, b)] + [a])
    # affine: src (u, v) -> screen p0 + u/W*(p1-p0) + v/H*(p2-p0); PIL wants screen -> src
    W, H = src.width, src.height
    ax, ay = (p1[0] - p0[0]) / W, (p1[1] - p0[1]) / W
    bx, by = (p2[0] - p0[0]) / H, (p2[1] - p0[1]) / H
    det = ax * by - bx * ay
    if abs(det) < 1e-9:
        return
    ia, ib, ic, id_ = by / det, -bx / det, -ay / det, ax / det
    data = (ia, ib, -(ia * p0[0] + ib * p0[1]), ic, id_, -(ic * p0[0] + id_ * p0[1]))
    layer = src.transform(canvas.size, Image.AFFINE, data, resample=Image.NEAREST)
    canvas.alpha_composite(layer)


def main():
    out, names = sys.argv[1], sys.argv[2:]
    sheet = Image.new('RGBA', (SIZE * len(names), SIZE + 20), (90, 110, 130, 255))
    d = ImageDraw.Draw(sheet)
    for i, name in enumerate(names):
        canvas = Image.new('RGBA', (SIZE, SIZE), (0, 0, 0, 0))
        render(name, canvas)
        sheet.alpha_composite(canvas, (i * SIZE, 0))
        d.text((i * SIZE + 8, SIZE + 4), name, fill=(255, 255, 255))
    sheet.save(out)


if __name__ == '__main__':
    main()
