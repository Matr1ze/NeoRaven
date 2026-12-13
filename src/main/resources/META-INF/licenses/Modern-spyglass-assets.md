# Spyglass asset source records

The spyglass overlay and audio samples were imported from the user's installed
Minecraft Java Edition 26.3 client and launcher asset index 34 on 2026-12-01.
These are original Mojang/Microsoft game assets. This record does not assign
them a new license or claim that Boop's own license covers them.

The reproducible importer is `tools/import-modern-spyglass-assets.py`. It copies
`assets/minecraft/textures/misc/spyglass_scope.png` from the installed client JAR
to `assets/boop/textures/modern/spyglass_scope.png` without modifying its pixels.
It verifies launcher audio objects by SHA-1 and size before copying them, and
preserves the official event's sample volume, pitch, and weighting properties.

`assets/boop/modern_spyglass_asset_import.json` records the original index hash,
sound-registry hash, individual sound hashes, and overlay hash. The imported
events are `item.spyglass.use` and `item.spyglass.stop_using`.
