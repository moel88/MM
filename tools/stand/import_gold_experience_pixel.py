"""Gold Experience's skin "픽셀" (2.228.0; its own look from 2.162.0 to 2.227.1): the body built from the Minecraft skin the
user sent. Its own look is now the body sculpted out of blocks (user request: "이제 모든 스탠드들을 저렇게 리메이크 해줘", after
King Crimson's: tools/stand/sculpt_gold_experience.py).

(2.162.0, user request: "골익 모델을 바꿔야할듯 이걸로 하되 퀄리티를 엄청 올리자 기본 애니메이션이나 모션 같은 걸 엄청 부드럽게 모델 퀄리티도 엄청 높게"; asked and
answered: the original becomes this body and the box-built figure a skin, "틈 없이 매끈하게 휨". Then: "지금 너무
퀄리티가 올라가서 오히려 이상해 엑스차라나 죠타로 퀄리티 정도로만 만들어" and "그대신 퀄리티를 엄청나게 올려야함", its
face "스킨의 얼굴 그대로", its joints "지금처럼 틈 없이 휘기"). (2.163.0, user request: "모델링을 더 고퀄리티로 만들고
싶은데"; asked and answered: "장식을 더 세밀하게" and "갑옷처럼 두께감", a draft first.)

usage: python3 -I tools/stand/import_gold_experience_pixel.py SKIN.png [OUT]

SKIN is the 64x64 Minecraft skin the user sent (classic arms; its corners hold a maker's marks where no face is drawn,
which nothing here reads). This writes, under src/main/resources/assets/celestialfall or OUT:

  geo/entity/gold_experience_pixel.geo.json   its skeleton for GeckoLib: the bones the stances turn, set at this body's
                                        joints, no cubes (tools/stand/make_gold_experience.py gold_experience_pixel writes
                                        the stances)
  stands/gold_experience_pixel_mesh.bin       its body: every vertex where it is at rest, its normal, its place on the texture
                                        and up to four bones with their weights (client/stand/GoldExperienceMesh)
  textures/entity/gold_experience_pixel.png   its texture: the skin as it is (a texel a pixel), and beside it the colours of
                                        its raised pixels and of its ornaments (a 2 x 2 block each)

As the bosses are made (X Chara, Kujo Jotaro: tools/boss/make_xchara.py), the skin is the body as it is: a Minecraft
player's proportions, a pixel a unit (32 units to the top of the head), each part a box painted with the skin's pixels,
nothing repainted. Each part is cut into rings along its length so that it bends: the waist, the elbows, the wrists, the
hips, the knees and the ankles blend from one bone to the next over a short span (the game skins it with dual
quaternions, client/stand/GoldExperienceMesh: a joint bends without a gap and without losing its thickness). (2.163.0)
The skin's outer layer stands out of the body as armour, of blocks a quarter of a unit across: every pixel of it a
column as deep as its part's armour is there (the helmet a dome highest at its crown, the shoulder pads thickest, the
vest and its chest plate, the guards, the trousers' plates; a step lower at a plate's edge, a band a pixel wide standing
its full height; half a unit under an ornament and against another part), the edges and the corners where its faces
meet rounded. Over it, its ornaments, of blocks a quarter of a unit across, each in a colour of the skin's: the ear
discs on the helmet (a rim, a groove, a ring, a boss), a wing at either shoulder (a volute at its foot, three feathers
rising up and back from it), the ladybirds on its chest and on the backs of its hands, the belt round its hips with its
lips and the silver rings hanging from it, the purple stones on its knees and its elbows, the toes of its shoes, and
the hide hanging behind its hips, folded and torn at its hem. Faces lying flat in one colour are drawn as one.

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
from skin_body import (COVER, STEP, Atlas, Body, Mesh, both_sides, box_regions, fixed, hexrgb,  # noqa: E402
                       mirrored, rigid, sculpture, smooth, steps, summary, tone, write_body)

SKIN = Path(sys.argv[1]) if len(sys.argv) > 1 else None
ROOT = Path(sys.argv[2]) if len(sys.argv) > 2 else HERE.parents[1] / 'src/main/resources/assets/celestialfall'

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


# where each part bends: the share of each bone at a height (geo frame, rest pose)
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


# where each part bends (geo y): the spans its weights blend over (body_weights, arm_weights, leg_weights)
BENDS = {'body': ((13.0, 16.2), (17.0, 20.6)), 'arm': ((16.4, 19.6), (13.7, 15.3)),
         'leg': ((10.4, 12.0), (4.4, 7.6), (1.2, 2.8))}


def classify(rgb):
    """What a pixel of the outer layer is: silver (the wings' and the rings' white), purple (the ladybirds and the stones)
    or armour (the rest)."""
    if max(rgb) - min(rgb) < 30 and min(rgb) > 150:
        return 'silver'
    if rgb[2] - rgb[1] > 25:
        return 'purple'
    return 'armour'


# the faces of a part another part lies against (the body's sides under the arms, the arms' and the legs' inner sides)
CONTACT = {'body': ('right', 'left'), 'right_arm': ('left',), 'left_arm': ('right',), 'right_leg': ('left',),
           'left_leg': ('right',)}


def thickness(part, face, col, row, rgb, hole, groove=False):
    """(2.163.0) How far a pixel of the skin's outer layer stands out of its part (units, a multiple of STEP), as armour:
    the helmet a dome, highest at its crown; the shoulder pads thickest; the vest and its chest plate, the guards and the
    trousers' plates; a step lower at a plate's edge (a hole beside it on one side; a strip a pixel wide, a band or a
    rib, stands its full thickness). Under an ornament (the purple and the silver it is laid on, the ear's patch, the belt
    and below it) and against another part, half a unit. (2.165.0) A line the skin draws dark in the armour (the
    helmet's grooves, the vest's seams: skin_body._grooves) is carved into it, half a unit lower than the plate round it
    (a quarter at least); the legs stand apart: nothing raised on their inner sides, and their plates' inner columns
    carved down as a groove is, so that the two read as two legs and not one block."""
    if part.endswith('_leg') and face in CONTACT[part]:
        return 0
    if classify(rgb) != 'armour' or face in CONTACT.get(part, ()):
        return .5
    w, h, d = BODY.size(part)
    if part == 'head':
        if face == 'top':
            t = .75 + STEP * min(col, row, w - 1 - col, d - 1 - row, 2)
        elif row >= 4:
            return .5
        else:
            t = 1.0 if row <= 1 else .75
    elif part == 'body':
        if face != 'top' and row >= 9:
            return .5
        t = 1.0 if face == 'front' and 5 <= row <= 7 else .75
    elif part.endswith('_arm'):
        t = 1.0 if face == 'top' or row <= 3 else .75 if 7 <= row <= 9 else .5
    else:
        t = .75 if row <= 9 else .5
    t = max(.5, t - (STEP if hole else 0))
    if groove or (part.endswith('_leg') and face in ('front', 'back') and col == _inner(part, face)):
        t = max(STEP, t - CARVE)
    return t


CARVE = .5      # how deep a groove is carved (units)


def _inner(part, face):
    """The column of a leg's front or back next to the other leg."""
    right = part == 'right_leg'
    return (3 if right else 0) if face == 'front' else (0 if right else 3)


BODY = Body(PARTS, WEIGHTS, BENDS, thickness)


# ---------------------------------------------------------------- the ornaments: blocks a quarter of a unit across
# the skin's own colours
GOLD_HI, GOLD_LIGHT, GOLD, GOLD_MID, GOLD_LOW = (hexrgb(h) for h in ('e3dfa1', 'cec68c', 'bcad76', 'ad945b', '9b7c46'))
CREAM = hexrgb('f8f8be')
ORANGE_HI, ORANGE, ORANGE_MID, ORANGE_LOW = (hexrgb(h) for h in ('d9a74e', 'cf953c', 'be8135', 'a76b30'))
BROWN, BROWN_LOW, BROWN_DEEP = (hexrgb(h) for h in ('995835', '874b2d', '6d3a2a'))
PURPLE_HI, PURPLE_LIGHT, PURPLE, PURPLE_MID, PURPLE_LOW, PURPLE_DUSK, PURPLE_DEEP = (
    hexrgb(h) for h in ('b887de', 'a579cc', '8d62b9', '7a4daf', '654990', '564187', '453381'))
SILVER_HI, SILVER_LIGHT, SILVER_PALE, SILVER, SILVER_GREY, SILVER_LOW, SILVER_DEEP = (
    hexrgb(h) for h in ('ffffff', 'e3e9ed', 'd6dfe6', 'c6cacc', 'c2cfd2', 'a9b1b7', 'a2adb2'))
DARK, DARKER = hexrgb('595243'), hexrgb('423f3b')
RED_LOW = hexrgb('5e3c36')


def ear_discs(mesh, atlas):
    """(2.163.0) The discs on either side of the helmet where the skin draws an orange patch (its sides' rows 4 and 5,
    columns 4 and 5: 2 x 2 pixels about (+-4, 27, -1)): three units across, of blocks a quarter of a unit: a dark rim, a
    groove, a raised ring lit from above and the front, a domed boss with a glint and a dimple at its middle."""
    n, cen = 12, 5.5

    def build(side, m):
        cells = {}
        for r in range(n):              # r 0 the top
            for c in range(n):          # c 0 the front
                dx, dy = c - cen, r - cen
                rad = math.hypot(dx, dy)
                if rad > 6.05:
                    continue
                lit = dx + dy < -1.2
                if rad > 4.9:
                    hgt, top = 1, ORANGE_MID if lit else ORANGE_LOW
                elif rad > 4.0:
                    hgt, top = 1, BROWN
                elif rad > 2.6:
                    hgt, top = 2, ORANGE_HI if lit else ORANGE
                elif rad > .95:
                    hgt, top = 3, GOLD_HI if lit and rad < 2.0 else ORANGE_HI if lit else ORANGE_MID
                else:
                    hgt, top = 2, BROWN_LOW
                j = n - 1 - r
                for layer in range(hgt + 1):
                    cells[(layer, j, c)] = {'+x': top, '*': tone(top, .82)} if layer == hgt else {'*': ORANGE_LOW}
        # grid: out of the head's side (its first layer covering the raised pixels under it), up, front to back
        grid = (steps(0, COVER + .25, *[STEP] * 3), steps(25.5, *[STEP] * n), steps(-2.5, *[STEP] * n))
        frame = (np.array([-4.0, 0, 0]), np.column_stack([(-1, 0, 0), (0, 1, 0), (0, 0, 1)]).astype(float))
        sculpture(mesh, atlas, cells, grid, mirrored(frame, m), head_weights, skip=('-x',))
    both_sides(build)


# (2.163.0) the wing as the anime's sheets, Araki's colour art and the figures draw it: one silver plate at the outer top
# of either shoulder pad, a spiral (volute) at its front foot, and three feathers rising side by side from the volute's
# top and sweeping back, each shorter than the one before it and lying over the next, so that the wing's back edge
# steps three times to its sharp tip. All in quarter units, about the volute's middle (a back, u up).
VOLUTE = 5.3            # the volute's radius
VOLUTE_LINE = (45, 4.85, 2.4, 500, .55)   # its line: where it starts (degrees, 0 back, 90 up), how far out, how far in
                                          # each turn, how far round it goes, half its width
# each feather, front (the wing's leading edge) first: its spine (a quadratic curve from its root on the volute to its
# point), its half width and where along its spine it starts to narrow to its point
FEATHERS = ((((-3.2, 2.0), (-3.4, 15.5), (13.5, 22.5)), 2.6, .55),
            (((-.4, 3.0), (.2, 13.5), (12.2, 16.8)), 2.2, .5),
            (((2.6, 2.0), (3.8, 10.0), (11.0, 11.0)), 2.1, .45))
FEATHER_TOP = (5, 4, 3)                                 # the layer each feather's face stands at
FEATHER_FACES = ((SILVER_HI, SILVER_LIGHT), (SILVER_LIGHT, SILVER), (SILVER, SILVER_LOW))  # white before, grey behind
WING_ROOT = (-9.45, 22.45, -.45)                        # the volute's middle (geo, the right side's)
WING_LINE = hexrgb('8c969c')                            # the volute's groove, drawn dark
WING_GRID = (-7, 25, -7, 32)                            # the grid's first a and how many, its first u and how many


def _spine(points, steps_=400):
    (x0, y0), (x1, y1), (x2, y2) = points
    out = []
    for i in range(steps_ + 1):
        t = i / steps_
        a = (1 - t) ** 2 * x0 + 2 * (1 - t) * t * x1 + t * t * x2
        u = (1 - t) ** 2 * y0 + 2 * (1 - t) * t * y1 + t * t * y2
        da = 2 * (1 - t) * (x1 - x0) + 2 * t * (x2 - x1)
        du = 2 * (1 - t) * (y1 - y0) + 2 * t * (y2 - y1)
        n = math.hypot(da, du)
        out.append((t, a, u, da / n, du / n))
    return out


_SPINES = [_spine(points) for points, _, _ in FEATHERS]


def _in_feather(index, a, u):
    """How far behind its spine (towards the back, < 0 in front) a point of a feather is and its half width there, or
    None outside it: round at its root, its width narrowing to its point (a little full, as a feather's)."""
    spine = _SPINES[index]
    _, half, narrow = FEATHERS[index]
    best = min(spine, key=lambda q: (q[1] - a) ** 2 + (q[2] - u) ** 2)
    t, sa, su, da, du = best
    along = (a - sa) * da + (u - su) * du
    if t >= 1 and along > 0:
        return None
    behind = (a - sa) * du - (u - su) * da
    if t <= 0 and along < 0:
        return (behind, half) if math.hypot(a - sa, u - su) <= half else None
    width = half if t <= narrow else half * (1 - (t - narrow) / (1 - narrow)) ** .8
    return (behind, width) if abs(behind) <= width else None


def wing_cells():
    """(2.163.0) The wing (cells (a from the grid's back, u up, layer out of it), WING_GRID): the volute, a white disc,
    its rim rounded off, a dark line coiling into it from the top of its back (over the top, down the front, under, up
    the back) to a domed boss at its middle; and the three feathers, the front one over the middle one over the back
    one, each a layer lower, the front one white and each behind it greyer (as the anime shades them), grey along the
    back of each, a dark line where it lies over the next."""
    a0, na, u0, nu = WING_GRID
    cells = {}
    for c in range(na):
        for j in range(nu):
            a, u = a0 + c + .5, u0 + j + .5
            r = math.hypot(a, u)
            top = None
            if r <= VOLUTE:
                start, out, pitch, turn, half = VOLUTE_LINE
                delta = (math.degrees(math.atan2(u, a)) - start) % 360    # round from the line's start, over the top first
                line = any(abs(r - (out - pitch * (delta + 360 * n) / 360)) <= half
                           for n in range(2) if delta + 360 * n <= turn)
                lit = u - .6 * a > -1.0
                if r <= 1.1:
                    top, face = 6, SILVER_HI if u + .4 * a > -.3 else SILVER_LIGHT
                elif line:
                    top, face = 3, WING_LINE
                elif r > VOLUTE - .8:
                    top, face = 4, SILVER_LIGHT if lit else SILVER
                else:
                    top, face = 5, SILVER_HI if lit else SILVER_LIGHT
            else:
                for index in range(3):
                    hit = _in_feather(index, a, u)
                    if hit is None:
                        continue
                    behind, width = hit
                    top = FEATHER_TOP[index]
                    front, back = FEATHER_FACES[index]
                    if behind > width - .9 and index < 2 and _in_feather(index + 1, a, u) is not None:
                        face = SILVER_DEEP                         # the line where it lies over the next feather
                    else:
                        face = front if behind < .25 * width else back
                    break
            if top is None:
                continue
            for k in range(top + 1):
                cells[(c, j, k)] = {'*': tone(face, .72), '+z': face, '-z': tone(face, .8)}
    return cells


def wings(mesh, atlas):
    """(2.163.0) The wing at either shoulder (where the skin draws white on the sleeve's outer side's top): its volute
    on the shoulder pad's outer side towards the front, the wing rising up and back from it, flaring out as it goes."""
    flare, lean = math.radians(28), math.radians(12)
    across = np.array([-math.sin(flare), 0, math.cos(flare)])          # front to back, out as it goes
    up = np.array([0, math.cos(lean), math.sin(lean)])                  # up, leaning back
    up -= (up @ across) * across
    up /= np.linalg.norm(up)
    out = np.cross(across, up)
    if out[0] > 0:
        out = -out
    cells = wing_cells()
    a0, na, u0, nu = WING_GRID

    def build(side, m):
        grid = (steps(a0 * STEP, *[STEP] * na), steps(u0 * STEP, *[STEP] * nu), steps(-.42, *[.14] * 7))
        frame = (np.array(WING_ROOT), np.column_stack([across, up, out]))
        sculpture(mesh, atlas, cells, grid, mirrored(frame, m), fixed(side + '_wing'))
    both_sides(build)


def toe_caps(mesh, atlas):
    """(2.163.0) The toes of the shoes, pointed as the skin's purple soles show them: a purple cap over the front of
    either foot, of blocks a quarter of a unit, its point rounding out in three steps."""
    def build(side, m):
        cells = {}
        nc = 8
        for c in range(nc):
            for j in range(4):
                cells[(c, j, 0)] = {'*': PURPLE_LOW if j == 0 else PURPLE_MID, '+y': PURPLE}
        for k, (c0, c1, rows) in enumerate(((1, 6, 3), (2, 5, 2), (3, 4, 1)), start=1):
            for c in range(c0, c1 + 1):
                for j in range(rows):
                    cells[(c, j, k)] = {'*': PURPLE_DUSK, '+z': PURPLE_LIGHT if k == 3 else PURPLE_MID,
                                        '+y': PURPLE_LIGHT if j == rows - 1 else PURPLE}
        grid = (steps(-3.5, *[STEP] * nc), steps(0, *[STEP] * 4), steps(0, COVER, .14, .14, .14))
        frame = (np.array([0, 0, -2.0]), np.column_stack([(1, 0, 0), (0, 1, 0), (0, 0, -1)]).astype(float))
        sculpture(mesh, atlas, cells, grid, mirrored(frame, m), rigid(leg_weights(side), (-2.0, .5, -2.3)), skip=('-z',))
    both_sides(build)


def ladybird(n=9, head_down=False):
    """(2.163.0) A ladybird of blocks a quarter of a unit on an n x n grid (cells (column, row from the bottom, layer)):
    its head at one end; its shell a dome below it, split down its middle, a dark spot either side, lit from the upper
    left. Its first layer covers what is under it; its face out of the body faces +z."""
    cells = {}
    mid = (n - 1) / 2
    lit_cell = None
    for r in range(n):                      # r 0 the top
        rr = n - 1 - r if head_down else r  # rows from its head
        j = n - 1 - r
        for c in range(n):
            dx = c - mid
            if rr <= 1:
                if abs(dx) <= (1.0 if rr == 0 else 2.0):
                    cells[(c, j, 0)] = DARKER
                    cells[(c, j, 1)] = {'*': DARK, '+z': DARK if rr == 1 else DARKER}
                continue
            ey = (rr - (n + 1) / 2) / ((n - 2) / 2)
            ex = dx / (n / 2)
            e = ex * ex + ey * ey
            if e > 1.02:
                continue
            hgt = 3 if e < .35 else 2 if e < .75 else 1
            if abs(dx) < .5 and rr >= 3:
                top = PURPLE_DEEP
            elif abs(abs(dx) - 2) < .5 and rr in (5, 6):
                top = DARKER
            elif dx < 0 and rr < (n + 1) / 2:
                top = PURPLE_LIGHT
                if hgt == 3 and (lit_cell is None or (dx, rr) < lit_cell[:2]):
                    lit_cell = (dx, rr, c, j)
            else:
                top = PURPLE if hgt >= 2 else PURPLE_MID
            for k in range(hgt + 1):
                cells[(c, j, k)] = {'*': PURPLE_DUSK, '+z': top} if k == hgt else PURPLE_DUSK
    if lit_cell:
        _, _, c, j = lit_cell
        cells[(c, j, 3)] = {'*': PURPLE_DUSK, '+z': PURPLE_HI}
    return cells


def chest_ladybirds(mesh, atlas):
    """The ladybirds on the chest where the skin draws them (the jacket's rows 3 and 4, columns 0 and 1 and 6 and 7):
    about (+-3, 20), their heads up."""
    cells = ladybird()

    def build(side, m):
        # the grid's third axis out of the chest
        grid = (steps(-4.125, *[STEP] * 9), steps(18.875, *[STEP] * 9), steps(0, COVER, .2, .2, .18))
        frame = (np.array([0, 0, -2.0]), np.column_stack([(1, 0, 0), (0, 1, 0), (0, 0, -1)]).astype(float))
        sculpture(mesh, atlas, cells, grid, mirrored(frame, m), rigid(body_weights, (-3.0, 20.0, -2.5)), skip=('-z',))
    both_sides(build)


def hand_ladybirds(mesh, atlas):
    """A ladybird on the back of either hand where the skin draws purple on the arm's outer side (the sleeve's row 10,
    columns 1 and 2: about (+-8, 13.5, 0)), its head towards the knuckles."""
    cells = ladybird(head_down=True)

    def build(side, m):
        grid = (steps(-1.125, *[STEP] * 9), steps(12.375, *[STEP] * 9), steps(0, COVER, .16, .16, .14))
        # the grid's first axis along the hand's side from front to back, its third out of it
        frame = (np.array([-8.0, 0, 0]), np.column_stack([(0, 0, 1), (0, 1, 0), (-1, 0, 0)]).astype(float))
        sculpture(mesh, atlas, cells, grid, mirrored(frame, m), rigid(arm_weights(side), (-8.5, 13.5, 0)), skip=('-z',))
    both_sides(build)


def belt(mesh, atlas, skin):
    """(2.163.0) The belt round the hips where the skin draws it (the body's row 9: y 14 to 15): a band with a lip
    standing further out along its top and its bottom, each block the colour of the skin's pixel under it, its top lip
    lit and its bottom one shaded; the silver loops the rings hang from, silver."""
    x0, x1, z0, z1 = -4.0, 4.0, -2.0, 2.0
    band, lip = COVER + .06, COVER + .26
    xs = [x0 - lip, x0 - band] + list(np.arange(x0, x1 + 1e-6, .5)) + [x1 + band, x1 + lip]
    zs = [z0 - lip, z0 - band] + list(np.arange(z0, z1 + 1e-6, .5)) + [z1 + band, z1 + lip]
    ys = [13.95, 14.2, 14.8, 15.05]
    reg = box_regions(16, 16, 8, 12, 4)
    nx, nz = len(xs) - 1, len(zs) - 1

    def px(face, c):
        u, v, cw, ch = reg[face]
        return tuple(int(x) for x in skin[v + 9, u + min(cw - 1, max(0, c))][:3])
    cells, solid = {}, set()
    for i in range(nx):
        for k in range(nz):
            ring = min(i, nx - 1 - i, k, nz - 1 - k)
            xm, zm = (xs[i] + xs[i + 1]) / 2, (zs[k] + zs[k + 1]) / 2
            for j in range(3):
                if ring >= 2:
                    solid.add((i, j, k))
                    continue
                if ring == 0 and j == 1:
                    continue
                if k <= 1:
                    rgb = px('front', int(math.floor(xm - x0)))
                elif k >= nz - 2:
                    rgb = px('back', int(math.floor(x1 - xm)))
                elif i <= 1:
                    rgb = px('right', int(math.floor(z1 - zm)))
                else:
                    rgb = px('left', int(math.floor(zm - z0)))
                if max(rgb) - min(rgb) < 30:          # the silver loops the rings hang from
                    rgb = SILVER_GREY if j else SILVER_LOW
                cells[(i, j, k)] = tone(rgb, (.88, 1.0, 1.12)[j])
    sculpture(mesh, atlas, cells, (xs, ys, zs), (np.zeros(3), np.eye(3)), body_weights, solid=solid, cuts=ys)


def rings(mesh, atlas):
    """(2.163.0) The silver rings hanging from the belt's loops at the front (the skin draws them in the jacket's rows 9
    to 11, columns 1, 2 and 5, 6): round, of blocks a quarter of a unit, two thick, a hook at the top, lit from above on
    the left, its inner edge grey."""
    nc, nr = 10, 12
    cx, cy = 4.5, 7.0
    cells = {}
    for r in range(nr):            # r 0 the hook's top
        for c in range(nc):
            j = nr - 1 - r
            rgb = None
            if r <= 2 and 4 <= c <= 5:
                rgb = SILVER if r else SILVER_LIGHT
            else:
                dx, dy = c - cx, r - cy
                rad = math.hypot(dx, dy)
                if 2.35 <= rad <= 4.45:
                    if rad < 2.9:
                        rgb = SILVER_GREY
                    elif dy < -1 and dx < .5:
                        rgb = SILVER_HI
                    elif dy < 0:
                        rgb = SILVER_LIGHT
                    elif dx < 0:
                        rgb = SILVER_PALE
                    else:
                        rgb = SILVER_LOW
            if rgb is None:
                continue
            for k in (0, 1):
                cells[(c, j, k)] = {'*': SILVER_GREY, '+z': rgb, '-z': tone(rgb, .8)}

    def build(side, m):
        grid = (steps(-3.25, *[STEP] * nc), steps(11.0, *[STEP] * nr), steps(COVER, .19, .19))
        frame = (np.array([0, 0, -2.0]), np.column_stack([(1, 0, 0), (0, 1, 0), (0, 0, -1)]).astype(float))
        sculpture(mesh, atlas, cells, grid, mirrored(frame, m), fixed(side + '_ring'))
    both_sides(build)


def gem(nc, nr):
    """(2.163.0) A stone of blocks a quarter of a unit, nc x nr (cells (column, row from the bottom, layer), its face out
    +z): a dark setting round it, the stone stepping up to its crown, its facets lit from the upper left, a glint on its
    crown."""
    cells = {}
    cx, cy, rx, ry = (nc - 1) / 2, (nr - 1) / 2, nc / 2, nr / 2
    crown = []
    for r in range(nr):            # r 0 the top
        for c in range(nc):
            dx, dy = (c - cx) / rx, (r - cy) / ry
            e = math.hypot(dx, dy)
            if e > 1.04:
                continue
            j = nr - 1 - r
            if e > .78:
                hgt, top = 1, PURPLE_DUSK if dx + dy < 0 else PURPLE_DEEP
            else:
                hgt = 2 if e > .52 else 3 if e > .26 else 4
                if hgt == 4:
                    top = PURPLE_HI
                    crown.append((dx + dy, c, j, hgt))
                elif dx + dy < -.15:
                    top = PURPLE_LIGHT
                elif dx + dy > .15:
                    top = PURPLE_LOW
                else:
                    top = PURPLE if dx < 0 else PURPLE_MID
            for k in range(hgt + 1):
                cells[(c, j, k)] = {'*': PURPLE_DUSK if k else PURPLE_DEEP, '+z': top} if k == hgt else PURPLE_DEEP
    if crown:
        _, c, j, hgt = min(crown)
        cells[(c, j, hgt)] = {'*': PURPLE_DUSK, '+z': SILVER_HI}
    return cells


def knee_stones(mesh, atlas):
    """The purple stones on the knees where the skin draws a purple cross (the trousers' rows 3 to 5 about (+-2.5,
    7.5)): two units across."""
    cells = gem(8, 8)

    def build(side, m):
        grid = (steps(-3.5, *[STEP] * 8), steps(6.5, *[STEP] * 8), steps(0, COVER, .13, .13, .13, .13))
        frame = (np.array([0, 0, -2.0]), np.column_stack([(1, 0, 0), (0, 1, 0), (0, 0, -1)]).astype(float))
        sculpture(mesh, atlas, cells, grid, mirrored(frame, m), rigid(leg_weights(side), (-2.5, 7.5, -2.5)), skip=('-z',))
    both_sides(build)


def elbow_stones(mesh, atlas):
    """The purple stones at the backs of the elbows where the skin draws purple (the sleeve's back, row 6, columns 1
    and 2: about (+-6, 17.5, 2)): two units across, one high."""
    cells = gem(8, 4)

    def build(side, m):
        grid = (steps(-7.0, *[STEP] * 8), steps(17.0, *[STEP] * 4), steps(0, COVER, .1, .1, .1, .1))
        frame = (np.array([0, 0, 2.0]), np.eye(3))
        sculpture(mesh, atlas, cells, grid, mirrored(frame, m), rigid(arm_weights(side), (-6.0, 17.5, 2.5)), skip=('-z',))
    both_sides(build)


HEM = (11, 13, 12, 14, 15, 16, 16, 15, 14, 12, 13, 11)     # each pair of the hide's columns, half units long
_TEAR = (0, 1, -1, 2, 0, -1, 1, 0, 2, -1, 0, 1)
TEARS = _TEAR + _TEAR[::-1]       # torn the same on both sides


def hide_weights(p):
    t = smooth(8.9, 10.5, p[1])
    return {'hide_1': t, 'hide_1_1': 1 - t}


def hide(mesh, atlas):
    """(2.163.0) The hide hanging behind the hips from under the belt (the skin draws its top in the jacket's back, rows
    9 to 11, columns 1 to 6): of blocks a quarter of a unit, twenty-four columns of different lengths, the middle
    longest, torn at the hem; an orange band at its top stitched under it, long folds standing out of it, its hem
    darker."""
    nc, nr = 24, 38
    cells = {}
    for c in range(nc):
        length = min(nr, HEM[c // 2] * 2 + TEARS[c])
        fold = c % 4 in (1, 2) and 1 < c < nc - 2
        for r in range(length):          # r 0 the top
            j = nr - 1 - r
            if r < 2:
                rgb = ORANGE_HI if r == 0 else ORANGE_MID
            elif r < 4:
                rgb = GOLD_HI if r == 2 and min(c, nc - 1 - c) % 2 == 0 else BROWN_LOW
            elif r >= length - 2:
                rgb = RED_LOW
            elif r >= length - 4:
                rgb = BROWN_DEEP
            elif c in (0, 1, nc - 2, nc - 1):
                rgb = BROWN_DEEP
            else:
                rgb = BROWN if fold else BROWN_LOW
            cells[(c, j, 0)] = {'*': BROWN_DEEP, '+z': rgb, '-z': tone(rgb, .7), '+y': ORANGE_MID if r == 0 else BROWN_LOW}
            if fold and 4 <= r < length - 3:
                cells[(c, j, 1)] = {'*': BROWN_LOW, '+z': tone(rgb, 1.08), '+y': BROWN}
    grid = (steps(-3.0, *[STEP] * nc), steps(5.0, *[STEP] * nr), [2.56, 3.0, 3.14])
    cuts = sorted({8.9, 10.5} | {y for y in grid[1] if 8.6 <= y <= 10.8})
    sculpture(mesh, atlas, cells, grid, (np.zeros(3), np.eye(3)), hide_weights, cuts=cuts)


# ---------------------------------------------------------------- the skeleton
# (name, parent, pivot) in the geo frame: every bone the stances turn (the rig Gold Experience has had since 2.145.0,
# less its fingers), at this body's joints, and the ornaments' own: its wings at its shoulders, its rings at its belt and
# the hide behind its hips (which its motion stirs: client/stand/GoldExperienceMotion)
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
    ('right_wing', 'right_arm', WING_ROOT),
    ('left_wing', 'left_arm', (-WING_ROOT[0], WING_ROOT[1], WING_ROOT[2])),
    ('right_leg', 'hips', (-2, 12, 0)),
    ('right_shin', 'right_leg', (-2, 6, 0)),
    ('right_foot', 'right_shin', (-2, 2, 0)),
    ('left_leg', 'hips', (2, 12, 0)),
    ('left_shin', 'left_leg', (2, 6, 0)),
    ('left_foot', 'left_shin', (2, 2, 0)),
    ('right_ring', 'hips', (-2.0, 14.0, -2.75)),
    ('left_ring', 'hips', (2.0, 14.0, -2.75)),
    ('hide_1', 'hips', (0, 14.5, 2.78)),
    ('hide_1_1', 'hide_1', (0, 9.6, 2.78)),
]
BONES = [n for n, _, _ in SKELETON]


def build(skin):
    atlas = Atlas(skin, BODY.used())
    mesh = Mesh()
    raised = 0
    for part in PARTS:
        BODY.skin_box(mesh, part)
        raised += BODY.outer_layer(mesh, atlas, skin, part)
    ear_discs(mesh, atlas)
    wings(mesh, atlas)
    chest_ladybirds(mesh, atlas)
    hand_ladybirds(mesh, atlas)
    belt(mesh, atlas, skin)
    rings(mesh, atlas)
    knee_stones(mesh, atlas)
    elbow_stones(mesh, atlas)
    toe_caps(mesh, atlas)
    hide(mesh, atlas)
    return mesh, atlas, raised


# ---------------------------------------------------------------- the files
def write(mesh, atlas, raised, root):
    pos, quads = write_body(mesh, atlas, SKELETON, root, 'gold_experience_pixel')
    print(summary(pos, quads, len(BONES), raised, atlas))


def main():
    if SKIN is None:
        raise SystemExit(__doc__)
    skin = np.array(Image.open(SKIN).convert('RGBA'))
    if skin.shape[:2] != (64, 64):
        raise SystemExit('the skin must be 64x64')
    mesh, atlas, raised = build(skin)
    write(mesh, atlas, raised, ROOT)


if __name__ == '__main__':
    main()
