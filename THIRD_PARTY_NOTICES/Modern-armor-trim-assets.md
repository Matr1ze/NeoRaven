# Modern worn armor trim assets

Source: the user's locally installed Minecraft Java 26.3 client JAR at
`%APPDATA%/.minecraft/versions/26.3/26.3.jar`.

`tools/import-modern-armor-trims.py` copies the 36 official 64 x 32 trim masks
(18 patterns, outer armor and leggings), the eight-color base palette, and the
16 material palettes. It then bakes 576 RGBA palette permutations using
Minecraft's RGB lookup and source/palette alpha product. No armor UV coordinates
or hand-painted approximations are substituted. The 16 palettes include all 11
materials and the five darker, same-material overrides, including modern copper.

The generated files use `assets/minecraft/textures/trims/entity/` and can be
overridden by resource packs. Existing base armor textures remain separate.
`Modern-armor-trim-assets.json` records the source archive hash, all input hashes,
and all output hashes, and can be reproduced by rerunning the importer.

The four official inventory trim masks are also palette-swapped into 64 icon
overlays, with 64 generated item model JSONs. The runtime joins only their
untinted decoration quads to the selected armor model, preserving the resource
pack's base armor, leather dye tint indices, camera transforms and enchantment.

These Minecraft assets remain subject to their original ownership and terms;
this source record grants no new license or redistribution rights.
