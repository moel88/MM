"""A stand's body built from a Minecraft skin, shared by the stands built so: Gold Experience's own look (2.162.0,
tools/stand/import_gold_experience_pixel.py) and Star Platinum's skin "픽셀" (2.164.0, tools/stand/import_star_platinum_pixel.py).

As the bosses are made, the skin is the body as it is: a Minecraft player's proportions, a pixel a unit (32 units to the
top of the head), each part a box painted with the skin's pixels, nothing repainted (Body.skin_box). Each part is cut
into rings along its length so that it bends: the waist, the elbows, the wrists, the hips, the knees and the ankles
blend from one bone to the next over a short span (the game skins it with dual quaternions,
client/stand/GoldExperienceMesh: a joint bends without a gap and without losing its thickness). The skin's outer layer
stands out of the body (Body.outer_layer): every pixel of it a column of blocks a quarter of a unit across, as deep as
the stand's own rule says, the edges and the corners where its faces meet rounded. Ornaments are blocks a quarter of a
unit across on grids of their own (sculpture), each in a colour of the skin's; faces lying flat in one colour are drawn
as one. A part that sways (a lock of hair, a scarf's end, a hanging cloth) is blocks in groups, each group carried by
its own bone (sculpture_groups): a face is drawn wherever the next block is not of its group, so that pieces moving
apart never open a hole.

Coordinates: the geo.json is written as Bedrock writes a model (the right side at -x, the front towards -z, units of a
sixteenth of a block, soles at 0), the mesh as GeckoLib bakes it (x mirrored: the right side at +x, blocks).
"""
import json
import math
import struct

import numpy as np
from PIL import Image

ATLAS = 128            # the texture's side (texels): the skin at its top left, the colours of the blocks round it
COVER = .56            # how far an ornament laid over the raised pixels reaches before its own blocks start (units)
STEP = .25             # the grid of the raised layer and of the ornaments: a quarter of a skin's pixel


def box_regions(u, v, w, h, d):
    """Where each face of a box lies on a skin (Minecraft's box layout): (u, v, columns, rows)."""
    return {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h), 'front': (u + d, v + d, w, h),
            'left': (u + d + w, v + d, d, h), 'back': (u + 2 * d + w, v + d, w, h)}


# ---------------------------------------------------------------- the texture
class Atlas:
    """The skin at the top left, its places no part uses left out (used: a mask of the skin's 64 x 64, Body.used; 2.165.0,
    user request: "골익 저거 다른 제작자 표시 없애고 만들어": a skin often carries its maker's mark or palette there, which no
    face shows); every colour a block takes, a 2 x 2 block of its own round it."""

    def __init__(self, skin, used=None):
        self.img = np.zeros((ATLAS, ATLAS, 4), np.uint8)
        self.img[:64, :64] = skin if used is None else np.where(used[..., None], skin, 0)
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

    def reserve(self, x, y, image):
        """Lays an image (RGBA, its side a multiple of two) on the texture at (x, y), out of the blocks' way: a face painted
        finer than the skin (Body.skin_box's paint). Before any block's colour is placed."""
        if self.colours:
            raise ValueError('reserve before any colour is placed')
        h, w = image.shape[:2]
        self.img[y:y + h, x:x + w] = image
        self.free = [(fx, fy) for fx, fy in self.free if not (x <= fx < x + w and y <= fy < y + h)]

    def rows_used(self):
        if not self.colours:
            return 64
        x, y = self.free[len(self.colours) - 1]
        return max(64, y + 2)


# ---------------------------------------------------------------- the body as triangles
class Mesh:
    """The body as it is built: its faces (rects: each a four-cornered face, shaded and split when it is written,
    tools/stand/skin_ao.py), the solids its blocks fill (solids: what shades them), and once baked its vertices and
    quads, each vertex's shade."""

    def __init__(self):
        self.pos, self.nor, self.uv, self.w, self.shade, self.quads = [], [], [], [], [], []
        self.rects, self.solids = [], []

    def vert(self, p, n, uv, weights, shade=1.0):
        self.pos.append(np.asarray(p, dtype=np.float64))
        n = np.asarray(n, dtype=np.float64)
        self.nor.append(n / np.linalg.norm(n))
        self.uv.append(tuple(uv))
        self.w.append(weights)
        self.shade.append(shade)
        return len(self.pos) - 1

    def quad4(self, a, b, c, d):
        """A quad, its corners turned to go round the way its normal faces."""
        pa, pb, pc = self.pos[a], self.pos[b], self.pos[c]
        if np.cross(pb - pa, pc - pa) @ (self.nor[a] + self.nor[b] + self.nor[c]) < 0:
            a, b, c, d = a, d, c, b
        self.quads.append((a, b, c, d))

    def solid_box(self, lo, hi, weights):
        self.solids.append({'kind': 'box', 'lo': lo, 'hi': hi, 'weights': weights, 'bounds': (np.asarray(lo), np.asarray(hi))})

    def solid_cells(self, frame, grid, cells, weights):
        origin, axes = (np.asarray(x, dtype=np.float64) for x in frame)
        keys = list(cells)
        if not keys:
            return
        c = np.array(keys)
        corners = []
        for a in range(3):
            g = np.asarray(grid[a], dtype=np.float64)
            corners.append((g[c[:, a]].min(), g[c[:, a] + 1].max()))
        box = np.array([[corners[0][i], corners[1][j], corners[2][k]] for i in (0, 1) for j in (0, 1) for k in (0, 1)])
        world = origin + box @ axes.T
        self.solids.append({'kind': 'cells', 'origin': origin, 'axes': axes, 'grid': grid, 'cells': keys, 'weights': weights,
                            'bounds': (world.min(0), world.max(0))})

    def baked(self, skeleton):
        if not self.quads:
            from skin_ao import bake
            bake(self, skeleton)
        return self


def rect(mesh, corners, normal, uvs, weights, cuts=(), ao=True):
    """A flat four-cornered face: corners a, b (its upper edge) and c, d (its lower edge, under b and a), its normal, the
    texture's place of each corner and the weights at a point. Where its sides run up and down it keeps rows at the
    heights in cuts (geo y) between its edges, each cut's points and places the edges' blended. Kept on the mesh until it
    is written (skin_ao.bake shades it and splits it where its shade needs; ao=False: unshaded, its rows alone)."""
    mesh.rects.append({'corners': [np.asarray(p, dtype=np.float64) for p in corners], 'normal': np.asarray(normal, dtype=np.float64),
                       'uvs': [tuple(float(x) for x in t) for t in uvs], 'weights': weights, 'cuts': tuple(cuts), 'ao': ao})


def smooth(e0, e1, x):
    t = np.clip((x - e0) / (e1 - e0), 0, 1)
    return t * t * (3 - 2 * t)


def rigid(weights, at):
    """The weights at a point, the same for every vertex (a block that keeps its shape, carried as that point is)."""
    w = weights(np.asarray(at, dtype=np.float64))
    return lambda p: w


def fixed(bone):
    return lambda p: {bone: 1.0}


AXES = {'-x': (0, -1), '+x': (0, 1), '-y': (1, -1), '+y': (1, 1), '-z': (2, -1), '+z': (2, 1)}
FACE_OF = {'-x': 'right', '+x': 'left', '-y': 'bottom', '+y': 'top', '-z': 'front', '+z': 'back'}
SIDE_OF = {v: k for k, v in FACE_OF.items()}


# ---------------------------------------------------------------- the parts: a box each, and its raised layer
class Body:
    """A skin's body: its parts (each a box from lo to hi in the geo frame, where its base and its outer layer lie on the
    skin, and the outer layer's faces seen nowhere: inside another part or under the soles), how each part is carried by
    the bones (weights: a function of a point), where each kind of part bends (bends: the spans of geo y its weights blend
    over: 'body', 'arm', 'leg') and how far a pixel of the outer layer stands out (thickness(part, face, column, row,
    colour, hole, groove): units, a multiple of STEP; hole: a plate's edge beside it; groove: a line the skin draws
    dark there, _grooves)."""

    def __init__(self, parts, weights, bends, thickness):
        self.parts, self.weights, self.bends, self.thickness = parts, weights, bends, thickness
        self.raised = {}        # each part's raised layer once built: (cells, grid)

    def size(self, part):
        lo, hi = self.parts[part]['lo'], self.parts[part]['hi']
        return hi[0] - lo[0], hi[1] - lo[1], hi[2] - lo[2]

    def used(self):
        """(2.165.0) The skin's places (64 x 64) the parts' boxes use, base and outer layer: the rest is no face's."""
        mask = np.zeros((64, 64), bool)
        for part, p in self.parts.items():
            w, h, d = self.size(part)
            for layer in ('base', 'over'):
                for u, v, cw, ch in box_regions(*p[layer], w, h, d).values():
                    mask[v:v + ch, u:u + cw] = True
        return mask

    @staticmethod
    def kind(part):
        return 'body' if part == 'body' else 'arm' if part.endswith('_arm') else 'leg' if part.endswith('_leg') else None

    def joint_cuts(self, part):
        """The heights each part's upright faces are cut across at: every unit, and where it bends every line of the raised
        layer's grid (STEP) from a step below the span to a step above it, so that faces meeting along an upright edge there
        share all its points (a raised face may run across many of the grid's rows)."""
        lo, hi = self.parts[part]['lo'], self.parts[part]['hi']
        cuts = set(float(y) for y in range(lo[1], hi[1] + 1))
        for e0, e1 in self.bends.get(self.kind(part), ()):
            cuts |= {e0, e1}
            y = math.floor(e0 / STEP) * STEP - STEP
            while y <= e1 + STEP + 1e-9:
                cuts.add(round(y, 4))
                y += STEP
        return sorted(cuts)

    def skin_box(self, mesh, part, paint=None):
        """The skin's base of a part: a box, each face painted with its pixels as the game lays a box; a face in paint
        ({face: (u, v, texels a pixel)}) painted from that place on the texture instead (Atlas.reserve: finer than the
        skin)."""
        (x0, y0, z0), (x1, y1, z1) = self.parts[part]['lo'], self.parts[part]['hi']
        w, h, d = self.size(part)
        reg = box_regions(*self.parts[part]['base'], w, h, d)
        weights, cuts = self.weights[part], self.joint_cuts(part)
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
            k = 1
            if paint and f in paint:
                u, v, k = paint[f]
            rect(mesh, corners, n, [sk(u, v), sk(u + cw * k, v), sk(u + cw * k, v + ch * k), sk(u, v + ch * k)], weights, cuts)
        mesh.solid_box((x0, y0, z0), (x1, y1, z1), weights)

    def outer_layer(self, mesh, atlas, skin, part):
        """The skin's outer layer of a part: every pixel of it a column of blocks a quarter of a unit across standing out of
        its face as far as its thickness, the edges and the corners where faces meet rounded (a block beyond some of the
        part's faces is there when each of their pixels it lies over is, and the sum of the squares of its distance out over
        each such pixel's thickness is at most one). Its faces merged where they lie flat in one colour. Returns how many
        blocks it has (its cells and grid are kept in raised[part])."""
        (x0, y0, z0), (x1, y1, z1) = self.parts[part]['lo'], self.parts[part]['hi']
        w, h, d = self.size(part)
        reg = box_regions(*self.parts[part]['over'], w, h, d)
        hidden = self.parts[part]['hidden']
        sizes = {'front': (w, h), 'back': (w, h), 'left': (d, h), 'right': (d, h), 'top': (w, d), 'bottom': (w, d)}

        def pixel(face, c, r):
            if face in hidden:
                return None
            u, v, cw, ch = reg[face]
            p = skin[v + r, u + c]
            return tuple(int(x) for x in p[:3]) if p[3] > 0 else None
        pix = {f: [[pixel(f, c, r) for c in range(cw)] for r in range(ch)] for f, (cw, ch) in sizes.items()}
        grooves = {f: _grooves(rows) for f, rows in pix.items()}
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
                    thick[f][r][c] = self.thickness(part, f, c, r, rows[r][c], hole, grooves[f][r][c])
        tmax = max([t for f in thick for row in thick[f] for t in row] + [STEP])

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
                        if rgb is None or thick[face][r][c] <= 0:
                            ok = False
                            break
                        total += (dist / thick[face][r][c]) ** 2
                        colours[side] = rgb
                    if not out:
                        solid.add((i, j, k))
                    elif ok and total <= 1 + 1e-9:
                        colours['*'] = next(colours[s] for s in ('-z', '+z', '-x', '+x', '+y', '-y') if s in colours)
                        cells[(i, j, k)] = colours
        sculpture(mesh, atlas, cells, grid, (np.zeros(3), np.eye(3)), self.weights[part], solid=solid,
                  cuts=self.joint_cuts(part), shade=False)
        self.raised[part] = (cells, grid)
        return len(cells)

    def raised_points(self, parts=None):
        """The middles of the raised layer's blocks (geo frame) of the parts named (all if None): where an ornament's own
        blocks must not be laid again."""
        out = set()
        for part, (cells, grid) in self.raised.items():
            if parts is not None and part not in parts:
                continue
            for i, j, k in cells:
                out.add(tuple(round((grid[a][n] + grid[a][n + 1]) / 2 / STEP * 2) for a, n in enumerate((i, j, k))))
        return out


def _grooves(rows):
    """(2.165.0) Which pixels of a face are drawn lines (a groove the skin paints dark: the helmet's, the vest's): dark
    against the face (under DARK of its middle brightness) and in a run of such pixels no more than three long along a
    row or a column, lighter pixels at both its ends. The rest (a dark plate, a shade along a plate's edge) is not."""
    ch, cw = len(rows), len(rows[0]) if rows else 0
    lum = [[None if p is None else .299 * p[0] + .587 * p[1] + .114 * p[2] for p in row] for row in rows]
    every = sorted(v for row in lum for v in row if v is not None)
    out = [[False] * cw for _ in range(ch)]
    if not every:
        return out
    middle = every[len(every) // 2]
    dark = [[v is not None and v <= DARK * middle for v in row] for row in lum]

    def runs(line):
        """The runs of dark pixels along a line of (dark, there) bounded at both ends by lighter pixels."""
        found, k = [], 0
        while k < len(line):
            if not line[k][0]:
                k += 1
                continue
            j = k
            while j + 1 < len(line) and line[j + 1][0]:
                j += 1
            if j - k + 1 <= 3 and k > 0 and j < len(line) - 1 and line[k - 1][1] and line[j + 1][1]:
                found.append((k, j))
            k = j + 1
        return found
    for r in range(ch):
        for a, b in runs([(dark[r][c], lum[r][c] is not None) for c in range(cw)]):
            for c in range(a, b + 1):
                out[r][c] = True
    for c in range(cw):
        for a, b in runs([(dark[r][c], lum[r][c] is not None) for r in range(ch)]):
            for r in range(a, b + 1):
                out[r][c] = True
    return out


DARK = .62             # a groove's pixel is under this share of its face's middle brightness


# ---------------------------------------------------------------- colours
def hexrgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def tone(rgb, k):
    return tuple(max(0, min(255, round(c * k))) for c in rgb)


# ---------------------------------------------------------------- blocks on a grid of their own
def sculpture(mesh, atlas, cells, grid, frame, weights, solid=(), skip=(), cuts=(), shade=True, ao=True):
    """Blocks on a grid of their own: cells {(i, j, k): colour or {direction: colour, '*': colour}}, the cell (i, j, k)
    from (grid[0][i], grid[1][j], grid[2][k]) to (grid[0][i+1], ...), its frame (origin, three axes as columns) taking a
    point of the grid's to the geo frame; every face of a block drawn that no block (nor a solid cell) is next to, but
    those facing a way in skip. A face facing up the grid is lit a little, facing down shaded (if shade). The faces of one
    colour lying flat together are drawn as one, each grown into the largest rectangle it can (along the grid's first
    free axis, then its second), cut across at the heights in cuts where it stands upright. ao=False: neither shaded nor
    shading (Star Platinum's finger, hidden in the fist until it is stretched out)."""
    sculpture_groups(mesh, atlas, {None: cells}, grid, frame, lambda g: weights, solid, skip, cuts, shade, ao=ao)


def sculpture_groups(mesh, atlas, groups, grid, frame, weights_of, solid=(), skip=(), cuts=(), shade=True, joins=None, ao=True):
    """(2.164.0) Blocks in groups on one grid ({group: cells}, as sculpture's), each group carried by weights_of(group):
    a face of a block is drawn wherever the next cell is not of its group (nor solid), so that groups moving apart (two
    locks swaying) show their own faces and never a hole; but not where the next cell's group joins it (joins(group,
    other): the pieces of one lock, which bend smoothly into each other). The faces of one group alone are merged."""
    origin, axes = frame
    origin = np.asarray(origin, dtype=np.float64)
    axes = np.asarray(axes, dtype=np.float64)
    geo = np.allclose(origin, 0) and np.allclose(axes, np.eye(3))
    owner = {}
    if joins is not None:
        for key, cells in groups.items():
            for c in cells:
                owner[c] = key
    for key, cells in groups.items():
        planes = {}
        for c, colour in cells.items():
            for direction, (axis, sign) in AXES.items():
                if direction in skip:
                    continue
                q = list(c)
                q[axis] += sign
                q = tuple(q)
                if q in cells or q in solid:
                    continue
                if joins is not None and q in owner and joins(key, owner[q]):
                    continue
                rgb = colour.get(direction, colour.get('*')) if isinstance(colour, dict) else colour
                if shade:
                    rgb = tone(rgb, 1.06 if direction == '+y' else .84 if direction == '-y' else 1.0)
                u, v = (a for a in range(3) if a != axis)
                planes.setdefault((direction, c[axis] + (1 if sign > 0 else 0), tuple(rgb)), set()).add((c[u], c[v]))
        weights = weights_of(key)
        if ao:
            mesh.solid_cells((origin, axes), grid, cells, weights)
        for (direction, plane, rgb), faces in planes.items():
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
                rect(mesh, corners, normal, [uv] * 4, weights, cuts, ao)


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


# ---------------------------------------------------------------- the files
def mesh_arrays(mesh, bones):
    """The body as arrays: positions and normals (geo frame), texture places, four bones and weights each, each vertex's
    shade, quads."""
    pos, nor, uv = np.array(mesh.pos), np.array(mesh.nor), np.array(mesh.uv)
    index = np.full((len(pos), 4), -1, np.int64)
    weights = np.zeros((len(pos), 4))
    for i, w in enumerate(mesh.w):
        top = sorted(((v, b) for b, v in w.items() if v > 1e-4), reverse=True)[:4]
        total = sum(v for v, _ in top)
        for k, (v, b) in enumerate(top):
            index[i, k] = bones.index(b)
            weights[i, k] = v / total
    return pos, nor, uv, index, weights, np.array(mesh.shade), np.array(mesh.quads, np.int64)


def write_body(mesh, atlas, skeleton, root, name, bounds=(5, 4, (0, 1.5, 0))):
    """Writes the skeleton (geo/entity/NAME.geo.json: (name, parent, pivot) each, no cubes), the body
    (stands/NAME_mesh.bin, client/stand/GoldExperienceMesh reads it: GEM2, each vertex's shade and quads, 2.165.0) and the
    texture (textures/entity/NAME.png) under root, the faces first shaded and split (skin_ao.bake). Returns the body's
    positions (geo frame) and quads."""
    bones = [n for n, _, _ in skeleton]
    mesh.baked(skeleton)
    pos, nor, uv, index, weights, shade, quads = mesh_arrays(mesh, bones)
    geo_bones = []
    for bone, parent, pivot in skeleton:
        entry = {'name': bone, 'pivot': [round(float(v), 4) for v in pivot]}
        if parent:
            entry['parent'] = parent
        geo_bones.append(entry)
    width, height, offset = bounds
    geo = {'format_version': '1.12.0', 'minecraft:geometry': [{
        'description': {'identifier': 'geometry.botand.' + name, 'texture_width': ATLAS, 'texture_height': ATLAS,
                        'visible_bounds_width': width, 'visible_bounds_height': height, 'visible_bounds_offset': list(offset)},
        'bones': geo_bones}]}
    for d in ('geo/entity', 'textures/entity', 'stands'):
        (root / d).mkdir(parents=True, exist_ok=True)
    (root / f'geo/entity/{name}.geo.json').write_text(json.dumps(geo, indent=1))
    Image.fromarray(atlas.img, 'RGBA').save(root / f'textures/entity/{name}.png', optimize=True)
    out = bytearray(b'GEM2')
    out += struct.pack('>i', len(bones))
    for n in bones:
        b = n.encode('ascii')
        out += struct.pack('>H', len(b)) + b
    out += struct.pack('>i', len(pos))
    for i in range(len(pos)):
        x, y, z = pos[i]
        nx, ny, nz = nor[i]
        # GeckoLib's baked model: x the right way round (the right side at +x), blocks
        out += struct.pack('>8f', -x / 16, y / 16, z / 16, -nx, ny, nz, uv[i, 0], uv[i, 1])
        out += struct.pack('>4B', *[int(b) if b >= 0 else 255 for b in index[i]])
        out += struct.pack('>4f', *weights[i])
        out += struct.pack('>B', int(round(float(np.clip(shade[i], 0, 1)) * 255)))
    out += struct.pack('>i', len(quads))
    for a, b, c, d in quads:
        # mirrored, each quad's corners go round the other way to face outwards still
        out += struct.pack('>4i', int(a), int(d), int(c), int(b))
    (root / f'stands/{name}_mesh.bin').write_bytes(bytes(out))
    return pos, quads


def summary(pos, quads, bones, raised, atlas):
    lo, hi = pos.min(0), pos.max(0)
    return (f'{len(pos)} vertices, {len(quads)} quads, {bones} bones, {raised} raised blocks, {len(atlas.colours)} colours '
            f'(texture {ATLAS}x{ATLAS}, used to row {atlas.rows_used()}); {hi[1]:.2f} units tall, {hi[0] - lo[0]:.2f} across, '
            f'{hi[2] - lo[2]:.2f} deep, from {lo[1]:.2f}')
