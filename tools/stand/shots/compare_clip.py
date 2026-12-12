"""Puts frames of a reference clip beside the game's frames of the same moments, one row a moment.

    python3 -I tools/stand/shots/compare_clip.py CLIP_FRAMES PTS GAME_FRAMES START_TICK OUT.png TIMES [WIDTH] [LEAD]

CLIP_FRAMES  a folder of the clip's frames in order (ffmpeg -i clip.mp4 -vsync 0 dir/%05d.png)
PTS          a text file of each of those frames' times in seconds, in the same order
             (ffprobe -select_streams v -show_entries frame=pts_time -of csv=p=0 clip.mp4)
GAME_FRAMES  a folder of the shooting tool's frames (NNNNN_TICKS.png: TICKS the entry's age in ticks)
START_TICK   the entry's tick the skill's clock starts at (for a beatdown, its opening punch: the log's
             'diamond G at T (...): AGE' gives T-20*AGE)
TIMES        the clip's seconds to show, comma-separated
WIDTH        each frame's width in the sheet (default 480)
LEAD         the skill's seconds before the clip's first frame (default 0.8: a beatdown's clip starts where
             its opening punch lands)

Each row: the clip's frame nearest to the time, and the game's frame nearest to the same moment, labelled with
their own times. Not a game picture: for looking only, never sent as a result.
"""
import os
import re
import sys

from PIL import Image, ImageDraw


def main(argv):
    if len(argv) < 7:
        print(__doc__)
        return 2
    clip, pts, game, start, out = argv[1], argv[2], argv[3], float(argv[4]), argv[5]
    times = [float(x) for x in argv[6].split(',')]
    width = int(argv[7]) if len(argv) > 7 else 480
    lead = float(argv[8]) if len(argv) > 8 else .8
    names = sorted(n for n in os.listdir(clip) if n.endswith('.png'))
    clocks = [float(x) for x in open(pts).read().split()]
    if len(clocks) < len(names):
        raise SystemExit('fewer times (%d) than frames (%d)' % (len(clocks), len(names)))
    frames = []
    for n in os.listdir(game):
        m = re.search(r'_(\d+(?:\.\d+)?)\.png$', n)
        if m:
            frames.append((float(m.group(1)), os.path.join(game, n)))
    if not frames:
        raise SystemExit('no game frames in ' + game)
    height = int(width * 540 / 960)
    sheet = Image.new('RGB', (2 * width, len(times) * height), 'black')
    draw = ImageDraw.Draw(sheet)
    for row, tau in enumerate(times):
        i = min(range(len(names)), key=lambda j: abs(clocks[j] - tau))
        a = Image.open(os.path.join(clip, names[i])).convert('RGB').resize((width, height))
        want = start + 20 * (lead + tau)
        at, path = min(frames, key=lambda f: abs(f[0] - want))
        b = Image.open(path).convert('RGB').resize((width, height))
        sheet.paste(a, (0, row * height))
        sheet.paste(b, (width, row * height))
        for x, text in ((0, 'clip %.2fs' % clocks[i]), (width, 'game %.2fs' % ((at - start) / 20 - lead))):
            draw.rectangle([x, row * height, x + 170, row * height + 16], fill='black')
            draw.text((x + 2, row * height + 2), text, fill='yellow')
    sheet.save(out)
    print(out, sheet.size)
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv))
