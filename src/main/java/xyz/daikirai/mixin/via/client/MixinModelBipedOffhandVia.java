package xyz.daikirai.mixin.via.client;

import xyz.daikirai.via.modern.ViaModernItemUsePhysics;
import xyz.daikirai.via.modern.ViaModernWeaponRenderer;
import xyz.daikirai.via.modern.ViaOffhandBridge;
import xyz.daikirai.via.modern.ViaOffhandState;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelBiped.class)
public abstract class MixinModelBipedOffhandVia {
    @Inject(method = "setRotationAngles", at = @At("RETURN"), require = 1, expect = 1, allow = 1)
    private void boop$leftUsePose(float limbSwing, float limbSwingAmount, float ageInTicks,
                                  float netHeadYaw, float headPitch, float scale, Entity entity,
                                  CallbackInfo callback) {
        if (!ViaOffhandBridge.active() || !(entity instanceof EntityPlayer)) return;
        EntityPlayer player = (EntityPlayer) entity;
        ItemStack stack = ViaOffhandState.get(player);
        ModelBiped model = (ModelBiped) (Object) this;
        ViaModernWeaponRenderer.pose(model, player, Math.max(0F, Math.min(1F, ageInTicks - player.ticksExisted)));
        if (stack == null || ViaModernWeaponRenderer.handles(stack)) return;
        if (ViaOffhandState.using(player) && ViaModernItemUsePhysics.isShield(stack)) {
            model.bipedLeftArm.rotateAngleX = -0.9424779F;
            model.bipedLeftArm.rotateAngleY = 0.5235988F;
        } else {
            float swing = ViaOffhandState.swingProgress(player, 1.0F);
            if (swing > 0.0F) model.bipedLeftArm.rotateAngleX
                    -= (float) Math.sin(Math.sqrt(swing) * Math.PI) * 1.2F;
        }
    }
}
