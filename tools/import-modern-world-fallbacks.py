"""Fill missing/empty legacy visual imports with owned 26.3 block model geometry.

Existing working models are retained. Special block entity renderers and empty/fluid
models are left to their native path; only ordinary bakeable model geometry is added.
"""
import argparse
import copy
import hashlib
import json
from pathlib import Path
import zipfile


def legacy_elements(data):
    """Fold right-angle Y rotations into cuboids before the 1.8 JSON parser.

    Modern signs allow -67.5/-90 element angles, where 1.8 only accepts
    -45/-22.5/0/22.5/45. A quarter turn changes the cuboid's bounds, face
    directions and cap UV rotation; the remaining 22.5 rotation is native.
    """
    horizontal = ['north', 'west', 'south', 'east']
    for element in data.get('elements', []):
        rotation = element.get('rotation')
        if not rotation:
            continue
        if 'angle' not in rotation:
            # 26.3 CuboidRotation.EulerXYZRotation uses JOML rotationZYX.
            # Its hanging-sign template's X/Z half turns collapse to one Y turn.
            x, y, z = (rotation.get(axis, 0) for axis in 'xyz')
            if x % 360 == 180 and z % 360 == 180:
                angle = (360 - y) % 360 - 180
            elif x % 360 == 0 and z % 360 == 0:
                angle = (y + 180) % 360 - 180
            else:
                raise ValueError('Unsupported legacy Euler rotation: ' + str(rotation))
            rotation = {'axis': 'y', 'angle': angle, 'origin': rotation['origin']}
            element['rotation'] = rotation
        angle = rotation['angle']
        if abs(angle) < .001:
            rotation['angle'] = 0
            continue
        if angle in (-45, -22.5, 0, 22.5, 45):
            continue
        if rotation['axis'] != 'y' or rotation.get('rescale', False):
            raise ValueError('Unsupported legacy element rotation: ' + str(rotation))
        turns = round(angle / 90)
        remainder = angle - 90 * turns
        if remainder not in (-45, -22.5, 0, 22.5, 45):
            raise ValueError('Unsupported legacy element angle: ' + str(angle))
        ox, _, oz = rotation['origin']

        def rotate(point):
            x, y, z = point
            x, z = x - ox, z - oz
            for _ in range(turns % 4):
                x, z = z, -x
            return [round(x + ox, 6), y, round(z + oz, 6)]

        corners = [rotate(element['from']), rotate(element['to'])]
        element['from'] = [min(v[i] for v in corners) for i in range(3)]
        element['to'] = [max(v[i] for v in corners) for i in range(3)]
        faces = {}
        for direction, face in element['faces'].items():
            def facing(value):
                return horizontal[(horizontal.index(value) + turns) % 4] if value in horizontal else value
            if direction in ('up', 'down'):
                face['rotation'] = (face.get('rotation', 0) + (90 if direction == 'down' else -90) * turns) % 360
            if 'cullface' in face:
                face['cullface'] = facing(face['cullface'])
            faces[facing(direction)] = face
        element['faces'] = faces
        rotation['angle'] = remainder
    return data


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--vanilla', required=True)
    parser.add_argument('--resources', required=True)
    parser.add_argument('--backup', required=True)
    parser.add_argument('--dry-run', action='store_true')
    args = parser.parse_args()
    root, backup = Path(args.resources), Path(args.backup)
    catalog_path = root / 'assets/boop/via/modern-block-visuals.json'
    catalog = json.loads(catalog_path.read_text(encoding='utf-8'))
    previous = copy.deepcopy(catalog)
    source_states = {}
    for row in json.loads((root / 'assets/boop/via/blockstates-26.3.json').read_text(encoding='utf-8')):
        if row:
            source_states.setdefault(row[0], []).append(row[1])
    archive = zipfile.ZipFile(args.vanilla)
    names = set(archive.namelist())
    flattened = {}
    added_models, added_textures, added_states, skipped = {}, {}, {}, []

    def clean(name):
        if name.startswith('minecraft:'):
            name = name[10:]
        if ':' in name or '..' in name.split('/'):
            raise ValueError('Unexpected resource path ' + name)
        return name

    def read_model(name, parents=()):
        name = clean(name)
        if name in flattened:
            return copy.deepcopy(flattened[name])
        if name in parents:
            raise ValueError('Cyclic model parent ' + name)
        path = 'assets/minecraft/models/' + name + '.json'
        if path not in names:
            return None
        own = json.loads(archive.read(path))
        parent = clean(own.pop('parent')) if own.get('parent') else None
        base = {}
        if parent:
            if parent.startswith('builtin/'):
                return None
            base = read_model(parent, parents + (name,))
            if base is None:
                return None
        textures = dict(base.get('textures', {}), **own.get('textures', {}))
        display = dict(base.get('display', {}), **own.get('display', {}))
        base.update(own)
        base['textures'] = textures
        if display:
            base['display'] = display
        flattened[name] = copy.deepcopy(base)
        return base

    def existing_geometry(application):
        if isinstance(application, list):
            return bool(application) and all(existing_geometry(a) for a in application)
        reference = application.get('model', '')
        if not reference.startswith('boop:modern/'):
            return False
        file = root / ('assets/boop/models/block/modern/' + reference[12:] + '.json')
        if not file.is_file():
            return False
        data = json.loads(file.read_text(encoding='utf-8'))
        return bool(data.get('elements'))

    def applications(definition):
        yield from definition.get('variants', {}).values()
        for part in definition.get('multipart', []):
            yield part['apply']

    def matches(condition, properties):
        for key, value in condition.items():
            if key == 'OR':
                if not any(matches(child, properties) for child in value):
                    return False
            elif key == 'AND':
                if not all(matches(child, properties) for child in value):
                    return False
            elif properties.get(key) not in value.split('|'):
                return False
        return True

    def covers(definition, properties):
        for key in definition.get('variants', {}):
            if key in ('normal', '') or matches(dict(pair.split('=', 1) for pair in key.split(',')), properties):
                return True
        return any('when' not in part or matches(part['when'], properties)
                   for part in definition.get('multipart', []))

    def convert_model(reference):
        reference = clean(reference)
        if reference in added_models:
            return 'boop:modern/' + reference.removeprefix('block/')
        data = read_model(reference)
        if not data or not data.get('elements'):
            raise ValueError('No ordinary block geometry: ' + reference)
        data = legacy_elements(data)
        textures = data.get('textures', {})

        def resolve(texture, seen=()):
            if texture.startswith('#'):
                key = texture[1:]
                if key in seen or key not in textures:
                    raise ValueError('Unresolved texture ' + reference + ': ' + texture)
                return resolve(textures[key], seen + (key,))
            texture = clean(texture)
            source = 'assets/minecraft/textures/' + texture + '.png'
            if source not in names:
                raise ValueError('Missing vanilla texture ' + source)
            added_textures[texture] = source
            return 'boop:modern/' + texture

        data['textures'] = {key: resolve(value) for key, value in textures.items()}
        for element in data['elements']:
            for face in element.get('faces', {}).values():
                if face['texture'].startswith('#'):
                    key = face['texture'][1:]
                    if key not in data['textures']:
                        raise ValueError('Missing face texture ' + reference + ': ' + key)
                else:
                    face['texture'] = resolve(face['texture'])
        data.pop('parent', None)
        added_models[reference] = data
        return 'boop:modern/' + reference.removeprefix('block/')

    def convert_application(application):
        if isinstance(application, list):
            return [convert_application(a) for a in application]
        data = copy.deepcopy(application)
        data['model'] = convert_model(data['model'])
        return data

    official = sorted(n for n in names if n.startswith('assets/minecraft/blockstates/') and n.endswith('.json'))
    for name in official:
        kind = Path(name).stem
        old = catalog['blockstates'].get(kind)
        definition = json.loads(archive.read(name))
        if old and all(existing_geometry(a) for a in applications(old)) and all(covers(old, properties) or not covers(definition, properties) for properties in source_states.get(kind, [])):
            continue
        try:
            if 'variants' in definition:
                definition['variants'] = {key or 'normal': convert_application(value)
                                          for key, value in definition['variants'].items()}
            for part in definition.get('multipart', []):
                part['apply'] = convert_application(part['apply'])
                digest = hashlib.sha256(json.dumps(part['apply'], sort_keys=True).encode()).hexdigest()[:20]
                part['baked'] = 'boop:modern_parts/' + digest + '#normal'
            if not list(applications(definition)):
                raise ValueError('No model applications')
            added_states[kind] = definition
        except ValueError as failure:
            skipped.append({'block': kind, 'reason': str(failure)})

    def write(relative, data):
        target = root / relative
        if target.is_file() and not (backup / relative).exists():
            (backup / relative).parent.mkdir(parents=True, exist_ok=True)
            (backup / relative).write_bytes(target.read_bytes())
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(data if isinstance(data, bytes) else json.dumps(data, ensure_ascii=False, separators=(',', ':')).encode('utf-8'))

    if not args.dry_run:
        for name, model in added_models.items():
            short = name.removeprefix('block/')
            write('assets/boop/models/modern/' + name + '.json', model)
            write('assets/boop/models/block/modern/' + short + '.json', model)
        for name, source in added_textures.items():
            write('assets/boop/textures/modern/' + name + '.png', archive.read(source))
            if source + '.mcmeta' in names:
                write('assets/boop/textures/modern/' + name + '.png.mcmeta', archive.read(source + '.mcmeta'))
        for name, definition in added_states.items():
            if 'variants' in definition:
                write('assets/boop/blockstates/modern/' + name + '.json', {'variants': definition['variants']})
            for part in definition.get('multipart', []):
                key = part['baked'].split('#')[0].split(':')[1]
                write('assets/boop/blockstates/' + key + '.json', {'variants': {'normal': part['apply']}})
        catalog['blockstates'].update(added_states)
        catalog['textures'] = sorted(set(catalog['textures']) | {'boop:modern/' + t for t in added_textures})
        write('assets/boop/via/modern-block-visuals.json', catalog)
    report = {'sourceVanilla': str(Path(args.vanilla)), 'newBlockDefinitions': len(set(added_states) - set(previous['blockstates'])),
              'repairedBlockDefinitions': len(set(added_states) & set(previous['blockstates'])),
              'addedModels': len(added_models), 'addedTextures': len(added_textures),
              'blocks': sorted(added_states), 'nativeFallbacks': skipped}
    if not args.dry_run:
        write('assets/boop/via/modern-world-fallback-import.json', report)
    print(json.dumps(report, ensure_ascii=False, indent=2))


if __name__ == '__main__':
    main()
