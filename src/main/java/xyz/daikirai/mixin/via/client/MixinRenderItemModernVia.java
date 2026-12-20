package xyz.daikirai.mixin.via.client;

import net.minecraft.client.renderer.ItemModelMesher;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.via.modern.ViaModernItemModels;
import xyz.daikirai.via.modern.ViaModernItemUsePhysics;
import xyz.daikirai.via.modern.ViaModernShieldRenderer;

@Mixin(RenderItem.class)
public abstract class MixinRenderItemModernVia {
   @Shadow
   private ItemModelMesher field_175059_m;
   @Shadow
   public float field_77023_b;

   @Shadow
   protected abstract void func_175040_a(ItemStack var1, IBakedModel var2, TransformType var3);

   @Inject(method = "renderItemModelForEntity", at = @At("HEAD"), cancellable = true, require = 1, expect = 1, allow = 1)
   private void boop$crossbowUseModel(ItemStack stack, EntityLivingBase entity, TransformType transform, CallbackInfo callback) {
      if (stack != null
         && entity != null
         && (
            ViaModernItemUsePhysics.isCrossbow(stack)
               || ViaModernItemUsePhysics.isSpear(stack) && (transform == TransformType.FIRST_PERSON || transform == TransformType.THIRD_PERSON)
         )) {
         IBakedModel base = this.field_175059_m.func_178089_a(stack);
         IBakedModel selected = ViaModernItemModels.selectEntityModel(stack, entity, this.field_175059_m.func_178083_a(), base);
         this.func_175040_a(stack, selected, transform);
         callback.cancel();
      }
   }

   @Inject(method = "renderItemIntoGUI", at = @At("HEAD"), cancellable = true, require = 1, expect = 1, allow = 1)
   private void boop$unfairShieldGui(ItemStack stack, int x, int y, CallbackInfo callback) {
      if (ViaModernItemUsePhysics.isShield(stack)) {
         IBakedModel model = this.field_175059_m.func_178089_a(stack);
         ViaModernShieldRenderer.renderGui(x, y, this.field_77023_b, model.func_177552_f().func_181688_b(TransformType.GUI));
         callback.cancel();
      }
   }

   @Inject(
      method = "renderItem(Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/resources/model/IBakedModel;)V",
      at = @At("HEAD"),
      cancellable = true,
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$unfairShieldModel(ItemStack stack, IBakedModel model, CallbackInfo callback) {
      if (ViaModernItemUsePhysics.isShield(stack)) {
         ViaModernShieldRenderer.renderDirectModel();
         callback.cancel();
      }
   }
}
