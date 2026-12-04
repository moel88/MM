"""Star Platinum's stances for its skin "픽셀" (2.164.0): the body built from the skin the user sent
(tools/stand/import_star_platinum.py), in every stance the original stands in (tools/stand/make_star_platinum.py).

usage: python3 tools/stand/make_star_platinum_pixel.py [OUT]

It reads the original's skeleton and stances (geo/entity/star_platinum.geo.json, stands/star_platinum_poses.json, the
game's resources) and this body's skeleton and body (geo/entity/star_platinum_pixel.geo.json,
stands/star_platinum_pixel_mesh.bin) under src/main/resources/assets/celestialfall or OUT, and writes beside them:

  stands/star_platinum_pixel_poses.json   each stance: each bone's turn in degrees as Blockbench writes it (added to the
                                          bone's own) and its offset in units
  stands/star_platinum_pixel_fists.json   as the original's (client/stand/StandPunch and those that take its fists):
                                          where each fist's knuckles and each shoulder are in every stance, where the
                                          Star Finger's fingers leave the fist and the way they point, where its mouth
                                          would be, and (the inhale's stances) how far it reaches before and behind it

Every stance is the original's carried over to this body: the trunk, the head, the legs, the hands and the loincloth
turned as the original's are; it floats as far off the ground as the original does (its offsets in blocks the same); and
each arm held as the original holds it (where its fist is from its shoulder in arm lengths and which way the point of its
elbow faces, both in the stance's chest's frame), reached on this body's arm: it bends as far and points the same way in
every stance, so it goes from one stance to the next as the original's always has. Fighting (every stance but idle,
hero and summon) it floats LIFT higher: this body's shoulders are lower for its height than the original's, and lifted
so they are as high as the original's, its fists land as high as the original's do (a shorter arm held so reaches a
third less far). Its shoulder pads are its arms' own tops (the original's pad bones are not here), its loincloth hangs
only before and behind it, and its mane, its scarf's end and its loincloth sway as the original's do
(client/stand/StarPlatinumMotion: they keep their bones' names).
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
ROOT = Path(sys.argv[1]) if len(sys.argv) > 1 else RES
NAME = 'star_platinum_pixel'

# the original's size and this body's (blocks a unit: the game draws them so, client/stand/StarPlatinumSkin): this body
# stands as tall to the top of its head as the original (2.0 blocks: its head's top 32.5 units, the mane above it)
SP_SCALE, SCALE = .72, .98462
UNIT = SP_SCALE / SCALE          # one of the original's units in this body's
# this body's shoulders are 1.354 blocks up, the original's 1.496 (its arms' joints at 22 and 33.25 units): fighting, it
# floats this much higher (units) so its fists land as high as the original's
LIFT = (33.25 * SP_SCALE / SCALE) - 22.0
CALM = ('idle', 'hero', 'summon')
# (2.166.0) the original's acts at rest (client/stand/StarIdle) are the original's alone: the skins do none of them (user
# request: "스킨들은 애니메이션 넣지마"), so they are not translated here
ORIGINAL_ONLY = ('idle_cross', 'idle_point')


# ---------------------------------------------------------------- the original
def load_rig(path):
    geo = json.loads(path.read_text())['minecraft:geometry'][0]
    return {b['name']: rig.Bone(b['name'], b.get('parent'), b['pivot'], b.get('rotation', (0, 0, 0))) for b in geo['bones']}


SP = load_rig(RES / 'geo/entity/star_platinum.geo.json')
SP_POSES = json.loads((RES / 'stands/star_platinum_poses.json').read_text())
# the middle of each fist's four gold knuckles in the rest pose (tools/stand/make_star_platinum.py KNUCKLES, written 2
# units up with its soles)
SP_KNUCKLES = {'right': (-7.62, 16.87, -0.32), 'left': (7.62, 16.87, -0.32)}


def world(bones, table):
    """Every bone's place in a stance (4x4, units, soles at 0), down from the root as the game's model moves it."""
    out = {}
    for name, b in bones.items():
        out[name] = (out[b.parent] if b.parent else np.eye(4)) @ rig.bone_matrix(b, table.get(name, {}))
    return out


def point(m, p):
    return (m @ np.array([*p, 1.0]))[:3]


def held(stance, side):
    """How the original holds an arm in a stance: where its knuckles are from its shoulder in arm lengths, and which way
    the point of its elbow faces (the back of its upper arm), both in its chest's frame (+x its left, +y up, +z its
    back)."""
    w = world(SP, SP_POSES[stance])
    arm, fore = SP[side + '_arm'], SP[side + '_forearm']
    chest = w['chest'][:3, :3]
    shoulder = point(w[arm.parent], arm.pivot)
    knuckles = point(w[side + '_hand'], SP_KNUCKLES[side])
    length = float(np.linalg.norm(np.subtract(fore.pivot, arm.pivot)) + np.linalg.norm(np.subtract(SP_KNUCKLES[side], fore.pivot)))
    rel = chest.T @ (knuckles - shoulder) / length
    pole = chest.T @ (w[side + '_arm'][:3, :3] @ np.array([0, 0, 1.0]))
    return rel, pole


# ---------------------------------------------------------------- this body
GEO = json.loads((ROOT / f'geo/entity/{NAME}.geo.json').read_text())['minecraft:geometry'][0]
for _b in GEO['bones']:
    rig.bone(_b['name'], _b.get('parent'), _b['pivot'], _b.get('rotation', (0, 0, 0)))
PIVOT = {n: np.array(b.pivot, dtype=np.float64) for n, b in rig.BONES.items()}
# the middle of each fist's end (its knuckles, what a punch strikes with), what an arm reaches with
KNUCKLES = {s: (float(PIVOT[s + '_hand'][0]), 12.0, -.3) for s in ('left', 'right')}
ARM = {s: float(np.linalg.norm(PIVOT[s + '_forearm'] - PIVOT[s + '_arm']) + np.linalg.norm(np.array(KNUCKLES[s]) - PIVOT[s + '_forearm']))
       for s in ('left', 'right')}
FINGER_ROOT = tuple(PIVOT['right_finger'])
# where its mouth would be in the head's own space: under the eyes, just out from the chin
MOUTH = (0.0, 24.8, -4.4)
FOOT = .4
CARRIED = ('root', 'hips', 'torso', 'chest', 'neck', 'head', 'left_leg', 'left_shin', 'left_foot', 'right_leg',
           'right_shin', 'right_foot', 'left_hand', 'right_hand', 'cloth_front', 'cloth_front_1', 'cloth_front_2',
           'cloth_back', 'cloth_back_1', 'cloth_back_2')


def spec_of(stance):
    """The stance on this body: the trunk, head, legs, hands and loincloth turned as the original's, its offsets in
    blocks the same (higher by LIFT fighting), its arms held as the original's."""
    src = SP_POSES[stance]
    spec = {}
    for name in CARRIED:
        e = src.get(name)
        if not e or name not in rig.BONES:
            continue
        out = {}
        if 'rot' in e:
            out['rot'] = tuple(e['rot'])
            if name.endswith('_foot'):
                # (2.165.0) the box feet turned less than the original's shaped ones (all of it broke the ankle)
                out['rot'] = tuple(v * FOOT for v in e['rot'])
        if 'pos' in e:
            out['pos'] = tuple(v * UNIT for v in e['pos'])
        spec[name] = out
    if stance not in CALM:
        x, y, z = spec.get('root', {}).get('pos', (0.0, 0.0, 0.0))
        spec['root'] = {**spec.get('root', {}), 'pos': (x, y + LIFT, z)}
    chest = np.eye(4)
    for name in ('root', 'hips', 'torso', 'chest'):
        chest = chest @ rig.bone_matrix(rig.BONES[name], spec.get(name, {}))
    for side in ('left', 'right'):
        rel, pole = held(stance, side)
        arm = rig.BONES[side + '_arm']
        shoulder = point(chest, arm.pivot)
        at = shoulder + chest[:3, :3] @ (rel * ARM[side])
        spec[side + '_arm'] = {'reach': (tuple(float(v) for v in at), tuple(float(v) for v in chest[:3, :3] @ pole))}
    return spec


def wrap(d):
    return (d + 180.0) % 360.0 - 180.0


def nearest_turns(table):
    """Each bone's turn written on the nearer of its two branches of angles (x + 180, 180 - y, z + 180 is the same turn):
    the one nearer no turn at all (as Gold Experience's own look's are, tools/stand/make_gold_experience.py)."""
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


# ---------------------------------------------------------------- the body in a stance
def load_mesh(path):
    """The body (client/stand/GoldExperienceMesh reads the same file): its bones, every vertex where it is at rest in the
    geo.json's units, its bones and their weights."""
    data = path.read_bytes()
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
    raw = np.frombuffer(data, dtype=np.uint8, count=verts * stride, offset=off).reshape(verts, stride)
    f = raw[:, :32].copy().view('>f4').astype(np.float64).reshape(verts, 8)
    pos = f[:, :3] * np.array([-16, 16, 16.0])
    bones = raw[:, 32:36].astype(np.int64)
    weights = raw[:, 36:52].copy().view('>f4').astype(np.float64).reshape(verts, 4)
    return names, pos, bones, weights


BODY = load_mesh(ROOT / f'stands/{NAME}_mesh.bin')


def placed(table):
    return world(rig.BONES, table)


def skinned(table, keep=None):
    """The body in a stance, every vertex moved by the bone that carries most of it (enough to measure it by)."""
    w = placed(table)
    names, pos, bones, weights = BODY
    main = bones[np.arange(len(pos)), np.argmax(weights, axis=1)]
    out = np.zeros_like(pos)
    for k in np.unique(main):
        sel = main == k
        m = w[names[k]]
        out[sel] = pos[sel] @ m[:3, :3].T + m[:3, 3]
    if keep is not None:
        ok = np.array([keep(names[k]) for k in main])
        out = out[ok]
    return out


def stance_points(table):
    """Where each fist's knuckles and each shoulder are in a stance, where the Star Finger's fingers leave the fist and
    the way they point, and where its mouth would be (units, soles at 0)."""
    w = placed(table)
    out = {}
    for side, p in KNUCKLES.items():
        out[side] = [round(float(v), 3) for v in point(w[side + '_hand'], p)]
        out[side + '_shoulder'] = [round(float(v), 3) for v in point(w[side + '_arm'], rig.BONES[side + '_arm'].pivot)]
    out['right_finger'] = [round(float(v), 3) for v in point(w['right_hand'], FINGER_ROOT)]
    out['right_finger_way'] = [round(float(v), 4) for v in w['right_hand'][:3, :3] @ np.array([0, -1.0, 0])]
    out['mouth'] = [round(float(v), 3) for v in point(w['head'], MOUTH)]
    return out


# How far before it and behind it the stand reaches at each height (as the original's: the inhale's stances), in bands
# PROFILE_STEP high: 'front' the furthest forward any of it reaches within PROFILE_FRONT of its middle across, 'back' the
# furthest back within PROFILE_BACK; the original's widths (0.47 and 0.3 blocks) in this body's units.
PROFILE_STANCES = ('guard', 'inhale', 'suction', 'strain')
PROFILE_STEP, PROFILE_FRONT, PROFILE_BACK = 2.0, .47 * 16 / SCALE, .3 * 16 / SCALE


def profile(table):
    pts = skinned(table, keep=lambda n: not n.endswith('_finger'))
    front, back = [], []
    for k in range(int(math.ceil(pts[:, 1].max() / PROFILE_STEP))):
        band = pts[(pts[:, 1] >= k * PROFILE_STEP) & (pts[:, 1] < (k + 1) * PROFILE_STEP)]
        f, b = band[np.abs(band[:, 0]) <= PROFILE_FRONT], band[np.abs(band[:, 0]) <= PROFILE_BACK]
        front.append(round(float(f[:, 2].min()), 2) if len(f) else None)
        back.append(round(float(b[:, 2].max()), 2) if len(b) else None)
    return {'step': PROFILE_STEP, 'front': front, 'back': back}


def main():
    tables = {k: nearest_turns(rig.pose_table(spec_of(k), KNUCKLES)) for k in SP_POSES if k not in ORIGINAL_ONLY}
    points = {k: stance_points(t) for k, t in tables.items()}
    for k in PROFILE_STANCES:
        points[k]['profile'] = profile(tables[k])
    (ROOT / 'stands').mkdir(parents=True, exist_ok=True)
    (ROOT / f'stands/{NAME}_poses.json').write_text(json.dumps(tables, indent=1))
    (ROOT / f'stands/{NAME}_fists.json').write_text(json.dumps(points, indent=1))
    g = points['guard']
    print(f'{len(rig.BONES)} bones, {len(tables)} stances; fighting {LIFT:.2f} units higher; guard fists {g["left"]} {g["right"]}')


if __name__ == '__main__':
    main()
