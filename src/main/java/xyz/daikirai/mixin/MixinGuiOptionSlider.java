package xyz.daikirai.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiOptionSlider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.gui.onyx.render.VanillaButtons;

@Mixin(GuiOptionSlider.class)
public abstract class MixinGuiOptionSlider extends GuiButton {
   @Shadow
   private float field_146134_p;
   @Shadow
   public boolean field_146135_o;

   protected MixinGuiOptionSlider() {
      super(0, 0, 0, "");
   }

   @Inject(
      method = "mouseDragged",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiOptionSlider;drawTexturedModalRect(IIIIII)V", ordinal = 0),
      cancellable = true,
      require = 1
   )
   private void onyx$drawSlider(Minecraft mc, int mouseX, int mouseY, CallbackInfo ci) {
      if (VanillaButtons.textButton(this)) {
         VanillaButtons.slider(this, this.field_146134_p, this.field_146135_o, this.field_73735_i);
         ci.cancel();
      }
   }
}
