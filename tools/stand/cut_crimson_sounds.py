"""King Crimson's sounds (2.235.0). So far one: the time erased (its R held), out of the clip the user of this mod sent for the
picture of it ("이건 시간 날아갈때 화면 이펙트야 이걸 누끼나 그런거 따서 인게임에 넣어"; the picture: tools/stand/make_crimson_erase.py).

usage: python3 -I tools/stand/cut_crimson_sounds.py CLIP.mp4 [OUT_DIR]

  king_crimson_erase  The clip is 1.56 s long, one channel, digital silence to .42 s; a rustle 14 dB under its loudest from
                      .44 s, and from .54 s, as the painting that has closed over the screen is torn open, a fifth of a
                      second at its loudest (to .72 s); then a bed 11 dB under that, which dips at 1.10 s and swells again
                      till the recording breaks off in the middle of it (what comes next in the video it was taken from).
                      Kept from FROM, before its first sound, to that dip, the bed dying away from FADE on.

Nothing of it is changed but that: one channel at 48 kHz, 3 ms faded in, its peak put at PEAK_DB. The script prints how long
after the file's start it bursts: CrimsonErase.TIME_BURST, which puts that on the moment time jumps.
This was worked out from the waveform; the one who cut it could not listen to it.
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


def decode(path):
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', str(path), '-vn', '-ac', '1', '-ar', str(RATE), '-f', 'f32le', '-'], check=True, capture_output=True).stdout
    return np.frombuffer(raw, dtype=np.float32).astype(np.float64)


def write(x, path):
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(RATE), '-ac', '1', '-i', '-', '-c:a', 'libvorbis', '-q:a', '7', str(path)],
                   input=x.astype(np.float32).tobytes(), check=True)


def main():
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
