# Modern worn armor asset source record

The two netherite biped armor textures were copied without pixel changes on
2026-11-26 from the local Unfair reference checkout:

`D:\项目\Unfair-master\src\main\resources\assets\minecraft\textures\models\armor`

| Asset | SHA-256 |
| --- | --- |
| `netherite_layer_1.png` | `118ec4ea6f7adf31b962ef92cf851e4d569c37120eacd114e5282647139147d5` |
| `netherite_layer_2.png` | `745964d6b6ba6452eb38506cb6c8ad4147c8ed7f6b49f4569d247e4fd597e93f` |

They retain the standard `minecraft:textures/models/armor/` resource locations,
so a resource pack can override the corresponding netherite layers. The new
render hook changes only the texture argument for confirmed Via netherite armor
proxies and retains the native Forge armor rendering and enchantment passes.

The local Unfair checkout has no root `LICENSE` file. This source record does
not assign a new license to these assets or establish redistribution rights;
the source considerations in `Modern-item-assets.md` also apply.

## Modern diamond armor compatibility assets (2026-11-28)

The diamond worn-armor layers and four diamond armor item icons were copied
without pixel changes from the locally installed Minecraft 26.3 client JAR:

`C:\Users\Winds\AppData\Roaming\.minecraft\versions\26.3\26.3.jar`

The two worn textures retain their 64 x 32 biped UV layout. Only the resource
paths are adapted so Minecraft 1.8.9's existing armor renderer and item models
can read them. Resource packs can override these native Minecraft locations.

| Source path inside the 26.3 JAR | Destination below `assets/minecraft/textures/` | SHA-256 |
| --- | --- | --- |
| `assets/minecraft/textures/entity/equipment/humanoid/diamond.png` | `models/armor/diamond_layer_1.png` | `3831697bd3f65cd10cc7725e338c4456d3cd30e0f1d3c07394010ebaec8d09f0` |
| `assets/minecraft/textures/entity/equipment/humanoid_leggings/diamond.png` | `models/armor/diamond_layer_2.png` | `a2a435fbf364ed2399de22770fbad2ecd383faebc75df32e20e2826af0ca8c01` |
| `assets/minecraft/textures/item/diamond_helmet.png` | `items/diamond_helmet.png` | `d95286bd20f5f444dd98d0e13cd8f5e89d6af458819537e3ff408d64153c5f0a` |
| `assets/minecraft/textures/item/diamond_chestplate.png` | `items/diamond_chestplate.png` | `930e7f139508543a66fa9335de1dcf1df910b27a325799f2a420fb0d1cc28359` |
| `assets/minecraft/textures/item/diamond_leggings.png` | `items/diamond_leggings.png` | `08ba1f85219d7fa96dca3cc7024ec5edea25d484d5874e712a6faa4fe15eb757` |
| `assets/minecraft/textures/item/diamond_boots.png` | `items/diamond_boots.png` | `8714f58c2a03425c38118646f6ecaf7a97a1b3b4b72d4ac8171f09249e6dd465` |

The existing `netherite_layer_1.png` and `netherite_layer_2.png` were also
verified byte-for-byte against the same 26.3 JAR's
`assets/minecraft/textures/entity/equipment/humanoid/netherite.png` and
`assets/minecraft/textures/entity/equipment/humanoid_leggings/netherite.png`
respectively. Their SHA-256 values are unchanged from the original record
above, so no netherite pixel or UV rewrite was necessary.

These Minecraft assets remain subject to their original ownership and terms;
this source record does not assign them a new license or redistribution rights.
