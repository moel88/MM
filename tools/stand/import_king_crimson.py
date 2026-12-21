"""King Crimson's body built from the skin the user sent (2.225.0, user request: "킹크림슨으로 가자 원작을 참고해서
모델링을 만들어줘 이거 기반으로 만들면 되는데 저 스킨은 눈이 너무 착하거든 원작 킹크림슨은 눈이 ㅈㄴ 살벌하니까 그거
반영해서 만들어줘", with a 64 x 64 skin; then "이번 킹크림슨 모델링을 잘 짜보자 유튜버들이 봤을때 와 모델링에 신경을 많이
썼네 하면서 신경을 좀 많이 써서 만들어줘" and "마크 네모의 틀을 벗어나면 안돼": every piece of it blocks on the skin's grid,
nothing smooth).

usage: python3 -I tools/stand/import_king_crimson.py SKIN.png [OUT]

SKIN is the 64x64 Minecraft skin the user sent (classic arms). This writes, under src/main/resources/assets/celestialfall
or OUT:

  geo/entity/king_crimson.geo.json   its skeleton for GeckoLib: the bones the stances turn, set at this body's joints,
                                     no cubes (tools/stand/make_king_crimson.py writes the stances)
  stands/king_crimson_mesh.bin       its body: every vertex where it is at rest, its normal, its place on the texture,
                                     up to four bones with their weights and its shade (client/stand/GoldExperienceMesh)
  textures/entity/king_crimson.png   its texture: the skin as it is (a texel a pixel), its face finer (four texels a
                                     pixel, at (0, 64)), and the colours of its blocks (a 2 x 2 block each)

As Crazy Diamond's body is built (tools/stand/import_crazy_diamond.py, sharing tools/stand/skin_body.py), the skin is the
body as it is: a Minecraft player's proportions, a pixel a unit (32 units to the top of the head), each part a box painted
with the skin's pixels and cut into rings along its length so that it bends without a gap (dual quaternions:
client/stand/GoldExperienceMesh). The skin's outer layer stands out of the body pixel by pixel, as blocks a quarter of a
unit across, as the armour the original wears (JoJo Wiki: "a raised level that bears a smaller, oval face" on its
forehead, Epitaph; big rounded shoulder pads; a segmented white belly over a plate at its hips; knee guards; wrist
guards; white boots with green soles and a green stone at either ankle; green fingernails), and where the original
wears armour the skin paints flat (the shoulder pads, the hips' plate, the boots) the skin's own pixels are raised as if
its outer layer drew them (promote). Nothing stands on the head's top (its crown is flat in the original as in Crazy
Diamond's, the user's request then): the outer layer's crown (Epitaph's frame running over the top's front edge) is laid
on the crown itself.

The face (the user's request: the skin's eyes "too kind", the original's "ㅈㄴ 살벌") is painted four texels a pixel as
Star Platinum's (2.164.0): the original's eyes, "sharp orifices of a steep inward slant", "sunken, sclera-less" with
small pupils (JoJo Wiki): each a green wedge slanting down towards the nose under a black lid that runs on up and out as
the brow's crease, a small black pupil against the lid, the green lit at its bottom; under the brow of Epitaph's frame
(the skin's own raised pixel over each eye's inner top, standing a unit out: the eye sunk under it). Under each eye a
crease runs down towards the nose and a line down the cheek, as the original's; its "small mouth constantly shows its
teeth": clenched in a grimace, five upper teeth over five lower with the bite between them drawn out to the corners,
between the raised lip and the raised chin (2.225.0's first photos had three teeth in a slot, which read as a vent).

Its ornaments, blocks a quarter of a unit on the skin's grid, each the skin's own colours, shaded as the body is
(skin_ao):

  the belly     three plates one under another over the skin's white belly (as the original's segmented belly), each
                standing out further towards its lower edge (its upper edge tucked under the plate above), their lower
                edges stepping down towards the middle, the last one as narrow as the skin draws it
  the knees     a guard on either knee where the skin draws one (its purple pixels): a stepped point standing out of the
                knee, lit above its widest row and dark below, its point down
  the ankles    a green stone where the skin draws one (the outer side of either boot): a stepped dome, its crown light,
                a glint
  the nails     four green nails on the back of either hand's fingers where the skin draws them green (its row 11)

Coordinates: the geo.json is written as Bedrock writes a model (the right side at -x, the front towards -z, units of a
sixteenth of a block, soles at 0), the mesh as GeckoLib bakes it (x mirrored: the right side at +x, blocks).
"""
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from skin_body import (COVER, STEP, Atlas, Body, Mesh, both_sides, box_regions, hexrgb, mirrored, rigid,  # noqa: E402
                       sculpture, smooth, steps, summary, tone, write_body)

SKIN = Path(sys.argv[1]) if len(sys.argv) > 1 else None
ROOT = Path(sys.argv[2]) if len(sys.argv) > 2 else HERE.parents[1] / 'src/main/resources/assets/celestialfall'
NAME = 'king_crimson'

# ---------------------------------------------------------------- the skin
# each part: its box (geo frame), its base and outer layer's places on the skin, and the faces whose outer layer stands
# nowhere seen (inside another part, or under the soles)
PARTS = {
    'head': dict(lo=(-4, 24, -4), hi=(4, 32, 4), base=(0, 0), over=(32, 0), hidden=('bottom',)),
    'body': dict(lo=(-4, 12, -2), hi=(4, 24, 2), base=(16, 16), over=(16, 32), hidden=('top', 'bottom')),
    'right_arm': dict(lo=(-8, 12, -2), hi=(-4, 24, 2), base=(40, 16), over=(40, 32), hidden=('bottom',)),
    'left_arm': dict(lo=(4, 12, -2), hi=(8, 24, 2), base=(32, 48), over=(48, 48), hidden=('bottom',)),
    'right_leg': dict(lo=(-4, 0, -2), hi=(0, 12, 2), base=(0, 16), over=(0, 32), hidden=('top', 'bottom')),
    'left_leg': dict(lo=(0, 0, -2), hi=(4, 12, 2), base=(16, 48), over=(0, 48), hidden=('top', 'bottom')),
}


# where each part bends: the share of each bone at a height (geo frame, rest pose), as Gold Experience's
def body_weights(p):
    y = p[1]
    t1, t2 = smooth(13.0, 16.2, y), smooth(17.0, 20.6, y)
    return {'hips': 1 - t1, 'torso': t1 * (1 - t2), 'chest': t1 * t2}


def arm_weights(side):
    def f(p):
        y = p[1]
        a, w = smooth(16.4, 19.6, y), smooth(13.7, 15.3, y)
        return {side + '_arm': a, side + '_forearm': (1 - a) * w, side + '_hand': (1 - a) * (1 - w)}
    return f


def leg_weights(side):
    def f(p):
        y = p[1]
        hp, k, a = smooth(10.4, 12.0, y), smooth(4.4, 7.6, y), smooth(1.2, 2.8, y)
        return {'hips': hp, side + '_leg': (1 - hp) * k, side + '_shin': (1 - hp) * (1 - k) * a, side + '_foot': (1 - hp) * (1 - k) * (1 - a)}
    return f


def head_weights(p):
    return {'head': 1.0}


WEIGHTS = {'head': head_weights, 'body': body_weights, 'right_arm': arm_weights('right'), 'left_arm': arm_weights('left'),
           'right_leg': leg_weights('right'), 'left_leg': leg_weights('left')}
BENDS = {'body': ((13.0, 16.2), (17.0, 20.6)), 'arm': ((16.4, 19.6), (13.7, 15.3)),
         'leg': ((10.4, 12.0), (4.4, 7.6), (1.2, 2.8))}
# the faces of a part another part lies against (the body's sides under the arms, the arms' and the legs' inner sides)
CONTACT = {'body': ('right', 'left'), 'right_arm': ('left',), 'left_arm': ('right',), 'right_leg': ('left',),
           'left_leg': ('right',)}
OUTER = {'right_arm': 'right', 'left_arm': 'left', 'right_leg': 'right', 'left_leg': 'left'}

# the skin's own colours
WHITE, LIGHT, GREY, MID = (hexrgb(h) for h in ('f0f0f0', 'cfcfcf', 'ababab', '808080'))
MAUVE, LILAC, PLUM, INK = (hexrgb(h) for h in ('604f66', '877687', '453852', '292632'))
GREEN_LOW, GREEN, GREEN_HI = (hexrgb(h) for h in ('3a855b', '3fcc57', 'a1de68'))
PAD = {WHITE, LIGHT, GREY, MID}                 # the shoulder pads' and the boots' whites
PURPLE = {MAUVE, LILAC, PLUM}                    # the hips' plate, the knees
BOOT = PAD | {GREEN_LOW, GREEN} | PURPLE         # the boots, their cuffs and their soles


def rgb_of(p):
    return tuple(int(x) for x in p[:3])


# ---------------------------------------------------------------- the outer layer: what stands out, and how far
# the head's front: Epitaph (its frame a rim round its face, its eyes sunk a little), the brow of its frame over the
# eyes, the nose's bridge, the lip and the chin (columns, rows of the skin's 8 x 8 face)
EPITAPH_RIM = {(1, 0), (6, 0), (1, 1), (6, 1), (2, 2), (5, 2)}
EPITAPH_EYES = {(2, 1), (5, 1)}
BROW_ROW = 3
NOSE = {(3, 4), (4, 4)}
LAID = set()            # (part, face, column, row) of the skin's base raised as if its outer layer drew it (promote)


def promote(skin):
    """The skin with its base laid on its outer layer where the original wears armour the skin paints flat (nothing laid
    where the outer layer draws already): the shoulder pads (the sleeves' top four rows, all round but the inner side,
    their whites), the hips' plate (the body's three bottom rows and the legs' three top rows, their purples), the boots
    (the legs' three bottom rows, their whites, greens and purples). Returns it (LAID: the places laid)."""
    out = skin.copy()
    LAID.clear()

    def lay(part, face, rows, keep):
        w, h, d = BODY.size(part)
        bu, bv, cw, ch = box_regions(*PARTS[part]['base'], w, h, d)[face]
        ou, ov, _, _ = box_regions(*PARTS[part]['over'], w, h, d)[face]
        for r in rows:
            for c in range(cw):
                if out[ov + r, ou + c, 3] > 0 or skin[bv + r, bu + c, 3] == 0:
                    continue
                if rgb_of(skin[bv + r, bu + c]) not in keep:
                    continue
                out[ov + r, ou + c] = skin[bv + r, bu + c]
                LAID.add((part, face, c, r))
    for arm in ('right_arm', 'left_arm'):
        for face in ('top', OUTER[arm], 'front', 'back'):
            lay(arm, face, range(4), PAD)
    for face in ('front', 'back'):
        lay('body', face, range(9, 12), PURPLE)
    for leg in ('right_leg', 'left_leg'):
        for face in ('front', 'back', OUTER[leg]):
            lay(leg, face, range(3), PURPLE)
            lay(leg, face, range(9, 12), BOOT)
    return out


def thickness(part, face, col, row, rgb, hole, groove=False):
    """How far a pixel of the skin's outer layer stands out of its part (units, a multiple of STEP), as the armour the
    original wears:

      the head     Epitaph's frame a rim a unit and a quarter, its face within it a unit, its eyes three quarters; the
                   frame's brow over the eyes a unit (the eyes sunk under it); the nose's bridge three quarters, the lip
                   and the chin half a unit; the collar round the jaw (the sides' and the back's two bottom rows) three
                   quarters, a quarter more along its top; nothing on the crown (laid on it: crown)
      the body     the chest's crimson plates three quarters, the white lattice between them half; the hips' plate three
                   quarters, its ridge (the skin's own outer layer there) a unit
      the arms     the shoulder pads a unit, their rim (the bottom row) and the edge the skin raises on their front and
                   back a unit and a quarter, domed a quarter higher over the top but lower by the neck; the wrist guard a
                   unit, its point up the outer side three quarters
      the legs     the hips' plate on the thighs three quarters at the top, half below; the boots three quarters, their
                   cuffs a unit

    Elsewhere half a unit; a step lower at a plate's edge where it is not a rim. Against another part half a unit, and
    nothing on the legs' inner sides (so that the two read as two), their inner columns carved down; under an ornament
    half a unit (the ornament laid over it). A line the skin draws dark in the armour is carved into it (_grooves)."""
    if part.endswith('_leg') and face in CONTACT[part]:
        return 0
    if part == 'head' and face == 'top':
        return 0
    if face in CONTACT.get(part, ()):
        return .5
    laid = (part, face, col, row) in LAID
    bevel = True
    if part == 'head':
        bevel = False
        if face == 'front':
            if (col, row) in EPITAPH_RIM:
                t = 1.25
            elif (col, row) in EPITAPH_EYES:
                t = .75
            elif row <= BROW_ROW:
                t = 1.0         # Epitaph's face, and its frame's brow over the eyes
            elif (col, row) in NOSE:
                t = .75
            else:
                t = .5          # the lip and the chin
        else:
            # the collar: its top row (6) standing further out, a lip; its bottom row (7) under it
            t = 1.0 if row == 6 else .75
    elif part == 'body':
        if row >= 9:
            t, bevel = (.75 if laid else 1.0), False
        elif row <= 5 and rgb[0] - rgb[1] > 60:
            t = .75
        else:
            t = .5
    elif part.endswith('_arm'):
        outer = OUTER[part]
        if row <= 3 and face in ('top', outer, 'front', 'back'):
            bevel = False
            if face == 'top':
                # domed over the shoulder; nothing by the neck (the inner column: the collar is there)
                inner = 3 if part == 'right_arm' else 0
                if col == inner:
                    return 0
                t = 1.25 if 1 <= col <= 2 and 1 <= row <= 2 else 1.0
            elif face == outer or row == 3:
                t = 1.25 if row == 3 else 1.0       # its rim round its bottom
            else:
                t = 1.0 if laid else 1.25           # the edge the skin raises on its front and back
        elif row == 8:
            t, bevel = 1.0, False
        elif face == outer and row == 7:
            t = .75
        else:
            t = .5
    else:
        if face == 'front' and row == 5:
            return .5           # under the knee's guard
        if face == OUTER[part] and row == 9 and rgb in (GREEN, GREEN_LOW):
            return .5           # under the ankle's stone
        if row <= 2:
            t = .75 if row == 0 else .5
        elif row >= 9:
            t, bevel = (1.0 if row == 9 else .75), False
        else:
            t = .5
    if bevel and hole:
        t = max(.5, t - STEP)
    if groove or (part.endswith('_leg') and face in ('front', 'back') and col == _inner(part, face)):
        t = max(STEP, t - CARVE)
    return t


CARVE = .5      # how deep a groove is carved (units)


def _inner(part, face):
    """The column of a leg's front or back next to the other leg."""
    right = part == 'right_leg'
    return (3 if right else 0) if face == 'front' else (0 if right else 3)


BODY = Body(PARTS, WEIGHTS, BENDS, thickness)


def crown(skin):
    """The skin with the outer layer of the head's top (Epitaph's frame and its top over the crown's front edge) laid on
    the crown itself: nothing stands on the head."""
    out = skin.copy()
    for r in range(8):
        for c in range(8):
            p = skin[r, 40 + c]
            if p[3] > 0:
                out[r, 8 + c] = p
    return out


# ---------------------------------------------------------------- the face
# the head's front painted four texels a pixel at the texture's (0, 64) (as Star Platinum's): the skin's face as it is
# but its eyes, its creases and its mouth
FACE_AT, FACE_K = (0, 64), 4
LID, SOCKET, SHADOW = hexrgb('16131c'), INK, PLUM
PUPIL, GLINT = hexrgb('000000'), hexrgb('dcffc8')
# the right eye (the left mirrored about the face's middle), in texels of the 32 x 32 face: its lid a line through
# (LID_X, LID_Y) slanting down towards the nose SLANT degrees, LID_W texels thick, a shadow SHADOW_W over it (the brow's
# crease, running on up and out past the eye); the green an ellipse round (EYE_X, EYE_Y) under the lid, its pupil a
# texel at PUPIL_AT from its middle; the eye's region (between the face's edge and its middle) EYE_X0 to EYE_X1
SLANT, LID_X, LID_Y, LID_W, SHADOW_W = 36.0, 4.0, 13.0, 1.0, 1.8
EYE_X, EYE_Y, EYE_RX, EYE_RY, EYE_RIM = 7.4, 17.2, 3.2, 2.7, .6
PUPIL_AT, PUPIL_SIZE = (.2, -.2), (1.0, 1.0)
EYE_X0, EYE_X1 = 3.4, 12.0
# under each eye a crease towards the nose and a line down the cheek (texels, the right side's)
CREASES = ((5, 21), (6, 22), (7, 23), (4, 23), (4, 24), (4, 25))
# the mouth (2.225.0, after the first photos: three teeth in a slot read as a vent): the original's grimace, its teeth
# clenched, the upper row over the lower with the bite between them, five across with the middle one on the face's
# middle, the bite drawn out to the corners (texels from (8, 24); the raised muzzle over it, the chin under it)
MOUTH_AT = (8, 24)
MOUTH = ('. . S S S S S S S S S S S S . .',
         '. S W S W W S W W S W W S W S .',
         'S S S S S S S S S S S S S S S S',
         '. S w S w w S w w S w w S w S .')
MOUTH_COLOURS = {'S': SOCKET, 'W': WHITE, 'w': LIGHT}


def eye(img, mirror):
    """One eye painted over the face (img: the face, four texels a pixel), the right one or (mirror) the left."""
    s = math.tan(math.radians(SLANT))
    for y_ in range(8, 24):
        for x_ in range(0, 13):
            x, y = x_ + .5, y_ + .5
            lid = y - (LID_Y + s * (x - LID_X))             # how far under the lid's line
            dx, dy = x - EYE_X, y - EYE_Y
            r = math.hypot(dx / EYE_RX, dy / EYE_RY)
            col = None
            if -LID_W <= lid < 0 and EYE_X0 <= x <= EYE_X1:
                col = LID
            elif -LID_W - SHADOW_W <= lid < -LID_W and EYE_X0 <= x <= EYE_X1 - 1:
                col = SOCKET if lid > -LID_W - SHADOW_W / 2 else SHADOW
            elif lid >= 0 and r <= 1.0:
                # the green: darker under the lid, lit at its bottom; the pupil against the lid
                if lid < 1.0:
                    col = GREEN_LOW
                elif (dy / EYE_RY + 1) / 2 > .72:
                    col = GREEN_HI
                else:
                    col = GREEN
                if abs(dx - PUPIL_AT[0]) < PUPIL_SIZE[0] / 2 and abs(dy - PUPIL_AT[1]) < PUPIL_SIZE[1] / 2:
                    col = PUPIL
            elif lid >= 0 and r <= 1.0 + EYE_RIM / min(EYE_RX, EYE_RY):
                col = SOCKET if dy > 0 or x > EYE_X else SHADOW
            if col is not None:
                img[y_, 31 - x_ if mirror else x_] = (*col, 255)


def face(skin):
    """The head's front as the texture holds it (FACE_K texels a pixel): the skin's, its eyes the original's (eye), a
    crease under either eye and a line down either cheek, its teeth clenched in the mouth."""
    base = skin[8:16, 8:16]
    k = FACE_K
    img = np.repeat(np.repeat(base, k, axis=0), k, axis=1).copy()
    # the skin's own eyes (its greens and its pupils) back to the face's white before the original's are painted
    for c, r in ((1, 3), (2, 3), (1, 4), (2, 4)):
        img[r * k:(r + 1) * k, c * k:(c + 1) * k] = (*WHITE, 255)
        img[r * k:(r + 1) * k, (7 - c) * k:(8 - c) * k] = (*WHITE, 255)
    eye(img, False)
    eye(img, True)
    for x, y in CREASES:
        img[y, x] = img[y, 31 - x] = (*SHADOW, 255)
    for j, row in enumerate(MOUTH):
        for i, ch in enumerate(row.split()):
            if ch in MOUTH_COLOURS:
                img[MOUTH_AT[1] + j, MOUTH_AT[0] + i] = (*MOUTH_COLOURS[ch], 255)
    return img


# ---------------------------------------------------------------- ornaments
GEO = (np.zeros(3), np.eye(3))


def face_frame(origin, across, up, out):
    """A face's frame for a grid of blocks: its first axis across, its second up, its third out of the face."""
    return np.asarray(origin, dtype=np.float64), np.column_stack([across, up, out]).astype(np.float64)


def base_pixel(skin, part, face, x, y):
    """The colour of the skin's base under a point of a part's face (the face's own across and up, geo units)."""
    lo, hi = PARTS[part]['lo'], PARTS[part]['hi']
    w, h, d = BODY.size(part)
    u, v, cw, ch = box_regions(*PARTS[part]['base'], w, h, d)[face]
    if face == 'front':
        c = int(math.floor(x - lo[0]))
    elif face == 'back':
        c = int(math.floor(hi[0] - x))
    else:
        raise ValueError(face)
    r = int(math.floor(hi[1] - y))
    return rgb_of(skin[v + min(ch - 1, max(0, r)), u + min(cw - 1, max(0, c))])


# the belly's plates (geo y): each from its top to its lower edge, the edge stepping down towards the middle (by the
# distance from the middle: (as far as, the edge's height)); the last one only as wide as the skin draws it
PLATES = (
    (18.0, ((4.0, 16.75), (2.5, 16.5), (1.0, 16.25))),
    (None, ((4.0, 15.25), (2.5, 15.0), (1.0, 14.75))),
    (None, ((2.0, 14.0),)),
)
PLATE_DEPTHS = (.25, .5, .75)       # each plate from its top (tucked under the one above) to its lower edge


def _edge(edges, x):
    a = abs(x)
    out = None
    for far, y in edges:
        if a < far:
            out = y
    return out


def belly(mesh, atlas, skin):
    """The belly's plates over the skin's white belly (rows 6 to 9 of the body's front and of its back), as the original's
    segmented belly: each plate standing out further towards its lower edge, the next plate's top tucked under it; each
    block the colour of the skin's pixel under it, a plate's underside shaded."""
    for face, frame in (('front', face_frame((0, 0, -2.0), (1, 0, 0), (0, 1, 0), (0, 0, -1))),
                        ('back', face_frame((0, 0, 2.0), (-1, 0, 0), (0, 1, 0), (0, 0, 1)))):
        xs = steps(-4.0, *[STEP] * 32)
        ys = steps(14.0, *[STEP] * 16)
        zs = steps(0, *[STEP] * 3)
        cells = {}
        for i in range(32):
            x = (xs[i] + xs[i + 1]) / 2
            top = PLATES[0][0]
            for p, (start, edges) in enumerate(PLATES):
                if start is not None:
                    top = start
                bottom = _edge(edges, x)
                if bottom is None:
                    break
                for j in range(16):
                    y = (ys[j] + ys[j + 1]) / 2
                    if not bottom < y < top:
                        continue
                    share = (top - y) / (top - bottom)          # 0 at its top, 1 at its lower edge
                    depth = PLATE_DEPTHS[min(len(PLATE_DEPTHS) - 1, int(share * len(PLATE_DEPTHS)))]
                    gx = x if face == 'front' else -x
                    rgb = base_pixel(skin, 'body', face, gx, y)
                    for k in range(int(round(depth / STEP))):
                        cells[(i, j, k)] = {'*': rgb, '-y': tone(rgb, .78)}
                top = bottom
        sculpture(mesh, atlas, cells, (xs, ys, zs), frame, body_weights, skip=('-z',), cuts=BODY.joint_cuts('body'))


# the knee's guard: rows from its top (geo y) and each row's half width (units) and its height there (blocks out)
KNEE_TOP = 8.25
KNEE_ROWS = ((.25, 1), (.5, 1), (.75, 2), (1.0, 2), (1.25, 3), (1.5, 3), (1.75, 4), (1.5, 3), (1.25, 3), (1.0, 2),
             (.75, 2), (.5, 1), (.25, 1))
KNEE_LAYER = .25


def knee_cells():
    """A knee's guard, blocks a quarter of a unit (column from its middle's left, row from its top, layer out): each row
    as wide as KNEE_ROWS says, a layer lower each block from its middle; lit above its widest row (its upper faces
    light, its front lilac), dark below (its front mauve, its underside plum), its rim plum."""
    cells = {}
    widest = max(range(len(KNEE_ROWS)), key=lambda r: KNEE_ROWS[r][0])
    for r, (half, high) in enumerate(KNEE_ROWS):
        n = int(round(half / STEP))
        for c in range(-n, n):
            off = abs(c + .5) / max(n, 1)
            hgt = max(1, int(round(high * (1 - .55 * off))))
            upper = r <= widest
            front = (LILAC if upper else MAUVE) if off < .75 else PLUM
            for k in range(hgt):
                last = k == hgt - 1
                cells[(c, -r, k)] = ({'*': PLUM, '+z': front, '+y': LIGHT if upper else MAUVE, '-y': PLUM}
                                     if last else {'*': PLUM, '+y': GREY if upper else MAUVE, '-y': PLUM})
    return cells


def knees(mesh, atlas):
    """A guard on either knee where the skin draws one (the legs' front, row 5: purple), its widest row at the knee."""
    cells = knee_cells()
    lo_c = min(c for c, _, _ in cells)
    lo_r = min(r for _, r, _ in cells)
    shifted = {(c - lo_c, r - lo_r, k): v for (c, r, k), v in cells.items()}
    nc = max(c for c, _, _ in shifted) + 1
    nr = max(r for _, r, _ in shifted) + 1
    nk = max(k for _, _, k in shifted) + 1

    def build(side, m):
        frame = mirrored(face_frame((-2.0, 0, -2.0), (1, 0, 0), (0, 1, 0), (0, 0, -1)), m)
        grid = (steps(lo_c * STEP, *[STEP] * nc), steps(KNEE_TOP - nr * STEP, *[STEP] * nr),
                steps(0, COVER, *[KNEE_LAYER] * (nk - 1)))
        sculpture(mesh, atlas, shifted, grid, frame, rigid(leg_weights(side), m @ np.array([-2.0, 6.6, -2.5])),
                  skip=('-z',))
    both_sides(build)


def stone_cells(n=6):
    """A green stone n x n blocks (across, up from its bottom, layer out): its corners cut, stepping up to its crown, lit
    at its upper front, a glint."""
    cells = {}
    cen = (n - 1) / 2
    for i in range(n):
        for j in range(n):
            dx, dy = i - cen, j - cen
            if abs(dx) + abs(dy) > n * .75:
                continue
            rad = max(abs(dx), abs(dy))
            hgt = 1 if rad > n / 2 - 1 else 2 if rad > 1 else 3
            lit = dy - dx > 0
            top = GREEN_HI if hgt == 3 and lit else GREEN if hgt >= 2 or lit else GREEN_LOW
            for k in range(hgt):
                cells[(i, j, k)] = {'*': GREEN_LOW, '+z': top} if k == hgt - 1 else GREEN_LOW
    peak = n // 2
    cells[(peak - 1, peak, 2)] = {'*': GREEN_LOW, '+z': GLINT}
    return cells


def ankles(mesh, atlas):
    """A green stone on the outer side of either boot where the skin draws one (row 9: y 2 to 3, z 0 to 1)."""
    cells = stone_cells()
    n = 6

    def build(side, m):
        frame = mirrored(face_frame((-4.0, 0, 0), (0, 0, -1), (0, 1, 0), (-1, 0, 0)), m)
        grid = (steps(-.5 - n * STEP / 2, *[STEP] * n), steps(2.5 - n * STEP / 2, *[STEP] * n),
                steps(0, COVER, .3, .3))
        sculpture(mesh, atlas, cells, grid, frame, rigid(leg_weights(side), m @ np.array([-4.5, 2.5, .5])),
                  skip=('-z',))
    both_sides(build)


def nails(mesh, atlas):
    """Four green nails on the back of either hand's fingers (the sleeves' outer side, row 11: y 12 to 13), one a pixel:
    each two blocks wide and three high, standing a block out, its tip dark and its root light."""
    cells = {}
    for f in range(4):
        for i in range(2):
            for j in range(3):
                top = GREEN_HI if j == 2 else GREEN if j == 1 else GREEN_LOW
                cells[(f * 4 + 1 + i, j, 0)] = {'*': GREEN_LOW, '+z': top}

    def build(side, m):
        frame = mirrored(face_frame((-8.0, 0, 0), (0, 0, -1), (0, 1, 0), (-1, 0, 0)), m)
        grid = (steps(-2.0, *[STEP] * 16), steps(12.25, *[STEP] * 3), steps(0, STEP))
        sculpture(mesh, atlas, cells, grid, frame, rigid(arm_weights(side), m @ np.array([-8.2, 12.6, 0])),
                  skip=('-z',))
    both_sides(build)


# ---------------------------------------------------------------- the skeleton
# (name, parent, pivot) in the geo frame: the bones the stances turn, at this body's joints (as Gold Experience's own look)
SKELETON = [
    ('root', None, (0, 0, 0)),
    ('hips', 'root', (0, 13, 0)),
    ('torso', 'hips', (0, 15.6, 0)),
    ('chest', 'torso', (0, 19.0, 0)),
    ('neck', 'chest', (0, 24.0, 0)),
    ('head', 'neck', (0, 24.2, 0)),
    ('right_arm', 'chest', (-6, 22, 0)),
    ('right_forearm', 'right_arm', (-6, 18, 0)),
    ('right_hand', 'right_forearm', (-6, 14.5, 0)),
    ('left_arm', 'chest', (6, 22, 0)),
    ('left_forearm', 'left_arm', (6, 18, 0)),
    ('left_hand', 'left_forearm', (6, 14.5, 0)),
    ('right_leg', 'hips', (-2, 12, 0)),
    ('right_shin', 'right_leg', (-2, 6, 0)),
    ('right_foot', 'right_shin', (-2, 2, 0)),
    ('left_leg', 'hips', (2, 12, 0)),
    ('left_shin', 'left_leg', (2, 6, 0)),
    ('left_foot', 'left_shin', (2, 2, 0)),
]
BONES = [n for n, _, _ in SKELETON]


def build(skin):
    painted = crown(skin)
    raised_skin = promote(painted)
    atlas = Atlas(painted, BODY.used())
    atlas.reserve(*FACE_AT, face(skin))
    mesh = Mesh()
    raised = 0
    for part in PARTS:
        BODY.skin_box(mesh, part, paint={'front': (*FACE_AT, FACE_K)} if part == 'head' else None)
        raised += BODY.outer_layer(mesh, atlas, raised_skin, part)
    belly(mesh, atlas, skin)
    knees(mesh, atlas)
    ankles(mesh, atlas)
    nails(mesh, atlas)
    return mesh, atlas, raised


def main():
    if SKIN is None:
        raise SystemExit(__doc__)
    skin = np.array(Image.open(SKIN).convert('RGBA'))
    if skin.shape[:2] != (64, 64):
        raise SystemExit('the skin must be 64x64')
    mesh, atlas, raised = build(skin)
    pos, quads = write_body(mesh, atlas, SKELETON, ROOT, NAME, bounds=(6, 5, (0, 2.0, 0)))
    print(summary(pos, quads, len(BONES), raised, atlas))


if __name__ == '__main__':
    main()
