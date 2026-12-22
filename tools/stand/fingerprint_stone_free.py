"""fingerprint_stone_free.py MODEL.bbmodel

What StoneFreePixelModelTest holds the game's files to (its skin "픽셀" since 2.230.0), made straight from the Blockbench file the user sent and not through
tools/stand/import_stone_free.py (2.198.0: written down as a tool; until then it was worked out by hand each time). It
shares no code with the importer on purpose: two readings of the same file that must agree.

Prints, for the test: how many bones and cubes; the SHA-256 of the list the test builds (a line "B|name|parent|x,y,z"
for every bone in the outliner's order and under it a line "C|…" for each of its cubes in the bone's order: its lowest
corner, its size and each face's corner and size on the texture, in millionths of a unit, x mirrored as Bedrock has it,
the up and down faces from their far corner); the SHA-256, the size in bytes and the width and height of the texture
the file carries; the soles, the top of the head and how far out either side reaches.

Run with -I on a file kept outside the repository (it is a file sent to us).
"""
import base64, hashlib, io, json, struct, sys

d = json.load(open(sys.argv[1], encoding='utf-8'))
cubes = {e['uuid']: e for e in d['elements']}
own = {g['uuid']: g for g in d.get('groups', [])}


def q(x):
    # Java's Math.round: half up
    import math
    return str(math.floor(float(x) * 1e6 + 0.5))


lines, lo, hi, count = [], [1e9] * 3, [-1e9] * 3, 0


def bone(node, parent):
    global count
    g = dict(node); g.update(own.get(node.get('uuid'), {}))
    p = g.get('origin') or [0, 0, 0]
    lines.append('B|%s|%s|%s,%s,%s' % (g['name'], parent or '', q(-p[0]), q(p[1]), q(p[2])))
    kids = node.get('children', [])
    for k in kids:
        if isinstance(k, str):
            c = cubes[k]
            a, b = c['from'], c['to']
            corner, size = [-b[0], a[1], a[2]], [b[i] - a[i] for i in range(3)]
            for i in range(3):
                lo[i] = min(lo[i], corner[i]); hi[i] = max(hi[i], corner[i] + size[i])
            parts = [q(v) for v in corner + size]
            for f in ('north', 'east', 'south', 'west', 'up', 'down'):
                u0, v0, u1, v1 = c['faces'][f]['uv']
                at, sz = [u0, v0], [u1 - u0, v1 - v0]
                if f in ('up', 'down'):
                    at, sz = [u1, v1], [u0 - u1, v0 - v1]
                parts += [q(at[0]), q(at[1]), q(sz[0]), q(sz[1])]
            lines.append('C|' + ','.join(parts))
            count += 1
    for k in kids:
        if not isinstance(k, str):
            bone(k, g['name'])


for top in d['outliner']:
    bone(top, None)
png = base64.b64decode(d['textures'][0]['source'].split(',', 1)[1])
w, h = struct.unpack('>II', png[16:24])
print('bones', len(lines) - count, 'cubes', count, 'lines', len(lines))
print('model', hashlib.sha256('\n'.join(lines).encode('utf-8')).hexdigest())
print('texture', hashlib.sha256(png).hexdigest(), len(png), 'bytes', w, 'x', h)
print('soles', round(lo[1], 5), 'top', round(hi[1], 5), 'sides', round(lo[0], 5), round(hi[0], 5), 'front', round(lo[2], 5), 'back', round(hi[2], 5))
