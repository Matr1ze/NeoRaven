package xyz.daikirai.module;

import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.MathHelper;
import org.lwjgl.input.Keyboard;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.ClientConfig;
import xyz.daikirai.gui.CategoryComponent;
import xyz.daikirai.gui.ClickGui;
import xyz.daikirai.gui.Component;
import xyz.daikirai.gui.ModuleComponent;
import xyz.daikirai.module.movement.TimerModule;
import xyz.daikirai.module.player.AntiAFKModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.GuiColor;
import xyz.daikirai.util.MoveUtils;
import xyz.daikirai.util.RenderUtils;

public class GuiModule extends Module {
   public static GuiColor watermarkColor = new GuiColor(57, 146, 229, 255);
   public static GuiColor closedOutlineLeft = new GuiColor(81, 99, 149, 255);
   public static GuiColor closedOutlineRight = new GuiColor(97, 67, 133, 255);
   public static GuiColor categoryNameColor = new GuiColor(220, 220, 220, 255);
   public static GuiColor red = new GuiColor(250, 95, 85, 255);
   public static GuiColor green = new GuiColor(135, 238, 144, 255);
   public static GuiColor enabledColor = new GuiColor(24, 154, 255, 255);
   public static GuiColor disabledColor = new GuiColor(192, 192, 192, 255);
   public static GuiColor scriptColor = new GuiColor(116, 202, 255, 255);
   public static GuiColor errorColor = new GuiColor(255, 80, 80, 255);
   public static GuiColor darkFill = new GuiColor(0, 0, 0, 110);
   public static GuiColor lightFill = new GuiColor(0, 0, 0, 130);
   public static GuiColor categoryFill = darkFill;
   public static GuiColor rainbowLeft = new GuiColor(2L, 0L, 130);
   public static GuiColor rainbowRight = new GuiColor(2L, 700L, 130);
   public static GuiColor whiteOutline = new GuiColor(255, 255, 255, 150);
   public static GuiColor outlineLeft = rainbowLeft;
   public static GuiColor outlineRight = rainbowRight;
   public static GuiModule.Scale guiScale = GuiModule.Scale.Normal;
   public static float blurStrength = 1.7F;
   public static int previousGuiScale;
   public static boolean skipRestore;
   public static boolean movementActive;
   public static SliderSetting scale;
   public static SliderSetting backgroundBlur;
   public static SliderSetting scrollSpeed;
   public static ButtonSetting allowMovement;
   public static ButtonSetting allowRotating;
   public static ButtonSetting darkBackground;
   public static ButtonSetting hidePlayerModel;
   public static ButtonSetting hideWatermark;
   public static ButtonSetting liteMode;
   public static ButtonSetting rainbowOutlines;
   public static ButtonSetting resetPositions;
   public static ButtonSetting saveCategoryPositions;

   public GuiModule(int key) {
      super("Gui", Category.client, key);
   }

   @Override
   public void link() {
      scale = (SliderSetting)ModuleManager.setting(this, "Scale");
      backgroundBlur = (SliderSetting)ModuleManager.setting(this, "Background blur");
      scrollSpeed = (SliderSetting)ModuleManager.setting(this, "Scroll speed");
      allowMovement = (ButtonSetting)ModuleManager.setting(this, "Allow movement");
      allowRotating = (ButtonSetting)ModuleManager.setting(this, "Allow rotating");
      darkBackground = (ButtonSetting)ModuleManager.setting(this, "Dark background");
      hidePlayerModel = (ButtonSetting)ModuleManager.setting(this, "Hide player model");
      hideWatermark = (ButtonSetting)ModuleManager.setting(this, "Hide watermark");
      liteMode = (ButtonSetting)ModuleManager.setting(this, "Lite mode");
      rainbowOutlines = (ButtonSetting)ModuleManager.setting(this, "Rainbow outlines");
      resetPositions = (ButtonSetting)ModuleManager.setting(this, "Reset positions");
      saveCategoryPositions = (ButtonSetting)ModuleManager.setting(this, "Save category positions");
      saveCategoryPositions.notSaved();
   }

   @Override
   public void guiButtonToggled(ButtonSetting b) {
      if (b == rainbowOutlines) {
         if (rainbowOutlines.isToggled()) {
            outlineLeft = rainbowLeft;
            outlineRight = rainbowRight;
            return;
         }

         outlineLeft = outlineRight = whiteOutline;
      } else if (b == darkBackground) {
         categoryFill = darkBackground.isToggled() ? darkFill : lightFill;
      } else if (b == resetPositions) {
         resetPositions();
      } else if (b == saveCategoryPositions) {
         ClientConfig.save();
      }
   }

   public static void restoreScale() {
      if (skipRestore) {
         skipRestore = false;
      } else {
         mc.field_71474_y.field_74335_Z = previousGuiScale;
         RenderUtils.updateResolution();
      }
   }

   @Override
   public boolean canBeEnabled() {
      if (mc.field_71462_r == ClickGui.instance) {
         return false;
      } else if (TimerModule.slowed() && TimerModule.instance.getKeycode() != 0) {
         Chat.moduleMessage(this, "&cDisable timer to open GUI!");
         return false;
      } else {
         return true;
      }
   }

   @Override
   public void guiUpdate() {
      guiScale = GuiModule.Scale.values()[(int)scale.getInput()];
      blurStrength = (float)(3.4 * (backgroundBlur.getInput() / 100.0));
      updateMovement();
   }

   public static void updateMovement() {
      if (!(mc.field_71462_r instanceof ClickGui)) {
         movementActive = false;
      } else {
         boolean consoleClosed = !CommandLineModule.open;
         boolean move = allowMovement.isToggled() && consoleClosed;
         boolean rotate = allowRotating.isToggled() && consoleClosed;
         if (move) {
            setMoveKeys(false);
            if (ModuleManager.enabled("AntiAFK") != null) {
               AntiAFKModule.pressKeys();
            }
         } else if (movementActive) {
            setMoveKeys(true);
         }

         if (rotate) {
            rotate();
         }

         movementActive = move;
      }
   }

   private static void setMoveKeys(boolean release) {
      KeyBinding[] keys = new KeyBinding[]{
         mc.field_71474_y.field_74351_w,
         mc.field_71474_y.field_74368_y,
         mc.field_71474_y.field_74366_z,
         mc.field_71474_y.field_74370_x,
         mc.field_71474_y.field_74314_A,
         mc.field_71474_y.field_74311_E
      };

      for (KeyBinding k : keys) {
         KeyBinding.func_74510_a(k.func_151463_i(), !release && GameSettings.func_100015_a(k));
      }
   }

   private static void rotate() {
      float yaw = 0.0F;
      float pitch = 0.0F;
      if (Keyboard.isKeyDown(205)) {
         yaw += 8.0F;
      }

      if (Keyboard.isKeyDown(203)) {
         yaw -= 8.0F;
      }

      if (Keyboard.isKeyDown(200)) {
         pitch -= 5.0F;
      }

      if (Keyboard.isKeyDown(208)) {
         pitch += 5.0F;
      }

      if (yaw != 0.0F) {
         yaw = (float)(yaw + (Math.random() - 0.5));
         mc.field_71439_g.field_70177_z += yaw;
      }

      if (pitch != 0.0F) {
         pitch = (float)(pitch + (Math.random() - 0.5));
         mc.field_71439_g.field_70125_A = MathHelper.func_76131_a(mc.field_71439_g.field_70125_A + pitch, -90.0F, 90.0F);
      }
   }

   public static void applyScale() {
      previousGuiScale = mc.field_71474_y.field_74335_Z;
      if (previousGuiScale != guiScale.guiScale) {
         mc.field_71474_y.field_74335_Z = guiScale.guiScale;
      }

      RenderUtils.updateResolution();
   }

   public static void resetPositions() {
      float y = 5.0F;

      for (CategoryComponent c : ClickGui.categories) {
         for (Component comp : c.modules) {
            ModuleComponent m = (ModuleComponent)comp;
            if (m.opened) {
               m.toggleOpen();
            }
         }

         c.setX(5.0F);
         c.setY(y);
         c.setOpened(false);
         y += 20.0F;
      }
   }

   @Override
   public void onEnable() {
      if (mc.field_71439_g != null && mc.field_71441_e != null && mc.field_71462_r != ClickGui.instance) {
         if (TimerModule.speed > 0.0F) {
            MoveUtils.resetTimer();
         }

         applyScale();
         mc.func_147108_a(ClickGui.instance);
         ClickGui.instance.initMain();
      }

      this.disable();
   }

   public enum Scale {
      Small(1),
      Normal(2),
      Large(3);

      public final int guiScale;

      Scale(int guiScale) {
         this.guiScale = guiScale;
      }
   }
}
