"""Stone Free's rush (E, 2.199.0): its sound, from the recording the user sent with the request ("러쉬부터 만들자":
rush_continuous.ogg, a recording of a rush's blows).

usage: python3 -I tools/stand/cut_stone_rush.py RECORDING.ogg [OUT_DIR]

The recording is one channel at 48 kHz, 5.58 s long: blows from its very start (the first 1.7 ms in), some ten a second
(46 of them in its first 4.7 s, the middle gap between two .100 s), running on evenly until about 4.80 s, then a tail
that has died away (60 dB under its loudest) by 5.54 s. It reads as one whole rush with its own ending, not a loop. It is
played as the rush starts (client/stand/StandRush, a tick in) and the rush is as long as its steady part
(StoneFreeRules: 96 ticks), so held to its end the tail rings out past it, and let go it fades (StandRush).

Nothing of it is changed but its loudness: one channel at 48 kHz, cut from LEAD before its first sound (60 dB under its
loudest) to its end, 3 ms faded in, its last TAIL faded out (it has all but died there), put as near LOUDNESS (the other
stands' rushes', -13 LUFS) as its peak allows under PEAK_DB (as recorded: -15.7 LUFS with its peak at -3.1 dB, so it
comes out a little under -13). This was worked out from its waveform; the one who cut it could not listen to it.
"""
import json
import subprocess
import sys
from pathlib import Path

import numpy as np

RATE = 48000
LEAD = .005
TAIL = .04
FADE_IN = .003
LOUDNESS = -13.0
PEAK_DB = -1.0
NAME = 'stone_free_rush'


def decode(path, channels=2):
    """The sound as one channel: its channels averaged."""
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
    x = decode(Path(sys.argv[1]), 1)
    loud = np.abs(x) > np.abs(x).max() * 10 ** (-60 / 20)
    first = max(0, int(np.argmax(loud)) - int(LEAD * RATE))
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
