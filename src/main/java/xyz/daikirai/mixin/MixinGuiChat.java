package xyz.daikirai.mixin;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiChat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import xyz.daikirai.gui.onyx.render.UI;

@Mixin(GuiChat.class)
public abstract class MixinGuiChat extends Gui {
    @Redirect(method = "drawScreen", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiChat;drawRect(IIIII)V", ordinal = 0))
    private void clickgui$inputBackdrop(int left, int top, int right, int bottom, int color) {
        if (!UI.drawSoftHudBackdrop(left, top, right - left, bottom - top, 4.0F, 0xED15151D)) {
            drawRect(left, top, right, bottom, color);
        }
    }
}
