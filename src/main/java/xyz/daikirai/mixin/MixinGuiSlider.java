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
   @Shadow
   private float field_175227_p;
   @Shadow
   public boolean field_175228_o;

   protected MixinGuiSlider() {
      super(0, 0, 0, "");
   }

   @Inject(
      method = "mouseDragged",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiSlider;drawTexturedModalRect(IIIIII)V", ordinal = 0),
      cancellable = true,
      require = 1
   )
   private void onyx$drawSlider(Minecraft mc, int mouseX, int mouseY, CallbackInfo ci) {
      if (VanillaButtons.textButton(this)) {
         VanillaButtons.slider(this, this.field_175227_p, this.field_175228_o, this.field_73735_i);
         ci.cancel();
      }
   }
}
