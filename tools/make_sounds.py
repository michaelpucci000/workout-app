"""Synthesizes the rest timer sounds into app/src/main/res/raw. Run: python3 tools/make_sounds.py"""
import wave
from pathlib import Path

import numpy as np

RATE = 44100
OUT = Path(__file__).resolve().parent.parent / "app/src/main/res/raw"


def tone(freq, dur, partials, decay, attack=0.004):
    t = np.arange(int(RATE * dur)) / RATE
    sig = sum(a * np.sin(2 * np.pi * freq * m * t) * np.exp(-t * decay * d) for m, a, d in partials)
    env = np.minimum(1, t / attack)
    return sig * env


def place(total, events):
    out = np.zeros(int(RATE * total))
    for start, sig in events:
        i = int(RATE * start)
        n = min(len(sig), len(out) - i)
        out[i:i + n] += sig[:n]
    return out


def save(name, sig):
    sig = sig / np.max(np.abs(sig)) * 0.85
    # Short fade out to avoid a click at the end.
    fade = int(RATE * 0.03)
    sig[-fade:] *= np.linspace(1, 0, fade)
    with wave.open(str(OUT / f"{name}.wav"), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes((sig * 32767).astype("<i2").tobytes())


# Bell: clear struck-bell partials, three rising notes.
bell = [(1, 1.0, 1.0), (2.0, 0.45, 1.6), (2.76, 0.25, 2.4), (5.4, 0.12, 4.0)]
save("rest_chime", place(1.6, [(0.0, tone(1046.5, 1.0, bell, 3.5)), (0.16, tone(1318.5, 1.0, bell, 3.5)), (0.32, tone(1568.0, 1.2, bell, 3.0))]))

# Double ding: two identical bright hits.
ding = [(1, 1.0, 1.0), (3.0, 0.3, 2.0), (4.2, 0.15, 3.0)]
save("rest_ding", place(1.3, [(0.0, tone(1760.0, 0.6, ding, 6)), (0.22, tone(1760.0, 1.0, ding, 4))]))

# Gym beeps: three short beeps and a long one, like an interval timer.
def beep(f, d):
    t = np.arange(int(RATE * d)) / RATE
    s = np.sin(2 * np.pi * f * t) + 0.25 * np.sin(2 * np.pi * 3 * f * t)
    env = np.minimum(1, t / 0.005) * np.minimum(1, (d - t) / 0.01)
    return s * env
save("rest_beeps", place(1.5, [(0.0, beep(988, 0.12)), (0.3, beep(988, 0.12)), (0.6, beep(988, 0.12)), (0.9, beep(1319, 0.5))]))

# Marimba: warm wooden two-note phrase.
wood = [(1, 1.0, 1.0), (4.0, 0.35, 5.0), (9.9, 0.08, 9.0)]
save("rest_marimba", place(1.2, [(0.0, tone(784.0, 0.6, wood, 7)), (0.14, tone(1174.7, 0.9, wood, 5))]))
print("written to", OUT)
