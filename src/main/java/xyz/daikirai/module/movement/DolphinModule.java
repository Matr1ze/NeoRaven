package xyz.daikirai.module.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.MoveUtils;
import xyz.daikirai.util.PlayerUtils;

public class DolphinModule extends Module {
   public static DolphinModule instance;
   public static SliderSetting horizontalSpeed;
   public static SliderSetting verticalSpeed;
   public static ButtonSetting buoyant;
   public static ButtonSetting disableWhileUsing;
   public static ButtonSetting disableVerticalWhileMoving;
   public static ButtonSetting forwardOnly;

   public DolphinModule(int key) {
      super("Dolphin", Category.movement, key);
      instance = this;
   }

   @Override
   public void link() {
      horizontalSpeed = (SliderSetting)ModuleManager.setting(this, "Horizontal speed");
      verticalSpeed = (SliderSetting)ModuleManager.setting(this, "Vertical speed");
      buoyant = (ButtonSetting)ModuleManager.setting(this, "Buoyant");
      disableWhileUsing = (ButtonSetting)ModuleManager.setting(this, "Disable while using");
      disableVerticalWhileMoving = (ButtonSetting)ModuleManager.setting(this, "Disable vertical while moving");
      forwardOnly = (ButtonSetting)ModuleManager.setting(this, "Forward only");
   }

   @Override
   public void onPostPlayerInput() {
      Minecraft mc = Minecraft.func_71410_x();
      if (mc.field_71439_g.func_70090_H() && !mc.field_71439_g.field_71075_bZ.field_75100_b) {
         if (!disableWhileUsing.enabled || !mc.field_71439_g.func_71039_bw()) {
            if (!forwardOnly.enabled || GameSettings.func_100015_a(mc.field_71474_y.field_74351_w)) {
               if (buoyant.enabled) {
                  mc.field_71439_g.field_70181_x = 0.0;
               }

               if (PlayerUtils.isMoving()) {
                  double d = 0.078 * horizontalSpeed.getInput();
                  MoveUtils.strafe(d);
                  if (disableVerticalWhileMoving.enabled) {
                     return;
                  }
               }

               if (GameSettings.func_100015_a(mc.field_71474_y.field_74314_A)) {
                  mc.field_71439_g.field_70181_x = 0.02 + 0.04 * verticalSpeed.getInput();
               } else if (!mc.field_71439_g.field_70122_E && GameSettings.func_100015_a(mc.field_71474_y.field_74311_E)) {
                  mc.field_71439_g.field_71158_b.field_78899_d = false;
                  mc.field_71439_g.field_70181_x = -0.1 - 0.03 * verticalSpeed.getInput();
               } else if (buoyant.enabled) {
                  mc.field_71439_g.field_70181_x = 0.0;
               }
            }
         }
      }
   }
}
