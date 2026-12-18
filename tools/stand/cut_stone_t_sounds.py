"""Stone Free's T, the severing thread (2.207.0): its sounds, from the screen recordings the user sent ("이 소리 하나만 써
... 이 소리는 실을 날릴때 나는 소리야", "이거는 적이 감기는 소리로", "절단 소리는 이걸로": each a screen recording with one sound
played once in it. Only its sound is read, never its picture; third_party/stone-free-t-sounds/SOURCES.md has where
the sounds are from).

usage: python3 -I tools/stand/cut_stone_t_sounds.py THROW_RECORDING.mp4 BIND_RECORDING.mp4 CUT_RECORDING.mp4 [OUT_DIR]

  stone_free_sever_throw  the thread thrown. Its recording is 1.26 s long, two channels (not the same: the sound is
                          louder on the left), digital silence but for one sound: from .538 s, at its loudest 40 ms
                          on (.579 s), 40 dB under that by .93 s and 60 dB under by .98 s.
  stone_free_sever_bind   the thread winding round whom it caught. Its recording is 3.2 s long, its two channels the
                          same, digital silence but for one sound: from 1.34 s, at its loudest 70 ms on (1.41 s), a
                          second, lower crest 80 ms after that, 45 dB under its loudest by 1.96 s and gone by 2.08 s.
  stone_free_sever_cut    the limb cut off. Its recording is 5.4 s long, its two channels the same, digital silence
                          but for one sound: from 1.56 s, a blow that is within 10 dB of its loudest 44 ms on and
                          stays there a quarter of a second (to 1.85 s), wet sounds after it that are 20 dB under by
                          2.45 s, a few more of them (the last at 3.55 s), 40 dB under from 3.85 s and gone by
                          4.76 s. All of it is kept (it is one sound, and the user sent it whole)
                          but the 30 ms before the blow's own rise: a rustle 25 to 65 dB under the blow, which
                          would put the blow most of a tick after the limb is off ("전부다 싱크 맞춰서 만들어야돼").
                          Its file begins LEAD before it first comes within BLOW of its loudest.

Each recording holds nothing but its sound, so each is cut from LEAD before its first sound (QUIET under its loudest;
the cut's: BLOW under) to REST past its last. Nothing of it is changed but its loudness: one channel (the two averaged: band by band the
throw's comes out 3 dB under its two channels' mean, the same in every band, so its colour is kept) at 48 kHz, 3 ms
faded in, its last TAIL faded out (it has died there), its peak put at PEAK_DB; how loud each is in the game is
client/stand/StoneSever's volumes. The script prints where it cut and how long after the file's start each sound is
at its loudest: the throw's is StoneSever.THROW_LEAD, which puts that moment on the thread leaving the fingers. It
also prints how long after the file's start each first comes within 10 dB of its loudest (the cut's blow: that long
after the limb is off, the sound being started as it comes off).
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
BLOW = -24.0
NAMES = ('stone_free_sever_throw', 'stone_free_sever_bind', 'stone_free_sever_cut')
# how far under its loudest each sound's first sample is taken to be
FROM = {'stone_free_sever_cut': BLOW}


def decode(path, channels=2):
    """The sound as one channel: its two averaged."""
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', str(path), '-vn', '-ac', str(channels), '-ar', str(RATE), '-f', 'f32le', '-'],
                         check=True, capture_output=True).stdout
    return np.frombuffer(raw, dtype=np.float32).reshape(-1, channels).astype(np.float64).mean(axis=1)


def write(x, path):
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(RATE), '-ac', '1', '-i', '-',
                    '-c:a', 'libvorbis', '-q:a', '7', str(path)], input=x.astype(np.float32).tobytes(), check=True)


def cut(x, begins=QUIET):
    """The recording's one sound: from LEAD before its first sample within begins of its loudest to REST past its last within QUIET, faded at both ends, its peak at PEAK_DB."""
    loud = np.abs(x) > np.abs(x).max() * 10 ** (QUIET / 20)
    first = max(0, int(np.argmax(np.abs(x) > np.abs(x).max() * 10 ** (begins / 20))) - int(LEAD * RATE))
    last = min(len(x), len(x) - int(np.argmax(loud[::-1])) + int(REST * RATE))
    y = x[first:last].copy()
    fi, fo = int(FADE_IN * RATE), int(TAIL * RATE)
    y[:fi] *= np.linspace(0, 1, fi, endpoint=False)
    y[-fo:] *= np.linspace(1, 0, fo) ** 2
    g = 10 ** (PEAK_DB / 20) / np.abs(y).max()
    return y * g, first, last, g


def loudest(y, window=.002):
    """Seconds into the sound of its loudest moment: the middle of its loudest stretch of that length."""
    w = int(window * RATE)
    c = np.cumsum(np.concatenate(([0.0], y ** 2)))
    return (int(np.argmax(c[w:] - c[:-w])) + w / 2) / RATE


def onset(y, under=-10.0):
    """Seconds into the sound of its first sample within that many dB of its loudest."""
    return int(np.argmax(np.abs(y) > np.abs(y).max() * 10 ** (under / 20))) / RATE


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
