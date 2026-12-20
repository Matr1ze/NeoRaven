package xyz.daikirai.via.modern;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.block.model.ItemTransformVec3f;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import org.lwjgl.opengl.GL11;

public final class ViaModernWeaponRenderer {
   private static final float RAD = (float) (Math.PI / 180.0);
   private static final String SPEAR_ID = "VB|Protocol1_21_11To1_21_9|id";
   private static final String BACKUP = "VB|Protocol1_21_11To1_21_9|backup";

   private ViaModernWeaponRenderer() {
   }

   public static boolean handles(ItemStack stack) {
      return ViaModernItemUsePhysics.isCrossbow(stack) || ViaModernItemUsePhysics.isSpear(stack);
   }

   public static boolean shouldRenderHand(EntityPlayer player, boolean left) {
      ItemStack main = player.func_70694_bm();
      ItemStack off = ViaOffhandState.get(player);
      if (player.func_71052_bv() <= 0 && !ViaOffhandState.using(player)) {
         return !left || !ViaModernItemUsePhysics.isChargedCrossbow(main);
      }

      boolean offUsing = ViaOffhandState.using(player);
      ItemStack active = offUsing ? off : player.func_71011_bu();
      return active == null || active.func_77973_b() != Items.field_151031_f && !ViaModernItemUsePhysics.isCrossbow(active)
         ? !left || offUsing || !ViaModernItemUsePhysics.isChargedCrossbow(off)
         : left == offUsing;
   }

   public static int spearSwingDuration(EntityPlayer player, int ordinary) {
      ItemStack stack = player.func_70694_bm();
      if (ViaOffhandBridge.active() && ViaModernItemUsePhysics.isSpear(stack)) {
         int[] duration = new int[]{13, 15, 17, 19, 19, 21, 23};
         int index = Math.max(0, Math.min(6, stack.func_77978_p().func_74762_e("VB|Protocol1_21_11To1_21_9|id") - 1296));
         NBTTagCompound backup = stack.func_77978_p().func_74775_l("VB|Protocol1_21_11To1_21_9|backup");
         int ticks = backup.func_150297_b("attack_animation", 10) ? backup.func_74775_l("attack_animation").func_74762_e("duration") : duration[index];
         if (player.func_70644_a(Potion.field_76422_e)) {
            ticks -= 1 + player.func_70660_b(Potion.field_76422_e).func_76458_c();
         } else if (player.func_70644_a(Potion.field_76419_f)) {
            ticks += 2 * (1 + player.func_70660_b(Potion.field_76419_f).func_76458_c());
         }

         return Math.max(1, ticks);
      } else {
         return ordinary;
      }
   }

   public static boolean using(EntityPlayer player, ItemStack stack, boolean left) {
      return stack != null
         && (
            left
               ? ViaOffhandState.using(player)
                  && ViaModernItemUsePhysics.sameSourceItem(ViaOffhandState.get(player), stack)
                  && ViaOffhandState.useTicks(player) > 0
               : !ViaOffhandState.using(player) && player.func_71052_bv() > 0 && ViaModernItemUsePhysics.sameSourceItem(player.func_71011_bu(), stack)
         );
   }

   static float elapsed(EntityPlayer player, ItemStack stack, boolean left, float partial) {
      if (!using(player, stack, left)) {
         return 0.0F;
      }

      int remaining = left ? ViaOffhandState.useTicks(player) : player.func_71052_bv();
      return Math.max(0.0F, ViaModernItemUsePhysics.continuousUseDuration(stack) - remaining + partial - 1.0F);
   }

   public static void renderFirstPerson(EntityPlayer player, ItemStack stack, boolean left, float equip, float swing, float partial) {
      int side = left ? -1 : 1;
      boolean using = using(player, stack, left);
      boolean spear = ViaModernItemUsePhysics.isSpear(stack);
      GlStateManager.func_179109_b(side * 0.56F, -0.52F - (spear && using ? 0.0F : equip * (spear ? 1.95F : 1.0F) * 0.6F), -0.72F);
      if (!spear) {
         boolean charged = ViaModernItemUsePhysics.isChargedCrossbow(stack);
         if (using && !charged) {
            float time = elapsed(player, stack, left, partial);
            float power = clamp(time / ViaModernItemModels.crossbowChargeDuration(stack));
            GlStateManager.func_179109_b(side * -0.4785682F, -0.094387F, 0.05731531F);
            GlStateManager.func_179114_b(-11.935F, 1.0F, 0.0F, 0.0F);
            GlStateManager.func_179114_b(side * 65.3F, 0.0F, 1.0F, 0.0F);
            GlStateManager.func_179114_b(side * -9.785F, 0.0F, 0.0F, 1.0F);
            if (power > 0.1F) {
               GlStateManager.func_179109_b(0.0F, (float)Math.sin((time - 0.1F) * 1.3F) * (power - 0.1F) * 0.004F, 0.0F);
            }

            GlStateManager.func_179109_b(0.0F, 0.0F, power * 0.04F);
            GlStateManager.func_179152_a(1.0F, 1.0F, 1.0F + power * 0.2F);
            GlStateManager.func_179114_b(side * -45.0F, 0.0F, 1.0F, 0.0F);
         } else {
            swing(side, swing);
            if (charged && swing < 0.001F && !left) {
               GlStateManager.func_179109_b(side * -0.641864F, 0.0F, 0.0F);
               GlStateManager.func_179114_b(side * 10.0F, 0.0F, 1.0F, 0.0F);
            }
         }
      } else if (using) {
         firstPersonUse(side, new ViaModernWeaponRenderer.SpearParams(stack, elapsed(player, stack, left, partial)));
      } else {
         firstPersonStab(side, swing);
      }

      renderModel(player, stack, left, false);
   }

   private static void swing(int side, float swing) {
      float root = (float)Math.sqrt(swing);
      GlStateManager.func_179109_b(
         side * -0.4F * (float)Math.sin(root * Math.PI), 0.2F * (float)Math.sin(root * Math.PI * 2.0), -0.2F * (float)Math.sin(swing * Math.PI)
      );
      GlStateManager.func_179114_b(side * (45.0F - (float)Math.sin(swing * swing * Math.PI) * 20.0F), 0.0F, 1.0F, 0.0F);
      float amount = (float)Math.sin(root * Math.PI);
      GlStateManager.func_179114_b(side * amount * -20.0F, 0.0F, 0.0F, 1.0F);
      GlStateManager.func_179114_b(amount * -80.0F, 1.0F, 0.0F, 0.0F);
      GlStateManager.func_179114_b(side * -45.0F, 0.0F, 1.0F, 0.0F);
   }

   private static void firstPersonStab(int side, float swing) {
      float prepare = inOutSine(progress(swing, 0.0F, 0.05F));
      float attack = outBack(progress(swing, 0.05F, 0.2F));
      float retract = inOutExpo(progress(swing, 0.4F, 1.0F));
      GlStateManager.func_179109_b(side * 0.1F * (prepare - attack), -0.075F * (prepare - retract), 0.65F * (prepare - attack));
      GlStateManager.func_179114_b(-70.0F * (prepare - retract), 1.0F, 0.0F, 0.0F);
      GlStateManager.func_179109_b(0.0F, 0.0F, -0.25F * (retract - attack));
   }

   private static void firstPersonUse(int side, ViaModernWeaponRenderer.SpearParams p) {
      GlStateManager.func_179109_b(
         side * (p.raise * 0.15F - p.end * 0.05F - p.sway * 0.1F + p.slow * 0.005F),
         -p.raise * 0.075F + p.middle * 0.075F + p.fast * 0.01F,
         p.start * 0.05F - p.end * 0.05F + p.slow * 0.005F
      );
      around(-65.0F * inOutBack(p.raise) - 35.0F * p.lower + 100.0F * p.back - 0.5F * p.fast, 1.0F, 0.0F, 0.0F, 0.0F, 0.1F, 0.0F);
      around(side * (90.0F * progress(p.raise, 0.5F, 0.55F) - 90.0F * p.sway - 2.0F * p.slow), 0.0F, 1.0F, 0.0F, side * 0.15F, 0.0F, 0.0F);
   }

   public static void renderThirdPerson(EntityPlayer player, ItemStack stack, boolean left, float partial) {
      if (ViaModernItemUsePhysics.isSpear(stack)) {
         float swing = left ? ViaOffhandState.swingProgress(player, partial) : player.func_70678_g(partial);
         float attack = square(progress(swing, 0.05F, 0.2F));
         float retract = inOutExpo(progress(swing, 0.4F, 1.0F));
         float forward = component(stack, "forward_movement", 0.38F);
         if (swing > 0.0F) {
            around(-70.0F * (attack - retract), 1.0F, 0.0F, 0.0F, 0.0F, -0.125F, 0.125F);
            GlStateManager.func_179109_b(0.0F, forward * (attack - retract), 0.0F);
         }

         if (using(player, stack, left)) {
            ViaModernWeaponRenderer.SpearParams p = new ViaModernWeaponRenderer.SpearParams(stack, elapsed(player, stack, left, partial));
            GlStateManager.func_179109_b(0.0F, 0.0F, -forward * (1.0F - outBack(1.0F - p.raise) - p.back));
            around(-70.0F * (p.raise - p.back) + 40.0F * (attack - retract), 1.0F, 0.0F, 0.0F, 0.0F, -0.03125F, 0.125F);
            around((left ? -1 : 1) * 90.0F * (p.raise - p.sway + 3.0F * retract + attack), 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.125F);
         }
      }

      renderModel(player, stack, left, true);
   }

   private static void renderModel(EntityPlayer player, ItemStack stack, boolean left, boolean third) {
      RenderItem renderer = Minecraft.func_71410_x().func_175599_af();
      IBakedModel base = renderer.func_175037_a().func_178089_a(stack);
      IBakedModel model = ViaModernItemModels.selectEntityModel(stack, player, renderer.func_175037_a().func_178083_a(), base);
      ItemTransformVec3f transform = model.func_177552_f().func_181688_b(third ? TransformType.THIRD_PERSON : TransformType.FIRST_PERSON);
      applyDisplay(transform, left, ViaModernItemUsePhysics.isCrossbow(stack), third);
      Minecraft.func_71410_x().func_110434_K().func_110577_a(TextureMap.field_110575_b);
      GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
      GlStateManager.func_179141_d();
      GlStateManager.func_179092_a(516, 0.1F);
      GlStateManager.func_179152_a(2.0F, 2.0F, 2.0F);
      renderLitModel(renderer, stack, model);
   }

   private static void renderLitModel(RenderItem renderer, ItemStack stack, IBakedModel model) {
      final boolean frontLit = ViaModernItemUsePhysics.isSpear(stack);
      final boolean lighting = frontLit && GL11.glIsEnabled(2896);
      withItemBlending(new Runnable() {
         @Override
         public void run() {
            ViaModernWeaponRenderer.withFrontLighting(frontLit, lighting, new Runnable() {
               @Override
               public void run() {
                  renderer.func_180454_a(stack, model);
               }
            });
         }
      });
   }

   static void withItemBlending(Runnable draw) {
      boolean blending = GL11.glIsEnabled(3042);
      int sourceRgb = GL11.glGetInteger(32969);
      int destinationRgb = GL11.glGetInteger(32968);
      int sourceAlpha = GL11.glGetInteger(32971);
      int destinationAlpha = GL11.glGetInteger(32970);
      GlStateManager.func_179147_l();
      OpenGlHelper.func_148821_a(770, 771, 1, 0);
      GlStateManager.func_179120_a(770, 771, 1, 0);

      try {
         draw.run();
      } finally {
         OpenGlHelper.func_148821_a(sourceRgb, destinationRgb, sourceAlpha, destinationAlpha);
         GlStateManager.func_179120_a(sourceRgb, destinationRgb, sourceAlpha, destinationAlpha);
         if (blending) {
            GlStateManager.func_179147_l();
         } else {
            GlStateManager.func_179084_k();
         }
      }
   }

   static void withFrontLighting(boolean frontLit, boolean lightingWasEnabled, Runnable draw) {
      if (frontLit) {
         GlStateManager.func_179140_f();
      }

      try {
         draw.run();
      } finally {
         if (frontLit && lightingWasEnabled) {
            GlStateManager.func_179145_e();
         }
      }
   }

   private static void applyDisplay(ItemTransformVec3f t, boolean left, boolean crossbow, boolean third) {
      float side = left ? -1.0F : 1.0F;
      GlStateManager.func_179109_b(side * t.field_178365_c.x, t.field_178365_c.y, t.field_178365_c.z);
      GlStateManager.func_179114_b(t.field_178364_b.x, 1.0F, 0.0F, 0.0F);
      GlStateManager.func_179114_b(crossbow ? side * t.field_178364_b.y : t.field_178364_b.y, 0.0F, 1.0F, 0.0F);
      GlStateManager.func_179114_b(crossbow ? (left ? -t.field_178364_b.z - 90.0F : t.field_178364_b.z) : t.field_178364_b.z, 0.0F, 0.0F, 1.0F);
      GlStateManager.func_179152_a(t.field_178363_d.x, t.field_178363_d.y, t.field_178363_d.z);
   }

   public static void pose(ModelBiped model, EntityPlayer player, float partial) {
      ItemStack right = player.func_70694_bm();
      ItemStack left = ViaOffhandState.get(player);
      if (ViaModernItemUsePhysics.isSpear(right)) {
         spearArm(model, player, right, false, partial);
      }

      if (ViaModernItemUsePhysics.isSpear(left)) {
         spearArm(model, player, left, true, partial);
      }

      boolean offUsing = ViaOffhandState.using(player);
      if (ViaModernItemUsePhysics.isCrossbow(offUsing ? left : right) && using(player, offUsing ? left : right, offUsing)) {
         crossbowArms(
            model,
            offUsing,
            true,
            elapsed(player, offUsing ? left : right, offUsing, partial),
            ViaModernItemModels.crossbowChargeDuration(offUsing ? left : right)
         );
      } else if (!player.func_71039_bw() && !offUsing && player.func_70678_g(partial) == 0.0F) {
         if (ViaModernItemUsePhysics.isChargedCrossbow(right)) {
            crossbowArms(model, false, false, 0.0F, 1.0F);
         } else if (ViaModernItemUsePhysics.isChargedCrossbow(left)) {
            crossbowArms(model, true, false, 0.0F, 1.0F);
         }
      }
   }

   private static void crossbowArms(ModelBiped model, boolean left, boolean charging, float ticks, float duration) {
      ModelRenderer holding = left ? model.field_178724_i : model.field_178723_h;
      ModelRenderer other = left ? model.field_178723_h : model.field_178724_i;
      int side = left ? -1 : 1;
      if (charging) {
         holding.field_78796_g = side * -0.8F;
         holding.field_78795_f = -0.97079635F;
         float p = clamp(ticks / duration);
         other.field_78796_g = side * (0.4F + 0.45F * p);
         other.field_78795_f = holding.field_78795_f + ((float) (-Math.PI / 2) - holding.field_78795_f) * p;
      } else {
         holding.field_78796_g = side * -0.3F + model.field_78116_c.field_78796_g;
         other.field_78796_g = side * 0.6F + model.field_78116_c.field_78796_g;
         holding.field_78795_f = (float) (-Math.PI / 2) + model.field_78116_c.field_78795_f + 0.1F;
         other.field_78795_f = -1.5F + model.field_78116_c.field_78795_f;
      }
   }

   private static void spearArm(ModelBiped model, EntityPlayer player, ItemStack stack, boolean left, float partial) {
      ModelRenderer arm = left ? model.field_178724_i : model.field_178723_h;
      int side = left ? -1 : 1;
      arm.field_78796_g = Math.max((float) (-Math.PI / 3), Math.min((float) (Math.PI / 3), -0.1F * side + model.field_78116_c.field_78796_g));
      float x = (float) (-Math.PI / 2) + model.field_78116_c.field_78795_f + 0.8F;
      if (ViaElytraState.flying(player) || ViaSwimmingVisuals.amount(player, partial) > 0.0F) {
         x -= 0.9599311F;
      }

      arm.field_78795_f = Math.max((float) (-Math.PI * 2.0 / 3.0), Math.min((float) (Math.PI / 6), x));
      float swing = left ? ViaOffhandState.swingProgress(player, partial) : player.func_70678_g(partial);
      if (swing > 0.0F) {
         arm.field_78796_g = arm.field_78796_g - model.field_78115_e.field_78796_g;
         arm.field_78808_h = 0.0F;
         arm.field_78795_f = arm.field_78795_f
            + (float) (Math.PI / 180.0)
               * (
                  90.0F * inOutSine(progress(swing, 0.0F, 0.05F))
                     - 120.0F * square(progress(swing, 0.05F, 0.2F))
                     + 30.0F * inOutExpo(progress(swing, 0.4F, 1.0F))
               );
      }

      if (using(player, stack, left)) {
         ViaModernWeaponRenderer.SpearParams p = new ViaModernWeaponRenderer.SpearParams(stack, elapsed(player, stack, left, partial));
         arm.field_78796_g = arm.field_78796_g - side * p.fast * (float) (Math.PI / 180.0) * p.intensity;
         arm.field_78808_h = arm.field_78808_h - side * p.slow * (float) (Math.PI / 180.0) * p.intensity * 0.5F;
         arm.field_78795_f = arm.field_78795_f
            + (float) (Math.PI / 180.0)
               * (-40.0F * p.start + 30.0F * p.middle - 20.0F * p.end + 20.0F * p.lower + 10.0F * p.back + 0.6F * p.slow * p.intensity);
      }
   }

   private static void around(float angle, float x, float y, float z, float px, float py, float pz) {
      GlStateManager.func_179109_b(px, py, pz);
      GlStateManager.func_179114_b(angle, x, y, z);
      GlStateManager.func_179109_b(-px, -py, -pz);
   }

   private static NBTTagCompound kinetic(ItemStack stack) {
      NBTTagCompound root = stack.func_77978_p();
      NBTTagCompound backup = root == null ? null : root.func_74775_l("VB|Protocol1_21_11To1_21_9|backup");
      return backup != null && backup.func_150297_b("kinetic_weapon", 10) ? backup.func_74775_l("kinetic_weapon") : null;
   }

   private static float component(ItemStack stack, String key, float fallback) {
      NBTTagCompound kinetic = kinetic(stack);
      float value = kinetic != null && kinetic.func_150297_b(key, 99) ? kinetic.func_74760_g(key) : fallback;
      return Float.isFinite(value) && value >= 0.0F ? value : fallback;
   }

   private static float conditionDuration(ItemStack stack, String key, float fallback) {
      NBTTagCompound kinetic = kinetic(stack);
      if (kinetic == null) {
         return fallback;
      } else {
         return !kinetic.func_150297_b(key, 10) ? 0.0F : Math.max(0, kinetic.func_74775_l(key).func_74762_e("max_duration_ticks"));
      }
   }

   static float progress(float value, float start, float end) {
      return end == start ? (value >= end ? 1.0F : 0.0F) : clamp((value - start) / (end - start));
   }

   private static float clamp(float p) {
      return Math.max(0.0F, Math.min(1.0F, p));
   }

   private static float square(float p) {
      return p * p;
   }

   private static float inOutSine(float p) {
      return -((float)Math.cos(Math.PI * p) - 1.0F) / 2.0F;
   }

   private static float outBack(float p) {
      float q = p - 1.0F;
      return 1.0F + 2.70158F * q * q * q + 1.70158F * q * q;
   }

   private static float inOutBack(float p) {
      float c = 2.5949094F;
      return p < 0.5F ? square(2.0F * p) * ((c + 1.0F) * 2.0F * p - c) / 2.0F : (square(2.0F * p - 2.0F) * ((c + 1.0F) * (p * 2.0F - 2.0F) + c) + 2.0F) / 2.0F;
   }

   private static float inOutExpo(float p) {
      return p == 0.0F || p == 1.0F
         ? p
         : (p < 0.5F ? (float)Math.pow(2.0, 20.0F * p - 10.0F) / 2.0F : (2.0F - (float)Math.pow(2.0, -20.0F * p + 10.0F)) / 2.0F);
   }

   private static float outCubic(float p) {
      return 1.0F - (float)Math.pow(1.0F - p, 3.0);
   }

   private static float outCirc(float p) {
      return (float)Math.sqrt(1.0F - square(p - 1.0F));
   }

   private static float inCirc(float p) {
      return 1.0F - (float)Math.sqrt(1.0F - square(p));
   }

   private static float inOutElastic(float p) {
      if (p != 0.0F && p != 1.0F) {
         double wave = Math.sin((20.0F * p - 11.125F) * (Math.PI * 4.0 / 9.0));
         return p < 0.5F ? (float)(-Math.pow(2.0, 20.0F * p - 10.0F) * wave / 2.0) : (float)(Math.pow(2.0, -20.0F * p + 10.0F) * wave / 2.0 + 1.0);
      } else {
         return p;
      }
   }

   static final class SpearParams {
      final float raise;
      final float start;
      final float middle;
      final float end;
      final float sway;
      final float lower;
      final float back;
      final float intensity;
      final float slow;
      final float fast;

      SpearParams(ItemStack stack, float ticks) {
         int id = stack.func_77978_p().func_74762_e("VB|Protocol1_21_11To1_21_9|id") - 1296;
         int[] delays = new int[]{15, 14, 13, 12, 14, 10, 8};
         int[] dismounts = new int[]{100, 90, 80, 50, 70, 60, 50};
         int[] knockbacks = new int[]{200, 180, 165, 135, 170, 130, 110};
         int[] damages = new int[]{300, 275, 250, 225, 275, 200, 175};
         id = Math.max(0, Math.min(6, id));
         float delay = ViaModernWeaponRenderer.component(stack, "delay_ticks", delays[id]);
         float dismount = ViaModernWeaponRenderer.conditionDuration(stack, "dismount_conditions", dismounts[id]) + delay;
         float knockback = ViaModernWeaponRenderer.conditionDuration(stack, "knockback_conditions", knockbacks[id]) + delay;
         float damage = ViaModernWeaponRenderer.conditionDuration(stack, "damage_conditions", damages[id]) + delay;
         this.raise = ViaModernWeaponRenderer.progress(ticks, 0.0F, delay);
         this.start = ViaModernWeaponRenderer.progress(this.raise, 0.0F, 0.5F);
         this.middle = ViaModernWeaponRenderer.progress(this.raise, 0.5F, 0.8F);
         this.end = ViaModernWeaponRenderer.progress(this.raise, 0.8F, 1.0F);
         this.sway = ViaModernWeaponRenderer.progress(ticks, dismount - 20.0F, dismount);
         this.lower = ViaModernWeaponRenderer.outCubic(
            ViaModernWeaponRenderer.inOutElastic(ViaModernWeaponRenderer.progress(ticks - 20.0F, knockback - 40.0F, knockback))
         );
         this.back = ViaModernWeaponRenderer.progress(ticks, damage - 5.0F, damage);
         this.intensity = 2.0F * ViaModernWeaponRenderer.outCirc(this.sway) - 2.0F * ViaModernWeaponRenderer.inCirc(this.back);
         this.slow = (float)Math.sin(ticks * 19.0F * (float) (Math.PI / 180.0)) * this.intensity;
         this.fast = (float)Math.sin(ticks * 30.0F * (float) (Math.PI / 180.0)) * this.intensity;
      }
   }
}
