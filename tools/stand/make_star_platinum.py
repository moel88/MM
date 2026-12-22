"""Star Platinum's stances for its bodies skinned by a skeleton: its own look (2.227.0: the body sculpted out of blocks,
tools/stand/sculpt_star_platinum.py) and its skin "픽셀" (its own look from 2.166.0 to 2.226.2: the body built from the skin
the user sent, tools/stand/import_star_platinum_pixel.py). Both have the same joints in the same places.

usage: python3 tools/stand/make_star_platinum.py [star_platinum_pixel] [OUT]

Without a name it is its own look's. It reads the box-built figure's skeleton and stances (its skin "클래식",
tools/stand/make_star_platinum_classic.py: every stance of Star Platinum's is written on its rig;
geo/entity/star_platinum_classic.geo.json, stands/star_platinum_classic_poses.json, the game's resources) and the body's
skeleton and body (geo/entity/NAME.geo.json, stands/NAME_mesh.bin) under src/main/resources/assets/celestialfall or OUT,
and writes beside them:

  stands/NAME_poses.json   each stance: each bone's turn in degrees as Blockbench writes it (added to the bone's own) and
                           its offset in units
  stands/NAME_fists.json   as the box-built figure's (client/stand/StandPunch and those that take its fists): where each
                           fist's knuckles and each shoulder are in every stance, where the Star Finger's fingers leave the
                           fist and the way they point, where its mouth is, and (the inhale's stances) how far it reaches
                           before and behind it

Every stance is the box-built figure's carried over to this body (the acts at rest too, idle_cross and idle_point: its
own look's alone, client/stand/StarIdle): the trunk, the head, the legs, the hands, the loincloth and (2.166.0) the
arms turned as the figure's are (its upper arms and forearms hang from its chest as the figure's do, none turned at
rest: every arm goes from one stance to the next as the figure's always has, and its fists land within a unit of where
an arm reaching for the figure's fist would put them); it floats as far off the ground as the figure does (its offsets
in blocks the same). Until 2.165.0 each arm reached for where the figure's fist is from its shoulder in arm lengths:
folded closer than this body's arm can fold (its upper arm the shorter part of it) the arm turned right round, and
stances blended into one another then lay an arm's turn apart (its jab drawn back and its rest 176 degrees), so an
arm swung over in a frame as a punch came on (StandPunchTest). Fighting (every stance but idle, hero, summon and the
acts at rest) it floats LIFT higher: this body's shoulders are lower for its height than the figure's, and lifted so they are as high
as the figure's, its fists land as high as the figure's do (a shorter arm reaches a third less far). Its shoulder pads are its arms' own tops (the figure's pad bones are not here), its loincloth hangs
only before and behind it, and its mane, its scarf's end and its loincloth sway as the figure's do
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
# each body: how far before the middle of its hand its knuckles are (units), and where its mouth is in the head's own space
# (just out from the lips; the one built from the skin has none: under the eyes, just out from the chin)
LOOKS = {
    'star_platinum': (0.0, (0.0, 25.9, -3.6)),
    'star_platinum_pixel': (-.3, (0.0, 24.8, -4.4)),
}
_given = sys.argv[1:]
NAME = next((a for a in _given if a in LOOKS), 'star_platinum')
ROOT = next((Path(a) for a in _given if a not in LOOKS), RES)
KNUCKLE_Z, MOUTH = LOOKS[NAME]

# the figure's size and this body's (blocks a unit: the game draws them so, client/stand/StarPlatinumSkin): this body
# stands as tall to the top of its head as the figure (2.0 blocks: its head's top 32.5 units, the mane above it)
SP_SCALE, SCALE = .72, .98462
UNIT = SP_SCALE / SCALE          # one of the figure's units in this body's
# this body's shoulders are 1.354 blocks up, the figure's 1.496 (its arms' joints at 22 and 33.25 units): fighting, it
# floats this much higher (units) so its fists land as high as the figure's
LIFT = (33.25 * SP_SCALE / SCALE) - 22.0
# (2.166.0) the acts at rest too: they turn the stance at rest, floating where it floats
CALM = ('idle', 'hero', 'summon', 'idle_cross', 'idle_point')


# ---------------------------------------------------------------- the box-built figure
SP_POSES = json.loads((RES / 'stands/star_platinum_classic_poses.json').read_text())


def world(bones, table):
    """Every bone's place in a stance (4x4, units, soles at 0), down from the root as the game's model moves it."""
    out = {}
    for name, b in bones.items():
        out[name] = (out[b.parent] if b.parent else np.eye(4)) @ rig.bone_matrix(b, table.get(name, {}))
    return out


def point(m, p):
    return (m @ np.array([*p, 1.0]))[:3]


# ---------------------------------------------------------------- this body
GEO = json.loads((ROOT / f'geo/entity/{NAME}.geo.json').read_text())['minecraft:geometry'][0]
for _b in GEO['bones']:
    rig.bone(_b['name'], _b.get('parent'), _b['pivot'], _b.get('rotation', (0, 0, 0)))
PIVOT = {n: np.array(b.pivot, dtype=np.float64) for n, b in rig.BONES.items()}
# the middle of each fist's end (its knuckles, what a punch strikes with)
KNUCKLES = {s: (float(PIVOT[s + '_hand'][0]), 12.0, KNUCKLE_Z) for s in ('left', 'right')}
FINGER_ROOT = tuple(PIVOT['right_finger'])
FOOT = .4
# (2.227.0) its own look's fists are plain blocks as broad as its arms: curled up as it comes out, they are held side by side
# before its chest (crossed there as the figure's are, one stood in the other): where the middle of each one's end goes
FISTS = {'star_platinum': {'summon': {'left': (2.15, 23.4, -8.0), 'right': (-2.15, 23.4, -8.0)}}}
# (2.227.1) its broader arms, spread as it gasps, reach further before it: it stands this much further back, clear of whom
# it draws in (units)
BACK = {'star_platinum': {'inhale': .4}}
CARRIED = ('root', 'hips', 'torso', 'chest', 'neck', 'head', 'left_leg', 'left_shin', 'left_foot', 'right_leg',
           'right_shin', 'right_foot', 'left_hand', 'right_hand', 'cloth_front', 'cloth_front_1', 'cloth_front_2',
           'cloth_back', 'cloth_back_1', 'cloth_back_2')


def spec_of(stance):
    """The stance on this body: the trunk, head, legs, hands and loincloth turned as the figure's, its offsets in
    blocks the same (higher by LIFT fighting), its arms turned as the figure's."""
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
                # (2.165.0) the box feet turned less than the figure's shaped ones (all of it broke the ankle); its own
                # look's legs end in plain blocks, with no ankles (2.227.0)
                out['rot'] = tuple(v * FOOT for v in e['rot'])
        if 'pos' in e:
            out['pos'] = tuple(v * UNIT for v in e['pos'])
        spec[name] = out
    if stance not in CALM:
        x, y, z = spec.get('root', {}).get('pos', (0.0, 0.0, 0.0))
        spec['root'] = {**spec.get('root', {}), 'pos': (x, y + LIFT, z + BACK.get(NAME, {}).get(stance, 0))}
    # (2.166.0) the arms turned as the figure's: the upper arm as its, the forearm bent as its (both hang from the chest,
    # their own turns none): reached for its fist's place (the figure's in arm lengths) instead, an arm folded closer than
    # this body's can fold turned right round, and stances blended into one another an arm's turn apart swung it over in
    # a frame (StandPunchTest)
    for side in ('left', 'right'):
        for name in (side + '_arm', side + '_forearm'):
            e = src.get(name)
            if e and 'rot' in e:
                spec[name] = {'rot': tuple(e['rot'])}
    for side, at in FISTS.get(NAME, {}).get(stance, {}).items():
        # the elbow stays on the side it is on
        w = placed(rig.pose_table(spec, KNUCKLES))
        shoulder, elbow = point(w[side + '_arm'], PIVOT[side + '_arm']), point(w[side + '_forearm'], PIVOT[side + '_forearm'])
        pole = elbow - (shoulder + np.array(at)) / 2
        del spec[side + '_forearm']
        spec[side + '_arm'] = {'reach': (at, tuple(float(v) for v in pole))}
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
    the way they point, and where its mouth is (units, soles at 0)."""
    w = placed(table)
    out = {}
    for side, p in KNUCKLES.items():
        out[side] = [round(float(v), 3) for v in point(w[side + '_hand'], p)]
        out[side + '_shoulder'] = [round(float(v), 3) for v in point(w[side + '_arm'], rig.BONES[side + '_arm'].pivot)]
    out['right_finger'] = [round(float(v), 3) for v in point(w['right_hand'], FINGER_ROOT)]
    out['right_finger_way'] = [round(float(v), 4) for v in w['right_hand'][:3, :3] @ np.array([0, -1.0, 0])]
    out['mouth'] = [round(float(v), 3) for v in point(w['head'], MOUTH)]
    return out


# How far before it and behind it the stand reaches at each height (as the figure's: the inhale's stances), in bands
# PROFILE_STEP high: 'front' the furthest forward any of it reaches within PROFILE_FRONT of its middle across, 'back' the
# furthest back within PROFILE_BACK; the figure's widths (0.47 and 0.3 blocks) in this body's units.
PROFILE_STANCES = ('guard', 'inhale', 'suction', 'strain')
PROFILE_STEP, PROFILE_FRONT, PROFILE_BACK = 2.0, .47 * 16 / SCALE, .3 * 16 / SCALE


def profile(table):
    pts = skinned(table, keep=lambda n: not n.endswith('_finger') and not n.endswith('_lid'))
    front, back = [], []
    for k in range(int(math.ceil(pts[:, 1].max() / PROFILE_STEP))):
        band = pts[(pts[:, 1] >= k * PROFILE_STEP) & (pts[:, 1] < (k + 1) * PROFILE_STEP)]
        f, b = band[np.abs(band[:, 0]) <= PROFILE_FRONT], band[np.abs(band[:, 0]) <= PROFILE_BACK]
        front.append(round(float(f[:, 2].min()), 2) if len(f) else None)
        back.append(round(float(b[:, 2].max()), 2) if len(b) else None)
    return {'step': PROFILE_STEP, 'front': front, 'back': back}


def main():
    tables = {k: nearest_turns(rig.pose_table(spec_of(k), KNUCKLES)) for k in SP_POSES}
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
