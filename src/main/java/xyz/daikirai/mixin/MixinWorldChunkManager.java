package xyz.daikirai.mixin;

import net.minecraft.world.biome.WorldChunkManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.daikirai.module.world.RainModule;

/**
 * Keeps rain rendered as rain in snowy biomes while the Rain module is on.
 *
 * <p>{@code EntityRenderer.renderRainSnow} picks the rain or the snow texture from
 * {@code WorldChunkManager.getTemperatureAtHeight(...) >= 0.15F}; that method has no other caller in
 * the game, so flooring it only changes the weather visuals — nothing is written to the world, the
 * server or the biome data. Without this a cold biome turns the forced rain into falling snow.</p>
 */
@Mixin(WorldChunkManager.class)
public class MixinWorldChunkManager {
    private static final float RAIN_TEMPERATURE = 0.15F;

    @Inject(method = "getTemperatureAtHeight", at = @At("RETURN"), cancellable = true)
    private void raven$rainInsteadOfSnow(float temperature, int height, CallbackInfoReturnable<Float> cir) {
        if (RainModule.isForcingRain() && cir.getReturnValueF() < RAIN_TEMPERATURE) {
            cir.setReturnValue(RAIN_TEMPERATURE);
        }
    }
}
