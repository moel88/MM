"""Stone Free called out (Q) and its beatdown's opening shout (G, 2.224.0): from the two recordings the user sent with the
request ("일단 q부터 q활성화는 스톤프리라고 작게 말하는거 저 소리 쓰면 되고 q비활성화는 다른 스탠드들 비활성화 소리랑 똑같이
그리고 여는 G스킬 오라 소리 저걸로 바꿔": stone_free.ogg and ora_heavy.ogg).

usage: python3 -I tools/stand/cut_stone_sounds.py STONE_FREE.ogg ORA_HEAVY.ogg [OUT_DIR]

  stone_free_summon        its call as it comes out at its user's call (Q): "Stone Free", said softly. The recording is
                           one channel at 48 kHz, 1.207 s long, the sound from its very start (4 ms in, 60 dB under its
                           loudest) to 1.189 s: no silence round it to speak of. It is cut as the other stands' calls
                           are (tools/stand/cut_gold_summon.py): from CALL_LEAD before its first sound to CALL_TAIL past
                           its last (or the recording's end), the CALL_TAIL faded out, its loudest sample put PEAK_DB
                           under full scale. As recorded its peak is at -4.8 dB (-16.9 LUFS), so it comes out 3.8 dB
                           louder, about -13.1 LUFS: as loud as the other calls (-13.2 to -14.9 LUFS), its voice as soft.
                           Going back it sounds as the other stands do (star_platinum_dismiss.ogg: "다른 스탠드들
                           비활성화 소리랑 똑같이"), so there is no second file.
  stone_free_beatdown_ora  its beatdown's opening punch's shout ("여는 G스킬 오라 소리"), in place of R's
                           (stone_free_punch) that it had until now. The recording is one channel at 48 kHz, 1.999 s
                           long: a shout from its start, loud from 0.03 s (6 dB under its loudest there) and held to
                           1.03 s, then its ring dying away (60 dB under its loudest by 1.37 s) into digital silence
                           from 1.42 s. It is cut as R's shout is (tools/stand/cut_stone_punch.py): from LEAD before its
                           first sound to REST past its last, 3 ms faded in, its last TAIL faded out, put as near
                           LOUDNESS (the other stands' R shouts', -10.9 LUFS) as its peak allows under PEAK_DB (as
                           recorded -16.7 LUFS with its peak at -6.3 dB, so it comes out near -11.5: its peak
                           decides). It begins where R's did (StoneFreeRules.BEAT_OPENER_SOUND, two ticks before the
                           punch lands), its shout loud from 0.03 s in: on the blow, as R's was.

Nothing else of either is changed: one channel at 48 kHz (each was sent so), 3 ms faded in. The script prints where it
cut each, how long each is, its gain, loudness and peak, and when its shout is first within 6 dB of its loudest.
This was worked out from the waveforms; the one who cut them could not listen to them.
"""
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from cut_stone_punch import FADE_IN, LEAD, LOUDNESS, PEAK_DB, RATE, REST, TAIL, decode, loudness, write  # noqa: E402

CALL = 'stone_free_summon'
ORA = 'stone_free_beatdown_ora'
# the call's: kept before its start and after its end (seconds), the end's stretch faded out (cut_gold_summon.py's)
CALL_LEAD = .005
CALL_TAIL = .03
FLOOR_DB = -60.0


def span(x, rest):
    """Where its sound is: from LEAD before its first sample within FLOOR_DB of its loudest to rest past its last."""
    loud = np.abs(x) > np.abs(x).max() * 10 ** (FLOOR_DB / 20)
    first = max(0, int(np.argmax(loud)) - int(LEAD * RATE))
    last = min(len(x), len(x) - int(np.argmax(loud[::-1])) + int(rest * RATE))
    return first, last


def call(x):
    """The call, as the other stands' are: its loudest sample at PEAK_DB, its last CALL_TAIL faded out (straight)."""
    first, last = span(x, CALL_TAIL)
    y = x[first:last].copy()
    fi, fo = int(FADE_IN * RATE), int(CALL_TAIL * RATE)
    y[:fi] *= np.linspace(0, 1, fi, endpoint=False)
    y[-fo:] *= np.linspace(1, 0, fo)
    g = 10 ** (PEAK_DB / 20) / np.abs(y).max()
    return y * g, first, last, g


def shout(x):
    """The shout, as R's is: its last TAIL faded out (squared), as near LOUDNESS as its peak allows under PEAK_DB."""
    first, last = span(x, REST)
    y = x[first:last].copy()
    fi, fo = int(FADE_IN * RATE), int(TAIL * RATE)
    y[:fi] *= np.linspace(0, 1, fi, endpoint=False)
    y[-fo:] *= np.linspace(1, 0, fo) ** 2
    g = min(10 ** ((LOUDNESS - loudness(y)) / 20), 10 ** (PEAK_DB / 20) / np.abs(y).max())
    return y * g, first, last, g


def onset(y, under=-6.0, window=.01):
    """Seconds into it of its first stretch (window long) within that many dB of its loudest such stretch."""
    w = int(window * RATE)
    c = np.cumsum(np.concatenate(([0.0], y ** 2)))
    rms = np.sqrt((c[w:] - c[:-w]) / w)
    return int(np.argmax(rms > rms.max() * 10 ** (under / 20))) / RATE


def main():
    if len(sys.argv) < 3:
        sys.exit(__doc__)
    out = Path(sys.argv[3]) if len(sys.argv) > 3 else Path(__file__).resolve().parents[2] / 'src/main/resources/assets/celestialfall/sounds'
    out.mkdir(parents=True, exist_ok=True)
    for name, cut, recording in ((CALL, call, sys.argv[1]), (ORA, shout, sys.argv[2])):
        x = decode(Path(recording))
        y, first, last, g = cut(x)
        write(y, out / f'{name}.ogg')
        print(f'{name}.ogg: {len(y) / RATE:.3f} s, the recording ({len(x) / RATE:.3f} s) from {first / RATE:.3f} s to {last / RATE:.3f} s, '
              f'gain {20 * np.log10(g):+.2f} dB, {loudness(y):.1f} LUFS, peak {20 * np.log10(np.abs(y).max()):.2f} dB, '
              f'within 6 dB of its loudest from {onset(y):.3f} s in')


if __name__ == '__main__':
    main()
