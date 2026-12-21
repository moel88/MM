"""Stone Free's beatdown (G, 2.212.0): its cutscene's sound, from the clip the user sent ("이 영상을 참고해서 너가 창작해서
비트다운을 만들어줘", the anime's scene where Stone Free gets its name and beats the man in the prison yard, 34.7 s): its
voices alone, over the OST the user sent.

usage: python3 -I tools/stand/cut_stone_beatdown.py CLIP.mp4 OST.mp3 MODEL.onnx [MODEL.onnx ...] [--out OUT_DIR] [--stems DIR]

(--stems DIR also writes the voices and the OST as they are in it, each alone, to DIR: to check how they sit together.)

(2.220.0, the user: "처음에 스톤프리라고 말하지 말고 그냥 야레야레다와 라고 말하게", with the clip's 2.61 s to 4.64 s sent
again, her "やれやれだわ"; then, with the OST (240.8 s), "원래 비트다운에서 노래가 나오는데 대사를 치고 바로 러쉬를 날리는
장면으로 컷이 되니까 노래가 안 이어지거든 그래서 지금 노래를 없애고 목소리만 추출해 그리고 이 노래를 덮어써서 노래가 안
끊기게 바꾸면 될 거 같아", "질문하지말고 일단 만들어놔".) Until 2.219.0 it was four pieces of the clip's own sound, its
music and its booms with them ("영상 소리를 쓰는데 자연스럽게"), and the music jumped where they met.

The clip's voices are taken out of it by MDX-Net vocal models (MODEL: UVR's Kim_Vocal_2.onnx and UVR-MDX-NET-Voc_FT.onnx,
github.com/TRvlvr/model_repo/releases/tag/all_public_uvr_models; their voices averaged), its music and its other sounds
left behind (they are one: no model here takes the music from the booms). Three pieces of the voices are laid on the
beatdown's clock (SEGMENTS, the clip's seconds):

  LINE  "やれやれだわ", her voice from the clip's 3.07 s to 4.42 s ("やれやれ" to 3.94 s, "だわ" from 3.975 s), said in
        the red room's shot (the cutscene's ③) as it was in the clip: from VOICE_AT on the beatdown's clock, its "だわ"
        on the cut to ④. Its next line, from 4.58 s, is not in it.
  C     the rush ("오라오라…", its fists from the clip's 22.47 s), where it was: every fist of the rush is on it;
  E     the rest of the rush, the last blow and the cries as they fly, where it was.

A second of the rush between C and E is left out (the clip's 23.75 s to 24.75 s): the cut is made where the clip's sound
is most alike (JOIN: the place in C and the place in E whose sound's bands are nearest, then the one of a few
milliseconds either side where the two waves agree best), faded over JOIN_FADE, the same cut as before, found on the
clip's whole sound, so that each moment of the rush is where it was.

Under them all, the OST in one stretch without a cut, from the sound's start to the cutscene's end (OST_AT: its 72.125 s,
the hit after a rest, on the cutscene's boom at 1.46 s, and so its 74.185 s, the next hit, on the rush's first fist at
3.52 s; its theme loud from 75 s through the rush to the end), faded in over OST_FADE_IN and out over OST_FADE_OUT. It
is put OST_REL below the voices (the rush's shouts and the theme about as loud as each other, the line well above it).

It is played BEAT_SOUND ticks into the beatdown (StoneFreeRules: 1.3 s, as the opening punch's cutscene cuts to ③),
every moment of the cutscene on it; this prints each piece's place on the beatdown's clock (seconds) for StoneFreeRules
and client/stand/StoneBeatdown. Nothing else is changed but its loudness: mono at 48 kHz, put at LOUDNESS (the other
beatdowns'), its peak kept under PEAK_DB.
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
# when it begins and when the cutscene ends on the beatdown's clock (seconds: StoneFreeRules.BEAT_SOUND / 20, BEAT_END / 20)
SOUND_AT = 1.3
END_AT = 9.85
# the line, said from VOICE_AT on the beatdown's clock (its voice from the clip's LINE_VOICE: StoneBeatdown.VOICE)
VOICE_AT = 1.70
LINE_VOICE = 3.07
# (name, clip from, clip to, overlap with the piece before: seconds; its fade in is that overlap, its fade out the next's)
SEGMENTS = [
    ('LINE', 3.02, 4.48, 0.04),
    ('C', 21.85, 23.75, 0.12),
    ('E', 24.75, 29.88, None),
]
LINE_FADE_OUT = 0.06
# where C is laid on the sound (seconds): where it was (the rush's fists on it)
C_AT = 1.61
TAIL = 0.30
# the OST: its second at the beatdown clock's t is t + OST_AT; faded in and out (seconds); OST_REL below the voices (LU)
OST_AT = 70.665
OST_FADE_IN = 0.05
OST_FADE_OUT = 0.45
OST_REL = -2.5
# the cut from C into E: searched for this far either side of the pieces' ends (seconds), in steps of SEARCH_STEP
SEARCH = 0.10
SEARCH_STEP = 0.005
JOIN_FADE = 0.04
# the wave's agreement is searched this far either side (seconds) over a window this long
LAG = 0.004
LAG_WINDOW = 0.03
BANDS = 28
# the voice models' own settings (UVR's MDX-Net: an STFT of N_FFT, HOP, its DIM_F lowest bins, DIM_T frames a chunk, at
# SPLIT_RATE), and each model's own make-up (UVR's "compensate")
SPLIT_RATE = 44100
N_FFT, HOP, DIM_F, DIM_T = 7680, 1024, 3072, 256
COMPENSATE = {'Kim_Vocal_2': 1.009, 'UVR-MDX-NET-Voc_FT': 1.021}


def decode(path, rate=RATE, channels=2, mono=True):
    """The sound at {@code rate}: its channels averaged into one (mono), or (channels, samples)."""
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', str(path), '-vn', '-ac', str(channels), '-ar', str(rate), '-f', 'f32le', '-'],
                         check=True, capture_output=True).stdout
    x = np.frombuffer(raw, dtype=np.float32).reshape(-1, channels).astype(np.float64)
    return x.mean(axis=1) if mono else x.T


def resample(x, src, dst):
    """One channel from {@code src} Hz to {@code dst} Hz (ffmpeg's)."""
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-f', 'f32le', '-ar', str(src), '-ac', '1', '-i', '-', '-ar', str(dst), '-f', 'f32le', '-'],
                         input=x.astype(np.float32).tobytes(), check=True, capture_output=True).stdout
    return np.frombuffer(raw, dtype=np.float32).astype(np.float64)


def loudness(x):
    """Its integrated loudness (LUFS), as ffmpeg's EBU R128 meter measures it."""
    out = subprocess.run(['ffmpeg', '-hide_banner', '-f', 'f32le', '-ar', str(RATE), '-ac', '1', '-i', '-', '-af', 'loudnorm=print_format=json', '-f', 'null', '-'],
                         input=x.astype(np.float32).tobytes(), capture_output=True, check=True).stderr.decode()
    return float(json.loads(out[out.rindex('{'):out.rindex('}') + 1])['input_i'])


def write(x, path):
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(RATE), '-ac', '1', '-i', '-',
                    '-c:a', 'libvorbis', '-q:a', '7', str(path)], input=x.astype(np.float32).tobytes(), check=True)


# ───────────────────────────── the voices ─────────────────────────────

CHUNK = HOP * (DIM_T - 1)
TRIM = N_FFT // 2
GEN = CHUNK - 2 * TRIM
NB = N_FFT // 2 + 1
# a periodic Hann window (torch.hann_window's)
WINDOW = np.hanning(N_FFT + 1)[:-1]


def stft(x):
    """(2, CHUNK) -> (4, DIM_F, DIM_T): each channel's spectrum (torch.stft's, centred, reflected), real and imaginary."""
    out = np.empty((4, NB, DIM_T), np.float32)
    for c in range(2):
        p = np.pad(x[c], (N_FFT // 2, N_FFT // 2), mode='reflect')
        frames = np.lib.stride_tricks.sliding_window_view(p, N_FFT)[::HOP][:DIM_T] * WINDOW
        s = np.fft.rfft(frames, axis=1).T
        out[2 * c], out[2 * c + 1] = s.real, s.imag
    return out[:, :DIM_F]


def istft(s):
    """(4, DIM_F, DIM_T) -> (2, CHUNK): torch.istft's, centred."""
    full = np.zeros((4, NB, DIM_T)); full[:, :DIM_F] = s
    span = N_FFT + HOP * (DIM_T - 1)
    env = np.zeros(span)
    for k in range(DIM_T):
        env[k * HOP:k * HOP + N_FFT] += WINDOW ** 2
    out = np.empty((2, CHUNK))
    for c in range(2):
        frames = np.fft.irfft((full[2 * c] + 1j * full[2 * c + 1]).T, N_FFT, axis=1) * WINDOW
        y = np.zeros(span)
        for k in range(DIM_T):
            y[k * HOP:k * HOP + N_FFT] += frames[k]
        out[c] = (y / np.where(env > 1e-11, env, 1))[N_FFT // 2:N_FFT // 2 + CHUNK]
    return out


def voices(mix, model):
    """The voices in {@code mix} ((2, samples) at SPLIT_RATE) as {@code model} hears them: run over it a chunk at a time,
    each chunk's spectrum and its negative averaged (UVR's "denoise"), times the model's make-up."""
    import onnxruntime as ort
    opts = ort.SessionOptions(); opts.intra_op_num_threads = 4
    sess = ort.InferenceSession(str(model), opts, providers=['CPUExecutionProvider'])
    name = sess.get_inputs()[0].name
    n = mix.shape[1]
    pad = GEN - n % GEN
    padded = np.concatenate([np.zeros((2, TRIM)), mix, np.zeros((2, pad)), np.zeros((2, TRIM))], 1)
    out = []
    for i in range(0, n + pad, GEN):
        spec = stft(padded[:, i:i + CHUNK])[None]
        pred = 0.5 * sess.run(None, {name: spec})[0] - 0.5 * sess.run(None, {name: -spec})[0]
        out.append(istft(pred[0])[:, TRIM:-TRIM])
    return np.concatenate(out, 1)[:, :n] * COMPENSATE.get(Path(model).stem, 1.0)


# ───────────────────────────── the cut ─────────────────────────────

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
    stems = None
    if '--out' in args:
        k = args.index('--out'); out = Path(args[k + 1]); del args[k:k + 2]
    if '--stems' in args:
        k = args.index('--stems'); stems = Path(args[k + 1]); del args[k:k + 2]
    if len(args) < 3:
        sys.exit(__doc__)
    clip, ost, models = Path(args[0]), Path(args[1]), [Path(m) for m in args[2:]]
    # the clip's whole sound (for the cut, as before) and its voices
    x = decode(clip)
    mix = decode(clip, SPLIT_RATE, mono=False)
    v = np.mean([voices(mix, m).mean(axis=0) for m in models], axis=0)
    v = resample(v, SPLIT_RATE, RATE)
    v = np.concatenate([v, np.zeros(max(0, len(x) - len(v)))])[:len(x)]
    segs = [list(s) for s in SEGMENTS]
    c_end, e_start, d, agree = join(x, segs[1][2], segs[2][1])
    segs[1][2] = c_end
    segs[2][1] = e_start
    segs[2][3] = JOIN_FADE
    total = int(round((END_AT - SOUND_AT) * RATE))
    voice = np.zeros(total)
    # the line, from VOICE_AT; C where it was; E after it, faded into it
    line_at = VOICE_AT - SOUND_AT - (LINE_VOICE - segs[0][1])
    places = [line_at, C_AT, C_AT + (c_end - segs[1][1]) - JOIN_FADE]
    for k, ((name, a, b, over), at) in enumerate(zip(segs, places)):
        y = v[int(round(a * RATE)):int(round(b * RATE))]
        fout = LINE_FADE_OUT if name == 'LINE' else (segs[k + 1][3] if k + 1 < len(segs) else TAIL)
        y = faded(y, int(round(over * RATE)), int(round(fout * RATE)))
        i = int(round(at * RATE))
        y = y[:max(0, total - i)]
        voice[i:i + len(y)] += y
    # the OST under it, one stretch
    o = decode(ost)
    i = int(round((SOUND_AT + OST_AT) * RATE))
    music = faded(o[i:i + total], int(round(OST_FADE_IN * RATE)), int(round(OST_FADE_OUT * RATE)))
    lv, lm = loudness(voice), loudness(music)
    music *= 10 ** ((lv + OST_REL - lm) / 20)
    z = voice + music
    g = 10 ** ((LOUDNESS - loudness(z)) / 20)
    g = min(g, 10 ** (PEAK_DB / 20) / np.abs(z).max())
    z *= g
    out.mkdir(parents=True, exist_ok=True)
    write(z, out / f'{NAME}.ogg')
    if stems:
        stems.mkdir(parents=True, exist_ok=True)
        write(voice * g, stems / 'voices.ogg')
        write(music * g, stems / 'ost.ogg')
    print(f'{NAME}.ogg: {len(z) / RATE:.3f} s, gain {20 * np.log10(g):+.2f} dB, {loudness(z):.1f} LUFS, peak {20 * np.log10(np.abs(z).max()):.1f} dB')
    print(f'voices {lv:.1f} LUFS, the OST {lm:.1f} LUFS put at {lv + OST_REL:.1f}')
    print(f'cut from C at {c_end:.4f} s into E at {e_start:.4f} s of the clip (bands {d:.2f} dB apart, waves agreeing {agree:.2f})')
    for (name, a, b, _), at in zip(segs, places):
        # a moment u of the clip in this piece is at u + (at - a) + SOUND_AT on the beatdown's clock
        print(f'  {name}: clip {a:.3f}-{b:.3f} s at {at:.3f} s of the sound; beatdown clock = clip {at - a + SOUND_AT:+.3f}')
    print(f'  the OST: its {SOUND_AT + OST_AT:.3f}-{END_AT + OST_AT:.3f} s; beatdown clock = OST {-OST_AT:+.3f}')
    print(f'  ends at {SOUND_AT + len(z) / RATE:.3f} s of the beatdown')


if __name__ == '__main__':
    main()
