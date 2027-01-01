"""Ohmworks 2.1.0 "machine faces": sides, tops and backs per machine family, with a class stripe.

usage: python -I tools/graphics.py [--preview OUT.png]

Draws over the old generic plates kept in tools/art/ (machine_side/top/back.png), so it can be rerun at any time
and gives the same result. Writes <machine>_side/_top/_back.png into the mod's block textures.
The machine classes come from tools/art/machine_classes.txt (the GameTest dumpMachineClasses writes it to
run/machine_classes.txt; copy it here when a class changes).
"""
import os
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ART = os.path.join(ROOT, 'tools', 'art')
OUT = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'ohmworks', 'textures', 'block')


def rgb(h):
    h = h.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)


# the plate's own colours
DARK = rgb('181d27')
SHADOW = rgb('555e66')
MID = rgb('707d86')
PLATE = rgb('95a6af')
LIGHT = rgb('b5c1c9')
SHINE = rgb('d2dbe0')
SLOT = rgb('262d38')

# class stripe: light row over dark row
CLASS = {
    'I': (rgb('7ad66f'), rgb('3f8f3a')),
    'II': (rgb('f5d04a'), rgb('b8901a')),
    'III': (rgb('f59a3c'), rgb('b0581c')),
    'IV': (rgb('e5534b'), rgb('962a26')),
    'V': (rgb('b07ae6'), rgb('6a3a9e')),
}

FAMILY = {
    'panel': ['crusher', 'press', 'wire_mill', 'cutter', 'bender', 'mixer', 'centrifuge', 'quarry', 'conveyor_drive',
              'transfer_arm', 'item_sorter', 'repair_manipulator', 'extruder', 'injection_molder', 'continuous_caster', 'rolling_mill', 'pipe_mill'],
    'heat': ['electric_furnace', 'alloy_smelter', 'caster', 'coke_oven', 'large_blast_furnace', 'hot_stove',
             'oxygen_converter', 'arc_furnace'],
    'fan': ['generator', 'geothermal_generator', 'diesel_generator', 'petrol_generator', 'gas_turbine', 'fuel_cell', 'dynamo', 'flue_scrubber'],
    'pipe': ['ore_washer', 'electrolyzer', 'chemical_reactor', 'electrolytic_bath', 'refinery', 'cracker', 'polymerizer',
             'desalter', 'evaporator', 'hydrotreater', 'gas_separator', 'coker', 'vacuum_distiller', 'flare_stack', 'pumping_station', 'pipeline_terminal',
             'remediation_station', 'hydroponics', 'gas_holder', 'cryo_cooler', 'vacuum_pump', 'helium_liquefier'],
    'terminal': ['battery_box', 'energy_cell', 'small_transformer', 'medium_transformer', 'resonance_receiver',
                 'wind_turbine', 'river_turbine', 'capacitor_bank'],
    'clean': ['assembler', 'controller'],
    'steam': ['boiler', 'millstone', 'crank_press', 'lathe', 'power_hammer'],
}


def classes():
    out = {}
    with open(os.path.join(ART, 'machine_classes.txt'), encoding='utf-8') as fh:
        for line in fh:
            name, kind, cls = line.split()
            out[name] = cls if cls in CLASS else None
    return out


def base(face):
    return Image.open(os.path.join(ART, 'machine_%s.png' % face)).convert('RGBA')


def px(img, x, y, c):
    img.putpixel((x, y), c)


def hline(img, x0, x1, y, c):
    for x in range(x0, x1 + 1):
        img.putpixel((x, y), c)


def vline(img, x, y0, y1, c):
    for y in range(y0, y1 + 1):
        img.putpixel((x, y), c)


def rect(img, x0, y0, x1, y1, c):
    for y in range(y0, y1 + 1):
        hline(img, x0, x1, y, c)


def clear_plate(img, x0=3, y0=3, x1=12, y1=11):
    """An even plate where the family's details go, keeping the frame, bevel and rivets."""
    rect(img, x0, y0, x1, y1, PLATE)


def bronze(img):
    """The plate in bronze, the frame stays."""
    ramp = [(0x55, rgb('5a3a1c')), (0x70, rgb('7a5226')), (0x88, rgb('9c6a30')), (0x95, rgb('b07a38')),
            (0xb5, rgb('c8924a')), (0xff, rgb('e0b070'))]
    for y in range(2, 14):
        for x in range(2, 14):
            r, g, b, a = img.getpixel((x, y))
            if b > 60 and abs(r - b) < 60 and r > 60:  # plate greys, not the dark frame or colours
                for lim, col in ramp:
                    if r <= lim:
                        img.putpixel((x, y), col)
                        break


def stripe(img, cls):
    if cls:
        light, dark = CLASS[cls]
        hline(img, 2, 13, 12, light)
        hline(img, 2, 13, 13, dark)


# ------------------------------------------------------------------ sides
def side_panel(img):
    """An access door: hinges on the left, a handle on the right."""
    clear_plate(img)
    rect(img, 4, 3, 11, 10, LIGHT)
    hline(img, 4, 11, 3, SHINE)
    hline(img, 4, 11, 10, MID)
    vline(img, 11, 3, 10, MID)
    for y in (4, 9):
        px(img, 3, y, DARK)
        px(img, 4, y, SHADOW)
    vline(img, 10, 6, 7, DARK)
    px(img, 9, 6, SHINE)


def side_vents(img, glow=None):
    clear_plate(img)
    for y in (4, 6, 8, 10):
        hline(img, 4, 11, y, SLOT)
        hline(img, 4, 11, y + 1, LIGHT)
        if glow:
            hline(img, 5, 10, y, glow)
    vline(img, 3, 4, 11, MID)
    vline(img, 12, 4, 11, MID)


def side_heat(img):
    side_vents(img, rgb('8a3a1e'))
    for x in (6, 9):
        px(img, x, 8, rgb('e0662a'))
        px(img, x, 10, rgb('c0501e'))


def side_fan(img):
    """A round fan grille."""
    clear_plate(img)
    ring = [(6, 3), (7, 3), (8, 3), (9, 3), (5, 4), (10, 4), (4, 5), (11, 5), (4, 6), (11, 6), (4, 7), (11, 7),
            (4, 8), (11, 8), (5, 9), (10, 9), (6, 10), (7, 10), (8, 10), (9, 10)]
    rect(img, 5, 4, 10, 9, SLOT)
    rect(img, 4, 5, 11, 8, SLOT)
    for x, y in ring:
        px(img, x, y, SHADOW)
    for x, y in [(7, 5), (8, 5), (6, 6), (9, 7), (7, 8), (8, 8), (6, 7), (9, 6)]:
        px(img, x, y, MID)
    rect(img, 7, 6, 8, 7, LIGHT)
    hline(img, 6, 9, 11, SHINE)


def side_pipe(img):
    """A pipe running up the side, with flanges and a valve wheel."""
    clear_plate(img)
    vline(img, 5, 2, 13, SHADOW)
    vline(img, 6, 2, 13, LIGHT)
    vline(img, 7, 2, 13, PLATE)
    vline(img, 8, 2, 13, MID)
    for y in (4, 10):
        hline(img, 4, 9, y, DARK)
        hline(img, 4, 9, y + 1, MID)
    red, dred = rgb('c8423a'), rgb('7a2420')
    for x, y in [(10, 6), (11, 6), (12, 7), (12, 8), (11, 9), (10, 9), (9, 8), (9, 7)]:
        px(img, x, y, red)
    px(img, 10, 7, dred)
    px(img, 11, 8, dred)
    px(img, 10, 8, DARK)
    px(img, 11, 7, DARK)


def side_terminal(img):
    """Two ceramic insulators with copper caps and a lightning sign between them."""
    clear_plate(img)
    white, grey, copper = rgb('ece8e0'), rgb('bdb6aa'), rgb('c8783a')
    for x in (4, 10):
        hline(img, x, x + 1, 3, copper)
        for i, y in enumerate(range(4, 10)):
            hline(img, x, x + 1, y, white if i % 2 == 0 else grey)
        hline(img, x - 0, x + 1, 10, SHADOW)
    yellow, black = rgb('f2c230'), rgb('1c1c1c')
    for x, y in [(8, 4), (7, 5), (7, 6), (8, 6), (8, 7), (7, 8)]:
        px(img, x, y, yellow)
    for x, y in [(7, 4), (6, 6), (9, 6), (8, 8)]:
        px(img, x, y, black)


def side_clean(img):
    """A smooth panel with a seam and a row of status lamps."""
    clear_plate(img)
    rect(img, 3, 3, 12, 11, LIGHT)
    hline(img, 3, 12, 7, MID)
    hline(img, 3, 12, 8, SHINE)
    for x, c in [(5, rgb('5ad65a')), (7, rgb('f2b630')), (9, SLOT)]:
        px(img, x, 4, c)
        px(img, x, 5, DARK)
    hline(img, 4, 11, 10, PLATE)


def side_steam(img):
    """Bronze with rows of rivets and a pressure gauge."""
    bronze(img)
    face, needle, rim = rgb('efe6cf'), rgb('b02a20'), rgb('3a2410')
    for x in range(3, 13, 2):
        px(img, x, 3, rgb('e0b070'))
        px(img, x, 11, rgb('5a3a1c'))
    rect(img, 6, 5, 9, 8, face)
    for x, y in [(6, 5), (9, 5), (6, 8), (9, 8)]:
        px(img, x, y, rim)
    hline(img, 7, 8, 4, rim)
    hline(img, 7, 8, 9, rim)
    vline(img, 5, 6, 7, rim)
    vline(img, 10, 6, 7, rim)
    px(img, 7, 7, needle)
    px(img, 8, 6, needle)


SIDE = {'panel': side_panel, 'heat': side_heat, 'fan': side_fan, 'pipe': side_pipe, 'terminal': side_terminal,
        'clean': side_clean, 'steam': side_steam}


# ------------------------------------------------------------------ tops
def top_hatch(img):
    clear_plate(img, 3, 3, 12, 12)
    rect(img, 5, 5, 10, 10, LIGHT)
    hline(img, 5, 10, 5, SHINE)
    hline(img, 5, 10, 10, SHADOW)
    vline(img, 10, 5, 10, SHADOW)
    for x, y in [(4, 4), (11, 4), (4, 11), (11, 11)]:
        px(img, x, y, DARK)


def top_grille(img, glow=None):
    clear_plate(img, 3, 3, 12, 12)
    for y in range(4, 12, 2):
        hline(img, 4, 11, y, SLOT)
        if glow:
            hline(img, 6, 9, y, glow)
    vline(img, 7, 4, 11, MID)


def top_fan(img):
    clear_plate(img, 3, 3, 12, 12)
    rect(img, 5, 4, 10, 11, SLOT)
    rect(img, 4, 5, 11, 10, SLOT)
    for x, y in [(7, 5), (8, 5), (5, 7), (5, 8), (10, 7), (10, 8), (7, 10), (8, 10), (6, 6), (9, 9)]:
        px(img, x, y, MID)
    rect(img, 7, 7, 8, 8, LIGHT)


def top_ports(img):
    """Two pipe flanges seen from above."""
    clear_plate(img, 3, 3, 12, 12)
    for cx, cy in ((5, 5), (10, 10)):
        rect(img, cx - 1, cy - 1, cx + 1, cy + 1, SHADOW)
        px(img, cx, cy, SLOT)
        for dx, dy in [(-2, 0), (2, 0), (0, -2), (0, 2)]:
            px(img, cx + dx, cy + dy, DARK)


def top_terminals(img):
    clear_plate(img, 3, 3, 12, 12)
    white, copper = rgb('ece8e0'), rgb('c8783a')
    for cx in (5, 10):
        rect(img, cx - 1, 6, cx + 1, 8, white)
        px(img, cx, 7, copper)
        hline(img, cx - 1, cx + 1, 9, SHADOW)


def top_clean(img):
    clear_plate(img, 3, 3, 12, 12)
    rect(img, 3, 3, 12, 12, LIGHT)
    hline(img, 3, 12, 7, MID)
    vline(img, 7, 3, 12, MID)


def top_steam(img):
    bronze(img)
    for x in range(3, 13, 3):
        for y in range(3, 13, 3):
            px(img, x, y, rgb('5a3a1c'))
    rect(img, 6, 6, 9, 9, rgb('3a2410'))
    rect(img, 7, 7, 8, 8, SLOT)


TOP = {'panel': top_hatch, 'heat': lambda i: top_grille(i, rgb('8a3a1e')), 'fan': top_fan, 'pipe': top_ports,
       'terminal': top_terminals, 'clean': top_clean, 'steam': top_steam}


def back(img, family):
    if family == 'steam':
        bronze(img)


def main():
    cls = classes()
    made = []
    for family, names in FAMILY.items():
        for name in names:
            c = None if family == 'steam' else cls.get(name)
            side = base('side')
            SIDE[family](side)
            stripe(side, c)
            top = base('top')
            TOP[family](top)
            bk = base('back')
            back(bk, family)
            stripe(bk, c)
            for face, img in (('side', side), ('top', top), ('back', bk)):
                img.save(os.path.join(OUT, '%s_%s.png' % (name, face)))
            made.append((name, family, c))
    print(len(made), 'machines')
    if '--preview' in sys.argv:
        preview(made, sys.argv[sys.argv.index('--preview') + 1])


def preview(made, path):
    """Per machine: front, side, top, back at 4x, one row per family."""
    from PIL import ImageDraw
    s = 64
    fams = list(FAMILY)
    width = max(len(FAMILY[f]) for f in fams)
    img = Image.new('RGBA', (width * (4 * s + 12), len(fams) * (s + 14)), (50, 50, 50, 255))
    d = ImageDraw.Draw(img)
    for row, fam in enumerate(fams):
        for col, name in enumerate(FAMILY[fam]):
            x0, y0 = col * (4 * s + 12), row * (s + 14)
            for i, face in enumerate(('front', 'side', 'top', 'back')):
                p = os.path.join(OUT, '%s_%s.png' % (name, face))
                if os.path.exists(p):
                    t = Image.open(p).convert('RGBA').crop((0, 0, 16, 16)).resize((s, s), Image.NEAREST)
                    img.paste(t, (x0 + i * s, y0), t)
            d.text((x0, y0 + s), name, fill=(230, 230, 230))
    img.save(path)


if __name__ == '__main__':
    main()
