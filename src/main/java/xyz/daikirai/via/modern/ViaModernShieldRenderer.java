package xyz.daikirai.via.modern;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.ItemTransformVec3f;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

public final class ViaModernShieldRenderer {
   private static final float MODEL_UNIT = 0.0625F;
   private static final ResourceLocation TEXTURE = new ResourceLocation("boop", "textures/entity/shield_base_nopattern.png");
   private static ViaModernShieldRenderer.ModelShield model;

   private ViaModernShieldRenderer() {
   }

   public static void renderFirstPerson(EntityPlayer player, ItemStack shield, boolean leftHand, boolean blocking, float equipProgress, float swingProgress) {
      int side = leftHand ? -1 : 1;
      if (!blocking) {
         float swingRoot = MathHelper.func_76129_c(swingProgress);
         float x = -0.4F * MathHelper.func_76126_a(swingRoot * (float) Math.PI);
         float y = 0.2F * MathHelper.func_76126_a(swingRoot * (float) (Math.PI * 2));
         float z = -0.2F * MathHelper.func_76126_a(swingProgress * (float) Math.PI);
         GlStateManager.func_179109_b(side * x, y, z);
      }

      GlStateManager.func_179109_b(side * 0.56F, -0.52F - equipProgress * 0.6F, -0.72F);
      if (!blocking) {
         float swingSquared = MathHelper.func_76126_a(swingProgress * swingProgress * (float) Math.PI);
         float swingRoot = MathHelper.func_76126_a(MathHelper.func_76129_c(swingProgress) * (float) Math.PI);
         GlStateManager.func_179114_b(side * (45.0F - swingSquared * 20.0F), 0.0F, 1.0F, 0.0F);
         GlStateManager.func_179114_b(side * swingRoot * -20.0F, 0.0F, 0.0F, 1.0F);
         GlStateManager.func_179114_b(swingRoot * -80.0F, 1.0F, 0.0F, 0.0F);
         GlStateManager.func_179114_b(side * -45.0F, 0.0F, 1.0F, 0.0F);
      }

      if (blocking) {
         applyTransform(0.0F, 180.0F, -5.0F, firstPersonTranslationX(leftHand, true), 5.0F, -11.0F, 1.25F);
      } else {
         applyTransform(0.0F, 180.0F, 5.0F, firstPersonTranslationX(leftHand, false), leftHand ? 0.0F : 2.0F, -10.0F, 1.25F);
      }

      renderModel(player, shield);
   }

   public static void renderThirdPerson(EntityLivingBase entity, ItemStack shield, boolean leftHand) {
      boolean blocking = isActivelyBlocking(entity, shield);
      if (blocking) {
         if (leftHand) {
            applyTransform(45.0F, -155.0F, 0.0F, -11.51F, 7.0F, 2.5F, 1.0F);
         } else {
            applyTransform(45.0F, 155.0F, 0.0F, -3.49F, 11.0F, -2.0F, 1.0F);
         }
      } else if (leftHand) {
         applyTransform(0.0F, -90.0F, 0.0F, -10.0F, 6.0F, 12.0F, 1.0F);
      } else {
         applyTransform(0.0F, 90.0F, 0.0F, 10.0F, 6.0F, -4.0F, 1.0F);
      }

      renderModel(entity, shield);
   }

   public static boolean isActivelyBlocking(EntityLivingBase entity, ItemStack shield) {
      if (!(entity instanceof EntityPlayer)) {
         return false;
      }

      EntityPlayer player = (EntityPlayer)entity;
      ItemStack active = ViaOffhandState.using(player) ? ViaOffhandState.useStack(player) : player.func_71011_bu();
      return (ViaOffhandState.using(player) ? ViaOffhandState.useTicks(player) : player.func_71052_bv()) > 0
         && active != null
         && ViaModernItemUsePhysics.isShield(active)
         && (active == shield || ItemStack.func_77989_b(active, shield));
   }

   private static void applyTransform(
      float rotationX, float rotationY, float rotationZ, float translationX, float translationY, float translationZ, float scale
   ) {
      GlStateManager.func_179109_b(translationX * 0.0625F, translationY * 0.0625F, translationZ * 0.0625F);
      GlStateManager.func_179114_b(rotationX, 1.0F, 0.0F, 0.0F);
      GlStateManager.func_179114_b(rotationY, 0.0F, 1.0F, 0.0F);
      GlStateManager.func_179114_b(rotationZ, 0.0F, 0.0F, 1.0F);
      GlStateManager.func_179152_a(scale, scale, scale);
   }

   static float firstPersonTranslationX(boolean leftHand, boolean blocking) {
      return blocking ? (leftHand ? 5.0F : -15.0F) : (leftHand ? 10.0F : -10.0F);
   }

   private static void renderModel(EntityLivingBase entity, ItemStack shield) {
      renderDirectModel();
   }

   public static void renderDirectModel() {
      if (model == null) {
         model = new ViaModernShieldRenderer.ModelShield();
      }

      boolean culling = GL11.glIsEnabled(2884);
      GlStateManager.func_179094_E();

      try {
         GlStateManager.func_179109_b(-0.5F, -0.5F, -0.5F);
         Minecraft.func_71410_x().func_110434_K().func_110577_a(TEXTURE);
         GlStateManager.func_179129_p();
         GlStateManager.func_179152_a(1.0F, -1.0F, -1.0F);
         GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
         model.plate.func_78785_a(0.0625F);
         model.handle.func_78785_a(0.0625F);
      } finally {
         GlStateManager.func_179121_F();
         if (culling) {
            GlStateManager.func_179089_o();
         } else {
            GlStateManager.func_179129_p();
         }

         Minecraft.func_71410_x().func_110434_K().func_110577_a(TextureMap.field_110575_b);
      }
   }

   public static void renderGui(int x, int y, float z, ItemTransformVec3f transform) {
      GlStateManager.func_179094_E();

      try {
         GlStateManager.func_179091_B();
         GlStateManager.func_179141_d();
         GlStateManager.func_179092_a(516, 0.1F);
         GlStateManager.func_179147_l();
         GlStateManager.func_179112_b(770, 771);
         GlStateManager.func_179140_f();
         GlStateManager.func_179109_b(x + 8.0F, y + 8.0F, 100.0F + z);
         GlStateManager.func_179152_a(16.0F, -16.0F, 16.0F);
         GlStateManager.func_179109_b(transform.field_178365_c.x, transform.field_178365_c.y, transform.field_178365_c.z);
         GlStateManager.func_179114_b(transform.field_178364_b.x, 1.0F, 0.0F, 0.0F);
         GlStateManager.func_179114_b(transform.field_178364_b.y, 0.0F, 1.0F, 0.0F);
         GlStateManager.func_179114_b(transform.field_178364_b.z, 0.0F, 0.0F, 1.0F);
         GlStateManager.func_179152_a(transform.field_178363_d.x, transform.field_178363_d.y, transform.field_178363_d.z);
         renderDirectModel();
      } finally {
         GlStateManager.func_179118_c();
         GlStateManager.func_179101_C();
         GlStateManager.func_179140_f();
         GlStateManager.func_179121_F();
      }
   }

   public static void handAnchor(boolean leftHand) {
      GlStateManager.func_179114_b(-90.0F, 1.0F, 0.0F, 0.0F);
      GlStateManager.func_179114_b(180.0F, 0.0F, 1.0F, 0.0F);
      GlStateManager.func_179109_b(leftHand ? -0.0625F : 0.0625F, 0.125F, -0.625F);
   }

   private static final class ModelShield extends ModelBase {
      final ModelRenderer plate;
      final ModelRenderer handle;

      ModelShield() {
         this.field_78090_t = this.field_78089_u = 64;
         this.plate = new ModelRenderer(this, 0, 0);
         this.plate.func_78787_b(64, 64);
         this.plate.func_78789_a(-6.0F, -11.0F, -2.0F, 12, 22, 1);
         this.handle = new ModelRenderer(this, 26, 0);
         this.handle.func_78787_b(64, 64);
         this.handle.func_78789_a(-1.0F, -3.0F, -1.0F, 2, 6, 6);
      }
   }
}
