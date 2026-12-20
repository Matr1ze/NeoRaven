package xyz.daikirai.mixin.via.client;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.via.modern.ViaModernItemUsePhysics;
import xyz.daikirai.via.modern.ViaModernWeaponRenderer;
import xyz.daikirai.via.modern.ViaOffhandBridge;
import xyz.daikirai.via.modern.ViaOffhandState;

@Mixin(ModelBiped.class)
public abstract class MixinModelBipedOffhandVia {
   @Inject(method = "setRotationAngles", at = @At("RETURN"), require = 1, expect = 1, allow = 1)
   private void boop$leftUsePose(
      float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, float scale, Entity entity, CallbackInfo callback
   ) {
      if (ViaOffhandBridge.active() && entity instanceof EntityPlayer) {
         EntityPlayer player = (EntityPlayer)entity;
         ItemStack stack = ViaOffhandState.get(player);
         ModelBiped model = (ModelBiped)(Object)this;
         ViaModernWeaponRenderer.pose(model, player, Math.max(0.0F, Math.min(1.0F, ageInTicks - player.field_70173_aa)));
         if (stack != null && !ViaModernWeaponRenderer.handles(stack)) {
            if (ViaOffhandState.using(player) && ViaModernItemUsePhysics.isShield(stack)) {
               model.field_178724_i.field_78795_f = -0.9424779F;
               model.field_178724_i.field_78796_g = (float) (Math.PI / 6);
            } else {
               float swing = ViaOffhandState.swingProgress(player, 1.0F);
               if (swing > 0.0F) {
                  model.field_178724_i.field_78795_f = model.field_178724_i.field_78795_f - (float)Math.sin(Math.sqrt(swing) * Math.PI) * 1.2F;
               }
            }
         }
      }
   }
}
