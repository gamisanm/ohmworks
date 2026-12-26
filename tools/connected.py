"""Connected textures of multiblock casings: 16 variants of each casing, by which of its four sides join a neighbour
of the same formed structure. Joined sides lose their frame, and the inside is a seamless fill, so a formed
structure reads as one panel framed along its outer edge.

Mask bits: 1 up, 2 right, 4 down, 8 left (as seen from outside, texture up is up)."""
import math
import numpy as np
from PIL import Image

# casing -> frame width in pixels
CASINGS = {"machine_casing": 2, "steel_casing": 2, "heat_casing": 2, "bronze_casing": 2, "firebrick_casing": 1,
           "turbine_casing": 2, "concrete": 1, "cleanroom_panel": 1, "cryostat_casing": 2, "tower_frame": 2}


# where in the casing's own tones (dark 0 .. light 1) the flat inside sits
SPREAD = {"cryostat_casing": 0.03, "heat_casing": 0.04}
TONE = {"cryostat_casing": 0.72, "cleanroom_panel": 0.6, "heat_casing": 0.45}


def lum(c):
    return 0.3 * c[0] + 0.59 * c[1] + 0.11 * c[2]


def noise16(seed):
    """Smooth noise that repeats every 16 pixels, in 0..1."""
    rng = np.random.default_rng(seed)
    y, x = np.mgrid[0:16, 0:16] / 16.0
    v = np.zeros((16, 16))
    for fx, fy, amp in ((1, 0, 1), (0, 1, 1), (1, 1, .8), (1, -1, .8), (2, 1, .5), (1, 2, .5), (3, 2, .3), (2, 3, .3)):
        v += amp * np.sin(2 * math.pi * (fx * x + fy * y) + rng.uniform(0, 6.3))
    v += rng.uniform(-0.6, 0.6, (16, 16))  # a little grain
    return (v - v.min()) / (v.max() - v.min())


def fill(src, b, name):
    a = np.asarray(src).astype(int)
    inner = a[b + 1:16 - b - 1, b + 1:16 - b - 1].reshape(-1, 4) if b else a.reshape(-1, 4)
    order = sorted(inner.tolist(), key=lum)
    out = np.zeros((16, 16, 4), int)
    if name == "firebrick_casing":
        # bricks 8 x 4 with mortar, half a brick offset on every other row
        mortar = order[len(order) // 10]
        brick = order[len(order) * 6 // 10]
        dark = order[len(order) * 4 // 10]
        n = noise16(3)
        for y in range(16):
            for x in range(16):
                xx = (x + (4 if (y // 4) % 2 else 0)) % 8
                if y % 4 == 3 or xx == 7:
                    out[y, x] = mortar
                else:
                    out[y, x] = brick if n[y, x] > 0.35 else dark
        return out
    rng = np.random.default_rng(sum(map(ord, name)))
    n = 0.35 * noise16(sum(map(ord, name))) + 0.65 * rng.uniform(0, 1, (16, 16))  # mostly fine grain
    centre = TONE.get(name, 0.5)
    spread = SPREAD.get(name, 0.08)
    lo, hi = centre - spread, centre + spread
    for y in range(16):
        for x in range(16):
            q = lo + (hi - lo) * n[y, x]
            out[y, x] = order[min(len(order) - 1, int(q * len(order)))]
    return out


def variant(src, b, mask, name, inside):
    a = np.asarray(src).astype(int)
    out = inside.copy()
    up, right, down, left = (mask & 1, mask & 2, mask & 4, mask & 8)
    mid = 8 - b // 2  # a stretch of the frame away from the corners
    # frames on the sides that do not join
    if not up:
        out[0:b, :] = a[0:b, :]
    if not down:
        out[16 - b:16, :] = a[16 - b:16, :]
    if not left:
        out[:, 0:b] = a[:, 0:b]
    if not right:
        out[:, 16 - b:16] = a[:, 16 - b:16]
    # where a frame runs on past a joined side, continue it straight instead of turning the corner
    for rows, cols, keep in (((0, b), (0, b), (up, left)), ((0, b), (16 - b, 16), (up, right)),
                             ((16 - b, 16), (0, b), (down, left)), ((16 - b, 16), (16 - b, 16), (down, right))):
        vertical_frame = not keep[1]  # the side frame (left/right) exists
        horizontal_frame = not keep[0]
        r0, r1 = rows
        c0, c1 = cols
        if horizontal_frame and not vertical_frame:  # top/bottom frame runs through: copy a middle piece of it
            out[r0:r1, c0:c1] = a[r0:r1, mid:mid + b]
        elif vertical_frame and not horizontal_frame:
            out[r0:r1, c0:c1] = a[mid:mid + b, c0:c1]
        elif not vertical_frame and not horizontal_frame:  # both sides join: plain inside
            out[r0:r1, c0:c1] = inside[r0:r1, c0:c1]
    return Image.fromarray(out.astype(np.uint8), "RGBA")


def variants(src, name):
    src = src.convert("RGBA").crop((0, 0, 16, 16))
    b = CASINGS[name]
    inside = fill(src, b, name)
    return [variant(src, b, m, name, inside) for m in range(16)]
