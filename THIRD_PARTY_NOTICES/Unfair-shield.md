# Unfair shield rendering port

The shield model geometry, 64x64 `shield_base_nopattern.png` texture, GUI display
transform and hand-specific transforms were adapted from the user's local
`Unfair-master` source tree on 2026-11-26 at the user's request.

Source files:

- `src/main/java/net/minecraft/client/renderer/entity/ModernShieldRenderer.java`
- `src/main/java/net/minecraft/client/renderer/tileentity/TileEntityItemStackRenderer.java`
- `src/main/java/net/minecraft/client/renderer/entity/layers/LayerHeldItem.java`
- `src/main/resources/assets/minecraft/models/item/shield.json`
- `src/main/resources/assets/minecraft/textures/entity/shield_base_nopattern.png`

Boop adapts these renderers to Forge 1.8.9 mixins and its existing server-confirmed
Via source identity and offhand state. It does not infer shield identity from item
names or change translated item stacks for rendering.
