"""King Crimson's body, sculpted out of blocks from nothing (2.226.0, user request: "눈도 지금 마음에 안 들고 모델링을 전체적으로
갈아엎고 새로 만들어서 매우 퀄리티가 좋게 유튜버들이 와 모델링에 신경 좀 썼네 소리 나올정도로 만들어줘"), after the anime's design. It takes
the place of the body built from the skin the user sent (2.225.0: tools/stand/import_king_crimson.py, gone; git keeps it).

usage: python3 tools/stand/sculpt_king_crimson.py [OUT] [EYES]

It writes under src/main/resources/assets/celestialfall, or under OUT (then run tools/stand/make_king_crimson.py [OUT]: its
stances are fitted to this skeleton):

  geo/entity/king_crimson.geo.json   its skeleton: Gold Experience's own look's joints, the eyes, and two joints to a hand's
                                     fingers, so that it can make a fist
  stands/king_crimson_mesh.bin       its body
  textures/entity/king_crimson.png   its texture, the light painted in

EYES: another of the drawings of its eyes (EYE_DRAWINGS), to compare them.

The blocks and the texels are a quarter of a unit across, everywhere (tools/stand/sculpt.py: how the blocks become faces and
rectangles). First the blocks, part by part, right half only: legs, torso, belt, arms, hands, shoulder pads, collar, head
and its face, which is drawn a letter a block (FACE_ART). Then the paint: per piece a painter that gives each face a tone, 0
(its colour's darkest) to 7, from where it lies on the piece, as a cel is painted: a few flat tones with sharp borders.

The user's rules it keeps: everything Minecraft's squares ("마크 네모의 틀을 벗어나면 안돼"); nothing standing on the head's top
("저 대가리 위에 저거 뭐 얹히지 말라고", on Crazy Diamond); the eyes round ("원본 킹크림슨은 동그란데"), small ("눈이 너무 크다") and
fierce ("원작 킹크림슨은 눈이 ㅈㄴ 살벌하니까").
"""
import sys
import time
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from sculpt import (BACK, DOWN, FRONT, IN, OUT, STEP, UP, WAYS, Faces, Part, Sculpt, build, carried, shifted, smooth, write)  # noqa: E402

ASSETS = HERE.parents[1] / 'src/main/resources/assets/celestialfall'
ROOT = Path(sys.argv[1]) if len(sys.argv) > 1 else ASSETS
NAME = 'king_crimson'
EYE = sys.argv[2] if len(sys.argv) > 2 else 'A'         # which drawing of its eyes (EYE_DRAWINGS)

# ---------------------------------------------------------------- materials
CRIMSON, LATTICE, WHITE, MAUVE, PINK, GEM, SOLE, FACE, HOLE = range(1, 10)


def hexes(*h):
    return np.array([[int(x[i:i + 2], 16) for i in (0, 2, 4)] for x in h], np.float64)


RAMP = {
    CRIMSON: hexes('2c0716', '4d0d22', '78142f', 'a11c3a', 'c8294a', 'e23d5b', 'f4607a', 'ff8f9f'),
    LATTICE: hexes('4c4260', '7a6e92', 'a89cbc', 'd0c6dc', 'ece6f2', 'fbf9fd', 'ffffff', 'ffffff'),
    WHITE: hexes('3d3450', '675b7c', '9488a8', 'bdb2cc', 'dcd4e4', 'f0ebf4', 'fcfafd', 'ffffff'),
    MAUVE: hexes('1a1525', '322b3f', '4c4460', '6a607c', '887e99', 'a69db4', 'c5becf', 'e6e2ec'),
    PINK: hexes('3c1530', '6e2a4e', 'a34a72', 'd0769a', 'eb9fbb', 'fac3d6', 'ffdfe9', 'fff2f6'),
    GEM: hexes('07200f', '0f4420', '1b7031', '2f9e40', '55c54f', '8fe56a', 'c9f99c', 'f3ffe0'),
    SOLE: hexes('07200f', '0f4420', '1c6a2e', '33913a', '55b548', '86d65f', 'b9ee8a', 'e4fbc4'),
}
RAMP[FACE] = RAMP[WHITE]
RAMP[HOLE] = hexes('1d050e', '2c0716', '3e0a1b', '560e25', '6e122c', '861734', '9c1b3a', 'b02040')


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
EYES = S.add(Part('eyes', carried('eyes'), 'head', (), True, True))     # its own and Epitaph's: they shine in the dark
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


def round_out(solid):
    """A solid's blocks and those beside them, level by level."""
    out = solid.copy()
    for da in (-1, 0, 1):
        for dz in (-1, 0, 1):
            m = solid
            if da:
                m = shifted(m, 0, da, False)
                if da < 0:
                    m[0] = solid[0]
            if dz:
                m = shifted(m, 2, dz, False)
            out |= m
    return out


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
        # (how many there really are at each height, before and behind)
        for half in (Z < cz, Z >= cz):
            at_side = np.where(shell & half & (np.abs(Z - cz) < STEP), n, -1).max((0, 2))[None, :, None]
            n = np.where(half & (at_side > 0), np.floor((n + .5) * quarter / np.maximum(at_side + 1, 1)), n)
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
lattice(LEG, (Y > 2.0) & (Y < 12.5) & (A > .25), 2.0, 0, lw, lf, lb, 9.75, band=2, quarter=16)
# the knee's guard: a cut stone, terraced up to a ridge across its middle
S.fill(poly(U, Y, ((-1, 8.5), (.25, 8.5), (.75, 7.75), (1.25, 7.25), (1.62, 6.75), (1.62, 6.25), (1.25, 5.5), (.75, 4.75), (-1, 4.75)))
       & poly(Z, Y, ((-1.0, 8.75), (-1.75, 8.75), (-1.75, 8.0), (-2.0, 8.0), (-2.0, 7.5), (-2.25, 7.5), (-2.25, 7.0), (-2.5, 7.0), (-2.5, 6.25),
                     (-2.25, 6.25), (-2.25, 5.5), (-2.0, 5.5), (-2.0, 4.5), (-1.0, 4.5)))
       & ~((U > 1.25) & (Z < -2.0)) & ~((U > .9) & (Z < -2.25)), KNEE, MAUVE, 11)
# the ankle's cuff: flared at its top, cut open at its sides
cw = line(Y, (1.5, 1.6), (2.0, 1.5), (3.0, 1.5), (3.5, 1.75), (4.0, 2.0))
S.fill(tube(2.0, 0, cw, cw + .1, cw + .1, 7) & (Y > 1.75) & (Y < 3.75 + .25 * (U > 1.0) - 1.75 * np.clip(1 - np.abs(Z) / 1.2, 0, 1)), CUFF, MAUVE, 12)
# a green stone in the cut
for ca, sg in ((3.375, 1), (.625, -1)):
    g = (np.abs(Z) / .75 + np.abs(Y - 2.6) / 1.1 <= 1.05) & ((A - ca) * sg > -.2) & ((A - ca) * sg < .2 + .25 * ((np.abs(Z) < .3) & (np.abs(Y - 2.6) < .6)))
    S.fill(g, CUFF, GEM, 13)
# the shoe, and its sole and heel
plan = ((-1, -4.25), (.75, -4.25), (1.25, -3.75), (1.5, -3.0), (1.62, -2.0), (1.45, -.5), (1.45, 1.25), (1.2, 2.0), (-1, 2.0))
S.fill(poly(U, Z, plan) & poly(Z, Y, ((-4.25, .4), (-4.25, 1.0), (-4.0, 1.25), (-2.5, 1.25), (-2.5, 1.5), (2.0, 1.5), (2.0, .4))), SHOE, WHITE, 14)
S.fill(poly(U, Z, ((-1, -2.0), (1.0, -2.0), (1.25, -1.25), (1.25, 1.75), (-1, 1.75))) & poly(Z, Y, ((-2.0, 1.4), (-2.0, 1.75), (-1.5, 1.75), (-1.5, 2.25), (1.75, 2.25), (1.75, 1.4))), SHOE, WHITE, 16)
plan = ((-1, -4.5), (.75, -4.5), (1.25, -4.0), (1.5, -3.25), (1.62, -2.0), (1.45, -.5), (1.45, 1.5), (1.2, 2.25), (-1, 2.25))
S.fill(poly(U, Z, plan) & (Y < .5) & ~((Z > -.75) & (Z < .5) & (Y < .25)), SHOE, SOLE, 15)

# ================================================================ torso
tw = prof(Y, (11.5, 3.5), (13.5, 3.2), (15.2, 2.9), (16.5, 3.1), (18.5, 3.8), (20, 4.0), (22.3, 4.0), (23.3, 3.5))
tf = prof(Y, (11.5, 1.8), (14, 1.7), (16, 1.7), (18, 2.1), (19.3, 2.2), (20.6, 2.35), (22.0, 2.3), (23.3, 1.8))
tb = prof(Y, (11.5, 2.0), (14, 1.5), (16, 1.6), (18, 2.0), (20.5, 2.4), (22, 2.4), (23.3, 1.9))
S.fill(tube(0, 0, tw, tf, tb, 6) & (Y > 11.5) & (Y < 23.25), BODY, CRIMSON)
low = 19.5 + .5 * (np.abs(A - 2.1) / 2.1) ** 2
pec = (np.abs((A - 2.0) / 1.9) ** 4 + np.abs((Y - 21.1) / 1.8) ** 4 <= 1) & (Z < 0) & (Z > -tf - .5) & (Y > low)
S.fill(pec, BODY, CRIMSON)


def arched(a, y, z):
    """The belly's plates hang one over the next, arched up in the middle: a place's height as if their edges were straight."""
    drop = np.where(z < 0, line(np.floor(a / .25) * .25, (.75, 0), (1.0, .25), (1.25, .5), (1.5, .75), (1.75, 1.0), (2.0, 1.25), (2.5, 1.5)), 1.5 - .5 * (a < 1.0) * (z > 1))
    return y + np.floor(drop / .25) * .25


yy = arched(A, Y, Z)
lattice(BODY, (yy > 18.5) & (Y < 23.25), 0, 0, tw, tf + .5 * ((Y > 19.6) & (Y < 22.8)), tb, 21.25)
# (where the chest leans back over the crossing, and beside the throat)
S.clear((S.part == BODY) & (S.mat == LATTICE) & (Z < 0) & (((A < .25) & (Y > 21.75)) | ((A < 2.25) & (Y > 22.75))))
PLATES = ((18.5, 17.25), (17.25, 16.0), (16.0, 13.0))
for n, (hi, lo_) in enumerate(PLATES):
    t = .25 + .25 * (hi - yy > .5) + .25 * ((A < 1.5) & (Z < 0) & (hi - yy > .5))
    m = tube(0, 0, tw + t, np.where(Y < 18, 1.75, tf) + t, tb + t, 6) & (yy <= hi) & (yy > lo_) & (Y > 13.0)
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
S.fill(tube(6.0, 0, aw, af, af, 6) & (Y > 13.75) & (Y < 23.75), ARM, CRIMSON)
lattice(ARM, (Y > 14.75) & (Y < 23.5), 6.0, 0, aw, af, af, 19.5, band=2, quarter=16)
# the elbow's guard: a band round it, a pointed plate on its outer side
S.fill(tube(6.0, 0, 1.8, 1.8, 1.8, 6) & (Y > 17.5) & (Y < 18.25), ELBOW, MAUVE, 41)
S.fill(hull(front=((7.0, 17.0), (8.25, 17.0), (8.5, 17.5), (8.5, 18.0), (8.0, 19.0), (7.75, 19.75), (7.0, 19.75)),
            side=even((.25, 19.75), (.75, 19.0), (1.25, 18.5), (1.75, 18.0), (1.75, 17.5), (1.25, 17.0))), ELBOW, MAUVE, 42)
# the wrist's
S.fill(tube(6.0, 0, 1.7, 1.7, 1.7, 6) & (Y > 13.75) & (Y < 14.75), WRIST, MAUVE, 43)
S.fill(hull(front=((6.75, 13.5), (8.0, 13.5), (8.25, 14.0), (8.0, 14.75), (7.75, 15.75), (7.5, 16.25), (6.75, 16.25)),
            side=even((.25, 16.25), (.75, 15.5), (1.25, 15.0), (1.75, 14.5), (1.75, 14.0), (1.25, 13.5))), WRIST, MAUVE, 44)

# ================================================================ hands
# the back of the hand looks outwards, the fingers half closed, each joint a step further in; a green stone on every
# knuckle. The fingers turn at their knuckles and at their middle joint (right_fingers, right_tips): a fist can be made
hf = prof(Y, (14.25, 1.1), (13.75, 1.2), (13.5, 1.9), (12.5, 1.9))     # narrower where it goes into the wrist's band
S.fill(tube(6.1, -.1, .9, hf, hf, 7) & (Y > 12.5) & (Y < 14.25), HAND, WHITE, 51)
FINGERS = (('index', -2.0, (12.75, 11.75, 11.0, 10.25)), ('middle', -1.0, (12.75, 11.5, 10.75, 10.0)),
           ('ring', 0.0, (12.75, 11.75, 11.0, 10.25)), ('pinky', 1.0, (12.75, 12.0, 11.25, 10.75)))
for n, (name, z0, joints) in enumerate(FINGERS):
    for k in range(3):
        a0 = (5.75, 5.5, 5.0)[k]
        S.fill(S.box(a0, a0 + (1.0, .75, .75)[k], joints[k + 1], joints[k], z0, z0 + .75),
               S.add(Part(f'{name}_{k + 1}', carried('right_fingers' if k == 0 else 'right_tips'), 'arm')), WHITE, 52 + n)
    for w, y0, y1, a1 in ((.125, 12.0, 13.25, 7.0), (.375, 12.25, 13.0, 7.0), (.125, 12.25, 13.0, 7.25)):
        S.fill(S.box(6.5, a1, y0, y1, z0 + .375 - w, z0 + .375 + w), HAND, GEM, 56)
# the thumb before the palm
S.fill(S.box(5.0, 5.75, 12.5, 13.75, -2.5, -1.75) | S.box(4.75, 5.5, 11.5, 12.5, -2.75, -2.0), HAND, WHITE, 57)

# ================================================================ the shoulder pads
S.fill(hull(front=((4.25, 21.0), (4.25, 23.75), (4.75, 24.25), (5.25, 24.75), (5.75, 25.0), (7.25, 25.0), (7.75, 24.75), (8.25, 24.25),
                   (8.75, 23.5), (9.0, 22.5), (9.0, 21.0), (9.25, 20.5), (9.5, 20.0), (9.5, 19.5), (9.0, 19.5), (7.5, 20.0), (6.0, 20.5)),
            side=even((1.75, 25.0), (2.25, 24.75), (2.75, 24.25), (3.0, 23.5), (3.0, 20.75), (3.25, 20.25), (3.25, 19.0)),
            top=((4, -2.0), (4.5, -2.25), (5, -2.75), (5.5, -3.25), (8.25, -3.25), (8.75, -2.75), (9.25, -2.25), (9.5, -1.75),
                 (9.5, 1.75), (9.25, 2.25), (8.75, 2.75), (8.25, 3.25), (5.5, 3.25), (5, 2.75), (4.5, 2.25), (4, 2.0))), PAD, WHITE, 61)
S.clear((S.part == PAD) & hull(front=((4.5, 19), (4.5, 22.5), (5, 23.25), (8, 23.25), (8.5, 22.5), (8.5, 19)), side=even((2.5, 23.5), (2.5, 19)))
        & (Y < line(A, (4, 21.5), (6, 21.25), (9, 20.5))))
# the round holes before and behind, open towards the chest between two hooks; dark red inside
hole = ((A - 5.1) / .95) ** 2 + ((Y - 21.75) / .95) ** 2 <= 1
S.clear(hole & (np.abs(Z) > 2.2) & (S.part == PAD))
S.fill(hole & (np.abs(Z) > 2.0) & (np.abs(Z) < 2.5), PAD, HOLE, 62)

# ================================================================ the collar and the yoke
# before, two lapels turned out over the chest; at the sides and behind, a wall round the neck
lapel = poly(A, Y, ((4.5, 25.5), (4.5, 22.75), (4.25, 22.25), (4.0, 22.0), (3.0, 22.0), (2.5, 22.25), (2.25, 22.75), (2.5, 23.25), (2.75, 24.0), (3.25, 24.75), (3.5, 25.5)))
S.fill(lapel & (Z > -3.0) & (Z < -2.0), YOKE, WHITE, 71, over=False)
S.fill(S.box(3.75, 4.5, 22.25, 25.5, -2.0, 1.5) | S.box(3.75, 4.5, 22.25, 25.0, 1.5, 2.25) | S.box(3.25, 4.25, 22.25, 24.5, 2.0, 3.0), YOKE, WHITE, 71, over=False)
S.fill(S.box(-1, 3.5, 22.25, 24.25, 2.5, 3.25), YOKE, WHITE, 71, over=False)
S.fill(S.box(4.5, 4.75, 24.75, 25.5, -2.75, 1.5) | S.box(4.5, 4.75, 23.5, 24.75, -1.75, 1.5), YOKE, WHITE, 71, over=False)
# the mauve lining that shows inside it, behind up to the head (no sky shows past the chin)
lining = poly(A, Y, ((3.75, 25.0), (3.75, 23.0), (2.25, 22.75), (1.75, 23.0), (1.75, 23.5), (2.25, 24.0), (2.5, 24.5), (3.0, 25.0)))
S.fill(lining & (Z > -2.5) & (Z < -2.0), YOKE, MAUVE, 74, over=False)
S.fill(S.box(3.5, 3.75, 22.5, 25.0, -2.25, 2.0) | S.box(-1, 3.5, 22.5, 24.75, 2.25, 2.5), YOKE, MAUVE, 74, over=False)
# its cape down the back, to a point
S.fill(poly(A, Y, ((-1, 19.0), (.25, 19.0), (.5, 19.5), (1.0, 20.5), (1.75, 21.25), (3.0, 21.75), (4.25, 22.0), (4.25, 23.5), (-1, 23.5)))
       & (Z > 1.5) & (Z < 3.0 + .25 * (A < .5)), YOKE, WHITE, 72, over=False)
# what of them lies inside the collar is of the lining too: white, it would shine out between the chin and the lapels
S.fill(S.box(-1, 3.5, 22.25, 25.0, 1.0, 2.25) & (S.part == YOKE), YOKE, MAUVE, 74)

# ================================================================ neck and head
nr = .2 * ((np.floor(Y / .25).astype(int) % 2) == 0)
S.fill(tube(0, 0, 1.9 + nr, 1.7 + nr, 1.9 + nr, 5) & (Y > 22.5) & (Y < 25), NECK, MAUVE, 73, over=False)
hw = prof(Y, (24, 3.0), (25.5, 3.25), (27.5, 3.5), (30, 3.75), (32, 3.75))
S.fill(tube(0, 0, hw, 3.25, 3.5, 8) & (Y > 24.75) & (Y < 31.75), HEAD, CRIMSON, 81)
lattice(HEAD, (Y > 24.75) & (Y < 31.75), 0, 0, hw, np.full_like(Y, 3.25), np.full_like(Y, 3.5), 28, 12, 2, 81, quarter=30)
# the face, drawn a letter a block: its right half, from the middle outwards, rows down from the top (y 31.75). Per row:
# what each block is, how far it stands out of the face (blocks), what is drawn on it
#   F Epitaph's frame  P its face  W the face  R the helmet (left as it is)  . nothing
#   drawn: k ink  d dark  m middle  l light  the eyes: E g G h dark to pale green  K the pupil
#          t teeth  s the gaps between them  p q r Epitaph's pinks, middle to darkest
FACE_ART = """
FFFFFFFFRRRRRRR 111111110000000 ...............
PPPPFFFFFRRRRRR 222222111000000 ...............
PPPPPFFFFFRRRRR 222222211000000 ...............
PPPPPPFFFFRRRRR 222222222100000 r..............
PPPPPPFFFFFRRRR 222222222210000 rp.............
PPPPPPFFFFFRRRR 222222222210000 p.rr...........
PPPPPPFFFFFRRRR 222222222210000 ..EGp..........
PPPPPPFFFFFRRRR 222222222210000 .p.p...........
PPPPPPFFFFFRRRR 222222222210000 qp.............
PPPPPPFFFFWRRRR 222222222210000 rrr............
PPPPPFFFFFWRRRR 222222222210000 tstr...........
PPPPPFFFFWWRRRR 222222222110000 tsttr..........
PPPPFFFFFWWRRR. 222222221110000 rrrr...........
PPPFFFFFWWWRRR. 222222211110000 .......k.......
PPFFFFFWWWRRRR. 222222111100000 r.....kk.......
FFFFFFWWWRRRRR. 222220000000000 ....kEEE.......
FFFFFWWWWRRRRR. 222200000000000 ...kEgGgE......
FFFFWWWWWRRRRR. 222100000000000 ..kkgGKGg......
FFWWWWWWWWWRR.. 221100000110000 .kk.gGhGg......
FWWWWWWWWWWRR.. 221100000110000 k.kk.ghg.......
WWWWWWWWWWWRR.. 221111111110000 ..lkk....m.....
WWWWWWWWWWWRR.. 221111111110000 ..l.kk...m.....
WWWWWWWWWWWRR.. 221111111110000 ..l..k...m.....
WWWWWWWWWWWRR.. 221111111110000 mm.......m.....
WWWWWWWWWWWR... 111111111100000 kkk......m.....
WWWWWWWWWWW.... 000111111100000 tstk....m......
WWWWWWWWWWW.... 000011111100000 tsttk...m......
WWWWWWWWWW..... 111111111000000 kkkk....m......
WWWWWWWWW...... 111111110000000 .....l.........
WWWWWWWW....... 111111110000000 dm.............
WWWWWW......... 111111000000000 d..............
WWWWW.......... 111110000000000 ...............
"""
EYE_DRAWINGS = {    # drawn over it: the eye's five rows (15 to 19), its columns 4 to 8 (a . leaves what the face has there)
    'A': ('.EEE.', 'EgGgE', 'gGKGg', 'gGhGg', '.ghg.'),         # round, a small pupil in its middle, as the anime's
    'C': ('.EEE.', 'EgKgE', 'gGKGg', 'gGhGg', '.ghg.'),         # a slit of a pupil
    'E': ('.kkk.', 'EEKEE', 'EgKgE', 'gGhGg', '.GhG.'),         # a heavy lid over it
}
FRONT_Z = -3.75
rows = [r.split() for r in FACE_ART.strip().split('\n')]
for r, (reg, rel, _) in enumerate(rows):
    y1 = 31.75 - r * STEP
    for c, (g, h) in enumerate(zip(reg, rel)):
        if g in 'R.':
            continue
        m = S.box(c * STEP, (c + 1) * STEP, y1 - STEP, y1, FRONT_Z - int(h) * STEP, -2.0 if r < 24 else -1.0)
        S.fill(m, HEAD, {'F': MAUVE, 'P': PINK, 'W': FACE}[g], {'F': 82, 'P': 83, 'W': 84}[g])
# over the head's top the lines go on from its sides, and meet in the middle
n, c, period, band = LINES[HEAD]
top = int(31.5 / STEP)
rim_n = n[int(3.75 / STEP) - 1, top][None, None, :]
j = top + 1 + (int(3.75 / STEP) - 1 - np.floor(A / STEP).astype(int))
on = (((rim_n + j - c) % period) < band) | (((-rim_n + j - c) % period) < band)
S.fill(on & (S.part == 0) & (Y > 31.75) & (Y < 32) & (shifted(S.part, 1, -1) == HEAD) & (shifted(S.mat, 1, -1) == CRIMSON), HEAD, LATTICE, 81, soft=True)
DRAWN = [r[2] for r in rows]
for r, e in enumerate(EYE_DRAWINGS[EYE]):
    DRAWN[15 + r] = DRAWN[15 + r][:4] + ''.join(n if n != '.' else o for n, o in zip(e, DRAWN[15 + r][4:9])) + DRAWN[15 + r][9:]
DRAW = {k: hexes(v)[0] for k, v in dict(
    k='1a1022', d='5b4e70', m='9488a8', l='bdb2cc', E='0f4420', g='2f9e40', G='6fdc55', h='b9f58a', K='06120a', t='ffffff', s='a99dba',
    p='d0769a', q='a34a72', r='5a2040').items()}


def rim_of(letter, q):
    """Whether each face lies on the face's map in a cell of that letter with another beside or under it."""
    m = np.array([[g == letter for g in r[0]] for r in rows])
    m = np.pad(m, ((0, 1), (0, 1)))
    rim = m[:-1, :-1] & ~(m[:-1, 1:] & m[1:, :-1])
    r, c = np.floor((31.75 - q.y) / STEP).astype(int), np.floor(q.a / STEP).astype(int)
    ok = (r >= 0) & (r < rim.shape[0]) & (c < rim.shape[1])
    return ok & rim[np.where(ok, r, 0), np.where(ok, c, 0)]

# the normal the game lights a face by. Its two lamps shine from above, one a little from the north and one from the south:
# tilted this far up, an upright face is as bright as it gets whichever way it looks and however its limb leans in a stance,
# so that a round form made of steps is not striped: the light on it is the painted one alone. (A limb swung far still
# darkens as any does.) What looks down is lit as if it looked a little aside: in shade, not black.
TILT = .8
NORMALS = {IN: (-.6, TILT, 0), OUT: (.6, TILT, 0), DOWN: (0, .1, -.995), UP: (0, 1, 0), FRONT: (0, TILT, -.6), BACK: (0, TILT, .6)}
EXPOSURE = .93      # so its colours are painted this much darker than they are to look (the game's light no longer dims them)


PAINTER = {}        # per piece: its tones, 0 (its ramp's darkest) to 7


def paints(*pieces):
    def put(fn):
        for p in pieces:
            PAINTER[p] = fn
        return fn
    return put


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


@paints(61)
def pads(q):
    light = dome(q, 6.4, 21.0, 2.9, 3.8, 3.3)
    t = 3 + steps(light, .02, .40, .70)
    # the flared rim: a line of shade over it, its lip bright
    rim = line(q.a, (4.0, 20.75), (6.0, 20.5), (9.5, 20.25))
    t = np.where((q.y < rim + .25) & (q.y > rim), 2.6, t)
    t = np.where(q.y < rim, 5, t)
    t = np.where(q.top, 5 - 1.0 * (q.y < 24.0) + 1.0 * (q.y > 24.9), t)
    t = np.where((q.a < 4.75) & ~q.top, np.minimum(t, 3), t)            # turned away towards the collar
    # the fold from the hole down to the rim
    t -= 1.0 * ((np.abs(q.z) > 2.5) & (q.a > 4.6) & (q.a < 7.0) & (q.y < 21.25 - .45 * (q.a - 4.6)) & (q.y > rim + .25))
    return t


@paints(62)
def holes(q):
    return 3.6 + 1.0 * (q.y < 21.75) + 1.0 * (q.y < 21.25)


@paints(71, 72)
def collar(q):
    t = 5 - 1.0 * q.flank + 1.0 * q.top
    # a lapel: its turned-out edge in the light, a crease down its middle, its lower end in shade
    lapel = q.front & (q.d == FRONT)
    t = np.where(lapel & (q.a > 4.0), 6, t)
    t = np.where(lapel & (np.abs(q.a - 3.625 - .25 * (q.y > 23.6)) < .13) & (q.y > 22.7) & (q.y < 24.6), 3, t)
    t = np.where(lapel & (q.y < 22.75), 4 - 1.0 * (q.y < 22.25), t)
    cape = ~q.front & (q.d == BACK)
    t = np.where(cape, 3 + steps(q.y + .35 * q.a, 21.2, 22.2, 23.4), t)
    t = np.where(cape & (q.a < .25), t - 1, t)
    return t


@paints(74)
def lining(q):
    return 3 + 1.0 * (q.y > 24) - 1.0 * (q.y < 23)


@paints(21, 22, 23)
def belly(q):
    h = arched(q.a, q.y, q.z)
    top = np.select([h > 17.25, h > 16.0], [18.5, 17.25], 16.0)
    s = top - h                                         # how far under its upper edge
    t = 2 + steps(s, .25, .5, .75)
    t = t + 1.0 * ((s > .9) & (q.a < 1.0))
    # its middle bulges between two seams
    seam = 1.375 - .25 * (h < 14.75) - .5 * (h < 14.25)
    t = np.where((np.abs(q.a - seam) < .13) & (s > .5) & q.front & ~q.flank, 3, t)
    t = np.where((q.a > seam) & (q.a < 1.5) & q.front & ~q.flank & (h < 14.75), 4, t)
    t = t - 1.0 * (q.side > .8) * (q.a > 2.5)
    return np.where(q.front | (q.a > 2.5), t, np.where(q.a < .25, 2, t))


BELT_LOW = (0, 12), (1, 12), (1.75, 12.25), (2.75, 13), (3.75, 13.75), (4.5, 14.25), (5, 15)
BELT_HIGH = (0, 13.75), (1, 13.75), (2, 14), (3, 14.75), (3.75, 15.5), (4.25, 15.75)


@paints(31)
def belt(q):
    # polished metal: pale wings, a dark reflection and a streak of light down either side of its middle, its edges bright
    x = q.a - .35 * (q.y - 13)
    front = np.select([x < .8, x < 1.35, x < 2.0, x < 2.9, x < 3.8], [4, 3, 5, 4, 5], 6)
    low, high = line(q.a, *BELT_LOW), line(q.a, *BELT_HIGH)
    front = np.where((q.y - low < .3) & (q.a < 3.6), 5 + 1.0 * (x > 1.35) * (x < 2.0), front)
    front = np.where((high - q.y < .3) & (q.a < 3.0), 5 + 1.0 * (x > 1.35) * (x < 2.0), front)
    back = 4 + steps(q.y + .35 * q.a, 14.9, 16.2) + 1.0 * (np.abs(x - 1.9) < .38)
    return np.where(q.front, front - 1.0 * q.flank * (q.a < 3), back - 1.0 * (q.deep == 0)) + .6 * q.top


@paints(32)
def girdle(q):
    # before: in the belt's shadow, a streak, a pale tip
    x = q.a - .35 * (q.y - 11)
    front = np.select([x < .9, x < 1.3, x < 1.8], [3, 4, 5], 3)
    front = np.where(line(q.a, *BELT_LOW) - q.y < .55, 2 + 1.0 * (x > .9) * (x < 1.8), front)
    front = np.where((q.y < 11.1) & (q.a < .8), 4 + 1.0 * (q.y < 10.8), front)
    # behind, two shells with a groove between them
    back = 4 - 1.0 * (q.y < 11.4) - 1.0 * (q.y < 10.75) - 1.0 * (q.a > 3.5) + 1.0 * ((q.y > 12.4) & (q.y < 13.1) & (np.abs(q.a - 1.9) < 1.3))
    back = np.where(q.a < .5, 2, back) - 1.0 * (q.deep == 0)
    return np.where(q.front, front, back) + .6 * q.top


@paints(11)
def knee(q):
    # a cut stone: its upper half pale, its lower half mauve, one side of each in the light, its rim turned away
    t = np.where(q.y > 6.5, np.where(q.a < 2.0, 6, 5), np.where(q.a < 2.0, 4, 3))
    t = np.where(np.abs(q.a - 2) > 1.25, t - 1, t)
    return t - .6 * ((q.y < 5.25) & (q.d == FRONT)) + .6 * q.top


@paints(12)
def cuffs(q):
    t = 3 + steps(q.y, 2.4, 3.4) + .6 * q.top - 1.0 * (q.y < 2.0)
    return t + 1.0 * ((np.abs(q.a - 2.75) < .38) & (q.y > 2.0) & (q.y < 3.5) & (q.d == FRONT))


@paints(41, 43)
def bands(q):
    return 3.4 + .8 * q.top - 1.0 * q.under - .6 * (q.deep == 0)


@paints(42, 44)
def guards(q):
    elbow = q.y > 16.8
    y = q.y - np.where(elbow, 17.0, 13.5)
    t = 3 + steps(y, .5, 1.0) + .6 * q.top
    # the black triangle in its middle
    row = np.round((y - .625) / .25)
    tri = ((q.d == OUT) | q.top) & (row >= 0) & (row < 4) & (np.abs(q.z) < (1.0, .75, .5, .25)[0] - .25 * row)
    return np.where(tri, 0, t)


@paints(51, 52, 53, 54, 55, 57)
def hands(q):
    t = 5 - 1.0 * (q.d == IN) + .6 * q.top - 1.2 * q.under
    joint = np.zeros(len(q.y), bool)
    for y0 in (11.75, 11.0):
        joint |= np.abs(q.y - y0 + .125) < .13
    t = np.where(joint & (q.y < 12.5) & ~q.top, 3, t)
    return t - 1.0 * (q.y < 10.8)


@paints(82)
def frame(q):
    # Epitaph's hood: its rim light, a groove round the pink face, darker down to its point
    t = 3 + steps(q.y, 27.6, 29.2, 31.0) - .8 * q.flank * (q.d == IN)
    t = np.where((q.d == FRONT) & rim_of('F', q), 2.0, t)
    return np.where(q.deep == 0, 1.6, t) + .4 * q.top


@paints(83)
def epitaph(q):
    r = np.hypot(q.a / 1.6, (q.y - 29.9) / 2.1)
    return 5 - steps(r, .62, .92) - .6 * q.under


@paints(84)
def visage(q):
    # lit on its brow, nose and cheeks, in shade down its jaw
    jaw = q.a + .55 * (25.2 - q.y)
    t = 6 - steps(jaw, 1.9, 2.6) * (q.y < 26.6) - 1.0 * q.flank * (q.d != FRONT) - 1.2 * q.under
    return t


@paints(73)
def throat(q):
    return 2.6 + 1.0 * (np.floor(q.y / .25).astype(int) % 2 == 0) - 1.0 * q.under


@paints(56, 13)
def stones(q):
    # cut stones: their upper half bright, their lower half deep, a glint
    y = q.y - np.where(q.y > 8, 12.625, 2.6)
    t = 3 + steps(y, -.13, .13)
    return t + 1.5 * ((y > .13) & (y < .38)) * (q.a > 7.0) - .8 * (q.deep == 0) * (y < 0)


@paints(25, 26, 27)
def scales(q):
    return 3 + 1.0 * q.top + 1.0 * (q.a < .25) + 1.0 * (q.z > 2.75)


@paints(14, 16)
def shoes(q):
    u = np.abs(q.a - 2)
    t = 5 + 1.0 * q.top - .8 * (q.side > .75) - 1.0 * (q.y < .75) * ~q.top - .6 * (q.d == BACK)
    # the seam round its toe, and the edge of the tongue
    seam = q.top & (q.y < 1.6) & (((np.abs(u - .875) < .13) & (q.z > -3.7) & (q.z < -1.6)) | ((np.abs(q.z + 3.625) < .13) & (u < 1)))
    t = np.where(seam, 3, t)
    return np.where((q.y > 1.5) & (q.y < 1.75) & (q.d == FRONT), 3, t)


@paints(15)
def soles(q):
    return 4 - 1.0 * (q.y < .25) + 1.0 * q.top


def paint(f):
    red_side = np.isin(f.mat, (CRIMSON, LATTICE))
    # how far each face is from where its piece ends (another piece begins)
    kind = f.piece * 100 + f.part
    ends = ((f.beside >= 0) & (kind[f.beside] != kind[:, None])).any(1)
    deep = f.spread(ends, 8, kind)
    up, face_on = f.form[:, 1], np.abs(f.form[:, 2])
    v = .66 + .13 * up + .07 * (face_on - .5) - .10 * (f.d == DOWN)
    v = v + .09 * (f.mat == WHITE) + .12 * (f.mat == LATTICE) + .08 * (f.mat == MAUVE)
    for piece in np.unique(f.piece):
        if piece in PAINTER:
            sel = np.flatnonzero((f.piece == piece) & ~red_side)
            v[sel] = np.broadcast_to(PAINTER[piece](Look(f, sel, deep)), len(sel)) / 7
    shade = np.clip(1 - f.ao - .12, 0, 1)                   # the corners the light does not reach
    v = v - .55 * shade
    # the diamonds between the lattice's lines: quilted, lit above, dark along the lines
    red = f.mat == CRIMSON
    step = np.array([w[0] for w in WAYS])[f.d], np.array([w[1] for w in WAYS])[f.d]
    at = np.column_stack([f.i, f.j, f.k])
    at[np.arange(len(f)), step[0]] += step[1]
    at = np.clip(at, 0, np.array(S.shape) - 1)
    for part, (n, c, period, band) in LINES.items():
        sel = np.flatnonzero(red & (f.part == part) & (f.d != DOWN))
        nn = n[at[sel, 0], at[sel, 1], at[sel, 2]]
        pp, qq = (nn + f.j[sel] - c) % period, (-nn + f.j[sel] - c) % period
        size = period - band
        t = (pp + qq - 2 * band + 1) / (2.0 * size)
        inside = (pp >= band) & (qq >= band)
        rim, rim_up = (((f.turn[sel, q] == 1) & (f.beside[sel, q] >= 0) & (f.mat[f.beside[sel, q]] == LATTICE)) for q in (2, 3))
        w = np.abs(pp - qq) / size
        dv = np.where(inside, .20 * (t - .45), 0) + .13 * ((t > .56) & (t < .84) & (w < .34)) - .10 * rim - .16 * rim_up
        v[sel] += dv
        v[sel] = np.where(rim_up, np.minimum(v[sel], .2), v[sel])
    # the lattice: its lines bright on top, their sides in shade (the higher side less), so that they stay sharp seen aslant
    way = np.array([(sign if axis == n else 0) for axis, sign in WAYS for n in range(3)], float).reshape(6, 3)
    wall = (f.mat == LATTICE) & ((f.form * way[f.d]).sum(1) < .45)
    v = np.where(wall, np.select([f.d == UP, f.d == DOWN], [4, 2], 3) / 7, v)
    # the throat, round the neck and under the chin: one tone, in the head's shade
    bare = red & (f.part == BODY) & (f.y > 22.5)
    v = np.where(bare, (3 + 1.0 * (f.y < 22.75)) / 7, v)
    out = np.zeros((len(f), 3))
    for m, ramp in RAMP.items():
        sel = f.mat == m
        i = np.clip(np.round(v[sel] * (len(ramp) - 1)), 0, len(ramp) - 1).astype(int)
        out[sel] = ramp[i] * EXPOSURE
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
                out[n] = DRAW[g] * EXPOSURE
                if g in 'EgGhK':
                    f.part[n] = EYES
    return np.round(out).astype(np.uint8)


SKELETON = [
    ('root', None, (0, 0, 0)), ('hips', 'root', (0, 13, 0)), ('torso', 'hips', (0, 15.6, 0)), ('chest', 'torso', (0, 19, 0)),
    ('neck', 'chest', (0, 24, 0)), ('head', 'neck', (0, 24.2, 0)), ('eyes', 'head', (0, 24.2, 0)),
    ('right_arm', 'chest', (-6, 22, 0)), ('right_forearm', 'right_arm', (-6, 18, 0)), ('right_hand', 'right_forearm', (-6, 14.5, 0)),
    ('right_fingers', 'right_hand', (-6.25, 12.5, 0)), ('right_tips', 'right_fingers', (-6, 11.5, 0)),
    ('left_arm', 'chest', (6, 22, 0)), ('left_forearm', 'left_arm', (6, 18, 0)), ('left_hand', 'left_forearm', (6, 14.5, 0)),
    ('left_fingers', 'left_hand', (6.25, 12.5, 0)), ('left_tips', 'left_fingers', (6, 11.5, 0)),
    ('right_leg', 'hips', (-2, 12, 0)), ('right_shin', 'right_leg', (-2, 6, 0)), ('right_foot', 'right_shin', (-2, 2, 0)),
    ('left_leg', 'hips', (2, 12, 0)), ('left_shin', 'left_leg', (2, 6, 0)), ('left_foot', 'left_shin', (2, 2, 0)),
]

if __name__ == '__main__':
    t = time.time()
    faces = Faces(S)
    print('faces', len(faces), round(time.time() - t, 2))
    body = build(S, faces, paint(faces), NORMALS, (512, 512))
    print(write(body, SKELETON, ROOT, NAME), round(time.time() - t, 2))
