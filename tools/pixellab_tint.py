"""Tints a greyscale PixelLab form onto a material's 6-tone ramp from pixel.py."""
import numpy as np
from PIL import Image


def tint(base, ramp):
    """ramp: 6 colours, darkest first (as tuples or '#rrggbb')."""
    cols = [np.array(_rgb(c), dtype=float) for c in ramp]
    a = np.array(base.convert("RGBA")).astype(float)
    lum = (0.299 * a[..., 0] + 0.587 * a[..., 1] + 0.114 * a[..., 2]) / 255
    solid = a[..., 3] > 0
    outline = solid & (lum < 0.13)
    body = solid & ~outline
    if body.any():
        lo, hi = np.percentile(lum[body], 2), np.percentile(lum[body], 98)
        t = np.clip((lum - lo) / max(hi - lo, 1e-3), 0, 1)
    else:
        t = lum
    # body over tones 1..5, continuous between them, then snapped to keep a pixel-art palette
    idx = np.rint(1 + t * 4).astype(int)
    out = np.zeros_like(a)
    for k in range(6):
        m = body & (idx == k)
        out[m, :3] = cols[k]
    out[outline, :3] = cols[0] * 0.55
    out[..., 3] = a[..., 3]
    return Image.fromarray(out.astype(np.uint8), "RGBA")


def _rgb(c):
    if isinstance(c, str):
        c = c.lstrip("#")
        return tuple(int(c[i:i + 2], 16) for i in (0, 2, 4))
    return tuple(c[:3])


def pulse(image, frames=4):
    """Frames of a machine front at work: its lit parts (bright and saturated: fire, screens, lamps) glow up and down."""
    a = np.array(image.convert("RGBA")).astype(float)
    mx, mn = a[..., :3].max(-1), a[..., :3].min(-1)
    sat = (mx - mn) / np.maximum(mx, 1)
    lit = (a[..., 3] > 0) & (sat > 0.35) & (mx > 110)
    out = []
    for k in range(frames):
        f = a.copy()
        boost = 1 + 0.35 * np.sin(np.pi * k / frames)  # 1 .. 1.35 .. back
        f[lit, :3] = np.minimum(255, f[lit, :3] * boost + 18 * (boost - 1) / 0.35)
        out.append(Image.fromarray(f.astype(np.uint8), "RGBA"))
    return out
