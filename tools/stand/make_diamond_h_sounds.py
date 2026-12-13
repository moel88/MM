"""Crazy Diamond's H (break and restore): its sounds, laid together from recordings (2.182.0; 2.183.0: reverse gravity).

usage: python3 -I tools/stand/make_diamond_h_sounds.py RECORDINGS_DIR [OUT_DIR] [NAME ...]

Asked how the sounds should be made, the user chose "실제 녹음을 내려받아": so nothing here is synthesized. Every sound is
cut from real recordings, all public domain (CC0, BigSoundBank's: Joseph Sardin), and laid together as its T's are: this
tool uses tools/stand/make_gold_sounds.py's cutting, filtering, laying and loudness (read there). RECORDINGS_DIR holds
them as downloaded (bsb_<number>.wav, from https://bigsoundbank.com/UPLOAD/bwf-en/<number>.wav); they are not in the
repository (third_party/crazy-diamond-h-sounds/SOURCES.md says where each comes from and what of it is used).

What each is, and where its moment is (the clock is client/stand/DiamondBreak's: the smash's, its fists landing at 0.45 s,
whom it reached and the ground's boulders lifted from 0.5 s and hung in the air from 0.75 s to 3.25 s, the light
catching the pieces from 2.68 s, its fists driven down again at 3.35 s, the pieces home and whom it lifted slammed down
at 3.45 s):
  crazy_diamond_break_swing    its two fists hammered down: a heavy rush of air, at its loudest as they land (played 0.35
                               s in: its loudest 0.1 s into it)
  crazy_diamond_break_smash    the ground broken: a heavy blow into it, its low boom, stone struck on stone and cracking as
                               the crest runs out, the rubble torn up, the ground rumbling (played 0.4 s in: the blow 0.05 s
                               into it)
  crazy_diamond_break_lift     (2.183.0) everything it reached torn up into the air: a heavy rush of air rising, low to high
                               (its loudest moments 0.1, 0.2, 0.3 s into it), stone ripped out of the ground, a deep pull
                               under it, the pink light crackling (played 0.5 s in)
  crazy_diamond_break_hover    (2.183.0) all of it hanging in the air: a deep rolling rumble, a second of it a little faster
                               on it so that the two sweep through each other, the pressure under it slowly swelling, the
                               light crackling, grit falling from the boulders, a stone knocked now and then (played 0.75 s
                               in, faded out as the restore comes at 3.25 s: 2.5 s into it)
  crazy_diamond_break_gather   the restoring light over the pieces it holds: bells played backward swelling to the mending
                               (their strike 0.4 s into it, as the fist lands again), the rubble rushing back swelling
                               under them, cut off as the pieces lock home (0.5 s into it) (played 2.95 s in)
  crazy_diamond_break_restore  the mending: its fist driven into the ground (0.05 s into it), the pieces slamming home and
                               whom it lifted slammed down with them (0.15 s into it: a heavy blow on stone, a deep boom,
                               stone on stone, a body falling), a bright ring of bells after (played 3.3 s in)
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
        L('1634', 6.06, 6.60, .09, -9, hp=200, fade_in=.02, fade_out=.3),            # the rubble torn up (2.183.0: not falling)
        L('3113', 2.20, 3.20, .05, -9, lp=500, peak=True, fade_out=.6),              # the ground rumbling
    ]),
    'crazy_diamond_break_lift': dict(lufs=-13, length=1.25, layers=[
        L('1801', .12, .70, .10, -3, speed=.62, hp=60, peak=True, fade_in=.02, fade_out=.25),  # a heavy rush of air going up: low
        L('1796', .15, .75, .20, -6, speed=.85, hp=120, peak=True, fade_out=.2),               # higher
        L('1799', .10, .45, .30, -10, speed=1.25, hp=300, peak=True, fade_out=.12),            # higher still, as they rise
        L('1022', .15, .55, .02, -5, speed=.8, peak=True, fade_out=.2),                        # stone ripped out of the ground
        L('1022', 3.05, 3.45, .12, -10, speed=.75, peak=True, fade_out=.15),                   # another piece
        L('2206', .40, .95, .04, -13, speed=.6, lp=4000, fade_out=.2),                         # the stone creaking as it tears
        L('3115', 1.15, 2.40, .15, -6, speed=.8, lp=250, peak=True, fade_in=.04, fade_out=.5), # a deep pull under it
        L('1278', .60, 1.40, 0, -15, hp=2500, fade_in=.03, fade_out=.3),                       # the pink light crackling
    ]),
    'crazy_diamond_break_hover': dict(lufs=-21, length=2.6, layers=[
        L('3183', 1.90, 4.60, 0, -2, lp=600, fade_in=.3, fade_out=.45),                        # a deep rolling rumble
        L('3183', 1.90, 4.60, 0, -5, speed=1.02, lp=600, fade_in=.3, fade_out=.45),           # a second, a little faster: the two sweep through each other
        L('3184', 1.20, 3.60, .1, -6, lp=200, fade_in=.2, fade_out=.5),                        # the pressure under it swelling
        L('1278', 2.20, 4.80, 0, -8, hp=3000, fade_in=.25, fade_out=.45),                      # the light crackling
        L('1279', 1.20, 3.80, 0, -11, hp=3500, fade_in=.3, fade_out=.45),                      # and more of it
        L('1634', 1.20, 3.80, 0, -20, speed=.8, hp=200, lp=3000, fade_in=.3, fade_out=.45),    # grit falling from the boulders
        L('1022', 1.70, 2.00, .9, -20, speed=.7, lp=2500, peak=True, fade_out=.2),             # a stone knocked
        L('1022', 4.63, 4.90, 1.7, -22, speed=.65, lp=2500, peak=True, fade_out=.2),           # and another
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
        L('2453', .46, .90, .16, -8, peak=True, fade_out=.15),                       # whom it lifted, slammed down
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
