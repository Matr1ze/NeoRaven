"""Import exact source ModelPart quads and renderer transforms for new special blocks.

The geometry layers were exported from the owned 26.3 game by ExportModernModels.
Renderer matrices are exported by ExportModernSpecialTransforms. Static source
states are preserved; block-entity animation/decoration data is not fabricated.
"""
import argparse
import copy
import hashlib
import json
import math
from pathlib import Path
import zipfile
try:
    from legacy_block_atlas import pad_to_square, rescale_uv
except ModuleNotFoundError as error:
    if error.name != 'legacy_block_atlas':
        raise
    from tools.legacy_block_atlas import pad_to_square, rescale_uv


def identity():
    return [[float(r == c) for c in range(4)] for r in range(4)]


def multiply(a, b):
    return [[sum(a[r][i] * b[i][c] for i in range(4)) for c in range(4)] for r in range(4)]


def pose_matrix(pose):
    x, y, z, rx, ry, rz, sx, sy, sz = pose
    t = identity()
    for i, value in enumerate([x, y, z]):
        t[i][3] = value / 16
    for axis, angle in [(2, rz), (1, ry), (0, rx)]:
        a, b = [(1, 2), (2, 0), (0, 1)][axis]
        rotation = identity()
        rotation[a][a] = rotation[b][b] = math.cos(angle)
        rotation[a][b], rotation[b][a] = -math.sin(angle), math.sin(angle)
        t = multiply(t, rotation)
    scale = identity()
    for i, value in enumerate([sx, sy, sz]):
        scale[i][i] = value
    return multiply(t, scale)


def transform(matrix, vector, normal=False):
    source = [*vector, 0 if normal else 1]
    value = [sum(matrix[r][i] * source[i] for i in range(4)) for r in range(3)]
    if normal:
        length = math.sqrt(sum(v * v for v in value))
        value = [v / length for v in value]
    return [round(v, 8) if abs(v) > 1e-8 else 0 for v in value]


def flatten(part, matrix, texture, override_root=False):
    pose = list(part['pose'])
    if override_root:
        # CopperGolemStatueModel.setupAnim(Unit) changes these exact fields.
        pose[1], pose[5] = 0, math.pi
    matrix = multiply(matrix, pose_matrix(pose))
    for quad in part['quads']:
        a, b, c = quad[3:6], quad[8:11], quad[13:16]
        edge1, edge2 = [b[i] - a[i] for i in range(3)], [c[i] - a[i] for i in range(3)]
        cross = [edge1[1] * edge2[2] - edge1[2] * edge2[1],
                 edge1[2] * edge2[0] - edge1[0] * edge2[2],
                 edge1[0] * edge2[1] - edge1[1] * edge2[0]]
        if sum(v * v for v in cross) < 1e-16:
            # Zero-thickness source cubes emit degenerate side faces whose UVs
            # intentionally extend outside the texture. They have no surface.
            continue
        result = [texture, *transform(matrix, quad[:3], normal=True)]
        for vertex in range(4):
            offset = 3 + vertex * 5
            result.extend(transform(matrix, [value / 16 for value in quad[offset:offset + 3]]))
            result.extend(quad[offset + 3:offset + 5])
        yield result
    for child in part['children'].values():
        yield from flatten(child, matrix, texture)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--vanilla', required=True)
    parser.add_argument('--resources', required=True)
    parser.add_argument('--transforms', required=True)
    parser.add_argument('--backup', required=True)
    args = parser.parse_args()
    root, backup = Path(args.resources), Path(args.backup)
    registry = json.loads((root / 'assets/boop/via/blockstates-26.3.json').read_text())
    matrices = json.loads(Path(args.transforms).read_text())
    archive = zipfile.ZipFile(args.vanilla)
    models, state_models, textures, model_ids = [], [-1] * len(registry), [], {}
    texture_ids, layers, counts = {}, {}, {}

    def write(relative, data):
        target = root / relative
        if target.is_file() and target.read_bytes() != data and not (backup / relative).exists():
            old = backup / relative
            old.parent.mkdir(parents=True, exist_ok=True)
            old.write_bytes(target.read_bytes())
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(data)

    atlas_padding = {}

    def texture(name):
        if name not in texture_ids:
            source = 'assets/minecraft/textures/' + name + '.png'
            payload, padding = pad_to_square(archive.read(source))
            write('assets/boop/textures/modern_special/' + name + '.png', payload)
            target = 'boop:modern_special/' + name
            if padding:
                atlas_padding[target] = padding
            texture_ids[name] = len(textures)
            textures.append(target)
        return texture_ids[name]

    def layer(name):
        if name not in layers:
            path = root / ('assets/boop/via/entity_models/' + name + '.json')
            layers[name] = json.loads(path.read_text())
        return layers[name]

    def matrix(kind, facing):
        values = matrices[kind][facing]
        return [[values[c * 4 + r] for c in range(4)] for r in range(4)]

    def variant(block, props):
        facing = props.get('facing', 'north')
        bare = block.removeprefix('waxed_')
        oxidation = next((value for value in ['exposed', 'weathered', 'oxidized'] if bare.startswith(value + '_')), '')
        if bare.endswith('copper_chest'):
            chest_type = props.get('type', 'single')
            shape = 'chest_main' if chest_type == 'single' else 'double_chest_' + chest_type + '_main'
            art = 'entity/chest/copper' + ('_' + oxidation if oxidation else '')
            if chest_type != 'single':
                art += '_' + chest_type
            return [(shape, art, matrix('chest', facing), False)]
        if bare.endswith('copper_golem_statue'):
            pose = props['copper_golem_pose']
            shape = 'copper_golem' + ('_' + pose if pose != 'standing' else '') + '_main'
            art = 'entity/copper_golem/copper_golem' + ('_' + oxidation if oxidation else '')
            return [(shape, art, matrix('statue', facing), True)]
        if block.endswith('shulker_box'):
            color = block.removesuffix('_shulker_box') if block != 'shulker_box' else ''
            art = 'entity/shulker/shulker' + ('_' + color if color else '')
            return [('shulker_box_main', art, matrix('shulker', facing), False)]
        if block == 'decorated_pot':
            return [(shape, 'entity/decorated_pot/decorated_pot_' + art, matrix('pot', facing), False)
                    for shape, art in [('decorated_pot_base_main', 'base'), ('decorated_pot_sides_main', 'side')]]
        if block == 'conduit':
            t = identity()
            t[0][3] = t[1][3] = t[2][3] = .5
            return [('conduit_shell', 'entity/conduit/base', t, False)]
        if block in ('piglin_head', 'piglin_wall_head', 'dragon_head', 'dragon_wall_head'):
            wall = '_wall_' in block
            shape = 'piglin_head_main' if block.startswith('piglin') else 'dragon_skull_main'
            art = 'entity/piglin/piglin' if block.startswith('piglin') else 'entity/enderdragon/dragon'
            t = matrix('skull_wall', facing) if wall else matrix('skull_ground', props['rotation'])
            return [(shape, art, t, False)]
        return None

    for state_id, row in enumerate(registry):
        if row is None:
            continue
        block, props = row
        parts = variant(block, props)
        if parts is None:
            continue
        key = json.dumps(parts, separators=(',', ':'))
        if key not in model_ids:
            quads = []
            for shape, art, t, override in parts:
                slot = texture(art)
                part = flatten(layer(shape), t, slot, override_root=override)
                quads.extend(rescale_uv(part, atlas_padding.get(textures[slot])))
            assert quads and all(len(quad) == 24 for quad in quads)
            model_ids[key] = len(models)
            models.append({'name': block + '[' + ','.join(k + '=' + props[k] for k in sorted(props)) + ']', 'quads': quads})
        state_models[state_id] = model_ids[key]
        counts[block] = counts.get(block, 0) + 1
    result = {'schema': 1, 'version': '26.3', 'textures': textures, 'models': models, 'states': state_models, 'atlasPadding': atlas_padding,
              'sourceVanillaSha256': hashlib.sha256(Path(args.vanilla).read_bytes()).hexdigest(),
              'source': 'Official 26.3 exported ModelPart quads, actual renderer transforms and setupAnim(Unit) statue pose.',
              'limitations': ['Static closed chest/shulker geometry; opening animations need block-entity event integration.',
                              'Decorated pot uses the correct blank side material; pottery sherd patterns need block-entity NBT.',
                              'Conduit uses its inactive shell; active effect animation depends on world frame state.',
                              'Piglin ears and dragon jaw use the source neutral pose; powered animation is not implemented.'],
              'blockStateCounts': counts}
    write('assets/boop/via/modern-special-blocks.json', json.dumps(result, ensure_ascii=False, separators=(',', ':')).encode('utf-8'))
    print(json.dumps({'blockKinds': len(counts), 'states': sum(counts.values()), 'pooledModels': len(models),
                      'quads': sum(len(model['quads']) for model in models), 'textures': len(textures)}, ensure_ascii=False))


if __name__ == '__main__':
    main()
