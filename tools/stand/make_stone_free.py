"""Stone Free's stances (2.197.0, user request: "스톤프리도 다른 스탠드들 처럼 생기를 넣어주자") for its two bodies: its own
look (2.230.0: the body sculpted out of blocks, tools/stand/sculpt_stone_free.py) and its skin "픽셀" (its own look from
2.189.0 to 2.229.0: the model the user made, tools/stand/import_stone_free.py, whose bones, cubes and texture stay as they
are: a bone turns whole about its own pivot, so its joints do not bend, they hinge). Both have the same joints in the same
places, so one set of stances turns either (its own look has no fingers and no feet: what a stance says of those is the
skin's alone).

usage: python3 tools/stand/make_stone_free.py [ASSETS]

Writes stands/stone_free_poses.json (stance -> bone -> {"rot": degrees as Blockbench writes a turn, "pos": units}) and, for
each body, stands/stone_free_points.json and stands/stone_free_pixel_points.json (per stance: its lowest point and where its
hands and feet are, in units from its feet at rest, the model facing -z, its right at -x: for the tests, and its own look's
for the effects of its skills). A turn of +x tips a bone's top forward and swings a hanging
one back; +y turns it to its own right; +z takes the right arm out (the left in) and tips the spine to its right.

The stances (mine to choose; the user asked only that it be given life as the other stands are):
  idle    floating at rest: its weight on its right hip, its right hand on that hip, its left arm hanging loose with
          its fingers half curled, its left knee a little bent, its chin up: Jolyne's cool, at ease but watching
  hero    the pose it opens into as it comes out: its right fist thrown up beside its head, its left arm flung out and
          down with its fingers spread (where its threads would fly from), its chest out, its left knee lifted
  summon  curled up as it comes out of its user and goes back: its forearms crossed before its chest, its knees drawn
          up, its head down

Its rush's (2.199.0, user request: "러쉬부터 만들자"; mine to choose as well, after the other stands' rushes):
  guard       before and after its fists fly: turned a little side on, leaning in, both fists up before its chest, its
              chin down, its legs trailing behind it
  rush_l      a left straight thrown from that guard: its hips, waist and chest turned into it, its left arm straight
              out ahead at chest height, its right fist drawn back to its ribs, its head still looking ahead
  rush_l_hi   the same thrown high (at a head): it rises a little and leans back
  rush_l_lo   the same thrown low (at a belly): it sinks a little and leans in
  rush_r, rush_r_hi, rush_r_lo   the right arm's, mirrored
For each of these the points file also has "fist": the far end of each hand's knuckles (what a blow lands with).

Its strong punch's (2.200.0, user request: "R스킬 강펀치 ... 팔 중간이 실로 변하고 늘려서 주먹이 적을 맞추는거야"; the
stances are mine to choose):
  punch_wind  wound up: sunk on its knees and turned far to its right, its right fist drawn back beside its ribs with
              the elbow behind it, its left hand held out ahead as a sight, its head still looking where the blow goes
  punch       thrown: its whole body turned the other way into its right arm, which is straight out ahead of it and
              level (elbow and wrist straight, so the arm is one line from shoulder to knuckles: the game points that
              line at whom the punch is thrown at and runs its middle out as string, client StoneFreeRenderer), its
              left fist back at its ribs, its legs trailing
Its severing thread's (2.205.0, user request: "T스킬 실을 날려서 적을 맞추면 묶고 팔이나 다리를 절단"; the stances are
mine to choose):
  sever_cast  the thread thrown: turned into its right arm, which is straight out ahead of it and level with its hand
              open and its fingers spread (the thread runs out from them), its left arm flung back and out, its legs
              trailing
  sever_pull  the thread wrenched tight (as it cuts): leaning back and turned to its right, its right fist dragged back
              past its shoulder with the elbow high behind it, its left hand out ahead and low where the thread ran,
              its left knee up, its head still on whom the thread holds
Its lasso's (2.209.0, its H, the user's own: the loop thrown, whom it catches swung round twice and slammed down; the
stances are mine to choose):
  lasso_throw the loop thrown: turned into its right arm, which is whipped out ahead of it and a little up with its hand
              open (the loop leaves it), its left arm flung back and out, its legs trailing
  lasso_swing the swing: risen, its right arm straight up over its head with the fist closed on the thread, its left arm
              out to its side for balance, leaning back from whom it swings, its head on them, its legs braced apart
  lasso_slam  the slam: its right arm brought down hard before it, its body bent over it, its left fist drawn in, its
              right knee up
Its basic attack's (2.222.0, user request: "평타 만들자 이제", "실 없이 주먹만"; the stances are mine to choose), each punch
loaded and thrown (client StoneCombo goes guard -> load -> strike -> guard):
  jab_wind, jab        a short coil, its left fist drawn back to its chin; snapped straight out at a face
  cross_wind, cross    coiled the other way, its right fist at its ribs; turned right through into its right arm
  hook_wind, hook      dipped to its left, its left elbow up and out; swung round hard, the left arm bent level
  finish_wind, finish  wound up high and back on one leg, its right fist past its ear; driven through with its whole body
It also writes stands/stone_free_pixel_threads.json, what the string of its strong punch is laid out by on the model the
user made (client StoneThreads; 2.201.0: one thread, wound on the arm's two ends, "실을 한 줄로 만들어"; its own look's is
written by the tool that sculpts it): "arm", the units from the right shoulder to the
knuckles with the arm straight, and from the shoulder to where the upper arm ends and the forearm begins (where the
thread runs out between); and "wound", round what the thread is wound at each of those ends: the box of the arm's own
cubes there (those lying along a quarter or more of the WOUND units from the end, plates and studs thinner than THIN
left out), as [x, z, half its
width, half its depth] from the arm's own axis (its shoulder's pivot), in units, the model's own axes. The thread's
own picture is tools/stand/make_stone_thread.py's; the model and its texture are only read.
"""
import json
import math
import struct
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import preview_geo  # noqa: E402
from sculpt import VERTEX  # noqa: E402

ROOT = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parents[2] / 'src/main/resources/assets/celestialfall'
NAME, SKIN = 'stone_free', 'stone_free_pixel'
FINGERS = ('index', 'middle', 'ring', 'little')


def hand(side, curl, thumb=0.0, spread=0.0):
    """A hand's fingers: each curled {@code curl} degrees toward its palm (the little finger a little more), the thumb
    {@code thumb} out from them (less than nothing: folded over them), the fingers fanned {@code spread} degrees apart."""
    s = 1 if side == 'right' else -1
    out = {}
    for i, f in enumerate(FINGERS):
        out[f'{side}_{f}'] = {'rot': (curl * (1 + .08 * i), 0, s * spread * (i - 1.5))}
    out[f'{side}_thumb'] = {'rot': (curl * .45, 0, -s * thumb)}
    return out


POSES = {
    'idle': {
        'root': {'pos': (0, 3.0, 0)},
        'body': {'rot': (2, 7, 5)},
        'waist': {'rot': (1, -3, -4)},
        'chest': {'rot': (-5, -3, -4)},
        'neck': {'rot': (2, -3, 1)},
        'head': {'rot': (-3, -9, 3)},
        # its right hand on its hip, the elbow out
        'right_arm': {'rot': (14, 0, 42)},
        'right_forearm': {'rot': (-12, 0, -78)},
        'right_hand': {'rot': (0, 0, -14)},
        **hand('right', 38, 6),
        # its left arm hanging loose, a little out and forward, its fingers half curled
        'left_arm': {'rot': (-6, 0, -9)},
        'left_forearm': {'rot': (-20, 0, 4)},
        'left_hand': {'rot': (-8, 0, 0)},
        **hand('left', 26, 8, 3),
        # its weight on its right leg, the left knee bent, both feet hanging
        'right_leg': {'rot': (3, 0, -2)},
        'right_shin': {'rot': (8, 0, 0)},
        'right_foot': {'rot': (22, 0, 0)},
        'left_leg': {'rot': (-20, 0, -8)},
        'left_shin': {'rot': (34, 0, 0)},
        'left_foot': {'rot': (28, 0, 0)},
    },
    'hero': {
        'root': {'pos': (0, 3.4, 0)},
        'body': {'rot': (-4, -14, -3)},
        'waist': {'rot': (-4, -8, 3)},
        'chest': {'rot': (-10, -8, 4)},
        'neck': {'rot': (-4, 8, 0)},
        'head': {'rot': (-10, 16, -3)},
        # its right fist thrown up beside its head
        'right_arm': {'rot': (-8, 0, 150)},
        'right_forearm': {'rot': (0, 0, -30)},
        **hand('right', 88, -35),
        # its left arm flung out and down, its fingers spread
        'left_arm': {'rot': (18, 0, -62)},
        'left_forearm': {'rot': (-8, 0, -10)},
        'left_hand': {'rot': (-12, 0, -8)},
        **hand('left', 4, 25, 11),
        'right_leg': {'rot': (14, 0, 7)},
        'right_shin': {'rot': (16, 0, 0)},
        'right_foot': {'rot': (30, 0, 0)},
        'left_leg': {'rot': (-52, 0, -6)},
        'left_shin': {'rot': (74, 0, 0)},
        'left_foot': {'rot': (26, 0, 0)},
    },
    'summon': {
        'root': {'pos': (0, 2.5, 0)},
        'body': {'rot': (8, 0, 0)},
        'waist': {'rot': (14, 0, 0)},
        'chest': {'rot': (12, 0, 0)},
        'neck': {'rot': (6, 0, 0)},
        'head': {'rot': (16, 0, 0)},
        # its forearms crossed before its chest
        'right_arm': {'rot': (-62, -34, 0)},
        'right_forearm': {'rot': (-96, 0, 0)},
        **hand('right', 88, -35),
        'left_arm': {'rot': (-50, 30, 0)},
        'left_forearm': {'rot': (-100, 0, 0)},
        **hand('left', 88, -35),
        'right_leg': {'rot': (-64, 0, 5)},
        'right_shin': {'rot': (98, 0, 0)},
        'right_foot': {'rot': (28, 0, 0)},
        'left_leg': {'rot': (-50, 0, -5)},
        'left_shin': {'rot': (92, 0, 0)},
        'left_foot': {'rot': (28, 0, 0)},
    },
}

# ---- the rush's stances (2.199.0) ----
FIST = (88, -35)
# How far the hips, the waist and the chest turn into a blow (degrees each, to the side the arm is on), how high the
# stances float over the guard (units) and how far the spine leans into them (degrees), for a blow at the middle, high, low.
TURN = (6, 10, 16)
RISE = {'': 0.0, '_hi': .5, '_lo': -.9}
DIP = {'': 0.0, '_hi': -5.0, '_lo': 8.0}
# Where a blow goes: degrees up from level, as the stand's fists fly from its shoulder.
AIM = {'': -9.0, '_hi': 3.0, '_lo': -21.0}
LEGS = {
    # trailing behind it as it leans in: the left knee drawn up a little, the right leg long
    'right_leg': {'rot': (20, 0, 3)},
    'right_shin': {'rot': (14, 0, 0)},
    'right_foot': {'rot': (34, 0, 0)},
    'left_leg': {'rot': (-16, 0, -5)},
    'left_shin': {'rot': (46, 0, 0)},
    'left_foot': {'rot': (30, 0, 0)},
}


def arm_to(spine, direction, roll=0.0):
    """The turn of an upper arm (a child of the chest) that points it along {@code direction} (model space: front -z,
    up +y) whatever the spine's turns are ({@code spine}: the body's, the waist's and the chest's, outermost first)."""
    R = np.eye(3)
    for r in spine:
        R = R @ preview_geo.rot_matrix(r)
    d = R.T @ (np.array(direction, dtype=np.float64) / np.linalg.norm(direction))
    # a hanging arm turned (rx, ry, 0) points along (sin ry sin rx, -cos rx, cos ry sin rx)
    rx = -math.degrees(math.acos(max(-1.0, min(1.0, -d[1]))))
    ry = math.degrees(math.atan2(-d[0], -d[2]))
    return (round(rx, 2), round(ry, 2), roll)


def rush_stance(side, where):
    """A straight thrown with the {@code side} arm at the middle (''), high ('_hi') or low ('_lo')."""
    s = 1 if side == 'left' else -1  # the way its spine turns to bring that shoulder forward (+y: to its own right)
    other = 'right' if side == 'left' else 'left'
    dip = DIP[where]
    spine = ((10 + .3 * dip, s * TURN[0], 0), (7 + .3 * dip, s * TURN[1], 0), (5 + .4 * dip, s * TURN[2], -s * 3))
    pitch = math.radians(AIM[where])
    return {
        'root': {'pos': (0, 3.0 + RISE[where], -1.4)},
        'body': {'rot': spine[0]},
        'waist': {'rot': spine[1]},
        'chest': {'rot': spine[2]},
        # its head still looks where its fists go
        'neck': {'rot': (-8 - .4 * dip, -s * 12, 0)},
        'head': {'rot': (-10 - .5 * dip, -s * 17, s * 2)},
        # the arm that strikes: straight out from its shoulder, drawn in a little toward the middle
        f'{side}_arm': {'rot': arm_to(spine, (-s * .1, math.sin(pitch), -math.cos(pitch)))},
        f'{side}_forearm': {'rot': (-4, 0, 0)},
        f'{side}_hand': {'rot': (-6, 0, 0)},
        **hand(side, *FIST),
        # the other: its fist drawn back beside its ribs, the elbow behind it
        f'{other}_arm': {'rot': (34, 0, s * 10)},
        f'{other}_forearm': {'rot': (-122, 0, 0)},
        f'{other}_hand': {'rot': (-6, 0, 0)},
        **hand(other, *FIST),
        **LEGS,
    }


POSES['guard'] = {
    'root': {'pos': (0, 3.0, -.9)},
    'body': {'rot': (9, 12, 0)},
    'waist': {'rot': (6, 6, 0)},
    'chest': {'rot': (6, 4, 0)},
    'neck': {'rot': (-4, -8, 0)},
    'head': {'rot': (-6, -13, 0)},
    # both fists up before its chest, the left (its far shoulder is the right) a little ahead
    'left_arm': {'rot': (-38, -6, -14)},
    'left_forearm': {'rot': (-112, 0, 0)},
    'left_hand': {'rot': (-6, 0, 0)},
    **hand('left', *FIST),
    'right_arm': {'rot': (-22, 6, 16)},
    'right_forearm': {'rot': (-128, 0, 0)},
    'right_hand': {'rot': (-6, 0, 0)},
    **hand('right', *FIST),
    **LEGS,
}
for _side, _short in (('left', 'l'), ('right', 'r')):
    for _where in ('', '_hi', '_lo'):
        POSES[f'rush_{_short}{_where}'] = rush_stance(_side, _where)

# ---- the strong punch's stances (2.200.0) ----
_WIND = ((14, 18, 0), (8, 15, 0), (4, 17, 2))
POSES['punch_wind'] = {
    'root': {'pos': (0, 2.2, .7)},
    'body': {'rot': _WIND[0]},
    'waist': {'rot': _WIND[1]},
    'chest': {'rot': _WIND[2]},
    # its head still looks where the blow goes
    'neck': {'rot': (-7, -18, 0)},
    'head': {'rot': (-9, -26, -2)},
    # the fist that strikes: drawn far back beside its ribs, the elbow behind it
    'right_arm': {'rot': (50, 0, 13)},
    'right_forearm': {'rot': (-128, 0, 0)},
    'right_hand': {'rot': (-6, 0, 0)},
    **hand('right', *FIST),
    # the other hand held out ahead of it, half open: its sight
    'left_arm': {'rot': arm_to(_WIND, (.22, -.12, -1))},
    'left_forearm': {'rot': (-16, 0, 0)},
    'left_hand': {'rot': (-24, 0, 0)},
    **hand('left', 22, 15, 9),
    # sunk on its knees
    'right_leg': {'rot': (10, 0, 5)},
    'right_shin': {'rot': (34, 0, 0)},
    'right_foot': {'rot': (30, 0, 0)},
    'left_leg': {'rot': (-34, 0, -7)},
    'left_shin': {'rot': (62, 0, 0)},
    'left_foot': {'rot': (28, 0, 0)},
}
_THROWN = ((13, -10, 0), (8, -15, 0), (5, -23, 3))
POSES['punch'] = {
    'root': {'pos': (0, 2.7, -2.6)},
    'body': {'rot': _THROWN[0]},
    'waist': {'rot': _THROWN[1]},
    'chest': {'rot': _THROWN[2]},
    'neck': {'rot': (-9, 16, 0)},
    'head': {'rot': (-11, 24, -2)},
    # the arm that strikes: one straight line from its shoulder, level, straight ahead
    'right_arm': {'rot': arm_to(_THROWN, (0, 0, -1))},
    **hand('right', *FIST),
    # the other: its fist back at its ribs
    'left_arm': {'rot': (36, 0, -11)},
    'left_forearm': {'rot': (-124, 0, 0)},
    'left_hand': {'rot': (-6, 0, 0)},
    **hand('left', *FIST),
    # trailing behind it, long
    'right_leg': {'rot': (26, 0, 3)},
    'right_shin': {'rot': (10, 0, 0)},
    'right_foot': {'rot': (36, 0, 0)},
    'left_leg': {'rot': (-12, 0, -5)},
    'left_shin': {'rot': (40, 0, 0)},
    'left_foot': {'rot': (30, 0, 0)},
}
# ---- the severing thread's stances (2.205.0) ----
_CAST = ((12, -8, 0), (7, -12, 0), (4, -18, 2))
POSES['sever_cast'] = {
    'root': {'pos': (0, 2.8, -1.9)},
    'body': {'rot': _CAST[0]},
    'waist': {'rot': _CAST[1]},
    'chest': {'rot': _CAST[2]},
    'neck': {'rot': (-8, 13, 0)},
    'head': {'rot': (-10, 19, -2)},
    # the arm that throws: straight out ahead of it and level, its hand open and its fingers spread (the thread runs
    # out from them)
    'right_arm': {'rot': arm_to(_CAST, (0, 0, -1))},
    'right_hand': {'rot': (-10, 0, 0)},
    **hand('right', 6, 28, 12),
    # the other flung back and out, its hand open
    'left_arm': {'rot': (30, 0, -48)},
    'left_forearm': {'rot': (-18, 0, -8)},
    'left_hand': {'rot': (-10, 0, -6)},
    **hand('left', 8, 22, 9),
    # trailing behind it
    'right_leg': {'rot': (24, 0, 3)},
    'right_shin': {'rot': (12, 0, 0)},
    'right_foot': {'rot': (36, 0, 0)},
    'left_leg': {'rot': (-14, 0, -5)},
    'left_shin': {'rot': (42, 0, 0)},
    'left_foot': {'rot': (30, 0, 0)},
}
_PULL = ((-6, 17, 0), (-3, 14, 0), (-5, 16, -3))
POSES['sever_pull'] = {
    'root': {'pos': (0, 2.9, .9)},
    'body': {'rot': _PULL[0]},
    'waist': {'rot': _PULL[1]},
    'chest': {'rot': _PULL[2]},
    # its head still looks at whom the thread holds
    'neck': {'rot': (2, -17, 0)},
    'head': {'rot': (0, -26, 2)},
    # the hand that holds the thread: wrenched back past its shoulder, the elbow high behind it, a fist
    'right_arm': {'rot': (44, 0, 40)},
    'right_forearm': {'rot': (-116, 0, 0)},
    'right_hand': {'rot': (-8, 0, 0)},
    **hand('right', *FIST),
    # the other out ahead of it and low, half open: where the thread ran through
    'left_arm': {'rot': arm_to(_PULL, (.25, -.4, -1))},
    'left_forearm': {'rot': (-12, 0, 0)},
    'left_hand': {'rot': (-14, 0, 0)},
    **hand('left', 30, 12, 6),
    # braced: its left knee up ahead of it, its right leg long behind
    'right_leg': {'rot': (18, 0, 6)},
    'right_shin': {'rot': (8, 0, 0)},
    'right_foot': {'rot': (30, 0, 0)},
    'left_leg': {'rot': (-44, 0, -6)},
    'left_shin': {'rot': (58, 0, 0)},
    'left_foot': {'rot': (24, 0, 0)},
}
# ---- the lasso's stances (2.209.0; 2.210.0 its whole body in each: "모션도 별로고") ----
_WIND = ((2, 10, 0), (0, 14, 0), (-6, 20, -4))
POSES['lasso_wind'] = {
    'root': {'pos': (0, 2.8, -.2)},
    'body': {'rot': _WIND[0]},
    'waist': {'rot': _WIND[1]},
    'chest': {'rot': _WIND[2]},
    # its head still on where it throws
    'neck': {'rot': (-4, -14, 0)},
    'head': {'rot': (-6, -22, 2)},
    # the arm that throws: drawn up and back past its head, its elbow bent, the loop in its open hand
    'right_arm': {'rot': arm_to(_WIND, (-.45, .75, .45))},
    'right_forearm': {'rot': (-70, 0, 0)},
    'right_hand': {'rot': (-20, 0, 0)},
    **hand('right', 30, 30, 10),
    # the other held out ahead of it at whom it throws for
    'left_arm': {'rot': arm_to(_WIND, (.25, .05, -1))},
    'left_forearm': {'rot': (-18, 0, 0)},
    'left_hand': {'rot': (-10, 0, 0)},
    **hand('left', 20, 20, 8),
    # its weight back on its right leg, its left foot ahead
    'right_leg': {'rot': (14, 0, 8)},
    'right_shin': {'rot': (22, 0, 0)},
    'right_foot': {'rot': (20, 0, 0)},
    'left_leg': {'rot': (-28, 0, -8)},
    'left_shin': {'rot': (26, 0, 0)},
    'left_foot': {'rot': (14, 0, 0)},
}
_TOSS = ((16, -14, 0), (10, -18, 0), (6, -24, 3))
POSES['lasso_throw'] = {
    'root': {'pos': (0, 2.8, -2.4)},
    'body': {'rot': _TOSS[0]},
    'waist': {'rot': _TOSS[1]},
    'chest': {'rot': _TOSS[2]},
    'neck': {'rot': (-12, 16, 0)},
    'head': {'rot': (-14, 22, -2)},
    # the arm that throws: whipped out ahead of it and a little up, its hand open (the loop leaves it)
    'right_arm': {'rot': arm_to(_TOSS, (-.05, .22, -1))},
    'right_forearm': {'rot': (-2, 0, 0)},
    'right_hand': {'rot': (-14, 0, 0)},
    **hand('right', 10, 26, 12),
    # the other flung back and out, its hand open
    'left_arm': {'rot': (40, 0, -55)},
    'left_forearm': {'rot': (-24, 0, -8)},
    'left_hand': {'rot': (-10, 0, -6)},
    **hand('left', 8, 22, 9),
    # lunging after it: its right leg long behind, its left knee bent ahead
    'right_leg': {'rot': (30, 0, 4)},
    'right_shin': {'rot': (16, 0, 0)},
    'right_foot': {'rot': (40, 0, 0)},
    'left_leg': {'rot': (-40, 0, -6)},
    'left_shin': {'rot': (54, 0, 0)},
    'left_foot': {'rot': (22, 0, 0)},
}
_HAUL = ((-16, 0, 0), (-6, 0, 0), (-4, 0, 0))
POSES['lasso_swing'] = {
    'root': {'pos': (0, 2.4, 1.0)},
    'body': {'rot': _HAUL[0]},
    'waist': {'rot': _HAUL[1]},
    'chest': {'rot': _HAUL[2]},
    # its head up, on whom it swings
    'neck': {'rot': (10, 0, 0)},
    'head': {'rot': (12, 0, 0)},
    # both arms out ahead of it at whom it swings, its fists together on the thread
    'right_arm': {'rot': arm_to(_HAUL, (.17, .1, -1))},
    'right_forearm': {'rot': (-10, 0, 0)},
    'right_hand': {'rot': (-4, 0, 0)},
    **hand('right', *FIST),
    'left_arm': {'rot': arm_to(_HAUL, (-.17, .1, -1))},
    'left_forearm': {'rot': (-10, 0, 0)},
    'left_hand': {'rot': (-4, 0, 0)},
    **hand('left', *FIST),
    # braced wide, sat back into it (its legs hang from its body: turned back under it as it leans back)
    'right_leg': {'rot': (-6, 0, 16)},
    'right_shin': {'rot': (38, 0, 0)},
    'right_foot': {'rot': (4, 0, 0)},
    'left_leg': {'rot': (-6, 0, -16)},
    'left_shin': {'rot': (38, 0, 0)},
    'left_foot': {'rot': (4, 0, 0)},
}
_SPIN = ((-28, 0, 0), (-10, 0, 0), (-6, 0, 0))
POSES['lasso_spin'] = {
    'root': {'pos': (0, 1.8, 2.0)},
    'body': {'rot': _SPIN[0]},
    'waist': {'rot': _SPIN[1]},
    'chest': {'rot': _SPIN[2]},
    'neck': {'rot': (16, 0, 0)},
    'head': {'rot': (18, 0, 0)},
    # its arms straight out at whom it swings, hauling on the thread with all its weight
    'right_arm': {'rot': arm_to(_SPIN, (.12, .2, -1))},
    'right_forearm': {'rot': (-2, 0, 0)},
    'right_hand': {'rot': (-2, 0, 0)},
    **hand('right', *FIST),
    'left_arm': {'rot': arm_to(_SPIN, (-.12, .2, -1))},
    'left_forearm': {'rot': (-2, 0, 0)},
    'left_hand': {'rot': (-2, 0, 0)},
    **hand('left', *FIST),
    # wider, sat lower, its heels dug in ahead of it
    'right_leg': {'rot': (-8, 0, 22)},
    'right_shin': {'rot': (52, 0, 0)},
    'right_foot': {'rot': (-6, 0, 0)},
    'left_leg': {'rot': (-8, 0, -22)},
    'left_shin': {'rot': (52, 0, 0)},
    'left_foot': {'rot': (-6, 0, 0)},
}
_HEAVE = ((-18, 0, 0), (-10, 0, 0), (-12, 0, 0))
POSES['lasso_heave'] = {
    'root': {'pos': (0, 4.2, .6)},
    'body': {'rot': _HEAVE[0]},
    'waist': {'rot': _HEAVE[1]},
    'chest': {'rot': _HEAVE[2]},
    'neck': {'rot': (-6, 0, 0)},
    'head': {'rot': (-14, 0, 0)},
    # both arms heaved up over its head and back, its fists together on the thread
    'right_arm': {'rot': arm_to(_HEAVE, (.1, 1, .4))},
    'right_forearm': {'rot': (-12, 0, 0)},
    'right_hand': {'rot': (-4, 0, 0)},
    **hand('right', *FIST),
    'left_arm': {'rot': arm_to(_HEAVE, (-.1, 1, .4))},
    'left_forearm': {'rot': (-12, 0, 0)},
    'left_hand': {'rot': (-4, 0, 0)},
    **hand('left', *FIST),
    # risen up on its toes, its legs long
    'right_leg': {'rot': (12, 0, 6)},
    'right_shin': {'rot': (8, 0, 0)},
    'right_foot': {'rot': (34, 0, 0)},
    'left_leg': {'rot': (16, 0, -6)},
    'left_shin': {'rot': (6, 0, 0)},
    'left_foot': {'rot': (34, 0, 0)},
}
_SMASH = ((34, 0, 0), (22, 0, 0), (16, 0, 0))
POSES['lasso_slam'] = {
    'root': {'pos': (0, 1.6, -2.2)},
    'body': {'rot': _SMASH[0]},
    'waist': {'rot': _SMASH[1]},
    'chest': {'rot': _SMASH[2]},
    'neck': {'rot': (-14, 0, 0)},
    'head': {'rot': (-12, 0, 0)},
    # both arms brought down hard before it, its fists together on the thread
    'right_arm': {'rot': arm_to(_SMASH, (.12, -.75, -1))},
    'right_forearm': {'rot': (-4, 0, 0)},
    'right_hand': {'rot': (-6, 0, 0)},
    **hand('right', *FIST),
    'left_arm': {'rot': arm_to(_SMASH, (-.12, -.75, -1))},
    'left_forearm': {'rot': (-4, 0, 0)},
    'left_hand': {'rot': (-6, 0, 0)},
    **hand('left', *FIST),
    # lunged down into it: its right knee up ahead, its left leg long behind
    'right_leg': {'rot': (-62, 0, 8)},
    'right_shin': {'rot': (70, 0, 0)},
    'right_foot': {'rot': (18, 0, 0)},
    'left_leg': {'rot': (-6, 0, -8)},
    'left_shin': {'rot': (34, 0, 0)},
    'left_foot': {'rot': (36, 0, 0)},
}
# (2.212.0) Its beatdown's naming (the user's clip, where it gets its name: "스톤 프리", mirrored to its own side of its
# user): standing at its user's right and a little behind them, leaning in to them, its left arm laid over their right
# shoulder with its hand loosely closed by their neck, its head tipped toward theirs, its right hand on its hip (idle's)
_LEAN = ((3, -10, 7), (2, -5, 5), (-3, -6, 6))
POSES['beat_lean'] = {
    'root': {'pos': (0, 2.6, 0)},
    'body': {'rot': _LEAN[0]},
    'waist': {'rot': _LEAN[1]},
    'chest': {'rot': _LEAN[2]},
    'neck': {'rot': (3, -12, 9)},
    'head': {'rot': (6, -20, 14)},
    # its left arm out over their shoulder, down onto it
    'left_arm': {'rot': arm_to(_LEAN, (.8, -.42, -.44))},
    'left_forearm': {'rot': (-24, 0, 0)},
    'left_hand': {'rot': (-16, 0, 0)},
    **hand('left', 62, -12),
    'right_arm': {'rot': (14, 0, 42)},
    'right_forearm': {'rot': (-12, 0, -78)},
    'right_hand': {'rot': (0, 0, -14)},
    **hand('right', 38, 6),
    'right_leg': {'rot': (3, 0, -2)},
    'right_shin': {'rot': (8, 0, 0)},
    'right_foot': {'rot': (22, 0, 0)},
    'left_leg': {'rot': (-14, 0, -6)},
    'left_shin': {'rot': (26, 0, 0)},
    'left_foot': {'rot': (26, 0, 0)},
}


def mirror(pose):
    """A pose mirrored left for right (its bones' turns and offsets across the model's middle: x turns kept, y and z
    turns and x offsets turned the other way, each left bone's taking its right one's and back)."""
    out = {}
    for bone, v in pose.items():
        name = 'left_' + bone[6:] if bone.startswith('right_') else 'right_' + bone[5:] if bone.startswith('left_') else bone
        w = {}
        if 'rot' in v:
            x, y, z = v['rot']
            w['rot'] = (x, -y, -z)
        if 'pos' in v:
            x, y, z = v['pos']
            w['pos'] = (-x, y, z)
        out[name] = w
    return out


# (2.216.0, the user: "원본 영상을 보고 제대로 분석하고 처음부터 다시 만들어") The clip's own: standing at its user's LEFT,
# its right arm laid over their left shoulder, its head tipped toward theirs (beat_lean mirrored).
POSES['beat_lean_l'] = mirror(POSES['beat_lean'])


# ---- its basic attack's stances (2.222.0, user request: "평타 만들자 이제"; asked and answered: "실 없이 주먹만": the four
# punches every stand throws, 1 a left jab, 2 a right straight, 3 a left hook, 4 a right with the whole body behind it that
# sends them flying; the stances are mine to choose). Each its load (coiled away from the blow) and its strike (client
# StoneCombo goes guard -> load -> strike -> guard): the jab short and snapped out, the straight turned through from the
# right foot, the hook swung round from a dip to its left with the elbow up, the fourth wound up high and back on one
# leg and driven down through with everything behind it.
def limb_to(parents, direction):
    """The turn of a limb's next part (a forearm under its upper arm, its upper arm under the spine) that points it along
    {@code direction} (model space: front -z, its left +x, up +y), whatever its parents' turns are (outermost first)."""
    return arm_to(parents, direction)


LOAD_LEGS = {
    # sunk on its knees, coiled: the left knee drawn up, the right leg under it
    'right_leg': {'rot': (14, 0, 5)},
    'right_shin': {'rot': (40, 0, 0)},
    'right_foot': {'rot': (30, 0, 0)},
    'left_leg': {'rot': (-30, 0, -7)},
    'left_shin': {'rot': (60, 0, 0)},
    'left_foot': {'rot': (24, 0, 0)},
}


def guard_fist(side, out=1.0):
    """A fist held up by its chin, the elbow down in front of its ribs ({@code out}: how far the guard's turn takes it
    out to the side)."""
    s = 1 if side == 'right' else -1
    return {f'{side}_arm': {'rot': (-24, -s * 6, s * 16 * out)}, f'{side}_forearm': {'rot': (-136, 0, 0)},
            f'{side}_hand': {'rot': (-8, 0, 0)}, **hand(side, *FIST)}


# 1, the jab: a short coil (turned a little away from it, its left fist drawn back to its chin), then snapped straight out
# at a face with its shoulder behind it, the right fist kept up at its chin
_JW = ((12, 8, 0), (8, 3, 0), (6, 2, 2))
POSES['jab_wind'] = {
    'root': {'pos': (0, 2.6, .2)},
    'body': {'rot': _JW[0]}, 'waist': {'rot': _JW[1]}, 'chest': {'rot': _JW[2]},
    'neck': {'rot': (-5, -4, 0)}, 'head': {'rot': (-7, -6, 0)},
    **guard_fist('left', .6), **guard_fist('right'),
    **LOAD_LEGS,
}
_JAB = ((14, 16, 0), (9, 12, 0), (6, 18, -3))
POSES['jab'] = {
    'root': {'pos': (0, 3.1, -3.2)},
    'body': {'rot': _JAB[0]}, 'waist': {'rot': _JAB[1]}, 'chest': {'rot': _JAB[2]},
    'neck': {'rot': (-9, -15, 0)}, 'head': {'rot': (-12, -22, 2)},
    'left_arm': {'rot': arm_to(_JAB, (-.06, math.sin(math.radians(-4)), -math.cos(math.radians(-4))))},
    'left_forearm': {'rot': (-3, 0, 0)}, 'left_hand': {'rot': (-6, 0, 0)}, **hand('left', *FIST),
    **guard_fist('right'),
    **LEGS,
}
# 2, the straight: coiled the other way (its right shoulder drawn back, the right fist at its ribs with the elbow behind
# it, the left held out ahead), then turned right through into its right arm, its right leg driven back long
_CW = ((12, 28, 0), (8, 14, 0), (6, 12, 2))
POSES['cross_wind'] = {
    'root': {'pos': (0, 2.6, .5)},
    'body': {'rot': _CW[0]}, 'waist': {'rot': _CW[1]}, 'chest': {'rot': _CW[2]},
    'neck': {'rot': (-6, -17, 0)}, 'head': {'rot': (-9, -25, 0)},
    'right_arm': {'rot': (38, 0, 12)}, 'right_forearm': {'rot': (-130, 0, 0)}, 'right_hand': {'rot': (-6, 0, 0)}, **hand('right', *FIST),
    'left_arm': {'rot': arm_to(_CW, (.2, -.18, -1))}, 'left_forearm': {'rot': (-50, 0, 0)}, 'left_hand': {'rot': (-10, 0, 0)}, **hand('left', *FIST),
    **LOAD_LEGS,
}
_CROSS = ((14, -18, 0), (9, -15, 0), (6, -21, 3))
POSES['cross'] = {
    'root': {'pos': (0, 3.0, -3.6)},
    'body': {'rot': _CROSS[0]}, 'waist': {'rot': _CROSS[1]}, 'chest': {'rot': _CROSS[2]},
    'neck': {'rot': (-9, 15, 0)}, 'head': {'rot': (-12, 22, -2)},
    'right_arm': {'rot': arm_to(_CROSS, (.06, math.sin(math.radians(-4)), -math.cos(math.radians(-4))))},
    'right_forearm': {'rot': (-3, 0, 0)}, 'right_hand': {'rot': (-6, 0, 0)}, **hand('right', *FIST),
    **guard_fist('left'),
    'right_leg': {'rot': (32, 0, 3)}, 'right_shin': {'rot': (8, 0, 0)}, 'right_foot': {'rot': (40, 0, 0)},
    'left_leg': {'rot': (-22, 0, -5)}, 'left_shin': {'rot': (42, 0, 0)}, 'left_foot': {'rot': (26, 0, 0)},
}
# 3, the hook: dipped to its left and turned away (its left elbow up and out at its shoulder, the forearm pointing ahead),
# then swung round hard to its right, the left arm bent at a right angle and level, its fist coming in across a face
_HW = ((14, -20, -6), (10, -14, -6), (6, -10, -4))
_HW_ARM = limb_to(_HW, (.86, -.12, .3))
POSES['hook_wind'] = {
    'root': {'pos': (0, 2.3, .6)},
    'body': {'rot': _HW[0]}, 'waist': {'rot': _HW[1]}, 'chest': {'rot': _HW[2]},
    'neck': {'rot': (-6, 16, 4)}, 'head': {'rot': (-9, 24, 5)},
    'left_arm': {'rot': _HW_ARM},
    'left_forearm': {'rot': limb_to(_HW + (_HW_ARM,), (.15, .1, -1))}, 'left_hand': {'rot': (-6, 0, 0)}, **hand('left', *FIST),
    **guard_fist('right'),
    **LOAD_LEGS,
}
_HOOK = ((14, 26, 4), (9, 18, 3), (6, 20, 0))
_HOOK_ARM = limb_to(_HOOK, (.62, -.04, -.78))
POSES['hook'] = {
    'root': {'pos': (0, 2.9, -2.6)},
    'body': {'rot': _HOOK[0]}, 'waist': {'rot': _HOOK[1]}, 'chest': {'rot': _HOOK[2]},
    'neck': {'rot': (-9, -24, 0)}, 'head': {'rot': (-12, -34, 0)},
    'left_arm': {'rot': _HOOK_ARM},
    'left_forearm': {'rot': limb_to(_HOOK + (_HOOK_ARM,), (-.82, .02, -.57))}, 'left_hand': {'rot': (-6, 0, 0)}, **hand('left', *FIST),
    **guard_fist('right'),
    'right_leg': {'rot': (28, 0, 9)}, 'right_shin': {'rot': (22, 0, 0)}, 'right_foot': {'rot': (40, 0, 0)},
    'left_leg': {'rot': (-28, 0, -5)}, 'left_shin': {'rot': (34, 0, 0)}, 'left_foot': {'rot': (14, 0, 0)},
}
# 4, the finisher: wound up high and back on one leg (turned far to its right and leaning back, its right fist drawn
# back past its ear with the elbow behind, its left arm out ahead as a sight, its left knee up), then driven down through
# with its whole body (lunged far forward and bent over it, its right arm straight out and level, the left fist pulled
# back to its hip, its right leg straight out behind)
_FW = ((-6, 34, 0), (-4, 18, 2), (-4, 16, 4))
_FW_ARM = limb_to(_FW, (-.36, -.1, .93))
POSES['finish_wind'] = {
    'root': {'pos': (0, 3.6, 1.6)},
    'body': {'rot': _FW[0]}, 'waist': {'rot': _FW[1]}, 'chest': {'rot': _FW[2]},
    'neck': {'rot': (2, -21, 0)}, 'head': {'rot': (4, -31, 0)},
    'right_arm': {'rot': _FW_ARM},
    'right_forearm': {'rot': limb_to(_FW + (_FW_ARM,), (.1, .8, -.6))}, 'right_hand': {'rot': (-6, 0, 0)}, **hand('right', *FIST),
    'left_arm': {'rot': arm_to(_FW, (.28, -.08, -1))}, 'left_forearm': {'rot': (-16, 0, 0)}, 'left_hand': {'rot': (-22, 0, 0)},
    **hand('left', 22, 15, 9),
    'right_leg': {'rot': (10, 0, 8)}, 'right_shin': {'rot': (56, 0, 0)}, 'right_foot': {'rot': (34, 0, 0)},
    'left_leg': {'rot': (-54, 0, -6)}, 'left_shin': {'rot': (78, 0, 0)}, 'left_foot': {'rot': (16, 0, 0)},
}
_FIN = ((24, -26, 0), (12, -14, 0), (8, -14, 3))
POSES['finish'] = {
    'root': {'pos': (0, 2.5, -4.8)},
    'body': {'rot': _FIN[0]}, 'waist': {'rot': _FIN[1]}, 'chest': {'rot': _FIN[2]},
    'neck': {'rot': (-15, 18, 0)}, 'head': {'rot': (-19, 25, 0)},
    'right_arm': {'rot': arm_to(_FIN, (.04, math.sin(math.radians(-6)), -math.cos(math.radians(-6))))},
    'right_forearm': {'rot': (-2, 0, 0)}, 'right_hand': {'rot': (-6, 0, 0)}, **hand('right', *FIST),
    'left_arm': {'rot': (40, 0, -12)}, 'left_forearm': {'rot': (-118, 0, 0)}, 'left_hand': {'rot': (-6, 0, 0)}, **hand('left', *FIST),
    'right_leg': {'rot': (54, 0, 6)}, 'right_shin': {'rot': (4, 0, 0)}, 'right_foot': {'rot': (46, 0, 0)},
    'left_leg': {'rot': (-50, 0, -4)}, 'left_shin': {'rot': (40, 0, 0)}, 'left_foot': {'rot': (6, 0, 0)},
}
ORDER = ('idle', 'hero', 'summon', 'guard', 'rush_l', 'rush_l_hi', 'rush_l_lo', 'rush_r', 'rush_r_hi', 'rush_r_lo', 'punch_wind', 'punch', 'sever_cast',
         'sever_pull', 'lasso_throw', 'lasso_swing', 'lasso_slam', 'lasso_wind', 'lasso_spin', 'lasso_heave',
         'beat_lean', 'beat_lean_l', 'jab_wind', 'jab', 'cross_wind', 'cross', 'hook_wind', 'hook', 'finish_wind', 'finish')
# The thread the arm of the model the user made runs out on is wound round the arm's two ends: how far up each end (units),
# and how thin a cube (a plate, a stud) is left out of what it is wound round.
WOUND = .9
THIN = .4


def threads(geo):
    """The arm's lengths and what the thread is wound round at its two ends (see the top of this file)."""
    g = geo['minecraft:geometry'][0]
    bones = {b['name']: b for b in g['bones']}
    pivot = bones['right_arm']['pivot']
    shoulder = pivot[1]
    upper = min(c['origin'][1] for c in bones['right_arm']['cubes'] if min(c['size']) >= 1)
    fore = max(c['origin'][1] + c['size'][1] for c in bones['right_forearm']['cubes'] if min(c['size']) >= 1)
    knuckles = min(c['origin'][1] for c in bones['right_hand']['cubes'])

    def box(cubes, low, high):
        # (a cube counts if it lies along a quarter of the wound stretch or more: one that only just reaches into it does not)
        inside = [c for c in cubes if min(c['size']) >= THIN and min(high, c['origin'][1] + c['size'][1]) - max(low, c['origin'][1]) >= (high - low) / 4]
        x0, x1 = min(c['origin'][0] for c in inside), max(c['origin'][0] + c['size'][0] for c in inside)
        z0, z1 = min(c['origin'][2] for c in inside), max(c['origin'][2] + c['size'][2] for c in inside)
        return [round((x0 + x1) / 2 - pivot[0], 4), round((z0 + z1) / 2 - pivot[2], 4), round((x1 - x0) / 2, 4), round((z1 - z0) / 2, 4)]
    return {'arm': {'knuckles': round(shoulder - knuckles, 4), 'upper_end': round(shoulder - upper, 4), 'forearm_top': round(shoulder - fore, 4)},
            'wound': {'units': WOUND, 'upper': box(bones['right_arm']['cubes'], upper, upper + WOUND),
                      'forearm': box(bones['right_forearm']['cubes'], fore - WOUND, fore)}}


def placing(geo, pose):
    """Where a stance takes what a bone of the skeleton carries: for a bone's name, a function of a place (n x 3 or 3)."""
    bones = {b['name']: b for b in geo['minecraft:geometry'][0]['bones']}

    def chain(name):
        b = bones[name]
        extra = pose.get(name, {})
        R = preview_geo.rot_matrix(extra.get('rot', (0, 0, 0)))
        piv = np.array(b['pivot'], dtype=np.float64)
        off = np.array(extra.get('pos', (0, 0, 0)), dtype=np.float64)
        here = lambda p, R=R, piv=piv, off=off: off + piv + (p - piv) @ R.T  # noqa: E731
        if 'parent' in b:
            up = chain(b['parent'])
            return lambda p: up(here(p))
        return here
    return chain


def shoulders(geo, chain):
    pivots = {b['name']: np.array(b['pivot'], dtype=np.float64) for b in geo['minecraft:geometry'][0]['bones']}
    return {f'{side}_shoulder': written(chain(f'{side}_arm')(pivots[f'{side}_arm'])) for side in ('right', 'left')}


def written(place):
    return [round(float(v), 4) for v in place]


def load_body(path):
    """The sculpted body (client GoldExperienceMesh reads the same file): its bones' names, every vertex where it is at rest
    (the geo.json's units), its bones and how much of it each carries, and its quads."""
    data = path.read_bytes()
    if data[:4] != b'GEM2':
        raise ValueError('not a stand body made of quads: ' + str(path))
    (count,) = struct.unpack_from('>i', data, 4)
    at, names = 8, []
    for _ in range(count):
        (n,) = struct.unpack_from('>H', data, at)
        names.append(data[at + 2:at + 2 + n].decode('ascii'))
        at += 2 + n
    (n,) = struct.unpack_from('>i', data, at)
    v = np.frombuffer(data, VERTEX, n, at + 4)
    return names, v['p'][:, :3].astype(np.float64) * np.array([-16, 16, 16]), v['b'].astype(np.int64), v['w'].astype(np.float64)


# where its own look's fist ends, on the middle of its arm (units), and how high up its shin the block it ends in goes
FIST_END, FOOT_TOP = 12.0, 3.25


def body_points(geo, body, pose):
    """Where a stance puts its own look (as points does the user's model): every vertex moved by its bones as their weights
    share it (blended matrices: near enough the game's dual quaternions for where it ends)."""
    chain = placing(geo, pose)
    names, rest, bones, weights = body
    out = np.zeros_like(rest)
    for i, name in enumerate(names):
        w = np.where(bones == i, weights, 0.0).sum(1)
        on = w > 0
        if on.any():
            out[on] += w[on, None] * chain(name)(rest[on])
    most = np.array(names)[bones[np.arange(len(rest)), weights.argmax(1)]]

    def middle(on):
        return written((out[on].min(0) + out[on].max(0)) / 2)
    side = {'left': 1, 'right': -1}
    return {'lowest': round(float(out[:, 1].min()), 4),
            **{f'{s}_fist': written(chain(f'{s}_hand')(np.array([x * abs(rest_pivot(geo, f'{s}_hand')[0]), FIST_END, 0.0]))) for s, x in side.items()},
            **{f'{s}_hand': middle(most == f'{s}_hand') for s in side},
            **{f'{s}_foot': middle((most == f'{s}_shin') & (rest[:, 1] <= FOOT_TOP)) for s in side},
            'head': middle(most == 'head'), 'chest': middle(most == 'chest'), **shoulders(geo, chain)}


def rest_pivot(geo, name):
    return next(b['pivot'] for b in geo['minecraft:geometry'][0]['bones'] if b['name'] == name)


def points(geo, pose):
    """Where the stance puts the model the user made: every cube's corners through its bones' turns (as the game's model
    sets them)."""
    g = geo['minecraft:geometry'][0]
    bones = {b['name']: b for b in g['bones']}
    chain = placing(geo, pose)
    lowest, centre = float('inf'), {}
    for b in g['bones']:
        to = chain(b['name'])
        corners = []
        for c in b.get('cubes', []):
            o, s = np.array(c['origin'], dtype=np.float64), np.array(c['size'], dtype=np.float64)
            for i in range(8):
                corners.append(to(o + s * [(i >> 0) & 1, (i >> 1) & 1, (i >> 2) & 1]))
        if corners:
            corners = np.array(corners)
            lowest = min(lowest, float(corners[:, 1].min()))
            centre[b['name']] = [round(float(v), 4) for v in (corners.min(axis=0) + corners.max(axis=0)) / 2]
    # the far end of each hand along its arm (its knuckles as a fist: what a blow lands with)
    fist = {}
    for side in ('left', 'right'):
        b = bones[f'{side}_hand']
        lo = np.min([c['origin'] for c in b['cubes']], axis=0)
        hi = np.max([np.array(c['origin']) + np.array(c['size']) for c in b['cubes']], axis=0)
        fist[f'{side}_fist'] = written(chain(f'{side}_hand')(np.array([(lo[0] + hi[0]) / 2, lo[1], (lo[2] + hi[2]) / 2])))
    return {'lowest': round(lowest, 4), **fist, **{k: centre[k] for k in ('left_hand', 'right_hand', 'left_foot', 'right_foot', 'head', 'chest')},
            **shoulders(geo, chain)}


def main():
    model, own = (json.loads((ROOT / f'geo/entity/{n}.geo.json').read_text()) for n in (SKIN, NAME))
    body = load_body(ROOT / f'stands/{NAME}_mesh.bin')
    names, joints = ({b['name']: b['pivot'] for b in g['minecraft:geometry'][0]['bones']} for g in (model, own))
    for bone, pivot in joints.items():
        assert bone not in names or np.allclose(pivot, names[bone], atol=1e-3), f'{bone}: its own look has it at {pivot}, the model at {names[bone]}'
    out, where, own_where = {}, {}, {}
    for stance in ORDER:
        bones = {}
        for bone, v in POSES[stance].items():
            assert bone in names, f'{stance}: the model has no bone {bone}'
            entry = {}
            if any(v.get('rot', (0, 0, 0))):
                entry['rot'] = [round(float(a), 3) for a in v['rot']]
            if any(v.get('pos', (0, 0, 0))):
                entry['pos'] = [round(float(a), 3) for a in v['pos']]
            if entry:
                bones[bone] = entry
        out[stance] = bones
        where[stance], own_where[stance] = points(model, bones), body_points(own, body, bones)
    (ROOT / f'stands/{NAME}_poses.json').write_text(json.dumps(out, indent=1) + '\n')
    (ROOT / f'stands/{NAME}_points.json').write_text(json.dumps(own_where, indent=1) + '\n')
    (ROOT / f'stands/{SKIN}_points.json').write_text(json.dumps(where, indent=1) + '\n')
    string = threads(model)
    (ROOT / f'stands/{SKIN}_threads.json').write_text(json.dumps(string, indent=1) + '\n')
    print("the model's thread", string['arm'], string['wound'])
    for stance in ORDER:
        print(stance, len(out[stance]), 'bones, lowest', own_where[stance]['lowest'], "the model's", where[stance]['lowest'])


if __name__ == '__main__':
    main()
