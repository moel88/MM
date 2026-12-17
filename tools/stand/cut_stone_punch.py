"""Stone Free's strong punch on a string (R, 2.200.0): its sound, from the recording the user sent with the request
("이번에는 R스킬 강펀치 ...": ora_strike.ogg).

usage: python3 -I tools/stand/cut_stone_punch.py RECORDING.ogg [OUT_DIR]

The recording is one channel at 48 kHz, 1.724 s long: sound from its very start (1.4 ms in), loud at once and held for
about .4 s, a second, lower part from there to about .76 s, then dying away (60 dB under its loudest by 1.21 s) into
digital silence from 1.56 s. It is played the moment R is pressed (asked and answered: "6 누르자마자 틀기";
client/stand/StonePunch.SOUND, at 0 s of the punch's clock), so nothing in it is lined up with the blow's landing.

Nothing of it is changed but its loudness: one channel at 48 kHz, cut from LEAD before its first sound (60 dB under its
loudest) to REST past its last, 3 ms faded in, its last TAIL faded out (it has died there), put as near LOUDNESS (the
other stands' R shouts', -10.9 LUFS) as its peak allows under PEAK_DB (as recorded: -15.7 LUFS with its peak at -2.4 dB,
so it comes out near -14, quieter than the others' by some 3 dB: making it as loud would mean squashing its peaks, which
would change the sound itself). This was worked out from its waveform; the one who cut it could not listen to it.
"""
import json
import subprocess
import sys
from pathlib import Path

import numpy as np

RATE = 48000
LEAD = .005
REST = .06
TAIL = .04
FADE_IN = .003
LOUDNESS = -10.9
PEAK_DB = -1.0
NAME = 'stone_free_punch'


def decode(path, channels=1):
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
    x = decode(Path(sys.argv[1]))
    loud = np.abs(x) > np.abs(x).max() * 10 ** (-60 / 20)
    first = max(0, int(np.argmax(loud)) - int(LEAD * RATE))
    last = min(len(x), len(x) - int(np.argmax(loud[::-1])) + int(REST * RATE))
    x = x[first:last].copy()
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
