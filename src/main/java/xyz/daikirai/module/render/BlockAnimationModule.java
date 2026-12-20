package xyz.daikirai.module.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.MathHelper;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PlayerUtils;

public final class BlockAnimationModule extends VisualModule {
   public static final int V18 = 0;
   public static final int V17 = 1;
   public static final int SLIDE = 2;
   public static final int XIV = 3;
   public static final int EXHIBITION = 4;
   public static final int OLD_EXHIBITION = 5;
   public static final int WINGY = 6;
   private static final float PI = (float) Math.PI;
   public static volatile BlockAnimationModule instance;
   public final SliderSetting mode = this.mode("Mode", 2, "1.8", "1.7", "Slide", "XIV", "Exhibition", "Old Exhibition", "Wingy");
   public final ButtonSetting slowDown = this.toggle("Slow animation down", false);
   public final SliderSetting slowStrength = this.slider("Slow down strength", 5.0, 1.0, 15.0, 1.0, "");
   public final ButtonSetting alwaysTranslate = this.toggle("Always translate", false);
   public final SliderSetting posX = this.slider("X Position", 0.0, -1.5, 1.0, 0.025, "");
   public final SliderSetting posY = this.slider("Y Position", 0.0, -0.5, 1.0, 0.025, "");
   public final SliderSetting itemScale = this.slider("Scale", 1.0, 0.1, 3.0, 0.025, "x");

   public BlockAnimationModule(int key) {
      super("Block Animation", key);
      this.slowStrength.nestInOnyx(this.slowDown, "Slow down strength");
      instance = this;
   }

   public static BlockAnimationModule active() {
      BlockAnimationModule m = instance;
      return m != null && m.isEnabled() ? m : null;
   }

   public int style() {
      return (int)Math.round(this.mode.getInput());
   }

   public boolean slowDown() {
      return this.slowDown.isToggled();
   }

   public int slowTicks() {
      return 10 + (int)Math.round(this.slowStrength.getInput());
   }

   public static void swingWhileBlocking(Minecraft minecraft) {
      if (active() != null) {
         EntityPlayerSP player = minecraft.field_71439_g;
         if (player != null && player.func_70632_aY()) {
            PlayerUtils.restartSwing();
         }
      }
   }

   public void translate() {
      float x = (float)this.posX.getInput();
      float y = (float)this.posY.getInput();
      if (x != 0.0F || y != 0.0F) {
         GlStateManager.func_179109_b(x, y, 0.0F);
      }
   }

   public float scale() {
      return (float)this.itemScale.getInput();
   }

   public float equipArg(float equip) {
      switch (this.style()) {
         case 1:
            return equip - 0.3F;
         case 2:
            return 0.0F;
         case 3:
         default:
            return equip;
         case 4:
         case 5:
            return equip / 2.0F;
      }
   }

   public float swingArg(float swing) {
      int s = this.style();
      return s != 1 && s != 6 ? 0.0F : swing;
   }

   public void beforeTransform(float swing) {
      float k = MathHelper.func_76126_a(MathHelper.func_76129_c(swing) * (float) Math.PI);
      switch (this.style()) {
         case 4:
            GlStateManager.func_179109_b(-0.1F, 0.15F, 0.0F);
            break;
         case 5:
            GlStateManager.func_179109_b(-0.1F, 0.1F, 0.0F);
            break;
         case 6:
            GlStateManager.func_179109_b(0.1F, 0.1F, 0.1F);
            GlStateManager.func_179114_b(-k * 30.0F, -8.0F, -0.2F, 9.0F);
      }
   }

   public void afterTransform(float swing) {
      float k = MathHelper.func_76126_a(MathHelper.func_76129_c(swing) * (float) Math.PI);
      switch (this.style()) {
         case 4:
            GlStateManager.func_179114_b(-k * 45.0F / 1.5F, k / 1.5F, 0.0F, 9.0F);
            GlStateManager.func_179114_b(-k * 55.0F, 1.0F, k / 2.0F, 0.0F);
            break;
         case 5:
            GlStateManager.func_179114_b(-k * 40.0F / 2.0F, k / 2.0F, 0.0F, 9.0F);
            GlStateManager.func_179114_b(-k * 30.0F, 1.0F, k / 2.0F, 0.0F);
      }
   }

   public void afterPose(float swing) {
      float k = MathHelper.func_76126_a(MathHelper.func_76129_c(swing) * (float) Math.PI);
      switch (this.style()) {
         case 2:
            GlStateManager.func_179109_b(-0.05F, 0.0F, 0.35F);
            GlStateManager.func_179114_b(-k * 60.0F / 2.0F, -15.0F, 0.0F, 9.0F);
            GlStateManager.func_179114_b(-k * 70.0F, 1.0F, -0.4F, 0.0F);
            break;
         case 3:
            float t = MathHelper.func_76126_a(swing * swing * (float) Math.PI);
            GlStateManager.func_179114_b(-t * 20.0F, 0.0F, 1.0F, 0.0F);
            GlStateManager.func_179114_b(-k * 20.0F, 0.0F, 0.0F, 1.0F);
            GlStateManager.func_179114_b(-k * 80.0F, 1.0F, 0.0F, 0.0F);
      }
   }
}
