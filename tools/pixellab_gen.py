"""Generates pixel-art candidates with PixelLab (api.pixellab.ai). The key is read from .env (PIXEL_LAB=...).

    python tools/pixellab_gen.py jobs.json      # [{"name": ..., "prompt": ..., "n": 2, "bg": false}, ...]

Candidates go to tools/pixellab/candidates/<name>_<k>.png; existing ones are skipped.
"""
import base64, json, re, sys, time, urllib.error, urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

TOOLS = Path(__file__).resolve().parent
OUT = TOOLS / "pixellab" / "candidates"
API = "https://api.pixellab.ai/v2"


def key():
    for line in (TOOLS.parent / ".env").read_text(encoding="utf-8").splitlines():
        m = re.match(r"\s*PIXEL_?LAB\w*\s*=\s*\"?([^\"\s]+)", line)
        if m:
            return m.group(1)
    raise SystemExit("no PIXEL_LAB key in .env")


KEY = key()


def call(path, body=None):
    req = urllib.request.Request(API + path, data=None if body is None else json.dumps(body).encode(), method="GET" if body is None else "POST",
                                 headers={"Authorization": "Bearer " + KEY, "Content-Type": "application/json"})
    for attempt in range(8):
        try:
            with urllib.request.urlopen(req, timeout=300) as r:
                return json.load(r)
        except urllib.error.HTTPError as e:
            if e.code in (429, 529, 502, 503):
                time.sleep(5 + attempt * 5)
                continue
            return {"error": e.code, "body": e.read().decode()[:300]}
        except Exception as e:  # timeouts
            time.sleep(5)
    return {"error": "gave up"}


def one(job, k):
    target = OUT / f"{job['name']}_{k}.png"
    if target.exists():
        return
    size = job.get("size", 16)
    body = {"description": job["prompt"], "image_size": {"width": size, "height": size}, "no_background": not job.get("bg", False),
            "detail": "highly detailed", "outline": job.get("outline", "single color black outline"), "seed": 1000 + k * 77}
    if job.get("view"):
        body["view"] = job["view"]
    r = call("/create-image-pixen", body)
    if "image" not in r:
        print("FAIL", target.name, r, flush=True)
        return
    b = r["image"]["base64"]
    target.write_bytes(base64.b64decode(b.split(",", 1)[1] if b.startswith("data:") else b))
    print("ok", target.name, flush=True)


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    if sys.argv[1] == "balance":
        print(call("/balance"))
        raise SystemExit
    jobs = json.loads(Path(sys.argv[1]).read_text(encoding="utf-8"))
    work = [(j, k) for j in jobs for k in range(j.get("n", 2))]
    with ThreadPoolExecutor(int(sys.argv[2]) if len(sys.argv) > 2 else 3) as ex:
        list(ex.map(lambda a: one(*a), work))
