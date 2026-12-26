"""Synthesizes the machine sound loops of Ohmworks.

Every sound is made here from sine waves and shaped noise, so it is original. Each loop is
seamless: tones have a whole number of cycles in the loop, noise is shaped in the frequency
domain (which is periodic by nature) and short events wrap around the end. Minecraft only
places mono sounds in space, so the loops are mono.

Run:  tools/.venv/Scripts/python tools/sounds.py
Needs ffmpeg on PATH or in FFMPEG to turn the WAV files into OGG Vorbis.
"""
import os
import shutil
import subprocess
import tempfile
import wave

import numpy as np

SR = 22050
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.environ.get("SOUNDS_OUT") or os.path.join(ROOT, "src", "main", "resources", "assets", "ohmworks", "sounds", "machine")
rng = np.random.default_rng(1912)


def t_axis(seconds):
    return np.arange(int(SR * seconds)) / SR


def tone(seconds, freq, amp=1.0, phase=0.0):
    """A sine that closes the loop: the frequency is rounded to whole cycles."""
    cycles = max(1, round(freq * seconds))
    return amp * np.sin(2 * np.pi * cycles / seconds * t_axis(seconds) + phase)


def noise(seconds, lo, hi, tilt=0.0):
    """Band-limited noise shaped in the frequency domain, so it loops without a seam."""
    n = int(SR * seconds)
    spec = np.fft.rfft(rng.standard_normal(n))
    f = np.fft.rfftfreq(n, 1 / SR)
    gain = np.clip((f - lo * 0.7) / (lo * 0.3 + 1e-9), 0, 1) * np.clip((hi * 1.3 - f) / (hi * 0.3), 0, 1)
    if tilt:
        gain *= (np.maximum(f, 1) / max(lo, 1)) ** tilt
    out = np.fft.irfft(spec * gain, n)
    return out / (np.abs(out).max() + 1e-9)


def scatter(buf, event, times):
    """Adds an event at each time, wrapping past the end of the loop."""
    n = len(buf)
    for start in times:
        idx = (int(start * SR) + np.arange(len(event))) % n
        np.add.at(buf, idx, event)
    return buf


def decay(seconds, rate):
    t = np.arange(int(SR * seconds)) / SR
    return np.exp(-t * rate)


def motor():
    s = 3.0
    hum = tone(s, 94, 0.12) + tone(s, 188, 0.3) + tone(s, 282, 0.2) + tone(s, 376, 0.12)
    gear = (tone(s, 740, 0.12) + tone(s, 1480, 0.04)) * (0.7 + 0.3 * tone(s, 4))
    body = noise(s, 300, 2500, -0.3) * 0.45 * (0.8 + 0.2 * tone(s, 8))
    clatter = scatter(np.zeros(int(SR * s)), noise(0.03, 1500, 5000) * decay(0.03, 120) * 0.25,
                      np.arange(0, s, s / 12))
    return hum + gear + body + clatter


def burner():
    s = 4.0
    roar = noise(s, 120, 900, -0.6) * (0.85 + 0.15 * tone(s, 0.5)) * 0.7
    flame = noise(s, 500, 3000, -0.6) * 0.35 * (0.7 + 0.3 * tone(s, 3))
    crackle = np.zeros(int(SR * s))
    for _ in range(30):
        length = rng.uniform(0.004, 0.015)
        pop = noise(length, 1500, 7000) * decay(length, 400) * rng.uniform(0.15, 0.5)
        scatter(crackle, pop, [rng.uniform(0, s)])
    return roar + flame + crackle


def bubble():
    s = 3.0
    buf = noise(s, 200, 900, -0.3) * 0.15
    for _ in range(40):
        length = rng.uniform(0.04, 0.1)
        t = np.arange(int(SR * length)) / SR
        f0 = rng.uniform(350, 900)
        sweep = f0 * (1 + 1.8 * t / length)
        blip = np.sin(2 * np.pi * np.cumsum(sweep) / SR) * np.exp(-t * rng.uniform(25, 50))
        scatter(buf, blip * rng.uniform(0.25, 0.6), [rng.uniform(0, s)])
    return buf


def hum():
    s = 2.0
    # The mains hum lives in its overtones: small speakers do not play 100 Hz, but they do play the buzz above it.
    out = tone(s, 100, 0.15) + tone(s, 200, 0.4) + tone(s, 300, 0.3) + tone(s, 400, 0.2) + tone(s, 600, 0.15) + tone(s, 800, 0.08)
    out *= 0.9 + 0.1 * tone(s, 0.5)
    return out + noise(s, 300, 2500) * 0.05


def turbine():
    s = 3.0
    whine = tone(s, 1180, 0.16) + tone(s, 2360, 0.05)
    whine *= 0.85 + 0.15 * tone(s, 1)
    air = noise(s, 300, 5000, -0.6) * 0.5 * (0.9 + 0.1 * tone(s, 2))
    rotor = tone(s, 116, 0.12) + tone(s, 232, 0.15) + tone(s, 348, 0.08)
    return whine + air + rotor


def pump():
    s = 2.0
    buf = tone(s, 150, 0.06) + noise(s, 250, 1200) * 0.08
    stroke = int(SR * 0.25)
    t = np.arange(stroke) / SR
    thump = (np.sin(2 * np.pi * 140 * t) * 0.6 + noise(0.25, 300, 1500) * 0.5) * np.exp(-t * 18)
    hiss = noise(0.25, 1500, 6000) * np.exp(-t * 14) * 0.25
    scatter(buf, thump, np.arange(0, s, s / 3))
    scatter(buf, hiss, np.arange(s / 6, s, s / 3))
    return buf


def cryo():
    s = 3.0
    hiss = noise(s, 2500, 9000, 0.3) * 0.45 * (0.85 + 0.15 * tone(s, 1))
    comp = tone(s, 120, 0.1) + tone(s, 240, 0.12) + tone(s, 360, 0.05)
    drip = scatter(np.zeros(int(SR * s)), np.sin(2 * np.pi * 1800 * t_axis(0.05)) * decay(0.05, 80) * 0.12,
                   [0.7, 2.2])
    return hiss + comp + drip


def geiger():
    s = 4.0
    buf = noise(s, 200, 1200) * 0.02
    times = np.cumsum(rng.exponential(1 / 6, 60))
    click = noise(0.003, 2000, 9000) * decay(0.003, 900)
    scatter(buf, click * 0.9, [x % s for x in times if x < s * 2])
    return buf


def belt():
    """A conveyor: rollers rumbling under a belt, a joint clacking over each roller."""
    s = 2.0
    rumble = noise(s, 150, 1200, -0.4) * 0.35 * (0.85 + 0.15 * tone(s, 4))
    motor = tone(s, 200, 0.12) + tone(s, 400, 0.06)
    clack = noise(0.02, 800, 4000) * decay(0.02, 150) * 0.5
    return scatter(rumble + motor, clack, np.arange(0, s, s / 8))


def servo():
    """One swing of the transfer arm: a servo whining up and down, a click of the gripper. Not a loop."""
    s = 0.6
    t = t_axis(s)
    sweep = 520 + 380 * np.sin(np.pi * t / s)
    whine = np.sin(2 * np.pi * np.cumsum(sweep) / SR) * 0.35 + np.sin(4 * np.pi * np.cumsum(sweep) / SR) * 0.12
    envelope = np.minimum(1, t / 0.04) * np.minimum(1, (s - t) / 0.08)
    out = whine * envelope + noise(s, 600, 3000) * 0.05 * envelope
    click = noise(0.015, 1500, 6000) * decay(0.015, 300) * 0.8
    out[int(SR * 0.28):int(SR * 0.28) + len(click)] += click
    return out


def click():
    """The sorter's flap: a short dry tick. Not a loop."""
    s = 0.08
    return noise(s, 1200, 6000) * decay(s, 90) * 0.8 + np.sin(2 * np.pi * 900 * t_axis(s)) * decay(s, 120) * 0.3


SOUNDS = {
    "motor": motor,
    "burner": burner,
    "bubble": bubble,
    "hum": hum,
    "turbine": turbine,
    "pump": pump,
    "cryo": cryo,
    "geiger": geiger,
    "belt": belt,
    "servo": servo,
    "click": click,
}

# Loops and one-shots are brought to one loudness: an RMS of LEVEL, peaks rounded off gently.
LEVEL = 0.2
SPARSE = {"geiger", "servo", "click"}


def ffmpeg():
    exe = os.environ.get("FFMPEG") or shutil.which("ffmpeg")
    if exe:
        return exe
    base = os.path.expandvars(r"%LOCALAPPDATA%\Microsoft\WinGet\Packages")
    for dirpath, _, files in os.walk(base):
        if "ffmpeg.exe" in files:
            return os.path.join(dirpath, "ffmpeg.exe")
    raise SystemExit("ffmpeg not found; set FFMPEG")


def main():
    os.makedirs(OUT, exist_ok=True)
    exe = ffmpeg()
    with tempfile.TemporaryDirectory() as tmp:
        for name, make in SOUNDS.items():
            data = make()
            data = data - data.mean()
            if name in SPARSE:  # mostly silence between clicks: by the peak, or the clicks would be crushed
                data = data / (np.abs(data).max() + 1e-9) * 0.9
            else:
                data = data / (np.sqrt(np.mean(data ** 2)) + 1e-9) * LEVEL
                data = np.tanh(data * 1.4) / np.tanh(1.4)  # a soft limiter: loud, but no clipping
                data = data / max(1.0, np.abs(data).max() / 0.95)
            pcm = (data * 32767).astype("<i2")
            wav = os.path.join(tmp, name + ".wav")
            with wave.open(wav, "wb") as w:
                w.setnchannels(1)
                w.setsampwidth(2)
                w.setframerate(SR)
                w.writeframes(pcm.tobytes())
            subprocess.run([exe, "-y", "-loglevel", "error", "-i", wav, "-ac", "1", "-c:a", "libvorbis",
                            "-q:a", "4", os.path.join(OUT, name + ".ogg")], check=True)
            print(name, f"{len(data) / SR:.1f}s")


if __name__ == "__main__":
    main()
