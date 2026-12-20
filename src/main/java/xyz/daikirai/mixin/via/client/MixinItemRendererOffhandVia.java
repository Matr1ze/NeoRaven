package xyz.daikirai.mixin.via.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.gui.BlockAnimationChatEditor;
import xyz.daikirai.via.modern.ViaModernItemUsePhysics;
import xyz.daikirai.via.modern.ViaModernShieldRenderer;
import xyz.daikirai.via.modern.ViaModernWeaponRenderer;
import xyz.daikirai.via.modern.ViaOffhandBridge;
import xyz.daikirai.via.modern.ViaOffhandState;
import xyz.daikirai.via.modern.ViaSpyglass;

@Mixin(ItemRenderer.class)
public abstract class MixinItemRendererOffhandVia {
   @Shadow
   private Minecraft field_78455_a;
   @Shadow
   private ItemStack field_78453_b;
   @Shadow
   private float field_78454_c;
   @Shadow
   private float field_78451_d;
   @Unique
   private ItemStack boop$offhandToRender;
   @Unique
   private float boop$offhandEquipped;
   @Unique
   private float boop$previousOffhandEquipped;
   @Unique
   private Object boop$offhandWorld;
   @Unique
   private AbstractClientPlayer boop$offhandOwner;

   @Invoker("transformFirstPersonItem")
   protected abstract void boop$offhandTransform(float var1, float var2);

   @Invoker("performDrinking")
   protected abstract void boop$offhandDrink(AbstractClientPlayer var1, float var2);

   @Invoker("doBlockTransformations")
   protected abstract void boop$offhandBlock();

   @Invoker("doBowTransformations")
   protected abstract void boop$offhandBow(float var1, AbstractClientPlayer var2);

   @Invoker("rotateArroundXAndY")
   protected abstract void boop$shieldViewRotation(float var1, float var2);

   @Invoker("setLightMapFromPlayer")
   protected abstract void boop$shieldLight(AbstractClientPlayer var1);

   @Invoker("rotateWithPlayerRotations")
   protected abstract void boop$shieldPlayerRotation(EntityPlayerSP var1, float var2);

   @Inject(method = "renderItemInFirstPerson", at = @At("HEAD"), cancellable = true, require = 1, expect = 1, allow = 1)
   private void boop$renderUnfairMainShield(float partialTicks, CallbackInfo callback) {
      if (ViaSpyglass.firstPerson(this.field_78455_a)) {
         callback.cancel();
      } else if (ViaOffhandBridge.active()
         && this.field_78455_a != null
         && this.field_78455_a.field_71439_g != null
         && (
            ViaModernItemUsePhysics.isShield(this.field_78453_b)
               || ViaModernWeaponRenderer.handles(this.field_78453_b)
               || !ViaModernWeaponRenderer.shouldRenderHand(this.field_78455_a.field_71439_g, false)
         )) {
         EntityPlayerSP player = this.field_78455_a.field_71439_g;
         this.boop$shieldViewRotation(
            player.field_70127_C + (player.field_70125_A - player.field_70127_C) * partialTicks,
            player.field_70126_B + (player.field_70177_z - player.field_70126_B) * partialTicks
         );
         this.boop$shieldLight(player);
         this.boop$shieldPlayerRotation(player, partialTicks);
         GlStateManager.func_179091_B();
         GlStateManager.func_179094_E();

         try {
            boolean blocking = !ViaOffhandState.using(player) && ViaModernShieldRenderer.isActivelyBlocking(player, this.field_78453_b);
            float equip = 1.0F - (this.field_78451_d + (this.field_78454_c - this.field_78451_d) * partialTicks);
            if (ViaModernWeaponRenderer.shouldRenderHand(player, false)) {
               if (ViaModernWeaponRenderer.handles(this.field_78453_b)) {
                  ViaModernWeaponRenderer.renderFirstPerson(player, this.field_78453_b, false, equip, player.func_70678_g(partialTicks), partialTicks);
               } else {
                  ViaModernShieldRenderer.renderFirstPerson(
                     player, this.field_78453_b, false, blocking, equip, blocking ? 0.0F : player.func_70678_g(partialTicks)
                  );
               }
            }
         } finally {
            GlStateManager.func_179121_F();
            GlStateManager.func_179101_C();
            RenderHelper.func_74518_a();
         }

         this.boop$renderOffhand(partialTicks, callback);
         callback.cancel();
      }
   }

   @Inject(method = "updateEquippedItem", at = @At("HEAD"), require = 1, expect = 1, allow = 1)
   private void boop$updateOffhandEquip(CallbackInfo callback) {
      this.boop$previousOffhandEquipped = this.boop$offhandEquipped;
      if (ViaOffhandBridge.active() && this.field_78455_a != null && this.field_78455_a.field_71439_g != null) {
         if (this.boop$offhandOwner != this.field_78455_a.field_71439_g || this.boop$offhandWorld != this.field_78455_a.field_71441_e) {
            this.boop$offhandToRender = null;
            this.boop$offhandEquipped = this.boop$previousOffhandEquipped = 0.0F;
            this.boop$offhandOwner = this.field_78455_a.field_71439_g;
            this.boop$offhandWorld = this.field_78455_a.field_71441_e;
         }

         ItemStack stack = ViaOffhandState.get(this.field_78455_a.field_71439_g);
         boolean same = this.boop$offhandToRender == stack
            || this.boop$offhandToRender != null
               && stack != null
               && this.boop$offhandToRender.func_77969_a(stack)
               && ItemStack.func_77970_a(this.boop$offhandToRender, stack);
         if (same) {
            this.boop$offhandToRender = stack;
         }

         float change = (same ? 1.0F : 0.0F) - this.boop$offhandEquipped;
         this.boop$offhandEquipped = this.boop$offhandEquipped + Math.max(-0.4F, Math.min(0.4F, change));
         if (this.boop$offhandEquipped < 0.1F) {
            this.boop$offhandToRender = stack;
         }
      } else {
         this.boop$offhandToRender = null;
         this.boop$offhandEquipped = this.boop$previousOffhandEquipped = 0.0F;
         this.boop$offhandOwner = null;
         this.boop$offhandWorld = null;
      }
   }

   @Redirect(
      method = "renderItemInFirstPerson",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/AbstractClientPlayer;getItemInUseCount()I"),
      require = 1,
      expect = 1,
      allow = 1
   )
   private int boop$mainHandUseCount(AbstractClientPlayer player) {
      if (ViaOffhandBridge.active() && ViaOffhandState.using(player)) {
         return 0;
      } else {
         return BlockAnimationChatEditor.previewsSword(this.field_78455_a, this.field_78453_b) ? 1 : player.func_71052_bv();
      }
   }

   @Inject(method = "renderItemInFirstPerson", at = @At("TAIL"), require = 1, expect = 1, allow = 1)
   private void boop$renderOffhand(float partialTicks, CallbackInfo callback) {
      if (ViaOffhandBridge.active()
         && this.field_78455_a != null
         && this.field_78455_a.field_71439_g != null
         && this.boop$offhandOwner == this.field_78455_a.field_71439_g
         && this.boop$offhandWorld == this.field_78455_a.field_71441_e
         && this.field_78455_a.field_71474_y.field_74320_O == 0
         && !this.field_78455_a.field_71439_g.func_175149_v()
         && ViaModernWeaponRenderer.shouldRenderHand(this.field_78455_a.field_71439_g, true)) {
         ItemStack stack = this.boop$offhandToRender;
         if (stack != null) {
            ItemStack saved = this.field_78453_b;
            boolean culling = GL11.glIsEnabled(2884);
            GlStateManager.func_179091_B();
            RenderHelper.func_74519_b();
            GlStateManager.func_179094_E();

            try {
               this.field_78453_b = stack;
               GlStateManager.func_179129_p();
               float equip = 1.0F - (this.boop$previousOffhandEquipped + (this.boop$offhandEquipped - this.boop$previousOffhandEquipped) * partialTicks);
               boolean using = ViaOffhandState.using(this.field_78455_a.field_71439_g) && ViaOffhandState.get(this.field_78455_a.field_71439_g) == stack;
               if (!ViaModernItemUsePhysics.isShield(stack)) {
                  if (!ViaModernWeaponRenderer.handles(stack)) {
                     GlStateManager.func_179152_a(-1.0F, 1.0F, 1.0F);
                     EnumAction action = ViaModernItemUsePhysics.isShield(stack) ? EnumAction.BLOCK : stack.func_77975_n();
                     if (using && (action == EnumAction.EAT || action == EnumAction.DRINK)) {
                        this.boop$offhandDrink(this.field_78455_a.field_71439_g, partialTicks);
                     }

                     this.boop$offhandTransform(equip, using ? 0.0F : ViaOffhandState.swingProgress(this.field_78455_a.field_71439_g, partialTicks));
                     if (using && action == EnumAction.BLOCK) {
                        this.boop$offhandBlock();
                     } else if (using && action == EnumAction.BOW) {
                        this.boop$offhandBow(partialTicks, this.field_78455_a.field_71439_g);
                     }

                     ((ItemRenderer)(Object)this).func_178099_a(this.field_78455_a.field_71439_g, stack, TransformType.FIRST_PERSON);
                     return;
                  }

                  ViaModernWeaponRenderer.renderFirstPerson(
                     this.field_78455_a.field_71439_g,
                     stack,
                     true,
                     equip,
                     ViaOffhandState.swingProgress(this.field_78455_a.field_71439_g, partialTicks),
                     partialTicks
                  );
                  return;
               }

               ViaModernShieldRenderer.renderFirstPerson(
                  this.field_78455_a.field_71439_g,
                  stack,
                  true,
                  using,
                  equip,
                  using ? 0.0F : ViaOffhandState.swingProgress(this.field_78455_a.field_71439_g, partialTicks)
               );
            } finally {
               this.field_78453_b = saved;
               GlStateManager.func_179121_F();
               if (culling) {
                  GlStateManager.func_179089_o();
               } else {
                  GlStateManager.func_179129_p();
               }

               GlStateManager.func_179101_C();
               RenderHelper.func_74518_a();
            }
         }
      }
   }
}
