"""The space King Crimson's Y's user sees in the time they erased (2.237.0, user request: "그냥 우주만 있으니까 슴슴하네"; the clip
sent with it: black space with torn magenta clouds of light in it and crowds of white stars, each a cross).

usage: python3 -I tools/stand/make_crimson_space.py [OUT.png] [--preview DIR]

A sheet of the six sides of a cube round the camera, N pixels across each (three beside each other, two rows; the shader
crimson_void's own layout: onCube). A pixel is not a colour but what the shader makes one of, so that light can run along
the clouds and they swell with the sound:
  red    how bright the cloud is there
  green  which of its colours: 0 violet, 128 magenta, 255 his crimson
  blue   how far along the cloud it is, for the light that runs through it
  alpha  255 less how bright a star's pixel is there
The clouds are torn pieces with veins of light in them, most on two bands across the sky, his crimson in those ahead (+Z:
the shader turns that to where the key was pressed looking), black between; the stars small squares and crosses, crowded in
strings by the clouds. --preview writes what it looks like through the shader's own reckoning in four directions (not the
game's own screen).
"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image

N = 320
SEED = 7
# the noise's own best side, turned (about the vertical, radians) to what is ahead
TURN = 3.05


def hashed(ix, iy, iz, seed):
    h = (ix.astype(np.uint32) * np.uint32(374761393) + iy.astype(np.uint32) * np.uint32(668265263) + iz.astype(np.uint32) * np.uint32(1274126177)
         + np.uint32(seed * 9176741 & 0xffffffff))
    h = (h ^ (h >> np.uint32(13))) * np.uint32(1274126177)
    h ^= h >> np.uint32(16)
    h = (h ^ (h >> np.uint32(15))) * np.uint32(2246822519)
    return ((h ^ (h >> np.uint32(13))) & np.uint32(0xffff)).astype(np.float64) / 65535


def noise(p, seed):
    """Smooth noise (0 to 1) at the points p."""
    i = np.floor(p).astype(np.int64)
    f = p - i
    f = f * f * f * (f * (f * 6 - 15) + 10)
    out = 0
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                w = (f[..., 0] if dx else 1 - f[..., 0]) * (f[..., 1] if dy else 1 - f[..., 1]) * (f[..., 2] if dz else 1 - f[..., 2])
                out = out + w * hashed(i[..., 0] + dx, i[..., 1] + dy, i[..., 2] + dz, seed)
    return out


def fbm(p, seed, octaves=5, fall=.5, grow=2.03):
    out, a, total = 0, 1.0, 0
    for k in range(octaves):
        out = out + a * noise(p, seed + k * 17)
        total += a
        a *= fall
        p = p * grow + 3.7
    return out / total


def ridged(p, seed, octaves=5, fall=.55, grow=2.1):
    """Noise folded where it is half: thin bright ridges, finer ones hanging on the broader."""
    out, a, total, last = 0, 1.0, 0, 1.0
    for k in range(octaves):
        r = 1 - np.abs(noise(p, seed + k * 31) * 2 - 1)
        r = r * r
        out = out + a * r * last
        total += a
        last = np.clip(r * 1.5, 0, 1)
        a *= fall
        p = p * grow + 5.1
    return out / total


def smooth(v, a, b):
    t = np.clip((v - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def sides():
    """The way out through each pixel of each side: (6, N, N, 3)."""
    c = (np.arange(N) + .5) / N * 2 - 1
    u, v = np.meshgrid(c, c)
    o = np.ones_like(u)
    d = np.stack([np.stack([o, v, u], -1), np.stack([-o, v, u], -1), np.stack([u, o, v], -1), np.stack([u, -o, v], -1), np.stack([u, v, o], -1), np.stack([u, v, -o], -1)])
    return d / np.linalg.norm(d, axis=-1, keepdims=True)


def unit(*v):
    v = np.array(v, dtype=float)
    return v / np.linalg.norm(v)


def clouds(d):
    """How bright, which colour and how far along the clouds are the way d."""
    c, s = np.cos(TURN), np.sin(TURN)
    ahead = d @ unit(.12, .24, 1)
    d = np.stack([d[..., 0] * c + d[..., 2] * s, d[..., 1], d[..., 2] * c - d[..., 0] * s], -1)
    drift = np.stack([fbm(d * 1.9 + o, SEED + s, 4) for o, s in ((0, 1), (9, 2), (21, 3))], -1) * 2 - 1
    q = d + drift * .42
    fine = np.stack([fbm(q * 6.5 + o, SEED + s, 4) for o, s in ((0, 11), (9, 12), (21, 13))], -1) * 2 - 1
    q2 = q + fine * .085
    # where they gather: a band tilted across what is ahead, wavering; a second one crossing it; loose pieces everywhere
    band = np.exp(-(((q @ unit(.62, .78, .12)) - .1) / .30) ** 2)
    band2 = np.exp(-(((q @ unit(-.75, .5, .43)) + .22) / .2) ** 2)
    mass = np.clip(np.maximum(band, band2 * .85), 0, 1)
    # torn pieces of cloud: where slow noise is over a mark that is lower on the bands, its edges frayed by finer noise
    slow = fbm(q2 * 2.7 + 4, SEED + 21, 5, .56)
    frayed = fbm(q2 * 9.5 + 13, SEED + 51, 3)
    over = slow + (frayed - .5) * .2 + (mass - .55) * .15 + .02 * smooth(ahead, .3, .9)
    body = smooth(over, .51, .635)
    halo = smooth(over, .405, .595)
    # what is in them: folds of shade, and veins of light where they are thickest
    shade = smooth(fbm(q2 * 5.6 + 8, SEED + 41, 4), .32, .7)
    vein = ridged(q2 * 4.1 + 2, SEED + 31, 5) ** 1.5
    vein = smooth(vein, .3, .8) * smooth(over, .56, .7)
    bright = halo * .13 + body * (.2 + .36 * shade) + vein * .52 * body
    # which colour: magenta mostly, violet at their edges and behind, his crimson in the heart of what is ahead
    hue = .47 + (fbm(q * 2.2 + 31, SEED + 61, 3) - .5) * 1.25 + .2 * smooth(ahead, .35, .97) - .2 * (1 - body) - .06 * smooth(-ahead, 0, 1)
    flow = np.mod(fbm(q2 * 1.6 + 17, SEED + 71, 4) * 5 + shade * .5, 1)
    return np.clip(bright, 0, 1), np.clip(hue, 0, 1), flow, np.clip(mass * .55 + halo * .6, 0, 1)


def stars(mass, bright, rng):
    """
    The stars' pixels, 0 (none) to 1, on each side: small squares everywhere, and by the clouds (not on their brightest)
    crowds of crosses hanging one under another, a faint line of light down through the larger ones.
    """
    out = np.zeros((6, N, N))
    near = np.clip(mass * 1.15, 0, 1) * (1 - .8 * smooth(bright, .3, .55))

    def put(f, x, y, v):
        if 0 <= x < N and 0 <= y < N:
            out[f, y, x] = max(out[f, y, x], v)

    def cross(f, x, y, arm, v, line=0):
        put(f, x, y, v)
        for k in range(1, arm + 1):
            w = v * (1 - k / (arm + 1)) ** 1.25 * .8
            for dx, dy in ((k, 0), (-k, 0), (0, k), (0, -k)):
                put(f, x + dx, y + dy, w)
        if arm >= 4:
            for dx, dy in ((1, 1), (1, -1), (-1, 1), (-1, -1)):
                put(f, x + dx, y + dy, v * .42)
        for k in range(arm + 1, line + 1):
            for dy in (k, -k):
                put(f, x, y + dy, .3 * v * (1 - k / (line + 1)))

    for f in range(6):
        # (its top and bottom have no down to hang in: the strings only on the four sides)
        wall = f not in (2, 3)
        for _ in range(int(N * N * .006)):
            x, y = rng.integers(0, N, 2)
            put(f, x, y, .12 + .5 * rng.random() ** 2.4)
        for _ in range(int(N * N * .022)):
            x, y = rng.integers(0, N, 2)
            if rng.random() < near[f, y, x] ** 1.5:
                put(f, x, y, .18 + .72 * rng.random() ** 2)
        for _ in range(int(N * N * .0032)):
            x, y = rng.integers(3, N - 3, 2)
            if rng.random() > near[f, y, x] ** 1.6:
                continue
            for k in range(rng.integers(1, 6) if wall else 1):
                if not (3 <= x < N - 3 and 3 <= y < N - 3):
                    break
                arm = int(rng.choice([1, 1, 1, 2, 2, 3]))
                cross(f, x, y, arm, .4 + .6 * rng.random(), int(rng.integers(6, 15)) if wall and arm >= 2 else 0)
                x += int(rng.integers(-2, 3))
                y += int(rng.integers(6, 13))
        for _ in range(6):
            x, y = rng.integers(8, N - 8, 2)
            if bright[f, y, x] < .4:
                cross(f, x, y, int(rng.integers(4, 6)), 1, 18 if wall else 0)
    return out


def sheet():
    d = sides()
    bright, hue, flow, mass = clouds(d)
    star = stars(mass, bright, np.random.default_rng(SEED))
    px = np.stack([bright, hue, flow, 1 - star], -1)
    img = np.zeros((2 * N, 3 * N, 4))
    for f in range(6):
        img[(f // 3) * N:(f // 3 + 1) * N, (f % 3) * N:(f % 3 + 1) * N] = px[f]
    return np.round(np.clip(img, 0, 1) * 255).astype(np.uint8)


# ───────────────────────────── what the shader makes of it (crimson_void's own, for the preview) ─────────────────────────────

RAMPS = [[(3, 2, 9), (9, 5, 26), (20, 10, 52), (38, 18, 86), (66, 30, 124), (104, 50, 164), (150, 92, 206), (206, 160, 240)],
         [(4, 2, 9), (20, 5, 28), (46, 9, 52), (84, 16, 80), (134, 28, 108), (190, 48, 138), (238, 96, 172), (255, 176, 212)],
         [(5, 2, 6), (26, 4, 14), (60, 6, 24), (106, 9, 34), (160, 15, 46), (214, 30, 64), (252, 82, 100), (255, 164, 164)]]
BAYER = np.array([[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]]) / 16


def colours(img, t=0.0):
    b, h, f, s = [img[..., i] / 255 for i in range(4)]
    b = b * (1 + .16 * np.sin((f - t * .11) * 2 * np.pi))
    y, x = np.mgrid[0:img.shape[0], 0:img.shape[1]]
    k = np.clip(np.floor(b * 8 + (BAYER[y % 4, x % 4] - .5) * .55), 0, 7).astype(int)
    r = np.array(RAMPS, dtype=float)
    h2 = np.round(h * 6) / 6 * 2
    i = np.clip(np.floor(h2), 0, 1).astype(int)
    w = (h2 - i)[..., None]
    c = r[i, k] * (1 - w) + r[i + 1, k] * w
    star = (1 - s)[..., None]
    tint = np.where((f[..., None] < .3), np.array([255, 170, 215.]), np.where(f[..., None] > .85, np.array([170, 210, 255.]), np.array([250, 244, 255.])))
    return c * (1 - star * .85) + tint * star


def view(col, yaw, pitch, w=960, h=540, fov=70):
    y, x = np.mgrid[0:h, 0:w]
    f = np.tan(np.radians(fov / 2))
    vx, vy, vz = (x + .5 - w / 2) / (h / 2) * f, -(y + .5 - h / 2) / (h / 2) * f, np.ones((h, w))
    p, a = np.radians(pitch), np.radians(yaw)
    vy, vz = vy * np.cos(p) + vz * np.sin(p), vz * np.cos(p) - vy * np.sin(p)
    # (looking along +Z, +X is to the left, as in the game)
    vx = -vx
    dx, dz = vx * np.cos(a) - vz * np.sin(a), vx * np.sin(a) + vz * np.cos(a)
    d = np.stack([dx, vy, dz], -1)
    a = np.abs(d)
    fx, fy = (a[..., 0] >= a[..., 1]) & (a[..., 0] >= a[..., 2]), a[..., 1] >= a[..., 2]
    face = np.where(fx, np.where(d[..., 0] > 0, 0, 1), np.where(fy, np.where(d[..., 1] > 0, 2, 3), np.where(d[..., 2] > 0, 4, 5)))
    m = a.max(-1)
    u = np.where(fx, d[..., 2], d[..., 0]) / m
    v = np.where(fx, d[..., 1], np.where(fy, d[..., 2], d[..., 1])) / m
    ix = np.clip(((u + 1) / 2 * N).astype(int), 0, N - 1) + (face % 3) * N
    iy = np.clip(((v + 1) / 2 * N).astype(int), 0, N - 1) + (face // 3) * N
    return np.clip(col[iy, ix], 0, 255).astype(np.uint8)


def main():
    args = [a for a in sys.argv[1:]]
    preview = None
    if '--preview' in args:
        i = args.index('--preview')
        preview = Path(args[i + 1])
        del args[i:i + 2]
    out = Path(args[0]) if args else Path(__file__).resolve().parents[2] / 'src/main/resources/assets/celestialfall/textures/effect/crimson_space.png'
    img = sheet()
    Image.fromarray(img, 'RGBA').save(out, optimize=True)
    print(out, img.shape[1], 'x', img.shape[0], out.stat().st_size // 1024, 'KB; cloud over %.0f%% of it' % (100 * (img[..., 0] > 40).mean()))
    if preview:
        col = colours(img)
        four = np.concatenate([np.concatenate([view(col, 0, 5), view(col, 90, 5)], 1), np.concatenate([view(col, 180, 5), view(col, 0, 55)], 1)], 0)
        Image.fromarray(four).save(preview / 'space.png')


if __name__ == '__main__':
    main()
