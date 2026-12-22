"""Crazy Diamond's body, sculpted out of blocks from nothing (2.229.0, user request: "이제 모든 스탠드들을 저렇게 리메이크 해줘",
after King Crimson's, Star Platinum's and Gold Experience's: tools/stand/sculpt_king_crimson.py, sculpt_star_platinum.py,
sculpt_gold_experience.py), after the anime's design.

usage: python3 tools/stand/sculpt_crazy_diamond.py [OUT]

It writes under src/main/resources/assets/celestialfall, or under OUT (then run tools/stand/make_crazy_diamond.py [OUT]: its
stances are fitted to this skeleton).
"""
import sys
import time
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from sculpt import (BACK, BENDS, DOWN, EXPOSURE, FRONT, IN, NORMALS, OUT, STEP, UP, Faces, Look, Part, Sculpt,  # noqa: E402
                    arm_weights, body_weights, build, calm, carried, even, hexes, leg_weights, line, neck_weights, poly, prof, smooth, steps,
                    undersides, write)

ASSETS = HERE.parents[1] / 'src/main/resources/assets/celestialfall'
ROOT = Path(sys.argv[1]) if len(sys.argv) > 1 else ASSETS
NAME = 'crazy_diamond'

# ---------------------------------------------------------------- materials
PINK, PALE, STEEL, HOSE, BAND, DARK = range(1, 7)
RAMP = {
    PINK: hexes('2c0f18', '57262f', '864751', 'b4686f', 'd98a8f', 'eca7aa', 'f8c8c9', 'ffe9e8'),
    PALE: hexes('16233a', '2b4a78', '4a78b4', '6f9fd6', '9ccae6', 'c4e8f1', 'e1f6fa', 'ffffff'),
    STEEL: hexes('14171e', '2d3440', '4b5566', '717c8e', '99a4b3', 'bdc6d1', 'e0e6ed', 'ffffff'),
    HOSE: hexes('0c0f10', '1b2222', '2d3636', '434e4d', '5f6b6a', '84908e', 'aeb8b6', 'dde3e1'),
    BAND: hexes('15130c', '2a261a', '413b2a', '5a523b', '736a50', '8f8568', 'ada387', 'cdc5ac'),
    DARK: hexes('0a0d18', '0f1424', '161d33', '202a48', '2e3c63', '435683', '6078ab', '89a2d2'),
}

# ---------------------------------------------------------------- the blocks
S = Sculpt(46, 136, 64, -7.5)
A, Y, Z = S.a, S.y, S.z
tube, hull = S.tube, S.hull
BODY = S.add(Part('body', body_weights, 'torso', BENDS['body'], True))
NECK = S.add(Part('neck', neck_weights, 'torso', BENDS['neck'], True))
HEAD = S.add(Part('head', carried('head'), 'head', (), True))
BELT = S.add(Part('belt', carried('hips'), 'torso', (), True, sink=.001))
ARM = S.add(Part('arm', arm_weights, 'arm', BENDS['arm']))
PAD = S.add(Part('pad', carried('right_arm'), 'arm', sink=.001))
ELBOW = S.add(Part('elbow', carried({'right_arm': .5, 'right_forearm': .5}), 'arm', sink=.009))
WRAP = S.add(Part('wrap', arm_weights, 'arm', BENDS['arm']))              # (the cloth wound round an elbow or a knee bends with it)
HAND = S.add(Part('hand', carried('right_hand'), 'arm'))
LEG = S.add(Part('leg', leg_weights, 'leg', BENDS['leg']))
KNEE = S.add(Part('knee', carried({'right_leg': .5, 'right_shin': .5}), 'leg', sink=.009))
GARTER = S.add(Part('garter', leg_weights, 'leg', BENDS['leg']))
FOOT = S.add(Part('foot', carried('right_shin'), 'leg'))


class Art:
    """A drawing, a character a block: its rows from the top down, each a tone (0..7) or a dot where there is nothing; u0 and
    v1: where its first column and its top row begin."""

    def __init__(self, u0, v1, text):
        rows = text.split()
        self.u0, self.v1 = u0, v1
        self.tone = np.array([[-1 if g == '.' else int(g) for g in r] for r in rows], float)
        # how many blocks in from its edge each block is
        self.deep = np.zeros(self.tone.shape, int)
        inside = np.pad(self.tone >= 0, 1)
        if u0 == 0:                     # (a half: its first column lies along the body's middle)
            inside[:, 0] = inside[:, 1]
        while inside.any():
            self.deep += inside[1:-1, 1:-1]
            grown = inside.copy()
            for axis, by in ((0, 1), (0, -1), (1, 1), (1, -1)):
                grown &= np.roll(inside, by, axis)
            if u0 == 0:
                grown[:, 0] = grown[:, 1]
            grown[0] = grown[-1] = False
            grown[:, -1] = False
            inside = grown

    def _cell(self, u, v):
        r, c = np.floor((self.v1 - v) / STEP + .01).astype(int), np.floor((u - self.u0) / STEP + .01).astype(int)
        ok = (r >= 0) & (c >= 0) & (r < self.tone.shape[0]) & (c < self.tone.shape[1])
        return np.where(ok, r, 0), np.where(ok, c, 0), ok

    def at(self, u, v):
        """Its tone at each place, -1 where it has none."""
        r, c, ok = self._cell(u, v)
        return np.where(ok, self.tone[r, c], -1.0)

    def height(self, u, v, most):
        """How many blocks it stands out at each place: one at its edge, one more a block further in, most at the most."""
        r, c, ok = self._cell(u, v)
        return np.where(ok, np.minimum(self.deep[r, c], most), 0)


def disc(u, v, r, n=2.0):
    return np.abs(u / r) ** n + np.abs(v / r) ** n <= 1


def before(a, y, z, ca, table):
    """Where round a limb each place is: from the middle of its front (its back, behind) out to its sides, over 0 the outer
    one, a block on for a block along, whichever way its steps go (what lies over the limb counts as the place under it)."""
    w, f, b = (prof(y, *p) for p in (table[0], table[1], table[-1]))
    u = a - ca
    return np.clip(u, -w, w) + np.where(u < 0, -1, 1) * np.clip(np.where(z > 0, b - z, z + f), 0, None)


def beside(a, y, z, ca, table):
    """The same from the middle of its outer side, backwards."""
    w, f, b = (prof(y, *p) for p in (table[0], table[1], table[-1]))
    return np.clip(z, -f, b) + np.where(z < 0, -1, 1) * np.clip(w - (a - ca), 0, None)


# hearts: the plate on its belly (its right half, from the middle outwards), the buckle's half, a knee's whole
BELLY_HEART = Art(0, 19.5, """
..5665.
.566666
4567765
4567765
4566655
4566553
455553.
45553..
4553...
453....
43.....
3......
""")
BUCKLE = Art(0, 14.0, """
.4555.
455665
356765
356655
345553
34553.
3453..
343...
33....
2.....
""")
KNEE_HEART = Art(.75, 7.875, """
..444..444..
.4566445664.
356776555663
356765555553
345655555542
.3455555542.
..34555542..
...345542...
....3442....
.....32.....
""")

# ================================================================ legs
LX = 2.25
U = np.abs(A - LX)
LEGS = (((13, 1.95), (10.75, 2.1), (8.5, 1.85), (7, 1.65), (5, 1.8), (3.5, 1.65), (2, 1.5)),        # half as wide as it is at each
        ((13, 2.0), (10.5, 2.4), (8.5, 2.15), (7, 1.75), (5.5, 1.7), (3, 1.5)),                    # height, how far it goes to the
        ((13, 2.35), (11.5, 2.4), (8.5, 1.95), (7, 1.65), (5, 2.15), (4.2, 2.05), (3, 1.6)))       # front, to the back
lw, lf, lb = (prof(Y, *p) for p in LEGS)
S.fill(tube(LX, 0, lw, lf, lb, 5) & (Y > 1.5) & (Y < 13.25), LEG, PINK, 1)
# the pale leaves: down the inner side of the thigh before, down its outer side, and either side of the shin; each a rim, a
# block higher inside it


def leaf(x, y, *spine):
    """How far inside a leaf each place is, 1 along its middle, 0 at its edge: its middle and half its breadth at heights."""
    mid, half = prof(y, *((h, m) for h, m, _ in spine)), prof(y, *((h, w) for h, _, w in spine))
    lo, hi = min(p[0] for p in spine), max(p[0] for p in spine)
    return np.where((y > lo) & (y < hi), 1 - np.abs(x - mid) / np.maximum(half, 1e-6), -1)


# (which way round the limb it is measured, which of its sides lies towards the limb's front middle, its spine)
LEAVES = ((before, 1, ((12.75, -.9, .9), (11.0, -.8, 1.3), (9.25, -.55, 1.0), (7.5, -.1, .1))),
          (beside, -1, ((12.5, -1.0, 1.5), (10.75, -1.0, 2.2), (9.0, -.9, 1.7), (7.5, -.6, .1))),
          (before, 1, ((6.0, -2.0, .4), (5.0, -1.95, 1.0), (4.0, -1.95, .8), (3.0, -1.9, .1))),
          (beside, -1, ((6.0, -.8, 1.3), (5.0, -.8, 1.75), (4.0, -.7, 1.5), (3.0, -.5, .1))))


def plates(ca, shells, leaves, table, part, piece, where):
    for way, _, sp in leaves:
        inside = leaf(way(A, Y, Z, ca, table), Y, *sp)
        wide = prof(Y, *((h, w) for h, _, w in sp))
        on = (inside > 0) & where & ((Z < 1.5) | (way is beside)) & (S.part == 0)
        S.fill(shells[0] & on, part, PALE, piece)
        S.fill(shells[1] & on & (inside * wide > .3), part, PALE, piece + 1)


plates(LX, [tube(LX, 0, lw + d, lf + d, lb + d, 5) for d in (.25, .5)], LEAVES, LEGS, LEG, 2, (Y > 2.5) & (Y < 13.0))
# the knee: an olive cloth wound round it, and the big steel heart before it
S.fill(tube(LX, 0, lw + .3, lf + .3, lb + .3, 5) & (Y > 5.75) & (Y < 7.25), GARTER, BAND, 11)
S.fill((KNEE_HEART.at(A, Y) >= 0) & (Z < -1.5) & (Z > -2.0 - STEP * KNEE_HEART.height(A, Y, 3)), KNEE, STEEL, 12)
# the leg ends in a plain block as broad as it, no shoe; a thick cuff over it, a spike on its outer side
S.fill(S.box(LX - 2, LX + 2, 0, 2.75, -2.0, 2.0) & ~((U > 1.75) & (np.abs(Z) > 1.75)), FOOT, PALE, 13)
S.fill((S.part == FOOT) & (Y < .25), FOOT, PALE, 14)
S.fill(tube(LX, 0, 2.25, 2.35, 2.35, 6) & (Y > 2.25) & (Y < 3.5) & (A > .125), FOOT, PALE, 15)
for n, r in enumerate((.625, .375, .125)):
    S.fill((A > 4.25 + n * .5) & (A < 4.75 + n * .5) & (np.abs(Z - .125) < r) & (np.abs(Y - 2.875) < r), FOOT, STEEL, 16)

# ================================================================ torso
TRUNK = (((11.5, 3.9), (13, 3.5), (15, 3.25), (16.5, 3.5), (18, 4.2), (19.5, 4.8), (21, 5.1), (22.5, 5.1), (23.5, 4.3)),
         ((11.5, 2.0), (14, 1.8), (16, 1.85), (18, 2.2), (19.5, 2.6), (21, 2.75), (22.5, 2.5), (23.5, 1.9)),
         ((11.5, 2.2), (13, 2.0), (15, 1.75), (16.5, 1.9), (18, 2.35), (19.5, 2.8), (21, 3.0), (22.5, 2.8), (23.5, 2.2)))
tw, tf, tb = (prof(Y, *p) for p in TRUNK)
S.fill(tube(0, 0, tw, tf, tb, 4.5) & (Y > 11.25) & (Y < 23.5), BODY, PINK, 21)
# the slope from its neck to its shoulders
S.fill((Y > 23.25) & (Y < line(A, (1.75, 25.0), (3.0, 24.25), (4.5, 23.5))) & (A < 4.5) & (Z > -1.5) & (Z < 2.0), BODY, PINK, 21, over=False)
S.clear((S.part == BODY) & (A < .25) & (Z > tb - .3) & (Y > 14) & (Y < 21.5))
# the chest's two big plates: a rim, and the plate rounded up out of it
CHEST = (2.55, 20.95, 2.3, 1.95)
pec = 1 - np.abs((A - CHEST[0]) / CHEST[2]) ** 3.2 - np.abs((Y - CHEST[1]) / CHEST[3]) ** 3.2
for least, d in ((0, .25), (.35, .5), (.72, .75)):
    S.fill((pec > least) & (Z < -1.0) & (Z > -tf - d) & (A < 5.0), BODY, PALE, 22)
# the small plates under them, over its lower ribs
RIB = ((2.0, 18.75), (4.6, 19.25), (4.6, 18.25), (3.1, 16.6), (2.6, 16.75), (2.0, 17.75))
rib = poly(A, Y, RIB) & (Z < 0)
for d, k in ((.25, 0), (.5, 1)):
    S.fill((rib if k == 0 else rib & poly(A, Y + .3, RIB) & poly(A, Y - .3, RIB) & poly(A + .3, Y, RIB) & poly(A - .3, Y, RIB))
           & tube(0, 0, tw + d, tf + d, tb, 4.5) & (S.part == 0), BODY, PALE, 23 + k)
# the muscles of its belly, and the heart over them
for n, (y0, y1, w) in enumerate(((16.0, 17.0, 1.9), (14.75, 15.75, 1.75), (13.5, 14.5, 1.5))):
    S.fill((A > .125) & (A < w) & (Y > y0) & (Y < y1) & (Z < 0) & (Z > -tf - .25) & ~((A > w - .25) & ((Y < y0 + .25) | (Y > y1 - .25))), BODY, PINK, 21, over=False)
S.fill((BELLY_HEART.at(A, Y) >= 0) & (Z < -1.0) & (Z > -2.25 - STEP * BELLY_HEART.height(A, Y, 3)), BODY, PALE, 25)
# behind: a plate on either shoulder blade, and one either side of the small of its back
BLADE = (2.6, 20.6, 2.1, 2.1)
blade = 1 - np.abs((A - BLADE[0]) / BLADE[2]) ** 2.8 - np.abs((Y - BLADE[1]) / BLADE[3]) ** 2.8
for least, d in ((0, .25), (.35, .5)):
    S.fill((blade > least) & (Z > 1.0) & (Z < tb + d) & (A < 5.0), BODY, PALE, 26)
# the collar: a thick ring round the foot of its neck, down to a point before
COLLAR = ((0, 21.75), (.25, 21.75), (2.5, 23.25), (3.5, 23.5))
cl = np.where(Z < 0, line(A, *COLLAR), 23.25)
S.fill(tube(0, .1, 3.35, 3.1, 3.0, 4) & ~tube(0, .1, 2.6, 2.35, 2.35, 4) & (Y > cl) & (Y < cl + .75), BODY, PALE, 27)
S.fill((A < .75) & (Y > cl) & (Y < cl + .75) & (Z < -2.0) & (Z > -3.0), BODY, PALE, 27)

# ================================================================ the belt, its buckle, and what hangs from it
bl = np.where(Z < 0, line(A, (0, 12.4), (3.5, 13.25)), 13.25)
S.fill(tube(0, 0, 4.1, 2.4, 2.6, 5) & (Y > bl) & (Y < bl + .75), BELT, PALE, 31)
COD = ((9.0, .1), (9.75, .6), (10.75, 1.0), (12.25, 1.0))
cod = prof(Y, *COD) - A
for least, z1 in ((0, -2.75), (.3, -3.0)):
    S.fill((cod > least) & (Y > 9.0 + least) & (Y < 12.5) & (Z < -1.0) & (Z > z1), BELT, PALE, 32 + (least > 0))
S.fill((BUCKLE.at(A, Y) >= 0) & (Z < -2.0) & (Z > -2.5 - STEP * BUCKLE.height(A, Y, 3)), BELT, STEEL, 34)
POD = (11.75, .1, 1.75, 1.4)         # the ovals on its hips: their middle (y, z), how far they reach (y, z)
pod = np.hypot((Y - POD[0]) / POD[2], (Z - POD[1]) / POD[3])
for r, a1 in ((1.0, 4.75), (.82, 5.0), (.5, 5.25)):
    S.fill((pod < r) & (A > 3.0) & (A < a1), BELT, PALE, 35)

# ================================================================ arms
AX = 7.0
V = np.abs(A - AX)
ARMS = (((23.5, 1.3), (22.0, 1.75), (20.5, 2.0), (18.5, 1.7), (17.5, 1.6), (16.5, 1.85), (15.5, 1.75), (14.5, 1.5)),
        ((23.5, 1.4), (22.0, 1.9), (20.5, 2.15), (18.5, 1.8), (17.5, 1.7), (16.5, 1.95), (15.5, 1.8), (14.5, 1.6)))
aw, af = (prof(Y, *p) for p in ARMS)
S.fill(tube(AX, 0, aw, af, af, 4.5) & (Y > 13.75) & (Y < 23.75), ARM, PINK, 40)
EDGE = ((4.0, 22.75), (5.25, 22.25), (7.0, 21.5), (8.5, 20.75), (9.5, 20.0))          # the lower edge of the shoulder pads
pl = line(A, *EDGE)
ARM_LEAVES = ((before, 1, ((22.0, -.6, 1.3), (20.4, -.75, 1.5), (19.25, -.6, 1.05), (18.5, -.3, .1))),
              (beside, -1, ((21.5, -.1, 1.7), (20.25, -.1, 1.7), (19.25, -.1, 1.35), (18.5, -.1, .5))),
              (beside, -1, ((17.75, -.6, .9), (16.75, -.8, 2.2), (15.75, -.6, 1.9), (15.0, -.4, 1.1))),
              (before, 1, ((17.5, -2.4, .4), (16.5, -2.4, 1.0), (15.75, -2.4, .7), (15.0, -2.4, .1))))
plates(AX, [tube(AX, 0, aw + d, af + d, af + d, 4.5) for d in (.25, .5)], ARM_LEAVES, ARMS, ARM, 41, (Y > 14.5) & (Y < pl))
# the elbow: an olive cloth wound round it, a steel disc outside
S.fill(tube(AX, 0, 1.95, 2.1, 2.1, 5) & (Y > 17.5) & (Y < 18.75), WRAP, BAND, 43)
for r, a1 in ((1.2, AX + 2.25), (.85, AX + 2.5)):
    S.fill(disc(Z, Y - 18.0, r, 2.3) & (A > AX + 1.0) & (A < a1), ELBOW, STEEL, 44)
# the bracelet, in links; the fist: a plain block as broad as the arm, no fingers: pink above, pale below, four steel studs on
# its knuckles and a pale bar running up from each
CUFF = S.add(Part('cuff', carried('right_forearm'), 'arm'))
S.fill(tube(AX, 0, 2.1, 2.35, 2.35, 6) & (Y > 14.25) & (Y < 15.25), CUFF, PALE, 45)
S.fill(S.box(AX - 2, AX + 2, 12.0, 14.5, -2.25, 2.25) & ~((V > 1.75) & (np.abs(Z) > 2.0)), HAND, PINK, 51)
S.fill((S.part == HAND) & (Y < 12.75), HAND, PALE, 52)
for n in range(4):
    z0 = -1.75 + 1.0 * n
    S.fill(S.box(AX + 1.75, AX + 2.25, 12.25, 12.75, z0, z0 + .5), HAND, STEEL, 53)

# ================================================================ the shoulder pads
# a pale cap over either shoulder, its lower edge slanting down outwards to a point, a thick rolled rim along it; two spikes
PAD_LINE = ((4.0, 22.75), (4.0, 23.5), (4.5, 24.0), (5.25, 24.25), (7.5, 24.25), (8.25, 24.0), (8.75, 23.5), (9.0, 22.75), (9.25, 21.5), (9.25, 19.0), (4.0, 19.0))
TOP = ((3.75, -2.0), (4.25, -2.5), (5.0, -2.75), (8.25, -2.75), (8.75, -2.5), (9.25, -1.75), (9.25, 1.75), (8.75, 2.5), (8.25, 2.75), (5.0, 2.75), (4.25, 2.5), (3.75, 2.0))
cap = hull(front=PAD_LINE, side=even((1.5, 24.25), (2.25, 24.0), (2.5, 23.5), (2.75, 22.75), (2.75, 19.0)), top=TOP)
S.fill(cap & (Y > pl), PAD, PALE, 61, over=False)
rim = hull(front=((3.75, 23.5), (9.5, 23.5), (9.5, 19.0), (3.75, 19.0)), top=[(a + (.25 if a > 7 else 0), z * 1.1) for a, z in TOP])
S.fill(rim & (Y > pl - .25) & (Y < pl + .5) & ~(tube(AX, 0, aw, af, af, 4.5)), PAD, PALE, 62)
SPIKES = ((6.125, -.875, 24.25), (7.875, 1.125, 24.0))          # where each stands
TIERS = ((.875, 2), (.625, 3), (.375, 3), (.125, 2))                     # half as broad as each step of it is, how many blocks high
for ca, cz, y0 in SPIKES:
    for r, n in TIERS:
        S.fill((np.abs(A - ca) < r) & (np.abs(Z - cz) < r) & (Y > y0) & (Y < y0 + n * STEP), PAD, STEEL, 63)
        y0 += n * STEP

# ================================================================ neck and head
S.fill(tube(0, .1, 2.0, 1.8, 2.0, 5) & (Y > 22.5) & (Y < 25.5), NECK, PINK, 71, over=False)
# the head: a square block, as King Crimson's is (the user, on Star Platinum's: "얼굴도 킹크림슨처럼 네모여야하지 않을까"),
# small on its shoulders; the helmet round it, its cheeks down to the chin, nothing standing on it ("저 대가리 위에 저거 뭐
# 얹히지 말라고")
SIDE_A, FACE_Z, CHIN, CROWN = 3.5, -3.25, 24.25, 31.5
S.fill(S.box(0, 3.25, CHIN, 28.0, FACE_Z, 3.0), HEAD, PINK, 84)
rimline = line(Z, (-1.25, CHIN), (.5, 26.0))
corner = (A > SIDE_A - .25) & (Z > 3.25)
S.fill(S.box(0, SIDE_A, CHIN, CROWN, -3.5, 3.5) & ~corner & ((Y > rimline) & ((A > 3.25) | (Z > 3.0) | (Y > 27.75))), HEAD, PALE, 81)
# the face, a letter a block: its right half, from the middle outwards, rows down from the top (CROWN). Per row: what each
# block is, how far it stands out of the face (blocks), its tone
#   P the plate its brow ends in, H the helmet, C its cheeks  K the dark round the eyes, E an eye  G the steel under them
#   S the face  T the heart on its chin
#   tones: 0..7 of its colours; the eyes: w white, b B blue, bright and deep, k ink
FACE_ART = """
PPPPPPPPPPPPPP 33333333333332 77777777777776
PPPPPPPPPPPPPP 33333333333332 66666666666665
PPPPPPPPPPPPPP 33333333333332 66666666666677
PPPPPPPPPPPPHH 33333333333322 66666666667722
PPPPPPPPPPHHHH 33333333332222 66666666772244
PPPPPPPPHHHHHH 33333333222222 66666677224444
PPPPPPHHHHHHHH 33333322222222 66667722744444
PPPPHHHHHHHHHH 33332222222222 66772255744444
PPHHHHHHHHHHHH 33222222222222 77225557444444
HHHHHHHHHHHHHH 22222222222222 22555557444444
HHHHHHHHHHHHHH 32222222222222 65555574444444
HHHHHHHHHHHHHH 32222222222222 65555574444444
HHHHHHHHHHHHHH 33333333333332 66666666655554
HHHHHHHKKKCCCC 33333330003332 5555555kkk2555
HHHHKEEEKKCCCC 33330000003332 4444kBBwkk2555
GKKKEEEEKKCCCC 10000000003332 2kkkwbbwkk2575
GKKKKEEKGGCCCC 10000000113332 3kkkkwwk442575
GKKGGGGGGCCCCC 10011111133332 2kk55665324575
GGGGGGGGCCCCCC 22111111333332 34555443245755
GGGGGSSCCCCCCC 22111003333332 24443332557555
SSSSSSCCCCCCCC 00000033333332 33434325557555
SSSSSSCCCCCCCC 00000033333332 55554325557555
SSSSSSCCCCCCCC 00000033333332 11144325557555
SSSSSSCCCCCCCC 00000033333332 55524325557555
STTSSSCCCCCCCC 01100033333332 36644325557555
TTTSSSCCCCCCCC 22100033333332 67544325555554
TTTSSSCCCCCCCC 22100033333332 65343325555544
TTSSSSCCCCCCCC 11000033333332 53333325554444
TSSSSSCCCCCCCC 10000033333332 33333323333333
"""
rows = [r.split() for r in FACE_ART.strip().split('\n')]
assert all(len(x) == 14 for r in rows for x in r) and len(rows) == round((CROWN - CHIN) / STEP)
IS = {'P': (PALE, 82), 'H': (PALE, 81), 'C': (PALE, 83), 'K': (DARK, 85), 'E': (DARK, 86), 'G': (STEEL, 87), 'S': (PINK, 84), 'T': (PALE, 88)}
S.clear((S.part == HEAD) & (Z < -3.25))
for r, (reg, rel, _) in enumerate(rows):
    y1 = CROWN - r * STEP
    for c, (g, h) in enumerate(zip(reg, rel)):
        S.fill(S.box(c * STEP, (c + 1) * STEP, y1 - STEP, y1, FACE_Z - int(h) * STEP, -1.75), HEAD, *IS[g])
DRAWN = [r[2] for r in rows]
DRAW = {k: hexes(v)[0] for k, v in dict(k='0d1120', w='f4f8ff', b='5b7cf0', B='2a3a9a').items()}
# the plate its brow ends in goes on round the helmet as a band under its upper edge
band = (S.piece == 81) & (Y > CROWN - .75) & (Z > -3.25)
S.fill(band, HEAD, PALE, 82)
# a four-sided stud on either temple
STUD = (27.75, -.75)                 # (its middle: y, z)
for r, a1 in ((1.0, 3.75), (.75, 4.0), (.5, 4.25), (.25, 4.5)):
    S.fill((np.abs(Y - STUD[0]) < r) & (np.abs(Z - STUD[1]) < r) & (A > 3.25) & (A < a1), HEAD, PALE, 89)

# ================================================================ the hoses
# ribbed hoses from the back of its head: one either side that arches out over its shoulder, one down to its back


class Pipe:
    """A hose round a smooth line through its points (a, y, z)."""

    def __init__(self, r, *pts):
        self.r = r
        p = np.array(pts, float)
        # (Catmull-Rom through the points)
        q = np.concatenate([[2 * p[0] - p[1]], p, [2 * p[-1] - p[-2]]])
        t = np.linspace(0, 1, 24, endpoint=False)[:, None]
        self.line = np.concatenate([.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t ** 2 + (3 * b - a - 3 * c + d) * t ** 3)
                                    for a, b, c, d in zip(q, q[1:], q[2:], q[3:])] + [p[-1:]])
        self.along = np.concatenate([[0], np.cumsum(np.linalg.norm(np.diff(self.line, axis=0), axis=1))])

    def at(self, a, y, z):
        """How far each place is from its middle, how far along it, and which way out of it it lies (up, and to the front or back)."""
        p = np.stack([a, y, z], -1)
        d = np.linalg.norm(p[..., None, :] - self.line, axis=-1)
        i = d.argmin(-1)
        return d.min(-1), self.along[i], (p - self.line[i])


ARCH = Pipe(.55, (2.3, 25.5, 3.0), (3.2, 26.5, 4.3), (4.6, 26.6, 4.7), (5.7, 25.3, 4.3), (5.7, 23.8, 3.4), (5.0, 22.7, 2.4))
DROP = Pipe(.55, (1.1, 26.3, 3.2), (1.3, 26.1, 4.5), (1.7, 24.8, 5.2), (2.2, 23.1, 4.9), (2.6, 21.7, 3.9), (2.6, 21.0, 2.8))
ARCH_BEND, DROP_BEND = (2.8, 4.9), (23.0, 25.8)


def arch_weights(p):
    t = smooth(*ARCH_BEND, -p[:, 0])
    return {'head': 1 - t, 'chest': t}


def drop_weights(p):
    t = smooth(*DROP_BEND, p[:, 1])
    return {'head': t, 'chest': 1 - t}


HOSES = ((ARCH, S.add(Part('arch', arch_weights, 'hose', (ARCH_BEND,), axis=0)), 91), (DROP, S.add(Part('drop', drop_weights, 'hose', (DROP_BEND,))), 92))
near = (Y > 20) & (Y < 28) & (Z > 1.5) & (A < 7)
for pipe, part, piece in HOSES:
    on = np.zeros(S.shape, bool)
    on[near] = pipe.at(A[near], Y[near], Z[near])[0] < pipe.r
    S.fill(on, part, HOSE, piece, over=False)

PAINTER = {}        # per piece: its tones, 0 (its ramp's darkest) to 7


def paints(*pieces):
    def put(fn):
        for p in pieces:
            PAINTER[p] = fn
        return fn
    return put


def around(q, ca, table):
    """Where round a limb each face is: a block on for a block along, whichever way its steps go, from the middle of its
    front (of its back, behind) out to its sides (over 0 the outer one); and whether it is behind."""
    return before(q.a, q.y, q.z, ca, table), q.z > 0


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


def armour(x, y, edge, low=0.0):
    """A pale plate as the anime paints it: white along its upper inner edge, blue along its lower one. x, y: where on it each
    face is, -1..1; edge: how far from its middle, 1 at its edge."""
    t = np.full(len(x), 5.0)
    t = np.where((edge > .45) & (edge < .72) & (y - .5 * x > .30), 7.0, t)
    t = np.where((edge > .62) & (y + .35 * x < -.25 + low), 4.0, t)
    t = np.where((edge > .80) & (y + .35 * x < -.05 + low), 2.6, t)
    return t


@paints(21)
def torso(q):
    x, behind = around(q, 0, TRUNK)
    front = muscles(x, q.y, (2.45, 20.8, 2.7, 1.8), (.95, 16.5, 1.0, .75), (.9, 15.25, .95, .75), (.8, 13.9, .9, .8), (3.4, 17.0, 1.3, 1.2),
                    (5.9, 19.6, 1.1, 1.9), (2.9, 15.2, .95, 1.4), (4.9, 16.6, .9, 1.5), (3.0, 13.4, 1.3, 1.3), (5.4, 14.4, 1.3, 1.6))
    back = muscles(x, q.y, (1.2, 21.7, 1.4, 1.8), (3.5, 20.8, 2.0, 1.5), (3.1, 18.0, 2.1, 1.7), (6.0, 19.0, 1.5, 2.2), (.9, 15.9, .95, 2.0), (2.8, 15.2, 1.2, 1.6),
                   (5.0, 15.2, 1.3, 1.8), (2.0, 12.2, 2.3, 1.2))
    t = np.where(behind, back, front)
    t = np.where((q.a < .25) & ~behind & (q.y < 21.8) & (q.y > 13.2), np.minimum(t, 2 + 1.0 * (q.y < 16.5)), t)   # down its middle
    t = np.where((q.y > 22.6) & ~behind, 3.0 + 1.0 * (np.abs(x - .5 - .35 * (q.y - 22.6)) < .25), t)     # the cords at the foot of its neck
    t = np.where(q.top & (q.y > 23.0), 4.0, t)
    return t - .9 * q.under


@paints(1)
def leg(q):
    x, behind = around(q, LX, LEGS)
    front = muscles(x, q.y, (.75, 9.9, 1.5, 2.6), (-1.2, 8.6, 1.0, 1.4), (3.2, 9.6, 1.5, 2.6), (.2, 4.6, 1.2, 1.6), (2.8, 4.9, 1.3, 1.6))
    back = muscles(x, q.y, (0, 12.1, 2.6, 1.5), (-1.0, 9.2, 1.2, 2.1), (1.0, 9.2, 1.2, 2.1), (3.2, 9.6, 1.4, 2.6), (-.85, 5.0, 1.1, 1.5), (.85, 5.0, 1.1, 1.5), (3.0, 5.0, 1.2, 1.6))
    t = np.where(behind, back, front)
    t = np.where(np.abs(q.a - LX) > prof(q.y, *LEGS[0]) - .5, np.maximum(t, 3.0), t)        # no odd dark block at its corners
    return np.where(x < -2.4, np.minimum(t - 1, 3), t) - .9 * q.under


@paints(40)
def arm_(q):
    x, behind = around(q, AX, ARMS)
    front = muscles(x, q.y, (.3, 19.7, 1.9, 1.4), (3.5, 19.9, 1.9, 1.6), (0, 16.7, 2.7, 1.3), (3.7, 16.7, 1.9, 1.3))
    back = muscles(x, q.y, (-.1, 19.9, 1.6, 1.7), (3.0, 19.8, 1.9, 1.6), (0, 16.7, 2.7, 1.3), (3.7, 16.7, 1.9, 1.3))
    t = np.where(behind, back, front)
    t = np.where(np.abs(q.a - AX) > prof(q.y, *ARMS[0]) - .5, np.maximum(t, 3.0), t)
    return np.where(x < -2.6, np.minimum(t - 1, 3), t) - .9 * q.under


def leaves(q, ca, table, spines):
    t = np.full(len(q.a), 3.0)
    for way, front, sp in spines:
        mid, half = prof(q.y, *((h, m) for h, m, _ in sp)), prof(q.y, *((h, w) for h, _, w in sp))
        u = (way(q.a, q.y, q.z, ca, table) - mid) / np.maximum(half, .1)
        lo, hi = min(p[0] for p in sp), max(p[0] for p in sp)
        on = (np.abs(u) <= 1.3) & (q.y > lo) & (q.y < hi)
        # its edge towards the middle of the limb is blue, a white streak down its other half
        v = u * front
        a = np.where((1 - v) * half < .32, 3.0, np.where((v < -.1) & (v > -.45) & (q.y > lo + .22 * (hi - lo)), 7.0, 5.0))
        a = np.where((1 + v) * half < .32, 4.4, a)
        a = np.where((q.y < lo + .16 * (hi - lo)) & (v > -.5), np.minimum(a, 4.0), a)
        t = np.where(on, a, t)
    return t


@paints(2, 3)
def leg_leaves(q):
    return leaves(q, LX, LEGS, LEAVES) + .4 * q.top - 1.6 * q.under


@paints(41, 42)
def arm_leaves(q):
    return leaves(q, AX, ARMS, ARM_LEAVES) + .4 * q.top - 1.6 * q.under


def wound_(q):
    # olive cloth wound round a limb: creases that slant round it
    low_ = q.y < 9
    x, behind = around(q, np.where(low_, LX, AX), LEGS if low_.all() else ARMS)
    n = np.floor((q.y - np.where(low_, 5.75, 17.5)) / STEP + .01) + np.floor((np.abs(x) + 1.5) / STEP / 5) * np.where(behind, -1, 1)
    t = np.array((1.8, 3.0, 4.2))[(n % 3).astype(int)]
    return t + .5 * q.top - 1.0 * q.under - .5 * (q.d == IN)


paints(11, 43)(wound_)


def drawn(art, u, y, q, out):
    t = art.at(u, y)
    t = np.where(t < 0, 2.0, t)
    return np.where(out, t, np.clip(t - 1.4, .6, 3.4)) + .6 * q.top - .8 * q.under


@paints(12)
def knee_heart(q):
    return drawn(KNEE_HEART, q.a, q.y, q, q.d == FRONT)


@paints(34)
def buckle(q):
    return drawn(BUCKLE, q.a, q.y, q, q.d == FRONT)


@paints(25)
def belly_heart(q):
    return drawn(BELLY_HEART, q.a, q.y, q, q.d == FRONT)


@paints(13, 51, 52)
def block(q):
    # the plain blocks the limbs end in: light on their middle, their lower part's border running up to the corners, the
    # shade of what is over them along the top
    hand = q.y > 8
    foot = np.where(hand, 12.0, 0)
    x = np.abs(np.where(q.flank, q.z, q.a - np.where(hand, AX, LX)))
    y = q.y - foot
    t = np.where(y > .5 + .55 * x, 5.0, 4.0) + 1.0 * ((y > .9 + .5 * x) & (x < 1.1))
    t = np.where(y > 2.25, 3.0, t)
    t = np.where(q.piece == 52, np.where(y > .5, 3.4, 5.0), t)
    # the pale bars on the back of its hand, one up from each knuckle
    bar = (q.piece == 51) & (q.d == OUT) & (y > .9) & (y < 2.0) & (np.floor((q.z + 1.75) / STEP + .01) % 4 == 0) & (np.abs(q.z) < 2)
    t = np.where(bar, 7.0, t)
    end = 5.0 - 1.0 * ((x > 1.7) | (np.abs(q.z) > 1.95)) + 1.0 * ((x < .9) & (np.abs(q.z) < 1.1))
    t = np.where(q.under & hand, end, np.where(q.under, 2.6, t))
    return t - .9 * (hand & (q.d == IN)) - .5 * (q.d == BACK)


@paints(14)
def sole(q):
    # (its legs flung out behind it, its user looks at the soles: a paler field in a blue border, as the ends of its hands)
    x, z = np.abs(q.a - LX), np.abs(q.z)
    return np.where(q.under, 3.3 - .8 * ((x > 1.7) | (z > 1.7)) + .9 * ((x < .9) & (z < .9)), 2.4)


@paints(15)
def cuff(q):
    y = q.y - 2.25
    x = np.abs(np.where(q.flank, q.z, q.a - LX))
    t = np.where(y < .25, 2.4, np.where(y < .5, 4.0, 5.0)) + 2.0 * ((np.abs(x - .8) < .3) & (y > .5))
    return np.where(q.top, 6.0, t) - 1.0 * q.under - .8 * (q.d == IN)


@paints(63)
def spike(q):
    # a cone as the anime paints it: light on the side of it towards its neck, dark on the other, whatever way its steps face
    outer = q.a > 7.0
    da, dz = q.a - np.where(outer, SPIKES[1][0], SPIKES[0][0]), q.z - np.where(outer, SPIKES[1][1], SPIKES[0][1])
    side = np.where(np.abs(dz) >= np.abs(da), np.where(dz < 0, np.where(da < .2, 5.6, 3.0), np.where(da < .2, 3.8, 2.4)), np.where(da < 0, 5.0, 3.4))
    return side - 1.4 * q.under


@paints(16)
def ankle_spike(q):
    return facets(q.z - .125, q.y - 2.875, (5.8, 2.2, 4.6, 3.2)) - .4 * (q.d == OUT) * (q.a < 5)


def facets(z, y, tones):
    """A four-sided point seen end on: its upper, lower, foremost and hindmost side's tone."""
    up, low_, fore, hind = tones
    return np.where(np.abs(y) >= np.abs(z) - 1e-6, np.where(y >= 0, up, low_), np.where(z < 0, fore, hind))


@paints(22)
def chest(q):
    x, y = (q.a - CHEST[0]) / CHEST[2], (q.y - CHEST[1]) / CHEST[3]
    edge = (np.abs(x) ** 3.2 + np.abs(y) ** 3.2) ** (1 / 3.2)
    return armour(x, y, edge) + .6 * q.top - 1.6 * q.under - .6 * q.flank


@paints(26)
def blade_(q):
    x, y = (q.a - BLADE[0]) / BLADE[2], (q.y - BLADE[1]) / BLADE[3]
    edge = (np.abs(x) ** 2.8 + np.abs(y) ** 2.8) ** (1 / 2.8)
    return armour(x, y, edge) + .6 * q.top - 1.6 * q.under - .6 * q.flank


@paints(23, 24)
def ribs(q):
    t = np.where(q.piece == 24, 5.0 + 1.6 * (q.y > 18.0 + .3 * (q.a - 2.5)), 3.0)
    return t + .6 * q.top - 1.4 * q.under


@paints(27)
def collar(q):
    c = np.where(q.z < 0, line(q.a, *COLLAR), 23.25)
    y = q.y - c
    return np.where(y < .25, 3.0, np.where(y < .5, 5.0, 6.4)) + .4 * q.top - 1.4 * q.under - .8 * (q.d == IN)


@paints(31)
def belt(q):
    y = q.y - np.where(q.z < 0, line(q.a, (0, 12.4), (3.5, 13.25)), 13.25)
    x = np.abs(np.where(q.flank, q.z, q.a))
    return np.where(y < .25, 3.0, np.where(y < .5, 5.0, 6.0)) + 1.0 * (np.abs(x - 2.6) < .3) + .4 * q.top - 1.5 * q.under


@paints(32, 33)
def codpiece(q):
    w = prof(q.y, *COD)
    u = q.a / np.maximum(w, .1)
    t = np.where(q.piece == 33, np.where((u > .15) & (u < .5) & (q.y > 10.2), 7.0, 5.0), 3.0)
    return t - 1.0 * q.under - .6 * q.flank


@paints(35)
def pod_(q):
    y, z = (q.y - POD[0]) / POD[2], (q.z - POD[1]) / POD[3]
    r = np.hypot(y, z)
    return armour(z, y, r, .1) + .4 * q.top - 1.4 * q.under - .6 * (q.d != OUT)


@paints(44)
def elbow_disc(q):
    x, h = q.z / 1.2, (q.y - 18.0) / 1.2
    d = np.hypot(x, h)
    light = .62 * h + .6 * np.sqrt(np.clip(1 - d * d, 0, 1)) - .1 * np.abs(x)
    return np.where(d > .74, 2.4 + 1.0 * (h > .1), 3.2 + steps(light, .05, .38, .66)) - 1.4 * (q.d != OUT) + 1.0 * q.top


@paints(45)
def bracelet(q):
    # links: a dark gap every third block
    n = np.floor((np.where(q.flank, q.z, q.a - AX) + 6.0) / STEP + .01) % 3
    y = q.y - 14.25
    t = np.where(n == 0, 2.0, np.where(y < .25, 4.0, np.where(y > .75, 6.6, 5.4)))
    return np.where(q.top, 5.0, t) - 1.4 * q.under - .8 * (q.d == IN)


@paints(53)
def studs(q):
    z = (q.z + 1.75) % 1.0
    return np.where(q.d == OUT, 4.0 + 2.6 * ((z < .25) & (q.y > 12.5)), 3.0 + 1.0 * q.top - 1.0 * q.under)


@paints(61)
def pad(q):
    face_on = (q.d == FRONT) | (q.d == BACK)
    u = np.where(face_on, q.a - 6.5, q.z)
    x = q.y - .45 * u
    t = 4 + steps(x, 21.6, 23.0) + 1.0 * (np.abs(x - 23.4) < .35)
    t = np.where(q.top, 6.0 - 1.0 * (q.a < 5.0), t)
    return np.where(q.under, 1.6, t) - .8 * (q.d == IN)


@paints(62)
def pad_rim(q):
    y = q.y - line(q.a, *EDGE)
    return np.where(y < 0, 2.0, np.where(y < .25, 2.6, 3.4)) + 1.2 * q.top - .8 * q.under


@paints(71)
def throat(q):
    x = np.abs(q.a)
    front = np.where(np.abs(x - .6 - .15 * (q.y - 23)) < .22, 5.0, np.where(x < .6, 3.0, 3.6))
    return np.where(q.d == FRONT, front, 3.4) - 1.0 * (q.y > 24.0)


@paints(81, 83)
def helm(q):
    # its sides and back: lit along a slant, blue along its lower edge
    side, back = q.d == OUT, q.d == BACK
    low = np.where(back, 26.0, line(q.z, (-1.25, CHIN), (.5, 26.0)))
    y = q.y - low
    t = np.where(side, 5.0 + 2.0 * (np.abs(q.y - 28.9 - .9 * (q.z + .5)) < .45) * (q.y < 30.4) * (q.y > 28.9), np.where(q.a < line(q.y, (26.5, 1.0), (30.5, 2.25)), 5.0, 4.0) + 2.0 * (np.abs(q.a - line(q.y, (26.5, 1.0), (30.5, 2.25)) + .1) < .13) * (q.y > 27.0))
    t = np.where((y < .5) & (side | back), 3.4, t)
    t = np.where((y < .25) & (side | back), 2.4, t)
    t = np.where((side | back) & (q.y > CROWN - 1.0), 3.6, t)              # under the band
    t = np.where((q.piece == 83) & (q.d == IN), 2.0, t)
    return np.where(q.under, 1.4, np.where(q.top, 5.0, t))


@paints(82)
def crown(q):
    t = np.where(q.top, 6.0 - 1.0 * ((q.a > 3.0) | (np.abs(q.z + .125) > 3.2)), np.where(q.y > CROWN - .25, 6.6, 5.4))
    return np.where(q.under, 1.4, t - .6 * (q.d == BACK))


@paints(84)
def visage(q):
    # shaded under the line of the jaw, and under the helmet's edge
    jaw = line(q.z, (-3.25, 24.75), (-1.0, 24.75), (1.5, 25.25))
    t = np.where(q.y > jaw, 3.6, 2.8) - .8 * (q.y > line(q.z, (-1.25, CHIN), (.5, 26.0)) - .3)
    return np.where(q.d == FRONT, 5.0, t) - 1.4 * q.under


@paints(85, 86)
def ink(q):
    return .6 + 0 * q.a


@paints(87)
def visor(q):
    return 3.6 + 1.6 * q.top - 1.6 * q.under


@paints(88)
def chin_heart(q):
    return 3.4 + 1.6 * q.top - 1.0 * q.under


@paints(89)
def stud(q):
    return np.where(q.a < 3.76, 3.4, facets(q.z - STUD[1], q.y - STUD[0], (7.0, 2.4, 6.0, 3.2)))


@paints(91, 92)
def hose(q):
    out = np.zeros(len(q.a))
    for pipe, _, piece in HOSES:
        on = q.piece == piece
        if on.any():
            _, along, off = pipe.at(q.a[on], q.y[on], q.z[on])
            # ribs, a dark groove between them; lit from above and behind
            rib = np.floor(along / STEP / 1.6) % 2
            light = off[:, 1] / pipe.r * .9 + np.abs(off[:, 2]) / pipe.r * .35
            out[on] = np.where(rib == 0, 1.6, 3.4 + steps(light, .1, .55)) - .4 * (rib == 0) * (light < 0)
    return out + .5 * q.top - .6 * q.under


def paint(f):
    kind = f.piece * 100 + f.part
    ends = ((f.beside >= 0) & (kind[f.beside] != kind[:, None])).any(1)
    deep = f.spread(ends, 8, kind)
    v = np.full(len(f), .5)
    for piece in np.unique(f.piece):
        sel = np.flatnonzero(f.piece == piece)
        look = Look(f, sel, deep)
        look.piece = f.piece[sel]
        v[sel] = np.broadcast_to(PAINTER[piece](look), len(sel)) / 7
    v = v - .55 * np.clip(1 - f.ao - .12, 0, 1)                   # the corners the light does not reach
    # what faces down and lies hidden as it stands is seen as it bends (the steps of its back, between its thighs, its nape,
    # under its shoulder pads): shade, no black hole
    v = np.where(f.d == DOWN, np.maximum(v, np.select([f.mat == PINK, f.mat == PALE], [4.0 / 7, 3.0 / 7], 0.0)), v)
    most = np.array([0] + [len(RAMP[m]) - 1 for m in sorted(RAMP)])[f.mat]
    level = np.clip(np.round(v * most), 0, most).astype(int)
    level = calm(f, level, (f.mat == PINK) & (f.part != HEAD))    # its muscles' lines, whole or none
    out = np.zeros((len(f), 3))
    for m, ramp in RAMP.items():
        sel = f.mat == m
        out[sel] = ramp[level[sel]] * EXPOSURE
    # the drawn face, on the foremost block of each place of it
    head = np.flatnonzero((f.part == HEAD) & (f.d == FRONT) & (f.z < -2.5))
    top_ = {}
    for n in head[np.argsort(-f.k[head])]:
        top_[(int(f.i[n]), int(f.j[n]))] = n
    for r, row in enumerate(DRAWN):
        for c, g in enumerate(row):
            n = top_.get((c, int(round(CROWN / STEP)) - 1 - r))
            if n is not None and f.piece[n] in range(81, 89):
                out[n] = (DRAW[g] if g in DRAW else RAMP[int(f.mat[n])][int(g)]) * EXPOSURE
    # the pale bars on the back of its hand
    bars = np.flatnonzero((f.piece == 51) & (f.d == OUT) & (f.y > 12.9) & (f.y < 14.0) & (np.floor((f.z + 1.75) / STEP + .01) % 4 == 0) & (np.abs(f.z) < 2))
    out[bars] = RAMP[PALE][5] * EXPOSURE
    return np.round(out).astype(np.uint8)


SKELETON = [
    ('root', None, (0, 0, 0)), ('hips', 'root', (0, 13, 0)), ('torso', 'hips', (0, 15.6, 0)), ('chest', 'torso', (0, 19, 0)),
    ('neck', 'chest', (0, 24, 0)), ('head', 'neck', (0, 24.2, 0)),
    ('right_arm', 'chest', (-AX, 22, 0)), ('right_forearm', 'right_arm', (-AX, 18, 0)), ('right_hand', 'right_forearm', (-AX, 14.5, 0)),
    ('left_arm', 'chest', (AX, 22, 0)), ('left_forearm', 'left_arm', (AX, 18, 0)), ('left_hand', 'left_forearm', (AX, 14.5, 0)),
    ('right_leg', 'hips', (-LX, 12, 0)), ('right_shin', 'right_leg', (-LX, 6, 0)),
    ('left_leg', 'hips', (LX, 12, 0)), ('left_shin', 'left_leg', (LX, 6, 0)),
]

if __name__ == '__main__':
    t = time.time()
    faces = Faces(S)
    print(len(faces), 'faces', round(time.time() - t, 2))
    body = build(S, faces, undersides(faces, paint(faces)), NORMALS, (512, 512))
    print(write(body, SKELETON, ROOT, NAME), round(time.time() - t, 2))
