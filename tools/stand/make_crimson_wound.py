#!/usr/bin/env python3
"""python3 -I tools/stand/make_crimson_wound.py [FOLDER] [--preview PNG]

King Crimson's R, the round hole it leaves through the belly (2.235.0, user request: "배가 동그라미 모양으로 뚫려 그리고
출혈"): the pictures of it, made here from shapes and noise (nothing from anywhere), the same bytes every run.

  textures/entity/king_crimson_wound/blood_<stage>.png   256x256, on a player's skin's layout (64x64, four texels to its
      pixel; tools/stand/make_blood.py has how blood is laid on it): what is on the body round the hole, on the belly and
      on the back: the flesh torn up at its edge, the blood thrown out from it as it was opened (stage 0), and run down
      from it over the hips and the legs (stage 1: the game crosses from one to the other over a few seconds). The hole
      itself is not cut in it: the game cuts it out of the body and of this with one circle (the shader stone_free_body),
      so what is painted inside is seen only as the hole is drawn shut.
  textures/entity/king_crimson_wound/blood_back_<stage>.png   (2.240.0) the same round a hole through the back, up where
      the Epitaph's brand lies (CrimsonBrand): BACK_Y.
  textures/entity/king_crimson_wound/inside.png          64x16: the wall of the hole, once round it (u) from the one face
      of the body to the other (v): raw at both ends, dark in the middle of the body.

The hole's middle and its size are CrimsonWound.DOWN (the back's: BACK) and CrimsonWound.RADIUS (HOLE_Y, BACK_Y and
HOLE_R here, in skin pixels).
"""
import math
import pathlib
import sys

import numpy as np
from PIL import Image

HERE = pathlib.Path(__file__).resolve().parent
_argv, sys.argv = sys.argv, sys.argv[:1]
sys.path.insert(0, str(HERE))
sys.dont_write_bytecode = True
from make_blood import BOXES, K, OUTER, Field, faces, noise, save, smooth  # noqa: E402
sys.argv = _argv

PREVIEW = sys.argv[sys.argv.index('--preview') + 1] if '--preview' in sys.argv else None
args = [a for a in sys.argv[1:] if not a.startswith('--') and a != PREVIEW]
OUT = pathlib.Path(args[0]) if args else HERE.parents[1] / 'src/main/resources/assets/celestialfall'

HOLE_Y, HOLE_R, BACK_Y = 8.16, 2.35, 5.25
# fresh, and a good deal of it: its rim, its red, deeper where it is thick, a wet gloss
FRESH = tuple(np.array(c) / 255 for c in ((66, 3, 9), (158, 13, 23), (112, 6, 15), (238, 116, 116)))
# flesh, from the dark inside of the body to a raw, wet edge
FLESH = np.array([(24, 2, 7), (58, 4, 12), (100, 8, 19), (146, 19, 28), (190, 46, 50), (230, 112, 104)]) / 255


def tone(v):
    """Flesh in cel tones, their edges a little soft: {v} from 0, the dark, to 1, the raw edge."""
    v = np.clip(v, 0, .9999) * (len(FLESH) - 1)
    i = np.floor(v).astype(int)
    k = smooth(.36, .64, v - i)[..., None]
    return FLESH[i] * (1 - k) + FLESH[np.minimum(i + 1, len(FLESH) - 1)] * k


def blood(stage, seed=2350, hole_y=HOLE_Y):
    """The blood on the body and the torn edge of the hole: RGBA."""
    f = Field(64 * K, 64 * K)
    boxes = {b[0]: b for b in BOXES}
    # each side of the body: the torso's face and, under its two halves, the legs' (as that face is seen, left to right)
    sides = {'front': ('right_leg', 'left_leg'), 'back': ('left_leg', 'right_leg')}
    middles = []
    for n, (face, legs) in enumerate(sides.items()):
        rng = np.random.default_rng(seed + 31 * n)
        x0, y0, w, h, _ = faces(*boxes['body'][1:6])[face]
        torso = (x0, y0, w, h)
        cx, cy, r = x0 + w / 2, y0 + hole_y * K, HOLE_R * K
        middles.append((torso, cx, cy))
        # round the hole, uneven; more of it under it
        f.pool(cx, cy, r * 1.2, rng, torso, waves=7, wobble=.12)
        f.pool(cx + rng.uniform(-1, 1), cy + r * .55, r * .92, rng, torso, waves=5, wobble=.2)
        # thrown out of it
        for a in range(11):
            ang = a / 11 * 2 * np.pi + rng.uniform(-.22, .22)
            f.arm(cx, cy, ang, r * 1.05, r * rng.uniform(.25, .95), rng.uniform(.35, .62) * K * .5, torso)
        for a in range(17):
            ang, far = rng.uniform(0, 2 * np.pi), r * rng.uniform(1.5, 2.6)
            f.disc(cx + math.cos(ang) * far, cy + math.sin(ang) * far, rng.uniform(.14, .38) * K, torso)
        # and run down: over the hips, and on down the legs
        for dx, width, first, leg_run in ((-.86, .5, 1.6, 4.5), (-.5, .74, 2.6, 8.4), (-.08, .56, 1.9, 0), (.3, .84, 3.0, 9.6), (.66, .52, 1.7, 5.8), (.95, .4, 1.1, 0)):
            x = cx + dx * r
            top = cy + math.sqrt(max(r * r - (dx * r) ** 2, 0)) * .9
            wide, sway = width * K * .5, rng.uniform(-.4, .4) * K * .4
            jitter = rng.uniform(.9, 1.1)
            if stage == 0:
                f.drip(x, top, first * K * jitter, wide, torso, sway)
                continue
            f.drip(x, top, y0 + h - top + 2 * K if leg_run else (first + 1.5) * K, wide, torso, sway)
            if leg_run:
                half = 0 if x + sway < x0 + w / 2 else 1
                lx, ly, lw, lh, _ = faces(*boxes[legs[half]][1:6])[face]
                f.drip(lx + (x + sway - x0 - half * w / 2), ly - 2 * K, (2 + leg_run * jitter) * K, wide * .86, (lx, ly, lw, lh), rng.uniform(-.4, .4) * K * .5)
    img = f.paint(seed + 7, colours=FRESH)
    # the flesh torn up at the hole's edge: raw at the edge itself, darker outwards, ragged; the dark of the body inside it
    lumps, fine = noise(64 * K, 64 * K, seed + 11, 3.2), noise(64 * K, 64 * K, seed + 12, 1.6)
    for n, (torso, cx, cy) in enumerate(middles):
        away = np.hypot(f.x - cx, f.y - cy) - HOLE_R * K
        turn = np.arctan2(f.y - cy, f.x - cx)
        rng = np.random.default_rng(seed + 61 + n)
        width = np.full_like(away, 2.3)
        for k in (3, 5, 8, 13):
            width += rng.uniform(.35, .8) * np.sin(k * turn + rng.uniform(0, 6.28))
        shown = smooth(-.35, .35, width - away) * f.inside(torso)
        v = np.where(away > 0, .8 - .5 * np.clip(away / np.maximum(width, .5), 0, 1), .8 - .8 * smooth(0, 6, -away))
        flesh = tone(v + .34 * (lumps - .5) + .26 * (fine - .5))
        a = shown[..., None]
        img[..., :3] = img[..., :3] * (1 - a) + flesh * a
        img[..., 3] = np.maximum(img[..., 3], shown)
    # the outer layer's boxes carry the same
    for name, u0, v0, w, h, d, _ in BOXES:
        ou, ov = OUTER[name]
        sw, sh = (2 * d + 2 * w) * K, (d + h) * K
        img[ov * K:ov * K + sh, ou * K:ou * K + sw] = img[v0 * K:v0 * K + sh, u0 * K:u0 * K + sw]
    return img


def round_noise(h, w, seed, scale):
    """Noise that goes on without a seam round a ring w pixels long (its last fifth crosses into what comes before its start)."""
    n = w // 5
    a = noise(h, w + n, seed, scale)
    k = smooth(0, 1, np.arange(n) / n)
    out = a[:, n:].copy()
    out[:, w - n:] = a[:, w:] * (1 - k) + a[:, :n] * k
    return out


def inside(seed=2360):
    """The hole's wall: RGBA. Raw at both faces of the body, dark within, fibres of it running through."""
    W, H = 64, 16
    y = (np.arange(H) + .5)[:, None] / H
    deep = 1 - np.abs(y * 2 - 1)
    lumps, fibre = round_noise(H, W, seed, 6), round_noise(H, W, seed + 1, 1.7)
    out = np.ones((H, W, 4))
    out[..., :3] = tone(.8 - .74 * smooth(0, .72, deep) + .3 * (lumps - .5) + .34 * (fibre - .5) * (1 - .5 * deep))
    return out


def main():
    made = [blood(0), blood(1)]
    for stage, img in enumerate(made):
        save(img, OUT / f'textures/entity/king_crimson_wound/blood_{stage}.png')
    for stage in range(2):
        save(blood(stage, 2400, BACK_Y), OUT / f'textures/entity/king_crimson_wound/blood_back_{stage}.png')
    wall = inside()
    save(wall, OUT / 'textures/entity/king_crimson_wound/inside.png')
    if PREVIEW:
        ground = np.array([150, 130, 118]) / 255

        def over(img):
            a = img[..., 3:4]
            return img[..., :3] * a + ground * (1 - a)
        tiles, boxes = [], {b[0]: b for b in BOXES}
        for img in made:
            for face, legs in (('front', ('right_leg', 'left_leg')), ('back', ('left_leg', 'right_leg'))):
                x0, y0, w, h, _ = faces(*boxes['body'][1:6])[face]
                shown = over(img)
                torso = np.kron(shown[y0:y0 + h, x0:x0 + w], np.ones((8, 8, 1)))
                # (the game's circle, cut out of it)
                yy, xx = np.mgrid[0:torso.shape[0], 0:torso.shape[1]] + .5
                torso[np.hypot(xx - w * 4, yy - HOLE_Y * K * 8) < HOLE_R * K * 8] = (.45, .62, .82)
                parts = []
                for leg in legs:
                    a, b, c, d, _ = faces(*boxes[leg][1:6])[face]
                    parts.append(np.kron(shown[b:b + d, a:a + c], np.ones((8, 8, 1))))
                tiles += [np.concatenate([torso, np.concatenate(parts, 1)]), np.ones((torso.shape[0] + parts[0].shape[0], 16, 3))]
        body = np.concatenate(tiles, 1)
        f = np.kron(over(wall), np.ones((12, 12, 1)))
        pad = np.ones((f.shape[0], body.shape[1], 3))
        pad[:, :min(f.shape[1], body.shape[1])] = f[:, :body.shape[1]]
        Image.fromarray((np.concatenate([body, pad]) * 255).round().astype(np.uint8)).save(PREVIEW)
    print('blood', made[0].shape, 'inside', wall.shape)


if __name__ == '__main__':
    main()
