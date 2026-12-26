"""Textures in the classic industrial style: 16x16 pixel art, light grey riveted casings, flat colors.

Same functions as textures.py, so gen_assets.py can use either. Shapes are distance fields sampled once per
pixel; light comes from the top left: a lighter rim on the top and left of every shape, a darker one on the
bottom and right, and a dark outline around items.
"""
import math

import numpy as np
from PIL import Image

from relief import box, disc, gear, poly, polar, rect, rgb, ring, segment

TAU = 2 * math.pi
FRAMES = 8


def ramp(*colors):
    return np.array([rgb(c) for c in colors])


# Each ramp runs from the outline color to the brightest highlight.
METAL = {
    "copper": ramp("#3b1608", "#7a3315", "#b4561f", "#d9773a", "#f09a5c", "#ffc89a"),
    "tin": ramp("#2c3538", "#5d6e73", "#8da2a8", "#b5c8cc", "#d6e5e8", "#ffffff"),
    "lead": ramp("#1b1c2e", "#393c5e", "#575c88", "#787eab", "#9da3cb", "#ccd0ee"),
    "silver": ramp("#36404c", "#6c7b8d", "#9eadbd", "#c6d3df", "#e6eef5", "#ffffff"),
    "nickel": ramp("#34301d", "#655f42", "#958d66", "#bdb58d", "#ddd7b5", "#fffbe0"),
    "iron": ramp("#363636", "#6b6a69", "#9a9896", "#c4c2c0", "#e4e3e1", "#ffffff"),
    "gold": ramp("#5a2b05", "#a05d0f", "#d9921b", "#f5c033", "#ffe36e", "#fffbd0"),
    "bronze": ramp("#3a1d0a", "#704010", "#a3691d", "#c98f31", "#e6b657", "#ffe3a0"),
    "steel": ramp("#15191e", "#333c45", "#535f6b", "#74818d", "#9caab5", "#d2dde4"),
    "invar": ramp("#222c22", "#495743", "#71836a", "#9aab90", "#c0cfb6", "#eef6e6"),
    "electrum": ramp("#4e3d0c", "#8b7523", "#c0a93d", "#e5d262", "#f7ed9b", "#fffde0"),
    "coal": ramp("#050506", "#141418", "#24242a", "#36363e", "#4e4e58", "#80808c"),
}
def color_ramp(color):
    """A ramp for a material that has no hand-picked one: its color in the middle, shades around it."""
    c = np.array(rgb(color), float)
    shades = [c * 0.22, c * 0.45, c * 0.72, c, c + (255 - c) * 0.4, c + (255 - c) * 0.78]
    return np.clip(np.array(shades), 0, 255)


def _load_materials():
    import json
    from pathlib import Path
    path = Path(__file__).resolve().parent.parent / "src/main/resources/assets/ohmworks/materials.json"
    for entry in json.loads(path.read_text(encoding="utf-8"))["materials"]:
        METAL.setdefault(entry["name"], color_ramp(entry["color"]))


_load_materials()


CASE = ramp("#2b2b2b", "#555555", "#7f7f7f", "#a2a2a2", "#bdbdbd", "#d3d3d3", "#ececec")
STEEL = ramp("#17191c", "#33373c", "#4c5258", "#646b72", "#7d858c", "#9aa2a9", "#c2c9cf")
DARK = ramp("#0b0b0c", "#18191b", "#25272a", "#34373b", "#474b50", "#62676d")
RUBBER = ramp("#070708", "#121315", "#1e2023", "#2c2f33", "#3f4348", "#5e646b")
BRICK = ramp("#2e130c", "#5c2b1d", "#87452f", "#a85f45", "#c47e63", "#e3a68c")
MORTAR = ramp("#2a221e", "#4a3e38", "#6b5e57", "#887b73", "#a39890", "#c2b8b0")
STONE = ramp("#2a2a2a", "#4a4a4a", "#686868", "#828282", "#9b9b9b", "#b8b8b8")
WOOD = ramp("#24150a", "#462b12", "#68431f", "#8a5d2e", "#ab7a43", "#cfa066")
PCB = ramp("#05170b", "#0c3318", "#165526", "#227838", "#3a9e56", "#7fd697")
PCB_BLUE = ramp("#06102a", "#0d2152", "#173a80", "#2554ad", "#3f78d6", "#8cbaff")
YELLOW = ramp("#4d2f05", "#93620a", "#d09412", "#f4c026", "#ffdf63", "#fff6c2")
ORANGE = ramp("#401006", "#8a220c", "#c73e16", "#ec5e26", "#ff8d53", "#ffd2b0")
RED = ramp("#2c0404", "#6e0b0b", "#bb1c15", "#f24432", "#ff8e74", "#ffe2d4")
GREEN = ramp("#06260d", "#0e5c20", "#20a23b", "#4fe26c", "#aaffb6", "#ffffff")
BLUE = ramp("#051a40", "#0b377b", "#1762c3", "#3192f2", "#7ec2ff", "#e8f6ff")
WATER = ramp("#071841", "#10327b", "#1d55b3", "#327edf", "#6cb1f6", "#e2f6ff")
FIRE = ramp("#4c0b02", "#aa2105", "#e9520d", "#ff8f20", "#ffcb4c", "#fff7c2")
LAVA = ramp("#3c0702", "#8c1b04", "#da420b", "#ff7c19", "#ffb73c", "#ffec9c")
PLASMA = ramp("#07214b", "#0d4b90", "#1b87d1", "#4ac5f6", "#a4edff", "#ffffff")
SOLAR = ramp("#040b20", "#0b2050", "#13377f", "#1e51b0", "#3d7de2", "#aad4ff")
SOLAR_2 = ramp("#130520", "#2d0d57", "#4b1b8c", "#6e31bf", "#9d5eee", "#e4c6ff")
SILICON = ramp("#0b0f1d", "#1b2442", "#2d3c68", "#44568c", "#6d81b6", "#c4d3f6")

ACCENT = {  # small colored details of each machine
    "generator": FIRE, "geothermal_generator": LAVA, "wind_turbine": CASE, "solar_panel": PLASMA,
    "advanced_solar_panel": SOLAR_2, "battery_box": YELLOW, "energy_cell": PLASMA, "crusher": YELLOW,
    "ore_washer": WATER, "centrifuge": GREEN, "electric_furnace": RED, "press": YELLOW, "wire_mill": ORANGE,
    "alloy_smelter": FIRE, "electrolyzer": BLUE, "small_transformer": YELLOW, "medium_transformer": ORANGE,
}
VENTED = ("generator", "electric_furnace", "alloy_smelter", "geothermal_generator")


# ---------------------------------------------------------------- canvas

def neighbour(m, dx, dy):
    """Value of the pixel at (x + dx, y + dy); outside the image counts as empty."""
    out = np.zeros_like(m)
    h, w = m.shape[:2]
    out[max(-dy, 0):h - max(dy, 0), max(-dx, 0):w - max(dx, 0)] = m[max(dy, 0):h - max(-dy, 0) or None,
                                                                     max(dx, 0):w - max(-dx, 0) or None]
    return out


class Px:
    def __init__(self, width=16, height=16):
        rows, columns = np.mgrid[0:height, 0:width]
        self.x, self.y = columns + 0.5, rows + 0.5
        self.rgb = np.zeros((height, width, 3))
        self.a = np.zeros((height, width), bool)

    def paint(self, mask, colors, tone):
        mask = np.asarray(mask, bool)
        index = np.clip(np.rint(np.broadcast_to(np.asarray(tone, float), mask.shape)), 0, len(colors) - 1).astype(int)
        self.rgb[mask] = colors[index][mask]
        self.a |= mask
        return mask

    def shape(self, d, colors, tone=3, bevel=1, sunk=False):
        """A flat area with a light rim at the top left and a dark one at the bottom right (or the other way)."""
        m = d if d.dtype == bool else d < 0
        self.paint(m, colors, tone)
        if bevel:
            lit = m & (~neighbour(m, 0, -1) | ~neighbour(m, -1, 0))
            dim = m & (~neighbour(m, 0, 1) | ~neighbour(m, 1, 0))
            up, down = (-bevel, bevel) if sunk else (bevel, -bevel)
            self.paint(lit & ~dim, colors, tone + up)
            self.paint(dim & ~lit, colors, tone + down)
        return m

    def hole(self, d, colors=DARK, tone=1):
        """A dark opening: its top and left inner edge in shadow, the rim below catches light."""
        m = d if d.dtype == bool else d < 0
        self.paint(m, colors, tone)
        self.paint(m & (~neighbour(m, 0, -1) | ~neighbour(m, -1, 0)), colors, tone - 1)
        return m

    def dot(self, x, y, colors, tone):
        self.rgb[y, x] = colors[tone]
        self.a[y, x] = True

    def outline(self, darkness=0.32):
        """A dark line around everything drawn, tinted by what it surrounds."""
        add = np.zeros_like(self.rgb)
        count = np.zeros(self.a.shape)
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            near = neighbour(self.a, dx, dy) & ~self.a
            add[near] += neighbour(self.rgb, dx, dy)[near]
            count[near] += 1
        ring_ = count > 0
        self.rgb[ring_] = add[ring_] / count[ring_, None] * darkness + np.array([6, 5, 12]) * (1 - darkness)
        self.a |= ring_
        return self

    def image(self):
        return Image.fromarray(np.dstack([np.clip(self.rgb, 0, 255), self.a * 255]).astype(np.uint8), "RGBA")


def lit(x, y, cx, cy, r, base=3, spread=1.6):
    """Tones of a rounded surface lit from the top left."""
    return base + np.clip(-((x - cx) + (y - cy)) / max(r, 0.5) * spread / 2, -spread, spread)


# ---------------------------------------------------------------- casings

def casing(colors=CASE, seams=True, rivets=True):
    """The common machine housing: a dark edge, a light frame and four riveted panels."""
    p = Px()
    x, y = p.x, p.y
    p.paint(np.ones((16, 16), bool), colors, 4)
    p.shape(rect(x, y, 1, 1, 15, 15), colors, 4, bevel=1)
    p.paint((x < 1) | (y < 1) | (x > 15) | (y > 15), colors, 1)
    if seams:
        p.paint((np.abs(x - 7.5) < 0.5) & (y > 2) & (y < 14), colors, 3)
        p.paint((np.abs(x - 8.5) < 0.5) & (y > 2) & (y < 14), colors, 5)
        p.paint((np.abs(y - 7.5) < 0.5) & (x > 2) & (x < 14), colors, 3)
        p.paint((np.abs(y - 8.5) < 0.5) & (x > 2) & (x < 14), colors, 5)
    if rivets:
        for cx in (2, 13):
            for cy in (2, 13):
                p.dot(cx, cy, colors, 2)
                p.dot(min(cx + 1, 14), min(cy + 1, 14), colors, 5)
    return p


def machine_casing():
    return casing().image()


def steel_casing():
    p = casing(STEEL, seams=False)
    x, y = p.x, p.y
    brace = (segment(x, y, 2.5, 2.5, 13.5, 13.5, 2.2) < 0) | (segment(x, y, 13.5, 2.5, 2.5, 13.5, 2.2) < 0)
    p.shape(brace & (rect(x, y, 2, 2, 14, 14) < 0), STEEL, 5)
    p.shape(disc(x, y, 8, 8, 2.1), STEEL, 4)
    p.dot(7, 7, STEEL, 2)
    return p.image()


def bricks(p):
    x, y = p.x, p.y
    p.paint(np.ones((16, 16), bool), MORTAR, 2)
    rng = np.random.default_rng(5)
    for row in range(4):
        for column in range(-1, 3):
            left = column * 8 + (row % 2) * 4
            p.shape(rect(x, y, left + 0.5, row * 4 + 0.5, left + 7.5, row * 4 + 3.5), BRICK, 3 + rng.integers(-1, 1))


def heat_frame(p):
    x, y = p.x, p.y
    p.shape((x < 1.5) | (y < 1.5) | (x > 14.5) | (y > 14.5), METAL["invar"], 3)
    p.paint((x < 1) | (y < 1) | (x > 15) | (y > 15), METAL["invar"], 1)
    for cx in (1, 14):
        for cy in (1, 14):
            p.dot(cx, cy, METAL["invar"], 5)


def heat_casing():
    p = Px()
    bricks(p)
    heat_frame(p)
    return p.image()


def machine_port():
    frames = []
    for i in range(FRAMES):
        p = casing(seams=False)
        x, y = p.x, p.y
        p.shape(disc(x, y, 8, 8, 5.2), METAL["copper"], 3)
        p.hole(disc(x, y, 8, 8, 3.6))
        glow = 3.6 + 1.1 * math.sin(TAU * i / FRAMES)
        p.paint(disc(x, y, 8, 8, 2.2) < 0, PLASMA, glow - np.hypot(x - 7.6, y - 7.6) * 0.7)
        frames.append(p.image())
    return frames


HATCH_KINDS = {  # glyph, input?, class pips
    "input_bus": ("items", True, 0), "output_bus": ("items", False, 0),
    "input_hatch": ("fluid", True, 0), "output_hatch": ("fluid", False, 0),
    "energy_input_ii": ("energy", True, 2), "energy_input_iii": ("energy", True, 3),
    "energy_output": ("energy", False, 0),
}


def hatch(name):
    """A casing with a sunk window: blue edged for what goes in, orange for what comes out, as on the side marks."""
    glyph, into, pips = HATCH_KINDS[name]
    p = casing(seams=False)
    x, y = p.x, p.y
    edge = MARK["input" if into else "output"]
    p.paint(rect(x, y, 2.5, 2.5, 13.5, 13.5) < 0, edge, 2)
    p.paint(rect(x, y, 2.5, 2.5, 13.5, 3.5) < 0, edge, 4)
    p.paint(rect(x, y, 3.5, 3.5, 12.5, 12.5) < 0, DARK, 1)
    if glyph == "items":
        crate = rect(x, y, 4.5, 5, 11.5, 11) < 0
        p.paint(crate, WOOD, 3)
        p.paint(crate & ((np.abs(x - 8) < 0.6) | (np.abs(y - 8) < 0.6)), WOOD, 1)
        p.paint(rect(x, y, 4.5, 5, 11.5, 6) < 0, WOOD, 4)
    elif glyph == "fluid":
        drop = (disc(x, y, 8, 9, 2.8) < 0) | (poly(x, y, [(8, 3.6), (10.6, 8.2), (5.4, 8.2)]) < 0)
        p.paint(drop, WATER, 3)
        p.paint(drop & (x < 7.2) & (y > 7), WATER, 5)
    elif glyph == "shaft":
        p.shape(gear(x, y, 8, 8, 4, 8, 1.5), STEEL, 4)
        p.shape(disc(x, y, 8, 8, 1.8), BRONZE, 4)
        p.dot(7, 7, DARK, 1)
    else:
        bolt = poly(x, y, [(9.5, 3.8), (5.2, 8.6), (7.8, 8.6), (6.5, 12.2), (10.8, 7.2), (8.2, 7.2)]) < 0
        p.paint(bolt, YELLOW, 4)
        p.paint(bolt & (x > 8.6), YELLOW, 3)
    for k in range(pips):
        px_ = 8 - pips + 2 * k
        p.dot(px_, 14, YELLOW, 4)
    return p.image()


def chimney_side():
    p = casing(STEEL, seams=False)
    x, y = p.x, p.y
    for top in (3.5, 7, 10.5):
        p.paint(rect(x, y, 3.5, top, 12.5, top + 1.5) < 0, DARK, 1)
        p.paint(rect(x, y, 3.5, top + 1.5, 12.5, top + 2) < 0, STEEL, 6)
    return p.image()


def chimney_top():
    p = casing(STEEL, seams=False, rivets=False)
    x, y = p.x, p.y
    p.hole(disc(x, y, 8, 8, 5.2))
    p.paint(disc(x, y, 8, 8, 4.2) < 0, DARK, 0)
    for k in (5.5, 8, 10.5):
        p.paint((np.abs(x - k) < 0.5) & (disc(x, y, 8, 8, 4.6) < 0), STEEL, 4)
    return p.image()


def metal_block(name):
    m = METAL[name]
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 0, 0, 16, 16), m, 3)
    p.shape(rect(x, y, 2, 2, 14, 14), m, 3, sunk=True)
    for cx in (3, 12):
        for cy in (3, 12):
            p.dot(cx, cy, m, 1)
    p.paint((x + y > 9) & (x + y < 11) & (rect(x, y, 3, 3, 13, 13) < 0), m, 4)
    return p.image()


def ore(name):
    """Only the mineral; the stone behind it is the game's own texture."""
    m = METAL[name]
    p = Px()
    rng = np.random.default_rng(sum(map(ord, name)))
    spots = [(3, 3), (9, 2), (13, 5), (5, 8), (11, 9), (2, 12), (8, 13), (13, 13)]
    shapes = [((1, 0), (0, 1), (1, 1)), ((0, 0), (1, 0), (0, 1)), ((0, 0), (1, 0), (1, 1), (0, 1)), ((0, 0), (1, 1))]
    for cx, cy in spots:
        cells = shapes[rng.integers(len(shapes))]
        for dx, dy in cells:
            px, py = min(cx + dx, 15), min(cy + dy, 15)
            p.dot(px, py, m, 3 + int((dx + dy) == 0) - int(dx + dy == 2))
        p.dot(min(cx + 1, 15), cy, m, 4) if (1, 0) in cells else None
    return p.outline(0.45).image()


# ---------------------------------------------------------------- machine sides

def side(name):
    p = housing(name)
    x, y = p.x, p.y
    accent = ACCENT[name]
    if name in VENTED:
        for vx in (4, 11):
            for vy in range(4, 12, 2):
                p.paint((np.abs(x - vx - 0.5) < 1.5) & (np.abs(y - vy - 0.5) < 0.5), DARK, 1)
    elif name in ("battery_box", "energy_cell"):
        for vx in (4, 8, 12):
            p.shape(rect(x, y, vx - 1.5, 3, vx + 1.5, 13), METAL["steel"], 3)
            p.paint(rect(x, y, vx - 1.5, 6, vx + 1.5, 10) < 0, accent, 3)
            p.dot(vx - 1, 7, accent, 4)
    else:
        p.shape(rect(x, y, 5, 5, 11, 11), CASE, 4, sunk=True)
        p.paint(rect(x, y, 6.5, 6.5, 9.5, 9.5) < 0, accent, 2)
        p.dot(6, 6, accent, 4)
    return p.image()


def top(name):
    p = housing(name, seams=False)
    x, y = p.x, p.y
    if name == "boiler":
        p.shape(disc(x, y, 8, 8, 4), STEEL, 3)
        p.hole(disc(x, y, 8, 8, 2.6))
        return p.image()
    p.hole(rect(x, y, 4, 4, 12, 12))
    for gx in range(5, 12, 2):
        p.paint((np.abs(x - gx - 0.5) < 0.5) & (rect(x, y, 4, 5, 12, 12) < 0), BRONZE if name in WORKSHOP else CASE, 3)
    return p.image()


def back(name):
    p = housing(name, seams=False)
    x, y = p.x, p.y
    if name in WORKSHOP and name != "boiler":
        coupling(p)
        return p.image()
    p.shape(rect(x, y, 4, 4, 12, 12), CASE, 4)
    p.shape(disc(x, y, 8, 8, 3.2), METAL["copper"], 3)
    p.hole(disc(x, y, 8, 8, 1.8))
    p.paint(rect(x, y, 5, 13, 11, 14) < 0, ACCENT[name], 2)
    return p.image()


def solar_top(advanced=False):
    cells = SOLAR_2 if advanced else SOLAR
    frames = []
    for i in range(16 if advanced else 1):
        p = Px()
        x, y = p.x, p.y
        p.shape(rect(x, y, 0, 0, 16, 16), METAL["electrum"] if advanced else CASE, 4 if not advanced else 3)
        for gx in range(3):
            for gy in range(3):
                left, up = 1.5 + gx * 4.4, 1.5 + gy * 4.4
                cell = rect(x, y, left, up, left + 4, up + 4) < 0
                p.paint(cell, cells, 2)
                p.paint(cell & (np.abs(x + y - left - up - 3) < 0.6), cells, 4)
                p.paint(cell & (np.abs(y - up - 2) < 0.5), cells, 1)
        if advanced:
            wave = ((x + y) / 32 - i / 16) % 1
            p.paint((wave < 0.08) & (p.rgb.sum(-1) < 400), PLASMA, 3)
        frames.append(p.image())
    return frames if advanced else frames[0]


# ---------------------------------------------------------------- machine fronts

def flame(p, area, phase, colors=FIRE, base=None):
    """Looping fire inside an area: bright at the bottom, a stirred edge on top."""
    x, y = p.x, p.y
    rows = y[area]
    bottom = rows.max() + 0.5 if base is None else base
    height = bottom - rows.min() + 0.5
    wave = np.sin(x * 1.9 + TAU * phase) * 0.9 + np.sin(x * 3.3 - 2 * TAU * phase) * 0.6
    value = (bottom - y + wave * 0.6) / height
    p.paint(area, DARK, 1)
    p.paint(area & (value < 0.95), colors, 5 - value * 4.5)


def mouth(p, x1, y1, x2, y2, on, phase, colors=FIRE):
    x, y = p.x, p.y
    area = rect(x, y, x1, y1, x2, y2, 1.2) < 0
    p.shape(rect(x, y, x1 - 1, y1 - 1, x2 + 1, y2 + 1, 1.5), CASE, 3)
    p.hole(area)
    if on:
        flame(p, area, phase, colors)
    for gx in np.arange(x1 + 1.5, x2, 2):
        p.paint(area & (np.abs(x - gx) < 0.5) & (y > y2 - 1.5), DARK, 2)


def spinner(p, r, on, phase, colors, blades=4, rim=CASE):
    """A round window with a rotor; when running the rotor turns and the hub lights up."""
    x, y = p.x, p.y
    p.shape(disc(x, y, 8, 8, r + 1), rim, 3)
    p.hole(disc(x, y, 8, 8, r))
    a = TAU * phase / blades
    for k in range(blades):
        u, v = polar(x, y, 8, 8, a + TAU * k / blades)
        p.paint((np.abs(v) < 0.75) & (u > 0) & (u < r - 0.3), STEEL if not on else rim, 4)
    p.paint(disc(x, y, 8, 8, 1.4) < 0, colors if on else STEEL, 4 if on else 3)


def f_generator(p, on, phase):
    p.paint(rect(p.x, p.y, 5, 3, 11, 4) < 0, DARK, 1)
    mouth(p, 4, 7, 12, 13, on, phase)


def f_geothermal(p, on, phase):
    x, y = p.x, p.y
    for left in (3, 7, 11):
        area = rect(x, y, left, 3, left + 2, 13) < 0
        p.shape(rect(x, y, left - 1, 2, left + 3, 14), CASE, 3)
        p.hole(area)
        if on:
            p.paint(area, LAVA, 3 + np.sin((y + left) * 1.3 - TAU * phase) * 1.4)


def f_wind(p, on, phase):
    spinner(p, 5.2, on, phase if on else 0.1, CASE, blades=3)


def f_battery(p, on, phase, colors=YELLOW):
    x, y = p.x, p.y
    p.shape(disc(x, y, 8, 7, 3.6), METAL["copper"], 3)
    p.hole(disc(x, y, 8, 7, 2.1))
    for k, lx in enumerate((4, 7, 10)):
        bright = on and (phase * 3) % 3 >= k
        p.paint(rect(x, y, lx, 12, lx + 2, 13) < 0, colors, 4 if bright else 1)


def f_energy_cell(p, on, phase):
    f_battery(p, on, phase, PLASMA)


def f_crusher(p, on, phase):
    x, y = p.x, p.y
    p.shape(rect(x, y, 2, 3, 14, 13, 1), CASE, 3)
    p.hole(rect(x, y, 3, 4, 13, 12, 1))
    for cx, turn in ((5.5, 1), (10.5, -1)):
        d = gear(x, y, cx, 8, 1.9, 6, 1.2, angle=turn * TAU * phase / 6)
        p.shape(d, YELLOW if on else STEEL, 3)
        p.dot(int(cx), 7, DARK, 1)


def f_washer(p, on, phase):
    x, y = p.x, p.y
    area = rect(x, y, 3, 3, 13, 12, 1) < 0
    p.shape(rect(x, y, 2, 2, 14, 13, 1.5), CASE, 3)
    p.hole(area)
    if on:
        level = 5 + np.sin(x * 0.9 + TAU * phase) * 0.7
        water = area & (y > level)
        p.paint(water, WATER, 2.6 + np.sin(x * 1.7 - y + TAU * phase * 2) * 0.8)
        p.paint(water & (np.abs(y - level - 0.5) < 0.5), WATER, 4)
    p.paint(rect(x, y, 6, 13.5, 10, 14.5) < 0, WATER if on else DARK, 3 if on else 1)


def f_centrifuge(p, on, phase):
    spinner(p, 5, on, phase, GREEN, blades=4)


def f_electric_furnace(p, on, phase):
    x, y = p.x, p.y
    mouth(p, 4, 3, 12, 8, on, phase, ORANGE)
    for k, gy in enumerate((10.5, 12.5)):
        p.paint((np.abs(y - gy) < 0.5) & (np.abs(x - 8) < 4.5), RED if on else DARK, (3 + k % 2) if on else 2)
        p.paint((np.abs(y - gy) < 0.5) & ((x.astype(int) + k) % 2 == 0) & (np.abs(x - 8) < 4.5), RED if on else DARK,
                4 if on else 1)


def f_press(p, on, phase):
    x, y = p.x, p.y
    p.shape(rect(x, y, 3, 2, 13, 14, 1), CASE, 3)
    p.hole(rect(x, y, 4, 3, 12, 13))
    drop = (1 - math.cos(TAU * phase)) * 2.5 if on else 0
    p.paint(rect(x, y, 7, 3, 9, 6 + drop) < 0, STEEL, 4)
    p.shape(rect(x, y, 4.5, 6 + drop, 11.5, 8 + drop), STEEL, 4)
    p.shape(rect(x, y, 4.5, 11, 11.5, 13), STEEL, 3)
    if on:
        p.paint(rect(x, y, 5.5, 10, 10.5, 11) < 0, YELLOW, 3)


def f_wire_mill(p, on, phase):
    x, y = p.x, p.y
    p.shape(rect(x, y, 2, 3, 14, 13, 1), CASE, 3)
    p.hole(rect(x, y, 3, 4, 13, 12, 1))
    if on:
        p.paint((np.abs(y - 8) < 0.5) & (rect(x, y, 3, 4, 13, 12) < 0), METAL["copper"], 4)
    for cy, turn in ((6, 1), (10, -1)):
        p.shape(disc(x, y, 8, cy, 2.2), STEEL, 4)
        u, v = polar(x, y, 8, cy, turn * TAU * phase)
        p.paint((np.abs(v) < 0.5) & (np.abs(u) < 2), STEEL, 2)


def f_alloy(p, on, phase):
    p.paint(rect(p.x, p.y, 3, 3, 13, 4) < 0, DARK, 1)
    mouth(p, 3, 7, 7, 13, on, phase)
    mouth(p, 9, 7, 13, 13, on, (phase + 0.4) % 1)


def f_blast(p, on, phase):
    mouth(p, 4, 5, 12, 13, on, phase)


def f_big_crusher(p, on, phase):
    x, y = p.x, p.y
    p.shape(disc(x, y, 8, 8, 6), STEEL, 4)
    p.hole(disc(x, y, 8, 8, 4.8))
    p.shape(gear(x, y, 8, 8, 2.6, 8, 1.4, angle=TAU * phase / 8), YELLOW if on else STEEL, 3)
    p.dot(7, 7, DARK, 1)


def f_big_furnace(p, on, phase):
    mouth(p, 3, 6, 13, 13, on, phase, ORANGE)


def f_big_generator(p, on, phase):
    p.paint(rect(p.x, p.y, 4, 3, 12, 4) < 0, DARK, 1)
    mouth(p, 3, 7, 7, 13, on, phase)
    mouth(p, 9, 7, 13, 13, on, (phase + 0.5) % 1)


FRONTS = {
    "generator": f_generator, "geothermal_generator": f_geothermal, "wind_turbine": f_wind, "battery_box": f_battery,
    "energy_cell": f_energy_cell, "crusher": f_crusher, "ore_washer": f_washer, "centrifuge": f_centrifuge,
    "electric_furnace": f_electric_furnace, "press": f_press, "wire_mill": f_wire_mill, "alloy_smelter": f_alloy,
    "blast_furnace": f_blast, "industrial_crusher": f_big_crusher, "industrial_furnace": f_big_furnace,
    "large_generator": f_big_generator,
}


def f_electrolyzer(p, on, phase):
    """A water window with two electrodes; bubbles rise from them while it works."""
    x, y = p.x, p.y
    p.shape(rect(x, y, 2, 2, 14, 14, 1), CASE, 3)
    p.hole(rect(x, y, 3, 3, 13, 13, 1), WATER, 1)
    p.paint(rect(x, y, 3.5, 5, 12.5, 12.5) < 0, WATER, 2)
    for ex, colors in ((5.5, RED), (10.5, BLUE)):
        p.paint(rect(x, y, ex - 0.7, 3, ex + 0.7, 10.5) < 0, STEEL, 4)
        p.paint(rect(x, y, ex - 1.2, 3, ex + 1.2, 4) < 0, colors, 3 if on else 1)
        if on:
            for k in range(3):
                by = 10 - ((phase * 8 + k * 2.7) % 7)
                bx = ex + (1.6 if k % 2 else -1.6)
                if 5 <= by < 12.5:
                    p.dot(int(bx), int(by), WATER, 5)


FRONTS["electrolyzer"] = f_electrolyzer


def f_transformer(p, on, phase, colors=YELLOW):
    """Two coils on a core and a warning plate: the front is the high-voltage side."""
    x, y = p.x, p.y
    p.shape(rect(x, y, 2, 3, 14, 12, 1), DARK, 3)
    p.shape(rect(x, y, 3, 4, 13, 5.5), STEEL, 4)
    p.shape(rect(x, y, 3, 9.5, 13, 11), STEEL, 4)
    for cx in (5.5, 10.5):
        coil = rect(x, y, cx - 2, 5.5, cx + 2, 9.5) < 0
        p.paint(coil, METAL["copper"], 3)
        p.paint(coil & (y.astype(int) % 2 == 0), METAL["copper"], 4)
    p.shape(rect(x, y, 6, 12.5, 10, 14.5), colors, 3)
    p.paint(segment(x, y, 8.4, 12.8, 7.6, 14.2, 0.35) < 0, DARK, 1)


FRONTS["small_transformer"] = f_transformer
FRONTS["medium_transformer"] = lambda p, on, phase: f_transformer(p, on, phase, ORANGE)


BASES = {}  # machines whose front is drawn on a casing of their own, by name


def front(name, active, phase=0.0):
    if name in BASES:
        p = BASES[name]()
    elif name in ("blast_furnace", "industrial_furnace", "high_pressure_boiler"):
        p = Px()
        bricks(p)
        heat_frame(p)
    elif name in ("industrial_crusher", "large_generator", "substation"):
        p = casing(STEEL, seams=False)
    elif name == "steam_engine":
        p = casing(BRONZE, seams=False)
    elif name == "crucible":
        return firebrick_front(active, phase)
    else:
        p = housing(name, seams=False)
    FRONTS[name](p, active, phase)
    return p.image()


def animated_front(name, frames=FRAMES):
    return [front(name, True, i / frames) for i in range(frames)]


# ---------------------------------------------------------------- cables and pipes

def cable(metal):
    """A bare cable: twisted strands of metal. Runs top to bottom; columns 5 to 10 are used by the model."""
    p = Px()
    x, y = p.x, p.y
    m = METAL[metal]
    p.paint(np.ones((16, 16), bool), m, 3)
    p.paint(((x + y).astype(int) % 4 == 0), m, 2)
    p.paint(((x + y).astype(int) % 4 == 2), m, 4)
    p.paint(np.abs(x - 5.5) < 0.5, m, 2)
    p.paint(np.abs(x - 10.5) < 0.5, m, 1)
    return p.image()


def bare_joint(metal):
    p = Px()
    x, y = p.x, p.y
    m = METAL[metal]
    p.paint(np.ones((16, 16), bool), m, 3)
    p.shape(rect(x, y, 5, 5, 11, 11), m, 3)
    p.paint(((x - y).astype(int) % 3 == 0) & (rect(x, y, 6, 6, 10, 10) < 0), m, 2)
    return p.image()


def insulated_cable(metal):
    """Rubber-coated, with bands of the metal's color. Runs top to bottom."""
    p = Px()
    x, y = p.x, p.y
    p.paint(np.ones((16, 16), bool), RUBBER, 2)
    p.paint(np.abs(x - 6) < 0.5, RUBBER, 3)
    p.paint(np.abs(x - 10) < 0.5, RUBBER, 1)
    for band in (1, 9):
        p.paint((np.abs(y - band - 0.5) < 1) & (np.abs(x - 8) < 3), METAL[metal], 3)
        p.paint((np.abs(y - band) < 0.5) & (np.abs(x - 8) < 3), METAL[metal], 4)
    return p.image()


def insulated_joint(metal):
    p = Px()
    x, y = p.x, p.y
    p.paint(np.ones((16, 16), bool), RUBBER, 2)
    p.shape(rect(x, y, 5, 5, 11, 11), RUBBER, 2)
    p.shape(rect(x, y, 6.5, 6.5, 9.5, 9.5), METAL[metal], 3)
    return p.image()


def pipe(kind):
    """Runs top to bottom, repeats every 4 pixels; columns 4 to 11 are used by the model."""
    p = Px()
    x, y = p.x, p.y
    m = {"item": METAL["tin"], "fluid": METAL["copper"], "gas": METAL["lead"]}[kind]
    p.paint(np.ones((16, 16), bool), m, 3)
    p.paint(np.abs(x - 5) < 0.5, m, 4)
    p.paint(np.abs(x - 11) < 0.5, m, 2)
    if kind == "item":
        p.paint((y.astype(int) % 4 == 1) & (np.abs(x - 8) < 2), DARK, 1)
        p.paint(y.astype(int) % 4 == 3, METAL["steel"], 3)
    elif kind == "gas":  # sealed: no window, a yellow warning band on every seam
        p.paint((y.astype(int) % 4 == 3) & (x > 5) & (x < 11), YELLOW, 3)
        p.paint((y.astype(int) % 4 == 3) & ((x < 5) | (x > 11)), METAL["steel"], 2)
    else:
        p.paint(np.abs(x - 8) < 1, WATER, 3)
        p.paint(np.abs(x - 7.5) < 0.5, WATER, 4)
        p.paint(y.astype(int) % 4 == 3, METAL["bronze"], 3)
    return p.image()


def pipe_joint(kind):
    p = Px()
    x, y = p.x, p.y
    m = {"item": METAL["tin"], "fluid": METAL["copper"], "gas": METAL["lead"]}[kind]
    p.paint(np.ones((16, 16), bool), m, 3)
    p.shape(rect(x, y, 4, 4, 12, 12), m, 3)
    p.shape(disc(x, y, 8, 8, 2.6), METAL["steel"] if kind == "item" else METAL["bronze"], 3)
    if kind in ("item", "gas"):
        p.paint(rect(x, y, 7, 7, 9, 9) < 0, YELLOW, 3)
    else:
        p.paint(rect(x, y, 7, 7, 9, 9) < 0, WATER, 4)
    return p.image()


def pipe_collar(direction):
    p = Px()
    x, y = p.x, p.y
    paint = MARK[direction]
    p.paint(np.ones((16, 16), bool), paint, 3)
    p.paint(x.astype(int) % 2 == 0, paint, 2)
    p.shape(rect(x, y, 3, 3, 13, 13), paint, 3)
    for cx in (4, 11):
        for cy in (4, 11):
            p.dot(cx, cy, METAL["steel"], 4)
    return p.image()


# ---------------------------------------------------------------- marks of side modes

MARK = {"both": GREEN, "input": BLUE, "output": ORANGE, "off": RED}


def arrow_cells(mode):
    """A 5x5 icon pointing down for "in", up for "out"; 1 is color, 2 is its highlight."""
    return {
        "input": ["..1..", "..1..", "11211", ".121.", "..1.."],
        "output": ["..1..", ".121.", "11211", "..1..", "..1.."],
        "both": ["..1..", ".121.", ".....", ".121.", "..1.."],
        "off": ["1...1", ".1.1.", "..2..", ".1.1.", "1...1"],
    }[mode]


def icon(p, mode, left, top, turn=0):
    colors = MARK[mode]
    cells = arrow_cells(mode)
    for row in range(5):
        for column in range(5):
            r, c = row, column
            for _ in range(turn):
                r, c = c, 4 - r
            value = cells[r][c]
            if value != ".":
                p.dot(left + column, top + row, colors, 3 if value == "1" else 5)


def mark(mode):
    """Laid over the side of a machine: an edge in the color of the mode and an arrow on each edge."""
    p = Px()
    x, y = p.x, p.y
    p.paint((x < 1) | (y < 1) | (x > 15) | (y > 15), MARK[mode], 3)
    for turn, (left, top) in enumerate(((6, 1), (10, 6), (6, 10), (1, 6))):
        icon(p, mode, left, top, (4 - turn) % 4)
    return p.image()


# ---------------------------------------------------------------- items

def item_faces(p, faces, m):
    for points, tone in faces:
        p.paint(poly(p.x, p.y, points) < 0, m, tone)


def ingot(name):
    m = METAL[name]
    p = Px()
    a, b, e, d = (2.5, 7), (9.5, 3.4), (14, 5.6), (7, 9.4)
    item_faces(p, [([a, d, (7.2, 13.4), (1.8, 10.4)], 3), ([d, e, (14.4, 8.8), (7.2, 13.4)], 2), ([a, b, e, d], 4)], m)
    for x0, y0 in ((4, 7), (5, 6), (6, 6), (7, 5), (8, 5)):
        p.dot(x0, y0, m, 5)
    return p.outline().image()


def dust(name):
    m = METAL[name]
    p = Px()
    x, y = p.x, p.y
    mound = poly(x, y, [(1.5, 13.6), (4, 10), (6.5, 6.5), (8, 5), (9.5, 6.5), (12, 10), (14.5, 13.6)]) < 0
    p.paint(mound, m, lit(x, y, 8, 9, 6, 3, 1.4))
    rng = np.random.default_rng(8)
    for _ in range(14):
        gx, gy = rng.integers(3, 13), rng.integers(7, 13)
        if mound[gy, gx]:
            p.dot(gx, gy, m, 5 if gx < 8 else 2)
    return p.outline().image()


def rocks(name, clean):
    m = METAL[name]
    p = Px()
    x, y = p.x, p.y
    lumps = [(5, 10, 3.2), (10.5, 10.5, 3.4), (8, 5.6, 3)]
    for i, (cx, cy, r) in enumerate(lumps):
        d = box(x, y, cx, cy, r, r * 0.8, r * 0.6)
        p.paint(d < 0, m if clean or i != 1 else STONE, lit(x, y, cx, cy, r, 3, 1.4))
        if not clean:  # bits of stone in raw crushed ore
            p.paint((d < 0) & ((x.astype(int) * 3 + y.astype(int) * 5 + i) % 7 == 0), STONE, 2)
    if clean:
        p.dot(7, 4, m, 5)
        p.dot(9, 9, m, 5)
    return p.outline().image()


def plate(name):
    m = METAL[name]
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 2, 3, 14, 13), m, 3)
    p.paint((np.abs(x - y - 2) < 0.6) & (rect(x, y, 3, 4, 13, 12) < 0), m, 5)
    p.paint((np.abs(x - y + 1) < 0.6) & (rect(x, y, 3, 4, 13, 12) < 0), m, 4)
    return p.outline().image()


def wire(name):
    m = METAL[name]
    p = Px()
    x, y = p.x, p.y
    for k in range(4):
        cx, cy = 5 + k * 2, 11 - k * 2
        loop = ring(x, y, cx, cy, 2.6, 1.1) < 0
        p.paint(loop, m, lit(x, y, cx, cy, 2.6, 3, 1.2))
    p.paint(segment(x, y, 1.5, 14.5, 4, 12, 1.1) < 0, m, 3)
    return p.outline().image()


def gear_item(name):
    m = METAL[name]
    p = Px()
    x, y = p.x, p.y
    g = gear(x, y, 8, 8, 4.6, 8, 2.2) < 0
    p.paint(g, m, lit(x, y, 8, 8, 6, 3, 1.2))
    p.paint(disc(x, y, 8, 8, 1.6) < 0, m, 1)
    p.a &= ~(disc(x, y, 8, 8, 1.1) < 0)
    return p.outline().image()



def nugget(name):
    m = METAL[name]
    p = Px()
    x, y = p.x, p.y
    for cx, cy, r in ((6, 10, 2.6), (10.5, 9, 2.2), (8, 6, 2)):
        d = box(x, y, cx, cy, r, r * 0.8, r * 0.7)
        p.paint(d < 0, m, lit(x, y, cx, cy, r, 3, 1.3))
    p.dot(7, 5, m, 5)
    return p.outline().image()


def dust_small(name):
    m = METAL[name]
    p = Px()
    x, y = p.x, p.y
    mound = poly(x, y, [(4, 13.6), (6.5, 9.5), (8, 8), (9.5, 9.5), (12, 13.6)]) < 0
    p.paint(mound, m, lit(x, y, 8, 11, 4, 3, 1.4))
    p.dot(7, 10, m, 5)
    p.dot(9, 12, m, 2)
    return p.outline().image()


def plate_dense(name):
    m = METAL[name]
    p = Px()
    x, y = p.x, p.y
    for k, (ox, oy) in enumerate(((0, 4), (1.5, 2), (3, 0))):
        p.shape(rect(x, y, 1 + ox, 5 + oy, 12 + ox, 12 + oy), m, 3 if k < 2 else 4)
    p.paint((np.abs(x - y + 1) < 0.6) & (rect(x, y, 5, 6, 14, 11) < 0), m, 5)
    return p.outline().image()


def rod(name):
    m = METAL[name]
    p = Px()
    x, y = p.x, p.y
    p.paint(segment(x, y, 3, 13, 13, 3, 1.9) < 0, m, 3)
    p.paint(segment(x, y, 3.2, 12.2, 12.2, 3.2, 0.6) < 0, m, 5)
    p.paint(segment(x, y, 4.2, 13.4, 13.4, 4.2, 0.6) < 0, m, 2)
    return p.outline().image()


def bolt(name):
    m = METAL[name]
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 6.5, 6, 9.5, 14.5), m, 3)
    p.paint(rect(x, y, 6.5, 6, 7.5, 14.5) < 0, m, 4)
    p.shape(poly(x, y, [(3.5, 3), (5.5, 1.5), (10.5, 1.5), (12.5, 3), (12.5, 5.5), (3.5, 5.5)]), m, 4)
    p.paint(rect(x, y, 4, 4.5, 12, 5.5) < 0, m, 2)
    return p.outline().image()


def screw(name):
    m = METAL[name]
    p = Px()
    x, y = p.x, p.y
    shaft = poly(x, y, [(6.5, 5), (9.5, 5), (9.5, 12), (8, 15), (6.5, 12)]) < 0
    p.paint(shaft, m, 3)
    p.paint(shaft & (y.astype(int) % 2 == 0), m, 1)  # thread
    p.paint(shaft & (x < 7.5) & (y.astype(int) % 2 == 1), m, 5)
    p.shape(rect(x, y, 3.5, 1.5, 12.5, 5, 1.2), m, 4)
    p.paint(rect(x, y, 7, 1.5, 9, 4) < 0, m, 1)  # slot
    return p.outline().image()


def ring_item(name):
    m = METAL[name]
    p = Px()
    x, y = p.x, p.y
    band = ring(x, y, 8, 8, 4.2, 1.6) < 0
    p.paint(band, m, lit(x, y, 8, 8, 5, 3, 1.4))
    return p.outline().image()


def gear_small(name):
    m = METAL[name]
    p = Px()
    x, y = p.x, p.y
    g = gear(x, y, 8, 8, 3.8, 6, 2.2) < 0
    p.paint(g, m, lit(x, y, 8, 8, 5, 3, 1.3))
    p.paint(ring(x, y, 8, 8, 2.2, 0.6) < 0, m, 2)
    p.a &= ~(disc(x, y, 8, 8, 1.0) < 0)
    return p.outline().image()


def foil(name):
    m = METAL[name]
    p = Px()
    x, y = p.x, p.y
    sheet = poly(x, y, [(2, 5), (13, 2.5), (14, 11), (3, 13.5)]) < 0
    p.paint(sheet, m, 4)
    p.paint(sheet & (np.abs(x * 0.4 + y - 9) < 0.6), m, 2)  # crease
    p.paint(sheet & (np.abs(x * 0.4 + y - 6) < 0.5), m, 5)
    return p.outline().image()


def handle(p, x1=2, y1=14, x2=9, y2=7):
    p.paint(segment(p.x, p.y, x1, y1, x2, y2, 1.6) < 0, WOOD, 3)
    p.paint(segment(p.x, p.y, x1 - 0.5, y1 - 0.5, x2 - 0.5, y2 - 0.5, 0.6) < 0, WOOD, 4)


def tool(kind, name):
    m = METAL[name]
    p = Px()
    x, y = p.x, p.y
    if kind == "sword":
        p.paint(segment(x, y, 4, 12, 13.5, 2.5, 2.2) < 0, m, 3)
        p.paint(segment(x, y, 4.6, 10.8, 13, 2.4, 0.7) < 0, m, 5)
        p.paint(segment(x, y, 2.5, 9.5, 6.5, 13.5, 1.6) < 0, METAL["steel"] if name != "steel" else METAL["bronze"], 3)
        p.paint(segment(x, y, 1.5, 14.5, 4, 12, 1.6) < 0, WOOD, 3)
    else:
        handle(p, 2, 14, 10 if kind != "shovel" else 9, 6 if kind != "shovel" else 7)
        if kind == "pickaxe":
            arc = [(3.5, 3), (7, 1.8), (10.5, 2.6), (13.2, 5.3), (14, 8.8), (13, 12.5)]
            head = np.zeros(x.shape, bool)
            for (x1, y1), (x2, y2) in zip(arc, arc[1:]):
                head |= segment(x, y, x1, y1, x2, y2, 2) < 0
            p.paint(head, m, 3)
            p.paint(head & ~neighbour(head, 0, -1), m, 5)
            p.paint(head & ~neighbour(head, 1, 0) & ~neighbour(head, 0, 1), m, 2)
        elif kind == "axe":
            p.paint(poly(x, y, [(7.5, 3), (11, 1.5), (14.5, 5), (13, 8.5), (10, 6)]) < 0, m, lit(x, y, 11, 4, 3, 3, 1.4))
        elif kind == "shovel":
            p.paint(box(*polar(x, y, 11, 5, -TAU / 8), 0, 0, 2.6, 3.4, 1.6) < 0, m, lit(x, y, 11, 5, 3, 3, 1.4))
        elif kind == "hoe":
            p.paint(poly(x, y, [(7.5, 4), (10.5, 1.5), (14, 3), (13, 4.5), (10.5, 3.6), (9, 5.5)]) < 0, m, 4)
    return p.outline().image()


def wrench():
    p = Px()
    x, y = p.x, p.y
    m = METAL["bronze"]
    p.paint(segment(x, y, 2.5, 13.5, 10, 6, 2) < 0, m, 3)
    p.paint(segment(x, y, 2.4, 12.6, 9.4, 5.6, 0.6) < 0, m, 5)
    jaw = (disc(x, y, 11.5, 4.5, 3.3) < 0) & ~(box(*polar(x, y, 12.6, 3.4, TAU / 8), 0, 0, 1.2, 2.6) < 0)
    p.paint(jaw, m, lit(x, y, 11.5, 4.5, 3, 3, 1.2))
    return p.outline().image()


def drill():
    p = Px()
    x, y = p.x, p.y
    p.paint(poly(x, y, [(9, 3), (14.5, 1.5), (13, 7)]) < 0, METAL["steel"], 4)
    p.paint(segment(x, y, 10, 4, 13.5, 2, 0.5) < 0, METAL["steel"], 2)
    p.shape(box(*polar(x, y, 7.5, 8.5, TAU / 8), 0, 0, 4, 2.6, 1), YELLOW, 3)
    p.paint(segment(x, y, 3, 13.5, 5.5, 11, 2) < 0, DARK, 3)
    p.dot(7, 8, DARK, 1)
    return p.outline().image()


def chainsaw():
    p = Px()
    x, y = p.x, p.y
    blade = box(*polar(x, y, 10.5, 5.5, TAU / 8), 0, 0, 4.6, 1.7, 1.6) < 0
    p.paint(blade, METAL["steel"], 4)
    p.paint(blade & ((x.astype(int) + y.astype(int)) % 2 == 0), METAL["steel"], 2)
    p.shape(box(*polar(x, y, 5.5, 10.5, TAU / 8), 0, 0, 2.8, 2.6, 1), ORANGE, 3)
    p.paint(segment(x, y, 2, 14, 3.5, 12.5, 1.6) < 0, DARK, 3)
    return p.outline().image()


def battery():
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 4.5, 3, 11.5, 15), METAL["tin"], 3)
    p.paint(rect(x, y, 4.5, 6, 11.5, 12) < 0, YELLOW, lit(x, y, 7, 8, 3, 3, 1))
    p.shape(rect(x, y, 6.5, 1, 9.5, 3), METAL["copper"], 3)
    for px_, py_ in ((8, 7), (7, 8), (8, 8), (9, 8), (8, 9)):
        p.dot(px_, py_, DARK, 1)
    return p.outline().image()


def coil(hot):
    p = Px()
    x, y = p.x, p.y
    winding = METAL["nickel"] if hot else METAL["copper"]
    p.shape(rect(x, y, 2, 6, 14, 10), METAL["invar"] if hot else METAL["iron"], 3)
    body_ = rect(x, y, 3.5, 3, 12.5, 13, 1.5) < 0
    p.paint(body_, winding, 3)
    p.paint(body_ & (y.astype(int) % 2 == 0), winding, 4)
    p.paint(body_ & (x > 11), winding, 2)
    if hot:
        p.paint(body_ & (y.astype(int) % 4 == 1), RED, 3)
    return p.outline().image()


def motor():
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 2, 4, 11, 13, 1.5), METAL["steel"], 3)
    for gx in (4, 6, 8):
        p.paint((np.abs(x - gx - 0.5) < 0.5) & (rect(x, y, 2, 5, 11, 12) < 0), METAL["steel"], 2)
    p.shape(rect(x, y, 11, 6, 13, 11), METAL["copper"], 3)
    p.paint(rect(x, y, 13, 8, 15, 9) < 0, METAL["iron"], 4)
    return p.outline().image()


def circuit(advanced):
    p = Px()
    x, y = p.x, p.y
    board = PCB_BLUE if advanced else PCB
    p.shape(rect(x, y, 1.5, 3, 14.5, 13), board, 3)
    p.shape(rect(x, y, 5, 5.5, 11, 10.5), DARK, 3)
    for px_ in range(5, 11, 2):
        p.dot(px_, 4, METAL["gold"], 4)
        p.dot(px_, 11, METAL["gold"], 4)
    p.paint((np.abs(y - 8) < 0.5) & ((x < 4) | (x > 12)), METAL["gold"], 3)
    if advanced:
        p.dot(7, 7, RED, 4)
    return p.outline().image()


def programmed_circuit():
    """A small board in a casing with a row of contacts: one item, its number is in the name."""
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 3, 2, 13, 14), CASE, 3)
    p.shape(rect(x, y, 4.5, 3.5, 11.5, 9.5), PCB, 3, sunk=True)
    p.paint((np.abs(x - 8) < 0.5) & (y > 4) & (y < 9), METAL["gold"], 4)
    p.paint((np.abs(y - 6.5) < 0.5) & (x > 5) & (x < 11), METAL["gold"], 3)
    for cx in range(5, 12, 2):
        p.dot(cx, 12, METAL["gold"], 4)
    p.dot(8, 6, RED, 4)
    return p.outline().image()


def silicon():
    p = Px()
    x, y = p.x, p.y
    p.paint(box(*polar(x, y, 8, 8, TAU / 8), 0, 0, 3.3, 5.6, 1.5) < 0, SILICON, lit(x, y, 8, 8, 5, 3, 1.4))
    p.dot(6, 6, SILICON, 5)
    return p.outline().image()


def upgrade(kind):
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 2, 2, 14, 14, 1), CASE, 4)
    p.shape(rect(x, y, 4, 4, 12, 12), DARK, 2, sunk=True)
    color = {"base": CASE, "speed": RED, "efficiency": GREEN, "capacity": YELLOW, "ejector": BLUE}[kind]
    cells = {
        "base": [],
        "speed": ["1...1...", ".1...1..", "..1...1.", ".1...1..", "1...1..."],
        "efficiency": ["....11..", "...111..", "..1111..", ".11111..", "..1....."],
        "capacity": ["..11..", ".1111.", ".1..1.", ".1111.", ".1111."],
        "ejector": ["...1....", "...11...", "1111111.", "...11...", "...1...."],
    }[kind]
    for row, line in enumerate(cells):
        for column, value in enumerate(line):
            if value == "1":
                p.dot(4 + column, 5 + row + (1 if len(cells) < 6 else 0), color, 4)
    return p.outline().image()


# ---------------------------------------------------------------- GUI

GUI_GREY = np.array(rgb("#c6c6c6"))
SLOT = ramp("#000000", "#373737", "#8b8b8b", "#ffffff")


def gui():
    """The window in the game's own style, on the game's 256x256 grid."""
    g = Px(256, 256)
    x, y = g.x, g.y
    window = ramp("#000000", "#555555", "#c6c6c6", "#ffffff")

    def frame(x1, y1, x2, y2):
        area = rect(x, y, x1, y1, x2, y2, 2) < 0
        g.paint(area, window, 0)
        inner = rect(x, y, x1 + 1, y1 + 1, x2 - 1, y2 - 1, 1) < 0
        g.paint(inner, window, 2)
        g.paint(inner & ((rect(x, y, x1 + 1, y1 + 1, x2 - 3, y2 - 3) < 0) & ~(rect(x, y, x1 + 3, y1 + 3, x2, y2) < 0)),
                window, 3)
        g.paint(inner & ((rect(x, y, x1 + 3, y1 + 3, x2 - 1, y2 - 1) < 0) & ~(rect(x, y, x1, y1, x2 - 3, y2 - 3) < 0)),
                window, 1)

    def slot(left, up, size=18):
        g.paint(rect(x, y, left, up, left + size, up + size) < 0, SLOT, 2)
        g.paint(rect(x, y, left, up, left + size - 1, up + 1) < 0, SLOT, 1)
        g.paint(rect(x, y, left, up, left + 1, up + size - 1) < 0, SLOT, 1)
        g.paint(rect(x, y, left + 1, up + size - 1, left + size, up + size) < 0, SLOT, 3)
        g.paint(rect(x, y, left + size - 1, up + 1, left + size, up + size) < 0, SLOT, 3)

    frame(0, 0, 176, 166)
    for row in range(3):
        for column in range(9):
            slot(7 + column * 18, 83 + row * 18)
    for column in range(9):
        slot(7 + column * 18, 141)

    slot(176, 0)
    slot(194, 0)
    chip = (rect(x, y, 198, 4, 208, 14, 1) < 0) & ~(rect(x, y, 199, 5, 207, 13) < 0)
    for k in (200, 203, 206):
        chip |= (np.abs(x - k - 0.5) < 0.5) & ((np.abs(y - 3) < 1) | (np.abs(y - 15) < 1))
        chip |= (np.abs(y - k + 194 - 0.5) < 0.5) & ((np.abs(x - 197) < 1) | (np.abs(x - 209) < 1))
    g.paint(chip, SLOT, 1)

    for left in (176, 188, 200):  # empty bar, full bar, empty tank
        g.paint(rect(x, y, left, 18, left + 12, 72) < 0, SLOT, 1)
        g.paint(rect(x, y, left + 1, 19, left + 12, 72) < 0, SLOT, 3)
        g.paint(rect(x, y, left + 1, 19, left + 11, 71) < 0, DARK, 2)
    for k in range(13):
        up = 20 + k * 4
        g.paint(rect(x, y, 178, up, 186, up + 3) < 0, DARK, 3)
        level = 1 - k / 12
        g.paint(rect(x, y, 190, up, 198, up + 3) < 0, FIRE, 2.6 + 2 * level)
        g.paint(rect(x, y, 190, up, 198, up + 1) < 0, FIRE, 3.4 + 2 * level)
    for up in range(26, 70, 7):
        g.paint(rect(x, y, 201, up, 205, up + 1) < 0, SLOT, 3)

    arrow = lambda left: (rect(x, y, left + 1, 77, left + 14, 83) < 0) | \
        (poly(x, y, [(left + 13, 72.5), (left + 23, 80), (left + 13, 87.5)]) < 0)
    g.paint(arrow(176), SLOT, 2)
    g.paint(arrow(176) & ~neighbour(arrow(176), 0, -1), SLOT, 1)
    g.paint(arrow(200), ramp("#ffffff", "#ffffff"), 0)
    g.paint(arrow(200) & ~neighbour(arrow(200), 0, 1), SLOT, 2)

    def flame_shape(left):
        return poly(x, y, [(left + 7, 88.4), (left + 10, 92.4), (left + 11.6, 91), (left + 12.8, 96), (left + 10.8, 100.6),
                           (left + 7, 101.8), (left + 3.2, 100.6), (left + 1.2, 96), (left + 2.8, 92.6), (left + 4.4, 94)]) < 0
    g.paint(flame_shape(176), SLOT, 2)
    g.paint(flame_shape(190), FIRE, 2 + np.clip((y - 89) * 0.25, 0, 3))

    # Panel with the side modes, its buttons and the tab that opens it.
    frame(0, 168, 68, 252)
    frame(68, 188, 90, 210)
    # The tab of the parts panel: a spanner.
    frame(90, 188, 112, 210)
    u, v = (x - 101) + (y - 199), (x - 101) - (y - 199)
    spanner = (np.abs(v) < 2.2) & (np.abs(u) < 7)
    hx, hy = x - 96.5, y - 194.5
    spanner |= (disc(x, y, 96.5, 194.5, 3.6) < 0) & ~((hx + hy < -0.5) & (np.abs(hx - hy) < 1.6))
    spanner |= disc(x, y, 105.5, 203.5, 3) < 0
    spanner &= ~(disc(x, y, 105.5, 203.5, 1.3) < 0)
    spanner &= rect(x, y, 92, 190, 110, 208) < 0
    g.paint(spanner, SLOT, 1)
    g.paint(spanner & ~neighbour(spanner, -1, -1), SLOT, 2)
    g.paint(gear(x, y, 79, 199, 5, 8, 2.2) < 0, SLOT, 1)
    g.paint(gear(x, y, 78.6, 198.6, 4.4, 8, 1.6) < 0, SLOT, 2)
    g.a[(disc(x, y, 79, 199, 1.8) < 0)] = True
    g.rgb[(disc(x, y, 79, 199, 1.8) < 0)] = GUI_GREY
    button = ramp("#000000", "#555555", "#8b8b8b", "#a9a9a9", "#dcdcdc")
    for k, mode in enumerate(("both", "input", "output", "off")):
        left = 68 + 18 * k
        g.paint(rect(x, y, left, 168, left + 18, 186) < 0, button, 0)
        g.paint(rect(x, y, left + 1, 169, left + 17, 185) < 0, button, 4)
        g.paint(rect(x, y, left + 2, 170, left + 17, 185) < 0, button, 1)
        g.paint(rect(x, y, left + 2, 170, left + 16, 184) < 0, button, 3)
        small = Px(5, 5)
        icon(small, mode, 0, 0)
        for row in range(5):
            for column in range(5):
                if small.a[row, column]:
                    for dy in (0, 1):
                        for dx in (0, 1):
                            g.rgb[172 + row * 2 + dy, left + 4 + column * 2 + dx] = small.rgb[row, column]
    # Arrows and flames are drawn over other backgrounds too, so nothing around them may remain.
    for (x1, y1, x2, y2), keep in (((176, 72, 224, 88), arrow(176) | arrow(200)),
                                   ((176, 88, 204, 102), flame_shape(176) | flame_shape(190))):
        g.a &= ~((rect(x, y, x1, y1, x2, y2) < 0) & ~keep)
    return g.image()


# ---------------------------------------------------------------- fluids and cells

def gas(flowing=False, frames=16):
    """Light grey swirls, tinted by each gas's color. Animated: the still one drifts, the flowing one runs down."""
    rng = np.random.default_rng(3 if flowing else 5)
    base = rng.random((16, 16))
    for _ in range(2):  # soften into clouds, wrapping at the edges so the tile repeats
        base = (base + np.roll(base, 1, 0) + np.roll(base, -1, 0) + np.roll(base, 1, 1) + np.roll(base, -1, 1)) / 5
    base = (base - base.min()) / (base.max() - base.min())
    images = []
    for i in range(frames):
        shift = np.roll(base, i if flowing else 0, 0)
        if not flowing:
            shift = 0.5 * shift + 0.5 * np.roll(np.roll(base, i, 1), i // 2, 0)
        value = 150 + 105 * shift
        rgba = np.dstack([value, value, value, 150 + 70 * shift]).astype(np.uint8)
        images.append(Image.fromarray(rgba, "RGBA"))
    return images


def gas_flow():
    return gas(True)


def fluid_cell():
    """A glass capsule with tin caps."""
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 4.5, 3.5, 11.5, 13.5, 1.5), ramp("#2a3a44", "#5f7b8a", "#9cb8c4", "#c9dde4", "#e6f2f5", "#ffffff"), 4)
    p.shape(rect(x, y, 5, 1.5, 11, 4), METAL["tin"], 3)
    p.shape(rect(x, y, 5, 13, 11, 15), METAL["tin"], 3)
    p.paint(rect(x, y, 5.5, 5, 6.5, 11) < 0, CASE, 6)
    return p.outline().image()


def fluid_cell_window():
    """The contents, drawn over the cell and tinted with the fluid's color."""
    p = Px()
    x, y = p.x, p.y
    window = rect(x, y, 6.5, 6, 10.5, 12.5, 0.6) < 0
    grey = ramp("#404040", "#707070", "#a0a0a0", "#c8c8c8", "#e4e4e4", "#ffffff")
    p.paint(window, grey, 4)
    p.paint(window & (x > 9.5), grey, 3)
    p.paint(window & (y < 7), grey, 5)
    return p.image()


def spare_winding():
    """A spool of copper wire on an iron core."""
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 2, 3, 14, 5), METAL["iron"], 3)
    p.shape(rect(x, y, 2, 11, 14, 13), METAL["iron"], 2)
    p.shape(rect(x, y, 6.5, 4, 9.5, 12), METAL["iron"], 2)
    wire_ = rect(x, y, 3.5, 5, 12.5, 11, 1) < 0
    p.paint(wire_, METAL["copper"], 3)
    p.paint(wire_ & (y.astype(int) % 2 == 0), METAL["copper"], 4)
    p.paint(wire_ & (x > 11), METAL["copper"], 2)
    p.paint(rect(x, y, 12, 9, 15, 10) < 0, METAL["copper"], 4)
    return p.outline().image()


def spare_drive():
    """A bronze gear on a steel shaft with a bearing."""
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 1, 7, 15, 9), METAL["steel"], 3)
    g = gear(x, y, 8, 8, 4.4, 8, 2) < 0
    p.paint(g, METAL["bronze"], lit(x, y, 8, 8, 6, 3, 1.2))
    p.paint(disc(x, y, 8, 8, 2.2) < 0, STEEL, 4)
    p.paint(disc(x, y, 8, 8, 1.2) < 0, STEEL, 1)
    p.paint(rect(x, y, 1, 6, 2.5, 10) < 0, STEEL, 3)
    p.paint(rect(x, y, 13.5, 6, 15, 10) < 0, STEEL, 3)
    return p.outline().image()


def spare_heater():
    """A glowing zig-zag element on a ceramic plate."""
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 2, 2.5, 14, 13.5, 1), MORTAR, 4)
    path = np.zeros_like(p.a)
    for k, cy in enumerate((4.5, 8, 11.5)):
        path |= (np.abs(y - cy) < 0.6) & (x > 3.5) & (x < 12.5)
    path |= (np.abs(x - 12) < 0.6) & (y > 4) & (y < 8.5)
    path |= (np.abs(x - 4) < 0.6) & (y > 7.5) & (y < 12)
    p.paint(path, FIRE, 3)
    p.paint(path & (x.astype(int) % 3 == 0), FIRE, 4)
    p.paint(rect(x, y, 1, 4, 3, 5) < 0, METAL["nickel"], 4)
    p.paint(rect(x, y, 13, 11, 15, 12) < 0, METAL["nickel"], 4)
    return p.outline().image()


def spare_electrodes():
    """Two rods, iron and copper, held by a lead clamp."""
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 4, 4, 6.5, 15), METAL["iron"], 3)
    p.paint(rect(x, y, 4, 4, 5, 15) < 0, METAL["iron"], 4)
    p.shape(rect(x, y, 9.5, 4, 12, 15), METAL["copper"], 3)
    p.paint(rect(x, y, 9.5, 4, 10.5, 15) < 0, METAL["copper"], 4)
    p.shape(rect(x, y, 2.5, 2, 13.5, 4.5, 0.5), METAL["lead"], 3)
    p.paint(rect(x, y, 2.5, 2, 13.5, 2.8) < 0, METAL["lead"], 4)
    p.dot(7, 1, METAL["gold"], 4)
    p.dot(8, 1, METAL["gold"], 3)
    return p.outline().image()


# ---------------------------------------------------------------- the workshop: steam, shafts and bronze

BRONZE = ramp("#2e1a08", "#5c3714", "#8a5a24", "#b07a36", "#cf9a4f", "#e8bf78", "#f7e0ad")
FIREBRICK = ramp("#3a2a16", "#6d5332", "#9a7b4c", "#bb9a63", "#d4b67f", "#ecd6a6")
LEATHER = ramp("#170c05", "#33200f", "#53351b", "#73502b", "#93703f", "#b8955f")
WORKSHOP = ("boiler", "millstone", "crank_press", "lathe", "power_hammer", "dynamo")
ACCENT.update({"boiler": FIRE, "millstone": STONE, "crank_press": BRONZE, "lathe": STEEL, "power_hammer": ORANGE,
               "dynamo": YELLOW, "steam_engine": BRONZE, "crucible": FIRE})


def housing(name, seams=True, rivets=True):
    """Workshop machines are bronze and riveted; the rest keep the grey casing."""
    return casing(BRONZE if name in WORKSHOP else CASE, seams, rivets)


def bronze_casing():
    p = casing(BRONZE, seams=False)
    x, y = p.x, p.y
    p.shape(rect(x, y, 3, 3, 13, 13), BRONZE, 3, sunk=True)
    for k in (5.5, 8, 10.5):
        p.paint((np.abs(y - k) < 0.5) & (rect(x, y, 4, 4, 12, 12) < 0), BRONZE, 2)
    return p.image()


def firebrick_casing():
    p = Px()
    x, y = p.x, p.y
    p.paint(np.ones((16, 16), bool), MORTAR, 3)
    rng = np.random.default_rng(9)
    for row in range(4):
        for column in range(-1, 3):
            left = column * 8 + (row % 2) * 4
            p.shape(rect(x, y, left + 0.5, row * 4 + 0.5, left + 7.5, row * 4 + 3.5), FIREBRICK, 3 + rng.integers(-1, 1))
    p.shape((x < 1.5) | (y < 1.5) | (x > 14.5) | (y > 14.5), METAL["iron"], 3)
    p.paint((x < 1) | (y < 1) | (x > 15) | (y > 15), METAL["iron"], 1)
    return p.image()


def gearbox():
    p = casing(BRONZE, seams=False)
    x, y = p.x, p.y
    p.hole(disc(x, y, 8, 8, 5.6))
    p.shape(gear(x, y, 8, 8, 3.6, 8, 1.4), STEEL, 4)
    p.shape(rect(x, y, 6.5, 6.5, 9.5, 9.5), BRONZE, 3)
    p.dot(7, 7, DARK, 1)
    return p.image()


def shaft_sprite():
    """The side of a turning shaft: steel with a key groove, so the turning shows."""
    p = Px()
    x, y = p.x, p.y
    p.paint(np.ones((16, 16), bool), STEEL, 4)
    p.paint(x < 2, STEEL, 5)
    p.paint(x > 13, STEEL, 2)
    p.paint((np.abs(x - 8) < 1) , DARK, 2)
    p.paint((y.astype(int) % 8 == 0), STEEL, 3)
    return p.image()


def belt_sprite():
    p = Px()
    x, y = p.x, p.y
    p.paint(np.ones((16, 16), bool), LEATHER, 3)
    p.paint((x < 1.5) | (x > 14.5), LEATHER, 1)
    p.paint((np.abs(x - 3) < 0.5) & (y.astype(int) % 3 == 0), LEATHER, 5)
    p.paint((np.abs(x - 13) < 0.5) & (y.astype(int) % 3 == 1), LEATHER, 5)
    p.paint((y.astype(int) % 8 == 4) & (x > 2) & (x < 14), LEATHER, 2)
    return p.image()


def liquid(flowing=False, frames=16):
    """A grey liquid, tinted by the fluid's color: slow ripples, or running down when flowing."""
    rng = np.random.default_rng(11 if flowing else 13)
    base = rng.random((16, 16))
    for _ in range(3):
        base = (base + np.roll(base, 1, 0) + np.roll(base, -1, 0) + np.roll(base, 1, 1) + np.roll(base, -1, 1)) / 5
    base = (base - base.min()) / (base.max() - base.min())
    images = []
    for i in range(frames):
        if flowing:
            shift = np.roll(base, i, 0)
        else:
            shift = 0.5 * base + 0.5 * np.roll(np.roll(base, i, 1), -i // 2, 0)
        value = 175 + 80 * shift
        rgba = np.dstack([value, value, value, np.full_like(value, 235)]).astype(np.uint8)
        images.append(Image.fromarray(rgba, "RGBA"))
    return images


def oil_still():
    return liquid(False)


def oil_flow():
    return liquid(True)


def coupling(p):
    """The square socket a shaft goes into."""
    x, y = p.x, p.y
    p.shape(disc(x, y, 8, 8, 4.2), STEEL, 3)
    p.hole(rect(x, y, 6, 6, 10, 10))
    p.paint(rect(x, y, 7, 7, 9, 9) < 0, STEEL, 2)


def f_boiler(p, on, phase):
    x, y = p.x, p.y
    p.shape(disc(x, y, 8, 4, 2.6), CASE, 5)
    p.paint(disc(x, y, 8, 4, 1.8) < 0, CASE, 6)
    a = -2.2 + (1.6 if on else 0) + (0.15 * math.sin(TAU * phase) if on else 0)
    u, v = polar(x, y, 8, 4, a)
    p.paint((np.abs(v) < 0.45) & (u > 0) & (u < 1.8), RED, 2)
    mouth(p, 4, 8, 12, 13, on, phase)


def f_millstone(p, on, phase):
    x, y = p.x, p.y
    p.shape(disc(x, y, 8, 8, 6), BRONZE, 3)
    p.shape(disc(x, y, 8, 8, 5), STONE, 3)
    a = TAU * phase / 4 if on else 0
    for k in range(4):
        u, v = polar(x, y, 8, 8, a + TAU * k / 4)
        p.paint((np.abs(v) < 0.5) & (u > 1.5) & (u < 4.8), STONE, 1)
    p.hole(disc(x, y, 8, 8, 1.4))


def f_crank_press(p, on, phase):
    x, y = p.x, p.y
    p.shape(rect(x, y, 3, 2, 13, 14, 1), BRONZE, 2)
    p.hole(rect(x, y, 4, 6, 12, 13))
    a = TAU * phase if on else 0
    p.shape(disc(x, y, 8, 3.5, 1.6), STEEL, 4)
    drop = (1 - math.cos(a)) * 1.8
    p.paint(rect(x, y, 7.3, 5, 8.7, 7 + drop) < 0, STEEL, 4)
    p.shape(rect(x, y, 5, 7 + drop, 11, 8.5 + drop), STEEL, 4)
    p.shape(rect(x, y, 5, 11, 11, 13), STEEL, 3)
    if on:
        p.paint(rect(x, y, 5.5, 10, 10.5, 11) < 0, METAL["bronze"], 4)


def f_lathe(p, on, phase):
    x, y = p.x, p.y
    p.shape(rect(x, y, 2, 4, 14, 12, 1), BRONZE, 2)
    p.hole(rect(x, y, 3, 5, 13, 11))
    p.shape(rect(x, y, 3, 6, 5, 10), STEEL, 4)
    p.shape(rect(x, y, 11, 7, 13, 9), STEEL, 4)
    work = rect(x, y, 5, 7, 11, 9) < 0
    p.paint(work, METAL["iron"], 4)
    shift = int(phase * 4) if on else 0
    p.paint(work & ((x.astype(int) + shift) % 2 == 0), METAL["iron"], 3)
    p.paint(rect(x, y, 7, 10, 9, 12) < 0, ORANGE if on else STEEL, 3)


def f_power_hammer(p, on, phase):
    x, y = p.x, p.y
    p.shape(rect(x, y, 3, 2, 13, 14, 1), BRONZE, 2)
    p.hole(rect(x, y, 4, 3, 12, 13))
    lift = abs(math.sin(math.pi * phase)) * 3 if on else 3
    p.paint(rect(x, y, 7.3, 3, 8.7, 5 + 3 - lift) < 0, STEEL, 4)
    p.shape(rect(x, y, 5, 5 + 3 - lift, 11, 8 + 3 - lift), DARK, 4)
    p.shape(rect(x, y, 4.5, 11, 11.5, 13), STEEL, 3)
    if on and lift < 0.8:
        p.paint(rect(x, y, 5.5, 10, 10.5, 11) < 0, ORANGE, 4)


def f_dynamo(p, on, phase):
    x, y = p.x, p.y
    p.shape(rect(x, y, 2, 3, 14, 13, 1), DARK, 3)
    for cx in (4, 12):
        coil_ = rect(x, y, cx - 1.6, 4, cx + 1.6, 12) < 0
        p.paint(coil_, METAL["copper"], 3)
        p.paint(coil_ & (y.astype(int) % 2 == 0), METAL["copper"], 4)
    spinner(p, 3.2, on, phase, YELLOW, blades=3, rim=STEEL)


def f_steam_engine(p, on, phase):
    x, y = p.x, p.y
    a = TAU * phase if on else 0
    p.shape(disc(x, y, 10, 8, 4.6), STEEL, 3)
    p.hole(disc(x, y, 10, 8, 3.2))
    for k in range(4):
        u, v = polar(x, y, 10, 8, a + TAU * k / 4)
        p.paint((np.abs(v) < 0.5) & (u > 0) & (u < 3.2), STEEL, 4)
    p.shape(rect(x, y, 1.5, 6, 5, 10), BRONZE, 3)
    rod = 5 + 1.4 * (1 + math.cos(a))
    p.paint(rect(x, y, 5, 7.5, rod, 8.5) < 0, STEEL, 5)
    if on:
        p.paint(rect(x, y, 1.5, 4, 3, 5) < 0, CASE, 6)


def f_crucible(p, on, phase):
    x, y = p.x, p.y
    p.shape(rect(x, y, 3, 3, 13, 9, 1), METAL["iron"], 3)
    p.hole(rect(x, y, 4, 4, 12, 8))
    if on:
        p.paint(rect(x, y, 4, 5, 12, 8) < 0, LAVA, 3 + np.sin(x * 1.3 - TAU * phase) * 1.2)
    mouth(p, 5, 11, 11, 14, on, phase)


FRONTS.update({"boiler": f_boiler, "millstone": f_millstone, "crank_press": f_crank_press, "lathe": f_lathe,
               "power_hammer": f_power_hammer, "dynamo": f_dynamo, "steam_engine": f_steam_engine,
               "crucible": f_crucible})
HATCH_KINDS["shaft_output"] = ("shaft", False, 0)


# ---------------------------------------------------------------- workshop items

def belt():
    p = Px()
    x, y = p.x, p.y
    loop = (rect(x, y, 2.5, 3.5, 13.5, 12.5, 4) < 0) & ~(rect(x, y, 4.5, 5.5, 11.5, 10.5, 2.4) < 0)
    p.paint(loop, LEATHER, lit(x, y, 8, 8, 6, 3, 1.2))
    p.paint(loop & (y > 11), LEATHER, 2)
    return p.outline().image()


def forge_hammer():
    p = Px()
    x, y = p.x, p.y
    p.paint(segment(x, y, 3, 13, 9.5, 6.5, 0.9) < 0, WOOD, 3)
    head = poly(x, y, [(7, 2), (13.5, 8.5), (11, 11), (4.5, 4.5)]) < 0
    p.paint(head, STEEL, lit(x, y, 9, 6.5, 4, 4, 1.2))
    p.paint(head & (x + y > 20), STEEL, 2)
    return p.outline().image()


def mortar():
    p = Px()
    x, y = p.x, p.y
    p.paint(segment(x, y, 9, 9, 13, 2.5, 1.1) < 0, STONE, 4)
    bowl = (disc(x, y, 8, 8, 6) < 0) & (y > 8)
    p.paint(bowl, STONE, lit(x, y, 8, 10, 5, 3, 1.2))
    p.paint((np.abs(y - 8.5) < 0.6) & (np.abs(x - 8) < 6), STONE, 5)
    p.paint(rect(x, y, 4.5, 8.8, 11.5, 9.6) < 0, DARK, 2)
    p.shape(rect(x, y, 5, 13.5, 11, 15), STONE, 2)
    return p.outline().image()


def firebrick():
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 2, 5, 14, 11, 0.8), FIREBRICK, 3)
    p.paint(rect(x, y, 2.5, 5.5, 13.5, 6.5) < 0, FIREBRICK, 4)
    p.dot(6, 8, FIREBRICK, 2)
    p.dot(10, 9, FIREBRICK, 2)
    return p.outline().image()


def spare_tubes():
    """A bundle of three boiler tubes held by a band."""
    p = Px()
    x, y = p.x, p.y
    for k, cy in enumerate((5, 8, 11)):
        tube = segment(x, y, 2, cy + 2, 14, cy - 2, 1.2) < 0
        p.paint(tube, METAL["copper"], 3 + (k == 0))
    p.paint(rect(x, y, 7, 2.5, 9, 13.5) < 0, METAL["iron"], 3)
    p.paint(rect(x, y, 7, 2.5, 7.8, 13.5) < 0, METAL["iron"], 4)
    return p.outline().image()


def firebrick_front(active, phase):
    q = Px()
    q.rgb = np.array(firebrick_casing())[:, :, :3].astype(float)
    q.a[:] = True
    f_crucible(q, active, phase)
    return q.image()


# ---------------------------------------------------------------- the shop: classes I and II

GLASS = ramp("#2a3a44", "#5f7b8a", "#9cb8c4", "#c9dde4", "#e6f2f5", "#ffffff")
ACCENT.update({"cutter": RED, "bender": YELLOW, "mixer": GREEN, "caster": ORANGE, "assembler": BLUE,
               "induction_furnace": ORANGE, "distribution_board": YELLOW})


def induction_coil():
    p = casing(STEEL, seams=False)
    x, y = p.x, p.y
    body = rect(x, y, 2.5, 2.5, 13.5, 13.5) < 0
    p.paint(body, METAL["copper"], 3)
    p.paint(body & (y.astype(int) % 2 == 0), METAL["copper"], 4)
    p.paint(body & (y.astype(int) % 2 == 1) & (x > 12), METAL["copper"], 2)
    p.paint((np.abs(x - 8) < 1) & body, STEEL, 2)
    return p.image()


def fitter_bench_top():
    p = Px()
    x, y = p.x, p.y
    p.paint(np.ones((16, 16), bool), WOOD, 3)
    p.paint(y.astype(int) % 4 == 0, WOOD, 2)
    p.shape(rect(x, y, 2, 2, 8, 7), STEEL, 3)
    p.shape(rect(x, y, 3, 7, 7, 9), STEEL, 2)
    p.paint(segment(x, y, 9, 12, 14, 9, 0.7) < 0, STEEL, 4)
    p.paint(rect(x, y, 10, 3, 14, 5) < 0, METAL["bronze"], 4)
    return p.image()


def fitter_bench_side():
    p = Px()
    x, y = p.x, p.y
    p.paint(np.ones((16, 16), bool), WOOD, 2)
    p.shape(rect(x, y, 0, 0, 16, 4), WOOD, 3)
    p.hole(rect(x, y, 2, 6, 14, 14))
    for k, color in ((4, METAL["iron"]), (8, METAL["copper"]), (12, METAL["bronze"])):
        p.shape(rect(x, y, k - 1, 8, k + 1, 13), color, 3)
    return p.image()


def f_cutter(p, on, phase):
    x, y = p.x, p.y
    p.shape(rect(x, y, 2, 3, 14, 13, 1), CASE, 3)
    p.hole(rect(x, y, 3, 4, 13, 12, 1))
    p.shape(gear(x, y, 8, 8, 3.8, 12, 0.8, angle=TAU * phase / 12 if on else 0), STEEL, 4)
    p.dot(7, 7, DARK, 1)
    if on:
        for k in range(3):
            p.dot(4 + (k * 3 + int(phase * 8)) % 9, 11, ORANGE, 5)


def f_bender(p, on, phase):
    x, y = p.x, p.y
    p.shape(rect(x, y, 2, 3, 14, 13, 1), CASE, 3)
    p.hole(rect(x, y, 3, 4, 13, 12))
    for cx in (5, 11):
        p.shape(disc(x, y, cx, 10, 1.8), STEEL, 4)
    drop = (1 - math.cos(TAU * phase)) * 1.5 if on else 0
    p.shape(disc(x, y, 8, 6 + drop, 1.8), STEEL, 4)
    p.paint((np.abs(y - (8.5 + drop * 0.5)) < 0.5) & (np.abs(x - 8) < 4.5), YELLOW, 3)


def f_mixer(p, on, phase):
    x, y = p.x, p.y
    p.shape(disc(x, y, 8, 8, 6), CASE, 3)
    p.hole(disc(x, y, 8, 8, 5))
    if on:
        p.paint(disc(x, y, 8, 8, 4.6) < 0, GREEN, 2 + np.sin(polar(x, y, 8, 8, TAU * phase)[1] * 1.5) * 0.8)
    a = TAU * phase if on else 0.3
    for k in range(2):
        u, v = polar(x, y, 8, 8, a + math.pi * k)
        p.paint((np.abs(v) < 0.6) & (u > 0) & (u < 4.2), STEEL, 4)
    p.dot(7, 7, STEEL, 2)


def f_caster(p, on, phase):
    x, y = p.x, p.y
    p.shape(rect(x, y, 4, 2, 12, 7, 1), CASE, 3)
    p.hole(rect(x, y, 5, 3, 11, 6))
    if on:
        p.paint(rect(x, y, 5, 4, 11, 6) < 0, LAVA, 3 + math.sin(TAU * phase))
        p.paint(rect(x, y, 7.5, 6, 8.5, 10) < 0, LAVA, 4)
    p.shape(rect(x, y, 3, 10, 13, 14), STEEL, 3)
    p.hole(rect(x, y, 5, 11, 11, 13))
    if on:
        p.paint(rect(x, y, 5, 12, 11, 13) < 0, LAVA, 2)


def f_assembler(p, on, phase):
    x, y = p.x, p.y
    p.shape(rect(x, y, 2, 2, 14, 14, 1), CASE, 3)
    p.hole(rect(x, y, 3, 3, 13, 13))
    p.paint(rect(x, y, 3, 10, 13, 13) < 0, PCB, 3)
    arm = 5 + 6 * (0.5 + 0.5 * math.sin(TAU * phase)) if on else 8
    p.paint(rect(x, y, 3, 4, 13, 5) < 0, STEEL, 4)
    p.paint(rect(x, y, arm - 0.5, 5, arm + 0.5, 8.5) < 0, STEEL, 3)
    p.paint(rect(x, y, arm - 1.5, 8.5, arm + 1.5, 9.5) < 0, BLUE if on else STEEL, 4 if on else 2)
    for cx in (5, 8, 11):
        p.dot(cx, 11, DARK, 1)


def f_induction(p, on, phase):
    x, y = p.x, p.y
    p.shape(rect(x, y, 3, 3, 13, 13, 1), METAL["copper"], 3)
    p.hole(rect(x, y, 5, 5, 11, 11))
    if on:
        p.paint(rect(x, y, 5, 5, 11, 11) < 0, FIRE, 3 + np.sin((x + y) * 0.8 - TAU * phase) * 1.2)
    for k in range(3, 13, 2):
        p.paint((np.abs(y - k - 0.5) < 0.5) & ((x < 5) | (x > 11)) & (rect(x, y, 3, 3, 13, 13) < 0), METAL["copper"], 4)


def f_board(p, on, phase):
    x, y = p.x, p.y
    p.shape(rect(x, y, 2, 2, 14, 14, 1), DARK, 3)
    for k, cx in enumerate((4.5, 8, 11.5)):
        p.shape(rect(x, y, cx - 1.2, 4, cx + 1.2, 9), CASE, 5)
        p.paint(rect(x, y, cx - 0.6, 4.5 if (on and (int(phase * 3) + k) % 3) else 6.5, cx + 0.6, 6.5 if (on and (int(phase * 3) + k) % 3) else 8.5) < 0, STEEL, 2)
    p.shape(disc(x, y, 8, 11.5, 2), CASE, 5)
    a = -2.3 + (1.8 + 0.2 * math.sin(TAU * phase) if on else 0)
    u, v = polar(x, y, 8, 11.5, a)
    p.paint((np.abs(v) < 0.4) & (u > 0) & (u < 1.7), RED, 2)


FRONTS.update({"cutter": f_cutter, "bender": f_bender, "mixer": f_mixer, "caster": f_caster,
               "assembler": f_assembler, "induction_furnace": f_induction, "distribution_board": f_board})


def relay():
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 2, 10, 14, 14), WOOD, 3)
    coil_ = rect(x, y, 3, 4, 7, 10) < 0
    p.paint(coil_, METAL["copper"], 3)
    p.paint(coil_ & (y.astype(int) % 2 == 0), METAL["copper"], 4)
    p.paint(segment(x, y, 8, 5, 13, 7, 0.6) < 0, STEEL, 4)
    p.paint(rect(x, y, 12, 7, 13, 10) < 0, METAL["silver"], 4)
    p.paint(segment(x, y, 9.5, 2, 9.5, 5, 0.5) < 0, METAL["iron"], 2)
    return p.outline().image()


def glass_bulb():
    p = Px()
    x, y = p.x, p.y
    p.paint(disc(x, y, 8, 7, 5) < 0, GLASS, 3)
    p.paint(disc(x, y, 6.5, 5.5, 1.3) < 0, GLASS, 5)
    p.paint(rect(x, y, 6, 11, 10, 15) < 0, GLASS, 2)
    p.a &= ~((disc(x, y, 8, 7, 3.6) < 0) & ~(disc(x, y, 6.5, 5.5, 1.3) < 0))
    return p.outline(0.6).image()


def vacuum_tube():
    p = Px()
    x, y = p.x, p.y
    p.paint(rect(x, y, 4.5, 1.5, 11.5, 11, 3) < 0, GLASS, 3)
    p.paint(rect(x, y, 5.5, 4, 10.5, 9) < 0, DARK, 2)
    p.paint((np.abs(y - 6.5) < 0.6) & (np.abs(x - 8) < 2.5), ORANGE, 5)
    p.paint(rect(x, y, 5.5, 2.5, 6.5, 4) < 0, GLASS, 5)
    p.shape(rect(x, y, 4, 11, 12, 13), CASE, 2)
    for k in (5, 7, 9, 11):
        p.paint(rect(x, y, k - 0.5, 13, k + 0.5, 15) < 0, METAL["nickel"], 4)
    return p.outline().image()


def raw_rubber():
    p = Px()
    x, y = p.x, p.y
    blob = (disc(x, y, 7, 9, 5) < 0) | (disc(x, y, 10, 6, 3.4) < 0)
    p.paint(blob, ramp("#2e2410", "#5a4820", "#857034", "#a8904a", "#c8b06a", "#e6d6a0"), lit(x, y, 8, 8, 5, 3, 1.2))
    return p.outline().image()


def rubber():
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 2, 4, 14, 12, 1.5), RUBBER, 3)
    p.paint(rect(x, y, 3, 5, 13, 6) < 0, RUBBER, 5)
    return p.outline().image()


def fuse(heavy=False):
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 5, 3, 11, 13, 1), GLASS, 3)
    p.paint(rect(x, y, 7.4, 3, 8.6, 13) < 0, METAL["gold" if heavy else "copper"], 4)
    for cy in (2, 13):
        p.shape(rect(x, y, 4.5, cy - 1, 11.5, cy + 2), STEEL if heavy else METAL["tin"], 3)
    return p.outline().image()


def heavy_fuse():
    return fuse(True)


def mold(shape):
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 1, 3, 15, 13, 1), STEEL, 3)
    hole = {"plate": rect(x, y, 4, 6, 12, 10) < 0,
            "rod": rect(x, y, 3, 7, 13, 9) < 0,
            "gear": gear(x, y, 8, 8, 3, 8, 1.3) < 0,
            "bulb": (disc(x, y, 8, 7.5, 3) < 0) | (rect(x, y, 7, 9, 9, 12) < 0)}[shape]
    p.hole(hole)
    return p.outline().image()


def extrusion_die(shape):
    """A round steel die plate with the opening the melt is pushed through."""
    p = Px()
    x, y = p.x, p.y
    p.shape(disc(x, y, 8, 8, 7), STEEL, 3)
    p.paint(ring(x, y, 8, 8, 6.2, 0.5) < 0, STEEL, 2)
    for cx, cy in ((3.5, 3.5), (12.5, 3.5), (3.5, 12.5), (12.5, 12.5)):
        p.paint(disc(x, y, cx, cy, 0.8) < 0, STEEL, 1)
    hole = {"sheet": rect(x, y, 3, 7, 13, 9) < 0,
            "tube": (disc(x, y, 8, 8, 3) < 0) & ~(disc(x, y, 8, 8, 1.5) < 0),
            "coating": disc(x, y, 8, 8, 2.4) < 0}[shape]
    p.hole(hole)
    if shape == "coating":
        p.paint(disc(x, y, 8, 8, 1.1) < 0, METAL["copper"], 4)
    return p.outline().image()


def injection_mold(shape):
    """Two steel halves bolted together; the open half shows the cavity."""
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 1, 2, 15, 14, 1), STEEL, 4)
    p.paint(rect(x, y, 1, 7.5, 15, 8.5) < 0, STEEL, 1)
    for cx in (2.5, 13.5):
        for cy in (3.5, 12.5):
            p.paint(disc(x, y, cx, cy, 0.8) < 0, STEEL, 2)
    cavity = {"gear": gear(x, y, 8, 8, 3.6, 8, 1.2) < 0,
              "board": rect(x, y, 4, 4.5, 12, 11.5) < 0,
              "panel": rect(x, y, 3, 3.5, 13, 12.5) < 0,
              "grate": ((rect(x, y, 3, 3.5, 13, 12.5) < 0) & ~(((x.astype(int) - 3) % 3 == 0) | ((y.astype(int) - 3) % 3 == 0)))}[shape]
    p.hole(cavity)
    if shape == "board":
        for cx in (6, 8, 10):
            p.paint(disc(x, y, cx, 8, 0.6) < 0, METAL["copper"], 3)
    return p.outline().image()


def spare_winding_insulated():
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 2, 3, 14, 5), METAL["iron"], 3)
    p.shape(rect(x, y, 2, 11, 14, 13), METAL["iron"], 2)
    wire_ = rect(x, y, 3.5, 5, 12.5, 11, 1) < 0
    p.paint(wire_, RUBBER, 3)
    p.paint(wire_ & (y.astype(int) % 2 == 0), RUBBER, 4)
    p.paint(rect(x, y, 12, 9, 15, 10) < 0, METAL["copper"], 4)
    return p.outline().image()


def spare_drive_steel():
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 1, 7, 15, 9), METAL["steel"], 4)
    g = gear(x, y, 8, 8, 4.4, 8, 2) < 0
    p.paint(g, METAL["steel"], lit(x, y, 8, 8, 6, 3, 1.2))
    p.paint(disc(x, y, 8, 8, 2.2) < 0, STEEL, 2)
    p.paint(disc(x, y, 8, 8, 1.2) < 0, STEEL, 5)
    return p.outline().image()


def spare_heater_nichrome():
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 2, 2.5, 14, 13.5, 1), MORTAR, 4)
    path = np.zeros_like(p.a)
    for cy in (4, 6.5, 9, 11.5):
        path |= (np.abs(y - cy) < 0.5) & (x > 3.5) & (x < 12.5)
    p.paint(path, METAL["nichrome"], 4)
    p.paint(path & (x.astype(int) % 3 == 0), ORANGE, 4)
    return p.outline().image()


# ---------------------------------------------------------------- stage 3: the substation

OIL = ramp("#0e0a06", "#2a1d10", "#4a3418", "#70501f", "#a07a30", "#d4b060")
ACID = ramp("#1d2806", "#3d5410", "#62861c", "#8fbb2c", "#c4e660", "#effcb8")
PORCELAIN = ramp("#5a4a3e", "#9c8c80", "#c9bdb2", "#e6ddd4", "#f6f1ec", "#ffffff")
PLASTIC = ramp("#1d2a33", "#3a5263", "#5b7a8e", "#80a0b3", "#a9c4d4", "#dbeaf2")
PURPLE = ramp("#140820", "#2c1247", "#46206e", "#643596", "#8c5cc4", "#c8a8f0")
METAL.setdefault("oil_shale", ramp("#0a0806", "#1a1511", "#2b241d", "#3d342b", "#544a3f", "#70655a"))
METAL.setdefault("fluorite", ramp("#1e0f33", "#3d2266", "#5e3a96", "#8a62c4", "#7fd0b0", "#d8fff0"))
METAL.setdefault("rock_salt", ramp("#5c3c3c", "#9a6d6d", "#c99c9c", "#e8c4c4", "#f6e0e0", "#ffffff"))
ACCENT.update({"refinery": OIL, "chemical_reactor": ACID, "electrolytic_bath": BLUE, "repair_manipulator": YELLOW,
               "substation": ORANGE})


def f_refinery(p, on, phase):
    """A distillation column with trays; a flame under it while it runs, drips in the sight glass."""
    x, y = p.x, p.y
    p.shape(rect(x, y, 5, 1.5, 11, 14.5, 2), STEEL, 3)
    p.hole(rect(x, y, 6.5, 3, 9.5, 10))
    for k in (4.5, 6.5, 8.5):
        p.paint((np.abs(y - k) < 0.5) & (rect(x, y, 6.5, 3, 9.5, 10) < 0), STEEL, 4)
    if on:
        drip = 3 + (phase * 7) % 7
        p.dot(8, int(drip), OIL, 5)
    p.shape(rect(x, y, 2, 11, 14, 14.5), CASE, 3)
    p.hole(rect(x, y, 4, 12, 12, 14))
    if on:
        flame(p, rect(x, y, 4, 12, 12, 14) < 0, phase)


def f_chemical_reactor(p, on, phase):
    """A round glass vessel of green acid with a stirrer; bubbles rise while it works."""
    x, y = p.x, p.y
    p.shape(disc(x, y, 8, 8.5, 6), STEEL, 3)
    p.hole(disc(x, y, 8, 8.5, 4.8), GLASS, 1)
    level = disc(x, y, 8, 8.5, 4.6) < 0
    p.paint(level & (y > 7), ACID, 3 + (np.sin(x * 1.3 + TAU * phase) * 0.6 if on else 0))
    p.paint(level & (np.abs(y - 7.5) < 0.5), ACID, 5)
    p.paint(rect(x, y, 7.5, 1, 8.5, 10) < 0, STEEL, 4)
    a = TAU * phase if on else 0
    p.paint((np.abs(y - 10.5) < 0.6) & (np.abs(x - 8) < 2.2 * abs(math.cos(a)) + 0.6), STEEL, 4)
    if on:
        for k in range(3):
            by = 12.5 - ((phase * 6 + k * 2) % 5)
            p.dot(5 + k * 3, int(by), ACID, 5)


def f_electrolytic_bath(p, on, phase):
    """A tank of blue electrolyte with copper plates hanging from a bus bar."""
    x, y = p.x, p.y
    p.shape(rect(x, y, 1.5, 2, 14.5, 4), METAL["copper"], 4)
    p.shape(rect(x, y, 2, 5, 14, 14.5, 1), CASE, 3)
    p.hole(rect(x, y, 3, 6, 13, 13.5), WATER, 1)
    p.paint(rect(x, y, 3, 7, 13, 13.5) < 0, WATER, 2.5 + (0.6 * np.sin(x - TAU * phase) if on else 0))
    for k, metal in enumerate(("copper", "lead", "copper", "lead")):
        cx = 4.5 + k * 2.4
        p.paint(rect(x, y, cx - 0.2, 3, cx + 0.2, 7) < 0, STEEL, 4)
        p.shape(rect(x, y, cx - 0.8, 6.5, cx + 0.8, 12.5), METAL[metal], 3)
    if on:
        for k in range(4):
            p.dot(4 + (k * 5 + int(phase * 16)) % 9, 7 + (k * 3) % 5, WATER, 5)


def f_manipulator(p, on, phase):
    """A jointed arm with a gripper over a spare part."""
    x, y = p.x, p.y
    p.shape(rect(x, y, 2, 2, 14, 14, 1), CASE, 3)
    p.hole(rect(x, y, 3, 3, 13, 13))
    swing = math.sin(TAU * phase) * 2.5 if on else 0
    sx, sy = 4.5, 12
    ex, ey = 7.5 + swing * 0.4, 6
    hx, hy = 10.5 + swing, 8.5
    p.shape(disc(x, y, sx, sy, 1.6), STEEL, 3)
    p.paint(segment(x, y, sx, sy, ex, ey, 0.9) < 0, YELLOW, 3)
    p.paint(segment(x, y, ex, ey, hx, hy, 0.8) < 0, YELLOW, 4)
    p.shape(disc(x, y, ex, ey, 1.1), STEEL, 4)
    p.paint(segment(x, y, hx - 1, hy, hx - 1, hy + 2, 0.4) < 0, STEEL, 4)
    p.paint(segment(x, y, hx + 1, hy, hx + 1, hy + 2, 0.4) < 0, STEEL, 4)
    p.shape(gear(x, y, 10.5, 11.5, 1.6, 6, 0.6), METAL["bronze"], 3)


def f_substation(p, on, phase):
    """A warning plate with a bolt and an oil gauge."""
    x, y = p.x, p.y
    p.shape(poly(x, y, [(8, 1.5), (14, 12), (2, 12)]), YELLOW, 3)
    p.paint(poly(x, y, [(8.8, 4.5), (6.4, 8.6), (8.2, 8.6), (7.2, 11), (9.8, 7.4), (8, 7.4), (9.2, 4.5)]) < 0, DARK, 1)
    p.shape(rect(x, y, 3, 13, 13, 15), DARK, 3)
    level = 3 + 10 * (0.85 if on else 0.6)
    p.paint(rect(x, y, 3.5, 13.5, level, 14.5) < 0, OIL, 4 if on else 3)


FRONTS.update({"refinery": f_refinery, "chemical_reactor": f_chemical_reactor,
               "electrolytic_bath": f_electrolytic_bath, "repair_manipulator": f_manipulator, "substation": f_substation})


def transformer_core():
    """Laminated sheets of silicon steel with a copper winding across them."""
    p = Px()
    x, y = p.x, p.y
    m = METAL["silicon_steel"]
    p.paint(np.ones((16, 16), bool), m, 3)
    p.paint(y.astype(int) % 2 == 0, m, 2)
    p.paint((y.astype(int) % 2 == 1) & (x < 1.5), m, 5)
    coil_ = rect(x, y, 4, 0, 12, 16) < 0
    p.paint(coil_, METAL["copper"], 3)
    p.paint(coil_ & (y.astype(int) % 2 == 0), METAL["copper"], 4)
    p.paint(coil_ & (x > 11), METAL["copper"], 2)
    p.paint((x < 1) | (x > 15), m, 1)
    return p.image()


def radiator():
    """Upright cooling fins with oil pipes along top and bottom."""
    p = Px()
    x, y = p.x, p.y
    p.paint(np.ones((16, 16), bool), DARK, 2)
    for fx in range(1, 16, 3):
        fin = (x > fx) & (x < fx + 2) & (y > 2) & (y < 14)
        p.paint(fin, STEEL, 4)
        p.paint(fin & (x < fx + 1), STEEL, 5)
    for py in (1.5, 14.5):
        p.shape(rect(x, y, 0, py - 1.5, 16, py + 1.5), STEEL, 3)
    return p.image()


def pylon_post():
    """Steel lattice: two uprights and cross braces."""
    p = Px()
    x, y = p.x, p.y
    p.paint(np.ones((16, 16), bool), METAL["steel"], 3)
    p.paint((x < 2) | (x > 14), METAL["steel"], 4)
    brace = (np.abs((x + y) % 16 - 8) < 1) | (np.abs((x - y) % 16 - 8) < 1)
    p.paint(brace, METAL["steel"], 5)
    p.paint(~brace & (x > 2) & (x < 14), DARK, 2)
    return p.image()


def porcelain():
    """Glazed porcelain in rings."""
    p = Px()
    x, y = p.x, p.y
    p.paint(np.ones((16, 16), bool), PORCELAIN, 3)
    p.paint(y.astype(int) % 4 == 0, PORCELAIN, 1)
    p.paint(y.astype(int) % 4 == 1, PORCELAIN, 5)
    return p.image()


def line_wire_sprite():
    """A twisted strand, for the wire between pylons."""
    p = Px()
    x, y = p.x, p.y
    p.paint(np.ones((16, 16), bool), METAL["aluminium"], 2)
    p.paint(((x + y * 2).astype(int) % 4) < 2, METAL["aluminium"], 3)
    p.paint(((x + y * 2).astype(int) % 4) == 0, STEEL, 2)
    return p.image()


# ---------------------------------------------------------------- stage 3 items

def caustic_soda():
    p = Px()
    x, y = p.x, p.y
    white = ramp("#4d5054", "#8d9196", "#c4c8cc", "#e2e6ea", "#f4f6f8", "#ffffff")
    for cx, cy in ((5, 10), (9.5, 11), (7, 6.5), (11.5, 7), (4, 5)):
        p.paint(disc(x, y, cx, cy, 2.1) < 0, white, lit(x, y, cx, cy, 2, 3, 1.4))
    return p.outline().image()


def porcelain_blend():
    p = Px()
    x, y = p.x, p.y
    clay = ramp("#3a2e26", "#6e5a4c", "#9c8676", "#bba595", "#d4c2b4", "#ece0d6")
    blob = (disc(x, y, 8, 9.5, 5) < 0) | (disc(x, y, 6, 6, 3) < 0)
    p.paint(blob, clay, lit(x, y, 7, 8, 5, 3, 1.2))
    p.dot(6, 5, clay, 5)
    return p.outline().image()


def porcelain_insulator():
    """A stack of white sheds on a steel pin."""
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 7.2, 0.5, 8.8, 3), STEEL, 4)
    for k, cy in enumerate((4, 7.5, 11)):
        p.shape(box(x, y, 8, cy, 5 - k * 0.4, 1.4, 1), PORCELAIN, 4)
        p.paint(rect(x, y, 6, cy + 1.2, 10, cy + 2.2) < 0, PORCELAIN, 2)
    p.shape(rect(x, y, 6.5, 13, 9.5, 15.5), STEEL, 3)
    return p.outline().image()


def plastic_sheet():
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 2, 3, 14, 13, 0.5), PLASTIC, 3)
    p.paint((np.abs(x - y - 1) < 0.7) & (rect(x, y, 3, 4, 13, 12) < 0), PLASTIC, 5)
    return p.outline().image()


def bitumen():
    p = Px()
    x, y = p.x, p.y
    tar = ramp("#020202", "#0a0a0b", "#161618", "#232327", "#3a3a40", "#7a7a88")
    blob = (disc(x, y, 7.5, 9.5, 5) < 0) | (disc(x, y, 10.5, 6.5, 3) < 0)
    p.paint(blob, tar, lit(x, y, 8, 8, 5, 2.5, 1.5))
    p.dot(6, 7, tar, 5)
    p.dot(9, 5, tar, 5)
    return p.outline().image()


def pure_silicon():
    p = Px()
    x, y = p.x, p.y
    bright = ramp("#141a2e", "#2c3a64", "#4a5e98", "#7086c4", "#a8bcea", "#eef4ff")
    p.paint(box(*polar(x, y, 8, 8, TAU / 8), 0, 0, 3.6, 5.8, 0.5) < 0, bright, lit(x, y, 8, 8, 5, 3, 1.6))
    p.paint(segment(x, y, 5.5, 8.5, 9, 5, 0.4) < 0, bright, 5)
    return p.outline().image()


def silicon_wafer():
    p = Px()
    x, y = p.x, p.y
    p.paint(disc(x, y, 8, 8, 6.4) < 0, SILICON, 3 + np.sin((x - y) * 0.5) * 1.2)
    p.paint((np.abs(y - 14) < 0.6) & (np.abs(x - 8) < 2.5), SILICON, 1)
    return p.outline().image()


def doped_wafer():
    p = Px()
    x, y = p.x, p.y
    wafer = disc(x, y, 8, 8, 6.4) < 0
    p.paint(wafer, SILICON, 3 + np.sin((x - y) * 0.5) * 1.2)
    grid = wafer & ((x.astype(int) % 3 == 0) | (y.astype(int) % 3 == 0)) & (disc(x, y, 8, 8, 5.4) < 0)
    p.paint(grid, METAL["gold"], 3)
    p.paint(wafer & (x.astype(int) % 3 == 1) & (y.astype(int) % 3 == 1), RED, 3)
    return p.outline().image()


def transistor():
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 4, 2, 12, 8.5, 1.2), DARK, 4)
    p.shape(rect(x, y, 4, 1, 12, 2.5), METAL["silver"], 4)
    p.dot(7, 4, DARK, 5)
    for k in (5.5, 8, 10.5):
        p.paint(rect(x, y, k - 0.5, 8.5, k + 0.5, 15) < 0, METAL["tin"], 4)
    return p.outline().image()


def plastic_board():
    p = Px()
    x, y = p.x, p.y
    board = ramp("#2a1d08", "#5e4512", "#94701e", "#c09a36", "#dcc070", "#f4e4b0")
    p.shape(rect(x, y, 1.5, 3, 14.5, 13), board, 3)
    for ty in (5, 8, 11):
        p.paint((np.abs(y - ty) < 0.5) & (x > 3) & (x < 13), METAL["copper"], 2)
    for cx in (4, 12):
        p.dot(cx, 5, METAL["tin"], 5)
        p.dot(cx, 11, METAL["tin"], 5)
    return p.outline().image()


def transistor_circuit():
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 1.5, 3, 14.5, 13), PURPLE, 3)
    for cx in (4.5, 8, 11.5):
        p.shape(rect(x, y, cx - 1.3, 5, cx + 1.3, 8), DARK, 4)
        p.paint(rect(x, y, cx - 0.3, 8, cx + 0.3, 10) < 0, METAL["tin"], 4)
    p.paint((np.abs(y - 11) < 0.5) & (x > 3) & (x < 13), METAL["gold"], 4)
    p.paint((np.abs(y - 8) < 0.5) & ((x < 3) | (x > 13)), METAL["gold"], 3)
    return p.outline().image()


def power_fuse():
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 4.5, 3, 11.5, 13, 1), PORCELAIN, 3)
    p.paint(rect(x, y, 7, 4, 9, 12) < 0, METAL["silver"], 4)
    for cy in (2, 13):
        p.shape(rect(x, y, 3.5, cy - 1.5, 12.5, cy + 2), METAL["copper"], 3)
    p.dot(5, 7, RED, 4)
    return p.outline().image()


def line_wire():
    """A coil of steel-cored aluminium wire."""
    p = Px()
    x, y = p.x, p.y
    alu = METAL["aluminium"]
    p.paint(ring(x, y, 8, 8, 5, 2.4) < 0, alu, lit(x, y, 8, 8, 6, 3, 1.4))
    p.paint((ring(x, y, 8, 8, 5, 2.4) < 0) & ((np.arctan2(y - 8, x - 8) * 4 + 8).astype(int) % 2 == 0), alu, 2)
    p.paint(segment(x, y, 11, 11, 14.5, 14.5, 0.6) < 0, alu, 4)
    p.hole(disc(x, y, 8, 8, 2))
    return p.outline().image()



# ---------------------------------------------------------------- stage 4: the power plant

CONCRETE = ramp("#3a3a38", "#5e5e5b", "#82827e", "#9d9d98", "#b7b7b1", "#d2d2cc")
STAINLESS = ramp("#2a3036", "#4f5860", "#78828c", "#9ea8b1", "#c3ccd3", "#eef2f5")
URANIUM_GLOW = ramp("#0d2406", "#1f4e0c", "#3a8a16", "#62c22a", "#a6f05a", "#e8ffc0")
CLEAN = ramp("#5c6670", "#9aa4ae", "#c8d0d8", "#e2e8ee", "#f2f6f9", "#ffffff")
HATCH_KINDS["energy_input_iv"] = ("energy", True, 4)
HATCH_KINDS["energy_input_v"] = ("energy", True, 5)
ACCENT.update({"high_pressure_boiler": FIRE, "steam_turbine": STEEL, "hydro_turbine": WATER, "nuclear_reactor": URANIUM_GLOW,
               "photolithograph": PURPLE})


def concrete_px():
    p = Px()
    x, y = p.x, p.y
    rng = np.random.default_rng(21)
    p.paint(np.ones((16, 16), bool), CONCRETE, 3 + rng.normal(0, 0.45, (16, 16)))
    p.paint((x < 1) | (y < 1), CONCRETE, 4)
    p.paint((x > 15) | (y > 15), CONCRETE, 1)
    for cx, cy in ((4, 5), (11, 3), (9, 12)):
        p.dot(cx, cy, CONCRETE, 1)
    return p


def concrete():
    return concrete_px().image()


def turbine_px():
    p = casing(STAINLESS, seams=False)
    x, y = p.x, p.y
    for k in (5, 8, 11):
        p.paint((np.abs(y - k) < 0.5) & (x > 2) & (x < 14), STAINLESS, 2)
    return p


def turbine_casing():
    return turbine_px().image()


def cleanroom_px():
    p = casing(CLEAN, seams=True, rivets=False)
    return p


def cleanroom_panel():
    return cleanroom_px().image()


def cleanroom_filter():
    p = casing(CLEAN, seams=False, rivets=False)
    x, y = p.x, p.y
    p.hole(rect(x, y, 2, 2, 14, 14))
    p.paint(((x.astype(int) + y.astype(int)) % 2 == 0) & (rect(x, y, 2.5, 2.5, 13.5, 13.5) < 0), CLEAN, 3)
    p.paint(((x.astype(int) + y.astype(int)) % 2 == 1) & (rect(x, y, 2.5, 2.5, 13.5, 13.5) < 0), CLEAN, 1)
    return p.image()


def boiler_tubes():
    p = Px()
    x, y = p.x, p.y
    p.paint(np.ones((16, 16), bool), DARK, 2)
    for cx in (2.5, 6.5, 10.5, 14.5):
        tube = np.abs(x - cx) < 1.6
        p.paint(tube, STAINLESS, lit(x, y, cx, 8, 1.6, 3, 1.5))
    p.paint((np.abs(y - 3) < 1) | (np.abs(y - 13) < 1), FIRE, 2)
    return p.image()


def turbine_rotor():
    p = Px()
    x, y = p.x, p.y
    p.paint(np.ones((16, 16), bool), DARK, 1)
    for k in range(8):
        u, v = polar(x, y, 8, 8, TAU * k / 8)
        blade = (u > 1.5) & (u < 7.8) & (np.abs(v - (u - 1.5) * 0.25) < 1)
        p.paint(blade, METAL["titanium"], 3 + (k % 2))
    p.shape(disc(x, y, 8, 8, 2.2), STAINLESS, 4)
    return p.image()


def water_turbine():
    p = concrete_px()
    x, y = p.x, p.y
    p.hole(disc(x, y, 8, 8, 6.5), WATER, 1)
    for k in range(5):
        u, v = polar(x, y, 8, 8, TAU * k / 5)
        p.paint((u > 1) & (u < 6) & (np.abs(v + (u - 1) * 0.4) < 0.9), STAINLESS, 4)
    p.shape(disc(x, y, 8, 8, 1.8), STAINLESS, 3)
    return p.image()


def reactor_core():
    p = Px()
    x, y = p.x, p.y
    p.paint(np.ones((16, 16), bool), METAL["zirconium"], 2)
    for cx in (4, 8, 12):
        for cy in (4, 8, 12):
            p.shape(disc(x, y, cx, cy, 1.6), STAINLESS, 4)
            p.dot(cx, cy, URANIUM_GLOW, 4)
    p.paint((x < 1) | (y < 1) | (x > 15) | (y > 15), METAL["zirconium"], 1)
    return p.image()


def f_hp_boiler(p, on, phase):
    x, y = p.x, p.y
    p.shape(rect(x, y, 3, 2.5, 13, 9, 1), STAINLESS, 3)
    p.hole(disc(x, y, 8, 5.8, 2.4))
    p.paint(disc(x, y, 8, 5.8, 1.8) < 0, CASE, 5)
    a = -2.4 + (2.2 + 0.15 * math.sin(TAU * phase) if on else 0)
    u, v = polar(x, y, 8, 5.8, a)
    p.paint((np.abs(v) < 0.4) & (u > 0) & (u < 1.8), RED, 2)
    p.shape(rect(x, y, 3, 10, 13, 14), DARK, 3)
    p.hole(rect(x, y, 4, 11, 12, 13.5))
    if on:
        flame(p, rect(x, y, 4, 11, 12, 13.5) < 0, phase)


def f_steam_turbine(p, on, phase):
    x, y = p.x, p.y
    p.hole(disc(x, y, 8, 8, 6))
    a = TAU * phase / 2 if on else 0.2
    for k in range(8):
        u, v = polar(x, y, 8, 8, a + TAU * k / 8)
        p.paint((u > 1.5) & (u < 5.6) & (np.abs(v - (u - 1.5) * 0.3) < 0.8), METAL["titanium"], 3 + (k % 2))
    p.shape(disc(x, y, 8, 8, 1.6), STAINLESS, 4)
    p.paint(ring(x, y, 8, 8, 6, 1) < 0, STAINLESS, 4)


def f_hydro(p, on, phase):
    x, y = p.x, p.y
    p.shape(rect(x, y, 2, 2, 14, 14, 1), STAINLESS, 3)
    p.hole(rect(x, y, 3, 3, 13, 13), WATER, 1)
    flow = np.sin(y * 1.2 - TAU * phase * (2 if on else 0)) * 0.7
    p.paint(rect(x, y, 3, 3, 13, 13) < 0, WATER, 2.6 + flow + (0.4 if on else -0.4))
    p.shape(disc(x, y, 8, 8, 2.6), STAINLESS, 4)
    a = TAU * phase if on else 0
    u, v = polar(x, y, 8, 8, a)
    p.paint((np.abs(v) < 0.5) & (np.abs(u) < 2.4), DARK, 2)


def f_reactor(p, on, phase):
    x, y = p.x, p.y
    p.shape(disc(x, y, 8, 7, 5.6), STAINLESS, 3)
    p.hole(disc(x, y, 8, 7, 4.4), BLUE if on else DARK, 1)
    if on:
        glow = 3 + 0.8 * math.sin(TAU * phase) - np.hypot(x - 8, y - 7) * 0.4
        p.paint(disc(x, y, 8, 7, 4.2) < 0, PLASMA, glow)
    for k in range(3):
        u, v = polar(x, y, 8, 7, TAU * k / 3 + 0.5)
        p.paint((np.abs(v) < 0.6) & (u > 1) & (u < 4.2), STAINLESS, 4)
    p.shape(rect(x, y, 3, 13, 13, 15), YELLOW, 3)
    p.paint(((x.astype(int) // 2) % 2 == 0) & (rect(x, y, 3, 13, 13, 15) < 0), DARK, 2)


def f_photolithograph(p, on, phase):
    x, y = p.x, p.y
    p.shape(rect(x, y, 2, 2, 14, 14, 1), CLEAN, 2)
    p.hole(rect(x, y, 3, 6, 13, 13))
    p.paint(disc(x, y, 8, 10, 3.2) < 0, SILICON, 3 + np.sin((x - y) * 0.6))
    p.shape(rect(x, y, 6, 2.5, 10, 5), STAINLESS, 4)
    if on:
        beam = (np.abs(x - 8) < 0.7 + (y - 5) * 0.15) & (y > 5) & (y < 10)
        p.paint(beam, PURPLE, 4 + math.sin(TAU * phase) * 0.8)
        p.dot(int(6 + 4 * phase) % 16, 10, PURPLE, 5)


FRONTS.update({"high_pressure_boiler": f_hp_boiler, "steam_turbine": f_steam_turbine, "hydro_turbine": f_hydro,
               "nuclear_reactor": f_reactor, "photolithograph": f_photolithograph})
BASES.update({"steam_turbine": lambda: casing(STAINLESS, seams=False), "hydro_turbine": concrete_px,
              "nuclear_reactor": concrete_px, "photolithograph": cleanroom_px})


def ash():
    p = Px()
    x, y = p.x, p.y
    grey = ramp("#1e1e1e", "#3c3b3a", "#5c5a58", "#7c7976", "#9c9894", "#c4c0bb")
    mound = poly(x, y, [(1.5, 13.6), (4, 10), (7, 7), (8.5, 6.5), (10, 7.5), (12.5, 10.5), (14.5, 13.6)]) < 0
    p.paint(mound, grey, lit(x, y, 8, 10, 6, 3, 1.3))
    for gx, gy in ((5, 11), (9, 9), (11, 12), (7, 12)):
        p.dot(gx, gy, grey, 1)
    return p.outline().image()


def fuel_pellet():
    p = Px()
    x, y = p.x, p.y
    for cx, cy in ((5.5, 10), (10.5, 10), (8, 5.5)):
        p.shape(box(x, y, cx, cy, 2.6, 2.2, 0.8), URANIUM_GLOW, 3)
        p.paint(rect(x, y, cx - 2.4, cy - 2, cx + 2.4, cy - 1.2) < 0, URANIUM_GLOW, 4)
    return p.outline().image()


def fuel_rod(spent=False):
    p = Px()
    x, y = p.x, p.y
    body = segment(x, y, 4, 12, 12, 4, 2.6) < 0
    p.paint(body, METAL["zirconium"], lit(x, y, 8, 8, 4, 3, 1.2))
    for k in range(4):
        cx, cy = 5.2 + k * 1.9, 10.8 - k * 1.9
        p.dot(int(cx), int(cy), DARK if spent else URANIUM_GLOW, 2 if spent else 4)
    p.paint(segment(x, y, 3.2, 12.8, 4.2, 11.8, 2.8) < 0, STAINLESS, 4)
    p.paint(segment(x, y, 11.8, 4.2, 12.8, 3.2, 2.8) < 0, STAINLESS, 4)
    return p.outline().image()


def depleted_fuel_rod():
    return fuel_rod(True)


def chip_die():
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 4, 4, 12, 12), SILICON, 3)
    p.paint(((x.astype(int) % 2 == 0) | (y.astype(int) % 2 == 0)) & (rect(x, y, 5, 5, 11, 11) < 0), METAL["gold"], 3)
    p.paint(rect(x, y, 7, 7, 9, 9) < 0, PURPLE, 4)
    return p.outline().image()


def microcircuit():
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 1.5, 3, 14.5, 13), DARK, 4)
    p.shape(rect(x, y, 5, 5, 11, 11), RUBBER, 2)
    p.paint(rect(x, y, 6.5, 6.5, 9.5, 9.5) < 0, METAL["gold"], 4)
    for k in range(5, 12, 2):
        p.dot(k, 4, METAL["gold"], 4)
        p.dot(k, 11, METAL["gold"], 4)
        p.dot(3, k - 1, METAL["gold"], 3)
        p.dot(12, k - 1, METAL["gold"], 3)
    return p.outline().image()


def spare_blades():
    p = Px()
    x, y = p.x, p.y
    for k in range(3):
        cx = 4 + k * 4
        blade = poly(x, y, [(cx - 1.5, 14), (cx + 1.5, 14), (cx + 2, 4), (cx - 0.5, 1.5)]) < 0
        p.paint(blade, METAL["titanium"], 3 + (k % 2))
    p.shape(rect(x, y, 1.5, 12.5, 14.5, 15), STAINLESS, 3)
    return p.outline().image()


def spare_vessel():
    p = Px()
    x, y = p.x, p.y
    p.shape(rect(x, y, 3, 2, 13, 14, 3), STAINLESS, 3)
    p.hole(rect(x, y, 5, 4, 11, 12, 2), METAL["zirconium"], 2)
    for cy in (6, 10):
        p.paint((np.abs(y - cy) < 0.5) & (rect(x, y, 5, 4, 11, 12) < 0), METAL["zirconium"], 4)
    return p.outline().image()


# ---------------------------------------------------------------- roads

def asphalt_marked():
    """The PixelLab asphalt with a worn dashed white line down the middle: 9 pixels of paint, 7 of gap, so the dashes
    keep their rhythm from block to block."""
    from pathlib import Path
    from PIL import Image
    im = Image.open(Path(__file__).resolve().parent / "pixellab" / "art" / "blocks" / "asphalt.png").convert("RGBA")
    px = im.load()
    for y in range(4, 13):
        for x in (7, 8):
            worn = (x * 7 + y * 13) % 11 == 0
            px[x, y] = (150, 150, 140, 255) if worn else ((222, 222, 212, 255) if x == 7 else (200, 200, 190, 255))
    return im


# ---------------------------------------------------------------- 1.15 logistics

def _belt_frame(shift):
    """A rubber belt between two steel rails, ribs in chevrons pointing up (the way it runs), moved up by shift."""
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            if x in (0, 15):
                px[x, y] = tuple(int(c) for c in STEEL[4 if x == 0 else 2]) + (255,)
                if (y + 2) % 4 == 0:
                    px[x, y] = tuple(int(c) for c in STEEL[6]) + (255,)  # roller bolts
                continue
            if x in (1, 14):
                px[x, y] = tuple(int(c) for c in STEEL[1]) + (255,)
                continue
            v = (y + shift) % 8
            centre = abs(x - 7.5)
            rib = (v - int(centre * 0.6)) % 8  # chevron: the rib sits lower at the edges
            shade = 3 if rib == 0 else 4 if rib == 1 else 2 if rib == 7 else 1
            px[x, y] = tuple(int(c) for c in RUBBER[shade]) + (255,)
    return img


def conveyor_belt(running=False):
    if not running:
        return _belt_frame(0)
    return [_belt_frame(2 * i) for i in range(4)]


def conveyor_belt_side():
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            c = STEEL[3] if y < 14 else STEEL[1]
            if y in (0,):
                c = STEEL[5]
            if x % 8 == 3 and 4 <= y <= 11:
                c = DARK[2]
            px[x, y] = tuple(int(v) for v in c) + (255,)
    return img


def transfer_arm_paint():
    """Industrial orange paint, slightly worn."""
    rng = np.random.default_rng(15)
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    base = np.array(rgb("#e07a1f"), float)
    for y in range(16):
        for x in range(16):
            k = 1.0 + rng.uniform(-0.06, 0.06) - (0.12 if y % 8 == 7 else 0)
            px[x, y] = tuple(int(min(255, v * k)) for v in base) + (255,)
    return img


def transfer_arm_base(top=False):
    """The base: dark steel, a bolt ring on top, yellow and black stripes around the sides."""
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            c = STEEL[2]
            if top:
                r = math.hypot(x - 7.5, y - 7.5)
                if 5.2 < r < 6.4:
                    c = STEEL[5] if (x + y) % 3 == 0 else STEEL[4]
                elif r <= 5.2:
                    c = STEEL[3]
                if x in (0, 15) or y in (0, 15):
                    c = STEEL[1]
            else:
                if y >= 11:
                    c = rgb("#e0b020") if (x + y) % 6 < 3 else DARK[1]
                elif y == 10:
                    c = STEEL[1]
                elif y == 0:
                    c = STEEL[5]
            px[x, y] = tuple(int(v) for v in c) + (255,)
    return img
