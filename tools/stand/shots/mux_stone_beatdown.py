"""Lays the game's own sound under a film of Stone Free's beatdown (G, 2.212.0), each sound where the game plays it.
usage: python3 -I tools/stand/shots/mux_stone_beatdown.py AUDIO_DIR FILM_DIR ENTRY START END FILM.mp4 OUT.mp4 [scene|opener]
(ENTRY may be SOUND_ENTRY:FILM_ENTRY when the two runs' lists differ: the entry's name in each.)

As tools/stand/shots/mux_diamond_beatdown.py, for Stone Free's: all of its sounds (the opening punch's shout, (2.224.0)
the user's "오라" (until then R's own); the cutscene's, (2.221.0) the OST the user sent from the moment the opening punch lands and the user's clip less its music, its voices and blows, from the cut to ③ to its end: client/stand/StoneBeatdown) go by its
own clock, which starts as the opening punch is thrown. The recording is laid at one of them, found in the recording
by its own waveform and laid where the film run's beatdown started: the cutscene's sound (the clip's, not its music: StoneFreeRules.BEAT_SOUND,
26 ticks in: "scene", the default) or, for a punch with no cutscene after it (a guard broken, no one there), the
opening punch's shout (BEAT_OPENER_SOUND, 14 ticks in: "opener"). Each run's log.txt says, in the entry's part of it, on
which tick of the shot's clock the beatdown's punch began on the client ("stone G at T (...): AGE,...": T less AGE
ticks, up to the whole tick).
"""
import math
import os
import re
import sys
import tempfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from mux_heavy import main  # noqa: E402

ANCHORS = {
    'scene': {'lead': 26, 'file': 'stone_free_beatdown.ogg', 'sound': 'celestialfall:stone_free_beatdown', 'name': "stone beatdown's cutscene"},
    'opener': {'lead': 14, 'file': 'stone_free_beatdown_ora.ogg', 'sound': 'celestialfall:stone_free_beatdown_ora', 'name': "stone beatdown's opening punch"},
}


def begun(path, entry):
    """The tick of the shot's clock the beatdown's punch began on, from the run's log: the entry's part of it (NAME.k is the k-th entry called NAME)."""
    name, _, k = entry.partition('.')
    with open(path, encoding='utf8') as fh:
        parts = re.split(r'(?m)^%s at \d+$' % re.escape(name), fh.read())
    part = parts[int(k) if k else 1]
    m = re.search(r'stone G at (\d+) \([^)]*\): ([0-9.]+),', part)
    return None if m is None else math.ceil(int(m.group(1)) - float(m.group(2)) * 20 - 1e-3)


if __name__ == '__main__':
    anchor = dict(ANCHORS[sys.argv[8] if len(sys.argv) > 8 else 'scene'])
    # (mux_heavy asks for the sound run's start first, then the film run's)
    logs = [os.path.join(sys.argv[1], 'log.txt'), os.path.join(sys.argv[2], 'log.txt')]
    sound_entry, _, film_entry = sys.argv[3].partition(':')
    names = [sound_entry, film_entry or sound_entry]
    anchor['start'] = lambda stand: begun(logs.pop(0), names.pop(0))
    with tempfile.TemporaryDirectory() as tmp:
        if film_entry:
            # (mux_heavy reads both runs' folders by the one name: the film run's entry is shown it under the sound run's)
            os.symlink(os.path.abspath(os.path.join(sys.argv[2], film_entry)), os.path.join(tmp, sound_entry))
            sys.argv[2], sys.argv[3] = tmp, sound_entry
        main(anchor)
