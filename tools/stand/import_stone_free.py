"""Stone Free's model as the user sent it, its skin "픽셀" since 2.230.0 (its own look until then; 2.189.0: the user's upload "StoneFree_V3.bbmodel"; 2.189.1: their next file "StoneFree_V4.bbmodel"; 2.198.0: "StoneFree_V8.bbmodel", sent with "모델 이걸로 변경"; a Blockbench model they made
themselves, after "내가 모델링만 만들어올테니까 보탠드에 너가 그대로 넣는건 돼?"). The model goes in as it is: this only
writes it out the way Blockbench itself exports a Bedrock model, which is what GeckoLib reads. Nothing is reshaped,
added, left out or repainted.

usage: python3 -I tools/stand/import_stone_free.py MODEL.bbmodel [OUT]

MODEL is the user's Blockbench file (kept outside the repository: it is a file sent to us; run with -I). This writes,
under src/main/resources/assets/celestialfall or OUT:

  geo/entity/stone_free_pixel.geo.json    every bone and every cube of the model, as Blockbench's own "Export Bedrock
                                    Geometry" writes them (js/formats/bedrock/bedrock.js of Blockbench 5.2: x mirrored,
                                    a cube's origin its lowest corner, each face's own place on the texture, the up and
                                    down faces written from their far corner with a negative size)
  textures/entity/stone_free_pixel.png    the texture the model carries, byte for byte

It refuses a model it could not write exactly: a cube or bone that is turned off for export, a locator, a mesh, a cube
on box UV, a face with no texture or a second texture.
"""
import base64
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2] / 'src/main/resources/assets/celestialfall'
# (the name inside the file is what it was when this was the stand's own look: GeckoLib goes by the file's place, and the
# file went over to the skin byte for byte)
IDENTIFIER = 'geometry.botand.stone_free'
FACES = ('north', 'east', 'south', 'west', 'up', 'down')


def num(x):
    """A number as it is, without a float's noise past the sixth decimal (the model is written to five) or a minus zero."""
    x = round(float(x), 6)
    if x == 0:
        return 0
    return int(x) if x == int(x) else x


def cube_of(cube):
    """A cube as Blockbench's compileCube writes it."""
    if cube.get('type', 'cube') != 'cube':
        raise SystemExit(f"not a cube: {cube.get('name')} ({cube.get('type')})")
    if cube.get('box_uv'):
        raise SystemExit(f"a cube on box UV: {cube.get('name')}")
    if cube.get('export') is False or cube.get('visibility') is False:
        raise SystemExit(f"a cube turned off: {cube.get('name')}")
    lo, hi = cube['from'], cube['to']
    out = {'origin': [num(-hi[0]), num(lo[1]), num(lo[2])], 'size': [num(hi[i] - lo[i]) for i in range(3)]}
    if cube.get('inflate'):
        out['inflate'] = num(cube['inflate'])
    turn = cube.get('rotation') or [0, 0, 0]
    if any(turn):
        pivot = cube['origin']
        out['pivot'] = [num(-pivot[0]), num(pivot[1]), num(pivot[2])]
        out['rotation'] = [num(-turn[0]), num(-turn[1]), num(turn[2])]
    uv = {}
    for key in FACES:
        face = cube['faces'][key]
        if face.get('texture') is None:
            raise SystemExit(f"a face with no texture: {cube.get('name')} {key}")
        if face['texture'] != 0:
            raise SystemExit(f"a face on another texture: {cube.get('name')} {key}")
        u0, v0, u1, v1 = face['uv']
        at, size = [u0, v0], [u1 - u0, v1 - v0]
        if key in ('up', 'down'):
            at, size = [at[0] + size[0], at[1] + size[1]], [-size[0], -size[1]]
        uv[key] = {'uv': [num(at[0]), num(at[1])], 'uv_size': [num(size[0]), num(size[1])]}
        if face.get('rotation'):
            uv[key]['uv_rotation'] = face['rotation']
    out['uv'] = uv
    return out


def convert(model):
    if model['meta'].get('model_format') != 'bedrock':
        raise SystemExit(f"not a Bedrock model: {model['meta'].get('model_format')}")
    if len(model['textures']) != 1:
        raise SystemExit(f"{len(model['textures'])} textures (one expected)")
    groups = {g['uuid']: g for g in model.get('groups', [])}
    elements = {e['uuid']: e for e in model['elements']}
    bones, written = [], set()

    def walk(node, parent):
        # Blockbench 5 keeps a group's own values in "groups" and only its place in the outliner; before 5 they were in the outliner
        group = {**node, **groups.get(node.get('uuid'), {})}
        if group.get('export') is False:
            raise SystemExit(f"a bone turned off: {group.get('name')}")
        bone = {'name': group['name']}
        if parent is not None:
            bone['parent'] = parent
        pivot = group.get('origin') or [0, 0, 0]
        bone['pivot'] = [num(-pivot[0]), num(pivot[1]), num(pivot[2])]
        turn = group.get('rotation') or [0, 0, 0]
        if any(turn):
            bone['rotation'] = [num(-turn[0]), num(-turn[1]), num(turn[2])]
        cubes = []
        bones.append(bone)
        for child in node.get('children', []):
            if isinstance(child, str):
                if child not in elements:
                    raise SystemExit(f"an element that is not in the file: {child}")
                cubes.append(cube_of(elements[child]))
                written.add(child)
        if cubes:
            bone['cubes'] = cubes
        for child in node.get('children', []):
            if not isinstance(child, str):
                walk(child, group['name'])

    for node in model['outliner']:
        if isinstance(node, str):
            raise SystemExit('a cube outside every bone')
        walk(node, None)
    if written != set(elements):
        raise SystemExit(f"{len(set(elements) - written)} elements are in no bone")
    names = [b['name'] for b in bones]
    if len(set(names)) != len(names):
        raise SystemExit('two bones share a name')
    width, height = model['resolution']['width'], model['resolution']['height']
    box = model.get('visible_box') or [1, 1, 0]
    geo = {'format_version': '1.12.0', 'minecraft:geometry': [{
        'description': {'identifier': IDENTIFIER, 'texture_width': width, 'texture_height': height,
                        'visible_bounds_width': box[0], 'visible_bounds_height': box[1], 'visible_bounds_offset': [0, box[2], 0]},
        'bones': bones}]}
    source = model['textures'][0]['source']
    if not source.startswith('data:image/png;base64,'):
        raise SystemExit('the texture is not a PNG carried in the file')
    return geo, base64.b64decode(source.split(',', 1)[1])


def main():
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    out = Path(sys.argv[2]) if len(sys.argv) > 2 else ROOT
    geo, texture = convert(json.loads(Path(sys.argv[1]).read_text(encoding='utf-8')))
    (out / 'geo/entity').mkdir(parents=True, exist_ok=True)
    (out / 'textures/entity').mkdir(parents=True, exist_ok=True)
    (out / 'geo/entity/stone_free_pixel.geo.json').write_text(json.dumps(geo, indent=1) + '\n', encoding='utf-8')
    (out / 'textures/entity/stone_free_pixel.png').write_bytes(texture)
    bones = geo['minecraft:geometry'][0]['bones']
    print(f"{len(bones)} bones, {sum(len(b.get('cubes', [])) for b in bones)} cubes, texture {len(texture)} bytes")


if __name__ == '__main__':
    main()
