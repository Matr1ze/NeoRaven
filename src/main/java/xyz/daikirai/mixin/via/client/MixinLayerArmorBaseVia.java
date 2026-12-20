package xyz.daikirai.mixin.via.client;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.client.renderer.entity.layers.LayerArmorBase;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.daikirai.via.modern.ViaArmorTrims;
import xyz.daikirai.via.modern.ViaElytraState;
import xyz.daikirai.via.modern.ViaModernArmorModels;

@Mixin(LayerArmorBase.class)
public abstract class MixinLayerArmorBaseVia {
   @Shadow
   @Final
   private RendererLivingEntity<?> field_177190_a;

   @Inject(
      method = "getArmorResource(Lnet/minecraft/entity/Entity;Lnet/minecraft/item/ItemStack;ILjava/lang/String;)Lnet/minecraft/util/ResourceLocation;",
      at = @At("RETURN"),
      cancellable = true,
      remap = false,
      require = 1
   )
   private void boop$modernArmorTexture(Entity entity, ItemStack stack, int layer, String type, CallbackInfoReturnable<ResourceLocation> callback) {
      ResourceLocation original = callback.getReturnValue();
      if (original != null) {
         String ordinary = original.toString();
         String chosen = ViaModernArmorModels.texturePath(stack, layer, type, ordinary);
         if (!ordinary.equals(chosen)) {
            callback.setReturnValue(new ResourceLocation(chosen));
         }
      }
   }

   @Inject(method = "renderLayer", at = @At("HEAD"), cancellable = true, require = 1)
   private void boop$elytraHasItsOwnLayer(
      EntityLivingBase entity,
      float limbSwing,
      float limbSwingAmount,
      float partialTicks,
      float age,
      float yaw,
      float pitch,
      float scale,
      int armorSlot,
      CallbackInfo callback
   ) {
      if (armorSlot == 3 && ViaElytraState.isElytra(entity.func_82169_q(2))) {
         callback.cancel();
      }
   }

   @Redirect(
      method = "renderLayer",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/ModelBase;render(Lnet/minecraft/entity/Entity;FFFFFF)V", ordinal = 1),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$renderArmorTrim(
      ModelBase model,
      Entity renderedEntity,
      float limbSwing,
      float limbSwingAmount,
      float age,
      float yaw,
      float pitch,
      float scale,
      EntityLivingBase entity,
      float nativeLimbSwing,
      float nativeLimbSwingAmount,
      float partialTicks,
      float nativeAge,
      float nativeYaw,
      float nativePitch,
      float nativeScale,
      int armorSlot
   ) {
      model.func_78088_a(renderedEntity, limbSwing, limbSwingAmount, age, yaw, pitch, scale);
      ItemStack stack = ((LayerArmorBase)(Object)this).func_177176_a(entity, armorSlot);
      ResourceLocation texture = ViaArmorTrims.texture(stack, armorSlot == 2 ? 2 : 1);
      if (texture != null) {
         this.field_177190_a.func_110776_a(texture);
         model.func_78088_a(renderedEntity, limbSwing, limbSwingAmount, age, yaw, pitch, scale);
      }
   }
}
