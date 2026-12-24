"""Lays the game's own sound under a film of one of Gold Experience's skills with sounds of 2.153.0 (its R, its Y's two
healings, its T's frog and fist, its H's tree) and 2.154.0 (its basic attack), where the game plays it.
usage: python3 -I tools/stand/shots/mux_gold.py AUDIO_DIR FILM_DIR ENTRY START END FILM.mp4 OUT.mp4 KIND

As tools/stand/shots/mux_gold_beatdown.py (mux_heavy's way): AUDIO_DIR is a run of tools/kageno/shots/run_shots.py with
SHOTS_RECORD=1 over the same shot list in real time (a small window), FILM_DIR the slowed film run; ENTRY the entry
(NAME.k: the k-th entry called NAME), shown in FILM.mp4 from its clock's START to END seconds (as given to film.py).
KIND says which of the skill's sounds holds the two runs together: it is found in the recording by its own waveform and
laid where the film run's skill began (from the run's log.txt: the skill's line, its tick less its age) + its ticks in;
the rest of the entry's sound comes with it as the sound run played it (a tick either way). A film of a later stretch
of the same entry (the frog's return, the fly's, the tree's withering) is laid by the same sound: give its START.
  over   the overdrive punch's shout (R), 8 ticks in (client/stand/GoldPunch.SOUND_AT)
  mend   the healing of another (Y tapped), 6 ticks in (GoldHeal.TAP_SOUND)
  self   the user's own healing (Y held), 4 ticks in (GoldHeal.HOLD_SOUND)
  frog   the frog's birth (T with an item), 6 ticks in (GoldLife.FROG_SOUNDS)
  punch  the punch's rush (T with the hand empty), 5 ticks in (GoldLife.PUNCH_SOUNDS)
  tree   the tree's burst (H), 10 ticks in (GoldTree.SOUNDS)
  m1     the basic attack's first punch's whoosh (2.154.0), 3 ticks in (GoldCombo.cues)
  dm1    Crazy Diamond's basic attack's first punch's whoosh (2.184.0), 3 ticks in (DiamondCombo.cues)
  sm1    Stone Free's basic attack's first punch's whoosh (2.222.0), 3 ticks in (StoneCombo.cues)
  cm1    King Crimson's basic attack's first blow's swing (2.244.0), 2 ticks in (CrimsonCombo.cues)
  swat   the fly swatted by whom it belongs to (T), on the tick its client hears of it: the dummy's blows are not on the
         same ticks in two runs (nor which of them meets the fly), so a stretch from the swat on is laid by it
  dora   (2.171.0) Crazy Diamond's R, the blow that comes back: its shout (the user's recording), 4 ticks in
         (client/stand/DiamondPunch.SOUND_AT), from the shots' 'diamond R at' lines
  mode   (2.172.0) Crazy Diamond's Y, the restoration mode: the switch's sound (the user's recording) on the tick Y is
         pressed (the shots' 'key Y at' line: the first Y of the entry)
  blood  (2.173.0) Crazy Diamond's T: the splash's flick (its first sound), 3 ticks in (client/stand/DiamondBlood's
         SPLASH_SOUND at RELEASE-0.073 s, 0.127 s: played on the tick that reaches it, the third; 2.173.0's was at 0.1 s,
         the second), from the shots' 'diamond T at' lines: the entry's first splash
  bled   (2.173.0) the same flick of someone else's splash on the filmed player (the shots' FAKET: 'their T on me at')
  smash  (2.182.0) Crazy Diamond's H, break and restore: the ground's smash (its loudest sound), 8 ticks in
         (client/stand/DiamondBreak.SOUND at BREAK-0.05 s, 0.4 s), from the shots' 'diamond H at' lines
  smashed (2.182.0) the same smash of someone else's H on the filmed player (the shots' FAKEDH: 'their H on me at')
  dcall  (2.187.0) Crazy Diamond called out (Q): its call (the user's recording) on the tick it starts to come out
         (client/stand/StandCall), the tick before the shots' 'call sound crazy_diamond_summon at' line (a tick's line
         is written before the stand's own tick: tools/stand/shots/mux_call.py); the sound of it going back comes
         with it as the sound run played it
  stone  (2.200.0) Stone Free's R, the strong punch on a string: its sound (the user's recording) from the moment R is
         pressed (client/stand/StonePunch.SOUND at 0 s), the tick the punch began, from the shots' 'stone R at' lines
  sever  (2.205.0) Stone Free's T, the severing thread: the cut's sound (2.206.0: its own, stone_free_sever_cut, played
         as the server's word of the cut comes: client/stand/StoneSever), 28 ticks into the cast
         (StoneFreeRules.SEVER_CUT), from the shots' 'stone T at' lines (the first of a cast under a second old: the
         line of an entry's earlier cast can stand before it); an entry whose thread caught no one has no cut and is
         laid by the entry's clock instead
  gcall  (2.188.0) Gold Experience called out (Q): its call (the user's recording), as dcall, from the shots' 'call
         sound gold_experience_summon at' line; the sound of it going back comes with it
  scall  (2.224.0) Stone Free called out (Q): its call (the user's recording, "Stone Free") on the tick it starts to
         come out, from the shots' 'call sound stone_free_summon at' line: that tick itself, not the one before as for
         dcall (StonePresence's tick comes before the shots' line in the same tick: the log's 'stone free at N: ... S s
         since it came out' puts the start on the line's own tick in both runs); the sound of it going back comes with it
  sgone  (2.224.0) Stone Free called back (Q): the sound the other stands go with (star_platinum_dismiss) on the tick it
         starts to go, from the shots' 'call sound star_platinum_dismiss at' line (its own tick, as scall): a film of
         the same entry from a moment after its call has ended, so that the going is on its own tick in both runs
  mobius (2.211.0) Stone Free's H, the Möbius strip: a blow stopped by it (stone_free_mobius_block, the user's recording,
         played as the server's word of the blow comes: client/stand/StoneMobiusSounds), on the tick the shots' 'stone M
         at' lines first count a blow slid along it and draw it (an entry's first lines can still count the entry
         before's); the release (the same tick) and its going round come with it
  mcirc  (2.211.0) the same strip's going round (stone_free_mobius_circulate) from the tick it was made, the strip's age
         on its first 'stone M at' line: an entry no blow lets go of (heard only with the camera near the strip)
  crimson (2.235.0) King Crimson's R tapped: the blow's sound (star_platinum_heavy_hit, the mod's own), begun 10 ticks in
         (client/stand/CrimsonPunch: BLOW_LEAD before its fist lands), from the shots' 'crimson R at' lines (the punch's
         age under a second: an entry's first lines can still hold the entry before's); the blood's sounds come with it
  erase  (2.235.0) King Crimson's R held: the time going (king_crimson_erase, from the recording of it the user sent),
         begun 7 ticks in (client/stand/CrimsonErase.TIME_FROM), from the same lines; its arm through them, driven
         further in and torn out come with it
"""
import math
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from mux_heavy import main  # noqa: E402

# what holds the runs together for each KIND: the sound's file and event, its ticks into the skill, and the skill's
# log line (its tick, and its age the first or second of its fields: 'NAME at T: labels A,B,...')
KINDS = {
    'over': ('gold_experience_overdrive', 8, r'overdrive punch at (\d+): \S+ ([0-9.]+),'),
    'mend': ('gold_experience_mend', 6, r'healing at (\d+): \S+ 0,([0-9.]+),'),
    'self': ('gold_experience_self_heal', 4, r'healing at (\d+): \S+ 1,([0-9.]+),'),
    'frog': ('gold_life_born', 6, r'giving life at (\d+): \S+ 1,([0-9.]+),'),
    'punch': ('gold_life_punch', 5, r'giving life at (\d+): \S+ 0,([0-9.]+),'),
    'tree': ('gold_tree_burst', 10, r'tree of life at (\d+): \S+ ([0-9.]+),'),
    # (2.154.0) the basic attack: the jab's whoosh, 3 ticks in (client/stand/GoldCombo: its cue at HIT-SWING_PEAK)
    'm1': ('gold_punch_swing_1', 3, r'gold punch at (\d+): \S+ 1,([0-9.]+),'),
    # (2.184.0) Crazy Diamond's basic attack: the jab's whoosh, 3 ticks in (DiamondCombo.cues, 0.122 s: its third tick)
    'dm1': ('diamond_punch_swing_1', 3, r'diamond punch at (\d+): \S+ 1,([0-9.]+),'),
    # (2.222.0) Stone Free's basic attack: the jab's whoosh, 3 ticks in (StoneCombo.cues, 0.126 s: its third tick)
    'sm1': ('stone_punch_swing_1', 3, r'stone punch at (\d+): \S+ 1,([0-9.]+),'),
    # (2.244.0) King Crimson's basic attack: the back of its hand's swing, 2 ticks in (CrimsonCombo.cues, 0.102 s; the shots' lines
    # say 'sounds 1' at 0.10: one tick later the hits were heard 60-100 ms after they were seen)
    'cm1': ('crimson_punch_swing_1', 2, r'crimson punch at (\d+): \S+ 1,([0-9.]+),'),
    # the fly swatted (T): its owner's blow on it, the tick the client hears of it (the dummy knocked down then)
    'swat': ('gold_life_swat', 0, r'the dummy knocked down at (\d+)'),
    # (2.171.0) Crazy Diamond's R: its shout, 4 ticks in (DiamondPunch.SOUND_AT, 0.2 s), the punch's age on its log line
    'dora': ('crazy_diamond_punch', 4, r'diamond R at (\d+): punch ([0-9.]+),'),
    # (2.200.0) Stone Free's R: its sound from the press (StonePunch.SOUND at 0 s), the punch's age on its log line
    'stone': ('stone_free_punch', 0, r'stone R at (\d+): punch ([0-9.]+),'),
    # (2.205.0) Stone Free's T: the cut's sound (2.206.0: its own), SEVER_CUT ticks into the cast, the cast's age on its log line
    'sever': ('stone_free_sever_cut', 28, r'stone T at (\d+): t=(0\.\d+) '),
    # (2.172.0) Crazy Diamond's Y: the switch's sound (the user's recording) as Y is pressed (DiamondMode plays it as Y
    # turns the mode here), the shots' own line for the key
    'mode': ('crazy_diamond_mode', 0, r'key Y at (\d+)'),
    # (2.173.0) Crazy Diamond's T: the splash's flick, 3 ticks in (2.174.0: its cue at 0.127 s, played on the third
    # tick), the splash's age on the shots' line; the entry's later sounds (the bottle's, the shards') come with it as
    # the sound run played them
    'blood': ('crazy_diamond_blood_flick', 3, r'diamond T at (\d+): splash=\w+@([0-9.]+),'),
    # and the filmed player struck by the fake's splash (FAKET): the same flick heard from it
    'bled': ('crazy_diamond_blood_flick', 3, r'their T on me at (\d+): splash=\w+@([0-9.]+),'),
    # (2.182.0) Crazy Diamond's H: the ground's smash, 8 ticks in (DiamondBreak's cue at BREAK-0.05 s), the smash's age
    # the first field of the shots' line ('age,reached,thrown,...'); and the filmed player's own fall under a stand-in's H
    'smash': ('crazy_diamond_break_smash', 8, r'diamond H at (\d+): ([0-9.]+),'),
    'smashed': ('crazy_diamond_break_smash', 8, r'their H on me at (\d+): ([0-9.]+),'),
    # (2.187.0) Crazy Diamond's call as Q brings it out: the entry's first, the tick before its line in the log
    'dcall': ('crazy_diamond_summon', -1, r'call sound crazy_diamond_summon at (\d+)'),
    # (2.188.0) Gold Experience's call as Q brings it out, the same way
    'gcall': ('gold_experience_summon', -1, r'call sound gold_experience_summon at (\d+)'),
    # (2.224.0) Stone Free's call as Q brings it out: on its line's own tick (StonePresence ticks before the line is written)
    'scall': ('stone_free_summon', 0, r'call sound stone_free_summon at (\d+)'),
    # and the sound of it going back, the same way (a later stretch of the entry laid by its own sound)
    'sgone': ('star_platinum_dismiss', 0, r'call sound star_platinum_dismiss at (\d+)'),
    # (2.211.0) Stone Free's H: a blow stopped by its Möbius strip, the tick the shots' line first counts one slid
    # ('on,clock,taken,slid,drawn slides,...': on 0 from then, the blow letting it go at once) and draws it (an entry's
    # first lines still hold the entry before's strip, slid 1 but drawn 0), and its going round from its start
    'mobius': ('stone_free_mobius_block', 0, r'stone M at (\d+): [01],[0-9.]+,[0-9.]+,1,[1-9]'),
    'mcirc': ('stone_free_mobius_circulate', 0, r'stone M at (\d+): 1,([0-9.]+),'),
    # (2.235.0) King Crimson's R: the blow's sound, 10 ticks into the punch (its age the first field), and the time going,
    # 7 ticks into the hold
    'crimson': ('star_platinum_heavy_hit', 10, r'crimson R at (\d+): punch (0\.\d+),'),
    'erase': ('king_crimson_erase', 7, r'crimson R at (\d+): punch [^\n]*?, erase (0\.\d+),'),
}


def begun(path, entry, pattern):
    """The tick of the shot's clock the skill began on, from the run's log: the entry's part of it, its first line of the skill."""
    name, _, k = entry.partition('.')
    with open(path, encoding='utf8') as fh:
        parts = re.split(r'(?m)^%s at \d+$' % re.escape(name), fh.read())
    part = parts[int(k) if k else 1]
    m = re.search(pattern, part)
    if m is None:
        return None
    # (a moment's own tick, with no age: the swat)
    return int(m.group(1)) if m.lastindex == 1 else math.ceil(int(m.group(1)) - float(m.group(2)) * 20 - 1e-3)


if __name__ == '__main__':
    if len(sys.argv) < 9 or sys.argv[8] not in KINDS:
        sys.exit(__doc__)
    sound, lead, pattern = KINDS[sys.argv[8]]
    # (mux_heavy asks for the sound run's start first, then the film run's)
    logs = [os.path.join(sys.argv[1], 'log.txt'), os.path.join(sys.argv[2], 'log.txt')]
    main({'lead': lead, 'file': sound + '.ogg', 'sound': 'celestialfall:' + sound, 'name': sound, 'clock': sys.argv[8] == 'sever',
          'stereo': sys.argv[8] in ('mobius', 'mcirc'),
          'start': lambda stand: begun(logs.pop(0), sys.argv[3], pattern)})
