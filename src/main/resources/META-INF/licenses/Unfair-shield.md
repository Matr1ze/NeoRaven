# Unfair shield rendering port

Shield geometry, texture and hand transforms are adapted from the user's local
Unfair-master source tree at the user's request on 2026-11-26. Sources:
ModernShieldRenderer.java, TileEntityItemStackRenderer.java (ModelShield),
LayerHeldItem.java, models/item/shield.json and
textures/entity/shield_base_nopattern.png. Boop retains its existing Via identity
and offhand state and adapts the rendering hooks to Forge 1.8.9 mixins.
