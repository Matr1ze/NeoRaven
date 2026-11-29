package xyz.daikirai.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiButtonLanguage;
import net.minecraft.client.gui.GuiLockIconButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.gui.onyx.Icons;
import xyz.daikirai.gui.onyx.render.VanillaButtons;

@Mixin(value = {GuiButtonLanguage.class, GuiLockIconButton.class}, targets = {
        "net.minecraft.client.gui.GuiScreenBook$NextPageButton",
        "net.minecraft.client.gui.GuiMerchant$MerchantButton"
})
public abstract class MixinGuiIconButtons extends GuiButton {
    protected MixinGuiIconButtons() {
        super(0, 0, 0, "");
    }

    @Inject(method = "drawButton", at = @At("HEAD"), cancellable = true)
    private void onyx$drawIconButton(Minecraft mc, int mouseX, int mouseY, CallbackInfo ci) {
        ci.cancel();
        if (!visible) return;
        hovered = mouseX >= xPosition && mouseY >= yPosition
                && mouseX < xPosition + width && mouseY < yPosition + height;
        GuiButton button = this;
        String glyph;
        if (button instanceof GuiButtonLanguage) {
            glyph = "\ue894"; // language
        } else if (button instanceof GuiLockIconButton) {
            glyph = ((GuiLockIconButton) button).func_175230_c() ? "\ue897" : "\ue898";
        } else {
            // The book and trading screens both assign 1 to next and 2 to previous.
            glyph = id == 1 ? Icons.CHEVRON_RIGHT : "\ue5cb";
        }
        VanillaButtons.icon(button, hovered, glyph, zLevel);
    }
}
