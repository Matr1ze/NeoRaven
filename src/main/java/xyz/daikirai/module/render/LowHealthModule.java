package xyz.daikirai.module.render;

import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;

public final class LowHealthModule extends Module {
   public static LowHealthModule instance;
   private SliderSetting minHearts;
   private ButtonSetting redIsland;

   public LowHealthModule(int key) {
      super("Low Health", Category.render, key);
      instance = this;
   }

   @Override
   public void link() {
      this.minHearts = slider("Min hearts");
      this.redIsland = button("Red island");
   }

   public float threshold() {
      return this.minHearts == null ? 8.0F : (float)(this.minHearts.getInput() * 2.0);
   }

   public boolean triggered(float health) {
      return health > 0.0F && health <= this.threshold();
   }

   public boolean redIsland() {
      return this.redIsland == null || this.redIsland.isToggled();
   }

   private static SliderSetting slider(String name) {
      Setting setting = ModuleManager.setting(instance, name);
      return setting instanceof SliderSetting ? (SliderSetting)setting : null;
   }

   private static ButtonSetting button(String name) {
      Setting setting = ModuleManager.setting(instance, name);
      return setting instanceof ButtonSetting ? (ButtonSetting)setting : null;
   }
}
