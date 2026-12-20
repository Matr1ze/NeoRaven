package xyz.daikirai.mixin.via.client;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernItemUsePhysics;
import xyz.daikirai.via.modern.ViaModernSoundProtocol;
import xyz.daikirai.via.modern.ViaOffhandBridge;
import xyz.daikirai.via.modern.ViaOffhandState;

@Mixin(EntityPlayer.class)
public abstract class MixinEntityPlayerItemUseVia {
   @Shadow
   private ItemStack field_71074_e;

   @Shadow
   protected abstract void func_71036_o();

   @Inject(method = "setItemInUse", at = @At("HEAD"), require = 1, expect = 1, allow = 1)
   private void boop$modernSpearUseSound(ItemStack stack, int duration, CallbackInfo callback) {
      EntityPlayer player = (EntityPlayer)(Object)this;
      if (!player.func_71039_bw() && this.field_71074_e != stack) {
         ViaModernSoundProtocol.localUse(player, stack);
      }
   }

   @Inject(method = "clearItemInUse", at = @At("HEAD"), require = 1, expect = 1, allow = 1)
   private void boop$modernStopUsingSound(CallbackInfo callback) {
      ViaModernSoundProtocol.localStopUsing((EntityPlayer)(Object)this, this.field_71074_e);
   }

   @Inject(
      method = "onUpdate",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/InventoryPlayer;getCurrentItem()Lnet/minecraft/item/ItemStack;", ordinal = 0),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$keepModernUseOnSlotUpdate(CallbackInfo callback) {
      EntityPlayer player = (EntityPlayer)(Object)this;
      if (boop$modernUseTarget(player) && !ViaHooks.nativeCosmeticSwordBlock(player, player.func_71011_bu())) {
         ItemStack held = ViaOffhandState.using(player) ? ViaOffhandState.get(player) : player.field_71071_by.func_70448_g();
         if (ViaModernItemUsePhysics.sameSourceItem(player.func_71011_bu(), held)) {
            this.field_71074_e = held;
         }
      }
   }

   @Redirect(
      method = "onUpdate",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayer;onItemUseFinish()V", ordinal = 0),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$awaitServerUseCompletion(EntityPlayer player) {
      if (!boop$modernUseTarget(player) || !ViaModernItemUsePhysics.awaitsServerCompletion(player.func_71011_bu())) {
         this.func_71036_o();
      }
   }

   @Redirect(
      method = "stopUsingItem",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/item/ItemStack;onPlayerStoppedUsing(Lnet/minecraft/world/World;Lnet/minecraft/entity/player/EntityPlayer;I)V"
      ),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$modernCrossbowRelease(ItemStack stack, World world, EntityPlayer player, int remaining) {
      if ((!ViaOffhandState.using(player) || !ViaOffhandBridge.active())
         && (!boop$modernUseTarget(player) || !ViaModernItemUsePhysics.isCrossbow(stack) && !ViaModernItemUsePhysics.isSpear(stack))) {
         if (player.func_70694_bm() != stack
            || ViaHooks.nativeInteractionSessionIdentity(player) == null
            || !(stack.func_77973_b() instanceof ItemBow)
            || !ViaModernItemUsePhysics.isHeldProjectile(ViaOffhandState.get(player), false)) {
            stack.func_77974_b(world, player, remaining);
         }
      }
   }

   @Unique
   private static boolean boop$modernUseTarget(EntityPlayer player) {
      return ViaHooks.nativeInteractionSessionIdentity(player) != null || ViaOffhandState.using(player) && ViaOffhandBridge.active();
   }
}
