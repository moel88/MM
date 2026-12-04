"""(2.165.0) Light baked into a body built from a skin (tools/stand/skin_body.py): ambient occlusion.

The game lights a model by its faces' normals alone, so a block-built body reads flat: the raised armour's edges, the
gap between the legs, the hair's locks all one tone where they meet. Here every face is shaded where the body's own
blocks hide the sky from it: from points on a lattice a quarter of a unit across on each face, rays go out over the
half of the sky the face looks at and meet the body's blocks (a grid of eighths of a unit), the nearer the darker. A
limb's blocks shade another limb less (CROSS): they move apart in the stances, a shade cast where they are still at rest
would stay where it no longer belongs. The shade is each vertex's (a byte in the file, client/stand/GoldExperienceMesh
multiplies its colour by it), so each face is split where its shade bends (a face lying flat in one colour is one
rectangle in the file before: it is cut only as finely as its shade needs), and the faces of the skin's base hidden
under the part's own raised layer are left out.

A face is split only where it stays whole as the body bends: a face carried by one bone (or rigidly) is split anywhere;
one that bends with its part (a joint's span) keeps every row it was cut at (rows the faces it meets share, so that no
gap opens) and is split across them only; one carried along a chain that blends from piece to piece (a lock of hair) is
not split at all, its corners shaded.
"""
import math

import numpy as np

VOXEL = .125           # the blocks' grid the rays meet (units)
LATTICE = .25          # how far apart the shade is sampled on a face (units)
TOLERANCE = .028       # how far the shade inside a rectangle may stray from the blend of its corners
REACH = np.array([.14, .26, .4, .56, .76, 1.0, 1.3, 1.65, 2.05, 2.5])   # where along each ray the blocks are looked for
FALL = 1 - .6 * np.clip((REACH - .45) / (2.5 - .45), 0, 1) ** 1.2       # how much a block that far hides
STRENGTH = .95         # the shade where the sky is all hidden: 1 - STRENGTH * the share hidden
FLOOR = .26            # never darker than this
CROSS = .55            # how much another limb's block hides
LIMBS = ('head', 'right_arm', 'left_arm', 'right_leg', 'left_leg')
CLASS = {'torso': 1, 'head': 2, 'right_arm': 3, 'left_arm': 4, 'right_leg': 5, 'left_leg': 6}


def _directions(n=96):
    """Points spread evenly over a sphere: a Fibonacci lattice over the half of it at +x, and each one's mirror at -x (so
    that the body's two sides, each other's mirror, are shaded alike; none on x = 0 itself, which the mirror would not
    keep on the grid's same side)."""
    i = np.arange(n) + .5
    y = 1 - 2 * i / n
    r = np.sqrt(1 - y * y)
    phi = math.pi * (3 - math.sqrt(5)) * i
    d = np.column_stack([r * np.cos(phi), y, r * np.sin(phi)])
    d[:, 0] = np.maximum(np.abs(d[:, 0]), 2e-3)
    d /= np.linalg.norm(d, axis=1)[:, None]
    return np.concatenate([d, d * np.array([-1.0, 1, 1])])


DIRECTIONS = _directions()


def limbs(skeleton):
    """Each bone's limb (the head, an arm, a leg, or the torso): the bone itself or the first of its parents that is one."""
    parent = {n: p for n, p, _ in skeleton}
    out = {}
    for n in parent:
        b = n
        while b is not None and b not in LIMBS:
            b = parent[b]
        out[n] = CLASS[b or 'torso']
    return out


def _main_bone(w):
    return max(w.items(), key=lambda kv: kv[1])[0]


def _same(w1, w2):
    keys = {k for k, v in w1.items() if v > 1e-4} | {k for k, v in w2.items() if v > 1e-4}
    return all(abs(w1.get(k, 0.0) - w2.get(k, 0.0)) < 1e-6 for k in keys)


class Voxels:
    """The body's blocks at rest on a grid of VOXEL: which limb each cell is part of (0 none), and which solid (its
    weights) fills it alone (-1 none, -2 more than one): a face under a solid carried exactly as it is hides."""

    def __init__(self, lo, hi):
        self.origin = np.floor(np.asarray(lo) / VOXEL) * VOXEL - 2 * VOXEL
        top = np.ceil(np.asarray(hi) / VOXEL) * VOXEL + 2 * VOXEL
        self.shape = tuple(int(round(v)) for v in (top - self.origin) / VOXEL)
        self.cls = np.zeros(self.shape, np.uint8)
        self.own = np.full(self.shape, -1, np.int32)

    def _claim(self, sl, cls, wid):
        c = self.cls[sl]
        c[c == 0] = cls
        o = self.own[sl]
        free = o == -1
        o[free] = wid
        o[~free & (o != wid)] = -2

    def box(self, lo, hi, cls, wid):
        """A box of the geo frame: every cell whose middle is in it."""
        lo, hi = np.asarray(lo, dtype=np.float64), np.asarray(hi, dtype=np.float64)
        i0 = np.ceil((lo - self.origin) / VOXEL - .5 - 1e-9).astype(int)
        i1 = np.floor((hi - self.origin) / VOXEL - .5 + 1e-9).astype(int)
        i0 = np.maximum(i0, 0)
        i1 = np.minimum(i1, np.array(self.shape) - 1)
        if np.any(i1 < i0):
            return
        self._claim(tuple(slice(a, b + 1) for a, b in zip(i0, i1)), cls, wid)

    def points(self, pts, cls, wid):
        """Every cell a point of pts lies in (blocks on a turned grid, sampled)."""
        idx = np.floor((pts - self.origin) / VOXEL).astype(np.int64)
        ok = np.all((idx >= 0) & (idx < np.array(self.shape)), axis=1)
        idx = np.unique(idx[ok], axis=0)
        if not len(idx):
            return
        sl = (idx[:, 0], idx[:, 1], idx[:, 2])
        c = self.cls[sl]
        self.cls[sl] = np.where(c == 0, cls, c)
        o = self.own[sl]
        self.own[sl] = np.where(o == -1, wid, np.where(o == wid, wid, -2))

    def look(self, pts):
        """(limb, solid) of the cells the points lie in: (0, -1) outside the grid."""
        idx = np.floor((pts - self.origin) / VOXEL).astype(np.int64)
        ok = np.all((idx >= 0) & (idx < np.array(self.shape)), axis=-1)
        idx = np.where(ok[..., None], idx, 0)
        sl = (idx[..., 0], idx[..., 1], idx[..., 2])
        return np.where(ok, self.cls[sl], 0), np.where(ok, self.own[sl], -1)


def build_voxels(mesh, limb_of):
    """The grid of a mesh's recorded solids (Mesh.solids: boxes and blocks on grids), each solid's limb that of the bone
    carrying most of its middle, and its weights numbered (the same function, the same number)."""
    lo, hi = np.full(3, np.inf), np.full(3, -np.inf)
    for s in mesh.solids:
        a, b = s['bounds']
        lo, hi = np.minimum(lo, a), np.maximum(hi, b)
    vox = Voxels(lo, hi)
    wids = {}

    def wid_of(fn):
        return wids.setdefault(id(fn), len(wids))
    for s in mesh.solids:
        wid = wid_of(s['weights'])
        if s['kind'] == 'box':
            (x0, y0, z0), (x1, y1, z1) = s['lo'], s['hi']
            # a box's limb row by row (a leg's top is the hips')
            ys = np.arange(y0, y1, .5)
            for y in ys:
                w = s['weights'](np.array([(x0 + x1) / 2, y + .25, (z0 + z1) / 2]))
                vox.box((x0, y, z0), (x1, min(y1, y + .5), z1), limb_of[_main_bone(w)], wid)
            continue
        origin, axes, grid, cells = s['origin'], s['axes'], s['grid'], s['cells']
        if not cells:
            continue
        gx, gy, gz = (np.asarray(g, dtype=np.float64) for g in grid)
        c = np.array(cells, dtype=np.int64)
        lo3 = np.column_stack([gx[c[:, 0]], gy[c[:, 1]], gz[c[:, 2]]])
        hi3 = np.column_stack([gx[c[:, 0] + 1], gy[c[:, 1] + 1], gz[c[:, 2] + 1]])
        mid = origin + (lo3 + hi3) / 2 @ axes.T
        main = [limb_of[_main_bone(s['weights'](m))] for m in mid]
        aligned = np.allclose(np.abs(axes), np.round(np.abs(axes))) and np.allclose(np.abs(axes).sum(0), 1)
        if aligned:
            a = origin + lo3 @ axes.T
            b = origin + hi3 @ axes.T
            for k in range(len(c)):
                vox.box(np.minimum(a[k], b[k]), np.maximum(a[k], b[k]), main[k], wid)
        else:
            size = (hi3 - lo3).max()
            n = max(2, int(math.ceil(size / (VOXEL / 2))))
            f = (np.arange(n) + .5) / n
            fr = np.stack(np.meshgrid(f, f, f, indexing='ij'), -1).reshape(-1, 3)
            for limb in set(main):
                pick = np.array([m == limb for m in main])
                pts = lo3[pick][:, None, :] + (hi3 - lo3)[pick][:, None, :] * fr[None]
                vox.points(origin + pts.reshape(-1, 3) @ axes.T, limb, wid)
    return vox, wid_of


def occlusion(vox, pts, normals, limb, lift):
    """The shade at points (n x 3) facing normals (n x 3), each of a limb (n), the rays starting lift (n) off the face."""
    out = np.ones(len(pts))
    keys = np.round(normals, 3)
    groups = {}
    for i, k in enumerate(map(tuple, keys)):
        groups.setdefault(k, []).append(i)
    for k, idx in groups.items():
        idx = np.array(idx)
        n = np.asarray(k, dtype=np.float64)
        n /= np.linalg.norm(n)
        cos = DIRECTIONS @ n
        use = cos > .08
        d, w = DIRECTIONS[use], cos[use]
        for start in range(0, len(idx), 1500):
            part = idx[start:start + 1500]
            p = pts[part] + n * lift[part][:, None]
            ray = p[:, None, None, :] + d[None, :, None, :] * REACH[None, None, :, None]
            cls, _ = vox.look(ray)
            own = limb[part][:, None, None]
            hit = np.where(cls == 0, 0.0, np.where(cls == own, 1.0, CROSS))
            occ = (hit * FALL[None, None, :]).max(-1)
            share = (occ * w[None, :]).sum(1) / w.sum()
            out[part] = np.clip(1 - STRENGTH * share, FLOOR, 1)
    # as the file keeps it (a byte): faces each other's mirror split alike
    return np.round(out * 255) / 255


def _bilinear(c, s, t):
    """A point of a four-cornered face (a, b above d, c: corners c[0..3]) at s along a-b and t along a-d."""
    a, b, cc, d = c
    s, t = np.asarray(s)[..., None], np.asarray(t)[..., None]
    return (1 - t) * ((1 - s) * a + s * b) + t * ((1 - s) * d + s * cc)


def _lattice(L, step):
    n = max(1, int(math.ceil(L / step - 1e-6)))
    return np.linspace(0, 1, n + 1)


def plan(rect):
    """How a face is sampled and split: (s values, t values, mandatory rows, splittable)."""
    a, b, c, d = rect['corners']
    w = rect['weights']
    corner_w = [w(p) for p in (a, b, c, d)]
    rigid = all(_same(corner_w[0], x) for x in corner_w[1:])
    cuts = []
    top, bot = a[1], d[1]
    if abs(top - bot) > 1e-9:
        for y in sorted(rect['cuts'], reverse=True):
            t = (top - y) / (top - bot)
            if 1e-4 < t < 1 - 1e-4:
                cuts.append(t)
    if not rect['ao']:
        return np.array([0.0, 1.0]), np.array([0.0] + cuts + [1.0]), set(), False
    if rigid:
        s = _lattice(np.linalg.norm(b - a), LATTICE)
        t = _lattice(np.linalg.norm(d - a), LATTICE)
        t = np.unique(np.round(np.concatenate([t, cuts]), 9))
        return s, t, set(), True
    if rect['cuts']:
        s = _lattice(np.linalg.norm(b - a), LATTICE)
        t = np.unique(np.round(np.concatenate([_lattice(np.linalg.norm(d - a), LATTICE), cuts]), 9))
        must = {int(np.argmin(np.abs(t - x))) for x in cuts}
        return s, t, must, True
    return np.array([0.0, 1.0]), np.array([0.0] + cuts + [1.0]), set(), False


def bake(mesh, skeleton):
    """Shades and splits every face recorded on the mesh (Mesh.rects) and lays them on it as quads (Mesh.quads, each
    vertex's shade in Mesh.shade)."""
    limb_of = limbs(skeleton)
    vox, wid_of = build_voxels(mesh, limb_of)
    plans, nodes, nrm, lim, lift, offs = [], [], [], [], [], []
    total = 0
    for r in mesh.rects:
        s, t, must, split = plan(r)
        S, T = np.meshgrid(s, t)
        P = _bilinear(r['corners'], S, T)
        mid = _bilinear(r['corners'], .5, .5)
        limb = limb_of[_main_bone(r['weights'](mid))]
        n = np.asarray(r['normal'], dtype=np.float64)
        aligned = np.max(np.abs(n)) > .999
        plans.append((s, t, must, split, limb, aligned))
        offs.append(total)
        k = P.shape[0] * P.shape[1]
        nodes.append(P.reshape(-1, 3))
        nrm.append(np.repeat(n[None], k, 0))
        lim.append(np.full(k, limb))
        lift.append(np.full(k, .07 if aligned else .22))
        total += k
    nodes, nrm, lim, lift = (np.concatenate(x) for x in (nodes, nrm, lim, lift))
    shade = occlusion(vox, nodes, nrm, lim, lift)
    for r, (s, t, must, split, limb, aligned), off in zip(mesh.rects, plans, offs):
        ns, nt = len(s), len(t)
        sh = np.ones((nt, ns)) if not r['ao'] else shade[off:off + ns * nt].reshape(nt, ns)
        hidden = _hidden(vox, r, s, t, wid_of) if (r['ao'] and split) else np.zeros((nt - 1, ns - 1), bool)
        if split:
            pieces = _split(r, sh, s, t, must, hidden)
        else:
            pieces = [(j, j, 0, ns - 2) for j in range(nt - 1)]
        _emit(mesh, r, s, t, sh, pieces)


def _hidden(vox, r, s, t, wid_of):
    """The lattice's cells of a face hidden under a solid carried exactly as the face is (the skin's base under its raised
    layer): five points of each, a little and further out of the face, all in that solid."""
    wid = wid_of(r['weights'])
    n = np.asarray(r['normal'], dtype=np.float64)
    sm, tm = (s[:-1] + s[1:]) / 2, (t[:-1] + t[1:]) / 2
    ds, dt = (s[1:] - s[:-1]) * .3, (t[1:] - t[:-1]) * .3
    out = np.ones((len(tm), len(sm)), bool)
    Sm, Tm = np.meshgrid(sm, tm)
    DS, DT = np.meshgrid(ds, dt)
    for fs, ft in ((0, 0), (-1, -1), (1, -1), (1, 1), (-1, 1)):
        P = _bilinear(r['corners'], Sm + fs * DS, Tm + ft * DT)
        for e in (.07, .2):
            _, own = vox.look(P + n * e)
            out &= own == wid
    return out


def _reverse(p, q):
    """Whether a face's side from p to q is grown from q instead (a face and its mirror, x for -x, grown alike): along
    x from the body's middle out ('mid' across it, the middle at its middle), else along z forwards from behind, else
    along y downwards."""
    v = q - p
    if abs(v[0]) > 1e-6:
        if abs(p[0] + q[0]) < 1e-6 and abs(p[0]) > 1e-6:
            return 'mid'
        return abs(p[0]) > abs(q[0]) + 1e-9
    if abs(v[2]) > 1e-6:
        return v[2] < 0
    return v[1] > 0


def _split(r, sh, s, t, must, hidden):
    """A face's rectangles (_merge), grown the same way on a face and on its mirror (_reverse), so that the body's two
    sides are split alike."""
    a, b, c, d = r['corners']
    flip = _reverse(a, d) is True
    if flip:
        sh, t, hidden = sh[::-1], 1 - t[::-1], hidden[::-1]
        must = {len(t) - 1 - j for j in must}
    pieces = _split_across(sh, s, t, must, hidden, _reverse(a, b))
    if flip:
        R = len(t) - 1
        pieces = [(R - 1 - j1, R - 1 - j0, i0, i1) for j0, j1, i0, i1 in pieces]
    return pieces


def _split_across(sh, s, t, must, hidden, rev):
    ns = len(s)
    if rev == 'mid':
        mid = int(np.argmin(np.abs(s - .5)))
        if abs(s[mid] - .5) < 1e-9 and 0 < mid < ns - 1:
            left = _merge(sh[:, :mid + 1][:, ::-1], 1 - s[:mid + 1][::-1] * 2, t, must, hidden[:, :mid][:, ::-1])
            right = _merge(sh[:, mid:], (s[mid:] - s[mid]) * 2, t, must, hidden[:, mid:])
            return ([(j0, j1, mid - 1 - i1, mid - 1 - i0) for j0, j1, i0, i1 in left]
                    + [(j0, j1, i0 + mid, i1 + mid) for j0, j1, i0, i1 in right])
        rev = False
    if rev:
        out = _merge(sh[:, ::-1], 1 - s[::-1], t, must, hidden[:, ::-1])
        C = ns - 1
        return [(j0, j1, C - 1 - i1, C - 1 - i0) for j0, j1, i0, i1 in out]
    return _merge(sh, s, t, must, hidden)


def _merge(sh, s, t, must, hidden):
    """The face's lattice cells grown into rectangles (rows j0..j1, columns i0..i1) whose shade the blend of their corners
    gives within TOLERANCE (along the rows, then down them, never across a row that must stay), the hidden cells left out."""
    nt, ns = sh.shape
    R, C = nt - 1, ns - 1
    taken = hidden.copy()
    out = []

    def fits(j0, j1, i0, i1):
        if i1 == i0 and j1 == j0:
            return True
        ss = (s[i0:i1 + 2] - s[i0]) / (s[i1 + 1] - s[i0])
        tt = (t[j0:j1 + 2] - t[j0]) / (t[j1 + 1] - t[j0])
        a, b = sh[j0, i0], sh[j0, i1 + 1]
        c, d = sh[j1 + 1, i1 + 1], sh[j1 + 1, i0]
        SS, TT = np.meshgrid(ss, tt)
        blend = (1 - TT) * ((1 - SS) * a + SS * b) + TT * ((1 - SS) * d + SS * c)
        return np.max(np.abs(blend - sh[j0:j1 + 2, i0:i1 + 2])) <= TOLERANCE
    for j in range(R):
        for i in range(C):
            if taken[j, i]:
                continue
            i1 = i
            while i1 + 1 < C and not taken[j, i1 + 1] and fits(j, j, i, i1 + 1):
                i1 += 1
            j1 = j
            while j1 + 1 < R and (j1 + 1) not in must and not taken[j1 + 1, i:i1 + 1].any() and fits(j, j1 + 1, i, i1):
                j1 += 1
            taken[j:j1 + 1, i:i1 + 1] = True
            out.append((j, j1, i, i1))
    return out


def _emit(mesh, r, s, t, sh, pieces):
    corners = r['corners']
    uvs = [np.asarray(u, dtype=np.float64) for u in r['uvs']]
    n = np.asarray(r['normal'], dtype=np.float64)
    made = {}

    def vertex(j, i):
        key = (j, i)
        if key not in made:
            p = _bilinear(corners, s[i], t[j])
            uv = (1 - t[j]) * ((1 - s[i]) * uvs[0] + s[i] * uvs[1]) + t[j] * ((1 - s[i]) * uvs[3] + s[i] * uvs[2])
            made[key] = mesh.vert(p, n, uv, r['weights'](p), float(sh[j, i]))
        return made[key]
    for j0, j1, i0, i1 in pieces:
        q = [vertex(j0, i0), vertex(j0, i1 + 1), vertex(j1 + 1, i1 + 1), vertex(j1 + 1, i0)]
        mesh.quad4(*q)
