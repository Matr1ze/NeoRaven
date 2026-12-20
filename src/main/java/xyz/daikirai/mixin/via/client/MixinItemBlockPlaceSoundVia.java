package xyz.daikirai.mixin.via.client;

import net.minecraft.item.ItemBlock;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import xyz.daikirai.via.modern.ViaHooks;

@Mixin(ItemBlock.class)
public abstract class MixinItemBlockPlaceSoundVia {
   @Redirect(
      method = "onItemUse",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;playSoundEffect(DDDLjava/lang/String;FF)V"),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$localModernPlaceSound(World world, double x, double y, double z, String sound, float volume, float pitch) {
      ViaHooks.placeSound(world, x, y, z, sound, volume, pitch);
   }
}
