package xyz.daikirai.mixin;

import net.minecraft.realms.RealmsButton;
import net.minecraft.realms.RealmsSliderButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.gui.onyx.render.VanillaButtons;

@Mixin(value = RealmsSliderButton.class, remap = false)
public abstract class MixinRealmsSliderButton extends RealmsButton {
   @Shadow
   public float value;
   @Shadow
   public boolean sliding;

   protected MixinRealmsSliderButton() {
      super(0, 0, 0, "");
   }

   @Inject(
      method = "renderBg",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/realms/RealmsSliderButton;blit(IIIIII)V", ordinal = 0),
      cancellable = true,
      require = 1
   )
   private void onyx$drawSlider(int mouseX, int mouseY, CallbackInfo ci) {
      VanillaButtons.slider(this.getProxy(), this.value, this.sliding, 0.0F);
      ci.cancel();
   }
}
