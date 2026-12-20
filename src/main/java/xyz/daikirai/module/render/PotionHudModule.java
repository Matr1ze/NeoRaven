package xyz.daikirai.module.render;

import java.util.ArrayList;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import net.minecraftforge.fml.common.gameevent.TickEvent.RenderTickEvent;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.gui.PotionHudPositionEditor;
import xyz.daikirai.gui.onyx.hud.HudViewMotion;
import xyz.daikirai.gui.onyx.hud.PotionHud;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;

public final class PotionHudModule extends Module {
   public static PotionHudModule instance;
   private static final PotionHud HUD = new PotionHud();
   private static Object listener;
   public static ButtonSetting editPosition;
   public static ButtonSetting frostedGlass;
   public static ButtonSetting showIcons;
   public static ButtonSetting showDuration;
   public static ButtonSetting showAmplifier;
   public static ButtonSetting potionColor;
   public static ButtonSetting lowTimeWarning;
   public static ButtonSetting hideAmbient;
   public static SliderSetting scale;
   public static SliderSetting positionX;
   public static SliderSetting positionY;
   public static SliderSetting sort;
   private static SliderSetting style;
   private ColorSetting waveColor;
   private ArrayList<Setting> classicSettings;

   public PotionHudModule(int key) {
      super("PotionHUD", Category.render, key);
      instance = this;
   }

   @Override
   public void link() {
      style = slider("Style");
      this.waveColor = (ColorSetting)ModuleManager.setting(this, "Wave color");
      scale = slider("Scale");
      positionX = slider("Position X");
      positionY = slider("Position Y");
      sort = slider("Sort");
      frostedGlass = button("Frosted glass");
      showIcons = button("Icons");
      showDuration = button("Duration");
      showAmplifier = button("Amplifier");
      potionColor = button("Potion color");
      lowTimeWarning = button("Low time warning");
      hideAmbient = button("Hide ambient");
      editPosition = button("Edit position");
      this.classicSettings = new ArrayList<>(this.settings);
      this.classicSettings.remove(this.waveColor);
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
               if (event.phase == Phase.END && PotionHudModule.instance != null) {
                  if (Overlay.canRender()) {
                     ClickGuiModule.sync();
                     HudViewMotion.render(() -> PotionHudModule.HUD.render(PotionHudModule.instance, false));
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
         mc.func_147108_a(new PotionHudPositionEditor());
      }
   }

   @Override
   public void onEnable() {
      HUD.reset();
   }

   @Override
   public void onDisable() {
   }

   public static PotionHud hud() {
      return HUD;
   }

   public static void renderHud() {
      if (instance != null) {
         HUD.render(instance, false);
      }
   }

   public boolean frosted() {
      return frostedGlass == null || frostedGlass.isToggled();
   }

   public boolean liquidWave() {
      return style != null && style.getInput() == 1.0;
   }

   public ColorSetting waveColor() {
      return this.waveColor;
   }

   @Override
   public ArrayList<Setting> getSettings() {
      return this.classicSettings != null && !this.liquidWave() ? this.classicSettings : this.settings;
   }

   @Override
   public ArrayList<Setting> persistedSettings() {
      return this.settings;
   }

   public boolean showIcons() {
      return showIcons == null || showIcons.isToggled();
   }

   public boolean showDuration() {
      return showDuration == null || showDuration.isToggled();
   }

   public boolean showAmplifier() {
      return showAmplifier == null || showAmplifier.isToggled();
   }

   public boolean potionColor() {
      return potionColor == null || potionColor.isToggled();
   }

   public boolean lowTimeWarning() {
      return lowTimeWarning == null || lowTimeWarning.isToggled();
   }

   public boolean hideAmbient() {
      return hideAmbient != null && hideAmbient.isToggled();
   }

   public int sortMode() {
      return sort == null ? 0 : (int)sort.getInput();
   }

   public float scale() {
      return scale == null ? 1.0F : (float)scale.getInput();
   }

   public float positionX() {
      return positionX == null ? 0.0F : (float)positionX.getInput();
   }

   public float positionY() {
      return positionY == null ? 60.0F : (float)positionY.getInput();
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
