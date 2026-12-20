package xyz.daikirai.mixin;

import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.play.server.S01PacketJoinGame;
import net.minecraft.network.play.server.S04PacketEntityEquipment;
import net.minecraft.network.play.server.S07PacketRespawn;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.network.play.server.S1CPacketEntityMetadata;
import net.minecraft.network.play.server.S2FPacketSetSlot;
import net.minecraft.network.play.server.S30PacketWindowItems;
import net.minecraft.network.play.server.S32PacketConfirmTransaction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.client.BlockRateTracker;
import xyz.daikirai.module.player.ChestAuraModule;
import xyz.daikirai.module.player.ChestStealerModule;
import xyz.daikirai.module.render.WarpTransitionModule;
import xyz.daikirai.render.victory.VictoryPlayback;

@Mixin(NetHandlerPlayClient.class)
public abstract class MixinNetHandlerPlayClient {
   private static final String CLIENT_THREAD = "Lnet/minecraft/network/PacketThreadUtil;checkThreadAndEnqueue(Lnet/minecraft/network/Packet;Lnet/minecraft/network/INetHandler;Lnet/minecraft/util/IThreadListener;)V";

   @Inject(
      method = "handleJoinGame",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/network/PacketThreadUtil;checkThreadAndEnqueue(Lnet/minecraft/network/Packet;Lnet/minecraft/network/INetHandler;Lnet/minecraft/util/IThreadListener;)V",
         shift = At.Shift.AFTER
      )
   )
   private void onyx$warpJoin(S01PacketJoinGame packet, CallbackInfo ci) {
      VictoryPlayback.beforeTransfer((NetHandlerPlayClient)(Object)this);
      WarpTransitionModule.beforePlayPacket(packet);
   }

   @Inject(
      method = "handleRespawn",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/network/PacketThreadUtil;checkThreadAndEnqueue(Lnet/minecraft/network/Packet;Lnet/minecraft/network/INetHandler;Lnet/minecraft/util/IThreadListener;)V",
         shift = At.Shift.AFTER
      )
   )
   private void onyx$warpRespawn(S07PacketRespawn packet, CallbackInfo ci) {
      VictoryPlayback.beforeTransfer((NetHandlerPlayClient)(Object)this);
      WarpTransitionModule.beforePlayPacket(packet);
   }

   @Inject(
      method = "handlePlayerPosLook",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/network/PacketThreadUtil;checkThreadAndEnqueue(Lnet/minecraft/network/Packet;Lnet/minecraft/network/INetHandler;Lnet/minecraft/util/IThreadListener;)V",
         shift = At.Shift.AFTER
      )
   )
   private void onyx$warpPosition(S08PacketPlayerPosLook packet, CallbackInfo ci) {
      VictoryPlayback.beforeTransfer((NetHandlerPlayClient)(Object)this);
      WarpTransitionModule.beforePlayPacket(packet);
   }

   @Inject(method = "handleWindowItems", at = @At("RETURN"), require = 1)
   private void onyx$chestContents(S30PacketWindowItems packet, CallbackInfo ci) {
      ChestAuraModule.contentsReceived(packet.func_148911_c());
      ChestStealerModule.contentsReceived(packet.func_148911_c());
   }

   @Inject(method = "handleSetSlot", at = @At("RETURN"), require = 1)
   private void onyx$chestSlot(S2FPacketSetSlot packet, CallbackInfo ci) {
      ChestStealerModule.slotReceived(packet.func_149175_c(), packet.func_149173_d(), packet.func_149174_e());
   }

   @Inject(method = "handleConfirmTransaction", at = @At("RETURN"), require = 1)
   private void onyx$chestConfirmation(S32PacketConfirmTransaction packet, CallbackInfo ci) {
      ChestStealerModule.confirmationReceived(packet.func_148889_c());
   }

   @Inject(method = "handleEntityMetadata", at = @At("RETURN"), require = 1)
   private void onyx$blockRateMetadata(S1CPacketEntityMetadata packet, CallbackInfo ci) {
      BlockRateTracker.metadataReceived(packet);
   }

   @Inject(method = "handleEntityEquipment", at = @At("RETURN"), require = 1)
   private void onyx$blockRateEquipment(S04PacketEntityEquipment packet, CallbackInfo ci) {
      BlockRateTracker.equipmentReceived(packet.func_149389_d());
   }
}
