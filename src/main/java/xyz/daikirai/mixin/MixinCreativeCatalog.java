package xyz.daikirai.mixin;

import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.daikirai.gui.CreativeCatalog;

import java.util.List;

@Mixin(targets = "net.minecraft.client.gui.inventory.GuiContainerCreative$ContainerCreative")
public abstract class MixinCreativeCatalog implements CreativeCatalog {
    @Shadow public List<ItemStack> itemList;
    @Shadow public abstract void scrollTo(float position);

    @Override
    public int clickgui$catalogSize() {
        return itemList.size();
    }

    @Override
    public void clickgui$fillCreativeRows(float position) {
        scrollTo(position);
    }

    @ModifyConstant(method = "<init>", constant = @Constant(intValue = 5), require = 1)
    private int clickgui$addClippedCatalogRow(int rows) {
        return rows + 1;
    }

    @ModifyConstant(method = "scrollTo", constant = @Constant(intValue = 5, ordinal = 1), require = 1)
    private int clickgui$populateClippedCatalogRow(int rows) {
        return rows + 1;
    }

    @Inject(method = "canMergeSlot", at = @At("HEAD"), cancellable = true)
    private void clickgui$keepExtraRowReadOnly(ItemStack stack, Slot slot, CallbackInfoReturnable<Boolean> cir) {
        if (slot.inventory instanceof InventoryBasic && slot.getSlotIndex() >= 45) cir.setReturnValue(false);
    }
}
