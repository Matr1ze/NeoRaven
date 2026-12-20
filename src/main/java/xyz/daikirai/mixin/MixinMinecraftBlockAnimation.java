package xyz.daikirai.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import xyz.daikirai.module.render.BlockAnimationModule;

@Mixin(Minecraft.class)
public class MixinMinecraftBlockAnimation {
   @Redirect(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/settings/KeyBinding;isPressed()Z", ordinal = 7), require = 1)
   private boolean neoraven$swingWhileBlocking(KeyBinding key) {
      boolean pressed = key.func_151468_f();
      if (pressed) {
         BlockAnimationModule.swingWhileBlocking((Minecraft)(Object)this);
      }

      return pressed;
   }
}
