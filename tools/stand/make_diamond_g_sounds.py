"""Crazy Diamond's G (the beatdown): the rock's crumbling, from real recordings (2.176.0).

usage: python3 -I tools/stand/make_diamond_g_sounds.py RECORDINGS_DIR [OUT_DIR] [NAME ...]

Asked for the beatdown ("도라라라 소리나 비트다운 소리는 너가 알아서 다운받고"), its voice was the user's own and what
was laid round it cut from downloaded real recordings. (2.177.0) The cutscene now plays the user's clip's own sound
(tools/stand/cut_diamond_beatdown.py: "영상 소리, 대사 끝만 빼고"); the glare, the slam and the mending made here are
gone. What is left is the rock's crumbling after the cutscene, from recordings all public domain (CC0, BigSoundBank's:
Joseph Sardin), as Gold Experience's T and H and Crazy Diamond's T are: nothing synthesized, this tool uses
tools/stand/make_gold_sounds.py's cutting, filtering, laying and loudness. RECORDINGS_DIR holds them as downloaded
(bsb_<number>.wav, from https://bigsoundbank.com/UPLOAD/bwf-en/<number>.wav); they are not in the repository
(third_party/crazy-diamond-g-sounds/SOURCES.md says where each comes from and what of it is used).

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
