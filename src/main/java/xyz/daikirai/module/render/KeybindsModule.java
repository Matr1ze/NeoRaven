package xyz.daikirai.module.render;

import java.util.ArrayList;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import net.minecraftforge.fml.common.gameevent.TickEvent.RenderTickEvent;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.gui.KeybindsPositionEditor;
import xyz.daikirai.gui.onyx.hud.HudViewMotion;
import xyz.daikirai.gui.onyx.hud.Keybinds;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;

public final class KeybindsModule extends Module {
   public static KeybindsModule instance;
   private static final Keybinds HUD = new Keybinds();
   private static Object listener;
   public static ButtonSetting editPosition;
   public static ButtonSetting frostedGlass;
   public static SliderSetting show;
   public static ButtonSetting showCount;
   public static SliderSetting style;
   public static SliderSetting scale;
   public static SliderSetting positionX;
   public static SliderSetting positionY;

   public KeybindsModule(int key) {
      super("Keybinds", Category.render, key);
      instance = this;
   }

   @Override
   public void link() {
      scale = slider("Scale");
      positionX = slider("Position X");
      positionY = slider("Position Y");
      editPosition = button("Edit position");
      frostedGlass = button("Frosted glass");
      show = slider("Show");
      showCount = button("Show count");
      style = slider("Style");
      registerRenderer();
   }

   private static ButtonSetting button(String name) {
      Setting setting = ModuleManager.setting(instance, name);
      return setting instanceof ButtonSetting ? (ButtonSetting)setting : null;
   }

   private static SliderSetting slider(String name) {
      Setting setting = ModuleManager.setting(instance, name);
      return setting instanceof SliderSetting ? (SliderSetting)setting : null;
   }

   private static void registerRenderer() {
      if (listener == null) {
         listener = new Object() {
            @SubscribeEvent
            public void onRenderTick(RenderTickEvent event) {
               if (event.phase == Phase.END && KeybindsModule.instance != null) {
                  if (Overlay.canRender()) {
                     ClickGuiModule.sync();
                     HudViewMotion.render(() -> KeybindsModule.HUD.render(KeybindsModule.instance, false));
                  }
               }
            }
         };
         MinecraftForge.EVENT_BUS.register(listener);
      }
   }

   @Override
   public void guiButtonToggled(ButtonSetting button) {
      if (button == editPosition) {
         mc.func_147108_a(new KeybindsPositionEditor());
      }
   }

   @Override
   public void onEnable() {
      HUD.reset();
   }

   @Override
   public void onDisable() {
   }

   public static Keybinds hud() {
      return HUD;
   }

   public static void renderHud() {
      if (instance != null) {
         HUD.render(instance, false);
      }
   }

   public boolean frosted() {
      return frostedGlass != null && frostedGlass.isToggled();
   }

   @Override
   public ArrayList<Setting> getSettings() {
      if (!this.retro()) {
         return super.getSettings();
      }

      ArrayList<Setting> retroSettings = new ArrayList<>(super.getSettings());
      retroSettings.remove(show);
      retroSettings.remove(showCount);
      return retroSettings;
   }

   @Override
   public ArrayList<Setting> persistedSettings() {
      return super.getSettings();
   }

   public boolean enabledOnly() {
      return show != null && Math.round(show.getInput()) == 1L;
   }

   public boolean showCount() {
      return showCount == null || showCount.isToggled();
   }

   public boolean retro() {
      return style != null && Math.round(style.getInput()) == 1L;
   }

   public float scale() {
      return scale == null ? 0.75F : (float)scale.getInput();
   }

   public float positionX() {
      return positionX == null ? 0.0F : (float)positionX.getInput();
   }

   public float positionY() {
      return positionY == null ? 25.0F : (float)positionY.getInput();
   }

   public void setPosition(float percentX, float percentY) {
      if (positionX != null) {
         positionX.setValue(percentX);
      }

      if (positionY != null) {
         positionY.setValue(percentY);
      }
   }
}
