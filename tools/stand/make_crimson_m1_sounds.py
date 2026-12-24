"""King Crimson's basic attack (2.244.0): its blows' sounds, made from recordings already in the mod.

usage: python3 -I tools/stand/make_crimson_m1_sounds.py [OUT_DIR]

Asked and answered: "모드에 있는 타격음으로 (추천)": the air its hand cuts and a heavy blow, no shout; no recording of its own
was sent. Its sounds come from real recordings, nothing synthesized (the user's rule for every stand's sounds): the mod's
own gold_punch_swing_N and gold_punch_hit_N (tools/stand/make_gold_sounds.py cut them from BigSoundBank's recordings, CC0:
third_party/gold-experience-sounds/SOURCES.md). Made as Crazy Diamond's and Stone Free's were
(tools/stand/make_diamond_m1_sounds.py, whose steps this uses), but the deepest and heaviest of them: it moves seldom and
strikes hard.

  crimson_punch_swing_N  Gold Experience's swish played 14 to 17% slower (resampled, its pitch with it); the edge of its
                         hand (3 and 4) cuts the air: over it gold_punch_swing_1, which is a sword's (BigSoundBank's
                         "Sword through the air"), slowed too, their loudest moments together
  crimson_punch_hit_N    its blow played 8 to 16% slower, with the same blow played far slower and low-passed under it for
                         weight; the fourth's the most of it

Each is set to the loudness of the one it was made from (over its loudest 100 ms) under a ceiling of -1 dB, its end
faded. Mono at 48 kHz, Ogg Vorbis. It prints where in each swing its loudest moment is (CrimsonCombo.SWING_PEAK: the blow
lands on it). Needs ffmpeg and numpy only.
"""
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import make_diamond_m1_sounds as m  # noqa: E402

# how much slower each is played (its length grows by 1/SPEED, its pitch falls with it)
SWING_SPEED = {1: .85, 2: .83, 3: .86, 4: .83}
HIT_SPEED = {1: .86, 2: .84, 3: .92, 4: .86}
# the sword's swish over the third's and the fourth's: how loud (dB, its peak to the other's), how slow
EDGE = {3: (-3, .86), 4: (-3, .72)}
# how loud the slowed blow is under each blow (dB, its peak to the blow's), how slow it is played, and its low-pass (Hz)
WEIGHT = {1: -10, 2: -9, 3: -10, 4: -5}
WEIGHT_LP = 300.0
WEIGHT_SPEED = .42


def loudest(y, window=.012):
    """Where its loudest moment is (seconds): the middle of the loudest {window} seconds of it."""
    n = int(window * m.SR)
    c = np.concatenate([[0], np.cumsum(y * y)])
    return (int(np.argmax(c[n:] - c[:-n])) + n / 2) / m.SR


def swing(c):
    swish = m.decode(f'gold_punch_swing_{c}')
    y = m.slower(swish, SWING_SPEED[c])
    if c in EDGE:
        db, speed = EDGE[c]
        wind = m.slower(m.decode('gold_punch_swing_1'), speed)
        wind = wind * 10 ** (db / 20) * np.abs(y).max() / np.abs(wind).max()
        # (the two loudest together: what is before the start of the swish is left out)
        at = int((loudest(y) - loudest(wind)) * m.SR)
        if at < 0:
            wind, at = wind[-at:], 0
        long = np.zeros(max(len(y), at + len(wind)))
        long[:len(y)] += y
        long[at:at + len(wind)] += wind
        # (it begins as softly as a swish does)
        y = long * np.clip(np.arange(len(long)) / (.006 * m.SR), 0, 1)
    return m.finish(y, swish)


def hit(c):
    blow = m.decode(f'gold_punch_hit_{c}')
    y = m.slower(blow, HIT_SPEED[c])
    weight = m.lowpass(m.slower(blow, WEIGHT_SPEED), WEIGHT_LP)
    weight = weight[max(0, int(np.argmax(np.abs(weight))) - int(.01 * m.SR)):]
    w = weight * 10 ** (WEIGHT[c] / 20) * np.abs(y).max() / np.abs(weight).max()
    at = max(0, int(np.argmax(np.abs(y))) - int(.006 * m.SR))
    w = w[:len(y) - at]
    y[at:at + len(w)] += w
    return m.finish(y, blow)


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else m.SOUNDS
    os.makedirs(out, exist_ok=True)
    peaks = []
    for c in range(1, 5):
        m.write(swing(c), out, f'crimson_punch_swing_{c}')
        m.write(hit(c), out, f'crimson_punch_hit_{c}')
        # (of the file as it is played)
        peaks.append(loudest(m.decode(f'crimson_punch_swing_{c}') if out == m.SOUNDS else swing(c)))
    print('SWING_PEAK', ', '.join(f'{p:.3f}' for p in peaks))


if __name__ == '__main__':
    main()
