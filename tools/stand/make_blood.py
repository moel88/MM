#!/usr/bin/env python3
"""python3 -I tools/stand/make_blood.py [FOLDER] [--preview PNG]

Crazy Diamond's T, its user's blood (2.173.0, user request: "그냥 t스킬은 내 몸에소 피를 뿌려 적에게 맞히고 적은 1초동안 80%
슬로우 되고 1초동안 피가 화면을 가려 그리고 피는 20초까지 묻어"): the pictures of it, made here from shapes and noise
(nothing from anywhere), the same bytes every run.

  textures/entity/crazy_diamond_blood/<side>_<stage>.png   256x256, on a player's skin's layout (64x64, four texels to
      its pixel): the blood on whom the splash struck, drawn over their body as it is posed (DiamondBloodFeature, and the
      dummy's layer: its box UVs are the same). <side> is where the splash came from as their body stood (front, back,
      left, right: their own left and right); stage 0 as it lands, stage 1 with its drips run further down (the game
      crosses from one to the other over its first seconds). The outer layer's boxes (hat, jacket, sleeves, trousers)
      carry the same blood as the body's, so it shows over whatever a skin wears there.
  textures/gui/crazy_diamond_blood_screen_<stage>.png      1024x576: the blood over the screen of whom it struck for a
      second (DiamondBloodHud), its pools over the middle of the view, drops round them, a dark red edge; stage 1 with
      its drips run down.

The faces of a skin's box (its corner u0, v0 and its width, height and depth w, h, d): top (u0+d, v0), bottom (u0+d+w,
v0), then along v0+d its right side (the body's own right), front, left side and back. The blood's colour: a dark rim
(blood dries darker at its edge), its red, a wet gloss here and there.
"""
import math
import pathlib
import sys

import numpy as np
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[2]
args = [a for a in sys.argv[1:] if not a.startswith('--')]
OUT = pathlib.Path(args[0]) if args else ROOT / 'src/main/resources/assets/celestialfall'
PREVIEW = sys.argv[sys.argv.index('--preview') + 1] if '--preview' in sys.argv else None
K = 4  # texels to a skin's pixel

RIM = np.array([52, 3, 7]) / 255
RED = np.array([118, 9, 17]) / 255
DEEP = np.array([84, 5, 11]) / 255
GLOSS = np.array([196, 70, 76]) / 255


def smooth(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def noise(h, w, seed, scale):
    """Smooth value noise in 0..1 over an h by w grid, its lumps about {scale} pixels across."""
    rng = np.random.default_rng(seed)
    gh, gw = int(h / scale) + 3, int(w / scale) + 3
    g = rng.random((gh, gw))
    y, x = np.mgrid[0:h, 0:w].astype(float) / scale
    x0, y0 = np.floor(x).astype(int), np.floor(y).astype(int)
    fx, fy = x - x0, y - y0
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    a = g[y0, x0] * (1 - fx) + g[y0, x0 + 1] * fx
    b = g[y0 + 1, x0] * (1 - fx) + g[y0 + 1, x0 + 1] * fx
    return a * (1 - fy) + b * fy


class Field:
    """Where the blood is on a canvas: a signed distance (pixels, positive inside), taken as the most of its pieces."""

    def __init__(self, h, w):
        self.h, self.w = h, w
        self.y, self.x = np.mgrid[0:h, 0:w].astype(float) + .5
        self.F = np.full((h, w), -99.0)
        self.gloss = np.zeros((h, w))

    def disc(self, cx, cy, r, rect=None):
        self.put(r - np.hypot(self.x - cx, self.y - cy), rect)

    def pool(self, cx, cy, r, rng, rect=None, waves=6, wobble=.16):
        """An uneven pool: a circle pushed in and out by a few waves round it."""
        th = np.arctan2(self.y - cy, self.x - cx)
        edge = np.full((self.h, self.w), float(r))
        for k in range(2, 2 + waves):
            edge *= 1 + rng.uniform(.4, 1) * wobble / (k * .5) * np.sin(k * th + rng.uniform(0, 2 * np.pi))
        self.put(edge - np.hypot(self.x - cx, self.y - cy), rect)
        # a gloss up and to the left of it: a thin crescent near its rim
        gx = ((self.x - cx) + (self.y - cy)) * .7071 + r * .5
        gy = ((self.y - cy) - (self.x - cx)) * .7071
        g = smooth(1, .4, np.hypot(gx / max(r * .1, .8), gy / max(r * .34, 1.5)))
        if rect is not None:
            g *= self.inside(rect)
        self.gloss = np.maximum(self.gloss, g)

    def arm(self, cx, cy, angle, start, length, width, rect=None, bead=1.2):
        """An arm thrown out of a pool, tapering, a bead at its end."""
        ux, uy = math.cos(angle), math.sin(angle)
        along = (self.x - cx) * ux + (self.y - cy) * uy
        across = -(self.x - cx) * uy + (self.y - cy) * ux
        s = np.clip((along - start) / length, 0, 1)
        f = np.where((along > start * .7) & (along < start + length), width * (1 - .7 * s) - np.abs(across), -99)
        self.put(f, rect)
        self.disc(cx + ux * (start + length), cy + uy * (start + length), width * bead, rect)

    def drip(self, cx, cy, length, width, rect, sway=0.0):
        """A drip run down (+y) from a point, narrowing a little, a bead at its foot."""
        along = self.y - cy
        s = np.clip(along / max(length, 1e-3), 0, 1)
        f = np.where((along > -width) & (along < length), width * (1 - .3 * s) - np.abs(self.x - cx - sway * s * s), -99)
        self.put(f, rect)
        self.disc(cx + sway, cy + length, width * 1.35, rect)

    def inside(self, rect):
        x0, y0, w, h = rect
        return ((self.x >= x0) & (self.x < x0 + w) & (self.y >= y0) & (self.y < y0 + h)).astype(float)

    def put(self, f, rect):
        if rect is not None:
            x0, y0, w, h = rect
            f = np.where(self.inside(rect) > 0, f, -99)
        self.F = np.maximum(self.F, f)

    def paint(self, seed, alpha=1.0):
        """The blood coloured: RGBA in 0..1."""
        a = smooth(-.7, .7, self.F)
        thick = smooth(0, 5, self.F)
        n = noise(self.h, self.w, seed, 9)
        col = RIM[None, None] * (1 - thick[..., None]) + (RED * (1 - .35 * n[..., None]) + DEEP * .35 * n[..., None]) * thick[..., None]
        col = col * (1 - .8 * self.gloss[..., None] * thick[..., None]) + GLOSS[None, None] * .8 * self.gloss[..., None] * thick[..., None]
        out = np.zeros((self.h, self.w, 4))
        out[..., :3] = col
        out[..., 3] = a * alpha * (.92 + .08 * smooth(0, 2, self.F))
        return out


# ───────────────────────────── on the body ─────────────────────────────

# a skin's boxes: (name, u0, v0, w, h, d, how much of a splash at chest height it takes) and the outer box over each
BOXES = [
    ('head', 0, 0, 8, 8, 8, .75), ('body', 16, 16, 8, 12, 4, 1.0),
    ('right_arm', 40, 16, 4, 12, 4, .8), ('left_arm', 32, 48, 4, 12, 4, .8),
    ('right_leg', 0, 16, 4, 12, 4, .42), ('left_leg', 16, 48, 4, 12, 4, .42),
]
OUTER = {'head': (32, 0), 'body': (16, 32), 'right_arm': (40, 32), 'left_arm': (48, 48), 'right_leg': (0, 32), 'left_leg': (0, 48)}
# how much each face of a box takes of a splash from each side (as their body stands)
TAKES = {
    'front': {'front': 1.0, 'right': .28, 'left': .28, 'top': .22, 'back': 0, 'bottom': 0},
    'back': {'back': 1.0, 'right': .28, 'left': .28, 'top': .22, 'front': 0, 'bottom': 0},
    'left': {'left': 1.0, 'front': .3, 'back': .3, 'top': .22, 'right': 0, 'bottom': 0},
    'right': {'right': 1.0, 'front': .3, 'back': .3, 'top': .22, 'left': 0, 'bottom': 0},
}


def faces(u0, v0, w, h, d):
    """A box's faces as texel rectangles (x, y, width, height): which ones run down (its sides)."""
    return {
        'top': ((u0 + d) * K, v0 * K, w * K, d * K, False), 'bottom': ((u0 + d + w) * K, v0 * K, w * K, d * K, False),
        'right': (u0 * K, (v0 + d) * K, d * K, h * K, True), 'front': ((u0 + d) * K, (v0 + d) * K, w * K, h * K, True),
        'left': ((u0 + d + w) * K, (v0 + d) * K, d * K, h * K, True), 'back': ((u0 + 2 * d + w) * K, (v0 + d) * K, w * K, h * K, True),
    }


def body(side, seed):
    """The blood on a body from {side}: its two stages (as it lands, its drips run further), RGBA."""
    stages = []
    for stage in (0, 1):
        f = Field(64 * K, 64 * K)
        rng = np.random.default_rng(seed)
        for name, u0, v0, w, h, d, weight in BOXES:
            for face, (x0, y0, fw, fh, runs) in faces(u0, v0, w, h, d).items():
                take = TAKES[side][face] * weight
                if take <= 0:
                    continue
                rect = (x0, y0, fw, fh)
                area = fw * fh
                n = int(rng.poisson(take * area / 520.0)) + (1 if take >= .7 else 0)
                for k in range(n):
                    # higher up the body's middle (a splash at chest height): on the legs near their top, on the head low
                    cx = x0 + rng.uniform(.15, .85) * fw
                    hi = .45 if name in ('right_leg', 'left_leg') else (.95 if name == 'head' else .8)
                    lo = .55 if name == 'head' else .05
                    cy = y0 + rng.uniform(lo, hi if runs else .9) * fh if name == 'head' else y0 + rng.uniform(.05, hi) * fh
                    r = rng.uniform(.8, 2.1) * K * (1.25 if take > .7 else .8)
                    f.pool(cx, cy, r, rng, rect, waves=5, wobble=.2)
                    for a in range(int(rng.integers(1, 4))):
                        f.arm(cx, cy, rng.uniform(0, 2 * np.pi), r * .7, r * rng.uniform(.6, 1.6), rng.uniform(.4, .75) * K * .5, rect)
                    for a in range(int(rng.integers(2, 6))):
                        ang, dd = rng.uniform(0, 2 * np.pi), r * rng.uniform(1.4, 2.8)
                        f.disc(cx + math.cos(ang) * dd, cy + math.sin(ang) * dd, rng.uniform(.18, .45) * K, rect)
                    if runs:
                        for a in range(int(rng.integers(1, 4))):
                            dx = rng.uniform(-.7, .7) * r
                            start = cy + math.sqrt(max(r * r - dx * dx, 0)) * .85
                            # (the same draws for both stages: the second is the first with its drips run further)
                            reach, grow = rng.uniform(1.5, 4.0) * K, rng.uniform(2.2, 3.6)
                            reach *= 1 if stage == 0 else grow
                            f.drip(cx + dx, start, reach, rng.uniform(.35, .6) * K * .5, rect, rng.uniform(-.5, .5) * K * .3)
        img = f.paint(seed + 7)
        # the outer layer's boxes carry the same blood
        for name, u0, v0, w, h, d, weight in BOXES:
            ou, ov = OUTER[name]
            sw, sh = (2 * d + 2 * w) * K, (d + h) * K
            img[ov * K:ov * K + sh, ou * K:ou * K + sw] = img[v0 * K:v0 * K + sh, u0 * K:u0 * K + sw]
        stages.append(img)
    return stages


# ───────────────────────────── over the screen ─────────────────────────────

def screen(seed):
    """The blood over the screen: its two stages, RGBA."""
    W, H = 1024, 576
    out = []
    for stage in (0, 1):
        f = Field(H, W)
        rng = np.random.default_rng(seed)
        # the pools: one great one over the middle of the view (where its eyes look: the crosshair), two more
        for (cx, cy, r) in ((W * .47, H * .45, H * .25), (W * .8, H * .22, H * .14), (W * .15, H * .66, H * .13),
                            (W * .66, H * .8, H * .09), (W * .26, H * .17, H * .08), (W * .91, H * .72, H * .07)):
            f.pool(cx, cy, r, rng, waves=7, wobble=.22)
            for a in range(int(rng.integers(6, 11))):
                f.arm(cx, cy, rng.uniform(0, 2 * np.pi), r * .75, r * rng.uniform(.4, 1.3), r * rng.uniform(.05, .1), bead=1.3)
            for a in range(int(rng.integers(14, 26))):
                ang, dd = rng.uniform(0, 2 * np.pi), r * rng.uniform(1.3, 3.2)
                f.disc(cx + math.cos(ang) * dd, cy + math.sin(ang) * dd, r * rng.uniform(.015, .07))
            for a in range(int(rng.integers(3, 7))):
                dx = rng.uniform(-.75, .75) * r
                start = cy + math.sqrt(max(r * r - dx * dx, 0)) * .8
                reach, grow = r * rng.uniform(.2, .5), rng.uniform(2.5, 4.5)
                reach *= 1 if stage == 0 else grow
                f.drip(cx + dx, start, reach, r * rng.uniform(.03, .06), None, rng.uniform(-.1, .1) * r)
        # flecks all over it
        for a in range(140):
            f.disc(rng.uniform(0, W), rng.uniform(0, H), rng.uniform(1.2, 5.5))
        img = f.paint(seed + 3, .94)
        # a dark red edge round the screen
        y, x = np.mgrid[0:H, 0:W].astype(float)
        e = np.minimum(np.minimum(x, W - 1 - x) / W, np.minimum(y, H - 1 - y) / H)
        edge = smooth(.22, .0, e) * .62
        a = img[..., 3]
        rgb = img[..., :3] * a[..., None] + RIM[None, None] * (edge * (1 - a))[..., None]
        a2 = a + edge * (1 - a)
        img[..., :3] = np.where(a2[..., None] > 1e-4, rgb / np.maximum(a2, 1e-4)[..., None], 0)
        img[..., 3] = a2
        out.append(img)
    return out


def save(a, path):
    path.parent.mkdir(parents=True, exist_ok=True)
    rgba = np.clip(np.round(a * 255), 0, 255).astype(np.uint8)
    rgba[rgba[..., 3] == 0, :3] = 0
    Image.fromarray(rgba, 'RGBA').save(path, optimize=True)


def main():
    made = {}
    for i, side in enumerate(('front', 'back', 'left', 'right')):
        for stage, img in enumerate(body(side, 1300 + i)):
            p = OUT / f'textures/entity/crazy_diamond_blood/{side}_{stage}.png'
            save(img, p)
            made[f'{side}_{stage}'] = img
    for stage, img in enumerate(screen(1400)):
        save(img, OUT / f'textures/gui/crazy_diamond_blood_screen_{stage}.png')
        made[f'screen_{stage}'] = img
    if PREVIEW:
        sheet = Image.new('RGB', (4 * 260, 3 * 260 + 300), (40, 60, 40))
        for i, side in enumerate(('front', 'back', 'left', 'right')):
            for stage in (0, 1):
                im = Image.fromarray((np.clip(made[f'{side}_{stage}'], 0, 1) * 255).astype(np.uint8), 'RGBA')
                sheet.paste(im, (i * 260 + 2, stage * 260 + 2), im)
        sc = Image.fromarray((np.clip(made['screen_1'], 0, 1) * 255).astype(np.uint8), 'RGBA').resize((512, 288))
        sheet.paste(sc, (2, 2 * 260 + 10), sc)
        sc = Image.fromarray((np.clip(made['screen_0'], 0, 1) * 255).astype(np.uint8), 'RGBA').resize((512, 288))
        sheet.paste(sc, (520, 2 * 260 + 10), sc)
        sheet.save(PREVIEW)
    print('blood: 8 body textures, 2 screen textures')


if __name__ == '__main__':
    main()
