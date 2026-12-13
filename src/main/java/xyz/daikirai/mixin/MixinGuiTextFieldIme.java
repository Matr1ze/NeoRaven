package xyz.daikirai.mixin;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.MathHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.gui.SmoothScroll;
import xyz.daikirai.gui.onyx.render.ImeOverlay;
import xyz.daikirai.gui.onyx.render.UI;

/** Captures the visible caret, including horizontally scrolled chat and search fields. */
@Mixin(GuiTextField.class)
public abstract class MixinGuiTextFieldIme {
    @Shadow private int lineScrollOffset;
    @Shadow private int selectionEnd;
    @Shadow @Final private FontRenderer fontRendererInstance;
    @Unique private final SmoothScroll clickgui$textScroll = new SmoothScroll();
    @Unique private int clickgui$textTarget;
    @Unique private float clickgui$targetTextPixels;
    @Unique private float clickgui$renderedTextPixels;
    @Unique private float clickgui$textInset;
    @Unique private boolean clickgui$textClip;

    @Inject(method = "drawTextBox", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/gui/GuiTextField;lineScrollOffset:I", ordinal = 0))
    private void clickgui$animateTextScroll(CallbackInfo ci) {
        GuiTextField field = (GuiTextField) (Object) this;
        String text = field.getText();
        clickgui$textTarget = lineScrollOffset;
        clickgui$targetTextPixels = fontRendererInstance.getStringWidth(text.substring(0, lineScrollOffset));
        if (!field.isFocused() || fontRendererInstance.getBidiFlag()) clickgui$textScroll.snap(clickgui$targetTextPixels);
        clickgui$renderedTextPixels = MathHelper.clamp_float(clickgui$textScroll.update(clickgui$targetTextPixels),
                0, fontRendererInstance.getStringWidth(text));
        if (clickgui$renderedTextPixels == clickgui$targetTextPixels) return;

        int visible = fontRendererInstance.trimStringToWidth(text, (int) clickgui$renderedTextPixels).length();
        lineScrollOffset = Math.min(visible, Math.min(field.getCursorPosition(), selectionEnd));
        clickgui$textInset = clickgui$renderedTextPixels
                - fontRendererInstance.getStringWidth(text.substring(0, lineScrollOffset));
        int x = field.xPosition + (field.getEnableBackgroundDrawing() ? 4 : 0);
        UI.pushVanillaClip(x, field.yPosition - 1, x + field.getWidth(), field.yPosition + field.height + 1);
        GlStateManager.pushMatrix();
        GlStateManager.translate(-clickgui$textInset, 0, 0);
        clickgui$textClip = true;
    }

    @Redirect(method = "drawTextBox", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/FontRenderer;trimStringToWidth(Ljava/lang/String;I)Ljava/lang/String;"))
    private String clickgui$drawPartialCharacter(FontRenderer font, String text, int width) {
        if (!clickgui$textClip) return font.trimStringToWidth(text, width);
        String visible = font.trimStringToWidth(text, width + (int) Math.ceil(clickgui$textInset));
        return visible.length() == text.length() ? visible : text.substring(0, visible.length() + 1);
    }

    @Redirect(method = "mouseClicked", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiTextField;setCursorPosition(I)V"))
    private void clickgui$alignTextClick(GuiTextField field, int position, int mouseX, int mouseY, int button) {
        if (field.getVisible() && clickgui$renderedTextPixels != clickgui$targetTextPixels
                && !fontRendererInstance.getBidiFlag()) {
            int left = field.xPosition + (field.getEnableBackgroundDrawing() ? 4 : 0);
            int pixel = Math.max(0, Math.round(mouseX - left + clickgui$renderedTextPixels));
            position = fontRendererInstance.trimStringToWidth(field.getText(), pixel).length();
        }
        field.setCursorPosition(position);
    }

    @Inject(method = "drawTextBox", at = @At("RETURN"))
    private void onyx$imeCaret(CallbackInfo ci) {
        GuiTextField field = (GuiTextField) (Object) this;
        if (clickgui$textClip) {
            GlStateManager.popMatrix();
            UI.popVanillaClip();
            lineScrollOffset = clickgui$textTarget;
            clickgui$textClip = false;
        }
        if (!field.getVisible() || !field.isFocused()) return;
        String text = field.getText();
        int inset = field.getEnableBackgroundDrawing() ? 4 : 0;
        int cursor = Math.min(text.length(), field.getCursorPosition());
        int width = fontRendererInstance.getStringWidth(text.substring(0, cursor));
        int offset = MathHelper.clamp_int(Math.round(width - clickgui$renderedTextPixels), 0, field.getWidth());
        ImeOverlay.anchor(field.xPosition + inset + offset, field.yPosition, field.height);
    }
}
