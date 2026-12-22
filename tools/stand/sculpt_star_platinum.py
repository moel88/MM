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
                    arm_weights, body_weights, build, carried, dome, even, hexes, leg_weights, line, neck_weights, onto, over,
                    plate, poly, prof, shifted, smooth, steps, write)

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
BELT = S.add(Part('belt', carried('hips'), 'torso', (), True))
ARM = S.add(Part('arm', arm_weights, 'arm', BENDS['arm']))
PAD = S.add(Part('pad', carried({'right_arm': .6, 'chest': .4}), 'arm'))
ELBOW = S.add(Part('elbow', carried({'right_arm': .5, 'right_forearm': .5}), 'arm'))
SLEEVE = S.add(Part('sleeve', carried('right_forearm'), 'arm'))
HAND = S.add(Part('hand', carried('right_hand'), 'arm'))
LEG = S.add(Part('leg', leg_weights, 'leg', BENDS['leg']))
KNEE = S.add(Part('knee', carried({'right_leg': .5, 'right_shin': .5}), 'leg'))
BOOT = S.add(Part('boot', carried('right_shin'), 'leg'))
SCARF = S.add(Part('scarf', carried('chest'), 'torso', (), True))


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
U = np.abs(A - 2.0)
LEGS = (((13, 1.6), (10.75, 1.7), (8.5, 1.5), (7, 1.3), (5, 1.4), (3.5, 1.25), (2, 1.2)),        # half as wide as it is at each
        ((13, 1.6), (10.5, 1.9), (8.5, 1.7), (7, 1.4), (5.5, 1.35), (3, 1.2)),                    # height, how far it goes to the
        ((13, 1.9), (11.5, 1.9), (8.5, 1.5), (7, 1.25), (5, 1.7), (4.2, 1.65), (3, 1.25)))        # front, to the back
lw, lf, lb = (prof(Y, *p) for p in LEGS)
S.fill(tube(2.0, 0, lw, lf, lb, 5) & (Y > 1.5) & (Y < 13.25), LEG, SKIN, 1)
leg = S.part == LEG
# the seams: one that waves down the thigh before, one outside, one behind; a straight one down the shin
wave = .3 * np.sin(2 * np.pi * (Y - 12.4) / 2.4)
S.fill(on_front(leg) & (np.abs(A - (2.75 + wave)) < .25) & (Y > 7.25) & (Y < 12.75), LEG, SEAM, 2, soft=True)
S.fill(on_side(leg) & (np.abs(Z - (.1 + wave)) < .25) & (Y > 7.25) & (Y < 12.75), LEG, SEAM, 2, soft=True)
S.fill(on_back(leg) & (np.abs(A - (2.5 + wave)) < .25) & (Y > 7.25) & (Y < 11.5), LEG, SEAM, 2, soft=True)
S.fill(on_front(leg) & (U < .25) & (Y > 3.0) & (Y < 5.75), LEG, SEAM, 2, soft=True)
# the knee: a dark cloth wound round it, and the big round disc before it
S.fill(tube(2.0, 0, lw + .3, lf + .3, lb + .3, 5) & (Y > 5.75) & (Y < 7.5), KNEE, GREEN, 11)
for r, z1 in ((1.3, -2.25), (.9, -2.5), (.55, -2.75)):
    S.fill(disc(A - 2.0, Y - 6.625, r, 2.3) & (Z < -1.25) & (Z > z1), KNEE, GOLD, 12)
# the boot: a plain block as broad as the leg, no shoe; its cuff turned down over it
S.fill(S.box(.5, 3.5, 0, 2.75, -1.75, 1.5) & ~((U > 1.25) & ((Z < -1.5) | (Z > 1.25))), BOOT, GREEN, 13)
S.fill(tube(2.0, 0, 1.75, 2.0, 1.85, 6) & (Y > 2.5 - .75 * np.clip(1 - U / 1.5, 0, 1)) & (Y < 3.75 - .75 * np.clip(1 - U / 1.0, 0, 1) * (Z < 0)), BOOT, GREEN, 14)

# ================================================================ torso
TRUNK = (((11.5, 3.25), (13, 2.9), (15, 2.6), (16.5, 2.75), (18, 3.3), (19.5, 3.8), (21, 4.0), (22.5, 4.0), (23.5, 3.4)),
         ((11.5, 1.7), (14, 1.5), (16, 1.55), (18, 1.8), (19.5, 2.1), (21, 2.3), (22.5, 2.1), (23.5, 1.7)),
         ((11.5, 1.9), (13, 1.7), (15, 1.4), (16.5, 1.5), (18, 1.9), (19.5, 2.3), (21, 2.4), (22.5, 2.3), (23.5, 1.9)))
tw, tf, tb = (prof(Y, *p) for p in TRUNK)
S.fill(tube(0, 0, tw, tf, tb, 5) & (Y > 11.25) & (Y < 23.5), BODY, SKIN, 21)
S.clear((S.part == BODY) & (A < .25) & (Z > tb - .3) & (Y > 14) & (Y < 21.5))
# the chest's two plates, and the belly's muscles
pec = (np.abs((A - 1.95) / 1.85) ** 3.5 + np.abs((Y - 20.75) / 1.6) ** 3.5 <= 1) & (Z < 0)
S.fill(pec & (Z > -tf - .5), BODY, SKIN, 22)
for n, (y0, y1, w) in enumerate(((17.75, 18.75, 1.5), (16.5, 17.5, 1.5), (15.0, 16.25, 1.4))):
    S.fill((A > .125) & (A < w) & (Y > y0) & (Y < y1) & (Z < 0) & (Z > -tf - .25) & ~((A > w - .25) & ((Y < y0 + .25) | (Y > y1 - .25))), BODY, SKIN, 23 + n)
# the seam that waves down each side of it, before and behind
body = S.part == BODY
edge = tw - .75 + .28 * np.sin(2 * np.pi * (Y - 21.6) / 2.3)
S.fill(on_front(body) & (np.abs(A - edge) < .25) & (Y > 13.5) & (Y < 22), BODY, SEAM, 27, soft=True)
S.fill(on_back(body) & (np.abs(A - edge) < .25) & (Y > 13.5) & (Y < 22), BODY, SEAM, 27, soft=True)

# ================================================================ the belt
S.fill(tube(0, 0, 3.4, 2.1, 2.2, 5) & (Y > 12.5) & (Y < 13.5), BELT, GOLD, 31)
for r, z1 in ((1.0, -2.5), (.75, -2.75)):
    S.fill((np.abs((A - 1.75) / (r * 1.15)) ** 2.2 + np.abs((Y - 13.0) / (r * .95)) ** 2.2 <= 1) & (Z < -1.5) & (Z > z1), BELT, GOLD, 32)

# ================================================================ arms
AX = 5.5
V = np.abs(A - AX)
ARMS = (((23.5, 1.3), (21.5, 1.6), (20, 1.55), (18.5, 1.3), (17.5, 1.25), (16.5, 1.4), (15.5, 1.3), (14.5, 1.15)),
        ((23.5, 1.5), (21.5, 1.75), (20, 1.7), (18.5, 1.4), (17.5, 1.3), (16.5, 1.5), (15.5, 1.35), (14.5, 1.2)))
aw, af = (prof(Y, *p) for p in ARMS)
S.fill(tube(AX, 0, aw, af, af, 5) & (Y > 13.75) & (Y < 23.75), ARM, SKIN, 40)
arm = S.part == ARM
wave = .25 * np.sin(2 * np.pi * (Y - 20.6) / 2.0)
S.fill(on_front(arm) & (np.abs(A - (5.75 + wave)) < .25) & (Y > 18.5) & (Y < 21.5), ARM, SEAM, 2, soft=True)
S.fill(on_side(arm) & (np.abs(Z - wave) < .25) & (Y > 18.5) & (Y < 21.5), ARM, SEAM, 2, soft=True)
S.fill(on_back(arm) & (np.abs(A - (5.75 + wave)) < .25) & (Y > 18.5) & (Y < 21.5), ARM, SEAM, 2, soft=True)
# the elbow: a dark cloth wound round it, a round disc outside
S.fill(tube(AX, 0, 1.6, 1.75, 1.75, 5) & (Y > 17.25) & (Y < 18.75), ELBOW, GREEN, 41)
for r, a1 in ((1.05, 7.5), (.7, 7.75)):
    S.fill(disc(Z, Y - 18.0, r, 2.3) & (A > 6.5) & (A < a1), ELBOW, GOLD, 42)
# the glove: a wrinkled sleeve flared at its top, a gold ring at the wrist
sw = line(Y, (14.5, 1.5), (15.5, 1.55), (16.5, 1.8))
S.fill(tube(AX, 0, sw, sw + .15, sw + .15, 5) & (Y > 14.75) & (Y < 16.5), SLEEVE, GREEN, 43)
S.fill(tube(AX, 0, 1.75, 2.0, 2.0, 6) & (Y > 14.25) & (Y < 14.75), SLEEVE, GOLD, 44)
# the fist: a plain block as broad as the arm, no fingers: the glove over it down to a point, bare skin under that, and ten
# gold studs on its back, one, two, three and four on the knuckles
S.fill(S.box(AX - 1.5, AX + 1.5, 12.0, 14.5, -1.75, 1.75) & ~((V > 1.25) & (np.abs(Z) > 1.5)), HAND, GREEN, 51)
across = np.where(np.abs(Z) > 1.5, V, np.where(V > 1.25, np.abs(Z), V))
S.fill((S.part == HAND) & (Y < 12.5 + .25 * (np.floor(across / STEP) > 4)), HAND, SKIN, 53)
for n in range(4):
    for m in range(4 - n):
        z0 = -1.75 + .5 * n + 1.0 * m
        S.fill(S.box(AX + 1.25, AX + 1.75, 12.5 + .5 * n, 13.0 + .5 * n, z0, z0 + .5), HAND, GOLD, 52)

# ================================================================ the shoulder pads
W = 7.5
S.fill(hull(front=((4.0, 20.75), (4.0, 23.75), (4.25, 24.25), (4.75, 24.5), (W - 1.0, 24.5), (W - .25, 24.0), (W, 23.5), (W, 20.5), (5.5, 20.5), (4.5, 20.75)),
            side=even((1.75, 24.5), (2.25, 24.25), (2.75, 23.5), (2.75, 20.0)),
            top=((3.75, -2.25), (4.5, -2.75), (W - .5, -2.75), (W, -2.25), (W, 2.25), (W - .5, 2.75), (4.5, 2.75), (3.75, 2.25))), PAD, GOLD, 61)
S.clear((S.part == PAD) & hull(front=((3.5, 19), (3.5, 22.75), (4.75, 23.5), (W - 1.0, 23.5), (W - .5, 22.75), (W - .5, 19)), side=even((2.25, 23.75), (2.25, 19)))
        & (Y < line(A, (4, 21.5), (6, 21.25), (W, 20.75))))
pad = S.part == PAD


def spiral(h, w, *path):
    """A line one block wide on a field of h rows and w columns: from its first place (row, column) on to each next."""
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


# the raised squared spiral: over its outer side, and one before and behind
SIDE = spiral(14, 22, (13, 0), (13, 21), (0, 21), (0, 0), (10, 0), (10, 18), (3, 18), (3, 3), (7, 3), (7, 15), (5, 15), (5, 6))
FACE = spiral(14, 13, (13, 0), (13, 12), (0, 12), (0, 0), (10, 0), (10, 9), (3, 9), (3, 3), (7, 3), (7, 6), (5, 6))
S.fill(on_side(pad) & laid(SIDE, Z, Y, -2.75, 24.0) & (A > W - .5), PAD, SEAM, 62, soft=True)
S.fill(on_front(pad) & laid(FACE, A, Y, 4.25, 24.0) & (Z < -2.0), PAD, SEAM, 62, soft=True)
S.fill(on_back(pad) & laid(FACE, A, Y, 4.25, 24.0) & (Z > 2.0), PAD, SEAM, 62, soft=True)
# the rivet at its lower inner corner
S.fill(disc(A - 4.25, Y - 20.75, .62, 2.2) & (np.abs(Z) > 2.0) & (np.abs(Z) < 3.25), PAD, GOLD, 63)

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
S.fill(tube(0, 0, 3.25 + bulge, np.where(Y < 22, 2.85, 3.0) + bulge, 2.75 + bulge, 4) & (Y > low) & (Y < high) & ~(tube(0, 0, 2.5, 2.25, 2.4, 4) & (Y > high - .75)), SCARF, RED, 71)

# ================================================================ neck and head
S.fill(tube(0, 0, 1.9, 1.7, 1.9, 5) & (Y > 22.5) & (Y < 25), NECK, SKIN, 73, over=False)
hw = prof(Y, (24, 2.75), (25.0, 3.2), (26.5, 3.5), (30, 3.75), (32, 3.75))
S.fill(tube(0, 0, hw, 3.25, 3.5, 7) & (Y > 24.0) & (Y < 31.75), HEAD, HAIR, 81)
S.fill((S.part == HEAD) & (Y < 28.75) & (Z < line(Y, (24, 2.0), (25.5, 1.5), (26, .5), (28.75, .5))), HEAD, SKIN, 84)
# the face, drawn a letter a block: its right half, from the middle outwards, rows down from the top (y 30.5). Per row: what
# each block is, how far it stands out of the face (blocks), what is drawn on it
#   B the headband  R the ring of its stone, G the stone  K the black paint round the eyes  E an eye  S the face
#   H the hair (left as it is)  . nothing
#   drawn: k ink  d a dark line  l light  the eyes: w white  g G dark and bright green  p the pupil
FACE_ART = """
HHHHHHHHHHHHHH 00000000000000 ..............
HHHHHHHHHHHHHH 00000000000000 ..............
RRHHHHHHHHBBBB 33000000002222 ..............
GRRHHHBBBBBBBB 43300022222222 ..............
GGRBBBBBBBBBBB 44322222222222 ..............
GGRBBBBBBBBBBB 44322222222222 ..............
GGRBBBBBBBBBBB 44322222222222 ..............
GGRBBBBBBBKKKK 44322222221111 ..............
GRRBBBKKKKKKKK 43322221111111 ..............
RRKKKKKKKKKKKS 33111111111110 ..............
KKKKKKKEEEKKSS 11111110001110 .......ggw....
SKKKKEEEEEKKSS 21111000001110 .....wgGGw....
SKKKEEEEEKKSSS 21110000011100 ....wwGpG.....
SKKKKEEEKKSSSS 22111000111100 .....wGG......
SSKKKKKKKSSSSS 32111111111100 ..............
SSKKKSSSSSSSSS 32111111111100 .......d......
SSKKSSSSSSSSSS 43111111111100 .......d......
SSKSSSSSSSSSS. 43111111111100 .......d......
SSSSSSSSSSSSS. 32111111111000 dk....d.......
SSSSSSSSSSSSS. 11111111111000 ......d.......
SSSSSSSSSSSS.. 11111111110000 kkkkk.d.......
SSSSSSSSSSSS.. 22211111110000 lll..kd.......
SSSSSSSSSSS... 11111111100000 dd...d........
SSSSSSSSSS.... 22211111000000 lll..d........
SSSSSSSSS..... 22211110000000 lld.d.........
SSSSSSS....... 11111100000000 ddd...........
"""
FACE_TOP, FRONT_Z = 30.5, -3.5
rows = [r.split() for r in FACE_ART.strip().split('\n')]
IS = {'B': (GOLD, 82), 'R': (GOLD, 83), 'G': (GEM, 85), 'K': (HAIR, 86), 'E': (CLOTH, 87), 'S': (SKIN, 84)}
for r, (reg, rel, _) in enumerate(rows):
    y1 = FACE_TOP - r * STEP
    for c, (g, h) in enumerate(zip(reg, rel)):
        if g in 'H.':
            continue
        S.fill(S.box(c * STEP, (c + 1) * STEP, y1 - STEP, y1, FRONT_Z - int(h) * STEP, -2.0), HEAD, *IS[g])
DRAWN = [r[2] for r in rows]
DRAW = {k: hexes(v)[0] for k, v in dict(k='0d0b15', d='443b80', l='c0b8f0', w='f1f0f8', g='17463d', G='3fae8c', p='07120f').items()}
# the headband goes on round the temples, its ends drawn up to a point
back = line(Z, (-3.5, 28.75), (-1.0, 29.75), (.5, 31.0))
S.fill((np.abs(A) < hw + .25) & (A > 3.25) & (Z > -3.5) & (Z < .25) & (Y > back) & (Y < back + line(Z, (-3.5, 1.25), (-1.0, 1.0), (.5, .1))), HEAD, GOLD, 82)
# the ears: round discs
for r, a1 in ((1.05, 4.0), (.8, 4.25)):
    S.fill(disc(Z - .5, Y - 27.0, r, 2.2) & (A > 3.0) & (A < a1), HEAD, SKIN, 88)
S.clear(disc(Z - .5, Y - 27.0, .45, 2.2) & (A > 4.0) & (S.part == HEAD))

# ================================================================ the mane
# what is not the same on both sides lies on a grid of its own, the whole body wide
M = Sculpt(80, 164, 72, -6.0, a0=-10.0)
LINKS = (.30, .57, .81)         # where along a lock its joints are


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


class Lock:
    """A lock of hair: boxes stacked along an axis (0 sideways, 1 up or down, 2 backwards) round a curve, to a point. Its
    points: how far along that axis, where across it (the other two of a, y, z in that order) and half as wide as it is
    there both ways."""

    def __init__(self, n, axis, *pts):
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
M.fill((np.abs(M.a / line(M.y, (30, 3.9), (33, 4.2), (35, 2.5))) ** 3 + np.abs((M.z - .8) / line(M.y, (30, 3.2), (33, 3.0), (35, 1.8))) ** 3 <= 1)
       & (M.y > 30) & (M.y < 35), CORE, HAIR, 99)
M.fill((np.abs(M.a / 3.4) ** 3 + np.abs((M.y - 29.5) / 3.2) ** 3 <= 1) & (M.z > 1.5) & (M.z < 5.0), CORE, HAIR, 99)
for n, k in enumerate(LOCKS):
    k.part = M.add(Part(f'hair_{n:02d}', k.weights, 'hair', k.spans, axis=k.axis))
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
TAIL = [(3.0, 2.2, 22.75), (5.0, 2.7, 22.1), (7.0, 3.3, 21.0), (9.0, 3.6, 21.0), (11.5, 4.4, 19.4)]
TAIL_CUTS = (5.0, 7.2, 9.4)
ends = M.add(Part('tail', hung([f'scarf_tail_{n}' for n in range(4)], TAIL_CUTS, .7, 2, 1), 'tail', spans_of(TAIL_CUTS, .7), axis=2))
ca, cy = curve(M.z, TAIL, 1), curve(M.z, TAIL, 2)
lean = np.radians(line(M.z, (3, 80), (6, 60), (9, 42), (11.5, 50)))          # how steeply its breadth stands
u = (M.a - ca) * np.cos(lean) - (M.y - cy) * np.sin(lean)
v = (M.a - ca) * np.sin(lean) + (M.y - cy) * np.cos(lean)
wide = line(M.z, (3, 1.0), (4.5, 1.6), (8, 1.95), (10.0, 1.7), (11.5, 1.2))
torn = (M.z > 9.75) & (np.abs(u - .2) < .55 * (M.z - 9.75) / 1.75)
M.fill((np.abs(u) < wide) & (np.abs(v + .22 * np.sin(u * 2.6 + M.z * .5)) < .27) & (M.z > 3.0) & (M.z < 11.5 - .5 * (u > .2)) & ~torn, ends, RED, 72)
M.fill((np.abs((M.a - 2.2) / 1.1) ** 3 + np.abs((M.y - 22.8) / 1.0) ** 3 + np.abs((M.z - 3.2) / .9) ** 3 <= 1), M.add(Part('knot', carried('chest'), 'tail')), RED, 73)

# the loincloth: white, its folds running down, torn along its lower edge; a flap before and one behind
CLOTH_CUTS = (-10.75, -8.5)
CLOTHS = {}
for name, sg, z0, hem in (('cloth_front', -1, -2.25, (6.5, 6.25, 6.75, 7.5, 7.0, 6.25, 5.75, 6.0, 6.75, 7.75, 7.25, 6.5, 6.0, 6.5, 7.0, 7.75)),
                          ('cloth_back', 1, 2.25, (6.75, 6.0, 5.5, 5.25, 5.75, 6.5, 6.0, 5.25, 4.75, 5.0, 5.75, 6.75, 6.25, 5.5, 5.75, 6.5))):
    part = M.add(Part(name, hung([name, name + '_1', name + '_2'], CLOTH_CUTS, .6, 1, -1), 'cloth', spans_of([-c for c in CLOTH_CUTS], .6)))
    CLOTHS[part] = sg
    half = line(M.y, (12.75, 1.5), (10.5, 1.6), (8, 1.85), (6, 2.0))
    col = np.clip(np.floor((M.a / half + 1) * 8).astype(int), 0, 15)
    ridge = np.sin(2 * np.pi * (M.a / half * 1.75 + .12 * np.sin(M.y * .9) + .1 * sg)) > .1
    depth = (M.z - z0) * sg
    M.fill((np.abs(M.a) < half) & (M.y < 12.75) & (M.y > np.array(hem)[col]) & (depth > -.25) & (depth < .25 + .25 * ridge), part, CLOTH, 34)

# ================================================================ the Star Finger, the eyelids
# two of its fingers held together, hidden until it thrusts them out (they lengthen along themselves: plain beams)
F = Sculpt(12, 52, 14, -2.5, a0=4.0)
F.fill(F.box(5.0, 6.0, 9.0, 12.0, -1.5, 0), F.add(Part('finger', carried('right_finger'), 'finger')), SKIN, 54)

# a lid of the dark round the eyes just before each eye, within the hollow the eye lies in, hung by its upper edge (the
# model lowers it by its height): the lashes along its lower edge
LID = (1.0, 2.5, 27.0, 28.0)                # a from-to, y from-to
LID_Z = FRONT_Z - .12
LID_ART = ('kkkkkk', 'kkkkkl', 'lkkkln', '.lll..')        # from the nose outwards, rows down: l the lashes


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
    front = muscles(x, q.y, (1.95, 20.8, 2.1, 1.6), (.78, 18.25, .85, .72), (.78, 17.0, .85, .72), (.7, 15.6, .8, .95), (3.0, 18.5, 1.0, 1.0),
                    (4.6, 19.3, .9, 1.6), (2.6, 16.8, .9, 1.2), (4.0, 17.2, .8, 1.2), (.5, 13.9, 1.4, 1.0), (2.6, 13.6, 1.2, 1.5), (4.6, 14.4, 1.2, 1.6))
    back = muscles(x, q.y, (.95, 21.7, 1.1, 1.8), (2.7, 20.7, 1.6, 1.4), (2.4, 18.3, 1.6, 1.7), (4.8, 19.2, 1.2, 2.2), (.75, 16.0, .8, 2.0), (2.3, 15.4, 1.0, 1.6),
                   (4.2, 15.2, 1.1, 1.8), (1.6, 12.6, 1.9, 1.3))
    t = np.where(behind, back, front)
    t = np.where((q.a < .25) & ~behind & (q.y < 21.8) & (q.y > 14.4), np.minimum(t, 2), t)                      # down its middle
    return t - .9 * q.under


@paints(1)
def leg(q):
    x, behind = around(q, 2.0, LEGS)
    front = muscles(x, q.y, (.5, 9.7, 1.4, 2.5), (-1.0, 9.1, 1.0, 2.0), (2.7, 9.6, 1.3, 2.6), (0, 4.7, 1.3, 1.7), (2.3, 4.9, 1.1, 1.6))
    back = muscles(x, q.y, (0, 12.1, 2.2, 1.5), (-.8, 9.2, 1.0, 2.1), (.8, 9.2, 1.0, 2.1), (2.7, 9.6, 1.2, 2.6), (-.7, 5.2, .9, 1.5), (.7, 5.2, .9, 1.5), (2.5, 5.0, 1.0, 1.6))
    t = np.where(behind, back, front)
    return np.where(x < -1.9, np.minimum(t - 1, 3), t) - .9 * q.under


@paints(40)
def arm_(q):
    x, behind = around(q, AX, ARMS)
    front = muscles(x, q.y, (.1, 19.6, 1.6, 1.5), (2.8, 19.7, 1.5, 1.6), (0, 16.7, 2.2, 1.3), (3.0, 16.7, 1.5, 1.3))
    back = muscles(x, q.y, (-.1, 19.9, 1.3, 1.7), (2.4, 19.7, 1.6, 1.6), (0, 16.7, 2.2, 1.3), (3.0, 16.7, 1.5, 1.3))
    t = np.where(behind, back, front)
    return np.where(x < -1.9, np.minimum(t - 1, 3), t) - .9 * q.under


@paints(2, 27)
def seam(q):
    return 4.4 + 1.0 * q.top - 1.0 * q.flank - 1.6 * q.under


@paints(61)
def plate_(q):
    # polished gold: bright along its top, a dark reflection slanting over its sides, a pale lower edge
    across = np.where(q.flank, q.z, q.a - 5.75)
    x = q.y - .45 * across
    t = np.select([q.y > 23.75, x > 23.0, x > 22.3, x > 21.4], [5, 4, 3, 2], 3.0)
    t = np.where(q.top, 5 - 1.0 * (q.a < 4.75), t)
    t = np.where(q.y < 20.75, 4.0, t)
    return np.where(q.under | ((q.a < 4.25) & (q.d == IN)), 1.0, t)


@paints(62)
def ridge_(q):
    return 5.0 + 1.0 * q.top - 2.0 * q.under - 1.0 * (q.deep > 90) - .8 * (q.y < 21.5)


@paints(63)
def rivet(q):
    r = np.hypot(q.a - 4.25, q.y - 20.75)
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
    x, y = (q.a - 1.75) / 1.15, (q.y - 13.0) / .95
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
    return boss(q.a - 2.0, q.y - 6.625, 1.3) - 1.4 * (q.flank | q.under) + .4 * q.top


@paints(42)
def elbow_boss(q):
    return boss(q.z, q.y - 18.0, 1.05) - 1.4 * (q.d != OUT) + 1.0 * q.top


@paints(11, 41, 43, 14)
def wound(q):
    # dark cloth wound round a limb: two creases that slant round it, light on the upper side of each fold
    leg = q.y < 8
    x, behind = around(q, np.where(leg, 2.0, AX), ((), LEGS[1]) if leg.all() else ((), ARMS[1]))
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
    mid = np.where(hand, AX, 2.0)
    x = np.floor(np.abs(np.where(q.flank, q.z, q.a - mid)) / STEP) * STEP
    t = 3 + 1.0 * (q.y - foot > .75 + .5 * x) + 1.0 * (np.abs(q.y - foot - 1.25 - .5 * x) < .26) * (x < .8)
    t = np.where(q.y - foot > np.where(hand, 2.25, 9), 2, t)
    return t - 1.4 * q.under - .8 * (hand & (q.d == IN)) - .5 * (~hand & (q.d == BACK))


@paints(53)
def knuckles(q):
    # the bare end of the fist: what a punch shows; its rim a tone darker, a pale worn patch in its middle
    x, z = np.abs(q.a - AX), np.abs(q.z)
    end = 4.0 - 1.0 * ((x > 1.2) | (z > 1.45)) + 1.0 * ((x < .75) & (z < .9)) * ((x < .5) | (z < .6))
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
    lean = np.radians(line(q.z, (3, 80), (6, 60), (9, 42), (11.5, 50)))
    u = (q.a - ca) * np.cos(lean) - (q.y - cy) * np.sin(lean)
    x = u / line(q.z, (3, 1.0), (4.5, 1.6), (8, 1.95), (10.0, 1.7), (11.5, 1.2))
    wave = np.sin(2 * np.pi * (q.z - 3) / 4.2 + 1.3 * x)
    t = 3.4 + 1.3 * wave + .8 * np.sin(u * 5.2 + q.z * .5)
    return np.where(np.abs(x) > .86, 2.0, t) - .6 * q.under + .4 * q.top


@paints(73)
def throat(q):
    return 3.0


@paints(34)
def cloth(q):
    half = line(q.y, (12.75, 1.5), (10.5, 1.6), (8, 1.85), (6, 2.0))
    sg = np.sign(q.z)
    wave = np.sin(2 * np.pi * (q.a / half * 1.75 + .12 * np.sin(q.y * .9) + .1 * sg))
    t = np.select([wave > .8, wave > .1, wave > -.45], [6, 5, 4], 3.0)
    t = t - 1.0 * (q.y > 11.9) - 1.0 * (q.y > 12.3) - 1.0 * (np.abs(q.a) / half > .9)
    return t - 1.0 * q.flank - 1.0 * q.under - 1.5 * (q.d == np.where(q.z < 0, BACK, FRONT))


@paints(82)
def band_(q):
    # the headband: bright along its upper edge, a dark line along its lower one, two streaks of light
    mid = np.where(q.d == FRONT, 29.25 + line(q.a, (0, -.35), (2.5, .1), (3.75, .35)), 0)
    side = line(q.z, (-3.5, 28.75), (-1.0, 29.75), (.5, 31.0)) + line(q.z, (-3.5, .6), (.5, .05))
    y = q.y - np.where(q.d == FRONT, mid, side)
    t = 3 + steps(y, -.35, .1, .4)
    t = np.where((np.abs(q.a - .5 * y - 1.7) < .3) & (q.d == FRONT), t + 1, t)
    return t + .8 * q.top - 1.6 * q.under


@paints(83)
def setting(q):
    return 4.6 + 1.0 * q.top - 1.6 * q.under - 1.6 * q.flank


@paints(85)
def stone(q):
    # an oval stone: the dark of the sky in its upper part, a spark of light in that, pale below
    y = q.y - 29.25
    t = np.select([y > .5, y > .25, y > 0, y > -.5], [2, 2, 4, 5], 4.0)
    return np.where((q.a < .25) & (np.abs(y - .375) < .13), 7, t)


@paints(86)
def ink(q):
    return .9 + .8 * q.top


@paints(84, 88)
def visage(q):
    jaw = q.a + .55 * (25.0 - q.y)
    t = 5 - steps(jaw, 2.0, 2.7) * (q.y < 26.4) - 1.0 * (q.flank & (q.d != FRONT)) - 1.2 * q.under
    ear = (q.a > 3.4) & (np.hypot(q.z - .5, q.y - 27.0) < 1.15)
    r = np.hypot(q.z - .5, q.y - 27.0)
    return np.where(ear, np.where(r > .82, 3, np.where(r > .45, 5, 2)) + .6 * q.top - 1.0 * q.under, t)


def lock(k):
    """Strands of light that run along a lock, on its side away from the head."""
    line_ = k.at(np.linspace(k.r, k.e, 121))
    way = np.gradient(line_, axis=0)
    way /= np.linalg.norm(way, axis=1, keepdims=True)
    out = line_ - np.array([0, 28.5, .5])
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
        t = np.where(strand(-.1, .46) & (s > .08) & (s < .9), 3.0, t)
        t = np.where(strand(-.1, .20) & (s > .2) & (s < .75), 5.0, t)
        t = np.where(strand(1.35, .16, .3, .3) & (s > .12) & (s < .6), 4.0, t)
        t = np.where(strand(-1.45, .16, .3, .6) & (s > .25) & (s < .8), 4.0, t)
        t = np.where(strand(2.5, .22, .3, .5) & (s > .2) & (s < .8), 3.6, t)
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
    out = np.zeros((len(f), 3))
    for m, ramp in RAMP.items():
        sel = f.mat == m
        i = np.clip(np.round(v[sel] * (len(ramp) - 1)), 0, len(ramp) - 1).astype(int)
        out[sel] = ramp[i] * EXPOSURE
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
    ('right_arm', 'chest', (-5.5, 22, 0)), ('right_forearm', 'right_arm', (-5.5, 18, 0)), ('right_hand', 'right_forearm', (-5.5, 14.5, 0)),
    ('left_arm', 'chest', (5.5, 22, 0)), ('left_forearm', 'left_arm', (5.5, 18, 0)), ('left_hand', 'left_forearm', (5.5, 14.5, 0)),
    ('right_leg', 'hips', (-2, 12, 0)), ('right_shin', 'right_leg', (-2, 6, 0)),
    ('left_leg', 'hips', (2, 12, 0)), ('left_shin', 'left_leg', (2, 6, 0)),
]
SKELETON += [('right_finger', 'right_hand', (-5.5, 12, -.75)), ('right_lid', 'head', (-1.75, LID[3], LID_Z)),
             ('left_lid', 'head', (1.75, LID[3], LID_Z))]
for k in LOCKS:
    SKELETON += k.bones()
for n, z in enumerate((3.0,) + TAIL_CUTS):
    SKELETON.append((f'scarf_tail_{n}', 'chest' if n == 0 else f'scarf_tail_{n - 1}',
                     (round(-float(curve(np.array(z), TAIL, 1)), 3), round(float(curve(np.array(z), TAIL, 2)), 3), z)))
for name, z in (('cloth_front', -2.25), ('cloth_back', 2.25)):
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
    body = build(S, faces, paint(faces), NORMALS, (512, 512), more=[(M, whole, paint(whole)), (F, finger, paint(finger))], loose=lids())
    print(write(body, SKELETON, ROOT, NAME), round(time.time() - t, 2))
