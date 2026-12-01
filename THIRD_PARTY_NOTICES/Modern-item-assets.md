# Modern item asset source records

This record describes the local modern-item visual import performed on
2026-11-26. It records source artifacts and conversion work; it does not assign
a new license to Boop or establish that all files within a source artifact share
the same upstream copyright or license.

## Local sources

- Unfair reference resource tree:
  `D:\项目\Unfair-master\src\main\resources\assets\minecraft`.
  The inspected checkout contains 1,724 item-model JSON files and 853 PNG files
  directly under `textures/items`. No root `LICENSE` file was found in this local
  checkout. Its `README.md` thanks multiple other projects and resource sources;
  that acknowledgement is not treated here as a complete per-file license.
- EdMoonlight reference archive:
  `C:\Users\Winds\Downloads\EdMoonlight.jar`.
  Its `assets/minecraft/models/item/modern` directory supplies the 1.8-adapted
  shield, mace, trident, seven spear materials, and six crossbow states. These
  JSON/PNG resources are used in preference to renderer-dependent counterparts.
  The original archive-root `LICENSE` text is preserved verbatim in
  `EdMoonlight-resource-source-LICENSE-GPL-3.0.txt` alongside this notice. That
  file contains GNU General Public License version 3. The archive also includes
  Apache license text under `META-INF`; that bundled text is not assumed to
  supersede the archive-root license or cover every resource.
- Native 1.8 item display transforms are read from the existing Minecraft
  dependency at
  `D:\项目\Boop-main\work\dynamicspot-validation\dependencies\minecraft.jar`.

## Conversion and boundaries

The importer is `tools/import-modern-item-assets.py`. It reads a separately
verified Via source-identity/proxy-identity catalog, follows supported item-model
parents, resolves texture aliases, verifies PNG dependencies, flattens models,
and writes resources into the independent `boop:modern/` namespace. Native 1.8
hand transforms are retained for tools and the crossbow. The import does not
copy reference-client Java code, classes, or protocol implementations.

The batch contains 320 runtime identity records and 333 model resources,
including related crossbow and spear variants. The existing dedicated
`minecraft:netherite_sword` resource and selector remain authoritative. Block
parents, missing dependencies, renderer-only items, armor-trim variants, and
spawn-egg tint templates were excluded with reasons. Existing destination
resources are preserved by the importer.

The local batch report
`C:\Users\Winds\Documents\ChatGPT\Boop开发\modern-items-batch-20261126\import-report.json`
records each copied file's source path, destination, SHA-256 digest, conversion
action, and all excluded item names. The full evidence catalog remains separate
from the filtered runtime catalog at
`src/main/resources/assets/boop/via/modern-items.json`.

The source records and attached license text should be retained with any
subsequent review of resource provenance. This local conversion record is not
a blanket permission to redistribute every reference asset.
