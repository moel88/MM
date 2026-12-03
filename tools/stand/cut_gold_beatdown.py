"""Gold Experience's beatdown (G, 2.150.0): its cutscene's sound, from the video the user sent ("이번에는 G스킬
비트다운이고 7페이지 무다러쉬야 효과음은 영상을 보면 되고", the scene of the seven-page muda, 30.25 s).

usage: python3 -I tools/stand/cut_gold_beatdown.py VIDEO.mp4 [OUT_DIR]

Until 2.161.0 the cutscene was the video without its first shot (asked and answered: "눈 클로즈업 빼고 영상 그대로"),
and its sound was cut where the second shot begins. From 2.161.0 (the remake: "지금 버전은 거의 갈아엎고 이 영상처럼";
the close-up of the eyes "넣음 (영상처럼)") the cutscene begins with the eyes, and the sound is the video's from its
very start, a sixtieth of a second of silence before it: the eyes end 0.633 s in (the 38th of its 60 frames a
second), and with the silence that is 0.65 s, BEAT_EYES = 13 ticks to the tick, so that every moment after them falls
on the same tick of the rush as before (GoldExperienceRules.BEAT_*: the old cut's second tau is BEAT_CUT + BEAT_EYES +
20 tau ticks into the beatdown). It runs to the video's end, 30.27 s: "muda muda ..." all through, the "WRYYY" from
15.28 s of the video, the last "muda!" and its blow at 29.58 s. It is played as the opening punch lands
(client/stand/GoldBeatdown).

Nothing else is changed: mono (the two channels averaged) at 48 kHz, 3 ms faded in and 80 ms out, at the gain it had
when it was cut from the second shot (that part's peak 1 dB under full scale, as the user's other recordings are,
tools/stand/cut_muda.py), so that it is as loud as it was.
"""
import subprocess
import sys
from pathlib import Path

import numpy as np

RATE = 48000
PEAK_DB = -1.0
FADE_IN, FADE_OUT = 0.003, 0.080
# where the video's second shot begins (seconds): the cut until 2.161.0, and the part its gain is taken from
SECOND = 38 / 60
# (2.161.0) the silence before the video's first moment: the eyes and it are BEAT_EYES = 13 ticks
LEAD = 1 / 60
NAME = 'gold_experience_beatdown'


def decode(path, channels=2):
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', str(path), '-ac', str(channels), '-ar', str(RATE), '-f', 'f32le', '-'],
                         check=True, capture_output=True).stdout
    return np.frombuffer(raw, dtype=np.float32).reshape(-1, channels).astype(np.float64).mean(axis=1)


def fade(x):
    fi, fo = int(FADE_IN * RATE), int(FADE_OUT * RATE)
    x = x.copy()
    x[:fi] *= np.linspace(0, 1, fi, endpoint=False)
    x[-fo:] *= np.linspace(1, 0, fo)
    return x


def write(x, path):
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(RATE), '-ac', '1', '-i', '-',
                    '-c:a', 'libvorbis', '-q:a', '6', str(path)], input=x.astype(np.float32).tobytes(), check=True)


def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    out = Path(sys.argv[2]) if len(sys.argv) > 2 else Path(__file__).resolve().parents[2] / 'src/main/resources/assets/celestialfall/sounds'
    x = decode(sys.argv[1])
    gain = 10 ** (PEAK_DB / 20) / np.abs(x[int(SECOND * RATE):]).max()
    cut = fade(np.concatenate([np.zeros(int(round(LEAD * RATE))), x])) * gain
    peak = np.abs(cut).max()
    if peak > 10 ** (-.1 / 20):
        sys.exit('the eyes are louder than the rest: peak %.2f dB' % (20 * np.log10(peak)))
    write(cut, out / (NAME + '.ogg'))
    print('%s.ogg: %.3f s (%.4f s of silence, then the video from its start), gain %.2f dB, peak %.2f dB' % (NAME, len(cut) / RATE, LEAD, 20 * np.log10(gain), 20 * np.log10(peak)))


if __name__ == '__main__':
    main()
