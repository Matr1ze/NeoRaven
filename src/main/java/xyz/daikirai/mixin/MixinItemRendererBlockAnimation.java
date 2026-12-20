package xyz.daikirai.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.module.render.BlockAnimationModule;

@Mixin(ItemRenderer.class)
public abstract class MixinItemRendererBlockAnimation {
   @Shadow
   @Final
   private Minecraft field_78455_a;
   @Shadow
   private ItemStack field_78453_b;
   @Unique
   private float neoraven$partialTicks;

   @Invoker("transformFirstPersonItem")
   protected abstract void neoraven$transform(float var1, float var2);

   @Invoker("doBlockTransformations")
   protected abstract void neoraven$blockPose();

   @Inject(method = "renderItemInFirstPerson", at = @At("HEAD"), require = 1)
   private void neoraven$rememberPartialTicks(float partialTicks, CallbackInfo ci) {
      this.neoraven$partialTicks = partialTicks;
   }

   @Inject(
      method = "renderItemInFirstPerson",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;pushMatrix()V", shift = At.Shift.AFTER),
      require = 1
   )
   private void neoraven$alwaysTranslate(float partialTicks, CallbackInfo ci) {
      BlockAnimationModule module = BlockAnimationModule.active();
      if (module != null && this.field_78453_b != null) {
         if (module.alwaysTranslate.isToggled()) {
            module.translate();
         }
      }
   }

   @Redirect(
      method = "renderItemInFirstPerson",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ItemRenderer;transformFirstPersonItem(FF)V", ordinal = 2),
      require = 1
   )
   private void neoraven$blockTransform(ItemRenderer self, float equip, float swing) {
      BlockAnimationModule module = BlockAnimationModule.active();
      if (module != null && this.field_78455_a.field_71439_g != null) {
         float progress = this.field_78455_a.field_71439_g.func_70678_g(this.neoraven$partialTicks);
         if (!module.alwaysTranslate.isToggled()) {
            module.translate();
         }

         module.beforeTransform(progress);
         this.neoraven$transform(module.equipArg(equip), module.swingArg(progress));
         module.afterTransform(progress);
      } else {
         this.neoraven$transform(equip, swing);
      }
   }

   @Redirect(
      method = "renderItemInFirstPerson",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ItemRenderer;doBlockTransformations()V"),
      require = 1
   )
   private void neoraven$blockPoseAndSwing(ItemRenderer self) {
      this.neoraven$blockPose();
      BlockAnimationModule module = BlockAnimationModule.active();
      if (module != null && this.field_78455_a.field_71439_g != null) {
         module.afterPose(this.field_78455_a.field_71439_g.func_70678_g(this.neoraven$partialTicks));
      }
   }

   @Redirect(
      method = "renderItem",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/entity/RenderItem;renderItemModelForEntity(Lnet/minecraft/item/ItemStack;Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms$TransformType;)V"
      ),
      require = 1
   )
   private void neoraven$scaleHeldItem(RenderItem renderItem, ItemStack stack, EntityLivingBase owner, TransformType transform) {
      BlockAnimationModule module = BlockAnimationModule.active();
      if (module != null && transform == TransformType.FIRST_PERSON && !renderItem.func_175050_a(stack)) {
         float scale = module.scale();
         if (scale != 1.0F) {
            GlStateManager.func_179152_a(scale, scale, scale);
         }
      }

      renderItem.func_175049_a(stack, owner, transform);
   }
}
