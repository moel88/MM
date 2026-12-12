"""Lays the game's own sound under a film of Crazy Diamond's beatdown (G, 2.176.0; 2.177.0), each sound where the game plays it.
usage: python3 -I tools/stand/shots/mux_diamond_beatdown.py AUDIO_DIR FILM_DIR ENTRY START END FILM.mp4 OUT.mp4 [scene|opener]

As tools/stand/shots/mux_gold_beatdown.py, for Crazy Diamond's: all of its sounds (the opening punch's "도라!", the
cutscene's sound (2.177.0: the user's clip's, from its "도라라라…" to the rock), the rock crumbling:
client/stand/DiamondBeatdown) go by its own clock, which starts as the opening punch is thrown. The recording is laid
at one of them, found in the recording by its own waveform and laid where the film run's beatdown started: the
cutscene's sound (CrazyDiamondRules.BEAT_SOUND, 34 ticks in: "scene", the default) or, for a punch with no cutscene
after it (a guard broken, no one there), the opening punch's shout (BEAT_OPENER_SOUND, 8 ticks in: "opener"). Each
run's log.txt says, in the entry's part of it, on which tick of the shot's clock the beatdown's punch began on the
client ("diamond G at T (...): AGE,...": T less AGE ticks, up to the whole tick; for the player as the one struck,
"their diamond G at T (age): AGE,...").
"""
import math
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from mux_heavy import main  # noqa: E402

ANCHORS = {
    'scene': {'lead': 34, 'file': 'crazy_diamond_beatdown.ogg', 'sound': 'celestialfall:crazy_diamond_beatdown', 'name': "diamond beatdown's cutscene"},
    'opener': {'lead': 8, 'file': 'crazy_diamond_punch.ogg', 'sound': 'celestialfall:crazy_diamond_punch', 'name': "diamond beatdown's opening punch"},
}


def begun(path, entry):
    """The tick of the shot's clock the beatdown's punch began on, from the run's log: the entry's part of it (NAME.k is the k-th entry called NAME)."""
    name, _, k = entry.partition('.')
    with open(path, encoding='utf8') as fh:
        parts = re.split(r'(?m)^%s at \d+$' % re.escape(name), fh.read())
    part = parts[int(k) if k else 1]
    m = re.search(r'diamond G at (\d+) \([^)]*\): ([0-9.]+),', part)
    if m is None:
        # the player as the one struck: the line its client logs of the cutscene that has them
        m = re.search(r'their diamond G at (\d+) \(age\): ([0-9.]+),', part)
    return None if m is None else math.ceil(int(m.group(1)) - float(m.group(2)) * 20 - 1e-3)


if __name__ == '__main__':
    anchor = dict(ANCHORS[sys.argv[8] if len(sys.argv) > 8 else 'scene'])
    # (mux_heavy asks for the sound run's start first, then the film run's)
    logs = [os.path.join(sys.argv[1], 'log.txt'), os.path.join(sys.argv[2], 'log.txt')]
    anchor['start'] = lambda stand: begun(logs.pop(0), sys.argv[3])
    main(anchor)
