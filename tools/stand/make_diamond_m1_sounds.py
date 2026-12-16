"""Crazy Diamond's basic attack (2.184.0): its punches' sounds, made from recordings already in the mod.

usage: python3 -I tools/stand/make_diamond_m1_sounds.py [OUT_DIR]

Its sounds come from real recordings, nothing synthesized (the user's rule for every stand's sounds). The recordings
Gold Experience's basic attack was cut from (BigSoundBank's, CC0: third_party/gold-experience-sounds/SOURCES.md) could
not be downloaded here (bigsoundbank.com was not reachable from the build machine on 2026-12-16), so these are made from
the mod's own gold_punch_swing_N and gold_punch_hit_N (tools/stand/make_gold_sounds.py: cut from those recordings):
heavier than Gold Experience's, as its punches are stronger (its rules: between Star Platinum's and Gold Experience's),
and only the punch's sound, no shout (asked and answered: "주먹 소리만('도라!' 외침 없음)"; so nothing of its R's sound,
crazy_diamond_punch, which has the stand's shout in it).

  diamond_punch_swing_N  Gold Experience's swish played 10% slower (resampled, its pitch with it): deeper, heavier
  diamond_punch_hit_N    its blow played 8% slower, with the same blow played far slower (an octave and a little down)
                         and low-passed under it for weight; the fourth's more of it

Each is set to the loudness of the one it was made from (over its loudest 100 ms) under a ceiling of -1 dB, its end
faded. Mono at 48 kHz, Ogg Vorbis. Needs ffmpeg and numpy only.
"""
import os
import subprocess
import sys
import tempfile

import numpy as np

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
SOUNDS = os.path.join(ROOT, 'src/main/resources/assets/celestialfall/sounds')
SR = 48000
# how much slower each is played (its length grows by 1/SPEED, its pitch falls with it)
SWING_SPEED, HIT_SPEED = .9, .92
# how loud the slowed blow is under each blow (dB, its peak to the blow's), how slow it is played, and its low-pass (Hz)
WEIGHT = {1: -12, 2: -11, 3: -10, 4: -6}
WEIGHT_LP = 300.0
WEIGHT_SPEED = .45
TAIL = .05


def decode(name):
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', os.path.join(SOUNDS, name + '.ogg'), '-f', 'f32le', '-ac', '1', '-ar', str(SR), '-'],
                         check=True, capture_output=True).stdout
    return np.frombuffer(raw, dtype=np.float32).astype(np.float64)


def slower(y, speed):
    """Played at {speed} of its rate (resampled: its pitch with it), as long as that makes it."""
    n = int(round(len(y) / speed))
    return np.interp(np.arange(n) * speed, np.arange(len(y)), y)


def lowpass(y, hz):
    """A gentle low-pass: two one-pole passes, forward and back (no shift in time)."""
    a = np.exp(-2 * np.pi * hz / SR)
    for _ in range(2):
        for r in (False, True):
            z = y[::-1] if r else y
            out = np.empty_like(z)
            cur = 0.0
            for i, v in enumerate(z):
                cur = (1 - a) * v + a * cur
                out[i] = cur
            y = out[::-1] if r else out
    return y


def loudness(y):
    """Its rough loudness (dB RMS over its loudest 100 ms)."""
    n = int(.1 * SR)
    c = np.concatenate([[0], np.cumsum(y * y)])
    p = (c[n:] - c[:-n]).max() / n if len(y) > n else c[-1] / n
    return 10 * np.log10(p + 1e-20)


def finish(y, like):
    y = y * 10 ** ((loudness(like) - loudness(y)) / 20)
    ceiling = 10 ** (-1 / 20)
    peak = np.abs(y).max()
    if peak > ceiling:
        y = np.tanh(y / ceiling) * ceiling if peak < 2 * ceiling else y * ceiling / peak
    s = np.arange(len(y)) / SR
    return y * np.clip((s[-1] - s) / TAIL, 0, 1)


def write(y, out, name):
    with tempfile.TemporaryDirectory() as tmp:
        raw = os.path.join(tmp, 'x.raw')
        (np.clip(y, -1, 1)).astype(np.float32).tofile(raw)
        subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(SR), '-ac', '1', '-i', raw, '-c:a', 'libvorbis', '-q:a', '7',
                        os.path.join(out, name + '.ogg')], check=True)
    print(f'{name}: {len(y) / SR:.3f} s')


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else SOUNDS
    os.makedirs(out, exist_ok=True)
    for c in range(1, 5):
        swing = decode(f'gold_punch_swing_{c}')
        write(finish(slower(swing, SWING_SPEED), swing), out, f'diamond_punch_swing_{c}')
        hit = decode(f'gold_punch_hit_{c}')
        y = slower(hit, HIT_SPEED)
        weight = lowpass(slower(hit, WEIGHT_SPEED), WEIGHT_LP)
        weight = weight[max(0, int(np.argmax(np.abs(weight))) - int(.01 * SR)):]
        w = weight * 10 ** (WEIGHT[c] / 20) * np.abs(y).max() / np.abs(weight).max()
        at = max(0, int(np.argmax(np.abs(y))) - int(.006 * SR))
        w = w[:len(y) - at]
        y[at:at + len(w)] += w
        write(finish(y, hit), out, f'diamond_punch_hit_{c}')


if __name__ == '__main__':
    main()
