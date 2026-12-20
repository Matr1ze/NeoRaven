package xyz.daikirai.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.gui.onyx.render.VanillaButtons;

@Mixin(targets = "net.minecraft.client.gui.GuiScreenOptionsSounds$Button")
public abstract class MixinGuiSoundSlider extends GuiButton {
   @Shadow
   public float field_146156_o;
   @Shadow
   public boolean field_146155_p;

   protected MixinGuiSoundSlider() {
      super(0, 0, 0, "");
   }

   @Inject(
      method = "mouseDragged",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiScreenOptionsSounds$Button;drawTexturedModalRect(IIIIII)V", ordinal = 0),
      cancellable = true,
      require = 1
   )
   private void onyx$drawSlider(Minecraft mc, int mouseX, int mouseY, CallbackInfo ci) {
      VanillaButtons.slider(this, this.field_146156_o, this.field_146155_p, this.field_73735_i);
      ci.cancel();
   }
}
