"""Gold Experience's body, sculpted out of blocks from nothing (2.228.0, user request: "이제 모든 스탠드들을 저렇게 리메이크 해줘",
after King Crimson's and Star Platinum's: tools/stand/sculpt_king_crimson.py, sculpt_star_platinum.py), after the anime's
design.

usage: python3 tools/stand/sculpt_gold_experience.py [OUT]

It writes under src/main/resources/assets/celestialfall, or under OUT (then run tools/stand/make_gold_experience.py [OUT]: its
stances are fitted to this skeleton).
"""
import math
import sys
import time
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from sculpt import (BACK, BENDS, DOWN, EXPOSURE, FRONT, IN, NORMALS, OUT, STEP, UP, Faces, Look, Part, Sculpt,  # noqa: E402
                    arm_weights, body_weights, build, carried, even, hexes, leg_weights, line, neck_weights, onto, over, poly,
                    prof, shifted, smooth, steps, undersides, write)

ASSETS = HERE.parents[1] / 'src/main/resources/assets/celestialfall'
ROOT = Path(sys.argv[1]) if len(sys.argv) > 1 else ASSETS
NAME = 'gold_experience'

# ---------------------------------------------------------------- materials
CREAM, ORANGE, PURPLE, SILVER, CLOTH, HIDE = range(1, 7)
RAMP = {
    CREAM: hexes('1c1610', '4f3a1c', '93763f', 'cba95f', 'ead083', 'f8e6a8', 'fef6d2', 'ffffff'),
    ORANGE: hexes('2c1307', '5a2a0e', '8d4a17', 'c07524', 'e6972f', 'f7b64e', 'fdd488', 'fff3d0'),
    PURPLE: hexes('130a24', '2a1450', '482583', '6a3bb4', '8b5ad8', 'ad83f0', 'd0b4fa', 'f3e9ff'),
    SILVER: hexes('1d2228', '46505a', '707d88', '9eabb4', 'c6d1d8', 'e2eaee', 'f6fafc', 'ffffff'),
    CLOTH: hexes('1d0907', '3b130e', '5f211a', '84352a', 'a44a39', 'c26450', 'dc8a72', 'f0b8a4'),
    HIDE: hexes('1a0c07', '38190d', '5a2c17', '7c4326', '9c5d37', 'b97a4d', 'd29b6b', 'e8bf95'),
}

# ---------------------------------------------------------------- the blocks
S = Sculpt(48, 136, 60, -7.5)
A, Y, Z = S.a, S.y, S.z
tube, hull = S.tube, S.hull
BODY = S.add(Part('body', body_weights, 'torso', BENDS['body'], True))
NECK = S.add(Part('neck', neck_weights, 'torso', BENDS['neck'], True))
HEAD = S.add(Part('head', carried('head'), 'head', (), True))
VEST = S.add(Part('vest', body_weights, 'torso', BENDS['body'], True))
BELT = S.add(Part('belt', carried('hips'), 'torso', (), True, sink=.001))
RING = S.add(Part('ring', carried('right_ring'), 'ring', sink=.001))
ARM = S.add(Part('arm', arm_weights, 'arm', BENDS['arm']))
SLEEVE = S.add(Part('sleeve', carried('right_arm'), 'arm'))
WING = S.add(Part('wing', carried('right_wing'), 'wing', sink=.001))
ELBOW = S.add(Part('elbow', carried({'right_arm': .5, 'right_forearm': .5}), 'arm', sink=.009))
WRAP = S.add(Part('wrap', arm_weights, 'arm', BENDS['arm']))              # (the cloth wound round an elbow or a knee bends with it)
GUARD = S.add(Part('guard', arm_weights, 'arm', BENDS['arm']))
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


# ladybirds: black heads with two pale spots, black dots on purple wing-cases that part down their middle
BUG = Art(1.5, 21.25, """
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
55555255554
.500525005.
.450525004.
..4454434..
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
U = np.abs(A - 2.0)
LEGS = (((13, 1.75), (10.75, 1.95), (8.5, 1.7), (7, 1.45), (5, 1.6), (3.5, 1.45), (2, 1.4)),      # half as wide as it is at each
        ((13, 1.8), (10.5, 2.05), (8.5, 1.8), (7, 1.5), (5.5, 1.5), (3, 1.35)),                   # height, how far it goes to the
        ((13, 2.1), (11.5, 2.1), (8.5, 1.65), (7, 1.4), (5, 1.85), (4.2, 1.8), (3, 1.4)))         # front, to the back
lw, lf, lb = (prof(Y, *p) for p in LEGS)
S.fill(tube(2.0, 0, lw, lf, lb, 4) & (Y > 1.5) & (Y < 13.25), LEG, CREAM, 1)
# the leg ends in a plain block as broad as it, no shoe
S.fill(S.box(.25, 3.75, 0, 2.5, -1.75, 1.75) & ~((U > 1.5) & (np.abs(Z) > 1.5)), FOOT, CREAM, 13)
S.fill((S.part == FOOT) & (Y < .25), FOOT, PURPLE, 17)
# the guard over its shin and its outer side, slotted: open behind and inside, where the calf shows; down over the block to a point
gw, gf = lw + .3, lf + .35
top = np.where(Z < .25, 6.0, line(Z, (.25, 6.0), (1.5, 4.5)))
shin = tube(2.0, 0, gw, gf, lb + .25, 4) & (Y > 2.25) & (Y < top) & ((Z < line(Y, (2.25, 1.25), (4, .75), (6, .25))) & (A > line(Z, (-1.0, .25), (.5, 2.0))))
S.fill(shin, SHIN, ORANGE, 14)
cuff = 2.5 - .75 * np.clip(1 - U / 1.75, 0, 1) * (Z < 0)
S.fill(tube(2.0, 0, 2.0, 2.0, 2.0, 6) & (Y > cuff) & (Y < cuff + .5) & (Y < 2.75), FOOT, ORANGE, 15)
# a ladybird on the outside of its ankle
S.fill((A > 3.5) & (A < 4.0 + STEP * (ANKLE_BUG.height(Z, Y, 2) - 1)) & (ANKLE_BUG.at(Z, Y) >= 0), FOOT, PURPLE, 16)
# the knee: a red cloth wound round it, a big purple oval before it
S.fill(tube(2.0, 0, lw + .3, lf + .3, lb + .3, 4) & (Y > 5.75) & (Y < 7.25), GARTER, CLOTH, 11)
for r, z1 in ((1.4, -2.25), (1.1, -2.5), (.7, -2.75)):
    S.fill((np.abs((A - 2.0) / r) ** 2.3 + np.abs((Y - 6.75) / (r + .2)) ** 2.3 <= 1) & (Z < -1.0) & (Z > z1), KNEE, PURPLE, 12)

# ================================================================ torso
TRUNK = (((11.5, 3.5), (13, 3.2), (15, 2.8), (16.5, 2.95), (18, 3.5), (19.5, 4.0), (21, 4.25), (22.5, 4.25), (23.5, 3.6)),
         ((11.5, 1.9), (14, 1.65), (16, 1.65), (18, 1.95), (19.5, 2.2), (21, 2.4), (22.5, 2.2), (23.5, 1.8)),
         ((11.5, 2.1), (13, 1.9), (15, 1.55), (16.5, 1.65), (18, 2.0), (19.5, 2.35), (21, 2.5), (22.5, 2.4), (23.5, 2.0)))
tw, tf, tb = (prof(Y, *p) for p in TRUNK)
S.fill(tube(0, 0, tw, tf, tb, 4.5) & (Y > 11.25) & (Y < 23.5), BODY, CREAM, 21)
S.clear((S.part == BODY) & (A < .25) & (Z > tb - .3) & (Y > 14) & (Y < 21.5))
# the ribs' two rounded plates under the vest's hem
S.fill((np.abs((A - 1.6) / 1.5) ** 3 + np.abs((Y - 18.75) / 1.0) ** 3 <= 1) & (Z < 0) & (Z > -tf - .25), BODY, CREAM, 22)

# ================================================================ the vest
# its neckline: wide between the shoulders, narrowing to a tongue over the breastbone; a thick rolled rim all along it
NECKLINE = ((-1, 21.25), (.5, 21.25), (.75, 21.5), (.75, 21.75), (1.25, 22.0), (1.75, 22.5), (2.0, 23.0), (2.25, 25), (-1, 25))
ROLL = ((-1, 20.75), (.75, 20.75), (1.25, 21.25), (1.25, 21.5), (1.75, 21.75), (2.25, 22.25), (2.5, 22.75), (2.75, 25), (-1, 25))
open_ = poly(A, Y, NECKLINE) & (Z < 0)
hem = np.where(Z < 0, 19.25 + .25 * (A < 1.75) + .25 * (A < .75), 19.0)
bust = np.clip(1 - np.abs((A - 2.15) / 2.25) ** 3 - np.abs((Y - 20.9) / 1.75) ** 3, 0, 1) > 0
high = line(A, (2.0, 24.25), (3.25, 24.0), (4.25, 23.5))
S.fill(tube(0, 0, tw + .25, tf + .25 + .25 * bust, tb + .25, 4.5) & (Y > hem) & (Y < 23.5) & ~open_, VEST, ORANGE, 31)
S.fill(hull(side=((-1.75, 23.25), (-1.5, 24.0), (-.75, 24.25), (1.25, 24.25), (2.0, 23.75), (2.5, 23.25))) & (A < 4.25) & (Y < high) & (Y > 23.25) & ~open_
       & ~tube(0, 0, 1.75, 1.6, 1.75, 4), VEST, ORANGE, 31)
# its rolled collar
roll = poly(A, Y, ROLL) & ~poly(A, Y, NECKLINE) & (Z < 0)
S.fill(roll & (Z > -tf - .75) & (Z < -tf + .5) & (Y < 23.0), VEST, ORANGE, 32)
S.fill(tube(0, 0, 2.75, 2.35, 2.5, 4) & ~tube(0, 0, 2.2, 1.85, 2.0, 4) & (Y > np.where(Z < 0, 22.75, 23.5)) & (Y < 24.5) & ~open_, VEST, ORANGE, 32)
# a ladybird on its hem under either breast
S.fill((BUG.at(A - .25, Y) >= 0) & (Z < -1.0) & (Z > -2.25 - STEP * BUG.height(A - .25, Y, 3)), VEST, PURPLE, 33)

# ================================================================ the belt, what hangs from it, and between the legs
low = np.where(Z < 0, 12.75 - .5 * np.clip(1 - A / 2.0, 0, 1), 12.75)
S.fill(tube(0, 0, 3.7, 2.25, 2.35, 4.5) & (Y > low) & (Y < low + .75), BELT, ORANGE, 41)
S.fill((np.abs(A / 1.1) ** 2.3 + np.abs((Y - 11.1) / 1.4) ** 2.3 + np.abs((Z + 1.25) / 1.4) ** 2.3 <= 1) & (Z < -1.25) & (Y < 12.25), BELT, ORANGE, 42)
# the big ladybirds on its hips, looking out to the front
HIP = np.array((3.2, 11.85, -1.0))
S.fill((np.abs((A - HIP[0]) / 1.2) ** 2.2 + np.abs((Y - HIP[1]) / 1.5) ** 2.2 + np.abs((Z - HIP[2]) / 1.4) ** 2.2 <= 1) & (A > 1.5), BELT, PURPLE, 43)
# the silver straps: from the belt's front down over the thigh, round its outside and up to the ladybird
STRAP = ((1.5, 12.9), (1.75, 12.0), (2.25, 11.0), (3.0, 10.25), (4.0, 9.9), (5.0, 9.75))
SIDE = ((-2.5, 9.75), (-1.0, 9.9), (.0, 10.5), (.25, 11.5))
S.fill((away(A, Y, STRAP) < .42) & (A < 4.75) & (Z > -2.75) & (Z < -2.25), RING, SILVER, 44)
S.fill((away(Z, Y, SIDE) < .42) & (A > 4.25) & (A < 4.75) & (Z > -2.75), RING, SILVER, 45)
S.fill(disc(A - 1.5, Y - 13.0, .5, 2.0) & (Z > -2.75) & (Z < -2.0), RING, SILVER, 46)

# ================================================================ arms
AX = 6.0
V = np.abs(A - AX)
ARMS = (((23.5, 1.4), (21.5, 1.75), (20, 1.65), (18.5, 1.4), (17.5, 1.4), (16.5, 1.6), (15.5, 1.5), (14.5, 1.3)),
        ((23.5, 1.6), (21.5, 1.85), (20, 1.8), (18.5, 1.5), (17.5, 1.45), (16.5, 1.65), (15.5, 1.5), (14.5, 1.35)))
aw, af = (prof(Y, *p) for p in ARMS)
S.fill(tube(AX, 0, aw, af, af, 4) & (Y > 13.75) & (Y < 23.5), ARM, CREAM, 50)
# the vest's short sleeve: rounded over the shoulder, a rolled band along its edge
S.fill(hull(front=((4.0, 21.0), (4.0, 23.25), (4.25, 23.75), (4.75, 24.0), (5.25, 24.25), (6.5, 24.25), (7.25, 24.0), (7.75, 23.5), (8.0, 22.75), (8.0, 21.0)),
            side=even((1.0, 24.25), (1.75, 24.0), (2.25, 23.5), (2.5, 22.75), (2.5, 21.0)),
            top=((3.75, -2.0), (4.5, -2.5), (7.25, -2.5), (8.0, -1.75), (8.0, 1.75), (7.25, 2.5), (4.5, 2.5), (3.75, 2.0))), SLEEVE, ORANGE, 51)
S.fill(hull(front=((4.0, 20.25), (4.0, 21.0), (7.75, 21.0), (7.75, 20.25)), side=even((2.25, 21.0), (2.25, 20.25)),
            top=((3.75, -1.75), (4.5, -2.25), (7.0, -2.25), (7.75, -1.5), (7.75, 1.5), (7.0, 2.25), (4.5, 2.25), (3.75, 1.75))), SLEEVE, ORANGE, 59)
# the elbow: a red cloth wound round it, a purple stone outside
S.fill(tube(AX, 0, 1.75, 1.85, 1.85, 4) & (Y > 17.25) & (Y < 18.5), WRAP, CLOTH, 52)
for r, a1 in ((1.0, AX + 2.0), (.7, AX + 2.25)):
    S.fill(disc(Z, Y - 17.875, r, 2.3) & (A > AX + 1) & (A < a1), ELBOW, PURPLE, 53)
# the forearm's guard, slotted, open inside; the rolled cuff at the wrist
S.fill(tube(AX, 0, aw + .3, af + .3, af + .3, 4) & (Y > 14.75) & (Y < 17.25) & (A > line(Y, (14.75, 5.25), (17.25, 6.0))), GUARD, ORANGE, 54)
S.fill(tube(AX, 0, 2.0, 2.2, 2.2, 6) & (Y > 14.25) & (Y < 14.75), GUARD, ORANGE, 55)
# the hand: a plain block as broad as the arm, no fingers; a ladybird on its back, four purple beads on its knuckles
S.fill(S.box(AX - 1.75, AX + 1.75, 12.0, 14.5, -2.0, 2.0) & ~((V > 1.5) & (np.abs(Z) > 1.75)), HAND, CREAM, 56)
S.fill((A > AX + 1.25) & (A < AX + 1.75 + STEP * np.minimum(HAND_BUG.height(Z, Y, 2), 2)) & (HAND_BUG.at(Z, Y) >= 0), HAND, PURPLE, 57)
for n in range(4):
    z0 = -1.75 + 1.0 * n
    S.fill(S.box(AX + 1.5, AX + 2.0, 12.0, 12.5, z0, z0 + .5), HAND, PURPLE, 58)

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
# the head: a square block, as King Crimson's is (the user, on Star Platinum's: "얼굴도 킹크림슨처럼 네모여야하지 않을까"),
# small on its shoulders; the helmet over its upper part one block thick all round, its upper edges taken off
FACE_Z, FACE_A = -3.25, 3.25
S.fill(S.box(0, FACE_A, 24.0, 28.0, FACE_Z, 3.25), HEAD, CREAM, 84)
CROWN = 31.25
RIM = np.select([Z < -1.0, Z < 1.75], [27.75, 27.25], 26.0)
edge = STEP * (Y > CROWN - .25)
S.fill((A < 3.5 - edge) & (Z > -3.5 + edge) & (Z < 3.75 - edge) & ~((A > 3.25 - edge) & ((Z < -3.25 + edge) | (Z > 3.5 - edge))) & (Y > RIM) & (Y < CROWN), HEAD, CREAM, 81)
# the face under it, a letter a block: its right half, from the middle outwards, rows down from the top (y 27.75). Per row:
# what each block is, how far it stands out of the face (blocks), what is drawn on it
#   K the dark slit  E an eye  S the face  G the stone on its chin  . left as it is
#   drawn: k ink  d dark  o olive shade  l light  the eyes: p q purple  w a spark  s S silver, dark and bright  m the lips
FACE_ART = """
KKKKKKKKKKKKK 0000000000000 kkkkkkkkkkkkk
KKKKKKKEEEKKS 0000000000000 kkkkkkkpqqkkd
KKKEEEEEEEKSS 0000000000000 kkkqpqqwqpkkd
KKEEEEEEKKSSS 1000000000010 kkpqwqqpkksSl
SKKKKKKKSSSSS 2100000000010 dkkkkkkkd.sSl
SSSSSSSSSSSSS 2100000000010 .doooood..sSl
SSSSSSSSSSSSS 2110000000010 l..ooo....sS.
SSSSSSSSSSSSS 3210000000010 ll........sS.
SSSSSSSSSSSSS 3100000000010 odo.......sS.
SSSSSSSSSSSSS 1100000000100 o........sS..
SSSSSSSSSSSSS 1000000001100 kkk.....sS..o
SSSSSSSSSSSSS 1100000011000 oo.....sS...o
GSSSSSSSSSSSS 1000000000000 ..........ooo
GGSSSSSSSSSSS 2100000000000 ..o......oooo
GGSSSSSSSSSSS 2200000000000 ..oo...oooooo
"""
FACE_TOP = 27.75
rows = [r.split() for r in FACE_ART.strip().split('\n')]
IS = {'K': (CREAM, 85), 'E': (PURPLE, 86), 'S': (CREAM, 84), 'G': (PURPLE, 87)}
for r, (reg, rel, _) in enumerate(rows):
    y1 = FACE_TOP - r * STEP
    for c, (g, h) in enumerate(zip(reg, rel)):
        if g != '.':
            S.fill(S.box(c * STEP, (c + 1) * STEP, y1 - STEP, y1, FACE_Z - int(h) * STEP, -1.75), HEAD, *IS[g])
S.fill(S.box(0, .25, 23.75, 24.0, FACE_Z - .25, -2.75), HEAD, PURPLE, 87)      # the stone hangs a little under the chin
DRAWN = [r[2] for r in rows]
DRAW = {k: hexes(v)[0] for k, v in dict(k='1c1811', d='4a3f26', o='c0ac6c', l='fcf5d2', p='7a48c8', q='a679f2', w='f3e9ff', s='707d88', S='e2eaee', m='8a5a3c').items()}
# the ears: round orange plugs under the helmet's rim
EAR = (.5, 26.25)
for r, a1 in ((1.0, 3.5), (.7, 3.75)):
    S.fill(disc(Z - EAR[0], Y - EAR[1], r, 2.2) & (A > 2.5) & (A < a1) & (S.piece != 81), HEAD, ORANGE, 88)

# ================================================================ what is not the same on both sides
# on a grid of its own: the arch on its brow (it shines on one side) and the torn hide behind its hips
M = Sculpt(28, 136, 40, -6.0, a0=-3.5)
BROW = M.add(Part('brow', carried('head'), 'head', joined='head'))
bow = np.abs(M.a / 2.0) ** 2.3 + np.clip((M.y - 27.5) / 1.75, 0, 9) ** 2.3
ring = np.abs(M.a / 2.25) ** 2.3 + np.clip((M.y - 27.5) / 2.0, 0, 9) ** 2.3
foot = 27.25 + .08 * M.a ** 2
M.fill((ring <= 1) & (M.y > foot) & (M.z < -2.5) & (M.z > -3.75), BROW, CREAM, 83)
M.fill((bow <= 1) & (M.y > foot) & (M.z < -2.5) & (M.z > -3.75 - .5 * np.clip(1 - bow, 0, 1) ** .4), BROW, CREAM, 82)


def hide_weights(p):
    t = smooth(9.0, 10.2, p[:, 1])
    return {'hide_1': t, 'hide_1_1': 1 - t}


HEM = (8.0, 7.0, 6.25, 6.75, 7.75, 7.0, 6.0, 5.25, 5.5, 6.25, 7.25, 6.5, 5.75, 5.5, 6.25, 7.0, 6.5, 7.5)
hide = M.add(Part('hide', hide_weights, 'hide', ((9.0, 10.2),)))
half = line(M.y, (13.25, 2.0), (10, 2.25), (6, 2.5))
col = np.clip(np.floor((M.a / half + 1) * 9).astype(int), 0, 17)
fold = np.sin(2 * np.pi * (M.a / half * 1.6 + .1 * np.sin(M.y * .8)))
M.fill((np.abs(M.a) < half) & (M.y < 13.25) & (M.y > np.array(HEM)[col]) & (M.z > 2.25) & (M.z < 2.75 + .25 * (fold > .1)), hide, HIDE, 91)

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
    f, b = prof(q.y, *table[1]), prof(q.y, *table[-1])
    behind = q.z > 0
    u = q.a - ca
    return u + np.where(u < 0, -1, 1) * np.clip(np.where(behind, b - q.z, q.z + f), 0, None), behind


def shine(x, y, y0, y1, at=0.0, wide=.42):
    """The light on a long smooth limb, as a cel is painted: a white streak down its middle that runs out to a point at both
    its ends, a paler band round it, shade towards its sides."""
    t = np.clip((y - y0) / (y1 - y0), 0, 1)
    w = wide * np.sqrt(np.clip(np.sin(np.pi * t), 0, 1)) * (y > y0) * (y < y1)
    d = np.abs(x - at - .25 * (t - .5))
    tone = np.where(d < w, 7.0, np.where(d < w + .32, 6.0, 5.0))
    u = x - at
    return np.select([u > 2.6, u > 1.75, u > 1.0, u < -2.1, u < -1.5, u < -.95], [2, 3, 4, 2, 3, 4], tone)


def slots(u, y, *places):
    """Short slots (where each begins and how high it is): 1 on a slot, 2 on the dark line under it, 0 elsewhere. Each is four
    blocks long and one high."""
    out = np.zeros(len(u))
    c, r = np.floor(u / STEP + .01), np.floor(y / STEP + .01)
    for begin, at in places:
        here = (c >= round(begin / STEP)) & (c < round(begin / STEP) + 4)
        out = np.where(here & (r == round(at / STEP)), 1, np.where(here & (r == round(at / STEP) - 1), 2, out))
    return out


def picture(text, top):
    """A drawing's tones as a function of (how far out, how high): a character a block, its first row's top at the height top."""
    t = np.array([[int(g) for g in r] for r in text.split()], float)

    def at(x, y):
        r, c = np.floor((top - y) / STEP + .01).astype(int), np.floor(np.abs(x) / STEP + .01).astype(int)
        return t[np.clip(r, 0, t.shape[0] - 1), np.clip(c, 0, t.shape[1] - 1)]
    return at


# its right half from the middle outwards: two rib plates, then long smooth forms down to the belt, no muscles
BELLY = picture("""
12455555543322
12566666654322
12567776665432
12556667665432
12455566665432
21234455555432
43212334455432
65432112334432
76543321122333
76542344321222
76642355443222
76642355554322
76652355554432
76652356554433
76652356554433
76652356554433
76652356554433
76652356554433
76652356554443
76642356554444
66642355554444
66542355544444
65542355543444
55432345543445
54432345433455
44322334433555
33222333334554
22222222333444
""", 19.75)
SPINE = picture("""
22233333333333
22334444433333
12345554444333
12355655444333
12356665554333
12356665555433
12356665555433
12356665555433
12356665555433
12356665554433
12356655554433
12355655544433
12355555444433
12345554444433
12345554444433
12344544443333
12334444433333
22233333333333
""", 19.25)


@paints(21, 22)
def torso(q):
    x, behind = around(q, 0, TRUNK)
    t = np.where(behind, SPINE(x * .88, q.y), BELLY(x * .88, q.y))
    t = np.where((q.y < 12.75) & ~behind, 3.6 - .6 * (np.abs(x) > 1.0), t)      # the lap
    t = np.where((q.y < 13.5) & behind, 5 - 1.0 * (np.abs(x) < .5), t)
    # inside the neckline: two cords down to the breastbone, the hollows beside them dark
    k = np.abs(np.abs(x) - .45 - .32 * (q.y - 21.0))
    t = np.where((q.y > 20.5) & ~behind, np.where(k < .22, 5.0, np.where(np.abs(x) < .45 + .32 * (q.y - 21.0), 3.0, 1.6)), t)
    return t - .9 * q.under


@paints(1)
def leg(q):
    x, behind = around(q, 2.0, LEGS)
    front = np.where(q.y > 7.5, shine(x, q.y, 7.5, 12.75, .15), shine(x, q.y, 2.5, 5.5, .1, .3))
    back = np.where(q.y > 7.5, shine(x, q.y, 7.5, 11.0, .2, .35), shine(x, q.y, 2.25, 5.75, 0, .4))
    t = np.where(behind, back - .6, front)
    t = np.where(behind & (q.y > 11.0), 5.0 - 1.0 * (x < -.8), t)
    return np.where(x < -1.6, np.minimum(t, 2.6), t) - .9 * q.under


@paints(50)
def arm_(q):
    x, behind = around(q, AX, ARMS)
    t = np.where(q.y > 17.5, shine(x, q.y, 17.75, 21.0, .2), shine(x, q.y, 14.25, 17.5, .1, .36))
    return np.where(behind, t - .6, t) - .9 * q.under


@paints(13, 56)
def block(q):
    # the plain blocks the limbs end in: light on their middle, their lower part's border running up to the corners, the
    # shade of what is over them along the top
    hand = q.y > 8
    foot = np.where(hand, 12.0, 0)
    x = np.abs(np.where(q.flank, q.z, q.a - np.where(hand, AX, 2.0)))
    y = q.y - foot
    t = np.where(y > .5 + .55 * x, 5.0, 4.0) + 1.0 * ((y > .9 + .5 * x) & (x < 1.1))
    t = np.where(y > 2.25, 3.0, t)
    end = 4.0 - 1.0 * ((x > 1.45) | (np.abs(q.z) > 1.7)) + 1.0 * ((x < .75) & (np.abs(q.z) < .9))
    t = np.where(q.under & hand, end, np.where(q.under, 2.6, t))
    return t - .9 * (hand & (q.d == IN)) - .5 * (q.d == BACK)


@paints(17)
def sole(q):
    # (its legs flung out behind it, its user looks at the soles: a paler field in a dark border)
    x, z = np.abs(q.a - 2.0), np.abs(q.z)
    return np.where(q.under, 3.0 - 1.0 * ((x > 1.45) | (z > 1.45)) + 1.0 * ((x < .75) & (z < .75)), 3.4)


def leather(t, marks):
    """Slotted leather: pale slots, a dark line under each."""
    return np.where(marks == 1, 7.0, np.where(marks == 2, .9, t))


@paints(31)
def vest(q):
    x, behind = around(q, 0, TRUNK)
    x = np.abs(x)
    front = 4.0 + 1.0 * disc(x - 2.1, q.y - 22.2, 1.5, 2.2) * (q.y > 21.75 + .3 * (x - 2.1)) + 1.0 * disc(x - 2.4, q.y - 22.6, .7, 2.2)
    front = np.where((q.y < 20.5) | (x > 4.2), 3.2, front)
    front = np.where((x < .5) & (q.y < 21.0), 2.6, front)
    front = np.where((q.y < 20.75) & (q.y > 20.0) & (x < .7 * (q.y - 20.0)), .8, front)          # the hollow under the collar
    back = 4.0 + 1.0 * disc(x - 1.8, q.y - 22.0, 1.2, 2.2) - 1.0 * (x < .25) - 1.0 * (x > 3.4)
    t = np.where(behind, back, front)
    marks = np.where(behind, slots(x, q.y, (.75, 22.75), (2.5, 22.75), (1.5, 21.75), (3.25, 21.75), (.75, 20.75), (2.5, 20.75), (1.5, 19.75), (3.25, 19.75)),
                     slots(x, q.y, (2.75, 22.75), (3.75, 21.75), (1.75, 21.75), (.5, 20.0), (4.25, 20.5)))
    marks = np.where(q.top | q.under, 0, marks)
    t = np.where((q.y < np.where(behind, 19.25, 19.5 + .25 * (q.a < 1.75) + .25 * (q.a < .75))) & ~q.under, 1.8, t)
    return np.where(q.top, 5.0, leather(t, marks)) - 1.0 * q.under


@paints(32)
def roll_(q):
    return 5.4 + 1.0 * q.top - 2.4 * q.under - 1.6 * (q.d == IN) - 1.0 * (q.d == OUT) - .4 * (q.z > 0)


def bug(art, u, y, q, out):
    t = art.at(u, y)
    t = np.where(t < 0, 2.0, t)
    return np.where(out, t, np.clip(t - 1.0, 0, 3.4)) + .4 * q.top - .6 * q.under


@paints(33)
def breast_bug(q):
    return bug(BUG, q.a - .25, q.y, q, q.d == FRONT)


@paints(43)
def hip_bug(q):
    # seen from before and outside
    a, z = q.a - HIP[0], q.z - HIP[2]
    t = HIP_BUG.at(.77 * a + .64 * z, q.y - HIP[1])
    out = .64 * a - .77 * z > -.1
    return np.where(out, np.where(t < 0, 3.0, t), 2.4) + .3 * q.top - .8 * q.under


@paints(57)
def hand_bug(q):
    return bug(HAND_BUG, q.z, q.y, q, q.d == OUT)


@paints(16)
def ankle_bug(q):
    return bug(ANKLE_BUG, q.z, q.y, q, q.d == OUT)


@paints(58)
def beads(q):
    y, z = q.y - 12.0, (q.z + 1.75) % 1.0
    return np.where(q.d == OUT, 3 + 1.5 * (y > .25) + 1.5 * ((y > .25) & (z < .25)), 3.0 + 1.0 * q.top - 1.0 * q.under)


@paints(41)
def belt(q):
    y = q.y - np.where(q.z < 0, 12.75 - .5 * np.clip(1 - q.a / 2.0, 0, 1), 12.75)
    x = np.abs(np.where(q.flank, q.z, q.a))
    return 3 + steps(y, .25, .5) + 1.0 * ((np.abs(x - .5) < .38) | (np.abs(x - 2.6) < .25)) + .6 * q.top - 1.5 * q.under


@paints(42)
def shell(q):
    x, y = q.a / 1.1, (q.y - 11.1) / 1.4
    light = .5 * y + .65 * np.sqrt(np.clip(1 - x * x - y * y, 0, 1)) - .1 * np.abs(x)
    t = 3 + steps(light, .1, .45, .75)
    marks = np.where(q.flank | q.top | q.under, 0, slots(q.a, q.y, (.25, 11.5), (.25, 10.75), (.25, 10.0)))
    return leather(t, np.where(q.a > 1.0, 0, marks)) - 1.0 * q.flank - 1.5 * q.under


@paints(44, 45)
def strap(q):
    # silver straps: a dark line along their middle, bright along their upper edge
    side = q.piece == 45
    n = np.where(side, away(q.z, q.y, SIDE), away(q.a, q.y, STRAP))
    return np.where(n < .14, 3.0, 5.4) + .8 * q.top - 1.8 * q.under - 1.2 * (q.d == IN) - .8 * (q.d == BACK)


@paints(46)
def rivet(q):
    r = np.hypot(q.a - 1.5, q.y - 13.0)
    return np.where(r < .2, 2.4, 5.8) - 1.0 * q.under + .6 * q.top


@paints(51)
def sleeve(q):
    x = np.where(q.flank, q.z, q.a - AX)
    y = q.y
    t = 4.0 + 1.0 * disc(x + .2, y - 22.9, 1.2, 2.2) + 1.0 * disc(x + .3, y - 23.2, .6, 2.2) - .9 * (y < 21.75)
    t = np.where(q.top, 5.0 + 1.0 * (np.abs(q.a - 5.4) < .7), t)
    marks = np.where(q.flank, slots(q.z, y, (-1.75, 22.25), (.5, 22.25)), slots(x, y, (-1.25, 22.25), (.5, 21.75)))
    t = np.where(q.top | q.under, t, leather(t, marks))
    return np.where(q.d == IN, np.minimum(t, 2.0), t) - 1.4 * q.under - .3 * (q.z > 0)


@paints(59)
def rolled(q):
    # the sleeve's rolled band: darker, a thin line round it every few blocks
    x = np.floor(np.where(q.flank, q.z, q.a - AX) / STEP + .01)
    return np.where(x % 4 == 0, .6, 2.0 + .7 * (q.y > 20.75)) - .8 * q.under - .8 * (q.d == IN)


@paints(54)
def guard(q):
    x, behind = around(q, AX, ARMS)
    s = np.abs(x)
    t = np.where(np.abs(x - .3) < .5, 5.2, 4.2) - 1.0 * (s > 2.6)
    t = np.where(q.y > 17.0, 5.6, t)
    marks = np.where(q.top | q.under, 0, np.where(behind, slots(x, q.y, (-.5, 16.25), (1.25, 15.5)), slots(x, q.y, (.0, 16.25), (1.5, 15.5), (2.75, 16.25), (-1.25, 15.25))))
    return leather(t, marks) + .6 * q.top - 1.5 * q.under - 1.0 * (q.d == IN) - .4 * behind


@paints(14)
def greave(q):
    x, behind = around(q, 2.0, LEGS)
    t = np.where(np.abs(x - .4) < .5, 5.2, 4.2) - 1.0 * (x > 2.2) - 1.0 * (x < -1.1)
    marks = np.where(q.top | q.under, 0, slots(x, q.y, (.75, 5.0), (-1.0, 4.5), (1.0, 3.75), (-1.0, 3.25), (2.5, 4.25)))
    return leather(t, marks) + .6 * q.top - 1.5 * q.under - 1.0 * (q.d == IN) - .4 * behind


@paints(15, 55)
def cuffs(q):
    y = np.where(q.y > 14, q.y - 14.25, 0)
    return 4.6 + 1.0 * ((q.y > 14) & (y > .25)) + .8 * q.top - 2.2 * q.under - .8 * (q.d == IN)


@paints(11, 52)
def wound(q):
    # red cloth wound round a limb: creases that slant round it
    low_ = q.y < 8
    x, behind = around(q, np.where(low_, 2.0, AX), ((), LEGS[1]) if low_.all() else ((), ARMS[1]))
    n = np.floor((q.y - np.where(low_, 5.75, 17.25)) / STEP + .01) + np.floor((np.abs(x) + 1.5) / STEP / 5) * np.where(behind, -1, 1)
    t = np.array((1.8, 3.2, 4.4))[(n % 3).astype(int)]
    return t + .5 * q.top - 1.0 * q.under - .5 * (q.d == IN)


@paints(12)
def kneecap(q):
    x, y = (q.a - 2.0) / 1.3, (q.y - 6.75) / 1.5
    d = np.hypot(x, y)
    light = .55 * y + .6 * np.sqrt(np.clip(1 - d * d, 0, 1)) - .2 * np.abs(x)
    t = 3 + steps(light, -.05, .3, .6)
    t = np.where((np.abs(x) < .22) & (np.abs(y - .42) < .16), 7.0, t)
    return np.where(d > .84, 2.0, t) - 1.0 * (q.flank | q.under) + .4 * q.top


@paints(53)
def elbow_stone(q):
    x, y = q.z / 1.0, (q.y - 17.875) / 1.0
    d = np.hypot(x, y)
    light = .55 * y + .6 * np.sqrt(np.clip(1 - d * d, 0, 1))
    return np.where(d > .8, 2.0, 3 + steps(light, .1, .45, .7)) - 1.0 * (q.d != OUT) + 1.0 * q.top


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
    front = np.where(np.abs(x - .6 - .15 * (q.y - 23)) < .22, 5.0, np.where(x < .6, 3.0, 1.6))
    return np.where(q.d == FRONT, front, 2.6) - 1.0 * (q.y > 24.5)


# the lines on the helmet. Its front, a letter a block: its right half from the middle outwards, rows down from its top (k a
# line, tones else); on its sides and behind, how high each line is at each depth
HELM_ART = """
k666666666665.
k666kkk6666666
k66k666k666666
k6k66666k66666
k6k66k66k666kk
k66kk666k6kk65
k555555kkk6655
.....55k665555
......kk555555
.......k555444
........5554kk
........5kk664
........kk6644
........444433
"""
HELM_ROWS = HELM_ART.split()
SIDES = (((-3.5, 30.125), (-2.0, 30.5), (.5, 30.625), (2.5, 30.375), (3.75, 30.0)), ((-3.5, 28.625), (-2.0, 28.95), (.5, 29.125), (2.5, 28.875), (3.75, 28.5)))
BEHIND = (((0, 29.625), (1.5, 29.7), (3.5, 30.0)), ((0, 28.0), (1.5, 28.15), (3.5, 28.5)))


@paints(81)
def helm(q):
    r, c = np.floor((CROWN - q.y) / STEP + .01).astype(int), np.floor(q.a / STEP + .01).astype(int)
    drawn = np.array([[-1 if g == '.' else 0 if g == 'k' else int(g) for g in row] for row in HELM_ROWS], float)
    t = drawn[np.clip(r, 0, drawn.shape[0] - 1), np.clip(c, 0, drawn.shape[1] - 1)]
    t = np.where(t < 0, 4.0, t)
    # its sides and back: each plate between two lines bright under the line over it, darker down to the next
    side, back = q.d == OUT, q.d == BACK
    lines = np.stack([np.where(back, line(q.a, *b), line(q.z, *s)) for s, b in zip(SIDES, BEHIND)])
    d = lines - q.y
    row = np.floor(lines / STEP + .01) - np.floor(q.y / STEP + .01)
    under = np.where(row > 0, row, 99).min(0)                    # how many blocks under the line over it
    u = np.where(under < 2.5, 6.0, np.where(under < 5, 5.0, 4.0))
    u = np.where(d.max(0) < 0, 5.0, u)                          # over them all
    u = np.where(q.y < np.select([q.z < -1, q.z < 1.75], [28.25, 27.75], 26.5), 3.0, u)
    u = np.where((row == 0).any(0), 0.0, u - 1.0 * back)
    t = np.where(side | back, u, t)
    t = np.where(back & (q.a < .25), 0.0, t)
    t = np.where(q.top, np.where(q.a < .25, 0.0, 6.0 - 1.0 * (q.a > 3.0)), t)
    return np.where(q.under, 1.0, t)


@paints(83)
def arch_line(q):
    return 0.0 * q.a


@paints(82)
def arch(q):
    # polished: a white streak down its one side, shade down the other, a rim round it
    b = np.abs(q.a / 2.0) ** 2.3 + np.clip((q.y - 27.5) / 1.75, 0, 9) ** 2.3
    t = np.full(len(b), 5.0)
    t = np.where((q.a > .5) & (q.a < 1.25) & (q.y < 28.75 - .25 * (np.abs(q.a - .875) > .25)), 7.0, t)
    t = np.where((q.a > .25) & (q.a < 1.5) & (q.y < 29.0) & (t < 7), 6.0, t)
    t = np.where(q.a < -.75, 4.0, t)
    t = np.where(q.a < -1.25, 3.0, t)
    rim = b > .7
    t = np.where(rim, np.where(q.a > -.75, 6.0, 4.0), t)
    return np.where(q.under, 1.6, t) + .3 * q.top


@paints(85)
def ink(q):
    return np.zeros(len(q.a))


@paints(84)
def visage(q):
    # shaded under the line of the jaw, which rises from the chin to the ear, and under the helmet's rim
    jaw = line(q.z, (-3.25, 24.75), (-1.75, 24.75), (.5, 25.5))
    side = np.select([q.y > jaw + .9, q.y > jaw], [4.6, 3.6], 2.6)
    side = np.where(q.z > 1.25, np.minimum(side, 3.0), side)
    side = np.where(q.y > np.select([q.z < -1, q.z < 1.75], [27.25, 26.75], 25.5), side - 1.4, side)
    return np.where(q.d == FRONT, 5.0, np.where(q.d == BACK, 2.6, side)) - 1.6 * q.under


@paints(86)
def eye(q):
    return 3.0


@paints(87)
def chin_stone(q):
    y = q.y - 24.0
    t = np.where((q.a < .25) & (y > .0), 4.6, 3.0) - 1.0 * (y < .0)
    return np.where((q.a < .25) & (y > .25) & (y < .5) & (q.d == FRONT), 6.6, t) - 1.0 * q.under + .4 * q.top


@paints(88)
def ear(q):
    r = np.hypot(q.z - EAR[0], q.y - EAR[1])
    return np.where(r < .3, 1.0, np.where(r < .7, 4.8, 3.0)) + .6 * q.top - 1.0 * q.under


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
        v[sel] = np.broadcast_to(PAINTER[piece](look), len(sel)) / 7
    v = v - .55 * np.clip(1 - f.ao - .12, 0, 1)                   # the corners the light does not reach
    out = np.zeros((len(f), 3))
    for m, ramp in RAMP.items():
        sel = f.mat == m
        i = np.clip(np.round(v[sel] * (len(ramp) - 1)), 0, len(ramp) - 1).astype(int)
        out[sel] = ramp[i] * EXPOSURE
    if f.s is not S:
        return np.round(out).astype(np.uint8)
    # the drawn face, on the foremost block of each place of it
    head = np.flatnonzero((f.part == HEAD) & (f.d == FRONT) & (f.z < -2.5))
    top_ = {}
    for n in head[np.argsort(-f.k[head])]:
        top_[(int(f.i[n]), int(f.j[n]))] = n
    for r, row in enumerate(DRAWN):
        for c, g in enumerate(row):
            n = top_.get((c, int(round(FACE_TOP / STEP)) - 1 - r))
            if g != '.' and n is not None and f.piece[n] in (84, 85, 86, 87):
                out[n] = DRAW[g] * EXPOSURE
    return np.round(out).astype(np.uint8)


SKELETON = [
    ('root', None, (0, 0, 0)), ('hips', 'root', (0, 13, 0)), ('torso', 'hips', (0, 15.6, 0)), ('chest', 'torso', (0, 19, 0)),
    ('neck', 'chest', (0, 24, 0)), ('head', 'neck', (0, 24.2, 0)),
    ('right_arm', 'chest', (-AX, 22, 0)), ('right_forearm', 'right_arm', (-AX, 18, 0)), ('right_hand', 'right_forearm', (-AX, 14.5, 0)),
    ('left_arm', 'chest', (AX, 22, 0)), ('left_forearm', 'left_arm', (AX, 18, 0)), ('left_hand', 'left_forearm', (AX, 14.5, 0)),
    ('right_wing', 'right_arm', (-VOLUTE[0], VOLUTE[1], VOLUTE[2])), ('left_wing', 'left_arm', tuple(VOLUTE)),
    ('right_leg', 'hips', (-2, 12, 0)), ('right_shin', 'right_leg', (-2, 6, 0)),
    ('left_leg', 'hips', (2, 12, 0)), ('left_shin', 'left_leg', (2, 6, 0)),
    ('right_ring', 'hips', (-1.75, 13.0, -2.5)), ('left_ring', 'hips', (1.75, 13.0, -2.5)),
    ('hide_1', 'hips', (0, 13.25, 2.5)), ('hide_1_1', 'hide_1', (0, 9.6, 2.5)),
]

if __name__ == '__main__':
    t = time.time()
    faces = Faces(S, others=over(S, M))
    full, shown = onto(M, S, faces)
    whole = Faces(M, others=full, without=shown)
    print(len(faces), len(whole), 'faces', round(time.time() - t, 2))
    body = build(S, faces, undersides(faces, paint(faces)), NORMALS, (512, 512), more=[(M, whole, undersides(whole, paint(whole)))])
    print(write(body, SKELETON, ROOT, NAME), round(time.time() - t, 2))
