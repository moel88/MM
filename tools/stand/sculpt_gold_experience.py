"""Gold Experience's body, sculpted out of blocks from nothing (2.228.0, user request: "이제 모든 스탠드들을 저렇게 리메이크
해줘", after King Crimson's: tools/stand/sculpt_king_crimson.py), after the anime's design. What it was before is its skin
"픽셀" (tools/stand/import_gold_experience_pixel.py).
Gone over in 2.231.0 from that first body, its colours and its proportions kept (user request, of what 2.230.1 had made of
it and of drafts in gold: "몸 색깔이 너무 다른데 그냥 너가 처음 리메이크 했던 버전으로 되돌리고 거기서 모델링을 살리자"): two eyes, each in a
hollow of its own, glowing; a plain mask of a face; its trunk a shell of smooth plates with seams between them, no bare
skin; its vest, its sleeves, its guards and its greaves with rolled edges and rows of slots; the shade of each on what is
under it.

usage: python3 tools/stand/sculpt_gold_experience.py [OUT]

It writes under src/main/resources/assets/celestialfall, or under OUT: the skeleton (the joints of the body it was before,
so its stances turn it as they did), the body, the texture. Then run tools/stand/make_gold_experience.py, which measures
where this body is in each stance.
"""
import math
import sys
import time
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from sculpt import (BACK, BENDS, DOWN, EXPOSURE, FRONT, IN, NORMALS, OUT, STEP, Faces, Look, Part, Sculpt, arm_weights,  # noqa: E402
                    body_weights, build, calm, carried, even, hexes, leg_weights, line, neck_weights, onto, over, prof, smooth,
                    steps, undersides, write)

ASSETS = HERE.parents[1] / 'src/main/resources/assets/celestialfall'
ROOT = Path(sys.argv[1]) if len(sys.argv) > 1 else ASSETS
NAME = 'gold_experience'

# ---------------------------------------------------------------- materials
CREAM, ORANGE, PURPLE, SILVER, CLOTH, HIDE, FACE = range(1, 8)
RAMP = {
    CREAM: hexes('1c1610', '4f3a1c', '93763f', 'cba95f', 'ead083', 'f8e6a8', 'fef6d2', 'ffffff'),
    ORANGE: hexes('2c1307', '5a2a0e', '8d4a17', 'c07524', 'e6972f', 'f7b64e', 'fdd488', 'fff3d0'),
    PURPLE: hexes('130a24', '2a1450', '482583', '6a3bb4', '8b5ad8', 'ad83f0', 'd0b4fa', 'f3e9ff'),
    SILVER: hexes('1d2228', '46505a', '707d88', '9eabb4', 'c6d1d8', 'e2eaee', 'f6fafc', 'ffffff'),
    CLOTH: hexes('1d0907', '3b130e', '5f211a', '84352a', 'a44a39', 'c26450', 'dc8a72', 'f0b8a4'),
    HIDE: hexes('1a0c07', '38190d', '5a2c17', '7c4326', '9c5d37', 'b97a4d', 'd29b6b', 'e8bf95'),
    FACE: hexes('1c1610', '4f3a1c', '93763f', 'cba95f', 'e2c97f', 'f3e3a9', 'fdf4d0', 'ffffff'),
}

def cuff_weights(p):
    """The forearm's guard bends with the elbow, and the hand turns in it: it does not follow the wrist (as its palm came up
    its lower rim was wound into flaps between the two)."""
    a = smooth(16.4, 19.6, p[:, 1])
    return {'right_arm': a, 'right_forearm': 1 - a}


# ---------------------------------------------------------------- the blocks
S = Sculpt(48, 136, 60, -7.5)
A, Y, Z = S.a, S.y, S.z
tube, hull = S.tube, S.hull
BODY = S.add(Part('body', body_weights, 'torso', BENDS['body'], True))
NECK = S.add(Part('neck', neck_weights, 'torso', BENDS['neck'], True))
VEST = S.add(Part('vest', body_weights, 'torso', BENDS['body'], True))
BELT = S.add(Part('belt', carried('hips'), 'torso', (), True, sink=.001))
STRAP = S.add(Part('strap', leg_weights, 'leg', BENDS['leg'], sink=.001))
ARM = S.add(Part('arm', arm_weights, 'arm', BENDS['arm']))
SLEEVE = S.add(Part('sleeve', carried('right_arm'), 'arm'))
WING = S.add(Part('wing', carried('right_wing'), 'wing', sink=.001))
ELBOW = S.add(Part('elbow', carried({'right_arm': .5, 'right_forearm': .5}), 'arm', sink=.009))
WRAP = S.add(Part('wrap', arm_weights, 'arm', BENDS['arm']))              # (the cloth wound round an elbow or a knee bends with it)
GUARD = S.add(Part('guard', cuff_weights, 'arm', BENDS['arm'][:1]))
HAND = S.add(Part('hand', carried('right_hand'), 'arm'))
LEG = S.add(Part('leg', leg_weights, 'leg', BENDS['leg']))
KNEE = S.add(Part('knee', carried({'right_leg': .5, 'right_shin': .5}), 'leg', sink=.009))
GARTER = S.add(Part('garter', leg_weights, 'leg', BENDS['leg']))
SHIN = S.add(Part('shin', leg_weights, 'leg', BENDS['leg']))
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
        """Its tone at each place, -1 where it has none."""
        r, c, ok = self._cell(u, v)
        return np.where(ok, self.tone[r, c], -1.0)

    def height(self, u, v, most):
        """How many blocks it stands out at each place: one at its edge, one more a block further in, most at the most."""
        r, c, ok = self._cell(u, v)
        return np.where(ok, np.minimum(self.deep[r, c], most), 0)


def disc(u, v, r, n=2.0):
    return np.abs(u / r) ** n + np.abs(v / r) ** n <= 1


def away(u, v, pts):
    """How far each place is from a line through the points."""
    best = np.full(np.broadcast(u, v).shape, 1e9)
    for (u0, v0), (u1, v1) in zip(pts, pts[1:]):
        du, dv = u1 - u0, v1 - v0
        t = np.clip(((u - u0) * du + (v - v0) * dv) / (du * du + dv * dv), 0, 1)
        best = np.minimum(best, np.hypot(u - u0 - t * du, v - v0 - t * dv))
    return best


def before(a, y, z, ca, table):
    """Where round a limb each place is: from the middle of its front (its back, behind) out to its sides, over 0 the outer
    one, a block on for a block along, whichever way its steps go."""
    w, f, b = (prof(y, *p) for p in (table[0], table[1], table[-1]))
    u = a - ca
    return np.clip(u, -w, w) + np.where(u < 0, -1, 1) * np.clip(np.where(z > 0, b - z, z + f), 0, None)


# ladybirds: black heads with two pale spots, black dots on purple wing-cases that part down their middle
BUG = Art(1.75, 21.25, """
...000...
.7000007.
.7700077.
.0000000.
566626665
600626006
600525005
555525555
455525554
.4004004.
..44244..
""")
HIP_BUG = Art(-1.375, 1.5, """
....000....
..7000007..
.770000077.
.000000000.
56666266665
66006260066
66006260065
56666266655
55555255555
.555525555.
.500525005.
..4452544..
""")
HAND_BUG = Art(-.875, 14.0, """
.00000.
7700077
5662665
5005005
4454544
.33233.
""")
ANKLE_BUG = Art(-.625, 3.25, """
.000.
70007
56265
40204
.323.
""")

# ================================================================ legs
LX = 2.0
U = np.abs(A - LX)
LEGS = (((13, 1.75), (10.75, 1.95), (8.5, 1.7), (7, 1.45), (5, 1.6), (3.5, 1.45), (2, 1.4)),      # half as wide as it is at each
        ((13, 1.8), (10.5, 2.05), (8.5, 1.8), (7, 1.5), (5.5, 1.5), (3, 1.35)),                   # height, how far it goes to the
        ((13, 2.1), (11.5, 2.1), (8.5, 1.65), (7, 1.4), (5, 1.85), (4.2, 1.8), (3, 1.4)))         # front, to the back
lw, lf, lb = (prof(Y, *p) for p in LEGS)
S.fill(tube(LX, 0, lw - .1, lf - .1, lb - .1, 4.5) & (Y > 1.5) & (Y < 13.25), LEG, CREAM, 1)
# the thighs: a smooth shell; the seams down it, beside its front and behind its outer side, are painted (cut in, a wall of
# them hid their dark bottom from one side: a broken line)
THIGH = ((13.0, 1.5), (11.0, 1.5), (9.5, 1.25), (8.0, 1.0), (7.0, 1.0))
HAM = ((13.0, 1.0), (10.0, 1.0), (8.0, .75), (7.0, .75))
S.fill(tube(LX, 0, lw + .15, lf + .15, lb + .15, 4.5) & (Y > 7.0) & (Y < 13.0) & (A > .25), LEG, CREAM, 2)
# the leg ends in a plain block as broad as it, no shoe
S.fill(S.box(.25, 3.75, 0, 2.5, -1.75, 1.75) & ~((U > 1.5) & (np.abs(Z) > 1.5)), FOOT, CREAM, 13)
S.fill((S.part == FOOT) & (Y < .25), FOOT, PURPLE, 17)
# the greave over its shin, a rolled edge round its top, which rises to a point under the knee; a cuff at its ankle
gtop = np.where(Z < 0, line(U, (0, 5.75), (1.5, 5.25)), 5.25)
S.fill(tube(LX, 0, lw + .3, lf + .35, lb + .3, 4.5) & (Y > 2.25) & (Y < gtop), SHIN, ORANGE, 14)
S.fill(tube(LX, 0, lw + .4, lf + .5, lb + .4, 4.5) & (Y > gtop - .5) & (Y < gtop), SHIN, ORANGE, 15)
S.fill(tube(LX, 0, 2.0, 2.05, 2.05, 6) & (Y > 2.25) & (Y < 2.75), FOOT, ORANGE, 18)
S.fill((A > 3.5) & (A < 4.0 + STEP * (ANKLE_BUG.height(Z, Y, 2) - 1)) & (ANKLE_BUG.at(Z, Y) >= 0), FOOT, PURPLE, 16)
# the knee: a red cloth wound round it, a purple oval before it
KNEE_AT = 6.75
S.fill(tube(LX, 0, lw + .3, lf + .3, lb + .3, 4.5) & (Y > 5.25) & (Y < 7.25) & (S.part != SHIN), GARTER, CLOTH, 11)
KNEES = ((1.2, 1.45, -2.25), (.95, 1.2, -2.5), (.55, .8, -2.75))
for r, h, z1 in KNEES:
    S.fill((np.abs((A - LX) / r) ** 2.4 + np.abs((Y - KNEE_AT) / h) ** 2.4 <= 1) & (Z < -1.0) & (Z > z1), KNEE, PURPLE, 12)

# ================================================================ torso
TRUNK = (((11.5, 3.5), (13, 3.2), (15, 2.8), (16.5, 2.95), (18, 3.5), (19.5, 4.0), (21, 4.25), (22.5, 4.25), (23.5, 3.6)),
         ((11.5, 1.9), (14, 1.65), (16, 1.65), (18, 1.95), (19.5, 2.2), (21, 2.4), (22.5, 2.2), (23.5, 1.8)),
         ((11.5, 2.1), (13, 1.9), (15, 1.55), (16.5, 1.65), (18, 2.0), (19.5, 2.35), (21, 2.5), (22.5, 2.4), (23.5, 2.0)))
tw, tf, tb = (prof(Y, *p) for p in TRUNK)
S.fill(tube(0, 0, tw, tf, tb, 4.5) & (Y > 11.25) & (Y < 23.5), BODY, CREAM, 21)
S.clear((S.part == BODY) & (A < .25) & (Z > tb - .3) & (Y > 14) & (Y < 18.5))
# a smooth shell: where the seams between its front, its sides and its back are painted
PLATE = ((18.75, 2.3), (17.5, 2.1), (16, 1.6), (14.75, 1.4), (13.5, 1.5), (12.5, 1.75))
SIDE = ((18.75, 1.0), (16, .5), (14, .25), (12.5, .5))

# ================================================================ the vest
hem = np.where(Z < 0, 18.25 + .25 * (A < 2.0) + .25 * (A < 1.0), 18.25)
high = line(A, (2.0, 24.25), (3.25, 24.0), (4.25, 23.5))
S.fill(tube(0, 0, tw + .25, tf + .25, tb + .25, 4.5) & (Y > hem) & (Y < 23.5), VEST, ORANGE, 31)
S.fill(hull(side=((-1.75, 23.25), (-1.5, 24.0), (-.75, 24.25), (1.25, 24.25), (2.0, 23.75), (2.5, 23.25))) & (A < 4.25) & (Y < high) & (Y > 23.25)
       & ~tube(0, 0, 1.75, 1.6, 1.75, 4), VEST, ORANGE, 31)
# its breast: one smooth plate over it from side to side
CHEST = (4.1, 21.0, 1.95)
pec = 1 - (A / CHEST[0]) ** 5 - np.abs((Y - CHEST[1]) / CHEST[2]) ** 4
S.fill((pec > 0) & (Z < -1.0) & (Z > -tf - .5) & (A < 4.25), VEST, ORANGE, 33)
# a rolled edge along its hem
S.fill(tube(0, 0, tw + .5, tf + .5, tb + .5, 4.5) & (Y > hem) & (Y < hem + .5), VEST, ORANGE, 34)
# the collar: a thick rolled edge round its neckline, down to a point over its breast; the skin of its throat in it
COLLAR = ((0, 21.0), (.25, 21.0), (2.25, 22.75), (3.0, 23.5))
cl = np.where(Z < 0, line(A, *COLLAR), 23.25)
S.fill((Y > cl + .5) & (A < 2.4) & (Z < 0) & (Z > -tf - .25) & (Y > 21.25) & (S.part == VEST), BODY, CREAM, 25)
S.clear((Y > cl + .5) & (A < 2.4) & (Z < -tf) & (Y > 21.25))
S.fill(tube(0, .1, 2.95, 2.6, 2.6, 4) & ~tube(0, .1, 2.2, 1.85, 2.0, 4) & (Y > cl) & (Y < cl + .75) & (Y < 24.5), VEST, ORANGE, 36)
S.fill((A < 2.0) & (Y > cl) & (Y < cl + .75) & (Z < -2.0) & (Z > -tf - .75), VEST, ORANGE, 36)
# a ladybird on its hem under either breast
S.fill((BUG.at(A, Y) >= 0) & (Z < -1.0) & (Z > -2.75 - STEP * BUG.height(A, Y, 3)), VEST, PURPLE, 38)

# ================================================================ the belt, what hangs from it, and between the legs
bl = np.where(Z < 0, line(A, (0, 12.25), (2.0, 12.75), (3.5, 12.75)), 12.75)
S.fill(tube(0, 0, 3.7, 2.25, 2.35, 4.5) & (Y > bl) & (Y < bl + .75), BELT, ORANGE, 41)
TAB = ((9.0, .3), (9.25, .75), (9.75, 1.1), (10.5, 1.3), (11.75, 1.25), (12.5, 1.1))
tab = prof(Y, *TAB) - A
S.fill((tab > 0) & (Y > 9.0) & (Y < 12.5) & (Z < -1.0) & (Z > -2.5), BELT, ORANGE, 43)
S.fill((tab > 0) & ((tab < .3) | (Y < 9.5)) & (Y > 9.0) & (Y < 12.5) & (Z < -1.0) & (Z > -2.75), BELT, ORANGE, 42)
# the big ladybirds on its hips, looking out to the front
HIP = np.array((3.2, 11.85, -1.0))
S.fill((np.abs((A - HIP[0]) / 1.2) ** 2.2 + np.abs((Y - HIP[1]) / 1.5) ** 2.2 + np.abs((Z - HIP[2]) / 1.4) ** 2.2 <= 1) & (A > 1.5), BELT, PURPLE, 47)
# the silver straps: from the belt's front down over the thigh, round its outside and up behind the ladybird, close to it all the way
FRONTS = ((1.5, 12.75), (1.65, 11.75), (2.1, 10.75), (2.9, 10.1), (4.2, 9.75))
SIDES_ = ((-2.6, 9.75), (-1.5, 9.7), (-.5, 9.85), (.25, 10.4), (.6, 11.25), (.75, 12.5))
solid = S.part > 0
nz_ = S.shape[2]
face_ = np.where(solid.any(2), solid.argmax(2), nz_)                      # the foremost block of each place of its front
skin = np.arange(nz_)[None, None, :]
S.fill((away(A, Y, FRONTS) < .27) & (skin < face_[:, :, None]) & (skin >= face_[:, :, None] - 1) & (Z < -.5) & (S.part == 0) & (Y < 12.5), STRAP, SILVER, 48)
na_ = S.shape[0]
out_ = np.where(solid[:20].any(0), 19 - solid[:20][::-1].argmax(0), -1)     # the outermost one of each of its side's
skin = np.arange(na_)[:, None, None]
S.fill((away(Z, Y, SIDES_) < .27) & (skin > out_[None]) & (skin <= out_[None] + 1) & (S.part == 0) & (Y < 12.5) & (A > 3.0), STRAP, SILVER, 49)
S.fill(disc(A - 1.5, Y - 12.75, .5, 2.4) & (Z > -2.75) & (Z < -2.0) & (Y > 12.0), BELT, SILVER, 46)

# ================================================================ arms
AX = 6.0
V = np.abs(A - AX)
ARMS = (((23.5, 1.4), (21.5, 1.75), (20, 1.65), (18.5, 1.4), (17.5, 1.4), (16.5, 1.6), (15.5, 1.5), (14.5, 1.3)),
        ((23.5, 1.6), (21.5, 1.85), (20, 1.8), (18.5, 1.5), (17.5, 1.45), (16.5, 1.65), (15.5, 1.5), (14.5, 1.35)))
aw, af = (prof(Y, *p) for p in ARMS)
S.fill(tube(AX, 0, aw - .1, af - .1, af - .1, 4.5) & (Y > 13.75) & (Y < 23.5), ARM, CREAM, 50)
# the vest's short sleeve: rounded over the shoulder, a thick rolled edge
cap = hull(front=((4.0, 20.5), (4.0, 23.25), (4.25, 23.75), (4.75, 24.0), (5.25, 24.25), (6.5, 24.25), (7.25, 24.0), (7.75, 23.5), (8.0, 22.75), (8.0, 20.5)),
           side=even((1.0, 24.25), (1.75, 24.0), (2.25, 23.5), (2.5, 22.75), (2.5, 20.5)),
           top=((3.75, -2.0), (4.5, -2.5), (7.25, -2.5), (8.0, -1.75), (8.0, 1.75), (7.25, 2.5), (4.5, 2.5), (3.75, 2.0)))
S.fill(cap, SLEEVE, ORANGE, 51)
S.fill(hull(front=((3.75, 20.0), (3.75, 20.75), (8.25, 20.75), (8.25, 20.0)), side=even((2.75, 20.75), (2.75, 20.0)),
            top=((3.75, -2.0), (4.5, -2.75), (7.25, -2.75), (8.25, -1.75), (8.25, 1.75), (7.25, 2.75), (4.5, 2.75), (3.75, 2.0))), SLEEVE, ORANGE, 59)
S.fill(tube(AX, 0, aw + .15, af + .15, af + .15, 4.5) & (Y > 18.5) & (Y < 20.25) & (S.part == 0), ARM, CREAM, 64)
# the elbow: a red cloth wound round it, a purple stone outside
S.fill(tube(AX, 0, 1.75, 1.85, 1.85, 4.5) & (Y > 17.25) & (Y < 18.75), WRAP, CLOTH, 53)
for r, a1 in ((.95, AX + 2.0), (.65, AX + 2.25)):
    S.fill(disc(Z, Y - 18.0, r, 2.4) & (A > AX + 1) & (A < a1), ELBOW, PURPLE, 55)
# the forearm's guard, a rolled edge at both its ends
sw = line(Y, (14.25, 1.65), (15.5, 1.7), (17.25, 1.9))
S.fill(tube(AX, 0, sw, sw + .1, sw + .1, 4.5) & (Y > 14.5) & (Y < 17.25), GUARD, ORANGE, 54)
S.fill(tube(AX, 0, sw + .25, sw + .35, sw + .35, 4.5) & (Y > 16.75) & (Y < 17.25), GUARD, ORANGE, 56)
S.fill(tube(AX, 0, 2.0, 2.2, 2.2, 6) & (Y > 14.25) & (Y < 14.75), GUARD, ORANGE, 56)
# the hand: a plain block as broad as the arm, no fingers; a ladybird on its back, four purple beads on its knuckles
S.fill(S.box(AX - 1.75, AX + 1.75, 12.0, 14.5, -2.0, 2.0) & ~((V > 1.5) & (np.abs(Z) > 1.75)), HAND, CREAM, 57)
S.fill((A > AX + 1.25) & (A < AX + 1.75 + STEP * np.minimum(HAND_BUG.height(Z, Y, 2), 2)) & (HAND_BUG.at(Z, Y) >= 0), HAND, PURPLE, 58)
for n in range(4):
    z0 = -1.75 + 1.0 * n
    S.fill(S.box(AX + 1.5, AX + 2.0, 12.0, 12.5, z0, z0 + .5), HAND, PURPLE, 60)

# ================================================================ the wings
# one silver plate at the outside of either shoulder, a spiral at its foot and three feathers rising from it, sweeping back to
# their points, each shorter than the one before it and lying over the next (the shape the user kept: "이대로 좋음"). It stands
# upright and turned out: from before it shows as from the side
VOLUTE = np.array((8.5, 22.45, -.45))
FLARE = math.radians(28)
wa = (Z - VOLUTE[2]) * math.cos(FLARE) + (A - VOLUTE[0]) * math.sin(FLARE)     # along the plate, backwards
wo = (A - VOLUTE[0]) * math.cos(FLARE) - (Z - VOLUTE[2]) * math.sin(FLARE)     # out of it
wu = Y - VOLUTE[1]
FEATHERS = ((((-.8, .5), (-.85, 3.9), (3.4, 5.65)), .65, .55), (((-.1, .75), (.05, 3.4), (3.05, 4.2)), .55, .5), (((.65, .5), (.95, 2.5), (2.75, 2.75)), .52, .45))


def feather(n, u, v):
    """How far behind its spine each place of a feather is, and its half width there (0: not of it)."""
    pts, half, narrow = FEATHERS[n]
    t = np.linspace(0, 1, 60)
    (x0, y0), (x1, y1), (x2, y2) = pts
    x, y = (1 - t) ** 2 * x0 + 2 * (1 - t) * t * x1 + t * t * x2, (1 - t) ** 2 * y0 + 2 * (1 - t) * t * y1 + t * t * y2
    dx, dy = np.gradient(x), np.gradient(y)
    ln = np.hypot(dx, dy)
    d = np.hypot(u[..., None] - x, v[..., None] - y)
    i = d.argmin(-1)
    behind = ((u - x[i]) * dy[i] - (v - y[i]) * dx[i]) / ln[i]
    wide = np.where(t[i] <= narrow, half, half * np.clip(1 - (t[i] - narrow) / (1 - narrow), 0, 1) ** .8)
    return behind, np.where(d.min(-1) <= np.maximum(wide, .13), wide, 0)


near = (A > 7.25) & (Y > 20.75) & (Y < 28.75) & (Z > -2.5) & (Z < 4.5)
FEATHER = np.zeros(S.shape, int)
behind_, wide_ = np.zeros(S.shape), np.ones(S.shape)
for n in (2, 1, 0):
    b, w = feather(n, wa[near], wu[near])
    on = np.zeros(S.shape, bool)
    on[near] = w > 0
    FEATHER[on] = n + 1
    behind_[on], wide_[on] = b[w > 0], w[w > 0]
S.fill((FEATHER > 0) & (np.abs(wo + .06 * (FEATHER - 1)) < .26), WING, SILVER, 61)
S.fill((np.hypot(wa, wu) < 1.45) & (wo > -.5) & (wo < .3), WING, SILVER, 62)

# ================================================================ neck and head
S.fill(tube(0, .1, 1.5, 1.35, 1.6, 4) & (Y > 22.5) & (Y < 26), NECK, CREAM, 71, over=False)
# on a grid of its own, for it is not the same on both sides (the light on its brow, the line over its crown): the head, a
# square block, the face and the helmet over it as they are drawn, a letter a block (its one half, from the middle outwards,
# rows down from its crown): what each block is, how far it stands out (blocks), what is painted on it
M = Sculpt(32, 136, 40, -6.0, a0=-4.0)
B = np.abs(M.a)
HEAD = M.add(Part('head', carried('head'), 'head'))
EYES = M.add(Part('eyes', carried('eyes'), 'head', shines=True))        # they shine in the dark
FACE_Z, CHIN, CROWN = -3.25, 24.0, 31.25
RIM = np.select([M.z < -1.0, M.z < 1.75], [27.75, 27.25], 26.0)
M.fill(M.box(-3.25, 3.25, CHIN, 28.0, FACE_Z, 3.25), HEAD, FACE, 84)
corner = (B > 3.25) & (M.z > 3.5)
M.fill(M.box(-3.5, 3.5, CHIN, CROWN, -3.5, 3.75) & ~corner & (M.y > RIM), HEAD, CREAM, 81)
#   H the helmet, G a line on it, K the dark round its eyes  E an eye  S its face, C the same, a block farther in  T the silver
#   line down its cheek  M its mouth  g the stone on its chin
#   tones: 0..7 of the block's own colours, or one of DRAW's
HEAD_ART = """
GHHHHHHHHHHHHH 11111111111111 26666666666666
GHHHGGGHHHHHHH 11111111111111 26660006666666
GHHGHHHGHHHHHH 11111111111111 25505550555555
GHHGHGHHGHHHHH 11111111111111 25505055055555
GHHHGHHHGHHHHH 11111111111111 25550555055555
GHHHHHHHGHHHHG 11111111111111 25555555055550
GHHHHHHGHHHGGH 11111111111111 25555550555005
GGGGHHHGHHGHHH 11111111111111 00005550550555
HHHHGGGHHGHHHH 11111111111111 55550005505555
HHHHHHGGGHHHHH 11111111111111 44444400044444
HHHHHHHHGHHHGG 11111111111111 44444444044400
HHHHHHHHHGGGHH 11111111111111 44444444400044
HHHHHHHHHGHHHH 11111111111111 44444444404444
HHHHHHHHHHGHHH 11111111111111 33333333330333
KKKKKKKKKKSSSC 00000000000000 111kkkkkkk2223
SSKKKEEEEEKSSC 00000000000000 32kkkbPPPbk333
SSKEEEEEEKSSSC 10000000000000 53kbpwpPPk3333
SSKKEEEKKTTSSC 21000000011000 64kkppPkkss333
SSSKKKKKSTTSSC 21000000011000 745333326Ss333
SSSSSSSSSTTSSC 21000000011000 745666665Ss333
SSSSSSSSSTTSSC 21000000011000 645566655Ss333
SSSSSSSSSTTSSC 22000000011000 665555555Ss333
SSSSSSSSSTTSSC 00000000011000 335555555Ss333
SSSSSSSSTTSSSC 00000000110000 55555555Ss3333
MMMSSSSTTSSSSC 00000001100000 kkk3555Ss33333
SSSSSSTTSSSSSC 00000011000000 455555Ss333323
gSSSSTTSSSSSSC 10000110000000 P4555Ss3333223
ggSSSSSSSSSSSC 22000000000000 wP444433332223
ggSSSSSSSSSSSC 21000000000000 Pb333333322223
"""
IS = {'H': (CREAM, 81), 'G': (CREAM, 82), 'K': (CREAM, 85), 'E': (PURPLE, 86), 'S': (FACE, 84), 'T': (SILVER, 90), 'M': (FACE, 85),
      'g': (PURPLE, 87)}
DRAW = {k: hexes(v)[0] for k, v in dict(k='15110c', b='5a2fb8', P='9a6cf0', p='cdb2ff', w='ffffff', s='7d8a96', S='dfe7ec').items()}
rows = [r.split() for r in HEAD_ART.strip().split('\n')]
assert all(len(x) == 14 for r in rows for x in r) and len(rows) == round((CROWN - CHIN) / STEP), [[len(x) for x in r] for r in rows]
M.clear((M.part == HEAD) & (M.z < -3.0))
for r, (reg, rel, tone) in enumerate(rows):
    y1 = CROWN - r * STEP
    for c, (g, h) in enumerate(zip(reg, rel)):
        if g != 'C':                        # (the face is a block narrower than the helmet)
            M.fill((B > c * STEP) & (B < (c + 1) * STEP) & (M.y > y1 - STEP) & (M.y < y1) & (M.z > FACE_Z - int(h) * STEP) & (M.z < -1.75), HEAD, *IS[g])
M.fill(M.box(-.25, .25, 23.75, 24.0, FACE_Z - .5, -2.75), HEAD, PURPLE, 87)      # (the stone hangs a little under the chin)
DRAWN = [r[2] for r in rows]
# the cap over its brow, as whoever stands before it sees it: smooth, lit from one side
CAP = Art(-2.5, 29.25, """
......66666666......
....665665555554....
..6677665555555544..
.56776655555555443..
.55765555555544433..
44455554444444333332
""")
M.fill((CAP.at(-M.a, M.y) >= 0) & (M.z < -2.5) & (M.z > -3.5 - STEP * CAP.height(-M.a, M.y, 3)), HEAD, CREAM, 83)
# the lines on the helmet's sides, from the front back; the ears: round orange plugs under its rim
BANDS = (((-3.5, 29.875), (-2.0, 30.1), (.5, 30.2), (2.5, 29.9), (3.3, 29.45)), ((-3.5, 28.625), (-2.0, 28.85), (.5, 28.9), (2.5, 28.6), (3.3, 28.2)))
EAR = (.5, 26.25)
for r, a1 in ((1.0, 3.5), (.7, 3.75)):
    M.fill(disc(M.z - EAR[0], M.y - EAR[1], r, 2.2) & (B > 2.5) & (B < a1) & (M.piece != 81), HEAD, ORANGE, 88)

# ================================================================ the torn hide behind its hips


def hide_weights(p):
    t = smooth(9.0, 10.2, p[:, 1])
    return {'hide_1': t, 'hide_1_1': 1 - t}


HEM = (8.0, 7.0, 6.25, 6.75, 7.75, 7.0, 6.0, 5.25, 5.5, 6.25, 7.25, 6.5, 5.75, 5.5, 6.25, 7.0, 6.5, 7.5)
hide = M.add(Part('hide', hide_weights, 'hide', ((9.0, 10.2),)))
half = line(M.y, (13.25, 2.0), (10, 2.25), (6, 2.5))
col = np.clip(np.floor((M.a / half + 1) * 9).astype(int), 0, 17)
fold = np.sin(2 * np.pi * (M.a / half * 1.6 + .1 * np.sin(M.y * .8)))
M.fill((np.abs(M.a) < half) & (M.y < 13.25) & (M.y > np.array(HEM)[col]) & (M.z > 2.25) & (M.z < 2.75 + .25 * (fold > .1)), hide, HIDE, 91)

# ================================================================ paint
PAINTER = {}        # per piece: its tones, 0 (its ramp's darkest) to 7


def paints(*pieces):
    def put(fn):
        for p in pieces:
            PAINTER[p] = fn
        return fn
    return put


def around(q, ca, table):
    return before(q.a, q.y, q.z, ca, table), q.z > 0


def slots(u, y, *places):
    """Short slots (where each begins and how high it is): 1 on a slot, 2 on the lit edge under it, 0 elsewhere. Each is
    three blocks long and one high."""
    out = np.zeros(len(u))
    c, r = np.floor(u / STEP + .01), np.floor(y / STEP + .01)
    for begin, at in places:
        here = (c >= round(begin / STEP)) & (c < round(begin / STEP) + 3)
        out = np.where(here & (r == round(at / STEP)), 1, np.where(here & (r == round(at / STEP) - 1), 2, out))
    return out


def cut_in(t, marks):
    return np.where(marks == 1, .5, np.where(marks == 2, 6.4, t))


@paints(21)
def torso(q):
    x, behind = around(q, 0, TRUNK)
    x = np.abs(x)
    w = np.floor(prof(q.y, *PLATE) / STEP + .5) * STEP
    sz = np.floor(prof(q.y, *SIDE) / STEP + .5) * STEP
    h = q.y
    # before: one smooth plate from under the vest down to the belt, round, a streak of light down its middle
    e = (w - q.a) / STEP                                   # (blocks in from its edge)
    c = q.a / STEP
    front = np.select([c < 1, c < 2, e < 1, e < 2, e < 3], [np.where((h > 14.8) & (h < 16.6), 6.8, 6.0),
                                                            np.where((h > 14.6) & (h < 16.8), 6.0, 5.0), 2.6, 3.6, 4.4], 5.0)
    lit = (h > 14.1 + .12 * c) & (h < 17.0 - .1 * c)
    front = np.where(lit, front, np.minimum(front, np.where(h > 16, 4.0, np.select([h > 13.6, h > 13.1], [4.6, 3.8], 3.0))))
    front = np.where(h > 17.9, 1.2, np.where(h > 17.4, 2.6, front))                       # (the shade of the vest on it)
    # its sides: smooth too, light beside the seam, in shade towards the back
    s = x - w - STEP
    side = np.select([s < .3, s < .8, s < 1.6], [6.0, 5.0, 4.0], 3.0)
    side = np.where(q.d == OUT, np.select([q.z < -.9, q.z < sz - .5], [np.minimum(side, 4.0), 3.0], 2.4), side)
    side = np.where(h < 13.7, np.minimum(side, 3.4), side)
    side = np.where(h > 17.9, 1.2, np.where(h > 17.4, 2.4, side))
    front = np.where(np.where(q.d == FRONT, q.a, x) < w, front, side)
    front = np.where((q.a > w) & (q.a < w + STEP) & (h > 12.0), 1.0, front)               # (the seam, a block wide)
    # behind: two long plates beside the groove of its spine
    mid, half_ = prof(q.y, (18.5, 1.5), (16, 1.35), (13.25, 1.4)), prof(q.y, (18.5, 1.3), (16, 1.1), (14.0, 1.0), (13.0, .7))
    u = (x - mid) / half_
    back = np.where(np.abs(u) < 1, np.where((u > -.55) & (u < -.1) & (q.y > 14.0), 6.8, np.where(u > .45, 3.8, 5.0)), 2.6)
    back = np.where((q.y > 17.4) & (q.y < 19), np.minimum(back, np.where(q.y > 17.9, 1.2, 2.6)), back)
    back = np.where((q.y < 14.0) & (np.abs(u) < 1), 4.0, back)
    back = np.where((q.a < .25) & (q.y > 14.0), np.minimum(back, 2.4), back)
    back = np.where(q.y < 13.0, np.where(q.y < 12.0, 4.0, 5.0), back)
    t = np.where((q.z > sz + STEP) & (q.d != FRONT) | (q.d == BACK), back, front)
    t = np.where((q.d == OUT) & (q.z > sz) & (q.z < sz + STEP), 1.0, t)
    t = np.where((q.d == OUT) & (q.z > sz + STEP) & (np.abs(u) > 1), 3.4, t)
    return t - .8 * q.under


@paints(25)
def breastbone(q):
    # the skin inside its neckline, in the shade of its head
    x = np.abs(q.a)
    return np.where(np.abs(x - .55 - .3 * (q.y - 21.5)) < .2, 4.4, np.where(x < .55 + .3 * (q.y - 21.5), 3.2, 2.4)) - 1.0 * q.under


@paints(1)
def leg(q):
    # (what its thighs' shells, its garters and its greaves lie on: next to nothing of it shows)
    return 3.0 + 0 * q.a


@paints(50)
def arm_(q):
    return 2.0 - .6 * (q.d == IN) - .9 * q.under


@paints(2)
def thigh(q):
    # its front plate: a streak of light down it, shade towards the seam; its outer side light beside the seam, darker backwards
    x = before(q.a, q.y, q.z, LX, LEGS)
    s = np.floor(prof(q.y, *THIGH) / STEP + .5) * STEP
    z = np.floor(prof(q.y, *HAM) / STEP + .5) * STEP
    e = (s - x) / STEP                                     # (blocks in from the seam)
    front = np.select([e < 1, e < 2, e < 3, (x > -.75) & (x < -.25), (x > -1.0) & (x < .25)], [2.2, 3.2, 4.0, 6.8, 5.6], 4.8)
    front = np.where((x > -.75) & (x < -.25) & ((q.y > 11.0) | (q.y < 8.5)), 5.6, front)
    front = np.select([x < -1.9, x < -1.5, x < -1.2], [2.6, 3.4, 4.0], front)             # (round its inner corner)
    side = np.where(q.d == OUT, np.select([q.z < -1.1, q.z < -.1], [np.where(-e < 3, 5.8, 5.0), 4.0], 3.4), np.where(-e < 3, 5.8, 5.0))
    u = np.abs(q.a - LX + .25)
    back = np.select([u < .3, u < .8, u < 1.3], [6.4, 5.2, 4.0], 3.0)
    back = np.where(q.d == BACK, back, np.where(q.d == IN, 2.4, 2.8))
    u = q.a - LX
    t = np.where((q.z > z + STEP) | (q.d == BACK), back, np.where(np.where(q.d == FRONT, u, x) < s, front, side))
    t = np.where((q.z < 0) & (u > s) & (u < s + STEP) | (q.d == OUT) & (q.z > z) & (q.z < z + STEP), 1.0, t)      # (the seams, a block wide)
    t = np.where(q.y > 12.0, np.minimum(t, 3.0), t)       # (the shade of the belt on it)
    return t + .4 * q.top - 1.0 * q.under


@paints(64)
def arm_ring(q):
    # what shows of its upper arm, round: a streak of light down each side of it, the shade of the sleeve along its top
    u = np.where(q.flank, q.z, q.a - AX) + .25
    t = np.select([np.abs(u) < .26, np.abs(u) < .76, np.abs(u) < 1.3], [7.0, 5.4, 4.4], 3.2)
    t = np.where(q.y > 19.75, 2.0, np.where(q.y > 19.5, np.minimum(t, 3.4), t))
    return t - 1.0 * (q.d == IN) + .4 * q.top - 1.0 * q.under


@paints(13, 57)
def block(q):
    # the plain blocks its limbs end in: light on their middle, their lower part's border running up to the corners, the
    # shade of what is over them along the top
    hand = q.y > 8
    foot = np.where(hand, 12.0, 0)
    x = np.abs(np.where(q.flank, q.z, q.a - np.where(hand, AX, LX)))
    y = q.y - foot
    t = np.where(y > .5 + .55 * x, 5.0, 4.0) + 1.0 * ((y > .9 + .5 * x) & (x < 1.1))
    t = np.where(y > 2.0, 2.0, np.where(y > 1.75, np.minimum(t, 4.0), t))
    end = 4.0 - 1.0 * ((x > 1.45) | (np.abs(q.z) > 1.7)) + 1.0 * ((x < .75) & (np.abs(q.z) < .9))
    t = np.where(q.under & hand, end, np.where(q.under, 2.6, t))
    return t - .9 * (hand & (q.d == IN)) - .5 * (q.d == BACK)


@paints(17)
def sole(q):
    # (its legs flung out behind it, its user looks at the soles: a paler field in a dark border)
    x, z = np.abs(q.a - LX), np.abs(q.z)
    return np.where(q.under, 3.0 - 1.0 * ((x > 1.45) | (z > 1.45)) + 1.0 * ((x < .75) & (z < .75)), 3.4)


@paints(31)
def vest(q):
    x, behind = around(q, 0, TRUNK)
    x = np.abs(x)
    h = (q.y - 18.25) / 5.25
    front = 3.0 + 1.0 * (h > .55)
    back = 4.0 + 1.0 * disc(x - 1.8, q.y - 21.9, 1.3, 2.2) - 1.0 * (x < .3) - 1.0 * (x > 3.6) - 1.0 * (h < .22)
    t = np.where(behind, back, front)
    marks = np.where(behind & ~q.top & ~q.under, slots(x, q.y, (1.0, 22.5), (2.5, 22.5), (1.75, 21.5), (3.25, 21.5), (1.0, 20.5), (2.5, 20.5), (1.75, 19.5), (3.25, 19.5)), 0)
    return np.where(q.top & (q.y > 23.0), 5.0, cut_in(t, marks)) - .8 * q.under


@paints(33)
def breast(q):
    # one smooth plate: light under its upper edge, darker down to the hem and round its sides, rows of slots
    y = q.y - CHEST[1]
    t = np.select([y > 1.0, y > .1, y > -.9], [5.0, 4.4, 3.8], 3.0)
    t = np.where(q.a > 3.25, t - 1.0, t)
    t = np.where((q.a < .25) & (q.y < 21.0), 2.2, t)
    drop = line(q.a, *COLLAR) - q.y                       # (the shade of the collar on it)
    t = np.where((drop > 0) & (drop < .3), 2.4, t)
    marks = np.where(q.d == FRONT, slots(q.a, q.y, *SLOTS), 0)
    return cut_in(t, marks) + .6 * q.top - 1.4 * q.under - .8 * (q.d == OUT)


SLOTS = ((2.75, 22.25), (2.25, 21.5), (3.5, 21.5), (.75, 20.5), (.75, 19.5))


@paints(34)
def hem_(q):
    y = q.y - np.where(q.z < 0, 18.25 + .25 * (q.a < 2.0) + .25 * (q.a < 1.0), 18.25)
    return np.where(y < .25, 2.6, 5.8) + .6 * q.top - 1.4 * q.under - .4 * (q.d == BACK)


@paints(36)
def collar(q):
    c = np.where(q.z < 0, line(q.a, *COLLAR), 23.25)
    y = q.y - c
    return np.where(y < .25, 3.0, np.where(y < .5, 5.0, 6.4)) + .4 * q.top - 1.6 * q.under - 1.4 * (q.d == IN)


def bug(art, u, y, q, out):
    t = art.at(u, y)
    t = np.where(t < 0, 2.0, t)
    return np.where(out, t, np.clip(t - 1.0, 0, 3.0)) + .4 * q.top - .6 * q.under


@paints(38)
def breast_bug(q):
    return bug(BUG, q.a, q.y, q, q.d == FRONT)


@paints(58)
def hand_bug(q):
    return bug(HAND_BUG, q.z, q.y, q, q.d == OUT)


@paints(16)
def ankle_bug(q):
    return bug(ANKLE_BUG, q.z, q.y, q, q.d == OUT)


@paints(60)
def beads(q):
    y, z = q.y - 12.0, (q.z + 1.75) % 1.0
    return np.where(q.d == OUT, 3 + 1.5 * (y > .25) + 1.5 * ((y > .25) & (z < .25)), 3.0 + 1.0 * q.top - 1.0 * q.under)


@paints(41)
def belt(q):
    y = q.y - np.where(q.z < 0, line(q.a, (0, 12.25), (2.0, 12.75), (3.5, 12.75)), 12.75)
    return np.where(y < .25, 3.4, np.where(y < .5, 4.6, 6.0)) + .4 * q.top - 1.5 * q.under


@paints(42)
def tab_rim(q):
    return 5.6 - 1.4 * q.flank - 2.0 * q.under + .6 * q.top - .8 * (q.y < 9.75)


@paints(43)
def tab_(q):
    t = np.where(q.a < .5, 4.0, 3.0)
    marks = np.where(q.d == FRONT, slots(q.a + .25, q.y, (0, 11.25), (0, 10.25)), 0)
    return cut_in(t, marks) - 1.0 * q.flank - 1.6 * q.under


@paints(47)
def hip_bug(q):
    # seen from before and outside
    a, z = q.a - HIP[0], q.z - HIP[2]
    t = HIP_BUG.at(.77 * a + .64 * z, q.y - HIP[1])
    out = .64 * a - .77 * z > -.1
    return np.where(out, np.where(t < 0, 3.0, t), 2.4) + .3 * q.top - .8 * q.under


@paints(48, 49)
def strap(q):
    # a flat silver band: bright along its upper edge, dark along its lower one
    side = q.piece == 49
    mid = np.where(side, line(q.z, *SIDES_), line(q.a, *FRONTS))
    steep = np.where(side, q.z > .1, q.a < 2.0)
    along = np.where(side, line(q.y, *((y, z) for z, y in SIDES_[2:])), line(q.y, *((y, a) for a, y in FRONTS[::-1])))
    over_ = np.where(steep, np.where(side, along - q.z, q.a - along), q.y - mid) > 0
    return np.where(over_, 6.0, 3.0) + .6 * q.top - 1.6 * q.under - 1.0 * (q.d == IN)


@paints(46)
def rivet(q):
    r = np.hypot(q.a - 1.5, q.y - 12.75)
    return np.where(r < .2, 1.4, 5.4) - 1.0 * q.under + .6 * q.top


@paints(51)
def sleeve(q):
    x = np.where(q.flank, q.z, q.a - AX)
    y = q.y
    t = 3.8 + 1.2 * disc(x + .2, y - 22.9, 1.35, 2.2) + 1.2 * disc(x + .35, y - 23.15, .6, 2.2) - .9 * (y < 21.75) - .8 * (y < 21.0)
    t = np.where(q.top, 5.0 + 1.0 * (np.abs(q.a - 5.4) < .7), t)
    marks = np.where(q.flank, slots(q.z, y, (-1.75, 21.5), (-.5, 21.5), (.75, 21.5)), slots(x, y, (-1.75, 21.5), (-.5, 21.5), (.75, 21.5)))
    t = np.where(q.top | q.under, t, cut_in(t, marks))
    return np.where(q.d == IN, np.minimum(t, 2.0), t) - 1.4 * q.under - .3 * (q.z > 0)


@paints(59)
def rolled(q):
    y = q.y - 20.0
    return np.select([y < .25, y < .5], [2.6, 4.8], 6.0) + .4 * q.top - 1.0 * q.under - 1.4 * (q.d == IN) - .4 * (q.d == BACK)


@paints(54)
def guard(q):
    s = np.abs(np.where(q.flank, q.z, q.a - AX))
    t = np.where(s < .5, 5.2, np.where(s < 1.0, 4.4, np.where(s < 1.4, 3.6, 2.8)))
    t = np.where((q.y > 16.5) | (q.y < 14.95) & (q.y > 14.7), np.minimum(t, 2.8), t)      # (the shade under its rolled edge, the foot of it)
    out = (q.d == FRONT) | (q.d == OUT)
    marks = np.where(out, slots(np.where(q.flank, q.z, q.a - AX) + .375, q.y, (0, 16.0), (0, 15.25)), 0)
    return cut_in(t, marks) + .8 * q.top - 1.6 * q.under - 1.0 * (q.d == IN) - .4 * (q.d == BACK)


@paints(56)
def guard_edges(q):
    y = np.where(q.y > 16, q.y - 16.75, q.y - 14.25)
    return np.where(y < .25, 2.8, 5.8) + .6 * q.top - 1.6 * q.under - .8 * (q.d == IN) - .4 * (q.d == BACK)


@paints(14)
def greave(q):
    x, behind = around(q, LX, LEGS)
    s = np.abs(x)
    t = np.where(s < .3, 5.4, np.where(s < .75, 4.6, np.where(s < 1.7, 3.8, 2.8)))
    t = np.where(q.y > np.where(q.z < 0, line(np.abs(q.a - LX), (0, 5.75), (1.5, 5.25)), 5.25) - .8, np.minimum(t, 2.8), t)
    marks = np.where(q.top | q.under | behind, 0, slots(s, q.y, (.75, 4.25), (.75, 3.5), (2.25, 4.25), (2.25, 3.5)))
    return cut_in(t, marks) + .8 * q.top - 1.6 * q.under - .8 * (q.d == IN) - .4 * behind


@paints(15)
def greave_rim(q):
    return 5.8 + .6 * q.top - 1.8 * q.under - .8 * (q.d == IN) - .4 * (q.d == BACK)


@paints(18)
def cuff(q):
    y = q.y - 2.25
    return np.where(y < .25, 2.8, 5.8) + .6 * q.top - 1.6 * q.under - .8 * (q.d == IN)


@paints(11, 53)
def wound(q):
    # red cloth wound round a limb
    r = np.floor(q.y / STEP + .01) % 3
    return np.array((1.6, 3.2, 4.4))[r.astype(int)] + .5 * q.top - 1.0 * q.under - .5 * (q.d == IN)


def stone(x, y):
    """A smooth oval stone (x, y: where on it, -1..1): dark round its rim, lit from above, a glint."""
    r = np.hypot(x, y)
    light = .5 * y + .75 * np.sqrt(np.clip(1 - r * r, 0, 1)) - .12 * x
    t = 2.0 + steps(light, .12, .42, .66, .86)
    return np.where((np.abs(x + .28) < .17) & (np.abs(y - .42) < .15), 7.0, t)


@paints(12)
def kneecap(q):
    return stone((q.a - LX) / KNEES[0][0], (q.y - KNEE_AT) / KNEES[0][1]) - 1.0 * (q.flank | q.under) + .4 * q.top


@paints(55)
def elbow_stone(q):
    return stone(q.z / .95, (q.y - 18.0) / .95) - 1.0 * (q.d != OUT) + 1.0 * q.top


def plate_place(q):
    a, u = (q.z - VOLUTE[2]) * math.cos(FLARE) + (q.a - VOLUTE[0]) * math.sin(FLARE), q.y - VOLUTE[1]
    return a, u, (q.a - VOLUTE[0]) * math.cos(FLARE) - (q.z - VOLUTE[2]) * math.sin(FLARE)


@paints(61)
def feathers(q):
    a, u, _ = plate_place(q)
    t = np.full(len(a), 3.0)
    for n in (2, 1, 0):
        b, w = feather(n, a, u)
        on = w > 0
        t = np.where(on, np.where(b < -.35 * w, 6.4, np.where(b < .35 * w, 5.0, 3.6)) - .8 * n, t)
        t = np.where(on & (b > w - .3) & (n < 2) & (u < 4.2), 1.4, t)       # the line where it lies over the next
    return t - 1.0 * (q.d == IN) + .5 * q.top - 1.0 * q.under


@paints(62)
def volute(q):
    a, u, _ = plate_place(q)
    r = np.hypot(a, u)
    # a line coiling in from its rim to its middle
    turn = (np.degrees(np.arctan2(u, a)) - 40) % 360
    coil = np.minimum(np.abs(r - (1.22 - .62 * turn / 360)), np.abs(r - (.60 - .62 * turn / 360)))
    t = np.where((coil < .13) & (r > .12) & (q.d != BACK), 1.2, np.where(u - .5 * a > -.2, 6.2, 4.8))
    return t - 1.2 * (q.d == IN) + .4 * q.top - 1.0 * q.under


@paints(71)
def throat(q):
    x = np.abs(q.a)
    front = np.where(np.abs(x - .75) < .25, 4.2, np.where(x < .5, 3.0, 2.0))
    return np.where(q.d == FRONT, front, 2.6) - 1.0 * (q.y > 24.0)


@paints(81, 82, 85)
def helm(q):
    # its sides and back: each plate between two lines bright under the line over it, darker down to the next
    side, back = q.flank, q.d == BACK
    b = np.abs(q.a)
    ends = [n[-1][1] for n in BANDS]
    lines = np.stack([np.where(back, line(b, (0, e - .25), (3.5, e)), line(q.z, *n)) for e, n in zip(ends, BANDS)])
    row = np.floor(lines / STEP + .01) - np.floor(q.y / STEP + .01)
    under = np.where(row > 0, row, 99).min(0)
    u = np.select([under < 1.5, under < 2.5, under < 3.5, under < 4.5], [6.4, 5.4, 4.6, 3.6], 3.0)
    u = np.where(under > 90, np.select([q.y > CROWN - .3, q.y > CROWN - .8, q.y > CROWN - 1.1], [6.4, 5.0, 4.2], 3.4), u)
    rim = np.select([q.z < -1, q.z < 1.75], [27.75, 27.25], 26.0)
    u = np.where(q.y < rim + .5, 3.0, u)
    u = np.where((row == 0).any(0), 0.0, u - .6 * back)
    t = np.where(side | back, u, 4.6)
    t = np.where(q.top, 6.0 - 1.0 * (b > 3.0), t)
    # the line over its crown: dark, lit on its other side
    t = np.where((back | q.top) & (b < .25), np.where(q.a > 0, 0.0, np.where(back, 5.0, 7.0)), t)
    return np.where(q.under, 1.2, t)


@paints(83)
def brow(q):
    # (its steps' sides go with what is painted before them)
    t = CAP.at(-(q.a - .125 * ((q.d == OUT) * 1.0 - (q.d == IN) * 1.0)), q.y)
    return np.where(t < 0, 4.0, t) + .8 * q.top * (t < 6) - 1.6 * q.under


@paints(84, 89)
def visage(q):
    # shaded under the line of the jaw, which rises from the chin to the ear, and under the helmet's rim
    jaw = line(q.z, (-3.25, 24.5), (-1.75, 24.5), (.5, 25.25))
    side = np.select([q.y > jaw + .9, q.y > jaw], [4.6, 3.8], 3.0)
    side = np.where(q.z > 1.25, np.minimum(side, 3.0), side)
    side = np.where(q.y > np.select([q.z < -1, q.z < 1.75], [27.25, 26.75], 25.5), side - 1.4, side)
    return np.where(q.d == FRONT, 5.0, np.where(q.d == BACK, 2.6, side)) - 1.6 * q.under + .6 * q.top


@paints(86)
def eye(q):
    return .8 + 0 * q.a


@paints(87)
def chin_stone(q):
    return 3.4 + 1.6 * q.top - 1.0 * q.under


@paints(90)
def tears(q):
    return 4.0 - 1.0 * q.flank


@paints(88)
def ear(q):
    r = np.hypot(q.z - EAR[0], q.y - EAR[1])
    return np.where(r < .3, 1.0, np.where(r < .7, 5.0, 3.4)) + .6 * q.top - 1.0 * q.under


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
    # the corners the light does not reach (a smooth shell's steps in and out are none)
    v = v - np.where(np.isin(f.piece, (2, 14, 21, 54)), 0, np.where(f.piece == 64, .25, .55)) * np.clip(1 - f.ao - .12, 0, 1)
    v = np.where((f.mat == CREAM) & (f.piece < 80), np.maximum(v, 1.0 / 7), v)
    v = np.where((f.d == DOWN) & (f.piece < 80), np.maximum(v, np.select([f.mat == CREAM, f.mat == ORANGE], [2.0 / 7, 2.0 / 7], 0.0)), v)
    level = np.clip(np.round(v * 7), 0, 7).astype(int)
    if f.s is S:
        # (its seams go on, dark, where they step aside)
        level = np.where(np.isin(f.piece, (2, 21)) & (level <= 1), level, calm(f, level, f.mat == CREAM))
    out = np.zeros((len(f), 3))
    for m, r_ in RAMP.items():
        sel = f.mat == m
        out[sel] = r_[level[sel]] * EXPOSURE
    if f.s is S:
        return np.round(out).astype(np.uint8)
    # the drawn face, on the foremost block of each place of it
    head = np.flatnonzero((f.part == HEAD) & (f.d == FRONT) & (f.z < -2.5))
    top_ = {}
    for n in head[np.argsort(-f.k[head])]:
        top_[(int(f.i[n]), int(f.j[n]))] = n
    for r, row in enumerate(DRAWN):
        for c, g in enumerate(row):
            for i in (16 + c, 15 - c):
                n = top_.get((i, int(round(CROWN / STEP)) - 1 - r))
                if n is not None and f.piece[n] in range(80, 91) and f.piece[n] != 83:
                    colour = DRAW[g] if g in DRAW else RAMP[int(f.mat[n])][int(g)]
                    if c == 0 and r < 7:                # the line down to its brow: dark, lit on its other side
                        colour = RAMP[CREAM][0 if i == 16 else 6]
                    out[n] = colour * EXPOSURE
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
    ('hide_1', 'hips', (0, 13.25, 2.5)), ('hide_1_1', 'hide_1', (0, 9.6, 2.5)),
]

if __name__ == '__main__':
    t = time.time()
    faces = Faces(S, others=over(S, M))
    full, shown = onto(M, S, faces)
    whole = Faces(M, others=full, without=shown)
    body = build(S, faces, undersides(faces, paint(faces)), NORMALS, (512, 512), more=[(M, whole, undersides(whole, paint(whole)))])
    print(write(body, SKELETON, ROOT, NAME), round(time.time() - t, 2))
