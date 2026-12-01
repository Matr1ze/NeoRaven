#!/usr/bin/env python3
"""Import the small set of exact 26.3 particle sprites used by the 1.8 bridge.

Usage: python tools/import-modern-particles.py path/to/26.3.jar
The generated catalog records source texture paths and SHA-1 hashes so a later
Minecraft asset update can be checked and re-imported deterministically.
"""

import hashlib
import json
import pathlib
import sys
import zipfile


ROOT = pathlib.Path(__file__).resolve().parents[1]
CATALOG = ROOT / "src/main/resources/assets/boop/via/modern-particle-catalog.json"
TEXTURE_ROOT = ROOT / "src/main/resources/assets/boop/textures/modern/particle"

# Particle registry names do not always match their client particle sprite set.
SPRITESETS = {
    "gust": "gust",
    "small_gust": "small_gust",
    "gust_emitter": "gust",
    "gust_emitter_large": "gust",
    "gust_emitter_small": "small_gust",
    "wind": "gust",
    "sculk_charge": "sculk_charge",
    "sculk_charge_pop": "sculk_charge_pop",
    "shriek": "shriek",
    "sonic_boom": "sonic_boom",
    "trial_spawner_detection": "trial_spawner_detection",
    "trial_spawner_detection_ominous": "trial_spawner_detection_ominous",
    "ominous_spawning": "ominous_spawning",
    "infested": "infested",
    "leaf_litter": "tinted_leaves",
    "scrape": "glow",
    "wax_on": "glow",
    "wax_off": "glow",
    "electric_spark": "glow",
    "glow": "glow",
    "cherry_leaves": "cherry_leaves",
    "pale_oak_leaves": "pale_oak_leaves",
    "red_poplar_leaves": "red_poplar_leaves",
    "orange_poplar_leaves": "orange_poplar_leaves",
    "yellow_poplar_leaves": "yellow_poplar_leaves",
    "tinted_leaves": "tinted_leaves",
    "noxious_gas": "noxious_gas",
    "sulfur_bubbles": "sulfur_bubbles",
    "geyser_base": "geyser_base",
    "geyser_plume": "geyser_plume",
    "geyser_poof": "geyser_poof",
    "sulfur_cube_goo": "sulfur_cube_goo",
    "vault_connection": "vault_connection",
    "trial_omen": "trial_omen",
}


def main() -> None:
    if len(sys.argv) != 2:
        raise SystemExit("usage: python tools/import-modern-particles.py path/to/26.3.jar")
    jar = pathlib.Path(sys.argv[1])
    if not jar.is_file():
        raise SystemExit(f"client jar not found: {jar}")

    imported = {}
    with zipfile.ZipFile(jar) as archive:
        entries = set(archive.namelist())
        for particle, spriteset in SPRITESETS.items():
            definition_path = f"assets/minecraft/particles/{spriteset}.json"
            definition = json.loads(archive.read(definition_path).decode("utf-8"))
            frames = []
            for texture in definition["textures"]:
                texture = texture.removeprefix("minecraft:")
                source_path = f"assets/minecraft/textures/particle/{texture}.png"
                if source_path not in entries:
                    raise SystemExit(f"missing referenced texture: {source_path}")
                data = archive.read(source_path)
                destination = TEXTURE_ROOT / f"{texture}.png"
                destination.parent.mkdir(parents=True, exist_ok=True)
                destination.write_bytes(data)
                frames.append(texture)
                imported[texture] = {
                    "source": source_path,
                    "sha1": hashlib.sha1(data).hexdigest(),
                    "bytes": len(data),
                }
            imported.setdefault("_particles", {})[particle] = frames

    catalog = {
        "sourceVersion": "26.3",
        "textures": {k: v for k, v in imported.items() if k != "_particles"},
        "particles": imported["_particles"],
    }
    CATALOG.parent.mkdir(parents=True, exist_ok=True)
    CATALOG.write_text(json.dumps(catalog, indent=2) + "\n", encoding="utf-8")
    print(f"Imported {len(catalog['particles'])} particle kinds and {len(catalog['textures'])} exact 26.3 sprites")


if __name__ == "__main__":
    main()
