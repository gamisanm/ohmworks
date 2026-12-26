"""A tiny relief renderer for textures.

Shapes are signed distance fields stacked into a height map. Light from the top left, cast shadows,
ambient occlusion and highlights are computed from the heights, so every texture shares one look.
"""
import math

import numpy as np
from PIL import Image

LIGHT = np.array([-0.45, -0.62, 0.64])
LIGHT = LIGHT / np.linalg.norm(LIGHT)
HALF = LIGHT + np.array([0, 0, 1])
HALF = HALF / np.linalg.norm(HALF)


def rgb(color):
    color = color.lstrip("#")
    return np.array([int(color[i:i + 2], 16) for i in (0, 2, 4)], float)


class Material:
    """A color ramp from shadow to highlight. An evenly lit flat surface has the value 0.5."""

    def __init__(self, *colors, gloss=0.35, grain=0.03, brushed=0.0):
        self.ramp = np.array([rgb(c) for c in colors])
        self.gloss, self.grain, self.brushed = gloss, grain, brushed

    def color(self, value):
        position = np.clip(value, 0, 1) * (len(self.ramp) - 1)
        low = np.minimum(position.astype(int), len(self.ramp) - 2)
        part = (position - low)[..., None]
        return self.ramp[low] * (1 - part) + self.ramp[low + 1] * part


# ---------------------------------------------------------------- distance fields (negative inside)

def box(x, y, cx, cy, hw, hh, r=0.0):
    dx, dy = np.abs(x - cx) - hw + r, np.abs(y - cy) - hh + r
    return np.hypot(np.maximum(dx, 0), np.maximum(dy, 0)) + np.minimum(np.maximum(dx, dy), 0) - r


def rect(x, y, x1, y1, x2, y2, r=0.0):
    return box(x, y, (x1 + x2) / 2, (y1 + y2) / 2, (x2 - x1) / 2, (y2 - y1) / 2, r)


def disc(x, y, cx, cy, r):
    return np.hypot(x - cx, y - cy) - r


def ring(x, y, cx, cy, r, width):
    return np.abs(np.hypot(x - cx, y - cy) - r) - width / 2


def segment(x, y, x1, y1, x2, y2, width):
    px, py, vx, vy = x - x1, y - y1, x2 - x1, y2 - y1
    t = np.clip((px * vx + py * vy) / max(vx * vx + vy * vy, 1e-9), 0, 1)
    return np.hypot(px - vx * t, py - vy * t) - width / 2


def poly(x, y, points):
    distance = np.full(x.shape, 1e9)
    inside = np.zeros(x.shape, bool)
    for (x1, y1), (x2, y2) in zip(points, points[1:] + points[:1]):
        distance = np.minimum(distance, segment(x, y, x1, y1, x2, y2, 0))
        if y1 != y2:
            crosses = (y1 > y) != (y2 > y)
            inside ^= crosses & (x < (x2 - x1) * (y - y1) / (y2 - y1) + x1)
    return np.where(inside, -distance, distance)


def gear(x, y, cx, cy, r, teeth, depth, angle=0.0):
    a = np.arctan2(y - cy, x - cx) + angle
    tooth = np.clip(np.cos(a * teeth) * 2.2, -1, 1) * depth / 2
    return (np.hypot(x - cx, y - cy) - r - tooth) * 0.85


def polar(x, y, cx, cy, angle):
    """Coordinates rotated by an angle around a point."""
    c, s = math.cos(angle), math.sin(angle)
    return (x - cx) * c + (y - cy) * s, -(x - cx) * s + (y - cy) * c


# ---------------------------------------------------------------- canvas

def blur(a, radius):
    radius = max(1, int(radius))
    kernel = np.exp(-np.linspace(-2, 2, 2 * radius + 1) ** 2)
    kernel /= kernel.sum()
    for axis in (0, 1):
        pad = [(radius, radius) if i == axis else (0, 0) for i in range(2)]
        a = np.apply_along_axis(lambda line: np.convolve(line, kernel, "valid"), axis, np.pad(a, pad, "edge"))
    return a


def shifted(a, dx, dy):
    """Moves an array without wrapping around the edges."""
    out = np.zeros_like(a)
    rows, columns = a.shape[:2]
    out[max(dy, 0):rows + min(dy, 0), max(dx, 0):columns + min(dx, 0)] = \
        a[max(-dy, 0):rows + min(-dy, 0), max(-dx, 0):columns + min(-dx, 0)]
    return out


class Canvas:
    def __init__(self, width=32, height=32, scale=1, samples=6, seed=0):
        self.width, self.height, self.scale, self.samples = width, height, scale, samples
        self.step = scale * samples  # fine pixels per unit
        fine_y, fine_x = np.mgrid[0:height * self.step, 0:width * self.step]
        self.x, self.y = (fine_x + 0.5) / self.step, (fine_y + 0.5) / self.step
        shape = self.x.shape
        self.h = np.zeros(shape)
        self.alpha = np.zeros(shape, bool)
        self.tint = np.zeros(shape)
        self.material = np.full(shape, -1)
        self.materials = []
        self.glow = np.zeros(shape + (3,))
        self.glowing = np.zeros(shape, bool)
        rng = np.random.default_rng(seed)
        cells = (height * scale, width * scale)
        self.grain = np.kron(rng.uniform(-1, 1, cells), np.ones((samples, samples)))
        streaks = rng.uniform(-1, 1, (cells[0], cells[1] // 8 + 2))
        wide = np.repeat(streaks, 8, axis=1)[:, 3:3 + cells[1]]
        self.streak = np.kron(wide, np.ones((samples, samples)))

    def _use(self, inside, material):
        if material not in self.materials:
            self.materials.append(material)
        self.material[inside] = self.materials.index(material)
        self.alpha |= inside
        self.glowing &= ~inside

    def add(self, d, z, material, bevel=1.0, rise=None, dome=False, tint=0.0):
        """Puts a solid on the canvas: top at height z, edges falling off over `bevel` units."""
        inside = d < 0
        t = np.clip(-d / max(bevel, 1e-6), 0, 1)
        t = np.sqrt(np.maximum(0, 1 - (1 - t) ** 2)) if dome else t
        rise = bevel if rise is None else rise
        height = z - rise * (1 - t)
        self.h = np.where(inside, height, self.h)
        self.tint = np.where(inside, tint, self.tint)
        self._use(inside, material)
        return self

    def cut(self, d, depth, material=None, bevel=0.8, tint=0.0):
        """Sinks an area below its surroundings."""
        inside = d < 0
        self.h = np.where(inside, self.h - depth * np.clip(-d / bevel, 0, 1), self.h)
        if material is not None:
            self._use(inside, material)
            self.tint = np.where(inside, tint, self.tint)
        return self

    def light(self, d, material, value=0.8):
        """Paints a self-lit area; value may be an array."""
        inside = d < 0
        color = material.color(np.broadcast_to(np.asarray(value, float), d.shape))
        self.glow[inside] = color[inside]
        self.glowing |= inside
        self.alpha |= inside
        return self

    def outline(self, width=1.0, darkness=0.42):
        """Dark rim around an item, tinted by the nearest material."""
        self.rim = (width, darkness)
        return self

    def render(self, spill=0.55, shadows=True, colors=96):
        unit = self.step
        gy, gx = np.gradient(self.h * unit)
        length = np.sqrt(gx ** 2 + gy ** 2 + 1)
        normal = np.stack([-gx / length, -gy / length, 1 / length], -1)
        value = 0.5 + (normal @ LIGHT - LIGHT[2]) * 0.95
        shine = np.clip(normal @ HALF, 0, 1) ** 28 - HALF[2] ** 28
        soft = blur(self.h, unit * 1.6)
        value -= np.clip(soft - self.h, 0, 1.6) * 0.22
        value += np.clip(self.h - soft, 0, 1) * 0.07
        if shadows:
            shade = np.zeros(self.h.shape)
            for i in range(1, 6):
                shift = max(1, int(i * unit * 0.45))
                moved = np.pad(self.h, ((shift, 0), (shift, 0)), "edge")[:-shift, :-shift]
                shade = np.maximum(shade, np.clip(moved - self.h - i * 0.42, 0, 1))
            value -= shade * 0.28
        value += self.tint

        pixels = np.zeros(self.h.shape + (3,))
        for index, material in enumerate(self.materials):
            here = self.material == index
            v = value + material.gloss * shine + material.grain * self.grain + material.brushed * self.streak
            pixels[here] = material.color(v)[here]
        if self.glowing.any():
            halo = np.stack([blur(np.where(self.glowing, self.glow[..., i], 0), unit * 2.2) for i in range(3)], -1)
            pixels = np.minimum(255, pixels + halo * spill * 0.6)
            pixels[self.glowing] = self.glow[self.glowing]

        alpha = self.alpha.astype(float)
        if hasattr(self, "rim"):
            width, darkness = self.rim
            offsets = [(round(math.cos(a) * width * unit), round(math.sin(a) * width * unit))
                       for a in np.linspace(0, 2 * math.pi, 16, endpoint=False)]
            for dx, dy in offsets:
                moved_alpha = shifted(self.alpha, dx, dy)
                fresh = moved_alpha & (alpha == 0)
                pixels[fresh] = shifted(pixels, dx, dy)[fresh] * darkness * np.array([0.9, 0.88, 1.0])
                alpha[fresh] = 1

        n = self.samples
        rows, columns = self.height * self.scale, self.width * self.scale
        blocks = lambda a: a.reshape(rows, n, columns, n, -1).mean((1, 3))
        coverage = blocks(alpha)[..., 0]
        mean = blocks(pixels * alpha[..., None]) / np.maximum(coverage, 1e-6)[..., None]
        out = np.dstack([np.clip(mean, 0, 255), np.where(coverage > 0.45, 255, 0)]).astype(np.uint8)
        image = Image.fromarray(out, "RGBA")
        if colors:  # a limited palette keeps the pixels crisp
            flat = image.convert("RGB").quantize(colors, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE)
            image = Image.merge("RGBA", (*flat.convert("RGB").split(), image.getchannel("A")))
        return image
