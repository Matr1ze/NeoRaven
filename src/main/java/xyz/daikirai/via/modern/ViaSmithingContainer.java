package xyz.daikirai.via.modern;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraft.item.ItemHoe;

/** Exact modern slot order; recipes and the result remain entirely server authoritative. */
public final class ViaSmithingContainer extends Container {
    private final InventoryBasic inputs = new InventoryBasic("smithing", false, 3);
    private final InventoryBasic result = new InventoryBasic("result", false, 1);
    public ViaSmithingContainer(InventoryPlayer inventory) {
        for (int i = 0; i < 3; i++) addSlotToContainer(new Slot(inputs, i, 26 + i * 36, 35));
        addSlotToContainer(new Slot(result, 0, 144, 35) {
            @Override public boolean isItemValid(ItemStack stack) { return false; }
        });
        for (int row = 0; row < 3; row++) for (int column = 0; column < 9; column++)
            addSlotToContainer(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 84 + row * 18));
        for (int column = 0; column < 9; column++)
            addSlotToContainer(new Slot(inventory, column, 8 + column * 18, 142));
    }
    @Override public boolean canInteractWith(EntityPlayer player) { return true; }
    @Override public boolean canMergeSlot(ItemStack stack, Slot slot) { return slot.inventory != result && super.canMergeSlot(stack, slot); }
    @Override public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        if (index < 0 || index >= inventorySlots.size()) return null;
        Slot slot = getSlot(index);
        if (!slot.getHasStack()) return null;
        ItemStack stack = slot.getStack(), before = stack.copy();
        if (index < 4) {
            if (!mergeItemStack(stack, 4, 40, true)) return null;
        } else {
            int destination = inputSlot(stack);
            if (!mergeItemStack(stack, destination, destination + 1, false)) {
                if (index < 31) { if (!mergeItemStack(stack, 31, 40, false)) return null; }
                else if (!mergeItemStack(stack, 4, 31, false)) return null;
            }
        }
        if (stack.stackSize == 0) slot.putStack(null); else slot.onSlotChanged();
        if (stack.stackSize == before.stackSize) return null;
        slot.onPickupFromSlot(player, stack);
        return before;
    }
    static int inputSlot(ItemStack stack) {
        net.minecraft.client.resources.model.ModelResourceLocation model = ViaModernItemModels.modelLocation(stack);
        if (model != null && model.getResourcePath().endsWith("_smithing_template")) return 0;
        net.minecraft.item.Item item = stack.getItem();
        return item instanceof ItemArmor || item instanceof ItemSword || item instanceof ItemTool || item instanceof ItemHoe ? 1 : 2;
    }
}
