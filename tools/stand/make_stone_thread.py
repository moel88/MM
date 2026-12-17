#!/usr/bin/env python3
"""python3 -I tools/stand/make_stone_thread.py [FOLDER] [--preview PNG]

The picture Stone Free's thread is drawn with (2.201.0, user request: "실을 한 줄로 만들어 그리고 실 퀄리티를 엄청 올리고
원작 스톤프리 실처럼 만들어"; asked, they took the recommendations: thin as sewing thread, pale sky blue with white).
All made here from numbers (no image from anywhere), the same bytes every run. The model's own texture is not touched:
this is a picture of its own, textures/entity/stone_free_thread.png, WIDTH by HEIGHT, laid along the thread (its length
along x, tiling; across it along y) by client StoneThreads and StoneFreeRenderer.

  rows NEAR      the thread seen near: a round thread lit from one side (shadow, sky blue, a white highlight), a dark
                 blue line at each edge, and its twist: PLIES slanted plies along the picture's width, a groove between
                 each two and a little light on each
  rows FAR       the thread seen from far, where it is a pixel or two wide: the same colours with no line, groove or
                 highlight (what would flicker at that size), soft at its edges
  rows between   nothing (see-through), so the one does not bleed into the other

Everything is drawn SS times as large and reduced, so its edges are smooth. With FOLDER, writes there and not into the
game. --preview writes the thread drawn large over a dark and a light ground (for a look).
"""
import math, pathlib, sys
import numpy as np
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[2]
PREVIEW = sys.argv[sys.argv.index('--preview') + 1] if '--preview' in sys.argv else None
args = [a for i, a in enumerate(sys.argv[1:], 1) if not a.startswith('--') and sys.argv[i - 1] != '--preview']
OUT = pathlib.Path(args[0]) if args else ROOT / 'src/main/resources/assets/celestialfall'
WIDTH, HEIGHT = 64, 32
# rows (first, count): client StoneThreads has the same numbers (NEAR_V, FAR_V)
NEAR, FAR = (0, 16), (20, 8)
PLIES = 4      # plies along the picture's width
SLANT = .44    # how far along the picture (of its width) a ply runs as it crosses the thread
SS = 8

WHITE = np.array([255, 255, 255.])
LIGHT = np.array([232, 246, 255.])
SKY = np.array([189, 227, 255.])
SHADE = np.array([140, 194, 240.])
GROOVE = np.array([116, 174, 227.])
EDGE = np.array([58, 111, 168.])


def smooth(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def mix(a, b, k):
    return a + (b - a) * k[..., None]


def near(w, h):
    """The thread seen near: colour (h, w, 3) and how solid (h, w)."""
    x = (np.arange(w) + .5) / w
    y = (np.arange(h) + .5) / h
    X, Y = np.meshgrid(x, y)
    d = np.abs(Y - .5) * 2            # 0 at its middle, 1 at its edge
    body = .76                         # where its dark edge begins
    n = np.clip((Y - .5) * 2 / body, -1, 1)
    up = np.sqrt(np.clip(1 - n * n, 0, 1))
    # lit from above its middle, a little to one side: banded, as drawn
    lit = np.clip((-n * .5 + up * .8) / math.hypot(.5, .8), 0, 1)
    colour = mix(np.broadcast_to(SHADE, X.shape + (3,)), np.broadcast_to(SKY, X.shape + (3,)), smooth(.25, .5, lit))
    colour = mix(colour, np.broadcast_to(LIGHT, X.shape + (3,)), smooth(.72, .86, lit))
    colour = mix(colour, np.broadcast_to(WHITE, X.shape + (3,)), smooth(.95, .985, lit))
    # its twist: slanted plies, a groove between each two, a little light along each
    g = (X * PLIES + (Y - .5) * SLANT * PLIES) % 1.0
    groove = 1 - smooth(.0, .09, np.minimum(g, 1 - g))
    colour = mix(colour, np.broadcast_to(GROOVE, X.shape + (3,)), groove * .8 * (1 - smooth(.9, .97, lit) * .5))
    ridge = (1 - smooth(.0, .16, np.abs(g - .42))) * smooth(.45, .7, lit)
    colour = mix(colour, np.broadcast_to(WHITE, X.shape + (3,)), ridge * .45)
    # its edge: a dark blue line, soft outside
    colour = mix(colour, np.broadcast_to(EDGE, X.shape + (3,)), smooth(body - .04, body + .04, d))
    alpha = 1 - smooth(.9, 1.0, d)
    return colour, alpha


def far(w, h):
    """The thread seen from far: no line, groove or highlight, soft at its edges."""
    y = (np.arange(h) + .5) / h
    Y = np.broadcast_to(y[:, None], (h, w))
    d = np.abs(Y - .5) * 2
    colour = mix(np.broadcast_to(LIGHT, Y.shape + (3,)), np.broadcast_to(SKY, Y.shape + (3,)), smooth(.15, .6, d))
    colour = mix(colour, np.broadcast_to(SHADE, Y.shape + (3,)), smooth(.6, .95, d))
    alpha = 1 - smooth(.5, 1.0, d)
    return colour, alpha


def reduce(colour, alpha, w, h):
    """Reduced SS times: colour weighted by how solid it is, so no dark fringe."""
    a = alpha.reshape(h, SS, w, SS).mean(axis=(1, 3))
    c = (colour * alpha[..., None]).reshape(h, SS, w, SS, 3).mean(axis=(1, 3)) / np.maximum(a, 1e-6)[..., None]
    # where nothing is, the colour of what is next to it (a smooth edge is not darkened as it is drawn)
    return c, a


def picture():
    out = np.zeros((HEIGHT, WIDTH, 4))
    out[..., :3] = SKY
    for (first, rows), make in ((NEAR, near), (FAR, far)):
        c, a = make(WIDTH * SS, rows * SS)
        c, a = reduce(c, a, WIDTH, rows)
        edge = a < 1e-3
        c[edge] = SHADE if make is far else EDGE
        out[first:first + rows, :, :3] = c
        out[first:first + rows, :, 3] = a * 255
    # between the two and after them: see-through, in the colour of the rows beside them
    out[NEAR[0] + NEAR[1]:FAR[0], :, :3] = EDGE
    out[FAR[0] + FAR[1]:, :, :3] = SHADE
    return np.clip(np.rint(out), 0, 255).astype(np.uint8)


def preview(image, path):
    """The thread drawn large, three lengths of each, over a dark and a light ground."""
    scale = 12
    sheet = Image.new('RGBA', (WIDTH * 3 * scale, HEIGHT * 2 * scale))
    tile = Image.fromarray(image, 'RGBA')
    for k, ground in enumerate(((26, 30, 44, 255), (196, 214, 232, 255))):
        strip = Image.new('RGBA', (WIDTH * 3, HEIGHT), ground)
        for i in range(3):
            strip.alpha_composite(tile, (i * WIDTH, 0))
        sheet.paste(strip.resize((WIDTH * 3 * scale, HEIGHT * scale), Image.BILINEAR), (0, k * HEIGHT * scale))
    sheet.save(path)


def main():
    image = picture()
    target = OUT / 'textures/entity/stone_free_thread.png'
    target.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(image, 'RGBA').save(target, optimize=False)
    print('thread', target, image.shape[1], 'x', image.shape[0])
    if PREVIEW:
        preview(image, PREVIEW)


if __name__ == '__main__':
    main()
