"""Crazy Diamond's rush (E, 2.170.0): its sound, from the video the user sent ("E스킬 러쉬부터 만들어줘": a still of the
stand with the caption "Dorararara 2 (SFX)", the sound its whole matter).

usage: python3 -I tools/stand/cut_dora.py VIDEO.mp4 [OUT_DIR]

The sound is the stand's voice, "dora ra ra ra ...", with the blows of its fists in it (noise across the whole band, the
syllables some nine a second), from about 1.02 s of the video (digital silence before it) to a long last shout that ends
about 4.05 s after it starts, a last thud and its ring dying away; the video ends while that ring is still some 43 dB
under its loudest. It is played as the rush starts (client/stand/StandRush, a tick in), so it is cut where it starts:
from LEAD before its first sound (60 dB under its loudest) to the video's end, the last TAIL faded out (the ring goes on
past the screen recording's end). The rush is as long as it (CrazyDiamondRules: its last blow 4.05 s in).

Nothing else is changed but its loudness: mono (the two channels averaged) at 48 kHz, 3 ms faded in, put at LOUDNESS (the
loudness of Gold Experience's muda rush, -13 LUFS: as recorded it is 4.5 dB louder than that one would be at its peak
1 dB under full scale), its peak kept under PEAK_DB.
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
LOUDNESS = -13.0
PEAK_DB = -1.0
NAME = 'crazy_diamond_dora'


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
    x = decode(Path(sys.argv[1]))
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
    print(f'{NAME}.ogg: {len(y) / RATE:.3f} s from {first / RATE:.3f} s of the video, gain {20 * np.log10(g):+.2f} dB, '
          f'{loudness(y):.1f} LUFS, peak {20 * np.log10(np.abs(y).max()):.1f} dB')


if __name__ == '__main__':
    main()
