package xyz.daikirai.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.daikirai.client.FakePlayer;
import xyz.daikirai.hook.Hooks;

@Mixin(EntityPlayer.class)
public abstract class MixinEntityPlayer {
   @Shadow
   private int field_71072_f;
   private static Entity clickgui$attackTarget;

   @Inject(method = "isBlocking", at = @At("HEAD"), cancellable = true)
   private void clickgui$isBlocking(CallbackInfoReturnable<Boolean> cir) {
      cir.setReturnValue(Hooks.isBlocking((EntityPlayer)(Object)this));
   }

   @Inject(method = "getItemInUseCount", at = @At("HEAD"), cancellable = true)
   private void clickgui$getItemInUseCount(CallbackInfoReturnable<Integer> cir) {
      cir.setReturnValue(Hooks.getItemInUseCount((EntityPlayer)(Object)this, this.field_71072_f));
   }

   @Inject(method = "attackTargetEntityWithCurrentItem", at = @At("HEAD"))
   private void clickgui$captureTarget(Entity target, CallbackInfo ci) {
      clickgui$attackTarget = target;
      Hooks.onAttackTarget(target);
   }

   @Redirect(
      method = "attackTargetEntityWithCurrentItem",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/item/ItemStack;hitEntity(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/entity/player/EntityPlayer;)V"
      )
   )
   private void onyx$keepPracticeWeapon(ItemStack stack, EntityLivingBase target, EntityPlayer player) {
      if (!(target instanceof FakePlayer)) {
         stack.func_77961_a(target, player);
      }
   }

   @Redirect(
      method = "attackTargetEntityWithCurrentItem",
      at = @At(value = "FIELD", target = "Lnet/minecraft/entity/player/EntityPlayer;motionX:D", opcode = 181, ordinal = 0)
   )
   private void clickgui$slowdownX(EntityPlayer player, double d) {
   }

   @Redirect(
      method = "attackTargetEntityWithCurrentItem",
      at = @At(value = "FIELD", target = "Lnet/minecraft/entity/player/EntityPlayer;motionZ:D", opcode = 181, ordinal = 0)
   )
   private void clickgui$slowdownZ(EntityPlayer player, double d) {
   }

   @Redirect(method = "attackTargetEntityWithCurrentItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayer;setSprinting(Z)V"))
   private void clickgui$slowdownSprint(EntityPlayer player, boolean sprint) {
      Hooks.onAttackSlowdown(clickgui$attackTarget);
   }
}
