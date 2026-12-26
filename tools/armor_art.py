"""Draws the worn textures of the protective suit and the battery pack (64x32 armor layers, vanilla UV layout)."""
import random
from pathlib import Path
from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/ohmworks/textures/models/armor"
rnd = random.Random(7)

YELLOW = (226, 178, 40)
BLACK = (34, 32, 30)
GREY = (150, 156, 160)
GLASS = (150, 210, 230)
OLIVE = (92, 104, 60)
COPPER = (196, 112, 60)
ORANGE = (255, 160, 32)


def shade(c, k=10):
    d = rnd.randint(-k, k)
    return tuple(max(0, min(255, v + d)) for v in c) + (255,)


def box(img, u, v, w, h, d, color, k=10):
    """Fills every face of a cuboid's texture net."""
    for (x, y, ww, hh) in ((u + d, v, w, d), (u + d + w, v, w, d), (u, v + d, d, h), (u + d, v + d, w, h),
                           (u + d + w, v + d, d, h), (u + 2 * d + w, v + d, w, h)):
        for i in range(ww):
            for j in range(hh):
                img.putpixel((x + i, y + j), shade(color, k))


def band(img, u, v, w, h, d, rows, color, k=6):
    """Paints rows (counted down from the top of the sides) all around a cuboid."""
    for j in rows:
        for i in range(2 * (w + d)):
            img.putpixel((u + i, v + d + j), shade(color, k))


def px(img, pts, color):
    for p in pts:
        img.putpixel(p, shade(color, 4))


def protective():
    a = Image.new("RGBA", (64, 32))
    # mask: a hood, the face black rubber with round glass eyes and a filter
    box(a, 0, 0, 8, 8, 8, YELLOW)
    for i in range(8):
        for j in range(8):
            if j >= 2:
                a.putpixel((8 + i, 8 + j), shade(BLACK, 6))
    px(a, [(9, 11), (10, 11), (9, 12), (10, 12), (13, 11), (14, 11), (13, 12), (14, 12)], GLASS)
    px(a, [(11, 14), (12, 14), (11, 15), (12, 15)], GREY)
    # jacket: yellow, a grey reflective stripe, a black belt; arms end in black gloves
    box(a, 16, 16, 8, 12, 4, YELLOW)
    band(a, 16, 16, 8, 12, 4, [4], GREY)
    band(a, 16, 16, 8, 12, 4, [10], BLACK)
    box(a, 40, 16, 4, 12, 4, YELLOW)
    band(a, 40, 16, 4, 12, 4, [4], GREY)
    band(a, 40, 16, 4, 12, 4, [9, 10, 11], BLACK)
    for i in range(4):
        for j in range(4):
            a.putpixel((44 + i, 16 + j), shade(BLACK, 6))  # glove bottom
    # boots: black rubber with a yellow stripe, only the lower legs
    for i in range(16):
        for j in range(12):
            if j >= 7:
                a.putpixel((0 + i, 20 + j), shade(BLACK if j != 8 else YELLOW, 6))
    for i in range(4, 12):
        for j in range(4):
            a.putpixel((i, 16 + j), (0, 0, 0, 0) if i < 8 else shade(BLACK, 6))  # sole underneath
    a.save(OUT / "protective_layer_1.png")

    b = Image.new("RGBA", (64, 32))
    box(b, 16, 16, 8, 12, 4, YELLOW)
    band(b, 16, 16, 8, 12, 4, [9, 10], BLACK)
    for i in range(2 * (8 + 4)):  # trousers cover only the hips of the body box
        for j in range(0, 8):
            b.putpixel((16 + i, 20 + j), (0, 0, 0, 0))
    for i in range(8):
        for j in range(4):
            b.putpixel((20 + i, 16 + j), (0, 0, 0, 0))
    box(b, 0, 16, 4, 12, 4, YELLOW)
    band(b, 0, 16, 4, 12, 4, [5, 6], BLACK)  # knee pads
    b.save(OUT / "protective_layer_2.png")


def battery_pack():
    a = Image.new("RGBA", (64, 32))
    u, v, w, h, d = 16, 16, 8, 12, 4
    # straps down the front
    for j in range(h):
        for i in (1, 6):
            a.putpixel((u + d + i, v + d + j), shade(BLACK, 6))
    for i in range(w):
        a.putpixel((u + d + i, v + d + 9), shade(BLACK, 6))
    # the case on the back, the sides and the top
    for i in range(w):
        for j in range(1, h - 1):
            a.putpixel((u + 2 * d + w + i, v + d + j), shade(OLIVE))
    for j in range(2, 9):
        for i in (1, 2, 5, 6):
            a.putpixel((u + 2 * d + w + i, v + d + j), shade(GREY, 6))
    px(a, [(u + 2 * d + w + 1, v + d + 1), (u + 2 * d + w + 5, v + d + 1)], COPPER)
    px(a, [(u + 2 * d + w + 3, v + d + 10), (u + 2 * d + w + 4, v + d + 10)], ORANGE)
    for x0 in (u, u + d + w):
        for i in range(d):
            for j in range(1, h - 1):
                a.putpixel((x0 + i, v + d + j), shade(OLIVE if i >= 2 or x0 == u + d + w else OLIVE))
    for i in range(w):
        for j in range(d):
            if j >= 2:
                a.putpixel((u + d + i, v + j), shade(OLIVE))
    a.save(OUT / "battery_pack_layer_1.png")


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    protective()
    battery_pack()
    print("armor textures written to", OUT)
