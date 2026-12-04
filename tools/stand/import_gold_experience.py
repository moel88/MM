"""Gold Experience's own body built from the skin the user sent (2.162.0, user request: "골익 모델을 바꿔야할듯 이걸로
하되 퀄리티를 엄청 올리자 기본 애니메이션이나 모션 같은 걸 엄청 부드럽게 모델 퀄리티도 엄청 높게"; asked and
answered: the original becomes this body and the box-built figure a skin, "틈 없이 매끈하게 휨". Then: "지금 너무
퀄리티가 올라가서 오히려 이상해 엑스차라나 죠타로 퀄리티 정도로만 만들어" and "그대신 퀄리티를 엄청나게 올려야함", its
face "스킨의 얼굴 그대로", its joints "지금처럼 틈 없이 휘기"). (2.163.0, user request: "모델링을 더 고퀄리티로 만들고
싶은데"; asked and answered: "장식을 더 세밀하게" and "갑옷처럼 두께감", a draft first.)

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
quaternions, client/stand/GoldExperienceMesh: a joint bends without a gap and without losing its thickness). (2.163.0)
The skin's outer layer stands out of the body as armour, of blocks a quarter of a unit across: every pixel of it a
column as deep as its part's armour is there (the helmet a dome highest at its crown, the shoulder pads thickest, the
vest and its chest plate, the guards, the trousers' plates; a step lower at a plate's edge, a band a pixel wide standing
its full height; half a unit under an ornament and against another part), the edges and the corners where its faces
meet rounded. Over it, its ornaments, of blocks a quarter of a unit across, each in a colour of the skin's: the ear
discs on the helmet (a rim, a groove, a ring, a boss), a wing at either shoulder (a volute at its foot, three feathers
rising up and back from it), the ladybirds on its chest and on the backs of its hands, the belt round its hips with its
lips and the silver rings hanging from it, the purple stones on its knees and its elbows, the toes of its shoes, and
the hide hanging behind its hips, folded and torn at its hem. Faces lying flat in one colour are drawn as one.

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
COVER = .56            # how far an ornament laid over the raised pixels reaches before its own blocks start (units)
STEP = .25             # (2.163.0) the grid of the raised armour and of the ornaments: a quarter of a skin's pixel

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


# where each part bends (geo y): the spans its weights blend over (body_weights, arm_weights, leg_weights)
BENDS = {'body': ((13.0, 16.2), (17.0, 20.6)), 'arm': ((16.4, 19.6), (13.7, 15.3)),
         'leg': ((10.4, 12.0), (4.4, 7.6), (1.2, 2.8))}


def joint_cuts(part):
    """The heights each part's upright faces are cut across at: every unit, and where it bends every line of the raised
    layer's grid (STEP) from a step below the span to a step above it, so that faces meeting along an upright edge there
    share all its points (2.163.0: a raised face may run across many of the grid's rows)."""
    lo, hi = PARTS[part]['lo'], PARTS[part]['hi']
    cuts = set(float(y) for y in range(lo[1], hi[1] + 1))
    kind = 'body' if part == 'body' else 'arm' if part.endswith('_arm') else 'leg' if part.endswith('_leg') else None
    for e0, e1 in BENDS.get(kind, ()):
        cuts |= {e0, e1}
        y = math.floor(e0 / STEP) * STEP - STEP
        while y <= e1 + STEP + 1e-9:
            cuts.add(round(y, 4))
            y += STEP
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


def classify(rgb):
    """What a pixel of the outer layer is: silver (the wings' and the rings' white), purple (the ladybirds and the stones)
    or armour (the rest)."""
    if max(rgb) - min(rgb) < 30 and min(rgb) > 150:
        return 'silver'
    if rgb[2] - rgb[1] > 25:
        return 'purple'
    return 'armour'


# the faces of a part another part lies against (the body's sides under the arms, the arms' and the legs' inner sides)
CONTACT = {'body': ('right', 'left'), 'right_arm': ('left',), 'left_arm': ('right',), 'right_leg': ('left',),
           'left_leg': ('right',)}


def thickness(part, face, col, row, rgb, hole):
    """(2.163.0) How far a pixel of the skin's outer layer stands out of its part (units, a multiple of STEP), as armour:
    the helmet a dome, highest at its crown; the shoulder pads thickest; the vest and its chest plate, the guards and the
    trousers' plates; a step lower at a plate's edge (a hole beside it on one side; a strip a pixel wide, a band or a
    rib, stands its full thickness). Under an ornament (the
    purple and the silver it is laid on, the ear's patch, the belt and below it) and against another part, half a unit."""
    if classify(rgb) != 'armour' or face in CONTACT.get(part, ()):
        return .5
    w, h, d = part_size(part)
    if part == 'head':
        if face == 'top':
            t = .75 + STEP * min(col, row, w - 1 - col, d - 1 - row, 2)
        elif row >= 4:
            return .5
        else:
            t = 1.0 if row <= 1 else .75
    elif part == 'body':
        if face != 'top' and row >= 9:
            return .5
        t = 1.0 if face == 'front' and 5 <= row <= 7 else .75
    elif part.endswith('_arm'):
        t = 1.0 if face == 'top' or row <= 3 else .75 if 7 <= row <= 9 else .5
    else:
        t = .75 if row <= 9 else .5
    return max(.5, t - (STEP if hole else 0))


def outer_layer(mesh, atlas, skin, part):
    """(2.163.0) The skin's outer layer of a part as armour: every pixel of it a column of blocks a quarter of a unit
    across standing out of its face as far as its thickness, the edges and the corners where faces meet rounded (a block
    beyond some of the part's faces is there when each of their pixels it lies over is, and the sum of the squares of its
    distance out over each such pixel's thickness is at most one). Its faces merged where they lie flat in one colour."""
    (x0, y0, z0), (x1, y1, z1) = PARTS[part]['lo'], PARTS[part]['hi']
    w, h, d = part_size(part)
    reg = box_regions(*PARTS[part]['over'], w, h, d)
    hidden = PARTS[part]['hidden']
    sizes = {'front': (w, h), 'back': (w, h), 'left': (d, h), 'right': (d, h), 'top': (w, d), 'bottom': (w, d)}

    def pixel(face, c, r):
        if face in hidden:
            return None
        u, v, cw, ch = reg[face]
        p = skin[v + r, u + c]
        return tuple(int(x) for x in p[:3]) if p[3] > 0 else None
    pix = {f: [[pixel(f, c, r) for c in range(cw)] for r in range(ch)] for f, (cw, ch) in sizes.items()}
    thick = {}
    for f, rows in pix.items():
        cw, ch = sizes[f]
        thick[f] = [[0.0] * cw for _ in range(ch)]
        for r in range(ch):
            for c in range(cw):
                if rows[r][c] is None:
                    continue
                def gone(dc, dr):
                    return 0 <= c + dc < cw and 0 <= r + dr < ch and rows[r + dr][c + dc] is None
                # a plate's edge (a hole on one side of it, the plate on the other) is bevelled; a strip a pixel wide
                # (holes on both sides: a band, a rib) stands its full thickness
                hole = gone(1, 0) != gone(-1, 0) or gone(0, 1) != gone(0, -1)
                thick[f][r][c] = thickness(part, f, c, r, rows[r][c], hole)
    tmax = max(t for f in thick for row in thick[f] for t in row)

    def lines(a0, a1):
        return [a0 - tmax + STEP * i for i in range(int(round((a1 - a0 + 2 * tmax) / STEP)) + 1)]
    grid = (lines(x0, x1), lines(y0, y1), lines(z0, z1))
    lo3, hi3 = (x0, y0, z0), (x1, y1, z1)

    def where(face, p):
        """The pixel of a face a point lies over (Minecraft's box layout, as the skin's base: see skin_box)."""
        cx = min(w - 1, max(0, int(math.floor(p[0] - x0))))
        cy = min(h - 1, max(0, int(math.floor(p[1] - y0))))
        cz = min(d - 1, max(0, int(math.floor(p[2] - z0))))
        return {'front': (cx, h - 1 - cy), 'back': (w - 1 - cx, h - 1 - cy), 'left': (cz, h - 1 - cy),
                'right': (d - 1 - cz, h - 1 - cy), 'top': (cx, d - 1 - cz), 'bottom': (cx, d - 1 - cz)}[face]

    cells, solid = {}, set()
    centres = [[(a + b) / 2 for a, b in zip(g[:-1], g[1:])] for g in grid]
    for i, cx in enumerate(centres[0]):
        for j, cy in enumerate(centres[1]):
            for k, cz in enumerate(centres[2]):
                p = (cx, cy, cz)
                total, colours, ok, out = 0.0, {}, True, False
                for a in range(3):
                    if p[a] < lo3[a]:
                        side, dist = '-' + 'xyz'[a], lo3[a] - p[a]
                    elif p[a] > hi3[a]:
                        side, dist = '+' + 'xyz'[a], p[a] - hi3[a]
                    else:
                        continue
                    out = True
                    face = FACE_OF[side]
                    c, r = where(face, p)
                    rgb = pix[face][r][c]
                    if rgb is None:
                        ok = False
                        break
                    total += (dist / thick[face][r][c]) ** 2
                    colours[side] = rgb
                if not out:
                    solid.add((i, j, k))
                elif ok and total <= 1 + 1e-9:
                    colours['*'] = next(colours[s] for s in ('-z', '+z', '-x', '+x', '+y', '-y') if s in colours)
                    cells[(i, j, k)] = colours
    sculpture(mesh, atlas, cells, grid, (np.zeros(3), np.eye(3)), WEIGHTS[part], solid=solid, cuts=joint_cuts(part),
              shade=False)
    return len(cells)


# ---------------------------------------------------------------- the ornaments: blocks a quarter of a unit across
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


def sculpture(mesh, atlas, cells, grid, frame, weights, solid=(), skip=(), cuts=(), shade=True):
    """Blocks on a grid of their own: cells {(i, j, k): colour or {direction: colour, '*': colour}}, the cell (i, j, k)
    from (grid[0][i], grid[1][j], grid[2][k]) to (grid[0][i+1], ...), its frame (origin, three axes as columns) taking a
    point of the grid's to the geo frame; every face of a block drawn that no block (nor a solid cell) is next to, but
    those facing a way in skip. A face facing up the grid is lit a little, facing down shaded (if shade). (2.163.0) The
    faces of one colour lying flat together are drawn as one, each grown into the largest rectangle it can (along the
    grid's first free axis, then its second), cut across at the heights in cuts where it stands upright."""
    origin, axes = frame
    origin = np.asarray(origin, dtype=np.float64)
    axes = np.asarray(axes, dtype=np.float64)
    geo = np.allclose(origin, 0) and np.allclose(axes, np.eye(3))
    groups = {}
    for c, colour in cells.items():
        for direction, (axis, sign) in AXES.items():
            if direction in skip:
                continue
            q = list(c)
            q[axis] += sign
            q = tuple(q)
            if q in cells or q in solid:
                continue
            rgb = colour.get(direction, colour.get('*')) if isinstance(colour, dict) else colour
            if shade:
                rgb = tone(rgb, 1.06 if direction == '+y' else .84 if direction == '-y' else 1.0)
            u, v = (a for a in range(3) if a != axis)
            groups.setdefault((direction, c[axis] + (1 if sign > 0 else 0), tuple(rgb)), set()).add((c[u], c[v]))
    for (direction, plane, rgb), faces in groups.items():
        axis, sign = AXES[direction]
        u, v = (a for a in range(3) if a != axis)
        n = np.zeros(3)
        n[axis] = sign
        normal = axes @ n
        uv = atlas.colour(rgb)
        for u0, v0, u1, v1 in _halves(faces, grid if u == 0 and geo else None):
            lo, hi = [0.0] * 3, [0.0] * 3
            lo[axis] = hi[axis] = grid[axis][plane]
            lo[u], hi[u] = grid[u][u0], grid[u][u1 + 1]
            lo[v], hi[v] = grid[v][v0], grid[v][v1 + 1]
            corners = [origin + axes @ np.asarray(p, dtype=np.float64) for p in _face_corners(lo, hi, direction)]
            rect(mesh, corners, normal, [uv] * 4, weights, cuts)


def _halves(faces, grid):
    """The faces merged (_merged), on a grid in the geo frame (grid given) each side of the middle (x = 0) apart and grown
    outwards from it, so that the left side is merged as the mirror of the right is."""
    if grid is None:
        return _merged(faces)
    xs = grid[0]
    right = {(u, v) for u, v in faces if xs[u] + xs[u + 1] < 0}
    left = set(faces) - right
    out = list(_merged(left))
    out += [(-u1, v0, -u0, v1) for u0, v0, u1, v1 in _merged({(-u, v) for u, v in right})]
    return out


def _merged(faces):
    """The faces at cells (u, v) of a plane grown into rectangles (u0, v0, u1, v1): along u, then along v."""
    left = set(faces)
    out = []
    for u, v in sorted(faces, key=lambda f: (f[1], f[0])):
        if (u, v) not in left:
            continue
        u1 = u
        while (u1 + 1, v) in left:
            u1 += 1
        v1 = v
        while all((x, v1 + 1) in left for x in range(u, u1 + 1)):
            v1 += 1
        for x in range(u, u1 + 1):
            for y in range(v, v1 + 1):
                left.discard((x, y))
        out.append((u, v, u1, v1))
    return out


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
    """(2.163.0) The discs on either side of the helmet where the skin draws an orange patch (its sides' rows 4 and 5,
    columns 4 and 5: 2 x 2 pixels about (+-4, 27, -1)): three units across, of blocks a quarter of a unit: a dark rim, a
    groove, a raised ring lit from above and the front, a domed boss with a glint and a dimple at its middle."""
    n, cen = 12, 5.5

    def build(side, m):
        cells = {}
        for r in range(n):              # r 0 the top
            for c in range(n):          # c 0 the front
                dx, dy = c - cen, r - cen
                rad = math.hypot(dx, dy)
                if rad > 6.05:
                    continue
                lit = dx + dy < -1.2
                if rad > 4.9:
                    hgt, top = 1, ORANGE_MID if lit else ORANGE_LOW
                elif rad > 4.0:
                    hgt, top = 1, BROWN
                elif rad > 2.6:
                    hgt, top = 2, ORANGE_HI if lit else ORANGE
                elif rad > .95:
                    hgt, top = 3, GOLD_HI if lit and rad < 2.0 else ORANGE_HI if lit else ORANGE_MID
                else:
                    hgt, top = 2, BROWN_LOW
                j = n - 1 - r
                for layer in range(hgt + 1):
                    cells[(layer, j, c)] = {'+x': top, '*': tone(top, .82)} if layer == hgt else {'*': ORANGE_LOW}
        # grid: out of the head's side (its first layer covering the raised pixels under it), up, front to back
        grid = (steps(0, COVER + .25, *[STEP] * 3), steps(25.5, *[STEP] * n), steps(-2.5, *[STEP] * n))
        frame = (np.array([-4.0, 0, 0]), np.column_stack([(-1, 0, 0), (0, 1, 0), (0, 0, 1)]).astype(float))
        sculpture(mesh, atlas, cells, grid, mirrored(frame, m), head_weights, skip=('-x',))
    both_sides(build)


# (2.163.0) the wing as the anime's sheets, Araki's colour art and the figures draw it: one silver plate at the outer top
# of either shoulder pad, a spiral (volute) at its front foot, and three feathers rising side by side from the volute's
# top and sweeping back, each shorter than the one before it and lying over the next, so that the wing's back edge
# steps three times to its sharp tip. All in quarter units, about the volute's middle (a back, u up).
VOLUTE = 5.3            # the volute's radius
VOLUTE_LINE = (45, 4.85, 2.4, 500, .55)   # its line: where it starts (degrees, 0 back, 90 up), how far out, how far in
                                          # each turn, how far round it goes, half its width
# each feather, front (the wing's leading edge) first: its spine (a quadratic curve from its root on the volute to its
# point), its half width and where along its spine it starts to narrow to its point
FEATHERS = ((((-3.2, 2.0), (-3.4, 15.5), (13.5, 22.5)), 2.6, .55),
            (((-.4, 3.0), (.2, 13.5), (12.2, 16.8)), 2.2, .5),
            (((2.6, 2.0), (3.8, 10.0), (11.0, 11.0)), 2.1, .45))
FEATHER_TOP = (5, 4, 3)                                 # the layer each feather's face stands at
FEATHER_FACES = ((SILVER_HI, SILVER_LIGHT), (SILVER_LIGHT, SILVER), (SILVER, SILVER_LOW))  # white before, grey behind
WING_ROOT = (-9.45, 22.45, -.45)                        # the volute's middle (geo, the right side's)
WING_LINE = hexrgb('8c969c')                            # the volute's groove, drawn dark
WING_GRID = (-7, 25, -7, 32)                            # the grid's first a and how many, its first u and how many


def _spine(points, steps_=400):
    (x0, y0), (x1, y1), (x2, y2) = points
    out = []
    for i in range(steps_ + 1):
        t = i / steps_
        a = (1 - t) ** 2 * x0 + 2 * (1 - t) * t * x1 + t * t * x2
        u = (1 - t) ** 2 * y0 + 2 * (1 - t) * t * y1 + t * t * y2
        da = 2 * (1 - t) * (x1 - x0) + 2 * t * (x2 - x1)
        du = 2 * (1 - t) * (y1 - y0) + 2 * t * (y2 - y1)
        n = math.hypot(da, du)
        out.append((t, a, u, da / n, du / n))
    return out


_SPINES = [_spine(points) for points, _, _ in FEATHERS]


def _in_feather(index, a, u):
    """How far behind its spine (towards the back, < 0 in front) a point of a feather is and its half width there, or
    None outside it: round at its root, its width narrowing to its point (a little full, as a feather's)."""
    spine = _SPINES[index]
    _, half, narrow = FEATHERS[index]
    best = min(spine, key=lambda q: (q[1] - a) ** 2 + (q[2] - u) ** 2)
    t, sa, su, da, du = best
    along = (a - sa) * da + (u - su) * du
    if t >= 1 and along > 0:
        return None
    behind = (a - sa) * du - (u - su) * da
    if t <= 0 and along < 0:
        return (behind, half) if math.hypot(a - sa, u - su) <= half else None
    width = half if t <= narrow else half * (1 - (t - narrow) / (1 - narrow)) ** .8
    return (behind, width) if abs(behind) <= width else None


def wing_cells():
    """(2.163.0) The wing (cells (a from the grid's back, u up, layer out of it), WING_GRID): the volute, a white disc,
    its rim rounded off, a dark line coiling into it from the top of its back (over the top, down the front, under, up
    the back) to a domed boss at its middle; and the three feathers, the front one over the middle one over the back one, each a
    layer lower, the front one white and each behind it greyer (as the anime shades them), grey along the back of each,
    a dark line where it lies over the next."""
    a0, na, u0, nu = WING_GRID
    cells = {}
    for c in range(na):
        for j in range(nu):
            a, u = a0 + c + .5, u0 + j + .5
            r = math.hypot(a, u)
            top = None
            if r <= VOLUTE:
                start, out, pitch, turn, half = VOLUTE_LINE
                delta = (math.degrees(math.atan2(u, a)) - start) % 360    # round from the line's start, over the top first
                line = any(abs(r - (out - pitch * (delta + 360 * n) / 360)) <= half
                           for n in range(2) if delta + 360 * n <= turn)
                lit = u - .6 * a > -1.0
                if r <= 1.1:
                    top, face = 6, SILVER_HI if u + .4 * a > -.3 else SILVER_LIGHT
                elif line:
                    top, face = 3, WING_LINE
                elif r > VOLUTE - .8:
                    top, face = 4, SILVER_LIGHT if lit else SILVER
                else:
                    top, face = 5, SILVER_HI if lit else SILVER_LIGHT
            else:
                for index in range(3):
                    hit = _in_feather(index, a, u)
                    if hit is None:
                        continue
                    behind, width = hit
                    top = FEATHER_TOP[index]
                    front, back = FEATHER_FACES[index]
                    if behind > width - .9 and index < 2 and _in_feather(index + 1, a, u) is not None:
                        face = SILVER_DEEP                         # the line where it lies over the next feather
                    else:
                        face = front if behind < .25 * width else back
                    break
            if top is None:
                continue
            for k in range(top + 1):
                cells[(c, j, k)] = {'*': tone(face, .72), '+z': face, '-z': tone(face, .8)}
    return cells


def wings(mesh, atlas):
    """(2.163.0) The wing at either shoulder (where the skin draws white on the sleeve's outer side's top): its volute
    on the shoulder pad's outer side towards the front, the wing rising up and back from it, flaring out as it goes."""
    flare, lean = math.radians(28), math.radians(12)
    across = np.array([-math.sin(flare), 0, math.cos(flare)])          # front to back, out as it goes
    up = np.array([0, math.cos(lean), math.sin(lean)])                  # up, leaning back
    up -= (up @ across) * across
    up /= np.linalg.norm(up)
    out = np.cross(across, up)
    if out[0] > 0:
        out = -out
    cells = wing_cells()
    a0, na, u0, nu = WING_GRID

    def build(side, m):
        grid = (steps(a0 * STEP, *[STEP] * na), steps(u0 * STEP, *[STEP] * nu), steps(-.42, *[.14] * 7))
        frame = (np.array(WING_ROOT), np.column_stack([across, up, out]))
        sculpture(mesh, atlas, cells, grid, mirrored(frame, m), fixed(side + '_wing'))
    both_sides(build)


def toe_caps(mesh, atlas):
    """(2.163.0) The toes of the shoes, pointed as the skin's purple soles show them: a purple cap over the front of
    either foot, of blocks a quarter of a unit, its point rounding out in three steps."""
    def build(side, m):
        cells = {}
        nc = 8
        for c in range(nc):
            for j in range(4):
                cells[(c, j, 0)] = {'*': PURPLE_LOW if j == 0 else PURPLE_MID, '+y': PURPLE}
        for k, (c0, c1, rows) in enumerate(((1, 6, 3), (2, 5, 2), (3, 4, 1)), start=1):
            for c in range(c0, c1 + 1):
                for j in range(rows):
                    cells[(c, j, k)] = {'*': PURPLE_DUSK, '+z': PURPLE_LIGHT if k == 3 else PURPLE_MID,
                                        '+y': PURPLE_LIGHT if j == rows - 1 else PURPLE}
        grid = (steps(-3.5, *[STEP] * nc), steps(0, *[STEP] * 4), steps(0, COVER, .14, .14, .14))
        frame = (np.array([0, 0, -2.0]), np.column_stack([(1, 0, 0), (0, 1, 0), (0, 0, -1)]).astype(float))
        sculpture(mesh, atlas, cells, grid, mirrored(frame, m), rigid(leg_weights(side), (-2.0, .5, -2.3)), skip=('-z',))
    both_sides(build)


def ladybird(n=9, head_down=False):
    """(2.163.0) A ladybird of blocks a quarter of a unit on an n x n grid (cells (column, row from the bottom, layer)):
    its head at one end; its shell a dome below it, split down its middle, a dark spot either side, lit from the upper
    left. Its first layer covers what is under it; its face out of the body faces +z."""
    cells = {}
    mid = (n - 1) / 2
    lit_cell = None
    for r in range(n):                      # r 0 the top
        rr = n - 1 - r if head_down else r  # rows from its head
        j = n - 1 - r
        for c in range(n):
            dx = c - mid
            if rr <= 1:
                if abs(dx) <= (1.0 if rr == 0 else 2.0):
                    cells[(c, j, 0)] = DARKER
                    cells[(c, j, 1)] = {'*': DARK, '+z': DARK if rr == 1 else DARKER}
                continue
            ey = (rr - (n + 1) / 2) / ((n - 2) / 2)
            ex = dx / (n / 2)
            e = ex * ex + ey * ey
            if e > 1.02:
                continue
            hgt = 3 if e < .35 else 2 if e < .75 else 1
            if abs(dx) < .5 and rr >= 3:
                top = PURPLE_DEEP
            elif abs(abs(dx) - 2) < .5 and rr in (5, 6):
                top = DARKER
            elif dx < 0 and rr < (n + 1) / 2:
                top = PURPLE_LIGHT
                if hgt == 3 and (lit_cell is None or (dx, rr) < lit_cell[:2]):
                    lit_cell = (dx, rr, c, j)
            else:
                top = PURPLE if hgt >= 2 else PURPLE_MID
            for k in range(hgt + 1):
                cells[(c, j, k)] = {'*': PURPLE_DUSK, '+z': top} if k == hgt else PURPLE_DUSK
    if lit_cell:
        _, _, c, j = lit_cell
        cells[(c, j, 3)] = {'*': PURPLE_DUSK, '+z': PURPLE_HI}
    return cells


def chest_ladybirds(mesh, atlas):
    """The ladybirds on the chest where the skin draws them (the jacket's rows 3 and 4, columns 0 and 1 and 6 and 7):
    about (+-3, 20), their heads up."""
    cells = ladybird()

    def build(side, m):
        # the grid's third axis out of the chest
        grid = (steps(-4.125, *[STEP] * 9), steps(18.875, *[STEP] * 9), steps(0, COVER, .2, .2, .18))
        frame = (np.array([0, 0, -2.0]), np.column_stack([(1, 0, 0), (0, 1, 0), (0, 0, -1)]).astype(float))
        sculpture(mesh, atlas, cells, grid, mirrored(frame, m), rigid(body_weights, (-3.0, 20.0, -2.5)), skip=('-z',))
    both_sides(build)


def hand_ladybirds(mesh, atlas):
    """A ladybird on the back of either hand where the skin draws purple on the arm's outer side (the sleeve's row 10,
    columns 1 and 2: about (+-8, 13.5, 0)), its head towards the knuckles."""
    cells = ladybird(head_down=True)

    def build(side, m):
        grid = (steps(-1.125, *[STEP] * 9), steps(12.375, *[STEP] * 9), steps(0, COVER, .16, .16, .14))
        # the grid's first axis along the hand's side from front to back, its third out of it
        frame = (np.array([-8.0, 0, 0]), np.column_stack([(0, 0, 1), (0, 1, 0), (-1, 0, 0)]).astype(float))
        sculpture(mesh, atlas, cells, grid, mirrored(frame, m), rigid(arm_weights(side), (-8.5, 13.5, 0)), skip=('-z',))
    both_sides(build)


def belt(mesh, atlas, skin):
    """(2.163.0) The belt round the hips where the skin draws it (the body's row 9: y 14 to 15): a band with a lip
    standing further out along its top and its bottom, each block the colour of the skin's pixel under it, its top lip
    lit and its bottom one shaded; the silver loops the rings hang from, silver."""
    x0, x1, z0, z1 = -4.0, 4.0, -2.0, 2.0
    band, lip = COVER + .06, COVER + .26
    xs = [x0 - lip, x0 - band] + list(np.arange(x0, x1 + 1e-6, .5)) + [x1 + band, x1 + lip]
    zs = [z0 - lip, z0 - band] + list(np.arange(z0, z1 + 1e-6, .5)) + [z1 + band, z1 + lip]
    ys = [13.95, 14.2, 14.8, 15.05]
    reg = box_regions(16, 16, 8, 12, 4)
    nx, nz = len(xs) - 1, len(zs) - 1

    def px(face, c):
        u, v, cw, ch = reg[face]
        return tuple(int(x) for x in skin[v + 9, u + min(cw - 1, max(0, c))][:3])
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
                if max(rgb) - min(rgb) < 30:          # the silver loops the rings hang from
                    rgb = SILVER_GREY if j else SILVER_LOW
                cells[(i, j, k)] = tone(rgb, (.88, 1.0, 1.12)[j])
    sculpture(mesh, atlas, cells, (xs, ys, zs), (np.zeros(3), np.eye(3)), body_weights, solid=solid, cuts=ys)


def rings(mesh, atlas):
    """(2.163.0) The silver rings hanging from the belt's loops at the front (the skin draws them in the jacket's rows 9
    to 11, columns 1, 2 and 5, 6): round, of blocks a quarter of a unit, two thick, a hook at the top, lit from above on
    the left, its inner edge grey."""
    nc, nr = 10, 12
    cx, cy = 4.5, 7.0
    cells = {}
    for r in range(nr):            # r 0 the hook's top
        for c in range(nc):
            j = nr - 1 - r
            rgb = None
            if r <= 2 and 4 <= c <= 5:
                rgb = SILVER if r else SILVER_LIGHT
            else:
                dx, dy = c - cx, r - cy
                rad = math.hypot(dx, dy)
                if 2.35 <= rad <= 4.45:
                    if rad < 2.9:
                        rgb = SILVER_GREY
                    elif dy < -1 and dx < .5:
                        rgb = SILVER_HI
                    elif dy < 0:
                        rgb = SILVER_LIGHT
                    elif dx < 0:
                        rgb = SILVER_PALE
                    else:
                        rgb = SILVER_LOW
            if rgb is None:
                continue
            for k in (0, 1):
                cells[(c, j, k)] = {'*': SILVER_GREY, '+z': rgb, '-z': tone(rgb, .8)}

    def build(side, m):
        grid = (steps(-3.25, *[STEP] * nc), steps(11.0, *[STEP] * nr), steps(COVER, .19, .19))
        frame = (np.array([0, 0, -2.0]), np.column_stack([(1, 0, 0), (0, 1, 0), (0, 0, -1)]).astype(float))
        sculpture(mesh, atlas, cells, grid, mirrored(frame, m), fixed(side + '_ring'))
    both_sides(build)


def gem(nc, nr):
    """(2.163.0) A stone of blocks a quarter of a unit, nc x nr (cells (column, row from the bottom, layer), its face out
    +z): a dark setting round it, the stone stepping up to its crown, its facets lit from the upper left, a glint on its
    crown."""
    cells = {}
    cx, cy, rx, ry = (nc - 1) / 2, (nr - 1) / 2, nc / 2, nr / 2
    crown = []
    for r in range(nr):            # r 0 the top
        for c in range(nc):
            dx, dy = (c - cx) / rx, (r - cy) / ry
            e = math.hypot(dx, dy)
            if e > 1.04:
                continue
            j = nr - 1 - r
            if e > .78:
                hgt, top = 1, PURPLE_DUSK if dx + dy < 0 else PURPLE_DEEP
            else:
                hgt = 2 if e > .52 else 3 if e > .26 else 4
                if hgt == 4:
                    top = PURPLE_HI
                    crown.append((dx + dy, c, j, hgt))
                elif dx + dy < -.15:
                    top = PURPLE_LIGHT
                elif dx + dy > .15:
                    top = PURPLE_LOW
                else:
                    top = PURPLE if dx < 0 else PURPLE_MID
            for k in range(hgt + 1):
                cells[(c, j, k)] = {'*': PURPLE_DUSK if k else PURPLE_DEEP, '+z': top} if k == hgt else PURPLE_DEEP
    if crown:
        _, c, j, hgt = min(crown)
        cells[(c, j, hgt)] = {'*': PURPLE_DUSK, '+z': SILVER_HI}
    return cells


def knee_stones(mesh, atlas):
    """The purple stones on the knees where the skin draws a purple cross (the trousers' rows 3 to 5 about (+-2.5,
    7.5)): two units across."""
    cells = gem(8, 8)

    def build(side, m):
        grid = (steps(-3.5, *[STEP] * 8), steps(6.5, *[STEP] * 8), steps(0, COVER, .13, .13, .13, .13))
        frame = (np.array([0, 0, -2.0]), np.column_stack([(1, 0, 0), (0, 1, 0), (0, 0, -1)]).astype(float))
        sculpture(mesh, atlas, cells, grid, mirrored(frame, m), rigid(leg_weights(side), (-2.5, 7.5, -2.5)), skip=('-z',))
    both_sides(build)


def elbow_stones(mesh, atlas):
    """The purple stones at the backs of the elbows where the skin draws purple (the sleeve's back, row 6, columns 1
    and 2: about (+-6, 17.5, 2)): two units across, one high."""
    cells = gem(8, 4)

    def build(side, m):
        grid = (steps(-7.0, *[STEP] * 8), steps(17.0, *[STEP] * 4), steps(0, COVER, .1, .1, .1, .1))
        frame = (np.array([0, 0, 2.0]), np.eye(3))
        sculpture(mesh, atlas, cells, grid, mirrored(frame, m), rigid(arm_weights(side), (-6.0, 17.5, 2.5)), skip=('-z',))
    both_sides(build)


HEM = (11, 13, 12, 14, 15, 16, 16, 15, 14, 12, 13, 11)     # each pair of the hide's columns, half units long
_TEAR = (0, 1, -1, 2, 0, -1, 1, 0, 2, -1, 0, 1)
TEARS = _TEAR + _TEAR[::-1]       # torn the same on both sides


def hide_weights(p):
    t = smooth(8.9, 10.5, p[1])
    return {'hide_1': t, 'hide_1_1': 1 - t}


def hide(mesh, atlas):
    """(2.163.0) The hide hanging behind the hips from under the belt (the skin draws its top in the jacket's back, rows
    9 to 11, columns 1 to 6): of blocks a quarter of a unit, twenty-four columns of different lengths, the middle
    longest, torn at the hem; an orange band at its top stitched under it, long folds standing out of it, its hem
    darker."""
    nc, nr = 24, 38
    cells = {}
    for c in range(nc):
        length = min(nr, HEM[c // 2] * 2 + TEARS[c])
        fold = c % 4 in (1, 2) and 1 < c < nc - 2
        for r in range(length):          # r 0 the top
            j = nr - 1 - r
            if r < 2:
                rgb = ORANGE_HI if r == 0 else ORANGE_MID
            elif r < 4:
                rgb = GOLD_HI if r == 2 and min(c, nc - 1 - c) % 2 == 0 else BROWN_LOW
            elif r >= length - 2:
                rgb = RED_LOW
            elif r >= length - 4:
                rgb = BROWN_DEEP
            elif c in (0, 1, nc - 2, nc - 1):
                rgb = BROWN_DEEP
            else:
                rgb = BROWN if fold else BROWN_LOW
            cells[(c, j, 0)] = {'*': BROWN_DEEP, '+z': rgb, '-z': tone(rgb, .7), '+y': ORANGE_MID if r == 0 else BROWN_LOW}
            if fold and 4 <= r < length - 3:
                cells[(c, j, 1)] = {'*': BROWN_LOW, '+z': tone(rgb, 1.08), '+y': BROWN}
    grid = (steps(-3.0, *[STEP] * nc), steps(5.0, *[STEP] * nr), [2.56, 3.0, 3.14])
    cuts = sorted({8.9, 10.5} | {y for y in grid[1] if 8.6 <= y <= 10.8})
    sculpture(mesh, atlas, cells, grid, (np.zeros(3), np.eye(3)), hide_weights, cuts=cuts)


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
    ('right_wing', 'right_arm', WING_ROOT),
    ('left_wing', 'left_arm', (-WING_ROOT[0], WING_ROOT[1], WING_ROOT[2])),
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
    print(f'{len(pos)} vertices, {len(tri)} triangles, {len(BONES)} bones, {raised} raised blocks, {len(atlas.colours)} colours '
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
