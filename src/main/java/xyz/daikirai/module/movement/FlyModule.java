package xyz.daikirai.module.movement;

import java.awt.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.Entity;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.RenderDispatcher;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.player.FreecamModule;
import xyz.daikirai.module.render.WatermarkModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.MoveUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.RenderUtils;

public class FlyModule extends Module {
   public static FlyModule instance;
   public static SliderSetting mode;
   public static SliderSetting horizontalSpeed;
   public static SliderSetting verticalSpeed;
   public static ButtonSetting showBps;
   public static ButtonSetting stopMotion;
   public static FlyModule.Mode current = FlyModule.Mode.VANILLA;
   private boolean wasFlying;
   private final float baseSpeed = 0.05F;
   private final HudTransition bpsTransition = new HudTransition();

   public FlyModule(int key) {
      super("Fly", Category.movement, key);
      instance = this;
   }

   @Override
   public void link() {
      mode = (SliderSetting)ModuleManager.setting(this, "Fly");
      horizontalSpeed = (SliderSetting)ModuleManager.setting(this, "Horizontal speed");
      verticalSpeed = (SliderSetting)ModuleManager.setting(this, "Vertical speed");
      showBps = (ButtonSetting)ModuleManager.setting(this, "Show BPS");
      stopMotion = (ButtonSetting)ModuleManager.setting(this, "Stop motion");
   }

   @Override
   public void onDisable() {
      Minecraft mc = Minecraft.func_71410_x();
      mc.field_71439_g.field_71075_bZ.field_75100_b = mc.field_71439_g.field_71075_bZ.field_75101_c ? this.wasFlying : false;
      this.wasFlying = false;
      if (current == FlyModule.Mode.VANILLA) {
         mc.field_71439_g.field_71075_bZ.func_75092_a(0.05F);
      }

      if (stopMotion.enabled) {
         mc.field_71439_g.field_70179_y = 0.0;
         mc.field_71439_g.field_70181_x = 0.0;
         mc.field_71439_g.field_70159_w = 0.0;
      }
   }

   public static void renderHud() {
      if (instance != null) {
         instance.bpsTransition.render(instance.isEnabled() && instance.showBps() && !WatermarkModule.islandOwnsFlyBps(), FlyModule::drawBps);
      }
   }

   public boolean showBps() {
      return showBps != null && showBps.isToggled();
   }

   public static void drawBps() {
      Minecraft mc = Minecraft.func_71410_x();
      double d = RenderDispatcher.bps((Entity)(FreecamModule.camera == null ? mc.field_71439_g : FreecamModule.camera), 2);
      int color;
      if (d < 10.0) {
         color = Color.green.getRGB();
      } else if (d < 30.0) {
         color = Color.yellow.getRGB();
      } else if (d < 60.0) {
         color = Color.orange.getRGB();
      } else if (d < 160.0) {
         color = Color.red.getRGB();
      } else {
         color = Color.black.getRGB();
      }

      String s = d + "bps";
      int width = mc.field_71466_p.func_78256_a(s);
      int x = RenderUtils.scaledWidth / 2 - width / 2;
      int y = RenderUtils.scaledHeight / 2 + 12;
      UI.drawHudLabelBackdrop(mc.field_71466_p, s, x, y, 255);
      mc.field_71466_p.func_175065_a(s, x, y, color, false);
   }

   @Override
   public void onEnable() {
      if (FreecamModule.camera != null) {
         Chat.print("&cCannot enable while using Freecam!");
         this.disable();
      } else {
         this.wasFlying = Minecraft.func_71410_x().field_71439_g.field_71075_bZ.field_75100_b;
      }
   }

   @Override
   public void guiUpdate() {
      current = FlyModule.Mode.values()[(int)mode.getInput()];
   }

   @Override
   public void onUpdate() {
      Minecraft mc = Minecraft.func_71410_x();
      switch (current) {
         case VANILLA:
            mc.field_71439_g.field_71075_bZ.func_75092_a((float)(0.05F * horizontalSpeed.getInput()));
            mc.field_71439_g.field_71075_bZ.field_75100_b = true;
            break;
         case FAST:
            mc.field_71439_g.field_70181_x = 0.0;
            if (GameSettings.func_100015_a(mc.field_71474_y.field_74314_A)) {
               mc.field_71439_g.field_70181_x = mc.field_71439_g.field_70181_x + 0.5 * verticalSpeed.getInput();
            }

            if (GameSettings.func_100015_a(mc.field_71474_y.field_74311_E)) {
               mc.field_71439_g.field_70181_x = mc.field_71439_g.field_70181_x - 0.5 * verticalSpeed.getInput();
            }

            if (PlayerUtils.isMoving()) {
               MoveUtils.strafe(0.7 * horizontalSpeed.getInput());
            } else {
               mc.field_71439_g.field_70179_y = 0.0;
               mc.field_71439_g.field_70159_w = 0.0;
            }
      }
   }

   public enum Mode {
      VANILLA,
      FAST;
   }
}
