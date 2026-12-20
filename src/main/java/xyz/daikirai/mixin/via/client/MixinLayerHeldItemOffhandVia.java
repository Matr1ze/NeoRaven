package xyz.daikirai.mixin.via.client;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.via.modern.ViaModernItemUsePhysics;
import xyz.daikirai.via.modern.ViaModernShieldRenderer;
import xyz.daikirai.via.modern.ViaModernWeaponRenderer;
import xyz.daikirai.via.modern.ViaOffhandBridge;
import xyz.daikirai.via.modern.ViaOffhandState;

@Mixin(LayerHeldItem.class)
public abstract class MixinLayerHeldItemOffhandVia {
   @Shadow
   @Final
   private RendererLivingEntity<?> field_177206_a;

   @Redirect(
      method = "doRenderLayer",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/ItemRenderer;renderItem(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms$TransformType;)V"
      ),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$rightShield(ItemRenderer renderer, EntityLivingBase entity, ItemStack stack, TransformType transform) {
      if (ViaOffhandBridge.active() && ViaModernItemUsePhysics.isShield(stack)) {
         if (entity.func_70093_af()) {
            GlStateManager.func_179109_b(0.0F, -0.203125F, 0.0F);
         }

         GlStateManager.func_179109_b(0.0625F, -0.4375F, -0.0625F);
         ViaModernShieldRenderer.handAnchor(false);
         ViaModernShieldRenderer.renderThirdPerson(entity, stack, false);
      } else if (ViaOffhandBridge.active() && entity instanceof EntityPlayer && ViaModernWeaponRenderer.handles(stack)) {
         if (entity.func_70093_af()) {
            GlStateManager.func_179109_b(0.0F, -0.203125F, 0.0F);
         }

         GlStateManager.func_179109_b(0.0625F, -0.4375F, -0.0625F);
         ViaModernShieldRenderer.handAnchor(false);
         ViaModernWeaponRenderer.renderThirdPerson((EntityPlayer)entity, stack, false, 1.0F);
      } else {
         renderer.func_178099_a(entity, stack, transform);
      }
   }

   @Inject(method = "doRenderLayer", at = @At("RETURN"), require = 2, expect = 2, allow = 2)
   private void boop$renderLeftItem(
      EntityLivingBase entity,
      float limbSwing,
      float limbSwingAmount,
      float partialTicks,
      float ageInTicks,
      float netHeadYaw,
      float headPitch,
      float scale,
      CallbackInfo callback
   ) {
      if (ViaOffhandBridge.active() && entity instanceof EntityPlayer && this.field_177206_a.func_177087_b() instanceof ModelBiped) {
         ItemStack stack = ViaOffhandState.get((EntityPlayer)entity);
         if (stack != null) {
            ModelBiped model = (ModelBiped)this.field_177206_a.func_177087_b();
            GlStateManager.func_179094_E();

            try {
               if (model.field_78091_s) {
                  GlStateManager.func_179109_b(0.0F, 0.625F, 0.0F);
                  GlStateManager.func_179114_b(-20.0F, -1.0F, 0.0F, 0.0F);
                  GlStateManager.func_179152_a(0.5F, 0.5F, 0.5F);
               }

               float armX = model.field_178724_i.field_78800_c;

               try {
                  if (model instanceof ModelPlayerOffhandAccessor && ((ModelPlayerOffhandAccessor)model).boop$offhandSmallArms()) {
                     model.field_178724_i.field_78800_c--;
                  }

                  model.field_178724_i.func_78794_c(0.0625F);
               } finally {
                  model.field_178724_i.field_78800_c = armX;
               }

               if (ViaModernItemUsePhysics.isShield(stack)) {
                  ViaModernShieldRenderer.handAnchor(true);
                  ViaModernShieldRenderer.renderThirdPerson(entity, stack, true);
                  return;
               }

               if (!ViaModernWeaponRenderer.handles(stack)) {
                  GlStateManager.func_179109_b(0.0625F, 0.4375F, 0.0625F);
                  if (stack.func_77973_b() instanceof ItemBlock && Block.func_149634_a(stack.func_77973_b()).func_149645_b() == 2) {
                     GlStateManager.func_179109_b(0.0F, 0.1875F, -0.3125F);
                     GlStateManager.func_179114_b(20.0F, 1.0F, 0.0F, 0.0F);
                     GlStateManager.func_179114_b(-45.0F, 0.0F, 1.0F, 0.0F);
                     GlStateManager.func_179152_a(-0.375F, -0.375F, 0.375F);
                  }

                  if (entity.func_70093_af()) {
                     GlStateManager.func_179109_b(0.0F, 0.203125F, 0.0F);
                  }

                  Minecraft.func_71410_x().func_175597_ag().func_178099_a(entity, stack, TransformType.THIRD_PERSON);
                  return;
               }

               ViaModernShieldRenderer.handAnchor(true);
               ViaModernWeaponRenderer.renderThirdPerson((EntityPlayer)entity, stack, true, partialTicks);
            } finally {
               GlStateManager.func_179121_F();
            }
         }
      }
   }
}
