from __future__ import annotations

import argparse
import json
import zipfile
from pathlib import Path

EXPECTED = {
    "aqua_affinity": 1,
    "bane_of_arthropods": 5,
    "binding_curse": 1,
    "blast_protection": 4,
    "breach": 4,
    "channeling": 1,
    "density": 5,
    "depth_strider": 3,
    "efficiency": 5,
    "feather_falling": 4,
    "fire_aspect": 2,
    "fire_protection": 4,
    "flame": 1,
    "fortune": 3,
    "frost_walker": 2,
    "impaling": 5,
    "infinity": 1,
    "knockback": 2,
    "looting": 3,
    "loyalty": 3,
    "luck_of_the_sea": 3,
    "lunge": 3,
    "lure": 3,
    "mending": 1,
    "multishot": 1,
    "piercing": 4,
    "power": 5,
    "projectile_protection": 4,
    "protection": 4,
    "punch": 2,
    "quick_charge": 3,
    "respiration": 3,
    "riptide": 3,
    "sharpness": 5,
    "silk_touch": 1,
    "smite": 5,
    "soul_speed": 3,
    "sweeping_edge": 3,
    "swift_sneak": 3,
    "thorns": 3,
    "unbreaking": 3,
    "vanishing_curse": 1,
    "wind_burst": 3,
}


def fail(message: str) -> None:
    raise SystemExit(f"FAIL: {message}")


def main() -> None:
    parser = argparse.ArgumentParser(description="Verify the complete Minecraft 26.3 enchantment catalog.")
    parser.add_argument("--repo", type=Path, default=Path(__file__).resolve().parents[1])
    parser.add_argument("--jar", type=Path, required=True, help="Official 26.3 client jar")
    args = parser.parse_args()

    resource = args.repo / "src/main/resources/assets/boop/via/modern-enchantments-26.3.json"
    if not resource.is_file():
        fail(f"missing catalog resource: {resource}")
    catalog = json.loads(resource.read_text(encoding="utf-8"))
    if catalog.get("schema") != 1 or catalog.get("minecraftVersion") != "26.3":
        fail("catalog schema/version is not 26.3")
    declared = {row["key"].removeprefix("minecraft:"): row["maxLevel"] for row in catalog["entries"]}
    if declared != EXPECTED:
        fail(f"catalog differs from expected 26.3 set ({len(declared)} entries)")

    actual = {}
    with zipfile.ZipFile(args.jar) as archive:
        prefix = "data/minecraft/enchantment/"
        for name in archive.namelist():
            if not (name.startswith(prefix) and name.endswith(".json")):
                continue
            key = name[len(prefix):-5]
            data = json.loads(archive.read(name))
            actual[key] = data.get("max_level")
    if actual != EXPECTED:
        missing = sorted(set(EXPECTED) - set(actual))
        extra = sorted(set(actual) - set(EXPECTED))
        fail(f"official 26.3 jar mismatch; missing={missing}, extra={extra}")

    source = (args.repo / "src/main/java/xyz/daikirai/via/modern/ViaClient.java").read_text(encoding="utf-8")
    if "add-custom-enchants-into-lore: true\\n" not in source:
        fail("new ViaBackwards config does not explicitly preserve custom enchantment Lore")
    models = (args.repo / "src/main/java/xyz/daikirai/via/modern/ViaModernItemModels.java").read_text(encoding="utf-8")
    if 'key.endsWith("|Enchantments")' not in models:
        fail("modern item path does not read ViaBackwards enchantment backup data")
    if "minecraft:quick_charge" not in models:
        fail("modern enchantment backup reader lost Quick Charge handling")

    print("PASS modern 26.3 enchantments: 43 keys, including Lunge; ViaBackwards custom Lore/glint path enabled")


if __name__ == "__main__":
    main()
