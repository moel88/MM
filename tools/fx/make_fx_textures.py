#!/usr/bin/env python3
"""python3 -I tools/fx/make_fx_textures.py [FOLDER] [--preview PNG]

The effect textures (2.167.0): what the textured effect pass (client/vfx/FxTex, shader fx_tex) draws with in place of
flat coloured polygons. All made here from noise and shapes (no images from anywhere), the same bytes every run.

  textures/effect/fx_atlas.png   2048x2048: every shape. R its light (how hot: the colour comes from a ramp), G the order
                                 in which it wears away (a pixel goes when the wearing passes its value: tips and edges
                                 first, in broken bits), B its ink (the dark edge drawn under the light), A unused (255).
  textures/effect/fx_noise.png   256x256, tiling: R fine noise, G cells, B warped noise, A streaks (detail and flow).
  textures/effect/fx_ramp.png    256x128: one colour ramp per 4 rows (palettes: FxTex.Palette, 32 at most), banded like cel shading.
  effects/fx_atlas.json          where each shape lies in the atlas (pixels) and its proportions.

Everything is drawn twice as large and halved, so its edges are smooth. With FOLDER, writes there and not into the game.
--preview writes a sheet of every shape lit with Star Platinum's palette over a dark and a light ground (for a look).
"""
import json, math, pathlib, sys
import numpy as np
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[2]
args = [a for a in sys.argv[1:] if not a.startswith('--')]
OUT = pathlib.Path(args[0]) if args else ROOT / 'src/main/resources/assets/celestialfall'
PREVIEW = sys.argv[sys.argv.index('--preview') + 1] if '--preview' in sys.argv else None
SS = 2  # drawn this many times larger, then reduced


def smooth(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def below(x, edge, aa):
    """1 where x is under edge, 0 over it, smooth across aa."""
    return 1 - smooth(edge - aa, edge + aa, x)


def grid(w, h=None):
    """Pixel centres as x in [-1, 1] across, y in [-1, 1] up (h rows; y spans h/w of x when not square)."""
    h = h or w
    y, x = np.mgrid[0:h, 0:w].astype(np.float64) + .5
    return x / w * 2 - 1, (1 - y / h * 2) * h / w


# ───────────────────────────── noise ─────────────────────────────

def spectral(n, beta, seed, stretch=(1.0, 1.0)):
    """Tiling noise in 0..1 from random phases, amplitude 1/f^beta; stretch (sx, sy) > 1 makes it long that way."""
    rng = np.random.default_rng(seed)
    fx = np.fft.fftfreq(n)[None, :] * n * stretch[0]
    fy = np.fft.fftfreq(n)[:, None] * n * stretch[1]
    f = np.sqrt(fx ** 2 + fy ** 2)
    f[0, 0] = 1
    amp = 1 / f ** beta
    amp[0, 0] = 0
    v = np.real(np.fft.ifft2(amp * np.exp(1j * rng.uniform(0, 2 * np.pi, (n, n)))))
    return (v - v.min()) / (v.max() - v.min())


def cells(n, count, seed):
    """Tiling Voronoi: (distance to the nearest point / spacing, a random value 0..1 for each cell)."""
    rng = np.random.default_rng(seed)
    pts = rng.random((count, 2)) * n
    vals = rng.random(count)
    shifts = [(dx, dy) for dx in (-n, 0, n) for dy in (-n, 0, n)]
    P = np.concatenate([pts + np.array(s) for s in shifts]).astype(np.float32)
    V = np.tile(vals, len(shifts))
    f1 = np.empty((n, n), np.float32)
    idv = np.empty((n, n), np.float32)
    xs = np.arange(n, dtype=np.float32) + .5
    for row in range(n):
        d = (xs[:, None] - P[None, :, 0]) ** 2 + (row + .5 - P[None, :, 1]) ** 2
        k = np.argmin(d, axis=1)
        f1[row] = np.sqrt(d[np.arange(n), k])
        idv[row] = V[k]
    return f1 / (n / math.sqrt(count)), idv


def sample(img, x, y, wrap=True):
    """Bilinear sample of a 2D array at pixel coordinates (x right, y down)."""
    h, w = img.shape
    x0 = np.floor(x - .5)
    y0 = np.floor(y - .5)
    fx, fy = x - .5 - x0, y - .5 - y0
    x0 = x0.astype(np.int64)
    y0 = y0.astype(np.int64)
    if wrap:
        xa, xb, ya, yb = x0 % w, (x0 + 1) % w, y0 % h, (y0 + 1) % h
    else:
        xa, xb = np.clip(x0, 0, w - 1), np.clip(x0 + 1, 0, w - 1)
        ya, yb = np.clip(y0, 0, h - 1), np.clip(y0 + 1, 0, h - 1)
    top = img[ya, xa] * (1 - fx) + img[ya, xb] * fx
    bot = img[yb, xa] * (1 - fx) + img[yb, xb] * fx
    return top * (1 - fy) + bot * fy


N = 256
FINE = spectral(N, 1.7, 11)
SOFT = spectral(N, 2.4, 12)
STREAK = spectral(N, 1.6, 13, (7.0, .35))  # long one way: streaks
CELL_D, CELL_V = cells(N, 96, 14)
WARP = sample(FINE, np.mgrid[0:N, 0:N][1] + 24 * (SOFT - .5) + .5, np.mgrid[0:N, 0:N][0] + 24 * (spectral(N, 2.4, 15) - .5) + .5)


def polar(img, th, r, around, out, turn=0.0):
    """A tiling noise read round a centre: around times across the full turn, out times per unit of radius."""
    return sample(img, (th / (2 * np.pi) + turn) % 1 * N * around % N, r * N * out % N)


def at(img, x, y, scale, ox=0.0, oy=0.0):
    """A tiling noise read at grid coordinates (scale: tiles per unit)."""
    return sample(img, (x * scale + ox) * N % N, (y * scale + oy) * N % N)


# ───────────────────────────── shapes ─────────────────────────────
# Each returns (R light, G order, B ink) as float arrays at SS times the size asked.

def glow(n):
    x, y = grid(n * SS)
    d = np.hypot(x, y)
    v = np.exp(-(d / .09) ** 2) + .42 * np.exp(-(d / .26) ** 2) + .2 * np.exp(-d / .2)
    v *= below(d, .86, .14)
    R = v / v.max()
    G = np.clip(1 - .95 * d + .18 * (at(FINE, x, y, 1.3) - .5), 0, 1) * (d < 1)
    return R, G, np.zeros_like(R)


def flare(n, seed):
    """A star glint: four long thin rays, four short ones between, a small hot heart."""
    rng = np.random.default_rng(seed)
    x, y = grid(n * SS)
    d = np.hypot(x, y)
    th = np.arctan2(y, x)
    R = np.exp(-(d / .05) ** 2) + .35 * np.exp(-(d / .16) ** 2)
    for k in range(8):
        a = k * np.pi / 4
        long_ = k % 2 == 0
        length = (.98 if long_ else .5) * rng.uniform(.9, 1)
        dth = np.angle(np.exp(1j * (th - a)))
        across = np.abs(np.sin(dth)) * d
        along = np.cos(dth) * d
        width = (.011 if long_ else .008) * (1 - np.clip(along / length, 0, 1)) ** .6 + .002
        ray = np.exp(-(across / width) ** 2) * (along > 0) * np.clip(1 - along / length, 0, 1) ** 1.6
        R = np.maximum(R, (1 if long_ else .6) * ray)
    R = np.clip(R / R.max(), 0, 1)
    G = np.clip(1 - d * 1.05, 0, 1)
    return R, G, np.zeros_like(R)


def burst(n, seed, spikes, second, r0=.3, stub=.9):
    """
    An impact burst drawn as an anime hit: a ring of spikes of uneven length round a disc, their sides drawn in
    (concave, sharp at the tips), a hotter star inside it and a hot heart, light lines down the big spikes and fine
    streaks out through all of it. It wears away from the tips inward in broken bits. Its ink is the same shape a
    little larger (the dark edge round it).
    """
    rng = np.random.default_rng(seed)
    x, y = grid(n * SS)
    r = np.hypot(x, y)
    th = np.arctan2(y, x)
    aa = 2.2 / (n * SS)
    b = r0 * (1 + .07 * np.sin(3 * th + rng.uniform(0, 6.3)) + .05 * np.sin(5 * th + rng.uniform(0, 6.3)))
    base = rng.uniform(0, 2 * np.pi)
    axes = []
    for i in range(spikes):
        a = base + 2 * np.pi * i / spikes + rng.uniform(-.32, .32) * 2 * np.pi / spikes
        L = rng.uniform(.7, .97)
        w = rng.uniform(.3, .48) * 2 * np.pi / spikes
        s = np.clip(1 - np.abs(np.angle(np.exp(1j * (th - a)))) / w, 0, 1)
        b = np.maximum(b, r0 * stub + (L - r0 * stub) * s ** 1.9)
        axes.append((a, L))
    for i in range(second):
        a = base + 2 * np.pi * (i + .5) / second + rng.uniform(-.3, .3) * 2 * np.pi / second
        L = rng.uniform(.42, .62)
        w = rng.uniform(.13, .22) * 2 * np.pi / spikes
        s = np.clip(1 - np.abs(np.angle(np.exp(1j * (th - a)))) / w, 0, 1)
        b = np.maximum(b, r0 * stub + (L - r0 * stub) * s ** 2.3)
    shape = below(r, b, aa)
    bi = r0 * .52 + (b - r0 * stub) * .44
    inner = below(r, bi, aa)
    core = np.exp(-(r / (r0 * .5)) ** 2)
    lines = np.zeros_like(r)
    for a, L in axes:
        dth = np.angle(np.exp(1j * (th - a)))
        dist = np.abs(np.sin(dth)) * r
        on = (np.cos(dth) > 0) * smooth(.04, .2, r) * (1 - smooth(L * .5, L * .9, r))
        lines = np.maximum(lines, np.exp(-(dist / .009) ** 2) * on)
    streak = polar(STREAK.T, th, r, 3, .35, rng.uniform())
    R = shape * (.5 + .12 * (streak - .5)) + inner * .27 + core * .24 + lines * .2 * shape
    ink = .045
    outer = below(r, b + ink, aa)
    q = np.clip(r / np.maximum(b + ink, 1e-3), 0, 1)
    broke = at(CELL_V.astype(np.float64), x, y, 1.7, rng.uniform(), rng.uniform())
    G = np.clip(1.08 - .74 * q - .3 * broke + .1 * (at(FINE, x, y, 2.2) - .5), 0, 1) * outer
    return np.clip(R, 0, 1), G, outer


def ring(n, seed, r0=.8):
    """
    A shock ring: a sharp bright front and light trailing in behind it, its thickness and light uneven round it.
    It wears into arcs. Its ink is a thin dark line round the outside of the front.
    """
    rng = np.random.default_rng(seed)
    x, y = grid(n * SS)
    r = np.hypot(x, y)
    th = np.arctan2(y, x)
    aa = 2.2 / (n * SS)
    t = .045 + .07 * polar(SOFT, th, r * 0, 3, 0, rng.uniform())
    front = below(r, r0, aa)
    trail = np.exp(-np.maximum(r0 - r, 0) / t)
    edge = np.exp(-((r - r0 + .012) / .011) ** 2)
    R = front * trail * (.62 + .38 * polar(FINE, th, r, 6, .2, rng.uniform())) + .42 * edge * front
    G = np.clip(.62 * polar(CELL_V.astype(np.float64).T, th, r * 0, 2, 0, rng.uniform()) + .45 * smooth(r0 - .3, r0, r), 0, 1)
    G *= front * (r > r0 - .5)
    B = below(r, r0 + .03, aa) * smooth(r0 - .07, r0 - .02, r)
    return np.clip(R, 0, 1), G, B


def ring_soft(n, seed, r0=.66):
    """A soft wide ring of pressure (light only), uneven round it."""
    rng = np.random.default_rng(seed)
    x, y = grid(n * SS)
    r = np.hypot(x, y)
    th = np.arctan2(y, x)
    R = np.exp(-((r - r0) / .13) ** 2) * (.7 + .3 * polar(SOFT, th, r, 3, .3, rng.uniform())) * below(r, .97, .03)
    G = np.clip(.55 * polar(SOFT, th, r, 4, .5, rng.uniform()) + .5 * (1 - np.abs(r - r0) / .3), 0, 1) * (r < .99)
    return np.clip(R, 0, 1), G, np.zeros_like(R)


def ring_lines(n, seed, count=84):
    """A ring of radial dashes (speed lines round an impact), each tapered at both ends; each wears away on its own."""
    rng = np.random.default_rng(seed)
    x, y = grid(n * SS)
    r = np.hypot(x, y)
    th = np.arctan2(y, x)
    R = np.zeros_like(r)
    G = np.zeros_like(r)
    for i in range(count):
        a = rng.uniform(0, 2 * np.pi)
        r1 = rng.uniform(.42, .7)
        r2 = min(.97, r1 + rng.uniform(.12, .32))
        w = rng.uniform(.0035, .009)
        dth = np.angle(np.exp(1j * (th - a)))
        dist = np.abs(np.sin(dth)) * r
        u = np.clip((r - r1) / (r2 - r1), 0, 1)
        taper = np.sin(np.pi * u) ** .7 * (np.cos(dth) > 0) * (r > r1) * (r < r2)
        dash = np.exp(-(dist / (w * (.3 + .7 * taper) + 1e-4)) ** 2) * taper * rng.uniform(.55, 1)
        G = np.where(dash > R, rng.uniform(.15, 1), G)
        R = np.maximum(R, dash)
    return np.clip(R, 0, 1), G * (R > .01), np.zeros_like(R)


def smear(w, h, seed):
    """
    The trail behind a strike (u along, tail to head): narrow at its tail, full and rounded at its head, a hot line
    down its middle, streaks along it. It wears away from its tail. Its ink is its edge, a little outside it.
    """
    rng = np.random.default_rng(seed)
    x, y = grid(w * SS, h * SS)
    u = (x + 1) / 2
    v = y / (h / w)
    aa = 2.2 / (h * SS) * 2
    width = .12 + .8 * smooth(0, .92, u) ** .8
    cap = np.sqrt(np.clip(1 - ((u - .86) / .12) ** 2, 0, 1))
    width = np.where(u > .86, width * cap, width) * (u > .02)
    av = np.abs(v)
    body = below(av, width * .82, aa)
    streak = sample(STREAK, (u * 1.4 + rng.uniform()) * N % N, (v * .9 + rng.uniform()) * N % N)
    core = np.exp(-(v / (.2 * width + 1e-3)) ** 2) * smooth(.15, .85, u)
    R = body * (.4 + .34 * (streak - .5) * 2 * smooth(0, .5, u) * .5 + .3 * core + .16 * smooth(.4, .95, u))
    ink = below(av, width * .82 + .09, aa) * (u > .015)
    G = np.clip(.2 + .82 * u - .25 * (1 - streak) + .08 * (at(FINE, x, y, 2) - .5), 0, 1) * ink
    return np.clip(R, 0, 1), G, ink


def limb(w, h, seed, stitched=False):
    """
    (2.181.0) An arm thrown in a rush as anime draws it (Crazy Diamond's beatdown from its own eyes: the clip's arms from
    the frame's edges onto them), u along it from its shoulder's side (the tail, cut off) to its wrist (the head,
    rounded): as wide all along (a little narrower to the wrist), three cel tones lit from its one side (+v: its lit
    half, a pale line along it; its middle; a dark band along its other edge), faint streaks along it. Drawn matte: its
    ink (a little outside it) is its outline. It wears away from its tail.
    (2.213.0, stitched: Stone Free's, the clip's blue arms of thread) A thin seam along it a little toward its lit side,
    sewn across with short stitches, in a darker blue of its own (not black: drawn black they read as a zip).
    """
    rng = np.random.default_rng(seed)
    x, y = grid(w * SS, h * SS)
    u = (x + 1) / 2
    v = y / (h / w)
    aa = 2.2 / (h * SS) * 2
    base = (.7 - .12 * smooth(.2, .9, u)) * smooth(0, .05, u) ** .5 * (u > .01)
    cap = np.where(u > .9, np.sqrt(np.clip(1 - ((u - .9) / .08) ** 2, 0, 1)), 1)
    cap_ink = np.where(u > .9, np.sqrt(np.clip(1 - ((u - .9) / .095) ** 2, 0, 1)), 1)
    width = base * .86 * cap
    av = np.abs(v)
    body = below(av, width, aa)
    across = np.clip(v / (width + 1e-3), -1, 1)
    streak = sample(STREAK, (u * 1.1 + rng.uniform()) * N % N, (v * .7 + rng.uniform()) * N % N)
    # three cel tones (the ramp's bands: lit at .95, the middle at .7, the shadow at .42), a pale line along the lit side
    tone = np.where(across > .1, .95, np.where(across > -.5, .7, .42))
    tone = tone + .1 * np.exp(-((across - .62) / .09) ** 2)
    R = body * np.clip(tone + .06 * (streak - .5), .3, .98)
    if stitched:
        # the seam (along it, from near its tail to before its wrist) and the stitches across it, one every STEP of u
        c, step = .12, .075
        along = (u > .1) & (u < .87)
        seam = (np.abs(across - c) < .045) & along
        k = (u - .1) / step
        cross = (np.abs(k - np.round(k)) * step < .0042) & (np.abs(across - c) < .27) & along
        R = np.where((seam | cross) & (body > .5), .34 * body, R)
    ink = below(av, (base * .86 + .085) * cap_ink, aa) * (u > .008)
    G = np.clip(.15 + .8 * u - .18 * (1 - streak) + .06 * (at(FINE, x, y, 2) - .5), 0, 1) * ink
    return np.clip(R, 0, 1), G, ink


def streak(w, h, seed):
    """A thin streak of air or light (u along): tapered to points at both ends, a hot core; wears from its tail."""
    rng = np.random.default_rng(seed)
    x, y = grid(w * SS, h * SS)
    u = (x + 1) / 2
    v = y / (h / w)
    width = .62 * np.sin(np.pi * np.clip((u - .03) / .94, 0, 1)) ** .65 * (.75 + .25 * u)
    av = np.abs(v)
    body = np.exp(-(av / (width + 1e-3)) ** 2 * 2.6) * (width > .002)
    core = np.exp(-(av / (.28 * width + 1e-3)) ** 2)
    R = .55 * body + .45 * core * body
    G = np.clip(.15 + .85 * u + .1 * (sample(STREAK, (u * 2 + rng.uniform()) * N % N, (v + rng.uniform()) * N % N) - .5), 0, 1) * (body > .01)
    return np.clip(R / max(R.max(), 1e-6), 0, 1), G, np.zeros_like(R)


def spark(w, h):
    """A spark (u along, its head at the right): a round hot head and a tail drawn out behind it; wears from its tail."""
    x, y = grid(w * SS, h * SS)
    u = (x + 1) / 2
    v = y / (h / w)
    head = .84
    width = np.where(u < head, .5 * (np.clip(u, 0, 1) / head) ** 1.5, .5 * np.sqrt(np.clip(1 - ((u - head) / .13) ** 2, 0, 1)))
    av = np.abs(v)
    aa = 2.2 / (h * SS) * 2
    body = below(av, width, aa) * (u > .01)
    core = np.exp(-(av / (.32 * width + 1e-3)) ** 2) * smooth(.3, head, u)
    R = body * (.45 + .55 * core)
    G = np.clip(u * 1.05, 0, 1) * body
    return np.clip(R, 0, 1), G, np.zeros_like(R)


def bolt(w, h, seed):
    """A bolt of lightning (u along): a jagged line with a few branches, a hot core in a glow; wears in pieces along it."""
    rng = np.random.default_rng(seed)
    x, y = grid(w * SS, h * SS)
    u = (x + 1) / 2
    v = y / (h / w)

    def path(p0, p1, rough, depth):
        pts = [np.array(p0), np.array(p1)]
        for _ in range(depth):
            out = [pts[0]]
            for a, b in zip(pts, pts[1:]):
                m = (a + b) / 2
                d = b - a
                nrm = np.array([-d[1], d[0]])
                m = m + nrm * rng.normal(0, rough)
                out += [m, b]
            pts = out
            rough *= .58
        return pts

    main = path((.03, 0), (.97, 0), .28, 6)
    segs = list(zip(main, main[1:]))
    for k in range(3):
        start = main[rng.integers(len(main) // 5, len(main) * 3 // 4)]
        end = start + np.array([rng.uniform(.12, .28), rng.normal(0, .35)])
        end[1] = np.clip(end[1], -.8, .8)
        bp = path(tuple(start), tuple(end), .2, 4)
        segs += list(zip(bp, bp[1:]))
    d = np.full(u.shape, 9.0)
    tag = np.zeros(u.shape)
    for i, (a, b) in enumerate(segs):
        ab = b - a
        L2 = max(ab @ ab, 1e-9)
        t = np.clip(((u - a[0]) * ab[0] + (v - a[1]) * ab[1]) / L2, 0, 1)
        dd = np.hypot(u - a[0] - t * ab[0], v - a[1] - t * ab[1])
        closer = dd < d
        tag = np.where(closer, (a[0] + t * ab[0]), tag)
        d = np.minimum(d, dd)
    R = np.exp(-(d / .016) ** 2) + .42 * np.exp(-(d / .07) ** 2)
    R *= smooth(0, .04, u) * (1 - smooth(.96, 1, u))
    piece = sample(SOFT, (tag * 3 + rng.uniform()) * N % N, np.full(u.shape, rng.uniform() * N))
    G = np.clip(.35 + .65 * piece, 0, 1) * (R > .01)
    return np.clip(R / R.max(), 0, 1), G, np.zeros_like(R)


def puff(n, seed):
    """
    A puff of smoke or dust in cel shading: round lobes, lit from above on one side (three tones), a dark ink edge.
    It wears away from its edges inward and in holes.
    """
    rng = np.random.default_rng(seed)
    x, y = grid(n * SS)
    wx = x + .07 * (at(SOFT, x, y, .9) - .5)
    wy = y + .07 * (at(SOFT, x, y, .9, .37, .61) - .5)
    lobes = [(0, -.05, .42)]
    for k in range(rng.integers(5, 8)):
        a = rng.uniform(0, 2 * np.pi)
        dd = rng.uniform(.18, .38)
        lobes.append((dd * math.cos(a), dd * math.sin(a) * .85 - .05, rng.uniform(.2, .33)))
    F = np.full(x.shape, -9.0)
    shade = np.zeros(x.shape)
    light = np.array([-.5, .7, .5])
    light /= np.linalg.norm(light)
    for cx, cy, cr in lobes:
        px, py = (wx - cx) / cr, (wy - cy) / cr
        f = 1 - np.hypot(px, py)
        z = np.sqrt(np.clip(1 - px * px - py * py, 0, 1))
        lit = px * light[0] + py * light[1] + z * light[2]
        mine = f > F
        shade = np.where(mine, lit, shade)
        F = np.maximum(F, f)
    aa = 2.2 / (n * SS) * 4
    shape = smooth(-aa, aa, F)
    tone = np.where(shade < .18, .34, np.where(shade < .62, .58, .82))
    soft = smooth(.14, .22, shade) * .24 + smooth(.58, .66, shade) * .24 + .34
    tone = np.where(np.abs(shade - .18) < .04, soft, np.where(np.abs(shade - .62) < .04, soft, tone))
    R = shape * tone
    ink = smooth(-aa, aa, F + .06)
    holes = at(CELL_V.astype(np.float64), x, y, 2.4, rng.uniform(), rng.uniform())
    G = np.clip(.3 + .75 * np.clip(F / .45, 0, 1) - .3 * holes + .1 * (at(FINE, x, y, 2) - .5), 0, 1) * ink
    return np.clip(R, 0, 1), G, ink


def blood_splat(n, seed):
    """
    (2.173.0, Crazy Diamond's T: its user's blood) A splash of blood seen square on, matte (B its cover, R its tone in
    the blood palette): an uneven pool in the middle, arms thrown out of it ending in beads, drops flung further; darker
    at its rim (blood dries darker at its edge), a wet gloss up and to the left. It wears from its thin edges and its far
    drops first (G).
    """
    rng = np.random.default_rng(seed)
    x, y = grid(n * SS)
    r = np.hypot(x, y)
    th = np.arctan2(y, x)
    r0 = .34
    # the pool: a circle pushed in and out by a few waves round it, and finer noise along its edge
    edge = np.full(x.shape, r0)
    for k in range(2, 8):
        edge = edge * (1 + rng.uniform(.03, .1) / (k * .5) * np.sin(k * th + rng.uniform(0, 2 * np.pi)))
    edge = edge * (1 + .06 * (polar(FINE, th, r, 3, 1.4) - .5))
    F = edge - r
    # arms thrown out of it, tapering, a bead at the end of each
    for k in range(int(rng.integers(7, 11))):
        a = rng.uniform(0, 2 * np.pi)
        L = r0 * rng.uniform(.45, 1.35)
        w0 = rng.uniform(.03, .06)
        ux, uy = math.cos(a), math.sin(a)
        along = x * ux + y * uy
        across = -x * uy + y * ux
        s = np.clip((along - r0 * .7) / L, 0, 1)
        w = w0 * (1 - .72 * s)
        arm = np.where((along > r0 * .45) & (along < r0 * .7 + L), w - np.abs(across), -9)
        reach = r0 * .7 + L
        bead = w0 * rng.uniform(.9, 1.35) - np.hypot(x - ux * reach, y - uy * reach)
        F = np.maximum(F, np.maximum(arm, bead))
    # drops flung further out
    for k in range(int(rng.integers(10, 16))):
        a = rng.uniform(0, 2 * np.pi)
        d = r0 * rng.uniform(1.25, 2.5)
        rr = rng.uniform(.012, .042)
        F = np.maximum(F, rr - np.hypot(x - d * math.cos(a), y - d * math.sin(a)))
    aa = 2.2 / (n * SS) * 2
    B = smooth(-aa, aa, F)
    inner = np.clip(F / .06, 0, 1)
    tone = .27 + .23 * smooth(0, .5, inner)
    # the gloss: a thin crescent near its upper left rim (a dot in the middle would read as an eye)
    gx, gy = (x + y) * .7071 + r0 * .52, (y - x) * .7071
    gloss = smooth(1, .35, np.hypot(gx / (r0 * .1), gy / (r0 * .36))) * smooth(.02, .07, F)
    tone = tone + .3 * gloss + .06 * (at(SOFT, x, y, 1.6) - .5)
    R = np.clip(tone, .08, 1) * B
    G = np.clip(.25 + .7 * np.clip(F / .12, 0, 1) - .15 * (r > r0 * 1.15) + .1 * (at(FINE, x, y, 2) - .5), .03, 1) * B
    return R, G, B


def blood_drop(w, h, seed):
    """
    (2.173.0) A drop of blood in flight, matte: its round head at the right (u 1), drawn out to a fine tail at the left;
    darker toward its tail, a gloss on its head.
    """
    x, y = grid(w * SS, h * SS)
    hx, hr = .55, .36
    head = hr - np.hypot(x - hx, y)
    s = np.clip((hx - x) / (hx + .95), 0, 1)
    tail = np.where(x < hx, hr * (1 - s) ** 1.6 - np.abs(y), -9)
    F = np.maximum(head, tail)
    aa = 2.2 / (w * SS) * 2
    B = smooth(-aa, aa, F)
    tone = .3 + .24 * (1 - s) * smooth(0, .08, F)
    gloss = smooth(.17, .05, np.hypot(x - hx + .1, y - .12)) * smooth(.01, .04, F)
    R = np.clip(tone + .46 * gloss, .08, 1) * B
    G = np.clip(.2 + .8 * (1 - s) * np.clip(F / .1, 0, 1), .03, 1) * B
    return R, G, B


def glass_shard(w, h, seed, blood=False):
    """
    (2.173.0) A splinter of Crazy Diamond's bottle, matte, its sharp tip up (+y, along a plane's v): a narrow uneven
    sliver whose broken edges catch the light (bright, whole cover), its flat body half seen through (less cover), a streak
    of light across it (the glass palette). With {blood}: the blood it is wetted with (the blood palette), over its lower
    part and running toward its tip in thin rivulets, a gloss on it; nothing outside the sliver.
    """
    rng = np.random.default_rng(seed)
    x, y = grid(w * SS, h * SS)
    top = h / w
    # its outline (convex, clockwise from its tip): a long point up, broken shoulders, an uneven base
    pts = [(.06, top * .95), (.66, top * .12), (.44, -top * .86), (-.5, -top * .93), (-.72, top * .24)]
    F = np.full(x.shape, 9.0)
    for i in range(len(pts)):
        (ax, ay), (bx, by) = pts[i], pts[(i + 1) % len(pts)]
        ex, ey = bx - ax, by - ay
        L = math.hypot(ex, ey)
        # inward normal (clockwise outline: to the right of each edge)
        nx, ny = ey / L, -ex / L
        F = np.minimum(F, (x - ax) * nx + (y - ay) * ny)
    aa = 2.2 / (w * SS) * 2
    shape = smooth(-aa, aa, F)
    if not blood:
        rim = smooth(.11, .03, F)
        streak = smooth(.16, .0, np.abs(x * .8 + y * .35 - .1)) * smooth(.02, .08, F)
        tone = .5 + .38 * rim + .34 * streak + .05 * (at(SOFT, x, y, 2.2) - .5)
        B = shape * (.48 + .52 * np.maximum(rim, .6 * streak))
        R = np.clip(tone, .1, 1) * shape
        G = np.clip(.3 + .65 * np.clip(F / .25, 0, 1), .03, 1) * shape
        return R, G, B
    # the blood: over its lower part (an uneven line), rivulets up toward its tip, a few beads
    line = -top * .4 + .7 * (at(SOFT, x, y, .9) - .5) + .18 * np.sin(x * 5.3 + 1.1)
    cover = smooth(.04, -.04, y - line) * (.72 + .28 * smooth(.35, .6, at(FINE, x, y, 1.3)))
    for k in range(2):
        cx = rng.uniform(-.3, .25)
        reach = rng.uniform(.25, .6) * top
        wv = rng.uniform(.03, .055)
        riv = smooth(.015, -.015, np.abs(x - cx - .05 * np.sin(y * 3 + k)) - wv * (1 - np.clip((y - line) / reach, 0, 1)))
        cover = np.maximum(cover, .9 * riv * (y < line + reach))
    for k in range(3):
        bx, by = rng.uniform(-.4, .4), rng.uniform(-.25, .4) * top
        cover = np.maximum(cover, .9 * smooth(.045, .015, np.hypot(x - bx, y - by)))
    B = shape * cover
    gloss = smooth(.16, .03, np.hypot(x + .2, y - line + .3)) * cover
    tone = .3 + .2 * smooth(0, .12, F) + .34 * gloss
    R = np.clip(tone, .08, 1) * B
    G = np.clip(.3 + .6 * cover * np.clip(F / .2, 0, 1), .03, 1) * B
    return R, G, B


def blood_blade(w, h, seed):
    """
    (2.175.0, Crazy Diamond's T: its user's blood flung as a slash, "스탠드가 피를 참격처럼 날리는거야"; the original's blood
    cuts "like a water jet cutter") A crescent blade of blood seen square on, matte (B its cover, R its tone in the blood
    palette): its chord along u (horn to horn), its sharp edge bowed out toward +v, thin as a jet and keen along that edge
    (a wet gloss just inside it), its thicker middle toward its inner side, which is torn: uneven, beading, strands of it
    hanging off and drops flung clear. It wears from its horns and its torn inner side first (G), its keen middle last.
    """
    rng = np.random.default_rng(seed)
    x, y = grid(w * SS, h * SS)
    # (2.175.0, after the first real-game look: a sliver 0.12 deep read as a thin red hair of a line from its user's
    # camera) a fat crescent, its middle 0.3 deep: a blade
    X, base, A_out, A_in = .96, -.3, .64, .34
    s = np.clip(np.abs(x) / X, 0, 1)
    arc = np.sqrt(np.clip(1 - s * s, 0, 1))
    outer = base + A_out * arc
    # its torn inner side: the inner arc pushed in and out (finer near the middle, where it is thickest)
    tear = .028 * (at(FINE, x, y * 0 + .37, 3.2) - .5) + .012 * np.sin(x * 23 + 1.3) * arc
    inner = base + A_in * arc + tear
    F = np.minimum(outer - y, y - inner)
    F = np.where(s < 1, F, -9)
    # strands of it hanging off its inner side (toward -v), narrowing, a bead at each end
    for k in range(int(rng.integers(9, 13))):
        cx = rng.uniform(-.78, .78)
        a = math.sqrt(max(0.0, 1 - (cx / X) ** 2))
        top = base + A_in * a + .01
        L = rng.uniform(.03, .12) * (.5 + a)
        wd = rng.uniform(.008, .016) * (.6 + .8 * a)
        along = top - y
        sv = np.clip(along / L, 0, 1)
        strand = np.where((along > -.01) & (along < L), wd * (1 - .55 * sv) - np.abs(x - cx - .01 * sv), -9)
        bead = wd * rng.uniform(1.1, 1.6) - np.hypot(x - cx - .01, y - (top - L))
        F = np.maximum(F, np.maximum(strand, bead))
    # drops flung clear of it, most by its inner side and its horns
    for k in range(int(rng.integers(14, 20))):
        cx = rng.uniform(-.95, .95)
        a = math.sqrt(max(0.0, 1 - min(1.0, (cx / X) ** 2)))
        cy = base + A_in * a - rng.uniform(.03, .16) if rng.uniform() < .7 else base + A_out * a + rng.uniform(.025, .08)
        rr = rng.uniform(.006, .016)
        F = np.maximum(F, rr - np.hypot(x - cx, y - cy))
    aa = 2.2 / (w * SS) * 2
    B = smooth(-aa, aa, F)
    # its tone: darker toward its torn side, its keen edge bright, a wet gloss running just inside that edge
    toward = np.clip((y - inner) / np.maximum(outer - inner, 1e-3), 0, 1)
    gloss = smooth(.1, .0, np.abs(outer - y - .018)) * smooth(.1, .4, arc)
    tone = .26 + .2 * toward + .42 * gloss + .05 * (at(SOFT, x, y, 2.4) - .5)
    R = np.clip(tone, .08, 1) * B
    # its wearing: the horns and the torn side first, the keen middle last
    G = np.clip(.12 + .78 * arc ** .7 * (.35 + .65 * toward) + .1 * (at(FINE, x, y, 2) - .5), .03, 1) * B
    return R, G, B


def piece(n, seed):
    """
    (2.235.0) A piece of the time King Crimson erases (its aura's are the same: a square, as everything is here): a bright
    band just inside its edge, its body dimmer with a slanting band of light across it, one corner chipped off in small
    squares; it wears away in small squares too, from that corner across. Light, and ink round it.
    """
    x, y = grid(n * SS)
    aa = 2.2 / (n * SS) * 2
    F = .78 - np.maximum(np.abs(x), np.abs(y))
    # the chipped corner (up, to the right): squares of a coarser grid gone there, more of them toward the corner
    cx, cy = np.floor((x + 1) * 8), np.floor((y + 1) * 8)
    rng = np.random.default_rng(seed)
    dice = rng.random((17, 17))[cy.astype(int).clip(0, 16), cx.astype(int).clip(0, 16)]
    corner = np.clip(((cx + cy) / 30 - .62) / .3, 0, 1)
    kept = (dice > corner * 1.5).astype(float)
    shape = smooth(-aa, aa, F) * kept
    rim = smooth(.2, .13, F) * smooth(-aa, aa, F)
    band = smooth(.2, .12, np.abs(x * .8 - y * .6 + .12))
    tone = .34 + .4 * rim + .2 * band * (1 - rim)
    R = np.clip(tone, 0, 1) * shape
    # (its order: from the corner across, square by square)
    order = np.clip(1 - (cx + cy) / 30 + .34 * (rng.random((17, 17))[cy.astype(int).clip(0, 16), cx.astype(int).clip(0, 16)] - .5), .06, 1)
    G = order * shape
    B = smooth(-.09, -.03, F) * np.maximum(kept, 0)
    return R, G * (R > 0), B


def frame(n, seed, r0=.8):
    """
    (2.235.0) The square front King Crimson's blow throws open, a shock ring as he has it (everything of his is a
    square): a keen square line, its red trailing in behind it by a few steps of small squares, little squares of it
    knocked in and out along it, its corners whole. It wears away square by square. Light, and matter with a thin line
    of ink round it.
    """
    x, y = grid(n * SS)
    aa = 2.2 / (n * SS) * 2
    c = np.maximum(np.abs(x), np.abs(y))
    rng = np.random.default_rng(seed)
    m = 40
    cx, cy = np.floor((x + 1) * m / 2).astype(int).clip(0, m - 1), np.floor((y + 1) * m / 2).astype(int).clip(0, m - 1)
    # the small squares' own distance from the front, inward (steps of a square), and their dice
    mid = 1 - (np.arange(m) + .5) * 2 / m
    deep = (r0 - np.maximum(np.abs(mid)[None, :], np.abs(mid)[:, None]))[cy, cx] * m / 2
    dice = rng.random((m, m))[cy, cx]
    line = smooth(-aa, aa, r0 - c) * smooth(-aa, aa, c - r0 + .05)
    trail = (deep > .6) * (dice < np.clip(.95 - deep * .21, 0, 1)) * (deep < 5)
    # (a few knocked out of the line on its far side)
    loose = (deep < -.6) * (deep > -1.7) * (dice < .13)
    keen = smooth(-aa, aa, r0 - c) * smooth(-aa, aa, c - r0 + .02)
    R = np.maximum.reduce([.6 * line + .2 * keen, .46 * trail * np.clip(1.05 - deep * .17, 0, 1), .5 * loose])
    # its order: the trail first (the deepest of it), then the line, square by square
    order = np.clip(.98 - .115 * np.clip(deep, 0, 6) - .5 * rng.random((m, m))[cy, cx], .04, 1)
    G = np.where(R > 0, np.where(loose, .3 + .2 * dice, order), 0)
    # (its cover as matter: the line and its ink, and every square)
    B = np.maximum.reduce([smooth(-aa, aa, r0 + .022 - c) * smooth(-aa, aa, c - r0 + .068), trail * 1.0, loose * 1.0])
    return np.clip(R, 0, 1), np.where(B > 0, np.maximum(G, order), G), B


def sweep(w, h, seed):
    """
    (2.241.0) What a heavy fist of King Crimson's leaves behind it as it comes round (u along its way, tail to head; +v the
    outer side of the bend): a crescent, a keen bright line along its outer edge, laid down in strokes side by side. The
    outer ones begin first, the inner ones later and later, each with a point of its own, so its tail is a comb of lines
    and never one blunt taper; small squares come loose off their points, for whatever is his breaks into squares, and it
    wears away square by square from its tail. Its ink is its edge, a little outside it.
    """
    rng = np.random.default_rng(seed)
    x, y = grid(w * SS, h * SS)
    u, v = (x + 1) / 2, y / (h / w)
    aa = 2.2 / (h * SS) * 2
    top, lanes = .8, 13
    lane = 2 * top / lanes
    cap = np.sqrt(np.clip(1 - np.clip((u - .885) / .1, 0, 1) ** 2, 0, 1))
    head = below(np.abs(v), top * cap, aa) * (u < .985)
    inked = below(np.abs(v), top * cap + .07, aa) * (u < .992)
    R, B = np.zeros_like(u), np.zeros_like(u)
    loose, looseB, looseR = np.zeros_like(u), np.zeros_like(u), 0
    # (the small squares: twelve to its height, as many to a length)
    n = 12
    cu, cv = np.floor(u * w / h * n).astype(int), np.floor((v + 1) / 2 * n).astype(int).clip(0, n - 1)
    m = int(w / h * n) + 1
    fu, fv = u * w / h * n - cu, (v + 1) / 2 * n - cv
    square = (np.maximum(np.abs(fu - .5), np.abs(fv - .5)) < .4).astype(float)
    dice = rng.random((n, m))[cv, cu.clip(0, m - 1)]
    for i in range(lanes):
        c = top - (i + .5) * lane
        deep = (i + .5) / lanes
        start = .03 + .6 * deep ** .9 + (.2 * rng.random() - .06) * (.35 + .65 * deep)
        full = .5 * lane * (1.12 if rng.random() < .72 else .8)
        grow = smooth(start, start + .2 + .12 * rng.random(), u) ** .8
        on = below(np.abs(v - c), full * grow, aa * .8) * (u > start)
        tone = .34 + .17 * rng.random() + .1 * smooth(.4, .9, u)
        R = np.maximum(R, on * tone)
        B = np.maximum(B, below(np.abs(v - c), full * grow + .034, aa) * (u > start - .006))
        # squares come loose off its point
        near = (np.abs((cv + .5) / n * 2 - 1 - c) < lane * .75) * (u > start - .075) * (u < start + .05)
        off = near * (dice < .34) * square
        loose = np.maximum(loose, off * .5)
    rim = np.exp(-((top - v) / .13) ** 2) * smooth(.06, .5, u)
    core = np.exp(-(v / .42) ** 2) * smooth(.6, .96, u)
    R = np.clip(R + (R > .05) * (.32 * rim + .28 * core), 0, 1) * head
    R = np.maximum(R, loose * (R < .05))
    B = np.maximum(B * inked, (loose > 0) * 1.0)
    order = np.clip(.05 + .78 * (cu + .5) / m + .24 * (rng.random((n, m))[cv, cu.clip(0, m - 1)] - .3), .04, 1)
    G = order * (B > 0)
    return R, G, B


def cut(w, h, seed):
    """
    (2.243.0) What King Crimson's hand cuts open in the air (u along the cut, its tail to its head; +v the side it came
    from): one long sliver, a needle's point at both ends. In it there is nothing but the dark of the time that is gone and
    a few small squares of light hanging there; along each edge a hot line with a hair of white in it, the one on +v the
    keener, its light going out into the air beside it in a few steps. It closes from its ends.
    """
    rng = np.random.default_rng(seed)
    x, y = grid(w * SS, h * SS)
    u, v = (x + 1) / 2, y / (h / w)
    aa = 2.2 / (h * SS) * 2
    t = np.clip((u - .02) / .96, 0, 1)
    wide = .5 * np.sin(np.pi * t ** .84) ** .72
    av = np.abs(v)
    there = (t > 0) * (t < 1)
    core = below(av, wide, aa) * there
    line = np.where(v > 0, .66, .6) * np.exp(-((av - wide) / np.where(v > 0, .13, .085)) ** 2)
    line = np.maximum(line, np.where(v > 0, 1, .74) * np.exp(-((av - wide) / np.where(v > 0, .05, .035)) ** 2))
    line = line * smooth(0, .05, wide) * there
    # (its light in the air: three steps, each fainter)
    air = 0
    for step, tone in ((.13, .3), (.25, .19), (.4, .1)):
        air = np.maximum(air, below(av, wide + step * smooth(0, .3, wide), aa) * tone)
    air = air * (1 - core) * smooth(.02, .16, wide) * there
    # the squares hanging in it: twelve small ones, none on its edge
    squares = np.zeros_like(u)
    for _ in range(16):
        su, sv, half = rng.uniform(.16, .84), rng.uniform(-.55, .55), rng.uniform(.035, .085)
        room = .5 * np.sin(np.pi * ((su - .02) / .96) ** .84) ** .72
        sv *= room
        in_x, in_y = np.abs(u - su) * w / h * 2, np.abs(v - sv)
        squares = np.maximum(squares, (np.maximum(in_x, in_y) < half) * rng.uniform(.3, .62))
    R = np.clip(np.maximum(np.maximum(line, air), squares * core), 0, 1)
    B = below(av, wide + .05, aa) * there * (wide > .01)
    G = np.clip(.08 + .95 * np.sin(np.pi * t) ** .8 + .05 * (rng.random() - .5), .05, 1) * np.maximum(B > 0, R > .01)
    return R, G, B


def cleft(w, h, seed):
    """
    (2.243.0) The ground where that cut runs out over it (u from under them on, v across it), in squares as small as the
    pixels on a block's face (twelve to its width): a straight channel, its sides broken in steps, widest a little way in
    and running out to a long point, single squares broken off beside it. Hot along its broken sides, dark in its heart. It
    closes from its far end and from its sides.
    """
    rng = np.random.default_rng(seed)
    x, y = grid(w * SS, h * SS)
    u, v = (x + 1) / 2, y / (h / w)
    n = 12
    m = int(round(w / h * n))
    cu, cv = np.floor(u * m).astype(int).clip(0, m - 1), np.floor((v + 1) / 2 * n).astype(int).clip(0, n - 1)
    fu, fv = u * m - cu, (v + 1) / 2 * n - cv
    # which squares are gone: a run of them each side of the middle, longer and shorter by turns
    a = (np.arange(m) + .5) / m
    half = 4.1 * smooth(0, .12, a) * (1 - smooth(.2, 1.02, a)) ** .75 + .55 * smooth(0, .04, a) * (1 - smooth(.9, 1, a))
    grid_on = np.zeros((n + 2, m + 2), bool)
    for side in (0, 1):
        run = 0
        for i in range(m):
            if run <= 0:
                run, off = rng.integers(1, 4), rng.uniform(-.75, .75)
            run -= 1
            k = int(round(half[i] + off * min(1, half[i] / 2)))
            if a[i] < .985:
                k = max(k, 1)
            for j in range(k):
                row = n // 2 + j if side else n // 2 - 1 - j
                if 0 <= row < n:
                    grid_on[row + 1, i + 1] = True
    inside = grid_on[cv + 1, cu + 1]
    # how far a point in it is from the ground still there (in squares)
    far = np.full_like(u, 9.)
    for dy in (-1, 0, 1):
        for dx in (-1, 0, 1):
            if dx == dy == 0:
                continue
            solid = ~grid_on[cv + 1 + dy, cu + 1 + dx]
            ox = {-1: fu, 0: 0, 1: 1 - fu}[dx]
            oy = {-1: fv, 0: 0, 1: 1 - fv}[dy]
            far = np.where(solid, np.minimum(far, np.hypot(ox, oy)), far)
    R = inside * np.clip(1.02 - 1.25 * np.minimum(far, .8), .0, 1)
    # broken off beside it
    beside = np.zeros((n + 2, m + 2), bool)
    beside[1:-1, 1:-1] = ~grid_on[1:-1, 1:-1] & (grid_on[2:, 1:-1] | grid_on[:-2, 1:-1] | np.pad(grid_on[3:, 1:-1], ((0, 1), (0, 0))) | np.pad(grid_on[:-3, 1:-1], ((1, 0), (0, 0))))
    dice = rng.random((n + 2, m + 2))
    chip = beside[cv + 1, cu + 1] & (dice[cv + 1, cu + 1] < .3) & (np.maximum(np.abs(fu - .5), np.abs(fv - .5)) < .34)
    R = np.maximum(R, chip * (.3 + .4 * dice[cv + 1, cu + 1]))
    B = np.maximum(inside, chip).astype(float)
    order = np.clip(1.02 - .62 * u - .07 * np.abs(cv + .5 - n / 2) + .16 * (rng.random((n + 2, m + 2))[cv + 1, cu + 1] - .5) - .25 * chip, .05, 1)
    return R, order * (B > 0), B


def edge(w, h, seed):
    """
    (2.243.0) The edge King Crimson's hand has as it cuts (u from its wrist on past its knuckles to a point, +v the side it
    strikes with): a blade of the time it has erased, dark in its body, its cutting side one keen hot line in a long bow to
    its point, its back coming off in small squares. It wears away from its wrist.
    """
    rng = np.random.default_rng(seed)
    x, y = grid(w * SS, h * SS)
    u, v = (x + 1) / 2, y / (h / w)
    aa = 2.2 / (h * SS) * 2
    keen = .72 * smooth(-.12, .3, u) * np.sqrt(np.clip(1 - np.clip((u - .3) / .68, 0, 1) ** 2.2, 0, 1)) - .18 * u
    back = -.62 * smooth(-.05, .24, u) * np.clip(1 - np.clip((u - .22) / .76, 0, 1), 0, 1) ** 1.15 - .18 * u
    n = 8
    m = int(round(w / h * n))
    cu, cv = np.floor(u * m).astype(int).clip(0, m - 1), np.floor((v + 1) / 2 * n).astype(int).clip(0, n - 1)
    dice = rng.random((n, m))[cv, cu]
    # (its back: whole near the keen side, square by square less of it further off)
    deep = np.clip((keen - v) / np.maximum(keen - back, 1e-3), 0, 1)
    kept = dice > smooth(.45, 1.05, deep) * .95
    body = below(v, keen, aa) * (1 - below(v, back, aa)) * kept * (u > .02) * (keen > back + .01)
    line = np.maximum(.64 * np.exp(-((keen - v) / .15) ** 2), np.exp(-((keen - v) / .055) ** 2)) * smooth(.02, .2, u)
    R = np.clip(np.maximum(body * (.24 + .22 * (1 - deep) ** 2), line * (v < keen + .1)), 0, 1) * (u > .02) * (u < .985)
    B = np.maximum(below(v, keen + .06, aa) * (1 - below(v, back - .05, aa)) * kept, line > .25) * (u > .02) * (u < .985)
    G = np.clip(.06 + .82 * u + .22 * (dice - .3), .05, 1) * np.maximum(B > 0, R > .01)
    return R, G, B


def shrink(a):
    h, w = a.shape
    return a.reshape(h // SS, SS, w // SS, SS).mean(axis=(1, 3))


# ───────────────────────────── the atlas ─────────────────────────────
# (name, width, height, maker): laid out in shelves, tallest first.

SHAPES = [
    ('burst_a', 512, 512, lambda: burst(512, 101, 11, 9)),
    ('burst_b', 512, 512, lambda: burst(512, 102, 8, 8, .34)),
    ('burst_c', 512, 512, lambda: burst(512, 103, 14, 12, .26, .85)),
    ('burst_d', 512, 512, lambda: burst(512, 104, 6, 10, .36, .92)),
    ('ring', 512, 512, lambda: ring(512, 201)),
    ('ring_b', 512, 512, lambda: ring(512, 202, .76)),
    ('ring_soft', 512, 512, lambda: ring_soft(512, 203)),
    ('ring_lines', 512, 512, lambda: ring_lines(512, 204)),
    ('puff_a', 512, 512, lambda: puff(512, 301)),
    ('puff_b', 512, 512, lambda: puff(512, 302)),
    ('puff_c', 512, 512, lambda: puff(512, 303)),
    ('glow', 256, 256, lambda: glow(256)),
    ('flare', 256, 256, lambda: flare(256, 401)),
    ('flare_b', 256, 256, lambda: flare(256, 402)),
    ('smear', 512, 128, lambda: smear(512, 128, 501)),
    ('smear_b', 512, 128, lambda: smear(512, 128, 502)),
    # (2.181.0) Crazy Diamond's beatdown from its own eyes: an arm thrown in its rush (matte)
    ('limb', 512, 128, lambda: limb(512, 128, 503)),
    # (2.213.0) Stone Free's beatdown from right in front of their face: its arm, stitched with its thread (matte)
    ('limb_stitch', 512, 128, lambda: limb(512, 128, 504, True)),
    ('bolt_a', 512, 128, lambda: bolt(512, 128, 601)),
    ('bolt_b', 512, 128, lambda: bolt(512, 128, 602)),
    ('bolt_c', 512, 128, lambda: bolt(512, 128, 603)),
    ('streak', 512, 64, lambda: streak(512, 64, 701)),
    ('streak_b', 512, 64, lambda: streak(512, 64, 702)),
    ('spark', 256, 64, lambda: spark(256, 64)),
    # (2.173.0) Crazy Diamond's T: its user's blood (matte) and the splinters of its bottle (matte, tip up)
    ('splat_a', 256, 256, lambda: blood_splat(256, 801)),
    ('splat_b', 256, 256, lambda: blood_splat(256, 802)),
    ('shard', 64, 128, lambda: glass_shard(64, 128, 901)),
    ('shard_blood', 64, 128, lambda: glass_shard(64, 128, 901, True)),
    ('drop', 128, 64, lambda: blood_drop(128, 64, 1001)),
    ('blade', 512, 256, lambda: blood_blade(512, 256, 1101)),
    # (2.235.0) King Crimson's R: a piece of the time it erases
    ('piece', 128, 128, lambda: piece(128, 1201)),
    # (2.235.0) and the square front its blow throws open
    ('frame', 256, 256, lambda: frame(256, 1202)),
    # (2.241.0) King Crimson's E: what its heavy fists leave behind them
    ('sweep', 512, 128, lambda: sweep(512, 128, 1301)),
    # (2.243.0) King Crimson's T: what its hand cuts open in the air, the ground where that cut runs out over it, and the
    # edge on its hand
    ('cut', 512, 64, lambda: cut(512, 64, 1401)),
    ('cleft', 384, 64, lambda: cleft(384, 64, 1402)),
    ('edge', 256, 64, lambda: edge(256, 64, 1403)),
]
SIZE = 2048
PAD = 4


# (2.213.0) Shapes put where the shelves left room, once the others are laid on them (so that adding one moves none of the
# others): the first place from the top, then the left, on a grid of 64 pixels.
LATE = {'limb_stitch', 'piece', 'frame', 'sweep', 'cut', 'cleft', 'edge'}


def layout():
    """Shelf packing (by height, then as listed), then the LATE shapes into the room left: name -> (x, y, w, h) in pixels."""
    order = sorted((s for s in SHAPES if s[0] not in LATE), key=lambda s: -s[2])
    x = y = shelf = 0
    out = {}
    for name, w, h, _ in order:
        if x + w > SIZE:
            x, y, shelf = 0, y + shelf, 0
        out[name] = (x, y, w, h)
        x += w
        shelf = max(shelf, h)
    if y + shelf > SIZE:
        raise SystemExit('the atlas is full')
    cell = 64
    n = SIZE // cell
    used = np.zeros((n, n), bool)
    for x, y, w, h in out.values():
        used[y // cell:(y + h + cell - 1) // cell, x // cell:(x + w + cell - 1) // cell] = True
    for name, w, h, _ in (s for s in SHAPES if s[0] in LATE):
        cw, ch = (w + cell - 1) // cell, (h + cell - 1) // cell
        spot = next(((cx, cy) for cy in range(n - ch + 1) for cx in range(n - cw + 1) if not used[cy:cy + ch, cx:cx + cw].any()), None)
        if spot is None:
            raise SystemExit('the atlas is full')
        cx, cy = spot
        used[cy:cy + ch, cx:cx + cw] = True
        out[name] = (cx * cell, cy * cell, w, h)
    return out


def atlas():
    rects = layout()
    img = np.zeros((SIZE, SIZE, 4), np.float64)
    img[..., 3] = 1
    for name, w, h, make in SHAPES:
        R, G, B = (shrink(c) for c in make())
        x, y, _, _ = rects[name]
        # (a band round each shape left empty: nothing bleeds into its neighbour as it is drawn smaller)
        m = np.ones((h, w))
        m[:PAD], m[-PAD:], m[:, :PAD], m[:, -PAD:] = 0, 0, 0, 0
        img[y:y + h, x:x + w, 0] = R * m
        img[y:y + h, x:x + w, 1] = G * m
        img[y:y + h, x:x + w, 2] = B * m
    return img, rects


def noise():
    img = np.stack([FINE, CELL_V, WARP, STREAK], -1)
    return img


# Palettes: stops (where, colour) with cel bands: a stop's colour holds until the next, crossing in BAND.
BAND = .035
PALETTES = [
    # 0 Star Platinum: night indigo, violet, lilac, pale, white
    ('star', [(0, 0x1c0a44), (.2, 0x3a1c9e), (.42, 0x6e45f0), (.64, 0xa889ff), (.8, 0xdcd0ff), (.92, 0xffffff)]),
    # 1 Star Platinum smooth (no bands)
    ('star_smooth', None),
    # 2 Gold Experience: amber, gold, pale gold, white
    ('gold', [(0, 0x3d1a02), (.2, 0x9a4b06), (.42, 0xe39414), (.64, 0xffcf45), (.8, 0xfff1b0), (.92, 0xffffff)]),
    # 3 Kageno: night purple, violet, magenta-violet, pale, white
    ('kageno', [(0, 0x1e0630), (.2, 0x5a1490), (.42, 0x9a2ee0), (.64, 0xd078ff), (.8, 0xf2c8ff), (.92, 0xffffff)]),
    # 4 Lee So-sang: ink blue, blue, sky, pale, white
    ('isosang', [(0, 0x08143a), (.2, 0x1a3f9e), (.42, 0x2f7ae6), (.64, 0x74c0ff), (.8, 0xcdeeff), (.92, 0xffffff)]),
    # 5 X Chara: night, violet, magenta, pale pink, white
    ('xchara', [(0, 0x1e0236), (.2, 0x5a0aa8), (.42, 0x9b1cf0), (.64, 0xff4be0), (.8, 0xffd0f5), (.92, 0xffffff)]),
    # 6 guard: blue
    ('guard', [(0, 0x061a4a), (.2, 0x123d9a), (.42, 0x2a72e8), (.64, 0x7fc4ff), (.8, 0xd6f0ff), (.92, 0xffffff)]),
    # 7 ink (the dark edges: the darkest of each palette is used instead; this one for anything else)
    ('ink', [(0, 0x0c0618), (1, 0x0c0618)]),
    # 8 dust: warm greys, cel tones
    ('dust', [(0, 0x2c2622), (.3, 0x4a413b), (.5, 0x6f655c), (.7, 0x9c9186), (.86, 0xc8bfb3)]),
    # 9 white heat (any colour by tint)
    ('white', [(0, 0x202020), (.3, 0x606060), (.6, 0xb0b0b0), (.85, 0xffffff)]),
    # 10 mist: pale lilac greys (dust and smoke drawn matte: light, not stone)
    ('mist', [(0, 0x4b4466), (.3, 0x938cb4), (.5, 0xbcb5d9), (.7, 0xe0daf4), (.86, 0xf6f3ff)]),
    # 11 Crazy Diamond (2.170.0): night magenta, deep pink, the pink of its body and its aura, pale pink, white
    ('diamond', [(0, 0x2c0624), (.2, 0x8c1866), (.42, 0xe03c9f), (.64, 0xff88d4), (.8, 0xffd4ee), (.92, 0xffffff)]),
    # 12 (2.171.1) Crazy Diamond's restoring light (user: '원작은 복원할때 노란색 이펙트가 둘러지거든'): deep olive, ochre,
    # the yellow it wraps what it restores in, pale lemon, white (yellow to its glow's edge, no orange)
    ('restore', [(0, 0x2a1f00), (.2, 0x8a6a00), (.42, 0xf0c010), (.64, 0xffe84a), (.8, 0xfff9b8), (.92, 0xffffff)]),
    # 13 (2.173.0) Crazy Diamond's T, its user's blood (matte tones): black red at its edge, dark red, its red, a wet
    # gloss pale at the top
    ('blood', [(0, 0x140003), (.16, 0x3c050a), (.32, 0x6a0911), (.5, 0x9a121c), (.7, 0xc4303a), (.88, 0xf2a0a0), (.96, 0xfff0f0)]),
    # 14 (2.173.0) the glass of its bottle (matte tones): slate at its edge, a pale sea glass, white where it catches the light
    ('glass', [(0, 0x0a1820), (.16, 0x2c4d5e), (.38, 0x80b8cc), (.6, 0xc8eef8), (.8, 0xf0fcff), (.92, 0xffffff)]),
    # 15 (2.181.0) Crazy Diamond's arms thrown in its rush from its own eyes (matte tones, the clip's anime arms in its
    # yellow light): its ink, a dark olive shadow, an olive green middle, a pale yellow where the light falls, a pale cream
    # glint at the very top (sampled from the clip: the limb shape's three tones .42, .7, .95 land on the shadow, the
    # middle and the light; its lit band on the glint)
    ('arm', [(0, 0x241f0c), (.3, 0x66612a), (.6, 0x8c9a50), (.85, 0xf3e985), (.97, 0xfff8cc)]),
    # 16 (2.213.0) Stone Free's arms thrown in its beatdown's rush from its own eyes (matte tones, the clip's blue arms,
    # sampled from its own texture: its ink, the dark blue of its shadow, its blue, the pale sky blue where the light falls,
    # a white glint at the very top; the limb shape's tones land on them as on Crazy Diamond's)
    ('stone_arm', [(0, 0x10162e), (.3, 0x2b5a86), (.6, 0x4f9cc8), (.85, 0x93d8f0), (.97, 0xeefaff)]),
    # 17 (2.235.0) King Crimson: the dark of a blood red, crimson, the red of its aura, a hot coral, a pale one, white
    ('crimson', [(0, 0x26020c), (.2, 0x7e0a22), (.42, 0xdc1c3c), (.64, 0xff5c64), (.8, 0xffc6b8), (.92, 0xffffff)]),
]


def rgb(c):
    return np.array([(c >> 16) & 255, (c >> 8) & 255, c & 255], np.float64) / 255


def ramp_row(stops, banded=True):
    xs = (np.arange(256) + .5) / 256
    out = np.zeros((256, 3))
    for i, x in enumerate(xs):
        col = rgb(stops[0][1])
        for k in range(1, len(stops)):
            at_, c = stops[k]
            if banded:
                t = smooth(at_ - BAND, at_ + BAND, x)
            else:
                prev = stops[k - 1][0]
                t = np.clip((x - prev) / max(at_ - prev, 1e-6), 0, 1) if x >= prev else 0
            col = col * (1 - t) + rgb(c) * t
        out[i] = col
    return out


def ramps():
    img = np.zeros((128, 256, 4))
    img[..., 3] = 1
    for i, (name, stops) in enumerate(PALETTES):
        row = ramp_row(PALETTES[0][1], False) if stops is None else ramp_row(stops)
        img[i * 4:i * 4 + 4, :, :3] = row[None]
    return img


def save(a, path):
    path.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(np.clip(np.round(a * 255), 0, 255).astype(np.uint8), 'RGBA').save(path, optimize=True)


def preview(img, rects, ramp, path):
    """Each shape lit with Star Platinum's palette (row 0) over a dark ground and a light one (its ink under it)."""
    tiles = []
    for name, w, h, _ in SHAPES:
        x, y, _, _ = rects[name]
        R, G, B = img[y:y + h, x:x + w, 0], img[y:y + h, x:x + w, 1], img[y:y + h, x:x + w, 2]
        col = ramp[1, np.clip((R * 255).astype(int), 0, 255), :3]
        for ground in (np.array([.06, .06, .09]), np.array([.62, .74, .92])):
            g = np.broadcast_to(ground, (h, w, 3)).copy()
            g = g * (1 - .78 * B[..., None]) + rgb(0x0c0618) * .78 * B[..., None]
            g = g + col * R[..., None] * 1.15
            tiles.append((name, np.clip(g, 0, 1)))
    cols = 4
    th = 260
    sheet = Image.new('RGB', (cols * th, ((len(tiles) + cols - 1) // cols) * th), (20, 20, 24))
    for i, (name, t) in enumerate(tiles):
        im = Image.fromarray((t * 255).astype(np.uint8))
        im.thumbnail((th - 8, th - 8))
        sheet.paste(im, ((i % cols) * th + 4, (i // cols) * th + 4))
    sheet.save(path)


def main():
    img, rects = atlas()
    save(img, OUT / 'textures/effect/fx_atlas.png')
    save(noise(), OUT / 'textures/effect/fx_noise.png')
    ramp = ramps()
    save(ramp, OUT / 'textures/effect/fx_ramp.png')
    for name, meta in (('fx_atlas', {'blur': True, 'clamp': True}), ('fx_noise', {'blur': True}), ('fx_ramp', {'blur': True, 'clamp': True})):
        (OUT / f'textures/effect/{name}.png.mcmeta').write_text(json.dumps({'texture': meta}) + '\n')
    table = {'size': SIZE, 'palettes': [p[0] for p in PALETTES],
             'shapes': {name: {'x': r[0], 'y': r[1], 'w': r[2], 'h': r[3]} for name, r in sorted(rects.items())}}
    (OUT / 'effects').mkdir(parents=True, exist_ok=True)
    (OUT / 'effects/fx_atlas.json').write_text(json.dumps(table, indent=1) + '\n')
    if PREVIEW:
        preview(img, rects, ramp[::4], PREVIEW)
    print('atlas', len(rects), 'shapes,', len(PALETTES), 'palettes')


if __name__ == '__main__':
    main()
