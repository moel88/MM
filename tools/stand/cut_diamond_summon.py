"""Crazy Diamond called out (Q, 2.187.0): its call, from the screen recording the user sent ("이번에는 Q소환 효과음
q해제 효과음은 스타플래티나랑 골익이랑 똑같이": YouTube's "Crazy Diamond Sound Effects (JJBA)", the part captioned "STAND
SUMMON (VOICE)").

usage: python3 -I tools/stand/cut_diamond_summon.py RECORDING.mp4 [OUT_DIR]

The recording starts with some 0.36 s of digital silence; the call starts there and is still at its full loudness as
the recording ends, about 1.77 s later (what the video has after that is not here). So it is cut as Star Platinum's
call is (tools/stand/cut_summon.py): from LEAD before its first sound (60 dB under its loudest) to the recording's end,
and, the recording ending before the sound does, its last TAIL faded out as the restoration mode's is
(tools/stand/cut_diamond_mode.py), not cut off.

Nothing else is changed: mono (the two channels averaged) at 48 kHz, 3 ms faded in, its loudest sample put 1 dB under
full scale, as Star Platinum's call is. The sound of it going back is Star Platinum's own (star_platinum_dismiss.ogg:
the user asked for the same one), so there is no second file.
"""
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from cut_diamond_mode import RATE, FADE_IN, PEAK_DB, decode, write  # noqa: E402

NAME = 'crazy_diamond_summon'
# kept before the call's start, and the stretch faded out at the recording's end (seconds)
LEAD = .005
TAIL = .3
FLOOR_DB = -60.0


def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    out = Path(sys.argv[2]) if len(sys.argv) > 2 else Path(__file__).resolve().parents[2] / 'src/main/resources/assets/celestialfall/sounds'
    x = decode(Path(sys.argv[1]))
    loud = np.abs(x) > np.abs(x).max() * 10 ** (FLOOR_DB / 20)
    first = max(0, int(np.argmax(loud)) - int(LEAD * RATE))
    last = len(x) - int(np.argmax(loud[::-1]))
    x = x[first:last].copy()
    fi, fo = int(FADE_IN * RATE), int(TAIL * RATE)
    x[:fi] *= np.linspace(0, 1, fi, endpoint=False)
    x[-fo:] *= np.linspace(1, 0, fo) ** 2
    g = 10 ** (PEAK_DB / 20) / np.abs(x).max()
    y = x * g
    out.mkdir(parents=True, exist_ok=True)
    write(y, out / f'{NAME}.ogg')
    print(f'{NAME}.ogg: {len(y) / RATE:.3f} s from {first / RATE:.3f} s of the recording (to {last / RATE:.3f} s), '
          f'gain {20 * np.log10(g):+.2f} dB, peak {20 * np.log10(np.abs(y).max()):.2f} dBFS')


if __name__ == '__main__':
    main()
