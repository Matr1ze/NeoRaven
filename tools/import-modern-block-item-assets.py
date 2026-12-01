#!/usr/bin/env python3
"""Bake official modern BlockItem definitions for the native 1.8 item pipeline.

Uses actual full Via wire identity evidence, never display-name inference. The
old 320-item catalog and user/native textures are deliberately separate inputs.
Only this converter's own modern_block_items output namespace is written.
"""
from __future__ import annotations

import argparse
from collections import defaultdict
import copy
import hashlib
import json
from pathlib import Path
import re
import zipfile


PREFIX = 'modern_block_items/'


def source_path(name):
    name = name.removeprefix('minecraft:')
    if ':' in name or not re.fullmatch(r'[a-z0-9_./-]+', name) or '..' in name.split('/'):
        raise ValueError('Unsafe source resource: ' + name)
    return name


def native_display(display):
    """Retain every native context, translating modern right-hand key names."""
    result = {}
    for key in ('gui', 'ground', 'head', 'fixed', 'firstperson', 'thirdperson'):
        value = display.get(key, display.get(key + '_righthand'))
        if value is not None:
            result[key] = copy.deepcopy(value)
    return result


def disambiguate_identities(items):
    """Include an actual surviving legacy data marker when ID alone aliases.

    Via 1.12 preserves bed colours in its numeric |data tag, while its |id
    tag is 355 for every colour and the final 1.8 proxy damage is zero.
    Infer this requirement from duplicate identities and actual wire evidence,
    never a block name, translation, or a guessed source colour table.
    """
    groups = defaultdict(list)
    for row in items:
        key = (row['sourceKey'], row['sourceId'], row['proxyId'], row['proxyData'] if row['matchData'] else None)
        groups[key].append(row)
    for rows in groups.values():
        if len(rows) < 2:
            continue
        values = set()
        for row in rows:
            key = row['sourceKey'].removesuffix('|id') + '|data'
            match = re.search(r'(?:^|[,{])' + re.escape(key) + r':(-?\d+)(?:[bs])?(?=[,}])', row['wireNbt'])
            if match is None:
                raise ValueError('Ambiguous ID without a surviving numeric data marker: ' + row['name'])
            value = int(match.group(1))
            if value in values:
                raise ValueError('Ambiguous complete ID/data wire identity: ' + row['name'])
            values.add(value)
            row['sourceDataKey'], row['sourceData'] = key, value
            row['markers'][key] = value
    return items


class Importer:
    def __init__(self, vanilla, resources, backup=None):
        self.archive = zipfile.ZipFile(vanilla)
        self.names = set(self.archive.namelist())
        self.resources = Path(resources)
        self.backup = Path(backup) if backup else None
        self.cache = {}
        self.texture_cache = {}
        self.files = {}
        self.stats = {'elements': 0, 'generated': 0, 'special': 0, 'composites': 0}
        self.unsupported_lighting = set()
        states = json.loads((self.resources / 'assets/boop/via/blockstates-26.3.json').read_text())
        self.special = json.loads((self.resources / 'assets/boop/via/modern-special-blocks.json').read_text())
        self.states = {}
        for index, row in enumerate(states):
            if row is not None and self.special['states'][index] >= 0:
                self.states.setdefault(row[0], []).append((index, row[1]))

    def read(self, path):
        return json.loads(self.archive.read('assets/minecraft/' + path).decode('utf-8-sig'))

    def flatten(self, name, chain=()):
        name = source_path(name)
        if name in ('builtin/generated', 'builtin/entity'):
            return {'parent': name, 'textures': {}, 'display': {}}
        if name in chain or len(chain) >= 32:
            raise ValueError('Cyclic model: ' + name)
        if name in self.cache:
            return copy.deepcopy(self.cache[name])
        own = self.read('models/' + name + '.json')
        result = self.flatten(own['parent'], chain + (name,)) if own.get('parent') else {'textures': {}, 'display': {}}
        for key, value in own.items():
            if key in ('textures', 'display'):
                result.setdefault(key, {}).update(copy.deepcopy(value))
            elif key == 'elements':
                result['elements'] = copy.deepcopy(value)
            elif key == 'ambientocclusion':
                result[key] = value
            elif key not in ('parent', 'gui_light', 'texture_size', 'credit'):
                raise ValueError('Unsupported source model field: ' + key + ' in ' + name)
        result.setdefault('_sources', []).append(name)
        self.cache[name] = copy.deepcopy(result)
        return result

    def write(self, relative, data):
        digest = hashlib.sha256(data).hexdigest()
        if self.files.get(relative) == digest:
            return
        target = self.resources / relative
        if target.is_file() and target.read_bytes() != data:
            if self.backup:
                backup = self.backup / relative
                if not backup.exists():
                    backup.parent.mkdir(parents=True, exist_ok=True)
                    backup.write_bytes(target.read_bytes())
            else:
                raise ValueError('Existing generated file differs; supply --backup: ' + str(target))
        if not target.exists() or target.read_bytes() != data:
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(data)
        self.files[relative] = digest

    def texture(self, name):
        name = source_path(name)
        if name in self.texture_cache:
            return self.texture_cache[name]
        relative = 'textures/' + name + '.png'
        payload = self.archive.read('assets/minecraft/' + relative)
        self.write('assets/boop/textures/' + PREFIX + name + '.png', payload)
        meta = 'assets/minecraft/' + relative + '.mcmeta'
        if meta in self.names:
            self.write('assets/boop/textures/' + PREFIX + name + '.png.mcmeta', self.archive.read(meta))
        self.texture_cache[name] = 'boop:' + PREFIX + name
        return self.texture_cache[name]

    def textures(self, model):
        source = model.get('textures', {})
        result = {}
        for key, value in source.items():
            seen = {key}
            while value.startswith('#'):
                alias = value[1:]
                if alias in seen or alias not in source:
                    raise ValueError('Unresolved texture alias: ' + value)
                seen.add(alias)
                value = source[alias]
            result[key] = self.texture(value)
        for element in model.get('elements', []):
            for face in element['faces'].values():
                tex = face['texture']
                if tex.startswith('#'):
                    if tex[1:] not in result:
                        raise ValueError('Missing face texture: ' + tex)
                elif tex in result:
                    # Official 26.3 heavy_core uses the bare "all" slot.
                    # Native 1.8 requires the explicit texture-variable marker.
                    face['texture'] = '#' + tex
                else:
                    key = 'direct_' + str(len(result))
                    result[key] = self.texture(tex)
                    face['texture'] = '#' + key
        model['textures'] = result

    def tint(self, tint):
        kind = tint['type'].removeprefix('minecraft:')
        if kind == 'constant':
            return tint['value'] & 0xFFFFFF
        if kind == 'grass':
            from PIL import Image
            from io import BytesIO
            image = Image.open(BytesIO(self.archive.read('assets/minecraft/textures/colormap/grass.png'))).convert('RGB')
            temp, downfall = tint['temperature'], tint['downfall'] * tint['temperature']
            r, g, b = image.getpixel((int((1.0 - temp) * 255), int((1.0 - downfall) * 255)))
            return (r << 16) | (g << 8) | b
        raise ValueError('Unsupported item tint: ' + kind)

    def special_state(self, name, kind, pose):
        wanted = {'waterlogged': 'false'}
        if kind == 'shulker_box':
            wanted['facing'] = 'up'
        elif kind == 'chest':
            wanted.update(facing='south', type='single')
        elif kind == 'head':
            wanted.update(rotation='8', powered='false')
        elif kind == 'copper_golem_statue':
            wanted.update(facing='north', copper_golem_pose=pose)
        elif kind == 'decorated_pot':
            wanted.update(facing='north', cracked='false')
        candidates = self.states.get(name, [])
        exact = [(index, props) for index, props in candidates if all(props.get(k, v) == v for k, v in wanted.items())]
        if not exact:
            raise ValueError('No exact exported special state for ' + name + ': ' + str(wanted))
        return exact[0][0]

    def compile_node(self, name, node):
        kind = node['type'].removeprefix('minecraft:')
        if kind == 'select':
            if node['property'] != 'minecraft:block_state':
                raise ValueError('Unsupported selector: ' + str(node))
            return self.compile_node(name, node['fallback'])
        if kind == 'model':
            model = self.flatten(node['model'])
            meta = {'sourceModel': node['model']}
            if node.get('tints'):
                meta['tints'] = [self.tint(t) for t in node['tints']]
        elif kind == 'special':
            special = node['model']
            special_kind = special['type'].removeprefix('minecraft:')
            model = self.flatten(node['base'])
            model['parent'] = 'builtin/entity'
            model.pop('elements', None)
            meta = {'sourceModel': node['base'], 'specialState': self.special_state(name, special_kind, special.get('pose', 'standing'))}
            if special_kind == 'copper_golem_statue':
                # Official item-definition transform * inverse(world north).
                # Both renderers call setupAnim(Unit); their root transforms
                # differ. Applying the world mesh unchanged inverts the item.
                meta['specialTransform'] = [1, 0, 0, 0, 0, -1, 0, 1.5, 0, 0, -1, 1, 0, 0, 0, 1]
            self.stats['special'] += 1
        elif kind == 'composite':
            compiled = [self.compile_node(name, part) for part in node['models']]
            model = {'textures': {}, 'elements': [], 'display': copy.deepcopy(compiled[0][0].get('display', {}))}
            for part_index, ((part, partmeta), definition) in enumerate(zip(compiled, node['models'])):
                if part.get('parent') or not part.get('elements'):
                    raise ValueError('Only geometric model composites are supported: ' + name)
                transform = definition.get('transformation', {})
                rotation = transform.get('left_rotation', [0, 0, 0, 1])
                rotate_y_180 = rotation in ([0, 1, 0, 0], [0, -1, 0, 0])
                if (rotation != [0, 0, 0, 1] and not rotate_y_180) or transform.get('right_rotation', [0, 0, 0, 1]) != [0, 0, 0, 1] or transform.get('scale', [1, 1, 1]) != [1, 1, 1]:
                    raise ValueError('Composite requires nontranslation matrix: ' + name)
                offset = [v * 16 for v in transform.get('translation', [0, 0, 0])]
                for key, value in part['textures'].items():
                    model['textures'][str(part_index) + '_' + key] = value
                for element in part['elements']:
                    element = copy.deepcopy(element)
                    if rotate_y_180:
                        original_from, original_to = element['from'], element['to']
                        element['from'] = [-original_to[0], original_from[1], -original_to[2]]
                        element['to'] = [-original_from[0], original_to[1], -original_from[2]]
                        directions = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east', 'up': 'up', 'down': 'down'}
                        element['faces'] = {directions[direction]: face for direction, face in element['faces'].items()}
                        for direction, face in element['faces'].items():
                            assert 'uv' in face, 'Rotated composite must preserve explicit source UVs'
                            if direction in ('up', 'down'):
                                face['rotation'] = (face.get('rotation', 0) + 180) % 360
                            if 'cullface' in face:
                                face['cullface'] = directions[face['cullface']]
                        if 'rotation' in element:
                            rotation_data = element['rotation']
                            rotation_data['origin'] = [-rotation_data['origin'][0], rotation_data['origin'][1], -rotation_data['origin'][2]]
                            if rotation_data['axis'] in ('x', 'z'):
                                rotation_data['angle'] *= -1
                    for key in ('from', 'to'):
                        element[key] = [v + offset[i] for i, v in enumerate(element[key])]
                    if 'rotation' in element:
                        element['rotation']['origin'] = [v + offset[i] for i, v in enumerate(element['rotation']['origin'])]
                    for face in element['faces'].values():
                        face['texture'] = '#' + str(part_index) + '_' + face['texture'][1:]
                    model['elements'].append(element)
            # Native 1.8 validates element coordinates within [-16, 32].
            # Straw-bed frills extend to 35, so encode geometry at half scale
            # around the model centre and compensate every display scale.
            # This preserves the exact final transformed vertices and UVs.
            if any(not -16 <= v <= 32 for element in model['elements'] for key in ('from', 'to') for v in element[key]):
                for element in model['elements']:
                    for key in ('from', 'to'):
                        element[key] = [8 + (v - 8) / 2 for v in element[key]]
                    if 'rotation' in element:
                        element['rotation']['origin'] = [8 + (v - 8) / 2 for v in element['rotation']['origin']]
                for context in ('gui', 'ground', 'head', 'fixed', 'firstperson', 'thirdperson'):
                    display = model['display'].setdefault(context, {})
                    display['scale'] = [v * 2 for v in display.get('scale', [1, 1, 1])]
            self.stats['composites'] += 1
            return model, {'sourceModel': 'official item composite (' + str(len(compiled)) + ' parts)'}
        else:
            raise ValueError('Unsupported item node: ' + kind)
        for element in model.get('elements', []):
            for key in list(element):
                if key == 'shade_direction_override':
                    self.unsupported_lighting.add(name)
                if key not in ('from', 'to', 'rotation', 'shade', 'faces'):
                    del element[key]
        self.textures(model)
        model['display'] = native_display(model.get('display', {}))
        model.pop('_sources', None)
        if model.get('parent') == 'builtin/generated':
            if 'layer0' not in model['textures']:
                raise ValueError('Generated item has no layer0: ' + name)
            self.stats['generated'] += 1
        elif model.get('elements'):
            self.stats['elements'] += 1
        elif model.get('parent') != 'builtin/entity':
            raise ValueError('Model has no complete native visual: ' + name)
        return model, meta

    def emit(self, name, node):
        model, meta = self.compile_node(name.split('__', 1)[0], node)
        self.write('assets/boop/models/item/' + PREFIX + name + '.json', (json.dumps(model, ensure_ascii=False, separators=(',', ':')) + '\n').encode())
        meta['model'] = 'boop:' + PREFIX + name
        return meta


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--vanilla', required=True)
    parser.add_argument('--identities', required=True)
    parser.add_argument('--resources', required=True)
    parser.add_argument('--backup')
    args = parser.parse_args()
    identity = json.loads(Path(args.identities).read_text(encoding='utf-8-sig'))
    identity['items'] = disambiguate_identities(identity['items'])
    importer = Importer(args.vanilla, args.resources, args.backup)
    items = []
    for row in identity['items']:
        name = row['name']
        assert row['markerSurvives'] and row['fullChain26_3Identity']
        assert row['fullChain26_3Id'] == row['fullChain26_3RoundTripId']
        assert row['markers'][row['sourceKey']] == row['sourceId']
        definition = importer.read('items/' + name + '.json')['model']
        record = copy.deepcopy(row)
        record.update(importer.emit(name, definition))
        if definition['type'] == 'minecraft:select':
            prop = definition['block_state_property']
            record['caseModels'] = []
            for index, case in enumerate(definition['cases']):
                values = case['when'] if isinstance(case['when'], list) else [case['when']]
                metadata = importer.emit(name + '__' + prop + '_' + '_'.join(values), case['model'])
                metadata.update(property=prop, values=values)
                record['caseModels'].append(metadata)
        items.append(record)
    catalog = {'schema': 1, 'viaVersion': identity['viaVersion'], 'sourceVersion': '26.3',
               'sourceVanillaSha256': hashlib.sha256(Path(args.vanilla).read_bytes()).hexdigest(),
               'source': 'Official initialized BlockItem registry and item definitions; actual full Via 26.3 to native 1.8 wire identity and roundtrip evidence.',
               'items': items,
               'coverage': {'items': len(items), 'nativeItemsPreserved': len(identity['nativeItems']),
                            'caseModels': sum(len(row.get('caseModels', [])) for row in items), **importer.stats},
               'limitations': ['Static default block-entity item geometry; decorated-pot NBT sherd patterns and block-entity animations are not imported.',
                               'Native 1.8 lighting does not implement modern shade_direction_override: ' + ', '.join(sorted(importer.unsupported_lighting))]}
    importer.write('assets/boop/via/modern-block-items.json', (json.dumps(catalog, ensure_ascii=False, indent=2) + '\n').encode())
    report = {'schema': 1, 'coverage': catalog['coverage'], 'files': importer.files,
              'nativeItemsPreserved': [row['name'] for row in identity['nativeItems']],
              'sourceVanillaSha256': catalog['sourceVanillaSha256'], 'identityFailures': identity['failures']}
    importer.write('assets/boop/via/modern-block-items-import.json', (json.dumps(report, ensure_ascii=False, indent=2) + '\n').encode())
    print(json.dumps(catalog['coverage'], ensure_ascii=False))


if __name__ == '__main__':
    main()
