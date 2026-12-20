package xyz.daikirai.module.render;

import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ColorSetting;

public final class WeatherColorModule extends Module {
   private static WeatherColorModule instance;
   private ColorSetting rainColor;
   private ColorSetting snowColor;

   public WeatherColorModule(int key) {
      super("Weather Color", Category.render, key);
      instance = this;
   }

   @Override
   public void link() {
      this.rainColor = (ColorSetting)ModuleManager.setting(this, "Rain color");
      this.snowColor = (ColorSetting)ModuleManager.setting(this, "Snow color");
   }

   public static int tint(boolean snow) {
      WeatherColorModule module = instance;
      if (module != null && module.isEnabled()) {
         ColorSetting setting = snow ? module.snowColor : module.rainColor;
         return setting == null ? -1 : setting.color();
      } else {
         return -1;
      }
   }

   public static boolean active() {
      return instance != null && instance.isEnabled();
   }
}
