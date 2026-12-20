package xyz.daikirai.mixin;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.client.renderer.entity.layers.LayerArmorBase;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.hook.Hooks;
import xyz.daikirai.module.render.JellyModule;
import xyz.daikirai.module.render.ModelModifierModule;

@Mixin(RendererLivingEntity.class)
public abstract class MixinRendererLivingEntity {
   private static float clickgui$partialTicks;
   private static boolean clickgui$jellyPushed;

   @Inject(
      method = "doRender(Lnet/minecraft/entity/EntityLivingBase;DDDFF)V",
      at = @At(value = "FIELD", target = "Lnet/minecraft/client/model/ModelBase;isChild:Z", opcode = 181, shift = At.Shift.AFTER),
      require = 1
   )
   private void clickgui$playerPose(EntityLivingBase entity, double x, double y, double z, float yaw, float partialTicks, CallbackInfo ci) {
      ModelModifierModule.apply(entity, ((RendererLivingEntity)(Object)this).func_177087_b());
   }

   @Inject(method = "doRender(Lnet/minecraft/entity/EntityLivingBase;DDDFF)V", at = @At("HEAD"))
   private void clickgui$capture(EntityLivingBase entity, double x, double y, double z, float yaw, float partialTicks, CallbackInfo ci) {
      clickgui$partialTicks = partialTicks;
   }

   @Redirect(
      method = "doRender(Lnet/minecraft/entity/EntityLivingBase;DDDFF)V",
      at = @At(value = "FIELD", target = "Lnet/minecraft/entity/EntityLivingBase;prevRotationPitch:F", opcode = 180)
   )
   private float clickgui$prevPitch(EntityLivingBase entity) {
      return Hooks.getRotationPitchHead(entity, clickgui$partialTicks);
   }

   @Redirect(
      method = "doRender(Lnet/minecraft/entity/EntityLivingBase;DDDFF)V",
      at = @At(value = "FIELD", target = "Lnet/minecraft/entity/EntityLivingBase;rotationPitch:F", opcode = 180)
   )
   private float clickgui$pitch(EntityLivingBase entity) {
      return Hooks.getRotationPitchHead(entity, clickgui$partialTicks);
   }

   @Redirect(
      method = "renderLayers",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/entity/layers/LayerRenderer;doRenderLayer(Lnet/minecraft/entity/EntityLivingBase;FFFFFFF)V"
      )
   )
   private void clickgui$doRenderLayer(LayerRenderer layer, EntityLivingBase e, float f, float f2, float f3, float f4, float f5, float f6, float f7) {
      if (!(layer instanceof LayerArmorBase) || !ModelModifierModule.hideArmor(e)) {
         Hooks.doRenderLayer((RendererLivingEntity<EntityLivingBase>)(Object)this, layer, e, f, f2, f3, f4, f5, f6, f7);
      }
   }

   @Inject(method = "doRender(Lnet/minecraft/entity/EntityLivingBase;DDDFF)V", at = @At("HEAD"))
   private void clickgui$jellyHeal(EntityLivingBase entity, double x, double y, double z, float yaw, float partialTicks, CallbackInfo ci) {
      if (clickgui$jellyPushed) {
         clickgui$jellyPushed = false;
         GlStateManager.func_179121_F();
      }
   }

   @Inject(
      method = "doRender(Lnet/minecraft/entity/EntityLivingBase;DDDFF)V",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/entity/RendererLivingEntity;renderModel(Lnet/minecraft/entity/EntityLivingBase;FFFFFF)V",
         shift = At.Shift.BEFORE
      )
   )
   private void clickgui$jellyBegin(EntityLivingBase entity, double x, double y, double z, float yaw, float partialTicks, CallbackInfo ci) {
      if (JellyModule.applies(entity)) {
         GlStateManager.func_179094_E();
         clickgui$jellyPushed = true;
         JellyModule.transform();
      }
   }

   @Inject(
      method = "doRender(Lnet/minecraft/entity/EntityLivingBase;DDDFF)V",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;disableRescaleNormal()V", shift = At.Shift.BEFORE)
   )
   private void clickgui$jellyEnd(EntityLivingBase entity, double x, double y, double z, float yaw, float partialTicks, CallbackInfo ci) {
      if (clickgui$jellyPushed) {
         clickgui$jellyPushed = false;
         GlStateManager.func_179121_F();
      }
   }

   @Redirect(
      method = "renderName(Lnet/minecraft/entity/EntityLivingBase;DDD)V",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;disableTexture2D()V")
   )
   private void clickgui$disableNameplateTexture() {
      GlStateManager.func_179098_w();
      GlStateManager.func_179090_x();
   }
}
