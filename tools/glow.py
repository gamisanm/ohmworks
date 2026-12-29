"""Ohmworks 2.2.0: the lit parts of a working machine's front glow in the dark.

usage: python -I tools/glow.py

For every active machine model (a cube whose north face is <name>_front_active) it writes <name>_front_glow.png:
only the lit pixels (very bright and saturated: fire, screens, lamps; not the frame) of each animation frame, the rest transparent,
with the same .mcmeta. The active model then takes the parent ohmworks:block/machine_glow, which draws that mask as
a second layer at full light (Forge's forge_data block_light/sky_light), so it shines at night but gives no light.
Rerun after the fronts change (tools/fronts.py, tools/port_assets.py).
"""
import json
import os
import shutil

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'ohmworks')
MODELS = os.path.join(ASSETS, 'models', 'block')
TEX = os.path.join(ASSETS, 'textures', 'block')
PARENT = 'ohmworks:block/machine_glow'
FULL = {'block_light': 15, 'sky_light': 15, 'ambient_occlusion': False}
# fronts whose bright colours are matter, not lamps: water, gas, powder, copper, a workpiece
NO_GLOW = {'gas_holder', 'ore_washer', 'mixer', 'wire_mill', 'lathe'}


def template():
    faces = {f: {'texture': '#' + f, 'cullface': f} for f in ('down', 'up', 'north', 'south', 'west', 'east')}
    model = {
        'parent': 'block/block',
        'render_type': 'minecraft:cutout',
        'textures': {'particle': '#north'},
        'elements': [
            {'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': faces},
            {'from': [0, 0, 0], 'to': [16, 16, 16],
             'faces': {'north': {'texture': '#glow', 'cullface': 'north', 'forge_data': FULL}}},
        ],
    }
    with open(os.path.join(MODELS, 'machine_glow.json'), 'w', encoding='utf-8') as fh:
        json.dump(model, fh, indent=2)


def lit_mask(frame):
    a = frame.astype(float)
    mx, mn = a[..., :3].max(-1), a[..., :3].min(-1)
    sat = (mx - mn) / np.maximum(mx, 1)
    lit = (a[..., 3] > 0) & (sat > 0.45) & (mx > 200)
    lit[:2, :] = lit[-2:, :] = False  # never the frame round the face
    lit[:, :2] = lit[:, -2:] = False
    return lit


def glow(active, out):
    """The lit pixels of every frame; a pixel lit in any frame glows in all of them."""
    a = np.array(Image.open(active).convert('RGBA'))
    w = a.shape[1]
    frames = [a[i:i + w] for i in range(0, a.shape[0], w)]
    mask = np.zeros((w, w), bool)
    for f in frames:
        mask |= lit_mask(f)
    if mask.sum() == 0:
        return 0
    res = np.zeros_like(a)
    for i, f in enumerate(frames):
        g = res[i * w:(i + 1) * w]
        g[mask] = f[mask]
    Image.fromarray(res, 'RGBA').save(out)
    meta = active + '.mcmeta'
    if os.path.exists(meta):
        shutil.copyfile(meta, out + '.mcmeta')
    return int(mask.sum())


def main():
    template()
    done, skipped = [], []
    for fn in sorted(os.listdir(MODELS)):
        if not fn.endswith('_active.json'):
            continue
        path = os.path.join(MODELS, fn)
        with open(path, encoding='utf-8') as fh:
            model = json.load(fh)
        north = model.get('textures', {}).get('north', '')
        if model.get('parent') not in ('block/cube', PARENT) or not north.endswith('_front_active'):
            skipped.append(fn)
            continue
        name = north.split('/')[-1][:-len('_front_active')]
        active = os.path.join(TEX, name + '_front_active.png')
        out = os.path.join(TEX, name + '_front_glow.png')
        lit = 0 if name in NO_GLOW else glow(active, out)
        if lit == 0:
            skipped.append(fn + ' (nothing lit)')
            if model.get('parent') == PARENT:  # the front changed and lost its lamps
                model['parent'] = 'block/cube'
                model['textures'].pop('glow', None)
            for p in (out, out + '.mcmeta'):
                if os.path.exists(p):
                    os.remove(p)
        else:
            model['parent'] = PARENT
            model['textures']['glow'] = 'ohmworks:block/%s_front_glow' % name
            done.append((name, lit))
        with open(path, 'w', encoding='utf-8') as fh:
            json.dump(model, fh, indent=2)
    print(len(done), 'glowing fronts;', len(skipped), 'skipped')
    for name, lit in done:
        print('  %-24s %3d px' % (name, lit))
    for s in skipped:
        print('  skip', s)


if __name__ == '__main__':
    main()
