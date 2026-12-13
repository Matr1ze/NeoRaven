package xyz.daikirai.via.modern;

import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

/** Worn armor uses a separate renderer from the inventory/held item model selector. */
public final class ViaModernArmorModels {
    private static final String SOURCE_ID = "VB|Protocol1_16To1_15_2|id";
    private static final String OUTER_TEXTURE = "minecraft:textures/models/armor/netherite_layer_1.png";
    private static final String LEGGINGS_TEXTURE = "minecraft:textures/models/armor/netherite_layer_2.png";

    private ViaModernArmorModels() { }

    /**
     * Selects the worn texture after Forge's existing armor hook has run. The source
     * identity and its exact legacy proxy must both match, so ordinary diamond armor remains
     * diamond and an unrelated Via replacement cannot borrow the netherite appearance.
     *
     * @param layer Forge's texture layer (1 for outer armor, 2 for leggings), not an equipment slot
     */
    public static String texturePath(ItemStack stack, int layer, String type, String ordinary) {
        if (stack == null || stack.stackSize <= 0 || type != null) return ordinary;
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null || !tag.hasKey(SOURCE_ID, 3)) return ordinary;
        int sourceId = tag.getInteger(SOURCE_ID);
        Item proxy;
        switch (sourceId) {
            case 642: proxy = Items.diamond_helmet; break;
            case 643: proxy = Items.diamond_chestplate; break;
            case 644: proxy = Items.diamond_leggings; break;
            case 645: proxy = Items.diamond_boots; break;
            default: return ordinary;
        }
        int expectedLayer = sourceId == 644 ? 2 : 1;
        if (stack.getItem() != proxy || layer != expectedLayer) return ordinary;
        // The standard path lets resource packs provide their own matching netherite layers.
        return expectedLayer == 2 ? LEGGINGS_TEXTURE : OUTER_TEXTURE;
    }
}
