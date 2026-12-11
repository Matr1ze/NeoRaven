package xyz.daikirai.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiTextField;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.gui.onyx.render.ImeOverlay;

/** Captures the visible caret, including horizontally scrolled chat and search fields. */
@Mixin(GuiTextField.class)
public abstract class MixinGuiTextFieldIme {
    @Shadow private int lineScrollOffset;

    @Inject(method = "drawTextBox", at = @At("RETURN"))
    private void onyx$imeCaret(CallbackInfo ci) {
        GuiTextField field = (GuiTextField) (Object) this;
        if (!field.getVisible() || !field.isFocused()) return;
        String text = field.getText();
        int start = Math.max(0, Math.min(text.length(), lineScrollOffset));
        int end = Math.max(start, Math.min(text.length(), field.getCursorPosition()));
        int inset = field.getEnableBackgroundDrawing() ? 4 : 0;
        int width = Minecraft.getMinecraft().fontRendererObj.getStringWidth(text.substring(start, end));
        ImeOverlay.anchor(field.xPosition + inset + Math.min(width, field.getWidth()), field.yPosition, field.height);
    }
}
