package xyz.daikirai.module.render;

import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;

public final class BetterChatModule extends Module {
   public static BetterChatModule instance;
   private static ButtonSetting smooth;
   private static ButtonSetting clear;
   private static SliderSetting xOffset;
   private static SliderSetting yOffset;

   public BetterChatModule(int key) {
      super("Better Chat", Category.render, key);
      instance = this;
   }

   @Override
   public void link() {
      smooth = (ButtonSetting)ModuleManager.setting(this, "Smooth");
      clear = (ButtonSetting)ModuleManager.setting(this, "Clear");
      xOffset = (SliderSetting)ModuleManager.setting(this, "X offset");
      yOffset = (SliderSetting)ModuleManager.setting(this, "Y offset");
   }

   public static boolean smooth() {
      return instance != null && instance.isEnabled() && smooth != null && smooth.isToggled();
   }

   public static boolean clear() {
      return instance != null && instance.isEnabled() && clear != null && clear.isToggled();
   }

   public static float xOffset() {
      return xOffset == null ? 0.0F : (float)xOffset.getInput();
   }

   public static float yOffset() {
      return yOffset == null ? 0.0F : (float)yOffset.getInput();
   }

   public static float appliedXOffset() {
      return instance != null && instance.isEnabled() ? xOffset() : 0.0F;
   }

   public static float appliedYOffset() {
      return instance != null && instance.isEnabled() ? yOffset() : 0.0F;
   }
}
