"""Stone Free's T (the thread that binds and severs): its sounds, laid together from recordings (2.206.0).

usage: python3 -I tools/stand/make_stone_t_sounds.py RECORDINGS_DIR [OUT_DIR] [NAME ...]

After seeing 2.205.0, whose T borrowed the mod's own sounds, the user asked: "소리는 너가 새로 만들어 걍 어디서 다운로드
받아서". So these are new, and nothing here is synthesized: every sound is cut from real recordings, all public domain
(CC0, BigSoundBank's: Joseph Sardin), and laid together as Gold Experience's and Crazy Diamond's are: this tool uses
tools/stand/make_gold_sounds.py's cutting, filtering, laying and loudness (read there). RECORDINGS_DIR holds them as
downloaded (bsb_<number>.wav, from https://bigsoundbank.com/UPLOAD/bwf-en/<number>.wav); they are not in the
repository (third_party/stone-free-t-sounds/SOURCES.md says where each comes from and what of it is used).

What each is, and where its moment is (the clocks are client/stand/StoneSever's):
  stone_free_sever_throw   the thread whipped out of the stand's fingers: the string's snap off the hand, a thin quick
                           swish, the hiss of a line running out through the air (played 0.04 s before the thread
                           leaves the hand: its snap 0.04 s in)
  stone_free_sever_bind    the thread landing on the one in its way and winding round them: its lash, the line running
                           round, a rope's creaks as the coils bite, the creak rising as the noose is drawn tight (played
                           as the server's word of the catch comes; the cut is a second after: its tightest 0.9 s in)
  stone_free_sever_cut     the limb coming off: the taut thread's thin ring as it is drawn through, a blade through
                           something soft, a snap, flesh parting wetly, the spatter after (played as the server's word of
                           the cut comes: its cut at the start)
  stone_free_sever_bleed   a second of bleeding: a small wet spurt and the drops falling after it (played each second
                           the stump bleeds; quiet)
  stone_free_sever_return  the severed part back where it was, all at once ("뿅"): a pop whose pitch jumps up, a second
                           higher one right on it, a cork's small body under them (played as the part is back)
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
    'stone_free_sever_throw': dict(lufs=-17, length=.4, layers=[
        L('0549', .128, .17, .04, -7, peak=True, fade_out=.02),                      # the string's snap off the fingers (a bow let go)
        L('0572', 6.535, 6.64, .048, -3, speed=1.55, hp=450, peak=True),             # a thin quick swish (a blade through the air, faster)
        L('1104', .37, .76, .05, -8, speed=1.25, hp=3000, fade_in=.03, fade_out=.18),  # the thread hissing out through the air
        L('1819', .42, .80, .06, -9, speed=2.2, hp=700, fade_in=.02, fade_out=.08),  # the line running out (a rope slipping, much faster)
    ]),
    'stone_free_sever_bind': dict(lufs=-17, length=1.1, layers=[
        L('2950', .183, .26, .012, -5, lp=6000, peak=True, fade_out=.03),            # the lash as it lands on them (a whip's crack, softened)
        L('1820', .22, .80, .02, -9, speed=1.7, hp=600, fade_in=.02, fade_out=.1),   # the line running round them
        L('3420', .175, .705, .10, -7, fade_in=.02, fade_out=.1),                    # a rope's creak as the coils bite
        L('3423', .095, .97, .30, -10, speed=1.25, fade_in=.03, fade_out=.1),        # creaking on, higher
        L('3421', .10, 1.12, .17, -3, fade_in=.05, fade_out=.06),                    # the creak rising as the noose is drawn tight (its loudest .9 s in)
        L('3424', .095, .155, .96, -8, peak=True),                                   # tight
    ]),
    'stone_free_sever_cut': dict(release=.02, squeeze=10, lufs=-13.5, length=.7, layers=[
        L('2578', .33, .505, .03, -4, speed=1.2, hp=2000, peak=True, fade_out=.04),  # the taut thread's thin ring as it is drawn through
        L('0127', .07, .33, .0, -3, hp=180, fade_out=.08),                           # a blade through something soft
        L('1408', .245, .32, .03, -6, peak=True, fade_out=.03),                      # a snap
        L('2599', .44, .80, .02, -2, fade_in=.01, fade_out=.15),                     # flesh parting wetly
        L('0334', .55, 1.05, .04, -9, lp=3000, fade_in=.02, fade_out=.25),           # the wet body of it
        L('2586', .78, .95, .22, -7, fade_in=.01, fade_out=.06),                     # a squelch after
        L('2591', .38, .52, .36, -8, fade_in=.01, fade_out=.06),                     # the spatter coming down
    ]),
    'stone_free_sever_bleed': dict(lufs=-21, length=.5, layers=[
        L('2598', 1.13, 1.24, .0, -2, fade_in=.005, fade_out=.04),                   # a small wet spurt
        L('2585', 1.137, 1.19, .07, -6, fade_out=.02),                               # wetly
        L('1384', .16, .21, .13, -7, speed=.8, peak=True, fade_out=.02),             # a drop falling (a water drop, lower: thicker)
        L('1384', 4.455, 4.505, .26, -9, speed=.7, peak=True, fade_out=.02),         # another
        L('1387', .29, .315, .38, -12, speed=.75, peak=True, fade_out=.01),          # and a last small one
    ]),
    'stone_free_sever_return': dict(lufs=-16, length=.25, layers=[
        L('1074', 1.515, 1.56, .012, -3, peak=True, fade_out=.02),                   # a pop, its pitch jumping up (a bubble burst, made with the mouth)
        L('1074', 4.33, 4.375, .05, -3, speed=1.5, peak=True, fade_out=.015),        # a second one right on it, higher
        L('0211', 1.40, 1.46, .012, -8, speed=1.6, peak=True, fade_out=.03),         # a cork's small body under them
        L('1038', 3.572, 3.61, .012, -10, speed=1.3, peak=True, fade_out=.015),      # the click of it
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
