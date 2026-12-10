#!/usr/bin/env python3
"""python3 -I tools/fx/make_fx_flipbooks.py [FOLDER] [--preview PNG]

The effect flipbooks (2.167.0): animated shapes the textured effects (client/vfx/FxTex, shader fx_tex) play over their
life, frame after frame (blended between two frames, so they move smoothly at any frame rate). All made here from
simulation and shapes (no images from anywhere), the same bytes every run. Each frame is coded as the atlas's shapes
are (tools/fx/make_fx_textures.py): R its light or its tone, G the order in which it wears away, B its ink (or its
cover, for matte smoke).

  smoke_a, smoke_b   40 frames each, 256 px: a puff of dust as anime draws it: round lumps thrown out from a small heap
                     (slowing in the air, swelling, rising, their edges stirred by a moving swirl, a few small ones
                     thrown farther), drawn as spheres with depth so a lump in front draws its edge over the one behind,
                     lit from above on the left in three tones, a dark line round it and between its lumps; at the end
                     it wears away from its edges inwards in broken bits.
  burst              20 frames, 512 px: an anime impact: a hot heart flashing out, a ring of spikes of uneven length
                     shooting out (a little past their length, then settling), a hotter star inside them; the spikes
                     break from their roots and fly on out as shards, turning thin, while the heart goes out; its ink
                     drawn round all of it. Drawn at 0.84 of its frame (its spikes' tips at most 0.81 of the half), so
                     its shards stay inside the frame as they fly on.
  swirl              24 frames, 256 px, looping: light drawn into a point: three spiral arms turning in, a pulsing heart.
  splatter           24 frames, 256 px (2.174.0): blood bursting where it struck, matte: a blob swelling, arms shooting out
                     and pinching off their beads, small drops flung between them, lit wet (a gloss), a dark line round it,
                     drying away at its end, its thin parts first.

  textures/effect/fx_flip.png    4096x4096: the frames, each flipbook in rows of its own (from x 0, rows on 256 px).
  effects/fx_flip.json           where each flipbook lies: its first frame's corner, a frame's size, columns, frames,
                                 how frames follow life (frame k is at life (k/(frames-1))^warp) and whether it loops.

Everything is drawn twice as large and halved. With FOLDER, writes there and not into the game.
"""
import json, math, pathlib, sys
import numpy as np
from PIL import Image
from scipy import ndimage

ROOT = pathlib.Path(__file__).resolve().parents[2]
args = [a for a in sys.argv[1:] if not a.startswith('--')]
OUT = pathlib.Path(args[0]) if args else ROOT / 'src/main/resources/assets/celestialfall'
PREVIEW = sys.argv[sys.argv.index('--preview') + 1] if '--preview' in sys.argv else None
SS = 2
SIZE = 4096
PAD = 3


def smooth(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def shrink(a):
    h, w = a.shape
    return a.reshape(h // SS, SS, w // SS, SS).mean(axis=(1, 3))


# ───────────────────────────── smoke: lumps thrown out ─────────────────────────────

def fbm(n, rng, scales=(20.0, 10.0, 5.0), weights=(1.0, .5, .22)):
    """Smooth tiling noise in [-1, 1]."""
    f = sum(w * ndimage.gaussian_filter(rng.standard_normal((n, n)), s, mode='wrap') for s, w in zip(scales, weights))
    return f / (np.abs(f).max() + 1e-9)


def wrap_sample(field, x, y, scale, ox, oy):
    """The tiling field read at (x, y) (frame units) scaled and moved: smooth in both, so frames follow each other."""
    n = field.shape[0]
    return ndimage.map_coordinates(field, [(-y * scale + oy) * n, (x * scale + ox) * n], order=1, mode='grid-wrap')


def eased(k, t):
    return (1 - np.exp(-k * t)) / (1 - math.exp(-k))


def puff_frames(seed, frames=40, px=256, warp=1.5):
    """
    A puff of dust as anime draws it: round lumps thrown out from a small heap, slowing in the air (drag), swelling,
    rising, their edges stirred by a moving swirl, then wearing away from their edges inwards in broken bits until
    only their hearts are left and those go too. Drawn as spheres with depth, so a lump in front draws its edge over
    the one behind; lit from above on the left in three tones; a dark line round it and between its lumps.
    Frame k is the puff at life (k/(frames-1))^warp (more frames early, where it moves fastest).
    """
    rng = np.random.default_rng(seed)
    big = px * SS
    ys, xs = np.mgrid[0:big, 0:big].astype(np.float64) + .5
    X = xs / big * 2 - 1
    Y = 1 - ys / big * 2
    wx, wy = fbm(160, rng), fbm(160, rng)
    er = fbm(160, rng, (16.0, 8.0, 4.0), (1.0, .45, .15))
    n = 15
    balls = []
    for i in range(n):
        a = rng.uniform(0, 2 * np.pi)
        dx, dy = math.cos(a), math.sin(a)
        if dy < 0:
            dy *= .3
        out = rng.uniform(0, 1) ** .7
        reach = .08 + .38 * out
        r0 = rng.uniform(.13, .19) * (1.1 - .3 * out)
        r1 = rng.uniform(.25, .34) * (1.05 - .3 * out)
        balls.append(dict(
            p=np.array([rng.normal(0, .05), rng.normal(-.36, .035)]),
            d=np.array([dx, dy * 1.15]) / max(math.hypot(dx, dy * 1.15), 1e-6), reach=reach,
            r0=r0, r1=r1, z=rng.normal(0, .14), late=rng.uniform(-.12, .16), spin=rng.uniform(-1, 1)))
    # a few small lumps thrown farther, which go first: the edge of the puff is not a wall
    for i in range(4):
        a = rng.uniform(.05, np.pi - .05) if i % 3 else rng.uniform(-.25, np.pi + .25)
        dx, dy = math.cos(a), math.sin(a) * .8
        balls.append(dict(
            p=np.array([rng.normal(0, .04), rng.normal(-.34, .03)]),
            d=np.array([dx, dy]) / math.hypot(dx, dy), reach=rng.uniform(.5, .64),
            r0=rng.uniform(.06, .09), r1=rng.uniform(.13, .18), z=rng.normal(.05, .12), late=rng.uniform(-.3, -.16),
            spin=rng.uniform(-1, 1)))
    out = []
    L = np.array([-.52, .62, .58])
    L /= np.linalg.norm(L)
    for k in range(frames):
        t = (k / (frames - 1)) ** warp
        A = .018 + .07 * t
        Xw = X + A * wrap_sample(wx, X, Y, .55, .13 * t, .21 * t)
        Yw = Y + A * wrap_sample(wy, X, Y, .55, -.17 * t, .09 * t)
        noise = wrap_sample(er, X, Y, .8, .05 * t, -.11 * t) * .5 + .5
        rise = .26 * (.55 * t + .45 * t * t)
        depth = np.full(X.shape, -9.0)
        nx = np.zeros_like(X)
        ny = np.zeros_like(X)
        nz = np.zeros_like(X)
        keep_any = np.zeros(X.shape, bool)
        for b in balls:
            c = b['p'] + b['d'] * b['reach'] * eased(5.0, t) + np.array([0, rise])
            c = c + np.array([b['spin'] * .04 * t, 0])
            r = b['r0'] + (b['r1'] - b['r0']) * eased(3.4, t)
            go = np.clip((t - .42 - b['late']) / .5, 0, 1)
            r *= 1 - .3 * go
            if r < .01:
                continue
            ddx, ddy = Xw - c[0], Yw - c[1]
            d2 = ddx * ddx + ddy * ddy
            inside = d2 < r * r
            if not inside.any():
                continue
            tz = np.sqrt(np.clip(r * r - d2, 0, None)) / r
            # wearing away: the thin edges first, in broken bits, the hearts last
            wear = 1.12 * go ** 1.25
            kept = inside & (tz > wear * (.45 + .95 * noise))
            zs = b['z'] + r * tz
            front = kept & (zs > depth)
            depth = np.where(front, zs, depth)
            nx = np.where(front, ddx / r, nx)
            ny = np.where(front, ddy / r, ny)
            nz = np.where(front, tz, nz)
            keep_any |= kept
        cover = keep_any.astype(np.float64)
        lam = nx * L[0] + ny * L[1] + nz * L[2]
        tone = .32 + .26 * smooth(.32, .38, lam) + .26 * smooth(.74, .8, lam)
        # the lines: round it (inside its edge) and where a lump in front meets one behind
        inner = ndimage.distance_transform_edt(keep_any)
        body = smooth(2.3 * SS - 1.1, 2.3 * SS + 1.1, inner)
        D = np.where(keep_any, depth, np.nan)
        jump = np.zeros(X.shape, bool)
        for ax in (0, 1):
            for sh in (1, -1):
                nb = np.roll(D, sh, ax)
                jump |= keep_any & ~np.isnan(nb) & (nb - D > .045)
        if jump.any():
            seam = 1 - smooth(1.0 * SS - .9, 1.0 * SS + .9, ndimage.distance_transform_edt(~jump))
        else:
            seam = np.zeros(X.shape)
        R = tone * body * (1 - seam) * cover
        G = np.clip(nz * (.55 + .45 * noise), 0, 1) * cover
        out.append((shrink(R), shrink(G), shrink(cover)))
    return out


# ───────────────────────────── the impact burst ─────────────────────────────

def ease_out_back(t, s=1.7):
    t = np.clip(t, 0, 1) - 1
    return t * t * ((s + 1) * t + s) + 1


BURST_FIT = .84


def burst_frames(seed, frames=20, px=512, warp=1.3):
    rng = np.random.default_rng(seed)
    big = px * SS
    y, x = np.mgrid[0:big, 0:big].astype(np.float64) + .5
    x = x / big * 2 - 1
    y = 1 - y / big * 2
    # drawn a little smaller than its frame: its shards fly on past its spikes' tips and must stay inside it
    r = np.hypot(x, y) / BURST_FIT
    th = np.arctan2(y, x)
    aa = 2.2 / big
    base = rng.uniform(0, 2 * np.pi)
    spikes = []
    n = 12
    for i in range(n):
        a = base + 2 * np.pi * i / n + rng.uniform(-.3, .3) * 2 * np.pi / n
        spikes.append(dict(a=a, L=rng.uniform(.66, .96), w=rng.uniform(.34, .5) * 2 * np.pi / n * .5,
                           delay=rng.uniform(0, .07), drift=rng.uniform(.08, .16), big=True))
    for i in range(9):
        a = base + 2 * np.pi * (i + .5) / 9 + rng.uniform(-.25, .25)
        spikes.append(dict(a=a, L=rng.uniform(.42, .6), w=rng.uniform(.18, .26) * 2 * np.pi / n * .5,
                           delay=rng.uniform(.02, .09), drift=rng.uniform(.05, .1), big=False))
    stars = []
    for i in range(8):
        a = base + .2 + 2 * np.pi * i / 8 + rng.uniform(-.2, .2)
        stars.append(dict(a=a, L=rng.uniform(.3, .42), w=rng.uniform(.16, .24), delay=rng.uniform(0, .04)))
    streak_rng = np.random.default_rng(seed + 7)
    phase = streak_rng.uniform(0, 1, 64)
    out = []
    for k in range(frames):
        f = .02 + .98 * (k / (frames - 1)) ** warp
        light = np.zeros_like(r)
        shape = np.zeros_like(r)
        order = np.zeros_like(r)
        ink = np.zeros_like(r)
        # the heart: flashes out, then goes out (white only at its very middle)
        rc = .17 * (1 - (1 - min(1, f / .12)) ** 3) if f < .12 else .17 * (1 - smooth(.12, .55, f))
        if rc > .002:
            heart = 1 - smooth(rc - aa * 3, rc + aa * 3, r)
            light = np.maximum(light, heart * (.62 + .38 * np.exp(-(r / max(rc * .5, 1e-3)) ** 2)))
            shape = np.maximum(shape, heart)
            ink = np.maximum(ink, 1 - smooth(rc + .02 - aa * 3, rc + .02 + aa * 3, r))
        # the spikes: shoot out, break from their roots, fly on as shards, thin and go
        for s in spikes:
            t = (f - s['delay'])
            if t <= 0:
                continue
            grow = ease_out_back(t / .16)
            r0 = .2
            tip = r0 + (s['L'] - r0) * grow
            brk = smooth(.28, .62, t)
            go = smooth(.55, .95, t)
            shift = s['drift'] * brk + .1 * go
            root = r0 + (tip - r0) * .72 * brk + shift * .4
            tip = tip + shift
            tip = root + (tip - root) * (1 - go)
            if tip - root < .004:
                continue
            w = s['w'] * (1 - .55 * brk)
            dth = np.abs(np.angle(np.exp(1j * (th - s['a']))))
            soft = aa / np.maximum(r, .05) * 2
            u = np.clip((r - root) / max(tip - root, 1e-4), 0, 1)
            half = w * (1 - u) ** 1.45 * (r0 / np.maximum(r, r0)) ** .25
            inside = (r >= root - aa) * (r <= tip + aa) * (1 - smooth(half - soft, half + soft, dth))
            inside *= smooth(root - aa, root + aa, r)
            # its ink: the same spike a little wider and longer, still pointed (not a band round it: that made rods)
            rootI, tipI = root - .01, tip + .024
            uI = np.clip((r - rootI) / max(tipI - rootI, 1e-4), 0, 1)
            halfI = (w * 1.16 + .011 / np.maximum(r, .05)) * (1 - uI) ** 1.45 * (r0 / np.maximum(r, r0)) ** .25
            inkI = (r >= rootI - aa) * (r <= tipI + aa) * (1 - smooth(halfI - soft, halfI + soft, dth)) * smooth(rootI - aa, rootI + aa, r)
            ink = np.maximum(ink, inkI)
            streak = .5 + .5 * np.sin(dth / max(w, 1e-3) * 7.0 + phase[len(out) % 64] * 6)
            val = (.6 if s['big'] else .55) + .12 * (1 - u) + .06 * (streak - .5)
            light = np.maximum(light, inside * val)
            shape = np.maximum(shape, inside)
            order = np.maximum(order, inside * (1 - u * .8))
        # the hotter star inside: out at once, gone before the spikes
        for s in stars:
            t = f - s['delay']
            if t <= 0:
                continue
            L = .12 + (s['L'] - .12) * ease_out_back(t / .1)
            L *= 1 - smooth(.2, .45, t)
            if L < .13:
                continue
            dth = np.abs(np.angle(np.exp(1j * (th - s['a']))))
            u = np.clip(r / L, 0, 1)
            half = s['w'] * (1 - u) ** 1.6
            inside = (r <= L + aa) * (1 - smooth(half - .02, half + .02, dth))
            light = np.maximum(light, inside * .84)
            shape = np.maximum(shape, inside)
            uI = np.clip(r / (L + .022), 0, 1)
            ink = np.maximum(ink, (r <= L + .022 + aa) * (1 - smooth(s['w'] * 1.15 * (1 - uI) ** 1.6 - .02, s['w'] * 1.15 * (1 - uI) ** 1.6 + .02, dth)))
        light = np.clip(light, 0, 1) * shape
        ink = np.clip(np.maximum(ink, shape), 0, 1)
        order = np.clip(np.maximum(order, shape * (1 - r)), 0, 1) * (ink > .01)
        out.append((shrink(light), shrink(order), shrink(ink)))
    return out


# ───────────────────────────── the charge swirl ─────────────────────────────

def swirl_frames(frames=24, px=256):
    big = px * SS
    y, x = np.mgrid[0:big, 0:big].astype(np.float64) + .5
    x = x / big * 2 - 1
    y = 1 - y / big * 2
    r = np.hypot(x, y) + 1e-6
    th = np.arctan2(y, x)
    out = []
    for k in range(frames):
        ph = 2 * np.pi * k / frames
        # three arms of a log spiral, turning in as they turn round (the phase moves them inward)
        arms = np.zeros_like(r)
        line = np.zeros_like(r)
        for i in range(3):
            a = th + 2.6 * np.log(r) - ph - 2 * np.pi * i / 3
            band = .5 + .5 * np.cos(a)
            arms = np.maximum(arms, band ** 22)
            line = np.maximum(line, band ** 90)
        fade = smooth(.05, .28, r) * (1 - smooth(.6, .95, r)) * np.clip(1 - r, 0, 1) ** .5
        arms *= fade
        line *= fade
        heart = np.exp(-(r / (.09 + .015 * math.sin(ph * 2))) ** 2)
        motes = np.zeros_like(r)
        rng = np.random.default_rng(31)
        for m in range(18):
            a0 = rng.uniform(0, 2 * np.pi)
            rr = ((rng.uniform(0, 1) - k / frames) % 1) * .8 + .1
            a = a0 + (1 - rr) * 3
            mx, my = math.cos(a) * rr, math.sin(a) * rr
            motes = np.maximum(motes, np.exp(-((x - mx) ** 2 + (y - my) ** 2) / (2 * .016 ** 2)) * max(1 - rr, 0) ** .5)
        light = np.clip(.5 * arms + .45 * line + heart + .8 * motes, 0, 1)
        order = np.clip(1 - r, 0, 1) * (light > .01)
        out.append((shrink(light), shrink(order), np.zeros((px, px))))
    return out


# ───────────────────────────── blood bursting on a body ─────────────────────────────

SPLATTER_FIT = .9


def splatter_frames(seed, frames=24, px=256, warp=1.7):
    """
    (2.174.0, Crazy Diamond's T) Blood bursting where it struck, seen square on, matte (R its tone, G the order it dries
    away in, B its cover): drawn as a liquid (metaballs: every part a soft round field, the blood where their sum is over a
    level, so its parts run together as blood does). An uneven blob swelling out of where it landed, arms of blood
    shooting out of it unevenly (wide at their roots, curling a little, thinning to their tips), each ending in a bead
    that pinches off and flies on a little while its arm draws back in; small drops flung out between them. The wet blood
    is lit from above on the left (a gloss where it faces the light), a dark line round it; at its end it shrinks and
    dries away, its thin parts first. Everything within SPLATTER_FIT of its half.
    """
    rng = np.random.default_rng(seed)
    big = px * SS
    half = big / 2
    ys, xs = np.mgrid[0:big, 0:big].astype(np.float64) + .5
    X = (xs / big * 2 - 1) / SPLATTER_FIT
    Y = (1 - ys / big * 2) / SPLATTER_FIT
    unit = 2.0 / big / SPLATTER_FIT
    blobs = [(rng.uniform(0, 2 * np.pi), rng.uniform(.3, .55), rng.uniform(.45, .7)) for _ in range(7)]
    base = rng.uniform(0, 2 * np.pi)
    arms = []
    n = 11
    for i in range(n):
        a = base + 2 * np.pi * i / n + rng.uniform(-.3, .3) * 2 * np.pi / n
        long = rng.uniform(0, 1) ** .9
        arms.append(dict(a=a, L=.3 + .36 * long, w=rng.uniform(.045, .07) * (1.15 - .35 * long), bead=.032 + .03 * rng.uniform(0, 1),
                         curl=rng.uniform(-.7, .7), delay=rng.uniform(0, .05), brk=rng.uniform(.26, .42), fly=rng.uniform(.04, .12),
                         two=rng.uniform(0, 1) < .35))
    sats = [dict(a=rng.uniform(0, 2 * np.pi), r0=rng.uniform(.18, .3), r1=rng.uniform(.48, .9), s=rng.uniform(.014, .03),
                 t0=rng.uniform(.03, .2)) for _ in range(16)]
    L = np.array([-.5, .62, .6])
    L /= np.linalg.norm(L)
    Hv = L + np.array([0, 0, 1.0])
    Hv /= np.linalg.norm(Hv)
    LEVEL = .5
    out = []
    for k in range(frames):
        t = (k / (frames - 1)) ** warp
        dry = smooth(.58, 1.0, t)
        F = np.zeros_like(X)

        def ball(cx, cy, r):
            # a soft round field, summed only where it reaches (four of its radii)
            if r <= 1e-4:
                return
            x0 = int(max(0, (cx * SPLATTER_FIT - 4 * r * SPLATTER_FIT + 1) * half))
            x1 = int(min(big, (cx * SPLATTER_FIT + 4 * r * SPLATTER_FIT + 1) * half + 2))
            y0 = int(max(0, (1 - cy * SPLATTER_FIT - 4 * r * SPLATTER_FIT) * half))
            y1 = int(min(big, (1 - cy * SPLATTER_FIT + 4 * r * SPLATTER_FIT) * half + 2))
            if x1 <= x0 or y1 <= y0:
                return
            dx, dy = X[y0:y1, x0:x1] - cx, Y[y0:y1, x0:x1] - cy
            F[y0:y1, x0:x1] += np.exp(-(dx * dx + dy * dy) / (r * r))

        shrink_by = 1 - .32 * dry
        rb = (.17 * (1 - (1 - min(1.0, t / .13)) ** 3) + .04 * smooth(.13, .5, t)) * shrink_by
        ball(0, 0, rb * .95)
        for a, off, rr in blobs:
            ball(math.cos(a) * rb * off, math.sin(a) * rb * off, rb * rr)
        for s in arms:
            tt = t - s['delay']
            if tt <= 0:
                continue
            grow = 1 - (1 - min(1.0, tt / .18)) ** 3
            pinch = smooth(s['brk'], s['brk'] + .18, tt)
            back = smooth(s['brk'] + .04, s['brk'] + .4, tt)
            u0 = rb * .45
            tip = u0 + (s['L'] - u0) * grow
            reach = u0 + (tip - u0) * (1 - .6 * back)
            m = 10
            for j in range(m):
                f = j / (m - 1)
                u = u0 + (reach - u0) * f
                ang = s['a'] + s['curl'] * (u - u0)
                r = s['w'] * (1.25 - .75 * f) * shrink_by
                # pinching off: its far end thins to nothing, so its bead goes free
                r *= 1 - pinch * smooth(.45, .95, f)
                ball(u * math.cos(ang), u * math.sin(ang), r)
            fly = s['fly'] * smooth(s['brk'], s['brk'] + .35, tt)
            ang = s['a'] + s['curl'] * (tip - u0)
            br = s['bead'] * min(1.0, tt / .1) * (1 - .4 * dry)
            ball((tip + fly) * math.cos(ang), (tip + fly) * math.sin(ang), br)
            if s['two']:
                # a second, smaller bead behind the first
                ball((tip + fly * .45 - .035) * math.cos(ang), (tip + fly * .45 - .035) * math.sin(ang), br * .62 * pinch)
        for s in sats:
            tt = t - s['t0']
            if tt <= 0:
                continue
            go = 1 - (1 - min(1.0, tt / .3)) ** 2
            r = s['r0'] + (s['r1'] - s['r0']) * go
            ball(r * math.cos(s['a']), r * math.sin(s['a']), s['s'] * min(1.0, tt / .05) * (1 - .5 * dry))
        level = LEVEL * (1 + .35 * dry)
        excess = np.clip(F - level, 0, None)
        cover = (excess > 0).astype(np.float64)
        height = np.sqrt(excess) * .16
        # its wet surface lit: a gloss where it faces the light, its rims turned away and darker
        gy, gx = np.gradient(height, unit)
        nx, ny, nz = -gx, gy, np.ones_like(gx)
        nl = np.sqrt(nx * nx + ny * ny + nz * nz)
        nx, ny, nz = nx / nl, ny / nl, nz / nl
        lam = np.clip(nx * L[0] + ny * L[1] + nz * L[2], 0, 1)
        gloss = np.clip(nx * Hv[0] + ny * Hv[1] + nz * Hv[2], 0, 1) ** 40
        tone = .3 + .3 * smooth(.3, .8, lam) + .36 * smooth(.3, .65, gloss)
        # the line round it: a pixel and a bit inside its edge
        inner = ndimage.distance_transform_edt(cover > 0)
        body = smooth(1.4 * SS - .9, 1.4 * SS + .9, inner)
        Rc = np.clip(tone, 0, .97) * body * cover
        emax = max(excess.max(), 1e-6)
        G = np.clip(.12 + .88 * np.sqrt(excess / emax), 0, 1) * cover
        out.append((shrink(Rc), shrink(G), shrink(cover)))
    return out


# ───────────────────────────── the atlas ─────────────────────────────

def main():
    books = [
        ('burst', 512, 1.3, False, lambda: burst_frames(41)),
        ('smoke_a', 256, 1.5, False, lambda: puff_frames(11)),
        ('smoke_b', 256, 1.5, False, lambda: puff_frames(12)),
        ('swirl', 256, 1.0, True, lambda: swirl_frames()),
        ('splatter', 256, 1.7, False, lambda: splatter_frames(57)),
    ]
    only = sys.argv[sys.argv.index('--only') + 1].split(',') if '--only' in sys.argv else None
    img = np.zeros((SIZE, SIZE, 4))
    img[..., 3] = 1
    img = np.nan_to_num(img)
    table = {'size': SIZE, 'flipbooks': {}}
    y = 0
    for name, px, warp, loop, make in books:
        frames = make() if only is None or name in only else []
        n = len(frames) if frames else {'burst': 20, 'smoke_a': 40, 'smoke_b': 40, 'swirl': 24, 'splatter': 24}[name]
        cols = SIZE // px
        rows = (n + cols - 1) // cols
        if y + rows * px > SIZE:
            raise SystemExit('the flipbook atlas is full')
        for i, (R, G, B) in enumerate(frames):
            fx, fy = (i % cols) * px, y + (i // cols) * px
            m = np.ones((px, px))
            m[:PAD], m[-PAD:], m[:, :PAD], m[:, -PAD:] = 0, 0, 0, 0
            img[fy:fy + px, fx:fx + px, 0] = np.clip(R, 0, 1) * m
            img[fy:fy + px, fx:fx + px, 1] = np.clip(G, 0, 1) * m
            img[fy:fy + px, fx:fx + px, 2] = np.clip(B, 0, 1) * m
        table['flipbooks'][name] = {'x': 0, 'y': y, 'w': px, 'h': px, 'cols': cols, 'frames': n, 'warp': warp, 'loop': loop}
        y += rows * px
    img = np.nan_to_num(img)
    if only is not None:
        print('only', only, '(nothing written)')
        if PREVIEW:
            preview(img, table, PREVIEW, only)
        return
    path = OUT / 'textures/effect/fx_flip.png'
    path.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(np.clip(np.round(img * 255), 0, 255).astype(np.uint8), 'RGBA').save(path, optimize=True)
    (OUT / 'textures/effect/fx_flip.png.mcmeta').write_text(json.dumps({'texture': {'blur': True, 'clamp': True}}) + '\n')
    (OUT / 'effects').mkdir(parents=True, exist_ok=True)
    (OUT / 'effects/fx_flip.json').write_text(json.dumps(table, indent=1) + '\n')
    print('flipbooks', {k: v['frames'] for k, v in table['flipbooks'].items()}, 'rows to', y)
    if PREVIEW:
        preview(img, table, PREVIEW)


def preview(img, table, path, only=None):
    """Every fourth frame of each flipbook: smoke as matte over a light ground, light over a dark one."""
    tiles = []
    for name, b in table['flipbooks'].items():
        if only is not None and name not in only:
            continue
        for i in range(0, b['frames'], max(1, b['frames'] // 8) if only is None else max(1, b['frames'] // 16)):
            fx, fy = (i % b['cols']) * b['w'], b['y'] + (i // b['cols']) * b['h']
            R, B = img[fy:fy + b['h'], fx:fx + b['w'], 0], img[fy:fy + b['h'], fx:fx + b['w'], 2]
            if name == 'splatter':
                g = np.broadcast_to(np.array([.78, .8, .84]), R.shape + (3,)).copy()
                body = smooth(.02, .07, R)[..., None]
                ramp = np.array([[.08, 0, .01], [.24, .02, .04], [.42, .04, .07], [.6, .07, .11], [.77, .19, .23], [.95, .63, .63], [1, .94, .94]])
                x = np.clip(R, 0, 1) * (len(ramp) - 1)
                i0 = np.floor(x).astype(int).clip(0, len(ramp) - 2)
                col = ramp[i0] + (ramp[i0 + 1] - ramp[i0]) * (x - i0)[..., None]
                col = (1 - body) * np.array([.12, .01, .02]) + body * col
                g = g * (1 - B[..., None]) + col * B[..., None]
            elif name.startswith('smoke'):
                g = np.broadcast_to(np.array([.62, .74, .92]), R.shape + (3,)).copy()
                body = smooth(.02, .07, R)[..., None]
                tone = (np.array([.36, .33, .46]) + .7 * R[..., None])
                col = (1 - body) * np.array([.24, .21, .33]) + body * np.clip(tone, 0, 1)
                g = g * (1 - B[..., None]) + col * B[..., None]
            else:
                g = np.broadcast_to(np.array([.06, .06, .09]), R.shape + (3,)).copy()
                g = g * (1 - .78 * B[..., None]) + np.array([.05, .03, .1]) * .78 * B[..., None]
                g = g + np.array([.75, .62, 1.0]) * R[..., None] ** 1.2 * 1.2
            im = Image.fromarray((np.clip(g, 0, 1) * 255).astype(np.uint8))
            im.thumbnail((200, 200))
            tiles.append(im)
    cols = 8
    sheet = Image.new('RGB', (cols * 204, ((len(tiles) + cols - 1) // cols) * 204), (20, 20, 24))
    for i, t in enumerate(tiles):
        sheet.paste(t, ((i % cols) * 204 + 2, (i // cols) * 204 + 2))
    sheet.save(path)


if __name__ == '__main__':
    main()
