"""King Crimson sculpted from nothing (work in progress)."""
import sys
import time
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from sculpt import (BACK, DOWN, FRONT, IN, OUT, STEP, UP, WAYS, Faces, Part, Sculpt, build, carried, inset, shifted, smooth, write)  # noqa: E402

ROOT = Path(sys.argv[1]) if len(sys.argv) > 1 else HERE.parents[1] / 'src/main/resources/assets/celestialfall'
NAME = 'king_crimson'

# ---------------------------------------------------------------- materials
CRIMSON, LATTICE, WHITE, MAUVE, PINK, GEM, SOLE, INK, FACE, TEETH, HOLE = range(1, 12)


def hexes(*h):
    return np.array([[int(x[i:i + 2], 16) for i in (0, 2, 4)] for x in h], np.float64)


RAMP = {
    CRIMSON: hexes('2c0716', '4d0d22', '78142f', 'a11c3a', 'c8294a', 'e23d5b', 'f4607a', 'ff8f9f'),
    LATTICE: hexes('4c4260', '7a6e92', 'a89cbc', 'd0c6dc', 'ece6f2', 'fbf9fd', 'ffffff', 'ffffff'),
    WHITE: hexes('3d3450', '675b7c', '9488a8', 'bdb2cc', 'dcd4e4', 'f0ebf4', 'fcfafd', 'ffffff'),
    MAUVE: hexes('191423', '2d2639', '453c53', '5f556f', '7c728c', '9b92a9', 'bdb5c8', 'e2dde8'),
    PINK: hexes('3c1530', '6e2a4e', 'a34a72', 'd0769a', 'eb9fbb', 'fac3d6', 'ffdfe9', 'fff2f6'),
    GEM: hexes('07200f', '0f4420', '1b7031', '2f9e40', '55c54f', '8fe56a', 'c9f99c', 'f3ffe0'),
    SOLE: hexes('07200f', '0f4420', '1c6a2e', '33913a', '55b548', '86d65f', 'b9ee8a', 'e4fbc4'),
    INK: hexes(*['140d1c'] * 8),
}
RAMP[FACE] = RAMP[WHITE]
RAMP[TEETH] = RAMP[WHITE]
RAMP[HOLE] = hexes('16040b', '22060f', '340915', '4d0d22', '78142f', '78142f', '78142f', '78142f')


# ---------------------------------------------------------------- what carries each part (the right side's)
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
    hp, k, a = smooth(10.4, 12.0, y), smooth(4.4, 7.6, y), smooth(1.2, 2.8, y)
    return {'hips': hp, 'right_leg': (1 - hp) * k, 'right_shin': (1 - hp) * (1 - k) * a, 'right_foot': (1 - hp) * (1 - k) * (1 - a)}


S = Sculpt(44, 132, 60, -7.5)
A, Y, Z = S.a, S.y, S.z
BODY = S.add(Part('body', body_weights, 'torso', ((13.0, 16.2), (17.0, 20.6)), True))
NECK = S.add(Part('neck', neck_weights, 'torso', ((22.6, 24.8),), True))
HEAD = S.add(Part('head', carried('head'), 'head', (), True))
YOKE = S.add(Part('yoke', carried('chest'), 'torso', (), True))
BELT = S.add(Part('belt', carried('hips'), 'torso', (), True))
ARM = S.add(Part('arm', arm_weights, 'arm', ((16.4, 19.6), (13.7, 15.3))))
PAD = S.add(Part('pad', carried({'right_arm': .6, 'chest': .4}), 'arm'))
ELBOW = S.add(Part('elbow', carried({'right_arm': .5, 'right_forearm': .5}), 'arm'))
WRIST = S.add(Part('wrist', carried('right_forearm'), 'arm'))
HAND = S.add(Part('hand', carried('right_hand'), 'arm'))
LEG = S.add(Part('leg', leg_weights, 'leg', ((10.4, 12.0), (4.4, 7.6), (1.2, 2.8))))
KNEE = S.add(Part('knee', carried({'right_leg': .5, 'right_shin': .5}), 'leg'))
CUFF = S.add(Part('cuff', carried('right_shin'), 'leg'))
SHOE = S.add(Part('shoe', carried('right_foot'), 'leg'))


def prof(y, *pts):
    """A smooth line through (height, value) pairs."""
    pts = sorted(pts)
    ys, vs = [p[0] for p in pts], [p[1] for p in pts]
    i = np.clip(np.searchsorted(ys, y) - 1, 0, len(ys) - 2)
    y0, y1, v0, v1 = (np.take(x, i) for x in (ys[:-1], ys[1:], vs[:-1], vs[1:]))
    t = np.clip((y - y0) / (y1 - y0), 0, 1)
    return v0 + (v1 - v0) * t * t * (3 - 2 * t)


def line(x, *pts):
    pts = sorted(pts)
    return np.interp(x, [p[0] for p in pts], [p[1] for p in pts])


def tube(ca, cz, w, df, db, n):
    u = np.abs(A - ca) / w
    v = np.where(Z < cz, (cz - Z) / df, (Z - cz) / db)
    return u ** n + v ** n <= 1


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


def hull(front=None, side=None, top=None):
    """The blocks inside every silhouette given: from the front (a, y), from the side (z, y), from above (a, z)."""
    m = np.ones(S.shape, bool)
    if front:
        m &= poly(A, Y, front)
    if side:
        m &= poly(Z, Y, side)
    if top:
        m &= poly(A, Z, top)
    return m


def even(*pts):
    """A silhouette's one half (its first coordinate over 0), and its mirror."""
    return list(pts) + [(-x, y) for x, y in reversed(pts)]


def round_out(solid, times=1, corners=True):
    """The blocks beside a solid's, level by level."""
    for _ in range(times):
        d = solid.copy()
        for da in (-1, 0, 1):
            for dz in (-1, 0, 1):
                if not corners and da and dz:
                    continue
                m = solid
                if da:
                    m = shifted(m, 0, da, False)
                    if da < 0:
                        m[0] = solid[0]
                if dz:
                    m = shifted(m, 2, dz, False)
                d |= m
        solid = d
    return solid


LINES = {}          # per part: the lattice's column of every block round it, the row its lines cross on, their period and width
P, B = 16, 3        # the lattice on the body: how far apart its lines are and how wide (blocks)


def lattice(part, where, ca, cz, w, df, db, cross, period=P, band=B, piece=0, quarter=None):
    """The raised lattice round a tube: blocks laid one deep on its sides wherever a line of the lattice runs. The lines go
    out from the middle of its front and of its back, a block up for a block along, and meet at the middle of its sides;
    quarter: how many blocks there are to a quarter of the way round (every level drawn out to it, so that the lines cross
    at the middle of the sides at every height)."""
    solid = S.part == part
    shell = round_out(solid) & (S.part == 0) & where
    u = np.abs(A - ca)
    v = np.where(Z < cz, df - (cz - Z), db - (Z - cz))
    n = np.floor(np.clip(u, 0, None) / STEP) + np.floor(np.clip(v, -.5, None) / STEP + 1)
    if quarter:
        whole = np.floor(w / STEP + .01) + np.floor(np.where(Z < cz, df, db) / STEP + .01) + 2
        n = np.floor((n + .5) * quarter / whole)
    n = n.astype(int)
    j = np.floor(Y / STEP).astype(int)
    c = int(round(cross / STEP)) - (band - 1) // 2
    on = (((n + j - c) % period) < band) | (((-n + j - c) % period) < band)
    S.fill(shell & on, part, LATTICE, piece, soft=True)
    LINES[part] = (n, c, period, band)


# ================================================================ legs
U = np.abs(A - 2.0)                         # how far from the leg's middle
lw = prof(Y, (12.5, 1.75), (10, 1.75), (8.3, 1.5), (6.5, 1.5), (4.5, 1.5), (3, 1.25), (1.5, 1.25))
lf = prof(Y, (12.5, 1.75), (10.5, 1.9), (8.5, 1.75), (7, 1.5), (5.5, 1.3), (2.5, 1.15))
lb = prof(Y, (12.5, 1.9), (10.5, 1.75), (8.5, 1.5), (7, 1.3), (5.2, 1.8), (4.4, 1.8), (3, 1.3), (1.5, 1.25))
S.fill(tube(2.0, 0, lw, lf, lb, 6) & (Y > 1.0) & (Y < 12.75), LEG, CRIMSON)
lattice(LEG, (Y > 2.0) & (Y < 12.5), 2.0, 0, lw, lf, lb, 9.75, quarter=16)
# the knee's guard: a stepped point, its widest row a little over its middle
for n, (k, z0) in enumerate(((1.0, -1.75), (.74, -2.0), (.48, -2.25), (.24, -2.5))):
    up, down = 6.5 + 2.0 * k, 6.5 - 1.75 * k
    m = poly(U, Y, ((-1, up), (0, up), (1.5 * k + .12, 6.75), (1.5 * k + .12, 6.25), (.6 * k, down), (-1, down)))
    S.fill(m & (Z > z0) & (Z < -.9), KNEE, MAUVE, 11)
# the ankle's cuff: flared at its top, cut open at its sides
cw = line(Y, (1.5, 1.6), (2.0, 1.5), (3.0, 1.5), (3.5, 1.75), (4.0, 2.0))
S.fill(tube(2.0, 0, cw, cw + .1, cw + .1, 7) & (Y > 1.5) & (Y < 3.75 + .25 * (U > 1.0) - 1.75 * np.clip(1 - np.abs(Z) / 1.2, 0, 1)), CUFF, MAUVE, 12)
# a green stone in the cut
for ca, sg in ((3.375, 1), (.625, -1)):
    g = (np.abs(Z) / .75 + np.abs(Y - 2.6) / 1.1 <= 1.05) & ((A - ca) * sg > -.2) & ((A - ca) * sg < .2 + .25 * ((np.abs(Z) < .3) & (np.abs(Y - 2.6) < .6)))
    S.fill(g, CUFF, GEM, 13)
# the shoe, and its sole and heel
plan = ((-1, -4.25), (.75, -4.25), (1.25, -3.75), (1.5, -3.0), (1.62, -2.0), (1.45, -.5), (1.45, 1.25), (1.2, 2.0), (-1, 2.0))
S.fill(poly(U, Z, plan) & poly(Z, Y, ((-4.25, .4), (-4.25, 1.0), (-4.0, 1.25), (-2.5, 1.25), (-2.5, 1.5), (2.0, 1.5), (2.0, .4))), SHOE, WHITE, 14)
S.fill(poly(U, Z, ((-1, -2.0), (1.0, -2.0), (1.25, -1.25), (1.25, 1.75), (-1, 1.75))) & poly(Z, Y, ((-2.0, 1.4), (-2.0, 1.75), (-1.5, 1.75), (-1.5, 2.25), (1.75, 2.25), (1.75, 1.4))), SHOE, WHITE, 16)
plan = ((-1, -4.5), (1.0, -4.5), (1.5, -4.0), (1.75, -3.0), (1.87, -2.0), (1.7, -.5), (1.7, 1.25), (1.4, 2.25), (-1, 2.25))
S.fill(poly(U, Z, plan) & (Y < .5) & ~((Z > -.75) & (Z < .5) & (Y < .25)), SHOE, SOLE, 15)

# ================================================================ torso
tw = prof(Y, (11.5, 3.5), (13.5, 3.2), (15.2, 2.9), (16.5, 3.1), (18.5, 3.8), (20, 4.0), (22.3, 4.0), (23.3, 3.5))
tf = prof(Y, (11.5, 1.8), (14, 1.7), (16, 1.7), (18, 2.1), (19.3, 2.2), (20.6, 2.35), (22.0, 2.3), (23.3, 1.8))
tb = prof(Y, (11.5, 2.0), (14, 1.5), (16, 1.6), (18, 2.0), (20.5, 2.4), (22, 2.4), (23.3, 1.9))
S.fill(tube(0, 0, tw, tf, tb, 6) & (Y > 11.5) & (Y < 23.25), BODY, CRIMSON)
low = 19.5 + .5 * (np.abs(A - 2.1) / 2.1) ** 2
pec = (np.abs((A - 2.0) / 1.9) ** 4 + np.abs((Y - 21.1) / 1.8) ** 4 <= 1) & (Z < 0) & (Z > -tf - .5) & (Y > low)
S.fill(pec, BODY, CRIMSON)
fall = 1.6 * smooth(.6, 2.9, A)
arch = np.where(Z < 0, fall, 1.6 + .5 * smooth(3.0, .5, A))
yy = Y + arch
lattice(BODY, (yy > 18.6) & (Y < 23.25), 0, 0, tw, tf + .5 * ((Y > 19.6) & (Y < 22.8)), tb, 21.25)
# the belly's plates, one over the next
for n, (hi, lo_) in enumerate(((18.6, 17.25), (17.25, 15.95), (15.95, 13.5))):
    t = .25 + .5 * np.clip((hi - yy) / (min(hi - lo_, 1.4)), 0, 1)
    t = t + .25 * ((A < 1.5) & (Z < 0) & (yy < hi - .2))
    m = tube(0, 0, tw + t, tf + t, tb + t, 6) & (yy <= hi) & (yy > lo_) & (Y > 13.0)
    S.fill(m, BODY, WHITE, 21 + n)
# the green scales down the small of the back
for n, y0 in enumerate((17.5, 16.25, 15.0)):
    m = poly(Z, Y, ((1.4, y0 - 1.0), (2.4, y0 - 1.0), (2.75, y0 - .5), (3.25, y0 + .25), (3.25, y0 + .5), (2.75, y0 + .5), (2.0, y0 + .25), (1.4, y0 + .25))) & (A < .5)
    S.fill(m & ~((A > .25) & (Y > y0)), BODY, GEM, 25 + n)

# ================================================================ the belt
fore, aft = Z < 0, Z >= 0
b1 = np.where(fore, poly(A, Y, ((-1, 13.75), (1.0, 13.75), (2.0, 14.0), (3.0, 14.75), (3.75, 15.5), (4.25, 15.75), (4.75, 15.75), (5.0, 15.5), (5.0, 15.0),
                               (4.5, 14.25), (3.75, 13.75), (2.75, 13.0), (1.75, 12.25), (1.0, 12.0), (-1, 12.0))),
              poly(A, Y, ((-1, 14.25), (1.5, 14.25), (3.0, 14.75), (3.75, 15.5), (4.25, 15.75), (4.75, 15.75), (5.0, 15.5), (5.0, 15.0), (4.5, 14.25), (3.75, 13.75), (1.5, 13.0), (-1, 12.75))))
S.fill(b1 & (tube(0, 0, 5.2, 2.75, 2.75, 6)) & ~((A > 4.4) & (np.abs(Z) > 1.9)), BELT, MAUVE, 31)
b2 = np.where(fore, poly(A, Y, ((-1, 10.5), (.5, 10.5), (1.0, 11.0), (1.75, 11.75), (2.75, 12.5), (4.25, 13.25), (4.25, 14.0), (-1, 13.5))),
              poly(A, Y, ((-1, 11.25), (.25, 10.75), (1.0, 10.25), (3.0, 10.25), (3.75, 11.0), (4.25, 12.25), (4.25, 14.0), (-1, 14.0))))
S.fill(b2 & tube(0, 0, 4.3, 2.5, 2.55, 6), BELT, MAUVE, 32, over=False)
S.clear((S.part == BELT) & (A < .25) & (Z > 2.25) & (Y < 12.75))

# ================================================================ arms
aw = prof(Y, (23.5, 1.5), (21.5, 1.75), (19.6, 1.75), (18, 1.5), (16.6, 1.75), (15.8, 1.75), (14.6, 1.25), (13.5, 1.25))
af = prof(Y, (23.5, 1.5), (20.5, 1.75), (18, 1.4), (16.6, 1.75), (15, 1.35), (13.5, 1.25))
S.fill(tube(6.0, 0, aw, af, af, 6) & (Y > 13.25) & (Y < 23.75), ARM, CRIMSON)
lattice(ARM, (Y > 13.5) & (Y < 23.5), 6.0, 0, aw, af, af, 19.5, quarter=16)
# the elbow's guard: a band round it, a pointed plate on its outer side
S.fill(tube(6.0, 0, 1.8, 1.8, 1.8, 6) & (Y > 17.5) & (Y < 18.25), ELBOW, MAUVE, 41)
S.fill(hull(front=((7.0, 17.0), (8.25, 17.0), (8.5, 17.5), (8.5, 18.0), (8.0, 19.0), (7.75, 19.75), (7.0, 19.75)),
            side=even((.25, 19.75), (.75, 19.0), (1.25, 18.5), (1.75, 18.0), (1.75, 17.5), (1.25, 17.0))), ELBOW, MAUVE, 42)
# the wrist's
S.fill(tube(6.0, 0, 1.7, 1.7, 1.7, 6) & (Y > 14.0) & (Y < 14.75), WRIST, MAUVE, 43)
S.fill(hull(front=((6.75, 13.5), (8.0, 13.5), (8.25, 14.0), (8.0, 14.75), (7.75, 15.75), (7.5, 16.25), (6.75, 16.25)),
            side=even((.25, 16.25), (.75, 15.5), (1.25, 15.0), (1.75, 14.5), (1.75, 14.0), (1.25, 13.5))), WRIST, MAUVE, 44)

# ================================================================ hands
S.fill(tube(6.0, -.1, .85, 1.75, 1.8, 6) & (Y > 12.5) & (Y < 14.25), HAND, WHITE, 51)
FINGERS = (('index', -2.0, 10.6), ('middle', -1.0, 10.3), ('ring', 0.0, 10.5), ('pinky', 1.0, 11.0))
for n, (name, z0, tip) in enumerate(FINGERS):
    f = S.add(Part(name, carried('right_hand'), 'arm'))
    S.fill(S.box(5.5, 6.5, tip, 12.75, z0, z0 + .75), f, WHITE, 52 + n)
    g = (np.abs(Z - z0 - .375) / .5 + np.abs(Y - 12.7) / .8 <= 1) & (A > 6.5) & (A < 7.1)
    S.fill(g, HAND, GEM, 56)
S.fill(S.box(5.0, 5.75, 12.6, 13.9, -2.5, -1.7) | S.box(4.75, 5.5, 11.6, 12.75, -2.75, -2.0), HAND, WHITE, 57)

# ================================================================ the shoulder pads
S.fill(hull(front=((4.25, 21.0), (4.25, 23.75), (4.75, 24.25), (5.25, 24.75), (5.75, 25.0), (7.25, 25.0), (7.75, 24.75), (8.25, 24.25),
                   (8.75, 23.5), (9.0, 22.5), (9.0, 21.0), (9.25, 20.5), (9.5, 20.0), (9.5, 19.5), (9.0, 19.5), (7.5, 20.0), (6.0, 20.5)),
            side=even((1.75, 25.0), (2.25, 24.75), (2.75, 24.25), (3.0, 23.5), (3.0, 20.75), (3.25, 20.25), (3.25, 19.0)),
            top=((4, -2.5), (4.5, -3.0), (5, -3.25), (8.25, -3.25), (8.75, -2.75), (9.25, -2.25), (9.5, -1.75),
                 (9.5, 1.75), (9.25, 2.25), (8.75, 2.75), (8.25, 3.25), (5, 3.25), (4.5, 3.0), (4, 2.5))), PAD, WHITE, 61)
S.clear((S.part == PAD) & hull(front=((4.5, 19), (4.5, 22.5), (5, 23.25), (8, 23.25), (8.5, 22.5), (8.5, 19)), side=even((2.5, 23.5), (2.5, 19)))
        & (Y < line(A, (4, 21.5), (6, 21.25), (9, 20.5))))
hole = ((A - 5.0) / .72) ** 2 + ((Y - 21.9) / .72) ** 2 <= 1
slit = (A < 5.0) & (A > 4.0) & (np.abs(Y - 21.9) < .3)
S.clear((hole | slit) & (np.abs(Z) > 1.9) & (S.part == PAD))

# ================================================================ the collar and the yoke
# before, two lapels turned out over the chest; at the sides and behind, a wall round the neck
lapel = poly(A, Y, ((4.5, 25.5), (4.5, 22.75), (4.0, 22.25), (2.5, 22.25), (2.0, 22.5), (1.75, 23.0), (2.25, 23.5), (2.75, 24.0), (3.25, 24.75), (3.5, 25.5)))
S.fill(lapel & (Z > -3.0) & (Z < -2.0), YOKE, WHITE, 71, over=False)
S.fill(S.box(3.75, 4.5, 22.25, 25.5, -2.0, 1.5) | S.box(3.75, 4.5, 22.25, 25.0, 1.5, 2.25) | S.box(3.25, 4.25, 22.25, 24.5, 2.0, 3.0), YOKE, WHITE, 71, over=False)
S.fill(S.box(-1, 3.5, 22.25, 24.25, 2.5, 3.25), YOKE, WHITE, 71, over=False)
S.fill(S.box(4.5, 4.75, 24.75, 25.5, -2.75, 1.5), YOKE, WHITE, 71, over=False)
# its cape down the back, to a point
S.fill(poly(A, Y, ((-1, 19.0), (.25, 19.0), (.5, 19.5), (1.0, 20.5), (1.75, 21.25), (3.0, 21.75), (4.25, 22.0), (4.25, 23.5), (-1, 23.5)))
       & (Z > 1.5) & (Z < 3.0 + .25 * (A < .5)), YOKE, WHITE, 72, over=False)

# ================================================================ neck and head
nr = .2 * ((np.floor(Y / .25).astype(int) % 2) == 0)
S.fill(tube(0, 0, 1.9 + nr, 1.7 + nr, 1.9 + nr, 5) & (Y > 22.5) & (Y < 25), NECK, MAUVE, 73, over=False)
hw = prof(Y, (24, 3.0), (25.5, 3.25), (27.5, 3.5), (30, 3.75), (32, 3.75))
S.fill(tube(0, 0, hw, 3.25, 3.5, 8) & (Y > 24.75) & (Y < 31.75), HEAD, CRIMSON, 81)
lattice(HEAD, (Y > 24.75) & (Y < 31.75), 0, 0, hw, np.full_like(Y, 3.25), np.full_like(Y, 3.5), 28, 10, 2, 81, quarter=30)
# over its top the lines go on from its sides, and meet in the middle
n, c, period, band = LINES[HEAD]
rim_n = n[int(3.75 / STEP) - 1][:, 0:1, :] if n.ndim == 4 else n[int(3.75 / STEP) - 1, int(31.5 / STEP)][None, None, :]
over_top = (S.part == 0) & (shifted(S.part, 1, -1) == HEAD) & (Y > 31.75) & (Y < 32)
jj = int(31.75 / STEP) + (int(3.75 / STEP) - 1 - np.floor(A / STEP).astype(int))
on = (((rim_n + jj - c) % period) < band) | (((-rim_n + jj - c) % period) < band)
S.fill(over_top & on & (Z > -3.0), HEAD, LATTICE, 81, soft=True)

# the face, drawn a letter a block: its right half, from the middle outwards, rows down from the top (y 31.75)
#   F Epitaph's frame  P its face  W the face  R the helmet (left as it is)  . nothing
REGION = """
FFFFFFFFRRRRRRR
PPPPFFFFFRRRRRR
PPPPPFFFFFRRRRR
PPPPPPFFFFFRRRR
PPPPPPFFFFFRRRR
PPPPPPFFFFFRRRR
PPPPPPFFFFFRRRR
PPPPPPFFFFFRRRR
PPPPPPFFFFFRRRR
PPPPPPFFFFWRRRR
PPPPPFFFFFWRRRR
PPPPFFFFFFWRRRR
PPPPFFFFFWWRRR.
PPPFFFFFFWWRRR.
PPFFFFFFWWWRRR.
FFFFFFFWWWRRRR.
FFFFFWWWWRRRRR.
FFFFWWWWWWRRRR.
FFFWWWWWWWWRR..
FFWWWWWWWWWRR..
FWWWWWWWWWWRR..
WWWWWWWWWWWRR..
WWWWWWWWWWWRR..
WWWWWWWWWWWRR..
WWWWWWWWWWWR...
WWWWWWWWWWW....
WWWWWWWWWW.....
WWWWWWWWW......
WWWWWWWW.......
WWWWWWW........
WWWWWW.........
WWWWW..........
""".split()
# how far each block of it stands out of the face (blocks)
RELIEF = """
111111110000000
222222211000000
222222222100000
222222222210000
222222222210000
222222222210000
222222222210000
222222222210000
222222222210000
222222222210000
222222222210000
222222222210000
222222222110000
222222222110000
222222221110000
222222200110000
222220000000000
222200000000000
222000000000000
220000000000000
100000001100000
110000011100000
110000001100000
110000000000000
000000000000000
111100000000000
111100000000000
111100000000000
111100000000000
111100000000000
111000000000000
110000000000000
""".split()
FRONT_Z = -3.75
for r, (reg, rel) in enumerate(zip(REGION, RELIEF)):
    y1 = 31.75 - r * STEP
    for c, (g, h) in enumerate(zip(reg, rel)):
        if g in 'R.':
            continue
        m = S.box(c * STEP, (c + 1) * STEP, y1 - STEP, y1, FRONT_Z - int(h) * STEP, -2.0 if r < 24 else -1.0)
        S.fill(m, HEAD, {'F': MAUVE, 'P': PINK, 'W': FACE}[g], {'F': 82, 'P': 83, 'W': 84}[g])
# what is drawn on it, a letter a texel:
#   k ink  d dark  m middle  the eyes: E its rim  g G h its green, darkest to lightest  K the pupil  * its glint
#   t teeth  s the gaps between them  p q Epitaph's darker pinks
DRAWN = """
...............
...............
...............
q..............
q..............
..qq...........
..GK...........
.p.............
...............
qqq............
ttq............
qq.............
...............
q..............
...............
.......kk......
.....kEEEk.....
....kEgGgE.....
...kkgGKGgk....
..kddghGhg.....
.k.k.dghgd.....
k..kk.ddd......
....kk...d.....
.........d.....
kkk......d.....
tstk....d......
tstk....d......
ddd.....d......
...............
k..............
d..............
...............
""".split()
DRAW = {'k': hexes('1a1022')[0], 'd': hexes('5b4e70')[0], 'g': hexes('2f9e40')[0], 'G': hexes('6fdc55')[0], 'h': hexes('b9f58a')[0],
        'K': hexes('06120a')[0], 'E': hexes('0f4420')[0], '*': hexes('ffffff')[0], 't': hexes('ffffff')[0], 's': hexes('a99dba')[0],
        'p': hexes('d0769a')[0], 'q': hexes('6e2a4e')[0]}

NORMALS = {IN: (-.93, .37, 0), OUT: (.93, .37, 0), DOWN: (0, -1, 0), UP: (0, 1, 0), FRONT: (0, .37, -.93), BACK: (0, .37, .93)}


def outlines(f):
    """How far each face lies inside its piece's outline, looked at from where it faces (blocks), and how high up the piece
    it is (0 its lowest, 1 its highest)."""
    axis = np.array([w[0] for w in WAYS])[f.d]
    deep, high = np.zeros(len(f), int), np.zeros(len(f))
    cells = np.column_stack([f.i, f.j, f.k])
    for piece in np.unique(f.piece):
        if not piece:
            continue
        of = f.piece == piece
        y = f.y[of]
        high[of] = (f.y[of] - y.min()) / max(y.max() - y.min(), STEP)
        for ax in range(3):
            sel = np.flatnonzero(of & (axis == ax))
            if len(sel):
                d = inset(S, piece, ax)
                u, v = [x for x in range(3) if x != ax]
                deep[sel] = d[cells[sel, u], cells[sel, v]]
    return deep, high


def paint(f):
    deep, high = outlines(f)
    up = f.form[:, 1]
    face_on = np.abs(f.form[:, 2])
    shade = np.clip(1 - f.ao - .10, 0, 1)                   # the corners the light does not reach
    v = .66 + .13 * up + .07 * (face_on - .5) - .60 * shade - .10 * (f.d == DOWN)
    plate = np.isin(f.mat, (WHITE, MAUVE, SOLE))
    # a plate is lit in its middle and above, its outline drawn dark, the edge under its upper outline catching the light
    v = v + plate * (.16 * (high - .55) - .17 * (deep == 0) + .05 * (deep == 1) * (up > .1))
    v = v + .09 * (f.mat == WHITE) + .12 * (f.mat == LATTICE) + .08 * (f.mat == MAUVE)
    # where a piece of armour lies on another, a line of shade
    meet = np.zeros(len(f), bool)
    for q in range(4):
        meet |= (f.wall[:, q] >= 0) & (f.wall[:, q] != f.piece) & (f.wall[:, q] > 0)
    v = v - .20 * (meet & plate)
    # the knee's guard: a cut stone, its upper half pale, its lower half in shade
    k = f.piece == 11
    v = np.where(k, np.where(f.y > 6.5, .86, .50) - .14 * (np.abs(f.a - 2) > .75) * (f.y > 6.5) - .12 * (f.a > 2) * (f.y < 6.5) - .22 * (deep == 0) + .06 * (f.d == UP), v)
    # the diamonds between the lattice's lines: quilted, lit above, dark along the lines
    red = f.mat == CRIMSON
    step = np.array([w[0] for w in WAYS])[f.d], np.array([w[1] for w in WAYS])[f.d]
    at = np.column_stack([f.i, f.j, f.k])
    at[np.arange(len(f)), step[0]] += step[1]
    at = np.clip(at, 0, np.array(S.shape) - 1)
    for part, (n, c, period, band) in LINES.items():
        sel = np.flatnonzero(red & (f.part == part) & (f.d != UP) & (f.d != DOWN))
        nn = n[at[sel, 0], at[sel, 1], at[sel, 2]]
        pp, qq = (nn + f.j[sel] - c) % period, (-nn + f.j[sel] - c) % period
        size = period - band
        t = (pp + qq - 2 * band + 1) / (2.0 * size)
        inside = (pp >= band) & (qq >= band)
        rim = inside & (np.minimum(pp, qq) == band)
        rim_up = inside & (np.maximum(pp, qq) == period - 1)
        w = np.abs(pp - qq) / size
        dv = np.where(inside, .20 * (t - .45), 0) + .13 * ((t > .56) & (t < .84) & (w < .34)) - .10 * rim - .16 * rim_up
        v[sel] += dv
    out = np.zeros((len(f), 3))
    for m, ramp in RAMP.items():
        sel = f.mat == m
        i = np.clip(np.round(v[sel] * (len(ramp) - 1)), 0, len(ramp) - 1).astype(int)
        out[sel] = ramp[i]
    # the drawn face, on the foremost block of each place of it
    head = np.flatnonzero((f.part == HEAD) & (f.d == FRONT))
    order = head[np.argsort(-f.k[head])]
    top = {}
    for n in order:
        top[(int(f.i[n]), int(f.j[n]))] = n
    for r, row in enumerate(DRAWN):
        for c, g in enumerate(row):
            n = top.get((c, int(round(31.75 / STEP)) - 1 - r))
            if g != '.' and n is not None:
                out[n] = DRAW[g]
    return np.round(out).astype(np.uint8)


SKELETON = [
    ('root', None, (0, 0, 0)), ('hips', 'root', (0, 13, 0)), ('torso', 'hips', (0, 15.6, 0)), ('chest', 'torso', (0, 19, 0)),
    ('neck', 'chest', (0, 24, 0)), ('head', 'neck', (0, 24.2, 0)),
    ('right_arm', 'chest', (-6, 22, 0)), ('right_forearm', 'right_arm', (-6, 18, 0)), ('right_hand', 'right_forearm', (-6, 14.5, 0)),
    ('left_arm', 'chest', (6, 22, 0)), ('left_forearm', 'left_arm', (6, 18, 0)), ('left_hand', 'left_forearm', (6, 14.5, 0)),
    ('right_leg', 'hips', (-2, 12, 0)), ('right_shin', 'right_leg', (-2, 6, 0)), ('right_foot', 'right_shin', (-2, 2, 0)),
    ('left_leg', 'hips', (2, 12, 0)), ('left_shin', 'left_leg', (2, 6, 0)), ('left_foot', 'left_shin', (2, 2, 0)),
]

if __name__ == '__main__':
    t = time.time()
    faces = Faces(S)
    print('faces', len(faces), round(time.time() - t, 2))
    body = build(S, faces, paint(faces), NORMALS, (512, 512))
    print(write(body, SKELETON, ROOT, NAME), round(time.time() - t, 2))
