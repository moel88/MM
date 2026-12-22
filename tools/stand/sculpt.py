"""A stand's body sculpted out of blocks from nothing (2.226.0, King Crimson: tools/stand/sculpt_king_crimson.py; 2.227.0,
Star Platinum: tools/stand/sculpt_star_platinum.py), rather than built from a Minecraft skin (tools/stand/skin_body.py).

Everything lies on one grid: a block is a quarter of a unit across (STEP), and so is a texel of its texture, so that no
place of the body is finer or coarser than another and every edge is square to the body's axes. A model says which blocks
are there (Sculpt.fill: masks over the grid), what each is made of and which part carries it, and then paints every face
a block shows (Faces), a colour a texel. The light is painted into the texture as a hand would paint it, not baked into
the vertices: where a face lies on its piece, how open the room before it is and how the form under it is turned (Faces.ao,
.form) pick a tone out of a short ramp of colours.

Only the right half is sculpted; the left is its mirror, and both take the same texels. What is not the same on both sides
(hair, the end of a scarf) is sculpted whole, on a grid of its own (Sculpt's a0), and drawn with the rest (build's more).

Faces lying in one plane are drawn as one rectangle whatever their colours, the texels no face of it covers left clear
(the game's cutout layer draws nothing there), so that a lattice standing out of the body costs a few rectangles and not
one for every step of its lines (cover). A part that bends (Part.bends: spans of its height, or along another axis) has its
rectangles cut along those spans, all at the same places, so that it bends without a gap. Where faces meet, nothing shows between
them however the game rounds them to its pixels: PULL, LAP and rectangles say how.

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
PULL = .005                 # how far an upright face lies inside its blocks (units): at an outer edge two faces cross instead of
                            # just meeting, so that no pixel falls between them. (What reaches past the crossing is seen from
                            # its back alone: the body must be drawn with its faces' backs left out)
LAP = .01                   # how far a rectangle reaches past its cells, over its neighbours in its plane (units)
UNDER = .04                 # and how far under a block that rises beside it: farther than any part's faces lie inside its blocks
                            # (SINK), or the riser's foot would stand off from it by a slit a dot shines through here and there
# How far the upright faces a limb's bones carry lie inside their blocks, each bone's by a hair more than the one's it hangs
# on. A joint folds in a plane: the outer side of a forearm folded up along its upper arm lies in the very plane of the
# upper arm's (and of a shoulder pad's as broad), and two faces in one plane flicker through each other in the game.
SINK = {'right_arm': .013, 'right_forearm': .021, 'right_hand': .029, 'right_leg': .013, 'right_shin': .021}
CROSS = .5                  # how much another limb's blocks hide the sky (they move apart in the stances)
# the six ways a face looks: (axis, sign) in the grid's a, y, z
WAYS = ((0, -1), (0, 1), (1, -1), (1, 1), (2, -1), (2, 1))
IN, OUT, DOWN, UP, FRONT, BACK = range(6)
# for each way, the two in-plane axes of a rectangle: its columns' and its rows' (rows run down the picture)
PLANE = {IN: (2, 1), OUT: (2, 1), DOWN: (0, 2), UP: (0, 2), FRONT: (0, 1), BACK: (0, 1)}


class Part:
    """Blocks carried together: weights(points) -> {bone: share of each point} (the right side's, geo frame), the spans it
    bends over (of its height; axis: 0 across, 2 along z instead), whether it crosses the body's middle, the limb it is part
    of (for the light: another limb's blocks hide less of the sky), and whether the game draws it at full light in the dark
    (GoldExperienceMesh.quadShines). Parts with the same joined are one body, a lock of hair cut at its joints: nothing is
    drawn between them, and where they meet the same bones must carry them. sink: how far its upright faces lie inside its
    blocks (units; none: as far as its bones' do, SINK, PULL for those not named there; below 0: outside them, a cloth's
    over what it hangs on)."""

    def __init__(self, name, weights, limb, bends=(), middle=False, shines=False, axis=1, joined=None, sink=None):
        self.name, self.weights, self.limb, self.bends, self.middle = name, weights, limb, tuple(bends), middle
        self.shines, self.axis, self.joined, self.sink = shines, axis, joined, sink


def smooth(e0, e1, x):
    t = np.clip((x - e0) / (e1 - e0), 0, 1)
    return t * t * (3 - 2 * t)


def prof(y, *pts):
    """A smooth line through (height, value) pairs."""
    pts = sorted(pts)
    ys, vs = [p[0] for p in pts], [p[1] for p in pts]
    i = np.clip(np.searchsorted(ys, y) - 1, 0, len(ys) - 2)
    y0, y1, v0, v1 = (np.take(x, i) for x in (ys[:-1], ys[1:], vs[:-1], vs[1:]))
    t = np.clip((y - y0) / (y1 - y0), 0, 1)
    return v0 + (v1 - v0) * t * t * (3 - 2 * t)


def line(x, *pts):
    """A straight line through (place, value) pairs, one to the next."""
    pts = sorted(pts)
    return np.interp(x, [p[0] for p in pts], [p[1] for p in pts])


def poly(u, v, pts):
    """Whether each (u, v) lies in the polygon pts."""
    inside = np.zeros(np.broadcast(u, v).shape, bool)
    n = len(pts)
    for i in range(n):
        (u0, v0), (u1, v1) = pts[i], pts[(i + 1) % n]
        if v0 == v1:
            continue
        cross = (v0 > v) != (v1 > v)
        inside ^= cross & (u < (u1 - u0) * (v - v0) / (v1 - v0) + u0)
    return inside


def even(*pts):
    """A silhouette's one half (its first coordinate over 0), and its mirror."""
    return list(pts) + [(-x, y) for x, y in reversed(pts)]


# what carries the parts of a body with a player's joints (the right side's; geo frame, units)
def body_weights(p):
    y = p[:, 1]
    t1, t2 = smooth(13.0, 16.2, y), smooth(17.0, 20.6, y)
    return {'hips': 1 - t1, 'torso': t1 * (1 - t2), 'chest': t1 * t2}


def neck_weights(p):
    y = p[:, 1]
    t1, t2 = smooth(22.6, 23.8, y), smooth(23.8, 24.8, y)
    return {'chest': 1 - t1, 'neck': t1 * (1 - t2), 'head': t1 * t2}


def arm_weights(p):
    y = p[:, 1]
    a, w = smooth(16.4, 19.6, y), smooth(13.7, 15.3, y)
    return {'right_arm': a, 'right_forearm': (1 - a) * w, 'right_hand': (1 - a) * (1 - w)}


def leg_weights(p):
    y = p[:, 1]
    hp, k = smooth(10.4, 12.0, y), smooth(4.4, 7.6, y)
    return {'hips': hp, 'right_leg': (1 - hp) * k, 'right_shin': (1 - hp) * (1 - k)}


BENDS = {'body': ((13.0, 16.2), (17.0, 20.6)), 'neck': ((22.6, 24.8),), 'arm': ((16.4, 19.6), (13.7, 15.3)),
         'leg': ((10.4, 12.0), (4.4, 7.6))}


def carried(bone):
    """Weights of a part one bone carries, or several in fixed shares ({bone: share})."""
    shares = bone if isinstance(bone, dict) else {bone: 1.0}
    return lambda p: {b: np.full(len(p), float(w)) for b, w in shares.items()}


class Sculpt:
    """The right half of a body as blocks: per block its part (0: none), its material, its piece (blocks of one piece of
    armour: where two pieces meet a line can be drawn) and whether it is laid on the surface (soft: the surface under it
    is drawn as if it were not there, so that it stays whole rectangles). With a0, where its a begins, a whole one: its
    blocks are drawn once, as they are (a over 0 its right side still)."""

    def __init__(self, na, ny, nz, z0, a0=None):
        self.shape = (na, ny, nz)
        self.z0 = z0
        self.half, self.a0 = a0 is None, a0 or 0.0
        self.part = np.zeros(self.shape, np.int16)
        self.mat = np.zeros(self.shape, np.int16)
        self.piece = np.zeros(self.shape, np.int16)
        self.soft = np.zeros(self.shape, bool)
        self.parts = [None]
        self.a, self.y, self.z = np.meshgrid(self.a0 + (np.arange(na) + .5) * STEP, (np.arange(ny) + .5) * STEP,
                                             z0 + (np.arange(nz) + .5) * STEP, indexing='ij')

    def add(self, part):
        self.parts.append(part)
        return len(self.parts) - 1

    def box(self, a0, a1, y0, y1, z0, z1):
        return ((self.a > a0) & (self.a < a1) & (self.y > y0) & (self.y < y1) & (self.z > z0) & (self.z < z1))

    def tube(self, ca, cz, w, df, db, n):
        """The blocks inside an upright tube round (ca, cz): w to its sides, df to its front, db to its back (numbers, or one
        for every block), the rounder the smaller n."""
        u = np.abs(self.a - ca) / w
        v = np.where(self.z < cz, (cz - self.z) / df, (self.z - cz) / db)
        return u ** n + v ** n <= 1

    def hull(self, front=None, side=None, top=None):
        """The blocks inside every silhouette given: from the front (a, y), from the side (z, y), from above (a, z)."""
        m = np.ones(self.shape, bool)
        if front:
            m &= poly(self.a, self.y, front)
        if side:
            m &= poly(self.z, self.y, side)
        if top:
            m &= poly(self.a, self.z, top)
        return m

    def round_out(self, solid):
        """A solid's blocks and those beside them, level by level."""
        out = solid.copy()
        for da in (-1, 0, 1):
            for dz in (-1, 0, 1):
                m = solid
                if da:
                    m = shifted(m, 0, da, False)
                    if da < 0 and self.half:
                        m[0] = solid[0]
                if dz:
                    m = shifted(m, 2, dz, False)
                out |= m
        return out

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
      ao     how much of the sky it sees (0..1)
      beside per side of it (towards lower and higher first in-plane axis, then the second's): the face the surface goes on
             to there, straight on, up a block that rises or round an edge (-1: none; the body's middle: itself)
      turn   per side: 0 straight on, 1 up a block that rises there, 2 round an edge
      lit    the way it is lit as (NORMALS): the way it looks, until undersides says otherwise
    others: how much of each place of the grid blocks that are not on it fill (0..1: another grid's, for the light);
    without: the faces left out (a mask over the grid and the six ways: another grid shows them there already).
    """

    def __init__(self, s, form=2, others=None, without=None):
        self.s = s
        filled = s.part > 0
        middle = np.array([False] + [p.middle for p in s.parts[1:]])
        # (parts joined into one body count as one: by the first of them)
        first = {}
        self.one = one = np.array([0] + [first.setdefault(p.joined, n + 1) if p.joined else n + 1 for n, p in enumerate(s.parts[1:])], np.int16)
        found = []
        for d, (axis, sign) in enumerate(WAYS):
            near, soft = shifted(s.part, axis, sign), shifted(s.soft, axis, sign, False)
            if d == IN and s.half:
                near[0] = np.where(middle[s.part[0]], s.part[0], 0)
                soft[0] = s.soft[0]
            shows = filled & ((one[near] != one[s.part]) | (soft & ~s.soft))
            if without is not None:
                shows &= ~without[..., d]
            idx = np.argwhere(shows)
            found.append(np.column_stack([idx, np.full(len(idx), d)]))
        f = np.concatenate(found)
        self.i, self.j, self.k, self.d = f.T
        self.lit = self.d.copy()
        at = (self.i, self.j, self.k)
        self.part, self.mat, self.piece = s.part[at], s.mat[at], s.piece[at]
        self.a, self.y, self.z = s.a[at], s.y[at], s.z[at]
        self._light(form, others)
        self._sides()

    def __len__(self):
        return len(self.i)

    def _light(self, form, others):
        s = self.s
        na, ny, nz = s.shape
        limbs = [None] + [p.limb for p in s.parts[1:]]
        names = sorted({x for x in limbs if x})
        code = np.array([0] + [names.index(x) + 1 for x in limbs[1:]], np.int16)
        middle = np.array([False] + [p.middle for p in s.parts[1:]])
        full, most = code[s.part], np.zeros(s.shape, np.float32) if others is None else others.astype(np.float32)
        if s.half:
            full = np.concatenate([np.where(middle[s.part] | (s.part == 0), full, full + 50)[::-1], full])
            most = np.concatenate([most[::-1], most])
        else:
            na = 0
        # how open the room before each face is: how much of it, near and a little farther, other blocks fill. (Not rays out
        # over the face alone: on a slope made of steps each step would hide half the sky from the next, and the slope come
        # out striped. The room before a slope is as open as before a wall.)
        R = 12
        self.ao = np.ones(len(self))
        own = code[self.part]
        axis = np.array([w[0] for w in WAYS])[self.d]
        sign = np.array([w[1] for w in WAYS])[self.d]
        step = np.zeros((3, len(self)), int)
        step[axis, np.arange(len(self))] = sign
        for c in range(1, len(names) + 1):
            sel = np.flatnonzero(own == c)
            if not len(sel):
                continue
            room = np.pad(np.maximum(np.where(full == c, 1.0, np.where(full > 0, CROSS, 0.0)).astype(np.float32), most), R)
            q = tuple(x + R + step[n][sel] for n, x in enumerate((self.i[sel] + na, self.j[sel], self.k[sel])))
            hid = np.zeros(len(sel))
            for r, share in ((1, .40), (2, .35), (4, .25)):
                # (before a wall that much of it is full: the wall itself)
                wall = {1: .37, 2: .42, 4: .45}[r]
                hid += share * np.clip((_box_blur(room, r)[q] - wall) / (1 - wall), 0, 1)
            self.ao[sel] = 1 - hid
        # the form under it, each limb's by itself
        self.form = np.zeros((len(self), 3))
        for c in range(1, len(names) + 1):
            sel = np.flatnonzero(own == c)
            if not len(sel):
                continue
            solid = np.pad((full == c).astype(np.float32), R)
            wide = _box_blur(solid, form)
            q = (self.i[sel] + na + R, self.j[sel] + R, self.k[sel] + R)
            g = np.stack([_grad(wide, ax)[q] for ax in range(3)], 1)
            self.form[sel] = -g / np.maximum(np.linalg.norm(g, axis=1, keepdims=True), 1e-6)

    def _sides(self):
        s = self.s
        n = len(self)
        at = np.full(s.shape + (6,), -1, np.int32)
        at[self.i, self.j, self.k, self.d] = np.arange(n)
        self.beside = np.full((n, 4), -1, np.int64)
        self.turn = np.zeros((n, 4), np.int8)
        base = np.column_stack([self.i, self.j, self.k])
        for d, (axis, sign) in enumerate(WAYS):
            sel = np.flatnonzero(self.d == d)
            if not len(sel):
                continue
            out = np.zeros(3, int)
            out[axis] = sign
            for side in range(4):
                way = PLANE[d][side // 2] * 2 + side % 2
                t = np.zeros(3, int)
                t[way // 2] = 1 if way % 2 else -1
                on, over = base[sel] + t, base[sel] + t + out
                rises = _look(s, over, s.part) > 0
                goes = _look(s, on, s.part) > 0
                b = np.where(rises, _look(s, over, at[..., way ^ 1], -1), np.where(goes, _look(s, on, at[..., d], -1), at[base[sel, 0], base[sel, 1], base[sel, 2], way]))
                self.beside[sel, side] = np.where((on[:, 0] < 0) & s.half, sel, b)
                self.turn[sel, side] = np.where(rises, 1, np.where(goes, 0, 2))

    def spread(self, seeds, most, within=None):
        """How many faces along the surface each face is from the nearest of the seeds (a mask; most + 1: farther), going
        only from face to face of one kind (within: a number per face)."""
        far = np.where(seeds, 0, most + 1)
        ok = self.beside >= 0
        if within is not None:
            ok &= within[self.beside] == within[:, None]
        for step in range(1, most + 1):
            near = (np.where(ok, far[self.beside], most + 1) == step - 1).any(1)
            far = np.where(near & (far > step), step, far)
        return far


def onto(whole, half, faces):
    """What the half grid's body is on a whole one: which of its places blocks fill, and which faces of them show (a mask
    over the grid and the six ways)."""
    na, ny, nz = whole.shape
    full, shows = np.zeros(whole.shape, bool), np.zeros(whole.shape + (6,), bool)
    middle, z = int(round(-whole.a0 / STEP)), int(round((half.z0 - whole.z0) / STEP))
    for sign in (1, -1):
        def put(i, j, k):
            i, k = (middle + i) if sign > 0 else (middle - 1 - i), k + z
            ok = (i >= 0) & (i < na) & (j < ny) & (k >= 0) & (k < nz)
            return (i[ok], j[ok], k[ok]), ok
        at, _ = put(*np.nonzero(half.part))
        full[at] = True
        at, ok = put(faces.i, faces.j, faces.k)
        d = faces.d[ok]
        shows[at + (d if sign > 0 else np.where(d == IN, OUT, np.where(d == OUT, IN, d)),)] = True
    return full, shows


def over(half, whole):
    """How much of each place of a half grid a whole one's blocks fill (the mean of its two sides)."""
    out = np.zeros(half.shape, np.float32)
    middle, z = int(round(-whole.a0 / STEP)), int(round((half.z0 - whole.z0) / STEP))
    i, j, k = (np.arange(n) for n in half.shape)
    for ii in (middle + i, middle - 1 - i):
        ok = (ii >= 0) & (ii < whole.shape[0]), j < whole.shape[1], (k + z >= 0) & (k + z < whole.shape[2])
        out[np.ix_(*ok)] += .5 * (whole.part[np.ix_(ii[ok[0]], j[ok[1]], (k + z)[ok[2]])] > 0)
    return out


def _grad(x, axis):
    return shifted(x, axis, 1) - shifted(x, axis, -1)


def _look(s, c, arr, none=0):
    """arr at the blocks c (n x 3), the body's other half its mirror, none beyond the grid."""
    c = c.copy()
    if s.half:
        c[:, 0] = np.where(c[:, 0] < 0, -1 - c[:, 0], c[:, 0])
    ok = np.all((c >= 0) & (c < np.array(s.shape)), axis=1)
    c = np.where(ok[:, None], c, 0)
    return np.where(ok, arr[c[:, 0], c[:, 1], c[:, 2]], none)


# ---------------------------------------------------------------- painting
# the way each face looks, for the game's light. Its two lamps shine from above, one a little from the north and one from the
# south, and would stripe a round form made of steps: the game lights these bodies' faces tilted up as it draws them
# (client/stand/GoldExperienceMesh.painted), an upright one as bright as it gets whichever way it looks and however its limb
# is turned, what looks down in shade, not black. The light on them is the painted one alone.
NORMALS = {IN: (-1, 0, 0), OUT: (1, 0, 0), DOWN: (0, -1, 0), UP: (0, 1, 0), FRONT: (0, 0, -1), BACK: (0, 0, 1)}
EXPOSURE = .93      # so its colours are painted this much darker than they are to look (the game's light no longer dims them)


def hexes(*h):
    """Colours as an array, one a row: a ramp, its darkest first."""
    return np.array([[int(x[i:i + 2], 16) for i in (0, 2, 4)] for x in h], np.float64)


class Look:
    """What a painter sees of the faces it paints: their places, the way they look, how far they are from where their piece
    ends (deep), how the form under them is turned (up, side, face: 0..1)."""

    def __init__(self, f, sel, deep):
        self.a, self.y, self.z, self.d, self.deep = f.a[sel], f.y[sel], f.z[sel], f.d[sel], deep[sel]
        self.up, self.side, self.face = f.form[sel, 1], np.abs(f.form[sel, 0]), np.abs(f.form[sel, 2])
        self.top, self.under = self.d == UP, self.d == DOWN
        self.front = self.z < 0
        self.flank = (self.d == IN) | (self.d == OUT)


def dome(q, ca, cy, ra, ry, rz, cz=0.0):
    """How much of the light from above and before (behind, on the back) falls on a round form there: about -.6 .. 1."""
    n = np.stack([(q.a - ca) / ra ** 2, (q.y - cy) / ry ** 2, (q.z - cz) / rz ** 2])
    n /= np.maximum(np.linalg.norm(n, axis=0), 1e-6)
    return .72 * n[1] + .55 * np.maximum(np.abs(n[2]), .8 * np.abs(n[0])) - .10 * np.clip(n[0], 0, 1)


def steps(x, *cuts):
    """How many of the cuts x lies over: flat tones with sharp borders, as a cel is painted."""
    return sum((x > c).astype(float) for c in cuts)


def calm(f, level, on, dark=2, least=6):
    """A painted line between two forms broken into flecks where it turns out of sight reads as dirt on a body seen from
    there: the faces of on (a mask) at a level of their ramp of dark or under that lie together fewer than least, one level
    up. (2.229.0) Returns the levels."""
    low = np.flatnonzero(on & (level <= dark))
    place = np.full(len(f) + 1, -1)
    place[low] = np.arange(len(low))
    near = place[f.beside[low]]                 # (none beside it: the last place, -1)
    label = np.arange(len(low))
    while True:
        least_of = np.minimum(label, np.where(near >= 0, label[near], len(low)).min(1))
        if (least_of == label).all():
            break
        label = least_of
    out = level.copy()
    out[low[np.bincount(label, minlength=len(low))[label] < least]] += 1
    return out


def undersides(f, rgb, deep=2):
    """How the undersides of a round form's steps are painted and lit, so that they show no dark lines where the body leans
    and is seen from behind, as in a rush (2.229.0): returns the colours, and sets f.lit.

    A round form is made of steps, and where it draws in going down each of them shows its underside, in shade: a dark line
    across a chest or a back that leans, broken into dots where it is thinner than a pixel. The underside of a step no deeper
    than deep blocks, over a wall of its own piece and material, takes the colour of the upright face over its edge and is
    lit as that one is. (What overhangs something else, a pad, a belt, keeps its shade, and so does a face: its limb 'head'.)"""
    limb = np.array([''] + [p.limb for p in f.s.parts[1:]])[f.part]
    f.lit = f.d.copy()
    down = np.flatnonzero((f.d == DOWN) & (limb != 'head'))
    kind = np.column_stack([f.part, f.piece, f.mat])

    def walk(side, turn):
        """Going on over the undersides towards that side: the upright face where the surface turns so, and how far on."""
        at, on, found = down.copy(), np.zeros(len(down), int), np.full(len(down), -1)
        for step in range(deep):
            here = at >= 0
            to, how = np.where(here, f.beside[at, side], -1), np.where(here, f.turn[at, side], -1)
            hit = (to >= 0) & (how == turn)
            found[hit], on[hit] = to[hit], step
            at = np.where((to >= 0) & (how == 0), to, -1)
        return found, on

    best, tone, lit = np.full(len(down), deep + 1), np.full(len(down), -1), np.zeros(len(down), int)
    for way in (FRONT, BACK, OUT, IN):
        side = {IN: 0, OUT: 1, FRONT: 2, BACK: 3}[way]
        edge, a = walk(side, 2)
        wall, b = walk(side ^ 1, 1)
        ok = (edge >= 0) & (wall >= 0) & (a + b + 1 < best)
        ok &= (kind[edge] == kind[down]).all(1) & (kind[wall] == kind[down]).all(1)
        best[ok], tone[ok], lit[ok] = (a + b + 1)[ok], edge[ok], way
    on = tone >= 0
    rgb = rgb.copy()
    rgb[down[on]] = rgb[tone[on]]
    f.lit[down[on]] = lit[on]
    return rgb


# ---------------------------------------------------------------- the rectangles and the texture
def cover(mask, never, full=.4, small=40):
    """Rectangles (row0, row1, col0, col1) over every True cell of a mask, each True cell in just one: a rectangle may lie
    over cells that are not (they stay clear) while they are not too many (full: the least share covered; small: a
    rectangle this small is never split for them), but over none of the cells of never."""
    out = []
    total = np.pad(np.cumsum(np.cumsum(never, 0), 1), ((1, 0), (1, 0)))

    def nevers(r0, r1, c0, c1):
        return total[r1, c1] - total[r0, c1] - total[r1, c0] + total[r0, c0]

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
        crossed = nevers(r0, r1, c0, c1) > 0
        if not crossed and (h * w <= small or m.sum() >= full * h * w):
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
            if crossed and len(area):
                # the cut that leaves the fewest of them inside the two halves' bounds
                b1, b2 = (lo1[:-1], np.maximum(hi1[:-1], lo1[:-1])), (lo2[1:], np.maximum(hi2[1:], lo2[1:]))
                if axis == 0:
                    left = nevers(r0, r0 + cut, c0 + b1[0], c0 + b1[1]) + nevers(r0 + cut, r1, c0 + b2[0], c0 + b2[1])
                else:
                    left = nevers(r0 + b1[0], r0 + b1[1], c0, c0 + cut) + nevers(r0 + b2[0], r0 + b2[1], c0 + cut, c1)
                area = area + 8.0 * left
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
    """Every plane of every part's faces as rectangles with their picture on the atlas: a list of (part, way, the way it is
    lit as, plane, columns from-to, rows from-to, how far it reaches past its first and last row and column, picture), columns
    and rows in blocks along the plane's axes (PLANE).

    So that nothing shows between two of them a surface goes on a cell under the blocks that rise from it, and every picture
    has a texel more on each side: what of its own body goes on there in its plane, or where nothing does the edge's own
    colour (the two faces that meet there cross). A rectangle reaches LAP into them, on a side where a block rises UNDER
    (and there it is clear where nothing goes on: so far out it would show). Nobody sees what goes on under a block (from before the block
    covers it, and the game does not draw a face's back), but where the block ends with that cell its far end would show, a
    hair past the block's own side: no rectangle lies over such a cell. Nor does one of a part whose faces lie outside its
    blocks over a cell that is not its own: at an edge inside a picture they would not cross.

    A part that shines shares no colour with its neighbours, or a line of theirs would shine round it in the dark: its edge
    is clear, and the surface it lies in goes on under it by LAP (build puts it a hair before that surface)."""
    s = faces.s
    out = []
    cells = np.column_stack([faces.i, faces.j, faces.k])
    at = np.full(s.shape + (6,), -1, np.int32)
    at[faces.i, faces.j, faces.k, faces.d] = np.arange(len(faces))
    middle = np.array([False] + [p.middle for p in s.parts[1:]])
    shines = np.array([False] + [p.shines for p in s.parts[1:]])
    limb = np.array([''] + [p.limb for p in s.parts[1:]])
    key = (faces.part.astype(np.int64) * 6 + faces.d) * 8 + faces.lit
    axis_of = np.array([w[0] for w in WAYS])
    plane = cells[np.arange(len(faces)), axis_of[faces.d]]
    order = np.lexsort((plane, key))
    k2 = key[order] * 1000 + plane[order]
    starts = np.flatnonzero(np.r_[True, k2[1:] != k2[:-1]])
    for a, b in zip(starts, np.r_[starts[1:], len(order)]):
        sel = order[a:b]
        part, d, lit_as, level = (int(x[sel[0]]) for x in (faces.part, faces.d, faces.lit, plane))
        (axis, sign), (cu, cv) = WAYS[d], PLANE[d]
        u, v = cells[sel, cu], cells[sel, cv]
        u0, v0 = u.min() - 1, v.min() - 1
        shape = (v.max() - v0 + 2, u.max() - u0 + 2)
        own = np.zeros(shape, bool)
        own[v - v0, u - u0] = True
        pic = np.zeros(shape + (4,), np.uint8)
        pic[v - v0, u - u0, :3] = rgb[sel]
        pic[v - v0, u - u0, 3] = 255
        # the block behind each cell of the plane and the one before it (the body's other half its mirror)
        gv, gu = np.mgrid[0:shape[0], 0:shape[1]]
        c = np.zeros(shape + (3,), int)
        c[..., axis], c[..., cu], c[..., cv] = level, gu + u0, gv + v0
        ahead = c.copy()
        ahead[..., axis] += sign
        behind, before = (_look(s, x.reshape(-1, 3), s.part).reshape(shape) for x in (c, ahead))
        # what goes on under a block that rises: the colour of the cell it goes on from (a face may be carried by another
        # part than its block, as the eyes are)
        under = ~own & (faces.one[before] == faces.one[int(s.part[tuple(cells[sel[0]])])])
        closed = under.copy()
        for dv, du in ((0, 1), (0, -1), (1, 0), (-1, 0)):
            closed &= shifted(shifted(own | under, 0, dv, False), 1, du, False)
        near = pic.astype(np.int32)                             # (what is its own alone)
        ways = ((0, 1), (0, -1), (1, 0), (-1, 0), (1, 1), (1, -1), (-1, 1), (-1, -1))
        for dv, du in ways[:4] if shines[part] else ways:       # (past a shining one's corners a dot of it would shine)
            from_ = shifted(shifted(near, 0, dv), 1, du)
            put = under & (from_[..., 3] > 0) & (pic[..., 3] == 0) & shifted(shifted(own, 0, dv, False), 1, du, False)
            pic[put] = from_[put]
        # and beyond a rectangle's edge what the body's other parts, or its other half, show in the same plane. (Not another
        # body's: that moves on its own, and its colour would go along on this one's edge as a line of dots)
        f = _look(s, c.reshape(-1, 3), at[..., d], -1).reshape(shape)
        mirrored = (c[..., 0] < 0) & ~middle[behind] & s.half
        other = (f >= 0) & ~mirrored & ~own & (not shines[part])
        lit = other & shines[faces.part[f]]
        other &= faces.one[faces.part[f]] == faces.one[part]
        edge = pic.copy()
        edge[other, :3], edge[other, 3] = rgb[f[other]], 255
        bare = edge[..., 3] == 0
        if not shines[part]:
            for dv, du in ways[:4]:
                from_ = shifted(shifted(near, 0, dv), 1, du)
                put = (from_[..., 3] > 0) & (edge[..., 3] == 0)
                edge[put] = from_[put]
        never = (under & ~closed & (pic[..., 3] > 0)) | lit
        # a block rises there: its own body's, or another's of its limb (an arm out of its shoulder pad)
        rises = (under & (pic[..., 3] > 0)) | (bare & (edge[..., 3] > 0) & (before > 0) & (limb[before] == limb[part]))
        pic[never] = 0
        far = bare & ~rises
        sink = s.parts[part].sink
        for r0, r1, c0, c1 in cover(own, never, *((1.0, 0) if sink is not None and sink < 0 else ())):
            tile = edge[r0 - 1:r1 + 1, c0 - 1:c1 + 1].copy()
            tile[1:-1, 1:-1] = pic[r0:r1, c0:c1]
            laps = []
            for row, col, side, last in ((r0 - 1, slice(c0, c1), (0, slice(1, -1)), (r0, slice(c0, c1))),
                                         (r1, slice(c0, c1), (-1, slice(1, -1)), (r1 - 1, slice(c0, c1))),
                                         (slice(r0, r1), c0 - 1, (slice(1, -1), 0), (slice(r0, r1), c0)),
                                         (slice(r0, r1), c1, (slice(1, -1), -1), (slice(r0, r1), c1 - 1))):
                # (where nothing goes on, the colour of its own cell there: not of the cell beside that, a stud's say, which
                # would show along the edge as a short line)
                if not shines[part]:
                    tile[side][bare[row, col]] = pic[last][bare[row, col]]
                # (past a clear cell of its edge nothing: what goes on beyond it is another's, or a line in the air)
                tile[side][pic[last][..., 3] == 0] = 0
                laps.append(UNDER if rises[row, col].any() else LAP)
                if laps[-1] == UNDER:
                    tile[side][far[row, col]] = 0
            if cv == 1:
                tile = tile[::-1]           # upright faces: the picture's top row is the highest
            out.append((part, d, lit_as, level, (int(u0 + c0), int(u0 + c1)), (int(v0 + r0), int(v0 + r1)), laps,
                        atlas.add(np.ascontiguousarray(tile))))
    return out


def swap(bone):
    return ('left_' + bone[6:]) if bone.startswith('right_') else bone


def build(sculpt, faces, rgb, normals, size, more=(), loose=()):
    """The body as arrays: positions and normals (geo frame), texture places, bones and weights per vertex, quads, and the
    texture. normals[d]: the normal the game lights a face that is lit as one looking the way d by (a, y, z). more: further
    grids drawn with it ((sculpt, faces, rgb) each); loose: flat rectangles that lie on no grid (plate)."""
    atlas = Atlas(*size)
    laid = [(s, rectangles(f, c, atlas)) for s, f, c in ((sculpt, faces, rgb), *more)]
    flat = [(p, atlas.add(np.pad(p['picture'], ((1, 1), (1, 1), (0, 0)), 'edge'))) for p in loose]
    places = atlas.pack()
    ground = min(f.j.min() for f in (faces, *(m[1] for m in more))) * STEP
    height = (max(f.j.max() for f in (faces, *(m[1] for m in more))) + 1) * STEP
    pos, nor, uv, wei, quads = [], [], [], [], []
    count = 0
    for s, rects in laid:
        origin = (s.a0, 0.0, s.z0)
        for part, d, lit_as, plane, (u0, u1), (v0, v1), laps, pic in rects:
            p = s.parts[part]
            axis, sign = WAYS[d]
            cu, cv = PLANE[d]
            level = plane + (1 if sign > 0 else 0)
            pull = 0 if axis == 1 else PULL / 2 if p.shines else PULL
            rows, cols = [v0, v1], [u0, u1]
            for e0, e1 in p.bends:
                lo, hi = (math.floor((e0 - origin[p.axis]) / STEP - 1e-6), math.ceil((e1 - origin[p.axis]) / STEP + 1e-6))
                rows += [r for r in range(lo, hi + 1) if v0 < r < v1 and cv == p.axis]
                cols += [c for c in range(lo, hi + 1) if u0 < c < u1 and cu == p.axis]
            rows, cols = sorted(set(rows)), sorted(set(cols))
            x, y = places[pic]
            ring = []
            for r in rows:
                v = r + (laps[1] * (r == v1) - laps[0] * (r == v0)) / STEP
                if cv == 1:
                    v = min(max(v, ground / STEP), height / STEP)
                for k in cols:
                    u = k + (laps[3] * (k == u1) - laps[2] * (k == u0)) / STEP
                    c = [0.0] * 3
                    c[axis], c[cu], c[cv] = level * STEP - sign * pull, u * STEP, v * STEP
                    ring.append((c[0] + s.a0, c[1], c[2] + s.z0))
                    uv.append(((x + 1 + u - u0) / atlas.w, (y + 1 + ((v1 - v) if cv == 1 else (v - v0))) / atlas.h))
            q = np.array(ring)
            n = len(cols)
            strips = [(n * r + c, n * r + c + 1, n * r + n + c + 1, n * r + n + c) for r in range(len(rows) - 1) for c in range(n - 1)]
            # the way round that faces outwards
            a, b, c = (q[i] for i in strips[0][:3])
            out = np.zeros(3)
            out[axis] = sign
            flip = np.cross(b - a, c - a) @ out < 0
            geo = q * np.array([-1, 1, 1])
            shares = p.weights(geo)
            if axis != 1 and not p.shines:
                q[:, axis] -= sign * ((sum(w * SINK.get(b, PULL) for b, w in shares.items()) if p.sink is None else p.sink) - PULL)
            top = sorted(shares, key=lambda b: -float(np.max(shares[b])))
            w = np.stack([shares[b] for b in top], 1)
            for side in (0, 1) if s.half else (0,):
                mirror = np.array([-1.0, 1, 1]) if side == 0 else np.array([1.0, 1, 1])
                pos.append(q * mirror)
                nor.append(np.repeat((np.asarray(normals[lit_as], dtype=np.float64) * mirror)[None], len(q), 0))
                if side == 1:
                    uv += uv[-len(q):]
                wei.append([{(b if side == 0 else swap(b)): float(w[r, c]) for c, b in enumerate(top) if w[r, c] > 1e-4} for r in range(len(q))])
                turn = flip != (side == 0)
                quads += [tuple(count + v for v in ((s0, s3, s2, s1) if turn else (s0, s1, s2, s3))) for s0, s1, s2, s3 in strips]
                count += len(q)
    for p, pic in flat:
        x, y = places[pic]
        h, w = p['picture'].shape[:2]
        pos.append(np.asarray(p['corners'], dtype=np.float64))
        nor.append(np.repeat(np.asarray(p['normal'], dtype=np.float64)[None], 4, 0))
        uv += [((x + 1 + u * w) / atlas.w, (y + 1 + v * h) / atlas.h) for u, v in ((0, 0), (1, 0), (1, 1), (0, 1))]
        wei.append([{p['bone']: 1.0}] * 4)
        quads.append(tuple(count + v for v in range(4)))
        count += 4
    pos, nor, uv = np.concatenate(pos), np.concatenate(nor), np.array(uv)
    nor /= np.linalg.norm(nor, axis=1, keepdims=True)
    return dict(pos=pos, nor=nor, uv=uv, weights=[w for part in wei for w in part], quads=np.array(quads, np.int64), atlas=atlas,
                rects=sum(len(r) * (2 if s.half else 1) for s, r in laid) + len(flat))


def plate(corners, picture, bone, normal):
    """A flat rectangle that lies on no grid (an eyelid), its back not drawn: its corners as it is looked at (upper left,
    upper right, lower right, lower left; geo frame, where who looks at the face sees its right side on their left), what is
    on it (h x w x 4), the bone that carries it."""
    return dict(corners=corners, picture=np.ascontiguousarray(picture, np.uint8), bone=bone, normal=normal)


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
    return (f'{len(pos)} vertices, {len(body["quads"])} quads of {body["rects"]} rectangles, {len(names)} bones; texture '
            f'{atlas.w}x{atlas.h} used to row {atlas.used}, {len(atlas.order)} pictures; {hi[1]:.2f} units tall, '
            f'{hi[0] - lo[0]:.2f} across, {hi[2] - lo[2]:.2f} deep, from {lo[1]:.2f}')
