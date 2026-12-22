"""A stand's body sculpted out of blocks from nothing (2.226.0, King Crimson: tools/stand/sculpt_king_crimson.py), rather than
built from a Minecraft skin (tools/stand/skin_body.py).

Everything lies on one grid: a block is a quarter of a unit across (STEP), and so is a texel of its texture, so that no
place of the body is finer or coarser than another and every edge is square to the body's axes. A model says which blocks
are there (Sculpt.fill: masks over the grid), what each is made of and which part carries it, and then paints every face
a block shows (Faces), a colour a texel. The light is painted into the texture as a hand would paint it, not baked into
the vertices: how open to the sky a face is, how the form under it is turned, whether an edge stands out or lies in a
corner (Faces.ao, .form, .edge) pick a tone out of a short ramp of colours.

Only the right half is sculpted; the left is its mirror, and both take the same texels.

Faces lying in one plane are drawn as one rectangle whatever their colours, the texels no face of it covers left clear
(the game's cutout layer draws nothing there), so that a lattice standing out of the body costs a few rectangles and not
one for every step of its lines (cover). A part that bends (Part.bends: spans of its height) has its rectangles cut into
rows along those spans, all at the same heights, so that it bends without a gap.

Coordinates: the grid's a runs outwards from the body's middle on its right side (the geo frame's x is -a there), y up from
the soles, z from the front backwards; units of a sixteenth of a block. The files are the ones client/stand/
GoldExperienceMesh and GeckoLib read (skin_body.write_body's: GEM2, geo.json, the texture).
"""
import json
import math
import struct

import numpy as np
from PIL import Image

STEP = .25
INSET = .02                 # how far inside its texels a rectangle's corners look (texels)
CROSS = .5                  # how much another limb's blocks hide the sky (they move apart in the stances)
# the six ways a face looks: (axis, sign) in the grid's a, y, z
WAYS = ((0, -1), (0, 1), (1, -1), (1, 1), (2, -1), (2, 1))
IN, OUT, DOWN, UP, FRONT, BACK = range(6)
# for each way, the two in-plane axes of a rectangle: its columns' and its rows' (rows run down the picture)
PLANE = {IN: (2, 1), OUT: (2, 1), DOWN: (0, 2), UP: (0, 2), FRONT: (0, 1), BACK: (0, 1)}


class Part:
    """Blocks carried together: weights(points) -> {bone: share of each point} (the right side's, geo frame), the spans of
    its height it bends over, whether it crosses the body's middle, and the limb it is part of (for the light: another
    limb's blocks hide less of the sky)."""

    def __init__(self, name, weights, limb, bends=(), middle=False):
        self.name, self.weights, self.limb, self.bends, self.middle = name, weights, limb, tuple(bends), middle


def smooth(e0, e1, x):
    t = np.clip((x - e0) / (e1 - e0), 0, 1)
    return t * t * (3 - 2 * t)


def carried(bone):
    """Weights of a part one bone carries, or several in fixed shares ({bone: share})."""
    shares = bone if isinstance(bone, dict) else {bone: 1.0}
    return lambda p: {b: np.full(len(p), float(w)) for b, w in shares.items()}


class Sculpt:
    """The right half of a body as blocks: per block its part (0: none), its material, its piece (blocks of one piece of
    armour: where two pieces meet a line can be drawn) and whether it is laid on the surface (soft: the surface under it
    is drawn as if it were not there, so that it stays whole rectangles)."""

    def __init__(self, na, ny, nz, z0):
        self.shape = (na, ny, nz)
        self.z0 = z0
        self.part = np.zeros(self.shape, np.int16)
        self.mat = np.zeros(self.shape, np.int16)
        self.piece = np.zeros(self.shape, np.int16)
        self.soft = np.zeros(self.shape, bool)
        self.parts = [None]
        self.a, self.y, self.z = np.meshgrid((np.arange(na) + .5) * STEP, (np.arange(ny) + .5) * STEP,
                                             z0 + (np.arange(nz) + .5) * STEP, indexing='ij')

    def add(self, part):
        self.parts.append(part)
        return len(self.parts) - 1

    def box(self, a0, a1, y0, y1, z0, z1):
        return ((self.a > a0) & (self.a < a1) & (self.y > y0) & (self.y < y1) & (self.z > z0) & (self.z < z1))

    def fill(self, mask, part, mat, piece=0, soft=False, over=True):
        """Puts blocks where mask is (over=False: only where there are none yet)."""
        if not over:
            mask = mask & (self.part == 0)
        self.part[mask], self.mat[mask], self.piece[mask], self.soft[mask] = part, mat, piece, soft
        return mask

    def clear(self, mask):
        self.part[mask] = self.mat[mask] = self.piece[mask] = 0
        self.soft[mask] = False


def shifted(arr, axis, by, fill=0):
    """arr moved so that out[i] = arr[i + by] along axis (fill beyond it)."""
    out = np.full_like(arr, fill)
    n = arr.shape[axis]
    src = [slice(None)] * arr.ndim
    dst = [slice(None)] * arr.ndim
    if by >= 0:
        src[axis], dst[axis] = slice(by, n), slice(0, n - by)
    else:
        src[axis], dst[axis] = slice(0, n + by), slice(-by, n)
    out[tuple(dst)] = arr[tuple(src)]
    return out


# ---------------------------------------------------------------- the faces, and what light falls on them
def _sphere(n):
    i = np.arange(n) + .5
    y = 1 - 2 * i / n
    r = np.sqrt(1 - y * y)
    phi = math.pi * (3 - math.sqrt(5)) * i
    return np.column_stack([r * np.cos(phi), y, r * np.sin(phi)])


def _box_blur(x, r, times=3):
    """x blurred along every axis by a box 2r+1 long, several times over."""
    for _ in range(times):
        for axis in range(3):
            pad = [(0, 0)] * 3
            pad[axis] = (r + 1, r)
            c = np.cumsum(np.pad(x, pad), axis=axis)
            n = x.shape[axis]
            hi, lo = [slice(None)] * 3, [slice(None)] * 3
            hi[axis], lo[axis] = slice(2 * r + 1, 2 * r + 1 + n), slice(0, n)
            x = (c[tuple(hi)] - c[tuple(lo)]) / (2 * r + 1)
    return x


class Faces:
    """Every face the blocks show, one entry each: its block (i, j, k), the way it looks (d), its part, material and piece,
    its middle (a, y, z), and
      form   the way the form under it faces, smoothed over about a unit (a, y, z)
      bulge  how much the form stands out round it (over 0: an edge or a tip; under 0: a hollow)
      ao     how much of the sky it sees (0..1)
      wall   per side of it (towards lower and higher first in-plane axis, then the second's): the piece of the block that
             rises there from its plane (-1: none)
      edge   per side: whether its plane ends there
    """

    def __init__(self, s, form=2, rays=56):
        self.s = s
        filled = s.part > 0
        middle = np.array([False] + [p.middle for p in s.parts[1:]])
        found = []
        for d, (axis, sign) in enumerate(WAYS):
            near, soft = shifted(s.part, axis, sign), shifted(s.soft, axis, sign, False)
            if d == IN:
                near[0] = np.where(middle[s.part[0]], s.part[0], 0)
                soft[0] = s.soft[0]
            shows = filled & ((near != s.part) | (soft & ~s.soft))
            idx = np.argwhere(shows)
            found.append(np.column_stack([idx, np.full(len(idx), d)]))
        f = np.concatenate(found)
        self.i, self.j, self.k, self.d = f.T
        at = (self.i, self.j, self.k)
        self.part, self.mat, self.piece = s.part[at], s.mat[at], s.piece[at]
        self.a, self.y, self.z = s.a[at], s.y[at], s.z[at]
        self._light(form, rays)
        self._sides()

    def __len__(self):
        return len(self.i)

    def _light(self, form, rays):
        s = self.s
        na, ny, nz = s.shape
        limbs = [None] + [p.limb for p in s.parts[1:]]
        names = sorted({x for x in limbs if x})
        code = np.array([0] + [names.index(x) + 1 for x in limbs[1:]], np.int16)
        middle = np.array([False] + [p.middle for p in s.parts[1:]])
        right = code[s.part]
        left = np.where(middle[s.part] | (s.part == 0), right, right + 50)[::-1]
        full = np.concatenate([left, right])
        # the sky each face sees
        R = 12
        pad = np.pad(full, R)
        flat = pad.ravel()
        ny2, nz2 = pad.shape[1], pad.shape[2]
        dirs = _sphere(rays * 2)
        # (a step a block high is a stroke of the brush, not a corner: what is that near hides little)
        reach = np.array([1.5, 2.4, 3.5, 4.8, 6.6, 8.8, 11.0])
        fall = np.array([.55, .85, .9, .75, .52, .32, .18])
        self.ao = np.ones(len(self))
        own = code[self.part]
        mid = np.column_stack([self.i + na + .5, self.j + .5, self.k + .5]).astype(np.float64) + R
        for d, (axis, sign) in enumerate(WAYS):
            sel = np.flatnonzero(self.d == d)
            if not len(sel):
                continue
            n = np.zeros(3)
            n[axis] = sign
            p = mid[sel] + n * .56
            cos = dirs @ n
            use = np.flatnonzero(cos > .06)
            total = np.zeros(len(sel))
            for r in use:
                best = np.zeros(len(sel))
                for t, w in zip(reach, fall):
                    q = np.floor(p + dirs[r] * t).astype(np.int64)
                    c = flat[(q[:, 0] * ny2 + q[:, 1]) * nz2 + q[:, 2]]
                    best = np.maximum(best, np.where(c == 0, 0.0, np.where(c == own[sel], w, w * CROSS)))
                total += best * cos[r]
            self.ao[sel] = 1 - total / cos[use].sum()
        # the form under it, each limb's by itself
        self.form = np.zeros((len(self), 3))
        self.bulge = np.zeros(len(self))
        for c in range(1, len(names) + 1):
            sel = np.flatnonzero(own == c)
            if not len(sel):
                continue
            solid = np.pad((full == c).astype(np.float32), R)
            wide, fine = _box_blur(solid, form), _box_blur(solid, 1)
            q = (self.i[sel] + na + R, self.j[sel] + R, self.k[sel] + R)
            g = np.stack([_grad(wide, ax)[q] for ax in range(3)], 1)
            self.form[sel] = -g / np.maximum(np.linalg.norm(g, axis=1, keepdims=True), 1e-6)
            axis = np.array([w[0] for w in WAYS])[self.d[sel]]
            sign = np.array([w[1] for w in WAYS])[self.d[sel]]
            step = np.zeros((3, len(sel)), int)
            step[axis, np.arange(len(sel))] = sign
            out = tuple(q[x] + step[x] for x in range(3))
            self.bulge[sel] = 1 - (fine[q] + fine[out])

    def _sides(self):
        s = self.s
        n = len(self)
        self.wall = np.full((n, 4), -1, np.int64)
        self.edge = np.zeros((n, 4), bool)
        base = np.column_stack([self.i, self.j, self.k])
        way = np.array(WAYS)
        for d in range(6):
            sel = np.flatnonzero(self.d == d)
            if not len(sel):
                continue
            out = np.zeros(3, int)
            out[way[d][0]] = way[d][1]
            for side in range(4):
                t = np.zeros(3, int)
                t[PLANE[d][side // 2]] = -1 if side % 2 == 0 else 1
                beside, over = base[sel] + t, base[sel] + t + out
                self.edge[sel, side] = _look(s, beside, s.part) == 0
                self.wall[sel, side] = np.where(_look(s, over, s.part) > 0, _look(s, over, s.piece), -1)


def inset(s, piece, axis, most=9):
    """How far each place of a piece lies inside its outline looked at along an axis (blocks: 0 on the outline, up to most):
    an array over the other two axes, -1 outside it. The body's middle is no outline."""
    m = (s.piece == piece).any(axis)
    grown = np.pad(m, most + 1)
    if axis != 0:                                   # the first of the two axes is the grid's a: its other half beside it
        k = most + 1
        grown[:k] = grown[k:2 * k][::-1]
    out = np.where(grown, 0, -1)
    for step in range(1, most + 1):
        grown = grown & shifted(grown, 0, 1, False) & shifted(grown, 0, -1, False) & shifted(grown, 1, 1, False) & shifted(grown, 1, -1, False)
        out[grown] = step
    return out[most + 1:-most - 1, most + 1:-most - 1]


def _grad(x, axis):
    return shifted(x, axis, 1) - shifted(x, axis, -1)


def _look(s, c, arr):
    """arr at the blocks c (n x 3), the body's other half its mirror, nothing beyond the grid."""
    c = c.copy()
    c[:, 0] = np.where(c[:, 0] < 0, -1 - c[:, 0], c[:, 0])
    ok = np.all((c >= 0) & (c < np.array(s.shape)), axis=1)
    c = np.where(ok[:, None], c, 0)
    return np.where(ok, arr[c[:, 0], c[:, 1], c[:, 2]], 0)


# ---------------------------------------------------------------- the rectangles and the texture
def cover(mask, full=.4, small=40):
    """Rectangles (row0, row1, col0, col1) over every True cell of a mask, each True cell in just one: a rectangle may lie
    over cells that are not (they stay clear) while they are not too many (full: the least share covered; small: a
    rectangle this small is never split)."""
    out = []
    todo = [(0, mask.shape[0], 0, mask.shape[1])]
    while todo:
        r0, r1, c0, c1 = todo.pop()
        m = mask[r0:r1, c0:c1]
        rows, cols = np.flatnonzero(m.any(1)), np.flatnonzero(m.any(0))
        if not len(rows):
            continue
        r0, r1, c0, c1 = r0 + rows[0], r0 + rows[-1] + 1, c0 + cols[0], c0 + cols[-1] + 1
        m = mask[r0:r1, c0:c1]
        h, w = m.shape
        if h * w <= small or m.sum() >= full * h * w:
            out.append((r0, r1, c0, c1))
            continue
        best = None
        for axis, n in ((0, h), (1, w)):
            line = m if axis == 0 else m.T
            has = line.any(1)
            lo = np.where(has, line.argmax(1), line.shape[1])
            hi = np.where(has, line.shape[1] - line[:, ::-1].argmax(1), 0)
            lo1, hi1 = np.minimum.accumulate(lo), np.maximum.accumulate(hi)
            lo2, hi2 = np.minimum.accumulate(lo[::-1])[::-1], np.maximum.accumulate(hi[::-1])[::-1]
            cut = np.arange(1, n)
            area = cut * np.maximum(hi1[:-1] - lo1[:-1], 0) + (n - cut) * np.maximum(hi2[1:] - lo2[1:], 0)
            if len(area):
                at = int(np.argmin(area + 1e-3 * np.abs(cut - n / 2)))
                if best is None or area[at] < best[0]:
                    best = (area[at], axis, int(cut[at]))
        _, axis, at = best
        if axis == 0:
            todo += [(r0, r0 + at, c0, c1), (r0 + at, r1, c0, c1)]
        else:
            todo += [(r0, r1, c0, c0 + at), (r0, r1, c0 + at, c1)]
    return sorted(out)


class Atlas:
    """The texture: pictures laid side by side along a skyline, the same picture once."""

    def __init__(self, width, height):
        self.w, self.h = width, height
        self.known, self.order = {}, []

    def add(self, picture):
        key = picture.shape[:2] + (picture.tobytes(),)
        if key not in self.known:
            self.known[key] = len(self.order)
            self.order.append(picture)
        return self.known[key]

    def pack(self):
        """Lays every picture down (the tallest first) and returns where each is: (x, y)."""
        self.img = np.zeros((self.h, self.w, 4), np.uint8)
        at = [None] * len(self.order)
        sky = np.zeros(self.w, np.int64)
        for n in sorted(range(len(self.order)), key=lambda n: (-self.order[n].shape[0], -self.order[n].shape[1], n)):
            h, w = self.order[n].shape[:2]
            # the lowest place it fits, the leftmost of them
            win = np.lib.stride_tricks.sliding_window_view(sky, w).max(1)
            x = int(np.argmin(win))
            y = int(win[x])
            if y + h > self.h:
                raise ValueError(f'the texture ({self.w}x{self.h}) is full at picture {n} of {len(self.order)}')
            self.img[y:y + h, x:x + w] = self.order[n]
            sky[x:x + w] = y + h
            at[n] = (x, y)
        self.used = int(sky.max())
        return at


def rectangles(faces, rgb, atlas):
    """Every plane of every part's faces as rectangles with their picture on the atlas: a list of (part, way, plane, columns
    from-to, rows from-to, picture), columns and rows in blocks along the plane's axes (PLANE)."""
    out = []
    cells = np.column_stack([faces.i, faces.j, faces.k])
    key = faces.part.astype(np.int64) * 6 + faces.d
    axis_of = np.array([w[0] for w in WAYS])
    plane = cells[np.arange(len(faces)), axis_of[faces.d]]
    order = np.lexsort((plane, key))
    k2 = key[order] * 1000 + plane[order]
    starts = np.flatnonzero(np.r_[True, k2[1:] != k2[:-1]])
    for a, b in zip(starts, np.r_[starts[1:], len(order)]):
        sel = order[a:b]
        part, d = int(faces.part[sel[0]]), int(faces.d[sel[0]])
        cu, cv = PLANE[d]
        u, v = cells[sel, cu], cells[sel, cv]
        u0, v0 = u.min(), v.min()
        pic = np.zeros((v.max() - v0 + 1, u.max() - u0 + 1, 4), np.uint8)
        pic[v - v0, u - u0, :3] = rgb[sel]
        pic[v - v0, u - u0, 3] = 255
        for r0, r1, c0, c1 in cover(pic[..., 3] > 0):
            tile = pic[r0:r1, c0:c1]
            if cv == 1:
                tile = tile[::-1]           # upright faces: the picture's top row is the highest
            out.append((part, d, int(plane[sel[0]]), (int(u0 + c0), int(u0 + c1)), (int(v0 + r0), int(v0 + r1)),
                        atlas.add(np.ascontiguousarray(tile))))
    return out


def swap(bone):
    return ('left_' + bone[6:]) if bone.startswith('right_') else bone


def build(sculpt, faces, rgb, normals, size):
    """The body as arrays: positions and normals (geo frame), texture places, bones and weights per vertex, quads, and the
    texture. normals[d]: the normal the game lights a face looking the way d by (a, y, z)."""
    atlas = Atlas(*size)
    rects = rectangles(faces, rgb, atlas)
    places = atlas.pack()
    bones = {}
    pos, nor, uv, wei, quads = [], [], [], [], []
    count = 0
    for part, d, plane, (u0, u1), (v0, v1), pic in rects:
        p = sculpt.parts[part]
        axis, sign = WAYS[d]
        cu, cv = PLANE[d]
        level = plane + (1 if sign > 0 else 0)
        rows = [v0, v1]
        if cv == 1:
            for e0, e1 in p.bends:
                lo, hi = math.floor(e0 / STEP - 1e-6), math.ceil(e1 / STEP + 1e-6)
                rows += [r for r in range(lo, hi + 1) if v0 < r < v1]
        rows = sorted(set(rows))
        x, y = places[pic]
        ring = []
        for r in rows:
            for u, side in ((u0, 0), (u1, 1)):
                c = [0.0] * 3
                c[axis], c[cu], c[cv] = level, u, r
                ring.append((c[0] * STEP, c[1] * STEP, c[2] * STEP + sculpt.z0))
                tu = x + (INSET if side == 0 else (u1 - u0) - INSET)
                tv = (v1 - r) if cv == 1 else (r - v0)
                tv = min(max(tv, INSET), v1 - v0 - INSET)
                uv.append((tu / atlas.w, (y + tv) / atlas.h))
        q = np.array(ring)
        n = len(rows)
        strips = [(2 * r, 2 * r + 1, 2 * r + 3, 2 * r + 2) for r in range(n - 1)]
        # the way round that faces outwards
        a, b, c = q[0], q[1], q[3 if n > 1 else 2]
        out = np.zeros(3)
        out[axis] = sign
        flip = np.cross(b - a, c - a) @ out < 0
        geo = q * np.array([-1, 1, 1])
        shares = p.weights(geo)
        top = sorted(shares, key=lambda b: -float(np.max(shares[b])))
        w = np.stack([shares[b] for b in top], 1)
        for b in top:
            bones.setdefault(b, None)
        for side in (0, 1):
            mirror = np.array([-1.0, 1, 1]) if side == 0 else np.array([1.0, 1, 1])
            pos.append(q * mirror)
            nor.append(np.repeat((np.asarray(normals[d], dtype=np.float64) * mirror)[None], len(q), 0))
            if side == 1:
                uv += uv[-len(q):]
            wei.append([{(b if side == 0 else swap(b)): float(w[r, c]) for c, b in enumerate(top) if w[r, c] > 1e-4} for r in range(len(q))])
            turn = flip != (side == 0)
            quads += [tuple(count + v for v in ((s0, s3, s2, s1) if turn else (s0, s1, s2, s3))) for s0, s1, s2, s3 in strips]
            count += len(q)
    pos, nor, uv = np.concatenate(pos), np.concatenate(nor), np.array(uv)
    nor /= np.linalg.norm(nor, axis=1, keepdims=True)
    return dict(pos=pos, nor=nor, uv=uv, weights=[w for part in wei for w in part], quads=np.array(quads, np.int64), atlas=atlas, rects=len(rects))


VERTEX = np.dtype([('p', '>f4', 8), ('b', 'u1', 4), ('w', '>f4', 4), ('s', 'u1')])


def write(body, skeleton, root, name, bounds=(5, 4, (0, 1.5, 0))):
    """Writes the skeleton (geo/entity/NAME.geo.json: (name, parent, pivot) each, no cubes), the body
    (stands/NAME_mesh.bin: GEM2) and the texture (textures/entity/NAME.png) under root."""
    names = [n for n, _, _ in skeleton]
    index = {n: i for i, n in enumerate(names)}
    pos, nor, uv, atlas = body['pos'], body['nor'], body['uv'], body['atlas']
    v = np.zeros(len(pos), VERTEX)
    # GeckoLib's baked model: x the right way round (the right side at +x), blocks
    v['p'][:, 0:3] = pos * np.array([-1, 1, 1]) / 16
    v['p'][:, 3:6] = nor * np.array([-1, 1, 1])
    v['p'][:, 6:8] = uv
    v['b'] = 255
    v['s'] = 255
    for i, w in enumerate(body['weights']):
        top = sorted(((x, b) for b, x in w.items()), reverse=True)[:4]
        total = sum(x for x, _ in top)
        for k, (x, b) in enumerate(top):
            v['b'][i, k] = index[b]
            v['w'][i, k] = x / total
    out = bytearray(b'GEM2') + struct.pack('>i', len(names))
    for n in names:
        b = n.encode('ascii')
        out += struct.pack('>H', len(b)) + b
    out += struct.pack('>i', len(v)) + v.tobytes()
    # mirrored in the file, each quad's corners go round the other way to face outwards still
    out += struct.pack('>i', len(body['quads'])) + body['quads'][:, [0, 3, 2, 1]].astype('>i4').tobytes()
    bones = []
    for bone, parent, pivot in skeleton:
        entry = {'name': bone, 'pivot': [round(float(x), 4) for x in pivot]}
        if parent:
            entry['parent'] = parent
        bones.append(entry)
    width, height, offset = bounds
    geo = {'format_version': '1.12.0', 'minecraft:geometry': [{
        'description': {'identifier': 'geometry.botand.' + name, 'texture_width': atlas.w, 'texture_height': atlas.h,
                        'visible_bounds_width': width, 'visible_bounds_height': height, 'visible_bounds_offset': list(offset)},
        'bones': bones}]}
    for d in ('geo/entity', 'textures/entity', 'stands'):
        (root / d).mkdir(parents=True, exist_ok=True)
    (root / f'geo/entity/{name}.geo.json').write_text(json.dumps(geo, indent=1))
    (root / f'stands/{name}_mesh.bin').write_bytes(bytes(out))
    Image.fromarray(atlas.img, 'RGBA').save(root / f'textures/entity/{name}.png', optimize=True)
    lo, hi = pos.min(0), pos.max(0)
    return (f'{len(pos)} vertices, {len(body["quads"])} quads of {body["rects"] * 2} rectangles, {len(names)} bones; texture '
            f'{atlas.w}x{atlas.h} used to row {atlas.used}, {len(atlas.order)} pictures; {hi[1]:.2f} units tall, '
            f'{hi[0] - lo[0]:.2f} across, {hi[2] - lo[2]:.2f} deep, from {lo[1]:.2f}')
