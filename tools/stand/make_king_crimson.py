"""King Crimson's stances (2.225.0, fitted to its new body 2.226.0): the body tools/stand/sculpt_king_crimson.py makes, with
the skeleton the game turns (Gold Experience's own look's: the same joints at the same places, as Crazy Diamond's, and the
eyes and the fingers besides).

usage: python3 tools/stand/make_king_crimson.py [OUT]

It reads the skeleton (geo/entity/king_crimson.geo.json) and the body (stands/king_crimson_mesh.bin) under
src/main/resources/assets/celestialfall, or under OUT, and writes beside them:

  stands/king_crimson_poses.json   each stance: each bone's turn in degrees as Blockbench writes it (added to the bone's
                                   own) and its offset in units
  stands/king_crimson_fists.json   where each fist's knuckles and each shoulder are in each stance (for the effects its
                                   skills will have), and the lowest point of the body in it

So far it is a figure to look at ("/botand crimson", OP): it floats at rest, stands straight to be looked at, and curls up
as a stand does coming out of its user. Its skills, and their stances, are made as the user names them. A stance is
written as Crazy Diamond's are (tools/stand/make_crazy_diamond.py, sharing tools/stand/rig.py): every bone turned outright
or aimed, an arm reaching its grip to a place (model units, soles at 0, the front towards -z and the left side towards +x
as the geo.json has them) with the point of its elbow out one way.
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
# an arm reaches with the middle of its closed fist; the knuckles are at its end
GRIPS = {s: (float(PIVOT[s + '_hand'][0]), 12.9, 0.0) for s in ('left', 'right')}
KNUCKLES = {s: (float(PIVOT[s + '_hand'][0]), 12.1, -.2) for s in ('left', 'right')}
# an arm's length from the shoulder's joint to the middle of its fist (units): a held arm's grip is written in these
ARM = float(np.linalg.norm(PIVOT['left_forearm'] - PIVOT['left_arm']) + np.linalg.norm(np.array(GRIPS['left']) - PIVOT['left_forearm']))


def fingers(side, knuckles, middle):
    """A hand's fingers closed that much more than they are built (degrees, at the knuckles and at the middle joints)."""
    s = -1 if side == 'right' else 1
    return {side + '_fingers': {'rot': (0, 0, s * knuckles)}, side + '_tips': {'rot': (0, 0, s * middle)}}


FISTS = {**fingers('right', 82, 72), **fingers('left', 82, 72)}

# ---------------------------------------------------------------- stances
POSES = {
    # standing as it is built, for looking at the model: its arms a little off its belt's wings, the backs of its hands
    # turned ahead (the green stones on its knuckles)
    'stand': {'right_arm': {'rot': (0, -14, 11)}, 'left_arm': {'rot': (0, 14, -11)},
              'right_forearm': {'rot': (-6, -12, 0)}, 'left_forearm': {'rot': (-6, 12, 0)},
              'right_hand': {'rot': (0, -34, 0)}, 'left_hand': {'rot': (0, 34, 0)}},
    # floating at rest (my own, the user asked for the model only: "질문 ㄴㄴ"): the boss's stand looming behind him, a
    # predator about to strike. Hunched forward over its chest with its chin down, to glare from under Epitaph's brow;
    # its right side a little forward, the right hand held lower and further out ahead, half clenched, ready to drive
    # through a chest; the left hanging open by its thigh; its legs hanging loose, the right knee forward, the toes down
    'idle': {
        'root': {'pos': (0, 5.1, 0)},
        'hips': {'rot': (3, -6, 0)},
        'torso': {'rot': (4, 2, 0)},
        'chest': {'rot': (5, 2, 0)},
        'neck': {'rot': (-4, 1, 0)},
        'head': {'rot': (0, 2, 0)},
        'right_arm': {'rot': (-14, -16, 17)}, 'right_forearm': {'rot': (-30, -14, 0)}, 'right_hand': {'rot': (-8, -36, 0)},
        'left_arm': {'rot': (-4, 16, -16)}, 'left_forearm': {'rot': (-16, 14, 0)}, 'left_hand': {'rot': (-4, 36, 0)},
        **fingers('right', 20, 26), **fingers('left', -8, -6),
        'right_leg': {'rot': (-10, 0, 4)}, 'right_shin': {'rot': (22, 0, 0)}, 'right_foot': {'rot': (24, 0, 0)},
        'left_leg': {'rot': (4, 0, -3)}, 'left_shin': {'rot': (16, 0, 0)}, 'left_foot': {'rot': (28, 0, 0)},
    },
    # coming out of its user and going back into them: curled up, its fists together before its belly, its knees drawn up,
    # its head down (Gold Experience's and Crazy Diamond's; their crossed forearms would lie inside this one's deeper chest)
    'summon': {
        'root': {'pos': (0, 2.5, 0)},
        'hips': {'rot': (6, 0, 0)}, 'torso': {'rot': (14, 0, 0)}, 'chest': {'rot': (12, 0, 0)},
        'head': {'rot': (16, 0, 0)},
        'right_arm': {'hold': ((.52, -.17, -.71), (-1, -.5, -.5))},
        'left_arm': {'hold': ((-.47, -.40, -.68), (1, -.5, -.5))},
        **FISTS,
        'right_leg': {'rot': (-69, 0, 5)}, 'right_shin': {'rot': (100, 0, 0)}, 'right_foot': {'rot': (28, 0, 0)},
        'left_leg': {'rot': (-50, 0, -5)}, 'left_shin': {'rot': (92, 0, 0)}, 'left_foot': {'rot': (28, 0, 0)},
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
