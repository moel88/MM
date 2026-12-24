"""King Crimson's stances (2.225.0, fitted to its new body 2.226.0, its hands and feet plain blocks 2.226.1, slimmer with
its arms closer to it 2.226.2, stances of its own at rest and in what it does there 2.232.0): the body
tools/stand/sculpt_king_crimson.py makes, with the skeleton the game turns (Gold Experience's own look's: the same joints
at the same places, as Crazy Diamond's, but no ankles, and the eyes besides).

usage: python3 tools/stand/make_king_crimson.py [OUT]

It reads the skeleton (geo/entity/king_crimson.geo.json) and the body (stands/king_crimson_mesh.bin) under
src/main/resources/assets/celestialfall, or under OUT, and writes beside them:

  stands/king_crimson_poses.json   each stance: each bone's turn in degrees as Blockbench writes it (added to the bone's
                                   own) and its offset in units
  stands/king_crimson_fists.json   where each fist's knuckles and each shoulder are in each stance (for its skills: where
                                   its arm goes through whom it strikes, and its light), and the lowest point of the body in it

It comes out curled up as a stand does ('summon'), opens into the emperor's pose ('hero') and floats at rest ('idle'), now
and then doing something of its own (client/stand/CrimsonIdle: the stances 'idle_brow' and on, which its acts go through);
its figure ("/botand crimson", OP) can stand straight to be looked at too ('stand'). A user's stand (2.235.0) goes through
its skills' stances besides (R: client/stand/CrimsonMoves); those of the skills to come are made as the user names them. A
stance is written as Crazy Diamond's are
(tools/stand/make_crazy_diamond.py, sharing tools/stand/rig.py): every bone turned outright or aimed, an arm reaching its
grip to a place (model units, soles at 0, the front towards -z and the left side towards +x as the geo.json has them) with
the point of its elbow out one way.
"""
import json
import math
import struct
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import rig  # noqa: E402

ROOT = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parents[2] / 'src/main/resources/assets/celestialfall'
NAME = 'king_crimson'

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
# an arm reaches with the middle of its fist, the block it ends in; it strikes with that block's end (an arm's middle lies a
# quarter of a unit further in than its joints do)
MIDDLE = {'left': 5.75, 'right': -5.75}
GRIPS = {s: (x, 12.6, 0.0) for s, x in MIDDLE.items()}
KNUCKLES = {s: (x, 11.5, 0.0) for s, x in MIDDLE.items()}
# an arm's length from the shoulder's joint to the middle of its fist (units): a held arm's grip is written in these
ARM = float(np.linalg.norm(PIVOT['left_forearm'] - PIVOT['left_arm']) + np.linalg.norm(np.array(GRIPS['left']) - PIVOT['left_forearm']))

# ---------------------------------------------------------------- stances
# A head can be given its "gaze" instead of a turn (2.232.0): which way it faces, down, to its right and tipped to its left
# (degrees), whatever its body does: its eyes are what it is looked at for. An arm's "hold" is written in the chest's frame,
# its "out" in the model's: where the grip is from the shoulder in arm lengths, and the way the point of its elbow faces;
# its "face" says where the grip is by its head, in the head's own units.
POSES = {
    # standing as it is built, for looking at the model: its arms a little off its belt's wings and turned out, so that the
    # backs of its hands (their guards' points, the green stones on their knuckles) are seen from ahead
    'stand': {'right_arm': {'rot': (0, -16, 7)}, 'left_arm': {'rot': (0, 16, -7)},
              'right_forearm': {'rot': (-6, -14, 0)}, 'left_forearm': {'rot': (-6, 14, 0)}},
    # floating at rest (2.232.0, after the original's own picture, JOJO A-GO-GO!: bent forward over its hanging arms, its
    # head up, staring): the boss's stand looming behind him, a predator about to strike. Hunched forward, its chin down to
    # glare from under Epitaph's brow; its right side a little forward, its elbows drawn back and its fists hanging by its
    # hips, the right one ready to drive through a chest; its right knee forward, its left leg trailing
    'idle': {
        'root': {'pos': (0, 3.0, 0)},
        'hips': {'rot': (6, -8, 0)}, 'torso': {'rot': (6, 3, 0)}, 'chest': {'rot': (7, 3, 0)},
        'neck': {'rot': (-4, 0, 0)}, 'head': {'gaze': (7, 0, 0)},
        'right_arm': {'rot': (-2, -16, 10)}, 'right_forearm': {'rot': (-38, -10, 0)}, 'right_hand': {'rot': (-6, 0, 0)},
        'left_arm': {'rot': (6, 16, -10)}, 'left_forearm': {'rot': (-26, 10, 0)}, 'left_hand': {'rot': (-4, 0, 0)},
        'right_leg': {'rot': (-20, 0, 3)}, 'right_shin': {'rot': (34, 0, 0)},
        'left_leg': {'rot': (2, 0, -3)}, 'left_shin': {'rot': (24, 0, 0)},
    },
    # coming out of its user and going back into them: curled up, its fists together before its belly, its knees drawn up,
    # its head down (Gold Experience's and Crazy Diamond's; their crossed forearms would lie inside this one's deeper chest)
    'summon': {
        'root': {'pos': (0, 2.5, 0)},
        'hips': {'rot': (6, 0, 0)}, 'torso': {'rot': (14, 0, 0)}, 'chest': {'rot': (12, 0, 0)},
        'head': {'rot': (16, 0, 0)},
        'right_arm': {'hold': ((.40, -.15, -.78), (-1, -.5, -.5))},
        'left_arm': {'hold': ((-.40, -.32, -.74), (1, -.5, -.5))},
        'right_leg': {'rot': (-69, 0, 5)}, 'right_shin': {'rot': (100, 0, 0)},
        'left_leg': {'rot': (-50, 0, -5)}, 'left_shin': {'rot': (92, 0, 0)},
    },
    # the emperor: its arms flung low and wide, its chest out, its chin up, looking down on whoever stands before it
    'hero': {
        'root': {'pos': (0, 4.2, 0)},
        'hips': {'rot': (-6, 8, 0)}, 'torso': {'rot': (-6, -3, 0)}, 'chest': {'rot': (-8, -4, 0)},
        'head': {'gaze': (-6, 0, 0)},
        'right_arm': {'rot': (12, -30, 28)}, 'right_forearm': {'rot': (-26, -16, 6)}, 'right_hand': {'rot': (-8, 0, 0)},
        'left_arm': {'rot': (12, 30, -28)}, 'left_forearm': {'rot': (-26, 16, -6)}, 'left_hand': {'rot': (-8, 0, 0)},
        'right_leg': {'rot': (8, 0, 5)}, 'right_shin': {'rot': (12, 0, 0)},
        'left_leg': {'rot': (-34, 0, -4)}, 'left_shin': {'rot': (62, 0, 0)},
    },
    # Epitaph shows it what is to come: its head bowed, its fist to its brow
    'idle_brow': {
        'root': {'pos': (0, 2.6, 0)},
        'hips': {'rot': (8, 4, 0)}, 'torso': {'rot': (8, 3, 0)}, 'chest': {'rot': (10, 6, 0)},
        'head': {'gaze': (15, 6, -8)},
        'right_arm': {'face': ((-6.8, 28.4, -2.4), (-.6, -1, -.5))},
        'left_arm': {'rot': (22, 14, -12)}, 'left_forearm': {'rot': (-30, 10, 0)},
        'right_leg': {'rot': (-12, 0, 3)}, 'right_shin': {'rot': (30, 0, 0)},
        'left_leg': {'rot': (-4, 0, -3)}, 'left_shin': {'rot': (34, 0, 0)},
    },
    # between the two: its fist on its way down before its shoulder to its ribs (never round behind its head)
    'idle_lower': {
        'root': {'pos': (0, 2.5, 1.2)},
        'hips': {'rot': (6, 9, 0)}, 'torso': {'rot': (7, 6, 0)}, 'chest': {'rot': (9, 10, 0)},
        'head': {'gaze': (11, 3, -4)},
        'right_arm': {'hold': ((-.26, -.06, -.44), (-.6, -.8, .5))},
        'left_arm': {'out': ((.20, -.62, -.50), (1, -.3, .5))},
        'right_leg': {'rot': (-3, 0, 3.5)}, 'right_shin': {'rot': (30, 0, 0)},
        'left_leg': {'rot': (-15, 0, -3.5)}, 'left_shin': {'rot': (39, 0, 0)},
    },
    # its fist drawn back by its ribs, its other arm out to aim it
    'idle_draw': {
        'root': {'pos': (0, 2.4, 2.5)},
        'hips': {'rot': (4, 14, 0)}, 'torso': {'rot': (6, 8, 0)}, 'chest': {'rot': (8, 14, 0)},
        'head': {'gaze': (8, 0, 0)},
        'right_arm': {'out': ((-.16, -.56, -.06), (-.3, -.45, 1))},
        'left_arm': {'out': ((.05, -.12, -.86), (1, -.6, 0))},
        'right_leg': {'rot': (6, 0, 4)}, 'right_shin': {'rot': (30, 0, 0)},
        'left_leg': {'rot': (-26, 0, -4)}, 'left_shin': {'rot': (44, 0, 0)},
    },
    # half the way of the blow: its hips have turned into it, its fist goes straight ahead from its ribs
    'idle_drive': {
        'root': {'pos': (0, 2.3, -5)},
        'hips': {'rot': (6, -6, 0)}, 'torso': {'rot': (7, -1, 0)}, 'chest': {'rot': (8, 0, 0)},
        'head': {'gaze': (7, 0, 0)},
        'right_arm': {'out': ((-.02, -.34, -.52), (-.45, -.9, .4))},
        'left_arm': {'hold': ((.12, -.34, -.40), (1, -.7, .3))},
        'right_leg': {'rot': (16, 0, 3.5)}, 'right_shin': {'rot': (24, 0, 0)},
        'left_leg': {'rot': (-33, 0, -3.5)}, 'left_shin': {'rot': (52, 0, 0)},
    },
    # and driven right through what stood there
    'idle_pierce': {
        'root': {'pos': (0, 2.2, -12)},
        'hips': {'rot': (8, -16, 0)}, 'torso': {'rot': (8, -8, 0)}, 'chest': {'rot': (8, -18, 0)},
        'head': {'gaze': (6, 0, 0)},
        'right_arm': {'out': ((.12, -.06, -.985), (-.3, -1, 0))},
        'left_arm': {'hold': ((.10, -.50, .20), (.4, 0, 1))},
        'right_leg': {'rot': (24, 0, 3)}, 'right_shin': {'rot': (18, 0, 0)},
        'left_leg': {'rot': (-38, 0, -3)}, 'left_shin': {'rot': (58, 0, 0)},
    },
    # at its right, its arm raised to swing
    'idle_raise': {
        'root': {'pos': (-12, 3.2, 1.5)},
        'hips': {'rot': (2, 10, 0)}, 'torso': {'rot': (2, 6, 0)}, 'chest': {'rot': (0, 12, 0)},
        'head': {'gaze': (4, 0, 0)},
        'right_arm': {'hold': ((-.42, .72, .20), (-1, -.1, .5))},
        'left_arm': {'out': ((.20, -.40, -.60), (1, -.4, 0))},
        'right_leg': {'rot': (4, 0, 4)}, 'right_shin': {'rot': (26, 0, 0)},
        'left_leg': {'rot': (-18, 0, -4)}, 'left_shin': {'rot': (40, 0, 0)},
    },
    # at its left, its arm swung down through what stood between
    'idle_cut': {
        'root': {'pos': (12, 2.0, -3)},
        'hips': {'rot': (8, -14, 0)}, 'torso': {'rot': (8, -8, 0)}, 'chest': {'rot': (10, -16, 0)},
        'head': {'gaze': (8, 0, 0)},
        'right_arm': {'out': ((.42, -.58, -.60), (-.6, -.2, -1))},
        'left_arm': {'rot': (30, 18, -22)}, 'left_forearm': {'rot': (-20, 10, 0)},
        'right_leg': {'rot': (18, 0, 3)}, 'right_shin': {'rot': (24, 0, 0)},
        'left_leg': {'rot': (-36, 0, -3)}, 'left_shin': {'rot': (54, 0, 0)},
    },
    # its fist held up before its face, under its eyes
    'idle_grip': {
        'root': {'pos': (0, 2.8, 0)},
        'hips': {'rot': (4, -10, 0)}, 'torso': {'rot': (6, -6, 0)}, 'chest': {'rot': (8, -10, 0)},
        'head': {'gaze': (14, 6, 0)},
        'right_arm': {'reach': ((-3.4, 25.6, -11.0), (-.6, -1, .2))},
        'left_arm': {'rot': (14, 14, -14)}, 'left_forearm': {'rot': (-30, 10, 0)},
        'right_leg': {'rot': (-14, 0, 3)}, 'right_shin': {'rot': (34, 0, 0)},
        'left_leg': {'rot': (0, 0, -3)}, 'left_shin': {'rot': (28, 0, 0)},
    },
    # leaning in close, its arms trailing behind it
    'idle_loom': {
        'root': {'pos': (0, 2.2, -6.5)},
        'hips': {'rot': (12, 0, 0)}, 'torso': {'rot': (10, 0, 0)}, 'chest': {'rot': (12, 0, 0)},
        'head': {'gaze': (4, 0, 0)},
        'right_arm': {'rot': (16, -14, 10)}, 'right_forearm': {'rot': (-30, -10, 0)},
        'left_arm': {'rot': (16, 14, -10)}, 'left_forearm': {'rot': (-30, 10, 0)},
        'right_leg': {'rot': (4, 0, 4)}, 'right_shin': {'rot': (30, 0, 0)},
        'left_leg': {'rot': (-10, 0, -4)}, 'left_shin': {'rot': (44, 0, 0)},
    },
    # ---- R (2.235.0, client/stand/CrimsonMoves): its fist through a belly. (No way ahead in these: how far it goes in on
    # whom it strikes is the skill's, by where they are)
    # wound up: its whole body turned back behind its right fist, low by its hip, its other hand out at whom it is about to
    # run through, its weight on the leg behind
    'r_coil': {
        'root': {'pos': (0, .6, 0)},
        'hips': {'rot': (8, 24, 0)}, 'torso': {'rot': (8, 13, 0)}, 'chest': {'rot': (9, 22, 0)},
        'head': {'gaze': (9, 0, 0)},
        'right_arm': {'out': ((-.24, -.54, .34), (-.3, .1, 1))},
        'left_arm': {'out': ((.02, -.16, -.90), (1, -.5, 0))},
        'right_leg': {'rot': (10, 0, 6)}, 'right_shin': {'rot': (38, 0, 0)},
        'left_leg': {'rot': (-48, 0, -5)}, 'left_shin': {'rot': (60, 0, 0)},
    },
    # half the way: its hips have come round, its fist passes its ribs going straight ahead
    'r_thrust': {
        'root': {'pos': (0, -1.8, 0)},
        'hips': {'rot': (13, -4, 0)}, 'torso': {'rot': (11, 0, 0)}, 'chest': {'rot': (10, 0, 0)},
        'head': {'gaze': (8, 0, 0)},
        'right_arm': {'out': ((-.05, -.46, -.46), (-.5, -.5, .7))},
        'left_arm': {'hold': ((.14, -.40, -.30), (1, -.6, .4))},
        'right_leg': {'rot': (30, 0, 4)}, 'right_shin': {'rot': (26, 0, 0)},
        'left_leg': {'rot': (-64, 0, -4)}, 'left_shin': {'rot': (78, 0, 0)},
    },
    # all of it: a deep lunge, its arm straight and level through whom it met, its other fist back by its hip
    'r_through': {
        'root': {'pos': (0, -4.6, 0)},
        'hips': {'rot': (18, -18, 0)}, 'torso': {'rot': (13, -10, 0)}, 'chest': {'rot': (9, -19, 0)},
        'head': {'gaze': (3, 0, 0)},
        'right_arm': {'out': ((.14, -.07, -.985), (-.3, -1, 0))},
        'left_arm': {'hold': ((.12, -.46, .30), (.5, 0, 1))},
        'right_leg': {'rot': (52, 0, 4)}, 'right_shin': {'rot': (14, 0, 0)},
        'left_leg': {'rot': (-82, 0, -4)}, 'left_shin': {'rot': (90, 0, 0)},
    },
    # torn out again: its body flung back round the other way, its fist drawn up beside its shoulder
    'r_rip': {
        'root': {'pos': (0, 1.2, 0)},
        'hips': {'rot': (-2, 20, 0)}, 'torso': {'rot': (0, 13, 0)}, 'chest': {'rot': (-3, 22, 0)},
        'head': {'gaze': (6, 0, 0)},
        'right_arm': {'out': ((-.46, -.06, .16), (-.8, -.7, .7))},
        'left_arm': {'out': ((.24, -.52, -.50), (1, -.3, .3))},
        'right_leg': {'rot': (6, 0, 5)}, 'right_shin': {'rot': (36, 0, 0)},
        'left_leg': {'rot': (-42, 0, -5)}, 'left_shin': {'rot': (56, 0, 0)},
    },
    # held (R held, from behind): its arm through whom it has, all but level, holding them up on it
    'r_held': {
        'root': {'pos': (0, .4, 0)},
        'hips': {'rot': (6, -12, 0)}, 'torso': {'rot': (5, -7, 0)}, 'chest': {'rot': (5, -12, 0)},
        'head': {'gaze': (2, 0, -5)},
        'right_arm': {'out': ((.15, -.15, -.975), (-.4, -1, .1))},
        'left_arm': {'rot': (16, 16, -18)}, 'left_forearm': {'rot': (-38, 10, 0)},
        'right_leg': {'rot': (18, 0, 5)}, 'right_shin': {'rot': (26, 0, 0)},
        'left_leg': {'rot': (-32, 0, -5)}, 'left_shin': {'rot': (50, 0, 0)},
    },
    # and driven a little further in, lifting them, its head tipped over them
    'r_deep': {
        'root': {'pos': (0, .8, 0)},
        'hips': {'rot': (9, -20, 0)}, 'torso': {'rot': (6, -10, 0)}, 'chest': {'rot': (3, -16, 0)},
        'head': {'gaze': (-2, 0, -12)},
        'right_arm': {'out': ((.17, -.03, -.985), (-.4, -1, 0))},
        'left_arm': {'rot': (26, 18, -22)}, 'left_forearm': {'rot': (-48, 10, 0)},
        'right_leg': {'rot': (26, 0, 5)}, 'right_shin': {'rot': (20, 0, 0)},
        'left_leg': {'rot': (-42, 0, -5)}, 'left_shin': {'rot': (58, 0, 0)},
    },
    # ---- the blow into the Epitaph's brand on their back (2.240.0, a basic attack from behind while its user foresees). It
    # runs them through as they stand (r_coil, r_thrust): side on to them in the deepest of lunges, leaning so far over to its
    # left that its face is past their shoulder, not behind their head
    'b_through': {
        'root': {'pos': (0, -3, 0)},
        'hips': {'rot': (16, -26, 14)}, 'torso': {'rot': (10, -14, 24)}, 'chest': {'rot': (6, -18, 16)},
        'head': {'gaze': (4, -6, -14)},
        'right_arm': {'out': ((-.04, -.26, -.96), (-.5, -1, .1))},
        'left_arm': {'hold': ((.50, -.60, .30), (1, 0, .3))},
        'right_leg': {'rot': (50, 0, 8)}, 'right_shin': {'rot': (18, 0, 0)},
        'left_leg': {'rot': (-88, -24, -12)}, 'left_shin': {'rot': (104, 0, 0)},
    },
    # and bears down on them until they are on their knees: diving over them from behind, its arm aslant down through their
    # back, square to it as they bow, its left hand on their shoulder, its front leg outside theirs. (Over one kneeling on the
    # ground: how low it may come is the skill's too)
    'b_held': {
        'root': {'pos': (0, -1.2, 0)},
        'hips': {'rot': (24, -18, 8)}, 'torso': {'rot': (12, -8, 7)}, 'chest': {'rot': (3, -10, 5)},
        'head': {'gaze': (5, 0, 0)},
        'right_arm': {'out': ((-.12, -.50, -.84), (-.7, -.2, .6))},
        'left_arm': {'out': ((-.21, .01, -.94), (1, -.4, 0))},
        'right_leg': {'rot': (30, 0, 7)}, 'right_shin': {'rot': (34, 0, 0)},
        'left_leg': {'rot': (-92, -34, -6)}, 'left_shin': {'rot': (132, 0, 0)},
    },
    # and driven further in, its whole weight behind it, its head tipped to theirs
    'b_deep': {
        'root': {'pos': (0, -2.2, 0)},
        'hips': {'rot': (28, -26, 9)}, 'torso': {'rot': (13, -10, 8)}, 'chest': {'rot': (2, -12, 6)},
        'head': {'gaze': (2, 0, -7)},
        'right_arm': {'out': ((-.08, -.50, -.855), (-.7, -.2, .5))},
        'left_arm': {'out': ((-.12, -.11, -.94), (1, -.4, 0))},
        'right_leg': {'rot': (36, 0, 7)}, 'right_shin': {'rot': (30, 0, 0)},
        'left_leg': {'rot': (-98, -40, -6)}, 'left_shin': {'rot': (136, 0, 0)},
    },
    # ---- the heavy blows (2.241.0, E held): each one's follow-through is the next one's winding up. The first is wound up as
    # R's is (r_coil); it lands: a straight right into the belly, its shoulder behind it
    'h1_hit': {
        'root': {'pos': (0, -2.6, 0)},
        'hips': {'rot': (14, -12, 0)}, 'torso': {'rot': (11, -7, 0)}, 'chest': {'rot': (9, -15, 0)},
        'head': {'gaze': (5, 0, 0)},
        'right_arm': {'out': ((.10, -.22, -.95), (-.5, -1, .1))},
        'left_arm': {'hold': ((.16, -.44, .22), (.6, -.1, 1))},
        'right_leg': {'rot': (40, 0, 4)}, 'right_shin': {'rot': (20, 0, 0)},
        'left_leg': {'rot': (-70, 0, -4)}, 'left_shin': {'rot': (80, 0, 0)},
    },
    # the left hook: on round the same way until its left fist is behind its shoulder, its elbow out
    'h2_wind': {
        'root': {'pos': (0, -.8, 0)},
        'hips': {'rot': (9, -22, 0)}, 'torso': {'rot': (6, -13, 0)}, 'chest': {'rot': (5, -24, 0)},
        'head': {'gaze': (6, 0, 4)},
        'right_arm': {'out': ((.00, -.30, -.62), (-1, -.8, .3))},
        'left_arm': {'out': ((.50, -.06, .34), (.7, .1, 1))},
        'right_leg': {'rot': (22, 0, 6)}, 'right_shin': {'rot': (34, 0, 0)},
        'left_leg': {'rot': (-52, 0, -5)}, 'left_shin': {'rot': (68, 0, 0)},
    },
    # and it lands: its whole body come round the other way behind a bent arm, its fist across before it at the height of a face
    'h2_hit': {
        'root': {'pos': (0, -1.4, 0)},
        'hips': {'rot': (9, 16, 0)}, 'torso': {'rot': (7, 10, 0)}, 'chest': {'rot': (6, 22, -4)},
        'head': {'gaze': (5, 0, -4)},
        'right_arm': {'hold': ((-.14, -.40, .26), (-.6, -.1, 1))},
        'left_arm': {'out': ((-.40, .04, -.74), (1, .25, -.5))},
        'right_leg': {'rot': (-20, 0, 6)}, 'right_shin': {'rot': (46, 0, 0)},
        'left_leg': {'rot': (-34, 0, -5)}, 'left_shin': {'rot': (62, 0, 0)},
    },
    # the chop: its right arm straight up behind its head, its body bent back under it
    'h3_wind': {
        'root': {'pos': (0, 2.8, 0)},
        'hips': {'rot': (-6, 16, 0)}, 'torso': {'rot': (-7, 8, 0)}, 'chest': {'rot': (-9, 14, 4)},
        'head': {'gaze': (10, 0, 0)},
        'right_arm': {'out': ((-.20, .84, .36), (-1, .2, -.6))},
        'left_arm': {'out': ((.10, -.34, -.66), (1, -.6, .2))},
        'right_leg': {'rot': (14, 0, 5)}, 'right_shin': {'rot': (30, 0, 0)},
        'left_leg': {'rot': (-38, 0, -5)}, 'left_shin': {'rot': (56, 0, 0)},
    },
    # and it lands: folded over after its hand, which it has brought down on their shoulder with all its weight
    'h3_hit': {
        'root': {'pos': (0, -3.4, 0)},
        'hips': {'rot': (18, -10, 0)}, 'torso': {'rot': (13, -8, 0)}, 'chest': {'rot': (13, -14, -4)},
        'head': {'gaze': (12, 0, 0)},
        'right_arm': {'out': ((.08, -.34, -.90), (-1, .1, .1))},
        'left_arm': {'hold': ((.20, -.46, .20), (.7, -.1, 1))},
        'right_leg': {'rot': (36, 0, 5)}, 'right_shin': {'rot': (30, 0, 0)},
        'left_leg': {'rot': (-74, 0, -5)}, 'left_shin': {'rot': (92, 0, 0)},
    },
    # the uppercut: sunk down on its legs, its left fist low behind its hip
    'h4_wind': {
        'root': {'pos': (0, -4.6, 0)},
        'hips': {'rot': (16, -20, -4)}, 'torso': {'rot': (12, -12, -6)}, 'chest': {'rot': (9, -20, -8)},
        'head': {'gaze': (2, 0, 6)},
        'right_arm': {'out': ((.02, -.34, -.58), (-1, -.6, .3))},
        'left_arm': {'out': ((.22, -.76, .30), (.5, .2, 1))},
        'right_leg': {'rot': (12, 0, 6)}, 'right_shin': {'rot': (62, 0, 0)},
        'left_leg': {'rot': (-84, 0, -6)}, 'left_shin': {'rot': (108, 0, 0)},
    },
    # half the way up: its fist past its hip and ahead of it, still low (straight from the one to the other it would swing out aside)
    'h4_half': {
        'root': {'pos': (0, -2.6, 0)},
        'hips': {'rot': (12, -6, -2)}, 'torso': {'rot': (8, -4, -3)}, 'chest': {'rot': (5, -4, -4)},
        'head': {'gaze': (3, 0, 3)},
        'right_arm': {'out': ((-.06, -.42, -.36), (-1, -.5, .6))},
        'left_arm': {'out': ((.10, -.50, -.66), (.6, -.8, .5))},
        'right_leg': {'rot': (22, 0, 5)}, 'right_shin': {'rot': (40, 0, 0)},
        'left_leg': {'rot': (-56, 0, -5)}, 'left_shin': {'rot': (74, 0, 0)},
    },
    # and it lands: risen to its full height after its fist, which goes up through their chin
    'h4_hit': {
        'root': {'pos': (0, 3.4, 0)},
        'hips': {'rot': (-5, 16, 0)}, 'torso': {'rot': (-8, 11, 0)}, 'chest': {'rot': (-10, 20, 6)},
        'head': {'gaze': (-4, 0, -4)},
        'right_arm': {'hold': ((-.18, -.52, .18), (-.7, -.1, 1))},
        'left_arm': {'out': ((.27, .72, -.54), (.7, -1, -.1))},
        'right_leg': {'rot': (20, 0, 4)}, 'right_shin': {'rot': (18, 0, 0)},
        'left_leg': {'rot': (-14, 0, -4)}, 'left_shin': {'rot': (30, 0, 0)},
    },
    # the last: all of its body drawn back behind its right fist, its left hand out at whom it is for, its front knee up
    'h5_wind': {
        'root': {'pos': (0, .4, 0)},
        'hips': {'rot': (0, 34, 5)}, 'torso': {'rot': (0, 19, 4)}, 'chest': {'rot': (-1, 32, 5)},
        'head': {'gaze': (9, 0, 4)},
        'right_arm': {'out': ((-.44, .14, .70), (-.5, .9, .8))},
        'left_arm': {'out': ((-.02, -.10, -.95), (1, -.8, 0))},
        'right_leg': {'rot': (22, 0, 7)}, 'right_shin': {'rot': (44, 0, 0)},
        'left_leg': {'rot': (-76, 0, -4)}, 'left_shin': {'rot': (84, 0, 0)},
    },
    # and the very next moment there is of it: gone through them, flung out to the end of its swing in the deepest lunge
    'h5_thru': {
        'root': {'pos': (0, -5.2, 0)},
        'hips': {'rot': (22, -30, 0)}, 'torso': {'rot': (14, -16, 0)}, 'chest': {'rot': (9, -27, 0)},
        'head': {'gaze': (2, 0, 0)},
        'right_arm': {'out': ((.24, -.04, -.965), (-.2, -1, 0))},
        'left_arm': {'out': ((.42, -.34, .62), (.7, .2, 1))},
        'right_leg': {'rot': (60, 0, 5)}, 'right_shin': {'rot': (10, 0, 0)},
        'left_leg': {'rot': (-92, 0, -5)}, 'left_shin': {'rot': (98, 0, 0)},
    },
    # what comes at them from far off struck out of the way with the back of one fist, or the other's (its phantoms: E too)
    'h_swat_r': {
        'root': {'pos': (0, 1.0, 0)},
        'hips': {'rot': (8, 6, 0)}, 'torso': {'rot': (7, 8, 0)}, 'chest': {'rot': (6, 16, 0)},
        'head': {'gaze': (5, 0, 0)},
        'right_arm': {'out': ((-.86, -.24, -.38), (-.2, -1, .3))},
        'left_arm': {'hold': ((.16, -.44, .16), (.7, -.1, 1))},
        'right_leg': {'rot': (6, 0, 5)}, 'right_shin': {'rot': (30, 0, 0)},
        'left_leg': {'rot': (-40, 0, -5)}, 'left_shin': {'rot': (56, 0, 0)},
    },
    'h_swat_l': {
        'root': {'pos': (0, 1.0, 0)},
        'hips': {'rot': (8, -6, 0)}, 'torso': {'rot': (7, -8, 0)}, 'chest': {'rot': (6, -16, 0)},
        'head': {'gaze': (5, 0, 0)},
        'left_arm': {'out': ((.86, -.24, -.38), (.2, -1, .3))},
        'right_arm': {'hold': ((-.16, -.44, .16), (-.7, -.1, 1))},
        'left_leg': {'rot': (6, 0, -5)}, 'left_shin': {'rot': (30, 0, 0)},
        'right_leg': {'rot': (-40, 0, 5)}, 'right_shin': {'rot': (56, 0, 0)},
    },
    # (2.243.0, its T) on from h3_hit: its hand has gone through them and all the way down, its arm straight on from its
    # shoulder along the cut, its body folded low over its front leg after it, its other arm thrown up behind
    't_cleave': {
        'root': {'pos': (0, -5.4, 0)},
        'hips': {'rot': (27, -12, 0)}, 'torso': {'rot': (18, -9, 0)}, 'chest': {'rot': (16, -17, -5)},
        'head': {'gaze': (24, 0, 0)},
        'right_arm': {'out': ((.10, -.80, -.56), (-1, .1, -.1))},
        'left_arm': {'hold': ((.26, -.38, .36), (.6, -.1, 1))},
        'right_leg': {'rot': (46, 0, 5)}, 'right_shin': {'rot': (24, 0, 0)},
        'left_leg': {'rot': (-84, 0, -5)}, 'left_shin': {'rot': (104, 0, 0)},
    },
    # ---- the basic attack (2.244.0): four blows, each one's follow-through the next one's winding up. The first: its left
    # fist drawn across to its right shoulder, all of its body turned after it, its right fist already at its ribs
    'm1_wind': {
        'root': {'pos': (0, 1, 0)},
        'hips': {'rot': (6, 17, 0)}, 'torso': {'rot': (6, 11, 0)}, 'chest': {'rot': (6, 21, 4)},
        'head': {'gaze': (6, 0, -4)},
        'left_arm': {'out': ((-.72, .06, -.36), (.25, -.35, -1))},
        'right_arm': {'hold': ((-.14, -.44, .22), (-.6, -.1, 1))},
        'right_leg': {'rot': (4, 0, 5)}, 'right_shin': {'rot': (38, 0, 0)},
        'left_leg': {'rot': (-36, 0, -5)}, 'left_shin': {'rot': (58, 0, 0)},
    },
    # and it lands, the back of it: swung round before it, its arm out all the way
    'm1_hit': {
        'root': {'pos': (0, -.4, 0)},
        'hips': {'rot': (9, -4, 0)}, 'torso': {'rot': (7, -3, 0)}, 'chest': {'rot': (6, -8, 0)},
        'head': {'gaze': (5, 0, 0)},
        'left_arm': {'out': ((.05, .07, -.96), (.6, -1, 0))},
        'right_arm': {'hold': ((-.16, -.42, .27), (-.6, -.1, 1))},
        'right_leg': {'rot': (22, 0, 5)}, 'right_shin': {'rot': (32, 0, 0)},
        'left_leg': {'rot': (-54, 0, -4)}, 'left_shin': {'rot': (70, 0, 0)},
    },
    # and on out to its left, its chest open after it
    'm1_thru': {
        'root': {'pos': (0, -.6, 0)},
        'hips': {'rot': (9, -11, 0)}, 'torso': {'rot': (7, -7, 0)}, 'chest': {'rot': (6, -15, -3)},
        'head': {'gaze': (5, 0, 2)},
        'left_arm': {'out': ((.74, .02, -.6), (.3, -1, .4))},
        'right_arm': {'hold': ((-.14, -.4, .32), (-.6, 0, 1))},
        'right_leg': {'rot': (24, 0, 5)}, 'right_shin': {'rot': (32, 0, 0)},
        'left_leg': {'rot': (-56, 0, -4)}, 'left_shin': {'rot': (70, 0, 0)},
    },
    # the second, its right fist, carried on by that same turn: drawn back at its ribs
    'm2_wind': {
        'root': {'pos': (0, -.2, 0)},
        'hips': {'rot': (7, 5, 0)}, 'torso': {'rot': (6, 4, 0)}, 'chest': {'rot': (5, 10, 0)},
        'head': {'gaze': (6, 0, 0)},
        'left_arm': {'out': ((.34, -.16, -.7), (.6, -1, .2))},
        'right_arm': {'hold': ((-.12, -.34, .5), (-.6, .3, 1))},
        'right_leg': {'rot': (16, 0, 5)}, 'right_shin': {'rot': (42, 0, 0)},
        'left_leg': {'rot': (-52, 0, -4)}, 'left_shin': {'rot': (70, 0, 0)},
    },
    # half the way: its fist past its ribs, low (straight from the one to the other it would go up over its shoulder)
    'm2_half': {
        'root': {'pos': (0, -1.2, 0)},
        'hips': {'rot': (10, -5, 0)}, 'torso': {'rot': (8, -3, 0)}, 'chest': {'rot': (6, -5, 0)},
        'head': {'gaze': (5, 0, 0)},
        'left_arm': {'hold': ((.26, -.42, -.14), (.7, -.5, .8))},
        'right_arm': {'out': ((-.02, -.42, -.40), (-.6, -.5, 1))},
        'right_leg': {'rot': (28, 0, 5)}, 'right_shin': {'rot': (30, 0, 0)},
        'left_leg': {'rot': (-60, 0, -4)}, 'left_shin': {'rot': (74, 0, 0)},
    },
    # and it lands, straight ahead of it, its shoulder and its hip behind it
    'm2_hit': {
        'root': {'pos': (0, -2, 0)},
        'hips': {'rot': (13, -14, 0)}, 'torso': {'rot': (10, -8, 0)}, 'chest': {'rot': (8, -18, 0)},
        'head': {'gaze': (4, 0, 0)},
        'right_arm': {'out': ((.05, -.1, -.97), (-.7, -1, .1))},
        'left_arm': {'hold': ((.16, -.42, .24), (.6, -.1, 1))},
        'right_leg': {'rot': (40, 0, 4)}, 'right_shin': {'rot': (18, 0, 0)},
        'left_leg': {'rot': (-68, 0, -4)}, 'left_shin': {'rot': (78, 0, 0)},
    },
    # the third: its left hand, edge on, drawn back beside its head, its right shoulder still ahead
    'm3_wind': {
        'root': {'pos': (0, .4, 0)},
        'hips': {'rot': (7, -20, 0)}, 'torso': {'rot': (4, -12, 0)}, 'chest': {'rot': (2, -22, -5)},
        'head': {'gaze': (6, 0, 5)},
        'left_arm': {'out': ((.70, .16, .42), (1, -.2, .5))},
        'right_arm': {'out': ((-.02, -.26, -.62), (-1, -.8, .3))},
        'right_leg': {'rot': (16, 0, 6)}, 'right_shin': {'rot': (40, 0, 0)},
        'left_leg': {'rot': (-46, 0, -5)}, 'left_shin': {'rot': (64, 0, 0)},
    },
    # half the way: its arm out wide at its left, as high as it will land
    'm3_half': {
        'root': {'pos': (0, 0, 0)},
        'hips': {'rot': (8, -12, 0)}, 'torso': {'rot': (5, -7, 0)}, 'chest': {'rot': (4, -13, -3)},
        'head': {'gaze': (6, 0, 3)},
        'left_arm': {'out': ((.86, .08, -.34), (1, -.5, .6))},
        'right_arm': {'out': ((-.14, -.36, -.36), (-1, -.5, .7))},
        'right_leg': {'rot': (8, 0, 6)}, 'right_shin': {'rot': (42, 0, 0)},
        'left_leg': {'rot': (-46, 0, -5)}, 'left_shin': {'rot': (66, 0, 0)},
    },
    # and it lands, level across them
    'm3_hit': {
        'root': {'pos': (0, -.4, 0)},
        'hips': {'rot': (9, 1, 0)}, 'torso': {'rot': (6, 1, 0)}, 'chest': {'rot': (5, 4, 0)},
        'head': {'gaze': (5, 0, 0)},
        'left_arm': {'out': ((-.1, .03, -.97), (1, -.35, 0))},
        'right_arm': {'hold': ((-.18, -.36, .2), (-.7, -.1, 1))},
        'right_leg': {'rot': (-2, 0, 6)}, 'right_shin': {'rot': (44, 0, 0)},
        'left_leg': {'rot': (-44, 0, -5)}, 'left_shin': {'rot': (68, 0, 0)},
    },
    # and on past them to its right
    'm3_thru': {
        'root': {'pos': (0, -.4, 0)},
        'hips': {'rot': (9, 16, 0)}, 'torso': {'rot': (6, 10, 0)}, 'chest': {'rot': (5, 22, 3)},
        'head': {'gaze': (5, 0, -3)},
        'left_arm': {'out': ((-.72, -.06, -.58), (1, -.3, -.5))},
        'right_arm': {'hold': ((-.26, -.24, .34), (-.8, .1, 1))},
        'right_leg': {'rot': (-14, 0, 6)}, 'right_shin': {'rot': (46, 0, 0)},
        'left_leg': {'rot': (-34, 0, -5)}, 'left_shin': {'rot': (62, 0, 0)},
    },
    # the last: its right hand, edge on, up out over its right shoulder, its left still ahead of it at whom it is for
    'm4_wind': {
        'root': {'pos': (0, 2.6, 0)},
        'hips': {'rot': (-4, 21, 3)}, 'torso': {'rot': (-6, 12, 3)}, 'chest': {'rot': (-8, 21, 6)},
        'head': {'gaze': (9, 0, 3)},
        'right_arm': {'out': ((-.55, .7, .34), (-1, -.2, .2))},
        'left_arm': {'out': ((-.02, -.1, -.92), (1, -.8, 0))},
        'right_leg': {'rot': (16, 0, 6)}, 'right_shin': {'rot': (36, 0, 0)},
        'left_leg': {'rot': (-58, 0, -5)}, 'left_shin': {'rot': (72, 0, 0)},
    },
    # and it lands, on its way down across them
    'm4_hit': {
        'root': {'pos': (0, -1.6, 0)},
        'hips': {'rot': (12, -3, 0)}, 'torso': {'rot': (9, -2, 0)}, 'chest': {'rot': (8, -5, -2)},
        'head': {'gaze': (7, 0, 0)},
        'right_arm': {'out': ((-.08, .07, -.97), (-1, -.4, 0))},
        'left_arm': {'hold': ((.18, -.42, .22), (.7, -.1, 1))},
        'right_leg': {'rot': (36, 0, 5)}, 'right_shin': {'rot': (28, 0, 0)},
        'left_leg': {'rot': (-74, 0, -5)}, 'left_shin': {'rot': (84, 0, 0)},
    },
    # and all the way through to its lower left, its body folded low over its front leg after it
    'm4_thru': {
        'root': {'pos': (0, -4.4, 0)},
        'hips': {'rot': (22, -22, -3)}, 'torso': {'rot': (14, -14, -4)}, 'chest': {'rot': (11, -24, -7)},
        'head': {'gaze': (9, 0, 0)},
        'right_arm': {'out': ((.5, -.66, -.5), (-1, -.2, -.3))},
        'left_arm': {'hold': ((.3, -.32, .38), (.6, .1, 1))},
        'right_leg': {'rot': (52, 0, 5)}, 'right_shin': {'rot': (16, 0, 0)},
        'left_leg': {'rot': (-88, 0, -5)}, 'left_shin': {'rot': (102, 0, 0)},
    },
    # rising again out of it: its hand comes back low past its belly (straight home it would go up past its face)
    'm4_rise': {
        'root': {'pos': (0, -.4, 0)},
        'hips': {'rot': (14, -14, -1)}, 'torso': {'rot': (10, -6, -2)}, 'chest': {'rot': (9, -12, -3)},
        'head': {'gaze': (8, 0, 0)},
        'right_arm': {'out': ((.10, -.70, -.40), (-1, -.3, .3))},
        'left_arm': {'hold': ((.3, -.44, .14), (.7, -.1, 1))},
        'right_leg': {'rot': (16, 0, 4)}, 'right_shin': {'rot': (28, 0, 0)},
        'left_leg': {'rot': (-46, 0, -4)}, 'left_shin': {'rot': (66, 0, 0)},
    },
}


def chest_at(spec):
    """Where a stance puts the chest (4x4, model units, soles at 0): down from the root, as the game's model places it."""
    m = np.eye(4)
    for name in ('root', 'hips', 'torso', 'chest'):
        m = m @ rig.bone_matrix(rig.BONES[name], spec.get(name, {}))
    return m


def reaching(spec):
    """A stance with its held arms placed (2.170.0, "hold": where its grip is from its shoulder in arm lengths and which way
    the point of its elbow faces, both in the stance's chest's frame; 2.232.0, "out": both in the model's; "face": where its
    grip is by its head, in the head's own units and frame), as Gold Experience's are, and (2.232.0) its head turned to its
    gaze."""
    chest = chest_at(spec)
    neck = chest @ rig.bone_matrix(rig.BONES['neck'], spec.get('neck', {}))

    def gazing(e):
        if 'gaze' not in e:
            return e
        turn = rig.euler_of(neck[:3, :3].T @ rig.rot_matrix(e['gaze']))
        return {**{k: v for k, v in e.items() if k != 'gaze'}, 'rot': tuple(float(v) for v in turn)}

    def placed_arm(e, name):
        held = next((k for k in ('hold', 'out', 'face') if k in e), None)
        if held is None:
            return e
        (rel, elbow), arm = e[held], rig.BONES[name]
        frame = chest[:3, :3] if held == 'hold' else np.eye(3)
        if held == 'face':
            at = (neck @ rig.bone_matrix(rig.BONES['head'], gazing(spec.get('head', {}))) @ np.array([*rel, 1.0]))[:3]
        else:
            at = (chest @ np.array([*arm.pivot, 1.0]))[:3] + frame @ (np.array(rel, dtype=np.float64) * ARM)
        pole = frame @ np.array(elbow, dtype=np.float64)
        return {**{k: v for k, v in e.items() if k != held}, 'reach': (tuple(float(v) for v in at), tuple(float(v) for v in pole))}
    return {n: gazing(e) if n == 'head' else placed_arm(e, n) for n, e in spec.items()}


def placed(spec):
    """Every bone's place in a stance (4x4, model units, soles at 0), down from the root as the game's model moves it."""
    table = rig.pose_table(spec, GRIPS)
    world = {}
    for name, b in rig.BONES.items():
        world[name] = (world[b.parent] if b.parent else np.eye(4)) @ rig.bone_matrix(b, table.get(name, {}))
    return world


def lowest(world):
    """(2.169.0) The lowest point of the body in a stance (model units): every vertex moved by its bones as their weights
    share it (blended matrices: near enough the game's dual quaternions for where its toes hang)."""
    names, pos, bones, weights = BODY
    mats = np.stack([world[n] for n in names])
    homo = np.concatenate([pos, np.ones((len(pos), 1))], 1)
    out = np.zeros((len(pos), 3))
    for c in range(4):
        k = np.where(bones[:, c] == 255, 0, bones[:, c])
        w = np.where(bones[:, c] == 255, 0.0, weights[:, c])
        out += w[:, None] * np.einsum('vij,vj->vi', mats[k], homo)[:, :3]
    return float(out[:, 1].min())


def stance_points(spec):
    """Where each fist's knuckles and each shoulder are in a stance (model units, soles at 0), and how low the body comes
    (its float must stay above it: KingCrimsonModelTest)."""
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


def main():
    poses = json.dumps({k: nearest_turns(rig.pose_table(reaching(v), GRIPS)) for k, v in POSES.items()}, indent=1)
    fists = json.dumps({k: stance_points(reaching(v)) for k, v in POSES.items()}, indent=1)
    (ROOT / 'stands').mkdir(parents=True, exist_ok=True)
    (ROOT / f'stands/{NAME}_poses.json').write_text(poses)
    (ROOT / f'stands/{NAME}_fists.json').write_text(fists)
    lo = min(float(BODY[1][:, 1].min()), 0.0)
    print(f'{len(rig.BONES)} bones, {len(POSES)} stances; the body from {lo:.2f} to {float(BODY[1][:, 1].max()):.2f} units')


if __name__ == '__main__':
    main()
