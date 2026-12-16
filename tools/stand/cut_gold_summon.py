"""Gold Experience called out (Q, 2.188.0): its call, from the screen recording the user sent (a YouTube video's part
captioned "Stand Summon (VOICED)" over a picture of Gold Experience; sent with no words, right after asking "Q활성화
소리도 아예 없는거야?" and being told a call would be added from a recording).

usage: python3 -I tools/stand/cut_gold_summon.py RECORDING.mp4 [OUT_DIR]

The recording starts with some 0.6 s of silence; the call is whole in it (about 2 s, dying away into silence before
the recording ends). So it is cut as Star Platinum's call is (tools/stand/cut_summon.py): from LEAD before its first
sound to TAIL after its last (each 60 dB under its loudest), the TAIL faded out.

Nothing else is changed: mono (the two channels averaged) at 48 kHz, 3 ms faded in, its loudest sample put 1 dB under
full scale, as Star Platinum's and Crazy Diamond's calls are. The sound of it going back is Star Platinum's own
(star_platinum_dismiss.ogg: the user's answer "넣기"), so there is no second file.
"""
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from cut_diamond_mode import RATE, FADE_IN, PEAK_DB, decode, write  # noqa: E402

NAME = 'gold_experience_summon'
# kept before the call's start and after its end (seconds); the end's stretch is faded out
LEAD = .005
TAIL = .03
FLOOR_DB = -60.0


def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    out = Path(sys.argv[2]) if len(sys.argv) > 2 else Path(__file__).resolve().parents[2] / 'src/main/resources/assets/celestialfall/sounds'
    x = decode(Path(sys.argv[1]))
    loud = np.abs(x) > np.abs(x).max() * 10 ** (FLOOR_DB / 20)
    first = max(0, int(np.argmax(loud)) - int(LEAD * RATE))
    last = min(len(x), len(x) - int(np.argmax(loud[::-1])) + int(TAIL * RATE))
    x = x[first:last].copy()
    fi, fo = int(FADE_IN * RATE), int(TAIL * RATE)
    x[:fi] *= np.linspace(0, 1, fi, endpoint=False)
    x[-fo:] *= np.linspace(1, 0, fo)
    g = 10 ** (PEAK_DB / 20) / np.abs(x).max()
    y = x * g
    out.mkdir(parents=True, exist_ok=True)
    write(y, out / f'{NAME}.ogg')
    print(f'{NAME}.ogg: {len(y) / RATE:.3f} s from {first / RATE:.3f} s of the recording (to {last / RATE:.3f} s of '
          f'{len(loud) / RATE:.3f}), gain {20 * np.log10(g):+.2f} dB, peak {20 * np.log10(np.abs(y).max()):.2f} dBFS')


if __name__ == '__main__':
    main()
