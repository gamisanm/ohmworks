"""Ohmworks 2.4.0: item art. Plates, casting molds, injection molds, extrusion dies and upgrades.

usage: <voltworks venv python> -I tools/items.py [sheet OUT.png]

- Plates: one thin square sheet drawn here in grey, tinted onto each metal's ramp (voltworks/tools/pixel.py METAL;
  a metal with no ramp there keeps the colours of its old plate texture, taken from tools/art/items/old).
- Casting molds (fired clay) and injection molds (blue steel, guide pins, a sprue) are drawn here seen from above,
  so the cavity's shape reads at 16 px.
- Extrusion dies and upgrades are PixelLab picks, kept in tools/art/items/picks.
The first run keeps the old textures in tools/art/items/old.
"""
import os
import shutil
import sys

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
VOLT = os.path.join(os.path.dirname(ROOT), 'voltworks', 'tools')
sys.path.insert(0, VOLT)
from pixellab_tint import tint  # noqa: E402
from pixel import METAL  # noqa: E402

ITEMS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'ohmworks', 'textures', 'item')
ART = os.path.join(ROOT, 'tools', 'art', 'items')
OLD, PICKS = os.path.join(ART, 'old'), os.path.join(ART, 'picks')
CAND = os.path.join(VOLT, 'pixellab', 'candidates')

PLATES = ['aluminium', 'bronze', 'chrome', 'copper', 'electrolytic_copper', 'electrum', 'gold', 'invar', 'iron',
          'lead', 'nichrome', 'silicon_steel', 'stainless_steel', 'steel', 'superconductor', 'tin', 'titanium',
          'tungsten', 'wrought_iron', 'zirconium']
# item name -> PixelLab candidate
PICKED = {
    'breeder_pebbles': 'i30_breeder_pebbles_0',
    'extrusion_die_coating': 'i24_extrusion_die_coating_0',
    'extrusion_die_sheet': 'i24_extrusion_die_sheet_2',
    'extrusion_die_tube': 'i24_extrusion_die_tube_0',
    'upgrade_base': 'i24_upgrade_base_0',
    'upgrade_capacity': 'i24_upgrade_capacity_0',
    'upgrade_speed': 'i24_upgrade_speed_2',
    'upgrade_efficiency': 'i24_upgrade_efficiency_front_1',
    'upgrade_ejector': 'i24_upgrade_ejector_front_2',
    'polypropylene_pellets': 'i30_polypropylene_pellets_0',
    'paraffin': 'i30_paraffin_0',
    'lithium_carbonate': 'i30_lithium_carbonate_0',
    'petroleum_coke': 'i30_petroleum_coke_1',
    'coke': 'i30_coke_2',
    'pig_iron': 'i30_pig_iron_2',
    'slag': 'i30_slag_1',
    'scrap': 'i30_scrap_2',
    'graphite_rod': 'i30_graphite_rod_0',
    'steel_slab': 'i30_steel_slab_2',
    'steel_bloom': 'i30_steel_bloom_2',
    'steel_billet': 'i30_steel_billet_0',
    'steel_coil': 'i30_steel_coil_2',
    'steel_beam': 'i30_steel_beam_2',
    'steel_rail': 'i30_steel_rail_1',
    'wire_rod': 'i30_wire_rod_2',
}


def hexes(*cs):
    return [tuple(int(c[i:i + 2], 16) for i in (1, 3, 5)) for c in cs]


CLAY = hexes('#2b1d15', '#5e4434', '#86644d', '#a58065', '#c19d7f', '#ddc0a0')
STEEL = hexes('#10141d', '#263045', '#3a4862', '#52647f', '#7085a3', '#a3b5cf')


# ------------------------------------------------------------------ plates
def plate_form():
    """A thin square sheet seen a little from above: its rows lean right towards the back, and its front edge
    shows the sheet's thickness. Grey levels 0 (outline), 80..240."""
    tone = {}
    top, bottom, width = 3, 11, 10
    for y in range(top, bottom + 1):
        x0 = 2 + (bottom - y) // 3
        for x in range(x0, x0 + width):
            u, v = (x - x0) / (width - 1), (y - top) / (bottom - top)
            k = 4 if u + v < 0.7 else 3 if u + v < 1.3 else 2
            if y == top or x == x0:
                k = 5
            elif x == x0 + width - 1:
                k = 2
            elif (x - x0) + (y - top) in (6, 7) and 1 < y - top < 7:
                k = 5
            tone[(x, y)] = k
    x0 = 2
    for x in range(x0, x0 + width):
        tone[(x, bottom + 1)] = 1
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for (x, y), k in tone.items():
        g = 40 + 40 * k
        img.putpixel((x, y), (g, g, g, 255))
    for y in range(16):
        for x in range(16):
            if (x, y) not in tone and any((x + dx, y + dy) in tone for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                img.putpixel((x, y), (0, 0, 0, 255))
    return img


def ramp_of(metal):
    if metal in METAL:
        return [tuple(int(v) for v in c) for c in METAL[metal]]
    old = np.array(Image.open(os.path.join(OLD, 'plate_' + metal + '.png')).convert('RGBA')).reshape(-1, 4)
    cols = old[old[:, 3] > 0][:, :3].astype(float)
    lum = cols @ [0.299, 0.587, 0.114]
    cols = cols[np.argsort(lum)]
    return [tuple(int(v) for v in cols[int(q * (len(cols) - 1))]) for q in (0.0, 0.12, 0.35, 0.6, 0.85, 1.0)]


# ------------------------------------------------------------------ molds
def grid(rows):
    return {(x, y) for y, row in enumerate(rows) for x, ch in enumerate(row) if ch == '#'}


def centered(cells):
    xs, ys = [c[0] for c in cells], [c[1] for c in cells]
    ox, oy = 8 - (min(xs) + max(xs) + 1) // 2, 8 - (min(ys) + max(ys) + 1) // 2
    return {(x + ox, y + oy) for x, y in cells}


SHAPES = {
    'plate': grid(['########'] * 6),
    'rod': grid(['        ##', '       ###', '      ### ', '     ###  ', '    ###   ', '   ###    ', '  ###     ',
                 ' ###      ', '###       ', '##        ']),
    'gear': grid(['   #  #   ', '  ######  ', ' ######## ', '####..####', ' ##....## ', ' ##....## ', '####..####',
                  ' ######## ', '  ######  ', '   #  #   ']),
    'bulb': grid(['  ####  ', ' ###### ', '########', '########', '########', ' ###### ', '  ####  ', '   ##   ',
                  '  ####  ', '  ####  ']),
    'panel': grid(['#########'] * 7),
    'grate': grid(['## ## ##', '## ## ##', '        ', '## ## ##', '## ## ##', '        ', '## ## ##', '## ## ##']),
    'board': grid(['#########'] * 5 + ['# # # # #']),
}


def mold(shape, ramp, steel):
    """A block seen from above with the shape sunk into it; light from the top left."""
    cav = centered(SHAPES[shape])
    if steel:
        top = min(y for _, y in cav)
        cav |= {(8, y) for y in range(3, top)} | {(7, y) for y in range(3, top)}  # the sprue the plastic comes in by
    rng = np.random.default_rng(7 if steel else 3)
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y in range(1, 15):
        for x in range(1, 15):
            if x in (1, 14) or y in (1, 14):
                c = ramp[0]
            elif (x, y) in cav:
                above, left = (x, y - 1) in cav, (x - 1, y) in cav
                below, right = (x, y + 1) in cav, (x + 1, y) in cav
                c = ramp[0] if not above or not left else ramp[3] if not below or not right else ramp[1]
            elif x == 2 or y == 2:
                c = ramp[5]
            elif x == 13 or y == 13:
                c = ramp[2]
            else:
                c = ramp[4] if (x - 1, y) in cav or (x, y - 1) in cav else ramp[3]
                if not steel and rng.random() < 0.22:
                    c = ramp[2] if rng.random() < 0.5 else ramp[4]
            img.putpixel((x, y), c + (255,))
    if steel:
        for px, py in ((3, 3), (12, 3), (3, 12), (12, 12)):  # guide pins
            img.putpixel((px, py), ramp[5] + (255,))
            img.putpixel((px + (1 if px < 8 else -1), py + (1 if py < 8 else -1)), ramp[1] + (255,))
    return img


MOLDS = {'mold_plate': ('plate', False), 'mold_rod': ('rod', False), 'mold_gear': ('gear', False),
         'mold_bulb': ('bulb', False), 'injection_mold_panel': ('panel', True),
         'injection_mold_gear': ('gear', True), 'injection_mold_grate': ('grate', True),
         'injection_mold_board': ('board', True)}


def names():
    return ['plate_' + m for m in PLATES] + list(MOLDS) + list(PICKED)


def main():
    os.makedirs(OLD, exist_ok=True)
    os.makedirs(PICKS, exist_ok=True)
    for n in names():
        if not os.path.exists(os.path.join(OLD, n + '.png')) and os.path.exists(os.path.join(ITEMS, n + '.png')):
            shutil.copy(os.path.join(ITEMS, n + '.png'), os.path.join(OLD, n + '.png'))
    form = plate_form()
    form.save(os.path.join(ART, 'plate_form.png'))
    for m in PLATES:
        tint(form, ramp_of(m)).save(os.path.join(ITEMS, 'plate_' + m + '.png'))
    for n, (shape, steel) in MOLDS.items():
        mold(shape, STEEL if steel else CLAY, steel).save(os.path.join(ITEMS, n + '.png'))
    for n, cand in PICKED.items():
        src = os.path.join(CAND, cand + '.png')
        if os.path.exists(src):
            shutil.copy(src, os.path.join(PICKS, n + '.png'))
        Image.open(os.path.join(PICKS, n + '.png')).convert('RGBA').resize((16, 16), Image.NEAREST) \
            .save(os.path.join(ITEMS, n + '.png'))
    print(len(names()), 'item textures')


if __name__ == '__main__':
    main()
