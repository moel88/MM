"""Crazy Diamond's Y, the restoration mode (2.172.0): the sound of its switch, from the screen recording the user sent
("저 효과음은 모드 전환할때 나오는 효과음": YouTube's "Crazy Diamond Sound Effects (JJBA)" at 0:29 of 0:33, its last
sound, captioned "HEAL").

usage: python3 -I tools/stand/cut_diamond_mode.py RECORDING.mp4 [OUT_DIR]

The recording starts on the tail of the video's sound before it (stereo, under 2 kHz, cut off hard by the video's own
edit with a click) and some 30 ms of digital silence after that; the "HEAL" sound starts there (a faint lead-in, its
burst some 35 ms on: noise to 10 kHz over a low hum, falling whistles, a widening shimmer) and is still at its full
loudness as the recording ends, a second later (the video goes on three seconds more: what is missing of it is not
here). So it is cut from LEAD before the end of the last stretch of silence (QUIET under its loudest, at least GAP
long) to the recording's end, the last TAIL faded out.

Nothing else is changed but its loudness: mono (the two channels averaged) at 48 kHz, 3 ms faded in, put at LOUDNESS
(a switch heard by everyone near, between the heal sounds' -18 and the punches' -13), its peak kept under PEAK_DB.
"""
import json
import subprocess
import sys
from pathlib import Path

import numpy as np

RATE = 48000
LEAD = .005
TAIL = .3
FADE_IN = .003
QUIET = -60.0
GAP = .02
LOUDNESS = -16.0
PEAK_DB = -1.0
NAME = 'crazy_diamond_mode'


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


def start(x):
    """Where the sound starts: the end of the last stretch of silence (GAP long, QUIET under the loudest) before its loudest part."""
    ms = RATE // 1000
    n = len(x) // ms
    env = np.sqrt((x[:n * ms].reshape(n, ms) ** 2).mean(axis=1)) + 1e-12
    db = 20 * np.log10(env / np.abs(x).max())
    loudest = int(np.argmax(env))
    quiet = db < QUIET
    end = -1
    run = 0
    for i in range(loudest):
        run = run + 1 if quiet[i] else 0
        if run * ms >= GAP * RATE and (i + 1 >= n or not quiet[i + 1]):
            end = i + 1
    if end < 0:
        sys.exit('no silence before the sound')
    return max(0, end * ms - int(LEAD * RATE))


def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    out = Path(sys.argv[2]) if len(sys.argv) > 2 else Path(__file__).resolve().parents[2] / 'src/main/resources/assets/celestialfall/sounds'
    x = decode(Path(sys.argv[1]))
    first = start(x)
    x = x[first:].copy()
    fi, fo = int(FADE_IN * RATE), int(TAIL * RATE)
    x[:fi] *= np.linspace(0, 1, fi, endpoint=False)
    x[-fo:] *= np.linspace(1, 0, fo) ** 2
    g = 10 ** ((LOUDNESS - loudness(x)) / 20)
    g = min(g, 10 ** (PEAK_DB / 20) / np.abs(x).max())
    y = x * g
    out.mkdir(parents=True, exist_ok=True)
    write(y, out / f'{NAME}.ogg')
    print(f'{NAME}.ogg: {len(y) / RATE:.3f} s from {first / RATE:.3f} s of the recording, gain {20 * np.log10(g):+.2f} dB, '
          f'{loudness(y):.1f} LUFS, peak {20 * np.log10(np.abs(y).max()):.1f} dB')


if __name__ == '__main__':
    main()
