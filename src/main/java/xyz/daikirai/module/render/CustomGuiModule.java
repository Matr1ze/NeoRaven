package xyz.daikirai.module.render;

import java.util.ArrayList;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType;
import net.minecraftforge.client.event.RenderGameOverlayEvent.Pre;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import net.minecraftforge.fml.common.gameevent.TickEvent.RenderTickEvent;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.gui.ScoreboardPositionEditor;
import xyz.daikirai.gui.onyx.hud.FloatingChest;
import xyz.daikirai.gui.onyx.hud.Hotbar;
import xyz.daikirai.gui.onyx.hud.HudViewMotion;
import xyz.daikirai.gui.onyx.hud.Scoreboard;
import xyz.daikirai.gui.onyx.render.GuiFont;
import xyz.daikirai.gui.onyx.render.GuiOpenAnimation;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;

public final class CustomGuiModule extends Module {
   public static CustomGuiModule instance;
   private static final Scoreboard HUD = new Scoreboard();
   private static final Hotbar HOTBAR = new Hotbar();
   private static Object listener;
   private static ButtonSetting scoreboard;
   private static ButtonSetting scoreboardEditPosition;
   public static ButtonSetting scoreboardFrostedGlass;
   private static ButtonSetting scoreboardShowScores;
   public static SliderSetting scoreboardScale;
   private static SliderSetting scoreboardPositionX;
   private static SliderSetting scoreboardPositionY;
   private static ButtonSetting font;
   private static SliderSetting fontWeight;
   private static SliderSetting fontSize;
   private static SliderSetting fontSpacing;
   private static ButtonSetting fontShadow;
   private static ButtonSetting openAnimation;
   private static SliderSetting openMode;
   private static SliderSetting openDuration;
   private static SliderSetting openScale;
   private static ButtonSetting openFade;
   private static ButtonSetting centeredContainers;
   private static ButtonSetting floatingChest;
   private ArrayList<Setting> blurSettings;
   private static ButtonSetting hotbar;
   private static SliderSetting hotbarScale;
   private static ButtonSetting hotbarFrostedGlass;
   private static ButtonSetting hotbarItemPop;
   private static int statsDepth;

   public CustomGuiModule(int key) {
      super("CustomGui", Category.render, key);
      instance = this;
   }

   @Override
   public void link() {
      scoreboard = button("Scoreboard");
      scoreboardScale = slider("Scoreboard: Scale");
      scoreboardPositionX = slider("Scoreboard: Position X");
      scoreboardPositionY = slider("Scoreboard: Position Y");
      scoreboardFrostedGlass = button("Scoreboard: Frosted glass");
      scoreboardShowScores = button("Scoreboard: Show scores");
      scoreboardEditPosition = button("Scoreboard: Edit position");
      font = button("Font");
      fontWeight = slider("Font: Weight");
      fontSize = slider("Font: Size");
      fontSpacing = slider("Font: Letter spacing");
      fontShadow = button("Font: Shadow");
      openAnimation = button("Open animation");
      openMode = slider("Open animation: Mode");
      openDuration = slider("Open animation: Duration");
      openScale = slider("Open animation: Scale from");
      openFade = button("Open animation: Fade");
      centeredContainers = button("Open animation: Centered containers");
      floatingChest = button("ChestStealer floating chest");
      hotbar = button("Hotbar");
      hotbarScale = slider("Hotbar: Scale");
      hotbarFrostedGlass = button("Hotbar: Frosted glass");
      hotbarItemPop = button("Hotbar: Item pop");
      this.blurSettings = new ArrayList<>(this.settings);
      this.blurSettings.remove(openScale);
      this.blurSettings.remove(openFade);
      registerRenderer();
   }

   @Override
   public ArrayList<Setting> getSettings() {
      return this.blurSettings != null && blurOpening() ? this.blurSettings : this.settings;
   }

   @Override
   public ArrayList<Setting> persistedSettings() {
      return this.settings;
   }

   private static ButtonSetting button(String name) {
      return (ButtonSetting)ModuleManager.setting(instance, name);
   }

   private static SliderSetting slider(String name) {
      return (SliderSetting)ModuleManager.setting(instance, name);
   }

   private static void registerRenderer() {
      if (listener == null) {
         listener = new Object() {
            @SubscribeEvent
            public void onRenderTick(RenderTickEvent event) {
               if (event.phase == Phase.END && CustomGuiModule.instance != null) {
                  if (Overlay.canRender()) {
                     ClickGuiModule.sync();
                     GuiFont.begin();

                     try {
                        HudViewMotion.render(CustomGuiModule::renderScoreboard);
                        CustomGuiModule.renderHotbar();
                     } finally {
                        GuiFont.end();
                     }
                  }
               }
            }

            @SubscribeEvent
            public void onOverlay(Pre event) {
               if (CustomGuiModule.replacesHotbar()) {
                  if (event.type == ElementType.HOTBAR || event.type == ElementType.EXPERIENCE) {
                     event.setCanceled(true);
                  }
               }
            }
         };
         MinecraftForge.EVENT_BUS.register(listener);
         MinecraftForge.EVENT_BUS.register(new FloatingChest());
      }
   }

   public static boolean floatingChestEnabled() {
      return instance != null && instance.isEnabled() && floatingChest != null && floatingChest.isToggled();
   }

   public static boolean replacesHotbar() {
      return instance != null && instance.hotbarEnabled();
   }

   public static void pushStatsTransform() {
      if (instance != null && HOTBAR.pushStatusTransform(instance)) {
         statsDepth++;
      }
   }

   public static void popStatsTransform() {
      if (statsDepth > 0) {
         statsDepth--;
         GlStateManager.func_179121_F();
      }
   }

   public boolean hotbarEnabled() {
      return this.isEnabled() && hotbar != null && hotbar.isToggled();
   }

   public float hotbarScale() {
      return hotbarScale == null ? 1.0F : (float)hotbarScale.getInput();
   }

   public boolean hotbarFrosted() {
      return hotbarFrostedGlass == null || hotbarFrostedGlass.isToggled();
   }

   public boolean hotbarItemPop() {
      return hotbarItemPop == null || hotbarItemPop.isToggled();
   }

   public static Hotbar hotbarHud() {
      return HOTBAR;
   }

   public static boolean replacesScoreboard() {
      return instance != null && instance.scoreboardEnabled();
   }

   public boolean scoreboardEnabled() {
      return this.isEnabled() && scoreboard != null && scoreboard.isToggled();
   }

   @Override
   public void guiButtonToggled(ButtonSetting button) {
      if (button == scoreboardEditPosition) {
         mc.func_147108_a(new ScoreboardPositionEditor());
      } else if (button == scoreboard && scoreboard.isToggled()) {
         HUD.reset();
      } else if (button == hotbar && hotbar.isToggled()) {
         HOTBAR.reset();
      } else if (button == font) {
         GuiFont.reset();
      } else if (button == openAnimation && !openAnimation.isToggled()) {
         GuiOpenAnimation.reset();
      }
   }

   @Override
   public void onEnable() {
      HUD.reset();
      HOTBAR.reset();
      GuiFont.reset();
   }

   @Override
   public void onDisable() {
      GuiOpenAnimation.reset();
   }

   public static Scoreboard scoreboardHud() {
      return HUD;
   }

   public static void renderScoreboard() {
      if (instance != null) {
         HUD.render(instance, false);
      }
   }

   public static void renderHotbar() {
      HOTBAR.render(instance);
   }

   public boolean scoreboardFrosted() {
      return scoreboardFrostedGlass == null || scoreboardFrostedGlass.isToggled();
   }

   public boolean scoreboardShowScores() {
      return scoreboardShowScores != null && scoreboardShowScores.isToggled();
   }

   public float scoreboardScale() {
      return scoreboardScale == null ? 1.0F : (float)scoreboardScale.getInput();
   }

   public float scoreboardPositionX() {
      return scoreboardPositionX == null ? 100.0F : (float)scoreboardPositionX.getInput();
   }

   public float scoreboardPositionY() {
      return scoreboardPositionY == null ? 50.0F : (float)scoreboardPositionY.getInput();
   }

   public void setScoreboardPosition(float percentX, float percentY) {
      if (scoreboardPositionX != null) {
         scoreboardPositionX.setValue(percentX);
      }

      if (scoreboardPositionY != null) {
         scoreboardPositionY.setValue(percentY);
      }
   }

   public static boolean replacesFont() {
      return instance != null && instance.isEnabled() && font != null && font.isToggled();
   }

   public static boolean mediumFont() {
      return fontWeight == null || fontWeight.getInput() >= 1.0;
   }

   public static float fontSize() {
      return fontSize == null ? 1.0F : (float)fontSize.getInput();
   }

   public static float fontSpacing() {
      return fontSpacing == null ? 0.0F : (float)fontSpacing.getInput();
   }

   public static boolean fontShadow() {
      return fontShadow == null || fontShadow.isToggled();
   }

   public static boolean animatesScreens() {
      return instance != null && instance.isEnabled() && openAnimation != null && openAnimation.isToggled();
   }

   public static boolean blurOpening() {
      return openMode != null && openMode.getInput() == 1.0;
   }

   public static void resetProfileMode() {
      if (openMode != null) {
         openMode.setValue(openMode.defaultValue);
      }
   }

   public static float openDuration() {
      return openDuration == null ? 300.0F : (float)openDuration.getInput();
   }

   public static float openScale() {
      return openScale == null ? 0.92F : (float)openScale.getInput();
   }

   public static boolean openFade() {
      return openFade == null || openFade.isToggled();
   }

   public static boolean centeredContainers() {
      return animatesScreens() && centeredContainers != null && centeredContainers.isToggled();
   }
}
