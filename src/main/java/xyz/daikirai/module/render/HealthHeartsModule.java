package xyz.daikirai.module.render;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import net.minecraftforge.fml.common.gameevent.TickEvent.RenderTickEvent;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.gui.HealthHeartsPositionEditor;
import xyz.daikirai.gui.onyx.hud.HealthHearts;
import xyz.daikirai.gui.onyx.hud.HudViewMotion;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;

public final class HealthHeartsModule extends Module {
   public static HealthHeartsModule instance;
   private static final HealthHearts HUD = new HealthHearts();
   private static Object listener;
   public static ButtonSetting editPosition;
   private static SliderSetting style;
   private static SliderSetting scale;
   private static SliderSetting positionX;
   private static SliderSetting positionY;
   private static ButtonSetting absorption;
   private static ButtonSetting backdrop;
   private static ButtonSetting frostedGlass;
   private static ButtonSetting lowHealthPulse;
   private static ColorSetting heartColor;

   public HealthHeartsModule(int key) {
      super("Health Hearts", Category.render, key);
      instance = this;
   }

   @Override
   public void link() {
      style = slider("Style");
      heartColor = (ColorSetting)ModuleManager.setting(this, "Heart color");
      scale = slider("Scale");
      positionX = slider("Position X");
      positionY = slider("Position Y");
      absorption = button("Absorption");
      backdrop = button("Backdrop");
      frostedGlass = button("Frosted glass");
      lowHealthPulse = button("Low health pulse");
      editPosition = button("Edit position");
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
               if (event.phase == Phase.END && HealthHeartsModule.instance != null) {
                  if (Overlay.canRender()) {
                     ClickGuiModule.sync();
                     HudViewMotion.render(() -> HealthHeartsModule.HUD.render(HealthHeartsModule.instance, false));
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
         mc.func_147108_a(new HealthHeartsPositionEditor());
      } else {
         super.guiButtonToggled(button);
      }
   }

   @Override
   public void onEnable() {
      HUD.reset();
   }

   public static HealthHearts hud() {
      return HUD;
   }

   public static void renderHud() {
      if (instance != null) {
         HUD.render(instance, false);
      }
   }

   public ColorSetting heartColor() {
      return heartColor;
   }

   public boolean vanillaHearts() {
      return style != null && style.getInput() >= 0.5;
   }

   public float scale() {
      return scale == null ? 1.0F : (float)scale.getInput();
   }

   public float positionX() {
      return positionX == null ? 50.0F : (float)positionX.getInput();
   }

   public float positionY() {
      return positionY == null ? 50.0F : (float)positionY.getInput();
   }

   public void setPosition(float percentX, float percentY) {
      if (positionX != null) {
         positionX.setValue(percentX);
      }

      if (positionY != null) {
         positionY.setValue(percentY);
      }
   }

   public void setScale(float value) {
      if (scale != null) {
         scale.setValue(value);
      }
   }

   public boolean showAbsorption() {
      return absorption == null || absorption.isToggled();
   }

   public boolean backdrop() {
      return backdrop != null && backdrop.isToggled();
   }

   public boolean frosted() {
      return frostedGlass == null || frostedGlass.isToggled();
   }

   public boolean lowHealthPulse() {
      return lowHealthPulse == null || lowHealthPulse.isToggled();
   }
}
