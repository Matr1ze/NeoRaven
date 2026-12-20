package xyz.daikirai.mixin.via.client;

import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.client.C07PacketPlayerDigging.Action;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import xyz.daikirai.via.modern.ViaCosmeticSwordController;
import xyz.daikirai.via.modern.ViaCosmeticSwordUseState;
import xyz.daikirai.via.modern.ViaHooks;

@Mixin(PlayerControllerMP.class)
public abstract class MixinPlayerControllerMPSwordVia implements ViaCosmeticSwordController {
   @Unique
   private final ViaCosmeticSwordUseState boop$cosmeticSword = new ViaCosmeticSwordUseState();

   @Redirect(
      method = "sendUseItem",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/NetHandlerPlayClient;addToSendQueue(Lnet/minecraft/network/Packet;)V"),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$swordAirUse(NetHandlerPlayClient handler, Packet<?> packet, EntityPlayer player, World world, ItemStack stack) {
      this.boop$cosmeticSword.clear();
      if (packet instanceof C08PacketPlayerBlockPlacement
         && stack != null
         && player.func_70694_bm() == stack
         && ((C08PacketPlayerBlockPlacement)packet).func_149568_f() == 255
         && ((C08PacketPlayerBlockPlacement)packet).func_149574_g() != null
         && ((C08PacketPlayerBlockPlacement)packet).func_149574_g().func_77973_b() == stack.func_77973_b()
         && ViaHooks.nativeCosmeticSwordBlock(player, stack)) {
         Object identity = ViaHooks.nativeInteractionSessionIdentity(player);
         if (identity != null) {
            this.boop$cosmeticSword.begin(player, stack, identity);
            return;
         }
      }

      handler.func_147297_a(packet);
   }

   @Redirect(
      method = "onStoppedUsingItem",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/NetHandlerPlayClient;addToSendQueue(Lnet/minecraft/network/Packet;)V"),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$swordRelease(NetHandlerPlayClient handler, Packet<?> packet, EntityPlayer player) {
      boolean cosmetic = this.boop$cosmeticSword.finish(player, player.func_71011_bu(), ViaHooks.nativeInteractionSessionIdentity(player));
      if (!cosmetic || !(packet instanceof C07PacketPlayerDigging) || ((C07PacketPlayerDigging)packet).func_180762_c() != Action.RELEASE_USE_ITEM) {
         handler.func_147297_a(packet);
      }
   }

   @Override
   public boolean boop$isCosmeticSwordUse(EntityPlayer player) {
      return player == null ? false : this.boop$cosmeticSword.active(player, player.func_71011_bu(), ViaHooks.nativeInteractionSessionIdentity(player));
   }
}
