package xyz.daikirai.module.player;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.MathHelper;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.MathUtils;
import xyz.daikirai.util.PlayerUtils;

public class AntiAFKModule extends Module {
   public static AntiAFKModule instance;
   public static SliderSetting afkMode;
   public static SliderSetting spinMode;
   public static SliderSetting minDelay;
   public static SliderSetting maxDelay;
   public static ButtonSetting jump;
   public static ButtonSetting jumpOnlyWhenCollided;
   public static ButtonSetting randomClicks;
   public static ButtonSetting swapItem;
   public static ButtonSetting randomizeDelta;
   public static ButtonSetting randomizePitch;
   public static AntiAFKModule.Afk afk = AntiAFKModule.Afk.Shuffle;
   public static AntiAFKModule.Spin spin = AntiAFKModule.Spin.None;
   public static boolean flip;
   private int ticks;

   public AntiAFKModule(int key) {
      super("AntiAFK", Category.player, key);
      instance = this;
   }

   @Override
   public void link() {
      afkMode = (SliderSetting)ModuleManager.setting(this, "AFK");
      jump = (ButtonSetting)ModuleManager.setting(this, "Jump");
      jumpOnlyWhenCollided = (ButtonSetting)ModuleManager.setting(this, "Jump only when collided");
      randomClicks = (ButtonSetting)ModuleManager.setting(this, "Random clicks");
      swapItem = (ButtonSetting)ModuleManager.setting(this, "Swap item");
      spinMode = (SliderSetting)ModuleManager.setting(this, "Spin");
      randomizeDelta = (ButtonSetting)ModuleManager.setting(this, "Randomize delta");
      randomizePitch = (ButtonSetting)ModuleManager.setting(this, "Randomize pitch");
      minDelay = (SliderSetting)ModuleManager.setting(this, "Minimum delay ticks");
      maxDelay = (SliderSetting)ModuleManager.setting(this, "Maximum delay ticks");
   }

   public static void pressKeys() {
      Minecraft mc = Minecraft.func_71410_x();
      switch (afk) {
         case Shuffle:
            KeyBinding.func_74510_a(mc.field_71474_y.field_74366_z.func_151463_i(), flip);
            KeyBinding.func_74510_a(mc.field_71474_y.field_74370_x.func_151463_i(), !flip);
            break;
         case Forward:
            KeyBinding.func_74510_a(mc.field_71474_y.field_74351_w.func_151463_i(), true);
            break;
         case Backward:
            KeyBinding.func_74510_a(mc.field_71474_y.field_74368_y.func_151463_i(), true);
            break;
         case Wander:
            if (flip) {
               KeyBinding.func_74510_a(mc.field_71474_y.field_74351_w.func_151463_i(), MathUtils.RANDOM.nextBoolean());
               KeyBinding.func_74510_a(mc.field_71474_y.field_74366_z.func_151463_i(), MathUtils.RANDOM.nextBoolean());
            } else {
               KeyBinding.func_74510_a(mc.field_71474_y.field_74368_y.func_151463_i(), MathUtils.RANDOM.nextBoolean());
               KeyBinding.func_74510_a(mc.field_71474_y.field_74370_x.func_151463_i(), MathUtils.RANDOM.nextBoolean());
            }
      }
   }

   private double yawDelta(boolean positive) {
      int n = positive ? 1 : -1;
      if (!randomizeDelta.enabled) {
         return 3 * n;
      }

      double d = MathUtils.randomInt(100, 1000) / 100.0;
      if (d % 1.0 == 0.0) {
         d += MathUtils.randomInt(1, 10) / 10.0 * n;
      }

      return d * n;
   }

   private double pitchDelta() {
      int n = MathUtils.RANDOM.nextBoolean() ? 1 : -1;
      if (!randomizeDelta.enabled) {
         return 2 * n;
      }

      double d = MathUtils.randomInt(100, 500) / 100.0;
      if (d % 1.0 == 0.0) {
         d += MathUtils.randomInt(1, 10) / 10.0 * n;
      }

      return d * n;
   }

   @Override
   public void onPostPlayerInput() {
      Minecraft mc = Minecraft.func_71410_x();
      if (jump.enabled && (!jumpOnlyWhenCollided.enabled || mc.field_71439_g.field_70123_F)) {
         mc.field_71439_g.field_71158_b.field_78901_c = true;
      }
   }

   private void releaseKeys(AntiAFKModule.Afk a) {
      Minecraft mc = Minecraft.func_71410_x();
      switch (a) {
         case Shuffle:
            KeyBinding.func_74510_a(mc.field_71474_y.field_74366_z.func_151463_i(), false);
            KeyBinding.func_74510_a(mc.field_71474_y.field_74370_x.func_151463_i(), false);
            break;
         case Forward:
            KeyBinding.func_74510_a(mc.field_71474_y.field_74351_w.func_151463_i(), false);
            break;
         case Backward:
            KeyBinding.func_74510_a(mc.field_71474_y.field_74368_y.func_151463_i(), false);
            break;
         case Wander:
            KeyBinding.func_74510_a(mc.field_71474_y.field_74351_w.func_151463_i(), false);
            KeyBinding.func_74510_a(mc.field_71474_y.field_74368_y.func_151463_i(), false);
            KeyBinding.func_74510_a(mc.field_71474_y.field_74366_z.func_151463_i(), false);
            KeyBinding.func_74510_a(mc.field_71474_y.field_74370_x.func_151463_i(), false);
      }
   }

   @Override
   public void onEnable() {
      this.ticks = this.nextDelay();
      flip = MathUtils.RANDOM.nextBoolean();
   }

   private int nextDelay() {
      return minDelay.getInput() == maxDelay.getInput() ? (int)minDelay.getInput() : MathUtils.randomInt((int)minDelay.getInput(), (int)maxDelay.getInput());
   }

   @Override
   public String getInfo() {
      if (afk == AntiAFKModule.Afk.None) {
         if (spin != AntiAFKModule.Spin.None) {
            return spinMode.getDisplay(false);
         }

         if (jump.enabled) {
            return "Jump";
         }

         if (randomClicks.enabled) {
            return "Click";
         }

         if (swapItem.enabled) {
            return "Swap";
         }
      }

      return afkMode.getDisplay(false);
   }

   @Override
   public void onDisable() {
      this.releaseKeys(afk);
   }

   private void spinPitch() {
      Minecraft mc = Minecraft.func_71410_x();
      if (randomizePitch.enabled) {
         mc.field_71439_g.field_70125_A = MathHelper.func_76131_a((float)(mc.field_71439_g.field_70125_A + this.pitchDelta()), -90.0F, 90.0F);
      }
   }

   @Override
   public void onUpdate() {
      Minecraft mc = Minecraft.func_71410_x();
      if (!Overlay.screenOpen()) {
         this.ticks--;
         pressKeys();
         switch (spin) {
            case Random:
               mc.field_71439_g.field_70177_z = (float)(mc.field_71439_g.field_70177_z + this.yawDelta(flip));
               this.spinPitch();
               break;
            case Right:
               mc.field_71439_g.field_70177_z = (float)(mc.field_71439_g.field_70177_z + this.yawDelta(true));
               this.spinPitch();
               break;
            case Left:
               mc.field_71439_g.field_70177_z = (float)(mc.field_71439_g.field_70177_z + this.yawDelta(false));
               this.spinPitch();
         }

         if (this.ticks == 0) {
            if (swapItem.enabled) {
               mc.field_71439_g.field_71071_by.field_70461_c = MathUtils.randomInt(0, 8);
            }

            if (randomClicks.enabled) {
               PlayerUtils.clickMouse();
            }

            this.ticks = this.nextDelay();
            if (flip) {
               flip = false;
            }
         }
      }
   }

   @Override
   public void guiUpdate() {
      SliderSetting.order(minDelay, maxDelay);
      if (afk.ordinal() != afkMode.getInput()) {
         if (this.isEnabled()) {
            this.releaseKeys(afk);
         }

         afk = AntiAFKModule.Afk.values()[(int)afkMode.getInput()];
      }

      spin = AntiAFKModule.Spin.values()[(int)spinMode.getInput()];
   }

   public enum Afk {
      None,
      Shuffle,
      Forward,
      Backward,
      Wander;
   }

   public enum Spin {
      None,
      Random,
      Right,
      Left;
   }
}
