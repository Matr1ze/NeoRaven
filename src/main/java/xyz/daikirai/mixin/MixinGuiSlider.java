package xyz.daikirai.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiSlider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.gui.onyx.render.VanillaButtons;

@Mixin(GuiSlider.class)
public abstract class MixinGuiSlider extends GuiButton {
    @Shadow private float sliderPosition;
    @Shadow public boolean isMouseDown;

    protected MixinGuiSlider() {
        super(0, 0, 0, "");
    }

    @Inject(method = "mouseDragged", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiSlider;drawTexturedModalRect(IIIIII)V", ordinal = 0),
            cancellable = true, require = 1)
    private void onyx$drawSlider(Minecraft mc, int mouseX, int mouseY, CallbackInfo ci) {
        if (!VanillaButtons.textButton(this)) return;
        VanillaButtons.slider(this, sliderPosition, isMouseDown, zLevel);
        ci.cancel();
    }
}
