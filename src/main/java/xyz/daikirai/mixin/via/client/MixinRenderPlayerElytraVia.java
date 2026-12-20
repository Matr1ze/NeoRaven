package xyz.daikirai.mixin.via.client;

import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.via.modern.ViaElytraAnimation;
import xyz.daikirai.via.modern.ViaElytraLayer;
import xyz.daikirai.via.modern.ViaElytraPhysics;
import xyz.daikirai.via.modern.ViaElytraState;

@Mixin(RenderPlayer.class)
public abstract class MixinRenderPlayerElytraVia {
   @Inject(method = "<init>(Lnet/minecraft/client/renderer/entity/RenderManager;Z)V", at = @At("RETURN"), require = 1)
   private void boop$elytraLayer(RenderManager manager, boolean slim, CallbackInfo callback) {
      RenderPlayer renderer = (RenderPlayer)(Object)this;
      renderer.func_177094_a(new ViaElytraLayer(renderer));
   }

   @Inject(method = "rotateCorpse(Lnet/minecraft/client/entity/AbstractClientPlayer;FFF)V", at = @At("RETURN"), require = 1)
   private void boop$fallFlyingPose(AbstractClientPlayer player, float age, float yaw, float partial, CallbackInfo callback) {
      if (ViaElytraState.flying(player)) {
         ViaElytraAnimation animation = ViaElytraState.animation(player);
         if (animation != null) {
            float pitch = ViaElytraAnimation.lerp(partial, player.field_70127_C, player.field_70125_A);
            float headYaw = ViaElytraAnimation.lerp(partial, player.field_70126_B, player.field_70177_z);
            GlStateManager.func_179114_b(animation.bodyPitch(pitch, partial), 1.0F, 0.0F, 0.0F);
            GlStateManager.func_179114_b(animation.bodyYaw(ViaElytraPhysics.look(pitch, headYaw), partial) * 180.0F / (float) Math.PI, 0.0F, 1.0F, 0.0F);
         }
      }
   }

   @Inject(method = "setModelVisibilities", at = @At("RETURN"), require = 1)
   private void boop$glidingIsNotCrouching(AbstractClientPlayer player, CallbackInfo callback) {
      if (ViaElytraState.flying(player)) {
         ((RenderPlayer)(Object)this).func_177087_b().field_78117_n = false;
      }
   }
}
