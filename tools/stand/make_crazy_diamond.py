"""Crazy Diamond's stances (2.168.0): the body tools/stand/import_crazy_diamond.py builds from the skin the user sent, with
the skeleton the game turns (Gold Experience's own look's: the same joints at the same places).

usage: python3 tools/stand/make_crazy_diamond.py [OUT]

It reads the skeleton (geo/entity/crazy_diamond.geo.json) and the body (stands/crazy_diamond_mesh.bin) under
src/main/resources/assets/celestialfall, or under OUT, and writes beside them:

  stands/crazy_diamond_poses.json   each stance: each bone's turn in degrees as Blockbench writes it (added to the bone's
                                    own) and its offset in units
  stands/crazy_diamond_fists.json   where each fist's knuckles and each shoulder are in each stance (for the effects its
                                    skills will have), and the lowest point of the body in it

So far it is a figure to look at ("/botand diamond", OP): it floats at rest, holds the pose it strikes, stands straight
to be looked at, and curls up as a stand does coming out of its user. Its skills, and its stances for them, are made as
the user names them. A stance is written as Gold Experience's are (tools/stand/make_gold_experience.py, sharing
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

ROOT = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parents[2] / 'src/main/resources/assets/celestialfall'
NAME = 'crazy_diamond'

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
KNUCKLES = {s: (float(PIVOT[s + '_hand'][0]), 12.2, -.2) for s in ('left', 'right')}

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


def main():
    poses = json.dumps({k: nearest_turns(rig.pose_table(v, GRIPS)) for k, v in POSES.items()}, indent=1)
    fists = json.dumps({k: stance_points(v) for k, v in POSES.items()}, indent=1)
    (ROOT / 'stands').mkdir(parents=True, exist_ok=True)
    (ROOT / f'stands/{NAME}_poses.json').write_text(poses)
    (ROOT / f'stands/{NAME}_fists.json').write_text(fists)
    lo = min(float(BODY[1][:, 1].min()), 0.0)
    print(f'{len(rig.BONES)} bones, {len(POSES)} stances; the body from {lo:.2f} to {float(BODY[1][:, 1].max()):.2f} units')


if __name__ == '__main__':
    main()
