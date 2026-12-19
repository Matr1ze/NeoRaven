package xyz.daikirai.mixin;

import net.minecraft.client.gui.inventory.GuiInventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import xyz.daikirai.gui.onyx.render.ContainerGlass;

/** Keep the actual player preview, armor icons and Via offhand extension. */
@Mixin(GuiInventory.class)
public abstract class MixinInventoryGlass {
    @Redirect(method = "drawGuiContainerBackgroundLayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/inventory/GuiInventory;drawTexturedModalRect(IIIIII)V"))
    private void onyx$playerPanel(GuiInventory gui, int x, int y, int u, int v, int w, int h) {
        if (ContainerGlass.styled(gui)) ContainerGlass.panel(gui, x, y, w, h);
        else gui.drawTexturedModalRect(x, y, u, v, w, h);
    }
}
