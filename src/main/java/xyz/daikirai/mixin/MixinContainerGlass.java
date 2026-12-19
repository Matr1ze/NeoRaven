package xyz.daikirai.mixin;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiInventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import xyz.daikirai.gui.onyx.render.ContainerGlass;

/** Replace artwork only. GuiContainer still handles its original slots, stacks, input and tooltips. */
@Mixin(GuiContainer.class)
public abstract class MixinContainerGlass extends net.minecraft.client.gui.GuiScreen {
    @Shadow protected int guiLeft, guiTop, xSize, ySize;
    @Shadow protected abstract void drawGuiContainerBackgroundLayer(float ticks, int x, int y);
    @Shadow protected abstract void drawGuiContainerForegroundLayer(int x, int y);

    @Redirect(method = "drawScreen", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/inventory/GuiContainer;drawGuiContainerBackgroundLayer(FII)V"))
    private void onyx$panel(GuiContainer gui, float ticks, int x, int y) {
        if (gui instanceof GuiInventory || !ContainerGlass.styled(gui)) {
            drawGuiContainerBackgroundLayer(ticks, x, y);
        } else {
            ContainerGlass.panel(gui, guiLeft, guiTop, xSize, ySize);
        }
    }

    @Redirect(method = "drawScreen", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/inventory/GuiContainer;drawGuiContainerForegroundLayer(II)V"))
    private void onyx$labels(GuiContainer gui, int x, int y) {
        if (!ContainerGlass.styled(gui)) drawGuiContainerForegroundLayer(x, y);
    }

    @Redirect(method = "drawScreen", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/inventory/GuiContainer;drawGradientRect(IIIIII)V"))
    private void onyx$hover(GuiContainer gui, int x, int y, int right, int bottom, int topColor, int bottomColor) {
        if (ContainerGlass.styled(gui)) ContainerGlass.hover(x, y);
        else drawGradientRect(x, y, right, bottom, topColor, bottomColor);
    }
}
