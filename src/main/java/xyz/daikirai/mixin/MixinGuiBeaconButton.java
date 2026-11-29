package xyz.daikirai.mixin;

import net.minecraft.client.gui.GuiButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;
import xyz.daikirai.gui.onyx.render.VanillaButtons;

@Mixin(targets = "net.minecraft.client.gui.inventory.GuiBeacon$Button")
public abstract class MixinGuiBeaconButton extends GuiButton {
    protected MixinGuiBeaconButton() {
        super(0, 0, 0, "");
    }

    @Shadow public abstract boolean func_146141_c();

    /** Replace the frame while leaving the original effect or action icon in place. */
    @Redirect(method = "drawButton", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/inventory/GuiBeacon$Button;drawTexturedModalRect(IIIIII)V", ordinal = 0))
    private void onyx$frame(@Coerce GuiButton button, int x, int y, int u, int v, int w, int h) {
        VanillaButtons.surface(button, hovered, func_146141_c(), zLevel);
    }
}
