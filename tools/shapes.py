"""Blocks that are not cubes: the cables, the pylon, the insulator stack, the resonator and the resonance receiver.

Their models are plain Minecraft block models, so Blockbench opens them as they are
(src/main/resources/assets/ohmworks/models/block/<name>.json). A model written here carries "_generated": true.
Blockbench drops that key when it saves, and from then on gen_assets leaves the file alone: edits made by hand win.
Delete the file to get the generated one back.
"""
import json
import math
from pathlib import Path

import numpy as np
from PIL import Image

MOD = "ohmworks"
GENERATED = "_generated"


# ---------------------------------------------------------------- textures

def _image(rgb_fn):
    a = np.zeros((16, 16, 4), np.uint8)
    for y in range(16):
        for x in range(16):
            r, g, b = rgb_fn(x, y)
            a[y, x] = (max(0, min(255, int(r))), max(0, min(255, int(g))), max(0, min(255, int(b))), 255)
    return Image.fromarray(a, "RGBA")


def porcelain():
    """Glazed white porcelain: a bright band of glaze across the middle, darker towards the edges."""
    def px(x, y):
        light = 0.82 + 0.16 * math.cos((y - 6) / 16 * math.pi * 1.2) - 0.05 * (abs(x - 7.5) / 7.5) ** 2
        if y in (0, 15):
            light -= 0.18
        return 238 * light, 232 * light, 224 * light
    return _image(px)


def steel():
    def px(x, y):
        light = 0.55 + 0.12 * math.sin(x * 0.9) + (0.08 if (x + y) % 7 == 0 else 0)
        return 120 * light + 20, 126 * light + 20, 134 * light + 24
    return _image(px)


def titanium():
    def px(x, y):
        light = 0.6 + 0.15 * math.cos((x - y) * 0.35) + (0.1 if x in (0, 15) or y in (0, 15) else 0) * -1
        return 62 * light + 18, 76 * light + 20, 92 * light + 26
    return _image(px)


def dish():
    """The face of a dish: light metal in rings round the middle."""
    def px(x, y):
        d = math.hypot(x - 7.5, y - 7.5)
        ring = 0.07 if int(d) % 3 == 0 else 0
        light = 0.95 - d / 30 + ring
        return 196 * light, 202 * light, 212 * light
    return _image(px)


def glow():
    """Violet light, white at the heart."""
    def px(x, y):
        d = math.hypot(x - 7.5, y - 7.5) / 10.6
        white = max(0.0, 1 - d * 1.6)
        return 170 + 85 * white, 90 + 165 * white, 255
    return _image(px)


TEXTURES = {"shape/porcelain": porcelain, "shape/steel": steel, "shape/titanium": titanium,
            "shape/dish": dish, "shape/glow": glow}


# ---------------------------------------------------------------- models

SIDES = ("north", "east", "south", "west", "up", "down")


def box(frm, to, texture, rotation=None, shade=True, uv=None, faces=None):
    """A cuboid with one texture on every face, its UVs cut from the matching part of the texture."""
    (x1, y1, z1), (x2, y2, z2) = frm, to
    default = {
        "north": [16 - x2, 16 - y2, 16 - x1, 16 - y1], "south": [x1, 16 - y2, x2, 16 - y1],
        "west": [z1, 16 - y2, z2, 16 - y1], "east": [16 - z2, 16 - y2, 16 - z1, 16 - y1],
        "up": [x1, z1, x2, z2], "down": [x1, 16 - z2, x2, 16 - z1],
    }
    clamp = lambda v: [max(0, min(16, round(c, 3))) for c in v]
    element = {"from": list(frm), "to": list(to), "faces": {}}
    for side in faces or SIDES:
        tex = texture[side] if isinstance(texture, dict) else texture
        face = {"texture": tex, "uv": clamp((uv or {}).get(side, default[side]))}
        element["faces"][side] = face
    if not shade:
        element["shade"] = False
    if rotation:
        element["rotation"] = rotation
    return element


def insulator_stack():
    """A steel rod with four porcelain discs on it, every four pixels, so stacked blocks run on as one column."""
    elements = [box((7, 0, 7), (9, 16, 9), "#rod", faces=("north", "east", "south", "west"))]
    for y in (1, 5, 9, 13):
        elements.append(box((5, y - 1, 5), (11, y, 11), "#disc"))  # the skirt under the disc
        elements.append(box((2, y, 2), (14, y + 1.5, 14), "#disc"))
        # the same disc turned by 45 degrees: together they look round
        elements.append(box((2, y + 0.01, 2), (14, y + 1.49, 14), "#disc",
                            rotation={"angle": 45, "axis": "y", "origin": [8, 8, 8]}))
    return {"parent": "block/block", "ambientocclusion": False,
            "textures": {"particle": f"{MOD}:blocks/shape/porcelain", "disc": f"{MOD}:blocks/shape/porcelain",
                         "rod": f"{MOD}:blocks/shape/steel"},
            "elements": elements}


def resonator():
    """A titanium base with four prongs holding a ring, and the glowing orb in the middle."""
    t = "#metal"
    elements = [box((1, 0, 1), (15, 2, 15), t), box((5, 2, 5), (11, 5, 11), t)]
    for x, z in ((2, 2), (12.5, 2), (2, 12.5), (12.5, 12.5)):
        elements.append(box((x, 2, z), (x + 1.5, 11.5, z + 1.5), t))
    elements += [box((2, 10, 2), (14, 11.5, 3.5), t), box((2, 10, 12.5), (14, 11.5, 14), t),
                 box((2, 10, 3.5), (3.5, 11.5, 12.5), t), box((12.5, 10, 3.5), (14, 11.5, 12.5), t)]
    elements += [box((5, 6, 5), (11, 12, 11), "#glow", shade=False),
                 box((5, 6.5, 5), (11, 11.5, 11), "#glow", shade=False,
                     rotation={"angle": 45, "axis": "y", "origin": [8, 9, 8]}),
                 box((7.5, 12, 7.5), (8.5, 15, 8.5), "#glow", shade=False)]
    return {"parent": "block/block", "ambientocclusion": False,
            "textures": {"particle": f"{MOD}:blocks/shape/glow", "metal": f"{MOD}:blocks/shape/titanium",
                         "glow": f"{MOD}:blocks/shape/glow"},
            "elements": elements}


def receiver(active):
    """A machine body with its front to the north, a mast, and a dish tilted up and forward."""
    body = {"north": "#front", "south": "#side", "east": "#side", "west": "#side", "up": "#top", "down": "#side"}
    elements = [box((0, 0, 0), (16, 9, 16), body,
                    uv={"north": [0, 3.5, 16, 12.5], "south": [0, 7, 16, 16], "east": [0, 7, 16, 16],
                        "west": [0, 7, 16, 16]}),
                box((7, 9, 7), (9, 12.5, 9), "#steel")]
    tilt = {"angle": -22.5, "axis": "x", "origin": [8, 12.5, 8]}  # leans to the front
    elements += [box((2, 12, 2), (14, 13, 14), {**{s: "#steel" for s in SIDES}, "up": "#dish"}, rotation=tilt),
                 box((2, 13, 2), (14, 14, 3), "#steel", rotation=tilt), box((2, 13, 13), (14, 14, 14), "#steel", rotation=tilt),
                 box((2, 13, 3), (3, 14, 13), "#steel", rotation=tilt), box((13, 13, 3), (14, 14, 13), "#steel", rotation=tilt),
                 box((7.5, 13, 7.5), (8.5, 17, 8.5), "#steel", rotation=tilt),
                 box((7, 17, 7), (9, 18.5, 9), "#glow", shade=False, rotation=tilt)]
    front = f"{MOD}:blocks/resonance_receiver_front" + ("_active" if active else "")
    return {"parent": "block/block", "ambientocclusion": False,
            "textures": {"particle": f"{MOD}:blocks/resonance_receiver_side", "front": front,
                         "side": f"{MOD}:blocks/resonance_receiver_side", "top": f"{MOD}:blocks/resonance_receiver_top",
                         "steel": f"{MOD}:blocks/shape/steel", "dish": f"{MOD}:blocks/shape/dish",
                         "glow": f"{MOD}:blocks/shape/glow"},
            "elements": elements}


def river_turbine(item=False):
    """A generator panel across the front (north) and behind it an open steel frame: two posts at the back, beams
    along the bottom and top, and a bearing in the middle of the back. The paddle wheel turns in the frame on an axle
    from the panel to the bearing (client/WheelRenderer); the item shows it standing still."""
    s = "#steel"
    panel = {"north": "#front", "south": "#side", "east": "#side", "west": "#side", "up": "#top", "down": s}
    elements = [box((0, 0, 0), (16, 16, 3.5), panel,
                    uv={"east": [12.5, 0, 16, 16], "west": [0, 0, 3.5, 16], "south": [0, 0, 16, 16],
                        "up": [0, 0, 16, 3.5], "down": [0, 12.5, 16, 16]})]
    for x in (0, 14.5):
        elements += [box((x, 0, 3.5), (x + 1.5, 1.5, 16), s), box((x, 14.5, 3.5), (x + 1.5, 16, 16), s),
                     box((x, 1.5, 14.5), (x + 1.5, 14.5, 16), s)]
    elements += [box((1.5, 0, 14.5), (14.5, 1.5, 16), s), box((1.5, 14.5, 14.5), (14.5, 16, 16), s),
                 box((7, 1.5, 14.75), (9, 14.5, 15.75), s),  # the upright the bearing sits on
                 box((6, 5.5, 15.5), (10, 9.5, 16), "#dark"), box((6, 5.5, 3.5), (10, 9.5, 4), "#dark")]
    if item:  # the wheel at rest: paddles upright, across, and at 45 degrees
        b = "#bronze"
        upright = box((7.55, 0.7, 4.5), (8.45, 14.3, 14.5), b)
        elements += [upright, box((1.2, 7.05, 4.5), (14.8, 7.95, 14.5), b)]
        for angle in (45, -45):
            elements.append(box((7.55, 0.7, 4.5), (8.45, 14.3, 14.5), b, rotation={"angle": angle, "axis": "z", "origin": [8, 7.5, 9.5]}))
        elements.append(box((6.5, 6, 4), (9.5, 9, 15.5), "#dark"))
    return {"parent": "block/block", "ambientocclusion": False,
            "textures": {"particle": f"{MOD}:blocks/river_turbine_side", "front": f"{MOD}:blocks/river_turbine_front",
                         "side": f"{MOD}:blocks/river_turbine_side", "top": f"{MOD}:blocks/river_turbine_top",
                         "steel": f"{MOD}:blocks/shape/steel", "dark": f"{MOD}:blocks/shape/titanium",
                         "bronze": f"{MOD}:blocks/bronze_block"},
            "elements": elements}


def transfer_arm(item=False):
    """The transfer arm's base: a squat steel block with stripes and a bolt ring. The turret, boom and gripper turn
    on it (client/ArmRenderer); the item shows them at rest, the boom pointing back (south)."""
    sides = {"north": "#side", "south": "#side", "east": "#side", "west": "#side", "up": "#top", "down": "#side"}
    elements = [box((2, 0, 2), (14, 6, 14), sides, uv={f: [2, 4, 14, 16] for f in ("north", "south", "east", "west")})]
    if item:
        elements += [box((5.5, 6, 5.5), (10.5, 8, 10.5), "#dark"), box((7, 8, 7), (9, 13, 9), "#paint"),
                     box((7, 12, 6.5), (9, 14, 17), "#paint"), box((6.5, 9, 14.5), (9.5, 12, 16.5), "#steel")]
    return {"parent": "block/block", "ambientocclusion": False,
            "textures": {"particle": f"{MOD}:blocks/transfer_arm_base_side", "side": f"{MOD}:blocks/transfer_arm_base_side",
                         "top": f"{MOD}:blocks/transfer_arm_base_top", "steel": f"{MOD}:blocks/shape/steel",
                         "dark": f"{MOD}:blocks/shape/titanium", "paint": f"{MOD}:blocks/transfer_arm_paint"},
            "elements": elements}


def pylon():
    """A steel lattice tower: a wide lower section, a narrow upper one, a crossarm with struts, and a porcelain
    pin insulator on top. The wires hang from the insulator's head, at TilePylon.hookY()."""
    s, p = "#steel", "#porcelain"
    elements = []
    # feet and the lower legs
    for a in (3.5, 11):
        for b in (3.5, 11):
            elements.append(box((a, 0, b), (a + 1.5, 1, b + 1.5), s))
    for a in (4, 11):
        for b in (4, 11):
            elements.append(box((a, 1, b), (a + 1, 8, b + 1), s))
    # X braces on all four faces of the lower section
    for angle in (45, -45):
        for z in (4.25, 11.25):
            elements.append(box((2.5, 4, z), (13.5, 5, z + 0.5), s, rotation={"angle": angle, "axis": "z", "origin": [8, 4.5, z + 0.25]}))
        for x in (4.25, 11.25):
            elements.append(box((x, 4, 2.5), (x + 0.5, 5, 13.5), s, rotation={"angle": angle, "axis": "x", "origin": [x + 0.25, 4.5, 8]}))
    # the waist: a square frame where the narrow section stands on the wide one
    elements += [box((4, 8, 4), (12, 9, 5), s), box((4, 8, 11), (12, 9, 12), s),
                 box((4, 8, 5), (5, 9, 11), s), box((11, 8, 5), (12, 9, 11), s)]
    # the upper legs and one diagonal on each face
    for a in (5.5, 9.5):
        for b in (5.5, 9.5):
            elements.append(box((a, 9, b), (a + 1, 13, b + 1), s))
    for z, angle in ((5.75, 45), (9.75, -45)):
        elements.append(box((5, 10.5, z), (11, 11.5, z + 0.5), s, rotation={"angle": angle, "axis": "z", "origin": [8, 11, z + 0.25]}))
    for x, angle in ((5.75, -45), (9.75, 45)):
        elements.append(box((x, 10.5, 5), (x + 0.5, 11.5, 11), s, rotation={"angle": angle, "axis": "x", "origin": [x + 0.25, 11, 8]}))
    # the crossarm, its struts, and the cap
    elements += [box((1, 12.5, 7.25), (15, 13.5, 8.75), s),
                 box((2.2, 11, 7.5), (6.2, 11.8, 8.5), s, rotation={"angle": -22.5, "axis": "z", "origin": [6, 11.4, 8]}),
                 box((9.8, 11, 7.5), (13.8, 11.8, 8.5), s, rotation={"angle": 22.5, "axis": "z", "origin": [10, 11.4, 8]}),
                 box((5, 13, 5), (11, 13.75, 11), s)]
    # small hanging insulators at the arm ends, and the pin insulator on top that carries the wires
    for x in (1.5, 13.5):
        elements += [box((x + 0.25, 11.5, 7.75), (x + 0.75, 12.5, 8.25), s),
                     box((x - 0.25, 10.75, 7.25), (x + 1.25, 11.5, 8.75), p),
                     box((x - 0.25, 9.75, 7.25), (x + 1.25, 10.5, 8.75), p)]
    elements += [box((7.25, 13.75, 7.25), (8.75, 14.25, 8.75), s)]
    for y, r in ((14.25, 2.5), (14.75, 2), (15.25, 1.25)):
        elements.append(box((8 - r, y, 8 - r), (8 + r, y + 0.5, 8 + r), p))
        elements.append(box((8 - r, y + 0.01, 8 - r), (8 + r, y + 0.49, 8 + r), p,
                            rotation={"angle": 45, "axis": "y", "origin": [8, 8, 8]}))
    elements.append(box((7.5, 15.75, 7.5), (8.5, 16, 8.5), s))
    return {"parent": "block/block", "ambientocclusion": False,
            "textures": {"particle": f"{MOD}:blocks/shape/steel", "steel": f"{MOD}:blocks/shape/steel",
                         "porcelain": f"{MOD}:blocks/shape/porcelain"},
            "elements": elements}



# ---------------------------------------------------------------- cables
# A cable is a rounded tube: two boxes in a cross, a wide-and-flat one and a narrow-and-tall one, so the corners are cut.
# Each arm runs from the block's edge to its middle, so two arms make one tube; the node in the middle covers their
# inner ends and is what shows in a bend or at a dead end. Where two blocks meet, their collars make one coupling.

CABLES = {  # name -> (half the thickness, kind)
    "copper_cable": (2, "bare"), "gold_cable": (2, "bare"), "electrum_cable": (2, "bare"),
    "insulated_copper_cable": (3, "insulated"), "insulated_gold_cable": (3, "insulated"),
    "insulated_aluminium_cable": (3, "insulated"), "superconducting_cable": (4, "super"),
}


def _tube(h, cut, z1, z2, tex, caps=("north",), cull=None):
    """A rounded piece of tube along Z between z1 and z2. The texture runs top to bottom, turned on the side faces."""
    out = []
    for a, b in ((h, h - cut), (h - cut, h)):  # half width, half height
        faces = {
            "up": {"texture": tex, "uv": [8 - a, z1, 8 + a, z2]},
            "down": {"texture": tex, "uv": [8 - a, z1, 8 + a, z2]},
            "east": {"texture": tex, "uv": [8 - b, z1, 8 + b, z2], "rotation": 90},
            "west": {"texture": tex, "uv": [8 - b, z1, 8 + b, z2], "rotation": 90},
        }
        for cap in caps:
            faces[cap] = {"texture": "#joint", "uv": [8 - a, 8 - b, 8 + a, 8 + b]}
            if cull and cap == "north":
                faces[cap]["cullface"] = cull
        out.append({"from": [8 - a, 8 - b, z1], "to": [8 + a, 8 + b, z2], "faces": faces})
    return out


def _cable_parts(name):
    h, kind = CABLES[name]
    cut = {"bare": 0.75, "insulated": 1, "super": 1.25}[kind]
    collar = {"bare": 0.5, "insulated": 0.5, "super": 0.75}[kind]
    textures = {"particle": f"{MOD}:blocks/{name}_joint", "cable": f"{MOD}:blocks/{name}",
                "joint": f"{MOD}:blocks/{name}_joint"}
    if kind == "super":
        textures["band"] = f"{MOD}:blocks/shape/steel"
    return h, kind, cut, collar, textures


def cable_arm(name):
    """From the north edge to the middle: the tube, a collar at the edge and, on the thick cable, a cooling band."""
    h, kind, cut, collar, textures = _cable_parts(name)
    elements = _tube(h, cut, 0.75, 8, "#cable", caps=())
    elements += _tube(h + collar, cut, 0, 0.75, "#joint", caps=("north", "south"), cull="north")
    if kind == "super":
        elements += _tube(h + 0.5, cut, 4, 5, "#band", caps=("north", "south"))
    return {"parent": "block/block", "ambientocclusion": False, "textures": textures, "elements": elements}


def cable_core(name):
    """The node in the middle: the tube's cross along all three axes, a hair smaller, so it hides in a straight run."""
    h, kind, cut, collar, textures = _cable_parts(name)
    e = 0.02
    elements = []
    for a, b, c in ((h, h - cut, h - cut), (h - cut, h, h - cut), (h - cut, h - cut, h)):
        a, b, c = a - e, b - e, c - e
        elements.append(box((8 - a, 8 - b, 8 - c), (8 + a, 8 + b, 8 + c), "#joint"))
    return {"parent": "block/block", "ambientocclusion": False, "textures": textures, "elements": elements}


def cable_item(name):
    """A straight piece through the whole block, for the hand and the inventory."""
    h, kind, cut, collar, textures = _cable_parts(name)
    elements = _tube(h, cut, 0.75, 15.25, "#cable", caps=())
    elements += _tube(h + collar, cut, 0, 0.75, "#joint", caps=("north", "south"))
    elements += _tube(h + collar, cut, 15.25, 16, "#joint", caps=("north", "south"))
    if kind == "super":
        elements += _tube(h + 0.5, cut, 4, 5, "#band", caps=("north", "south"))
        elements += _tube(h + 0.5, cut, 11, 12, "#band", caps=("north", "south"))
    return {"parent": "block/block", "ambientocclusion": False, "textures": textures, "elements": elements}


# ---------------------------------------------------------------- pipes
# Rounded like the cables but wider. Each kind has its own coupling where two blocks meet: the item pipe a thin ring,
# the fluid pipe a bolted flange, the sealed gas pipe a thick double flange with bolts and a welded band. A delivering
# side wears one colored collar, an extracting side two.

PIPES = {  # name -> (flange: how far it stands out, how long, bolts?, welded band?)
    "item_pipe": (0.5, 0.75, False, False),
    "fluid_pipe": (1, 1, True, False),
    "gas_pipe": (1.25, 1.5, True, True),
}
PIPE_H, PIPE_CUT = 4, 1.25


def _pipe_textures(name):
    return {"particle": f"{MOD}:blocks/{name}_joint", "pipe": f"{MOD}:blocks/{name}", "joint": f"{MOD}:blocks/{name}_joint",
            "bolt": f"{MOD}:blocks/shape/steel", "insert": f"{MOD}:blocks/pipe_insert", "extract": f"{MOD}:blocks/pipe_extract"}


def _pipe_end(name, z0, inward, cull=None):
    """The coupling at one end of a piece: z0 is the block's edge, inward is +1 or -1."""
    out, length, bolts, band = PIPES[name]
    z1 = z0 + inward * length
    a, b = sorted((z0, z1))
    elements = _tube(PIPE_H + out, PIPE_CUT + out / 2, a, b, "#joint", caps=("north", "south"), cull=cull if inward > 0 else None)
    if bolts:
        d, r = PIPE_H + out / 2, min(0.45, out / 2 - 0.05)  # on the flange's rim, outside the pipe
        za, zb = sorted((z1, z1 + inward * 0.5))
        for x, y in ((0, d), (0, -d), (d, 0), (-d, 0)):
            elements.append(box((8 + x - max(r, abs(y) and 0.5), 8 + y - max(r, abs(x) and 0.5), za),
                                (8 + x + max(r, abs(y) and 0.5), 8 + y + max(r, abs(x) and 0.5), zb), "#bolt"))
    if band:
        c = z0 + inward * 4.5
        za, zb = sorted((c, c + inward * 0.75))
        elements += _tube(PIPE_H + 0.5, PIPE_CUT, za, zb, "#joint", caps=("north", "south"))
    return elements


def pipe_arm(name, collars=None):
    """From the north edge to the middle; collars is None, "insert" or "extract"."""
    length = PIPES[name][1]
    elements = _tube(PIPE_H, PIPE_CUT, length, 8, "#pipe", caps=())
    elements += _pipe_end(name, 0, 1, cull="north")
    start = length + 0.75
    rings = {"insert": [(start, start + 2)], "extract": [(start, start + 1), (start + 2, start + 3)]}.get(collars, [])
    for a, b in rings:
        elements += _tube(PIPE_H + 1, PIPE_CUT + 0.5, a, b, f"#{collars}", caps=("north", "south"))
    return {"parent": "block/block", "ambientocclusion": False, "textures": _pipe_textures(name), "elements": elements}


def pipe_core(name):
    """The node in the middle: the pipe's cross along all three axes, a hair smaller, so it hides in a straight run."""
    e = 0.02
    h, c = PIPE_H - e, PIPE_H - PIPE_CUT - e
    elements = [box((8 - a, 8 - b, 8 - d), (8 + a, 8 + b, 8 + d), "#joint") for a, b, d in ((h, c, c), (c, h, c), (c, c, h))]
    return {"parent": "block/block", "ambientocclusion": False, "textures": _pipe_textures(name), "elements": elements}


def pipe_item(name):
    """A straight piece through the whole block, for the hand and the inventory."""
    length = PIPES[name][1]
    elements = _tube(PIPE_H, PIPE_CUT, length, 16 - length, "#pipe", caps=())
    elements += _pipe_end(name, 0, 1) + _pipe_end(name, 16, -1)
    return {"parent": "block/block", "ambientocclusion": False, "textures": _pipe_textures(name), "elements": elements}


def quarry_marker():
    """A survey marker: a thin steel post with a striped cap."""
    return {"parent": "block/block", "ambientocclusion": False,
            "textures": {"particle": f"{MOD}:blocks/quarry_marker", "post": f"{MOD}:blocks/shape/steel",
                         "cap": f"{MOD}:blocks/quarry_marker"},
            "elements": [box((7, 0, 7), (9, 9, 9), "#post"), box((6, 9, 6), (10, 13, 10), "#cap")]}


def lattice_mast(base):
    """A section of a tall lattice mast: four straight legs right under the pylon's, an X brace on each face in each
    half, and a square frame at the joints. The lowest section stands on footings. Climbable, like a ladder."""
    s = "#steel"
    elements = []
    for a in (4, 11):
        for b in (4, 11):
            elements.append(box((a, 0, b), (a + 1, 16, b + 1), s))
    for y in (4, 12):
        for angle in (45, -45):
            for z in (4.25, 11.25):
                elements.append(box((2.5, y, z), (13.5, y + 1, z + 0.5), s, rotation={"angle": angle, "axis": "z", "origin": [8, y + 0.5, z + 0.25]}))
            for x in (4.25, 11.25):
                elements.append(box((x, y, 2.5), (x + 0.5, y + 1, 13.5), s, rotation={"angle": angle, "axis": "x", "origin": [x + 0.25, y + 0.5, 8]}))
    for y in (7.5, 15.5):
        elements += [box((5, y, 4.25), (11, y + 0.5, 4.75), s), box((5, y, 11.25), (11, y + 0.5, 11.75), s),
                     box((4.25, y, 5), (4.75, y + 0.5, 11), s), box((11.25, y, 5), (11.75, y + 0.5, 11), s)]
    if base:
        for a in (3, 10.5):
            for b in (3, 10.5):
                elements.append(box((a, 0, b), (a + 2.5, 1.5, b + 2.5), "#concrete"))
    textures = {"particle": f"{MOD}:blocks/shape/steel", "steel": f"{MOD}:blocks/shape/steel"}
    if base:
        textures["concrete"] = f"{MOD}:blocks/concrete"
    return {"parent": "block/block", "ambientocclusion": False, "textures": textures, "elements": elements}


MODELS = {"pylon": pylon, "lattice_mast": lambda: lattice_mast(False), "lattice_mast_base": lambda: lattice_mast(True), "insulator_stack": insulator_stack, "resonator": resonator, "quarry_marker": quarry_marker,
          "resonance_receiver": lambda: receiver(False), "resonance_receiver_active": lambda: receiver(True),
          "river_turbine": river_turbine, "river_turbine_active": river_turbine, "river_turbine_item": lambda: river_turbine(True),
          "transfer_arm": transfer_arm, "transfer_arm_active": transfer_arm, "transfer_arm_item": lambda: transfer_arm(True)}
for _name in CABLES:
    MODELS[f"{_name}_arm"] = lambda n=_name: cable_arm(n)
    MODELS[f"{_name}_core"] = lambda n=_name: cable_core(n)
    MODELS[f"{_name}_item"] = lambda n=_name: cable_item(n)
for _name in PIPES:
    MODELS[f"{_name}_arm"] = lambda n=_name: pipe_arm(n)
    MODELS[f"{_name}_insert"] = lambda n=_name: pipe_arm(n, "insert")
    MODELS[f"{_name}_extract"] = lambda n=_name: pipe_arm(n, "extract")
    MODELS[f"{_name}_core"] = lambda n=_name: pipe_core(n)
    MODELS[f"{_name}_item"] = lambda n=_name: pipe_item(n)


def write(root: Path):
    """Textures always; models only where the file is missing or still the generated one."""
    for name, painter in TEXTURES.items():
        target = root / "textures" / "blocks" / f"{name}.png"
        target.parent.mkdir(parents=True, exist_ok=True)
        painter().save(target)
    kept = []
    for name, build in MODELS.items():
        target = root / "models" / "block" / f"{name}.json"
        if target.exists():
            try:
                if not json.loads(target.read_text(encoding="utf-8")).get(GENERATED):
                    kept.append(name)
                    continue
            except ValueError:
                kept.append(name)
                continue
        model = build()
        model[GENERATED] = True
        target.write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8", newline="\n")
    return kept
