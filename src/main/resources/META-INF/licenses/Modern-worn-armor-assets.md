# Modern worn armor asset source record

The two netherite biped armor textures were copied without pixel changes on
2026-11-26 from the local Unfair reference checkout:

`D:\项目\Unfair-master\src\main\resources\assets\minecraft\textures\models\armor`

| Asset | SHA-256 |
| --- | --- |
| `netherite_layer_1.png` | `118ec4ea6f7adf31b962ef92cf851e4d569c37120eacd114e5282647139147d5` |
| `netherite_layer_2.png` | `745964d6b6ba6452eb38506cb6c8ad4147c8ed7f6b49f4569d247e4fd597e93f` |

The modern diamond biped textures were copied byte-for-byte from the local
Minecraft 26.3 client jar at
`C:\Users\Winds\AppData\Roaming\.minecraft\versions\26.3\26.3.jar`:

| Source asset | Bundled asset | SHA-256 |
| --- | --- | --- |
| `assets/minecraft/textures/entity/equipment/humanoid/diamond.png` | `diamond_layer_1.png` | `3831697bd3f65cd10cc7725e338c4456d3cd30e0f1d3c07394010ebaec8d09f0` |
| `assets/minecraft/textures/entity/equipment/humanoid_leggings/diamond.png` | `diamond_layer_2.png` | `a2a435fbf364ed2399de22770fbad2ecd383faebc75df32e20e2826af0ca8c01` |

They retain the standard `minecraft:textures/models/armor/` resource locations,
so a resource pack can override the corresponding netherite layers. The new
render hook changes only the texture argument for confirmed Via netherite armor
proxies and retains the native Forge armor rendering and enchantment passes.

The local Unfair checkout has no root `LICENSE` file. This source record does
not assign a new license to these assets or establish redistribution rights;
the source considerations in `Modern-item-assets.md` also apply.
