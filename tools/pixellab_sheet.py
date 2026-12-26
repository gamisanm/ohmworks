"""Contact sheet of candidates: one row per name, columns = variants. python tools/pixellab_sheet.py out.png prefix1 prefix2 ..."""
import sys
from pathlib import Path
from PIL import Image, ImageDraw
C = Path(__file__).resolve().parent / "pixellab" / "candidates"
out, names = sys.argv[1], sys.argv[2:]
rows = []
for n in names:
    files = sorted(C.glob(n + "_[0-9]*.png"), key=lambda f: int(f.stem.rsplit("_", 1)[1]))
    rows.append((n, files))
cols = max(len(f) for _, f in rows)
Z = 6
W = Image.new("RGBA", (130 + cols * (16 * Z + 8), len(rows) * (16 * Z + 8)), (70, 70, 80, 255))
d = ImageDraw.Draw(W)
for i, (n, files) in enumerate(rows):
    d.text((4, i * (16 * Z + 8) + 40), n, fill=(255, 255, 255, 255))
    for j, f in enumerate(files):
        im = Image.open(f).convert("RGBA")
        im = im.resize((im.width * Z * 16 // im.width, im.height * Z * 16 // im.width), Image.NEAREST)
        W.alpha_composite(im, (130 + j * (16 * Z + 8), i * (16 * Z + 8)))
        d.text((130 + j * (16 * Z + 8) + 2, i * (16 * Z + 8) + 2), str(j), fill=(255, 255, 0, 255))
W.save(out)
