"""preview_bbmodel.py MODEL.bbmodel OUT.png R UP DEG CY [FOV] [W] [H]

Draws a Blockbench model file as the file itself says, with nothing of the mod in between: every cube's from/to and each
face's own uv on the texture the file carries, read the way Blockbench's own viewport lays a face out (the corners of
three.js's box: a face's uv is [left, top, right, bottom] seen from outside, the up face with north at its top, the down
face with south at its top). The camera is the filming tool's "orbit" one: R blocks from the model, UP blocks high, DEG
degrees round it from its front, looking at CY blocks high, FOV degrees tall. The shade is Blockbench's own (top 1.0,
north and south 0.8, east and west 0.6, bottom 0.5).
"""
import base64, io, json, math, sys
import numpy as np
from PIL import Image

path, out = sys.argv[1], sys.argv[2]
R, UP, DEG, CY = (float(v) for v in sys.argv[3:7])
FOV = float(sys.argv[7]) if len(sys.argv) > 7 else 50.0
W = int(sys.argv[8]) if len(sys.argv) > 8 else 1280
H = int(sys.argv[9]) if len(sys.argv) > 9 else 720
d = json.load(open(path))
tex = d['textures'][0]
img = np.asarray(Image.open(io.BytesIO(base64.b64decode(tex['source'].split(',', 1)[1]))).convert('RGBA')).astype(np.float32) / 255.0
TH, TW = img.shape[:2]
UW, UH = d['resolution']['width'], d['resolution']['height']

a = math.radians(DEG)
eye = np.array([math.sin(a) * R * 16, UP * 16, -math.cos(a) * R * 16])
at = np.array([0.0, CY * 16, 0.0])
f = at - eye; f /= np.linalg.norm(f)
right = np.cross(f, [0, 1, 0]); right /= np.linalg.norm(right)
up = np.cross(right, f)
focal = (H / 2) / math.tan(math.radians(FOV) / 2)

SHADE = {'up': 1.0, 'down': 0.5, 'north': 0.8, 'south': 0.8, 'east': 0.6, 'west': 0.6}


def corners(c, face):
    (x0, y0, z0), (x1, y1, z1) = c['from'], c['to']
    if face == 'north': return [(x1, y1, z0), (x0, y1, z0), (x1, y0, z0), (x0, y0, z0)]
    if face == 'south': return [(x0, y1, z1), (x1, y1, z1), (x0, y0, z1), (x1, y0, z1)]
    if face == 'east': return [(x1, y1, z1), (x1, y1, z0), (x1, y0, z1), (x1, y0, z0)]
    if face == 'west': return [(x0, y1, z0), (x0, y1, z1), (x0, y0, z0), (x0, y0, z1)]
    if face == 'up': return [(x0, y1, z0), (x1, y1, z0), (x0, y1, z1), (x1, y1, z1)]
    return [(x0, y0, z1), (x1, y0, z1), (x0, y0, z0), (x1, y0, z0)]


sky = np.array([0.62, 0.74, 1.0], np.float32)
color = np.tile(sky, (H, W, 1))
depth = np.full((H, W), np.inf, np.float32)
drawn = 0
for c in d['elements']:
    assert c.get('type', 'cube') == 'cube' and not any(c.get('rotation') or [0]) and not c.get('inflate')
    for face, fc in c['faces'].items():
        if fc.get('texture') is None: continue
        assert not fc.get('rotation')
        u0, v0, u1, v1 = fc['uv']
        P = np.array(corners(c, face), float)
        uv = np.array([(u0, v0), (u1, v0), (u0, v1), (u1, v1)], float)
        rel = P - eye
        zc = rel @ f
        if (zc <= 1e-3).any(): continue
        sx = W / 2 + focal * (rel @ right) / zc
        sy = H / 2 - focal * (rel @ up) / zc
        for tri in ((0, 1, 2), (1, 3, 2)):
            xs, ys, zs, uvs = sx[list(tri)], sy[list(tri)], zc[list(tri)], uv[list(tri)]
            xa, xb = max(int(math.floor(xs.min())), 0), min(int(math.ceil(xs.max())), W - 1)
            ya, yb = max(int(math.floor(ys.min())), 0), min(int(math.ceil(ys.max())), H - 1)
            if xa > xb or ya > yb: continue
            den = (ys[1] - ys[2]) * (xs[0] - xs[2]) + (xs[2] - xs[1]) * (ys[0] - ys[2])
            if abs(den) < 1e-9: continue
            gx, gy = np.meshgrid(np.arange(xa, xb + 1) + 0.5, np.arange(ya, yb + 1) + 0.5)
            l0 = ((ys[1] - ys[2]) * (gx - xs[2]) + (xs[2] - xs[1]) * (gy - ys[2])) / den
            l1 = ((ys[2] - ys[0]) * (gx - xs[2]) + (xs[0] - xs[2]) * (gy - ys[2])) / den
            l2 = 1 - l0 - l1
            inside = (l0 >= 0) & (l1 >= 0) & (l2 >= 0)
            if not inside.any(): continue
            w = l0 / zs[0] + l1 / zs[1] + l2 / zs[2]
            z = 1 / w
            uu = (l0 * uvs[0, 0] / zs[0] + l1 * uvs[1, 0] / zs[1] + l2 * uvs[2, 0] / zs[2]) * z
            vv = (l0 * uvs[0, 1] / zs[0] + l1 * uvs[1, 1] / zs[1] + l2 * uvs[2, 1] / zs[2]) * z
            tx = np.clip((uu * TW / UW).astype(int), 0, TW - 1)
            ty = np.clip((vv * TH / UH).astype(int), 0, TH - 1)
            px = img[ty, tx]
            ok = inside & (px[..., 3] > 0.1) & (z < depth[ya:yb + 1, xa:xb + 1])
            if not ok.any(): continue
            depth[ya:yb + 1, xa:xb + 1][ok] = z[ok]
            color[ya:yb + 1, xa:xb + 1][ok] = px[..., :3][ok] * SHADE[face]
            drawn += 1
Image.fromarray((color * 255 + 0.5).astype(np.uint8)).save(out)
print(out, 'triangles drawn', drawn)
