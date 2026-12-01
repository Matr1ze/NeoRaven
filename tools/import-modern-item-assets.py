#!/usr/bin/env python3
"""Import a dependency-checked, namespaced subset of modern item assets.

This is a local resource converter, not a copy of a reference client's Java
implementation.  The catalog's source/proxy identity evidence is preserved;
only records with a complete supported visual enter the runtime catalog.
Existing assets are never overwritten.  Run with --dry-run to inspect a plan.
"""

from __future__ import annotations

import argparse
import copy
import hashlib
import json
from pathlib import Path
import re
import sys
import zipfile


class Excluded(ValueError):
    """The source visual cannot be imported without extra renderer support."""


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def resource_path(value: str) -> str:
    if not isinstance(value, str):
        raise Excluded("resource identifier is not a string")
    namespace, sep, path = value.partition(":")
    if sep:
        if namespace != "minecraft":
            raise Excluded("unsupported source namespace: " + namespace)
    else:
        path = namespace
    if (not re.fullmatch(r"[a-z0-9_./-]+", path)
            or any(part in ("", ".", "..") for part in path.split("/"))):
        raise Excluded("invalid resource path: " + value)
    return path


class Importer:
    def __init__(self, reference: Path, output: Path, vanilla: zipfile.ZipFile,
                 dry_run: bool, edmoonlight: zipfile.ZipFile | None = None):
        self.reference = reference.resolve()
        self.output = output.resolve()
        self.vanilla = vanilla
        self.vanilla_names = set(vanilla.namelist())
        self.dry_run = dry_run
        self.edmoonlight = edmoonlight
        self.edmoonlight_names = set(edmoonlight.namelist()) if edmoonlight else set()
        self.files: dict[str, dict] = {}
        self.cache: dict[str, dict] = {}
        self.model_results: dict[str, dict] = {}

    def read_source(self, relative: str) -> tuple[bytes, str]:
        archive_path = "assets/minecraft/" + relative
        if (self.edmoonlight and archive_path in self.edmoonlight_names
                and relative.startswith(("models/item/modern/", "textures/items/modern/"))):
            return (self.edmoonlight.read(archive_path),
                    str(self.edmoonlight.filename) + "!/" + archive_path)
        path = self.reference / relative
        if path.is_file():
            return path.read_bytes(), str(path)
        if archive_path in self.vanilla_names:
            return self.vanilla.read(archive_path), str(self.vanilla.filename) + "!/" + archive_path
        raise Excluded("missing dependency: " + relative)

    def flatten(self, model: str, chain: tuple[str, ...] = ()) -> dict:
        model = resource_path(model)
        if model.startswith("block/"):
            raise Excluded("block parent requires block renderer support: " + model)
        if model == "builtin/entity":
            raise Excluded("builtin/entity requires a dedicated renderer")
        if model in ("builtin/generated", "item/generated"):
            return {"parent": "builtin/generated", "textures": {}, "display": {}}
        if model in ("item/handheld", "item/handheld_rod"):
            # Modern generated-item marker parents have no counterpart in 1.8;
            # the actual native 1.8 hand transforms are supplied below.
            return {"parent": "builtin/generated", "textures": {}, "display": {}}
        if model in chain or len(chain) >= 32:
            raise Excluded("cyclic or overly deep model parent chain: " + model)
        if model in self.cache:
            return copy.deepcopy(self.cache[model])
        raw, source = self.read_source("models/" + model + ".json")
        try:
            own = json.loads(raw.decode("utf-8-sig"))
        except (ValueError, UnicodeError) as exc:
            raise Excluded("invalid model JSON: " + source) from exc
        if not isinstance(own, dict):
            raise Excluded("model JSON is not an object: " + source)
        if "loader" in own or own.get("overrides"):
            raise Excluded("custom loader or predicate overrides require explicit handling")
        if "parent" in own:
            result = self.flatten(own["parent"], chain + (model,))
        else:
            result = {"textures": {}, "display": {}}
        for key, value in own.items():
            if key == "parent":
                continue
            if key in ("textures", "display"):
                if not isinstance(value, dict):
                    raise Excluded("invalid " + key + " object in " + source)
                result.setdefault(key, {}).update(copy.deepcopy(value))
            elif key == "elements":
                result[key] = copy.deepcopy(value)
            elif key not in ("credit", "gui_light", "texture_size", "render_type", "ambientocclusion"):
                # Reject extensions instead of silently dropping renderer data.
                raise Excluded("unsupported model property: " + key)
        result.setdefault("_sources", []).append(source)
        self.cache[model] = copy.deepcopy(result)
        return result

    def vanilla_display(self, name: str) -> tuple[dict, str]:
        base = name.rsplit("/", 1)[-1]
        candidates = [base]
        suffix = next((s for s in ("sword", "pickaxe", "axe", "shovel", "hoe",
                                  "helmet", "chestplate", "leggings", "boots")
                       if base.endswith("_" + s)), None)
        if suffix:
            candidates.insert(0, "diamond_" + suffix)
        if base in ("mace", "trident") or base.endswith("_spear") or base.endswith("_spear_in_hand"):
            candidates.insert(0, "diamond_sword")
        if base.startswith("crossbow"):
            candidates.insert(0, "bow")
        if base.startswith("music_disc_"):
            candidates.insert(0, "record_13")
        if base.endswith("_boat"):
            candidates.insert(0, "boat")
        if base.endswith("_bucket"):
            candidates.insert(0, "bucket")
        candidates.append("apple")
        for candidate in candidates:
            entry = "assets/minecraft/models/item/" + candidate + ".json"
            if entry not in self.vanilla_names:
                continue
            native = json.loads(self.vanilla.read(entry).decode("utf-8-sig"))
            display = native.get("display", {})
            if isinstance(display, dict):
                return copy.deepcopy(display), candidate
        raise Excluded("vanilla jar has no native 1.8 item display references")

    def texture_plan(self, textures: dict) -> tuple[dict, list[tuple[str, bytes, str]]]:
        resolved = {}
        assets = []
        for key, original in textures.items():
            value = original
            seen = {key}
            while isinstance(value, str) and value.startswith("#"):
                variable = value[1:]
                if variable in seen or variable not in textures:
                    raise Excluded("unresolved or cyclic texture alias: " + str(original))
                seen.add(variable)
                value = textures[variable]
            path = resource_path(value)
            data, source = self.read_source("textures/" + path + ".png")
            if not data.startswith(b"\x89PNG\r\n\x1a\n"):
                raise Excluded("texture is not a PNG: " + source)
            # The common items/ prefix becomes boop:modern/<name>; retain
            # other directory prefixes to prevent block/item name collisions.
            short_path = path.split("/", 1)[1] if path.startswith(("items/", "item/")) else path
            if short_path.startswith("modern/"):
                short_path = short_path[7:]
            target = "textures/modern/" + short_path + ".png"
            resolved[key] = "boop:modern/" + short_path
            assets.append((target, data, source))
            metadata = self.reference / ("textures/" + path + ".png.mcmeta")
            if metadata.is_file():
                meta_data = metadata.read_bytes()
                try:
                    json.loads(meta_data.decode("utf-8-sig"))
                except (ValueError, UnicodeError) as exc:
                    raise Excluded("invalid texture animation metadata: " + str(metadata)) from exc
                assets.append((target + ".mcmeta", meta_data, str(metadata)))
        return resolved, assets

    def prepare(self, name: str) -> dict:
        name = resource_path(name)
        if name.startswith("item/"):
            name = name[5:]
        if name == "netherite_sword":
            raise Excluded("existing dedicated support preserves minecraft:netherite_sword")
        if re.search(r"_trim(?:_|$)", name):
            raise Excluded("armor trim variants need missing atlas textures and renderer support")
        if name == "spawn_egg" or name.endswith("_spawn_egg"):
            raise Excluded("spawn egg template needs per-species tint support")
        special_name = "crossbow_standby" if name == "crossbow" else name
        special_path = "assets/minecraft/models/item/modern/" + special_name + ".json"
        source_model = ("item/modern/" + special_name
                        if special_path in self.edmoonlight_names else "item/" + name)
        model = self.flatten(source_model)
        source_models = model.pop("_sources", [])
        if model.get("parent") != "builtin/generated" and not model.get("elements"):
            raise Excluded("model is neither generated nor self-contained geometry")
        textures, assets = self.texture_plan(model.get("textures", {}))
        if model.get("parent") == "builtin/generated" and "layer0" not in textures:
            raise Excluded("generated model has no layer0 texture")
        model["textures"] = textures
        display, display_source = self.vanilla_display(name)
        own_display = model.get("display", {})
        for key in ("firstperson", "thirdperson", "gui", "ground", "fixed", "head"):
            value = own_display.get(key, own_display.get(key + "_righthand"))
            if value is not None:
                display[key] = value
        if (re.search(r"_(sword|pickaxe|axe|shovel|hoe)$", name)
                or name.startswith("crossbow")
                or name in ("trident", "mace") or "_spear" in name):
            # Native 1.8 tools use a different hand coordinate convention.
            # Merely renaming modern _righthand keys would misplace them.
            native, _ = self.vanilla_display(name)
            for key in ("firstperson", "thirdperson"):
                if key in native:
                    display[key] = native[key]
        model["display"] = display
        model_path = "models/item/modern/" + name + ".json"
        payload = (json.dumps(model, ensure_ascii=False, indent=2) + "\n").encode("utf-8")
        # Validate every intended write before writing any part of this model.
        for relative, data, source in assets:
            target = self.output / relative
            if target.exists() and target.read_bytes() != data:
                raise Excluded("existing texture differs; preserved unchanged: " + str(target))
        return {"name": name, "model": "boop:modern/" + name,
                "modelPath": model_path, "payload": payload, "assets": assets,
                "sources": source_models, "displayReference": display_source}

    def record_file(self, relative: str, data: bytes, source: str) -> None:
        if relative in self.files:
            if self.files[relative]["sourceSha256"] != sha256(data):
                raise Excluded("conflicting resources share an output path: " + relative)
            return
        target = self.output / relative
        existed = target.exists()
        actual = target.read_bytes() if existed else data
        if not existed and not self.dry_run:
            target.parent.mkdir(parents=True, exist_ok=True)
            # Never replace a file supplied by the user or an earlier import.
            with target.open("xb") as stream:
                stream.write(data)
        self.files[relative] = {"path": str(target), "resourcePath": relative,
                                "sha256": sha256(actual), "source": source,
                                "sourceSha256": sha256(data),
                                "action": "preserved" if existed else ("planned" if self.dry_run else "created")}

    def import_name(self, name: str) -> dict:
        if name in self.model_results:
            return self.model_results[name]
        try:
            plan = self.prepare(name)
            target = self.output / plan["modelPath"]
            if target.exists():
                # A previous namespaced model is authoritative. Validate its
                # syntax and leave it and its dependencies completely alone.
                existing = json.loads(target.read_text(encoding="utf-8-sig"))
                if not isinstance(existing, dict):
                    raise Excluded("existing destination model is not an object")
                for relative, data, source in plan["assets"]:
                    dependency = self.output / relative
                    if not dependency.exists():
                        raise Excluded("existing destination model dependency is missing: " + str(dependency))
                    self.record_file(relative, data, source)
                self.record_file(plan["modelPath"], plan["payload"], "generated from " + "; ".join(plan["sources"]))
                action = "preserved"
            else:
                for relative, data, source in plan["assets"]:
                    self.record_file(relative, data, source)
                self.record_file(plan["modelPath"], plan["payload"], "generated from " + "; ".join(plan["sources"]))
                action = "planned" if self.dry_run else "created"
            result = {"name": plan["name"], "model": plan["model"], "action": action,
                      "sourceModels": plan["sources"], "displayReference": plan["displayReference"]}
        except (Excluded, ValueError, UnicodeError) as exc:
            result = {"name": name, "reason": str(exc), "action": "excluded"}
        self.model_results[name] = result
        return result


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--catalog", type=Path, required=True)
    parser.add_argument("--output-catalog", type=Path, required=True)
    parser.add_argument("--reference", type=Path, required=True,
                        help="Reference assets/minecraft directory")
    parser.add_argument("--output-assets", type=Path, required=True,
                        help="Destination assets/boop directory")
    parser.add_argument("--vanilla-jar", type=Path, required=True)
    parser.add_argument("--report", type=Path, required=True)
    parser.add_argument("--edmoonlight-jar", type=Path,
                        help="Optional resource-only fallback for 1.8-adapted shield, mace, trident, spears and crossbow")
    parser.add_argument("--dry-run", action="store_true")
    args = parser.parse_args()
    catalog = json.loads(args.catalog.read_text(encoding="utf-8-sig"))
    records = catalog if isinstance(catalog, list) else catalog.get("items", catalog.get("entries"))
    if not isinstance(records, list) or not all(isinstance(x, dict) for x in records):
        parser.error("catalog must be an array, or an object containing an items/entries array")
    if args.output_catalog.resolve() == args.catalog.resolve():
        parser.error("--output-catalog must not overwrite the evidence catalog")
    identities = set()
    for record in records:
        if "sourceKey" in record and "sourceId" in record:
            identity = (record["sourceKey"], record["sourceId"])
            if identity in identities:
                parser.error("duplicate sourceKey/sourceId identity: " + repr(identity))
            identities.add(identity)
    output_records = []
    with zipfile.ZipFile(args.vanilla_jar) as vanilla:
        edmoonlight = zipfile.ZipFile(args.edmoonlight_jar) if args.edmoonlight_jar else None
        importer = Importer(args.reference, args.output_assets, vanilla, args.dry_run, edmoonlight)
        for record in records:
            name = record.get("name", record.get("identifier", record.get("itemName")))
            if not name:
                parser.error("each catalog record needs name, identifier, or itemName")
            result = importer.import_name(name)
            if result["action"] != "excluded":
                output_record = copy.deepcopy(record)
                output_record["model"] = result["model"]
                output_records.append(output_record)
        # Related visuals are baked alongside their base, ready for later
        # charge/use-state selection without manufacturing runtime identities.
        accepted = {x["name"] for x in importer.model_results.values() if x["action"] != "excluded"}
        if "crossbow" in accepted:
            for variant in ("standby", "pulling_0", "pulling_1", "pulling_2", "arrow", "firework"):
                importer.import_name("crossbow_" + variant)
        for name in sorted(accepted):
            if name.endswith("_spear"):
                importer.import_name(name + "_in_hand")
        output_catalog = copy.deepcopy(catalog)
        if isinstance(output_catalog, list):
            output_catalog = output_records
        else:
            output_catalog["items" if "items" in output_catalog else "entries"] = output_records
        report = {"schema": 1, "dryRun": args.dry_run,
                  "reference": str(args.reference.resolve()),
                  "outputAssets": str(args.output_assets.resolve()),
                  "vanillaJar": str(args.vanilla_jar.resolve()),
                  "edmoonlightJar": str(args.edmoonlight_jar.resolve()) if args.edmoonlight_jar else None,
                  "inputCatalogEntries": len(records), "runtimeCatalogEntries": len(output_records),
                  "sourceOrderPreserved": True, "duplicateSourceIdentities": 0,
                  "importedNames": sum(x["action"] != "excluded" for x in importer.model_results.values()),
                  "excludedNames": sum(x["action"] == "excluded" for x in importer.model_results.values()),
                  "models": list(importer.model_results.values()),
                  "files": list(importer.files.values()),
                  "provenanceNote": "Local reference resource conversion only; no reference Java code copied. "
                                    "Unfair local checkout has no root LICENSE file. Minecraft-like assets "
                                    "and client-specific files may have different original rightsholders. "
                                    "Preserve this provenance report; local conversion is not a blanket redistribution grant."}
        if edmoonlight:
            report["provenanceNote"] += (" EdMoonlight.jar root LICENSE contains GNU GPLv3; "
                                         "its META-INF Apache texts also cover bundled dependencies. "
                                         "This script imports JSON/PNG resources, never reference client bytecode or Java code.")
            edmoonlight.close()
    args.report.parent.mkdir(parents=True, exist_ok=True)
    args.report.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    if not args.dry_run:
        args.output_catalog.parent.mkdir(parents=True, exist_ok=True)
        args.output_catalog.write_text(json.dumps(output_catalog, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(json.dumps({key: report[key] for key in ("dryRun", "inputCatalogEntries", "runtimeCatalogEntries", "importedNames", "excludedNames")}, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except (OSError, zipfile.BadZipFile) as exc:
        print("Import failed: " + str(exc), file=sys.stderr)
        raise SystemExit(1)
