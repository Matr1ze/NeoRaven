# Modern world fallback asset source record

The supplemental world models and textures imported on 2026-11-27 came from
the user's local `26.3.jar`, under `assets/minecraft/models/block`,
`assets/minecraft/blockstates`, and `assets/minecraft/textures`.

`tools/import-modern-world-fallbacks.py` resolves model inheritance, namespaces
the resources under `boop:modern`, and converts unsupported sign rotations to
equivalent cuboid bounds and UV orientations accepted by the 1.8 model loader.
The import retains existing working geometry and fills missing, empty, or
source-state-incompatible definitions. It does not assign a new license to
the source assets. `assets/boop/via/modern-world-fallback-import.json` records
the imported block definitions and the explicit native-renderer fallbacks.
