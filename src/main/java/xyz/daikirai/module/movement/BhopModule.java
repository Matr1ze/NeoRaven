package xyz.daikirai.module.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.potion.Potion;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.event.MotionEvent;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.player.BedAuraModule;
import xyz.daikirai.module.player.NoRotateModule;
import xyz.daikirai.module.player.ScaffoldModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.MathUtils;
import xyz.daikirai.util.MoveDirection;
import xyz.daikirai.util.MoveUtils;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.PlayerUtils;

public class BhopModule extends Module {
   public static SliderSetting modeSetting;
   public static SliderSetting speed;
   public static SliderSetting speedBoost;
   public static SliderSetting offset;
   public static SliderSetting strafeDecay;
   public static ButtonSetting autoJump;
   public static ButtonSetting disableInInventory;
   public static ButtonSetting disableInLiquid;
   public static ButtonSetting disableWithJumpPotion;
   public static ButtonSetting disableWhileCollided;
   public static ButtonSetting disableWhileSneaking;
   public static ButtonSetting maximizeStrafeTicks;
   public static ButtonSetting stopMotionOnDisable;
   public static BhopModule.Mode mode = BhopModule.Mode.Ground;
   private static boolean falling;
   private static boolean active;
   private static int setback;
   private static int jumps;

   public BhopModule(int key) {
      super("Bhop", Category.movement, key);
   }

   private static Minecraft mc() {
      return Minecraft.func_71410_x();
   }

   @Override
   public void link() {
      modeSetting = (SliderSetting)ModuleManager.setting(this, "Mode");
      speed = (SliderSetting)ModuleManager.setting(this, "Speed");
      speedBoost = (SliderSetting)ModuleManager.setting(this, "Speed boost");
      offset = (SliderSetting)ModuleManager.setting(this, "Offset");
      strafeDecay = (SliderSetting)ModuleManager.setting(this, "Strafe decay");
      autoJump = (ButtonSetting)ModuleManager.setting(this, "Auto jump");
      disableInInventory = (ButtonSetting)ModuleManager.setting(this, "Disable in inventory");
      disableInLiquid = (ButtonSetting)ModuleManager.setting(this, "Disable in liquid");
      disableWithJumpPotion = (ButtonSetting)ModuleManager.setting(this, "Disable with jump potion");
      disableWhileCollided = (ButtonSetting)ModuleManager.setting(this, "Disable while collided");
      disableWhileSneaking = (ButtonSetting)ModuleManager.setting(this, "Disable while sneaking");
      maximizeStrafeTicks = (ButtonSetting)ModuleManager.setting(this, "Maximize strafe ticks");
      stopMotionOnDisable = (ButtonSetting)ModuleManager.setting(this, "Stop motion on disable");
   }

   @Override
   public void guiUpdate() {
      mode = BhopModule.Mode.values()[(int)modeSetting.getInput()];
   }

   public static boolean canBhop() {
      Minecraft mc = mc();
      if (!mc.field_71439_g.field_71075_bZ.field_75100_b && ModuleManager.enabled("Fly") == null) {
         if (!ScaffoldModule.active || ScaffoldModule.fastScaffold.keepY && ScaffoldModule.fastScaffold.canFastScaffold()) {
            if (BedAuraModule.disableBhop.isToggled() && BedAuraModule.target != null) {
               return false;
            } else if (disableWhileSneaking.isToggled() && mc.field_71439_g.func_70093_af()) {
               return false;
            } else if (disableWithJumpPotion.isToggled() && mc.field_71439_g.func_70644_a(Potion.field_76430_j)) {
               return false;
            } else if (disableInLiquid.isToggled() && PlayerUtils.inLiquid()) {
               return false;
            } else {
               return disableInInventory.isToggled() && Overlay.screenOpen()
                  ? false
                  : !NoSlowModule.sneaking
                     && (NoSlowModule.useTicks <= 0 || NoSlowModule.current != NoSlowModule.Mode.GROUND && NoSlowModule.current != NoSlowModule.Mode.JUMP);
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private static boolean bhop(MotionEvent e, boolean moving) {
      Minecraft mc = mc();
      if (mode == BhopModule.Mode.Vanilla) {
         return true;
      }

      if (NoRotateModule.sinceSetback(500L)) {
         setback = -1;
      } else if (setback == -1) {
         setback = 0;
      }

      if (mc.field_71439_g.field_70122_E) {
         falling = false;
         if (mc.field_71439_g.field_70181_x == -0.0784000015258789 && !ScaffoldModule.active) {
            PlayerUtils.jump();
            if (moving) {
               jumps++;
               double boost = potionBoost();
               double current = MoveUtils.speed();
               double d = (0.48475 + boost) * speed.getInput() + offset.getInput() / 100.0 - MathUtils.randomTimes(1.0E-4);
               MoveDirection dir = PlayerUtils.direction(e);
               if (!dir.forward) {
                  double var17;
                  d = SprintModule.disableBackwards.isToggled() && dir.backward ? current : (var17 = d + 0.03);
               }

               if (setback == -1) {
                  d = current;
               } else if (jumps == 1) {
                  d *= 0.95;
               }

               MoveUtils.strafe(d);
            }
         }

         if (setback == -1) {
            setback--;
         } else if (setback == -2) {
            setback = 0;
         }

         return true;
      } else {
         if (disableWhileCollided.isToggled() && mc.field_71439_g.field_70123_F) {
            return false;
         }

         if (moving && setback >= 0) {
            if (ScaffoldModule.active) {
               falling = true;
            } else {
               double h = PlayerUtils.heightAboveGround();
               if (h > 1.25 || h == -1.0) {
                  falling = true;
               }
            }

            double d = MoveUtils.speed();
            switch (mode) {
               case Ground:
               case Hurt_time:
                  if (mode == BhopModule.Mode.Hurt_time && Math.abs(System.currentTimeMillis() - PacketUtils.lastVelocity) < 500L) {
                     MoveUtils.strafe(d);
                  } else if (maximizeStrafeTicks.isToggled()) {
                     switch (PlayerUtils.motionYDecimals()) {
                        case -4475:
                           if (!falling) {
                              MoveUtils.strafe(d);
                           }

                           return true;
                        case 3332:
                           MoveUtils.strafe(d);
                     }
                  }
                  break;
               case Strafe:
                  MoveUtils.strafe(d);
                  break;
               case Glide:
                  double motionY = 0.0;
                  double s = 0.0;
                  switch (PlayerUtils.motionYDecimals()) {
                     case -3766:
                        motionY = -0.15 + Double.parseDouble("0.00000" + PlayerUtils.idOffset());
                        s = 0.275;
                        break;
                     case -2254:
                        motionY = -0.1;
                        s = 0.27;
                        break;
                     case -2225:
                     case -1470:
                        s = 0.27;
                        break;
                     case -1764:
                        motionY = -0.07;
                        s = 0.27;
                        break;
                     case 3332:
                        s = d;
                  }

                  if (!falling) {
                     if (motionY != 0.0) {
                        mc.field_71439_g.field_70181_x = motionY;
                     }

                     if (s != 0.0) {
                        s = Math.max(d, s);
                        if (PlayerUtils.airTicks > 1L) {
                           s *= 1.0 - strafeDecay.getInput();
                        }

                        MoveUtils.strafe(s);
                     }
                  }
                  break;
               case _7_tick:
                  switch (PlayerUtils.motionYDecimals()) {
                     case -4102:
                        if (maximizeStrafeTicks.isToggled() && !falling) {
                           MoveUtils.strafe(d);
                        }

                        return true;
                     case 91:
                        mc.field_71439_g.field_70181_x = mc.field_71439_g.field_70181_x - (0.2 + Double.parseDouble("0.000000" + PlayerUtils.idOffset()));
                        return true;
                     case 2193:
                        mc.field_71439_g.field_70181_x -= 0.13;
                        return true;
                     case 3332:
                        mc.field_71439_g.field_70181_x += 0.0568;
                        if (maximizeStrafeTicks.isToggled()) {
                           MoveUtils.strafe(d);
                        }

                        return true;
                     default:
                        return true;
                  }
               case _8_tick_strafe:
                  int motionDecimals = PlayerUtils.motionYDecimals();
                  switch (motionDecimals) {
                     case 91:
                        mc.field_71439_g.field_70181_x = mc.field_71439_g.field_70181_x - (0.2 + Double.parseDouble("0.000000" + PlayerUtils.idOffset()));
                        break;
                     case 2193:
                        mc.field_71439_g.field_70181_x -= 0.13;
                        break;
                     case 3332:
                        mc.field_71439_g.field_70181_x += 0.0568;
                        MoveUtils.strafe(d);
                  }

                  if (!falling) {
                     switch (motionDecimals) {
                        case -4035:
                        case -3318:
                           MoveUtils.strafe(d);
                           return true;
                        case -3385:
                           mc.field_71439_g.field_70181_x += 0.08;
                           MoveUtils.strafe(d * (1.0 - strafeDecay.getInput()));
                     }
                  }
                  break;
               case _9_tick:
                  switch (PlayerUtils.motionYDecimals()) {
                     case -4269:
                        if (maximizeStrafeTicks.isToggled() && !falling) {
                           MoveUtils.strafe(d);
                        }

                        return true;
                     case -886:
                        mc.field_71439_g.field_70181_x -= 0.12;
                        return true;
                     case 1648:
                        mc.field_71439_g.field_70181_x = mc.field_71439_g.field_70181_x - (0.014 + Double.parseDouble("0.000000" + PlayerUtils.idOffset()));
                        return true;
                     case 3332:
                        if (maximizeStrafeTicks.isToggled()) {
                           MoveUtils.strafe(d);
                        }

                        return true;
                     default:
                        return true;
                  }
               case _9_tick_strafe:
                  int n = PlayerUtils.motionYDecimals();
                  switch (n) {
                     case 91:
                        mc.field_71439_g.field_70181_x = mc.field_71439_g.field_70181_x - (0.2 + Double.parseDouble("0.000000" + PlayerUtils.idOffset()));
                        break;
                     case 2193:
                        mc.field_71439_g.field_70181_x -= 0.13;
                        break;
                     case 3332:
                        mc.field_71439_g.field_70181_x += 0.0568;
                        MoveUtils.strafe(d);
                  }

                  if (!falling) {
                     switch (n) {
                        case -3385:
                           mc.field_71439_g.field_70181_x += 0.14;
                           MoveUtils.strafe(d * (1.0 - strafeDecay.getInput()));
                           break;
                        case -3213:
                        case -2479:
                           MoveUtils.strafe(d);
                           break;
                        case -2730:
                           mc.field_71439_g.field_70181_x += 0.1;
                           MoveUtils.strafe(d);
                     }
                  }
            }

            return true;
         } else {
            return false;
         }
      }
   }

   @Override
   public void onDisable() {
      if (stopMotionOnDisable.isToggled()) {
         MoveUtils.strafe(0.0);
      }

      if (active) {
         mode.onDisable();
      }

      jumps = 0;
      setback = 0;
      falling = false;
      active = false;
   }

   @Override
   public void onPreMotion(MotionEvent e) {
      boolean was = active;
      active = false;
      if (canBhop()) {
         boolean moving = PlayerUtils.isMoving();
         if (moving || autoJump.isToggled()) {
            active = bhop(e, moving);
         } else if (stopMotionOnDisable.isToggled()) {
            MoveUtils.strafe(0.0);
         }
      }

      if (was && !active) {
         mode.onDisable();
      }
   }

   @Override
   public String getInfo() {
      if (mode == BhopModule.Mode._7_tick || mode == BhopModule.Mode._9_tick) {
         return "Low";
      } else {
         return mode != BhopModule.Mode._8_tick_strafe && mode != BhopModule.Mode._9_tick_strafe ? modeSetting.getDisplay(false) : "Semi";
      }
   }

   private static double potionBoost() {
      int n = PlayerUtils.speedLevel();
      switch (n) {
         case 0:
            return 0.0;
         case 1:
            return 0.03;
         case 2:
            return speedBoost.getInput() / 10.0;
         default:
            return 0.06 * n;
      }
   }

   @Override
   public void onPostPlayerInput() {
      if (canBhop()) {
         PlayerUtils.setJump(mode == BhopModule.Mode.Vanilla);
      }
   }

   public enum Mode {
      Vanilla,
      Strafe,
      Ground,
      Glide,
      _7_tick,
      _8_tick_strafe,
      _9_tick,
      _9_tick_strafe,
      Hurt_time;

      public void onDisable() {
         Minecraft mc = Minecraft.func_71410_x();
         if (BhopModule.mode == _7_tick || BhopModule.mode == _8_tick_strafe || BhopModule.mode == _9_tick_strafe) {
            if (mc.field_71439_g.field_70181_x == 0.38999999363422366) {
               mc.field_71439_g.field_70181_x -= 0.0568;
            } else if (PlayerUtils.airTicks <= 2L) {
               PlayerUtils.bhopJumpTick = mc.field_71439_g.field_70173_aa;
            }
         }
      }
   }
}
