#!/usr/bin/env python3
"""The stands' aura, tried outside the game (2.191.0): the mod's own aura shaders (shaders/aura/*) run over still
pictures with the same passes as StandAuraLayer (masks, half-size glow, quarter-size wide glow, the aura), so a look can
be tuned in seconds. What it writes is NOT a game screen and is never sent as an in-game check: the bodies are flat
shapes cut by hand, not the game's models.

    pip install moderngl
    xvfb-run -a python3 tools/stand/preview_aura.py OUT_DIR [BACKDROP.png] [seconds=0,0.25,...] [scale=px a block]

Writes OUT_DIR/aura_<kind>_<n>.png for each kind (violet, gold, pink, yellow, blue) and one sheet of them all.
"""
import os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
import moderngl

HERE = os.path.dirname(os.path.abspath(__file__))
SHADERS = os.path.join(HERE, "..", "..", "src", "main", "resources", "assets", "celestialfall", "shaders", "aura")
SIZE = 256
FLOW = (0.32, 0.85, 1.9)       # StandAuraLayer.FLOW
REACH, WIDE = 0.17, 0.33       # StandAuraLayer.REACH, WIDE


def _hash(x, y, seed):
    x = x.astype(np.uint32); y = y.astype(np.uint32)
    h = x * np.uint32(374761393) + y * np.uint32(668265263) + np.uint32((seed * 1442695041) & 0xFFFFFFFF)
    h = (h ^ (h >> np.uint32(13))) * np.uint32(1274126177)
    h ^= h >> np.uint32(16)
    return (h & np.uint32(0xFFFFFF)).astype(np.float32) / np.float32(0xFFFFFF)


def _value(x, y, p, seed):
    x0 = np.floor(x).astype(np.int64); y0 = np.floor(y).astype(np.int64)
    fx = (x - x0).astype(np.float32); fy = (y - y0).astype(np.float32)
    fx = fx * fx * (3 - 2 * fx); fy = fy * fy * (3 - 2 * fy)
    xa, xb, ya, yb = x0 % p, (x0 + 1) % p, y0 % p, (y0 + 1) % p
    a, b, c, d = _hash(xa, ya, seed), _hash(xb, ya, seed), _hash(xa, yb, seed), _hash(xb, yb, seed)
    return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy


def _fbm(period, octaves, seed, ridged=False):
    ys, xs = np.mgrid[0:SIZE, 0:SIZE].astype(np.float32)
    total = np.zeros((SIZE, SIZE), np.float32); amp = 1.0; norm = 0.0; p = period
    for k in range(octaves):
        v = _value(xs * p / SIZE, ys * p / SIZE, p, seed + k * 101)
        if ridged:
            v = 1 - np.abs(2 * v - 1); v = v * v
        total += amp * v; norm += amp; amp *= 0.5; p *= 2
    v = total / norm
    return (v - v.min()) / max(1e-9, v.max() - v.min())


def noise_rgba():
    """VfxNoise.abgr() as bytes (red smooth, green finer, blue ridged, alpha coarse)."""
    ch = [_fbm(8, 4, 11), _fbm(16, 3, 23), _fbm(8, 4, 37, True), _fbm(4, 3, 53)]
    return (np.clip(np.rint(np.stack(ch, -1) * 255), 0, 255)).astype(np.uint8)


def figures(w, h, scale):
    """A backdrop and two flat bodies on it (a stand floating behind its user), as masks: sky, ground, shapes."""
    back = Image.new("RGB", (w, h))
    d = ImageDraw.Draw(back)
    horizon = int(h * 0.42)
    for y in range(h):
        if y < horizon:
            t = y / max(1, horizon)
            d.line([(0, y), (w, y)], fill=(int(120 + 60 * t), int(165 + 45 * t), 255))
        else:
            t = (y - horizon) / max(1, h - horizon)
            d.line([(0, y), (w, y)], fill=(int(96 + 40 * t), int(98 + 40 * t), int(92 + 36 * t)))
    d.rectangle([0, horizon - 3, w, horizon + 3], fill=(84, 122, 48))
    stand = Image.new("L", (w, h), 0); user = Image.new("L", (w, h), 0)

    def body(mask, cx, feet, tall, colour, wide=1.0):
        u = tall / 32.0                                   # a 32-pixel-tall figure
        m = ImageDraw.Draw(mask); parts = [
            (-4 * wide, 32, 4 * wide, 24),                # head
            (-4 * wide, 24, 4 * wide, 12),                # body
            (-8 * wide, 24, -4 * wide, 12), (4 * wide, 24, 8 * wide, 12),      # arms
            (-4 * wide, 12, -0.3, 0), (0.3, 12, 4 * wide, 0)]                 # legs
        for (x0, y0, x1, y1) in parts:
            box = [cx + x0 * u, feet - y0 * u, cx + x1 * u, feet - y1 * u]
            m.rectangle(box, fill=255); d.rectangle(box, fill=colour, outline=tuple(int(c * 0.55) for c in colour))
    ground = int(h * 0.95)
    body(stand, w * 0.56, ground - 0.35 * scale, 2.15 * scale, (72, 96, 168), 1.2)
    body(user, w * 0.40, ground, 1.8 * scale, (60, 150, 150))
    return back, stand, user


def cut(path, w, h):
    """A game picture as the backdrop and the body in it as the stand's mask: whatever stands out from sky and ground
    in the middle of the picture (rough; good enough to try a look on the game's own shapes)."""
    im = Image.open(path).convert("RGB").resize((w, h), Image.LANCZOS)
    a = np.asarray(im).astype(np.int32)
    r, g, b = a[..., 0], a[..., 1], a[..., 2]
    lum = (r + g + b) // 3
    horizon = int(h * 0.41)
    ys, xs = np.mgrid[0:h, 0:w]
    sky = ys < horizon
    m = np.where(sky, lum < 150, (b - r > 22) | (lum < 60))
    m &= (xs > w * 0.38) & (xs < w * 0.62) & (ys > h * 0.08) & (ys < h * 0.92)
    mask = Image.fromarray((m * 255).astype(np.uint8), "L")
    mask = mask.filter(ImageFilter.MaxFilter(7)).filter(ImageFilter.MinFilter(9)).filter(ImageFilter.MaxFilter(3))
    return im, mask, Image.new("L", (w, h), 0)


class Rig:
    def __init__(self, w, h):
        self.w, self.h = w, h
        self.ctx = moderngl.create_standalone_context()
        vert = open(os.path.join(SHADERS, "fullscreen.vert")).read()
        self.prog = {n: self.ctx.program(vertex_shader=vert, fragment_shader=open(os.path.join(SHADERS, n + ".frag")).read())
                     for n in ("pack", "blur", "aura")}
        self.vao = {n: self.ctx.vertex_array(p, []) for n, p in self.prog.items()}
        self.noise = self.ctx.texture((SIZE, SIZE), 4, noise_rgba().tobytes())
        self.noise.build_mipmaps(); self.noise.filter = (moderngl.LINEAR_MIPMAP_LINEAR, moderngl.LINEAR)
        self.noise.repeat_x = self.noise.repeat_y = True

        def target(tw, th):
            t = self.ctx.texture((tw, th), 4); t.filter = (moderngl.LINEAR, moderngl.LINEAR)
            t.repeat_x = t.repeat_y = False
            return t, self.ctx.framebuffer([t])
        self.masks = [target(w, h) for _ in range(3)]
        self.halo = [target(max(1, w // 2), max(1, h // 2)) for _ in range(2)]
        self.wide = [target(max(1, w // 4), max(1, h // 4)) for _ in range(2)]
        self.screen = target(w, h)

    def _set(self, name, key, value):
        p = self.prog[name]
        if key in p:
            p[key].value = value

    def _mask(self, k, image):
        a = np.zeros((self.h, self.w, 4), np.uint8)
        if image is not None:
            a[..., 3] = np.asarray(image)[::-1]
            a[..., 0] = a[..., 3]
        self.masks[k][0].write(a.tobytes())

    def frame(self, back, stand, user, seconds, scale, anchor, kind="violet", flare=0.0, yellow=0.0, gain=(1.0, 0.8), front=1.0):
        w, h = self.w, self.h
        self._mask(0, stand); self._mask(1, user); self._mask(2, None)
        self.ctx.disable(moderngl.BLEND)
        hw, hh = max(1, w // 2), max(1, h // 2); qw, qh = max(1, w // 4), max(1, h // 4)
        for t, f in self.halo + self.wide:
            f.use(); f.clear(0, 0, 0, 0)
        # the close glow (as StandAuraLayer)
        self.halo[0][1].use()
        for k in range(3):
            self.masks[k][0].use(k)
        self._set("pack", "MaskA", 0); self._set("pack", "MaskB", 1); self._set("pack", "MaskC", 2)
        self._set("pack", "Texel", (1.0 / w, 1.0 / h)); self.vao["pack"].render(moderngl.TRIANGLES, 3)
        step = min(4.0, max(0.6, REACH * scale * 0.5 / 7.5)); far = min(12.0, max(0.6, 0.8 * scale * 0.5 / 7.5))
        self._set("blur", "Src", 0)
        self.halo[1][1].use(); self.halo[0][0].use(0)
        self._set("blur", "Step", (step / hw, 0.0)); self._set("blur", "StepB", (far / hw, 0.0)); self.vao["blur"].render(moderngl.TRIANGLES, 3)
        self.halo[0][1].use(); self.halo[1][0].use(0)
        self._set("blur", "Step", (0.0, step / hh)); self._set("blur", "StepB", (0.0, far / hh)); self.vao["blur"].render(moderngl.TRIANGLES, 3)
        # the wide glow: the close one spread further, at quarter size, twice over
        ws = min(8.0, max(0.15, WIDE * scale * 0.25 / 7.5 / 1.4142))   # StandAuraLayer.wideStep
        src = self.halo[0][0]
        for it in range(2):
            self.wide[0][1].use(); src.use(0)
            self._set("blur", "Step", (ws / qw, 0.0)); self._set("blur", "StepB", (0.0, 0.0)); self.vao["blur"].render(moderngl.TRIANGLES, 3)
            self.wide[1][1].use(); self.wide[0][0].use(0)
            self._set("blur", "Step", (0.0, ws / qh)); self.vao["blur"].render(moderngl.TRIANGLES, 3)
            src = self.wide[1][0]
        # the aura, on the picture
        scr_t, scr_f = self.screen
        scr_t.write(np.asarray(back.convert("RGBA"))[::-1].tobytes())
        scr_f.use()
        self.masks[0][0].use(0); self.masks[1][0].use(1); self.halo[0][0].use(2); self.noise.use(3); self.masks[2][0].use(4); self.wide[1][0].use(5)
        for key, value in (("MaskA", 0), ("MaskB", 1), ("Halo", 2), ("Noise", 3), ("MaskC", 4), ("Wide", 5), ("Glow", 0.0),
                           ("Texel", (1.0 / w, 1.0 / h)), ("Scale", float(scale)), ("Anchor", anchor),
                           ("Phase", tuple((seconds * f) % 1.0 for f in FLOW)), ("GlitchTime", seconds % 600.0),
                           ("Gain", gain), ("Flare", flare), ("Front", front), ("Yellow", yellow)):
            self._set("aura", key, value)
        full, none = (0.0, 0.0, float(w), float(h)), (0.0, 0.0, -1.0, -1.0)
        self._set("aura", "GlitchBox", full if kind == "glitch" else none)
        self._set("aura", "GoldBox", full if kind == "gold" else none)
        self._set("aura", "PinkBox", full if kind in ("pink", "yellow") else none)
        self._set("aura", "YellowBox", full if kind == "yellow" else none)
        self._set("aura", "BlueBox", full if kind == "blue" else none)
        if kind == "yellow":
            self._set("aura", "Yellow", 1.0)
        self.ctx.enable(moderngl.BLEND); self.ctx.blend_func = (moderngl.ONE, moderngl.ONE_MINUS_SRC_ALPHA)
        self.vao["aura"].render(moderngl.TRIANGLES, 3)
        raw = np.frombuffer(scr_f.read(components=3), np.uint8).reshape(h, w, 3)[::-1]
        return Image.fromarray(raw, "RGB")


def main():
    out = sys.argv[1]; os.makedirs(out, exist_ok=True)
    backdrop = sys.argv[2] if len(sys.argv) > 2 and sys.argv[2] != "-" else None
    times = [float(v) for v in (sys.argv[3] if len(sys.argv) > 3 else "0").split(",")]
    scale = float(sys.argv[4]) if len(sys.argv) > 4 else 110.0
    kinds = (sys.argv[5] if len(sys.argv) > 5 else "violet,gold,pink,yellow,blue").split(",")
    w, h = 960, 540
    rig = Rig(w, h)
    if backdrop:
        back, stand, user = cut(backdrop, w, h); anchor = (w * 0.5, h * 0.5)
    else:
        back, stand, user = figures(w, h, scale); anchor = (w * 0.56, h * (1 - 0.95) + 0.35 * scale + 1.18 * scale)
    for n, t in enumerate(times):
        shots = []
        for kind in kinds:
            im = rig.frame(back, stand, user, t, scale, anchor, kind)
            im.save(os.path.join(out, "aura_%s_%d.png" % (kind, n))); shots.append(im)
        cols = 2 if len(shots) > 1 else 1; rows = (len(shots) + cols - 1) // cols
        sheet = Image.new("RGB", (w * cols, h * rows))
        for i, im in enumerate(shots):
            sheet.paste(im, ((i % cols) * w, (i // cols) * h))
        sheet.save(os.path.join(out, "sheet_%d.png" % n))
    print("wrote", out)


if __name__ == "__main__":
    main()
