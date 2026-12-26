"""Every texture of Ohmworks, drawn with the relief renderer. Returns PIL images, or lists of them for animations."""
import math

import numpy as np

from PIL import Image

from relief import Canvas, Material, box, disc, gear, polar, poly, rect, ring, segment

TAU = 2 * math.pi
FRAMES = 8

METAL = {
    "copper": Material("#2e0f0a", "#6b2a17", "#a44a24", "#cf6e38", "#ee9a5f", "#ffd2a6", gloss=0.5, brushed=0.02),
    "tin": Material("#28353c", "#566870", "#8499a1", "#aec2c8", "#d3e2e5", "#ffffff", gloss=0.5, brushed=0.02),
    "lead": Material("#15162a", "#2e3150", "#4b5076", "#6b7199", "#9197bd", "#c9cdea", gloss=0.35, brushed=0.02),
    "silver": Material("#333d4d", "#68778a", "#9babbc", "#c8d5e1", "#e8f0f6", "#ffffff", gloss=0.65, brushed=0.02),
    "nickel": Material("#2f2c1c", "#5f5a3f", "#8f8863", "#b9b28a", "#dbd5b2", "#fffbe2", gloss=0.5, brushed=0.02),
    "iron": Material("#333333", "#666565", "#979594", "#c2c0be", "#e3e2e0", "#ffffff", gloss=0.5, brushed=0.02),
    "gold": Material("#5c2c06", "#9e5c10", "#d8921c", "#f7c236", "#ffe775", "#fffbd2", gloss=0.6, brushed=0.02),
    "bronze": Material("#33190a", "#6a3c10", "#a0661c", "#c98e30", "#e8b858", "#ffe6a3", gloss=0.5, brushed=0.02),
    "steel": Material("#0f1318", "#2a323b", "#495560", "#6b7985", "#95a4af", "#d3dfe6", gloss=0.6, brushed=0.03),
    "invar": Material("#1f2a20", "#46543f", "#6f8067", "#98a98e", "#bfceb5", "#eef6e6", gloss=0.5, brushed=0.02),
    "electrum": Material("#4d3c0c", "#8a7422", "#c0a83c", "#e6d362", "#f8ee9c", "#fffde0", gloss=0.65, brushed=0.02),
    "coal": Material("#040405", "#101013", "#1e1e23", "#303037", "#4a4a54", "#80808d", gloss=0.5, grain=0.05),
}
CASE = Material("#1d2126", "#454c54", "#6d767f", "#939ca5", "#b5bdc5", "#e6ecf0", gloss=0.4, grain=0.025, brushed=0.03)
DARK = Material("#08090b", "#14171b", "#22272d", "#333a42", "#4d5660", "#7a8590", gloss=0.35, grain=0.02)
RUBBER = Material("#060607", "#121315", "#1f2124", "#2f3236", "#454a50", "#6c737b", gloss=0.2, grain=0.02)
BRICK = Material("#2a120d", "#5a2c20", "#844737", "#a66350", "#c58672", "#e8b8a4", gloss=0.05, grain=0.07)
MORTAR = Material("#1d1512", "#352722", "#4b3a34", "#5f4c45", "#75615a", "#8d7a72", gloss=0, grain=0.05)
STONE = Material("#262626", "#474747", "#656565", "#7f7f7f", "#989898", "#b4b4b4", gloss=0.05, grain=0.05)
WOOD = Material("#1f1207", "#3f2710", "#5f3d1b", "#80562a", "#a3743f", "#cb9d62", gloss=0.1, grain=0.06)
PCB = Material("#04140a", "#0a2b14", "#134a22", "#1f6b33", "#349150", "#72cf8c", gloss=0.25, grain=0.02)
PCB_BLUE = Material("#050c22", "#0b1b45", "#14306f", "#21489b", "#3a6dca", "#86b4ff", gloss=0.25, grain=0.02)
YELLOW = Material("#4a2c04", "#8f5d08", "#cc9010", "#f2bc22", "#ffdc5e", "#fff5bd", gloss=0.4)
ORANGE = Material("#3d0d04", "#861f0b", "#c23a14", "#e85a24", "#ff8a50", "#ffd0ae", gloss=0.4)
SILICON = Material("#0a0e1c", "#1a2340", "#2c3b66", "#43558a", "#6c80b4", "#c3d2f5", gloss=0.8, grain=0.01)
SOLAR = Material("#030a1f", "#0a1f4d", "#12357d", "#1d4fae", "#3b7be0", "#a8d2ff", gloss=0.8, grain=0.01)
SOLAR_2 = Material("#12041f", "#2c0c55", "#4a1a8a", "#6d30bd", "#9b5cec", "#e2c4ff", gloss=0.8, grain=0.01)

FIRE = Material("#4a0a02", "#a81f05", "#e8500c", "#ff8d1f", "#ffc94a", "#fff6bf")
LAVA = Material("#3a0602", "#8a1a04", "#d8400a", "#ff7a18", "#ffb53a", "#ffeb9a")
WATER = Material("#06163f", "#0e2f78", "#1b52b0", "#2f7bdc", "#69aef5", "#e0f5ff")
PLASMA = Material("#06204a", "#0c4a8f", "#1a86d0", "#48c4f5", "#a2ecff", "#ffffff")
GREEN = Material("#05240c", "#0d5a1f", "#1fa03a", "#4be068", "#a8ffb4", "#ffffff")
RED = Material("#2a0303", "#6b0a0a", "#b81a14", "#f04030", "#ff8a70", "#ffe0d0")
WHITE = Material("#30343a", "#70777f", "#a8b0b8", "#d8dee4", "#f4f7fa", "#ffffff")

# Accent color and side panel style of each machine.
STYLE = {
    "generator": (FIRE, "vent"), "geothermal_generator": (LAVA, "pipes"), "wind_turbine": (WHITE, "panel"),
    "solar_panel": (PLASMA, "panel"), "advanced_solar_panel": (PLASMA, "panel"),
    "battery_box": (YELLOW, "cells"), "energy_cell": (PLASMA, "cells"),
    "crusher": (YELLOW, "gears"), "ore_washer": (WATER, "pipes"), "centrifuge": (GREEN, "gears"),
    "electric_furnace": (RED, "vent"), "press": (YELLOW, "pipes"), "wire_mill": (ORANGE, "gears"),
    "alloy_smelter": (FIRE, "vent"),
}


# ---------------------------------------------------------------- parts shared by blocks

def bolt(c, cx, cy, z=2.0, r=1.15, material=None):
    c.add(disc(c.x, c.y, cx, cy, r), z + 0.8, material or METAL["steel"], bevel=r, rise=0.8, dome=True)


def body(seed, material=CASE, frame=True):
    """The common housing: a beveled plate with a sunken middle and a bolt in each corner."""
    c = Canvas(seed=seed)
    x, y = c.x, c.y
    c.add(rect(x, y, -0.2, -0.2, 32.2, 32.2, 1), 2.6, material, bevel=1.3, rise=1.1)
    if frame:
        c.cut(rect(x, y, 4, 4, 28, 28, 1.5), 1.0, bevel=1.0)
        for bx in (2.5, 29.5):
            for by in (2.5, 29.5):
                bolt(c, bx, by, 2.4)
    return c


def lamp(c, cx, cy, material, on, r=1.2):
    c.add(disc(c.x, c.y, cx, cy, r + 0.8), 2.8, DARK, bevel=0.6)
    if on:
        c.light(disc(c.x, c.y, cx, cy, r), material, 0.95 - np.hypot(c.x - cx + 0.4, c.y - cy + 0.4) * 0.22)
    else:
        c.add(disc(c.x, c.y, cx, cy, r), 3.0, material, bevel=r, rise=0.5, dome=True, tint=-0.28)


def window(c, x1, y1, x2, y2, r=1.5, trim=None):
    """A dark opening with a raised rim."""
    c.add(rect(c.x, c.y, x1 - 1.6, y1 - 1.6, x2 + 1.6, y2 + 1.6, r + 1.2), 3.2, trim or METAL["steel"], bevel=1.0)
    c.add(rect(c.x, c.y, x1, y1, x2, y2, r), 0.2, DARK, bevel=0.01, rise=0, tint=-0.1)
    return rect(c.x, c.y, x1, y1, x2, y2, r)


def flames(c, base, height, phase, seed=0):
    """Looping fire: brightness falls with height, the edge is stirred by travelling waves."""
    x, y = c.x, c.y
    wave = (np.sin(x * 1.15 + TAU * phase + seed) * 1.5 + np.sin(x * 2.3 - 2 * TAU * phase + seed * 2) * 1.0
            + np.sin(x * 0.55 + y * 0.7 + 2 * TAU * phase) * 1.1)
    return np.clip(1.06 - (base - y) / (height + wave) * 0.95, 0, 1)


def fire(c, area, base, height, phase, material=FIRE):
    value = flames(c, base, height, phase)
    c.light(np.where(value > 0.08, area, 1.0), material, value)


def embers(c, area, base):
    c.add(np.maximum(area, base - 3 - c.y), 1.0, METAL["coal"], bevel=0.8, tint=np.sin(c.x * 2.1) * 0.06)


def bars(c, xs, y1, y2, width=1.5, material=None):
    for bx in xs:
        c.add(rect(c.x, c.y, bx - width / 2, y1, bx + width / 2, y2), 2.6, material or METAL["steel"],
              bevel=width / 2, rise=0.9, dome=True)


# ---------------------------------------------------------------- housings

def machine_casing():
    c = body(1)
    c.add(rect(c.x, c.y, 7, 7, 25, 25, 2), 2.4, CASE, bevel=1.0)
    for a in (11.5, 16, 20.5):
        c.cut(rect(c.x, c.y, 10, a - 0.6, 22, a + 0.6, 0.6), 0.7, bevel=0.6)
    return c.render()


def steel_casing():
    c = body(2, METAL["steel"])
    cross = np.minimum(segment(c.x, c.y, 5, 5, 27, 27, 3.4), segment(c.x, c.y, 27, 5, 5, 27, 3.4))
    c.add(np.maximum(cross, rect(c.x, c.y, 4.2, 4.2, 27.8, 27.8)), 2.5, METAL["steel"], bevel=0.9)
    c.add(disc(c.x, c.y, 16, 16, 4.2), 3.1, METAL["steel"], bevel=1)
    bolt(c, 16, 16, 3.1, 2)
    return c.render()


def bricks(c):
    c.add(rect(c.x, c.y, -1, -1, 33, 33), 0.6, MORTAR, bevel=0.01, rise=0)
    rng = np.random.default_rng(5)
    for row in range(5):
        for column in range(-1, 4):
            left = column * 10.667 + (row % 2) * 5.333
            c.add(rect(c.x, c.y, left + 0.5, row * 6.4 + 0.5, left + 10.2, row * 6.4 + 5.9, 0.7), 1.9, BRICK, bevel=0.8,
                  tint=rng.uniform(-0.1, 0.08))


def heat_frame(c):
    frame = -rect(c.x, c.y, 2.6, 2.6, 29.4, 29.4, 1)
    c.add(np.maximum(frame, rect(c.x, c.y, -0.2, -0.2, 32.2, 32.2)), 2.9, METAL["invar"], bevel=0.9)
    for bx in (2, 30):
        for by in (2, 30):
            c.add(box(c.x, c.y, bx, by, 3, 3, 1), 3.3, METAL["invar"], bevel=0.8)
            bolt(c, bx + (0.4 if bx < 16 else -0.4), by + (0.4 if by < 16 else -0.4), 3.2)


def heat_casing():
    c = Canvas(seed=3)
    bricks(c)
    heat_frame(c)
    return c.render()


def machine_port():
    frames = []
    for i in range(FRAMES):
        c = body(4)
        x, y = c.x, c.y
        c.add(disc(x, y, 16, 16, 11), 3.2, METAL["copper"], bevel=1.4)
        c.add(disc(x, y, 16, 16, 8.4), 2.0, DARK, bevel=0.6)
        c.add(ring(x, y, 16, 16, 6, 2.2), 2.8, METAL["steel"], bevel=0.8)
        pulse = 0.62 + 0.2 * math.sin(TAU * i / FRAMES)
        c.light(disc(x, y, 16, 16, 3.6), PLASMA, pulse + 0.3 - np.hypot(x - 16, y - 16) * 0.12)
        for a in range(6):
            bolt(c, 16 + 9.7 * math.cos(TAU * a / 6), 16 + 9.7 * math.sin(TAU * a / 6), 3.2, 0.9)
        frames.append(c.render())
    return frames


def metal_block(name):
    m = METAL[name]
    c = Canvas(seed=len(name) * 7)
    x, y = c.x, c.y
    c.add(rect(x, y, -0.2, -0.2, 32.2, 32.2, 1), 2.4, m, bevel=1.6)
    c.cut(rect(x, y, 3.4, 3.4, 28.6, 28.6, 1), 0.9, bevel=0.9)
    for px in (4.6, 16.6):
        for py in (4.6, 16.6):
            sheen = (px - x + py - y) * 0.008 + 0.06
            c.add(rect(x, y, px, py, px + 10.8, py + 10.8, 1.2), 2.7, m, bevel=1.5, tint=sheen)
            c.cut(rect(x, y, px + 3, py + 3, px + 7.8, py + 7.8, 0.8), 0.5, bevel=0.7)
    return c.render()


def ore(name):
    """Only the mineral; the stone behind it is the game's own texture."""
    m = METAL[name]
    c = Canvas(seed=11)
    rng = np.random.default_rng(sum(map(ord, name)))
    spots = [(6, 6), (17.5, 4.8), (26.5, 10), (11, 15.5), (22, 18.5), (5.5, 24.5), (15, 26.5), (27, 27)]
    shapes = []
    for cx, cy in spots:
        for k in range(3):
            a = TAU * (k / 3 + rng.uniform(0, 0.2))
            ox, oy, r = cx + math.cos(a) * 1.9, cy + math.sin(a) * 1.7, rng.uniform(1.8, 2.7)
            points = [(ox + math.cos(TAU * j / 6 + a) * r * rng.uniform(0.8, 1.15),
                       oy + math.sin(TAU * j / 6 + a) * r * rng.uniform(0.75, 1.1)) for j in range(6)]
            shapes.append(poly(c.x, c.y, points))
    for d in shapes:
        c.add(d - 0.9, 0.4, STONE, bevel=0.8, tint=-0.3)
    for d in shapes:
        c.add(d, 2.2, m, bevel=1.7, rise=1.5, tint=0.07)
    return c.render()


def side(name):
    accent, style = STYLE[name]
    c = body(sum(map(ord, name)))
    x, y = c.x, c.y
    if style == "vent":
        for i in range(5):
            top = 7.5 + i * 3.7
            c.cut(rect(x, y, 7, top, 25, top + 2.4, 0.8), 1.5, DARK, bevel=0.6)
            c.add(rect(x, y, 7, top - 0.4, 25, top + 0.9, 0.4), 2.5, CASE, bevel=0.6)
    elif style == "pipes":
        c.cut(rect(x, y, 6, 6, 26, 26, 1), 1.0, DARK, bevel=0.8)
        for px, m in ((10, METAL["copper"]), (16, METAL["steel"]), (22, METAL["copper"])):
            c.add(rect(x, y, px - 1.9, 5, px + 1.9, 27), 3.0, m, bevel=1.9, rise=1.7, dome=True)
            for py in (9, 23):
                c.add(rect(x, y, px - 2.6, py - 1.2, px + 2.6, py + 1.2, 0.5), 3.6, CASE, bevel=0.7)
    elif style == "gears":
        c.add(disc(x, y, 16, 16, 9.6), 2.7, CASE, bevel=1.2)
        c.cut(disc(x, y, 16, 16, 7.8), 1.4, DARK, bevel=0.8)
        c.add(gear(x, y, 16, 16, 5.8, 10, 1.6), 2.6, METAL["bronze"], bevel=0.9)
        c.cut(disc(x, y, 16, 16, 2.2), 1.2, DARK, bevel=0.6)
        bolt(c, 16, 16, 2.6, 1.3)
    elif style == "cells":
        for px in (8.2, 16, 23.8):
            c.cut(rect(x, y, px - 3.2, 6, px + 3.2, 26, 1), 0.9, DARK, bevel=0.6)
            c.add(rect(x, y, px - 2.4, 8, px + 2.4, 25, 0.8), 3.0, METAL["steel"], bevel=2.4, rise=1.5, dome=True)
            c.add(rect(x, y, px - 2.4, 13, px + 2.4, 18), 3.05, accent, bevel=2.4, rise=1.5, dome=True, tint=-0.05)
            c.add(rect(x, y, px - 1.2, 6.6, px + 1.2, 8.2), 2.4, METAL["copper"], bevel=0.6)
    else:
        c.add(rect(x, y, 6.5, 6.5, 25.5, 25.5, 1.5), 2.3, CASE, bevel=0.9)
        c.cut(rect(x, y, 9, 9.5, 23, 10.8, 0.5), 0.7, bevel=0.5)
        c.cut(rect(x, y, 9, 21.2, 23, 22.5, 0.5), 0.7, bevel=0.5)
        c.add(rect(x, y, 11, 13.2, 21, 18.8, 0.8), 2.8, accent, bevel=0.8, tint=-0.1)
    return c.render()


def top(name):
    c = body(sum(map(ord, name)) + 1)
    x, y = c.x, c.y
    c.add(disc(x, y, 16, 16, 10.4), 2.8, CASE, bevel=1.2)
    c.cut(disc(x, y, 16, 16, 8.6), 2.0, DARK, bevel=0.8)
    for k in range(5):
        u, v = polar(x, y, 16, 16, TAU * k / 5)
        c.add(np.maximum(box(u - v * 0.35, v, 4.6, 0, 3.4, 1.8, 1.2), disc(x, y, 16, 16, 8.2)), 1.8, METAL["steel"], bevel=1.4)
    for r in (3.4, 6.4):
        c.add(ring(x, y, 16, 16, r, 0.9), 2.9, CASE, bevel=0.4)
    for k in range(4):
        u, v = polar(x, y, 16, 16, TAU * k / 8)
        c.add(np.maximum(np.abs(v) - 0.5, disc(x, y, 16, 16, 8.8)), 2.9, CASE, bevel=0.4)
    c.add(disc(x, y, 16, 16, 2.2), 3.4, STYLE[name][0], bevel=1.2, dome=True, tint=-0.05)
    return c.render()


def back(name):
    accent = STYLE[name][0]
    c = body(sum(map(ord, name)) + 2)
    x, y = c.x, c.y
    c.add(box(x, y, 16, 16, 8.5, 8.5, 2.5), 2.8, CASE, bevel=1.0)
    c.add(disc(x, y, 16, 16, 6.6), 3.6, METAL["copper"], bevel=1.4)
    c.cut(disc(x, y, 16, 16, 4.6), 2.6, DARK, bevel=0.8)
    for k in range(3):
        a = TAU * k / 3 - TAU / 4
        c.add(disc(x, y, 16 + 2.3 * math.cos(a), 16 + 2.3 * math.sin(a), 1.15), 2.4, METAL["gold"], bevel=0.8, dome=True)
    for bx in (9.6, 22.4):
        for by in (9.6, 22.4):
            bolt(c, bx, by, 2.8, 0.95)
    c.add(rect(x, y, 10, 26, 22, 27.3, 0.5), 2.3, accent, bevel=0.5, tint=-0.05)
    return c.render()


def multi_side(name):
    return heat_casing() if name in ("blast_furnace", "industrial_furnace") else steel_casing()


def solar_top(advanced=False):
    m = SOLAR_2 if advanced else SOLAR
    frames = []
    for i in range(16 if advanced else 1):
        c = Canvas(seed=21)
        x, y = c.x, c.y
        c.add(rect(x, y, -0.2, -0.2, 32.2, 32.2, 1), 2.8, METAL["electrum"] if advanced else CASE, bevel=1.2)
        c.cut(rect(x, y, 2, 2, 30, 30, 0.6), 1.4, DARK, bevel=0.6)
        size = 9.333
        for gx in range(3):
            for gy in range(3):
                left, up = 2 + gx * size, 2 + gy * size
                sheen = 0.16 * np.exp(-((x + y - 24 - gx * 3) / 7) ** 2)
                cell = rect(x, y, left + 0.45, up + 0.45, left + size - 0.45, up + size - 0.45, 1.3)
                c.add(cell, 2.0, m, bevel=0.6, tint=sheen - 0.05)
                for k in (1, 2):
                    line = np.maximum(np.abs(y - up - size * k / 3) - 0.28, cell + 0.4)
                    c.add(line, 2.15, METAL["silver"], bevel=0.2, tint=-0.15)
        if advanced:
            wave = np.exp(-((((x + y) / 64 - i / 16 + 0.5) % 1 - 0.5) / 0.07) ** 2)
            lines = np.minimum(np.abs((x - 2) % size - 0) - 0.35, np.abs((y - 2) % size) - 0.35)
            c.light(np.maximum(lines, rect(x, y, 2.2, 2.2, 29.8, 29.8)), PLASMA, 0.3 + 0.6 * wave)
        frames.append(c.render())
    return frames if advanced else frames[0]


# ---------------------------------------------------------------- machine fronts

def front(name, active, phase=0.0):
    angle = TAU * phase
    if name in ("blast_furnace", "industrial_furnace"):
        c = Canvas(seed=3)
        bricks(c)
        heat_frame(c)
    elif name in ("industrial_crusher", "large_generator"):
        c = body(2, METAL["steel"])
    else:
        c = body(sum(map(ord, name)) + 3)
    x, y = c.x, c.y
    FRONTS[name](c, x, y, active, phase, angle)
    return c.render()


def f_generator(c, x, y, on, phase, angle):
    c.add(disc(x, y, 22.3, 9, 4.2), 3.2, METAL["bronze"], bevel=1)
    c.add(disc(x, y, 22.3, 9, 3), 2.8, WHITE, bevel=0.3)
    a = -2.4 + (1.9 + 0.15 * math.sin(angle) if on else 0)
    c.add(segment(x, y, 22.3, 9, 22.3 + 2.4 * math.cos(a), 9 + 2.4 * math.sin(a), 0.9), 3.1, RED, bevel=0.3)
    for k in range(3):
        c.cut(rect(x, y, 6, 6 + k * 2.6, 15, 7.3 + k * 2.6, 0.6), 1.3, DARK, bevel=0.5)
    area = window(c, 6, 16.5, 26, 26, 1.5, METAL["iron"])
    embers(c, area, 26)
    if on:
        fire(c, area, 27, 9, phase)
    bars(c, (9.3, 12.7, 16, 19.3, 22.7), 15.6, 27)


def f_geothermal(c, x, y, on, phase, angle):
    for px in (5.4, 26.6):
        c.add(rect(x, y, px - 1.7, 3, px + 1.7, 29), 3.0, METAL["copper"], bevel=1.7, rise=1.4, dome=True)
        for py in (8, 24):
            c.add(rect(x, y, px - 2.3, py - 1.1, px + 2.3, py + 1.1, 0.4), 3.5, CASE, bevel=0.6)
    c.add(disc(x, y, 16, 16, 9.4), 3.6, METAL["steel"], bevel=1.4)
    area = disc(x, y, 16, 16, 7.4)
    flow = (np.sin(x * 0.75 + angle) + np.sin(y * 0.9 - angle + np.sin(x * 0.6 + angle)) + np.sin((x + y) * 0.55 + 2 * angle)) / 3
    if on:
        c.light(area, LAVA, 0.6 + 0.36 * flow)
    else:
        c.add(area, 1.0, METAL["coal"], bevel=0.3, tint=0.1 * flow)
        c.light(np.maximum(np.abs(flow) - 0.05, area), LAVA, 0.22)
    for k in range(8):
        bolt(c, 16 + 8.4 * math.cos(TAU * k / 8), 16 + 8.4 * math.sin(TAU * k / 8), 3.6, 0.8)


def f_wind(c, x, y, on, phase, angle):
    c.add(disc(x, y, 16, 16, 12.6), 3.3, CASE, bevel=1.6)
    c.cut(disc(x, y, 16, 16, 10.8), 2.8, DARK, bevel=0.8)
    for k in range(3):
        u, v = polar(x, y, 16, 16, TAU * k / 3 + angle / 3 - 0.5)
        blade = poly(u, v, [(0, -1.2), (4, -2.3), (10, -1.0), (10.2, 0.4), (4, 1.5), (0, 1.2)])
        c.add(blade, 2.6, WHITE, bevel=1.3)
        c.add(np.maximum(blade, np.abs(u - 8.4) - 0.8), 2.65, RED, bevel=1.0)
    c.add(disc(x, y, 16, 16, 3), 3.7, METAL["copper"], bevel=2.6, rise=1.6, dome=True)


def f_battery(c, x, y, on, phase, angle):
    c.add(disc(x, y, 16, 14.5, 8.6), 3.2, METAL["copper"], bevel=1.6)
    c.cut(disc(x, y, 16, 14.5, 6.3), 1.8, DARK, bevel=0.8)
    c.add(disc(x, y, 16, 14.5, 4.4), 3.0, METAL["copper"], bevel=1.2)
    bolt_shape = poly(x, y, [(17.4, 10.6), (13.2, 15.2), (15.6, 15.2), (14.5, 18.6), (18.9, 13.8), (16.5, 13.8)])
    c.light(bolt_shape, YELLOW, 0.85)
    for k in range(5):
        c.add(rect(x, y, 6.6 + k * 3.9, 25, 9.6 + k * 3.9, 27.4, 0.5), 2.6, DARK, bevel=0.5)
        c.light(rect(x, y, 7.2 + k * 3.9, 25.6, 9.0 + k * 3.9, 26.8, 0.3), GREEN if k else YELLOW, 0.62)


def f_energy_cell(c, x, y, on, phase, angle):
    pulse = 0.5 + 0.5 * math.sin(angle)
    hexagon = lambda r: [(16 + r * math.cos(TAU * k / 6 + TAU / 12), 16 + r * math.sin(TAU * k / 6 + TAU / 12)) for k in range(6)]
    c.add(poly(x, y, hexagon(12.2)), 3.4, METAL["steel"], bevel=1.4)
    c.add(poly(x, y, hexagon(9.6)), 1.6, DARK, bevel=0.4)
    r = np.hypot(x - 16, y - 16)
    facet = np.cos(6 * np.arctan2(y - 16, x - 16)) * 0.05
    c.light(poly(x, y, hexagon(7.6)), PLASMA, 0.86 + 0.12 * pulse - r * (0.085 - 0.02 * pulse) + facet)
    for k in range(6):
        a = TAU * k / 6 + TAU / 12
        c.add(segment(x, y, 16 + 5.4 * math.cos(a), 16 + 5.4 * math.sin(a), 16 + 11 * math.cos(a), 16 + 11 * math.sin(a), 1.6),
              3.6, METAL["electrum"], bevel=0.8)


def f_crusher(c, x, y, on, phase, angle):
    c.add(poly(x, y, [(7, 4.6), (25, 4.6), (21.5, 9.6), (10.5, 9.6)]), 3.2, METAL["steel"], bevel=1)
    c.cut(poly(x, y, [(9.2, 5.8), (22.8, 5.8), (20.6, 8.6), (11.4, 8.6)]), 2, DARK, bevel=0.7)
    area = window(c, 5.8, 11.6, 26.2, 24.6, 1.5)
    for cx, sign in ((10.9, 1), (21.1, -1)):
        d = gear(x, y, cx, 18.1, 4.9, 9, 1.9, sign * angle / 9 * 2 + (0 if sign > 0 else TAU / 18))
        c.add(np.maximum(d, area), 2.4, METAL["steel"], bevel=1.1, tint=0.08)
        c.add(disc(x, y, cx, 18.1, 2.2), 3.0, METAL["bronze"], bevel=1)
        bolt(c, cx, 18.1, 3.0, 1.0)
    for k in range(6):
        stripe = np.maximum(np.abs((x + y * 0.9 - k * 5.2 - 26.5)) - 1.3, rect(x, y, 5, 26.6, 27, 28, 0.2))
        c.add(stripe, 2.1, YELLOW, bevel=0.2)
    lamp(c, 16, 29.6, GREEN if on else RED, on, 0.8)


def f_washer(c, x, y, on, phase, angle):
    c.add(disc(x, y, 16, 15.5, 11.2), 3.6, CASE, bevel=1.5)
    c.add(ring(x, y, 16, 15.5, 9.6, 1.4), 3.9, METAL["steel"], bevel=0.7)
    area = disc(x, y, 16, 15.5, 8.8)
    c.add(area, 0.4, DARK, bevel=0.2, rise=0)
    swing = 1.3 if on else 0.25
    level = 13.5 + np.sin(x * 0.7 + angle) * swing + np.sin(x * 1.3 - 2 * angle) * swing * 0.5
    water = np.maximum(level - y, area)
    depth = 0.62 - (y - level) * 0.03 + 0.09 * np.sin(x * 0.9 + y * 0.8 + (angle if on else 0))
    c.light(water, WATER, depth)
    c.light(np.maximum(np.abs(y - level) - 0.45, area), WATER, 0.92)
    for k in range(6):
        rise = ((k * 0.37 + (phase if on else 0)) % 1)
        bx, by = 10.5 + (k * 4.3) % 11, 22 - rise * 8
        c.light(np.maximum(ring(x, y, bx, by, 0.8, 0.6), np.maximum(area + 0.4, level - y)), WATER, 1.0)
    c.light(np.maximum(segment(x, y, 10.2, 12.5, 13, 9.4, 1), area), WATER, 0.97)
    lamp(c, 7, 28, WATER, on)
    c.add(rect(x, y, 12, 27, 25, 29, 0.6), 2.5, DARK, bevel=0.5)


def f_centrifuge(c, x, y, on, phase, angle):
    c.add(disc(x, y, 16, 16, 12.4), 3.5, CASE, bevel=1.6)
    c.cut(disc(x, y, 16, 16, 10.4), 2.6, DARK, bevel=0.8)
    c.add(disc(x, y, 16, 16, 8.8), 2.0, METAL["steel"], bevel=1)
    for k in range(4):
        u, v = polar(x, y, 16, 16, TAU * k / 4 + angle / 4)
        c.add(box(u, v, 5.6, 0, 2.6, 1.6, 1.5), 3.0, METAL["copper"], bevel=1.5, dome=True)
        c.light(box(u, v, 6.4, 0, 1.2, 0.7, 0.6), GREEN, 0.75 if on else 0.2)
    c.add(disc(x, y, 16, 16, 2.6), 3.6, METAL["bronze"], bevel=1.8, dome=True)
    if on:
        a = np.arctan2(y - 16, x - 16)
        streak = np.maximum(ring(x, y, 16, 16, 9.6, 0.7), -np.cos(a * 2 - angle) + 0.55)
        c.light(streak, GREEN, 0.7)


def coils(c, area, x1, x2, ys, on, phase):
    x, y = c.x, c.y
    for k, cy in enumerate(ys):
        line = np.maximum(np.abs(y - cy - np.sin((x - x1) * 1.35) * 0.85) - 0.75, area)
        if on:
            heat = 0.72 + 0.12 * math.sin(TAU * (phase + k / len(ys)))
            c.light(line, FIRE, heat + 0.16 * np.cos((x - x1) * 1.35))
        else:
            c.add(line, 1.8, METAL["copper"], bevel=0.7, tint=-0.15)


def f_electric_furnace(c, x, y, on, phase, angle):
    area = window(c, 6.4, 12.4, 25.6, 25.6, 2, METAL["iron"])
    coils(c, area, 6, 26, (15.4, 19, 22.6), on, phase)
    c.add(rect(x, y, 6, 5.6, 17, 9, 0.8), 2.6, DARK, bevel=0.6)
    for k in range(4):
        lit = on and k <= 2 + round(math.sin(angle) * 0.6)
        c.light(rect(x, y, 7 + k * 2.4, 6.5, 8.6 + k * 2.4, 8.1, 0.2), RED, 0.65 if lit else 0.18)
    c.add(disc(x, y, 23, 7.3, 2.6), 3.4, METAL["steel"], bevel=1)
    c.cut(segment(x, y, 23, 7.3, 24.2, 5.6, 0.8), 0.8, DARK, bevel=0.3)


def f_press(c, x, y, on, phase, angle):
    window(c, 6.4, 5.4, 25.6, 26.6, 1.5)
    travel = (1 - math.cos(angle)) / 2 * 6 if on else 0
    for px in (9, 23):
        c.add(rect(x, y, px - 1.2, 5.4, px + 1.2, 26.6), 2.0, METAL["silver"], bevel=1.2, dome=True)
    head = 11.5 + travel
    c.add(rect(x, y, 13.2, 5.4, 18.8, head), 2.6, METAL["steel"], bevel=2.8, rise=1.8, dome=True)
    c.add(rect(x, y, 7.6, head, 24.4, head + 4.2, 0.6), 3.6, CASE, bevel=1.0)
    c.add(rect(x, y, 7.6, head + 2.9, 24.4, head + 4.2, 0.4), 3.7, YELLOW, bevel=0.5)
    c.add(rect(x, y, 7.2, 23.6, 24.8, 26.6, 0.4), 3.2, METAL["steel"], bevel=0.9)
    plate = rect(x, y, 10.5, 22.2, 21.5, 23.8, 0.5)
    if on:
        c.light(plate, FIRE, 0.5 + 0.2 * (travel / 6))
    else:
        c.add(plate, 3.4, METAL["copper"], bevel=0.5)


def f_wire_mill(c, x, y, on, phase, angle):
    area = window(c, 5.6, 6.4, 26.4, 25.6, 1.5)
    for cx, cy, r, sign in ((11, 12.2, 4.6, 1), (21, 19.8, 4.6, 1)):
        c.add(disc(x, y, cx, cy, r), 2.6, METAL["steel"], bevel=0.9)
        for k in range(3):
            c.add(ring(x, y, cx, cy, 1.7 + k * 0.95, 0.8), 2.9, METAL["copper"], bevel=0.4)
        u, v = polar(x, y, cx, cy, -sign * angle / 3)
        for k in range(3):
            w, q = polar(u, v, 0, 0, TAU * k / 3)
            c.add(np.maximum(np.abs(q) - 0.45, np.maximum(-w, disc(x, y, cx, cy, r - 0.4))), 3.2, CASE, bevel=0.4)
        c.add(disc(x, y, cx, cy, 1.1), 3.6, METAL["bronze"], bevel=0.8, dome=True)
    wire = np.minimum(segment(x, y, 14.6, 9.4, 25, 9.4, 1.1), segment(x, y, 7, 22.8, 17.6, 22.8, 1.1))
    wire = np.minimum(wire, segment(x, y, 13.2, 16.2, 18.8, 15.8, 1.1))
    if on:
        c.light(np.maximum(wire, area), FIRE, 0.62 + 0.25 * np.sin(x * 1.6 - angle))
    else:
        c.add(np.maximum(wire, area), 2.8, METAL["copper"], bevel=0.5)
    c.add(box(x, y, 16, 16, 1.5, 3, 0.4), 3.6, METAL["steel"], bevel=0.7)


def f_alloy(c, x, y, on, phase, angle):
    for cx, m in ((10, METAL["copper"]), (22, METAL["tin"])):
        c.add(poly(x, y, [(cx - 5, 5), (cx + 5, 5), (cx + 3.4, 13), (cx - 3.4, 13)]), 3.4, METAL["steel"], bevel=1.1)
        pool = poly(x, y, [(cx - 3.5, 6.4), (cx + 3.5, 6.4), (cx + 3, 9.2), (cx - 3, 9.2)])
        if on:
            c.light(pool, LAVA, 0.66 + 0.16 * np.sin(x * 1.1 + angle + cx))
        else:
            c.add(pool, 2.4, m, bevel=0.6)
    area = window(c, 7, 17.6, 25, 26.2, 2, METAL["iron"])
    if on:
        for cx, tx in ((10, 13), (22, 19)):
            c.light(segment(x, y, cx, 12.6, tx, 20, 1.4), LAVA, 0.82 + 0.12 * np.sin(y * 1.5 - 2 * angle))
        surface = 21.6 + 0.5 * np.sin(x * 0.9 + angle)
        c.light(np.maximum(area, surface - y), LAVA, 0.74 + 0.18 * np.sin(x * 0.8 - angle) * np.cos(y * 0.9 + angle))
    else:
        for cx, tx in ((10, 13), (22, 19)):
            c.add(segment(x, y, cx, 12.8, tx, 16.4, 1.8), 3.2, METAL["steel"], bevel=0.8)
        c.add(np.maximum(area, 22.6 - y), 1.2, METAL["bronze"], bevel=0.5, tint=-0.12)


def f_blast(c, x, y, on, phase, angle):
    arch = np.minimum(rect(x, y, 7, 15, 25, 27), disc(x, y, 16, 15, 9))
    c.add(arch - 2.2, 3.8, METAL["invar"], bevel=1.2)
    c.add(arch, 0.2, DARK, bevel=0.01, rise=0, tint=-0.15)
    embers(c, arch, 27)
    if on:
        fire(c, arch, 28, 18, phase)
        core = flames(c, 28, 10, phase, 2)
        c.light(np.where(core > 0.3, np.maximum(arch, np.abs(x - 16) - 6), 1.0), FIRE, 0.35 + core * 0.65)
    for k in range(5):
        a = math.pi + math.pi * k / 4
        bolt(c, 16 + 10.1 * math.cos(a), 15 + 10.1 * math.sin(a), 3.8, 0.8)
    bars(c, (11, 16, 21), 21.5, 27.6, 1.4)
    c.add(rect(x, y, 7, 20.6, 25, 22.2, 0.5), 3.0, METAL["steel"], bevel=0.8)


def f_big_crusher(c, x, y, on, phase, angle):
    area = window(c, 4.6, 4.6, 27.4, 27.4, 1.5, METAL["bronze"])
    for row, cy in enumerate((11, 21)):
        for column, cx in enumerate((10.2, 21.8)):
            sign = 1 if (row + column) % 2 else -1
            d = gear(x, y, cx, cy, 5.4, 8, 2.4, sign * angle / 8 * 2 + (0 if sign > 0 else TAU / 16))
            c.add(np.maximum(d, area), 2.6, METAL["steel"], bevel=1.3, tint=0.12)
            c.add(disc(x, y, cx, cy, 2.5), 3.2, METAL["bronze"], bevel=1.1)
            bolt(c, cx, cy, 3.2, 1.1)
    c.add(box(x, y, 16, 16, 2.6, 2.6, 0.8), 3.9, METAL["steel"], bevel=0.8)
    lamp(c, 16, 16, GREEN if on else RED, on)


def f_big_furnace(c, x, y, on, phase, angle):
    area = window(c, 5, 6.4, 27, 25.6, 2, METAL["invar"])
    coils(c, area, 5, 27, (9.2, 12.7, 16.2, 19.7, 23.2), on, phase)
    for px in (12.3, 19.7):
        c.add(rect(x, y, px - 0.9, 5.4, px + 0.9, 26.6), 3.0, METAL["invar"], bevel=0.9, dome=True)


def f_big_generator(c, x, y, on, phase, angle):
    c.add(disc(x, y, 11.2, 11.2, 7), 3.6, METAL["bronze"], bevel=1.3)
    c.cut(disc(x, y, 11.2, 11.2, 5.6), 2.6, DARK, bevel=0.6)
    for k in range(6):
        u, v = polar(x, y, 11.2, 11.2, TAU * k / 6 + angle / 6)
        c.add(np.maximum(box(u, v + u * 0.25, 2.8, 0, 2.6, 0.9, 0.6), disc(x, y, 11.2, 11.2, 5.4)), 2.6, METAL["silver"], bevel=0.8)
    c.add(disc(x, y, 11.2, 11.2, 1.6), 3.4, METAL["copper"], bevel=1.2, dome=True)
    c.add(rect(x, y, 19.6, 5, 27.4, 17.4, 1), 3.0, DARK, bevel=0.8)
    shape = poly(x, y, [(24.6, 6.2), (20.8, 11.8), (23, 11.8), (22, 16.2), (26.4, 10.2), (24.1, 10.2)])
    c.light(shape, YELLOW, 0.8 + 0.12 * math.sin(angle) if on else 0.25)
    area = window(c, 6, 21.2, 26, 27, 1.2, METAL["bronze"])
    embers(c, area, 27)
    if on:
        fire(c, area, 28, 7, phase)
    bars(c, (11, 16, 21), 20.4, 27.8, 1.3)


FRONTS = {
    "generator": f_generator, "geothermal_generator": f_geothermal, "wind_turbine": f_wind, "battery_box": f_battery,
    "energy_cell": f_energy_cell, "crusher": f_crusher, "ore_washer": f_washer, "centrifuge": f_centrifuge,
    "electric_furnace": f_electric_furnace, "press": f_press, "wire_mill": f_wire_mill, "alloy_smelter": f_alloy,
    "blast_furnace": f_blast, "industrial_crusher": f_big_crusher, "industrial_furnace": f_big_furnace,
    "large_generator": f_big_generator,
}


def animated_front(name, frames=FRAMES):
    return [front(name, True, i / frames) for i in range(frames)]


def cable(metal):
    """Runs top to bottom; only the middle 12 pixels are used by the model."""
    c = Canvas(seed=31)
    x, y = c.x, c.y
    c.add(rect(x, y, 9.5, -2, 22.5, 34), 2.6, RUBBER, bevel=5, rise=1.4, dome=True)
    for k in range(-1, 5):
        c.add(rect(x, y, 9.5, k * 8 + 1.2, 22.5, k * 8 + 3.6), 3.2, METAL[metal], bevel=5, rise=1.4, dome=True)
    c.add(rect(x, y, 15, -2, 17, 34), 3.0, METAL[metal], bevel=1, rise=0.5, dome=True)
    return c.render()


def cable_joint(metal):
    c = Canvas(seed=32)
    x, y = c.x, c.y
    # Flat and crossed by the core wire, so that a straight run reads as one cable.
    c.add(rect(x, y, 6, 6, 26, 26), 2.6, RUBBER, bevel=1)
    for wire in (rect(x, y, 15, 6, 17, 26), rect(x, y, 6, 15, 26, 17)):
        c.add(wire, 3.0, METAL[metal], bevel=1, rise=0.5, dome=True)
    c.add(disc(x, y, 16, 16, 2.7), 3.6, METAL[metal], bevel=1.2, rise=0.6, dome=True)
    return c.render()


def pipe(kind):
    """Runs top to bottom, repeats every 8 pixels; only the middle 16 pixels are used by the model."""
    c = Canvas(seed=33)
    x, y = c.x, c.y
    metal = METAL["tin"] if kind == "item" else METAL["copper"]
    c.add(rect(x, y, 7.5, -2, 24.5, 34), 2.6, metal, bevel=6, rise=1.8, dome=True)
    for k in range(5):
        if kind == "item":
            c.cut(rect(x, y, 11.5, k * 8 + 3.4, 20.5, k * 8 + 6.6, 1.2), 1.4, DARK, bevel=0.7)
            c.add(rect(x, y, 7.5, k * 8 - 1, 24.5, k * 8 + 1), 3.2, METAL["steel"], bevel=1, rise=0.7, dome=True)
        else:
            c.add(rect(x, y, 7.5, k * 8 - 1.2, 24.5, k * 8 + 1.2), 3.4, metal, bevel=1.2, rise=0.9, dome=True)
    if kind == "fluid":
        c.add(rect(x, y, 12.6, -2, 19.4, 34), 3.2, METAL["bronze"], bevel=0.8)
        c.light(rect(x, y, 14, -2, 18, 34), WATER, 0.56 + 0.16 * np.sin(y * TAU / 8) - np.abs(x - 15.4) * 0.06)
        for k in range(5):
            c.add(rect(x, y, 12.6, k * 8 - 1, 19.4, k * 8 + 1), 3.8, METAL["bronze"], bevel=0.8)
    return c.render(spill=0.2)


def pipe_joint(kind):
    c = Canvas(seed=34)
    x, y = c.x, c.y
    metal = METAL["tin"] if kind == "item" else METAL["copper"]
    c.add(rect(x, y, 7.6, 7.6, 24.4, 24.4, 1.4), 2.8, metal, bevel=1.4)
    for bx in (10.2, 21.8):
        for by in (10.2, 21.8):
            bolt(c, bx, by, 2.6, 0.9)
    c.add(disc(x, y, 16, 16, 5.4), 3.4, METAL["steel"] if kind == "item" else METAL["bronze"], bevel=1.1)
    if kind == "item":
        c.add(disc(x, y, 16, 16, 3.8), 1.4, DARK, bevel=0.6)
        c.add(box(x, y, 16, 16, 1.7, 1.7, 0.4), 2.4, YELLOW, bevel=0.6)
    else:
        c.light(disc(x, y, 16, 16, 3.8), WATER, 0.78 - np.hypot(x - 14.8, y - 14.6) * 0.09)
    return c.render(spill=0.2)


def pipe_collar(direction):
    """The painted collar at the end of a pipe: blue delivers, orange extracts."""
    c = Canvas(seed=35)
    x, y = c.x, c.y
    paint = MARK[direction]
    c.add(rect(x, y, -2, -2, 34, 34), 2.6, paint, bevel=0.01, rise=0)
    for k in range(9):
        c.cut(rect(x, y, k * 4 - 0.4, -2, k * 4 + 0.4, 34), 0.5, bevel=0.4)
    c.add(rect(x, y, 6, 6, 26, 26, 1), 3.2, paint, bevel=1.1)
    for a in (8, 24):
        for b in (8, 24):
            bolt(c, a, b, 3.0, 0.8)
    return c.render()


# ---------------------------------------------------------------- marks of side modes

BLUE = Material("#04183d", "#0a3578", "#1660c0", "#2f90f0", "#7cc0ff", "#e6f5ff", gloss=0.4)
MARK = {"both": GREEN, "input": BLUE, "output": ORANGE, "off": RED}


def mark_icon(c, mode, cx, cy, size, z, turn=0.0):
    """Arrow in or out, both, or a cross. Unturned, "in" points down."""
    x, y = polar(c.x, c.y, cx, cy, turn)
    if mode == "off":
        d = np.minimum(segment(x, y, -size, -size, size, size, size * 0.62),
                       segment(x, y, size, -size, -size, size, size * 0.62))
    elif mode == "both":
        up = poly(x, y, [(-size, -size * 0.25), (0, -size * 1.3), (size, -size * 0.25)])
        d = np.minimum(up, poly(x, y, [(-size, size * 0.25), (0, size * 1.3), (size, size * 0.25)]))
    else:
        s = size if mode == "input" else -size
        d = np.minimum(poly(x, y, [(-s, 0), (s, 0), (0, s * 1.2)]), box(x, y, 0, -s * 0.5, size * 0.4, size * 0.62))
    c.add(d - 0.75, z, DARK, bevel=0.6)
    c.add(d, z + 0.5, MARK[mode], bevel=0.7, tint=0.12)


def mark(mode):
    """Laid over the side of a machine: an edge in the color of the mode and an arrow on each edge."""
    c = Canvas(seed=36)
    x, y = c.x, c.y
    whole = rect(x, y, 0, 0, 32, 32)
    c.add(np.maximum(whole, -rect(x, y, 1.6, 1.6, 30.4, 30.4)), 2.2, MARK[mode], bevel=0.8, tint=0.04)
    for k, (cx, cy) in enumerate(((16, 4), (28, 16), (16, 28), (4, 16))):
        mark_icon(c, mode, cx, cy, 2.5, 2.6, k * TAU / 4)
    return c.render()


# ---------------------------------------------------------------- items

def face(c, points, material, tint, z=1.0):
    c.add(poly(c.x, c.y, points), z, material, bevel=0.01, rise=0, tint=tint)


def ingot(name):
    m = METAL[name]
    c = Canvas(seed=40)
    x, y = c.x, c.y
    a, b, e, d = (5.5, 13.5), (19.5, 6.2), (26.8, 10.4), (13, 18.6)
    face(c, [a, d, (14.2, 26.4), (3.6, 20.2)], m, -0.02 - (y - 18) * 0.012)
    face(c, [d, e, (28.8, 17.2), (14.2, 26.4)], m, -0.27 - (y - 18) * 0.01)
    face(c, [a, b, e, d], m, 0.2 + np.exp(-((x - y * 0.5 - 8) / 2.6) ** 2) * 0.22)
    stamp = [(12.3, 13.2), (18.6, 9.8), (21.4, 11.3), (15, 14.9)]
    face(c, stamp, m, 0.02)
    for (x1, y1), (x2, y2), value in ((a, b, 0.42), (a, d, 0.36), (d, e, 0.12), (d, (14.2, 26.4), 0.14)):
        c.add(segment(x, y, x1, y1, x2, y2, 1.1), 1.0, m, bevel=0.01, rise=0, tint=value)
    return c.outline().render(shadows=False)


def dust(name):
    m = METAL[name]
    c = Canvas(seed=41)
    x, y = c.x, c.y
    rng = np.random.default_rng(8)
    mound = poly(x, y, [(3, 25.5), (6.5, 20.5), (11, 14), (15.2, 9), (17.6, 9), (21.5, 14.5), (25.5, 20.5), (29, 25.5),
                        (24, 27.6), (8, 27.6)])
    slope = np.clip((15.5 - x) * 0.018, -0.24, 0.2)
    c.add(mound, 2.5, m, bevel=5, rise=2.2, tint=slope)
    grains = [(rng.uniform(4, 28), rng.uniform(9, 27)) for _ in range(190)]
    for gx, gy in sorted(grains, key=lambda g: g[1]):
        row, column = min(int(gy * c.step), c.h.shape[0] - 1), min(int(gx * c.step), c.h.shape[1] - 1)
        if mound[row, column] < -0.7:
            r = rng.uniform(0.8, 1.5)
            c.add(disc(x, y, gx, gy, r), 3.1, m, bevel=r, rise=1.1, dome=True,
                  tint=float(np.clip((15.5 - gx) * 0.018, -0.24, 0.2)) + rng.uniform(-0.07, 0.1))
    for gx, gy in ((4.4, 28), (27.6, 28.2), (12, 29)):
        c.add(disc(x, y, gx, gy, 1.1), 2, m, bevel=1.1, dome=True)
    return c.outline().render()


def rocks(name, clean):
    m = METAL[name]
    c = Canvas(seed=42)
    x, y = c.x, c.y
    rng = np.random.default_rng(15)
    for cx, cy, r in ((10.5, 11.5, 6.2), (21.8, 10.5, 5.4), (7.6, 21.6, 4.6), (24.4, 20.6, 5), (15.8, 21, 7)):
        points = [(cx + math.cos(TAU * k / 7 + cx) * r * rng.uniform(0.82, 1.1),
                   cy + math.sin(TAU * k / 7 + cx) * r * rng.uniform(0.78, 1.02)) for k in range(7)]
        chunk = poly(x, y, points)
        c.add(chunk, 4.2 if r > 6.5 else 3.2, m if clean else STONE, bevel=r * 0.62, rise=2.6)
        peak = (cx - r * 0.18, cy - r * 0.2)
        for k in range(0, 7, 2):  # facet edges
            c.add(np.maximum(segment(x, y, *peak, *points[k], 0.5), chunk + 0.6), 4.3 if r > 6.5 else 3.3,
                  m if clean else STONE, bevel=0.2, rise=0, tint=0.12)
        if not clean:
            for j in range(6):
                a, q = TAU * j / 6 + rng.uniform(0, 0.8), rng.uniform(0.25, 0.72) * r
                px, py = cx + math.cos(a) * q, cy + math.sin(a) * q
                nugget = [(px + math.cos(TAU * i / 5 + a) * rng.uniform(1.5, 2.4), py + math.sin(TAU * i / 5 + a) * rng.uniform(1.3, 2.1))
                          for i in range(5)]
                c.add(np.maximum(poly(x, y, nugget), chunk + 0.5), 4.6, m, bevel=1, tint=0.06)
    c.outline()
    if clean:
        for sx, sy, s in ((9, 8.6, 2.6), (21, 8.4, 2), (14.4, 18.4, 2.6)):
            star = np.minimum(np.abs(x - sx) * 3 + np.abs(y - sy), np.abs(x - sx) + np.abs(y - sy) * 3) - s
            c.light(star, WHITE, 1.0)
    return c.render(spill=0.15)


def plate(name):
    m = METAL[name]
    c = Canvas(seed=43)
    x, y = c.x, c.y
    corners = [(8.5, 4.5), (28, 7.5), (23.5, 25), (4, 22)]
    c.add(poly(x, y, [(px + 0.3, py + 2.6) for px, py in corners]) - 1, 1.2, m, bevel=0.6, tint=-0.3)
    top_face = poly(x, y, corners) - 1
    sheen = 0.06 + 0.2 * np.exp(-((x + y * 0.9 - 24) / 2.2) ** 2) + 0.13 * np.exp(-((x + y * 0.9 - 31) / 1.1) ** 2)
    c.add(top_face, 2.4, m, bevel=1.2, tint=sheen)
    c.cut(np.maximum(np.abs(top_face + 3) - 0.4, top_face), 0.5, bevel=0.4)
    return c.outline().render()


def wire(name):
    m = METAL[name]
    c = Canvas(seed=44)
    x, y = c.x, c.y
    c.add(segment(x, y, 22, 24.4, 29, 27.8, 2), 2, m, bevel=1, dome=True)
    for k, (cy, rx, ry) in enumerate(((19.5, 12, 7.4), (17.4, 12, 7.4), (15.3, 12, 7.4), (13.2, 12, 7.4))):
        r = np.hypot((x - 15.6) / rx, (y - cy) / ry)
        c.add((np.abs(r - 1) * ry * 1.25) - 1.35, 2.4 + k * 0.7, m, bevel=1.35, rise=1.4, dome=True)
    c.add(segment(x, y, 5.5, 9.5, 9.5, 7.2, 2), 5, m, bevel=1, dome=True)
    for px in (9, 22):
        c.add(segment(x, y, px, 17.6, px + 0.4, 26.4, 2.2), 5.6, RUBBER, bevel=1, dome=True)
    return c.outline().render()


def gear_item(name):
    m = METAL[name]
    c = Canvas(seed=45)
    x, y = c.x, c.y
    d = np.maximum(gear(x, y, 16, 16, 12, 8, 3.2, TAU / 16), -disc(x, y, 16, 16, 3.2))
    c.add(d, 3, m, bevel=1.4)
    c.cut(np.maximum(disc(x, y, 16, 16, 9.2), -disc(x, y, 16, 16, 5.4)), 1.1, bevel=0.8)
    for k in range(4):
        u, v = polar(x, y, 16, 16, TAU * k / 4 + TAU / 8)
        c.add(box(u, v, 7.4, 0, 2.6, 1.3), 3, m, bevel=0.8)
    c.add(ring(x, y, 16, 16, 4.6, 2.2), 3.6, m, bevel=0.8)
    return c.outline().render()


def diagonal(c):
    """u points to the lower right, v to the upper right."""
    k = math.sqrt(0.5)
    return (c.x - 16 + c.y - 16) * k, (c.x - 16 - c.y + 16) * k


def tool(kind, name):
    m = METAL[name]
    c = Canvas(seed=46)
    u, v = diagonal(c)
    if kind != "sword":
        reach = {"pickaxe": 11, "axe": 14, "shovel": 8, "hoe": 13}[kind]
        c.add(rect(u, v, -1.7, -18.6, 1.7, reach, 1), 2.4, WOOD, bevel=1.7, rise=1.5, dome=True, tint=np.sin(v * 2.2) * 0.03)
        for k in range(4):
            c.add(rect(u, v, -2, -17.2 + k * 2, 2, -16 + k * 2, 0.4), 2.8, RUBBER, bevel=1.5, rise=1.2, dome=True)
    if kind == "pickaxe":
        a = np.abs(np.arctan2(u, v + 4))
        head = np.abs(np.hypot(u, v + 4) - 15.6) - np.clip(2.7 * (1 - a / 1.06), 0, 3)
        c.add(np.where(a < 1.05, head, 1.0), 3.6, m, bevel=1.5)
        c.add(box(u, v, 0, 11.4, 2.7, 3.2, 0.6), 4.4, METAL["steel"] if name != "steel" else METAL["bronze"], bevel=0.9)
    elif kind == "axe":
        head = poly(u, v, [(2.4, 12.6), (2.4, 6), (-3, 6.4), (-9.4, 1.6), (-12, 8.6), (-10.4, 16.2), (-3.4, 12.8)])
        c.add(head, 3.8, m, bevel=1.0)
        edge = poly(u, v, [(-7.8, 2.4), (-9.4, 1.6), (-12, 8.6), (-10.4, 16.2), (-8.8, 15.2), (-9.6, 8.6)])
        c.add(edge, 3.4, m, bevel=0.8, tint=0.2)
        bolt(c, 16 + 9.4 * math.sqrt(0.5), 16 - 9.4 * math.sqrt(0.5), 3.8, 1.2)
    elif kind == "shovel":
        blade = poly(u, v, [(-4.2, 6.5), (-4.6, 13.5), (-3, 17), (0, 19.4), (3, 17), (4.6, 13.5), (4.2, 6.5)]) - 0.6
        c.add(blade, 3.6, m, bevel=1.4)
        c.cut(box(u, v, 0, 12.6, 1.6, 4.4, 1.4), 0.8, bevel=1)
        c.add(rect(u, v, -2.3, 4, 2.3, 8, 0.8), 4, m, bevel=1.8, dome=True, tint=-0.08)
    elif kind == "hoe":
        c.add(poly(u, v, [(2.6, 15), (2.6, 10.6), (-3, 10.8), (-10.6, 7.6), (-12, 9.2), (-10, 12.8), (-3, 15)]), 3.6, m, bevel=1.3)
        c.add(poly(u, v, [(-9, 8.4), (-10.6, 7.6), (-12, 9.2), (-10, 12.8), (-9, 12)]), 3.4, m, bevel=0.6, tint=0.2)
    else:
        blade = poly(u, v, [(-2.9, -7), (-2.9, 15.4), (0, 20.4), (2.9, 15.4), (2.9, -7)])
        c.add(blade, 3.4, m, bevel=2.9, rise=1.9)
        c.cut(box(u, v, 0, 2.5, 0.65, 9, 0.6), 0.7, bevel=0.5)
        c.add(rect(u, v, -1.6, -17, 1.6, -7.4, 0.6), 2.6, RUBBER, bevel=1.6, dome=True)
        for k in range(4):
            c.add(rect(u, v, -1.8, -15.6 + k * 2.1, 1.8, -14.8 + k * 2.1), 2.9, METAL["copper"], bevel=1.4, rise=1.2, dome=True)
        guard = METAL["steel"] if name != "steel" else METAL["bronze"]
        c.add(poly(u, v, [(-6.6, -6.2), (-5.6, -8.8), (5.6, -8.8), (6.6, -6.2), (0, -5.4)]), 4.2, guard, bevel=1.2)
        c.add(disc(u, v, 0, -18.2, 2.1), 3.6, guard, bevel=1.8, dome=True)
    return c.outline().render()


def wrench():
    m = METAL["bronze"]
    c = Canvas(seed=47)
    u, v = diagonal(c)
    c.add(rect(u, v, -2.2, -15, 2.2, 8, 1), 2.8, m, bevel=1.2)
    c.cut(rect(u, v, -0.9, -10, 0.9, 3, 0.9), 0.8, bevel=0.6)
    end = np.maximum(disc(u, v, 0, -15.4, 4.4), -disc(u, v, 0, -15.4, 1.9))
    c.add(end, 3.2, m, bevel=1.2)
    jaw = np.maximum(disc(u, v, 0, 11.6, 7), -rect(u, v, -2.7, 10.6, 2.7, 22, 0.8))
    c.add(jaw, 3.6, m, bevel=1.5)
    return c.outline().render()


def drill():
    c = Canvas(seed=48)
    u, v = diagonal(c)
    c.add(poly(u, v, [(1, -9), (4, -2.5), (10.4, -4.6), (9.4, -9.4)]) - 0.6, 2.4, RUBBER, bevel=1.4)
    c.add(rect(u, v, 8.2, -11.6, 12.6, -3.4, 1), 3.0, METAL["steel"], bevel=1)
    c.add(rect(u, v, -4.6, -12.6, 4.6, 2.6, 2), 3.8, YELLOW, bevel=3.4, rise=2, dome=True)
    for k in range(3):
        c.cut(rect(u, v, -2.6, -10.8 + k * 1.9, 2.6, -9.9 + k * 1.9, 0.4), 0.9, DARK, bevel=0.4)
    c.add(rect(u, v, -4.7, -3.4, 4.7, -1.4), 3.95, RUBBER, bevel=3.4, rise=2, dome=True)
    c.add(rect(u, v, -3.2, 2, 3.2, 6, 0.8), 3.6, METAL["steel"], bevel=2.6, dome=True)
    width = np.clip((20.4 - v) / 14 * 3.5, 0, 3.5) + 0.25 * np.sin(v * 2.1 + u * 0.8)
    bit = np.maximum(np.abs(u) - width, 5.8 - v)
    c.add(np.maximum(bit, v - 20.2), 3.4, METAL["silver"], bevel=2.4, rise=1.6, dome=True, tint=np.sin(v * 2.1 + u * 1.1) * 0.2)
    return c.outline().render()


def chainsaw():
    c = Canvas(seed=49)
    u, v = diagonal(c)
    teeth = 0.55 * np.sign(np.sin(v * 2.4))
    c.add(rect(u, v, -3.6, -4, 3.6, 20, 3.4) - 0.5 - teeth, 2.4, DARK, bevel=0.6, tint=0.12)
    c.add(rect(u, v, -2.7, -4, 2.7, 19, 2.6), 3.0, METAL["silver"], bevel=0.8)
    c.cut(rect(u, v, -0.7, 2, 0.7, 14, 0.7), 0.6, bevel=0.5)
    c.add(np.maximum(ring(u, v, 1.5, -13.4, 4.6, 2.2), v + 11), 2.6, RUBBER, bevel=1, dome=True)
    c.add(rect(u, v, -5.8, -13.4, 5.8, -2.4, 2), 4.0, ORANGE, bevel=2.2, rise=1.8, dome=True)
    c.add(rect(u, v, -6, -5.4, 6, -3.4), 4.2, RUBBER, bevel=1.8, dome=True)
    for k in range(3):
        c.cut(rect(u, v, -3.6 + k * 2.6, -11.4, -2.2 + k * 2.6, -7.4, 0.5), 1.0, DARK, bevel=0.5)
    return c.outline().render()


def battery():
    c = Canvas(seed=50)
    x, y = c.x, c.y
    c.add(rect(x, y, 13, 2.4, 19, 6, 1), 2.6, METAL["copper"], bevel=2.6, dome=True)
    c.add(rect(x, y, 8, 5, 24, 29, 2), 4, METAL["steel"], bevel=7, rise=2.6, dome=True)
    c.add(rect(x, y, 8, 9, 24, 22.5), 4.1, YELLOW, bevel=7, rise=2.6, dome=True)
    for py in (8.2, 22.5):
        c.add(rect(x, y, 7.7, py, 24.3, py + 1.6, 0.4), 4.5, METAL["copper"], bevel=7, rise=2.6, dome=True)
    c.add(poly(x, y, [(17.8, 10.6), (12.2, 16.4), (15.4, 16.4), (13.9, 21.4), (19.8, 14.9), (16.6, 14.9)]), 4.5, DARK, bevel=0.5)
    for k in range(3):
        c.light(rect(x, y, 11.6 + k * 3.2, 25.4, 13.6 + k * 3.2, 27, 0.4), GREEN, 0.7)
    return c.outline().render(spill=0.3)


def coil(hot):
    c = Canvas(seed=51)
    x, y = c.x, c.y
    core = METAL["invar"] if hot else METAL["iron"]
    c.add(rect(x, y, 13, 2.6, 19, 29.4, 1.2), 2.4, core, bevel=3, rise=1.8, dome=True)
    for py in (5.4, 26.6):
        c.add(rect(x, y, 8.4, py - 1.5, 23.6, py + 1.5, 0.8), 3.6, core, bevel=1.1)
    for k in range(6):
        cy = 8.6 + k * 2.95
        turn = segment(x, y, 9.2, cy + 0.6, 22.8, cy - 0.6, 2.7)
        if hot:
            heat = 0.82 - np.abs(x - 14.5) * 0.05 - np.abs((y - cy) + (x - 16) * 0.09) * 0.2
            c.add(turn, 4.2, METAL["copper"], bevel=1.3, dome=True)
            c.light(turn + 0.25, FIRE, heat)
        else:
            c.add(turn, 4.4, METAL["copper"], bevel=1.35, rise=1.8, dome=True, tint=-np.abs(x - 14) * 0.012 + 0.04)
    return c.outline().render(spill=0.35)


def motor():
    c = Canvas(seed=52)
    x, y = c.x, c.y
    c.add(rect(x, y, 24, 14.4, 30.6, 18, 0.8), 2.4, METAL["silver"], bevel=1.8, dome=True)
    for px in (6.5, 17.5):
        c.add(rect(x, y, px, 22, px + 5, 27.4, 0.6), 2.6, METAL["steel"], bevel=0.9)
    c.add(rect(x, y, 4, 8.2, 25, 24, 2.2), 4.4, CASE, bevel=7.4, rise=3, dome=True)
    for k in range(5):
        c.add(rect(x, y, 8.4 + k * 2.6, 8.8, 10.2 + k * 2.6, 23.4, 0.6), 4.7, METAL["copper"], bevel=6.6, rise=2.8, dome=True)
    for px in (3.6, 21.8):
        c.add(rect(x, y, px, 7.4, px + 3.8, 24.8, 1), 4.9, METAL["steel"], bevel=7.8, rise=3, dome=True)
    c.add(rect(x, y, 10.6, 4.6, 18, 9, 0.8), 5.4, DARK, bevel=0.9)
    c.light(disc(x, y, 12.8, 6.6, 0.9), RED, 0.75)
    c.light(disc(x, y, 15.8, 6.6, 0.9), GREEN, 0.75)
    return c.outline().render(spill=0.25)


def circuit(advanced):
    board, trace = (PCB_BLUE, METAL["electrum"]) if advanced else (PCB, METAL["copper"])
    c = Canvas(seed=53)
    x, y = c.x, c.y
    c.add(rect(x, y, 3, 5, 29, 27, 1.4), 2, board, bevel=0.9)
    paths = [(5, 9, 11, 9), (5, 12, 10, 12), (5, 20, 10, 20), (21, 11, 27, 11), (21, 20.6, 24, 23.6), (24, 23.6, 27, 23.6),
             (13, 22, 13, 25), (16, 22, 16, 25.5), (19, 22, 19, 25), (14, 6.6, 14, 10), (18, 6.6, 18, 10), (21, 14, 27, 14)]
    for p in paths:
        c.add(segment(x, y, *p, 0.9), 2.35, trace, bevel=0.3)
    for px, py in ((5, 9), (5, 12), (5, 20), (27, 11), (27, 14), (27, 23.6), (13, 25), (19, 25)):
        c.add(disc(x, y, px, py, 1.15), 2.6, trace, bevel=0.5)
    for k in range(4):
        for py in (9.4, 21.4):
            c.add(rect(x, y, 11.6 + k * 2.4, py, 13 + k * 2.4, py + 1.6), 2.8, METAL["silver"], bevel=0.4)
    c.add(rect(x, y, 10.4, 10.4, 21.6, 21.6, 0.8), 4, DARK, bevel=1)
    if advanced:
        c.add(rect(x, y, 12.6, 12.6, 19.4, 19.4, 0.5), 4.3, SILICON, bevel=0.5)
        c.light(box(x, y, 16, 16, 1.7, 1.7, 0.4), PLASMA, 0.8)
        for px, py in ((6.5, 16), (25, 18)):
            c.add(disc(x, y, px, py, 1.8), 4, METAL["gold"], bevel=1, dome=True)
    else:
        c.cut(rect(x, y, 13, 14, 19, 15, 0.2), 0.3, bevel=0.2)
        c.add(disc(x, y, 12.4, 12.4, 0.7), 4.1, WHITE, bevel=0.3)
        c.add(rect(x, y, 5.4, 14.6, 8, 18, 0.6), 3.6, ORANGE, bevel=0.9)
        c.add(disc(x, y, 24.6, 17.6, 2.2), 4, METAL["tin"], bevel=1, dome=True)
    return c.outline().render(spill=0.3)


def silicon():
    c = Canvas(seed=54)
    x, y = c.x, c.y
    wafer = np.maximum(disc(x, y, 16, 16, 12.6), y - 26.6)
    c.add(wafer + np.zeros_like(x), 2.4, SILICON, bevel=1.2)
    rainbow = np.sin((x + y) * 0.22) * 0.12
    for gx in range(5):
        for gy in range(5):
            left, up = 5.9 + gx * 4.1, 5.9 + gy * 4.1
            cell = rect(x, y, left, up, left + 3.5, up + 3.5, 0.4)
            c.add(np.maximum(cell, wafer + 1.6), 2.6, SOLAR_2 if (gx + gy) % 3 == 0 else SILICON, bevel=0.4, tint=rainbow + 0.05)
    return c.outline().render()


def upgrade(kind):
    glow = {"base": WHITE, "speed": YELLOW, "efficiency": GREEN, "capacity": PLASMA, "ejector": ORANGE}[kind]
    c = Canvas(seed=55)
    x, y = c.x, c.y
    for k in range(5):
        c.add(rect(x, y, 7 + k * 3.9, 24, 9.4 + k * 3.9, 29.4, 0.4), 1.8, METAL["gold"], bevel=0.6)
    c.add(rect(x, y, 3.4, 3.4, 28.6, 26, 2), 3, METAL["steel"], bevel=1.3)
    c.cut(rect(x, y, 6, 6, 26, 23.4, 1), 1.2, PCB, bevel=0.8)
    for px in (4.9, 27.1):
        for py in (4.9, 24.5):
            c.add(disc(x, y, px, py, 0.8), 3.5, CASE, bevel=0.5, dome=True)
    if kind == "base":
        for k in range(3):
            c.add(segment(x, y, 8, 10 + k * 4.4, 24, 10 + k * 4.4, 0.8), 2.2, METAL["copper"], bevel=0.3)
        c.add(box(x, y, 16, 14.6, 4, 4, 0.6), 3.4, DARK, bevel=0.8)
        return c.outline().render()
    shapes = {
        "speed": [poly(x, y, [(8 + k, 8.4), (11 + k, 8.4), (16 + k, 14.6), (11 + k, 20.8), (8 + k, 20.8), (12.6 + k, 14.6)])
                  for k in (0, 7.6)],
        "efficiency": [poly(x, y, [(9, 20.6), (9.4, 13), (14, 9), (23, 8.4), (22.4, 15.8), (18, 20), (12.6, 20)])],
        "capacity": [box(x, y, 16, 14.6, 1.7, 6.4, 0.5), box(x, y, 16, 14.6, 6.4, 1.7, 0.5)],
        "ejector": [poly(x, y, [(8, 12.4), (15.4, 12.4), (15.4, 8.2), (23.6, 14.6), (15.4, 21), (15.4, 16.8), (8, 16.8)])],
    }
    shape = shapes[kind][0]
    for other in shapes[kind][1:]:
        shape = np.minimum(shape, other)
    c.light(shape, glow, np.clip(0.62 - shape * 0.12, 0, 0.95))
    if kind == "efficiency":
        c.add(np.maximum(segment(x, y, 9.4, 20.2, 19.6, 11.4, 1), shape), 2.4, PCB, bevel=0.3, tint=-0.1)
    return c.outline().render(spill=0.35)


# ---------------------------------------------------------------- interface

PANEL = Material("#4a4d52", "#85888d", "#b0b2b5", "#d4d6d8", "#eef0f1", "#ffffff", gloss=0.1, grain=0.0, brushed=0.012)
WELL = Material("#26282b", "#4a4c50", "#7c7e82", "#9a9ca0", "#b5b7ba", "#ffffff", gloss=0, grain=0)


def gui():
    """Laid out on a 256x256 grid but drawn at double resolution."""
    c = Canvas(256, 256, scale=2, samples=2, seed=60)
    x, y = c.x, c.y
    c.add(rect(x, y, 0, 0, 176, 166, 3), 3, DARK, bevel=0.6)
    c.add(rect(x, y, 1, 1, 175, 165, 2.4), 4, PANEL, bevel=1.6, rise=1)
    c.cut(np.abs(rect(x, y, 4, 4, 172, 80, 2)) - 0.35, 0.5, bevel=0.4)

    def slot(left, up):
        c.cut(rect(x, y, left, up, left + 18, up + 18, 0.8), 1.4, WELL, bevel=0.9)

    for row in range(3):
        for column in range(9):
            slot(7 + column * 18, 83 + row * 18)
    for column in range(9):
        slot(7 + column * 18, 141)

    for left in (176, 194):  # item slot, upgrade slot
        c.add(rect(x, y, left, 0, left + 18, 18), 4, PANEL, bevel=0.01, rise=0)
        slot(left, 0)
    c.add(box(x, y, 203, 9, 3.6, 3.6, 0.6), 3.0, WELL, bevel=0.6, tint=-0.1)
    for k in (-2, 0, 2):
        for dx, dy in ((k, 4.6), (k, -4.6), (4.6, k), (-4.6, k)):
            c.add(box(x, y, 203 + dx, 9 + dy, 0.5, 0.8) if abs(dy) > 4 else box(x, y, 203 + dx, 9 + dy, 0.8, 0.5),
                  2.9, WELL, bevel=0.2, tint=-0.1)

    for left in (176, 188, 200):  # empty bar, full bar, empty tank
        c.add(rect(x, y, left, 18, left + 12, 72, 1), 3.4, METAL["steel"], bevel=0.8)
        c.cut(rect(x, y, left + 1, 19, left + 11, 71, 0.6), 1.8, DARK, bevel=0.5)
    for k in range(13):
        up = 19.6 + k * 4
        c.add(rect(x, y, 177.6, up, 186.4, up + 2.8, 0.5), 2.2, DARK, bevel=0.4, tint=-0.02)
        level = 1 - k / 12
        c.light(rect(x, y, 189.6, up, 198.4, up + 2.8, 0.5), FIRE,
                0.42 + 0.36 * level + 0.14 * np.exp(-((x - 192) / 1.6) ** 2))
    for up in range(26, 70, 7):
        c.add(rect(x, y, 201.2, up, 204.4, up + 0.8), 2.4, CASE, bevel=0.2)

    arrow = lambda left: np.minimum(rect(x, y, left + 1, 77.4, left + 14, 82.6, 0.6),
                                    poly(x, y, [(left + 13, 73), (left + 23, 80), (left + 13, 87)]))
    for left in (176, 200):
        c.add(rect(x, y, left, 72, left + 24, 88), 4, PANEL, bevel=0.01, rise=0)
    c.cut(arrow(176), 1.3, WELL, bevel=0.8)
    c.cut(arrow(200), 1.3, WELL, bevel=0.8)
    c.light(arrow(200) + 0.7, FIRE, 0.62 + (x - 200) * 0.012 - np.abs(y - 80) * 0.02)

    def flame(left):
        outer = poly(x, y, [(left + 7.4, 88.4), (left + 10, 92.4), (left + 11.4, 91), (left + 12.6, 96), (left + 10.6, 100.4),
                            (left + 7, 101.6), (left + 3.4, 100.4), (left + 1.4, 96), (left + 3, 92.6), (left + 4.6, 94)])
        return outer
    for left in (176, 190):
        c.add(rect(x, y, left, 88, left + 14, 102), 4, PANEL, bevel=0.01, rise=0)
        c.cut(flame(left), 1.2, WELL, bevel=0.8)
    c.light(flame(190) + 0.5, FIRE, 0.5 + np.clip((y - 90) * 0.035, 0, 0.45) - np.abs(x - 197) * 0.03)
    # Panel with the side modes, its buttons and the tab that opens it.
    c.add(rect(x, y, 0, 168, 68, 252, 3), 3, DARK, bevel=0.6)
    c.add(rect(x, y, 1, 169, 67, 251, 2.4), 4, PANEL, bevel=1.6, rise=1)
    c.add(rect(x, y, 68, 188, 90, 210, 3), 3, DARK, bevel=0.6)
    c.add(rect(x, y, 69, 189, 89, 209, 2.4), 4, PANEL, bevel=1.6, rise=1)
    c.add(gear(x, y, 79, 199, 5.4, 8, 2.2), 5, METAL["steel"], bevel=0.9)
    c.cut(disc(x, y, 79, 199, 2.2), 1.6, WELL, bevel=0.7)
    for k, mode in enumerate(("both", "input", "output", "off")):
        left = 68 + 18 * k
        c.add(rect(x, y, left, 168, left + 18, 186, 1), 3, DARK, bevel=0.4)
        c.add(rect(x, y, left + 1, 169, left + 17, 185, 0.8), 4, CASE, bevel=1.1, tint=-0.06)
        mark_icon(c, mode, left + 9, 177, 3.6, 4.3)

    # Arrows and flames are drawn over other backgrounds too, so nothing around them may remain.
    for area, keep in ((rect(x, y, 176, 72, 224, 88), np.minimum(arrow(176), arrow(200))),
                       (rect(x, y, 176, 88, 204, 102), np.minimum(flame(176), flame(190)))):
        c.alpha &= ~((area < 0) & (keep > 0))
    return c.render(spill=0.12, colors=0)
