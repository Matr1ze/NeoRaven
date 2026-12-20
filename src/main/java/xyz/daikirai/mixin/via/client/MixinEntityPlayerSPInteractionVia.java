package xyz.daikirai.mixin.via.client;

import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C0APacketAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import xyz.daikirai.via.modern.ViaNativeInteractionSwing;

@Mixin(EntityPlayerSP.class)
public abstract class MixinEntityPlayerSPInteractionVia {
   @Redirect(
      method = "swingItem",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/NetHandlerPlayClient;addToSendQueue(Lnet/minecraft/network/Packet;)V"),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$sendNativeSwing(NetHandlerPlayClient handler, Packet<?> packet) {
      if (!(packet instanceof C0APacketAnimation) || !ViaNativeInteractionSwing.clientOnly(this)) {
         handler.func_147297_a(packet);
      }
   }
}
