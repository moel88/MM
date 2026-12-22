"""Crazy Diamond's skin "픽셀" (2.229.0; its own look from 2.168.0 to 2.228.0): the body built from the Minecraft skin the
user sent. Its own look is now the body sculpted out of blocks (user request: "이제 모든 스탠드들을 저렇게 리메이크 해줘", after
King Crimson's: tools/stand/sculpt_crazy_diamond.py).

(2.168.0, user request: "이름은 크레이지 다이아몬드야 원작 찾아보면서 참고해서 모델링 만들어", with a 64 x 64 skin; asked and answered before it: a stand of JoJo's, its health
400, its effects made the textured way of 2.167.0). On the first draft: "하트가 너무 징그러 머리 위에 있는" (the heart
laid on the helmet's top), then "근데 굳이 장식을 마크식으로 만들어야함? 픽셀로?" (asked and answered: a round helmet's
top, the ornaments smooth); on that draft: "아니다 다시 픽셀로 만들자 근데 저 대가리 위에 저거 뭐 얹히지 말라고 이상함":
the ornaments of blocks again, and nothing at all laid on the head.

usage: python3 -I tools/stand/import_crazy_diamond_pixel.py SKIN.png [OUT]

SKIN is the 64x64 Minecraft skin the user sent (classic arms). This writes, under src/main/resources/assets/celestialfall
or OUT:

  geo/entity/crazy_diamond_pixel.geo.json   its skeleton for GeckoLib: the bones the stances turn, set at this body's
                                      joints, no cubes (tools/stand/make_crazy_diamond.py crazy_diamond_pixel writes the
                                      stances)
  stands/crazy_diamond_pixel_mesh.bin       its body: every vertex where it is at rest, its normal, its place on the
                                      texture, up to four bones with their weights and its shade
                                      (client/stand/GoldExperienceMesh)
  textures/entity/crazy_diamond_pixel.png   its texture: the skin as it is (a texel a pixel), and the colours of its
                                      blocks (a 2 x 2 block each)

As Gold Experience's and Star Platinum's skins "픽셀" are built (tools/stand/import_gold_experience_pixel.py and
import_star_platinum_pixel.py, sharing tools/stand/skin_body.py), the skin is the body as it is: a Minecraft player's
proportions, a pixel a unit (32 units to the top of the head), each part a box painted with the skin's pixels, nothing
repainted but the eyes' pink, which the skin draws on its outer layer over the whites and which is laid on the face
itself here (the outer layer would stand it out of the face). Each part is cut into rings along its length so that it
bends without a gap (dual quaternions: client/stand/GoldExperienceMesh). The skin's outer layer stands out of the body
as the armour the original wears ("circular, oval, cylindrical, and heart-shaped armor plates that cover most of its
body", JoJo Wiki), of blocks a quarter of a unit across: the helmet's rim and brow, the guards over its cheeks, the oval
plates on its chest and back, the shoulder pads thickest and domed, the plates at its elbows, wrists, hips and knees; a
step lower at a plate's edge, a band a pixel wide standing its full height; half a unit under an ornament and against
another part; nothing raised on the legs' inner sides, so that the two read as two. Nothing stands on the head's top
(the user's request): it is the skin's own, flat, the helmet's rim and brow round it no higher than it.

Its ornaments are blocks a quarter of a unit across as Gold Experience's skin "픽셀"'s are, shaded as the body is (skin_ao).
What the original has (JoJo Wiki: hearts "between the top of its helm, chin, shoulders, upper abdomen, belt, and knees",
cables "connect its upper back to the back of its head", short spikes on "the shoulders and ankles"; the Japanese
Wikipedia: "全身にハートマークがあしらわれており", "頚部には数本のパイプのようなものがある"), where the skin draws it or
where the original has it, but nothing on the head's top:

  the studs     a little domed disc on either side of the helmet where the skin draws a pale square, a steel rim round it
  the hearts    at the chin, on the outer side of either shoulder pad, at the upper belly, at the belt's middle (the
                buckle: the skin draws it there) and on either knee (the skin's knee plates): each a heart of blocks, its
                lobes up and its point down, a steel rim round it stepping up to a pale crown lit from above, a white
                glint on a lobe
  the belt      a band round the hips where the skin draws it (the body's row 10), a lip along its top and its bottom
  the cables    four, where the skin draws them in its pale lilac: two from the back of the head down into the top of
                the back, two from the head's lower corners down to the back's upper corners; round tubes of blocks, a
                steel collar at either end, bending with the head (each blends from the head to the chest)
  the spikes    three short ones on either shoulder pad, one at either ankle (silver, as the manga's)

Not made: the heart on the top of its helm (the user's request) and the head's short spikes (no account says where on
the head they are).

Coordinates: the geo.json is written as Bedrock writes a model (the right side at -x, the front towards -z, units of a
sixteenth of a block, soles at 0), the mesh as GeckoLib bakes it (x mirrored: the right side at +x, blocks).
"""
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from skin_body import (COVER, MIRROR, STEP, Atlas, Body, Mesh, both_sides, box_regions, hexrgb, mirrored, rigid,  # noqa: E402
                       sculpture, smooth, steps, summary, tone, write_body)

SKIN = Path(sys.argv[1]) if len(sys.argv) > 1 else None
ROOT = Path(sys.argv[2]) if len(sys.argv) > 2 else HERE.parents[1] / 'src/main/resources/assets/celestialfall'
NAME = 'crazy_diamond_pixel'

# ---------------------------------------------------------------- the skin
# each part: its box (geo frame), its base and outer layer's places on the skin, and the faces whose outer layer stands
# nowhere seen (inside another part, or under the soles)
PARTS = {
    'head': dict(lo=(-4, 24, -4), hi=(4, 32, 4), base=(0, 0), over=(32, 0), hidden=('bottom',)),
    'body': dict(lo=(-4, 12, -2), hi=(4, 24, 2), base=(16, 16), over=(16, 32), hidden=('top', 'bottom')),
    'right_arm': dict(lo=(-8, 12, -2), hi=(-4, 24, 2), base=(40, 16), over=(40, 32), hidden=('bottom',)),
    'left_arm': dict(lo=(4, 12, -2), hi=(8, 24, 2), base=(32, 48), over=(48, 48), hidden=('bottom',)),
    'right_leg': dict(lo=(-4, 0, -2), hi=(0, 12, 2), base=(0, 16), over=(0, 32), hidden=('top', 'bottom')),
    'left_leg': dict(lo=(0, 0, -2), hi=(4, 12, 2), base=(16, 48), over=(0, 48), hidden=('top', 'bottom')),
}


# where each part bends: the share of each bone at a height (geo frame, rest pose), as Gold Experience's
def body_weights(p):
    y = p[1]
    t1, t2 = smooth(13.0, 16.2, y), smooth(17.0, 20.6, y)
    return {'hips': 1 - t1, 'torso': t1 * (1 - t2), 'chest': t1 * t2}


def arm_weights(side):
    def f(p):
        y = p[1]
        a, w = smooth(16.4, 19.6, y), smooth(13.7, 15.3, y)
        return {side + '_arm': a, side + '_forearm': (1 - a) * w, side + '_hand': (1 - a) * (1 - w)}
    return f


def leg_weights(side):
    def f(p):
        y = p[1]
        hp, k, a = smooth(10.4, 12.0, y), smooth(4.4, 7.6, y), smooth(1.2, 2.8, y)
        return {'hips': hp, side + '_leg': (1 - hp) * k, side + '_shin': (1 - hp) * (1 - k) * a, side + '_foot': (1 - hp) * (1 - k) * (1 - a)}
    return f


def head_weights(p):
    return {'head': 1.0}


WEIGHTS = {'head': head_weights, 'body': body_weights, 'right_arm': arm_weights('right'), 'left_arm': arm_weights('left'),
           'right_leg': leg_weights('right'), 'left_leg': leg_weights('left')}
BENDS = {'body': ((13.0, 16.2), (17.0, 20.6)), 'arm': ((16.4, 19.6), (13.7, 15.3)),
         'leg': ((10.4, 12.0), (4.4, 7.6), (1.2, 2.8))}
# the faces of a part another part lies against (the body's sides under the arms, the arms' and the legs' inner sides)
CONTACT = {'body': ('right', 'left'), 'right_arm': ('left',), 'left_arm': ('right',), 'right_leg': ('left',),
           'left_leg': ('right',)}


def classify(rgb):
    """What a pixel of the outer layer is: the eyes' pink (laid on the face: eye_pink), the cables' pale lilac (the
    cables are made of their own: cables), or armour (its baby blue, the rest)."""
    r, g, b = rgb
    if r - g > 50:
        return 'eye'
    if r - g >= 10 and b - g >= 5 and max(rgb) - min(rgb) < 60:
        return 'cable'
    return 'armour'


def under(part, face, col, row):
    """Whether a pixel of the outer layer lies under an ornament (raised half a unit, the ornament laid over it): the
    chin's heart, the helmet's studs, the shoulders' hearts, the belt and its heart, the knees' hearts."""
    if part == 'head':
        return (face == 'front' and row == 7 and col in (3, 4)) or (face in ('right', 'left') and row in (4, 5) and col in (3, 4))
    if part == 'body':
        return row == 10 or (face == 'front' and 9 <= row <= 11 and 2 <= col <= 5)
    if part.endswith('_arm'):
        outer = 'right' if part == 'right_arm' else 'left'
        return face == outer and row <= 3
    if part.endswith('_leg'):
        return face == 'front' and row in (3, 4) and col in (1, 2)
    return False


def thickness(part, face, col, row, rgb, hole, groove=False):
    """How far a pixel of the skin's outer layer stands out of its part (units, a multiple of STEP), as the armour the
    original wears: the helmet's rim round the top of the head and its brow over the eyes a unit, the guards over its
    cheeks and round its jaw three quarters (its top none: nothing stands on the head, the user's request; the head's top
    is the skin's own, flat); the oval plates on the chest a unit, on the back three quarters; the shoulder pads a unit,
    domed over the top a quarter more; the plates at the elbows, wrists, hips and knees three quarters; a step lower at a plate's edge (a hole beside it on one side: a strip a pixel
    wide, a band, stands its full thickness). Under an ornament and against another part, half a unit; the cables'
    lilac half a unit (the cables are made of their own); the eyes' pink none (it is laid on the face). A line the skin
    draws dark in the armour is carved into it (skin_body._grooves), and the legs stand apart: nothing raised on their
    inner sides, their plates' inner columns carved down."""
    kind = classify(rgb)
    if kind == 'eye':
        return 0
    if part.endswith('_leg') and face in CONTACT[part]:
        return 0
    if part == 'head' and face == 'top':
        return 0
    if kind == 'cable' or face in CONTACT.get(part, ()) or under(part, face, col, row):
        return .5
    w, h, d = BODY.size(part)
    if part == 'head':
        t = 1.0 if row <= 1 or (face == 'front' and row <= 3) else .75
    elif part == 'body':
        t = 1.0 if face == 'front' and 2 <= row <= 5 else .75
    elif part.endswith('_arm'):
        if face == 'top':
            t = 1.0 + STEP * min(col, row, w - 1 - col, d - 1 - row, 1)
        else:
            t = 1.0 if row <= 1 else .75
    else:
        t = .75 if row <= 7 else .5
    t = max(.5, t - (STEP if hole else 0))
    if groove or (part.endswith('_leg') and face in ('front', 'back') and col == _inner(part, face)):
        t = max(STEP, t - CARVE)
    return t


CARVE = .5      # how deep a groove is carved (units)


def _inner(part, face):
    """The column of a leg's front or back next to the other leg."""
    right = part == 'right_leg'
    return (3 if right else 0) if face == 'front' else (0 if right else 3)


BODY = Body(PARTS, WEIGHTS, BENDS, thickness)


def eye_pink(skin):
    """The skin with its eyes' pink (drawn on the outer layer of the face over the whites) laid on the face itself, as
    the game shows it: the pupils, pink as the manga colours them."""
    out = skin.copy()
    for r in range(8):
        for c in range(8):
            p = skin[8 + r, 40 + c]
            if p[3] > 0 and classify(tuple(int(x) for x in p[:3])) == 'eye':
                out[8 + r, 8 + c] = p
    return out


# ---------------------------------------------------------------- the ornaments' colours (the skin's own)
PALE, CYAN, MIST, STEEL, SLATE = (hexrgb(h) for h in ('e2ebd8', 'b6dedb', 'a2c0c6', '8391a6', '65657a'))
GLEAM, WHITE = tone(PALE, 1.07), hexrgb('fff4ff')
LILAC_HI, LILAC, LILAC_LOW = hexrgb('e8dce4'), hexrgb('d3c1ca'), hexrgb('ab9bb4')
LILAC_DEEP = tone(LILAC_LOW, .8)
GEO = (np.zeros(3), np.eye(3))


def face(origin, across, up, out):
    """A face's frame for a grid of blocks: its first axis across, its second up, its third out of the face."""
    return np.asarray(origin, dtype=np.float64), np.column_stack([across, up, out]).astype(np.float64)


def lattice(lo, hi):
    """A grid on the raised layer's lines (multiples of STEP) from under lo to over hi (geo frame)."""
    a, b = np.floor(np.asarray(lo) / STEP) - 1, np.ceil(np.asarray(hi) / STEP) + 1
    return [list(np.arange(a[i], b[i] + 1) * STEP) for i in range(3)]


def centres(grid):
    return [[(p + q) / 2 for p, q in zip(g[:-1], g[1:])] for g in grid]


def inside_body(c, keep):
    """Whether a point is in a part's box or a block of its raised layer (keep: the raised layer's middles, raised_points):
    where an ornament on the raised layer's grid lays none of its own."""
    for p in PARTS.values():
        if all(p['lo'][a] < c[a] < p['hi'][a] for a in range(3)):
            return True
    return tuple(int(round(v / STEP * 2)) for v in c) in keep


# ---------------------------------------------------------------- hearts
def _heart_f(x, y):
    return (x * x + y * y - 1) ** 3 - x * x * y ** 3


def _heart_extent():
    """The heart curve (x^2 + y^2 - 1)^3 = x^2 y^3: its widest x and its lowest and highest y."""
    xs = np.linspace(0, 1.3, 1301)
    ys = np.linspace(-1.2, 1.4, 2601)
    X, Y = np.meshgrid(xs, ys)
    inside = _heart_f(X, Y) <= 0
    return float(X[inside].max()), float(Y[inside].min()), float(Y[inside].max())


HEART_X, HEART_Y0, HEART_Y1 = _heart_extent()
NEIGHBOURS = ((1, 0), (-1, 0), (0, 1), (0, -1))


def heart(nc, nr, depth=3):
    """A heart of blocks a quarter of a unit, nc x nr (cells (column, row from the bottom, layer), its face out +z), its
    lobes up and its point down (the curve fitted to the grid): a steel rim round it a block high, a layer higher each
    block in from its edge up to depth, its crown pale; lit from above and its first columns, a white glint on its lit
    lobe's crown. Its first layer covers what is under it."""
    inside = set()
    for r in range(nr):                 # r 0 the top
        for c in range(nc):
            x = ((c + .5) / nc * 2 - 1) * HEART_X
            y = HEART_Y1 - (r + .5) / nr * (HEART_Y1 - HEART_Y0)
            if _heart_f(x, y) <= 0:
                inside.add((c, r))
    ring = {q: 0 for q in inside if any((q[0] + dc, q[1] + dr) not in inside for dc, dr in NEIGHBOURS)}
    front, d = list(ring), 0
    while front:
        d += 1
        nxt = []
        for c, r in front:
            for dc, dr in NEIGHBOURS:
                q = (c + dc, r + dr)
                if q in inside and q not in ring:
                    ring[q] = d
                    nxt.append(q)
        front = nxt
    cells, crown = {}, []
    for (c, r), d in ring.items():
        hgt = min(depth, d + 1)
        light = .6 * (c + .5) / nc + (r + .5) / nr       # small: its upper left (its first columns), lit
        if d == 0:
            top, side = (MIST if light < .55 else STEEL), SLATE
        elif hgt < depth:
            top, side = (CYAN if light < .7 else MIST), STEEL
        else:
            top, side = (GLEAM if light < .6 else PALE if light < .95 else CYAN), STEEL
            crown.append((light, c, r))
        j = nr - 1 - r
        for k in range(hgt + 1):
            cells[(c, j, k)] = {'*': side, '+z': top} if k == hgt else side
    if crown:
        _, c, r = min(crown)
        cells[(c, nr - 1 - r, depth)] = {'*': STEEL, '+z': WHITE}
    return cells


def lay_heart(mesh, atlas, nc, nr, frame, start, weights, layer=.16, depth=3, cover=COVER):
    """A heart nc x nr laid on a face (frame: face), its lower corner at start along the face's across and up, its first
    layer covering what is under it as far as cover, each layer over it layer thick."""
    grid = (steps(start[0], *[STEP] * nc), steps(start[1], *[STEP] * nr), steps(0, cover, *[layer] * depth))
    sculpture(mesh, atlas, heart(nc, nr, depth), grid, frame, weights, skip=('-z',))


def hearts(mesh, atlas):
    """The hearts the original wears ("between the top of its helm, chin, shoulders, upper abdomen, belt, and knees"; not
    on its helm here, the user's request): at the chin where the skin draws a pale piece under the mouth, on the upper
    belly under the chest's plates, at the belt's middle where the skin draws one (the buckle, standing out of the belt),
    on the outer side of either shoulder pad (its band and its point the skin draws) and on either knee (the skin's knee
    plates)."""
    lay_heart(mesh, atlas, 7, 6, face((0, 0, -4.0), (1, 0, 0), (0, 1, 0), (0, 0, -1)), (-.875, 23.55), head_weights,
              layer=.14)
    belly = face((0, 0, -2.0), (1, 0, 0), (0, 1, 0), (0, 0, -1))
    lay_heart(mesh, atlas, 10, 9, belly, (-1.25, 15.9), rigid(body_weights, (0, 17.0, -2.5)), layer=.15, cover=STEP)
    lay_heart(mesh, atlas, 17, 15, belly, (-2.125, 11.85), rigid(body_weights, (0, 13.5, -2.5)), layer=.18, depth=4,
              cover=COVER + .32)

    def build(side, m):
        pad = mirrored(face((-8.0, 0, 0), (0, 0, 1), (0, 1, 0), (-1, 0, 0)), m)
        lay_heart(mesh, atlas, 14, 13, pad, (-1.75, 20.55), rigid(arm_weights(side), m @ np.array([-8.5, 22.2, 0])),
                  layer=.17)
        knee = mirrored(face((-2.0, 0, -2.0), (1, 0, 0), (0, 1, 0), (0, 0, -1)), m)
        lay_heart(mesh, atlas, 12, 11, knee, (-1.5, 6.65), rigid(leg_weights(side), m @ np.array([-2.0, 8.3, -2.5])),
                  layer=.16)
    both_sides(build)


# ---------------------------------------------------------------- the studs at the helmet's sides
def studs(mesh, atlas):
    """A round stud on either side of the helmet where the skin draws a pale square (the head's sides' outer layer, rows
    4 and 5, columns 3 and 4: about (+-4, 27, 0)): a domed disc of blocks two units across, a steel rim round it, its
    crown pale, a glint at its upper front."""
    n, cen = 9, 4.0
    cells = {}
    for r in range(n):                  # r 0 the top
        for c in range(n):              # c 0 the front
            dx, dy = c - cen, r - cen
            rad = math.hypot(dx, dy)
            if rad > 4.55:
                continue
            lit = dx + dy < -1.0
            if rad > 3.4:
                hgt, top = 1, MIST if lit else STEEL
            elif rad > 1.9:
                hgt, top = 2, CYAN if lit else MIST
            else:
                hgt, top = 3, GLEAM if lit else PALE
            j = n - 1 - r
            for k in range(hgt + 1):
                cells[(k, j, c)] = {'+x': top, '*': STEEL} if k == hgt else SLATE
    cells[(3, n - 1 - 3, 3)] = {'+x': WHITE, '*': STEEL}
    # grid: out of the head's side (its first layer covering the raised pixels under it), up, front to back
    grid = (steps(0, COVER, .17, .17, .17), steps(25.875, *[STEP] * n), steps(-1.125, *[STEP] * n))
    frame = face((-4.0, 0, 0), (-1, 0, 0), (0, 1, 0), (0, 0, 1))
    both_sides(lambda side, m: sculpture(mesh, atlas, cells, grid, mirrored(frame, m), head_weights, skip=('-x',)))


# ---------------------------------------------------------------- the belt
def belt(mesh, atlas, skin):
    """The belt round the hips where the skin draws it (the body's row 10: y 13 to 14): a band with a lip standing further
    out along its top and its bottom (as Gold Experience's), each block the colour of the skin's pixel under it (its pink,
    where the buckle's heart stands, steel), its top lip lit and its bottom one shaded."""
    x0, x1, z0, z1 = -4.0, 4.0, -2.0, 2.0
    band, lip = COVER + .06, COVER + .26
    xs = [x0 - lip, x0 - band] + list(np.arange(x0, x1 + 1e-6, .5)) + [x1 + band, x1 + lip]
    zs = [z0 - lip, z0 - band] + list(np.arange(z0, z1 + 1e-6, .5)) + [z1 + band, z1 + lip]
    ys = [12.95, 13.2, 13.8, 14.05]
    reg = box_regions(16, 16, 8, 12, 4)
    nx, nz = len(xs) - 1, len(zs) - 1

    def px(side, c):
        u, v, cw, ch = reg[side]
        rgb = tuple(int(x) for x in skin[v + 10, u + min(cw - 1, max(0, c))][:3])
        return STEEL if rgb[0] - rgb[1] > 40 else rgb
    cells, solid = {}, set()
    for i in range(nx):
        for k in range(nz):
            ring = min(i, nx - 1 - i, k, nz - 1 - k)
            xm, zm = (xs[i] + xs[i + 1]) / 2, (zs[k] + zs[k + 1]) / 2
            for j in range(3):
                if ring >= 2:
                    solid.add((i, j, k))
                    continue
                if ring == 0 and j == 1:
                    continue
                if k <= 1:
                    rgb = px('front', int(math.floor(xm - x0)))
                elif k >= nz - 2:
                    rgb = px('back', int(math.floor(x1 - xm)))
                elif i <= 1:
                    rgb = px('right', int(math.floor(z1 - zm)))
                else:
                    rgb = px('left', int(math.floor(zm - z0)))
                cells[(i, j, k)] = tone(rgb, (.88, 1.0, 1.12)[j])
    sculpture(mesh, atlas, cells, (xs, ys, zs), GEO, body_weights, solid=solid, cuts=ys)


# ---------------------------------------------------------------- the cables
# each: where it runs (geo, the right side's; through these points, a smooth curve), its radius
CABLES = (
    ('inner', ((-1.5, 25.15, 4.05), (-1.5, 24.75, 4.95), (-1.5, 23.9, 5.25), (-1.5, 23.15, 4.55), (-1.5, 23.2, 3.3),
               (-1.5, 23.4, 2.2)), .5),
    ('outer', ((-3.4, 24.65, 4.05), (-3.55, 24.0, 4.85), (-3.6, 22.95, 4.75), (-3.55, 21.95, 3.75), (-3.45, 21.45, 2.75),
               (-3.4, 21.45, 2.15)), .42),
)
COLLAR = .3             # how long its steel collar is at either end (units)
# a block's colour by the way each face looks: its top lit, its underside shaded (a tube of blocks steps along its length:
# a colour for each block by its own place round the tube striped it)
TUBE_FACES = {'*': LILAC, '+y': LILAC_HI, '-y': LILAC_DEEP, '+z': LILAC_LOW}
COLLAR_FACES = {'*': STEEL, '+y': MIST, '-y': SLATE}


def _spline(points, samples=240):
    """A Catmull-Rom curve through the points: places along it and how far along (units)."""
    pts = [np.asarray(p, dtype=np.float64) for p in points]
    pts = [2 * pts[0] - pts[1]] + pts + [2 * pts[-1] - pts[-2]]
    out = []
    per = samples // (len(pts) - 3)
    for a in range(len(pts) - 3):
        p0, p1, p2, p3 = pts[a:a + 4]
        for i in range(per):
            t = i / per
            out.append(.5 * (2 * p1 + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t * t + (-p0 + 3 * p1 - 3 * p2 + p3) * t ** 3))
    out.append(pts[-2])
    P = np.array(out)
    return P, np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(P, axis=0), axis=1))])


def cable_weights(P, S):
    """A cable's weights at a point: from the head at its top to the chest at its foot, by how far along it the point is."""
    def f(p):
        s = float(S[int(np.argmin(((P - np.asarray(p)) ** 2).sum(1)))])
        t = smooth(.3, .75, s)
        return {'head': 1 - t, 'chest': t}
    return f


def cables(mesh, atlas):
    """The four cables where the skin draws them in its pale lilac (two from the back of the head down into the top of
    the back, two from the head's lower corners down to the back's upper corners): round tubes of blocks on the raised
    layer's grid (none laid in the head or the body, where they come out of), lilac, its top lit, a steel collar at either
    end; each blends from the head at its top to the chest at its foot, its upright faces cut at every block's
    height, so that it bends as the head turns."""
    keep = BODY.raised_points(('head', 'body'))
    for m in (np.eye(3), MIRROR):
        for _, points, radius in CABLES:
            P, A = _spline([m @ np.asarray(p, dtype=np.float64) for p in points])
            total = A[-1]
            grid = lattice(P.min(0) - radius, P.max(0) + radius)
            mids = centres(grid)
            cells = {}
            for i, cx in enumerate(mids[0]):
                for j, cy in enumerate(mids[1]):
                    for k, cz in enumerate(mids[2]):
                        c = np.array([cx, cy, cz])
                        d2 = ((P - c) ** 2).sum(1)
                        n = int(np.argmin(d2))
                        if d2[n] > radius * radius or inside_body(c, keep):
                            continue
                        collar = A[n] < COLLAR or A[n] > total - COLLAR
                        cells[(i, j, k)] = COLLAR_FACES if collar else TUBE_FACES
            sculpture(mesh, atlas, cells, grid, GEO, cable_weights(P, A / total), cuts=grid[1])


# ---------------------------------------------------------------- the spikes
def spike(mesh, atlas, foot, way, length, radius, weights, keep):
    """A short spike of blocks a quarter of a unit on the raised layer's grid standing out of foot along way: round,
    narrowing to its point (none of its blocks laid in the part or its raised layer, where it comes out of); silver
    lilac lit from above, lighter to its point, its point white."""
    a = np.asarray(way, dtype=np.float64)
    a /= np.linalg.norm(a)
    foot = np.asarray(foot, dtype=np.float64)
    tip = foot + length * a
    grid = lattice(np.minimum(foot, tip) - radius, np.maximum(foot, tip) + radius)
    mids = centres(grid)
    cells = {}
    for i, cx in enumerate(mids[0]):
        for j, cy in enumerate(mids[1]):
            for k, cz in enumerate(mids[2]):
                c = np.array([cx, cy, cz])
                along = float((c - foot) @ a)
                if along < -.35 or along > length:
                    continue
                off = c - foot - along * a
                rad = float(np.linalg.norm(off))
                reach = radius if along <= 0 else radius * (1 - along / length) ** .8
                if rad > max(reach, .18 if along < length - STEP / 2 else 0) or inside_body(c, keep):
                    continue
                share = max(0.0, along) / length
                if share > .8:
                    cells[(i, j, k)] = {'*': WHITE, '-y': LILAC_HI}
                elif share > .45:
                    cells[(i, j, k)] = {'*': LILAC_HI, '+y': WHITE, '-y': LILAC}
                else:
                    cells[(i, j, k)] = TUBE_FACES
    sculpture(mesh, atlas, cells, grid, GEO, weights)


def spikes(mesh, atlas):
    """Short spikes where the original has them: three along the top of either shoulder pad (leaning out), one out of
    the outer side of either ankle (leaning back)."""
    arms, legs = BODY.raised_points(('right_arm', 'left_arm')), BODY.raised_points(('right_leg', 'left_leg'))
    for side, m in (('right', np.eye(3)), ('left', MIRROR)):
        for z in (-1.2, 0.0, 1.2):
            foot = m @ np.array([-6.7, 25.0, z])
            spike(mesh, atlas, foot, m @ np.array([-.55, 1.0, z * .18]), 1.45, .48, rigid(arm_weights(side), foot), arms)
        foot = m @ np.array([-4.35, 2.3, .55])
        spike(mesh, atlas, foot, m @ np.array([-1.0, .22, .5]), 1.2, .42, rigid(leg_weights(side), foot), legs)


# ---------------------------------------------------------------- the skeleton
# (name, parent, pivot) in the geo frame: the bones the stances turn, at this body's joints (as Gold Experience's skin "픽셀")
SKELETON = [
    ('root', None, (0, 0, 0)),
    ('hips', 'root', (0, 13, 0)),
    ('torso', 'hips', (0, 15.6, 0)),
    ('chest', 'torso', (0, 19.0, 0)),
    ('neck', 'chest', (0, 24.0, 0)),
    ('head', 'neck', (0, 24.2, 0)),
    ('right_arm', 'chest', (-6, 22, 0)),
    ('right_forearm', 'right_arm', (-6, 18, 0)),
    ('right_hand', 'right_forearm', (-6, 14.5, 0)),
    ('left_arm', 'chest', (6, 22, 0)),
    ('left_forearm', 'left_arm', (6, 18, 0)),
    ('left_hand', 'left_forearm', (6, 14.5, 0)),
    ('right_leg', 'hips', (-2, 12, 0)),
    ('right_shin', 'right_leg', (-2, 6, 0)),
    ('right_foot', 'right_shin', (-2, 2, 0)),
    ('left_leg', 'hips', (2, 12, 0)),
    ('left_shin', 'left_leg', (2, 6, 0)),
    ('left_foot', 'left_shin', (2, 2, 0)),
]
BONES = [n for n, _, _ in SKELETON]

def build(skin):
    skin = eye_pink(skin)
    atlas = Atlas(skin, BODY.used())
    mesh = Mesh()
    raised = 0
    for part in PARTS:
        BODY.skin_box(mesh, part)
        raised += BODY.outer_layer(mesh, atlas, skin, part)
    studs(mesh, atlas)
    hearts(mesh, atlas)
    belt(mesh, atlas, skin)
    cables(mesh, atlas)
    spikes(mesh, atlas)
    return mesh, atlas, raised


def main():
    if SKIN is None:
        raise SystemExit(__doc__)
    skin = np.array(Image.open(SKIN).convert('RGBA'))
    if skin.shape[:2] != (64, 64):
        raise SystemExit('the skin must be 64x64')
    mesh, atlas, raised = build(skin)
    pos, quads = write_body(mesh, atlas, SKELETON, ROOT, NAME, bounds=(6, 5, (0, 2.0, 0)))
    print(summary(pos, quads, len(BONES), raised, atlas))


if __name__ == '__main__':
    main()
