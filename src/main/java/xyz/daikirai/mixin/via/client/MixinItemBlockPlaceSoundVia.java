package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaHooks;
import net.minecraft.item.ItemBlock;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 1.9+ servers do not send the local player's own block placement sound. */
@Mixin(ItemBlock.class)
public abstract class MixinItemBlockPlaceSoundVia {
    @Redirect(method = "onItemUse", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/World;playSoundEffect(DDDLjava/lang/String;FF)V"),
            require = 1, expect = 1, allow = 1)
    private void boop$localModernPlaceSound(World world, double x, double y, double z,
                                            String sound, float volume, float pitch) {
        ViaHooks.placeSound(world, x, y, z, sound, volume, pitch);
    }
}
