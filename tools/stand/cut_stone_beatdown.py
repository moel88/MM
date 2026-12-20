"""Stone Free's beatdown (G, 2.212.0): its cutscene's sound, from the clip the user sent ("이 영상을 참고해서 너가 창작해서
비트다운을 만들어줘", the anime's scene where Stone Free gets its name and beats the man in the prison yard, 34.7 s).

usage: python3 -I tools/stand/cut_stone_beatdown.py CLIP.mp4 [OUT_DIR]

Asked and answered: the sound is "영상 소리를 쓰는데 자연스럽게", the clip's own sound, cut so that it runs on without a
seam. The clip is far longer than a beatdown (its lines between are left out); four pieces of it are laid one after the
other, each faded into the next (SEGMENTS, the clip's seconds):

  A  the boom of the flame flaring round her as she names it, its ring faded out before her next line begins;
  B  "스톤 프리" (her voice from the clip's 11.84 s to 12.58 s), the scene's music under it;
  C  the music alone a moment, then the rush ("오라오라…", its fists from the clip's 22.47 s);
  E  the rest of the rush, the last blow, the man flying, the threads round him and the slam (28.95 s), its ring faded
     out as it dies away, to where the clip cuts to the two faces (29.88 s). (2.219.0, the user: "마지막에 대사치는 장면은
     없애자": from 2.214.0, "원작처럼 길게, 대사 소리까지", it ran on through her line to him sewn there, "이 교도소에
     상하 관계가 있다면 따라야지", her voice from the clip's 30.8 s to 34.26 s, to 34.6 s; before that, to 30.75 s.)

A second of the rush between C and E is left out (the clip's 23.75 s to 24.75 s): the cut is made where the two sound
most alike (JOIN: the place in C and the place in E whose sound's bands are nearest, then the one of a few
milliseconds either side where the two waves agree best), faded over JOIN_FADE, so that the rush runs on through it.

It is played BEAT_SOUND ticks into the beatdown (StoneFreeRules: 1.3 s, as the opening punch's cutscene cuts to its
naming), every moment of the cutscene on it; this prints each piece's place on the beatdown's clock (seconds) for
StoneFreeRules and client/stand/StoneBeatdown. Nothing else is changed but its loudness: mono (the clip's two channels
are one sound) at 48 kHz, put at LOUDNESS (the other beatdowns'), its peak kept under PEAK_DB.
"""
import json
import subprocess
import sys
from pathlib import Path

import numpy as np

RATE = 48000
LOUDNESS = -13.0
PEAK_DB = -1.0
NAME = 'stone_free_beatdown'
# when it begins on the beatdown's clock (seconds: StoneFreeRules.BEAT_SOUND / 20)
SOUND_AT = 1.3
# (clip from, clip to, overlap with the piece before: seconds; its fade in is that overlap, its fade out the next's)
SEGMENTS = [
    ('A', 8.85, 9.48, 0.0),
    ('B', 11.60, 12.85, 0.15),
    ('C', 21.85, 23.75, 0.12),
    ('E', 24.75, 29.88, None),
]
FADE_IN = 0.04
TAIL = 0.30
# the cut from C into E: searched for this far either side of the pieces' ends (seconds), in steps of SEARCH_STEP
SEARCH = 0.10
SEARCH_STEP = 0.005
JOIN_FADE = 0.04
# the wave's agreement is searched this far either side (seconds) over a window this long
LAG = 0.004
LAG_WINDOW = 0.03
BANDS = 28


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


def bands(x, at, n=2048):
    """Its sound's bands round {@code at} (seconds): their loudness (dB), BANDS of them spaced evenly in pitch from 80 Hz to 12 kHz."""
    i = int(round(at * RATE)) - n // 2
    s = x[i:i + n] * np.hanning(n)
    mag = np.abs(np.fft.rfft(s)) ** 2
    freq = np.fft.rfftfreq(n, 1 / RATE)
    edges = np.geomspace(80, 12000, BANDS + 1)
    return np.array([10 * np.log10(mag[(freq >= a) & (freq < b)].sum() + 1e-12) for a, b in zip(edges[:-1], edges[1:])])


def join(x, c_end, e_start):
    """Where to cut from C into E: the pair of places (seconds) whose sound is nearest, the second moved to where the two waves agree best."""
    best = None
    steps = np.arange(-SEARCH, SEARCH + 1e-9, SEARCH_STEP)
    cs = {round(c, 4): bands(x, c_end + c) for c in steps}
    es = {round(e, 4): bands(x, e_start + e) for e in steps}
    for c, bc in cs.items():
        for e, be in es.items():
            # the shape of the two sounds' bands, and how loud each is
            d = np.abs((bc - bc.mean()) - (be - be.mean())).mean() + .5 * abs(bc.mean() - be.mean())
            if best is None or d < best[0]:
                best = (d, c_end + c, e_start + e)
    _, c, e = best
    i, w, lag = int(round(c * RATE)), int(LAG_WINDOW * RATE), int(LAG * RATE)
    a = x[i:i + w]
    score = []
    for k in range(-lag, lag + 1):
        j = int(round(e * RATE)) + k
        b = x[j:j + w]
        score.append(float(np.dot(a, b) / (np.linalg.norm(a) * np.linalg.norm(b) + 1e-12)))
    k = int(np.argmax(score)) - lag
    return c, e + k / RATE, best[0], max(score)


def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    out = Path(sys.argv[2]) if len(sys.argv) > 2 else Path(__file__).resolve().parents[2] / 'src/main/resources/assets/celestialfall/sounds'
    x = decode(Path(sys.argv[1]))
    segs = [list(s) for s in SEGMENTS]
    c_end, e_start, d, agree = join(x, segs[2][2], segs[3][1])
    segs[2][2] = c_end
    segs[3][1] = e_start
    segs[3][3] = JOIN_FADE
    # each piece faded into the next: its fade in the overlap with the one before (the first's FADE_IN), its fade out the next's (the last's TAIL)
    pieces = []
    for k, (name, a, b, over) in enumerate(segs):
        y = x[int(round(a * RATE)):int(round(b * RATE))].copy()
        fin = int(round((FADE_IN if k == 0 else over) * RATE))
        fout = int(round((segs[k + 1][3] if k + 1 < len(segs) else TAIL) * RATE))
        if fin > 0:
            y[:fin] *= np.sin(np.linspace(0, np.pi / 2, fin, endpoint=False))
        if fout > 0:
            y[-fout:] *= np.cos(np.linspace(0, np.pi / 2, fout))
        pieces.append((name, a, b, y, int(round((0 if k == 0 else over) * RATE))))
    total = 0
    places = []
    for name, a, b, y, over in pieces:
        total -= over
        places.append((name, a, b, total / RATE))
        total += len(y)
    z = np.zeros(total)
    for (name, a, b, y, over), (_, _, _, at) in zip(pieces, places):
        i = int(round(at * RATE))
        z[i:i + len(y)] += y
    g = 10 ** ((LOUDNESS - loudness(z)) / 20)
    g = min(g, 10 ** (PEAK_DB / 20) / np.abs(z).max())
    z *= g
    out.mkdir(parents=True, exist_ok=True)
    write(z, out / f'{NAME}.ogg')
    print(f'{NAME}.ogg: {len(z) / RATE:.3f} s, gain {20 * np.log10(g):+.2f} dB, {loudness(z):.1f} LUFS, peak {20 * np.log10(np.abs(z).max()):.1f} dB')
    print(f'cut from C at {c_end:.4f} s into E at {e_start:.4f} s of the clip (bands {d:.2f} dB apart, waves agreeing {agree:.2f})')
    for name, a, b, at in places:
        # a moment v of the clip in this piece is at v + (at - a) + SOUND_AT on the beatdown's clock
        print(f'  {name}: clip {a:.3f}-{b:.3f} s at {at:.3f} s of the sound; beatdown clock = clip + {at - a + SOUND_AT:+.3f}')
    print(f'  ends at {SOUND_AT + len(z) / RATE:.3f} s of the beatdown')


if __name__ == '__main__':
    main()
