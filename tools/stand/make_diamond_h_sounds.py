"""Crazy Diamond's H (break and restore): its sounds, laid together from recordings (2.182.0).

usage: python3 -I tools/stand/make_diamond_h_sounds.py RECORDINGS_DIR [OUT_DIR] [NAME ...]

Asked how the sounds should be made, the user chose "실제 녹음을 내려받아": so nothing here is synthesized. Every sound is
cut from real recordings, all public domain (CC0, BigSoundBank's: Joseph Sardin), and laid together as its T's are: this
tool uses tools/stand/make_gold_sounds.py's cutting, filtering, laying and loudness (read there). RECORDINGS_DIR holds
them as downloaded (bsb_<number>.wav, from https://bigsoundbank.com/UPLOAD/bwf-en/<number>.wav); they are not in the
repository (third_party/crazy-diamond-h-sounds/SOURCES.md says where each comes from and what of it is used).

What each is, and where its moment is (the clock is client/stand/DiamondBreak's: the smash's, its fists landing at 0.45 s,
the light catching the pieces at 0.86 s, its fist driven down again at 1.25 s, the pieces home at 1.35 s):
  crazy_diamond_break_swing    its two fists hammered down: a heavy rush of air, at its loudest as they land (played 0.35
                               s in: its loudest 0.1 s into it)
  crazy_diamond_break_smash    the ground broken: a heavy blow into it, its low boom, stone struck on stone and cracking as
                               the crest runs out, the rubble thrown up and falling, the ground rumbling (played 0.4 s in:
                               the blow 0.05 s into it)
  crazy_diamond_break_gather   the restoring light over the pieces it holds: bells played backward swelling to the mending
                               (their strike 0.4 s into it, as the fist lands again), the rubble rushing back swelling
                               under them, cut off as the pieces lock home (0.5 s into it) (played 0.85 s in)
  crazy_diamond_break_restore  the mending: its fist driven into the ground (0.05 s into it), the pieces slamming home and
                               whom it threw slammed down with them (0.15 s into it: a heavy blow on stone, a deep boom,
                               stone on stone, a body falling), a bright ring of bells after (played 1.2 s in)
"""
import importlib.util
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
# (run with -I, the tool's own folder is not on the path: Gold Experience's tool is taken by its file)
_spec = importlib.util.spec_from_file_location('make_gold_sounds', os.path.join(HERE, 'make_gold_sounds.py'))
gold = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(gold)
L = gold.L

SOUNDS = {
    'crazy_diamond_break_swing': dict(lufs=-17, length=.22, layers=[
        L('1801', .05, .55, .1, -3, speed=1.3, hp=150, peak=True, fade_out=.04),     # a heavy rush of air, its loudest as the fists land
        L('1796', .10, .60, .1, -9, speed=1.2, hp=300, peak=True, fade_out=.04),     # a second, higher, over it
    ]),
    'crazy_diamond_break_smash': dict(release=.03, squeeze=10, lufs=-11, length=1.35, layers=[
        L('1501', .171, .60, .05, -3, peak=True, fade_out=.18),                      # the blow into the ground: a heavy slam
        L('1808', 0, .09, .05, -4, peak=True, fade_out=.03),                         # its low boom
        L('2341', .04, .90, .05, -6, lp=300, peak=True, fade_out=.5),                # the ground's deep boom under it
        L('1022', 1.70, 2.20, .05, -2, peak=True, fade_out=.25),                     # stone struck on stone: the rock breaking
        L('1022', 4.63, 5.00, .13, -8, peak=True, fade_out=.15),                     # a piece torn out
        L('2205', .52, .90, .10, -14, speed=.75, lp=6000, peak=True, fade_out=.15),  # cracking as the crest runs out (lowered: stone)
        L('2207', .07, .40, .20, -15, speed=.75, lp=6000, peak=True, fade_out=.12),  # and further out
        L('2206', .50, .95, .30, -17, speed=.75, lp=6000, peak=True, fade_out=.15),  # and at its edge
        L('1634', 6.06, 7.01, .09, -9, hp=200, fade_in=.02, fade_out=.45),           # the rubble thrown up, falling
        L('3113', 2.20, 3.20, .05, -9, lp=500, peak=True, fade_out=.6),              # the ground rumbling
    ]),
    'crazy_diamond_break_gather': dict(lufs=-18, length=.56, layers=[
        L('2274', .045, .50, .40, -2, rev=True, peak=True, fade_in=.25, fade_out=.004),  # a finger cymbal backward, swelling to its strike
        L('2366', .03, .60, .40, -7, rev=True, peak=True, fade_in=.3, fade_out=.004),    # a cymbal's ring backward under it
        L('2083', .44, .90, .40, -9, rev=True, peak=True, fade_in=.2, fade_out=.004),    # chimes backward, glittering
        L('1634', 6.20, 6.95, 0, -6, speed=1.5, hp=250, fade_in=.35, fade_out=.008),     # the rubble rushing back, cut as the pieces lock home
    ]),
    'crazy_diamond_break_restore': dict(release=.03, squeeze=10, lufs=-12, length=1.4, layers=[
        L('2460', .075, .40, .05, -6, peak=True, fade_out=.12),                      # its fist driven into the ground: a knock
        L('0806', 1.10, 1.30, .05, -7, lp=2500, peak=True, fade_out=.08),            # and its weight
        L('1835', .98, 1.40, .15, -2, peak=True, fade_out=.18),                      # the pieces slamming home: a heavy blow on stone
        L('2341', .04, .90, .15, -4, lp=400, peak=True, fade_out=.5),                # a deep boom
        L('1022', 1.70, 2.10, .15, -5, peak=True, fade_out=.2),                      # stone on stone
        L('1808', 0, .09, .15, -8, peak=True, fade_out=.03),                         # the low end of it
        L('2453', .46, .90, .16, -8, peak=True, fade_out=.15),                       # whom it threw, slammed down
        L('2087', 1.54, 2.07, .16, -12, peak=True, fade_out=.25),                    # a bright ring of bells after: mended
        L('2274', .045, 1.30, .16, -13, peak=True, fade_out=.8),                     # a finger cymbal's ring
    ]),
}


def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    folder = sys.argv[1]
    out = sys.argv[2] if len(sys.argv) > 2 else os.path.join(gold.ROOT, 'src/main/resources/assets/celestialfall/sounds')
    os.makedirs(out, exist_ok=True)
    only = set(sys.argv[3:])
    for name, spec in SOUNDS.items():
        if only and name not in only:
            continue
        gold.write(gold.make(folder, name, spec), out, name)


if __name__ == '__main__':
    main()
