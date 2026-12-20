package xyz.daikirai.module.player;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.MathHelper;
import net.minecraft.util.BlockPos.MutableBlockPos;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.Chat;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PlayerUtils;

public class SafeWalkModule extends Module {
   public static SafeWalkModule instance;
   public static SliderSetting modeSlider;
   public static SliderSetting edgeTolerance;
   public static SliderSetting minimumPitch;
   public static SliderSetting unsneakDelay;
   public static ButtonSetting blocksOnly;
   public static ButtonSetting disableOnForward;
   public static ButtonSetting onlyRightClicking;
   public static ButtonSetting onlyWhileSneaking;
   public static SafeWalkModule.Mode mode = SafeWalkModule.Mode.EDGE;
   public static SafeWalkModule.Tolerance tolerance = SafeWalkModule.Tolerance.MEDIUM;
   public static boolean sneaking;
   private static long sneakStart;
   public static boolean scaffoldActive;
   private static final MutableBlockPos POS = new MutableBlockPos();

   public SafeWalkModule(int key) {
      super("SafeWalk", Category.player, key);
      instance = this;
   }

   @Override
   public void link() {
      modeSlider = (SliderSetting)ModuleManager.setting(this, "Mode");
      edgeTolerance = (SliderSetting)ModuleManager.setting(this, "Edge tolerance");
      minimumPitch = (SliderSetting)ModuleManager.setting(this, "Minimum pitch");
      unsneakDelay = (SliderSetting)ModuleManager.setting(this, "Unsneak delay");
      blocksOnly = (ButtonSetting)ModuleManager.setting(this, "Blocks only");
      disableOnForward = (ButtonSetting)ModuleManager.setting(this, "Disable on forward");
      onlyRightClicking = (ButtonSetting)ModuleManager.setting(this, "Only while right clicking");
      onlyWhileSneaking = (ButtonSetting)ModuleManager.setting(this, "Only while sneaking");
   }

   private static Minecraft mc() {
      return Minecraft.func_71410_x();
   }

   private static boolean enabled() {
      return instance != null && instance.isEnabled();
   }

   private static Module scaffold() {
      return ModuleManager.get("Scaffold");
   }

   @Override
   public void onPostPlayerInput() {
      if (mode == SafeWalkModule.Mode.SNEAK_STATE) {
         if (sneaking) {
            PlayerUtils.setSneak(true);
         }
      }
   }

   @Override
   public void onDisable() {
      if (mode == SafeWalkModule.Mode.SNEAK_KEYBIND && PlayerUtils.isAirBelow()) {
         setSneak(false);
      }

      if (scaffoldActive) {
         scaffoldActive = false;
         if (scaffold() != null) {
            scaffold().disable();
         }
      }

      sneaking = false;
   }

   public static boolean conditions(boolean needGround) {
      if (needGround && !mc().field_71439_g.field_70122_E) {
         return false;
      } else if (!minimumPitch.isAtMin() && mc().field_71439_g.field_70125_A < minimumPitch.getInput()) {
         return false;
      } else if (onlyRightClicking.enabled && !Mouse.isButtonDown(1)) {
         return false;
      } else if (onlyWhileSneaking.enabled && !GameSettings.func_100015_a(mc().field_71474_y.field_74311_E)) {
         return false;
      } else {
         return disableOnForward.enabled && GameSettings.func_100015_a(mc().field_71474_y.field_74351_w)
            ? false
            : !blocksOnly.enabled || PlayerUtils.holdingScaffoldBlock();
      }
   }

   @SubscribeEvent
   public void onGuiOpen(GuiOpenEvent e) {
      if (mode != SafeWalkModule.Mode.EDGE && e.gui == null) {
         sneaking = mc().field_71439_g.func_70093_af();
      }
   }

   @SubscribeEvent
   public void onMouse(MouseEvent e) {
      if (e.buttonstate && e.button == 1) {
         if (mode == SafeWalkModule.Mode.SCAFFOLD && onlyRightClicking.enabled && conditions(false)) {
            e.setCanceled(true);
         }
      }
   }

   private static void pressSneak(boolean b) {
      KeyBinding.func_74510_a(mc().field_71474_y.field_74311_E.func_151463_i(), b);
   }

   @Override
   public boolean stopsOnEdge() {
      return mode != SafeWalkModule.Mode.EDGE ? false : conditions(true);
   }

   public static boolean atEdge() {
      double x = mc().field_71439_g.field_70165_t;
      double y = mc().field_71439_g.func_174813_aQ().field_72338_b - 0.01;
      double z = mc().field_71439_g.field_70161_v;
      double mx = mc().field_71439_g.field_70159_w;
      double mz = mc().field_71439_g.field_70179_y;
      float forward = keyAxis(mc().field_71474_y.field_74351_w, mc().field_71474_y.field_74368_y) * 0.98F;
      float f;
      float sq = forward * forward + (f = keyAxis(mc().field_71474_y.field_74370_x, mc().field_71474_y.field_74366_z) * 0.98F) * f;
      if (sq >= 1.0E-4F) {
         float speed = mc().field_71439_g.func_70689_ay();
         float len = MathHelper.func_76129_c(sq);
         speed *= 0.9999998F;
         if (len >= 1.0F) {
            speed /= len;
         }

         float yaw = mc().field_71439_g.field_70177_z * (float) (Math.PI / 180.0);
         float sin = MathHelper.func_76126_a(yaw);
         float cos = MathHelper.func_76134_b(yaw);
         mx += f * speed * cos - forward * speed * sin;
         mz += forward * speed * cos + f * speed * sin;
      }

      double nx = x + mx;
      double nz = z + mz;
      double t = tolerance.value;
      int by = MathHelper.func_76128_c(y);
      int x1 = MathHelper.func_76128_c(nx - t);
      int z1 = MathHelper.func_76128_c(nz - t);
      if (solidAt(x1, by, z1)) {
         return false;
      }

      int z2 = MathHelper.func_76128_c(nz + t);
      if (z1 != z2 && solidAt(x1, by, z2)) {
         return false;
      }

      int x2 = MathHelper.func_76128_c(nx + t);
      if (x1 != x2) {
         if (solidAt(x2, by, z1)) {
            return false;
         }

         if (z1 != z2 && solidAt(x2, by, z2)) {
            return false;
         }
      }

      return true;
   }

   private static float keyAxis(KeyBinding plus, KeyBinding minus) {
      float f = 0.0F;
      if (plus.func_151470_d()) {
         f++;
      }

      if (minus.func_151470_d()) {
         f--;
      }

      return f;
   }

   @Override
   public void guiUpdate() {
      mode = SafeWalkModule.Mode.values()[(int)modeSlider.getInput()];
      tolerance = SafeWalkModule.Tolerance.values()[(int)edgeTolerance.getInput()];
   }

   private static boolean unsneakReady() {
      return !unsneakDelay.isNotDefault() || System.currentTimeMillis() - sneakStart > unsneakDelay.getInput() + 50.0 - 10.0;
   }

   @Override
   public void onPreUpdate() {
      if (Chat.inWorld()) {
         if (onlyWhileSneaking.enabled) {
            if (mode != SafeWalkModule.Mode.SNEAK_KEYBIND && mode != SafeWalkModule.Mode.SCAFFOLD) {
               pressSneak(false);
            } else {
               pressSneak(sneaking);
            }
         }

         if (mode != SafeWalkModule.Mode.EDGE) {
            if (mode != SafeWalkModule.Mode.SCAFFOLD) {
               if (!conditions(true)) {
                  if (sneaking) {
                     setSneak(false);
                  }
               } else {
                  if (atEdge()) {
                     setSneak(true);
                  } else if (sneaking && unsneakReady()) {
                     setSneak(false);
                  }
               }
            } else {
               if (conditions(false)) {
                  if (!scaffoldActive) {
                     scaffoldActive = true;
                     if (scaffold() != null) {
                        scaffold().enable();
                     }
                  }

                  if (mc().field_71439_g.field_70122_E && !GameSettings.func_100015_a(mc().field_71474_y.field_74314_A) && atEdge()) {
                     setSneak(true);
                  } else if (sneaking && unsneakReady()) {
                     setSneak(false);
                  }
               } else if (scaffoldActive) {
                  scaffoldActive = false;
                  if (scaffold() != null) {
                     scaffold().disable();
                  }

                  if (sneaking) {
                     setSneak(false);
                  }
               }
            }
         }
      }
   }

   private static boolean solidAt(int x, int y, int z) {
      POS.func_181079_c(x, y, z);
      return mc().field_71441_e.func_180495_p(POS).func_177230_c().func_149688_o().func_76220_a();
   }

   public static void setSneak(boolean b) {
      if (sneaking) {
         if (b) {
            return;
         }
      } else if (!b) {
         return;
      }

      if (b || onlyWhileSneaking.enabled || !GameSettings.func_100015_a(mc().field_71474_y.field_74311_E)) {
         sneaking = b;
         if (sneaking) {
            sneakStart = System.currentTimeMillis();
         }

         if (mode == SafeWalkModule.Mode.SNEAK_KEYBIND || mode == SafeWalkModule.Mode.SCAFFOLD) {
            pressSneak(b);
         }
      }
   }

   public enum Mode {
      EDGE,
      SNEAK_KEYBIND,
      SNEAK_STATE,
      SCAFFOLD;
   }

   public enum Tolerance {
      LOW(0.05),
      MEDIUM(0.15),
      HIGH(0.25),
      VERY_HIGH(0.3);

      public final double value;

      Tolerance(double value) {
         this.value = value;
      }
   }
}
