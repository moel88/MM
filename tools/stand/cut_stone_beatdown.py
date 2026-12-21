"""Stone Free's beatdown (G, 2.212.0): its cutscene's sound, from the clip the user sent ("이 영상을 참고해서 너가 창작해서
비트다운을 만들어줘", the anime's scene where Stone Free gets its name and beats the man in the prison yard, 34.7 s): the
clip's voices and blows, its music taken out, and under them the OST the user sent, two sounds played together.

usage: python3 -I tools/stand/cut_stone_beatdown.py CLIP.mp4 OST.mp3 STEMS_DIR [--out OUT_DIR]

STEMS_DIR is what tools/stand/separate_dnr.py made of CLIP: its speech, its music and its effects (speech.wav,
music.wav, effects.wav). The clip less its music is its speech and its effects together.

(2.221.0, the user: "처음부터 노래가 나오고 목소리만 추출하지말고 타격음도 같이 추출했야함"; asked when the song begins:
"여는 주먹이 맞을 때부터".) In 2.220.0 ("처음에 스톤프리라고 말하지 말고 그냥 야레야레다와 라고 말하게", "노래를 없애고
목소리만 추출해 그리고 이 노래를 덮어써서 노래가 안 끊기게") its voices alone were taken out of the clip (by MDX-Net vocal
models) and laid over the OST from the cut to ③, the clip's booms and blows gone with its music. Until 2.219.0 it was
four pieces of the clip's own sound, its music in them, and the music jumped where they met.

Two sounds are made, played together from their own moments on the beatdown's clock:

  stone_free_beatdown_music  the OST in one stretch without a cut, from MUSIC_AT (StoneFreeRules.BEAT_MUSIC: as the
        opening punch lands and the cutscene begins) to the cutscene's end (OST_AT: its 72.125 s, the hit after a rest,
        on the boom at 1.46 s, and so its 74.185 s, the next hit, on the rush's first fist at 3.52 s; its theme loud from
        75 s through the rush to the end), faded in over OST_FADE_IN and out over OST_FADE_OUT. It is put OST_REL below
        the clip's line (its speech), as loud against the voices as it was in 2.220.0 (2.5 LU below all of them then,
        the line 1.9 LU above them: the rush's shouts and the theme about as loud as each other, the line well above
        it), measured as then from SOUND_AT on. The separation puts the rush's shouts in the clip's effects, with its
        fists (80 to 98% of their strongest sound), so that its speech is the line alone.
  stone_free_beatdown  the clip less its music from SOUND_AT (StoneFreeRules.BEAT_SOUND: the cut to ③), four pieces
        of it (SEGMENTS, the clip's seconds), each laid where it was before and faded into the next:

  BOOM  the boom as the flame flares round her as she names it in the clip (its effects alone: no voice), on the
        cutscene's boom (1.45 s), its ring faded out as her line begins;
  LINE  "やれやれだわ", her voice from the clip's 3.07 s to 4.42 s ("やれやれ" to 3.94 s, "だわ" from 3.975 s), said
        in the red room's shot (the cutscene's ③) as it was in the clip: from VOICE_AT on the beatdown's clock, its
        "だわ" on the cut to ④. Its next line, from 4.58 s, is not in it;
  C     the rush ("오라오라…" and its fists, from the clip's 22.47 s), where it was: every fist of the rush is on it;
  E     the rest of the rush, the last blow, the cries as they fly, the threads round them and the slam (28.95 s), its
        ring faded out as it dies away, where it was, to where the clip cuts to the two faces (29.88 s).

A second of the rush between C and E is left out (the clip's 23.75 s to 24.75 s): the cut is made where the clip's sound
is most alike (JOIN: the place in C and the place in E whose sound's bands are nearest, then the one of a few
milliseconds either side where the two waves agree best), faded over JOIN_FADE, the same cut as before, found on the
clip's whole sound, so that each moment of the rush is where it was.

Every moment of the cutscene is on them; this prints each piece's place on the beatdown's clock (seconds) for
StoneFreeRules and client/stand/StoneBeatdown. Nothing else is changed but their loudness: mono at 48 kHz, the two
together put at LOUDNESS (the other beatdowns'), their peak together kept under PEAK_DB.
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
MUSIC_NAME = 'stone_free_beatdown_music'
# when each begins and when the cutscene ends on the beatdown's clock (seconds: StoneFreeRules.BEAT_MUSIC / 20,
# BEAT_SOUND / 20, BEAT_END / 20)
MUSIC_AT = 0.8
SOUND_AT = 1.3
END_AT = 9.85
# the line, said from VOICE_AT on the beatdown's clock (its voice from the clip's LINE_VOICE: StoneBeatdown.VOICE)
VOICE_AT = 1.70
LINE_VOICE = 3.07
# (name, clip from, clip to, its fade in, its fade out (None: the next's fade in), the stems it is made of)
SEGMENTS = [
    ('BOOM', 8.85, 9.48, 0.04, 0.25, ('effects',)),
    ('LINE', 3.02, 4.48, 0.04, 0.06, ('speech', 'effects')),
    ('C', 21.85, 23.75, 0.12, None, ('speech', 'effects')),
    ('E', 24.75, 29.88, None, 0.30, ('speech', 'effects')),
]
# where the boom is laid on the sound (seconds): its start at the sound's (its boom, the clip's 9.0 s, at 1.45 s)
BOOM_AT = 0.0
# where C is laid on the sound (seconds): where it was (the rush's fists on it)
C_AT = 1.61
# the OST: its second at the beatdown clock's t is t + OST_AT; faded in and out (seconds); OST_REL below the line (LU:
# 2.220.0's, its OST 2.48 LU below its voices and they 1.89 below their line)
OST_AT = 70.665
OST_FADE_IN = 0.03
OST_FADE_OUT = 0.45
OST_REL = -4.37
# the cut from C into E: searched for this far either side of the pieces' ends (seconds), in steps of SEARCH_STEP
SEARCH = 0.10
SEARCH_STEP = 0.005
JOIN_FADE = 0.04
# the wave's agreement is searched this far either side (seconds) over a window this long
LAG = 0.004
LAG_WINDOW = 0.03
BANDS = 28
STEMS = ('speech', 'music', 'effects')


def decode(path, rate=RATE):
    """The sound at {@code rate}, its channels averaged into one."""
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', str(path), '-vn', '-ac', '2', '-ar', str(rate), '-f', 'f32le', '-'],
                         check=True, capture_output=True).stdout
    return np.frombuffer(raw, dtype=np.float32).reshape(-1, 2).astype(np.float64).mean(axis=1)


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


def faded(y, fin, fout):
    """{@code y} faded in over {@code fin} and out over {@code fout} samples (a quarter of a sine, each)."""
    y = y.copy()
    if fin > 0:
        y[:fin] *= np.sin(np.linspace(0, np.pi / 2, fin, endpoint=False))
    if fout > 0:
        y[-fout:] *= np.cos(np.linspace(0, np.pi / 2, fout))
    return y


def main():
    args = sys.argv[1:]
    out = Path(__file__).resolve().parents[2] / 'src/main/resources/assets/celestialfall/sounds'
    if '--out' in args:
        k = args.index('--out'); out = Path(args[k + 1]); del args[k:k + 2]
    if len(args) != 3:
        sys.exit(__doc__)
    clip, ost, stems_dir = Path(args[0]), Path(args[1]), Path(args[2])
    # the clip's whole sound (for the cut, as before) and its stems, each as long as it
    x = decode(clip)
    stems = {}
    for s in STEMS:
        y = decode(stems_dir / f'{s}.wav')
        stems[s] = np.concatenate([y, np.zeros(max(0, len(x) - len(y)))])[:len(x)]
    segs = [list(s) for s in SEGMENTS]
    c_end, e_start, d, agree = join(x, segs[2][2], segs[3][1])
    segs[2][2] = c_end
    segs[3][1] = e_start
    segs[3][3] = JOIN_FADE
    total = int(round((END_AT - SOUND_AT) * RATE))
    sound = np.zeros(total)
    speech = np.zeros(total)
    # the boom where it was; the line from VOICE_AT; C where it was; E after it, faded into it
    places = [BOOM_AT, VOICE_AT - SOUND_AT - (LINE_VOICE - segs[1][1]), C_AT, C_AT + (c_end - segs[2][1]) - JOIN_FADE]
    for k, ((name, a, b, fin, fout, kept), at) in enumerate(zip(segs, places)):
        if fout is None:
            fout = segs[k + 1][3]
        i = int(round(at * RATE))
        for s in kept:
            y = faded(stems[s][int(round(a * RATE)):int(round(b * RATE))], int(round(fin * RATE)), int(round(fout * RATE)))
            y = y[:max(0, total - i)]
            sound[i:i + len(y)] += y
            if s == 'speech':
                speech[i:i + len(y)] += y
    # the OST, one stretch from MUSIC_AT, put OST_REL below the clip's line (measured from SOUND_AT on, as in 2.220.0)
    o = decode(ost)
    length = int(round((END_AT - MUSIC_AT) * RATE))
    i = int(round((MUSIC_AT + OST_AT) * RATE))
    music = faded(o[i:i + length], int(round(OST_FADE_IN * RATE)), int(round(OST_FADE_OUT * RATE)))
    lead = int(round((SOUND_AT - MUSIC_AT) * RATE))
    lv, lm = loudness(speech), loudness(music[lead:])
    music *= 10 ** ((lv + OST_REL - lm) / 20)
    # the two as they are heard together
    z = music.copy()
    z[lead:lead + total] += sound
    g = 10 ** ((LOUDNESS - loudness(z)) / 20)
    g = min(g, 10 ** (PEAK_DB / 20) / np.abs(z).max())
    out.mkdir(parents=True, exist_ok=True)
    write(sound * g, out / f'{NAME}.ogg')
    write(music * g, out / f'{MUSIC_NAME}.ogg')
    print(f'together: gain {20 * np.log10(g):+.2f} dB, {loudness(z * g):.1f} LUFS, peak {20 * np.log10(np.abs(z * g).max()):.1f} dB')
    print(f'{NAME}.ogg: {total / RATE:.3f} s, {loudness(sound * g):.1f} LUFS (its line {lv + 20 * np.log10(g):.1f})')
    print(f'{MUSIC_NAME}.ogg: {length / RATE:.3f} s, {loudness(music * g):.1f} LUFS (put {OST_REL:+.2f} LU from the line)')
    print(f'cut from C at {c_end:.4f} s into E at {e_start:.4f} s of the clip (bands {d:.2f} dB apart, waves agreeing {agree:.2f})')
    for (name, a, b, *_), at in zip(segs, places):
        # a moment u of the clip in this piece is at u + (at - a) + SOUND_AT on the beatdown's clock
        print(f'  {name}: clip {a:.3f}-{b:.3f} s at {at:.3f} s of the sound; beatdown clock = clip {at - a + SOUND_AT:+.3f}')
    print(f'  the OST: its {MUSIC_AT + OST_AT:.3f}-{END_AT + OST_AT:.3f} s from {MUSIC_AT:.2f} s; beatdown clock = OST {-OST_AT:+.3f}')
    print(f'  both end at {END_AT:.3f} s of the beatdown')


if __name__ == '__main__':
    main()
