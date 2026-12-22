"""Stone Free's body, sculpted out of blocks from nothing (2.230.0, user request: "스톤프리도 저렇게 리메이크 해줘", "본떠서
만들어줘", after King Crimson's, Star Platinum's, Gold Experience's and Crazy Diamond's: tools/stand/sculpt_king_crimson.py
and the others), after the anime's design. The model the user made (tools/stand/import_stone_free.py) is its skin "픽셀".
Gone over once more in 2.230.1 (user request: "골익하고 스톤프리만 이상하네"; of a photo of it the user picked "이마와 고글",
"온통 파란 몸" and "가슴 밑의 겹친 줄"): a dark cap over a plain brow, sharp goggles, navy shades and more of its grey, one
smooth breastplate.

usage: python3 tools/stand/sculpt_stone_free.py [OUT]

It writes under src/main/resources/assets/celestialfall, or under OUT: the skeleton, the body, the texture, and what the
thread its right arm runs out on is laid out by (stands/stone_free_threads.json, client StoneThreads). Then run
tools/stand/make_stone_free.py, which measures where this body is in each stance.

Its joints are the user's model's own (their names, where they are), so the same stances turn either body and their fists
are in the same places; its fingers and feet have no bones here: a limb ends in a plain block, as the other stands' do.
"""
import json
import sys
import time
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from sculpt import (BACK, BENDS, DOWN, EXPOSURE, FRONT, IN, NORMALS, OUT, STEP, UP, Faces, Look, Part, Sculpt,  # noqa: E402
                    arm_weights, build, calm, carried, hexes, line, plate, poly, prof, smooth, steps, undersides, write)

ASSETS = HERE.parents[1] / 'src/main/resources/assets/celestialfall'
ROOT = Path(sys.argv[1]) if len(sys.argv) > 1 else ASSETS
NAME = 'stone_free'

# ---------------------------------------------------------------- materials
BLUE, RIB, STONE, GREEN, GOLD = range(1, 6)
RAMP = {
    BLUE: hexes('050c24', '0b2350', '14458a', '1f6cb8', '3398da', '58c0f2', '9fe8fd', 'f4fdff'),
    RIB: hexes('0d0f18', '1f2333', '3b4158', '626b86', '8f99b2', 'bcc5d6', 'e2e8f0', 'ffffff'),
    STONE: hexes('100e18', '221f2e', '3d394d', '5e596f', '858094', 'aba7b8', 'd0cedb', 'f5f5fa'),
    GREEN: hexes('04140c', '0a3018', '10612e', '1b9746', '3ec657', '86e860', 'ccfa90', 'fcffe4'),
    GOLD: hexes('3a1c08', '6b3a10', 'a5651a', 'd99a2b', 'f5c445', 'ffe27a', 'fff3b8', 'fffce6'),
}

# ---------------------------------------------------------------- the blocks
S = Sculpt(40, 128, 52, -6.5)
A, Y, Z = S.a, S.y, S.z
tube, hull = S.tube, S.hull


# what carries its parts: the user's model's joints (hips "body" 12 up, "waist" 14.07, "chest" 18.2, neck 23.64, head 24.45)
def body_weights(p):
    y = p[:, 1]
    t1, t2 = smooth(12.6, 15.4, y), smooth(16.6, 19.8, y)
    return {'body': 1 - t1, 'waist': t1 * (1 - t2), 'chest': t1 * t2}


def neck_weights(p):
    y = p[:, 1]
    t1, t2 = smooth(22.6, 23.8, y), smooth(23.8, 24.8, y)
    return {'chest': 1 - t1, 'neck': t1 * (1 - t2), 'head': t1 * t2}


def leg_weights(p):
    y = p[:, 1]
    hp, k = smooth(10.4, 12.0, y), smooth(4.4, 7.6, y)
    return {'body': hp, 'right_leg': (1 - hp) * k, 'right_shin': (1 - hp) * (1 - k)}


BODY = S.add(Part('body', body_weights, 'torso', ((12.6, 15.4), (16.6, 19.8)), True))
NECK = S.add(Part('neck', neck_weights, 'torso', BENDS['neck'], True))
HEAD = S.add(Part('head', carried('head'), 'head', (), True))
EYES = S.add(Part('eyes', carried('eyes'), 'head', (), True, True))         # its goggles' lenses: they shine in the dark
ARM = S.add(Part('arm', arm_weights, 'arm', BENDS['arm'], joined='arm'))            # (its strong punch parts it at the elbow and
FOREARM = S.add(Part('forearm', arm_weights, 'arm', BENDS['arm'], joined='arm'))    # runs it out on a thread: two parts, one body)
PAD = S.add(Part('pad', carried('right_arm'), 'arm', sink=.001))
CUFF = S.add(Part('cuff', carried('right_forearm'), 'arm'))
HAND = S.add(Part('hand', carried('right_hand'), 'arm'))
LEG = S.add(Part('leg', leg_weights, 'leg', BENDS['leg']))
KNEE = S.add(Part('knee', carried({'right_leg': .5, 'right_shin': .5}), 'leg', sink=.009))
FOOT = S.add(Part('foot', carried('right_shin'), 'leg'))


def before(a, y, z, ca, table):
    """Where round a limb each place is: from the middle of its front (its back, behind) out to its sides, over 0 the outer
    one, a block on for a block along, whichever way its steps go (what lies over the limb counts as the place under it)."""
    w, f, b = (prof(y, *p) for p in table)
    u = a - ca
    return np.clip(u, -w, w) + np.where(u < 0, -1, 1) * np.clip(np.where(z > 0, b - z, z + f), 0, None)


def beside(a, y, z, ca, table):
    """The same from the middle of its outer side, backwards."""
    w, f, b = (prof(y, *p) for p in table)
    return np.clip(z, -f, b) + np.where(z < 0, -1, 1) * np.clip(w - (a - ca), 0, None)


def oval(u, v, ru, rv, n=2.3):
    return np.abs(u / ru) ** n + np.abs(v / rv) ** n <= 1


def window(part, piece, ca, table, n, way, cu, cv, ru, rv):
    """An oval opening in a limb's blue skin, a block deep, the ribbed flesh in it (two blocks of it: farther in the limb is
    what it was, where it shows, at its other side, between it and the trunk)."""
    w, f, b = (prof(Y, *p) for p in table)
    on = oval(way(A, Y, Z, ca, table) - cu, Y - cv, ru, rv) & (S.part == part)
    under = tube(ca, 0, w - .25, f - .25, b - .25, n)
    S.clear(on & ~under)
    S.fill(on & under & ~tube(ca, 0, w - .75, f - .75, b - .75, n), part, RIB, piece)


def studs(part, on, way, places, piece=99):
    """Studs, two blocks across and one high, on the blocks of a part: their lower inner corner each (across, up), on its
    front, its back or its outer side; none where the ground under it is not level or not of the pieces on."""
    for u, y in places:
        j = int(round(y / STEP))
        if way == OUT:
            k = int(round((u - S.z0) / STEP))
            lay = S.part[:, j:j + 2, k:k + 2].reshape(S.shape[0], -1)
            top = np.where((lay == part).any(0), S.shape[0] - 1 - (lay == part)[::-1].argmax(0), -1)
            if top.min() < 0 or top.min() != top.max() or not np.isin(S.piece[top[0], j:j + 2, k:k + 2], on).all():
                continue
            at = np.s_[top[0] + 1:top[0] + 2, j:j + 2, k:k + 2]
        else:
            i = int(round(u / STEP))
            lay = (S.part[i:i + 2, j:j + 2, :] == part).reshape(-1, S.shape[2])
            top = np.where(lay.any(1), lay.argmax(1) if way == FRONT else S.shape[2] - 1 - lay[:, ::-1].argmax(1), -1)
            if top.min() < 0 or top.min() != top.max() or not np.isin(S.piece[i:i + 2, j:j + 2, top[0]], on).all():
                continue
            k = top[0] + (-1 if way == FRONT else 1)
            at = np.s_[i:i + 2, j:j + 2, k:k + 1]
        S.part[at], S.mat[at], S.piece[at], S.soft[at] = part, BLUE, piece, True


# ================================================================ legs
LX = 2.0
U = np.abs(A - LX)
LEGS = (((13, 1.95), (11, 2.0), (9.5, 1.85), (8, 1.65), (6.75, 1.55), (5.5, 1.55), (4.25, 1.6), (3, 1.4), (2, 1.4)),   # half as wide as it is
        ((13, 1.9), (11, 2.1), (9.5, 2.0), (8, 1.75), (6.5, 1.55), (5, 1.5), (3, 1.35)),                              # at each height, how far
        ((13, 2.0), (11.5, 2.15), (9.5, 1.95), (8, 1.6), (6.75, 1.4), (5.25, 1.85), (4.25, 1.85), (3, 1.45)))          # to the front, to the back
lw, lf, lb = (prof(Y, *p) for p in LEGS)
S.fill(tube(LX, 0, lw, lf, lb, 5) & (Y > 1.5) & (Y < 13.0), LEG, BLUE, 1)
CALF, THIGH = (.1, 4.75, 1.4, 1.5), (-1.9, 9.7, 1.7, 1.5)          # the ovals on its outer side: their middle (round it, up), how far they reach
for at in (CALF, THIGH):
    window(LEG, 2, LX, LEGS, 5, beside, *at)
# the knee: a six-sided plate standing out before it on a darker one
HEX = ((0, 8.0), (1.25, 7.25), (1.25, 5.75), (0, 5.0))
knee = poly(U, Y, HEX)
S.fill(poly(U, Y, [(x + .25 * (x > 0), y + (.25 if y > 6.5 else -.25)) for x, y in HEX]) & (Z < -1.0) & (Z > -2.0), KNEE, BLUE, 11)
S.fill(knee & (Z < -1.0) & (Z > -2.5), KNEE, BLUE, 12)
# the leg ends in a plain block as broad as it, no shoe; the trouser's end over it, down to a point before and behind
S.fill(S.box(LX - 1.5, LX + 1.5, 0, 2.5, -1.75, 1.75), FOOT, RIB, 13)
S.fill((S.part == FOOT) & (Y < .25), FOOT, RIB, 14)
HEM = ((0, 1.0), (1.75, 2.0))
hem = np.where((Z < -1.5) | (Z > 1.5), line(U, *HEM), 2.0)
S.fill(S.box(LX - 1.75, LX + 1.75, 0, 3.25, -2.0, 2.0) & ~((U > 1.5) & (np.abs(Z) > 1.75)) & (Y > hem), FOOT, BLUE, 15)

# ================================================================ torso
TRUNK = (((10.5, 3.9), (11.5, 4.0), (13, 3.6), (14.5, 2.9), (15.5, 2.75), (17, 3.0), (18.5, 3.55), (20, 3.9), (21.5, 3.9), (23, 3.5), (23.75, 3.0)),
         ((10.5, 2.0), (11.5, 2.15), (13, 2.05), (15.5, 1.65), (17, 1.75), (18.5, 1.9), (20, 2.0), (22, 1.9), (23.75, 1.4)),
         ((10.5, 2.1), (11.5, 2.15), (13, 1.9), (15.5, 1.5), (17, 1.65), (18.5, 1.9), (20.5, 2.1), (22.5, 2.0), (23.75, 1.6)))
tw, tf, tb = (prof(Y, *p) for p in TRUNK)
trunk = tube(0, 0, tw, tf, tb, 4.5)
# its lower edge: a point between the legs, up over the hips; behind, a flatter one
VEE, SEAT = ((0, 9.75), (.75, 10.25), (3.0, 12.25), (4.25, 13.0)), ((0, 10.75), (1.0, 11.0), (3.0, 12.25), (4.25, 13.0))
low = np.where(Z < 0, line(A, *VEE), line(A, *SEAT))
S.fill(trunk & (Y > low) & (Y < 23.75), BODY, BLUE, 21)
S.fill((Y > 23.5) & (Y < line(A, (1.5, 24.75), (2.75, 24.25), (3.5, 23.75))) & (A < 3.5) & (Z > -1.25) & (Z < 1.75), BODY, BLUE, 21, over=False)
# the breastplate, one smooth plate rounded out of its chest, its lower edge an arch (the user, on the two more edges that
# lay under it: '가슴 밑의 겹친 줄'); behind, its lower edge flatter
ARCH, BEHIND = ((0, 18.75), (1.5, 18.5), (3.0, 18.0), (4.5, 17.25)), ((0, 18.25), (1.5, 18.0), (3.0, 17.5), (4.5, 16.75))
S.fill(tube(0, 0, tw + .25, tf + .25, tb + .25, 4.5) & (Y > line(A, *BEHIND)) & (Y < 23.25) & (Z > 0), BODY, BLUE, 24)
rise = prof(Y, (17.25, .45), (18.75, .6), (20.2, .95), (21.4, 1.25), (22.4, .85), (23.25, .35)) * np.clip(1.15 - np.abs(A / 4.4) ** 3, 0, 1)
S.fill(tube(0, 0, tw + .5, tf + rise, tb + .25, 4.5) & (Y > line(A, *ARCH)) & (Y < 23.25) & (Z < 0), BODY, BLUE, 22)
COLLAR = ((0, 22.0), (.25, 22.0), (2.0, 23.5), (4.0, 24.0))
cl = line(A, *COLLAR)
S.clear((S.part == BODY) & (Z < 0) & (Y > cl) & (A < 2.25))
S.fill(trunk & (Z < 0) & (Y > cl - .25) & (Y < 23.75) & (A < 2.25), BODY, RIB, 27, over=False)
S.fill((Z > -tf - rise - .25) & (Z < 0) & (Y > cl - .5) & (Y <= cl) & (A < 2.5), BODY, BLUE, 26)
S.fill(tube(0, .1, 2.6, 2.4, 2.4, 4) & ~tube(0, .1, 2.0, 1.75, 1.85, 4) & (Y > np.where(Z < 0, cl - .5, 23.5)) & (Y < np.where(Z < 0, np.minimum(cl, 24), 24.25)), BODY, BLUE, 26)
# its flanks: the ribbed flesh between the plates before and behind, from under the breastplate down to its hips
SEAM = ((13.0, 1.5), (14.5, 1.9), (18.5, 2.75))             # where the plate down its belly ends (height, across)
flank_ = (S.piece == 21) & (A > np.where(Z < 0, line(Y, *SEAM), line(Y, (13.5, 2.0), (18.5, 2.0)))) & (Y > line(A, (1.5, 13.0), (3.0, 13.5)))
S.mat[flank_], S.piece[flank_] = RIB, 28
# behind: a ribbed oval on either shoulder blade
BACK_OVAL = (2.0, 20.9, 1.2, 1.75)
back = oval(A - BACK_OVAL[0] + .22 * (Y - BACK_OVAL[1]), Y - BACK_OVAL[1], BACK_OVAL[2], BACK_OVAL[3]) & (Z > 0) & (S.part == BODY)
S.clear(back & ~trunk)
S.fill(back & trunk & (Z > .5), BODY, RIB, 25)
# ================================================================ arms
AX = 5.5
V = np.abs(A - AX)
ARMS = (((23.5, 1.2), (22.0, 1.4), (20.5, 1.55), (18.75, 1.4), (18.0, 1.4), (16.75, 1.65), (15.5, 1.55), (14.25, 1.4)),
        ((23.5, 1.3), (22.0, 1.6), (20.5, 1.7), (18.75, 1.55), (18.0, 1.55), (16.75, 1.7), (15.5, 1.6), (14.25, 1.4)),
        ((23.5, 1.3), (22.0, 1.6), (20.5, 1.7), (18.75, 1.55), (18.0, 1.55), (16.75, 1.7), (15.5, 1.6), (14.25, 1.4)))
aw, af, ab = (prof(Y, *p) for p in ARMS)
S.fill(tube(AX, 0, aw, af, ab, 5) & (Y > 13.75) & (Y < 23.5), ARM, BLUE, 40)
TOP = 20.0                          # over this its dark ribbed sleeve, up under the stone
S.fill((S.part == ARM) & (Y > TOP), ARM, RIB, 42)
UPPER, FORE = (-1.5, 18.75, 1.6, .75), (-1.5, 16.5, 1.6, 1.25)      # the ovals on their outer sides, round to where they are seen from before
window(ARM, 41, AX, ARMS, 5, beside, *UPPER)
window(ARM, 41, AX, ARMS, 5, beside, *FORE)
CUT = 18.0
S.part[(S.part == ARM) & (Y < CUT)] = FOREARM
# the fist: a plain block as broad as the arm, no fingers: its end ribbed, four gold studs over that on the back of it;
# the glove's end over it, down to a point
S.fill(S.box(AX - 1.5, AX + 1.5, 12.0, 14.5, -1.75, 1.75), HAND, BLUE, 51)
S.fill((S.part == HAND) & (Y < 13.25), HAND, RIB, 52)
for n in range(4):
    z0 = -1.75 + 1.0 * n
    S.fill(S.box(AX + 1.5, AX + 1.75, 12.75, 13.25, z0, z0 + .5), HAND, GOLD, 53)
WRIST = ((0, 13.5), (1.75, 14.25))
wrist = np.where(A > AX + 1.5, line(np.abs(Z), *WRIST), 14.25)
S.fill(S.box(AX - 1.75, AX + 1.75, 13.0, 15.0, -2.0, 2.0) & ~((V > 1.5) & (np.abs(Z) > 1.75)) & (Y > wrist), CUFF, BLUE, 45)

# ================================================================ the shoulders' stones
STONE_AT, STONE_R = (6.0, 22.5, 0.0), (2.3, 1.85, 2.5)
stone = sum(np.abs((x - c) / r) ** 2.7 for x, c, r in zip((A, Y, Z), STONE_AT, STONE_R)) <= 1
S.fill(stone & (Y > 21.0) & (Y < 24.25) & (A > 3.75), PAD, STONE, 61)

# ================================================================ neck and head
THROAT = 24.0
# its throat: the ribbed flesh in its open collar, over it the blue skin its head stands on
neck = tube(0, .1, 1.7, 1.6, 1.75, 5)
S.fill(neck & (Y > 22.0) & (Y < THROAT), NECK, RIB, 71, over=False)
S.fill(neck & (Y > THROAT) & (Y < 25.5), NECK, BLUE, 72, over=False)
# the head: a square block, as King Crimson's is, small on its shoulders (the user: too big, at seven units across); nothing
# standing on it: its steel bands lie level with its crown, and stand out, a block, only behind
SIDE_A, FACE_Z, BACK_Z, CHIN, CROWN, EAR_Z = 3.0, -2.75, 3.0, 25.0, 31.25, .25
corner = (A > SIDE_A - .25) & (Z > BACK_Z - .25)
S.fill(S.box(0, SIDE_A, CHIN, CROWN, FACE_Z, BACK_Z) & ~corner, HEAD, BLUE, 81)
# the face, a letter a block: its right half, from the middle outwards, rows down from the top (CROWN). Per row: what each
# block is, how far it stands out of the face (blocks), its tone
#   C the dark cap over the top of its head  B its brow, F its face  G the goggles' frame, L their lenses   tones: 0..7 of
#   its colours
FACE_ART = """
CCCCCCCCCCCC 111111111111 211121112111
CCCCCCCCCCCC 111111111111 211121112111
BBBBBCCCCCCC 000001111111 555552112111
BBBBBBBBCCCC 000000001111 666555552111
BBBBBBBBBCCC 000000000111 666655554111
BBBBBBBBBBCC 000000000011 555555554421
BBBBBBBBBBCC 111100000011 666655544421
BBBBBBBBBBBC 111111100001 255566655431
BBBBBBBBBGGG 111111111333 122255666333
BBBBBBGGGGLG 111111333333 101122333231
BBBGGGGLLLLG 111333333333 500233345431
GGGGLLLLLLLG 233333333333 122233566420
GGGLLLLLLLGG 333333333333 111267754310
FFGLLLLLLGGF 223333333330 641266543112
FFGGLLLGGGFF 223333333300 751123211122
FFFGGGGFFFFF 222333300000 754000022333
FFFFFFFFFFFF 321000000000 764333333443
FFFFFFFFFFFF 321000000000 764444444443
FFFFFFFFFFFF 210000000000 214444444432
FFFFFFFFFFFF 100000000000 444444444432
FFFFFFFFFFFF 111000000000 001344444322
FFFFFFFFFFFF 111000000000 665344443221
FFFFFFFFFFFF 100000000000 333444432211
FFFFFFFFFFFF 111000000000 555544322111
FFFFFFFFFFFF 111000000000 444433221111
"""
rows = [r.split() for r in FACE_ART.strip().split('\n')]
assert all(len(x) == SIDE_A / STEP for r in rows for x in r) and len(rows) == round((CROWN - CHIN) / STEP), [[len(x) for x in r] for r in rows]
IS = {'B': (BLUE, 82), 'F': (BLUE, 83), 'C': (RIB, 84), 'G': (GREEN, 86), 'L': (GREEN, 87)}
S.clear((S.part == HEAD) & (Z < FACE_Z + .25))
for r, (reg, rel, _) in enumerate(rows):
    y1 = CROWN - r * STEP
    for c, (g, h) in enumerate(zip(reg, rel)):
        S.fill(S.box(c * STEP, (c + 1) * STEP, y1 - STEP, y1, FACE_Z - int(h) * STEP, FACE_Z + .25), HEAD, *IS[g])
DRAWN = [r[2] for r in rows]
# the cap goes on round it, down to the ears and the nape; the bands over the crown and down behind; the goggles' sides back to
# the ears
CAP = ((FACE_Z, CROWN - 1.25), (-1.0, CROWN - 1.5), (EAR_Z - 1.5, CROWN - 1.75), (EAR_Z + 1.5, CROWN - 2.75), (BACK_Z, CROWN - 4.0))      # (its edge along the side)
cap = (S.piece == 81) & (Y > np.where(Z > BACK_Z - .5, CROWN - 4.0 - .75 * np.clip(1 - A / 1.5, 0, 1), line(Z, *CAP)))
S.mat[cap], S.piece[cap] = RIB, 84
BANDS = ((1.25, 2.0, CROWN - 3.5),)        # either side, from where to where across, how far down it comes behind
for a0, a1, y0 in BANDS:
    S.fill((A > a0) & (A < a1) & (Y > CROWN - .25) & (Y < CROWN) & (Z > FACE_Z) & (Z < BACK_Z), HEAD, RIB, 85)       # (level with it)
    S.fill((A > a0) & (A < a1) & (Y > y0) & (Y < CROWN) & (Z > BACK_Z - .25) & (Z < BACK_Z + .25), HEAD, RIB, 85)
EAR = (CROWN - 3.25, EAR_Z)        # (its middle: y, z)
S.fill((A > SIDE_A) & (A < SIDE_A + .25) & (Y > EAR[0] - .25) & (Y < EAR[0] + .25) & (Z > FACE_Z - .75) & (Z < EAR[1]), HEAD, GREEN, 86)
# its ears: a round plate either side and a short bolt standing out of it
S.fill(oval(Y - EAR[0], Z - EAR[1], 1.3, 1.3, 2) & (A > SIDE_A - .25) & (A < SIDE_A + .25), HEAD, BLUE, 91)
S.fill(oval(Y - EAR[0], Z - EAR[1], .9, .9, 2) & (A > SIDE_A) & (A < SIDE_A + .75), HEAD, BLUE, 92)

# ================================================================ the studs
# (a thigh's topmost low enough that a lifted one's do not sink into the crease of its hip)
studs(LEG, (1,), FRONT, [(2.75, 9.75), (1.75, 9.0), (1.0, 4.25), (2.5, 4.25)])
studs(LEG, (1,), BACK, [(2.5, 9.75), (1.0, 8.5), (2.5, 7.25), (1.75, 5.0)])
studs(LEG, (1,), OUT, [(.75, 10.5), (.75, 8.75)])
studs(BODY, (21,), FRONT, [(1.0, y) for y in (17.0, 15.5, 14.0)] + [(2.5, 12.75), (3.0, 11.75)])
studs(BODY, (21,), BACK, [(1.0, y) for y in (16.0, 14.25, 12.5)] + [(2.75, 12.75)])
for way in (FRONT, BACK):
    studs(ARM, (40,), way, [(4.75, 19.25), (5.75, 18.5)])
    studs(FOREARM, (40,), way, [(4.75, 17.0), (5.75, 16.0)])
studs(HEAD, (81,), OUT, [(-1.75, CROWN - 2.25), (-1.5, CROWN - 4.75), (2.0, CROWN - 4.75)])

PAINTER = {}        # per piece: its tones, 0 (its ramp's darkest) to 7


def paints(*pieces):
    def put(fn):
        for p in pieces:
            PAINTER[p] = fn
        return fn
    return put


def around(q, ca, table):
    """Where round a limb each face is (before), and whether it is behind."""
    return before(q.a, q.y, q.z, ca, table), q.z > 0


SIDE = .6                     # how far the form under a face has to look sideways for the face to be on a limb's side


def forms(u, y, *shapes):
    """Smooth round forms (the middle of each, how far it reaches: u, y), as a taut skin over them shines: the light on the
    foremost, shade between them."""
    f = np.stack([1 - ((u - cu) / ru) ** 2 - ((y - cy) / ry) ** 2 for cu, cy, ru, ry in shapes])
    n = f.argmax(0)
    cu, cy, ru, ry = np.array(shapes, float).T[:, n]
    x, h = np.clip((u - cu) / ru, -1, 1), np.clip((y - cy) / ry, -1, 1)
    light = .55 * h + .62 * np.sqrt(np.clip(1 - x * x - h * h, 0, 1)) - .12 * np.abs(x)
    return np.select([light > .82, light > .5, light > .1, light > -.12], [6, 5, 4, 2], 1.0)


def gloss(u, y, y0, y1, at=0.0, wide=.3):
    """The light on a limb in glossy skin, from y0 to y1 up: a pale streak down it that runs out to a point at both its ends,
    blue beside it, navy towards its sides, and at the very edge a thin blue again."""
    t = np.clip((y - y0) / (y1 - y0), 0, 1)
    w = wide * np.sqrt(np.clip(np.sin(np.pi * t), 0, 1)) * (y > y0) * (y < y1)
    d = u - at - .3 * (t - .5)
    lit = np.select([np.abs(d) < w, np.abs(d) < w + .4], [6, 5], 4.0)
    return np.select([d > 2.3, d > 1.55, d > 1.2, d < -1.9, d < -1.2, d < -.9], [3, 1.4, 3, 1, 2, 3], lit)


def flank(q, t, ca, *shapes):
    """The same forms on a limb's outer side, in a little shade; its inner side darker. (The sides of the shallow steps its
    front and its back are made of are as light as those: seen past them from ahead they were dark flecks. And what lies
    level on a step of its outer side is as light as that side: it was a dark hairline across its forearm.)"""
    aside = q.side > SIDE
    t = np.where(((q.d == OUT) | q.top & (q.a > ca)) & aside, np.maximum(forms(q.z, q.y, *shapes) - .6, 1.0), t)
    return np.where((q.d == IN) & aside, 1.4, t) - .9 * q.under


def seat(a, y):
    """The smooth plate over its seat, in one with its lower back, the same on the trunk's blocks and the thighs' that lie
    among them; its lower edge."""
    return np.where(y - line(a, *SEAT) < .3, 2.0, np.select([a < 2.25, a < 3.0, a < 3.5], [4.0, 3.0, 2.0], 1.0))


@paints(1)
def leg(q):
    x, behind = around(q, LX, LEGS)
    front = np.where(q.y > 6.5, gloss(x, q.y, 8.0, 12.5, .1, .34), gloss(x, q.y, 2.5, 5.75, .1, .3))
    back = np.where(q.y > 6.5, gloss(x, q.y, 7.0, 11.5, .1, .3), gloss(x, q.y, 3.0, 6.25, .1, .3))
    back = np.where(q.y > line(q.a, *SEAT), seat(q.a, q.y), back - .6)
    t = np.where(behind, back, front)
    return flank(q, t, LX, (.2, 10.6, 2.9, 3.6), (.3, 4.8, 2.6, 2.4))


@paints(21)
def belly(q):
    x, behind = around(q, 0, TRUNK)
    # the plate down its belly: light down its middle, navy towards its seams; under it the points of its hips
    seam = line(q.y, (10.0, .6), (12.0, 1.1), *SEAM)
    w = np.abs(x) / np.maximum(seam, .5)
    lit = np.sqrt(np.clip(1 - ((q.y - 16.6) / 1.5) ** 2, 0, 1))
    front = np.select([w < .2 * lit, w < .45, w < .72], [6, 5, 4], 2.0)
    front = np.where(q.y > 22, 4.0, front)
    front = np.where(q.y < 13.2, np.where(w < 1, np.where(q.y > 11.75 + .5 * np.abs(x), 3.0, 1.4), gloss(np.abs(x), q.y, 10.0, 14.0, 2.6, .3)), front)
    front = np.where((q.y > 13.2) & (q.y > line(q.a, *ARCH) - .3), 1.0, front)            # (the breastplate's shade on it)
    # its lower back: smooth, in the shade of the plate over it, one crease across it where its seat begins
    back = np.where(q.y > 18.5, forms(x, q.y, (1.8, 21.0, 3.0, 3.0), (5.0, 20.8, 1.8, 2.6)), np.where(q.y > 15.4, 5.0, 4.0))
    back = np.where((q.y < 18.5) & (q.y > line(q.a, *BEHIND) - .3), 2.0, back)
    back = np.where(q.y < 14.0, seat(q.a, q.y), np.where(q.y < 14.25, 1.0, back))
    t = np.where(behind, back, front)
    # its seams: one down either side of its belly, closing in on the point; one down its back
    t = np.where(~behind & (np.abs(q.a - seam) < .18) & (q.y < 13.2), .6, t)
    t = np.where(behind & (q.a < .25) & (q.y < 23), 2.0, t)
    t = np.where(~behind & (q.y - line(q.a, *VEE) < .3) & (q.y < 13.2), 2.0, t)
    return flank(q, t, 0, (.2, 21.0, 3.0, 3.2), (0, 15.6, 2.6, 2.6), (.2, 12.0, 3.2, 2.4))


@paints(22, 24)
def breast(q):
    x, behind = around(q, 0, TRUNK)
    # one long light over the plate from shoulder to shoulder, running out to a point at either end, blue under it, navy where
    # it turns under: one smooth plate, one edge
    low_ = q.y - np.where(behind, line(q.a, *BEHIND), line(q.a, *ARCH))
    band = q.y - (21.9 - .07 * q.a ** 2)
    w = .55 * np.sqrt(np.clip(1 - (q.a / 3.6) ** 2, 0, 1))
    t = np.select([np.abs(band - .1) < .4 * w, np.abs(band) < w, band > 0], [7, 6, 4], 5.0)
    t = np.where(band < -w - .9, 4.0, t)
    t = np.where((low_ < 1.15 - .12 * q.a) & (band < -w), 2.0, t)
    t = np.where((low_ < .55 - .06 * q.a) & (band < -w), 1.0, t)
    b = gloss(np.abs(x), q.y, 17.5, 23.0, 1.9, .3)
    b = np.where(low_ < .3, 1.0, np.where(q.a < .25, 1.0, b))
    t = np.where(behind, b, t)
    return t + .6 * (q.top & (q.y > 22.9)) - 1.0 * q.under


@paints(26)
def collar(q):
    y = q.y - np.where(q.z < 0, line(q.a, *COLLAR) - .5, 23.5)
    return np.where(y < .25, 4.0, 6.0) + .6 * q.top - 1.4 * q.under - .8 * (q.d == IN)


def ribs(q):
    """The ribbed flesh in an opening: a block of dark to two of light, dark round its edge."""
    n = np.floor(q.y / STEP + .01) % 3
    t = np.where(n == 0, 1.2, np.where(n == 1, 3.6, 4.6))
    return np.where(q.deep < 1, 1.0, t)


@paints(2)
def calf(q):
    return ribs(q)


@paints(28)
def flanks(q):
    return ribs(q) - .8 * (q.a < line(q.y, *SEAM) + .3)


@paints(41)
def arm_oval(q):
    return ribs(q)


@paints(25)
def back_oval(q):
    return ribs(q)


@paints(42)
def armpit(q):
    n = np.floor(q.y / STEP + .01) % 3
    return np.where(n == 0, 1.0, 2.6)


@paints(40)
def arm_(q):
    x, behind = around(q, AX, ARMS)
    t = np.where(q.y > CUT, gloss(x, q.y, 17.75, 20.25, .1, .25), gloss(x, q.y, 14.0, 18.0, .1, .32))
    t = np.where((q.y > CUT) & (q.y < CUT + .25), 1.4, t)              # (the crease of its elbow)
    t = np.where((q.y > TOP - .25), 6.0, t)
    return flank(q, t - .6 * behind, AX, (0, 19.4, 2.6, 2.0), (0, 16.4, 2.6, 2.2))


@paints(99)
def stud(q):
    return 5.0 + 0 * q.a                                          # (paint gives it its light)


@paints(11)
def knee_rim(q):
    return 1.6 + .8 * q.top - .6 * q.under


@paints(12)
def knee_plate(q):
    x, y = q.a - LX, q.y - 6.5
    t = np.where(y > .35 * x + .5, 6.0, np.where(y > .35 * x - .6, 5.0, 4.0))
    return np.where(q.d == FRONT, t, np.where(q.top, 6.0, 2.6)) - 1.0 * q.under


@paints(13)
def boot(q):
    x = np.abs(np.where(q.flank, q.z, q.a - LX))
    t = np.where(q.y < .5, 1.4, np.where(x > 1.2, 2.0, 3.0))
    return t - .6 * (q.d == BACK) - .6 * (q.d == IN)


@paints(14)
def sole(q):
    x, z = np.abs(q.a - LX), np.abs(q.z)
    return np.where(q.under, 3.0 - .9 * ((x > 1.25) | (z > 1.5)) + 1.2 * ((x < .75) & (z < 1.0)), 2.0)


def folds(x, y, h):
    """The end of a glove or a trouser: y up from its edge, x across, h up from where its edge is at the sides: a dark edge,
    a light over it, one crease slanting part of the way across."""
    crease = (np.abs(h - .12 * x - .87) < .13) & (x > -.9)
    return np.select([y < .3, y < .55, crease], [1.4, 6.0, 2.6], 4.6)


@paints(15)
def hem_(q):
    y = q.y - np.where((q.z < -1.5) | (q.z > 1.5), line(np.abs(q.a - LX), *HEM), 2.0)
    x = np.where(q.flank, q.z, q.a - LX)
    return folds(x, y, q.y - 2.0) + .5 * q.top - 1.0 * q.under - .6 * (q.d == IN)


@paints(45)
def cuff(q):
    y = q.y - np.where(q.d == OUT, line(np.abs(q.z), *WRIST), 14.25)
    x = np.where(q.flank, q.z, q.a - AX)
    return folds(x, y, q.y - 14.0) + .5 * q.top - 1.0 * q.under - .6 * (q.d == IN)


@paints(51)
def fist(q):
    x = np.abs(np.where(q.flank, q.z, q.a - AX))
    return np.where(q.y - 12.75 > .4 + .4 * x, 5.0, 4.0) - .8 * (q.d == IN)


@paints(52)
def fingers(q):
    n = np.floor((q.y - 12.0) / STEP + .01)
    x, z = np.abs(q.a - AX), np.abs(q.z)
    side = np.select([n == 2, n == 4, n == 1], [1.0, 4.8, 4.2], 3.2)
    end = 3.6 - 1.2 * ((x > 1.25) | (z > 1.5)) + 1.4 * ((x < .75) & (z < 1.0))
    return np.where(q.under, end, side) - .6 * (q.d == IN)


@paints(53)
def gold(q):
    z = (q.z + 1.75) % 1.0
    return np.where(q.d == OUT, 4.0 + 2.6 * ((z < .25) & (q.y > 13.0)) - 1.0 * ((z > .25) & (q.y < 13.0)), 3.4 + 1.4 * q.top - 1.0 * q.under)


# the shoulders' stones: each face belongs to the nearest of some places in the pad; dark mortar where two are as near
rng = np.random.default_rng(6)


def stones(p):
    """Which stone each place is of, how near the next one is (blocks), and which way out of its middle it lies."""
    d = np.linalg.norm(p[:, None] - SEEDS[None], axis=-1)
    n = np.argsort(d, 1)[:, :2]
    i = np.arange(len(p))
    return n[:, 0], d[i, n[:, 1]] - d[i, n[:, 0]], p - SEEDS[n[:, 0]]


def scatter(count, sweeps=60):
    """Places spread evenly over the pad's surface."""
    t, h = rng.uniform(0, 2 * np.pi, 4000), rng.uniform(-1, 1, 4000)
    s = np.sqrt(1 - h * h)
    q = np.stack([s * np.cos(t), h, s * np.sin(t)], -1)
    q = q / (np.abs(q) ** 2.7).sum(1, keepdims=True) ** (1 / 2.7) * np.array(STONE_R) + np.array(STONE_AT)
    q = q[(q[:, 1] > 21.0) & (q[:, 0] > 3.75)]
    c = q[rng.choice(len(q), count, replace=False)]
    for _ in range(sweeps):
        near = np.linalg.norm(q[:, None] - c[None], axis=-1).argmin(1)
        c = np.stack([q[near == k].mean(0) if (near == k).any() else c[k] for k in range(count)])
    return c


SEEDS = scatter(20)


@paints(61)
def pad(q):
    which, gap, off = stones(np.stack([q.a, q.y, q.z], -1))
    light = .75 * off[:, 1] - .28 * np.where(np.abs(off[:, 2]) > np.abs(off[:, 0]), np.abs(off[:, 2]), off[:, 0] * .6)
    t = 3.6 + (which % 3 - 1) * .5 + steps(light, -.25, .12, .42) - .5
    t = np.where(gap < .26, 1.0, t)
    return np.where(q.under, 1.4, t + .3 * q.top)


@paints(27, 71)
def throat(q):
    n = np.floor(q.y / STEP + .01) % 3
    return np.where(n == 0, .8, 2.6)


@paints(72)
def nape(q):
    # (round from its middle to its sides, and the shade of its head on it)
    t = np.where(q.d == OUT, 3.0, np.where(q.a < 1.0, 4.0, 3.0))
    return t - 1.0 * (q.y > CHIN - .5) - 1.0 * (q.y > CHIN - .25)


@paints(81, 82)
def skull(q):
    side, back_ = q.d == OUT, q.d == BACK
    h = q.y - CROWN + 3.0
    t = np.where(side, 4 + steps(.46 * h - .18 * (q.z + .5), .1), 4 + steps(.46 * h, .1, .95))
    # its jaw: from under the ear down to the chin; behind it, the shade of its nape
    jaw = CROWN - 4.5 - .4 * np.maximum(1.25 - q.z, 0)
    t = np.where(side & (q.y < jaw + .15) & (q.z < 1.35), 2.0, t)
    t = np.where(side & (q.y < jaw - .15) & (q.z < 1.35), 3.0, t)
    t = np.where((side & (q.z > 1.35) | back_) & (q.y < CROWN - 5.0), 2.6, t)
    t = np.where((side | back_) & (q.y > CROWN - .25), 6.0, t)
    t = np.where(side & (q.z < FACE_Z + .25), 3.6, np.where(q.top, 5.0, t))       # (the edge of its brow)
    return np.where(q.under, 1.6, t)


@paints(83)
def face_side(q):
    return np.where(q.under, 1.6, np.where(q.top, 5.0, np.where(q.y > CROWN - 4.9, 2.6, 3.6)))      # (its nose; its lips and chin)


@paints(84)
def cap_ribs(q):
    # ribbed along the bands, as they go back over its head: dark, a paler rib between two darker ones
    n = np.floor(q.a / STEP + .01).astype(int)
    t = np.array([3, 3, 2, 1, 1, 1, 1, 1, 1, 2, 2, 1, 1, 1], float)[np.clip(n, 0, 13)]
    side = np.where(np.floor((q.y - CROWN) / STEP + .01) % 3 == 0, 1.0, 2.4)
    return np.where(q.d == OUT, side, t) - 1.0 * q.under


@paints(85)
def bands(q):
    # steel: a light along its middle, brightest where it goes over the edge of the crown
    mid = np.abs(q.a - 1.625) < .13
    far = np.where(q.top, np.abs(q.z - BACK_Z), CROWN - q.y)
    t = np.where(mid, np.where(far < 1.5, 6.4, 5.4), 4.0)
    return np.where(q.flank | q.under, 2.0, t)


@paints(86)
def frame(q):
    return np.where(q.top, 3.0, np.where(q.under, 1.0, 1.0 + 1.0 * (q.y > EAR[0])))


@paints(87)
def lens(q):
    return 4.0 + 0 * q.a


@paints(91)
def ear(q):
    r = np.hypot(q.y - EAR[0], q.z - EAR[1])
    return np.where(q.d == OUT, 5.0, 3.0) + 1.0 * q.top - 1.0 * q.under


@paints(92)
def bolt(q):
    r = np.hypot(q.y - EAR[0], q.z - EAR[1])
    end = np.where(r > .66, 6.0, 2.6)
    shaft = np.where(q.a > SIDE_A + .5, 6.0, 4.0 + .7 * np.clip(q.y - EAR[0], -1, 1))
    return np.where(q.d == OUT, end, shaft + 1.0 * q.top - 1.4 * q.under)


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
    # what faces down and lies hidden as it stands is seen as it bends: shade, no black hole
    v = np.where(f.d == DOWN, np.maximum(v, np.select([f.mat == BLUE], [2.6 / 7], 0.0)), v)
    level = np.clip(np.round(v * 7), 0, 7).astype(int)
    level = calm(f, level, (f.mat == BLUE) & (f.part != HEAD))    # its shades, whole or none
    out = np.zeros((len(f), 3))
    for m, ramp in RAMP.items():
        sel = f.mat == m
        out[sel] = ramp[level[sel]] * EXPOSURE
    # a stud: its upper blocks shine, its lower ones are in shade
    for n in np.flatnonzero(f.piece == 99):
        over_ = f.beside[n, 3] >= 0 and f.piece[f.beside[n, 3]] == 99 and f.turn[n, 3] == 0
        out[n] = RAMP[BLUE][(2 if over_ else 7) if f.d[n] in (FRONT, BACK, OUT) else 6 if f.d[n] == UP else 1] * EXPOSURE
    # the drawn face, on the foremost block of each place of it
    head = np.flatnonzero((f.part == HEAD) & (f.d == FRONT) & (f.z < FACE_Z + .25))
    top_ = {}
    for n in head[np.argsort(-f.k[head])]:
        top_[(int(f.i[n]), int(f.j[n]))] = n
    for r, row in enumerate(DRAWN):
        for c, g in enumerate(row):
            n = top_.get((c, int(round(CROWN / STEP)) - 1 - r))
            if n is not None:
                out[n] = RAMP[int(f.mat[n])][int(g)] * EXPOSURE
                if f.piece[n] == 87:
                    f.part[n] = EYES
    return np.round(out).astype(np.uint8)


def ends():
    """What is seen where an arm is parted (drawn only then: its strong punch runs its right forearm out on a thread; the
    fists its beatdown shoots at their face are forearms alone): the end of the upper arm and the top of the forearm, thread
    wound tight round and round, light and dark by turns."""
    out = []
    for level, cut, up in ((CUT, 'upper_cut', -1), (CUT - STEP, 'lower_cut', 1)):
        on = np.isin(S.part[:, int(round(level / STEP)), :], (ARM, FOREARM))
        i0, i1 = np.flatnonzero(on.any(1))[[0, -1]]
        k0, k1 = np.flatnonzero(on.any(0))[[0, -1]]
        mask = on[i0:i1 + 1, k0:k1 + 1]
        n, m = mask.shape
        turn = np.minimum(np.minimum(*np.mgrid[0:n, 0:m]), np.minimum(*np.mgrid[0:n, 0:m][:, ::-1, ::-1]))
        tone = np.where(turn % 2 == 0, 6, 3)
        tone[turn >= min(n, m) // 2 - 1] = 1
        picture = np.zeros((m, n, 4), np.uint8)
        picture[..., :3] = np.round(RAMP[BLUE][tone.T] * EXPOSURE)
        picture[..., 3] = 255 * mask.T
        z0, z1 = k0 * STEP + S.z0, (k1 + 1) * STEP + S.z0
        for side, s in (('right', -1), ('left', 1)):
            near, far = s * i0 * STEP, s * (i1 + 1) * STEP
            # its corners the way round that faces out of the arm
            turned = (far - near) * up > 0
            x0, x1 = (far, near) if turned else (near, far)
            out.append(plate([(x0, CUT, z0), (x1, CUT, z0), (x1, CUT, z1), (x0, CUT, z1)], picture[:, ::-1] if turned else picture,
                             f'{side}_{cut}', (0, up, 0)))
    return out


def threads(shoulder=22.0, wound=.9):
    """What the thread its right arm runs out on is laid out by, as tools/stand/make_stone_free.py writes it for the model the
    user made: from the shoulder's joint to the knuckles, to the upper arm's end and to the forearm's top (units), and what
    it is wound round at each of the two: the box of the arm there, its studs left out."""
    def box(low, high):
        lay = np.isin(S.part, (ARM, FOREARM)) & (S.piece != 99) & (Y > low) & (Y < high)
        rows = [np.flatnonzero(lay[:, j].any(1 - n)) for j in range(int(round(low / STEP)), int(round(high / STEP))) for n in (0, 1)]
        a0, a1 = np.mean([r[0] for r in rows[::2]]) * STEP, np.mean([r[-1] + 1 for r in rows[::2]]) * STEP
        z0, z1 = np.mean([r[0] for r in rows[1::2]]) * STEP + S.z0, np.mean([r[-1] + 1 for r in rows[1::2]]) * STEP + S.z0
        return [round(float(v), 4) for v in (AX - (a0 + a1) / 2, (z0 + z1) / 2, (a1 - a0) / 2, (z1 - z0) / 2)]
    return {'arm': {'knuckles': round(shoulder - 12.0, 4), 'upper_end': round(shoulder - CUT, 4), 'forearm_top': round(shoulder - CUT, 4)},
            'wound': {'units': wound, 'upper': box(CUT, CUT + 1.0), 'forearm': box(CUT - 1.0, CUT)}}


SKELETON = [
    ('root', None, (0, 0, 0)), ('body', 'root', (0, 12, 0)), ('waist', 'body', (0, 14.066925, 0)), ('chest', 'waist', (0, 18.200775, 0)),
    ('neck', 'chest', (0, 23.64, 0)), ('head', 'neck', (0, 24.45, 0)), ('eyes', 'head', (0, 24.45, 0)),
    ('right_arm', 'chest', (-AX, 22, 0)), ('right_forearm', 'right_arm', (-AX, 18, 0)), ('right_hand', 'right_forearm', (-AX, 14.463, 0)),
    ('right_upper_cut', 'right_arm', (-AX, 18, 0)), ('right_lower_cut', 'right_forearm', (-AX, 18, 0)),
    ('left_arm', 'chest', (AX, 22, 0)), ('left_forearm', 'left_arm', (AX, 18, 0)), ('left_hand', 'left_forearm', (AX, 14.463, 0)),
    ('left_upper_cut', 'left_arm', (AX, 18, 0)), ('left_lower_cut', 'left_forearm', (AX, 18, 0)),
    ('right_leg', 'body', (-1.825, 12, 0)), ('right_shin', 'right_leg', (-1.825, 6.089418, 0)),
    ('left_leg', 'body', (1.825, 12, 0)), ('left_shin', 'left_leg', (1.825, 6.089418, 0)),
]

if __name__ == '__main__':
    t = time.time()
    faces = Faces(S)
    print(len(faces), 'faces', round(time.time() - t, 2))
    body = build(S, faces, undersides(faces, paint(faces)), NORMALS, (512, 512), loose=ends())
    print(write(body, SKELETON, ROOT, NAME), round(time.time() - t, 2))
    (ROOT / f'stands/{NAME}_threads.json').write_text(json.dumps(threads(), indent=1) + '\n')
    print('thread', threads())
