"""Crazy Diamond's R, the blow that comes back (2.171.0): its sound, from the video the user sent ("효과음은 이거임": a
still of the stand with the caption "Dorara (SFX)", the sound its whole matter).

usage: python3 -I tools/stand/cut_dora_punch.py VIDEO.mp4 [OUT_DIR]

The sound is the stand's shout, "do-RA!", with the blow in it: digital silence until about 0.49 s of the video, the first
syllable, then at the second the blow (a crack across the whole band, its low end a heavy thud, about 0.35 s after the
sound starts), the voice held on over it and dying away; the video ends while it is still some 50 dB under its loudest.
It is cut so that the blow's crack comes IMPACT_AT into the file (the recording's own silence before it), and the client
plays it on the tick that puts that crack on the frame the fist lands (client/stand/DiamondPunch.SOUND_AT): found as
the first moment past the first syllable where the sound's high end (its first difference) is over a third of its
loudest. The last TAIL is faded out (the ring goes on past the screen recording's end).

Nothing else is changed but its loudness: mono (the two channels averaged) at 48 kHz, 3 ms faded in, put at LOUDNESS (the
loudness of Star Platinum's heavy punch's voice and Gold Experience's overdrive's shout, -10.9 LUFS: the stands' R shouts
as loud as each other), its peak kept under PEAK_DB.
"""
import json
import subprocess
import sys
from pathlib import Path

import numpy as np

RATE = 48000
IMPACT_AT = .4
TAIL = .3
FADE_IN = .003
LOUDNESS = -10.9
PEAK_DB = -1.0
NAME = 'crazy_diamond_punch'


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


def impact(x):
    """The blow's crack: past the first syllable (from .2 s to .55 s after the sound starts), the first moment its high end
    is over a third of its loudest there. Returns (first sound, the crack) in samples."""
    loud = np.abs(x) > np.abs(x).max() * 10 ** (-60 / 20)
    first = int(np.argmax(loud))
    hp = np.abs(np.diff(x, prepend=x[0]))
    a, b = first + int(.2 * RATE), first + int(.55 * RATE)
    window = hp[a:b]
    return first, a + int(np.argmax(window > window.max() / 3))


def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    out = Path(sys.argv[2]) if len(sys.argv) > 2 else Path(__file__).resolve().parents[2] / 'src/main/resources/assets/celestialfall/sounds'
    x = decode(Path(sys.argv[1]))
    first, crack = impact(x)
    start = crack - int(IMPACT_AT * RATE)
    if start < 0:
        x = np.concatenate([np.zeros(-start), x])
        start = 0
    x = x[start:].copy()
    fi, fo = int(FADE_IN * RATE), int(TAIL * RATE)
    x[:fi] *= np.linspace(0, 1, fi, endpoint=False)
    x[-fo:] *= np.linspace(1, 0, fo) ** 2
    g = 10 ** ((LOUDNESS - loudness(x)) / 20)
    g = min(g, 10 ** (PEAK_DB / 20) / np.abs(x).max())
    y = x * g
    out.mkdir(parents=True, exist_ok=True)
    write(y, out / f'{NAME}.ogg')
    print(f'{NAME}.ogg: {len(y) / RATE:.3f} s from {(crack / RATE) - IMPACT_AT:.3f} s of the video (its sound from {first / RATE:.3f} s, '
          f'the blow at {crack / RATE:.3f} s, {IMPACT_AT:.2f} s into the file), gain {20 * np.log10(g):+.2f} dB, '
          f'{loudness(y):.1f} LUFS, peak {20 * np.log10(np.abs(y).max()):.1f} dB')


if __name__ == '__main__':
    main()
