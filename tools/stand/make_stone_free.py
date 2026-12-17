"""Stone Free's stances (2.197.0, user request: "스톤프리도 다른 스탠드들 처럼 생기를 넣어주자"): the poses the model
the user made takes as a stand, written as turns of its own bones (nothing of the model is changed: its bones, cubes and
texture stay as tools/stand/import_stone_free.py wrote them; a bone turns whole about its own pivot, so a joint does not
bend, it hinges).

usage: python3 tools/stand/make_stone_free.py [ASSETS]

Writes stands/stone_free_poses.json (stance -> bone -> {"rot": degrees as Blockbench writes a turn, "pos": units}) and
stands/stone_free_points.json (per stance: its lowest point and where its hands and feet are, in units from its feet at
rest, the model facing -z, its right at -x: for the tests). A turn of +x tips a bone's top forward and swings a hanging
one back; +y turns it to its own right; +z takes the right arm out (the left in) and tips the spine to its right.

The stances (mine to choose; the user asked only that it be given life as the other stands are):
  idle    floating at rest: its weight on its right hip, its right hand on that hip, its left arm hanging loose with
          its fingers half curled, its left knee a little bent, its chin up: Jolyne's cool, at ease but watching
  hero    the pose it opens into as it comes out: its right fist thrown up beside its head, its left arm flung out and
          down with its fingers spread (where its threads would fly from), its chest out, its left knee lifted
  summon  curled up as it comes out of its user and goes back: its forearms crossed before its chest, its knees drawn
          up, its head down
"""
import json
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import preview_geo  # noqa: E402

ROOT = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parents[2] / 'src/main/resources/assets/celestialfall'
NAME = 'stone_free'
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
ORDER = ('idle', 'hero', 'summon')


def points(geo, pose):
    """Where the stance puts the model: every cube's corners through its bones' turns (as the game's model sets them)."""
    g = geo['minecraft:geometry'][0]
    bones = {b['name']: b for b in g['bones']}

    def chain(name):
        b = bones[name]
        extra = pose.get(name, {})
        R = preview_geo.rot_matrix(extra.get('rot', (0, 0, 0)))
        piv = np.array(b['pivot'], dtype=np.float64)
        off = np.array(extra.get('pos', (0, 0, 0)), dtype=np.float64)
        here = lambda p, R=R, piv=piv, off=off: off + piv + R @ (p - piv)  # noqa: E731
        if 'parent' in b:
            up = chain(b['parent'])
            return lambda p: up(here(p))
        return here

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
    return {'lowest': round(lowest, 4), **{k: centre[k] for k in ('left_hand', 'right_hand', 'left_foot', 'right_foot', 'head', 'chest')},
            'right_shoulder': [round(float(v), 4) for v in chain('right_arm')(np.array(bones['right_arm']['pivot'], dtype=np.float64))],
            'left_shoulder': [round(float(v), 4) for v in chain('left_arm')(np.array(bones['left_arm']['pivot'], dtype=np.float64))]}


def main():
    geo = json.loads((ROOT / f'geo/entity/{NAME}.geo.json').read_text())
    names = {b['name'] for b in geo['minecraft:geometry'][0]['bones']}
    out, where = {}, {}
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
        where[stance] = points(geo, bones)
    (ROOT / 'stands').mkdir(exist_ok=True)
    (ROOT / f'stands/{NAME}_poses.json').write_text(json.dumps(out, indent=1) + '\n')
    (ROOT / f'stands/{NAME}_points.json').write_text(json.dumps(where, indent=1) + '\n')
    for stance in ORDER:
        print(stance, len(out[stance]), 'bones, lowest', where[stance]['lowest'])


if __name__ == '__main__':
    main()
