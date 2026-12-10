"""Crazy Diamond's T (the blood and the glass): its sounds, laid together from recordings (2.173.0).

usage: python3 -I tools/stand/make_diamond_t_sounds.py RECORDINGS_DIR [OUT_DIR] [NAME ...]

Asked how the sounds should be made, the user chose "다운로드한 실제 녹음으로": so nothing here is synthesized. Every
sound is cut from real recordings, all public domain (CC0, BigSoundBank's: Joseph Sardin), and laid together as Gold
Experience's T and H are: this tool uses tools/stand/make_gold_sounds.py's cutting, filtering, laying and loudness
(read there). RECORDINGS_DIR holds them as downloaded (bsb_<number>.wav, from
https://bigsoundbank.com/UPLOAD/bwf-en/<number>.wav); they are not in the repository
(third_party/crazy-diamond-t-sounds/SOURCES.md says where each comes from and what of it is used).

What each is, and where its moment is (the clocks are client/stand/DiamondBlood's: the splash's and the bottle's):
  crazy_diamond_blood_flick   the user's arm flicking blood off it: a quick swish of the arm, the wet spray leaving the
                              hand (played 0.1 s into the splash: its snap 0.07 s in, as the blood leaves at 0.17 s;
                              and again, softer and a little higher, as the blood is flicked over the shards)
  crazy_diamond_blood_splat   the blood landing on whom it strikes: a wet splash on a body, a squelch (played as the
                              server's word of the hit comes: its splash at the start)
  crazy_diamond_blood_patter  the spray that missed landing on the ground: small wet splatters (played 0.4 s in)
  crazy_diamond_bottle_out    the glass bottle taken out of the coat: its clink, the little rush as it is tossed up
                              (played 0.08 s into the bottle: the clink as it comes out at 0.2 s, the rush at 0.3 s;
                              the game's own cloth sound plays with it as the hand goes into the coat)
  crazy_diamond_bottle_smash  the stand's fist smashing the bottle in the air: the knock of the fist, the glass bursting,
                              the shatter, the shards' sparkle and rush as they fly out round the user (played 0.02 s
                              before the blow: its crack 0.02 s in)
  crazy_diamond_shard_throw   a shard sent at its target: a blade's ring, the rush of it, a glassy ting (played as the
                              server's word of the throw comes)
  crazy_diamond_shard_hit     a shard driven into a body: a sharp knock, a wet stab, a crunch of glass, the thump in the
                              body (played as the shard is drawn landing: its knock at the start)
  crazy_diamond_shard_break   a shard breaking on a guard or a wall: a small glass break, a pop and its sparkle, a ting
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
    # ---- the splash
    'crazy_diamond_blood_flick': dict(lufs=-17, length=.36, layers=[
        L('0128', .05, .30, .062, -4, speed=1.4, hp=300, peak=True, fade_out=.05),   # the arm's quick swish, its loudest at the snap
        L('1530', .11, .21, .06, -5, hp=900, fade_out=.05),                          # the wet spray leaving the hand (its splash .01 s in)
        L('2594', .09, .20, .058, -9, fade_out=.04),                                 # wetly
        L('1533', .135, .30, .072, -13, hp=1200, fade_out=.06),                      # the spray's top, a splash high-passed
    ]),
    'crazy_diamond_blood_splat': dict(lufs=-14, length=.5, layers=[
        L('1530', .225, .42, 0, -2, hp=250, fade_out=.1),                            # a wet splash on a body (its splash .015 s in)
        L('2593', .49, .62, .004, -5, fade_out=.06),                                 # a wet crack
        L('0495', 7.94, 8.15, 0, -6, hp=200, fade_out=.08),                          # a squelch, mud's
        L('0597', 2.035, 2.15, 0, -11, hp=700),                                      # the touch of it: a slap, high-passed and low
    ]),
    'crazy_diamond_blood_patter': dict(lufs=-21, length=.56, layers=[
        L('2596', .36, .80, 0, -3, hp=600, fade_in=.01, fade_out=.1),                # small wet splatters one after another
        L('1534', .26, .45, .035, -8, hp=500, fade_out=.08),                         # a splash among them
        L('1530', .11, .20, .12, -10, speed=1.6, hp=900, fade_out=.03),              # a smaller one
        L('1534', .02, .14, .22, -13, speed=1.4, hp=700, fade_out=.04),              # and another, further off
    ]),
    # ---- the bottle
    'crazy_diamond_bottle_out': dict(lufs=-20, length=.42, layers=[
        L('0487', .12, .24, .10, -3, fade_out=.06),                                  # the bottle's clink as it comes out (.12 s in)
        L('1802', .05, .37, .23, -10, speed=1.7, hp=400, peak=True),                 # the little rush as it is tossed up
    ]),
    'crazy_diamond_bottle_smash': dict(release=.02, squeeze=10, lufs=-12, length=.9, layers=[
        L('2460', .065, .35, .02, -4, peak=True, fade_out=.1),                       # the knock of the fist on it
        L('0806', 1.10, 1.20, .022, -7, lp=2500, peak=True, fade_out=.05),           # its weight
        L('0387', .03, .50, .022, -2, hp=200, peak=True, fade_out=.2),               # the glass bursting
        L('1591', .07, .66, .03, -3, peak=True, fade_out=.25),                       # the shatter
        L('0148', .53, 1.25, .025, -9, peak=True, fade_out=.4),                      # its bright sparkle, crunching on
        L('1122', .11, .40, .05, -11, peak=True, fade_out=.12),                      # shards cracking as they fly
        L('1797', .15, .50, .2, -14, speed=1.2, hp=300, peak=True),                  # their rush out round the user
    ]),
    # ---- the shards
    'crazy_diamond_shard_throw': dict(lufs=-16, length=.45, layers=[
        L('2574', .16, .36, .05, -5, speed=1.25, hp=1500, peak=True, fade_out=.05),  # a blade's ring
        L('1802', .05, .37, .08, -6, speed=1.5, hp=300, peak=True),                  # the rush of it
        L('1335', .07, .45, 0, -12, speed=1.3, fade_out=.2),                         # a glassy ting
    ]),
    'crazy_diamond_shard_hit': dict(release=.012, squeeze=10, lufs=-14, length=.4, layers=[
        L('2467', .07, .25, .005, -9, hp=200, peak=True, fade_out=.08),              # a sharp knock
        L('2593', .13, .25, .006, -4, peak=True, fade_out=.06),                      # a wet stab
        L('1122', .11, .25, .004, -6, peak=True, fade_out=.08),                      # the glass crunching as it bites
        L('0806', 1.10, 1.20, .01, -3, lp=2500, peak=True, fade_out=.05),            # the thump in the body
        L('2594', .17, .30, .05, -12, fade_out=.06),                                 # wetly after
    ]),
    'crazy_diamond_shard_break': dict(release=.012, squeeze=11, lufs=-15, length=.55, layers=[
        L('1121', .09, .50, .004, -2, peak=True, fade_out=.2),                       # a small glass break
        L('2039', 0, .30, .006, -9, peak=True, fade_out=.15),                        # a pop and its sparkle
        L('1335', .085, .45, .01, -13, speed=1.4, fade_out=.2),                      # a ting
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
