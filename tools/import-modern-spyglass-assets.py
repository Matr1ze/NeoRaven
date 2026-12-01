"""Import the installed official 26.3 spyglass overlay and sound samples.

Audio objects are checked against the installed launcher index before writing.
The overlay is copied verbatim from the client JAR. Provenance records source
hashes and original sample properties; importing does not grant a new license.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import zipfile

EVENTS = ('item.spyglass.use', 'item.spyglass.stop_using')
SOURCES = ('master', 'music', 'record', 'weather', 'block', 'hostile',
           'neutral', 'player', 'ambient', 'voice')
OVERLAY = 'assets/minecraft/textures/misc/spyglass_scope.png'


def verified_object(root, index, key):
    info = index['objects'].get(key)
    if not info:
        raise SystemExit('Official asset index is missing ' + key)
    path = root / info['hash'][:2] / info['hash']
    data = path.read_bytes()
    if len(data) != info['size'] or hashlib.sha1(data).hexdigest() != info['hash']:
        raise SystemExit('Official asset hash/size mismatch: ' + key)
    return data, info


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--repo', type=Path, default=Path(__file__).resolve().parents[1])
    minecraft = Path(os.environ.get('APPDATA', '')) / '.minecraft'
    parser.add_argument('--client-jar', type=Path, default=minecraft / 'versions/26.3/26.3.jar')
    parser.add_argument('--asset-index', type=Path, default=minecraft / 'assets/indexes/34.json')
    parser.add_argument('--asset-objects', type=Path, default=minecraft / 'assets/objects')
    args = parser.parse_args()
    index_bytes = args.asset_index.read_bytes()
    index = json.loads(index_bytes)
    registry_bytes, registry_info = verified_object(args.asset_objects, index, 'minecraft/sounds.json')
    registry = json.loads(registry_bytes)
    resources = args.repo / 'src/main/resources'
    boop = resources / 'assets/boop'
    catalog_path, sounds_path = boop / 'modern_sound_catalog.json', boop / 'sounds.json'
    catalog = json.loads(catalog_path.read_text(encoding='utf-8'))
    sounds = json.loads(sounds_path.read_text(encoding='utf-8'))
    manifest = {
        'schema': 1,
        'source': {'gameVersion': '26.3', 'assetsIndexId': '34',
                   'assetsIndexSha1': hashlib.sha1(index_bytes).hexdigest(),
                   'soundsJsonSha1': registry_info['hash']},
        'events': [], 'samples': [],
    }
    samples = {}
    for event in EVENTS:
        definition = registry[event]
        converted = []
        for sample in definition['sounds']:
            sample = {'name': sample} if isinstance(sample, str) else dict(sample)
            if sample.pop('type', 'file') != 'file':
                raise SystemExit('Unsupported event-reference sample in ' + event)
            name = sample['name'].removeprefix('minecraft:')
            if not name or name.startswith('/') or '..' in name.split('/') or ':' in name:
                raise SystemExit('Invalid sound sample path: ' + name)
            samples[name] = verified_object(args.asset_objects, index, 'minecraft/sounds/' + name + '.ogg')
            converted.append(dict(sample, name='boop:modern/' + name))
        if not converted:
            raise SystemExit('Official spyglass event has no samples: ' + event)
        manifest['events'].append({'identifier': event, 'definition': definition})
        if event not in catalog:
            catalog.append(event)
        for source in SOURCES:
            key = 'modern.' + source + '.' + event
            expected = {'category': 'player' if source == 'voice' else source, 'sounds': converted}
            if key in sounds and sounds[key] != expected:
                raise SystemExit('Existing definition differs from official spyglass event: ' + key)
            sounds[key] = expected
    with zipfile.ZipFile(args.client_jar) as client:
        overlay = client.read(OVERLAY)
    overlay_path = boop / 'textures/modern/spyglass_scope.png'
    overlay_path.parent.mkdir(parents=True, exist_ok=True)
    overlay_path.write_bytes(overlay)
    manifest['overlay'] = {
        'path': overlay_path.relative_to(resources).as_posix(), 'sourceEntry': OVERLAY,
        'sha256': hashlib.sha256(overlay).hexdigest(), 'bytes': len(overlay),
    }
    for name, (data, info) in sorted(samples.items()):
        path = boop / 'sounds/modern' / (name + '.ogg')
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)
        manifest['samples'].append({'path': path.relative_to(resources).as_posix(),
                                    'asset': 'minecraft/sounds/' + name + '.ogg',
                                    'sha1': info['hash'], 'bytes': info['size']})
    catalog_path.write_text(json.dumps(sorted(catalog), indent=2, ensure_ascii=False) + '\n', encoding='utf-8')
    sounds_path.write_text(json.dumps(sounds, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')
    provenance = boop / 'modern_spyglass_asset_import.json'
    provenance.write_text(json.dumps(manifest, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')
    print('Imported 2 official spyglass events, %d samples, and a %d-byte scope overlay.' % (len(samples), len(overlay)))


if __name__ == '__main__':
    main()
