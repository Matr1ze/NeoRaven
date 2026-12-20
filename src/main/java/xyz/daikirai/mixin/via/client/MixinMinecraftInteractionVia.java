package xyz.daikirai.mixin.via.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaNativeInteractionSwing;

@Mixin(Minecraft.class)
public abstract class MixinMinecraftInteractionVia {
   @Redirect(
      method = "rightClickMouse",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/EntityPlayerSP;swingItem()V"),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$clientOnlyInteractionSwing(EntityPlayerSP player) {
      if (!ViaHooks.nativeModernInteractionPackets(player)) {
         player.func_71038_i();
      } else {
         Object previous = ViaNativeInteractionSwing.enter(player);

         try {
            player.func_71038_i();
         } finally {
            ViaNativeInteractionSwing.restore(previous);
         }
      }
   }
}
