"""Stone Free's basic attack (2.222.0): its punches' sounds, made from recordings already in the mod.

usage: python3 -I tools/stand/make_stone_m1_sounds.py [OUT_DIR]

Asked and answered: "주먹 소리만 (추천)": the swing and the blow, no shout (so nothing of the recordings sent for its other
skills: its R's, stone_free_punch, nor its beatdown's clip). Its sounds come from real recordings, nothing synthesized (the
user's rule for every stand's sounds): the mod's own gold_punch_swing_N and gold_punch_hit_N (tools/stand/make_gold_sounds.py
cut them from BigSoundBank's recordings, CC0: third_party/gold-experience-sounds/SOURCES.md), made as Crazy Diamond's were
(tools/stand/make_diamond_m1_sounds.py, whose steps this uses) but Stone Free's own: its punches are as strong as Crazy
Diamond's (its numbers are), so its blows are as heavy, and its swish is a little quicker and higher than that one's.
Stone Free's own rush recording (stone_free_rush) was looked at for single blows and is too dense for one to be cut
cleanly out of it (its blows run into each other with no gap between them).

  stone_punch_swing_N  Gold Experience's swish played 5% slower (resampled, its pitch with it)
  stone_punch_hit_N    its blow played 5% slower, with the same blow played half as fast and low-passed under it for
                       weight; the fourth's more of it

Each is set to the loudness of the one it was made from (over its loudest 100 ms) under a ceiling of -1 dB, its end
faded. Mono at 48 kHz, Ogg Vorbis. Needs ffmpeg and numpy only.
"""
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import make_diamond_m1_sounds as m  # noqa: E402

# how much slower each is played (its length grows by 1/SPEED, its pitch falls with it)
SWING_SPEED, HIT_SPEED = .95, .95
# how loud the slowed blow is under each blow (dB, its peak to the blow's), how slow it is played, and its low-pass (Hz)
WEIGHT = {1: -13, 2: -12, 3: -10, 4: -6}
WEIGHT_LP = 320.0
WEIGHT_SPEED = .5


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else m.SOUNDS
    os.makedirs(out, exist_ok=True)
    for c in range(1, 5):
        swing = m.decode(f'gold_punch_swing_{c}')
        m.write(m.finish(m.slower(swing, SWING_SPEED), swing), out, f'stone_punch_swing_{c}')
        hit = m.decode(f'gold_punch_hit_{c}')
        y = m.slower(hit, HIT_SPEED)
        weight = m.lowpass(m.slower(hit, WEIGHT_SPEED), WEIGHT_LP)
        weight = weight[max(0, int(np.argmax(np.abs(weight))) - int(.01 * m.SR)):]
        w = weight * 10 ** (WEIGHT[c] / 20) * np.abs(y).max() / np.abs(weight).max()
        at = max(0, int(np.argmax(np.abs(y))) - int(.006 * m.SR))
        w = w[:len(y) - at]
        y[at:at + len(w)] += w
        m.write(m.finish(y, hit), out, f'stone_punch_hit_{c}')


if __name__ == '__main__':
    main()
