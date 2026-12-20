package xyz.daikirai.mixin.via.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.play.server.S2DPacketOpenWindow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.via.modern.ViaSmithingScreen;

@Mixin(NetHandlerPlayClient.class)
public abstract class MixinNetHandlerSmithingVia {
   @Inject(
      method = "handleOpenWindow",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/network/PacketThreadUtil;checkThreadAndEnqueue(Lnet/minecraft/network/Packet;Lnet/minecraft/network/INetHandler;Lnet/minecraft/util/IThreadListener;)V",
         shift = At.Shift.AFTER
      ),
      cancellable = true,
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$openSmithing(S2DPacketOpenWindow packet, CallbackInfo callback) {
      if ("boop:smithing".equals(packet.func_148902_e()) && packet.func_148898_f() == 4) {
         Minecraft client = Minecraft.func_71410_x();
         if (client.field_71439_g != null) {
            ViaSmithingScreen screen = new ViaSmithingScreen(client.field_71439_g.field_71071_by, packet.func_179840_c());
            client.func_147108_a(screen);
            client.field_71439_g.field_71070_bA = screen.field_147002_h;
            client.field_71439_g.field_71070_bA.field_75152_c = packet.func_148901_c();
            callback.cancel();
         }
      }
   }
}
