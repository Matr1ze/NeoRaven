package xyz.daikirai.mixin;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.daikirai.gui.onyx.render.UI;

@Mixin(GuiContainer.class)
public abstract class MixinGuiContainerCreativeScrollClip {
    @Shadow protected int guiTop;

    @Shadow
    private void drawSlot(Slot slot) {
        throw new AssertionError();
    }

    @Unique private boolean clickgui$catalogClip;

    @Redirect(method = "drawScreen", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/inventory/GuiContainer;drawSlot(Lnet/minecraft/inventory/Slot;)V"))
    private void clickgui$drawClippedCatalog(GuiContainer gui, Slot slot) {
        boolean catalog = clickgui$isCatalogSlot(slot);
        if (catalog && !clickgui$catalogClip) {
            UI.pushVanillaClip(8, 17, 170, 107);
            clickgui$catalogClip = true;
        } else if (!catalog && clickgui$catalogClip) {
            UI.popVanillaClip();
            clickgui$catalogClip = false;
        }
        if (!catalog || (slot.yDisplayPosition < 107 && slot.yDisplayPosition + 16 > 17)) drawSlot(slot);
    }

    @Inject(method = "isMouseOverSlot", at = @At("HEAD"), cancellable = true)
    private void clickgui$onlyHitVisibleCatalog(Slot slot, int mouseX, int mouseY, CallbackInfoReturnable<Boolean> cir) {
        int y = mouseY - guiTop;
        if (clickgui$isCatalogSlot(slot) && (y < 17 || y >= 107 || slot.yDisplayPosition >= 107)) {
            cir.setReturnValue(false);
        }
    }

    @Unique
    private boolean clickgui$isCatalogSlot(Slot slot) {
        Object screen = this;
        return screen instanceof GuiContainerCreative && slot.slotNumber < 54
                && ((GuiContainerCreative) screen).getSelectedTabIndex() != CreativeTabs.tabInventory.getTabIndex();
    }
}
