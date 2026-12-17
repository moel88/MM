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
It also writes stands/stone_free_threads.json: the texels of the model's own texture the string's strands are drawn
with (STRANDS of them, from the sides of the right arm's own cubes, as many of each colour as that colour's share of
those sides: "팔 색 실 여러 가닥"), each [u, v] in texels at a texel's middle, and "arm": the units from the right
shoulder to the knuckles with the arm straight, and from the shoulder to where the upper arm ends and the forearm
begins (where the string runs out between).
"""
import json
import math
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
ORDER = ('idle', 'hero', 'summon', 'guard', 'rush_l', 'rush_l_hi', 'rush_l_lo', 'rush_r', 'rush_r_hi', 'rush_r_lo', 'punch_wind', 'punch')
# How many strands the string its arm runs out on has.
STRANDS = 14


def threads(geo, texture):
    """The texels the string's strands are drawn with, and the arm's lengths (see the top of this file)."""
    from PIL import Image
    g = geo['minecraft:geometry'][0]
    bones = {b['name']: b for b in g['bones']}
    image = Image.open(texture).convert('RGBA')
    assert image.size == (g['description']['texture_width'], g['description']['texture_height'])
    seen = {}
    for name in ('right_arm', 'right_forearm'):
        for cube in bones[name]['cubes']:
            if min(cube['size']) < 1:
                continue  # its trim: studs and plates
            for face in ('north', 'east', 'south', 'west'):
                (u0, v0), (w, h) = cube['uv'][face]['uv'], cube['uv'][face]['uv_size']
                for y in range(int(min(v0, v0 + h)), int(max(v0, v0 + h))):
                    for x in range(int(min(u0, u0 + w)), int(max(u0, u0 + w))):
                        r, gr, b, a = image.getpixel((x, y))
                        if a == 255:
                            seen.setdefault((r, gr, b), []).append((x, y))
    # as many strands of each colour as its share of the arm's sides (largest remainders), commonest first
    colours = sorted(seen, key=lambda c: (-len(seen[c]), c))
    total = sum(len(v) for v in seen.values())
    share = [len(seen[c]) * STRANDS / total for c in colours]
    count = [int(v) for v in share]
    for i in sorted(range(len(colours)), key=lambda i: (-(share[i] - count[i]), i))[:STRANDS - sum(count)]:
        count[i] += 1
    texels = []
    for c, n in zip(colours, count):
        for k in range(n):
            x, y = seen[c][(k * 7) % len(seen[c])]
            texels.append([x + .5, y + .5, '%02x%02x%02x' % c])
    # dealt round so that no two strands side by side are one colour where that can be helped
    dealt, left = [], list(texels)
    while left:
        pick = next((t for t in left if not dealt or t[2] != dealt[-1][2]), left[0])
        dealt.append(pick)
        left.remove(pick)
    shoulder = bones['right_arm']['pivot'][1]
    upper = min(c['origin'][1] for c in bones['right_arm']['cubes'] if min(c['size']) >= 1)
    fore = max(c['origin'][1] + c['size'][1] for c in bones['right_forearm']['cubes'] if min(c['size']) >= 1)
    knuckles = min(c['origin'][1] for c in bones['right_hand']['cubes'])
    return {'width': image.size[0], 'height': image.size[1], 'texels': dealt,
            'arm': {'knuckles': round(shoulder - knuckles, 4), 'upper_end': round(shoulder - upper, 4), 'forearm_top': round(shoulder - fore, 4)}}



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
    # the far end of each hand along its arm (its knuckles as a fist: what a blow lands with)
    fist = {}
    for side in ('left', 'right'):
        b = bones[f'{side}_hand']
        lo = np.min([c['origin'] for c in b['cubes']], axis=0)
        hi = np.max([np.array(c['origin']) + np.array(c['size']) for c in b['cubes']], axis=0)
        fist[f'{side}_fist'] = [round(float(v), 4) for v in chain(f'{side}_hand')(np.array([(lo[0] + hi[0]) / 2, lo[1], (lo[2] + hi[2]) / 2]))]
    return {'lowest': round(lowest, 4), **fist, **{k: centre[k] for k in ('left_hand', 'right_hand', 'left_foot', 'right_foot', 'head', 'chest')},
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
    string = threads(geo, ROOT / f'textures/entity/{NAME}.png')
    (ROOT / f'stands/{NAME}_threads.json').write_text(json.dumps(string, indent=1) + '\n')
    print('threads', len(string['texels']), 'strands', sorted({t[2] for t in string['texels']}), string['arm'])
    for stance in ORDER:
        print(stance, len(out[stance]), 'bones, lowest', where[stance]['lowest'])


if __name__ == '__main__':
    main()
