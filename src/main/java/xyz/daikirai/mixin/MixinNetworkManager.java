package xyz.daikirai.mixin;

import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.timeout.TimeoutException;
import java.io.IOException;
import java.net.InetAddress;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.EnumPacketDirection;
import net.minecraft.network.INetHandler;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import org.apache.logging.log4j.LogManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.daikirai.account.AccountManager;
import xyz.daikirai.account.ProxyConnections;
import xyz.daikirai.hook.Hooks;
import xyz.daikirai.render.victory.VictoryPlayback;
import xyz.daikirai.via.ViaCompatibility;

@Mixin(NetworkManager.class)
public class MixinNetworkManager {
   @Shadow
   private Channel field_150746_k;
   @Shadow
   @Final
   private EnumPacketDirection field_179294_g;

   @Inject(method = "exceptionCaught", at = @At("HEAD"))
   private void onyx$logClientPacketFailure(ChannelHandlerContext context, Throwable error, CallbackInfo ci) {
      if (this.field_179294_g == EnumPacketDirection.CLIENTBOUND
         && ((NetworkManager)(Object)this).func_150729_e() instanceof NetHandlerPlayClient
         && !(error instanceof TimeoutException)
         && !(error instanceof IOException)) {
         LogManager.getLogger("NeoRaven").warn("Play connection failed while processing network traffic", error);
      }
   }

   @Inject(method = "checkDisconnected", at = @At("HEAD"), cancellable = true)
   private void onyx$waitForVictoryMusic(CallbackInfo ci) {
      if (this.field_179294_g == EnumPacketDirection.CLIENTBOUND && VictoryPlayback.deferKick((NetworkManager)(Object)this)) {
         ci.cancel();
      }
   }

   @Inject(method = "channelActive", at = @At("RETURN"))
   private void onyx$attachVia(ChannelHandlerContext context, CallbackInfo ci) {
      if (this.field_179294_g == EnumPacketDirection.CLIENTBOUND) {
         ViaCompatibility.attach(context.channel());
      }
   }

   @Inject(method = "setCompressionTreshold", at = @At("RETURN"))
   private void onyx$reorderVia(int threshold, CallbackInfo ci) {
      ViaCompatibility.reorderAfterCompression(this.field_150746_k);
   }

   @Inject(method = "createNetworkManagerAndConnect", at = @At("HEAD"), cancellable = true)
   private static void onyx$proxy(InetAddress address, int port, boolean nativeTransport, CallbackInfoReturnable<NetworkManager> ci) {
      if (AccountManager.instance().connectionProxy().enabled) {
         ci.setReturnValue(ProxyConnections.connect(address, port));
      }
   }

   @Redirect(
      method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/Packet;)V",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/network/Packet;processPacket(Lnet/minecraft/network/INetHandler;)V")
   )
   private void clickgui$receive(Packet packet, INetHandler handler) {
      Hooks.onReceive(packet, handler);
   }

   @Inject(method = "sendPacket(Lnet/minecraft/network/Packet;)V", at = @At("HEAD"), cancellable = true)
   private void clickgui$send(Packet packet, CallbackInfo ci) {
      if (!Hooks.onSend(packet)) {
         ci.cancel();
      }
   }
}
