package xyz.daikirai.mixin.via.client;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.via.modern.ViaModernTotemEffect;

@Mixin(Minecraft.class)
public abstract class MixinMinecraftModernTotemVia {
   @Inject(method = "runTick()V", at = @At("TAIL"))
   private void boop$tickModernTotemEffect(CallbackInfo ci) {
      ViaModernTotemEffect.tick();
   }
}
