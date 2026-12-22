"""Star Platinum's skin "픽셀" (2.227.0; from 2.164.0 to 2.165.0 too, its own look from 2.166.0 to 2.226.2): the body built
from the Minecraft skin the user sent (user request: "이번에는 스타플래티넘", after Gold Experience's own look was built from
one; asked and answered then: built as Gold Experience's is ("골익 원본과 같게"), its great mane, the end of its scarf and its
loincloth added as the original draws them and streaming in the wind ("셋 다 원작처럼 더하고 흩날리게")). Its own look is now
the body sculpted out of blocks (user request: "이제 모든 스탠드들을 저렇게 리메이크 해줘", after King Crimson's:
tools/stand/sculpt_star_platinum.py).

usage: python3 -I tools/stand/import_star_platinum_pixel.py SKIN.png [OUT]

SKIN is the 64x64 Minecraft skin the user sent (slim arms, three pixels wide). This writes, under
src/main/resources/assets/celestialfall or OUT:

  geo/entity/star_platinum_pixel.geo.json   its skeleton for GeckoLib: the bones the stances turn (Star Platinum's, at
                                      this body's joints), its hair's, its scarf's and its loincloth's chains, the Star
                                      Finger's, its eyelids'; no cubes (tools/stand/make_star_platinum.py
                                      star_platinum_pixel writes the stances)
  stands/star_platinum_pixel_mesh.bin       its body (client/stand/GoldExperienceMesh reads it)
  textures/entity/star_platinum_pixel.png   its texture: the skin as it is, and beside it the colours of its blocks

The body is the skin as Gold Experience's own look is (tools/stand/skin_body.py): a Minecraft player's proportions, slim
arms, a pixel a unit, each part a box painted with the skin's pixels; its outer layer standing out of it in blocks a
quarter of a unit across (the shoulder pads thickest and domed, the chest's muscles, the wristbands, the tops of the
boots; half a unit elsewhere, a step lower at a plate's edge, the corners rounded). Over it, of blocks a quarter of a
unit across in the skin's colours: the oval stone of its tiara between its eyes, the stones on its elbows and its knees,
its belt with its round buckle; the scarf wound round the top of its chest, knotted behind on its right, its end flying
back; the loincloth hanging before and behind its hips; and its great mane, locks of black hair rising off the crown in
three rows, front, middle and back, the outer ones leaning further out the higher they go, their pointed tips curling
outwards, a lock puffing out over each temple and two hanging behind, two thick cores filling it. The mane's locks, the
scarf's end and the loincloth are chains of bones, each piece of them carried by its own (named as the box-built figure's are,
so that its motion sways them the same way: client/stand/StarPlatinumMotion). The right fist's first two fingers, held
straight out of it, show only for the Star Finger (the game stretches them out to whoever they strike). (2.166.0) Its
upper eyelids, a thin plate over each of its two-pixel eyes in the face's own dark, a dim line along the edge it closes
with, show only while the game lowers them over the eyes (a blink, a glare, its eyes shut: client/stand/StarIdle).
"""
import math
import os
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from skin_body import (COVER, STEP, Atlas, Body, Mesh, both_sides, box_regions, hexrgb, mirrored, rigid,  # noqa: E402
                       sculpture, sculpture_groups, smooth, steps, summary, tone, write_body)

SKIN = Path(sys.argv[1]) if len(sys.argv) > 1 else None
ROOT = Path(sys.argv[2]) if len(sys.argv) > 2 else HERE.parents[1] / 'src/main/resources/assets/celestialfall'
NAME = 'star_platinum_pixel'

# ---------------------------------------------------------------- the skin
# each part: its box (geo frame), its base and outer layer's places on the skin, the faces whose outer layer stands nowhere
# seen; the arms slim, three pixels wide
PARTS = {
    'head': dict(lo=(-4, 24, -4), hi=(4, 32, 4), base=(0, 0), over=(32, 0), hidden=('bottom',)),
    'body': dict(lo=(-4, 12, -2), hi=(4, 24, 2), base=(16, 16), over=(16, 32), hidden=('top', 'bottom')),
    'right_arm': dict(lo=(-7, 12, -2), hi=(-4, 24, 2), base=(40, 16), over=(40, 32), hidden=('bottom',)),
    'left_arm': dict(lo=(4, 12, -2), hi=(7, 24, 2), base=(32, 48), over=(48, 48), hidden=('bottom',)),
    'right_leg': dict(lo=(-4, 0, -2), hi=(0, 12, 2), base=(0, 16), over=(0, 32), hidden=('top', 'bottom')),
    'left_leg': dict(lo=(0, 0, -2), hi=(4, 12, 2), base=(16, 48), over=(0, 48), hidden=('top', 'bottom')),
}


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


def classify(rgb):
    """What a pixel of the outer layer is: a stone (the pale mint of the tiara's, the elbows' and the knees'), the scarf's
    red, gold, dark (hair, bands, boots) or the rest (its violet skin, the cloth)."""
    r, g, b = rgb
    if min(rgb) > 140 and g - r > 15:
        return 'stone'
    if r > 150 and r - b > 60 and g < 120:
        return 'scarf'
    if r > 140 and r - b > 60:
        return 'gold'
    if max(rgb) < 90:
        return 'dark'
    return 'skin'


def thickness(part, face, col, row, rgb, hole, groove=False):
    """How far a pixel of the skin's outer layer stands out of its part (units, a multiple of STEP): the shoulder pads
    thickest, domed over the top; the chest's muscles, the wristbands and the tops of the boots, the hair's strands and
    the tiara's ends on the head; half a unit elsewhere (and under an ornament: a stone, the scarf, the belt), a step lower
    at a plate's edge (a strip a pixel wide stands its full thickness). (2.165.0) The legs stand apart (_inner)."""
    kind = classify(rgb)
    if part.endswith('_leg') and face in CONTACT[part]:
        return 0
    if kind in ('stone', 'scarf') or face in CONTACT.get(part, ()):
        return .5
    t = .5
    if part == 'head':
        t = .75 if kind in ('dark', 'gold') and face != 'back' else .5
    elif part == 'body':
        t = .75 if face in ('front', 'back') and 1 <= row <= 3 else .5
    elif part.endswith('_arm'):
        t = 1.25 if face == 'top' or row == 0 else 1.0 if row == 1 else .75 if row == 8 else .5
    elif part.endswith('_leg'):
        t = .75 if row in (7, 8) and kind == 'dark' else .5
    t = max(.5, t - (STEP if hole else 0))
    if part.endswith('_leg') and face in ('front', 'back') and col == _inner(part, face):
        t = STEP
    return t


def _inner(part, face):
    """(2.165.0) The column of a leg's front or back next to the other leg: carved down to a quarter of a unit, and nothing
    raised on the leg's inner side, so that the two legs read as two (as Gold Experience's)."""
    right = part == 'right_leg'
    w = PARTS[part]['hi'][0] - PARTS[part]['lo'][0]
    return (w - 1 if right else 0) if face == 'front' else (0 if right else w - 1)


BODY = Body(PARTS, WEIGHTS, BENDS, thickness)

# ---------------------------------------------------------------- the skin's own colours
DARK, DARK2, DARK3 = hexrgb('222129'), hexrgb('282530'), hexrgb('2d2736')     # the hair, the bands, the boots
HAIR_MID, HAIR_SHEEN = hexrgb('3d304a'), hexrgb('4e3b54')                     # its violet sheen
HAIR_HI = hexrgb('65506e')                                                     # (2.165.0) where the light catches it
DEEP = tone(DARK, .72)
LILAC, LILAC_LOW, LILAC_HI = hexrgb('a28dc9'), hexrgb('766ca3'), hexrgb('c1abd6')
GOLD, GOLD_MID, GOLD_LOW = hexrgb('e6b45e'), hexrgb('ba734c'), hexrgb('9e5e4a')
GOLD_HI = hexrgb('f3d38c')
STONE_HI, STONE, STONE_LOW, STONE_GREY = hexrgb('e4f5ec'), hexrgb('d5ebe9'), hexrgb('a1b9bf'), hexrgb('aab5af')
STONE_DEEP = hexrgb('6f8a92')
WHITE = hexrgb('ffffff')
RED, RED_MID, RED_HI = hexrgb('c43939'), hexrgb('d15749'), hexrgb('db704f')
RED_LOW, RED_DEEP = tone(RED, .74), tone(RED, .55)
CLOTH, CLOTH_MID, CLOTH_LOW = hexrgb('efe4f0'), hexrgb('dac8e0'), hexrgb('c3b2d1')
CLOTH_DEEP = tone(CLOTH_LOW, .82)
NAVY = hexrgb('434a7d')


# ---------------------------------------------------------------- what is there already (the raised layer)
def lattice(origin_axes, grid, cell):
    """The middle of a grid's cell in the geo frame, as twice its place in quarter units (an odd integer each way for a
    cell of the quarter grid): what tells two grids' blocks apart."""
    origin, axes = origin_axes
    p = np.array([(grid[a][n] + grid[a][n + 1]) / 2 for a, n in enumerate(cell)])
    q = np.asarray(origin, dtype=np.float64) + np.asarray(axes, dtype=np.float64) @ p
    return tuple(int(round(v / STEP * 2)) for v in q)


def covers(grid, cell):
    """The quarter grid's cells (lattice's keys) a cell of a grid aligned with it covers."""
    span = [(grid[a][n], grid[a][n + 1]) for a, n in enumerate(cell)]
    ranges = [range(int(round(lo / STEP)), int(round(hi / STEP))) for lo, hi in span]
    return [(2 * i + 1, 2 * j + 1, 2 * k + 1) for i in ranges[0] for j in ranges[1] for k in ranges[2]]


def taken(parts=None):
    return BODY.raised_points(parts)


def clear(cells, frame, grid, occupied):
    """The cells but those a block of the raised layer (occupied) already fills."""
    return {c: v for c, v in cells.items() if lattice(frame, grid, c) not in occupied}


GEO = (np.zeros(3), np.eye(3))


def inside_box(p, lo, hi, pad=0.0):
    return all(lo[a] - pad < p[a] < hi[a] + pad for a in range(3))


# ---------------------------------------------------------------- stones
def stone(nc, nr, crescent=False):
    """A pale stone of blocks a quarter of a unit, nc x nr (cells (column, row from the bottom, layer), its face out +z): a
    gold setting round it, the stone stepping up to its crown, its facets lit from the upper left, a glint at its crown;
    (crescent) a dark crescent mirrored in it near its top, as the box-built figure's tiara stone has."""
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
            if e > .76:
                hgt, top = 1, GOLD if dx + dy < 0 else GOLD_MID
                side = GOLD_LOW
            else:
                hgt = 2 if e > .5 else 3 if e > .25 else 4
                side = STONE_DEEP
                if hgt == 4:
                    top = STONE_HI
                    crown.append((dx + dy, c, j, hgt))
                elif crescent and -.62 < dy < -.22 and abs(dx) < .55 and e > .3:
                    top = STONE_DEEP
                elif dx + dy < -.15:
                    top = STONE_HI if e < .5 else STONE
                elif dx + dy > .2:
                    top = STONE_LOW
                else:
                    top = STONE
            for k in range(hgt + 1):
                cells[(c, j, k)] = {'*': side, '+z': top} if k == hgt else GOLD_LOW
    if crown:
        _, c, j, hgt = min(crown)
        cells[(c, j, hgt)] = {'*': STONE_DEEP, '+z': WHITE}
    return cells


def tiara_stone(mesh, atlas):
    """The oval stone of the tiara where the skin draws it (the head's front, rows 10 and 11, columns 3 and 4: about (0,
    29)), raised as its outer layer raises it (a dark frame, the stone): stood up, hanging a little lower than the band
    between the eyes, in a gold setting, a dark crescent mirrored in its top."""
    cells = stone(9, 12, crescent=True)
    grid = (steps(-1.125, *[STEP] * 9), steps(27.4, *[STEP] * 12), steps(0, COVER, .16, .16, .16, .16))
    frame = (np.array([0, 0, -4.0]), np.column_stack([(1, 0, 0), (0, 1, 0), (0, 0, -1)]).astype(float))
    sculpture(mesh, atlas, cells, grid, frame, head_weights, skip=('-z',))


def elbow_stones(mesh, atlas):
    """The stones on the outer sides of the elbows where the skin draws them (the arm's outer side, rows 5 and 6, columns
    1 and 2: about (+-7, 18, 0)): two units across, two high."""
    cells = stone(8, 8)

    def build(side, m):
        grid = (steps(-1.0, *[STEP] * 8), steps(17.0, *[STEP] * 8), steps(0, COVER, .14, .14, .14, .14))
        # the grid's first axis along the arm's side from front to back, its third out of it
        frame = (np.array([-7.0, 0, 0]), np.column_stack([(0, 0, 1), (0, 1, 0), (-1, 0, 0)]).astype(float))
        sculpture(mesh, atlas, cells, grid, mirrored(frame, m), rigid(arm_weights(side), (-7.5, 18.0, 0)), skip=('-z',))
    both_sides(build)


def knee_stones(mesh, atlas):
    """The stones on the knees where the skin draws them (the leg's front, rows 6 and 7, columns 1 and 2: about (+-2, 5,
    -2)): two units across, two high."""
    cells = stone(8, 8)

    def build(side, m):
        grid = (steps(-3.0, *[STEP] * 8), steps(4.0, *[STEP] * 8), steps(0, COVER, .14, .14, .14, .14))
        frame = (np.array([0, 0, -2.0]), np.column_stack([(1, 0, 0), (0, 1, 0), (0, 0, -1)]).astype(float))
        sculpture(mesh, atlas, cells, grid, mirrored(frame, m), rigid(leg_weights(side), (-2.0, 5.0, -2.5)), skip=('-z',))
    both_sides(build)


# ---------------------------------------------------------------- the belt and its buckle
def belt(mesh, atlas, skin):
    """The belt round the hips where the skin draws it (the body's rows 9 and 10: y 13 to 15): a band with a lip standing
    further out along its top and its bottom, each block the colour of the skin's pixel under it, its top lip lit and its
    bottom one shaded."""
    x0, x1, z0, z1 = -4.0, 4.0, -2.0, 2.0
    band, lip = COVER + .06, COVER + .26
    xs = [x0 - lip, x0 - band] + list(np.arange(x0, x1 + 1e-6, .5)) + [x1 + band, x1 + lip]
    zs = [z0 - lip, z0 - band] + list(np.arange(z0, z1 + 1e-6, .5)) + [z1 + band, z1 + lip]
    ys = [12.95, 13.2, 14.0, 14.8, 15.05]
    reg = box_regions(16, 16, 8, 12, 4)
    nx, nz = len(xs) - 1, len(zs) - 1

    def px(face, c, row):
        u, v, cw, ch = reg[face]
        return tuple(int(x) for x in skin[v + row, u + min(cw - 1, max(0, c))][:3])
    cells, solid = {}, set()
    for i in range(nx):
        for k in range(nz):
            ring = min(i, nx - 1 - i, k, nz - 1 - k)
            xm, zm = (xs[i] + xs[i + 1]) / 2, (zs[k] + zs[k + 1]) / 2
            for j in range(4):
                if ring >= 2:
                    solid.add((i, j, k))
                    continue
                if ring == 0 and j in (1, 2):
                    continue
                row = 10 if j <= 1 else 9
                if k <= 1:
                    rgb = px('front', int(math.floor(xm - x0)), row)
                elif k >= nz - 2:
                    rgb = px('back', int(math.floor(x1 - xm)), row)
                elif i <= 1:
                    rgb = px('right', int(math.floor(z1 - zm)), row)
                else:
                    rgb = px('left', int(math.floor(zm - z0)), row)
                cells[(i, j, k)] = tone(rgb, (.86, .96, 1.04, 1.12)[j])
    sculpture(mesh, atlas, cells, (xs, ys, zs), GEO, body_weights, solid=solid, cuts=ys)


def buckle(mesh, atlas):
    """The round buckle at the front of the belt where the skin draws it pale (the body's front, rows 9 and 10, columns 3
    and 4): a gold ring round a pale lilac boss, lit from the upper left, a glint on it."""
    n, cen = 11, 5.0
    cells = {}
    for r in range(n):
        for c in range(n):
            dx, dy = c - cen, r - cen
            rad = math.hypot(dx, dy)
            if rad > 5.3:
                continue
            j = n - 1 - r
            lit = dx + dy < -1.0
            if rad > 4.2:
                hgt, top = 1, GOLD if lit else GOLD_MID
            elif rad > 3.3:
                hgt, top = 2, GOLD_HI if lit else GOLD
            elif rad > 1.2:
                hgt, top = 2, LILAC_HI if lit else hexrgb('c3b2d1')
            else:
                hgt, top = 3, WHITE if lit or rad < .6 else LILAC_HI
            for k in range(hgt + 1):
                cells[(c, j, k)] = {'*': GOLD_LOW, '+z': top} if k == hgt else GOLD_LOW
    grid = (steps(-1.375, *[STEP] * n), steps(12.65, *[STEP] * n), steps(0, COVER + .3, .16, .16, .16))
    frame = (np.array([0, 0, -2.0]), np.column_stack([(1, 0, 0), (0, 1, 0), (0, 0, -1)]).astype(float))
    sculpture(mesh, atlas, cells, grid, frame, rigid(body_weights, (0, 13.5, -2.5)), skip=('-z',))


# ---------------------------------------------------------------- the scarf
def scarf(mesh, atlas, occupied):
    """The scarf wound round the top of the chest where the skin draws it (red across the top of its front and its back,
    rows 0 and 1, and over its shoulders): a thick roll before the chest and behind it, under the head, folds wound round
    it; knotted behind on its right."""
    cells = {}
    xs = steps(-4.25, *[STEP] * 34)
    ys = steps(21.75, *[STEP] * 11)
    zs = steps(-3.75, *[STEP] * 30)
    for i in range(len(xs) - 1):
        for j in range(len(ys) - 1):
            for k in range(len(zs) - 1):
                x, y, z = (xs[i] + xs[i + 1]) / 2, (ys[j] + ys[j + 1]) / 2, (zs[k] + zs[k + 1]) / 2
                if -2.0 < z < 2.0:
                    continue
                zc = -2.0 if z < 0 else 2.0
                # the roll's section (y, z), narrowing at its ends towards the arms
                end = 1 - smooth(3.1, 4.25, abs(x))
                ry, rz = 1.32 * (.55 + .45 * end), 1.5 * (.45 + .55 * end)
                e = ((y - 23.05) / ry) ** 2 + ((z - zc) / rz) ** 2
                if e > 1:
                    continue
                # folds wound round it: darker lines slanting across it
                fold = (x * .8 + (y - 23) * 1.1 + (0 if z < 0 else 1.7)) % 1.6
                base = RED_LOW if fold < .3 else RED if fold < 1.05 else RED_MID
                top = RED_HI if fold >= .3 else RED_MID
                cells[(i, j, k)] = {'*': base, '+y': top, '-y': RED_DEEP,
                                    '-z' if z < 0 else '+z': base if e > .55 else (RED_MID if fold >= .3 else RED_LOW)}
    # the knot, behind on its right
    for i in range(len(xs) - 1):
        for j in range(len(ys) - 1):
            for k in range(len(zs) - 1):
                x, y, z = (xs[i] + xs[i + 1]) / 2, (ys[j] + ys[j + 1]) / 2, (zs[k] + zs[k + 1]) / 2
                e = ((x + 2.3) / 1.25) ** 2 + ((y - 22.85) / 1.2) ** 2 + ((z - 3.6) / 1.1) ** 2
                if e <= 1 and z > 2.0:
                    lit = y > 23.2
                    cells[(i, j, k)] = {'*': RED if not lit else RED_MID, '+y': RED_HI, '-y': RED_DEEP, '+z': RED_MID if e < .6 else RED}
    grid = (xs, ys, zs)
    head_lo, head_hi = PARTS['head']['lo'], PARTS['head']['hi']
    cells = {c: v for c, v in clear(cells, GEO, grid, occupied).items()
             if not inside_box([(grid[a][n] + grid[a][n + 1]) / 2 for a, n in enumerate(c)], head_lo, head_hi)}
    sculpture(mesh, atlas, cells, grid, GEO, rigid(body_weights, (0, 23, 0)), shade=False)
    return {lattice(GEO, grid, c) for c in cells}


# ---------------------------------------------------------------- chains: the scarf's end, the loincloth, the hair
def polyline(points, samples=240):
    """Points along a chain's pieces (each piece's share of them by its length), as arrays: places, how far along (units),
    the piece each is on and the way it runs there; and the chain's length."""
    pts = [np.asarray(p, dtype=np.float64) for p in points]
    lengths = [float(np.linalg.norm(b - a)) for a, b in zip(pts[:-1], pts[1:])]
    total = sum(lengths)
    P, A, K, W = [], [], [], []
    done = 0.0
    for k, (a, b, L) in enumerate(zip(pts[:-1], pts[1:], lengths)):
        n = max(2, int(round(samples * L / total)))
        way = (b - a) / L
        for i in range(n):
            t = i / n
            P.append(a + (b - a) * t)
            A.append(done + L * t)
            K.append(k)
            W.append(way)
        done += L
    P.append(pts[-1])
    A.append(total)
    K.append(len(lengths) - 1)
    W.append((pts[-1] - pts[-2]) / lengths[-1])
    return np.array(P), np.array(A), np.array(K), np.array(W), total


def chain_cells(points, width, thick, normal, colour, grid, keep=None, rooted=False):
    """The blocks of a chain laid along points: a flattened tube (width(s) across, thick(s) through: arrays of the share s
    of its length; its flat side facing normal), each block given to the piece whose part of the length it is nearest (its
    group: the piece's number). colour(s, piece, across, through, place) colours a block's faces; keep(places) says which
    blocks may be there at all; rooted (2.165.0: a lock of hair) none behind its root (else its cross-section runs on
    behind it, under the scalp and out before the brow once the lock is thick). Returns {piece: cells}."""
    P, A, K, W, total = polyline(points)
    xs, ys, zs = (np.asarray(g) for g in grid)
    reach = float(max(np.max(width(np.linspace(0, 1, 50))), np.max(thick(np.linspace(0, 1, 50))))) / 2 + .5
    lo, hi = P.min(0) - reach, P.max(0) + reach
    rng = [range(max(0, int(np.searchsorted(g, lo[a])) - 1), min(len(g) - 1, int(np.searchsorted(g, hi[a])) + 1))
           for a, g in enumerate((xs, ys, zs))]
    ii, jj, kk = np.meshgrid(*[np.array(list(r)) for r in rng], indexing='ij')
    ii, jj, kk = ii.ravel(), jj.ravel(), kk.ravel()
    C = np.column_stack([(xs[ii] + xs[ii + 1]) / 2, (ys[jj] + ys[jj + 1]) / 2, (zs[kk] + zs[kk + 1]) / 2])
    mask = np.ones(len(C), bool) if keep is None else keep(C)
    ii, jj, kk, C = ii[mask], jj[mask], kk[mask], C[mask]
    nrm = np.asarray(normal, dtype=np.float64)
    groups = {}
    for start in range(0, len(C), 4096):
        c = C[start:start + 4096]
        d2 = ((c[:, None, :] - P[None, :, :]) ** 2).sum(-1)
        n = np.argmin(d2, axis=1)
        p, way = P[n], W[n]
        s = A[n] / total
        rel = c - p
        ahead = (rel * way).sum(1)
        through = nrm[None, :] - (way @ nrm)[:, None] * way
        ln = np.linalg.norm(through, axis=1)
        through = np.where(ln[:, None] > 1e-6, through / np.maximum(ln, 1e-9)[:, None], np.cross(way, (1.0, 0, 0)))
        through /= np.linalg.norm(through, axis=1)[:, None]
        across_axis = np.cross(way, through)
        w, t = width(s) / 2, thick(s) / 2
        a, b = (rel * across_axis).sum(1), (rel * through).sum(1)
        ok = (w > 1e-3) & (t > 1e-3) & ~((n == len(P) - 1) & (ahead > .3))
        if rooted:
            ok &= ~((n == 0) & (ahead < -.3))
        ok &= (a / np.maximum(w, 1e-6)) ** 2 + (b / np.maximum(t, 1e-6)) ** 2 <= 1
        for m in np.nonzero(ok)[0]:
            piece = int(K[n[m]])
            cell = (int(ii[start + m]), int(jj[start + m]), int(kk[start + m]))
            groups.setdefault(piece, {})[cell] = colour(float(s[m]), piece, float(a[m] / w[m]), float(b[m] / t[m]), c[m])
    return groups


def chain_weights(prefix, pieces):
    names = [f'{prefix}_{k}' if pieces > 1 else prefix for k in range(pieces)]
    return lambda piece: (lambda p, b=names[piece]: {b: 1.0})


# (2.165.0) a wave in it (down, up a little, down), as cloth flies
SCARF_END = [(-2.2, 22.7, 4.4), (-3.0, 21.3, 6.9), (-3.7, 20.9, 9.3), (-4.2, 19.1, 11.4), (-4.5, 18.6, 13.4)]


def scarf_end(mesh, atlas, occupied):
    """The scarf's end flying back from the knot (a chain of four pieces, scarf_tail_0 to scarf_tail_3, as the box-built figure's):
    a ribbon standing up, its flat sides to either side, narrowing to a frayed end."""
    def width(s):
        # (2.165.0) a broad cloth (it read as a stick), widening a little before it narrows
        return 3.4 + .5 * np.sin(np.pi * np.minimum(s / .45, 1)) - 1.4 * s

    def thick(s):
        return np.full_like(s, .6, dtype=np.float64)

    def colour(s, piece, across, through, c):
        stripe = (s * 9 + across * 1.2) % 2
        base = RED if stripe < 1.3 else RED_MID
        # its edges rolled darker, its middle lit
        edge = abs(across)
        face = RED_HI if edge < .3 else base if edge < .78 else RED_LOW
        return {'*': base, '+y': RED_HI, '-y': RED_LOW, '+x': face, '-x': tone(face, .86)}

    def forked(C):
        """(2.165.0) Its end forked, as a scarf's end is cut: a notch up its middle over the last of its length."""
        P, A, K, W, total = polyline(SCARF_END)
        out = np.ones(len(C), bool)
        for start in range(0, len(C), 2048):
            c = C[start:start + 2048]
            n = np.argmin(((c[:, None, :] - P[None, :, :]) ** 2).sum(-1), axis=1)
            s = A[n] / total
            across = np.cross(W[n], (1.0, 0, 0))
            across /= np.linalg.norm(across, axis=1)[:, None]
            a = ((c - P[n]) * across).sum(1)
            out[start:start + 2048] = ~((s > .8) & (np.abs(a) < (s - .8) / .2 * .95))
        return out
    grid = (steps(-6.5, *[STEP] * 22), steps(14.5, *[STEP] * 40), steps(3.5, *[STEP] * 46))
    groups = chain_cells(SCARF_END, width, thick, (1, 0, 0), colour, grid, keep=forked)
    groups = {piece: clear(cells, GEO, grid, occupied) for piece, cells in groups.items()}
    sculpture_groups(mesh, atlas, groups, grid, GEO, chain_weights('scarf_tail', 4), shade=False)


CLOTH_TOP = 13.0
CLOTH_PIVOTS = (13.0, 10.75, 8.5)
HEM_FRONT = (6.5, 6.25, 6.75, 6.0, 6.5, 6.25, 6.75, 6.25, 6.0, 6.5, 6.25, 6.75, 6.0, 6.5, 6.25, 6.5, 6.75, 6.25, 6.5, 6.0, 6.5, 6.25)
HEM_BACK = tuple(h - .75 for h in HEM_FRONT[::-1])


def loincloth(mesh, atlas, side):
    """A flap of the loincloth hanging from under the belt (before or behind the hips: the skin draws its top white in the
    middle of the body's last row and down the inside of the thighs), widening a little to its hem, torn at its hem, long
    folds standing out of it; three pieces (cloth_front, _1, _2 or cloth_back, ...) so that it can flutter."""
    front = side == 'front'
    nc = 22
    hem = HEM_FRONT if front else HEM_BACK
    xs = steps(-2.75, *[STEP] * nc)
    ys = steps(4.5, *[STEP] * 34)
    zs = steps(-3.6, STEP, STEP, STEP) if front else steps(2.85, STEP, STEP, STEP)
    # its layers: (a fold, its outside, its inside) before the hips; (its inside, its outside, a fold) behind them
    k_fold, k_out, k_in = (0, 1, 2) if front else (2, 1, 0)
    out_face, in_face = ('-z', '+z') if front else ('+z', '-z')
    groups = {}
    for c in range(nc):
        x = (xs[c] + xs[c + 1]) / 2
        for j in range(len(ys) - 1):
            y = (ys[j] + ys[j + 1]) / 2
            if y > CLOTH_TOP or y < hem[c]:
                continue
            half = 2.25 + .5 * (CLOTH_TOP - y) / (CLOTH_TOP - 6.0)
            if abs(x) > half:
                continue
            fold = c % 4 in (1, 2) and 2 <= c <= nc - 3
            edge = abs(x) > half - .3
            if y < hem[c] + .5:
                rgb = CLOTH_LOW
            elif y > CLOTH_TOP - .5 or edge:
                rgb = CLOTH_MID
            else:
                rgb = hexrgb('f8f2fa') if fold else CLOTH
            piece = 0 if y > CLOTH_PIVOTS[1] else 1 if y > CLOTH_PIVOTS[2] else 2
            cells = groups.setdefault(piece, {})
            cells[(c, j, k_out)] = {'*': CLOTH_DEEP, out_face: rgb, '+y': CLOTH_MID, '-y': CLOTH_LOW}
            cells[(c, j, k_in)] = {'*': CLOTH_DEEP, in_face: tone(CLOTH_LOW, .8), '+y': CLOTH_MID, '-y': CLOTH_LOW}
            if fold and not edge and hem[c] + .25 < y < CLOTH_TOP - .5:
                cells[(c, j, k_fold)] = {'*': CLOTH_MID, out_face: tone(rgb, 1.03), '+y': CLOTH, '-y': CLOTH_LOW}
    prefix = 'cloth_' + side
    names = [prefix, prefix + '_1', prefix + '_2']
    sculpture_groups(mesh, atlas, groups, (xs, ys, zs), GEO, lambda piece: (lambda p, b=names[piece]: {b: 1.0}), shade=False)


# The mane: (root, first way, last way, length, width, thickness, the way its flat side faces, wave (degrees), phase).
# As the box-built figure's (tools/stand/make_star_platinum_classic.py MANE), for this head: rising straight up off the crown behind the
# tiara and fanning out, thick wavy locks in three rows, front, middle and back, the outer ones leaning further out the
# higher they go, their tips curling outwards; a lock puffing out over each temple and up; two hanging behind; two thick
# cores filling it so that it reads as one mass of hair.
FRONT, BACK = (0, 0, -1), (0, 0, 1)
CORES = [
    ((0.0, 31.0, -1.2), (0, 1, .15), (0, .8, .55), 6.4, 7.4, 3.8, FRONT, 0, 0),
    ((0.0, 31.0, 1.6), (0, .9, .45), (0, .6, .8), 6.2, 7.0, 3.6, BACK, 0, 0),
]


def _pair(root, d0, d1, *rest):
    x, y, z = root
    return [((-x, y, z), (-d0[0], d0[1], d0[2]), (-d1[0], d1[1], d1[2]), *rest),
            ((x, y, z), d0, d1, *rest)]


LOCKS = [
    # the front row, rising off the crown behind the tiara
    ((0.0, 31.8, -2.6), (0, 1, .05), (0, .75, .65), 7.0, 3.6, 1.9, FRONT, 7, 0.0),
    *_pair((2.3, 31.7, -2.5), (.3, 1, .05), (.75, .7, .4), 7.2, 3.6, 1.8, FRONT, 7, 1.1),
    *_pair((3.6, 31.3, -2.2), (.8, 1, 0), (1, .35, .2), 6.8, 3.3, 1.7, FRONT, 8, .6),
    # the middle row
    ((0.0, 32.3, 0.2), (0, 1, .25), (0, .6, .8), 7.8, 4.0, 2.1, FRONT, 8, 2.8),
    *_pair((2.6, 32.2, 0.3), (.4, 1, .2), (.85, .6, .55), 8.0, 3.9, 1.9, FRONT, 8, .4),
    *_pair((3.9, 31.6, 0.4), (.9, .9, .15), (1, .25, .45), 7.8, 3.6, 1.8, FRONT, 9, 2.1),
    # the back row, rising and leaning back
    ((0.0, 32.0, 2.8), (0, .85, .55), (0, .55, .95), 7.8, 4.0, 2.0, BACK, 8, 1.4),
    *_pair((2.5, 31.8, 2.7), (.4, .85, .5), (.75, .45, .85), 7.6, 3.6, 1.9, BACK, 8, 2.6),
    *_pair((3.8, 31.1, 2.4), (.85, .7, .45), (.9, .25, .8), 6.9, 3.1, 1.7, BACK, 9, 1.2),
    # a lock puffing out over each temple and up
    *_pair((4.1, 30.2, -1.0), (1, .4, 0), (.5, 1, .1), 5.8, 2.7, 1.5, FRONT, 6, .3),
    # the back of the head, below the mane
    *_pair((1.8, 29.0, 4.1), (.25, -.3, 1), (.35, -.7, .7), 5.4, 3.0, 1.3, (0, 1, 0), 7, 2.2),
]
MANE = CORES + LOCKS
SPLIT = (.3, .27, .24, .19)
WIDTHS = (1, .9, .72, .45)
# (2.165.0) rounder: from the side a lock is nearly as wide as from before it (it read as a flat comb)
THICKS = (1.3, 1.16, .92, .62)


def _norm(v):
    v = np.asarray(v, dtype=np.float64)
    return v / np.linalg.norm(v)


def _slerp(a, b, t):
    a, b = _norm(a), _norm(b)
    om = math.acos(float(np.clip(a @ b, -1, 1)))
    if om < 1e-4:
        return a
    return (math.sin((1 - t) * om) * a + math.sin(t * om) * b) / math.sin(om)


def _rotate(v, axis, deg):
    axis = _norm(axis)
    a = math.radians(deg)
    return v * math.cos(a) + np.cross(axis, v) * math.sin(a) + axis * (axis @ v) * (1 - math.cos(a))


def lock_points(lock):
    """A lock's joints, root first (as the box-built figure's: each piece turned a little further from its first way to its last,
    rippling up and down along its length)."""
    root, d0, d1, length, width, thick, nrm, wave, phase = lock
    pts = [np.array(root, dtype=np.float64)]
    for k, part in enumerate(SPLIT):
        d = _slerp(d0, d1, ((k + .5) / len(SPLIT)) ** .8)
        across = np.cross(d, _norm(nrm))
        if np.linalg.norm(across) > 1e-6:
            d = _rotate(d, across, wave * math.sin(k * 2.1 + phase))
        pts.append(pts[-1] + d * length * part)
    return pts


def _taper(table, s):
    """A lock's width or thickness at the share s of its length (each piece's own, narrowing to a point at its tip)."""
    edges = np.concatenate([[0], np.cumsum(SPLIT)])
    ends = list(table[1:]) + [0.0]
    s = np.asarray(s, dtype=np.float64)
    k = np.clip(np.searchsorted(edges, s, side='right') - 1, 0, len(SPLIT) - 1)
    t = np.clip((s - edges[k]) / np.array(SPLIT)[k], 0, 1)
    a, b = np.array(table)[k], np.array(ends)[k]
    return a + (b - a) * t * t * (3 - 2 * t)


def hair_colour(s, piece, across, through, c, lock):
    """A block of a lock: black with the skin's violet sheen. (2.165.0) Shaded as a strand, round: lit along its middle
    and dark at its edges (across its width), the face it turns out (its flat side) lit most, a band of sheen down its
    length where the light from above catches it, its root and its tip darker, its underside darkest."""
    nrm = lock[6]
    out_face = '-z' if nrm[2] < 0 else '+z' if nrm[2] > 0 else '+y'
    edge = min(1.0, abs(across))
    band = .2 < s < .78
    lit = HAIR_HI if edge < .34 and band else HAIR_SHEEN if edge < .62 and s < .9 else HAIR_MID if edge < .85 else DARK3
    side = HAIR_MID if abs(through) < .45 and band else DARK3
    top = HAIR_HI if edge < .5 and band else HAIR_SHEEN if s < .9 else DARK3
    colours = {'*': DARK3, '+y': top, '-y': DARK if s > .2 else DEEP, '-z': DARK2, '+z': DARK2, '+x': side, '-x': side}
    colours[out_face] = lit
    return colours


HAIR_STEP = .5    # the mane's blocks (units): half a unit, the ornaments' quarter units would draw it with twice the faces
BLEND = .06       # how far either side of a lock's joint (a share of its length) its pieces blend into each other


def lock_weights(index):
    """A lock carried smoothly along its length: each point by the piece it is nearest along the lock, blending into the
    next piece over a short span about each joint, so that the pieces bend into one another without a step."""
    P, A, K, W, total = polyline(lock_points(MANE[index]))
    joints = np.cumsum(SPLIT)[:-1]
    names = [f'hair_{index:02d}_{k}' for k in range(4)]

    def weights(p):
        n = int(np.argmin(((P - np.asarray(p, dtype=np.float64)) ** 2).sum(1)))
        s = A[n] / total
        for k, e in enumerate(joints):
            if abs(s - e) < BLEND:
                t = float(smooth(e - BLEND, e + BLEND, s))
                return {names[k]: 1 - t, names[k + 1]: t}
        return {names[int(np.searchsorted(joints, s))]: 1.0}
    return weights


def mane(mesh, atlas, occupied):
    """The mane: every lock's blocks, the front row's first and the cores' last (each block belongs to the first lock
    that has it, and none to the head itself nor where the raised layer is); each lock a chain of four pieces,
    hair_NN_0 to hair_NN_3, carried by the head, bending smoothly along its length. A face between two locks is drawn
    on either side (they sway apart), but not between their first pieces (by the crown, hardly moving apart)."""
    grid = (steps(-14.0, *[HAIR_STEP] * int(28 / HAIR_STEP)), steps(24.0, *[HAIR_STEP] * int(21 / HAIR_STEP)),
            steps(-10.0, *[HAIR_STEP] * int(25 / HAIR_STEP)))
    head_lo, head_hi = PARTS['head']['lo'], PARTS['head']['hi']
    claimed = set()
    order = list(range(len(CORES), len(MANE))) + list(range(len(CORES)))
    all_groups = {}
    for index in order:
        lock = MANE[index]
        root, d0, d1, length, width, thick, nrm, wave, phase = lock
        pts = lock_points(lock)
        groups = chain_cells(pts, lambda s, w=width: w * _taper(WIDTHS, s), lambda s, t=thick: t * _taper(THICKS, s), nrm,
                             lambda s, piece, a, b, c, lk=lock: hair_colour(s, piece, a, b, c, lk), grid,
                             keep=lambda C: ~np.all((C > np.array(head_lo)) & (C < np.array(head_hi)), axis=1), rooted=True)
        for piece, cells in groups.items():
            keep = {}
            for cell, v in cells.items():
                if cell in claimed or any(q in occupied for q in covers(grid, cell)):
                    continue
                keep[cell] = v
            claimed |= set(keep)
            all_groups[(index, piece)] = keep
    weights = {index: lock_weights(index) for index in range(len(MANE))}
    sculpture_groups(mesh, atlas, all_groups, grid, GEO, lambda key: weights[key[0]], shade=False,
                     joins=lambda a, b: a[0] == b[0] or (a[1] == 0 and b[1] == 0))
    return sum(len(c) for c in all_groups.values())


# ---------------------------------------------------------------- the Star Finger
FINGER_ROOT, FINGER_LEN, FINGER_W = (-5.5, 12.0, -.725), 3.0, .75


def fingers(mesh, atlas):
    """(As the box-built figure's, 2.60.0) The right fist's first two fingers held straight out of it from its end, side by side,
    shown only while the game stretches them out (client/stand/StarPlatinumRenderer): the skin's violet, lit on top."""
    cells = {}
    nx, nz, ny = 3, 7, 12
    for i in range(nx):
        for j in range(ny):
            for k in range(nz):
                if k == 3 or (j == 0 and (i in (0, nx - 1)) and k in (0, 2, 4, 6)):
                    continue
                tipcol = LILAC_HI if j == 0 else LILAC
                cells[(i, j, k)] = {'*': LILAC_LOW, '-z': LILAC, '+x': LILAC, '-x': LILAC_LOW, '-y': tipcol, '+y': LILAC}
    grid = (steps(FINGER_ROOT[0] - FINGER_W / 2, *[STEP] * nx), steps(FINGER_ROOT[1] - FINGER_LEN, *[STEP] * ny),
            steps(-1.6, *[STEP] * nz))
    sculpture(mesh, atlas, cells, grid, GEO, lambda p: {'right_finger': 1.0}, shade=False, ao=False)


# ---------------------------------------------------------------- the eyelids
# (2.166.0, user request: "스타플래티나는 표정이나 그런거"; since its own look is this body, user request: "스타플래티나 너
# 잘못 만들었어 지금 만들고 있는게 스킨이야") each upper eyelid a thin plate lying just before the face over its eye (the
# eyes two pixels wide and one high, from 26.5 down to 25.5 units: EYE_SHAPE), a little wider and taller than it, its top
# edge its bone's pivot: the game shows it scaled down from there as far as the eye closes and hides it while the eye is
# open (client/stand/StarPlatinumModel, StarPlatinumRenderer). In the face's own dark round the eyes, the edge it closes
# with a dim line (a shut eye reads as a line, not as no eye); neither shaded nor shading (hidden but for a moment).
LID_TOP, LID_HIGH, LID_EDGE, LID_PAD, LID_Z, LID_DEPTH = 26.55, 1.1, .25, .05, -4.06, .05
LID_DARK, LID_LINE = hexrgb('222129'), hexrgb('433d5e')
LIDS = {'right_lid': (-3.0, -1.0), 'left_lid': (1.0, 3.0)}


def lids(mesh, atlas):
    for bone, (x0, x1) in LIDS.items():
        cells = {(0, 0, 0): LID_LINE, (0, 1, 0): LID_DARK}
        grid = (steps(x0 - LID_PAD, x1 - x0 + 2 * LID_PAD), steps(LID_TOP - LID_HIGH, LID_EDGE, LID_HIGH - LID_EDGE),
                steps(LID_Z, LID_DEPTH))
        sculpture(mesh, atlas, cells, grid, GEO, lambda p, b=bone: {b: 1.0}, shade=False, ao=False)


# ---------------------------------------------------------------- the skeleton
# (name, parent, pivot) in the geo frame: the bones Star Platinum's stances turn (but its shoulder pads, here the arms'
# own tops), at this body's joints; the Star Finger's; the scarf's end, the loincloth's and the hair's chains
SKELETON = [
    ('root', None, (0, 0, 0)),
    ('hips', 'root', (0, 13, 0)),
    ('torso', 'hips', (0, 15.6, 0)),
    ('chest', 'torso', (0, 19.0, 0)),
    ('neck', 'chest', (0, 24.0, 0)),
    ('head', 'neck', (0, 24.2, 0)),
    ('right_arm', 'chest', (-5.5, 22, 0)),
    ('right_forearm', 'right_arm', (-5.5, 18, 0)),
    ('right_hand', 'right_forearm', (-5.5, 14.5, 0)),
    ('right_finger', 'right_hand', FINGER_ROOT),
    ('left_arm', 'chest', (5.5, 22, 0)),
    ('left_forearm', 'left_arm', (5.5, 18, 0)),
    ('left_hand', 'left_forearm', (5.5, 14.5, 0)),
    ('right_leg', 'hips', (-2, 12, 0)),
    ('right_shin', 'right_leg', (-2, 6, 0)),
    ('right_foot', 'right_shin', (-2, 2, 0)),
    ('left_leg', 'hips', (2, 12, 0)),
    ('left_shin', 'left_leg', (2, 6, 0)),
    ('left_foot', 'left_shin', (2, 2, 0)),
]
for _k in range(4):
    SKELETON.append((f'scarf_tail_{_k}', 'chest' if _k == 0 else f'scarf_tail_{_k - 1}', tuple(SCARF_END[_k])))
for _side, _z in (('front', -3.1), ('back', 3.1)):
    for _k, _y in enumerate(CLOTH_PIVOTS):
        _n = f'cloth_{_side}' + ('' if _k == 0 else f'_{_k}')
        _p = 'hips' if _k == 0 else f'cloth_{_side}' + ('' if _k == 1 else f'_{_k - 1}')
        SKELETON.append((_n, _p, (0, _y, _z)))
for _i, _lock in enumerate(MANE):
    _pts = lock_points(_lock)
    for _k in range(4):
        SKELETON.append((f'hair_{_i:02d}_{_k}', 'head' if _k == 0 else f'hair_{_i:02d}_{_k - 1}', tuple(_pts[_k])))
for _bone, (_x0, _x1) in LIDS.items():
    SKELETON.append((_bone, 'head', ((_x0 + _x1) / 2, LID_TOP, LID_Z + LID_DEPTH / 2)))
BONES = [n for n, _, _ in SKELETON]


# ---------------------------------------------------------------- the face
# (2.164.0, user request: "눈이 너무 커"; asked with three drafts in the game and answered: "A: 가로 2 × 세로 1") the head's
# front painted four texels a pixel at the texture's (0, 64): the skin's face as it is but its eyes, two pixels square
# each on the skin (rows 5 and 6; columns 1 and 2, its right eye, and 5 and 6, its left: the white on the outside, the
# green on the inside), two pixels wide and one high where they were, their middles kept
FACE_AT, FACE_K = (0, 64), 4
# the eyes in texels, each from its outer edge: (white texels, green texels, its top, its height); SP_EYES=skin draws the
# skin's own (for comparing)
EYES = os.environ.get('SP_EYES', 'small')
EYE_SHAPE = (4, 4, 22, 4)


def face(skin):
    """The head's front as the texture holds it (FACE_K texels a pixel): the skin's, its eyes smaller (EYE_SHAPE)."""
    base = skin[8:16, 8:16]
    k = FACE_K
    img = np.repeat(np.repeat(base, k, axis=0), k, axis=1).copy()
    if EYES == 'skin':
        return img
    whites, greens, top, high = EYE_SHAPE
    dark = base[4, 3]
    for c0, outer, way in ((1, 1 * k, 1), (5, 7 * k - 1, -1)):
        img[5 * k:7 * k, c0 * k:(c0 + 2) * k] = dark
        # the middle kept: the eye's width centred where the two pixels were
        width = whites + greens
        start = outer + way * ((2 * k - width) // 2)
        for i in range(width):
            x = start + way * i
            white = i < whites
            # the top row a little darker (the skin's own upper row), the rest the skin's lower row
            img[top:top + high, x] = base[6, 1 if way > 0 else 6] if white else base[6, 2 if way > 0 else 5]
            img[top, x] = base[5, 1 if way > 0 else 6] if white else base[5, 2 if way > 0 else 5]
    return img


def build(skin):
    atlas = Atlas(skin, BODY.used())
    atlas.reserve(*FACE_AT, face(skin))
    mesh = Mesh()
    raised = 0
    for part in PARTS:
        BODY.skin_box(mesh, part, paint={'front': (*FACE_AT, FACE_K)} if part == 'head' else None)
        raised += BODY.outer_layer(mesh, atlas, skin, part)
    tiara_stone(mesh, atlas)
    elbow_stones(mesh, atlas)
    knee_stones(mesh, atlas)
    belt(mesh, atlas, skin)
    buckle(mesh, atlas)
    wound = scarf(mesh, atlas, taken(('body', 'head', 'right_arm', 'left_arm')))
    scarf_end(mesh, atlas, wound)
    loincloth(mesh, atlas, 'front')
    loincloth(mesh, atlas, 'back')
    hair = mane(mesh, atlas, taken(('head',)))
    fingers(mesh, atlas)
    lids(mesh, atlas)
    return mesh, atlas, raised, hair


def main():
    if SKIN is None:
        raise SystemExit(__doc__)
    skin = np.array(Image.open(SKIN).convert('RGBA'))
    if skin.shape[:2] != (64, 64):
        raise SystemExit('the skin must be 64x64')
    mesh, atlas, raised, hair = build(skin)
    pos, quads = write_body(mesh, atlas, SKELETON, ROOT, NAME, bounds=(6, 5, (0, 2.0, 0)))
    print(summary(pos, quads, len(BONES), raised, atlas) + f'; {hair} blocks of hair')


if __name__ == '__main__':
    main()
