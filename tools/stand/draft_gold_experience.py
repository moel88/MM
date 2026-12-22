"""A draft of Gold Experience's new body, not in the mod yet (user request after 2.230.1: "골익은 모델링을 전부 고쳐야할듯
기괴한"): made anew from nothing as a golden knight with a grown man's build, few large fields of colour and a calm face with
small eyes in the dark under its brow, as the three stands the user likes have. Once the user has chosen, it takes the place of
tools/stand/sculpt_gold_experience.py and this file goes.

usage: python3 tools/stand/draft_gold_experience.py OUT [option=value ...], then python3 tools/stand/make_gold_experience.py OUT

The colourings shown to the user, the same body in each (bugs=1: a ladybird at each lower corner of its vest, bugs=2: one
alone, a brooch where its collar comes to a point):
  deep gold, burnt copper armour: no option
  the anime's own: gold=1f1a10-4a3d22-857141-bfa966-e2d18d-f3e8b4-fdf8dc-fffef4
                   bronze=2a0d03-57200a-8f3c0e-c2661a-e58f2c-f5b04e-ffd084-ffeabc
                   cloth=1c0608-3a0e12-5e181c-862a2a-a8403a-c25e54-da8a7e-f0b8ae
  dark body, golden armour: swap=2 cloth=12081f-24123d-3b2060-55328a-7048ae-9166cc-b48fe4-d8c2f6
                            hide=0d0718-1c1030-2f1c4c-452b6c-5e3e8c-7c59ab-9f80c8-c6b2e2
"""
import math
import sys
import time
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from sculpt import (BACK, BENDS, DOWN, EXPOSURE, FRONT, IN, NORMALS, OUT, STEP, UP, Faces, Look, Part, Sculpt,  # noqa: E402
                    arm_weights, body_weights, build, calm, carried, even, hexes, leg_weights, line, neck_weights, onto, over, poly,
                    prof, shifted, smooth, steps, undersides, write)

ROOT = Path(sys.argv[1])
OPT = dict(a.split('=') for a in sys.argv[2:])
NAME = 'gold_experience'

# ---------------------------------------------------------------- materials
GOLD, BRONZE, GEM, SILVER, CLOTH, HIDE, DARK = range(1, 8)
RAMP = {
    GOLD: hexes(*OPT.get('gold', '2a0f05-5a2b0a-935411-c78620-ecb23a-fdd660-ffefa2-fffbe6').split('-')),
    BRONZE: hexes(*OPT.get('bronze', '1c0703-3a1006-641f09-91380f-ba5a1a-dc8431-f8b765-ffe6b8').split('-')),
    GEM: hexes('160a2c', '321762', '5429a6', '7a48d6', '9f74f2', 'c3a2ff', 'e2d2ff', 'ffffff'),
    SILVER: hexes('20262e', '47525f', '74818f', 'a2afba', 'c9d3da', 'e4ebef', 'f7fafc', 'ffffff'),
    CLOTH: hexes(*OPT.get('cloth', '170607-2e0d0f-4a1819-6a2725-8a3b35-a95650-c67c74-e2aaa2').split('-')),
    DARK: hexes(*OPT.get('dark', '08060e-120e1b-1e182b-2d253e-403655-584c72-7c6f98-b1a6c8').split('-')),
    HIDE: hexes(*OPT.get('hide', '170a07-2e150d-4a2516-693823-875034-a56c4a-c08c68-dab192').split('-')),
}

# ---------------------------------------------------------------- the blocks
S = Sculpt(52, 136, 60, -7.5)
A, Y, Z = S.a, S.y, S.z
tube, hull = S.tube, S.hull
BODY = S.add(Part('body', body_weights, 'torso', BENDS['body'], True))
NECK = S.add(Part('neck', neck_weights, 'torso', BENDS['neck'], True))
HEAD = S.add(Part('head', carried('head'), 'head', (), True))
EYES = S.add(Part('eyes', carried('eyes'), 'head', (), True, True))        # they shine in the dark
VEST = S.add(Part('vest', body_weights, 'torso', BENDS['body'], True))
BELT = S.add(Part('belt', carried('hips'), 'torso', (), True, sink=.001))
ARM = S.add(Part('arm', arm_weights, 'arm', BENDS['arm']))
PAD = S.add(Part('pad', carried('right_arm'), 'arm', sink=.001))
WING = S.add(Part('wing', carried('right_wing'), 'wing', sink=.001))
ELBOW = S.add(Part('elbow', carried({'right_arm': .5, 'right_forearm': .5}), 'arm', sink=.009))
WRAP = S.add(Part('wrap', arm_weights, 'arm', BENDS['arm']))              # (the cloth wound round an elbow or a knee bends with it)
GUARD = S.add(Part('guard', carried('right_forearm'), 'arm'))
HAND = S.add(Part('hand', carried('right_hand'), 'arm'))
LEG = S.add(Part('leg', leg_weights, 'leg', BENDS['leg']))
KNEE = S.add(Part('knee', carried({'right_leg': .5, 'right_shin': .5}), 'leg', sink=.009))
GARTER = S.add(Part('garter', leg_weights, 'leg', BENDS['leg']))
SHIN = S.add(Part('shin', leg_weights, 'leg', BENDS['leg']))
FOOT = S.add(Part('foot', carried('right_shin'), 'leg'))


def disc(u, v, r, n=2.0):
    return np.abs(u / r) ** n + np.abs(v / r) ** n <= 1


class Art:
    """A drawing, a figure a block: its rows from the top down, each a tone (0..7) or a dot where there is nothing; u0 and
    v1: where its first column and its top row begin."""

    def __init__(self, u0, v1, text):
        rows = text.split()
        self.u0, self.v1 = u0, v1
        self.tone = np.array([[-1 if g == '.' else int(g) for g in r] for r in rows], float)
        self.deep = np.zeros(self.tone.shape, int)
        inside = np.pad(self.tone >= 0, 1)
        while inside.any():
            self.deep += inside[1:-1, 1:-1]
            grown = inside.copy()
            for axis, by in ((0, 1), (0, -1), (1, 1), (1, -1)):
                grown &= np.roll(inside, by, axis)
            inside = grown

    def _cell(self, u, v):
        r, c = np.floor((self.v1 - v) / STEP + .01).astype(int), np.floor((u - self.u0) / STEP + .01).astype(int)
        ok = (r >= 0) & (c >= 0) & (r < self.tone.shape[0]) & (c < self.tone.shape[1])
        return np.where(ok, r, 0), np.where(ok, c, 0), ok

    def at(self, u, v):
        r, c, ok = self._cell(u, v)
        return np.where(ok, self.tone[r, c], -1.0)

    def height(self, u, v, most):
        r, c, ok = self._cell(u, v)
        return np.where(ok, np.minimum(self.deep[r, c], most), 0)


class Plate:
    """A plate of metal: its outline, points one after another round it (convex)."""

    def __init__(self, *pts):
        p = np.array(pts, float)
        q = np.roll(p, -1, 0)
        e = q - p
        way = 1 if (p[:, 0] * q[:, 1] - q[:, 0] * p[:, 1]).sum() > 0 else -1
        self.p, self.n = p, np.stack([-e[:, 1], e[:, 0]], 1) / np.hypot(*e.T)[:, None] * way
        self.lo, self.hi = p[:, 1].min(), p[:, 1].max()

    def at(self, u, v):
        """How far inside each place is (under 0 outside), and which way in the edge nearest to it looks."""
        d = (np.asarray(u)[..., None] - self.p[:, 0]) * self.n[:, 0] + (np.asarray(v)[..., None] - self.p[:, 1]) * self.n[:, 1]
        i = d.argmin(-1)
        return d.min(-1), self.n[i, 0], self.n[i, 1]

    def metal(self, u, v, glint=None):
        """Its light: bright along its upper edge, dark along its lower one, its field in three flat tones, a slanting glint."""
        d, nx, ny = self.at(u, v)
        h = (v - self.lo) / (self.hi - self.lo)
        t = 4.0 + 1.0 * (h > .66) - 1.0 * (h < .30)
        if glint:
            u0, v0, half = glint
            t = np.where((np.abs(u - u0 - .7 * (v - v0)) < half) & (np.abs(v - v0) < .8), 6.0, t)
        rim = d < .26
        t = np.where(rim & (ny < -.3), 6.0, t)
        t = np.where(rim & (ny > .3), 2.0, t)
        return np.where(rim & (np.abs(ny) <= .3), np.where(nx > 0, 5.0, 2.6), t)


# ================================================================ legs
LX = 2.25
U = np.abs(A - LX)
LEGS = (((13, 1.85), (10.75, 2.0), (8.5, 1.8), (7, 1.6), (5, 1.7), (3.5, 1.6), (2, 1.5)),
        ((13, 2.0), (10.5, 2.35), (8.5, 2.1), (7, 1.75), (5.5, 1.65), (3, 1.5)),
        ((13, 2.3), (11.5, 2.35), (8.5, 1.9), (7, 1.6), (5, 2.0), (4.2, 1.95), (3, 1.6)))
lw, lf, lb = (prof(Y, *p) for p in LEGS)
S.fill(tube(LX, 0, lw, lf, lb, 5) & (Y > 1.5) & (Y < 13.25), LEG, GOLD, 1)
# the greave: over the whole shin, a gold edge round its top, which rises to a point over the shin
gtop = np.where(Z < 0, line(U, (0, 5.75), (1.75, 5.25)), 5.0)
S.fill(tube(LX, 0, lw + .3, lf + .35, lb + .3, 5) & (Y > 2.25) & (Y < gtop), SHIN, BRONZE, 14)
S.fill((S.piece == 14) & (Y > gtop - .26), SHIN, BRONZE, 15)
# the foot: a plain block as broad as the leg, no shoe; the greave's cuff comes down over it to a point
S.fill(S.box(LX - 2, LX + 2, 0, 2.75, -2.0, 2.0) & ~((U > 1.75) & (np.abs(Z) > 1.75)), FOOT, GOLD, 13)
S.fill((S.part == FOOT) & (Y < .25), FOOT, BRONZE, 17)
low = 2.5 - 1.0 * np.clip(1 - U / 2.0, 0, 1) * (Z < 0)
S.fill(tube(LX, 0, 2.1, 2.35, 2.35, 6) & (Y > low) & (Y < 3.25), FOOT, BRONZE, 16)
S.fill((S.piece == 16) & (Y < low + .26), FOOT, BRONZE, 18)
# the knee: a cloth wound round it, a cut stone in a gold ring
S.fill(tube(LX, 0, lw + .1, lf + .15, lb + .15, 5) & (Y > 5.75) & (Y < 7.5), GARTER, CLOTH, 11)
KNEE_AT = 6.625
for r, z1, m, p in ((1.4, -2.5, GOLD, 12), (1.15, -2.75, GOLD, 12), (.9, -2.75, GEM, 19), (.65, -3.0, GEM, 19)):
    S.fill(disc(A - LX, Y - KNEE_AT, r, 2.6) & (Z < -1.5) & (Z > z1), KNEE, m, p)

# ================================================================ torso
TRUNK = (((11.5, 3.8), (13, 3.4), (15, 3.1), (16.5, 3.3), (18, 3.95), (19.5, 4.5), (21, 4.8), (22.5, 4.8), (23.5, 4.1)),
         ((11.5, 2.0), (14, 1.8), (16, 1.85), (18, 2.15), (19.5, 2.5), (21, 2.6), (22.5, 2.4), (23.5, 1.9)),
         ((11.5, 2.2), (13, 2.0), (15, 1.7), (16.5, 1.85), (18, 2.25), (19.5, 2.7), (21, 2.85), (22.5, 2.7), (23.5, 2.2)))
tw, tf, tb = (prof(Y, *p) for p in TRUNK)
S.fill(tube(0, 0, tw, tf, tb, 4.5) & (Y > 11.25) & (Y < 23.5), BODY, GOLD, 21)
S.fill((Y > 23.25) & (Y < line(A, (1.75, 25.0), (3.0, 24.25), (4.5, 23.5))) & (A < 4.25) & (Z > -1.5) & (Z < 2.0), BODY, GOLD, 21, over=False)
S.clear((S.part == BODY) & (A < .25) & (Z > tb - .3) & (Y > 14) & (Y < 21.5))

# ================================================================ the breastplate: the original's vest, its edges rolled
CHEST_TOP = 23.5
# its front, a figure a block (the tone), from the middle outwards, rows down from the top: a collar that ends in a point, two
# broad plates with a few slots, the lame under them, the hem; and how far each block stands out
CHEST_FRONT = """
........66655555443 ........22211111110
.......666455555443 .......222011111110
.......662455555443 .......220122222110
......6662456666543 ......2220122222110
......6624566665543 ......2201222222110
.....66624555555443 .....22201222222110
....666245555554443 ....222012222222110
...6662444111154443 ...2220122222222110
..66624444444444433 ..22201222222222110
.666244444444444433 .222012222222222110
6662444111144411133 2220122222222222110
6624444444444444332 2201222222222222110
5244444444444444332 2012222222222222110
2444444444444433332 0122222222222222110
2344433333333333321 0111222222222221100
2333333333333333211 0111111111111111000
1222222222222221166 0000000000000000011
0111111111111116655 0000000000000001111
1666666666666665543 0111111111111111111
1544411114444111143 0111111111111111111
1444444444444444443 0111111111111111111
1333333333333333332 0111111111111111111
1555555555555555554 0222222222222222222
"""
CHEST_BACK = """
1555555555555555443
1566666666555555443
1456666665555554443
1445555555555544443
1444555555555444433
1444411114444111133
1444444444444444433
1444444444444444433
1344444444444444332
1341111444411114332
1334444444444443332
1333333333333333332
1333333333333333322
1233333333333333321
1222222222222222211
0111111111111111111
1666666666666666666
1544444444444444445
1444444444444444443
1444111144441111443
1444444444444444443
1333333333333333332
1555555555555555554
"""


def table(text, n):
    return np.array([[float(g) if g != '.' else -1 for g in r.split()[n]] for r in text.strip().split('\n')])


CHEST_RISE, CHEST_FRONT, CHEST_BACK = table(CHEST_FRONT, 1), table(CHEST_FRONT, 0), table(CHEST_BACK, 0)


def cells(t, a, y, top, a0=0.0):
    r, c = np.floor((top - y) / STEP + .01).astype(int), np.floor((a - a0) / STEP + .01).astype(int)
    ok = (r >= 0) & (r < t.shape[0]) & (c >= 0) & (c < t.shape[1])
    return np.where(ok, t[np.clip(r, 0, t.shape[0] - 1), np.clip(c, 0, t.shape[1] - 1)], -1)


HEM = ((0, 17.75), (4.75, 17.75))
hem = np.full(S.shape, 17.75) if hasattr(S, 'shape') else 17.75
drawn_ = cells(CHEST_RISE, A, Y, CHEST_TOP)
open_ = (Z < 0) & (drawn_ < 0) & (A < 2.5) & (Y > 20.75)
S.fill(tube(0, 0, tw + .25, tf + .25, tb + .25, 4.5) & (Y > 17.75) & (Y < 23.5) & ~open_, VEST, BRONZE, 31)
S.fill((Y > 23.25) & (Y < line(A, (1.75, 25.0), (3.0, 24.5), (4.5, 23.75))) & (A < 4.25) & (Z > -1.75) & (Z < 2.25) & ~open_ & ~tube(0, 0, 1.75, 1.6, 1.75, 4), VEST, BRONZE, 31)
S.fill(tube(0, 0, tw + .5, tf + .5, tb + .5, 4.5) & (Y > 17.75) & (Y < 18.0), VEST, BRONZE, 31)
S.fill(tube(0, 0, tw + .5, tf + .25, tb + .5, 4.5) & (Y > 18.0) & (Y < 19.5) & (Z > -1.0), VEST, BRONZE, 31)
skin_ = np.clip(1 - (A / (tw + .25)) ** 4.5, 0, 1) ** (1 / 4.5) * (tf + .25)
S.fill((drawn_ >= 0) & (Z < -1.0) & (Z > -(np.floor(skin_ / STEP + .5) * STEP + drawn_ * STEP)), VEST, BRONZE, 32)
# a ladybird at each of its outer corners, where the original wears them
if OPT.get('bugs') == '1':
    BUG = Art(2.75, 19.5, '''
..000..
.06060.
4540454
4050504
4550554
3040403
.33033.
..202..
''')
    deep_ = BUG.height(A, Y, 3)
    S.fill((deep_ > 0) & (Z < -2.0) & (Z > -3.0 - .25 * deep_), VEST, GEM, 36)
# or one alone, a brooch where its collar comes to a point
if OPT.get('bugs') == '2':
    BUG = Art(0, 21.25, """
0000..
00600.
00000.
055554
055004
045004
044443
030043
020033
.0333.
.0222.
""")
    deep_ = BUG.height(A, Y, 3)
    S.fill((deep_ > 0) & (Z < -2.0) & (Z > -3.25 - .25 * np.minimum(deep_, 2)), VEST, GEM, 36)
# the edge rolled round its neck
S.fill(tube(0, 0, 2.6, 2.3, 2.5, 4) & ~tube(0, 0, 2.0, 1.75, 1.9, 4) & (Y > np.where(Z < 0, 23.0, 23.75)) & (Y < 24.5) & ~open_, VEST, BRONZE, 34)

# ================================================================ the belt, its stone, and what hangs from it
bl = np.where(Z < 0, line(A, (0, 12.25), (3.5, 13.0)), 13.0)
S.fill(tube(0, 0, 4.0, 2.35, 2.55, 5) & (Y > bl) & (Y < bl + .75), BELT, BRONZE, 41)
TASSET = Plate((-1.5, 12.5), (1.5, 12.5), (1.6, 11.5), (.75, 9.25), (.125, 8.4), (-.125, 8.4), (-.75, 9.25), (-1.6, 11.5))
tas = TASSET.at(A, Y)[0]
for least, z1, m, p in ((0, -2.75, GOLD, 42), (.26, -3.0, BRONZE, 43)):
    S.fill((tas > least) & (Z < -1.0) & (Z > z1), BELT, m, p)
for r, z1, m, p in ((1.15, -3.25, GOLD, 44), (.8, -3.5, GEM, 45)):
    S.fill((np.abs(A / (r * 1.15)) ** 2.4 + np.abs((Y - 12.75) / r) ** 2.4 <= 1) & (Z < -2.0) & (Z > z1), BELT, m, p)
# on its hips a ladybird each, purple in a gold ring, and the silver hook that holds it
HIP = (11.75, .1, 1.45, 1.3)
hip = np.hypot((Y - HIP[0]) / HIP[2], (Z - HIP[1]) / HIP[3])
turn = np.degrees(np.arctan2(Y - HIP[0], -(Z - HIP[1])))
S.fill((np.abs(np.hypot(Y - HIP[0], Z - HIP[1]) - 2.0) < .27) & (turn > -140) & (turn < 60) & (A > 4.0) & (A < 4.5), BELT, SILVER, 48)
for r, a1, m, p in ((1.0, 4.5, GOLD, 46), (.8, 4.75, GEM, 47), (.5, 5.0, GEM, 47)):
    S.fill((hip < r) & (A > 3.0) & (A < a1), BELT, m, p)

# ================================================================ arms
AX = 6.5
V = np.abs(A - AX)
ARMS = (((23.5, 1.5), (21.75, 1.95), (20.25, 2.0), (18.5, 1.65), (17.5, 1.55), (16.5, 1.75), (15.5, 1.65), (14.5, 1.45)),
        ((23.5, 1.7), (21.75, 2.1), (20.25, 2.1), (18.5, 1.75), (17.5, 1.65), (16.5, 1.85), (15.5, 1.75), (14.5, 1.55)))
aw, af = (prof(Y, *p) for p in ARMS)
S.fill(tube(AX, 0, aw, af, af, 4.5) & (Y > 13.75) & (Y < 23.75), ARM, GOLD, 50)
S.fill(tube(AX, 0, 1.75, 1.85, 1.85, 5) & (Y > 17.5) & (Y < 18.75), WRAP, CLOTH, 52)
for r, a1, m, p in ((1.15, AX + 2.0, GOLD, 53), (.75, AX + 2.25, GEM, 54)):
    S.fill(disc(Z, Y - 18.0, r, 2.6) & (A > AX + 1.0) & (A < a1), ELBOW, m, p)
# the gauntlet, flared at its top; gold at both its ends
sw = line(Y, (14.25, 1.75), (15.5, 1.85), (17.25, 2.15))
S.fill(tube(AX, 0, sw, sw + .1, sw + .1, 5) & (Y > 14.5) & (Y < 17.25), GUARD, BRONZE, 55)
S.fill((S.piece == 55) & (Y > 17.0), GUARD, BRONZE, 56)
S.fill(tube(AX, 0, 2.1, 2.2, 2.2, 6) & (Y > 14.25) & (Y < 14.75), GUARD, BRONZE, 56)
# the hand: a plain block as broad as the arm, no fingers; four purple studs on its knuckles
S.fill(S.box(AX - 2, AX + 2, 12.0, 14.5, -2.0, 2.0) & ~((V > 1.75) & (np.abs(Z) > 1.75)), HAND, GOLD, 57)
for n in range(4):
    z0 = -1.75 + 1.0 * n
    S.fill(S.box(AX + 1.75, AX + 2.25, 12.25, 12.75, z0, z0 + .5), HAND, GEM, 58)

# ================================================================ the shoulders: a cap over a lower plate, gold along their edges
PAD_TOP = 24.5
pw = line(Y, (20.25, 2.25), (21.24, 2.25), (21.26, 2.5), (22.49, 2.5), (22.51, 2.75), (23.6, 2.75), (24.2, 2.4), (24.5, 2.0))
S.fill(tube(AX, 0, pw - .25, pw, pw, 5.5) & (A > 4.0) & (Y > 20.25) & (Y < 24.5) & ~((Y < 22.25) & tube(AX, 0, aw - .1, af - .1, af - .1, 4.5)), PAD, BRONZE, 61, over=False)
# ================================================================ the wings
VOLUTE = np.array((9.0, 22.75, 0.0))
# drawn, a figure a block. Its three feathers stand on a slant of a block back for each block out, so that the drawing is whole
# from the front and from the side; the volute they grow from lies flat on the shoulder's outer side
FEATHERS = """
............66.
..........6665.
.........66654.
........66543..
.......665543..
......665543...
.....6655432...
.....665543.65.
....66554326543
....6655432654.
...66554326543.
...6655432654..
...6655326543..
..66554326542..
..6655326543.65
..6655326543654
..6655326532654
..6655326532653
..665532653265.
..665532652653.
..66553265265..
..6655326526...
..6655326526...
"""
COIL = """
...666666...
..61111115..
.6166666615.
616661116615
616616661615
616166161615
616161661615
616166111615
516616666155
.5166111654.
..56666654..
...444444...
"""
FEATHERS, COIL = (np.array([[float(g) if g != '.' else -1 for g in r] for r in t.split()]) for t in (FEATHERS, COIL))
WING_TOP, WING_A, WING_Z = 28.5, 8.25, -1.5
INK = np.full(S.part.shape, -1.0)                 # the tone of each block of what is drawn
for r, row in enumerate(FEATHERS):
    for c, g in enumerate(row):
        if g >= 0:
            on = S.box(WING_A + c * STEP, WING_A + (c + 1) * STEP, WING_TOP - (r + 1) * STEP, WING_TOP - r * STEP, WING_Z + c * STEP, WING_Z + (c + 3) * STEP)
            on &= S.part != PAD
            S.fill(on, WING, SILVER, 71)
            INK[on] = g
for r, row in enumerate(COIL):
    for c, g in enumerate(row):
        if g >= 0:
            y1, z0 = VOLUTE[1] + 1.5 - r * STEP, VOLUTE[2] - 1.5 + c * STEP
            on = S.box(8.75, 9.5 if 0 < r < 11 and 0 < c < 11 else 9.25, y1 - STEP, y1, z0, z0 + STEP)
            S.fill(on, WING, SILVER, 72)
            INK[on] = g

# ================================================================ neck and head
S.fill(tube(0, .1, 1.75, 1.6, 1.8, 5) & (Y > 22.5) & (Y < 25.5), NECK, GOLD, 81, over=False)
CHIN, CROWN, FACE_A, FACE_Z = 24.25, 31.5, 3.25, -3.0
S.fill(S.box(0, FACE_A, CHIN, 28.25, FACE_Z, 3.0), HEAD, GOLD, 84)
# the helmet; its front and its side as they are drawn, a figure a block (the tone), from the middle outwards, from the front back
RIM_Y = np.select([Z < -1.0, Z < 1.75], [28.0, 27.5], 26.25)
corner = (A > 3.25) & (np.abs(Z) > 3.0)
S.fill(S.box(0, 3.5, 24, CROWN, -3.25, 3.5) & ~corner & (Y > RIM_Y), HEAD, GOLD, 82)
HELM_FRONT = """
26666666666665
25555555555554
25555555555552
25555555555225
25555555522554
22255552255544
67622225555442
66766225544225
66666622422554
66666662255544
55566662555444
55555566244444
44444444233333
33333333133333
"""
HELM_SIDE = """
666666666666666666666666666
555555552222222225555555554
222555225555555552255555554
552222555555555555225555554
555555555222222555525555544
555555552255555255522555544
222555522555555525552555444
552225225552225525552555444
555522255525552525552554444
555555225525522225522554444
455555225552555552225544444
445555522555222222255444444
444555552255555555224444443
334444444222555522244444433
333333333334222224444443333
333333333333333333333333333
222222222222222222223333333
222222222222222222222333333
222222222222222222222333333
222222222222222222222333333
222222222222222222222222222
"""
HELM_FRONT, HELM_SIDE = (np.array([[float(g) for g in r] for r in t.split()]) for t in (HELM_FRONT, HELM_SIDE))
# the plate over its brow: what lies within its line in the drawing, fuller towards its middle
WIDE = (0, 0, 0, 0, 0, 0, 3, 5, 6, 7, 7, 8, 8, 8)
for r, w in enumerate(WIDE):
    y1 = CROWN - r * STEP
    for c in range(w):
        rise = min(w - c, r - 5, 3) if r < 13 else min(w - c, 2)
        S.fill(S.box(c * STEP, (c + 1) * STEP, y1 - STEP, y1, -3.25 - rise * STEP, -2.5), HEAD, GOLD, 83)
# the face, a letter a block: its right half, from the middle outwards, rows down from the top; how far each stands out
FACE_ART = """
1111111111111 0000000000000
211kkkkkkkk11 1000000000000
4311kkaPpwk12 1000000000000
64kkaPwPkk343 1100000000000
643kkkkk33443 1100000000000
6432333444432 2100000000000
6434444444433 2100000000000
7544444444432 2110000000000
3134444444332 1110000000000
4444444444332 0000000000000
kkkk234444332 0000000000000
5555434443332 1111000000000
4444444333332 0000000000000
5554433333322 1110000000000
4444333333321 1110000000000
"""
FACE_TOP = 28.0
rows = [r.split() for r in FACE_ART.strip().split('\n')]
assert all(len(x) == 13 for r in rows for x in r), [len(x) for r in rows for x in r]
DRAW = {k: hexes(v)[0] for k, v in dict(k='150a08', a='3a1c78', b='6d3fc4', P='9a6cf0', p='cdb2ff', w='ffffff', s='a9b5bf').items()}
for r, (art, rel) in enumerate(rows):
    y1 = FACE_TOP - r * STEP
    for c, (g, h) in enumerate(zip(art, rel)):
        m, p = (GEM, 86) if g in 'abPpw' else (GOLD, 85 if g == 'k' else 84)
        S.fill(S.box(c * STEP, (c + 1) * STEP, y1 - STEP, y1, FACE_Z - int(h) * STEP, -1.75), HEAD, m, p)
DRAWN = [r[0] for r in rows]
DRAW |= {str(n): c for n, c in enumerate(RAMP[GOLD])}
# the ears
EAR = (.5, 26.9)
for r, a1 in ((.95, 3.5), (.65, 3.75)):
    S.fill(disc(Z - EAR[0], Y - EAR[1], r, 2.2) & (A > 2.5) & (A < a1) & (S.piece != 82), HEAD, BRONZE, 88)

# ================================================================ the torn hide behind its hips
M = Sculpt(28, 136, 40, -6.0, a0=-3.5)


def hide_weights(p):
    t = smooth(9.0, 10.2, p[:, 1])
    return {'hide_1': t, 'hide_1_1': 1 - t}


TORN = (8.0, 7.0, 6.25, 6.75, 7.75, 7.0, 6.0, 5.25, 5.5, 6.25, 7.25, 6.5, 5.75, 5.5, 6.25, 7.0, 6.5, 7.5)
hide = M.add(Part('hide', hide_weights, 'hide', ((9.0, 10.2),)))
half = line(M.y, (13.25, 2.0), (10, 2.25), (6, 2.5))
col = np.clip(np.floor((M.a / half + 1) * 9).astype(int), 0, 17)
fold = np.sin(2 * np.pi * (M.a / half * 1.6 + .1 * np.sin(M.y * .8)))
M.fill((np.abs(M.a) < half) & (M.y < 13.25) & (M.y > np.array(TORN)[col]) & (M.z > 2.5) & (M.z < 3.0 + .25 * (fold > .1)), hide, HIDE, 91)

# ================================================================ paint
PAINTER = {}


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


def polished(u, y, *forms):
    """The same forms in polished metal: a hot spot, broad light, a dark band under it and the light thrown back from
    below along its lower edge."""
    f = np.stack([1 - ((u - cu) / ru) ** 2 - ((y - cy) / ry) ** 2 for cu, cy, ru, ry in forms])
    n = f.argmax(0)
    best = f.max(0)
    second = np.sort(f, 0)[-2] if len(forms) > 1 else best - 9
    cu, cy, ru, ry = np.array(forms, float).T[:, n]
    x, h = np.clip((u - cu) / ru, -1, 1), np.clip((y - cy) / ry, -1, 1)
    light = .62 * h + .50 * np.sqrt(np.clip(1 - x * x - h * h, 0, 1)) - .16 * x
    t = np.select([light > .80, light > .46, light > .08, light > -.26], [5.4, 5.0, 4.2, 3.0], 2.4)
    t = np.where((light < -.40) & (best > .02), 3.8, t)
    t = np.where((best - second < .15) & (second > -.35), np.minimum(t, 2.8) - 1.0 * (best < .75), t)
    return np.where(best < 0, np.minimum(t, 3.0), t)


def around(q, ca, table):
    f, b = prof(q.y, *table[1]), prof(q.y, *table[-1])
    behind = q.z > 0
    u = q.a - ca
    return u + np.where(u < 0, -1, 1) * np.clip(np.where(behind, b - q.z, q.z + f), 0, None), behind


def slotted(t, u, y, *places):
    """Slots cut in metal: where each begins, how high it is; three blocks long, one high, the light on the edge under it."""
    c, r = np.floor(u / STEP + .01), np.floor(y / STEP + .01)
    for begin, at in places:
        on = (c >= round(begin / STEP)) & (c < round(begin / STEP) + 3)
        t = np.where(on & (r == round(at / STEP)), .6, np.where(on & (r == round(at / STEP) - 1), np.maximum(t + 1, 5.0), t))
    return t


@paints(21)
def torso(q):
    x, behind = around(q, 0, TRUNK)
    # a smooth belly: two long forms beside its middle, the slanting ones at its sides
    front = polished(x, q.y, (1.15, 16.3, 1.55, 3.0), (.9, 13.3, 1.5, 1.3), (3.0, 15.4, 1.1, 3.0), (5.0, 16.2, 1.2, 3.0), (2.7, 12.3, 1.4, 1.0))
    back = polished(x, q.y, (.9, 15.6, 1.1, 2.9), (2.9, 16.0, 1.3, 2.2), (5.0, 16.0, 1.3, 2.4), (2.0, 12.6, 2.3, 1.3))
    t = np.where(behind, back, front)
    t = np.where((q.a < .25) & (q.y > 13.6), np.minimum(t, 3.0), t)
    t = np.where((q.y > 20.75) & ~behind, 3.4 + 1.4 * (np.abs(x - .4 - .42 * (q.y - 21.4)) < .25) - .8 * (x < .25), t)
    # the shade under the breastplate
    h = 17.75
    t = np.where((q.y < h) & (q.y > h - .5), np.minimum(t, 2.0), np.where((q.y < h) & (q.y > h - .75), np.minimum(t, 3.0), t))
    return t - .9 * q.under


@paints(1)
def leg(q):
    x, behind = around(q, LX, LEGS)
    front = polished(x, q.y, (.6, 9.9, 1.65, 2.5), (-1.2, 9.1, 1.15, 2.0), (3.2, 9.8, 1.5, 2.6), (0, 4.7, 1.6, 1.7), (2.8, 4.9, 1.3, 1.6))
    back = polished(x, q.y, (0, 12.1, 2.6, 1.5), (-1.0, 9.2, 1.2, 2.1), (1.0, 9.2, 1.2, 2.1), (3.2, 9.6, 1.4, 2.6), (-.85, 5.2, 1.1, 1.5), (.85, 5.2, 1.1, 1.5), (3.0, 5.0, 1.2, 1.6))
    t = np.where(behind, back, front)
    return np.where(x < -2.3, np.minimum(t - 1, 3), t) - .9 * q.under


@paints(50)
def arm_(q):
    x, behind = around(q, AX, ARMS)
    front = polished(x, q.y, (.1, 19.7, 2.0, 1.4), (3.5, 19.9, 1.9, 1.6), (0, 16.7, 2.7, 1.3), (3.7, 16.7, 1.9, 1.3))
    back = polished(x, q.y, (-.1, 19.9, 1.6, 1.7), (3.0, 19.8, 1.9, 1.6), (0, 16.7, 2.7, 1.3), (3.7, 16.7, 1.9, 1.3))
    t = np.where(behind, back, front)
    return np.where(x < -2.4, np.minimum(t - 1, 3), t) - .9 * q.under


@paints(13, 57)
def block(q):
    # the plain blocks its limbs end in: light down the middle of each side, its corners in shade, the shade of what lies
    # over it above, a dark edge below
    hand = q.y > 8
    x = np.abs(np.where(q.flank, q.z, q.a - np.where(hand, AX, LX)))
    y = q.y - np.where(hand, 12.0, .25)
    t = np.select([x < .75, x < 1.5], [5.0, 4.4], 3.4)
    t = np.where(y > np.where(hand, 2.0, 1.25), np.minimum(t - 1.0, 3.4), t)
    t = np.where(y < .5, t - .8, t)
    t = np.where(y < .25, 2.4, t)
    end = 4.4 - 1.4 * ((x > 1.7) | (np.abs(q.z) > 1.7))
    t = np.where(q.under & hand, end, np.where(q.under, 2.6, t))
    return t - .9 * (hand & (q.d == IN)) - .5 * (q.d == BACK)


@paints(17)
def sole(q):
    x, z = np.abs(q.a - LX), np.abs(q.z)
    return np.where(q.under, 3.3 - .8 * ((x > 1.7) | (z > 1.7)) + .9 * ((x < .9) & (z < .9)), 1.6)


@paints(15, 18, 34, 56)
def trim(q):
    # the rolled edges: lit along their upper half
    return 5.2 + .8 * q.top - 2.4 * q.under - .8 * (q.d == IN) - .6 * (q.d == BACK)


def strip(x, y, mid, half, lo, hi):
    """The strip of slots that runs down a greave or a gauntlet: bright, the plate beside it in the shade."""
    s = np.abs(x - mid)
    t = np.where(s < half, 4.6, 3.4 - .8 * (s > half + 1.4))
    t = np.where((s < half) & (s > half - .26) & (x < mid), 5.6, t)
    r = np.floor(y / STEP + .01) - round(lo / STEP)
    return np.where((s < .5) & (y > lo) & (y < hi) & (r % 3 == 0), .8, t)


@paints(14, 16)
def greave(q):
    x, behind = around(q, LX, LEGS)
    t = np.where(behind, 3.4 + 1.0 * (np.abs(x) < 1.0) - .8 * (np.abs(x) > 2.0), strip(x, q.y, 0, 1.0, 3.25, 5.25))
    t = np.where(q.piece == 16, 3.6 + 1.0 * (np.abs(q.a - LX) < .9), t)
    return t + .8 * q.top - 1.6 * q.under - .8 * (q.d == IN)


@paints(55)
def gauntlet(q):
    x, behind = around(q, AX, ARMS)
    front, side = strip(x, q.y, 0, 1.0, 14.75, 17.0), strip(q.z, q.y, 0, 1.0, 14.75, 17.0)
    t = np.where(q.d == OUT, side, np.where(behind, 3.4 + 1.0 * (np.abs(x) < 1.0), front))
    return t + .8 * q.top - 1.6 * q.under - .8 * (q.d == IN)


@paints(11, 52)
def wound(q):
    low_ = q.y < 9
    x, behind = around(q, np.where(low_, LX, AX), LEGS if low_.all() else ARMS)
    n = np.floor((q.y - np.where(low_, 5.75, 17.5)) / STEP + .01) + np.floor((np.abs(x) + 1.5) / STEP / 5) * np.where(behind, -1, 1)
    t = np.array((1.6, 2.8, 3.8))[(n % 3).astype(int)]
    return t + .5 * q.top - 1.0 * q.under - .5 * (q.d == IN)


def cut(x, y):
    """A cut stone (x, y: where on it, -1..1): its table bright in the middle, its upper sides lit, its lower ones dark."""
    s = np.maximum(np.abs(x), np.abs(y))
    side = np.where(np.abs(y) >= np.abs(x), np.where(y > 0, 5.0, 1.6), np.where(x < 0, 4.0, 2.4))
    return np.where(s < .55, np.where(y + .8 * x > .35, 6.0, np.where(y + .8 * x > -.35, 4.6, 3.6)), side)


@paints(12, 53, 44, 46)
def ring(q):
    y = np.select([q.piece == 12, q.piece == 53, q.piece == 44], [(q.y - KNEE_AT) / 1.4, (q.y - 18.0) / 1.15, (q.y - 12.75) / 1.15], (q.y - HIP[0]) / HIP[2])
    side = np.where(np.isin(q.piece, (53, 46)), q.d != OUT, q.d != FRONT)
    return 4.4 + 1.2 * (y > .1) - 1.2 * (y < -.4) - 1.4 * side + 1.2 * q.top - .6 * q.under


@paints(19)
def knee_gem(q):
    return cut((q.a - LX) / .9, (q.y - KNEE_AT) / .9) - 1.0 * q.flank - 1.0 * q.under + .6 * q.top


@paints(54)
def elbow_gem(q):
    return cut(q.z / .75, (q.y - 18.0) / .75) - 1.0 * (q.d != OUT)


@paints(45)
def buckle_gem(q):
    return cut(q.a / .92, (q.y - 12.75) / .8) - 1.0 * (q.d != FRONT)


@paints(47)
def hip_bug(q):
    y, z = (q.y - HIP[0]) / HIP[2] / .8, (q.z - HIP[1]) / HIP[3] / .8
    t = np.select([y > .2, y > -.35], [5.0, 4.0], 3.0) + 1.6 * ((np.abs(z + .45) < .2) & (np.abs(y - .3) < .16))
    t = np.where((np.abs(z) < .12) | (y > .62), .6, t)
    t = np.where((np.abs(np.abs(z) - .55) < .17) & (np.abs(y + .2) < .17), .6, t)
    return np.where(q.d == OUT, t, 2.4)


@paints(36)
def chest_bug(q):
    t = BUG.at(q.a, q.y)
    return np.where(q.d == FRONT, np.where(t < 0, 2.0, t), 2.4)


@paints(48)
def hook(q):
    y = q.y - HIP[0]
    return np.where(q.d == OUT, np.select([y > .9, y > -.9], [6.0, 5.0], 4.0), 3.4) + .8 * q.top - 1.0 * q.under


def lame(y, low, high, first=6.0):
    """A lame's light: its lower edge bright, above it the field, light above and darker below, the shade of the lame over
    it at its top."""
    h = (y - low) / np.maximum(high - low, .5)
    t = np.select([h > .62, h > .3], [4.6, 3.8], 3.0)
    t = np.where(y > high - .26, 1.4, t)
    return np.where(y < low + .26, first, t)


def slots(t, u, y, at, begins, long=4, dark=.8):
    """A row of slots, one block high (at: the height of its lower side), where each begins."""
    c, r = np.floor(u / STEP + .01), np.floor((y - at) / STEP + .01)
    on = np.zeros(len(t), bool)
    for b in begins:
        k = round(b / STEP)
        on |= (c >= k) & (c < k + long)
    return np.where(on & (r == 0), dark, t)


@paints(31, 32)
def cuirass(q):
    behind = q.z > 0
    a = np.clip(q.a, 0, 4.7)
    front, back = cells(CHEST_FRONT, a, q.y, CHEST_TOP), cells(CHEST_BACK, a, q.y, CHEST_TOP)
    t = np.where(behind, back, front)
    t = np.where(q.flank & (q.d == OUT), np.where(q.a > 4.0, cells(CHEST_BACK, np.full(len(q.a), 4.6), q.y, CHEST_TOP), t), t)
    t = np.where(q.y > CHEST_TOP, 5.0, np.where(t < 0, 3.0, t))
    t = np.where(q.top, np.where(q.y > 23, 5.4, np.maximum(t + .6, 5.0)), t)
    return np.where(q.under, np.minimum(t - 1.2, 2.0), t) - .8 * (q.d == IN)


@paints(41)
def belt(q):
    y = q.y - np.where(q.z < 0, line(q.a, (0, 12.25), (3.5, 13.0)), 13.0)
    return np.where(y < .25, 2.4, np.where(y < .5, 4.0, 5.4)) + .4 * q.top - 1.5 * q.under


@paints(42)
def tasset_rim(q):
    return 5.0 - 1.0 * q.flank - 2.0 * q.under + .6 * q.top


@paints(43)
def tasset(q):
    t = 3.4 + 1.2 * (q.a < .75) + .8 * ((q.a < .75) & (q.a > .5))
    r = np.floor(q.y / STEP + .01)
    t = np.where((q.a < .5) & (q.y > 9.5) & (q.y < 11.4) & (r % 2 == 0), 1.0, t)
    return t - 1.0 * q.flank - 1.6 * q.under


@paints(58)
def studs(q):
    z = (q.z + 1.75) % 1.0
    return np.where(q.d == OUT, 4.0 + 2.4 * ((z < .25) & (q.y > 12.5)), 3.0 + 1.0 * q.top - 1.0 * q.under)


PAD_ROWS = np.array([6, 5, 5, 5, 5, 4, 4, 3, 1, 6, 5, 4, 3, 1, 6, 4, 3], float)


@paints(61)
def pauldron(q):
    face_on = (q.d == FRONT) | (q.d == BACK)
    u = np.where(face_on, q.a - AX, q.z)
    r = np.clip(np.floor((PAD_TOP - q.y) / STEP + .01).astype(int), 0, 16)
    t = PAD_ROWS[r]
    # the cap: a glint towards its inner upper side, darker along its outer one
    corner = (np.abs(q.a - AX) > 1.74) & (np.abs(q.z) > 1.74)
    t = np.where((r < 8) & (r > 1) & (u > 1.4 - .25 * (r - 4)) & face_on & ~corner, t - 1, t)
    t = np.where(corner & (r != 9) & (r != 14) & (r > 0), t - 1, t)
    t = np.where((r > 1) & (r < 4) & (np.abs(u + .5 + .25 * (r - 2)) < .8) & ~corner, 6.0, t)
    c = np.floor((u + 10.5) / STEP + .01)
    for at, shift in ((5, 0), (11, 3)):
        t = np.where((r == at) & ((c + shift) % 7 < 3) & ~corner, .8, t)
    t = np.where(q.top, np.where(q.y > 24.25, np.where(disc(q.a - 6.3, q.z + .4, 1.1, 2.4), 6.0, 5.0), 5.4), t)
    return np.where(q.under, 1.4, t) - .8 * (q.d == IN) - .3 * (q.d == BACK)


@paints(71, 72)
def drawn_silver(q):
    t = INK[q.at]
    t = np.where((q.d == IN) | (q.d == BACK), t - .7, t)
    return np.where(q.top, np.maximum(t, 5.6), t) - 1.0 * q.under


@paints(81)
def throat(q):
    x = np.abs(q.a)
    front = np.where(np.abs(x - .55 - .2 * (q.y - 23)) < .25, 5.0, np.where(x < .5, 3.6, 3.0))
    return np.where(q.d == FRONT, front, 3.4) - 1.0 * (q.y > 24.0)


def drawn(table, r, c):
    return table[np.clip(r, 0, table.shape[0] - 1), np.clip(c, 0, table.shape[1] - 1)]


@paints(82)
def helm(q):
    r = np.floor((CROWN - q.y) / STEP + .01).astype(int)
    front = drawn(HELM_FRONT, r, np.floor(q.a / STEP + .01).astype(int))
    side = drawn(HELM_SIDE, r, np.floor((q.z + 3.25) / STEP + .01).astype(int))
    back = np.where(q.a < .25, 2.0, np.select([q.y > 31.25, q.y > 29.0 + .3 * q.a, q.y > 27.5], [6, 5, 4], 3.0) - .4)
    back = np.where((q.y < 26.75) & (q.a > .25), 2.6, back)
    t = np.select([q.d == FRONT, q.flank, q.d == BACK], [front, side, back], 5.0)
    t = np.where(q.top, np.where(q.a < .25, 2.0, 5.6 - 1.0 * ((q.a > 3.0) | (np.abs(q.z) > 3.0))), t)
    return np.where(q.under, 1.0, t)


@paints(83)
def brow(q):
    r, c = np.floor((CROWN - q.y) / STEP + .01).astype(int), np.floor(q.a / STEP + .01).astype(int)
    t = drawn(HELM_FRONT, r, c)
    return np.where(q.under, 1.0, np.where(q.d == FRONT, t, np.where(q.top, 6.4, t)))


@paints(85)
def ink(q):
    return np.zeros(len(q.a))


@paints(84)
def visage(q):
    jaw = line(q.z, (-3.0, 25.0), (-1.5, 25.0), (1.0, 26.0))
    t = np.select([q.y > jaw + .9, q.y > jaw], [4, 3], 2.0) - 1.4 * q.under
    t = np.where((q.d == OUT) & (q.z > 1.0), np.minimum(t, 3), t)
    rim_ = np.select([q.z < -1, q.z < 1.75], [28.0, 27.5], 26.25)
    return np.where((q.d != FRONT) & (q.y > rim_ - .5), t - 1.4, t)


@paints(86)
def eye(q):
    return 5.0


@paints(88)
def ear(q):
    r = np.hypot(q.z - EAR[0], q.y - EAR[1])
    return np.where(r < .3, 1.4, np.where(r < .7, 5.0, 3.0)) + .6 * q.top - 1.0 * q.under


@paints(91)
def hide_(q):
    wide = line(q.y, (13.25, 2.0), (10, 2.25), (6, 2.5))
    wave = np.sin(2 * np.pi * (q.a / wide * 1.6 + .1 * np.sin(q.y * .8)))
    t = np.select([wave > .75, wave > .1, wave > -.5], [5, 4, 3], 2.0) - 1.0 * (q.y > 12.6) - .6 * (np.abs(q.a) / wide > .9)
    return t - 1.0 * q.flank - 1.0 * q.under - 1.0 * (q.d == FRONT)


def paint(f):
    kind = f.piece * 100 + f.part
    ends = ((f.beside >= 0) & (kind[f.beside] != kind[:, None])).any(1)
    deep = f.spread(ends, 8, kind)
    v = np.full(len(f), .5)
    for piece in np.unique(f.piece):
        sel = np.flatnonzero(f.piece == piece)
        look = Look(f, sel, deep)
        look.piece = f.piece[sel]
        look.at = (f.i[sel], f.j[sel], f.k[sel])
        v[sel] = np.broadcast_to(PAINTER[piece](look), len(sel)) / 7
    v = v - .55 * np.clip(1 - f.ao - .12, 0, 1)
    v = np.where(f.d == DOWN, np.maximum(v, np.select([f.mat == GOLD, f.mat == BRONZE], [3.4 / 7, 2.0 / 7], 0.0)), v)
    level = np.clip(np.round(v * 7), 0, 7).astype(int)
    if f.s is S:
        level = calm(f, level, (f.mat == GOLD) & (f.part != HEAD))
    out = np.zeros((len(f), 3))
    for m, ramp in RAMP.items():
        sel = f.mat == m
        out[sel] = ramp[level[sel]] * EXPOSURE
    if f.s is not S:
        return np.round(out).astype(np.uint8)
    head = np.flatnonzero((f.part == HEAD) & (f.d == FRONT) & (f.z < -2.5))
    top_ = {}
    for n in head[np.argsort(-f.k[head])]:
        top_[(int(f.i[n]), int(f.j[n]))] = n
    for r, row in enumerate(DRAWN):
        for c, g in enumerate(row):
            n = top_.get((c, int(round(FACE_TOP / STEP)) - 1 - r))
            if g != '.' and n is not None and f.piece[n] in (84, 85, 86):
                out[n] = DRAW[g] * EXPOSURE
                if f.piece[n] == 86:
                    f.part[n] = EYES
    return np.round(out).astype(np.uint8)


SKELETON = [
    ('root', None, (0, 0, 0)), ('hips', 'root', (0, 13, 0)), ('torso', 'hips', (0, 15.6, 0)), ('chest', 'torso', (0, 19, 0)),
    ('neck', 'chest', (0, 24, 0)), ('head', 'neck', (0, 24.2, 0)), ('eyes', 'head', (0, 24.2, 0)),
    ('right_arm', 'chest', (-AX, 22, 0)), ('right_forearm', 'right_arm', (-AX, 18, 0)), ('right_hand', 'right_forearm', (-AX, 14.5, 0)),
    ('left_arm', 'chest', (AX, 22, 0)), ('left_forearm', 'left_arm', (AX, 18, 0)), ('left_hand', 'left_forearm', (AX, 14.5, 0)),
    ('right_wing', 'right_arm', (-VOLUTE[0], VOLUTE[1], VOLUTE[2])), ('left_wing', 'left_arm', tuple(VOLUTE)),
    ('right_leg', 'hips', (-LX, 12, 0)), ('right_shin', 'right_leg', (-LX, 6, 0)),
    ('left_leg', 'hips', (LX, 12, 0)), ('left_shin', 'left_leg', (LX, 6, 0)),
    ('hide_1', 'hips', (0, 13.25, 2.75)), ('hide_1_1', 'hide_1', (0, 9.6, 2.75)),
]

if OPT.get('swap'):
    skin = np.isin(S.piece, (21, 1, 50, 81))
    metal_ = np.isin(S.piece, (14, 15, 16, 18, 17, 31, 32, 34, 41, 43, 55, 56, 61, 88))
    S.mat[skin] = BRONZE if OPT['swap'] == '1' else DARK
    S.mat[metal_] = GOLD

if __name__ == '__main__':
    t = time.time()
    faces = Faces(S, others=over(S, M))
    full, shown = onto(M, S, faces)
    whole = Faces(M, others=full, without=shown)
    body = build(S, faces, undersides(faces, paint(faces)), NORMALS, (512, 512), more=[(M, whole, undersides(whole, paint(whole)))])
    print(write(body, SKELETON, ROOT, NAME), round(time.time() - t, 2))
