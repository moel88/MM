#!/usr/bin/env python3
"""python3 -I tools/stand/make_stone_cage.py [FOLDER] [--preview PNG]

The pictures of the cage Stone Free's beatdown is seen through on its cutscene's camera (2.217.0, user request: "붉은
철망에서 때리는 구도도 너무너무 이상함", with their notes: "붉은 굵은 창살과 얇은 사선 철망이 상대의 얼굴과 옷 일부를
실제로 가리게", "필요하면 컷신 동안에만 보이는 철문과 양옆 벽을 그려줘"). All made here from numbers (no image from
anywhere), the same bytes every run; client StoneCage lays them, tiling, on the cage's parts:

  textures/entity/stone_cage_mesh.png  MESH x MESH, two by two diamonds of chain-link wire (dark red iron lit along
                                       one side, a little rust), see-through between the wires
  textures/entity/stone_cage_bar.png   BAR_W x BAR_H, the painted iron of a bar: red paint, darker and worn toward its
                                       edges, chipped here and there
  textures/entity/stone_cage_wall.png  WALL x WALL, plain concrete in greys (tinted where it is drawn: red in the cell,
                                       cold grey in the hall), a seam across it and its pits

Everything is drawn SS times as large and reduced, so its edges are smooth. With FOLDER, writes there and not into the
game. --preview writes the three side by side, large, over a dark ground (for a look).
"""
import math, pathlib, sys
import numpy as np
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[2]
PREVIEW = sys.argv[sys.argv.index('--preview') + 1] if '--preview' in sys.argv else None
args = [a for i, a in enumerate(sys.argv[1:], 1) if not a.startswith('--') and sys.argv[i - 1] != '--preview']
OUT = pathlib.Path(args[0]) if args else ROOT / 'src/main/resources/assets/celestialfall'
MESH, BAR_W, BAR_H, WALL, SS = 64, 16, 64, 64, 4
# the wire: its half width (of a diamond's side, at MESH/2 a diamond), its iron and its light
WIRE = .055
IRON, LIT, RUST = np.array([.33, .05, .06]), np.array([.86, .3, .27]), np.array([.42, .16, .08])
PAINT, PAINT_DARK = np.array([.72, .08, .09]), np.array([.36, .03, .05])


def noise(n, cells, seed):
    """Smooth value noise on an n by n grid, tiling, from cells by cells random values."""
    rng = np.random.default_rng(seed)
    g = rng.random((cells, cells))
    x = np.arange(n) * cells / n
    i0 = np.floor(x).astype(int) % cells
    i1 = (i0 + 1) % cells
    f = x - np.floor(x)
    f = f * f * (3 - 2 * f)
    rows = g[i0][:, i0] * (1 - f)[None, :] + g[i0][:, i1] * f[None, :]
    rows2 = g[i1][:, i0] * (1 - f)[None, :] + g[i1][:, i1] * f[None, :]
    return rows * (1 - f)[:, None] + rows2 * f[:, None]


def shrink(rgba, n):
    """Reduces a picture drawn SS times as large to n by n (alpha-weighted, so see-through edges keep their colour)."""
    h, w = rgba.shape[:2]
    a = rgba[..., 3:4]
    c = (rgba[..., :3] * a).reshape(h // SS, SS, w // SS, SS, 3).mean(axis=(1, 3))
    a = a.reshape(h // SS, SS, w // SS, SS, 1).mean(axis=(1, 3))
    c = np.where(a > 1e-4, c / np.maximum(a, 1e-4), 0)
    return np.concatenate([c, a], axis=-1)


def mesh():
    n = MESH * SS
    y, x = np.mgrid[0:n, 0:n] / n * 2  # two diamonds across
    rgba = np.zeros((n, n, 4))
    # the wires on the slant both ways: |frac(x+y)-.5|, |frac(x-y)-.5| near .5 is a wire
    for k, (s, lit_side) in enumerate(((x + y, 1), (x - y, -1))):
        # the distance to the nearest wire (the lines where x+y, or x-y, is whole)
        dist = np.minimum(s % 1, 1 - s % 1)
        on = dist < WIRE
        # round wire: lit along one side of it, dark at its far edge
        across = ((s % 1 + .5) % 1 - .5) / WIRE * lit_side
        shade = np.clip(.55 + .45 * across, 0, 1)
        col = IRON[None, None] * (1 - shade[..., None]) + LIT[None, None] * shade[..., None] * .8
        # the over-and-under of the weave: where the two cross, the one on top is a little lighter
        top = ((np.floor(x * 2) + np.floor(y * 2) + k) % 2) == 0
        col = col * np.where(top, 1.0, .82)[..., None]
        put = on & ((rgba[..., 3] < .5) | top)
        rgba[put, :3] = col[put]
        rgba[put, 3] = 1
    # a little rust on the iron
    r = noise(n, 8, 3)[..., None]
    rgba[..., :3] = rgba[..., :3] * (1 - .35 * r) + RUST[None, None] * .35 * r
    return shrink(rgba, MESH)


def bar():
    h, w = BAR_H * SS, BAR_W * SS
    y, x = np.mgrid[0:h, 0:w]
    u = (x + .5) / w
    # darker toward its edges (the corners of a square bar), worn there to the dark iron
    edge = np.minimum(u, 1 - u) * 2
    shade = np.clip(edge * 2.2, 0, 1) ** .7
    col = PAINT_DARK[None, None] * (1 - shade[..., None]) + PAINT[None, None] * shade[..., None]
    n1 = noise(h, 16, 7)[:, :w]
    col = col * (.86 + .2 * n1[..., None])
    # chips of the paint: patches of the dark iron
    chip = noise(h, 24, 11)[:, :w]
    chipped = chip > .83
    col[chipped] = IRON * .9
    # its light running along it
    col = col + np.clip(1 - np.abs(u - .3) / .08, 0, 1)[..., None] * np.array([.16, .07, .06])[None, None] * shade[..., None]
    rgba = np.concatenate([np.clip(col, 0, 1), np.ones((h, w, 1))], axis=-1)
    return rgba.reshape(BAR_H, SS, BAR_W, SS, 4).mean(axis=(1, 3))


def wall():
    n = WALL * SS
    y, x = np.mgrid[0:n, 0:n] / n
    base = .62 + .1 * (noise(n, 4, 21) - .5) + .07 * (noise(n, 16, 22) - .5) + .04 * (noise(n, 64, 23) - .5)
    # pits: small dark specks
    pit = noise(n, 64, 29)
    base = np.where(pit > .86, base - .14, base)
    # a seam across it (the edge of a cast slab), with a little light under it
    seam = np.abs(y - .5) < .006
    base = np.where(seam, base - .2, base)
    base = np.where((y > .5) & (y < .515), base + .05, base)
    g = np.clip(base, 0, 1)[..., None] * np.array([1, 1, 1.02])[None, None]
    rgba = np.concatenate([np.clip(g, 0, 1), np.ones((n, n, 1))], axis=-1)
    return rgba.reshape(WALL, SS, WALL, SS, 4).mean(axis=(1, 3))


def save(rgba, path):
    path.parent.mkdir(parents=True, exist_ok=True)
    img = np.clip(np.round(rgba * 255), 0, 255).astype(np.uint8)
    Image.fromarray(img, 'RGBA').save(path, optimize=True)


def main():
    parts = {'stone_cage_mesh': mesh(), 'stone_cage_bar': bar(), 'stone_cage_wall': wall()}
    for name, rgba in parts.items():
        # cut out: the wire is there or not (the game's cutout drops what is under a tenth)
        if name == 'stone_cage_mesh':
            rgba[..., 3] = np.where(rgba[..., 3] > .45, 1, 0)
        save(rgba, OUT / 'textures/entity' / (name + '.png'))
    if PREVIEW:
        tiles = []
        for name, rgba in parts.items():
            reps = (2, 2) if name != 'stone_cage_bar' else (1, 4)
            t = np.tile(rgba, (reps[0], reps[1], 1))
            ground = np.ones_like(t) * np.array([.08, .08, .1, 1])
            a = t[..., 3:4]
            t = t * a + ground * (1 - a)
            t[..., 3] = 1
            img = Image.fromarray(np.clip(np.round(t * 255), 0, 255).astype(np.uint8), 'RGBA').resize((t.shape[1] * 4, t.shape[0] * 4), Image.NEAREST)
            tiles.append(img)
        w = sum(t.width for t in tiles) + 20 * len(tiles)
        h = max(t.height for t in tiles)
        sheet = Image.new('RGBA', (w, h), (20, 20, 26, 255))
        x = 0
        for t in tiles:
            sheet.paste(t, (x, 0))
            x += t.width + 20
        sheet.save(PREVIEW)


if __name__ == '__main__':
    main()
