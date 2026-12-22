"""Crazy Diamond's stances (2.168.0) for its bodies: its own look (2.229.0: the body sculpted out of blocks,
tools/stand/sculpt_crazy_diamond.py) and its skin "픽셀" (its own look from 2.168.0 to 2.228.0: the body built from the skin
the user sent, tools/stand/import_crazy_diamond_pixel.py). Both have the same joints at the same heights; its own look's
shoulders and hips are a little further apart, and it has no ankles: its legs end in a plain block that goes with the shin.

usage: python3 tools/stand/make_crazy_diamond.py [crazy_diamond_pixel] [OUT]

Without a name it is its own look's. It reads the skeleton (geo/entity/NAME.geo.json) and the body (stands/NAME_mesh.bin)
under src/main/resources/assets/celestialfall, or under OUT, and writes beside them:

  stands/NAME_poses.json   each stance: each bone's turn in degrees as Blockbench writes it (added to the bone's own) and its
                           offset in units
  stands/NAME_fists.json   where each fist's knuckles and each shoulder are in each stance (for the effects its skills have),
                           and the lowest point of the body in it

It is a figure to look at ("/botand diamond", OP): it floats at rest, holds the pose it strikes, stands straight to be
looked at, and curls up as a stand does coming out of its user. Since 2.170.0 it is a stand too (Q brings it out beside its
user, client/stand/DiamondPresence) with its rush (E): its guard and the barrage's six stances (a fist out straight, left
or right, at the middle, high or low; client/stand/DiamondRush goes from one to the next). Its other skills, and their
stances, are made as the user names them: (2.171.0) its R's wind-up and punch (dora_wind, dora). A stance is written as Gold Experience's are (tools/stand/make_gold_experience.py, sharing
tools/stand/rig.py): every bone turned outright or aimed, an arm reaching its grip to a place (model units, soles at 0,
the front towards -z and the left side towards +x as the geo.json has them) with the point of its elbow out one way.
"""
import json
import math
import struct
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import rig  # noqa: E402

RES = Path(__file__).resolve().parents[2] / 'src/main/resources/assets/celestialfall'
# each body: where on its hand its knuckles are (how high, how far before its middle: units)
LOOKS = {'crazy_diamond': (12.0, 0.0), 'crazy_diamond_pixel': (12.2, -.2)}
_given = sys.argv[1:]
NAME = next((a for a in _given if a in LOOKS), 'crazy_diamond')
ROOT = next((Path(a) for a in _given if a not in LOOKS), RES)

# ---------------------------------------------------------------- the skeleton and the body
GEO = json.loads((ROOT / f'geo/entity/{NAME}.geo.json').read_text())['minecraft:geometry'][0]
for _b in GEO['bones']:
    rig.bone(_b['name'], _b.get('parent'), _b['pivot'], _b.get('rotation', (0, 0, 0)))
PIVOT = {n: np.array(b.pivot, dtype=np.float64) for n, b in rig.BONES.items()}


def load_mesh(path):
    """The body (client/stand/GoldExperienceMesh reads the same file, GEM2): its bones, every vertex where it is at rest
    in the geo.json's units (x mirrored back the way Bedrock writes it), its bones and their weights."""
    data = path.read_bytes()
    if data[:4] != b'GEM2':
        raise ValueError('not a stand body made of quads: ' + str(path))
    off = 4
    (count,) = struct.unpack_from('>i', data, off)
    off += 4
    names = []
    for _ in range(count):
        (n,) = struct.unpack_from('>H', data, off)
        names.append(data[off + 2:off + 2 + n].decode('ascii'))
        off += 2 + n
    (verts,) = struct.unpack_from('>i', data, off)
    off += 4
    pos, bones, weights = np.zeros((verts, 3)), np.zeros((verts, 4), np.int64), np.zeros((verts, 4))
    for i in range(verts):
        v = struct.unpack_from('>8f4B4f', data, off)
        off += 53
        pos[i] = (-v[0] * 16, v[1] * 16, v[2] * 16)
        bones[i] = v[8:12]
        weights[i] = v[12:16]
    return names, pos, bones, weights


BODY = load_mesh(ROOT / f'stands/{NAME}_mesh.bin')

# where the stances are written from (units): the top of the shoulders, 1.1 over the shoulder's joint
SY = float(PIVOT['left_arm'][1]) + 1.1
# an arm reaches with the middle of its fist (the last three units of the arm); the knuckles are on the fist's end
GRIPS = {s: (float(PIVOT[s + '_hand'][0]), 13.0, 0.0) for s in ('left', 'right')}
KNUCKLES = {s: (float(PIVOT[s + '_hand'][0]), *LOOKS[NAME]) for s in ('left', 'right')}
# (2.229.0) whether its feet turn at the ankle: its own look's legs end in a block that goes with the shin
ANKLES = 'right_foot' in PIVOT
# an arm's length from the shoulder's joint to the middle of its fist (units): a held arm's grip is written in these
ARM = float(np.linalg.norm(PIVOT['left_forearm'] - PIVOT['left_arm']) + np.linalg.norm(np.array(GRIPS['left']) - PIVOT['left_forearm']))

# ---------------------------------------------------------------- stances
POSES = {
    # standing as it is built: for looking at the model
    'stand': {'right_arm': {'rot': (0, 0, 9)}, 'left_arm': {'rot': (0, 0, -9)}},
    # floating at rest (2.169.0, user request: "원작 설정을 보고 얘는 이런 대기 자세를 지을거다라고 상상하면서 너가 창작"):
    # Josuke's guardian, a close-range brawler with his short fuse, hanging behind its user like a heavyweight bodyguard.
    # Its chest out and its shoulders squared, its chin down to glare from under the helmet, its left side a little
    # forward; both fists clenched and kept low, ready: the right one before its solar plexus, the left one before its
    # belly; its legs hanging as a fighter's would, the left a little forward, the right back, the toes down
    'idle': {
        'root': {'pos': (0, 3.3, 0)},
        'hips': {'rot': (2, 9, 0)},
        'torso': {'rot': (1, -2, 0)},
        'chest': {'rot': (-6, -3, 0)},
        'neck': {'rot': (3, -2, 0)},
        'head': {'rot': (7, -2, 0)},
        'right_arm': {'reach': ((-5.4, 22.2, -5.0), (-1, -.15, .8))},
        'left_arm': {'reach': ((5.6, 17.7, -3.5), (1, -.3, .7))},
        'right_leg': {'rot': (4, 0, 4)}, 'right_shin': {'rot': (26, 0, 0)}, 'right_foot': {'rot': (30, 0, 0)},
        'left_leg': {'rot': (-8, 0, -3)}, 'left_shin': {'rot': (20, 0, 0)}, 'left_foot': {'rot': (26, 0, 0)},
    },
    # the pose it strikes ("도라!"), ready to throw its fists: its left side turned forward, its left fist held out
    # before its chest, its right fist cocked by the right side of its head with the elbow out, its head level and its
    # eyes on whoever is before it (the body's lean taken back at the neck: the first figure bowed its head, its pitches
    # adding up), floating with its left knee forward and its right leg back
    'hero': {
        'root': {'pos': (0, 2.8, 0)},
        'hips': {'rot': (2, 18, 0)}, 'torso': {'rot': (3, 6, 0)}, 'chest': {'rot': (2, 8, -2)},
        'neck': {'rot': (-2, -12, 0)}, 'head': {'rot': (-3, -18, 2)},
        'left_arm': {'reach': ((2.4, SY - 1.2, -7.6), (.65, -1, .15))},
        'right_arm': {'reach': ((-6.2, SY + 3.4, -1.6), (-1, -.5, .45))},
        'left_leg': {'rot': (-30, 0, -4)}, 'left_shin': {'rot': (40, 0, 0)}, 'left_foot': {'rot': (20, 0, 0)},
        'right_leg': {'rot': (16, 0, 6)}, 'right_shin': {'rot': (38, 0, 0)}, 'right_foot': {'rot': (30, 0, 0)},
    },
    # coming out of its user and going back into them: curled up, its forearms crossed before its chest, its knees drawn
    # up, its head down
    'summon': {
        'root': {'pos': (0, 2.5, 0)},
        'hips': {'rot': (6, 0, 0)}, 'torso': {'rot': (14, 0, 0)}, 'chest': {'rot': (12, 0, 0)},
        'head': {'rot': (16, 0, 0)},
        'right_arm': {'reach': ((1.0, SY - 2.5, -4.6), (-1, -.6, .3))},
        'left_arm': {'reach': ((-1.0, SY - 3.5, -5.0), (1, -.6, .3))},
        'right_leg': {'rot': (-64, 0, 5)}, 'right_shin': {'rot': (98, 0, 0)}, 'right_foot': {'rot': (28, 0, 0)},
        'left_leg': {'rot': (-50, 0, -5)}, 'left_shin': {'rot': (92, 0, 0)}, 'left_foot': {'rot': (28, 0, 0)},
    },
}


# ---------------------------------------------------------------- the rush (2.170.0)
# Its E (user request: "E스킬 러쉬부터 만들어줘", with the recording of its "도라라라…"): floating in a fighting stance it
# drives its fists out straight one after the other, the shoulder behind each, while the other comes back to the guard, as
# Star Platinum's and Gold Experience's rushes do. The skeleton is Gold Experience's own look's (the same joints at the same
# places), so its arms are held as that one's (tools/stand/make_gold_experience.py's HELD: where each grip is from its
# shoulder in arm lengths and which way the point of its elbow faces, in each stance's chest's frame), which go from the
# guard to every fist and back without an arm going round the far way. Its trunk is its own: the brawler its idle is (its
# chin down to glare from under the helmet, its shoulders turned a little further behind each fist), and it floats as high
# as that one fights (LIFT over the stances written from its feet).
LIFT = 2.4
# where a fist goes up (+) and down: the high fist lifts the body a little, the low one drops it; and how the chest tips for it
RUSH_RISE = {'mid': 0.0, 'hi': .4, 'lo': -.9}
RUSH_DIP = {'mid': 0.0, 'hi': -5.0, 'lo': 8.0}
HELD = {
    'guard': {'left': ((0.246, 0.282, 0.012), (0.23, -0.972, 0.035)), 'right': ((0.334, 0.237, -0.043), (-0.242, -0.701, -0.671))},
    'rush_l': {'left': ((0.462, 0.396, -0.792), (0.706, -0.326, -0.629)), 'right': ((0.219, 0.315, -0.281), (-0.48, -0.744, -0.464))},
    'rush_l_hi': {'left': ((0.467, 0.505, -0.724), (0.758, -0.209, -0.618)), 'right': ((0.229, 0.265, -0.342), (-0.511, -0.785, -0.35))},
    'rush_l_lo': {'left': ((0.447, 0.326, -0.831), (0.66, -0.397, -0.638)), 'right': ((0.199, 0.395, -0.162), (-0.411, -0.604, -0.683))},
    'rush_r': {'left': ((-0.219, 0.315, -0.281), (0.48, -0.744, -0.464)), 'right': ((-0.462, 0.396, -0.792), (-0.706, -0.326, -0.629))},
    'rush_r_hi': {'left': ((-0.229, 0.265, -0.342), (0.511, -0.785, -0.35)), 'right': ((-0.467, 0.505, -0.724), (-0.758, -0.209, -0.618))},
    'rush_r_lo': {'left': ((-0.199, 0.395, -0.162), (0.411, -0.604, -0.683)), 'right': ((-0.447, 0.326, -0.831), (-0.66, -0.397, -0.638))},
    # (2.171.0) the blow that comes back (R): Gold Experience's overdrive's arms (tools/stand/make_gold_experience.py's HELD)
    'dora_wind': {'left': ((0.835, 0.12, 0.535), (0.495, -0.57, 0.655)), 'right': ((-0.517, 0.117, -0.586), (-0.521, -0.825, 0.219))},
    'dora': {'left': ((0.339, -0.218, -0.486), (0.71, 0.352, 0.609)), 'right': ((-0.898, 0.402, 0.17), (-0.938, -0.342, -0.055))},
    # (2.175.0) its T's slash of its user's blood, swung with them: the right fist high by the left shoulder, its elbow
    # ahead and down, the left one back by the hip; then the arm thrown out straight to the right front and down, the
    # left flung back behind it
    # (written in each stance's chest's frame: its chest turned well round, these are the ways said above as it faces)
    'cut_wind': {'left': ((0.65, -0.54, 0.06), (0.95, -0.2, -0.23)), 'right': ((0.08, 0.25, -0.92), (-0.84, -0.45, -0.29))},
    'cut': {'left': ((-0.4, -0.33, 0.77), (0.17, -0.2, 0.97)), 'right': ((0.22, 0.12, -0.96), (-0.71, 0.6, 0.36))},
    # (2.184.0) its basic attack's four punches: Gold Experience's (tools/stand/make_gold_experience.py's HELD for its
    # jab, cross, hook and finish, the same skeleton)
    'jab_wind': {'left': ((0.246, 0.282, 0.012), (0.23, -0.972, 0.035)), 'right': ((0.334, 0.237, -0.043), (-0.242, -0.701, -0.671))},
    'jab': {'left': ((0.91, 0.38, -0.159), (0.896, -0.398, -0.197)), 'right': ((0.334, 0.237, -0.043), (-0.242, -0.701, -0.671))},
    'cross_wind': {'left': ((0.481, 0.434, -0.316), (0.562, -0.819, -0.117)), 'right': ((0.256, 0.218, 0.012), (-0.209, -0.698, -0.685))},
    'cross': {'left': ((0.179, 0.212, 0.052), (0.053, -0.998, 0.018)), 'right': ((-0.661, 0.548, -0.509), (-0.826, -0.213, -0.522))},
    'hook_wind': {'left': ((0.52, -0.014, 0.484), (-0.097, -0.994, -0.047)), 'right': ((0.334, 0.237, -0.043), (-0.242, -0.701, -0.671))},
    'hook': {'left': ((0.244, 0.178, -0.088), (-0.195, -0.491, 0.849)), 'right': ((0.334, 0.237, -0.043), (-0.242, -0.701, -0.671))},
    'finish_wind': {'left': ((0.546, 0.457, -0.382), (0.63, -0.753, -0.191)), 'right': ((0.162, 0.229, 0.091), (0.036, -0.605, -0.795))},
    'finish': {'left': ((0.23, 0.17, -0.01), (-0.153, -0.976, 0.155)), 'right': ((-0.703, 0.62, -0.345), (-0.866, -0.128, -0.483))},
}
FIGHTS = {
    # the guard it holds before the first fist and after the last: the hips turned to bring its left side forward, the
    # chest leaning in, both fists up before its chest, its chin down
    'guard': {
        'root': {'pos': (0, .6 + LIFT, -.9)},
        'hips': {'rot': (14, 22, 0)}, 'torso': {'rot': (10, 4, 0)}, 'chest': {'rot': (8, 5, 0)},
        'neck': {'rot': (-9, -12, 0)}, 'head': {'rot': (-8, -16, 0)},
        'left_leg': {'rot': (-34, 0, -4)}, 'left_shin': {'rot': (42, 0, 0)}, 'left_foot': {'rot': (18, 0, 0)},
        'right_leg': {'rot': (22, 0, 6)}, 'right_shin': {'rot': (44, 0, 0)}, 'right_foot': {'rot': (34, 0, 0)},
    },
    # (2.171.0) Its R, the blow that comes back (user request: "R스킬 아이디어 좀", then "2번으로 하는데 한 번 더 도라는 안
    # 꽂게"): one heavy punch, "도라!" (client/stand/DiamondPunch goes guard -> dora_wind -> dora -> guard, and as it pulls
    # whom it struck back home it yanks its fist back into dora_wind). Wound up as Gold Experience's overdrive is (its
    # trunk turned the same way, its arms held as that one's: HELD): dropped low and back, the hips wound far round to the
    # right, the right fist drawn far back at the shoulder's height with the elbow out behind it, the left hand held out at
    # whoever it is for, the head turned back onto them, its chin down. Thrown: the hips and chest whipped round the
    # other way and the whole body driven forward behind the right fist at full stretch, the left fist torn back to the
    # ribs, the rear leg straight out behind.
    'dora_wind': {
        'root': {'pos': (0, -.9 + LIFT, 3.2)},
        'hips': {'rot': (6, 60, 0)}, 'torso': {'rot': (4, 20, 0)}, 'chest': {'rot': (2, 16, 0)},
        'neck': {'rot': (-4, -36, 0)}, 'head': {'rot': (-4, -52, 0)},
        'left_leg': {'rot': (-48, 0, -8)}, 'left_shin': {'rot': (66, 0, 0)}, 'left_foot': {'rot': (14, 0, 0)},
        'right_leg': {'rot': (12, 0, 10)}, 'right_shin': {'rot': (72, 0, 0)}, 'right_foot': {'rot': (32, 0, 0)},
    },
    # (2.175.0) Its T's slash (user request: "원작은 머리에서 흘러내리는 피를 손에 묻히고 스탠드가 피를 참격처럼 날리는거야";
    # asked and answered: "사용자와 스탠드가 같이 휘두름"): behind its user, a little to their right and over them, it swings
    # the same backhand slash as they do, bigger (client/stand/DiamondBlood goes guard -> cut_wind -> cut -> guard). Wound:
    # the hips and chest turned round to the left (the right shoulder brought forward), the right fist high by the left
    # shoulder, the head turned back onto whom it is for. Thrown: the trunk whipped round to the right and driven
    # forward, the right arm straight out to the right front and down at full stretch, the left torn back behind it.
    'cut_wind': {
        'root': {'pos': (0, .6 + LIFT, 1.0)},
        'hips': {'rot': (4, -30, 0)}, 'torso': {'rot': (6, -14, 0)}, 'chest': {'rot': (4, -14, 4)},
        'neck': {'rot': (-4, 18, 0)}, 'head': {'rot': (-6, 28, -2)},
        'left_leg': {'rot': (-30, 0, -4)}, 'left_shin': {'rot': (40, 0, 0)}, 'left_foot': {'rot': (18, 0, 0)},
        'right_leg': {'rot': (18, 0, 6)}, 'right_shin': {'rot': (46, 0, 0)}, 'right_foot': {'rot': (32, 0, 0)},
    },
    'cut': {
        'root': {'pos': (0, -.4 + LIFT, -5.0)},
        'hips': {'rot': (16, 28, 0)}, 'torso': {'rot': (10, 14, -4)}, 'chest': {'rot': (8, 14, -6)},
        'neck': {'rot': (-8, -20, 2)}, 'head': {'rot': (-8, -28, 2)},
        'left_leg': {'rot': (-40, 0, -4)}, 'left_shin': {'rot': (50, 0, 0)}, 'left_foot': {'rot': (10, 0, 0)},
        'right_leg': {'rot': (40, 0, 8)}, 'right_shin': {'rot': (20, 0, 0)}, 'right_foot': {'rot': (40, 0, 0)},
    },
    'dora': {
        'root': {'pos': (0, -.2 + LIFT, -8.6)},
        'hips': {'rot': (30, -40, 0)}, 'torso': {'rot': (14, -20, 0)}, 'chest': {'rot': (9, -18, 0)},
        'neck': {'rot': (-13, 32, 0)}, 'head': {'rot': (-16, 38, 0)},
        'left_leg': {'rot': (-58, 0, -4)}, 'left_shin': {'rot': (46, 0, 0)}, 'left_foot': {'rot': (0, 0, 0)},
        'right_leg': {'rot': (60, 0, 6)}, 'right_shin': {'rot': (0, 0, 0)}, 'right_foot': {'rot': (50, 0, 0)},
    },
    # (2.179.0) Its G, the beatdown made anew (user request: "진짜 찰지고 멋있게 만들어야함 비트다운으로 처형한다는 느낌으로
    # 대충 만들지말고"): it seizes whom it struck by the collar and hauls them up off the ground before it rushes them
    # (client/stand/DiamondBeatdown goes guard -> grab -> grab_cock -> dora -> the rush). Grabbing: leaning in over them
    # to glare into their face from under the helmet, the left arm out at their collar (its fist there: the grip's place
    # is the collar's, the stand placed so that it lands there), the right fist low at its side. Cocked: still holding
    # them up, the hips and chest wound round to the right, the right fist drawn far back by its head with the elbow out
    # behind it, the head kept on them.
    'grab': {
        'root': {'pos': (0, .6 + LIFT, -1.4)},
        'hips': {'rot': (16, 8, 0)}, 'torso': {'rot': (12, 6, 0)}, 'chest': {'rot': (8, 6, 0)},
        'neck': {'rot': (-10, -6, 0)}, 'head': {'rot': (-14, -8, 0)},
        'left_arm': {'reach': ((2.0, SY + 1.5, -13.9), (1, -.6, .2))},
        'right_arm': {'reach': ((-6.6, SY - 5.0, -.6), (-1, -.3, .5))},
        'left_leg': {'rot': (-30, 0, -4)}, 'left_shin': {'rot': (40, 0, 0)}, 'left_foot': {'rot': (18, 0, 0)},
        'right_leg': {'rot': (20, 0, 6)}, 'right_shin': {'rot': (44, 0, 0)}, 'right_foot': {'rot': (32, 0, 0)},
    },
    'grab_cock': {
        'root': {'pos': (0, .4 + LIFT, -.9)},
        'hips': {'rot': (10, 38, 0)}, 'torso': {'rot': (6, 16, 0)}, 'chest': {'rot': (4, 14, 0)},
        'neck': {'rot': (-6, -26, 0)}, 'head': {'rot': (-10, -32, 0)},
        'left_arm': {'reach': ((2.0, SY + 1.5, -13.9), (1, -.6, .2))},
        'right_arm': {'reach': ((-8.0, SY + 4.6, 6.2), (-.5, -.4, 1))},
        'left_leg': {'rot': (-40, 0, -6)}, 'left_shin': {'rot': (54, 0, 0)}, 'left_foot': {'rot': (16, 0, 0)},
        'right_leg': {'rot': (16, 0, 8)}, 'right_shin': {'rot': (58, 0, 0)}, 'right_foot': {'rot': (30, 0, 0)},
    },
}


# (2.182.0) Its H, break and restore (user request: "H스킬 추천 해줘", then "1번으로 해줘"): both fists raised high over
# its head and hammered down on the ground before its user. (2.183.0, user request: the Full-Grown Fallingstar Beast's
# Reverse Gravity, "엘든링에 내리는 별의 짐승 성체가 2페이즈가 되면 하는 패턴"): as the ground breaks it rears up over it
# and everyone in it is lifted off it, held up the three seconds they hang, and then it brings both fists down again to
# mend the ground and slam them down with its boulders, as the beast rears on its hind legs and brings its forelegs down
# (client/stand/DiamondBreak goes guard -> smash_wind -> smash -> lift, heaving between lift and lift_strain, ->
# smash_wind -> smash -> guard). Raised: floating up, the trunk drawn up and a little back, both fists together high over
# its head with the elbows out, the knees drawn up under it, its head bowed onto where they will land. Down: crouched deep
# on its left knee, its right foot planted out before it with that knee up, bowed far over, both fists together on the
# ground ahead. Reared (2.183.0): up off the ground, its back arched, its head thrown back, both arms flung up and out in
# a V over its head as it lifts them all, its legs hanging; straining: its arms higher and wider still, its back arched
# further, its knees drawn up a little. Written from its soles on the ground (the stand is let down onto its user's ground
# for these, DiamondBreak); the kneeling legs aimed where they lie (the left shin flat on the ground behind its knee, the
# instep on the ground; the right shin upright over its flat foot), so they do not turn about their own length as they
# come and go.
KNEEL_LEGS = {
    'left_leg': {'aim': ((0, -.5, -.866), (0, 0, -1))},
    'left_shin': {'aim': ((0, -.04, 1), (0, -1, 0))},
    'left_foot': {'aim': ((0, 1, .05), (0, .05, 1))},
    'right_leg': {'aim': ((-.42, .17, -.89), (0, 1, 0))},
    'right_shin': {'aim': ((-.05, -1, -.08), (0, 0, -1))},
    'right_foot': {'aim': ((0, -1, 0), (-.2, 0, -1))},
}
KNEEL_ROOT = (0, -6.6, 2.0)
FIGHTS.update({
    'smash_wind': {
        'root': {'pos': (0, 5.5, 2.5)},
        'hips': {'rot': (-4, 0, 0)}, 'torso': {'rot': (-7, 0, 0)}, 'chest': {'rot': (-9, 0, 0)},
        'neck': {'rot': (10, 0, 0)}, 'head': {'rot': (14, 0, 0)},
        'right_arm': {'reach': ((-2.0, 35.5, 4.0), (-1, .1, -.4))},
        'left_arm': {'reach': ((2.0, 35.5, 4.0), (1, .1, -.4))},
        'left_leg': {'rot': (-52, 0, -6)}, 'left_shin': {'rot': (78, 0, 0)}, 'left_foot': {'rot': (24, 0, 0)},
        'right_leg': {'rot': (-24, 0, 8)}, 'right_shin': {'rot': (70, 0, 0)}, 'right_foot': {'rot': (30, 0, 0)},
    },
    'smash': {
        'root': {'pos': KNEEL_ROOT},
        'hips': {'rot': (40, 0, 0)}, 'torso': {'rot': (20, 0, 0)}, 'chest': {'rot': (16, 0, 0)},
        'neck': {'rot': (-24, 0, 0)}, 'head': {'rot': (-14, 0, 0)},
        'right_arm': {'reach': ((-2.0, 2.0, -9.6), (-1, .5, .3))},
        'left_arm': {'reach': ((2.0, 2.0, -9.6), (1, .5, .3))},
        **KNEEL_LEGS,
    },
    # (2.183.0) reared up over the broken ground, its arms flung up and out in a V (where each grip is from its shoulder in
    # arm lengths and which way its elbow points, in its chest's frame: "hold"), lifting them all
    'lift': {
        'root': {'pos': (0, 6.0, 1.5)},
        'hips': {'rot': (-5, 0, 0)}, 'torso': {'rot': (-9, 0, 0)}, 'chest': {'rot': (-11, 0, 0)},
        'neck': {'rot': (-6, 0, 0)}, 'head': {'rot': (-16, 0, 0)},
        'left_arm': {'hold': ((.47, .69, -.41), (1, -.4, .2))},
        'right_arm': {'hold': ((-.47, .69, -.41), (-1, -.4, .2))},
        'left_leg': {'rot': (-14, 0, -6)}, 'left_shin': {'rot': (26, 0, 0)}, 'left_foot': {'rot': (20, 0, 0)},
        'right_leg': {'rot': (6, 0, 7)}, 'right_shin': {'rot': (20, 0, 0)}, 'right_foot': {'rot': (28, 0, 0)},
    },
    # straining to hold them up: the arms higher and wider still, the back arched further, the head further back, the
    # knees drawn up a little
    'lift_strain': {
        'root': {'pos': (0, 6.6, 2.0)},
        'hips': {'rot': (-7, 0, 0)}, 'torso': {'rot': (-12, 0, 0)}, 'chest': {'rot': (-15, 0, 0)},
        'neck': {'rot': (-8, 0, 0)}, 'head': {'rot': (-22, 0, 0)},
        'left_arm': {'hold': ((.58, .61, -.47), (1, -.45, .2))},
        'right_arm': {'hold': ((-.58, .61, -.47), (-1, -.45, .2))},
        'left_leg': {'rot': (-26, 0, -7)}, 'left_shin': {'rot': (40, 0, 0)}, 'left_foot': {'rot': (22, 0, 0)},
        'right_leg': {'rot': (-6, 0, 8)}, 'right_shin': {'rot': (32, 0, 0)}, 'right_foot': {'rot': (28, 0, 0)},
    },
})


# (2.184.0) Its basic attack (user request: "그럼 일단은 만들고 있던 크레이지 다이아몬드를 이어서 제작해보자", then "이대로
# 만들어" to: four punches of the stand, 1 a left jab, 2 a right straight, 3 a left hook, 4 a right with the whole body behind
# it that sends them flying): Gold Experience's four (tools/stand/make_gold_experience.py's jab ... finish, the same
# skeleton, its arms held as HELD above), each with its loading stance and its strike (client/stand/DiamondCombo goes
# guard -> wind -> strike -> guard). Its trunk the brawler's: the loads a little lower and the strikes driven a little
# further through than that one's, its chin kept down.
LEGS_LOAD = {'left_leg': {'rot': (-30, 0, -4)}, 'left_shin': {'rot': (50, 0, 0)}, 'left_foot': {'rot': (18, 0, 0)},
             'right_leg': {'rot': (24, 0, 6)}, 'right_shin': {'rot': (50, 0, 0)}, 'right_foot': {'rot': (34, 0, 0)}}
FIGHTS.update({
    'jab_wind': {
        'root': {'pos': (0, -.2 + LIFT, 1.2)},
        'hips': {'rot': (14, 34, 0)}, 'torso': {'rot': (10, 8, 0)}, 'chest': {'rot': (8, 8, 0)},
        'neck': {'rot': (-10, -17, 0)}, 'head': {'rot': (-12, -24, 0)},
        **LEGS_LOAD,
    },
    'jab': {
        'root': {'pos': (0, .6 + LIFT, -4.6)},
        'hips': {'rot': (21, 40, 0)}, 'torso': {'rot': (12, 12, 0)}, 'chest': {'rot': (8, 13, 0)},
        'neck': {'rot': (-12, -21, 0)}, 'head': {'rot': (-15, -32, 0)},
        'left_leg': {'rot': (-44, 0, -4)}, 'left_shin': {'rot': (28, 0, 0)}, 'left_foot': {'rot': (10, 0, 0)},
        'right_leg': {'rot': (38, 0, 6)}, 'right_shin': {'rot': (14, 0, 0)}, 'right_foot': {'rot': (46, 0, 0)},
    },
    'cross_wind': {
        'root': {'pos': (0, -.2 + LIFT, 1.6)},
        'hips': {'rot': (14, 46, 0)}, 'torso': {'rot': (10, 12, 0)}, 'chest': {'rot': (8, 10, 0)},
        'neck': {'rot': (-10, -21, 0)}, 'head': {'rot': (-12, -32, 0)},
        'left_leg': {'rot': (-29, 0, -4)}, 'left_shin': {'rot': (50, 0, 0)}, 'left_foot': {'rot': (18, 0, 0)},
        'right_leg': {'rot': (24, 0, 8)}, 'right_shin': {'rot': (52, 0, 0)}, 'right_foot': {'rot': (34, 0, 0)},
    },
    'cross': {
        'root': {'pos': (0, .4 + LIFT, -5.0)},
        'hips': {'rot': (21, -24, 0)}, 'torso': {'rot': (12, -10, 0)}, 'chest': {'rot': (8, -10, 0)},
        'neck': {'rot': (-12, 15, 0)}, 'head': {'rot': (-15, 23, 0)},
        'left_leg': {'rot': (-42, 0, -4)}, 'left_shin': {'rot': (24, 0, 0)}, 'left_foot': {'rot': (10, 0, 0)},
        'right_leg': {'rot': (42, 0, 6)}, 'right_shin': {'rot': (12, 0, 0)}, 'right_foot': {'rot': (50, 0, 0)},
    },
    'hook_wind': {
        'root': {'pos': (0, -.9 + LIFT, 1.6)},
        'hips': {'rot': (15, -22, 7)}, 'torso': {'rot': (12, -15, 7)}, 'chest': {'rot': (8, -9, 5)},
        'neck': {'rot': (-8, 16, -6)}, 'head': {'rot': (-12, 20, -6)},
        'left_leg': {'rot': (-25, 0, -9)}, 'left_shin': {'rot': (58, 0, 0)}, 'left_foot': {'rot': (16, 0, 0)},
        'right_leg': {'rot': (20, 0, 9)}, 'right_shin': {'rot': (50, 0, 0)}, 'right_foot': {'rot': (34, 0, 0)},
    },
    'hook': {
        'root': {'pos': (0, .4 + LIFT, -3.6)},
        'hips': {'rot': (17, 50, -5)}, 'torso': {'rot': (10, 18, -5)}, 'chest': {'rot': (8, 18, 0)},
        'neck': {'rot': (-9, -30, 0)}, 'head': {'rot': (-12, -46, 0)},
        'left_leg': {'rot': (-33, 0, -4)}, 'left_shin': {'rot': (26, 0, 0)}, 'left_foot': {'rot': (10, 0, 0)},
        'right_leg': {'rot': (29, 0, 13)}, 'right_shin': {'rot': (28, 0, 0)}, 'right_foot': {'rot': (40, 0, 0)},
    },
    'finish_wind': {
        'root': {'pos': (0, 2.6 + LIFT, 3.0)},
        'hips': {'rot': (-10, 56, 0)}, 'torso': {'rot': (-8, 18, 0)}, 'chest': {'rot': (-6, 14, 0)},
        'neck': {'rot': (3, -32, 0)}, 'head': {'rot': (6, -44, 0)},
        'left_leg': {'rot': (-50, 0, -6)}, 'left_shin': {'rot': (70, 0, 0)}, 'left_foot': {'rot': (16, 0, 0)},
        'right_leg': {'rot': (9, 0, 8)}, 'right_shin': {'rot': (72, 0, 0)}, 'right_foot': {'rot': (34, 0, 0)},
    },
    'finish': {
        'root': {'pos': (0, -.2 + LIFT, -8.4)},
        'hips': {'rot': (29, -28, 0)}, 'torso': {'rot': (14, -13, 0)}, 'chest': {'rot': (10, -11, 0)},
        'neck': {'rot': (-15, 21, 0)}, 'head': {'rot': (-20, 27, 0)},
        'left_leg': {'rot': (-54, 0, -4)}, 'left_shin': {'rot': (42, 0, 0)}, 'left_foot': {'rot': (0, 0, 0)},
        'right_leg': {'rot': (57, 0, 6)}, 'right_shin': {'rot': (0, 0, 0)}, 'right_foot': {'rot': (48, 0, 0)},
    },
})


def rush_stance(side, where):
    """The barrage with the {side} fist thrown out straight {where} (mid, hi or lo), the other one back in the guard."""
    dip = RUSH_DIP[where]
    s = 1 if side == 'left' else -1          # the left side is +x, and turning +y brings the left shoulder forward
    return {
        'root': {'pos': (0, .6 + RUSH_RISE[where] + LIFT, -1.4)},
        'hips': {'rot': (12, 7 * s, 0)}, 'torso': {'rot': (9 + .3 * dip, 11 * s, 0)}, 'chest': {'rot': (7 + .6 * dip, 18 * s, 0)},
        'neck': {'rot': (-9 - .3 * dip, -13 * s, 0)}, 'head': {'rot': (-8 - .5 * dip, -17 * s, 0)},
        'left_leg': {'rot': (-24, 0, -4)}, 'left_shin': {'rot': (34, 0, 0)}, 'left_foot': {'rot': (16, 0, 0)},
        'right_leg': {'rot': (16, 0, 6)}, 'right_shin': {'rot': (40, 0, 0)}, 'right_foot': {'rot': (30, 0, 0)},
    }


for _side in ('left', 'right'):
    for _where in ('mid', 'hi', 'lo'):
        FIGHTS['rush_' + _side[0] + ('' if _where == 'mid' else '_' + _where)] = rush_stance(_side, _where)
for _k, _arms in HELD.items():
    FIGHTS[_k] = {**FIGHTS[_k], **{side + '_arm': {'hold': held} for side, held in _arms.items()}}
POSES.update(FIGHTS)


def chest_at(spec):
    """Where a stance puts the chest (4x4, model units, soles at 0): down from the root, as the game's model places it."""
    m = np.eye(4)
    for name in ('root', 'hips', 'torso', 'chest'):
        m = m @ rig.bone_matrix(rig.BONES[name], spec.get(name, {}))
    return m


def reaching(spec):
    """A stance with its held arms placed (2.170.0, "hold": where its grip is from its shoulder in arm lengths and which way
    the point of its elbow faces, both in the stance's chest's frame), as Gold Experience's are."""
    chest = chest_at(spec)

    def placed_arm(e, name):
        if 'hold' not in e:
            return e
        (rel, elbow), arm = e['hold'], rig.BONES[name]
        shoulder = chest @ np.array([*arm.pivot, 1.0])
        at = shoulder[:3] + chest[:3, :3] @ (np.array(rel, dtype=np.float64) * ARM)
        pole = chest[:3, :3] @ np.array(elbow, dtype=np.float64)
        return {**{k: v for k, v in e.items() if k != 'hold'}, 'reach': (tuple(float(v) for v in at), tuple(float(v) for v in pole))}
    return {n: placed_arm(e, n) for n, e in spec.items()}


def placed(spec):
    """Every bone's place in a stance (4x4, model units, soles at 0), down from the root as the game's model moves it."""
    table = rig.pose_table(spec, GRIPS)
    world = {}
    for name, b in rig.BONES.items():
        world[name] = (world[b.parent] if b.parent else np.eye(4)) @ rig.bone_matrix(b, table.get(name, {}))
    return world


def lowest(world, carriers=None):
    """(2.169.0) The lowest point of the body in a stance, or (2.229.0) of what the named bones carry most of (model units):
    every vertex moved by its bones as their weights share it (blended matrices: near enough the game's dual quaternions
    for where its toes hang)."""
    names, pos, bones, weights = BODY
    mats = np.stack([world[n] for n in names])
    homo = np.concatenate([pos, np.ones((len(pos), 1))], 1)
    out = np.zeros((len(pos), 3))
    for c in range(4):
        k = np.where(bones[:, c] == 255, 0, bones[:, c])
        w = np.where(bones[:, c] == 255, 0.0, weights[:, c])
        out += w[:, None] * np.einsum('vij,vj->vi', mats[k], homo)[:, :3]
    if carriers is not None:
        most = bones[np.arange(len(pos)), weights.argmax(1)]
        out = out[np.isin(most, [names.index(n) for n in carriers])]
    return float(out[:, 1].min())


def settled(spec, arms):
    """(2.229.0) Kneeling without ankles: the right shin straight up on the ground, so that the block it ends in lies flat on
    it, its thigh from the hip to the knee over it, out the way it was aimed; the root let down until the left knee touches
    the ground; and both arms reaching down until their fists, drawn {arms} times their size, stand on it."""
    spec = {k: dict(v) for k, v in spec.items()}
    leg = float(np.linalg.norm(PIVOT['right_shin'] - PIVOT['right_leg']))
    ahead = np.array(spec['right_leg']['aim'][0], dtype=np.float64)
    ahead[1] = 0.0
    ahead /= np.linalg.norm(ahead)
    for _ in range(12):
        world = placed(spec)
        hip = (world['right_leg'] @ np.array([*PIVOT['right_leg'], 1.0]))[:3]
        up = float(np.clip(PIVOT['right_shin'][1] - hip[1], -leg + 1e-3, leg - 1e-3))
        out = ahead * math.sqrt(leg * leg - up * up)
        spec['right_leg'] = {'aim': ((float(out[0]), up, float(out[2])), spec['right_leg']['aim'][1])}
        spec['right_shin'] = {'aim': ((0, -1, 0), spec['right_foot']['aim'][1])}
        x, y, z = spec['root']['pos']
        spec['root'] = {'pos': (x, y - lowest(placed(spec), ('left_leg', 'left_shin')), z)}
        world = placed(spec)
        for side in ('left', 'right'):
            # the arm bigger from its shoulder
            joint = world[side + '_arm'] @ np.array([*PIVOT[side + '_arm'], 1.0])
            fist = float(joint[1]) + (lowest(world, (side + '_hand',)) - float(joint[1])) * arms
            (tx, ty, tz), pole = spec[side + '_arm']['reach']
            spec[side + '_arm'] = {'reach': ((tx, ty - fist, tz), pole)}
    return spec


def stance_points(spec):
    """Where each fist's knuckles and each shoulder are in a stance (model units, soles at 0), and how low the body comes
    (2.169.0: "lowest", which its float must stay above: CrazyDiamondMotionTest)."""
    world = placed(spec)
    out = {'lowest': round(lowest(world), 3)}
    for side, p in KNUCKLES.items():
        q = world[side + '_hand'] @ np.array([*p, 1.0])
        out[side] = [round(float(v), 3) for v in q[:3]]
        q = world[side + '_arm'] @ np.array([*rig.BONES[side + '_arm'].pivot, 1.0])
        out[side + '_shoulder'] = [round(float(v), 3) for v in q[:3]]
    return out


def wrap(d):
    return (d + 180.0) % 360.0 - 180.0


def nearest_turns(table):
    """Each bone's turn written on the nearer of its two branches of angles (x + 180, 180 - y, z + 180 is the same turn):
    the one nearer no turn at all (as Gold Experience's are: the game blends turns and writes them back on the branch
    nearest the angles weighed directly)."""
    out = {}
    for name, e in table.items():
        e = dict(e)
        if 'rot' in e:
            x, y, z = e['rot']
            other = [wrap(x + 180), wrap(180 - y), wrap(z + 180)]
            if sum(abs(v) for v in other) < sum(abs(wrap(v)) for v in (x, y, z)) - 1e-6:
                assert np.allclose(rig.rot_matrix([x, y, z]), rig.rot_matrix(other), atol=1e-6)
                e['rot'] = [round(float(v), 3) for v in other]
        out[name] = e
    return out


# how big its arms are as it hammers the ground (client/stand/DiamondBreak.ARMS)
SMASH_ARMS = 1.08
if not ANKLES:
    # (2.229.0) its own look's hands and feet are plain blocks. Curled up as it comes out, its two fists are held side by
    # side before its chest (crossed there as the pixel look's are, one stood in the other). Hammering the ground, its
    # planted shin stands straight up over its flat block, and its arms go straight down to the ground, both fists on it side
    # by side
    POSES['summon'] = {**POSES['summon'], 'left_arm': {'reach': ((2.1, 21.4, -7.6), (1, -.8, .2))},
                       'right_arm': {'reach': ((-2.1, 21.4, -7.6), (-1, -.8, .2))}}
    POSES['smash'] = settled({**POSES['smash'], 'left_arm': {'reach': ((3.4, 2.4, -9.6), (1, .5, .3))},
                              'right_arm': {'reach': ((-3.4, 2.4, -9.6), (-1, .5, .3))}}, SMASH_ARMS)


def main():
    poses = json.dumps({k: nearest_turns(rig.pose_table(reaching(v), GRIPS)) for k, v in POSES.items()}, indent=1)
    fists = json.dumps({k: stance_points(reaching(v)) for k, v in POSES.items()}, indent=1)
    (ROOT / 'stands').mkdir(parents=True, exist_ok=True)
    (ROOT / f'stands/{NAME}_poses.json').write_text(poses)
    (ROOT / f'stands/{NAME}_fists.json').write_text(fists)
    lo = min(float(BODY[1][:, 1].min()), 0.0)
    print(f'{NAME}: {len(rig.BONES)} bones, {len(POSES)} stances; the body from {lo:.2f} to {float(BODY[1][:, 1].max()):.2f} units')


if __name__ == '__main__':
    main()
