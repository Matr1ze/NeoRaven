package xyz.daikirai.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.hook.Hooks;
import xyz.daikirai.module.render.HandOutlineModule;
import xyz.daikirai.module.render.WeaponWispsModule;
import xyz.daikirai.render.HandOutlineRenderer;

@Mixin(ItemRenderer.class)
public abstract class MixinItemRenderer {
   @Shadow
   private ItemStack field_78453_b;
   @Unique
   private float onyx$handSwing;

   @Inject(
      method = "renderItemInFirstPerson",
      at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/ItemRenderer;itemToRender:Lnet/minecraft/item/ItemStack;", opcode = 180, ordinal = 0)
   )
   private void clickgui$itemToRender(float partialTicks, CallbackInfo ci) {
      if (!HandOutlineRenderer.capturing()) {
         this.field_78453_b = Hooks.getItemToRender(this.field_78453_b);
      }
   }

   @ModifyVariable(
      method = "renderItemInFirstPerson",
      at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/ItemRenderer;itemToRender:Lnet/minecraft/item/ItemStack;", opcode = 180, ordinal = 0),
      index = 2
   )
   private float clickgui$animationProgress(float f) {
      return HandOutlineRenderer.capturing() ? this.onyx$handSwing : (this.onyx$handSwing = Hooks.setAnimationProgress(f));
   }

   @Inject(method = "renderItemInFirstPerson", at = @At("RETURN"))
   private void onyx$handOutline(float partialTicks, CallbackInfo ci) {
      if (!HandOutlineRenderer.capturing()) {
         HandOutlineModule module = HandOutlineModule.instance;
         if (module != null && module.isEnabled()) {
            module.render((ItemRenderer)(Object)this, partialTicks);
         }
      }
   }

   @Inject(method = "renderItem", at = @At("RETURN"))
   private void onyx$weaponWisps(EntityLivingBase owner, ItemStack stack, TransformType transform, CallbackInfo ci) {
      if (transform == TransformType.FIRST_PERSON
         && owner == Minecraft.func_71410_x().field_71439_g
         && !HandOutlineRenderer.capturing()
         && stack == this.field_78453_b) {
         WeaponWispsModule.held(stack);
      }
   }
}
