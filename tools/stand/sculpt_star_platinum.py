"""Star Platinum's body, sculpted out of blocks from nothing (2.227.0, user request: "이제 모든 스탠드들을 저렇게 리메이크 해줘", after
King Crimson's: tools/stand/sculpt_king_crimson.py), after the anime's design.

usage: python3 tools/stand/sculpt_star_platinum.py [OUT]

It writes under src/main/resources/assets/celestialfall, or under OUT (then run tools/stand/make_star_platinum.py [OUT]: its
stances are fitted to this skeleton).
"""
import math
import sys
import time
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from sculpt import (BACK, BENDS, DOWN, EXPOSURE, FRONT, IN, NORMALS, OUT, STEP, UP, WAYS, Faces, Look, Part, Sculpt,  # noqa: E402
                    arm_weights, body_weights, build, calm, carried, dome, even, hexes, leg_weights, line, neck_weights, onto, over,
                    plate, poly, prof, shifted, smooth, steps, undersides, write)

ASSETS = HERE.parents[1] / 'src/main/resources/assets/celestialfall'
ROOT = Path(sys.argv[1]) if len(sys.argv) > 1 else ASSETS
NAME = 'star_platinum'

# ---------------------------------------------------------------- materials
SKIN, GOLD, SEAM, GREEN, RED, CLOTH, HAIR, GEM = range(1, 9)
RAMP = {
    SKIN: hexes('17132f', '2b2456', '443b80', '6056a8', '7f74c8', '9d93de', 'c0b8f0', 'e4dffc'),
    GOLD: hexes('2b1a0c', '583a1a', '89622a', 'b98d3a', 'dcb452', 'f2d57c', 'fcebb0', 'fffbe6'),
    SEAM: hexes('4a3420', '7a5c34', 'ad8b52', 'd3b57a', 'ead4a0', 'f7e9c4', 'fdf6e2', 'ffffff'),
    GREEN: hexes('040907', '0a1712', '122a21', '1b4133', '285f49', '3b8465', '63ae8a', 'a8dec3'),
    RED: hexes('34090a', '611214', '93201a', 'c3371f', 'e5562a', 'f77d40', 'ffa96c', 'ffd6aa'),
    CLOTH: hexes('3a3658', '625e86', '918db4', 'bcb9d6', 'dddcec', 'f1f0f8', 'ffffff', 'ffffff'),
    HAIR: hexes('06050b', '0d0b15', '171425', '261f3c', '3a305b', '574a84', '8072b0', 'b5a9da'),
    GEM: hexes('0b2420', '17463d', '2c7466', '4fa592', '86cdb9', 'b9e8d9', 'e2f8f0', 'ffffff'),
}

# ---------------------------------------------------------------- the blocks
S = Sculpt(44, 136, 60, -7.5)
A, Y, Z = S.a, S.y, S.z
tube, hull = S.tube, S.hull
BODY = S.add(Part('body', body_weights, 'torso', BENDS['body'], True))
NECK = S.add(Part('neck', neck_weights, 'torso', BENDS['neck'], True))
HEAD = S.add(Part('head', carried('head'), 'head', (), True))
BELT = S.add(Part('belt', carried('hips'), 'torso', (), True, sink=.001))
ARM = S.add(Part('arm', arm_weights, 'arm', BENDS['arm']))
PAD = S.add(Part('pad', carried('right_arm'), 'arm', sink=.001))
ELBOW = S.add(Part('elbow', carried({'right_arm': .5, 'right_forearm': .5}), 'arm', sink=.009))
SLEEVE = S.add(Part('sleeve', carried('right_forearm'), 'arm'))
HAND = S.add(Part('hand', carried('right_hand'), 'arm'))
LEG = S.add(Part('leg', leg_weights, 'leg', BENDS['leg']))
KNEE = S.add(Part('knee', carried({'right_leg': .5, 'right_shin': .5}), 'leg', sink=.009))
BOOT = S.add(Part('boot', carried('right_shin'), 'leg'))
SCARF = S.add(Part('scarf', carried('chest'), 'torso', (), True, sink=.001))


def on_front(solid):
    """The blocks just before a solid."""
    return shifted(solid, 2, 1, False) & ~solid


def on_back(solid):
    return shifted(solid, 2, -1, False) & ~solid


def on_side(solid):
    """The blocks just outside a solid's outer side."""
    return shifted(solid, 0, -1, False) & ~solid


def disc(u, v, r, n=2.0):
    return np.abs(u / r) ** n + np.abs(v / r) ** n <= 1


# ================================================================ legs
LX = 2.25
U = np.abs(A - LX)
LEGS = (((13, 1.9), (10.75, 2.0), (8.5, 1.8), (7, 1.6), (5, 1.75), (3.5, 1.6), (2, 1.5)),          # half as wide as it is at each
        ((13, 2.0), (10.5, 2.35), (8.5, 2.1), (7, 1.75), (5.5, 1.65), (3, 1.5)),                   # height, how far it goes to the
        ((13, 2.3), (11.5, 2.35), (8.5, 1.9), (7, 1.6), (5, 2.1), (4.2, 2.05), (3, 1.6)))          # front, to the back
lw, lf, lb = (prof(Y, *p) for p in LEGS)
S.fill(tube(LX, 0, lw, lf, lb, 5) & (Y > 1.5) & (Y < 13.25), LEG, SKIN, 1)
leg = S.part == LEG
# the seams: a cord that waves down the thigh before, one outside; a straight one down the shin
wave = .45 * np.sin(2 * np.pi * (Y - 12.0) / 4.8)
S.fill(on_front(leg) & (np.abs(A - (LX + .8 + wave)) < .125) & (Y > 7.25) & (Y < 12.75), LEG, SEAM, 2, soft=True)
S.fill(on_side(leg) & (np.abs(Z - (.1 + wave)) < .125) & (Y > 7.25) & (Y < 12.75), LEG, SEAM, 2, soft=True)
S.fill(on_front(leg) & (np.abs(U - .125) < .1) & (A > LX) & (Y > 3.0) & (Y < 5.75), LEG, SEAM, 2, soft=True)
# the knee: a dark cloth wound round it, and the big round disc before it
S.fill(tube(LX, 0, lw + .25, lf + .3, lb + .3, 5) & (Y > 5.75) & (Y < 7.5), KNEE, GREEN, 11)
for r, z1 in ((1.55, -2.5), (1.15, -2.75), (.7, -3.0)):
    S.fill(disc(A - LX, Y - 6.625, r, 2.3) & (Z < -1.5) & (Z > z1), KNEE, GOLD, 12)
# the boot: a plain block as broad as the leg, no shoe; its cuff turned down over it
S.fill(S.box(LX - 2, LX + 2, 0, 2.75, -2.0, 2.0) & ~((U > 1.75) & (np.abs(Z) > 1.75)), BOOT, GREEN, 13)
S.fill(tube(LX, 0, 2.1, 2.35, 2.35, 6) & (Y > 2.5 - .75 * np.clip(1 - U / 1.9, 0, 1)) & (Y < 3.75 - .75 * np.clip(1 - U / 1.25, 0, 1) * (Z < 0)), BOOT, GREEN, 14)

# ================================================================ torso
# broad at the chest and the shoulders, narrow at the waist
TRUNK = (((11.5, 3.9), (13, 3.5), (15, 3.2), (16.5, 3.4), (18, 4.1), (19.5, 4.75), (21, 5.1), (22.5, 5.1), (23.5, 4.3)),
         ((11.5, 2.0), (14, 1.8), (16, 1.85), (18, 2.2), (19.5, 2.65), (21, 2.9), (22.5, 2.6), (23.5, 2.0)),
         ((11.5, 2.2), (13, 2.0), (15, 1.7), (16.5, 1.85), (18, 2.3), (19.5, 2.8), (21, 3.0), (22.5, 2.8), (23.5, 2.3)))
tw, tf, tb = (prof(Y, *p) for p in TRUNK)
S.fill(tube(0, 0, tw, tf, tb, 4.5) & (Y > 11.25) & (Y < 23.5), BODY, SKIN, 21)
S.clear((S.part == BODY) & (A < .25) & (Z > tb - .3) & (Y > 14) & (Y < 21.5))
# the chest's two plates, and the belly's muscles
pec = (np.abs((A - 2.45) / 2.35) ** 3.2 + np.abs((Y - 20.7) / 1.8) ** 3.2 <= 1) & (Z < 0)
S.fill(pec & (Z > -tf - .5), BODY, SKIN, 22)
for n, (y0, y1, w) in enumerate(((17.5, 18.5, 1.75), (16.25, 17.25, 1.75), (14.75, 16.0, 1.5))):
    S.fill((A > .125) & (A < w) & (Y > y0) & (Y < y1) & (Z < 0) & (Z > -tf - .25) & ~((A > w - .25) & ((Y < y0 + .25) | (Y > y1 - .25))), BODY, SKIN, 23 + n)
# the seam that waves down each side of it, before and behind
body = S.part == BODY
edge = tw - 1.0 + .4 * np.sin(2 * np.pi * (Y - 21.8) / 4.8)
S.fill(on_front(body) & (np.abs(A - edge) < .125) & (Y > 13.5) & (Y < 22), BODY, SEAM, 27, soft=True)
S.fill(on_back(body) & (np.abs(A - edge) < .125) & (Y > 13.5) & (Y < 22), BODY, SEAM, 27, soft=True)

# ================================================================ the belt
S.fill(tube(0, 0, 3.9, 2.35, 2.5, 5) & (Y > 12.5) & (Y < 13.5), BELT, GOLD, 31)
EGG = 1.9
for r, z1 in ((1.05, -2.75), (.8, -3.0)):
    S.fill((np.abs((A - EGG) / (r * 1.2)) ** 2.2 + np.abs((Y - 13.0) / r) ** 2.2 <= 1) & (Z < -1.75) & (Z > z1), BELT, GOLD, 32)

# ================================================================ arms
AX = 7.0
V = np.abs(A - AX)
ARMS = (((23.5, 1.7), (21.75, 2.15), (20.25, 2.15), (18.5, 1.7), (17.5, 1.6), (16.5, 1.85), (15.5, 1.75), (14.5, 1.5)),
        ((23.5, 1.9), (21.75, 2.3), (20.25, 2.25), (18.5, 1.8), (17.5, 1.7), (16.5, 1.95), (15.5, 1.8), (14.5, 1.6)))
aw, af = (prof(Y, *p) for p in ARMS)
S.fill(tube(AX, 0, aw, af, af, 4.5) & (Y > 13.75) & (Y < 23.75), ARM, SKIN, 40)
arm = S.part == ARM
wave = .35 * np.sin(2 * np.pi * (Y - 20.4) / 3.6)
S.fill(on_front(arm) & (np.abs(A - (AX + .4 + wave)) < .125) & (Y > 18.5) & (Y < 21.5), ARM, SEAM, 2, soft=True)
S.fill(on_side(arm) & (np.abs(Z - wave) < .125) & (Y > 18.5) & (Y < 21.5), ARM, SEAM, 2, soft=True)
S.fill(on_back(arm) & (np.abs(A - (AX + .4 + wave)) < .125) & (Y > 18.5) & (Y < 21.5), ARM, SEAM, 2, soft=True)
# the elbow: a dark cloth wound round it, a round disc outside
S.fill(tube(AX, 0, 1.95, 2.1, 2.1, 5) & (Y > 17.5) & (Y < 18.75), ELBOW, GREEN, 41)
for r, a1 in ((1.2, AX + 2.25), (.85, AX + 2.5)):
    S.fill(disc(Z, Y - 18.0, r, 2.3) & (A > AX + 1.0) & (A < a1), ELBOW, GOLD, 42)
# the glove: a wrinkled sleeve flared at its top, a gold ring at the wrist
sw = line(Y, (14.5, 1.85), (15.5, 1.95), (16.5, 2.2))
S.fill(tube(AX, 0, sw, sw + .15, sw + .15, 5) & (Y > 14.75) & (Y < 16.5), SLEEVE, GREEN, 43)
S.fill(tube(AX, 0, 2.2, 2.4, 2.4, 6) & (Y > 14.25) & (Y < 14.75), SLEEVE, GOLD, 44)
# the fist: a plain block as broad as the arm, no fingers: the glove over it down to a point, bare skin under that, and ten
# gold studs on its back, one, two, three and four on the knuckles
S.fill(S.box(AX - 2, AX + 2, 12.0, 14.5, -2.25, 2.25) & ~((V > 1.75) & (np.abs(Z) > 2.0)), HAND, GREEN, 51)
across = np.where(np.abs(Z) > 2.0, V, np.where(V > 1.75, np.abs(Z), V))
S.fill((S.part == HAND) & (Y < 12.5 + .25 * (np.floor(across / STEP) > 5)), HAND, SKIN, 53)
for n in range(4):
    for m in range(4 - n):
        z0 = -1.75 + .5 * n + 1.0 * m
        S.fill(S.box(AX + 1.75, AX + 2.25, 12.5 + .5 * n, 13.0 + .5 * n, z0, z0 + .5), HAND, GOLD, 52)

# ================================================================ the shoulder pads
# a thick plate each, over the shoulder from beside the neck down its outer side to a flared lower edge
PAD_LINE = ((9.75, 20.0), (9.75, 20.75), (9.5, 21.0), (9.5, 23.5), (9.25, 24.0), (8.75, 24.5), (8.0, 24.75), (5.25, 24.75), (4.5, 24.5), (4.0, 24.0))
S.fill(hull(front=PAD_LINE + ((4.0, 22.25), (5.25, 20.0)),
            side=even((2.0, 24.75), (2.75, 24.5), (3.0, 24.0), (3.0, 21.0), (3.25, 20.75), (3.25, 20.0)),
            top=((3.75, -2.25), (4.25, -2.75), (5.0, -3.25), (8.75, -3.25), (9.25, -3.0), (9.75, -2.5), (9.75, 2.5), (9.25, 3.0), (8.75, 3.25), (5.0, 3.25), (4.25, 2.75), (3.75, 2.25))),
       PAD, GOLD, 61, over=False)
S.clear((S.part == PAD) & (A < 9.25) & (np.abs(Z) < 2.75) & (Y < 21.0))
pad = S.part == PAD


def key(h, w, *path):
    """A line one step wide on a field of h rows and w columns: from its first place (row, column) on to each next."""
    m = np.zeros((h, w), bool)
    r, c = path[0]
    for r1, c1 in path[1:]:
        m[min(r, r1):max(r, r1) + 1, min(c, c1):max(c, c1) + 1] = True
        r, c = r1, c1
    return m


def laid(m, u, v, u0, v1):
    """Where a drawing's blocks lie: its columns from u0 on along u, its rows down from v1 along v."""
    c, r = np.floor((u - u0) / STEP + .01).astype(int), np.floor((v1 - v) / STEP + .01).astype(int)
    ok = (r >= 0) & (c >= 0) & (r < m.shape[0]) & (c < m.shape[1])
    return ok & m[np.where(ok, r, 0), np.where(ok, c, 0)]


# the squared spiral on its outer side, a block high
KEY = key(12, 20, (11, 0), (11, 19), (0, 19), (0, 0), (8, 0), (8, 16), (3, 16), (3, 3), (5, 3), (5, 13))
S.fill(on_side(pad) & laid(KEY, Z, Y, -2.5, 24.0) & (A > 9.0), PAD, GOLD, 62, soft=True)
# the rivet at its lower inner corner
S.fill(disc(A - 5.0, Y - 20.75, .62, 2.2) & (np.abs(Z) > 2.5) & (np.abs(Z) < 3.5), PAD, GOLD, 63)

# ================================================================ the scarf
# wound thick round the neck, hanging to a point on the chest; its folds run down to that point


def plies(a, y, z):
    """Which fold of the scarf each place is on, and where on it: six blocks from its lower crease to the next."""
    down = np.where(z < 0, np.floor(a / STEP / 2) * np.clip(np.floor(-z / STEP / 2) / 4, 0, 1), 0)
    n = np.floor((y - 20.5) / STEP + .01) - np.floor(down)
    return np.floor(n / 6), (n % 6).astype(int)


bulge = np.array((0, 1, 2, 2, 2, 1))[plies(A, Y, Z)[1]] * STEP
high = np.where(Z < 0, line(A, (0, 23.25), (1.5, 23.75), (3.0, 24.5), (4, 24.75)), 24.75)
low = np.where(Z < 0, 20.5 + STEP * np.floor(A / STEP / 2) * 1.0 + .5 * (A > 2.0), line(Z, (0, 22.5), (3, 21.75)))
S.fill(tube(0, 0, 3.5 + bulge, np.where(Y < 22, 3.3, 3.2) + bulge, 3.0 + bulge, 4) & (Y > low) & (Y < high) & ~(tube(0, 0, 2.6, 2.4, 2.5, 4) & (Y > high - .75)), SCARF, RED, 71)

# ================================================================ neck and head
S.fill(tube(0, 0, 2.1, 1.9, 2.0, 5) & (Y > 22.5) & (Y < 25.25), NECK, SKIN, 73, over=False)
# the head: a square block (user: "얼굴도 킹크림슨처럼 네모여야하지 않을까"), small on its shoulders ("얼굴도 너무 크고")
SIDE_A, FRONT_Z, CHIN = 3.0, -3.0, 24.5
S.fill(S.box(0, SIDE_A, CHIN, 30.5, FRONT_Z, 3.0), HEAD, HAIR, 81)
S.fill((S.part == HEAD) & (Y < 28.5) & (Z < line(Y, (24, 2.0), (26.75, 1.75), (27.25, .5), (28.5, .5))), HEAD, SKIN, 84)
# the face, drawn a letter a block: its right half, from the middle outwards, rows down from the top (FACE_TOP). Per row: what
# each block is, how far it stands out of the face (blocks), its tone
#   B the headband  R the ring of its stone, G the stone  K the black round the eyes  E an eye  S the face
#   H the hair (left as it is)  . nothing
#   tones: 0..7 the skin's  k ink  the eyes: w white  g G dark and bright green
FACE_ART = """
HHHHHHHHHHHH 000000000000 ............
HHHHHHHHHHHB 000000000002 ............
HHHHHHHHBBBB 000000002222 ............
RRHHHBBBBBBB 330002222222 ............
GRRBBBBBBBBK 433222222221 ............
GGRBBBBBBBKK 443222222211 ............
GGRBBBBBKKKK 443222221111 ............
GRRBBKKKKKKK 433221111111 ............
RRKKKKKKKKKS 331111111110 ...........5
SKKKKKEEKKSS 111111001100 6kkkkkGwkk55
SKKEEEEEKSSS 211000001000 6kkwwoGwk555
SSKKKKKKSSSS 110000000000 64kkkkkk4555
SSSSSSSKSSSS 110000000000 6434444k4555
SSSSSSSSSSSS 210000000000 643444443555
SSSSSSSSSSSS 210000000000 754344443555
SSSSSSSSSSSS 110000000000 112344443555
SSSSSSSSSSSS 000000000000 444444434554
SSSSSSSSSSSS 000000000000 kkkk34434554
SSSSSSSSSSSS 111000000000 665344434454
SSSSSSSSSSSS 000000000000 333444344444
SSSSSSSSSSSS 111000000000 565443444443
SSSSSSSSSSSS 111000000000 455443444433
SSSSSSSSSSSS 110000000000 344433333333
"""
FACE_TOP = 30.25
rows = [r.split() for r in FACE_ART.strip().split('\n')]
IS = {'B': (GOLD, 82), 'R': (GOLD, 83), 'G': (GEM, 85), 'K': (HAIR, 86), 'E': (CLOTH, 87), 'S': (SKIN, 84)}
for r, (reg, rel, _) in enumerate(rows):
    y1 = FACE_TOP - r * STEP
    for c, (g, h) in enumerate(zip(reg, rel)):
        if g in 'H.':
            continue
        S.fill(S.box(c * STEP, (c + 1) * STEP, y1 - STEP, y1, FRONT_Z - int(h) * STEP, -1.75), HEAD, *IS[g])
DRAWN = [r[2] for r in rows]
DRAW = {k: hexes(v)[0] for k, v in dict(k='0d0b15', w='f1f0f8', g='17463d', o='2c7466', G='3fae8c').items()}
DRAW |= {str(n): c for n, c in enumerate(RAMP[SKIN])}
# the headband goes on round the temples, its ends drawn up to a point
back = line(Z, (-3.0, 29.25), (-1.0, 29.75), (.5, 30.5))
S.fill((A < SIDE_A + .25) & (A > SIDE_A - .25) & (Z > -3.0) & (Z < .25) & (Y > back) & (Y < back + line(Z, (-3.0, .8), (-1.0, .75), (.5, .1))), HEAD, GOLD, 82)
# the ears: round discs
EAR = (.5, 27.25)
for r, a1 in ((.9, 3.25), (.62, 3.5)):
    S.fill(disc(Z - EAR[0], Y - EAR[1], r, 2.2) & (A > 2.5) & (A < a1), HEAD, SKIN, 88)

# ================================================================ the mane
# what is not the same on both sides lies on a grid of its own, the whole body wide
M = Sculpt(80, 164, 72, -6.0, a0=-10.0)
LINKS = (.30, .57, .81)         # where along a lock its joints are
MANE, THICK = .84, .95


def curve(x, pts, n):
    """A smooth line through the n-th numbers of the points, by their first."""
    pts = sorted(pts)
    xs, vs = np.array([p[0] for p in pts], float), np.array([p[n] for p in pts], float)
    m = np.gradient(vs, xs)
    i = np.clip(np.searchsorted(xs, x) - 1, 0, len(xs) - 2)
    h = xs[i + 1] - xs[i]
    t = np.clip((x - xs[i]) / h, 0, 1)
    return ((2 * t ** 3 - 3 * t ** 2 + 1) * vs[i] + (t ** 3 - 2 * t ** 2 + t) * h * m[i]
            + (-2 * t ** 3 + 3 * t ** 2) * vs[i + 1] + (t ** 3 - t ** 2) * h * m[i + 1])


def on_head(axis, p):
    """A lock's point as it was drawn for a head 7.5 units broad, on this one: nearer its middle, and as much thinner."""
    c = [0.0, 0.0, 0.0]
    c[axis], (c[[n for n in range(3) if n != axis][0]], c[[n for n in range(3) if n != axis][1]]) = p[0], p[1:3]
    a, y, z = c[0] * MANE, 29.25 + (c[1] - 29.75) * MANE, -.2 + c[2] * MANE
    q = (a, y, z)
    return (q[axis], *(q[n] for n in range(3) if n != axis), *(max(.1, w * THICK) for w in p[3:]))


class Lock:
    """A lock of hair: boxes stacked along an axis (0 sideways, 1 up or down, 2 backwards) round a curve, to a point. Its
    points: how far along that axis, where across it (the other two of a, y, z in that order) and half as wide as it is
    there both ways."""

    def __init__(self, n, axis, *pts):
        pts = [on_head(axis, p) for p in pts]
        self.n, self.axis, self.pts = n, axis, pts
        self.r, self.e = pts[0][0], pts[-1][0]
        self.way = 1 if self.e > self.r else -1
        self.joints = [self.r + (self.e - self.r) * f for f in LINKS]
        h = abs(self.e - self.r) * .10
        self.spans = [(j - h, j + h) for j in self.joints]
        self.others = [n for n in range(3) if n != axis]

    def at(self, x):
        """Its middle there (a, y, z)."""
        c = [None] * 3
        c[self.axis] = x
        for n, o in enumerate(self.others):
            c[o] = curve(x, self.pts, 1 + n)
        return np.stack(c, -1)

    def weights(self, p):
        x = p[:, self.axis] * (-1 if self.axis == 0 else 1)
        t = [smooth(a, b, x) if self.way > 0 else 1 - smooth(a, b, x) for a, b in self.spans]
        name = f'hair_{self.n:02d}_'
        return {name + '0': 1 - t[0], name + '1': t[0] * (1 - t[1]), name + '2': t[0] * t[1] * (1 - t[2]), name + '3': t[0] * t[1] * t[2]}

    def bones(self):
        out, parent = [], 'head'
        for k, x in enumerate([self.r] + self.joints):
            a, y, z = self.at(np.array(float(x)))
            name = f'hair_{self.n:02d}_{k}'
            out.append((name, parent, (round(-float(a), 3), round(float(y), 3), round(float(z), 3))))
            parent = name
        return out

    def field(self):
        """How far from its middle each block of the grid is, 1 at its sides (more: not of it)."""
        place = (M.a, M.y, M.z)
        along = place[self.axis]
        inside = (along > min(self.r, self.e)) & (along < max(self.r, self.e))
        f, cut = np.zeros(M.shape), np.zeros(M.shape, int)
        for n, o in enumerate(self.others):
            c, w = curve(along, self.pts, 1 + n), np.maximum(curve(along, self.pts, 3 + n), .1)
            lo, hi = np.round((c - w) / STEP), np.round((c + w) / STEP)
            hi = np.maximum(hi, lo + 1)
            i = np.floor(place[o] / STEP)
            inside &= (i >= lo) & (i < hi)
            f = np.maximum(f, np.abs(place[o] - c) / w)
            edge = np.minimum(i - lo, hi - 1 - i)
            cut += np.where(hi - lo >= 7, np.clip(2 - edge, 0, 2), np.where(hi - lo >= 4, np.clip(1 - edge, 0, 1), -9)).astype(int)
        return np.where(inside & (cut < 2), np.minimum(f, 1), 9.0)


LOCKS = [
    # the front row, up from behind the headband
    Lock(0, 1, (29.5, .5, -2.2, 1.8, 1.5), (32.0, .4, -2.4, 1.9, 1.5), (34.5, -.3, -1.7, 1.5, 1.3), (36.5, -.5, -.4, .8, .8), (38.25, .6, .8, .1, .1)),
    Lock(1, 1, (29.5, 2.6, -2.0, 1.4, 1.5), (31.75, 3.0, -2.2, 1.8, 1.5), (34.0, 3.9, -1.4, 1.4, 1.2), (35.75, 4.3, -.2, .8, .7), (37.25, 5.6, .5, .1, .1)),
    Lock(2, 1, (29.5, -2.4, -2.0, 1.6, 1.5), (32.0, -2.8, -2.3, 1.8, 1.5), (34.5, -3.6, -1.5, 1.4, 1.2), (36.25, -3.7, -.4, .8, .7), (37.75, -2.7, .3, .1, .1)),
    # the temples', out to the sides
    Lock(3, 1, (30.0, 3.6, -.5, 1.1, 1.6), (31.5, 4.6, -.6, 1.6, 1.6), (33.25, 6.0, -.2, 1.5, 1.3), (34.5, 7.0, .4, .8, .7), (36.0, 7.7, 1.1, .1, .1)),
    Lock(4, 1, (30.0, -3.6, -.5, 1.1, 1.6), (31.75, -4.7, -.6, 1.6, 1.6), (33.5, -5.9, -.1, 1.5, 1.3), (34.75, -7.1, .5, .8, .7), (35.5, -8.4, .9, .1, .1)),
    # the crown's, leaning back
    Lock(5, 1, (30.5, -.9, .8, 2.0, 1.7), (33.75, -.9, 1.2, 2.0, 1.7), (36.25, -1.5, 2.5, 1.4, 1.4), (38.0, -1.7, 4.0, .8, .8), (39.25, -.7, 5.3, .1, .1)),
    Lock(6, 1, (30.5, 2.1, .9, 1.8, 1.7), (33.25, 2.5, 1.3, 1.9, 1.7), (35.75, 2.9, 2.6, 1.4, 1.4), (37.25, 3.0, 4.0, .8, .8), (38.5, 4.1, 5.2, .1, .1)),
    Lock(7, 1, (30.5, -3.2, 1.1, 1.5, 1.7), (32.75, -4.2, 1.6, 1.7, 1.6), (34.75, -5.1, 2.8, 1.3, 1.3), (36.0, -5.4, 4.0, .8, .8), (37.0, -6.6, 5.0, .1, .1)),
    Lock(8, 1, (29.75, 3.4, 1.8, 1.4, 1.7), (31.75, 4.6, 2.3, 1.7, 1.6), (33.25, 5.7, 3.4, 1.3, 1.3), (34.25, 6.2, 4.6, .8, .8), (35.5, 7.4, 5.4, .1, .1)),
    # behind: back and outwards all round, their ends turned up
    Lock(9, 2, (1.5, .5, 31.5, 2.0, 1.8), (4.25, .6, 32.2, 2.1, 1.8), (6.25, 1.0, 33.5, 1.5, 1.4), (7.75, 1.0, 35.0, .8, .8), (9.0, -.1, 36.75, .1, .1)),
    Lock(10, 2, (1.5, 2.6, 29.0, 1.6, 2.0), (4.0, 3.4, 29.5, 1.9, 1.9), (5.75, 4.9, 30.1, 1.4, 1.4), (7.0, 5.8, 31.1, .8, .8), (8.25, 7.2, 32.5, .1, .1)),
    Lock(11, 2, (1.5, -2.6, 29.0, 1.6, 2.0), (4.25, -3.3, 29.9, 1.9, 1.9), (6.25, -4.6, 31.0, 1.4, 1.4), (7.75, -5.7, 32.1, .8, .8), (8.75, -6.3, 33.75, .1, .1)),
    Lock(12, 2, (2.0, .3, 28.0, 2.3, 2.0), (4.5, .3, 28.4, 2.2, 1.8), (6.75, -.4, 29.5, 1.5, 1.4), (8.25, -.8, 31.0, .8, .8), (9.5, .2, 32.75, .1, .1)),
    # the nape's, down to the scarf and out
    Lock(13, 1, (29.0, 2.0, 3.2, 1.6, 1.4), (27.0, 2.5, 4.0, 1.7, 1.4), (25.5, 3.3, 5.0, 1.2, 1.1), (24.5, 4.0, 6.0, .7, .7), (23.5, 5.2, 6.6, .1, .1)),
    Lock(14, 1, (29.0, -1.6, 3.2, 1.8, 1.4), (26.75, -1.9, 4.2, 1.8, 1.4), (25.0, -2.7, 5.3, 1.3, 1.1), (24.0, -3.5, 6.3, .7, .7), (23.25, -4.8, 6.8, .1, .1)),
    Lock(15, 1, (28.5, .4, 3.8, 1.4, 1.2), (26.5, .5, 5.0, 1.5, 1.2), (25.0, .9, 6.2, 1.1, .9), (24.25, 1.5, 7.2, .6, .6), (23.75, 1.6, 8.5, .1, .1)),
]
# what lies between them, so that no sky shows through the mane near its roots
CORE = M.add(Part('core', carried('head'), 'hair', (), True))
fields = np.stack([k.field() for k in LOCKS])
near = fields.argmin(0)
M.fill((np.abs(M.a / line(M.y, (29, 3.2), (31.75, 3.5), (34, 2.1))) ** 3 + np.abs((M.z - .5) / line(M.y, (29, 2.8), (31.75, 2.6), (34, 1.5))) ** 3 <= 1)
       & (M.y > 29.5) & (M.y < 34), CORE, HAIR, 99)
M.fill((np.abs(M.a / 2.85) ** 3 + np.abs((M.y - 28.8) / 2.7) ** 3 <= 1) & (M.z > 1.25) & (M.z < 4.25), CORE, HAIR, 99)
for n, k in enumerate(LOCKS):
    k.part = M.add(Part(f'hair_{n:02d}', k.weights, 'hair', k.spans, axis=k.axis, sink=.009 + .004 * (n % 4)))
    M.fill((near == n) & (fields[n] <= 1), k.part, HAIR, 100 + n)


# ================================================================ the scarf's end, the loincloth
def spans_of(cuts, h):
    return [(c - h, c + h) for c in cuts]


def hung(names, cuts, h, axis, way):
    """Weights of a chain of links along an axis, blended over its joints."""
    def weights(p):
        left, out = 1.0, {}
        for n, name in enumerate(names):
            t = smooth(cuts[n] - h, cuts[n] + h, p[:, axis] * way) if n < len(cuts) else np.zeros(len(p))
            out[name] = left * (1 - t)
            left = left * t
        return out
    return weights


# the end of the scarf: a broad cloth from the knot behind its right shoulder, streaming back in a wave, torn in two at its tip
TZ = .5
TAIL = [(3.0 + TZ, 2.2, 22.75), (5.0 + TZ, 2.7, 22.1), (7.0 + TZ, 3.3, 21.0), (9.0 + TZ, 3.6, 21.0), (11.5 + TZ, 4.4, 19.4)]
TAIL_CUTS = (5.0 + TZ, 7.2 + TZ, 9.4 + TZ)
ends = M.add(Part('tail', hung([f'scarf_tail_{n}' for n in range(4)], TAIL_CUTS, .7, 2, 1), 'tail', spans_of(TAIL_CUTS, .7), axis=2))
ca, cy = curve(M.z, TAIL, 1), curve(M.z, TAIL, 2)
lean = np.radians(line(M.z - TZ, (3, 80), (6, 60), (9, 42), (11.5, 50)))          # how steeply its breadth stands
u = (M.a - ca) * np.cos(lean) - (M.y - cy) * np.sin(lean)
v = (M.a - ca) * np.sin(lean) + (M.y - cy) * np.cos(lean)
wide = line(M.z - TZ, (3, 1.0), (4.5, 1.6), (8, 1.95), (10.0, 1.7), (11.5, 1.2))
torn = (M.z - TZ > 9.75) & (np.abs(u - .2) < .55 * (M.z - TZ - 9.75) / 1.75)
M.fill((np.abs(u) < wide) & (np.abs(v + .22 * np.sin(u * 2.6 + M.z * .5)) < .27) & (M.z > 3.0 + TZ) & (M.z < 11.5 + TZ - .5 * (u > .2)) & ~torn, ends, RED, 72)
M.fill((np.abs((M.a - 2.2) / 1.1) ** 3 + np.abs((M.y - 22.8) / 1.0) ** 3 + np.abs((M.z - 3.2 - TZ) / .9) ** 3 <= 1), M.add(Part('knot', carried('chest'), 'tail')), RED, 73)

# the loincloth: white, its folds running down, torn along its lower edge; a flap before and one behind
CLOTH_CUTS = (-10.75, -8.5)
FLAP = ((12.75, 1.6), (10.5, 1.8), (8, 2.1), (6, 2.25))         # half as wide as a flap is at each height
CLOTHS = {}
for name, sg, z0, hem in (('cloth_front', -1, -2.5, (6.5, 6.25, 6.75, 7.5, 7.0, 6.25, 5.75, 6.0, 6.75, 7.75, 7.25, 6.5, 6.0, 6.5, 7.0, 7.75)),
                          ('cloth_back', 1, 2.5, (6.75, 6.0, 5.5, 5.25, 5.75, 6.5, 6.0, 5.25, 4.75, 5.0, 5.75, 6.75, 6.25, 5.5, 5.75, 6.5))):
    part = M.add(Part(name, hung([name, name + '_1', name + '_2'], CLOTH_CUTS, .6, 1, -1), 'cloth', spans_of([-c for c in CLOTH_CUTS], .6), sink=-.004))
    CLOTHS[part] = sg
    half = line(M.y, *FLAP)
    col = np.clip(np.floor((M.a / half + 1) * 8).astype(int), 0, 15)
    ridge = np.sin(2 * np.pi * (M.a / half * 1.75 + .12 * np.sin(M.y * .9) + .1 * sg)) > .1
    depth = (M.z - z0) * sg
    M.fill((np.abs(M.a) < half) & (M.y < 12.75) & (M.y > np.array(hem)[col]) & (depth > -.25) & (depth < .25 + .25 * ridge), part, CLOTH, 34)

# ================================================================ the Star Finger, the eyelids
# two of its fingers held together, hidden until it thrusts them out (they lengthen along themselves: plain beams)
F = Sculpt(12, 52, 14, -2.5, a0=AX - 1.5)
F.fill(F.box(AX - .5, AX + .5, 9.0, 12.0, -1.5, 0), F.add(Part('finger', carried('right_finger'), 'finger')), SKIN, 54)

# a lid of the dark round the eyes just before each eye, within the hollow the eye lies in, hung by its upper edge (the
# model lowers it by its height): the lashes along its lower edge
LID = (.75, 2.0, 27.5, 28.0)                # a from-to, y from-to
LID_Z = FRONT_Z - .12
LID_ART = ('kkkkk', 'lllll')                # from the nose outwards, rows down: l the lashes


PAINTER = {}        # per piece: its tones, 0 (its ramp's darkest) to 7


def paints(*pieces):
    def put(fn):
        for p in pieces:
            PAINTER[p] = fn
        return fn
    return put


def muscles(u, y, *forms):
    """A round form each (its middle, how far it reaches: u, y): the light on the foremost of them, a dark line where two
    meet, shade between them."""
    f = np.stack([1 - ((u - cu) / ru) ** 2 - ((y - cy) / ry) ** 2 for cu, cy, ru, ry in forms])
    n = f.argmax(0)
    best = f.max(0)
    second = np.sort(f, 0)[-2] if len(forms) > 1 else best - 9
    cu, cy, ru, ry = np.array(forms, float).T[:, n]
    x, h = np.clip((u - cu) / ru, -1, 1), np.clip((y - cy) / ry, -1, 1)
    light = .60 * h + .55 * np.sqrt(np.clip(1 - x * x - h * h, 0, 1)) - .10 * np.abs(x)
    t = 3 + steps(light, -.02, .42, .78)
    t = np.where((best - second < .16) & (second > -.35), np.minimum(t, 3) - 1.0 * (best < .75), t)
    return np.where(best < 0, np.minimum(t, 3.0), t)


def around(q, ca, table):
    """Where round a limb each face is: a block on for a block along, whichever way its steps go, from the middle of its
    front (of its back, behind) out to its sides (over 0 the outer one); and whether it is behind."""
    f, b = prof(q.y, *table[1]), prof(q.y, *table[-1])
    behind = q.z > 0
    u = q.a - ca
    return u + np.where(u < 0, -1, 1) * np.clip(np.where(behind, b - q.z, q.z + f), 0, None), behind


@paints(21, 22, 23, 24, 25, 26)
def torso(q):
    x, behind = around(q, 0, TRUNK)
    front = muscles(x, q.y, (2.45, 20.8, 2.7, 1.8), (.9, 18.0, .97, .72), (.9, 16.75, .97, .72), (.8, 15.3, .92, .95), (3.6, 18.4, 1.2, 1.1),
                    (5.9, 19.6, 1.1, 1.9), (3.1, 16.6, 1.0, 1.2), (4.9, 17.0, .9, 1.3), (.6, 13.9, 1.6, 1.0), (3.1, 13.7, 1.4, 1.6), (5.4, 14.4, 1.3, 1.6))
    back = muscles(x, q.y, (1.2, 21.7, 1.4, 1.8), (3.5, 20.8, 2.0, 1.5), (3.1, 18.4, 2.0, 1.8), (6.0, 19.4, 1.5, 2.2), (.9, 16.0, .95, 2.0), (2.8, 15.4, 1.2, 1.6),
                   (5.0, 15.2, 1.3, 1.8), (2.0, 12.6, 2.3, 1.3))
    t = np.where(behind, back, front)
    t = np.where((q.a < .25) & ~behind & (q.y < 21.8) & (q.y > 14.2), np.minimum(t, 2 + 1.0 * (q.y < 18.6)), t)   # down its middle
    return t - .9 * q.under


@paints(1)
def leg(q):
    x, behind = around(q, LX, LEGS)
    front = muscles(x, q.y, (.6, 9.7, 1.65, 2.5), (-1.2, 9.1, 1.15, 2.0), (3.2, 9.6, 1.5, 2.6), (0, 4.7, 1.6, 1.7), (2.8, 4.9, 1.3, 1.6))
    back = muscles(x, q.y, (0, 12.1, 2.6, 1.5), (-1.0, 9.2, 1.2, 2.1), (1.0, 9.2, 1.2, 2.1), (3.2, 9.6, 1.4, 2.6), (-.85, 5.2, 1.1, 1.5), (.85, 5.2, 1.1, 1.5), (3.0, 5.0, 1.2, 1.6))
    t = np.where(behind, back, front)
    return np.where(x < -2.3, np.minimum(t - 1, 3), t) - .9 * q.under


@paints(40)
def arm_(q):
    x, behind = around(q, AX, ARMS)
    front = muscles(x, q.y, (.1, 19.7, 2.0, 1.4), (3.5, 19.9, 1.9, 1.6), (0, 16.7, 2.7, 1.3), (3.7, 16.7, 1.9, 1.3))
    back = muscles(x, q.y, (-.1, 19.9, 1.6, 1.7), (3.0, 19.8, 1.9, 1.6), (0, 16.7, 2.7, 1.3), (3.7, 16.7, 1.9, 1.3))
    t = np.where(behind, back, front)
    return np.where(x < -2.4, np.minimum(t - 1, 3), t) - .9 * q.under


@paints(2, 27)
def seam(q):
    return 4.4 + 1.0 * q.top - 1.0 * q.flank - 1.6 * q.under


@paints(61)
def plate_(q):
    # polished gold: bright on top, a slanting reflection down its sides; before and behind, a line set in from its edges
    pts = np.concatenate([np.linspace(p, r, 24, endpoint=False) for p, r in zip(np.array(PAD_LINE)[:-1], np.array(PAD_LINE)[1:])])
    far = np.sqrt(np.concatenate([((c[:, None] - pts[None]) ** 2).sum(2).min(1) for c in np.array_split(np.stack([q.a, q.y], 1), max(1, len(q.a) // 4000))]))
    face_on = (q.d == FRONT) | (q.d == BACK)
    x = q.y - .5 * np.where(face_on, q.a - 7.0, q.z)
    t = 3 + steps(x, 22.0, 23.0, 24.0) * .8
    n = np.floor(far / STEP + .01).astype(int)
    t = np.where(face_on & (q.y > 21.0), np.select([n == 0, n == 1, n == 2, n == 5, n == 6], [t + .8, t, 1.8, 5.4, 2.0], t), t)
    # on its outer side the ground the spiral stands on is dark
    t = np.where((q.d == OUT) & (q.y > 21.0) & (q.y < 24.0) & (np.abs(q.z) < 2.75), np.minimum(t - 1.2, 2.6), t)
    t = np.where(q.top, 5 + .8 * (q.a > 5.0), t)
    t = np.where(q.y < 20.5, 5.4, np.where(q.y < 20.75, 4.4, np.where(q.y < 21.0, 2.0, t)))
    return np.where(q.under | ((q.a < 4.5) & (q.d == IN)), 1.0, t)


@paints(62)
def ridge_(q):
    return 5.6 + 1.0 * q.top - 2.6 * q.under - .8 * (q.y < 22.0)


@paints(63)
def rivet(q):
    r = np.hypot(q.a - 5.0, q.y - 20.75)
    return np.where(r < .45, 6 - 1.0 * (q.y < 20.75), 3.0) - 1.0 * q.flank


@paints(31, 44)
def hoop(q):
    y = q.y - np.where(q.y > 14, 14.5, 12.5)
    high = np.where(q.y > 14, .5, 1.0)
    x = np.abs(np.where(q.flank, q.z, q.a - np.where(q.y > 14, AX, 0)))
    t = 3 + steps(y / high, .3, .7) + 1.0 * ((np.abs(x - .75) < .38) | (np.abs(x - 2.6) < .25))
    return t + .8 * q.top - 1.5 * q.under


@paints(32)
def egg(q):
    # the belt's two egg-shaped studs, a crease down each
    x, y = (q.a - EGG) / 1.26, (q.y - 13.0) / 1.05
    light = .6 * y + .6 * np.sqrt(np.clip(1 - x * x - y * y, 0, 1)) - .15 * x
    t = 3 + steps(light, .1, .45, .75)
    t = np.where(np.abs(q.a - 1.375) < .13, t - 1.4, t)
    return t - 1.0 * q.flank + .5 * q.top - 1.5 * q.under


def boss(across, y, r):
    """A round boss: a gold ring, a pale dome in it."""
    x, h = across / r, y / r
    d = np.hypot(x, h)
    light = .62 * h + .6 * np.sqrt(np.clip(1 - d * d, 0, 1)) - .1 * np.abs(x)
    return np.where(d > .74, 2.4 + 1.0 * (h > .1), 4 + steps(light, .05, .38, .66))


@paints(12)
def kneecap(q):
    return boss(q.a - LX, q.y - 6.625, 1.55) - 1.4 * (q.flank | q.under) + .4 * q.top


@paints(42)
def elbow_boss(q):
    return boss(q.z, q.y - 18.0, 1.2) - 1.4 * (q.d != OUT) + 1.0 * q.top


@paints(11, 41, 43, 14)
def wound(q):
    # dark cloth wound round a limb: two creases that slant round it, light on the upper side of each fold
    leg = q.y < 8
    x, behind = around(q, np.where(leg, LX, AX), ((), LEGS[1]) if leg.all() else ((), ARMS[1]))
    foot = np.select([q.y > 17, q.y > 14, q.y > 5], [17.25, 14.75, 5.75], 1.75)
    n = np.floor((q.y - foot) / STEP + .01) + np.floor((np.abs(x) + 1.5) / STEP / 6) * np.where(behind, -1, 1)
    t = np.array((2.0, 3.0, 4.0))[(n % 3).astype(int)]
    t = np.where((n % 3 == 0) & (np.abs(np.abs(x) - 1.2) < .9), 1.0, t)
    t = np.where((n % 3 == 2) & (np.abs(np.abs(x) - .9) < .6), 5.0, t)
    return t + .5 * q.top - 1.0 * q.under - .5 * (q.d == IN)


@paints(13, 51)
def leather(q):
    # the blocks the limbs end in: the light on their upper part, its border running down to a point
    hand = q.y > 8
    foot = np.where(hand, 12.0, 0)
    mid = np.where(hand, AX, LX)
    x = np.floor(np.abs(np.where(q.flank, q.z, q.a - mid)) / STEP) * STEP
    t = 3 + 1.0 * (q.y - foot > .75 + .5 * x) + 1.0 * (np.abs(q.y - foot - 1.25 - .5 * x) < .26) * (x < .8)
    t = np.where(q.y - foot > np.where(hand, 2.25, 9), 2, t)
    # (its legs flung out behind it, its user looks at the soles: a paler field in a dark border)
    z = np.abs(q.z)
    sole = 3.0 - 1.0 * ((x > 1.6) | (z > 1.7)) + 1.0 * ((x < .9) & (z < .9))
    return np.where(q.under & ~hand, sole, t - 1.4 * q.under - .8 * (hand & (q.d == IN)) - .5 * (~hand & (q.d == BACK)))


@paints(53)
def knuckles(q):
    # the bare end of the fist: what a punch shows; its rim a tone darker, a pale worn patch in its middle
    x, z = np.abs(q.a - AX), np.abs(q.z)
    end = 4.0 - 1.0 * ((x > 1.7) | (z > 1.95)) + 1.0 * ((x < 1.0) & (z < 1.25)) * ((x < .75) | (z < 1.0))
    return np.where(q.under, end, 4.0 - 1.0 * (q.d == IN) - .8 * (q.y < 12.25))


@paints(54)
def fingers(q):
    # (lengthened as it is, only what runs along it stays as drawn: the line between the two, their edges)
    x = np.where(q.flank, np.abs(q.z + .75), .4)
    return np.where(x < .25, 2.0, np.where(x > .5, 4.0, 5.0)) - 1.0 * (q.d == IN) - .6 * (q.d == BACK) - 1.4 * q.under


@paints(52)
def studs(q):
    n = np.floor((q.y - 12.5) / .5 + .01)
    z = q.z + 1.75 - .5 * n
    right, up = np.floor(z / STEP + .01).astype(int) % 2, np.floor((q.y - 12.5) / STEP + .01).astype(int) % 2
    return np.where(q.d == OUT, 3 + 1.0 * (right == 0) + 2.0 * (up == 1), 3.0 + 1.0 * q.top - 1.0 * q.under)


@paints(71)
def cowl(q):
    n, at = plies(q.a, q.y, q.z)
    t = np.array((1.6, 3.0, 3.0, 4.0, 4.0, 5.0))[at]
    t = np.where((at == 5) & (q.a < 1.5) & (q.z < 0), 6.0, t)
    t = np.where((q.a > 2.75) & (q.z < 0) & (at > 0), t - 1, t)
    return np.where(q.top, np.maximum(t, 3.4), np.where(q.under, np.minimum(t, 2.0), t))


@paints(72)
def tail(q):
    ca, cy = curve(q.z, TAIL, 1), curve(q.z, TAIL, 2)
    lean = np.radians(line(q.z - TZ, (3, 80), (6, 60), (9, 42), (11.5, 50)))
    u = (q.a - ca) * np.cos(lean) - (q.y - cy) * np.sin(lean)
    x = u / line(q.z - TZ, (3, 1.0), (4.5, 1.6), (8, 1.95), (10.0, 1.7), (11.5, 1.2))
    wave = np.sin(2 * np.pi * (q.z - 3) / 4.2 + 1.3 * x)
    t = 3.4 + 1.3 * wave + .8 * np.sin(u * 5.2 + q.z * .5)
    return np.where(np.abs(x) > .86, 2.0, t) - .6 * q.under + .4 * q.top


@paints(73)
def throat(q):
    return 3.0


@paints(34)
def cloth(q):
    half = line(q.y, *FLAP)
    sg = np.sign(q.z)
    wave = np.sin(2 * np.pi * (q.a / half * 1.75 + .12 * np.sin(q.y * .9) + .1 * sg))
    t = np.select([wave > .8, wave > .1, wave > -.45], [6, 5, 4], 3.0)
    t = t - 1.0 * (q.y > 11.9) - 1.0 * (q.y > 12.3) - 1.0 * (np.abs(q.a) / half > .9)
    return t - 1.0 * q.flank - 1.0 * q.under - 1.5 * (q.d == np.where(q.z < 0, BACK, FRONT))


@paints(82)
def band_(q):
    # the headband: bright along its upper edge, a dark line along its lower one, a streak of light on it
    mid = np.where(q.d == FRONT, 29.0 + line(q.a, (0, -.35), (1.5, 0), (3.0, .6)), 0)
    side = line(q.z, (-3.0, 29.25), (-1.0, 29.75), (.5, 30.5)) + line(q.z, (-3.0, .4), (.5, .05))
    y = q.y - np.where(q.d == FRONT, mid, side)
    t = 3 + steps(y, -.3, .1, .35)
    t = np.where((np.abs(q.a - .5 * y - 1.6) < .27) & (q.d == FRONT), t + 1, t)
    return t + .8 * q.top - 1.6 * q.under


@paints(83)
def setting(q):
    return 4.6 + 1.0 * q.top - 1.6 * q.under - 1.6 * q.flank


@paints(85)
def stone(q):
    # an oval stone: the dark of the sky in its upper part, a spark of light in that, pale below
    y = q.y - 28.875
    t = np.select([y > .25, y > 0, y > -.25], [2, 4, 5], 4.0)
    return np.where((q.a < .25) & (y > .1) & (y < .3), 7, t)


@paints(86)
def ink(q):
    return .9 + .8 * q.top


@paints(84, 88)
def visage(q):
    # its cheeks lit, shaded under the line of the jaw, which rises from the chin to the ear
    jaw = line(q.z, (-3.0, 25.25), (-1.5, 25.25), (1.0, 26.25))
    t = np.select([q.y > jaw + .9, q.y > jaw], [5, 4], 3.0) - 1.4 * q.under
    t = np.where((q.d == OUT) & (q.z > 1.0), np.minimum(t, 4), t)
    r = np.hypot(q.z - EAR[0], q.y - EAR[1])
    ear = (q.a > SIDE_A) & (r < 1.05)
    return np.where(ear, np.where(r > .68, 3.4, np.where(r > .3, 5, 2)) + .6 * q.top - 1.0 * q.under, t)


def lock(k):
    """Strands of light that run along a lock, on its side away from the head."""
    line_ = k.at(np.linspace(k.r, k.e, 121))
    way = np.gradient(line_, axis=0)
    way /= np.linalg.norm(way, axis=1, keepdims=True)
    out = line_ - np.array([0, 28.0, .5])
    out -= (out * way).sum(1, keepdims=True) * way
    out /= np.linalg.norm(out, axis=1, keepdims=True)

    def look(q):
        p = np.stack([q.a, q.y, q.z], 1)
        n = np.concatenate([((c[:, None] - line_[None]) ** 2).sum(2).argmin(1) for c in np.array_split(p, max(1, len(p) // 4000))])
        s = n / 120
        r = p - line_[n]
        r -= (r * way[n]).sum(1, keepdims=True) * way[n]
        turn = np.arctan2((r * np.cross(way[n], out[n])).sum(1), (r * out[n]).sum(1))

        def strand(at, wide, sway=.35, phase=0.0):
            d = turn - at - sway * np.sin(2 * np.pi * (1.1 * s + .37 * k.n + phase))
            return np.abs((d + np.pi) % (2 * np.pi) - np.pi) < wide
        t = np.where(np.abs(turn) < 2.6, 2.0, 1.0)
        t = np.where(strand(-.38, .42) & (s > .05) & (s < .94), 3.0, t)
        t = np.where(strand(-.44, .20) & (s > .12) & (s < .78), 5.0, t)
        t = np.where(strand(.62, .19) & (s > .24) & (s < .90), 4.0, t)
        t = np.where(strand(1.55, .24) & (s > .10) & (s < .70), 3.0, t)
        t = np.where(strand(-1.55, .24) & (s > .20) & (s < .86), 3.0, t)
        t = np.where(strand(2.6, .24) & (s > .2) & (s < .8), 3.0, t)
        return t - 1.0 * (s < .06)
    return look


@paints(81)
def cap(q):
    # the hair combed back from the band, over the ears and down behind
    x = np.where(q.flank, q.y - .55 * q.z, np.where(q.d == BACK, q.a + .25 * np.sin(q.y * 1.7), q.a))
    x = np.floor(x / STEP + .01).astype(int) % 7
    return np.select([x == 0, x == 3, x == 4], [1.0, 4.0, 3.0], 2.0) - .6 * (q.d == FRONT)


@paints(99)
def core(q):
    return 1.0


for k in LOCKS:
    PAINTER[100 + k.n] = lock(k)


def paint(f):
    kind = f.piece * 100 + f.part
    ends = ((f.beside >= 0) & (kind[f.beside] != kind[:, None])).any(1)
    deep = f.spread(ends, 8, kind)
    up, face_on = f.form[:, 1], np.abs(f.form[:, 2])
    v = .58 + .16 * up + .10 * (face_on - .5) - .10 * (f.d == DOWN)
    for piece in np.unique(f.piece):
        if piece in PAINTER:
            sel = np.flatnonzero(f.piece == piece)
            v[sel] = np.broadcast_to(PAINTER[piece](Look(f, sel, deep)), len(sel)) / 7
    v = v - .55 * np.clip(1 - f.ao - .12, 0, 1)                   # the corners the light does not reach
    most = np.array([0] + [len(RAMP[m]) - 1 for m in sorted(RAMP)])[f.mat]
    level = np.clip(np.round(v * most), 0, most).astype(int)
    if f.s is S:
        level = calm(f, level, (f.mat == SKIN) & (f.part != HEAD))    # its muscles' lines, whole or none
    out = np.zeros((len(f), 3))
    for m, ramp in RAMP.items():
        sel = f.mat == m
        out[sel] = ramp[level[sel]] * EXPOSURE
    if f.s is not S:
        return np.round(out).astype(np.uint8)
    # the drawn face, on the foremost block of each place of it
    head = np.flatnonzero((f.part == HEAD) & (f.d == FRONT))
    top = {}
    for n in head[np.argsort(-f.k[head])]:
        top[(int(f.i[n]), int(f.j[n]))] = n
    for r, row in enumerate(DRAWN):
        for c, g in enumerate(row):
            n = top.get((c, int(round(FACE_TOP / STEP)) - 1 - r))
            if g != '.' and n is not None:
                out[n] = DRAW[g] * EXPOSURE
    return np.round(out).astype(np.uint8)


SKELETON = [
    ('root', None, (0, 0, 0)), ('hips', 'root', (0, 13, 0)), ('torso', 'hips', (0, 15.6, 0)), ('chest', 'torso', (0, 19, 0)),
    ('neck', 'chest', (0, 24, 0)), ('head', 'neck', (0, 24.2, 0)),
    ('right_arm', 'chest', (-AX, 22, 0)), ('right_forearm', 'right_arm', (-AX, 18, 0)), ('right_hand', 'right_forearm', (-AX, 14.5, 0)),
    ('left_arm', 'chest', (AX, 22, 0)), ('left_forearm', 'left_arm', (AX, 18, 0)), ('left_hand', 'left_forearm', (AX, 14.5, 0)),
    ('right_leg', 'hips', (-LX, 12, 0)), ('right_shin', 'right_leg', (-LX, 6, 0)),
    ('left_leg', 'hips', (LX, 12, 0)), ('left_shin', 'left_leg', (LX, 6, 0)),
]
SKELETON += [('right_finger', 'right_hand', (-AX, 12, -.75)), ('right_lid', 'head', (-1.375, LID[3], LID_Z)),
             ('left_lid', 'head', (1.375, LID[3], LID_Z))]
for k in LOCKS:
    SKELETON += k.bones()
for n, z in enumerate((3.0 + TZ,) + TAIL_CUTS):
    SKELETON.append((f'scarf_tail_{n}', 'chest' if n == 0 else f'scarf_tail_{n - 1}',
                     (round(-float(curve(np.array(z), TAIL, 1)), 3), round(float(curve(np.array(z), TAIL, 2)), 3), z)))
for name, z in (('cloth_front', -2.5), ('cloth_back', 2.5)):
    SKELETON += [(name, 'hips', (0, 13.0, z)), (name + '_1', name, (0, 10.75, z)), (name + '_2', name + '_1', (0, 8.5, z))]


def lids():
    """The two lids as plates."""
    colour = {'k': '14101f', 'l': '6056a8', 'n': '14101f', '.': '14101f'}
    art = np.array([[np.append(hexes(colour[g])[0] * EXPOSURE, 255) for g in row] for row in LID_ART])
    a0, a1, y0, y1 = LID[0] - .02, LID[1] + .02, LID[2] - .02, LID[3]
    out = []
    for side, x0, x1, pic in (('right', -a1, -a0, art[:, ::-1]), ('left', a0, a1, art)):
        out.append(plate([(x0, y1, LID_Z), (x1, y1, LID_Z), (x1, y0, LID_Z), (x0, y0, LID_Z)], pic, side + '_lid', NORMALS[FRONT]))
    return out


if __name__ == '__main__':
    t = time.time()
    faces = Faces(S, others=over(S, M))
    full, shown = onto(M, S, faces)
    whole = Faces(M, others=full, without=shown)
    finger = Faces(F)
    print(len(faces), len(whole), len(finger), 'faces', round(time.time() - t, 2))
    body = build(S, faces, undersides(faces, paint(faces)), NORMALS, (512, 512),
                 more=[(M, whole, undersides(whole, paint(whole))), (F, finger, paint(finger))], loose=lids())
    print(write(body, SKELETON, ROOT, NAME), round(time.time() - t, 2))
