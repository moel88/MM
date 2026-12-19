"""Stone Free's H, the Möbius strip (2.211.0): its sounds, from the screen recordings the user sent ("이 효과음은
방출할때", "이 효과음은 뫼비우스의 띠가 순환하는 소리 가까이 화면을 뫼비우스의 띠 쪽으로 대야 들림", "이 소리는 뫼비우스띠의 공격이
막히는 소리": each a screen recording with one sound played once in it. Only its sound is read, never its picture;
third_party/stone-free-h-sounds/SOURCES.md has where the sounds are from).

usage: python3 -I tools/stand/cut_stone_h_sounds.py RELEASE_RECORDING.mp4 CIRCULATE_RECORDING.mp4 BLOCK_RECORDING.mp4 [OUT_DIR]

  stone_free_mobius_release    the strip let go, flung out (방출). Its recording is 3.2 s long, two channels (much the
                               same), digital silence but for one sound: a rise from 1.24 s (60 dB under its loudest),
                               20 to 40 dB under it until 1.59 s, and a burst at 1.59 to 1.60 s (its loudest), within
                               10 dB of that to 2.07 s, 40 dB under by 2.66 s. It is let go the moment a blow comes
                               ("바로 방출, 터지는 곳부터"): its file begins LEAD before the burst (its first sample within
                               BURST of its loudest), the rise before it left out.
  stone_free_mobius_circulate  the strip's light going round it (순환), heard only with the camera near it. Its recording
                               is 10.6 s long, two channels partly against each other, digital silence but for one
                               sound: from 1.32 s, within 10 dB of its loudest from 1.58 s, a dip to 25 dB under at
                               6.4 to 6.7 s, 40 dB under by 9.64 s. All of it is kept; the game plays it again, the two
                               overlapping, while the strip holds longer than it lasts (client/stand/StoneMobiusSounds).
  stone_free_mobius_block      a blow stopped by the strip (막힘). Its recording is 2.6 s long, two channels, digital
                               silence but for one sound: from 0.40 s, within 10 dB of its loudest from 0.58 s (at it
                               about 0.85 s), 20 dB under by 1.69 s and gone by 2.48 s. All of it is kept, from where it
                               begins, played the moment the blow comes.

Each recording holds nothing but its sound, so each is cut from LEAD before its first sound (QUIET under its loudest;
the release's: BURST under) to REST past its last. Nothing of it is changed but its loudness: **both its channels are
kept** (averaged to one, the circulating sound would lose 5 to 6 dB of its bass, its two channels being partly against
each other: they are played as the stands' other sounds are, not placed in the world, so two channels play as they are),
at 48 kHz, 3 ms faded in, its last TAIL faded out (it has died there), its peak (of its louder channel) put at PEAK_DB;
how loud each is in the game is client/stand/StoneMobiusSounds' volumes. The script prints where it cut, how long each
is and how long after its file's start each is at its loudest and first within 10 dB of it.
This was worked out from the waveforms; the one who cut them could not listen to them.
"""
import subprocess
import sys
from pathlib import Path

import numpy as np

RATE = 48000
LEAD = .005
REST = .06
TAIL = .04
FADE_IN = .003
QUIET = -60.0
PEAK_DB = -1.0
BURST = -12.0
NAMES = ('stone_free_mobius_release', 'stone_free_mobius_circulate', 'stone_free_mobius_block')
# how far under its loudest each sound's first sample is taken to be
FROM = {'stone_free_mobius_release': BURST}


def decode(path):
    """The sound, its two channels (frames by 2)."""
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', str(path), '-vn', '-ac', '2', '-ar', str(RATE), '-f', 'f32le', '-'],
                         check=True, capture_output=True).stdout
    return np.frombuffer(raw, dtype=np.float32).reshape(-1, 2).astype(np.float64)


def write(x, path):
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(RATE), '-ac', '2', '-i', '-',
                    '-c:a', 'libvorbis', '-q:a', '7', str(path)], input=x.astype(np.float32).tobytes(), check=True)


def cut(x, begins=QUIET):
    """The recording's one sound: from LEAD before its first frame within begins of its loudest to REST past its last within QUIET, faded at both ends, its peak at PEAK_DB."""
    level = np.abs(x).max(axis=1)
    top = level.max()
    loud = level > top * 10 ** (QUIET / 20)
    first = max(0, int(np.argmax(level > top * 10 ** (begins / 20))) - int(LEAD * RATE))
    last = min(len(x), len(x) - int(np.argmax(loud[::-1])) + int(REST * RATE))
    y = x[first:last].copy()
    fi, fo = int(FADE_IN * RATE), int(TAIL * RATE)
    y[:fi] *= np.linspace(0, 1, fi, endpoint=False)[:, None]
    y[-fo:] *= (np.linspace(1, 0, fo) ** 2)[:, None]
    g = 10 ** (PEAK_DB / 20) / np.abs(y).max()
    return y * g, first, last, g


def loudest(y, window=.002):
    """Seconds into the sound of its loudest moment: the middle of its loudest stretch of that length (both channels)."""
    w = int(window * RATE)
    c = np.cumsum(np.concatenate(([0.0], (y ** 2).sum(axis=1))))
    return (int(np.argmax(c[w:] - c[:-w])) + w / 2) / RATE


def onset(y, under=-10.0):
    """Seconds into the sound of its first frame within that many dB of its loudest."""
    level = np.abs(y).max(axis=1)
    return int(np.argmax(level > level.max() * 10 ** (under / 20))) / RATE


def main():
    if len(sys.argv) < 4:
        sys.exit(__doc__)
    out = Path(sys.argv[4]) if len(sys.argv) > 4 else Path(__file__).resolve().parents[2] / 'src/main/resources/assets/celestialfall/sounds'
    out.mkdir(parents=True, exist_ok=True)
    for name, recording in zip(NAMES, sys.argv[1:4]):
        y, first, last, g = cut(decode(Path(recording)), FROM.get(name, QUIET))
        write(y, out / f'{name}.ogg')
        print(f'{name}.ogg: {len(y) / RATE:.3f} s, the recording from {first / RATE:.3f} s to {last / RATE:.3f} s, gain {20 * np.log10(g):+.2f} dB, '
              f'peak {20 * np.log10(np.abs(y).max()):.1f} dB, loudest {loudest(y):.3f} s in, within 10 dB of it from {onset(y):.3f} s in')


if __name__ == '__main__':
    main()
