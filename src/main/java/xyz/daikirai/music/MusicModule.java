package xyz.daikirai.music;

import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;

public final class MusicModule extends Module {
   public static MusicModule instance;
   public static SliderSetting guiScale;

   public MusicModule(int key) {
      super("Music Player", Category.other, key);
      instance = this;
   }

   @Override
   public void link() {
      Setting setting = ModuleManager.setting(this, "GUI Scale");
      guiScale = setting instanceof SliderSetting ? (SliderSetting)setting : null;
   }

   public static float guiScale() {
      return guiScale == null ? 1.0F : (float)guiScale.getInput();
   }

   @Override
   public void onEnable() {
      if (!(mc.field_71462_r instanceof MusicScreen) && !(mc.field_71462_r instanceof FullscreenLyricsScreen)) {
         MusicManager.get().boot();
         mc.func_147108_a(new MusicScreen());
         this.disable();
      } else {
         this.disable();
      }
   }
}
