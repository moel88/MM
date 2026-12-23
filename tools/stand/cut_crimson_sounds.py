"""King Crimson's sounds, each out of a clip the user of this mod sent for it: the time erased (its R held, 2.235.0; the clip is
the picture's too: "이건 시간 날아갈때 화면 이펙트야 이걸 누끼나 그런거 따서 인게임에 넣어", tools/stand/make_crimson_erase.py), and what its
Y's user hears (2.237.0: "Y 시전자 효과음 이걸 싱크 맞춰서 잘 넣고").

usage: python3 -I tools/stand/cut_crimson_sounds.py CLIP.mp4 [OUT_DIR]            (R's clip)
       python3 -I tools/stand/cut_crimson_sounds.py --clone CLIP.mp4 [OUT_DIR]    (Y's clip)

  king_crimson_erase  The clip is 1.56 s long, one channel, digital silence to .42 s; a rustle 14 dB under its loudest from
                      .44 s, and from .54 s, as the painting that has closed over the screen is torn open, a fifth of a
                      second at its loudest (to .72 s); then a bed 11 dB under that, which dips at 1.10 s and swells again
                      till the recording breaks off in the middle of it (what comes next in the video it was taken from).
                      Kept from FROM, before its first sound, to that dip, the bed dying away from FADE on.

Nothing of it is changed but that: one channel at 48 kHz, 3 ms faded in, its peak put at PEAK_DB. The script prints how long
after the file's start it bursts: CrimsonErase.TIME_BURST, which puts that on the moment time jumps.

  king_crimson_clone  The clip is 15.5 s long, two channels, no voice in it. Its picture cuts from a blue sky into black space
                      at .595 s. The sound under it is silence to .33 s, then a rise that swells for half a second (from 28
                      dB under full scale to 12), breaks with a snap at 1.13 s and falls into a deep boom (its loudest
                      second, from 1.15 s, most of it under 120 Hz); a second, shorter blow at 2.36 s (its loudest tenth
                      begins at 2.40 s); and from there a wide low drone that sinks slowly for seven seconds. Kept from the
                      cut into space on, as long as Y can last: so the press is the cut, and SNAP and DROP after it the world
                      shatters and the space surges (CrimsonVoid.SNAP, DROP).
  king_crimson_clone_back  As the world comes back: the last RISES seconds of that same rise again, and where it broke with a
                      snap, the clip's second blow (joined over JOIN seconds where both are loud): it lands as the world is
                      whole (CrimsonVoid.WHOLE).

Both stay in two channels (their user alone hears them: they are not placed in the world) and at one gain, so that they are
to each other as loud as they were.
All of this was worked out from the waveform; the one who cut it could not listen to it.
"""
import subprocess
import sys
from pathlib import Path

import numpy as np

RATE = 48000
FROM, FADE, TO = .415, .78, 1.10
FADE_IN = .003
PEAK_DB = -1.0
BURST_DB = -5.0


# Y's clip: where its picture cuts into space, its snap, its second blow's beginning and its loudest; as long as the erased
# time can last and a little more, dying away at the end
CUT, SNAP, DROP, LOUDEST = .595, 1.13, 2.36, 2.44
LASTS, DIES = 5.3, .4
# what is heard as the world comes back: so much of the rise, and the second blow until it has rung out
RISES, JOIN, RINGS, RUNG = .42, .006, .62, .34


def decode(path, channels=1):
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', str(path), '-vn', '-ac', str(channels), '-ar', str(RATE), '-f', 'f32le', '-'], check=True, capture_output=True).stdout
    x = np.frombuffer(raw, dtype=np.float32).astype(np.float64)
    return x if channels == 1 else x.reshape(-1, channels)


def write(x, path):
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(RATE), '-ac', str(1 if x.ndim == 1 else x.shape[1]), '-i', '-', '-c:a', 'libvorbis', '-q:a', '7', str(path)],
                   input=x.astype(np.float32).tobytes(), check=True)


def ends(x, first, last):
    """Faded in over the first seconds of it and out over the last."""
    a, b = int(first * RATE), int(last * RATE)
    x[:a] *= np.linspace(0, 1, a, endpoint=False)[:, None]
    x[-b:] *= (np.cos(np.linspace(0, np.pi / 2, b)) ** 2)[:, None]
    return x


def clone(clip, out):
    x = decode(clip, 2)
    at = lambda s: int(round(s * RATE))
    whole = ends(x[at(CUT):at(CUT + LASTS)].copy(), FADE_IN, DIES)
    # the rise up to the snap, and there the blow: from a zero of both, over a few milliseconds
    j = at(JOIN)
    rise, blow = x[at(SNAP - RISES):at(SNAP) + j].copy(), x[at(DROP):at(DROP + RINGS)].copy()
    k = np.linspace(0, 1, j)[:, None]
    back = np.concatenate([rise[:-j], rise[-j:] * np.sqrt(1 - k) + blow[:j] * np.sqrt(k), blow[j:]])
    back = ends(back, .02, RUNG)
    gain = 10 ** (PEAK_DB / 20) / max(np.abs(whole).max(), np.abs(back).max())
    write(whole * gain, out / 'king_crimson_clone.ogg')
    write(back * gain, out / 'king_crimson_clone_back.ogg')
    loud = lambda y: 20 * np.log10(max(np.sqrt((y[i:i + RATE // 10] ** 2).mean()) for i in range(0, len(y) - RATE // 10, RATE // 100)))
    print('king_crimson_clone: %.3f s, the snap %.3f s in, the second blow %.3f (its loudest %.3f); gain %.2f, its loudest tenth %.1f dB' % (len(whole) / RATE, SNAP - CUT, DROP - CUT, LOUDEST - CUT, gain, loud(whole * gain)))
    print('king_crimson_clone_back: %.3f s, the blow %.3f s in (its loudest %.3f); its loudest tenth %.1f dB' % (len(back) / RATE, RISES, RISES + LOUDEST - DROP, loud(back * gain)))


def main():
    if sys.argv[1:2] == ['--clone']:
        out = Path(sys.argv[3]) if len(sys.argv) > 3 else Path(__file__).resolve().parents[2] / 'src/main/resources/assets/celestialfall/sounds'
        clone(sys.argv[2], out)
        return
    out = Path(sys.argv[2]) if len(sys.argv) > 2 else Path(__file__).resolve().parents[2] / 'src/main/resources/assets/celestialfall/sounds'
    x = decode(sys.argv[1])
    y = x[int(FROM * RATE):int(TO * RATE)].copy()
    fi = int(FADE_IN * RATE)
    y[:fi] *= np.linspace(0, 1, fi, endpoint=False)
    t = np.arange(len(y)) / RATE + FROM
    k = np.clip((t - FADE) / (TO - FADE), 0, 1)
    y *= np.cos(k * np.pi / 2) ** 2
    y *= 10 ** (PEAK_DB / 20) / np.abs(y).max()
    write(y, out / 'king_crimson_erase.ogg')
    step = RATE // 200
    loud = np.array([np.sqrt((y[i:i + step] ** 2).mean()) for i in range(0, len(y) - step, step)])
    burst = int(np.argmax(loud > loud.max() * 10 ** (BURST_DB / 20))) * step / RATE
    print('king_crimson_erase: %.3f s, %.3f to %.3f of the recording, bursts %.3f s in' % (len(y) / RATE, FROM, TO, burst))


if __name__ == '__main__':
    main()
