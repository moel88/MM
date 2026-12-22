"""Gold Experience's stances for its bodies with a Minecraft player's joints: its own look (2.228.0: the body sculpted out
of blocks, tools/stand/sculpt_gold_experience.py) and its skin "픽셀" (its own look from 2.162.0 to 2.227.1: the body built
from the skin the user sent, tools/stand/import_gold_experience_pixel.py; user request then: "골익 모델을 바꿔야할듯 이걸로 하되
퀄리티를 엄청 올리자 기본 애니메이션이나 모션 같은 걸 엄청 부드럽게"). Both have the same joints in the same places, but its own
look has no ankles: its legs end in a plain block that goes with the shin. What it does now and then at rest is its own
look's alone (user request: "스킨들은 애니메이션 넣지마"): the skin's files have none of it.

usage: python3 tools/stand/make_gold_experience.py [gold_experience_pixel] [OUT]

Without a name it is its own look's. It reads the skeleton (geo/entity/NAME.geo.json) and the body (stands/NAME_mesh.bin)
under src/main/resources/assets/celestialfall, or under OUT, and writes beside them:

  stands/NAME_poses.json   each stance: each bone's turn in degrees as Blockbench writes it (added to the bone's own) and its
                           offset in units
  stands/NAME_fists.json   where each fist's knuckles and each shoulder are in the stances that strike (client/stand/GoldRush
                           and those that take its fists), and what of the kneeling stance touches the ground

The stances are the ones Gold Experience has had since 2.145.0 (the box-built figure's, now the skin "클래식": tools/stand/
make_gold_experience_classic.py; the model the user sent, the skin "고퀄리티": tools/stand/make_gold_experience_hq.py),
written from the same places for these bodies: a Minecraft player's proportions, a pixel a unit, their shoulders' joints
at the middle of their arms 2 units under their tops, their arms 9 units from the shoulder's joint to the middle of the
fist, the head sitting on the shoulders. Where a fist goes (model units, soles at 0, the front towards -z and the
left side towards +x as the geo.json has them) is written from the top of the shoulders (SHOULDER_Y); a hand held near
the body is placed clear of its big head and of its chest. An arm reaches its grip to a place (rig.pose_table), or is
carried with the chest as it is in the guard (reaching()); every other bone is turned outright or aimed. Fighting, it
floats LIFT higher than the stances were written for, its shoulders as high as the box-built figure's were (its body
is shorter for its height): the fists land where they always have.
"""
import json
import math
import struct
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import rig  # noqa: E402
from rig import norm  # noqa: E402

RES = Path(__file__).resolve().parents[2] / 'src/main/resources/assets/celestialfall'
# each body: where on its hand its knuckles are (how high, how far before its middle: units)
LOOKS = {'gold_experience': (12.0, 0.0), 'gold_experience_pixel': (12.2, -.2)}
_given = sys.argv[1:]
NAME = next((a for a in _given if a in LOOKS), 'gold_experience')
ROOT = next((Path(a) for a in _given if a not in LOOKS), RES)

# ---------------------------------------------------------------- the skeleton and the body
GEO = json.loads((ROOT / f'geo/entity/{NAME}.geo.json').read_text())['minecraft:geometry'][0]
for _b in GEO['bones']:
    rig.bone(_b['name'], _b.get('parent'), _b['pivot'], _b.get('rotation', (0, 0, 0)))
PIVOT = {n: np.array(b.pivot, dtype=np.float64) for n, b in rig.BONES.items()}


def load_mesh(path):
    """The body (client/stand/GoldExperienceMesh reads the same file): its bones, every vertex where it is at rest in the
    geo.json's units (x mirrored back the way Bedrock writes it), its bones and their weights."""
    data = path.read_bytes()
    if data[:4] not in (b'GEM1', b'GEM2'):
        raise ValueError('not a Gold Experience body: ' + str(path))
    # (2.165.0) GEM2: each vertex's shade after its weights
    stride = 52 if data[:4] == b'GEM1' else 53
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
        off += stride
        pos[i] = (-v[0] * 16, v[1] * 16, v[2] * 16)
        bones[i] = v[8:12]
        weights[i] = v[12:16]
    return names, pos, bones, weights


BODY = load_mesh(ROOT / f'stands/{NAME}_mesh.bin')
# each vertex goes with the bone that carries most of it
CARRIER = np.array([BODY[0][BODY[2][i, int(np.argmax(BODY[3][i]))]] for i in range(len(BODY[1]))])

# where the stances are written from (units): the top of the shoulders, 1.1 over the shoulder's joint (as the stances
# were first written for the box-built figure); the belt (the orange band round the hips, 12.3 to 14.1) and where the
# legs part (12)
SHOULDER_Y = float(PIVOT['left_arm'][1]) + 1.1
BELT_Y, CROTCH_Y = 13.2, 12.0
SY = SHOULDER_Y
# Fighting, how much higher it floats than the stances are written (units): this body's shoulders are 1.35 blocks up
# drawn at its size, the box-built figure's 1.53; lifted this much the fists land where they always have, its arms aimed
# as the box-built figure's were.
LIFT = 2.4
# an arm reaches with the middle of its fist (the last three units of the arm, where a fist is); the knuckles (where
# the rush's light is: client/stand/GoldRush) are on the fist's end
GRIPS = {s: (float(PIVOT[s + '_hand'][0]), 13.0, 0.0) for s in ('left', 'right')}
KNUCKLES = {s: (float(PIVOT[s + '_hand'][0]), *LOOKS[NAME]) for s in ('left', 'right')}
# (2.228.0) whether its feet turn at the ankle: its own look's legs end in a block that goes with the shin
ANKLES = 'right_foot' in PIVOT
# how far the grip is from the shoulder's joint along a straight arm (units): what a held arm's place is measured in
ARM = float(np.linalg.norm(PIVOT['left_forearm'] - PIVOT['left_arm']) + np.linalg.norm(np.array(GRIPS['left']) - PIVOT['left_forearm']))


def fist(side, fold):
    """A hand closed: this body's hand is a block, a fist already (the stances keep the call they were written with)."""
    return {}


# where its own look's fists are as it comes out curled up (their middles) and where its elbows point
SUMMON_FISTS = {'left': ((2.1, 21.4, -7.6), (1, -.8, .2)), 'right': ((-2.1, 21.4, -7.6), (-1, -.8, .2))}

# ---------------------------------------------------------------- stances
POSES = {
    # standing as it is built: for looking at the model
    'stand': {'right_arm': {'rot': (0, 0, 9)}, 'left_arm': {'rot': (0, 0, -9)}},
    # a stand floating at rest: a little off the ground, toes pointing down, arms loose, a knee bent
    'idle': {
        'root': {'pos': (0, 2.5, 0)},
        'torso': {'rot': (2, 0, 0)},
        'head': {'rot': (3, 0, 0)},
        'right_arm': {'rot': (-5, 0, 11)}, 'right_forearm': {'rot': (-16, 0, 0)},
        'left_arm': {'rot': (-5, 0, -11)}, 'left_forearm': {'rot': (-16, 0, 0)},
        'right_leg': {'rot': (-4, 0, 2)}, 'right_shin': {'rot': (10, 0, 0)}, 'right_foot': {'rot': (22, 0, 0)},
        'left_leg': {'rot': (-14, 0, -2)}, 'left_shin': {'rot': (26, 0, 0)}, 'left_foot': {'rot': (26, 0, 0)},
        **fist('right', 18), **fist('left', 18),
    },
    # the picture the user sent: floating with its legs crossed, the hips thrown to its left and the chest back over
    # them, its left hand on its hip with the elbow out, its right hand hanging at its thigh, the head tipped down
    'hero': {
        'root': {'pos': (0, 3.0, 0)},
        'hips': {'rot': (0, -8, 7)},
        'torso': {'rot': (-2, 6, -6)},
        'chest': {'rot': (-3, 8, -7)},
        'neck': {'rot': (4, -4, 2)},
        'head': {'rot': (9, -10, 3)},
        'left_arm': {'reach': ((4.7, BELT_Y + .3, -.6), (1, -.25, .55))},
        'left_hand': {'rot': (0, 0, 30)},
        'right_arm': {'reach': ((-5.7, CROTCH_Y + .4, -2.0), (-1, .1, .4))},
        'right_hand': {'rot': (-8, 0, 6)},
        # the knees apart, the shins crossing under it, the right in front, the toes pointing down
        'right_leg': {'rot': (-20, 0, 24)}, 'right_shin': {'rot': (26, 0, -50)}, 'right_foot': {'rot': (36, 0, 0)},
        'left_leg': {'rot': (-6, 0, -22)}, 'left_shin': {'rot': (44, 0, 44)}, 'left_foot': {'rot': (40, 0, 0)},
        **fist('right', 24), **fist('left', 40),
    },
    # (2.146.0) coming out of its user (Q) and going back into them: curled up, its forearms crossed before its chest,
    # its knees drawn up, its head down
    'summon': {
        'root': {'pos': (0, 2.5, 0)},
        'hips': {'rot': (6, 0, 0)},
        'torso': {'rot': (14, 0, 0)},
        'chest': {'rot': (12, 0, 0)},
        'head': {'rot': (16, 0, 0)},
        'right_arm': {'reach': ((1.0, SHOULDER_Y - 2.5, -4.6), (-1, -.6, .3))},
        'left_arm': {'reach': ((-1.0, SHOULDER_Y - 3.5, -5.0), (1, -.6, .3))},
        'right_leg': {'rot': (-64, 0, 5)}, 'right_shin': {'rot': (98, 0, 0)}, 'right_foot': {'rot': (28, 0, 0)},
        'left_leg': {'rot': (-50, 0, -5)}, 'left_shin': {'rot': (92, 0, 0)}, 'left_foot': {'rot': (28, 0, 0)},
        **fist('right', 60), **fist('left', 60),
    },
    # (2.166.0) at rest, now and then (user request: "가만히 있을띠 다양한 애니미이션 넣자 ... 골익도 너가 알아서"):
    # client/stand/GoldIdle takes it from idle into one of these and back, floating as idle does (the same height, the
    # legs dangling as idle's). Its fists on its hips, the elbows out wide, its chest out and its head up a little: proud
    'idle_hips': {
        'root': {'pos': (0, 2.5, 0)},
        'torso': {'rot': (-2, 0, 0)}, 'chest': {'rot': (-4, 0, 0)},
        'neck': {'rot': (-2, 0, 0)}, 'head': {'rot': (-5, 0, 0)},
        'right_arm': {'reach': ((-5.2, 17.8, -.8), (-1, .1, .3))},
        'left_arm': {'reach': ((5.2, 17.8, -.8), (1, .1, .3))},
        'right_leg': {'rot': (-4, 0, 3)}, 'right_shin': {'rot': (10, 0, 0)}, 'right_foot': {'rot': (22, 0, 0)},
        'left_leg': {'rot': (-12, 0, -3)}, 'left_shin': {'rot': (24, 0, 0)}, 'left_foot': {'rot': (26, 0, 0)},
    },
    # life in its palm: its right hand held out open to its right and a little before it, just under its shoulders'
    # height, the elbow down (away from its user: seen from behind them clear of its own head), its body and head turned
    # to it, looking into it (a little golden flower grows there and goes: client/stand/GoldIdleFx), its left fist on
    # its hip
    'idle_palm': {
        'root': {'pos': (0, 2.5, 0)},
        'torso': {'rot': (2, 8, 0)}, 'chest': {'rot': (2, 10, 0)},
        'neck': {'rot': (4, 14, 0)}, 'head': {'rot': (8, 22, -4)},
        'right_arm': {'reach': ((-11.8, 22.2, -5.0), (-1, -.8, .2))},
        'left_arm': {'reach': ((5.2, 17.8, -.8), (1, .1, .3))},
        'right_leg': {'rot': (-4, 0, 2)}, 'right_shin': {'rot': (12, 0, 0)}, 'right_foot': {'rot': (22, 0, 0)},
        'left_leg': {'rot': (-14, 0, -2)}, 'left_shin': {'rot': (26, 0, 0)}, 'left_foot': {'rot': (26, 0, 0)},
    },
}


def chest_at(spec):
    """(2.154.0) Where a stance puts the chest (4x4, model units, soles at 0): down from the root, as the game's model
    places it."""
    m = np.eye(4)
    for name in ('root', 'hips', 'torso', 'chest'):
        m = m @ rig.bone_matrix(rig.BONES[name], spec.get(name, {}))
    return m


def reaching(spec):
    """A stance with what its arms reach for carried out with the body. An arm can be held (2.162.0: "hold": where its
    grip is from its shoulder in arm lengths and which way the point of its elbow faces, both in the stance's chest's frame): it bends
    and turns with the chest the same whatever the body's proportions. An arm can also be carried (2.154.0: "carry":
    where its grip goes and where its elbow points, written as if the body stood in the guard): it reaches there in the
    guard's chest, carried round with this stance's chest. So the arm holds to the chest as it does in the guard however
    the body turns, and a stance whose arms are carried blends with the guard and the others without the arm going round
    the far way (an arm reaching for a point in the model has to turn as far as the body does, and then some). Or its fist
    can be cocked by the head (2.161.3: "cock": how far right of, above and behind the head's joint the grip goes, and
    where the elbow points)."""
    carry = chest_at(spec) @ np.linalg.inv(chest_at(POSES['guard']))
    chest = chest_at(spec)

    def placed(e, name):
        if 'hold' in e:
            (rel, elbow), arm = e['hold'], rig.BONES[name]
            shoulder = chest @ np.array([*arm.pivot, 1.0])
            at = shoulder[:3] + chest[:3, :3] @ (np.array(rel, dtype=np.float64) * ARM)
            pole = chest[:3, :3] @ np.array(elbow, dtype=np.float64)
            return {**{k: v for k, v in e.items() if k != 'hold'}, 'reach': (tuple(float(v) for v in at), tuple(float(v) for v in pole))}
        if 'carry' in e:
            at = carry @ np.array([*e['carry'][0], 1.0])
            pole = carry[:3, :3] @ np.array(e['carry'][1], dtype=np.float64)
            return {**{k: v for k, v in e.items() if k != 'carry'}, 'reach': (tuple(at[:3]), tuple(pole))}
        if 'cock' in e:
            (right, up, back), pole = e['cock']
            at = head_at(spec) + np.array([-right, up, back])
            return {**{k: v for k, v in e.items() if k != 'cock'}, 'reach': (tuple(float(v) for v in at), pole)}
        return e
    return {n: placed(e, n) for n, e in spec.items()}


def head_at(spec):
    """(2.161.3) Where a stance puts the head's joint (model units, soles at 0): a fist cocked by the head ("cock") is
    placed from it."""
    m = chest_at(spec)
    for name in ('neck', 'head'):
        m = m @ rig.bone_matrix(rig.BONES[name], spec.get(name, {}))
    return (m @ np.array([*rig.BONES['head'].pivot, 1.0]))[:3]


# ---------------------------------------------------------------- the muda rush (2.147.0)
# Its E (user request: "E스킬 무다러시 부터 만들자"): floating in a fighting stance it drives its fists out straight one
# after the other, the shoulder behind each, while the other comes back to the guard, as Star Platinum's rush does
# (tools/stand/make_star_platinum.py's rush stances, which these follow at this figure's heights). Each stance has one
# fist out -- at the middle, high or low -- and client/stand/GoldRush goes from one to the next, left and right in turn.
# The guard is what it holds before the first fist and after the last.
FIST = {**fist('right', 100), **fist('left', 100)}
RUSH_OUT = {'mid': ((1.0, SHOULDER_Y - 2.4, -24.0), 0.0), 'hi': ((1.8, SHOULDER_Y + 2.8, -24.0), -5.0),
            'lo': ((.4, SHOULDER_Y - 7.8, -23.0), 8.0)}
# the other fist back in the guard: in front of the chest, under the big head
RUSH_BACK = {'left': ((2.8, SHOULDER_Y + .9, -5.6), (.6, -1, .2)), 'right': ((-2.8, SHOULDER_Y + .9, -5.6), (-.6, -1, .2))}
RUSH_RISE = {'mid': 0.0, 'hi': .4, 'lo': -.9}

POSES['guard'] = {
    'root': {'pos': (0, .6, -.9)},
    'hips': {'rot': (14, 24, 0)}, 'torso': {'rot': (9, 4, 0)}, 'chest': {'rot': (7, 4, 0)},
    'neck': {'rot': (-10, -12, 0)}, 'head': {'rot': (-12, -18, 0)},
    'left_arm': {'reach': ((2.6, SHOULDER_Y + 1.2, -6.4), (.6, -1, .2))},
    'right_arm': {'reach': ((-2.6, SHOULDER_Y - .5, -4.8), (-.4, -1, .1))},
    'left_leg': {'rot': (-34, 0, -4)}, 'left_shin': {'rot': (42, 0, 0)}, 'left_foot': {'rot': (18, 0, 0)},
    'right_leg': {'rot': (22, 0, 6)}, 'right_shin': {'rot': (44, 0, 0)}, 'right_foot': {'rot': (34, 0, 0)},
    **FIST,
}


def rush_stance(side, where):
    """The barrage with the {side} fist thrown out straight {where} (mid, hi or lo), the other one back in the guard."""
    target, dip = RUSH_OUT[where]
    s = 1 if side == 'left' else -1          # the left side is +x, and turning +y brings the left shoulder forward
    other = 'right' if side == 'left' else 'left'
    return {
        'root': {'pos': (0, .6 + RUSH_RISE[where], -1.4)},
        'hips': {'rot': (11, 6 * s, 0)}, 'torso': {'rot': (8 + .3 * dip, 10 * s, 0)}, 'chest': {'rot': (6 + .6 * dip, 16 * s, 0)},
        'neck': {'rot': (-9 - .3 * dip, -12 * s, 0)}, 'head': {'rot': (-12 - .5 * dip, -16 * s, 0)},
        side + '_arm': {'reach': ((target[0] * s, target[1], target[2]), (.5 * s, -1, 0))},
        other + '_arm': {'reach': RUSH_BACK[other]},
        'left_leg': {'rot': (-24, 0, -4)}, 'left_shin': {'rot': (34, 0, 0)}, 'left_foot': {'rot': (16, 0, 0)},
        'right_leg': {'rot': (16, 0, 6)}, 'right_shin': {'rot': (40, 0, 0)}, 'right_foot': {'rot': (30, 0, 0)},
        **FIST,
    }


for _side in ('left', 'right'):
    for _where in ('mid', 'hi', 'lo'):
        POSES['rush_' + _side[0] + ('' if _where == 'mid' else '_' + _where)] = rush_stance(_side, _where)

# R, the sensory overdrive (2.148.0): one heavy punch (client/stand/GoldPunch goes guard -> over_wind -> over_punch ->
# guard). Wound up: dropped low and back, the hips wound far round to the right, the right fist drawn far back at the
# shoulder's height with the elbow out behind it, the left hand held out open at whoever it is for, the head turned back
# onto them. Thrown: the hips and chest whipped round the other way and the whole body driven forward behind the right
# fist at full stretch, the left fist torn back to the ribs with its elbow behind it, the rear leg straight out behind.
POSES['over_wind'] = {
    'root': {'pos': (0, -.9, 3.2)},
    'hips': {'rot': (6, 60, 0)}, 'torso': {'rot': (4, 20, 0)}, 'chest': {'rot': (2, 16, 0)},
    'neck': {'rot': (-6, -36, 0)}, 'head': {'rot': (-8, -52, 0)},
    # (behind the hip the arm was half a turn from the guard's, and the blend of the two had no short way: it flipped)
    'right_arm': {'reach': ((-7.0, SHOULDER_Y - 1.5, 12.0), (-1, 0, 1))},
    'left_arm': {'reach': ((5.6, SHOULDER_Y + .4, -19.0), (.7, -1, 0))},
    'left_leg': {'rot': (-48, 0, -8)}, 'left_shin': {'rot': (66, 0, 0)}, 'left_foot': {'rot': (14, 0, 0)},
    'right_leg': {'rot': (12, 0, 10)}, 'right_shin': {'rot': (72, 0, 0)}, 'right_foot': {'rot': (32, 0, 0)},
    **fist('right', 100), **fist('left', 12),
}
POSES['over_punch'] = {
    'root': {'pos': (0, -.2, -8.6)},
    'hips': {'rot': (30, -40, 0)}, 'torso': {'rot': (14, -20, 0)}, 'chest': {'rot': (9, -18, 0)},
    'neck': {'rot': (-15, 32, 0)}, 'head': {'rot': (-20, 38, 0)},
    'right_arm': {'reach': ((.2, SHOULDER_Y - 5.2, -40.0), (-.5, -1, 0))},
    'left_arm': {'reach': ((6.9, SHOULDER_Y - 6.6, -1.2), (.3, .3, 1))},
    'left_leg': {'rot': (-58, 0, -4)}, 'left_shin': {'rot': (46, 0, 0)}, 'left_foot': {'rot': (0, 0, 0)},
    'right_leg': {'rot': (60, 0, 6)}, 'right_shin': {'rot': (0, 0, 0)}, 'right_foot': {'rot': (50, 0, 0)},
    **FIST,
}

# Y, the healing (2.149.0): one fist driven in and left in (user: "주먹을 한 번 꽂아서 주먹을 박아넣고 힐 되게";
# client/stand/GoldHeal goes guard -> mend -> guard, the same for another tapped and for its user held). It leans in on
# its front leg with the hips and chest turned behind the right fist, which is out straight at a body's chest and stays
# there; the left fist is back at the ribs, the head bowed a little onto the fist it has driven in.
POSES['mend'] = {
    'root': {'pos': (0, .3, -3.6)},
    'hips': {'rot': (13, -18, 0)}, 'torso': {'rot': (9, -12, 0)}, 'chest': {'rot': (7, -14, 0)},
    'neck': {'rot': (-2, 16, 0)}, 'head': {'rot': (2, 20, 0)},
    'right_arm': {'reach': ((-.6, SHOULDER_Y - 3.4, -24.5), (-.5, -1, 0))},
    'left_arm': {'reach': RUSH_BACK['left']},
    'left_leg': {'rot': (-30, 0, -4)}, 'left_shin': {'rot': (36, 0, 0)}, 'left_foot': {'rot': (14, 0, 0)},
    'right_leg': {'rot': (26, 0, 6)}, 'right_shin': {'rot': (30, 0, 0)}, 'right_foot': {'rot': (36, 0, 0)},
    **FIST,
}

# H, the tree of life (2.152.0, user: "내리치지 말고 스탠드가 땅을 만지고 나무가 자라나게"; client/stand/GoldTree goes
# idle -> ground -> idle): down on its left knee, sitting back on that heel with its right foot planted out before it and
# that knee out to its side, it bows over and lays its open right palm flat on the ground ahead of it, fingers ahead and a
# little in, its left arm thrown out behind it, its head bowed over the palm. Its left leg is aimed (the thigh forward
# and down to the knee on the ground, the shin back along the ground, the instep down); kneeling() sets the rest from
# this body's lengths: how low it sits for that knee to touch, where its right knee goes for that foot to stand flat,
# and how far down its right arm reaches for that palm to lie on the ground (GoldExperienceModelTest holds all three to
# the ground).
GROUND_ARM = ((-3.4, 1.0, -8.0), (-1, .3, .3))
POSES['ground'] = {
    'root': {'pos': (0, -15.2, 3.5)},
    'hips': {'rot': (40, -8, 0)}, 'torso': {'rot': (16, -6, 0)}, 'chest': {'rot': (10, -4, 0)},
    'neck': {'rot': (-16, 6, 0)}, 'head': {'rot': (-10, 6, 0)},
    # (2.162.0) the palm nearer under its shoulder than the stance was written: this body's arm is shorter for its height
    'right_arm': {'reach': ((-4.6, -.38, -6.0), (-1, .4, .2))},
    'right_hand': {'aim': ((.173, -.08, -.982), (.982, 0, .173))},
    'left_arm': {'reach': ((6.4, 9.0, 2.4), (1, .3, -.4))},
    'left_leg': {'aim': ((1.231, -3.976, -8.761), (-.119, -.91, .396))},
    'left_shin': {'aim': ((0, .07, .998), (0, -.998, .07))},
    'left_foot': {'aim': ((0, 1, 0), (0, 0, 1))},
    'right_leg': {'aim': ((-7.273, 4.137, -4.907), (-.012, .756, .655))},
    'right_shin': {'aim': ((3.224, -8.314, -3.556), (-.782, -.037, -.622))},
    'right_foot': {'aim': ((0, -1, 0), (-.407, 0, -.914))},
    **fist('left', 10),
}

# The basic attack (2.154.0, user request: "마지막으로 평타 만들자"; asked and answered: "스타플래티나처럼 주먹 4타"):
# Star Platinum's four punches (tools/stand/make_star_platinum.py's) at this figure's heights, thrown from the guard
# above (the left side forward): 1 a left jab, 2 a right cross, 3 a left hook, 4 a right with the whole body behind it.
# Each has its loading stance and its strike (client/stand/GoldCombo goes guard -> wind -> strike -> guard, the next
# taking over before the last is back). Every load coils the body round away from the blow, low and back; every strike
# drives the whole body after the fist, the hips and shoulders wheeled through, leaning over the front leg with the
# back leg kicked out straight. The straights reach out past the stand's own arm's length (the arm then straight).
# The arms that are not punching, and the loads, are carried with the chest (written as if the body stood in the guard,
# reaching() turns them with it): so the guard's hand stays at the chin however the body wheels, and no arm has to turn
# the far way round between one stance and the next (the first build reached every hand for a point in the model, and
# with the body wheeled 60 to 90 degrees off the guard an arm then went over half a turn between stances: it flipped).
GUARD_L = ((2.6, SY + 1.2, -6.4), (.6, -1, .2))
GUARD_R = ((-2.6, SY - .5, -4.8), (-.4, -1, .1))
LEGS_LOAD = {'left_leg': {'rot': (-30, 0, -4)}, 'left_shin': {'rot': (50, 0, 0)}, 'left_foot': {'rot': (18, 0, 0)},
             'right_leg': {'rot': (24, 0, 6)}, 'right_shin': {'rot': (50, 0, 0)}, 'right_foot': {'rot': (34, 0, 0)}}
POSES['jab_wind'] = {
    'root': {'pos': (0, 0, 1.2)},
    'hips': {'rot': (13, 34, 0)}, 'torso': {'rot': (9, 8, 0)}, 'chest': {'rot': (7, 8, 0)},
    'neck': {'rot': (-10, -17, 0)}, 'head': {'rot': (-12, -24, 0)},
    # coiled a little further round, the fists held up where they are in the guard (drawn in to the chin, the left
    # went the far way round from how it is summoned, a hand on the hip, and Q then the attack at once flipped it)
    'left_arm': {'carry': GUARD_L},
    'right_arm': {'carry': GUARD_R},
    **LEGS_LOAD,
    **FIST,
}
POSES['jab'] = {
    'root': {'pos': (0, .7, -4.3)},
    'hips': {'rot': (20, 40, 0)}, 'torso': {'rot': (11, 12, 0)}, 'chest': {'rot': (7, 13, 0)},
    'neck': {'rot': (-11, -21, 0)}, 'head': {'rot': (-14, -32, 0)},
    # the left arm shot out straight at the target, the lead shoulder rammed forward, the body lunging in after it
    'left_arm': {'reach': ((.4, SY - 2.2, -28.0), (.5, -1, 0))},
    'right_arm': {'carry': GUARD_R},
    'left_leg': {'rot': (-44, 0, -4)}, 'left_shin': {'rot': (28, 0, 0)}, 'left_foot': {'rot': (10, 0, 0)},
    'right_leg': {'rot': (38, 0, 6)}, 'right_shin': {'rot': (14, 0, 0)}, 'right_foot': {'rot': (46, 0, 0)},
    **FIST,
}
POSES['cross_wind'] = {
    'root': {'pos': (0, 0, 1.6)},
    'hips': {'rot': (13, 44, 0)}, 'torso': {'rot': (9, 12, 0)}, 'chest': {'rot': (7, 10, 0)},
    'neck': {'rot': (-10, -21, 0)}, 'head': {'rot': (-12, -32, 0)},
    # wound hard round to the right and low, the right fist cocked back by the cheek, the left still out at the target
    'left_arm': {'carry': ((3.0, SY + .8, -11.0), (.6, -1, .15))},
    'right_arm': {'carry': ((-2.9, SY - .3, -4.6), (-.45, -1, .15))},
    'left_leg': {'rot': (-29, 0, -4)}, 'left_shin': {'rot': (50, 0, 0)}, 'left_foot': {'rot': (18, 0, 0)},
    'right_leg': {'rot': (24, 0, 8)}, 'right_shin': {'rot': (52, 0, 0)}, 'right_foot': {'rot': (34, 0, 0)},
    **FIST,
}
POSES['cross'] = {
    'root': {'pos': (0, .5, -4.7)},
    'hips': {'rot': (20, -24, 0)}, 'torso': {'rot': (11, -10, 0)}, 'chest': {'rot': (7, -10, 0)},
    'neck': {'rot': (-11, 15, 0)}, 'head': {'rot': (-14, 23, 0)},
    # the hips and shoulders wrenched round to the left, the right arm out straight, the left fist pulled back in to the guard
    'right_arm': {'reach': ((-.4, SY - 2.4, -28.5), (-.5, -1, 0))},
    'left_arm': {'carry': ((2.6, SY + .6, -6.0), (.6, -1, .2))},
    'left_leg': {'rot': (-42, 0, -4)}, 'left_shin': {'rot': (24, 0, 0)}, 'left_foot': {'rot': (10, 0, 0)},
    'right_leg': {'rot': (42, 0, 6)}, 'right_shin': {'rot': (12, 0, 0)}, 'right_foot': {'rot': (50, 0, 0)},
    **FIST,
}
POSES['hook_wind'] = {
    'root': {'pos': (0, -.7, 1.6)},
    'hips': {'rot': (14, -22, 7)}, 'torso': {'rot': (11, -15, 7)}, 'chest': {'rot': (7, -9, 5)},
    'neck': {'rot': (-8, 16, -6)}, 'head': {'rot': (-12, 20, -6)},
    # dropped low, the weight on the left leg, the body flung open to the left, the left elbow raised out at the side
    # and the fist cocked up beside the head
    'left_arm': {'carry': ((8.8, SY + .9, -4.0), (1, -.3, .3))},
    'right_arm': {'carry': GUARD_R},
    'left_leg': {'rot': (-25, 0, -9)}, 'left_shin': {'rot': (58, 0, 0)}, 'left_foot': {'rot': (16, 0, 0)},
    'right_leg': {'rot': (20, 0, 9)}, 'right_shin': {'rot': (50, 0, 0)}, 'right_foot': {'rot': (34, 0, 0)},
    **FIST,
}
POSES['hook'] = {
    'root': {'pos': (0, .5, -3.4)},
    'hips': {'rot': (16, 50, -5)}, 'torso': {'rot': (9, 18, -5)}, 'chest': {'rot': (7, 18, 0)},
    'neck': {'rot': (-8, -30, 0)}, 'head': {'rot': (-11, -46, 0)},
    # the body wrenched round to the right, the left arm whipped round level with the elbow out at the shoulder's
    # height and bent square, the fist smashing in across the front at the target
    'left_arm': {'carry': ((2.4, SY - .5, -7.6), (1, .1, .4))},
    'right_arm': {'carry': GUARD_R},
    'left_leg': {'rot': (-33, 0, -4)}, 'left_shin': {'rot': (26, 0, 0)}, 'left_foot': {'rot': (10, 0, 0)},
    'right_leg': {'rot': (29, 0, 13)}, 'right_shin': {'rot': (28, 0, 0)}, 'right_foot': {'rot': (40, 0, 0)},
    **FIST,
}
POSES['finish_wind'] = {
    'root': {'pos': (0, 3.0, 2.8)},
    'hips': {'rot': (-11, 54, 0)}, 'torso': {'rot': (-9, 17, 0)}, 'chest': {'rot': (-7, 13, 0)},
    'neck': {'rot': (4, -31, 0)}, 'head': {'rot': (8, -43, 0)},
    # rearing up and back, wound right round, the right fist kept up high by the cheek and so carried far back with the
    # body (drawn back by the arm alone it went the far way round from the guard), the left arm out at the target taking
    # aim, the knees drawn up to spring
    'right_arm': {'carry': ((-5.1, SY + 1.6, -2.0), (-.6, -1, .25))},
    'left_arm': {'carry': ((3.6, SY + .6, -14.0), (.6, -1, .1))},
    'left_leg': {'rot': (-50, 0, -6)}, 'left_shin': {'rot': (70, 0, 0)}, 'left_foot': {'rot': (16, 0, 0)},
    'right_leg': {'rot': (9, 0, 8)}, 'right_shin': {'rot': (72, 0, 0)}, 'right_foot': {'rot': (34, 0, 0)},
    **FIST,
}
POSES['finish'] = {
    'root': {'pos': (0, 0, -7.8)},
    'hips': {'rot': (27, -26, 0)}, 'torso': {'rot': (13, -12, 0)}, 'chest': {'rot': (9, -10, 0)},
    'neck': {'rot': (-14, 20, 0)}, 'head': {'rot': (-19, 26, 0)},
    # the whole body explodes forward, wheeling round to the left and flung far over the front leg, the right arm driven
    # straight through the target, the left fist pulled back in, low, the back leg flung out straight behind
    'right_arm': {'reach': ((0.0, SY - 4.4, -36.0), (-.5, -1, 0))},
    'left_arm': {'carry': ((2.8, SY - .5, -6.4), (.6, -1, .25))},
    'left_leg': {'rot': (-52, 0, -4)}, 'left_shin': {'rot': (42, 0, 0)}, 'left_foot': {'rot': (0, 0, 0)},
    'right_leg': {'rot': (55, 0, 6)}, 'right_shin': {'rot': (0, 0, 0)}, 'right_foot': {'rot': (46, 0, 0)},
    **FIST,
}
M1 = ('jab_wind', 'jab', 'cross_wind', 'cross', 'hook_wind', 'hook', 'finish_wind', 'finish')

# G, the seven pages' last blow (2.161.3: make_gold_experience.py's): drawn back, the elbow far back and the fist
# cocked by the back of the head on its right, clear of the face, then loaded further, then driven straight into the face.
POSES['beat_wind'] = {
    'root': {'pos': (0, 1.2, 3.0)},
    'hips': {'rot': (-4, 30, 0)}, 'torso': {'rot': (-6, 14, 0)}, 'chest': {'rot': (-8, 12, 0)},
    'neck': {'rot': (6, -22, 0)}, 'head': {'rot': (6, -30, 0)},
    'right_arm': {'cock': ((6.6, 2.2, 3.2), (-.7, -.5, 1))},
    'left_arm': {'reach': ((4.6, SY - 1.2, -17.0), (.6, -1, .1))},
    'left_leg': {'rot': (-42, 0, -6)}, 'left_shin': {'rot': (64, 0, 0)}, 'left_foot': {'rot': (16, 0, 0)},
    'right_leg': {'rot': (14, 0, 10)}, 'right_shin': {'rot': (70, 0, 0)}, 'right_foot': {'rot': (32, 0, 0)},
    **fist('right', 100), **fist('left', 12),
}
POSES['beat_load'] = {
    'root': {'pos': (0, 1.6, 4.6)},
    'hips': {'rot': (-8, 40, 0)}, 'torso': {'rot': (-9, 18, 0)}, 'chest': {'rot': (-10, 16, 0)},
    'neck': {'rot': (8, -28, 0)}, 'head': {'rot': (8, -40, 0)},
    'right_arm': {'cock': ((7.0, 3.0, 4.2), (-.7, -.4, 1))},
    'left_arm': {'reach': ((5.0, SY - .6, -18.0), (.6, -1, .1))},
    'left_leg': {'rot': (-50, 0, -8)}, 'left_shin': {'rot': (72, 0, 0)}, 'left_foot': {'rot': (16, 0, 0)},
    'right_leg': {'rot': (18, 0, 10)}, 'right_shin': {'rot': (78, 0, 0)}, 'right_foot': {'rot': (34, 0, 0)},
    **fist('right', 100), **fist('left', 8),
}
# (2.161.3) The strike (make_gold_experience.py's): it ends in beat_blow, finish with the left fist pulled back in to
# the ribs, and goes there from beat_load by way of three stances made along the way (beat_throws), the right fist on
# the straight line from where it is cocked to where it lands (blended straight the arm turned as a whole and the fist
# swung round, and finish's left fist stood out at the side: from the eyes of the one struck, a T).
POSES['beat_blow'] = {**POSES['finish'], 'left_arm': {'carry': ((5.4, SY - 7.6, -1.4), (.3, -.6, 1))}}
THROWS = (.25, .5, .75)                  # how far along the strike each stance between is (client/stand/GoldBeatdown.THROWN)
THROW_LEAD = {'root': 1.2, 'hips': .8, 'torso': .9}   # the hips lead, the chest and the arms follow, the lunge gathers
THROW_OPEN = 1.6                         # the elbow opens slowly and then faster: k ** THROW_OPEN of it at share k
# (2.162.0) the left arm on its way back to the ribs in each stance between, held as the box-built figure's is (HELD)
THROWN_LEFT = (((0.421, -0.672, -0.468), (0.048, -0.827, 0.559)), ((-0.105, -0.764, -0.344), (-0.138, -0.535, 0.833)),
               ((-0.191, -0.742, -0.04), (-0.193, -0.018, 0.981)))
# (2.162.0) the right arm in each stance between as the box-built figure holds it (HELD), and how far its fist is drawn in
# from there to the straight line it is driven along
THROWN_RIGHT = (((0.429, 0.102, -0.528), (-0.65, -0.587, -0.483)), ((0.263, 0.218, -0.742), (-0.503, -0.703, -0.503)),
                ((-0.211, 0.483, -0.779), (-0.622, -0.487, -0.613)))
THROW_IN = .5


def beat_throws():
    """(2.161.3) The last blow's stances between beat_load and beat_blow (make_gold_experience.py's beat_throws): every
    bone but the arms' turned THROWS of the way (the hips ahead of the chest); the right fist on the straight line from
    where it is cocked to where it lands, as far along it as opens the elbow so much (THROW_OPEN), held as the box-built
    figure's is on its way (THROWN_RIGHT, THROW_IN); the left held on its way back to the ribs as that figure's is
    (THROWN_LEFT)."""
    a, b = reaching(POSES['beat_load']), reaching(POSES['beat_blow'])
    ta, tb = rig.pose_table(a, GRIPS), rig.pose_table(b, GRIPS)

    def grip(spec, side):
        return (placed(spec)[side + '_hand'] @ np.array([*GRIPS[side], 1.0]))[:3]

    def shoulder(spec, side):
        arm = rig.BONES[side + '_arm']
        return (placed(spec)[arm.parent] @ np.array([*arm.pivot, 1.0]))[:3]

    def bend(spec):
        return -rig.pose_table(spec, GRIPS).get('right_forearm', {}).get('rot', (0, 0, 0))[0]

    def lerp(x, y, k):
        return [float(p + (q - p) * k) for p, q in zip(x, y)]
    arms = ('right_arm', 'right_forearm', 'right_hand', 'left_arm', 'left_forearm', 'left_hand')
    f0, f1 = grip(a, 'right'), grip(b, 'right')
    out = {}
    for i, k in enumerate(THROWS):
        spec = {}
        for name in rig.BONES:
            if name in arms:
                continue
            ea, eb = ta.get(name, {}), tb.get(name, {})
            kk = k ** THROW_LEAD.get(name, 1.0)
            e = {'rot': lerp(ea.get('rot', (0, 0, 0)), eb.get('rot', (0, 0, 0)), kk)}
            if 'pos' in ea or 'pos' in eb:
                e['pos'] = lerp(ea.get('pos', (0, 0, 0)), eb.get('pos', (0, 0, 0)), kk)
            spec[name] = e
        # (2.162.0) the left held as the box-built figure's is on its way back (HELD, THROWN_LEFT)
        spec['left_arm'] = {'hold': THROWN_LEFT[i]}
        # (2.162.0) the right arm held as the box-built figure's is on the way (THROWN_RIGHT), its fist drawn halfway in to
        # the straight line from where it is cocked to where it lands, at the point on the line that opens the elbow so
        # much: this body's shorter arm held so alone would go off the line, and put on it the arm turned faster than in a
        # frame at the end
        held = reaching({**spec, 'right_arm': {'hold': THROWN_RIGHT[i]}})['right_arm']['reach']
        want, lo, hi = bend(a) + (bend(b) - bend(a)) * k ** THROW_OPEN, 0.0, 1.0
        for _ in range(40):
            mid = (lo + hi) / 2
            spec['right_arm'] = {'reach': (tuple(f0 + (f1 - f0) * mid), held[1])}
            if bend(spec) > want:
                lo = mid
            else:
                hi = mid
        on = f0 + (f1 - f0) * (lo + hi) / 2
        spec['right_arm'] = {'reach': (tuple(np.array(held[0]) + THROW_IN * (on - np.array(held[0]))), held[1])}
        for side in ('right', 'left'):
            ha, hb = ta.get(side + '_hand', {}), tb.get(side + '_hand', {})
            if ha or hb:
                spec[side + '_hand'] = {'rot': lerp(ha.get('rot', (0, 0, 0)), hb.get('rot', (0, 0, 0)), k)}
        out[f'beat_throw_{i + 1}'] = reaching(spec)
    return out


# ---------------------------------------------------------------- where things are in a stance
def placed(spec):
    """Every bone's place in a stance (4x4, model units, soles at 0), down from the root as the game's model moves it."""
    table = rig.pose_table(spec, GRIPS)
    world = {}
    for name, b in rig.BONES.items():
        world[name] = (world[b.parent] if b.parent else np.eye(4)) @ rig.bone_matrix(b, table.get(name, {}))
    return world


def _quat(R):
    t = float(np.trace(R))
    if t > 0:
        k = math.sqrt(t + 1) * 2
        return np.array([.25 * k, (R[2, 1] - R[1, 2]) / k, (R[0, 2] - R[2, 0]) / k, (R[1, 0] - R[0, 1]) / k])
    i = int(np.argmax(np.diag(R)))
    j, m = (i + 1) % 3, (i + 2) % 3
    k = math.sqrt(1 + R[i, i] - R[j, j] - R[m, m]) * 2
    q = np.zeros(4)
    q[0] = (R[m, j] - R[j, m]) / k
    q[1 + i] = .25 * k
    q[1 + j] = (R[j, i] + R[i, j]) / k
    q[1 + m] = (R[m, i] + R[i, m]) / k
    return q


def _qmul(a, b):
    w1, x1, y1, z1 = a
    w2, x2, y2, z2 = b
    return np.array([w1 * w2 - x1 * x2 - y1 * y2 - z1 * z2, w1 * x2 + x1 * w2 + y1 * z2 - z1 * y2,
                     w1 * y2 - x1 * z2 + y1 * w2 + z1 * x2, w1 * z2 + x1 * y2 - y1 * x2 + z1 * w2])


def skinned(spec):
    """The body in a stance: every vertex moved by its bones as their weights share it, by dual quaternions (as the
    game draws it: client/stand/GoldExperienceMesh)."""
    world = placed(spec)
    names, pos, bones, weights = BODY
    dq = []
    for n in names:
        M = world[n]
        q = _quat(M[:3, :3])
        dq.append((q, .5 * _qmul(np.array([0.0, *M[:3, 3]]), q)))
    turns, offs = np.array([q for q, _ in dq]), np.array([e for _, e in dq])
    used = (bones != 255) & (weights > 0)
    k = np.where(used, bones, 0)
    # every turn on the side of the vertex's first bone's
    first = turns[k[np.arange(len(pos)), used.argmax(1)]]
    near = np.where(np.einsum('vcq,vq->vc', turns[k], first) >= 0, 1.0, -1.0) * np.where(used, weights, 0.0)
    r, d = np.einsum('vc,vcq->vq', near, turns[k]), np.einsum('vc,vcq->vq', near, offs[k])
    ln = np.linalg.norm(r, axis=1, keepdims=True)
    r, d = r / ln, d / ln
    move = 2 * _qmul(d.T, (r * (1, -1, -1, -1)).T).T[:, 1:]
    u = r[:, 1:]
    return pos + 2 * np.cross(u, np.cross(u, pos) + r[:, :1] * pos) + move


def stance_points(spec):
    """Where each fist's knuckles and each shoulder are in a stance (model units, soles at 0)."""
    world = placed(spec)
    out = {}
    for side, p in KNUCKLES.items():
        q = world[side + '_hand'] @ np.array([*p, 1.0])
        out[side] = [round(float(v), 3) for v in q[:3]]
        q = world[side + '_arm'] @ np.array([*rig.BONES[side + '_arm'].pivot, 1.0])
        out[side + '_shoulder'] = [round(float(v), 3) for v in q[:3]]
    return out


HAND = ('right_hand',)
# the leg it kneels on, and what of the other stands on the ground (its own look's knees are shared by the thigh and the shin)
KNEE, SOLE = (('left_shin',), ('right_foot',)) if ANKLES else (('left_leg', 'left_shin'), ('right_shin',))


def lowest(body, carriers=None):
    """The lowest point of the body, or of what the named bones carry (model units)."""
    sel = np.ones(len(body), bool) if carriers is None else np.isin(CARRIER, carriers)
    return body[sel][int(np.argmin(body[sel, 1]))]


def touches(spec):
    """(2.152.0) What of the stance touches the ground: the lowest of the palm, the knee down, the foot planted, and of it
    all (GoldExperienceModelTest and GoldExperiencePixelModelTest hold them to the ground)."""
    body = skinned(spec)
    pick = {'palm': lowest(body, HAND), 'knee': lowest(body, KNEE), 'sole': lowest(body, SOLE), 'lowest': lowest(body)}
    return {k: [round(float(v), 3) for v in p] for k, p in pick.items()}


def down(spec):
    """The root lowered until the left knee touches the ground, and the right arm reaching down until its palm lies on it."""
    body = skinned(reaching(spec))
    drop = float(lowest(body, KNEE)[1])
    root = list(spec['root']['pos'])
    root[1] -= drop
    spec['root'] = {'pos': tuple(root)}
    body = skinned(reaching(spec))
    palm = float(lowest(body, HAND)[1]) - .05
    target, pole_arm = spec['right_arm']['reach']
    spec['right_arm'] = {'reach': ((target[0], target[1] - palm, target[2]), pole_arm)}


def settle(spec, hip, ahead):
    """(2.228.0) Kneeling without ankles: the right shin stands straight up on the ground, so the block it ends in lies flat on
    it; the thigh goes from the hip to the knee over it, out the way it was aimed (ahead)."""
    leg = float(np.linalg.norm(PIVOT['right_shin'] - PIVOT['right_leg']))
    up = float(np.clip(PIVOT['right_shin'][1] - hip[1], -leg + 1e-3, leg - 1e-3))
    along = norm((ahead[0], 0.0, ahead[2])) * math.sqrt(leg * leg - up * up)
    spec['right_leg'] = {'aim': ((float(along[0]), up, float(along[2])), spec['right_leg']['aim'][1])}
    spec['right_shin'] = {'aim': ((0, -1, 0), spec['right_foot']['aim'][1])}
    down(spec)


def kneeling(spec):
    """(2.155.0) The kneeling stance on this body: its right knee placed so that foot stands flat where it stood before
    (out before it and to its right, its ankle as high off the ground as it is standing), its root lowered until the
    left knee touches the ground, and its right arm reaching down until the palm lies on it. The left leg's aims, the
    trunk's turns and where the palm goes along the ground are the stance's own."""
    spec = {k: dict(v) for k, v in spec.items()}
    leg = float(np.linalg.norm(PIVOT['right_shin'] - PIVOT['right_leg']))
    shin = float(np.linalg.norm(PIVOT['right_foot'] - PIVOT['right_shin'])) if ANKLES else 0.0
    # the box-built figure's right ankle from its hip in this stance (its thigh 9.7 and its shin 9.6 along their aims),
    # out and forward as far again for these longer legs
    then = norm(spec['right_leg']['aim'][0]) * 9.7 + norm(spec['right_shin']['aim'][0]) * 9.6
    ahead = np.array([then[0], 0.0, then[2]]) * (leg + shin) / (9.7 + 9.6)
    pole = norm(spec['right_leg']['aim'][0])
    for _ in range(6):
        world = placed(reaching(spec))
        hip = (world['right_leg'] @ np.array([*PIVOT['right_leg'], 1.0]))[:3]
        if not ANKLES:
            settle(spec, hip, pole)
            continue
        ankle = hip + ahead
        ankle[1] = PIVOT['right_foot'][1]
        d = ankle - hip
        dist = float(np.clip(np.linalg.norm(d), abs(leg - shin) + 1e-3, leg + shin - 1e-3))
        u = norm(d)
        v = norm(pole - (pole @ u) * u)
        a = (leg * leg - shin * shin + dist * dist) / (2 * dist)
        knee = hip + u * a + v * math.sqrt(max(0.0, leg * leg - a * a))
        spec['right_leg'] = {'aim': (tuple(knee - hip), spec['right_leg']['aim'][1])}
        spec['right_shin'] = {'aim': (tuple(hip + u * dist - knee), spec['right_shin']['aim'][1])}
        down(spec)
    return spec


if not ANKLES:
    # (2.228.0) its own look's hand is a plain block: it goes straight down with the arm, its end flat on the ground
    # and it bows a little lower, so that the arm reaches there
    POSES['ground'] = {**POSES['ground'], 'hips': {'rot': (43, -8, 0)}, 'torso': {'rot': (17, -6, 0)}, 'chest': {'rot': (12, -4, 0)},
                       'neck': {'rot': (-18, 6, 0)}, 'head': {'rot': (-14, 6, 0)},
                       'right_arm': {'reach': GROUND_ARM}, 'right_hand': {'aim': ((0, -1, 0), (-.173, 0, -.982))}}
POSES['ground'] = kneeling(POSES['ground'])

# (2.162.0) The arms as the box-built figure holds them (tools/stand/make_gold_experience_classic.py's stances, which the
# figure has held and been seen in since 2.145.0): where each grip is from its shoulder in arm lengths and which way the
# point of its elbow faces (from the shoulder, the upper arm's way and away from where the forearm folds: defined as well
# for an arm out straight, whose elbow is on the line), measured in each stance's chest's frame (+x its left, +y up, +z
# its back). The trunk turns as that
# figure's does in every stance, and this body's arm is held the same way: it bends as far and points the same way in
# each, so it goes from one stance to the next as that figure's always has (written for this body's shorter arm from the
# same places, the guard's fists came back level with its shoulders, the elbows behind them, and between the guard and
# the punches the arms went half a turn round). The fists land a third nearer, where a shorter arm held so reaches.
HELD = {
    'hero': {'left': ((-0.09, -0.802, 0.025), (0.812, -0.28, 0.512)), 'right': ((-0.15, -0.948, -0.268), (-0.813, -0.581, -0.035))},
    'summon': {'left': ((-0.586, -0.126, -0.377), (0.525, -0.751, -0.399)), 'right': ((0.588, -0.096, -0.294), (-0.495, -0.785, -0.374))},
    'guard': {'left': ((0.246, 0.282, 0.012), (0.23, -0.972, 0.035)), 'right': ((0.334, 0.237, -0.043), (-0.242, -0.701, -0.671))},
    'rush_l': {'left': ((0.462, 0.396, -0.792), (0.706, -0.326, -0.629)), 'right': ((0.219, 0.315, -0.281), (-0.48, -0.744, -0.464))},
    'rush_l_hi': {'left': ((0.467, 0.505, -0.724), (0.758, -0.209, -0.618)), 'right': ((0.229, 0.265, -0.342), (-0.511, -0.785, -0.35))},
    'rush_l_lo': {'left': ((0.447, 0.326, -0.831), (0.66, -0.397, -0.638)), 'right': ((0.199, 0.395, -0.162), (-0.411, -0.604, -0.683))},
    'rush_r': {'left': ((-0.219, 0.315, -0.281), (0.48, -0.744, -0.464)), 'right': ((-0.462, 0.396, -0.792), (-0.706, -0.326, -0.629))},
    'rush_r_hi': {'left': ((-0.229, 0.265, -0.342), (0.511, -0.785, -0.35)), 'right': ((-0.467, 0.505, -0.724), (-0.758, -0.209, -0.618))},
    'rush_r_lo': {'left': ((-0.199, 0.395, -0.162), (0.411, -0.604, -0.683)), 'right': ((-0.447, 0.326, -0.831), (-0.66, -0.397, -0.638))},
    'over_wind': {'left': ((0.835, 0.12, 0.535), (0.495, -0.57, 0.655)), 'right': ((-0.517, 0.117, -0.586), (-0.521, -0.825, 0.219))},
    'over_punch': {'left': ((0.339, -0.218, -0.486), (0.71, 0.352, 0.609)), 'right': ((-0.898, 0.402, 0.17), (-0.938, -0.342, -0.055))},
    'mend': {'left': ((-0.217, 0.291, -0.105), (0.425, -0.656, -0.624)), 'right': ((-0.659, 0.392, -0.639), (-0.793, -0.36, -0.491))},
    'jab_wind': {'left': ((0.246, 0.282, 0.012), (0.23, -0.972, 0.035)), 'right': ((0.334, 0.237, -0.043), (-0.242, -0.701, -0.671))},
    'jab': {'left': ((0.91, 0.38, -0.159), (0.896, -0.398, -0.197)), 'right': ((0.334, 0.237, -0.043), (-0.242, -0.701, -0.671))},
    'cross_wind': {'left': ((0.481, 0.434, -0.316), (0.562, -0.819, -0.117)), 'right': ((0.256, 0.218, 0.012), (-0.209, -0.698, -0.685))},
    'cross': {'left': ((0.179, 0.212, 0.052), (0.053, -0.998, 0.018)), 'right': ((-0.661, 0.548, -0.509), (-0.826, -0.213, -0.522))},
    'hook_wind': {'left': ((0.52, -0.014, 0.484), (-0.097, -0.994, -0.047)), 'right': ((0.334, 0.237, -0.043), (-0.242, -0.701, -0.671))},
    'hook': {'left': ((0.244, 0.178, -0.088), (-0.195, -0.491, 0.849)), 'right': ((0.334, 0.237, -0.043), (-0.242, -0.701, -0.671))},
    'finish_wind': {'left': ((0.546, 0.457, -0.382), (0.63, -0.753, -0.191)), 'right': ((0.162, 0.229, 0.091), (0.036, -0.605, -0.795))},
    'finish': {'left': ((0.23, 0.17, -0.01), (-0.153, -0.976, 0.155)), 'right': ((-0.703, 0.62, -0.345), (-0.866, -0.128, -0.483))},
    'beat_wind': {'left': ((0.883, -0.218, -0.412), (0.751, -0.612, 0.246)), 'right': ((-0.184, 0.283, -0.311), (-0.626, -0.547, 0.556))},
    'beat_load': {'left': ((0.977, -0.192, -0.074), (0.657, -0.497, 0.566)), 'right': ((-0.205, 0.28, -0.507), (-0.804, -0.487, 0.343))},
    'beat_blow': {'left': ((0.03, -0.66, 0.36), (-0.496, 0.308, 0.812)), 'right': ((-0.703, 0.62, -0.345), (-0.866, -0.128, -0.483))},
}
for _k, _arms in HELD.items():
    POSES[_k] = {**POSES[_k], **{side + '_arm': {'hold': held} for side, held in _arms.items()}}

if not ANKLES:
    # (2.228.0) curled up as it comes out, its two block fists are held side by side before its chest (crossed there as the
    # figure's are, one stood in the other)
    POSES['summon'] = {**POSES['summon'], 'left_arm': {'reach': SUMMON_FISTS['left']}, 'right_arm': {'reach': SUMMON_FISTS['right']}}

FIGHTING = ('guard', 'mend', *(k for k in POSES if k.startswith('rush_') or k.startswith('over_') or k.startswith('beat_')), *M1)


def lifted(spec):
    """A fighting stance floating LIFT higher, what its arms reach for with it."""
    out = dict(spec)
    x, y, z = spec.get('root', {}).get('pos', (0.0, 0.0, 0.0))
    out['root'] = {**spec.get('root', {}), 'pos': (x, y + LIFT, z)}
    for name, e in spec.items():
        for how in ('reach', 'carry'):
            if how in e:
                (px, py, pz), pole = e[how]
                out[name] = {**e, how: ((px, py + LIFT, pz), pole)}
    return out


for _k in FIGHTING:
    POSES[_k] = lifted(POSES[_k])


def wrap(d):
    return (d + 180.0) % 360.0 - 180.0


def nearest_turns(table):
    """(2.162.0) Each bone's turn written on the nearer of its two branches of angles (x + 180, 180 - y, z + 180 is the
    same turn): the one nearer no turn at all. The game blends the stances' turns and writes the blend back on the branch
    nearest the angles weighed directly (client/stand/StarPlatinumPoses), and a turn near the turns with the arm out
    straight up or down, written far round on the other branch, came back in a blend on the near one, 180 degrees across
    in a frame: the turn the same, the angles not."""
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


def palm_up(table):
    """(2.228.0) The hand held out turned over with its palm up, as an arm turns it: some of the way below the elbow, the
    rest at the wrist, and not quite straight up but a little towards its face (the back of its hand wears a ladybird; the
    flower grows on the other side of it: client/stand/GoldIdleFx)."""
    fore = rig.rot_matrix(table['right_forearm']['rot']) @ rig.rot_matrix((0, 45, 0))
    return {**table, 'right_forearm': {'rot': [round(float(v), 3) for v in rig.euler_of(fore)]}, 'right_hand': {'rot': [0.0, 65.0, 0.0]}}


def main():
    throws = beat_throws()
    if NAME != 'gold_experience':
        for act in ('idle_hips', 'idle_palm'):
            del POSES[act]
    tables = {**{k: rig.pose_table(reaching(v), GRIPS) for k, v in POSES.items()}, **{k: rig.pose_table(v, GRIPS) for k, v in throws.items()}}
    if 'idle_palm' in tables:
        tables['idle_palm'] = palm_up(tables['idle_palm'])
    poses = json.dumps({k: nearest_turns(v) for k, v in tables.items()}, indent=1)
    # where the fists are in the stances that strike, for their light (client/stand/GoldRush)
    points = {**{k: {**stance_points(reaching(v)), **(touches(reaching(v)) if k == 'ground' else {})}
                 for k, v in POSES.items() if k in ('guard', 'mend', 'ground', 'idle_palm') or (k == 'summon' and not ANKLES) or k.startswith('rush_') or k.startswith('over_') or k.startswith('beat_') or k in M1},
              **{k: stance_points(v) for k, v in throws.items()}}
    # (2.162.0) kneeling, the right hand's point is where its palm lies on the ground (where the tree's light comes from:
    # client/stand/GoldTree): the skin's hand is a block as thick as its arm, the middle of its end half that off the ground;
    # its own look's stands on its end, whose middle is on the ground
    end, palm = points['ground']['right'], points['ground']['palm']
    points['ground']['right'] = palm if ANKLES else [end[0], palm[1], end[2]]
    if 'idle_palm' in points:
        # (2.228.0) the flower grows in the middle of the palm, not at the end of the hand
        middle = placed(reaching(POSES['idle_palm']))['right_hand'] @ np.array([rig.BONES['right_hand'].pivot[0], 13.25, 0.0, 1.0])
        points['idle_palm']['right'] = [round(float(v), 3) for v in middle[:3]]
    fists = json.dumps(points, indent=1)
    (ROOT / 'stands').mkdir(parents=True, exist_ok=True)
    (ROOT / f'stands/{NAME}_poses.json').write_text(poses)
    (ROOT / f'stands/{NAME}_fists.json').write_text(fists)
    g = POSES['ground']
    print(f'{NAME}: {len(rig.BONES)} bones, {len(POSES)} stances; kneeling: root {g["root"]["pos"]}, touches {touches(reaching(g))}')


if __name__ == '__main__':
    main()
