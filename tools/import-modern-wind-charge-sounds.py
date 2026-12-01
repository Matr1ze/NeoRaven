"""Import official 26.3 wind-charge samples into Boop's legacy sound pack.

The 26.3 client stores assets in the launcher content-addressed object index,
not in the client JAR. This importer verifies each object against index metadata
before copying and records its originating hashes in a provenance manifest.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path

EVENTS = (
    'entity.wind_charge.throw',
    'entity.wind_charge.wind_burst',
    'entity.breeze.charge',
    'entity.breeze.shoot',
    'entity.breeze.wind_burst',
)
SOURCES = ('master', 'music', 'record', 'weather', 'block', 'hostile', 'neutral', 'player', 'ambient', 'voice')


def sha1(path):
    digest = hashlib.sha1()
    with path.open('rb') as source:
        for chunk in iter(lambda: source.read(1024 * 1024), b''):
            digest.update(chunk)
    return digest.hexdigest()


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--repo', type=Path, default=Path(__file__).resolve().parents[1])
    parser.add_argument('--asset-index', type=Path,
                        default=Path(os.environ.get('APPDATA', '')) / '.minecraft/assets/indexes/34.json')
    parser.add_argument('--asset-objects', type=Path,
                        default=Path(os.environ.get('APPDATA', '')) / '.minecraft/assets/objects')
    parser.add_argument('--index-id', default='34')
    args = parser.parse_args()

    index = json.loads(args.asset_index.read_text(encoding='utf-8'))
    if args.index_id != '34':
        raise SystemExit('Expected the installed Minecraft 26.3 assets index 34')
    registry_entry = index['objects']['minecraft/sounds.json']
    registry_object = args.asset_objects / registry_entry['hash'][:2] / registry_entry['hash']
    if not registry_object.is_file() or sha1(registry_object) != registry_entry['hash']:
        raise SystemExit('26.3 sounds.json object is missing or does not match the asset index')
    registry = json.loads(registry_object.read_text(encoding='utf-8'))

    resources = args.repo / 'src/main/resources/assets/boop'
    catalog_path = resources / 'modern_sound_catalog.json'
    sounds_path = resources / 'sounds.json'
    catalog = json.loads(catalog_path.read_text(encoding='utf-8'))
    sound_definitions = json.loads(sounds_path.read_text(encoding='utf-8'))
    if not isinstance(catalog, list):
        raise SystemExit('Unexpected modern sound catalog format')

    manifest = {
        'schema': 1,
        'source': {'gameVersion': '26.3', 'assetsIndexId': args.index_id,
                   'assetsIndexSha256': hashlib.sha256(args.asset_index.read_bytes()).hexdigest(),
                   'soundsJsonSha1': registry_entry['hash']},
        'events': [],
        'samples': [],
    }
    sample_names = set()
    for event in EVENTS:
        definition = registry.get(event)
        if not definition:
            raise SystemExit('26.3 sound registry is missing ' + event)
        existing = event in catalog
        names = []
        for sample in definition.get('sounds', []):
            name = sample if isinstance(sample, str) else sample.get('name')
            if not name or name.startswith(('http://', 'https://')):
                raise SystemExit('Unexpected external or unnamed sound sample in ' + event)
            name = name.removeprefix('minecraft:')
            if name not in sample_names:
                sample_names.add(name)
            converted = {'name': 'boop:modern/' + name}
            if isinstance(sample, dict):
                # Keep vanilla volume, pitch, weighting and streaming hints. The 1.8
                # JSON reader safely ignores newer hints such as attenuation_distance.
                converted.update({key: value for key, value in sample.items() if key not in ('name', 'type')})
                if sample.get('type', 'file') != 'file':
                    raise SystemExit('Unexpected event-reference sample in ' + event)
            names.append(converted)
            manifest['events'].append({'identifier': event, 'sample': name, 'definition': sample})
        if not names:
            raise SystemExit('26.3 event has no sound samples: ' + event)
        if not existing:
            catalog.append(event)
        for source in SOURCES:
            key = 'modern.' + source + '.' + event
            expected = {
                # 1.8 has no independently selectable voice slider; match the existing
                # catalog convention and route the modern voice source through player.
                'category': 'player' if source == 'voice' else source,
                'sounds': names,
            }
            if key in sound_definitions:
                previous = sound_definitions[key]
                permitted_categories = {source, expected['category']}
                if (previous.get('category') not in permitted_categories
                        or previous.get('sounds') != expected['sounds']):
                    raise SystemExit('Existing sound definition differs from 26.3: ' + key)
            sound_definitions[key] = expected

    for name in sorted(sample_names):
        index_key = 'minecraft/sounds/' + name + '.ogg'
        object_info = index['objects'].get(index_key)
        if object_info is None:
            raise SystemExit('26.3 asset index has no sample ' + index_key)
        source = args.asset_objects / object_info['hash'][:2] / object_info['hash']
        if not source.is_file() or sha1(source) != object_info['hash']:
            raise SystemExit('26.3 sample is missing or has a hash mismatch: ' + index_key)
        destination = resources / 'sounds/modern' / (name + '.ogg')
        destination.parent.mkdir(parents=True, exist_ok=True)
        destination.write_bytes(source.read_bytes())
        manifest['samples'].append({'path': str(destination.relative_to(args.repo / 'src/main/resources')).replace('\\', '/'),
                                    'asset': index_key, 'sha1': object_info['hash'],
                                    'bytes': object_info['size']})

    catalog.sort()
    catalog_path.write_text(json.dumps(catalog, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')
    sounds_path.write_text(json.dumps(sound_definitions, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')
    provenance = resources / 'modern_wind_charge_sound_import.json'
    provenance.write_text(json.dumps(manifest, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')
    print('Imported %d wind-charge events into %d sound categories and %d original samples.' %
          (len(EVENTS), len(SOURCES), len(sample_names)))
    print('Official 26.3 asset registry SHA-1: ' + registry_entry['hash'])


if __name__ == '__main__':
    main()
