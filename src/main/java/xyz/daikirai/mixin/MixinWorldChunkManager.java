package xyz.daikirai.mixin;

import net.minecraft.world.biome.WorldChunkManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.daikirai.module.world.RainModule;

@Mixin(WorldChunkManager.class)
public class MixinWorldChunkManager {
   private static final float RAIN_TEMPERATURE = 0.15F;

   @Inject(method = "getTemperatureAtHeight", at = @At("RETURN"), cancellable = true)
   private void raven$rainInsteadOfSnow(float temperature, int height, CallbackInfoReturnable<Float> cir) {
      if (RainModule.isForcingRain() && cir.getReturnValueF() < 0.15F) {
         cir.setReturnValue(0.15F);
      }
   }
}
