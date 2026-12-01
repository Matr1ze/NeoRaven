#!/usr/bin/env python3
"""Bake the vanilla trim palette permutations for the legacy armor renderer.

Reads a user-supplied modern client JAR, never downloads assets. The source
patterns and palettes retain their Minecraft paths; generated permutations use
the same paths modern Minecraft's paletted texture source would produce.
"""

from __future__ import annotations

import argparse
import hashlib
import io
import json
from pathlib import Path
import zipfile

from PIL import Image

PATTERNS = (
    "bolt", "coast", "dune", "eye", "flow", "host", "raiser", "rib", "sentry",
    "shaper", "silence", "snout", "spire", "tide", "vex", "ward", "wayfinder", "wild",
)
PALETTES = (
    "amethyst", "copper", "copper_darker", "diamond", "diamond_darker", "emerald",
    "gold", "gold_darker", "iron", "iron_darker", "lapis", "netherite",
    "netherite_darker", "quartz", "redstone", "resin",
)
LAYERS = ("humanoid", "humanoid_leggings")
PREFIX = "assets/minecraft/textures/"


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def image(data: bytes) -> Image.Image:
    return Image.open(io.BytesIO(data)).convert("RGBA")


def palette_swap(pattern: Image.Image, source: Image.Image, target: Image.Image) -> Image.Image:
    """Match vanilla's RGB lookup, preserving unmapped colors and alpha product."""
    if source.size != target.size:
        raise ValueError("Trim palette sizes do not match")
    source, target, pattern = source.convert("RGBA"), target.convert("RGBA"), pattern.convert("RGBA")
    mapping = {a[:3]: b for a, b in zip(source.get_flattened_data(), target.get_flattened_data()) if a[3] != 0}
    pixels = []
    for r, g, b, a in pattern.get_flattened_data():
        color = mapping.get((r, g, b))
        if a == 0 or color is None:
            pixels.append((r, g, b, a))
        else:
            pixels.append((color[0], color[1], color[2], a * color[3] // 255))
    output = Image.new("RGBA", pattern.size)
    output.putdata(pixels)
    return output


def png(image: Image.Image) -> bytes:
    out = io.BytesIO()
    image.save(out, format="PNG", optimize=True)
    return out.getvalue()


def import_assets(archive: Path, root: Path) -> dict:
    resources = root / "src/main/resources"
    source_hashes: dict[str, str] = {}
    output_hashes: dict[str, str] = {}

    def write(path: str, data: bytes) -> None:
        destination = resources / path
        destination.parent.mkdir(parents=True, exist_ok=True)
        if not destination.is_file() or destination.read_bytes() != data:
            destination.write_bytes(data)
        output_hashes[path] = sha256(data)

    with zipfile.ZipFile(archive) as source:
        def read(path: str) -> bytes:
            data = source.read(path)
            source_hashes[path] = sha256(data)
            return data

        base_path = PREFIX + "palettes/trim_base.png"
        base_data = read(base_path)
        write(base_path, base_data)
        base = image(base_data)
        palettes = {}
        for name in PALETTES:
            path = PREFIX + "palettes/trim/" + name + ".png"
            data = read(path)
            palettes[name] = image(data)
            write(path, data)
        for layer in LAYERS:
            for pattern in PATTERNS:
                path = PREFIX + "trims/entity/" + layer + "/" + pattern + ".png"
                data = read(path)
                write(path, data)
                template = image(data)
                if template.size != (64, 32):
                    raise ValueError("Unsupported armor UV dimensions: " + path)
                for name, palette in palettes.items():
                    write(path[:-4] + "_" + name + ".png", png(palette_swap(template, base, palette)))
        for piece in ("helmet", "chestplate", "leggings", "boots"):
            path = PREFIX + "trims/items/" + piece + "_trim.png"
            data = read(path)
            write(path, data)
            template = image(data)
            if template.size != (16, 16):
                raise ValueError("Unsupported armor item dimensions: " + path)
            for name, palette in palettes.items():
                write(path[:-4] + "_" + name + ".png", png(palette_swap(template, base, palette)))
                model = {"parent": "builtin/generated", "textures": {
                    "layer0": "minecraft:trims/items/" + piece + "_trim_" + name}}
                write("assets/boop/models/item/armor_trim/" + piece + "_" + name + ".json",
                      (json.dumps(model, indent=2) + "\n").encode("utf-8"))

    manifest = {
        "source_archive": str(archive.resolve()),
        "source_archive_sha256": sha256(archive.read_bytes()),
        "description": "Minecraft armor trim assets; palette permutations baked for the 1.8.9 renderer",
        "patterns": list(PATTERNS), "palettes": list(PALETTES), "layers": list(LAYERS),
        "generated_permutations": len(PATTERNS) * len(PALETTES) * len(LAYERS),
        "generated_icon_permutations": 4 * len(PALETTES),
        "source_files": source_hashes, "output_files": output_hashes,
    }
    notices = root / "THIRD_PARTY_NOTICES"
    notices.mkdir(parents=True, exist_ok=True)
    (notices / "Modern-armor-trim-assets.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return manifest


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("client_jar", type=Path)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[1])
    args = parser.parse_args()
    manifest = import_assets(args.client_jar, args.root)
    print("Imported", len(manifest["source_files"]), "vanilla source assets and baked",
          manifest["generated_permutations"], "worn and", manifest["generated_icon_permutations"],
          "icon permutations; total", len(manifest["output_files"]), "files")


if __name__ == "__main__":
    main()
