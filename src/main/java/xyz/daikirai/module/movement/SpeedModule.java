package xyz.daikirai.module.movement;

import net.minecraft.block.Block;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.BlockStairs.EnumHalf;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.event.MotionEvent;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.player.NoRotateModule;
import xyz.daikirai.module.player.ScaffoldModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.MoveDirection;
import xyz.daikirai.util.MoveUtils;
import xyz.daikirai.util.PlayerUtils;

public class SpeedModule extends Module {
   public static SpeedModule instance;
   public static SliderSetting mode;
   public static SliderSetting multiplier;
   public static ButtonSetting disableInInventory;
   public static ButtonSetting onlyForward;
   public static ButtonSetting onlyStrafe;
   public static ButtonSetting setbackRecovery;
   public static SpeedModule.Mode current = SpeedModule.Mode.VANILLA;
   private static boolean waiting;

   public SpeedModule(int key) {
      super("Speed", Category.movement, key);
      instance = this;
   }

   @Override
   public void link() {
      mode = (SliderSetting)ModuleManager.setting(this, "Speed");
      multiplier = (SliderSetting)ModuleManager.setting(this, "Multiplier");
      disableInInventory = (ButtonSetting)ModuleManager.setting(this, "Disable in inventory");
      onlyForward = (ButtonSetting)ModuleManager.setting(this, "Only forward");
      onlyStrafe = (ButtonSetting)ModuleManager.setting(this, "Only strafe");
      setbackRecovery = (ButtonSetting)ModuleManager.setting(this, "Setback recovery");
   }

   @Override
   public void onEnable() {
      waiting = true;
   }

   @Override
   public void guiUpdate() {
      current = SpeedModule.Mode.values()[(int)mode.getInput()];
   }

   private static void boost(MotionEvent e) {
      Minecraft mc = Minecraft.func_71410_x();
      if (mc.field_71439_g.field_70122_E && !mc.field_71439_g.func_70093_af() && !mc.field_71439_g.field_71075_bZ.field_75100_b) {
         if (PlayerUtils.isMoving() && !GameSettings.func_100015_a(mc.field_71474_y.field_74314_A)) {
            if (!disableInInventory.enabled || !Overlay.screenOpen()) {
               if (!setbackRecovery.enabled || !NoRotateModule.sinceSetback(3000L)) {
                  double current = MoveUtils.speed();
                  if (current != 0.0) {
                     TargetStrafeModule orbit = TargetStrafeModule.activeOrbit();
                     MoveDirection dir = orbit == null ? PlayerUtils.direction(e.yaw) : orbit.inputDirection();
                     if ((!onlyForward.enabled || dir.forward) && (!onlyStrafe.enabled || dir.diagonal)) {
                        double d = 0.153 * multiplier.getInput() + PlayerUtils.speedLevel() * 0.04;
                        double speed = Math.max(d, current);
                        if (orbit == null) {
                           MoveUtils.strafe(speed);
                        } else {
                           MoveUtils.setSpeed(speed, orbit.orbitDirection());
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static boolean edgeStairs(BlockPos pos) {
      Minecraft mc = Minecraft.func_71410_x();
      IBlockState st = mc.field_71441_e.func_180495_p(pos);
      if (st.func_177230_c() instanceof BlockStairs) {
         if (st.func_177229_b(BlockStairs.field_176308_b) == EnumHalf.TOP) {
            return false;
         }

         for (int i = -1; i <= 1; i += 2) {
            if (mc.field_71441_e.func_180495_p(pos.func_177982_a(i, 0, 0)).func_177230_c() == Blocks.field_150350_a) {
               return true;
            }

            if (mc.field_71441_e.func_180495_p(pos.func_177982_a(0, 0, i)).func_177230_c() == Blocks.field_150350_a) {
               return true;
            }
         }
      }

      return false;
   }

   @Override
   public void onPreMotion(MotionEvent e) {
      Minecraft mc = Minecraft.func_71410_x();
      if (current == SpeedModule.Mode.VANILLA) {
         boost(e);
      } else if (current == SpeedModule.Mode.FLOAT) {
         if (ScaffoldModule.active) {
            waiting = true;
            return;
         }

         BlockPos pos = new BlockPos(mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70163_u - 0.5, mc.field_71439_g.field_70161_v);
         Block block = mc.field_71441_e.func_180495_p(pos).func_177230_c();
         if (!edgeStairs(pos) && (!(block instanceof BlockSlab) || !block.getClass().getSimpleName().contains("Half"))) {
            if (waiting && PlayerUtils.airTicks >= 3L) {
               waiting = false;
            }

            if (!waiting && mc.field_71439_g.field_70122_E && e.y % 1.0 == 0.0) {
               if (Hypixel.onHypixel()) {
                  e.y += 1.0E-13;
               }

               boost(e);
            }
         } else {
            waiting = true;
         }
      }
   }

   public enum Mode {
      VANILLA,
      FLOAT;
   }
}
