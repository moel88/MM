"""Crazy Diamond's beatdown (G, 2.177.0): its cutscene's sound, from the clip the user sent ("이걸로 만들어줘 배경도
저거랑 똑같이 타격감을 잘 만들어줘야해": the scene of the anime where the stand beats Angelo into a rock, 8.4 s).

usage: python3 -I tools/stand/cut_diamond_beatdown.py CLIP.mp4 [OUT_DIR]

Asked and answered: the sound is "영상 소리, 대사 끝만 빼고", the clip's sound without the end of the line it begins
with. That line ("...네놈이 죽인 사람들을 말이야!") ends in the clip's first 0.9 s (its voice falls away by 0.62 s, a
breath or two after it to 0.85 s); the cut is from START, faded in over FADE_IN, to the clip's end: the scene's music
under it all, the rush's first blow at 1.6 s, "dora ra ra ..." from 1.68 s to 6.3 s, the rising tone of the white light
to 7.8 s, the boom as the rock closes at 7.9 s, and its ring, which the screen recording cuts off at 8.4 s (its last
TAIL faded out). It is played SCENE ticks into the beatdown (client/stand/DiamondBeatdown: the cutscene begins with the
opening punch, 0 s of the clip, so START is that many ticks in), every moment of the cutscene on the clip's
(CrazyDiamondRules.BEAT_*: the clip's tau seconds are BEAT_CUT + 20 tau ticks).

Nothing else is changed but its loudness: mono (the two channels averaged) at 48 kHz, put at LOUDNESS (the stand's
rush's, tools/stand/cut_dora.py), its peak kept under PEAK_DB.
"""
import json
import subprocess
import sys
from pathlib import Path

import numpy as np

RATE = 48000
START = .9
FADE_IN = .1
TAIL = .3
LOUDNESS = -13.0
PEAK_DB = -1.0
NAME = 'crazy_diamond_beatdown'


def decode(path, channels=2):
    """The sound as one channel: its two averaged."""
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', str(path), '-vn', '-ac', str(channels), '-ar', str(RATE), '-f', 'f32le', '-'],
                         check=True, capture_output=True).stdout
    return np.frombuffer(raw, dtype=np.float32).reshape(-1, channels).astype(np.float64).mean(axis=1)


def loudness(x):
    """Its integrated loudness (LUFS), as ffmpeg's EBU R128 meter measures it."""
    out = subprocess.run(['ffmpeg', '-hide_banner', '-f', 'f32le', '-ar', str(RATE), '-ac', '1', '-i', '-', '-af', 'loudnorm=print_format=json', '-f', 'null', '-'],
                         input=x.astype(np.float32).tobytes(), capture_output=True, check=True).stderr.decode()
    return float(json.loads(out[out.rindex('{'):out.rindex('}') + 1])['input_i'])


def write(x, path):
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(RATE), '-ac', '1', '-i', '-',
                    '-c:a', 'libvorbis', '-q:a', '7', str(path)], input=x.astype(np.float32).tobytes(), check=True)


def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    out = Path(sys.argv[2]) if len(sys.argv) > 2 else Path(__file__).resolve().parents[2] / 'src/main/resources/assets/celestialfall/sounds'
    x = decode(Path(sys.argv[1]))[int(round(START * RATE)):].copy()
    fi, fo = int(FADE_IN * RATE), int(TAIL * RATE)
    # an even fade in (sine), and the ring's last part out
    x[:fi] *= np.sin(np.linspace(0, np.pi / 2, fi, endpoint=False)) ** 2
    x[-fo:] *= np.linspace(1, 0, fo) ** 2
    g = 10 ** ((LOUDNESS - loudness(x)) / 20)
    g = min(g, 10 ** (PEAK_DB / 20) / np.abs(x).max())
    y = x * g
    out.mkdir(parents=True, exist_ok=True)
    write(y, out / f'{NAME}.ogg')
    print(f'{NAME}.ogg: {len(y) / RATE:.3f} s from {START:.3f} s of the clip, gain {20 * np.log10(g):+.2f} dB, '
          f'{loudness(y):.1f} LUFS, peak {20 * np.log10(np.abs(y).max()):.1f} dB')


if __name__ == '__main__':
    main()
