"""Crazy Diamond's G (the beatdown): the sounds laid round the user's recordings, from real recordings (2.176.0).

usage: python3 -I tools/stand/make_diamond_g_sounds.py RECORDINGS_DIR [OUT_DIR] [NAME ...]

Asked for the beatdown ("도라라라 소리나 비트다운 소리는 너가 알아서 다운받고"), its voice is the user's own: the opening
"도라!" is R's recording (crazy_diamond_punch), the rush E's "도라라라…" (crazy_diamond_dora) and the mending the
restoration mode's (crazy_diamond_mode), played as they are. What is laid round them here is cut from downloaded real
recordings, all public domain (CC0, BigSoundBank's: Joseph Sardin), as Gold Experience's T and H and Crazy Diamond's T
are: nothing synthesized, this tool uses tools/stand/make_gold_sounds.py's cutting, filtering, laying and loudness.
RECORDINGS_DIR holds them as downloaded (bsb_<number>.wav, from https://bigsoundbank.com/UPLOAD/bwf-en/<number>.wav);
they are not in the repository (third_party/crazy-diamond-g-sounds/SOURCES.md says where each comes from and what of
it is used).

What each is, and where its moment is (the clock is client/stand/DiamondBeatdown's, CrazyDiamondRules.BEAT_*):
  crazy_diamond_beatdown_glare    the stand glaring at whom it struck, both fists drawn back: a low rumble swelling and
                                  the heavy draw of its arms (played at BEAT_GLARE)
  crazy_diamond_beatdown_slam     the last blow driving them down into the ground: the weight of it, the boom under it,
                                  the thump in the body, the ground cracking and its stones crashing and pouring, the
                                  rumble dying away (played a tick before BEAT_FINAL: its blow 0.05 s in)
  crazy_diamond_beatdown_mend     the ground mended round them: its rubble gathering back (a pour played backwards),
                                  stone grinding on stone, and the clack and thunk as it closes into a rock with them in
                                  it (played at BEAT_FUSE: it closes 0.6 s in, at BEAT_FUSED)
  crazy_diamond_beatdown_crumble  the rock crumbling: its crack, its rubble pouring down, a stone falling after (played
                                  as it crumbles: its crack 0.04 s in)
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
    'crazy_diamond_beatdown_glare': dict(lufs=-20, length=1.2, layers=[
        L('3113', .95, 2.15, 0, -6, lp=260, fade_in=.35, fade_out=.45),                # a low rumble swelling (thunder, low-passed)
        L('0572', .95, 1.45, .4, -11, speed=.7, lp=3500, peak=True, fade_out=.12),     # the heavy draw of its arms (a whoosh, slowed)
        L('1022', 3.0, 3.4, .55, -20, lp=1800, fade_out=.15),                          # a pebble shifting under them
    ]),
    'crazy_diamond_beatdown_slam': dict(lufs=-13, length=1.25, squeeze=6, layers=[
        L('1808', 0, .3, .05, -2, lp=180, peak=True, fade_out=.15),                    # the boom under it
        L('1501', .171, .771, .05, -4, lp=2500, peak=True, fade_out=.2),               # its weight (a door slammed, low)
        L('0806', 1.05, 1.35, .05, -6, lp=3000, peak=True, fade_out=.1),               # the thump in the body
        L('1108', .15, .5, .06, -10, hp=800, peak=True, fade_out=.1),                  # the ground cracking (a hammer on concrete, high-passed)
        L('1022', 16.4, 17.6, .1, -6, peak=True, fade_out=.3),                         # its stones crashing
        L('1022', 1.45, 2.3, .28, -11, peak=True, fade_out=.25),                       # more of them
        L('1635', 1.62, 2.6, .36, -13, peak=True, fade_out=.45),                       # rubble pouring
        L('3113', 3.9, 5.0, .08, -9, lp=200, peak=True, fade_out=.7),                  # the rumble dying away
    ]),
    'crazy_diamond_beatdown_mend': dict(lufs=-15, length=1.0, layers=[
        L('1634', 6.35, 6.95, 0, -6, fade_in=.15, fade_out=.02),                       # its rubble gathering back (a pour played backwards)
        L('0580', 1.25, 1.55, .45, -11, lp=4000, peak=True, fade_in=.08, fade_out=.1),  # stone grinding on stone
        L('1022', 12.95, 13.3, .6, -4, peak=True, fade_out=.12),                       # the clack as it closes
        L('1022', 1.68, 1.95, .62, -9, peak=True, fade_out=.1),                        # another stone on stone
        L('1501', .171, .6, .61, -11, lp=600, peak=True, fade_out=.25),                # a deep thunk, shut
    ]),
    'crazy_diamond_beatdown_crumble': dict(lufs=-16, length=1.25, layers=[
        L('1108', .55, .75, .04, -12, hp=1500, peak=True, fade_out=.06),               # the crack
        L('1022', 11.4, 12.4, .05, -4, peak=True, fade_out=.3),                        # it breaking
        L('1635', 14.2, 15.4, .12, -6, peak=True, fade_out=.5),                        # its rubble pouring down
        L('1022', 4.45, 5.2, .38, -10, peak=True, fade_out=.25),                       # a stone falling after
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
