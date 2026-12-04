"""Gold Experience's own body built from the skin the user sent (2.162.0, user request: "골익 모델을 바꿔야할듯 이걸로
하되 퀄리티를 엄청 올리자 기본 애니메이션이나 모션 같은 걸 엄청 부드럽게 모델 퀄리티도 엄청 높게"; asked and
answered: the original becomes this body and the box-built figure a skin, "틈 없이 매끈하게 휨". Then: "지금 너무
퀄리티가 올라가서 오히려 이상해 엑스차라나 죠타로 퀄리티 정도로만 만들어" and "그대신 퀄리티를 엄청나게 올려야함", its
face "스킨의 얼굴 그대로", its joints "지금처럼 틈 없이 휘기").

usage: python3 -I tools/stand/import_gold_experience.py SKIN.png [OUT]

SKIN is the 64x64 Minecraft skin the user sent (classic arms; its corners hold a maker's marks where no face is drawn,
which nothing here reads). This writes, under src/main/resources/assets/celestialfall or OUT:

  geo/entity/gold_experience.geo.json   its skeleton for GeckoLib: the bones the stances turn, set at this body's
                                        joints, no cubes (tools/stand/make_gold_experience.py writes the stances)
  stands/gold_experience_mesh.bin       its body: every vertex where it is at rest, its normal, its place on the texture
                                        and up to four bones with their weights (client/stand/GoldExperienceMesh)
  textures/entity/gold_experience.png   its texture: the skin as it is (a texel a pixel), and beside it the colours of
                                        its raised pixels and of its ornaments (a 2 x 2 block each)

As the bosses are made (X Chara, Kujo Jotaro: tools/boss/make_xchara.py), the skin is the body as it is: a Minecraft
player's proportions, a pixel a unit (32 units to the top of the head), each part a box painted with the skin's pixels,
nothing repainted. Each part is cut into rings along its length so that it bends: the waist, the elbows, the wrists, the
hips, the knees and the ankles blend from one bone to the next over a short span (the game skins it with dual
quaternions, client/stand/GoldExperienceMesh: a joint bends without a gap and without losing its thickness). The skin's
outer layer stands out of the body pixel by pixel: every pixel of it a block LAYER deep in its own colour (where two
faces' pixels meet at an edge of a part, the edge between them filled), so the helmet, the vest, the pads, the guards,
the bands and the hide's top stand out of it as the skin draws them. Over it, its ornaments, made as the bosses' outfits
are, of blocks half a unit across (two to the skin's pixel), each in a colour of the skin's: the ear discs on the helmet,
three feathers of a wing at either shoulder, the ladybirds on its chest and on the backs of its hands, the belt round its
hips and the silver rings hanging from it, the purple stones on its knees and its elbows, and the hide hanging behind
its hips, torn at its hem.

Coordinates: the geo.json is written as Bedrock writes a model (the right side at -x, the front towards -z, units of a
sixteenth of a block, soles at 0), the mesh as GeckoLib bakes it (x mirrored: the right side at +x, blocks).
"""
import json
import math
import struct
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
SKIN = Path(sys.argv[1]) if len(sys.argv) > 1 else None
ROOT = Path(sys.argv[2]) if len(sys.argv) > 2 else HERE.parents[1] / 'src/main/resources/assets/celestialfall'
ATLAS = 128            # the texture's side (texels): the skin at its top left, the colours of the blocks round it
LAYER = .5             # how far a pixel of the skin's outer layer stands out of the body (units)
COVER = .56            # how far an ornament laid over the raised pixels reaches before its own blocks start (units)

# ---------------------------------------------------------------- the skin


def box_regions(u, v, w, h, d):
    """Where each face of a box lies on a skin (Minecraft's box layout): (u, v, columns, rows)."""
    return {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h), 'front': (u + d, v + d, w, h),
            'left': (u + d + w, v + d, d, h), 'back': (u + 2 * d + w, v + d, w, h)}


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


def part_size(p):
    lo, hi = PARTS[p]['lo'], PARTS[p]['hi']
    return hi[0] - lo[0], hi[1] - lo[1], hi[2] - lo[2]


# ---------------------------------------------------------------- the texture
class Atlas:
    """The skin as it is at the top left; every colour a block takes, a 2 x 2 block of its own round it."""

    def __init__(self, skin):
        self.img = np.zeros((ATLAS, ATLAS, 4), np.uint8)
        self.img[:64, :64] = skin
        self.colours = {}
        self.free = [(x, y) for y in range(0, ATLAS, 2) for x in range(0, ATLAS, 2) if x >= 64 or y >= 64]

    def colour(self, rgb):
        """The texture's place (u, v) of a colour: the middle of its block."""
        key = tuple(int(round(max(0, min(255, c)))) for c in rgb[:3])
        if key not in self.colours:
            if len(self.colours) >= len(self.free):
                raise ValueError('the texture is full')
            x, y = self.free[len(self.colours)]
            self.img[y:y + 2, x:x + 2] = (*key, 255)
            self.colours[key] = ((x + 1) / ATLAS, (y + 1) / ATLAS)
        return self.colours[key]

    @staticmethod
    def skin(u, v):
        return u / ATLAS, v / ATLAS

    def rows_used(self):
        if not self.colours:
            return 64
        x, y = self.free[len(self.colours) - 1]
        return max(64, y + 2)


# ---------------------------------------------------------------- the body as triangles
class Mesh:
    def __init__(self):
        self.pos, self.nor, self.uv, self.w, self.tri = [], [], [], [], []

    def vert(self, p, n, uv, weights):
        self.pos.append(np.asarray(p, dtype=np.float64))
        n = np.asarray(n, dtype=np.float64)
        self.nor.append(n / np.linalg.norm(n))
        self.uv.append(tuple(uv))
        self.w.append(weights)
        return len(self.pos) - 1

    def face(self, a, b, c):
        """A triangle, turned to face the way its corners' normals do."""
        pa, pb, pc = self.pos[a], self.pos[b], self.pos[c]
        if np.cross(pb - pa, pc - pa) @ (self.nor[a] + self.nor[b] + self.nor[c]) < 0:
            b, c = c, b
        self.tri.append((a, b, c))

    def quad(self, a, b, c, d):
        self.face(a, b, c)
        self.face(a, c, d)


def rect(mesh, corners, normal, uvs, weights, cuts=()):
    """A flat four-cornered face: corners a, b (its upper edge) and c, d (its lower edge, under b and a), its normal, the
    texture's place of each corner and the weights at a point. Where its sides run up and down it is cut across at the
    heights in cuts (geo y) between its edges, each cut's points and places the edges' blended."""
    a, b, c, d = (np.asarray(p, dtype=np.float64) for p in corners)
    ua, ub, uc, ud = (np.asarray(t, dtype=np.float64) for t in uvs)
    top, bot = a[1], d[1]
    ts = [0.0]
    if abs(top - bot) > 1e-9:
        for y in sorted(cuts, reverse=True):
            t = (top - y) / (top - bot)
            if 1e-4 < t < 1 - 1e-4:
                ts.append(t)
    ts.append(1.0)
    rows = []
    for t in ts:
        p, q = a + (d - a) * t, b + (c - b) * t
        tp, tq = ua + (ud - ua) * t, ub + (uc - ub) * t
        rows.append((mesh.vert(p, normal, tp, weights(p)), mesh.vert(q, normal, tq, weights(q))))
    for (i, j), (k, l) in zip(rows[:-1], rows[1:]):
        mesh.quad(i, j, l, k)


def smooth(e0, e1, x):
    t = np.clip((x - e0) / (e1 - e0), 0, 1)
    return t * t * (3 - 2 * t)


# where each part bends: the share of each bone at a height (geo frame, rest pose)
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


def rigid(weights, at):
    """The weights at a point, the same for every vertex (a block that keeps its shape, carried as that point is)."""
    w = weights(np.asarray(at, dtype=np.float64))
    return lambda p: w


def fixed(bone):
    return lambda p: {bone: 1.0}


WEIGHTS = {'head': head_weights, 'body': body_weights, 'right_arm': arm_weights('right'), 'left_arm': arm_weights('left'),
           'right_leg': leg_weights('right'), 'left_leg': leg_weights('left')}


def joint_cuts(part):
    """The heights each part's sides are cut across at: every unit, and closer where it bends."""
    lo, hi = PARTS[part]['lo'], PARTS[part]['hi']
    cuts = set(float(y) for y in range(lo[1], hi[1] + 1))
    if part == 'body':
        cuts |= set(np.round(np.arange(12.6, 21.2, .4), 4).tolist())
    elif part.endswith('_arm'):
        cuts |= set(np.round(np.arange(16.2, 19.9, .4), 4).tolist()) | set(np.round(np.arange(13.6, 15.5, .3), 4).tolist())
    elif part.endswith('_leg'):
        cuts |= set(np.round(np.arange(10.2, 12.0, .3), 4).tolist()) | set(np.round(np.arange(4.2, 7.9, .4), 4).tolist()) \
            | set(np.round(np.arange(1.1, 3.0, .3), 4).tolist())
    return sorted(cuts)


# ---------------------------------------------------------------- the skin's base: a box a part
def skin_box(mesh, part):
    (x0, y0, z0), (x1, y1, z1) = PARTS[part]['lo'], PARTS[part]['hi']
    w, h, d = part_size(part)
    reg = box_regions(*PARTS[part]['base'], w, h, d)
    weights, cuts = WEIGHTS[part], joint_cuts(part)
    sk = Atlas.skin
    faces = {
        'front': ([(x0, y1, z0), (x1, y1, z0), (x1, y0, z0), (x0, y0, z0)], (0, 0, -1)),
        'left': ([(x1, y1, z0), (x1, y1, z1), (x1, y0, z1), (x1, y0, z0)], (1, 0, 0)),
        'back': ([(x1, y1, z1), (x0, y1, z1), (x0, y0, z1), (x1, y0, z1)], (0, 0, 1)),
        'right': ([(x0, y1, z1), (x0, y1, z0), (x0, y0, z0), (x0, y0, z1)], (-1, 0, 0)),
        # (the top's and the bottom's first column at the right side, their first row at the back: as the game lays a box)
        'top': ([(x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)], (0, 1, 0)),
        'bottom': ([(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)], (0, -1, 0)),
    }
    for f, (corners, n) in faces.items():
        u, v, cw, ch = reg[f]
        rect(mesh, corners, n, [sk(u, v), sk(u + cw, v), sk(u + cw, v + ch), sk(u, v + ch)], weights, cuts)


# ---------------------------------------------------------------- the skin's outer layer, a block a pixel
AXES = {'-x': (0, -1), '+x': (0, 1), '-y': (1, -1), '+y': (1, 1), '-z': (2, -1), '+z': (2, 1)}
FACE_OF = {'-x': 'right', '+x': 'left', '-y': 'bottom', '+y': 'top', '-z': 'front', '+z': 'back'}
SIDE_OF = {v: k for k, v in FACE_OF.items()}


def cell_face(mesh, lo, hi, direction, uv, weights, cuts=()):
    """One face of a block from lo to hi, the way direction faces, in one colour (its texture's place uv)."""
    (x0, y0, z0), (x1, y1, z1) = lo, hi
    axis, sign = AXES[direction]
    if axis == 0:
        x = x1 if sign > 0 else x0
        corners = [(x, y1, z0), (x, y1, z1), (x, y0, z1), (x, y0, z0)]
    elif axis == 2:
        z = z1 if sign > 0 else z0
        corners = [(x0, y1, z), (x1, y1, z), (x1, y0, z), (x0, y0, z)]
    else:
        y = y1 if sign > 0 else y0
        corners = [(x0, y, z0), (x1, y, z0), (x1, y, z1), (x0, y, z1)]
    n = [0, 0, 0]
    n[axis] = sign
    rect(mesh, corners, n, [uv] * 4, weights, cuts if axis != 1 else ())


def outer_layer(mesh, atlas, skin, part):
    """The skin's outer layer of a part, every pixel of it a block LAYER deep, standing out of its face: the cell
    (i, j, k) of a grid one cell wider than the part each way, its outermost cells LAYER thick. A face's cell is there
    when its pixel is; the edge cell between two faces when both of theirs are, a corner's when all three edges' are."""
    (x0, y0, z0), (x1, y1, z1) = PARTS[part]['lo'], PARTS[part]['hi']
    w, h, d = part_size(part)
    t = LAYER
    reg = box_regions(*PARTS[part]['over'], w, h, d)
    hidden = PARTS[part]['hidden']
    weights, cuts = WEIGHTS[part], joint_cuts(part)
    xs = [x0 - t] + [float(x) for x in range(x0, x1 + 1)] + [x1 + t]
    ys = [y0 - t] + [float(y) for y in range(y0, y1 + 1)] + [y1 + t]
    zs = [z0 - t] + [float(z) for z in range(z0, z1 + 1)] + [z1 + t]
    n = (w + 2, h + 2, d + 2)

    def pixel(face, c, r):
        if face in hidden:
            return None
        u, v, cw, ch = reg[face]
        p = skin[v + r, u + c]
        return tuple(int(x) for x in p[:3]) if p[3] > 0 else None

    def face_pixel(face, i, j, k):
        """A face cell's pixel (Minecraft's box layout: the front's first column at the right side, the back's at the
        left, the right side's at the back, the left side's at the front, every side's first row at the top, the top's
        and the bottom's first row at the back)."""
        return {'front': lambda: pixel('front', i - 1, h - j), 'back': lambda: pixel('back', w - i, h - j),
                'left': lambda: pixel('left', k - 1, h - j), 'right': lambda: pixel('right', d - k, h - j),
                'top': lambda: pixel('top', i - 1, d - k), 'bottom': lambda: pixel('bottom', i - 1, d - k)}[face]()

    def borders(c):
        """The faces a cell is on the outside of."""
        out = []
        for axis, (idx, size) in enumerate(zip(c, n)):
            if idx == 0:
                out.append(FACE_OF[('-x', '-y', '-z')[axis]])
            elif idx == size - 1:
                out.append(FACE_OF[('+x', '+y', '+z')[axis]])
        return out

    def inward(c, face):
        """The cell next to c on face, a step in from every other face c is on: the face cell of face nearest it."""
        axis, sign = AXES[SIDE_OF[face]]
        q = list(c)
        for a in range(3):
            if a == axis:
                continue
            if q[a] == 0:
                q[a] = 1
            elif q[a] == n[a] - 1:
                q[a] = n[a] - 2
        return tuple(q)

    cells = {}
    grid = [(i, j, k) for i in range(n[0]) for j in range(n[1]) for k in range(n[2])]
    for c in grid:
        b = borders(c)
        if len(b) == 1:
            p = face_pixel(b[0], *c)
            if p is not None:
                cells[c] = {b[0]: p}
    for c in grid:
        b = borders(c)
        if len(b) == 2 and all(inward(c, f) in cells for f in b):
            cells[c] = {f: cells[inward(c, f)][f] for f in b}
    for c in grid:
        b = borders(c)
        if len(b) == 3:
            edges = []
            for f in b:
                # the edge cell beside it along the face f's normal axis: a step in along that axis
                axis, _ = AXES[SIDE_OF[f]]
                q = list(c)
                q[axis] = 1 if q[axis] == 0 else n[axis] - 2
                edges.append(tuple(q))
            if all(e in cells for e in edges):
                cells[c] = {f: cells[inward(c, f)][f] for f in b}

    def solid(q):
        if any(v < 0 or v >= s for v, s in zip(q, n)):
            return False
        if all(0 < v < s - 1 for v, s in zip(q, n)):
            return True          # inside the part: its own box covers it
        return q in cells

    order = ('front', 'back', 'right', 'left', 'top', 'bottom')
    for c, colours in cells.items():
        lo = (xs[c[0]], ys[c[1]], zs[c[2]])
        hi = (xs[c[0] + 1], ys[c[1] + 1], zs[c[2] + 1])
        for direction, (axis, sign) in AXES.items():
            q = list(c)
            q[axis] += sign
            if solid(tuple(q)):
                continue
            face = FACE_OF[direction]
            rgb = colours.get(face) or next(colours[f] for f in order if f in colours)
            cell_face(mesh, lo, hi, direction, atlas.colour(rgb), weights, cuts)
    return len(cells)


# ---------------------------------------------------------------- the ornaments: blocks half a unit across
def hexrgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def tone(rgb, k):
    return tuple(max(0, min(255, round(c * k))) for c in rgb)


# the skin's own colours
GOLD_HI, GOLD_LIGHT, GOLD, GOLD_MID, GOLD_LOW = (hexrgb(h) for h in ('e3dfa1', 'cec68c', 'bcad76', 'ad945b', '9b7c46'))
CREAM = hexrgb('f8f8be')
ORANGE_HI, ORANGE, ORANGE_MID, ORANGE_LOW = (hexrgb(h) for h in ('d9a74e', 'cf953c', 'be8135', 'a76b30'))
BROWN, BROWN_LOW, BROWN_DEEP = (hexrgb(h) for h in ('995835', '874b2d', '6d3a2a'))
PURPLE_HI, PURPLE_LIGHT, PURPLE, PURPLE_MID, PURPLE_LOW, PURPLE_DUSK, PURPLE_DEEP = (
    hexrgb(h) for h in ('b887de', 'a579cc', '8d62b9', '7a4daf', '654990', '564187', '453381'))
SILVER_HI, SILVER_LIGHT, SILVER_PALE, SILVER, SILVER_GREY, SILVER_LOW, SILVER_DEEP = (
    hexrgb(h) for h in ('ffffff', 'e3e9ed', 'd6dfe6', 'c6cacc', 'c2cfd2', 'a9b1b7', 'a2adb2'))
DARK, DARKER = hexrgb('595243'), hexrgb('423f3b')
RED_LOW = hexrgb('5e3c36')


def sculpture(mesh, atlas, cells, grid, frame, weights, solid=(), skip=(), cuts=()):
    """Blocks on a grid of their own: cells {(i, j, k): colour or {direction: colour}}, the cell (i, j, k) from
    (grid[0][i], grid[1][j], grid[2][k]) to (grid[0][i+1], ...), its frame (origin, three axes as columns) taking a point
    of the grid's to the geo frame; every face of a block drawn that no block (nor a solid cell) is next to, but those
    facing a way in skip. A face facing up the grid is lit a little, facing down shaded."""
    origin, axes = frame
    origin = np.asarray(origin, dtype=np.float64)
    axes = np.asarray(axes, dtype=np.float64)

    def at(p):
        return origin + axes @ np.asarray(p, dtype=np.float64)
    for c, colour in cells.items():
        for direction, (axis, sign) in AXES.items():
            if direction in skip:
                continue
            q = list(c)
            q[axis] += sign
            if tuple(q) in cells or tuple(q) in solid:
                continue
            rgb = colour.get(direction, colour.get('*')) if isinstance(colour, dict) else colour
            rgb = tone(rgb, 1.06 if direction == '+y' else .84 if direction == '-y' else 1.0)
            i, j, k = c
            lo = (grid[0][i], grid[1][j], grid[2][k])
            hi = (grid[0][i + 1], grid[1][j + 1], grid[2][k + 1])
            # the face in the grid's frame, carried to the geo frame
            corners = [at(p) for p in _face_corners(lo, hi, direction)]
            n = np.zeros(3)
            n[axis] = sign
            normal = axes @ n
            rect(mesh, corners, normal, [atlas.colour(rgb)] * 4, weights, cuts)


def _face_corners(lo, hi, direction):
    (x0, y0, z0), (x1, y1, z1) = lo, hi
    axis, sign = AXES[direction]
    if axis == 0:
        x = x1 if sign > 0 else x0
        return [(x, y1, z0), (x, y1, z1), (x, y0, z1), (x, y0, z0)]
    if axis == 2:
        z = z1 if sign > 0 else z0
        return [(x0, y1, z), (x1, y1, z), (x1, y0, z), (x0, y0, z)]
    y = y1 if sign > 0 else y0
    return [(x0, y, z0), (x1, y, z0), (x1, y, z1), (x0, y, z1)]


MIRROR = np.diag([-1.0, 1.0, 1.0])


def both_sides(build):
    """An ornament on the right side (build(side, mirror) -> its blocks laid on the mesh), and its mirror on the left."""
    build('right', np.eye(3))
    build('left', MIRROR)


def mirrored(frame, m):
    origin, axes = frame
    return m @ np.asarray(origin, dtype=np.float64), m @ np.asarray(axes, dtype=np.float64)


def steps(start, *sizes):
    """A grid line from start through cells of the given sizes."""
    out = [float(start)]
    for s in sizes:
        out.append(out[-1] + s)
    return out


def ear_discs(mesh, atlas):
    """The discs on either side of the helmet where the skin draws an orange patch (its sides' rows 4 and 5, columns
    4 and 5: 2 x 2 pixels about (+-4, 27, -1)): a round plate three units across standing out of it, its rim dark, a
    boss on it (orange as the patch, lit from above and the front) with a dimple at its middle."""
    plate = ('.####.', '######', '######', '######', '######', '.####.')
    boss = ('.##.', '####', '####', '.##.')

    def build(side, m):
        cells = {}
        for r, row in enumerate(plate):            # r 0 the top
            for c, ch in enumerate(row):           # c 0 the front
                if ch != '#':
                    continue
                j, k = 5 - r, c
                rim = r in (0, 5) or c in (0, 5) or (r, c) in ((1, 0), (1, 5), (4, 0), (4, 5))
                lit = (r + c) <= 4
                face = ORANGE_LOW if rim else ORANGE_HI if lit else ORANGE
                cells[(0, j, k)] = {'+x': face, '*': ORANGE_LOW if rim else ORANGE_MID}
        for r, row in enumerate(boss):
            for c, ch in enumerate(row):
                if ch != '#':
                    continue
                j, k = 4 - r, c + 1
                mid = r in (1, 2) and c in (1, 2)
                lit = r + c <= 2
                face = BROWN if mid and (r, c) == (2, 2) else ORANGE_HI if lit else ORANGE if mid else ORANGE_MID
                if (r, c) == (1, 1):
                    face = GOLD_HI
                cells[(1, j, k)] = {'+x': face, '*': ORANGE_MID}
        # grid: out of the head's side (layers), up, front to back; the plate covering the raised pixels under it
        grid = (steps(0, COVER + .3, .3), steps(25.5, *[.5] * 6), steps(-2.5, *[.5] * 6))
        frame = (np.array([-4.0, 0, 0]), np.column_stack([(-1, 0, 0), (0, 1, 0), (0, 0, 1)]).astype(float))
        sculpture(mesh, atlas, cells, grid, mirrored(frame, m), head_weights, skip=('-x',))
    both_sides(build)


# the wing at a shoulder, seen from outside (rows from the top, columns from the front): its leading edge white, three
# feathers' tips stepping up and back, its root at the bottom front (W white, L pale, S silver, G grey, D shade)
WING = ('.....LW',
        '....WD.',
        '...WLSW',
        '..WLSD.',
        '.WLSSPW',
        'WLSSD..',
        'LSGD...',
        '.GD....')
WING_COLOURS = {'W': SILVER_HI, 'L': SILVER_LIGHT, 'P': SILVER_PALE, 'S': SILVER, 'G': SILVER_GREY, 'D': SILVER_LOW}


def wings(mesh, atlas):
    """The wing at either shoulder where the skin draws white on its outer side's top back (the sleeve's rows 0 to 3,
    columns 0 to 2): a silver wing three and a half units long and four high, two blocks thick, rising up and back from
    the top of the shoulder's back, flaring out as it goes."""
    flare, lean = math.radians(28), math.radians(12)
    across = np.array([-math.sin(flare), 0, math.cos(flare)])          # front to back, out as it goes
    up = np.array([0, math.cos(lean), math.sin(lean)])                  # up, leaning back
    up -= (up @ across) * across
    up /= np.linalg.norm(up)
    out = np.cross(across, up)
    if out[0] > 0:
        out = -out
    rows = len(WING)

    def build(side, m):
        cells = {}
        for r, row in enumerate(WING):
            for c, ch in enumerate(row):
                if ch == '.':
                    continue
                rgb = WING_COLOURS[ch]
                cells[(c, rows - 1 - r, 0)] = {'*': tone(rgb, .9), '+z': rgb}
                cells[(c, rows - 1 - r, 1)] = {'*': tone(rgb, .9), '-z': tone(rgb, .82)}
        grid = (steps(0, *[.5] * len(WING[0])), steps(0, *[.5] * rows), [-.42, 0, .42])
        frame = (np.array([-8.3, 22.1, -.7]), np.column_stack([across, up, out]))
        sculpture(mesh, atlas, cells, grid, mirrored(frame, m), fixed(side + '_wing'))
    both_sides(build)


def toe_caps(mesh, atlas):
    """The toes of the shoes, pointed as the skin's purple soles show them: a purple cap over the front of either foot,
    its point a block further out."""
    def build(side, m):
        cells = {}
        for c in range(4):
            for j in range(2):
                cells[(c, j, 0)] = {'*': PURPLE_LOW if j == 0 else PURPLE_MID, '+y': PURPLE}
        for c in (1, 2):
            cells[(c, 0, 1)] = {'*': PURPLE_DUSK, '+z': PURPLE_MID, '+y': PURPLE_LIGHT}
        grid = (steps(-3.5, *[.5] * 4), steps(0, .5, .5), steps(0, COVER, .4))
        frame = (np.array([0, 0, -2.0]), np.column_stack([(1, 0, 0), (0, 1, 0), (0, 0, -1)]).astype(float))
        sculpture(mesh, atlas, cells, grid, mirrored(frame, m), rigid(leg_weights(side), (-2.0, .5, -2.3)), skip=('-z',))
    both_sides(build)


def ladybird(head_down=False):
    """A ladybird of blocks on a 4 x 4 grid (rows from the bottom): its head two blocks at one end, its shell under a
    dome, a dark spot either side. Its cells on three layers: covering what is under it, its shell, its dome."""
    cells = {}
    hr, shell_rows, bottom = (0, (1, 2, 3), 3) if head_down else (3, (0, 1, 2), 0)
    for c in (1, 2):
        cells[(c, hr, 0)] = DARKER
        cells[(c, hr, 1)] = {'*': DARK, '-z': DARKER}
    for r in shell_rows:
        cols = (1, 2) if r == bottom else (0, 1, 2, 3)
        for c in cols:
            cells[(c, r, 0)] = PURPLE_DUSK
            top_row = r == (shell_rows[-1] if not head_down else shell_rows[0])
            if r == bottom:
                face = PURPLE_LOW if c == 1 else PURPLE_DUSK
            elif c in (0, 3):
                face = PURPLE_DEEP if not top_row else (PURPLE_LIGHT if c == 0 else PURPLE_MID)
            else:
                face = PURPLE
            cells[(c, r, 1)] = {'*': PURPLE_MID, '-z': face}
    mid = (1, 2)
    for r in mid:
        for c in (1, 2):
            upper = r == max(mid)
            cells[(c, r, 2)] = {'*': PURPLE, '-z': (PURPLE_HI if c == 1 else PURPLE_LIGHT) if upper else (PURPLE if c == 1 else PURPLE_MID)}
    return cells


def chest_ladybirds(mesh, atlas):
    """The ladybirds on the chest where the skin draws them (the jacket's rows 3 and 4, columns 0 and 1 and 6 and 7):
    two units across about (+-3, 20), their heads up."""
    cells = ladybird()

    def build(side, m):
        # the grid's -z its front: its third axis out of the chest
        grid = (steps(-4.0, *[.5] * 4), steps(19.0, *[.5] * 4), steps(0, COVER, .3, .22))
        frame = (np.array([0, 0, -2.0]), np.column_stack([(1, 0, 0), (0, 1, 0), (0, 0, -1)]).astype(float))
        flipped = {(i, j, k): _flip_z(v) for (i, j, k), v in cells.items()}
        sculpture(mesh, atlas, flipped, grid, mirrored(frame, m), rigid(body_weights, (-3.0, 20.0, -2.5)), skip=('-z',))
    both_sides(build)


def _flip_z(colour):
    """A colour of a ladybird's (whose '-z' face is its back, out of the body) on a grid whose third axis runs out of
    the body: its back faces +z there."""
    if isinstance(colour, dict):
        out = dict(colour)
        if '-z' in out:
            out['+z'] = out.pop('-z')
        return out
    return colour


def hand_ladybirds(mesh, atlas):
    """A ladybird on the back of either hand where the skin draws purple on the arm's outer side (the sleeve's row 10,
    columns 1 and 2: about (+-8, 13.5, 0)), its head towards the knuckles."""
    cells = {(i, j, k): _flip_z(v) for (i, j, k), v in ladybird(head_down=True).items()}

    def build(side, m):
        grid = (steps(-1.0, *[.5] * 4), steps(12.5, *[.5] * 4), steps(0, COVER, .3, .22))
        # the grid's first axis along the hand's side from front to back, its third out of it
        frame = (np.array([-8.0, 0, 0]), np.column_stack([(0, 0, 1), (0, 1, 0), (-1, 0, 0)]).astype(float))
        sculpture(mesh, atlas, cells, grid, mirrored(frame, m), rigid(arm_weights(side), (-8.5, 13.5, 0)), skip=('-z',))
    both_sides(build)


def belt(mesh, atlas, skin):
    """The belt round the hips where the skin draws it (the body's row 9: y 14 to 15), standing out of it: half a unit
    thick, each block the colour of the skin's pixel under it, its upper half lit, its lower half shaded."""
    x0, x1, z0, z1, out = -4.0, 4.0, -2.0, 2.0, COVER - .03
    xs = [x0 - out] + list(np.arange(x0, x1 + 1e-6, .5)) + [x1 + out]
    zs = [z0 - out] + list(np.arange(z0, z1 + 1e-6, .5)) + [z1 + out]
    ys = [13.97, 14.5, 15.03]
    reg = box_regions(16, 16, 8, 12, 4)
    nx, nz = len(xs) - 1, len(zs) - 1

    def px(face, c):
        u, v, cw, ch = reg[face]
        return tuple(int(x) for x in skin[v + 9, u + min(cw - 1, max(0, c))][:3])
    cells, solid = {}, set()
    for i in range(nx):
        for k in range(nz):
            ring = i in (0, nx - 1) or k in (0, nz - 1)
            for j in range(2):
                if not ring:
                    solid.add((i, j, k))
                    continue
                xm, zm = (xs[i] + xs[i + 1]) / 2, (zs[k] + zs[k + 1]) / 2
                if k == 0:
                    rgb = px('front', int(math.floor(xm - x0)))
                elif k == nz - 1:
                    rgb = px('back', int(math.floor(x1 - xm)))
                elif i == 0:
                    rgb = px('right', int(math.floor(z1 - zm)))
                else:
                    rgb = px('left', int(math.floor(zm - z0)))
                if max(rgb) - min(rgb) < 30:          # the silver loops the rings hang from
                    rgb = SILVER_GREY if j else SILVER_LOW
                cells[(i, j, k)] = tone(rgb, 1.08 if j else .9)
    sculpture(mesh, atlas, cells, (xs, ys, zs), (np.zeros(3), np.eye(3)), body_weights, solid=solid)


def rings(mesh, atlas):
    """The silver rings hanging from the belt's loops at the front (the skin draws them in the jacket's rows 9 to 11,
    columns 1, 2 and 5, 6): five blocks across, a hook at the top, lit from above on the left."""
    ring = ('..#..', '.###.', '#...#', '#...#', '#...#', '.###.')

    def build(side, m):
        cells = {}
        for r, row in enumerate(ring):        # r 0 the hook
            for c, ch in enumerate(row):
                if ch != '#':
                    continue
                j = 5 - r
                up = j >= 3
                rgb = SILVER if r == 0 else (SILVER_HI if up and c <= 2 else SILVER_LIGHT if up else SILVER_PALE if c <= 1 else SILVER_LOW)
                cells[(c, j, 0)] = {'*': SILVER_GREY, '+z': rgb}
        grid = (steps(-3.25, *[.5] * 5), steps(11.0, *[.5] * 6), steps(COVER, .38))
        frame = (np.array([0, 0, -2.0]), np.column_stack([(1, 0, 0), (0, 1, 0), (0, 0, -1)]).astype(float))
        sculpture(mesh, atlas, cells, grid, mirrored(frame, m), fixed(side + '_ring'))
    both_sides(build)


def knee_stones(mesh, atlas):
    """The purple stones on the knees where the skin draws a purple cross (the trousers' rows 3 to 5 about (+-2.5,
    7.5)): a rounded stone two units across in a dark setting, its crown lit."""
    base = ('.##.', '####', '####', '.##.')

    def build(side, m):
        cells = {}
        for r, row in enumerate(base):
            for c, ch in enumerate(row):
                if ch != '#':
                    continue
                j = 3 - r
                rim = r in (0, 3) or c in (0, 3)
                cells[(c, j, 0)] = PURPLE_DEEP
                cells[(c, j, 1)] = {'*': PURPLE_DUSK, '+z': (PURPLE_LIGHT if r + c <= 2 else PURPLE_LOW) if rim else PURPLE_MID}
        for r in (1, 2):
            for c in (1, 2):
                cells[(c, 3 - r, 2)] = {'*': PURPLE, '+z': PURPLE_HI if (r, c) == (1, 1) else PURPLE_LIGHT if r + c == 3 else PURPLE}
        grid = (steps(-3.5, *[.5] * 4), steps(6.5, *[.5] * 4), steps(0, COVER, .3, .2))
        frame = (np.array([0, 0, -2.0]), np.column_stack([(1, 0, 0), (0, 1, 0), (0, 0, -1)]).astype(float))
        sculpture(mesh, atlas, cells, grid, mirrored(frame, m), rigid(leg_weights(side), (-2.5, 7.5, -2.5)), skip=('-z',))
    both_sides(build)


def elbow_stones(mesh, atlas):
    """The purple stones at the backs of the elbows where the skin draws purple (the sleeve's back, row 6, columns 1
    and 2: about (+-6, 17.5, 2))."""
    def build(side, m):
        cells = {}
        for c in range(4):
            for j in range(2):
                cells[(c, j, 0)] = PURPLE_DEEP
        for c in (1, 2):
            for j in range(2):
                cells[(c, j, 1)] = {'*': PURPLE_MID, '+z': PURPLE_LIGHT if j == 1 and c == 1 else PURPLE if j == 1 else PURPLE_LOW}
        grid = (steps(-7.0, *[.5] * 4), steps(17.0, .5, .5), steps(0, COVER, .26))
        frame = (np.array([0, 0, 2.0]), np.eye(3))
        sculpture(mesh, atlas, cells, grid, mirrored(frame, m), rigid(arm_weights(side), (-6.0, 17.5, 2.5)), skip=('-z',))
    both_sides(build)


HEM = (11, 13, 12, 14, 15, 16, 16, 15, 14, 12, 13, 11)     # each column of the hide, blocks long


def hide_weights(p):
    t = smooth(8.9, 10.5, p[1])
    return {'hide_1': t, 'hide_1_1': 1 - t}


def hide(mesh, atlas):
    """The hide hanging behind the hips from under the belt (the skin draws its top in the jacket's back, rows 9 to
    11, columns 1 to 6): twelve blocks across and half a unit thick, its columns of different lengths, the middle
    longest, torn at the hem; an orange band at its top stitched under it, long folds, its hem darker."""
    cells = {}
    folds = {2: 1, 3: 1, 5: 1, 6: 1, 8: 1, 9: 1}
    for c, length in enumerate(HEM):
        for r in range(length):          # r 0 the top
            j = 18 - r
            if r == 0:
                rgb = ORANGE_MID
            elif r == 1:
                rgb = GOLD_HI if c % 2 == 0 else BROWN_LOW
            elif r >= length - 1:
                rgb = RED_LOW
            elif r >= length - 2:
                rgb = BROWN_DEEP
            else:
                rgb = BROWN if folds.get(c) and (r + c) % 3 else BROWN_LOW
                if c in (0, 11):
                    rgb = BROWN_DEEP
            cells[(c, j, 0)] = {'*': BROWN_DEEP, '+z': rgb, '-z': tone(rgb, .7), '+y': ORANGE_MID if r == 0 else BROWN_LOW}
    grid = (steps(-3.0, *[.5] * 12), steps(5.0, *[.5] * 19), [2.56, 3.0])
    sculpture(mesh, atlas, cells, grid, (np.zeros(3), np.eye(3)), hide_weights)


# ---------------------------------------------------------------- the skeleton
# (name, parent, pivot) in the geo frame: every bone the stances turn (the rig Gold Experience has had since 2.145.0,
# less its fingers), at this body's joints, and the ornaments' own: its wings at its shoulders, its rings at its belt and
# the hide behind its hips (which its motion stirs: client/stand/GoldExperienceMotion)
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
    ('right_wing', 'right_arm', (-8.4, 22.6, -.3)),
    ('left_wing', 'left_arm', (8.4, 22.6, -.3)),
    ('right_leg', 'hips', (-2, 12, 0)),
    ('right_shin', 'right_leg', (-2, 6, 0)),
    ('right_foot', 'right_shin', (-2, 2, 0)),
    ('left_leg', 'hips', (2, 12, 0)),
    ('left_shin', 'left_leg', (2, 6, 0)),
    ('left_foot', 'left_shin', (2, 2, 0)),
    ('right_ring', 'hips', (-2.0, 14.0, -2.75)),
    ('left_ring', 'hips', (2.0, 14.0, -2.75)),
    ('hide_1', 'hips', (0, 14.5, 2.78)),
    ('hide_1_1', 'hide_1', (0, 9.6, 2.78)),
]
BONES = [n for n, _, _ in SKELETON]


def build(skin):
    atlas = Atlas(skin)
    mesh = Mesh()
    raised = 0
    for part in PARTS:
        skin_box(mesh, part)
        raised += outer_layer(mesh, atlas, skin, part)
    ear_discs(mesh, atlas)
    wings(mesh, atlas)
    chest_ladybirds(mesh, atlas)
    hand_ladybirds(mesh, atlas)
    belt(mesh, atlas, skin)
    rings(mesh, atlas)
    knee_stones(mesh, atlas)
    elbow_stones(mesh, atlas)
    toe_caps(mesh, atlas)
    hide(mesh, atlas)
    return mesh, atlas, raised


# ---------------------------------------------------------------- the files
def mesh_arrays(mesh):
    """The body as arrays: positions and normals (geo frame), texture places, four bones and weights each, triangles."""
    pos, nor, uv = np.array(mesh.pos), np.array(mesh.nor), np.array(mesh.uv)
    bones = np.full((len(pos), 4), -1, np.int64)
    weights = np.zeros((len(pos), 4))
    for i, w in enumerate(mesh.w):
        top = sorted(((v, b) for b, v in w.items() if v > 1e-4), reverse=True)[:4]
        total = sum(v for v, _ in top)
        for k, (v, b) in enumerate(top):
            bones[i, k] = BONES.index(b)
            weights[i, k] = v / total
    return pos, nor, uv, bones, weights, np.array(mesh.tri, np.int64)


def write(mesh, atlas, raised, root):
    pos, nor, uv, bones, weights, tri = mesh_arrays(mesh)
    geo_bones = []
    for name, parent, pivot in SKELETON:
        entry = {'name': name, 'pivot': [round(float(v), 4) for v in pivot]}
        if parent:
            entry['parent'] = parent
        geo_bones.append(entry)
    geo = {'format_version': '1.12.0', 'minecraft:geometry': [{
        'description': {'identifier': 'geometry.botand.gold_experience', 'texture_width': ATLAS, 'texture_height': ATLAS,
                        'visible_bounds_width': 5, 'visible_bounds_height': 4, 'visible_bounds_offset': [0, 1.5, 0]},
        'bones': geo_bones}]}
    for d in ('geo/entity', 'textures/entity', 'stands'):
        (root / d).mkdir(parents=True, exist_ok=True)
    (root / 'geo/entity/gold_experience.geo.json').write_text(json.dumps(geo, indent=1))
    Image.fromarray(atlas.img, 'RGBA').save(root / 'textures/entity/gold_experience.png', optimize=True)
    out = bytearray(b'GEM1')
    out += struct.pack('>i', len(BONES))
    for n in BONES:
        b = n.encode('ascii')
        out += struct.pack('>H', len(b)) + b
    out += struct.pack('>i', len(pos))
    for i in range(len(pos)):
        x, y, z = pos[i]
        nx, ny, nz = nor[i]
        # GeckoLib's baked model: x the right way round (the right side at +x), blocks
        out += struct.pack('>8f', -x / 16, y / 16, z / 16, -nx, ny, nz, uv[i, 0], uv[i, 1])
        out += struct.pack('>4B', *[int(b) if b >= 0 else 255 for b in bones[i]])
        out += struct.pack('>4f', *weights[i])
    out += struct.pack('>i', len(tri))
    for a, b, c in tri:
        # mirrored, each triangle's corners go round the other way to face outwards still
        out += struct.pack('>3i', int(a), int(c), int(b))
    (root / 'stands/gold_experience_mesh.bin').write_bytes(bytes(out))
    lo, hi = pos.min(0), pos.max(0)
    print(f'{len(pos)} vertices, {len(tri)} triangles, {len(BONES)} bones, {raised} raised pixels, {len(atlas.colours)} colours '
          f'(texture {ATLAS}x{ATLAS}, used to row {atlas.rows_used()}); {hi[1]:.2f} units tall, {hi[0] - lo[0]:.2f} across, '
          f'{hi[2] - lo[2]:.2f} deep, from {lo[1]:.2f}')


def main():
    if SKIN is None:
        raise SystemExit(__doc__)
    skin = np.array(Image.open(SKIN).convert('RGBA'))
    if skin.shape[:2] != (64, 64):
        raise SystemExit('the skin must be 64x64')
    mesh, atlas, raised = build(skin)
    write(mesh, atlas, raised, ROOT)


if __name__ == '__main__':
    main()
