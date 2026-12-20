package xyz.daikirai.module.render;

import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.util.ChatAllowedCharacters;
import net.minecraftforge.client.event.GuiScreenEvent.DrawScreenEvent.Pre;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import net.minecraftforge.fml.common.gameevent.TickEvent.RenderTickEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.gui.ClickGui;
import xyz.daikirai.gui.IslandPositionEditor;
import xyz.daikirai.gui.IslandTextEditor;
import xyz.daikirai.gui.onyx.OnyxClickGui;
import xyz.daikirai.gui.onyx.hud.HudViewMotion;
import xyz.daikirai.gui.onyx.hud.InfoBar;
import xyz.daikirai.gui.onyx.hud.Island;
import xyz.daikirai.gui.onyx.hud.NowPlaying;
import xyz.daikirai.gui.onyx.render.GuiFont;
import xyz.daikirai.gui.samsara.SamsaraClickGui;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.other.CountdownModule;
import xyz.daikirai.module.player.ChestStealerModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.music.MusicIsland;

public final class WatermarkModule extends Module {
   public static WatermarkModule instance;
   public static final String DEFAULT_ISLAND_TEXT = "NeoRaven";
   public static final int MAX_ISLAND_TEXT = 64;
   private String islandText = "NeoRaven";
   private static final Island ISLAND = new Island();
   private static final InfoBar INFO_BAR = new InfoBar();
   private static Object listener;
   private ArrayList<Setting> visibleSettings;
   private int visibleKey = -1;
   public static ButtonSetting moduleToggles;
   public static ButtonSetting showLogo;
   private static ButtonSetting editIslandText;
   public static ButtonSetting showIsland;
   public static ButtonSetting frostedGlass;
   public static ButtonSetting scaffoldBlocks;
   public static ButtonSetting editPosition;
   public static ButtonSetting nowPlaying;
   public static ButtonSetting bedProgress;
   public static ButtonSetting gappleProgress;
   public static ButtonSetting velocityDelay;
   public static ButtonSetting flyBps;
   public static ButtonSetting debug;
   public static ButtonSetting debugMove;
   public static ButtonSetting debugLanding;
   public static ButtonSetting debugAttack;
   public static ButtonSetting debugHurt;
   public static ButtonSetting infoPanel;
   public static ButtonSetting infoFps;
   public static ButtonSetting infoPing;
   public static ButtonSetting infoServer;
   public static ButtonSetting tablist;
   public static ButtonSetting tablistFrostedGlass;
   public static ButtonSetting tablistServerText;
   public static ButtonSetting tablistShowPing;
   public static SliderSetting islandStyle;
   public static SliderSetting samsaraX;
   public static SliderSetting samsaraY;
   public static SliderSetting hold;
   public static SliderSetting islandScale;
   public static SliderSetting positionX;
   public static SliderSetting positionY;
   public static SliderSetting lowBlocks;
   public static SliderSetting tablistScale;
   public static SliderSetting miniSize;
   public static SliderSetting musicDisplay;
   public static ButtonSetting chestStealer;
   public static SliderSetting chestStealerScale;
   public static final int STYLE_NEORAVEN = 0;
   public static final int STYLE_SAMSARA = 1;

   public WatermarkModule(int key) {
      super("Watermark", Category.render, key);
      instance = this;
   }

   @Override
   public void link() {
      islandStyle = slider("Island");
      samsaraX = slider("Samsara: Position X");
      samsaraY = slider("Samsara: Position Y");
      moduleToggles = button("Module toggles");
      showLogo = button("Logo");
      showIsland = button("Show island");
      editIslandText = button("Edit island text");
      frostedGlass = button("Frosted glass");
      scaffoldBlocks = button("Scaffold blocks");
      editPosition = button("Edit position");
      nowPlaying = button("Now playing");
      bedProgress = button("Bed progress");
      gappleProgress = button("Gapple progress");
      velocityDelay = button("Velocity delay");
      flyBps = button("Fly bps");
      debug = button("Debug");
      debugMove = button("Debug: Move");
      debugLanding = button("Debug: Landing");
      debugAttack = button("Debug: Attack");
      debugHurt = button("Debug: Hurt");
      infoPanel = button("Info panel");
      infoFps = button("Info: fps");
      infoPing = button("Info: ping");
      infoServer = button("Info: server");
      hold = slider("Hold");
      islandScale = slider("Scale");
      miniSize = slider("Mini size");
      musicDisplay = slider("Music: Display");
      positionX = slider("Position X");
      positionY = slider("Position Y");
      lowBlocks = slider("Low blocks");
      tablist = button("Tablist");
      tablistScale = slider("Tablist: Scale");
      tablistFrostedGlass = button("Tablist: Frosted glass");
      tablistServerText = button("Tablist: Server text");
      tablistShowPing = button("Tablist: Show ping");
      chestStealer = button("ChestStealer");
      chestStealerScale = slider("ChestStealer: Scale");
      debug.describeInOnyx(debug.getName(), null, Setting.OnyxControl.DEFAULT);
      debugMove.nestInOnyx(debug, "Move");
      debugLanding.nestInOnyx(debug, "Landing");
      debugAttack.nestInOnyx(debug, "Attack");
      debugHurt.nestInOnyx(debug, "Hurt");
      infoPanel.describeInOnyx(infoPanel.getName(), null, Setting.OnyxControl.DEFAULT);
      infoFps.nestInOnyx(infoPanel, "FPS");
      infoPing.nestInOnyx(infoPanel, "Ping");
      infoServer.nestInOnyx(infoPanel, "Server");
      tablist.describeInOnyx(tablist.getName(), null, Setting.OnyxControl.DEFAULT);
      tablistScale.nestInOnyx(tablist, "Scale");
      tablistFrostedGlass.nestInOnyx(tablist, "Frosted glass");
      tablistServerText.nestInOnyx(tablist, "Server text");
      tablistShowPing.nestInOnyx(tablist, "Show ping");
      registerRenderer();
   }

   private static ButtonSetting button(String name) {
      for (Setting setting : instance.settings) {
         if (name.equals(setting.getName())) {
            return setting instanceof ButtonSetting ? (ButtonSetting)setting : null;
         }
      }

      throw new IllegalStateException("Watermark has no setting " + name);
   }

   private static SliderSetting slider(String name) {
      for (Setting setting : instance.settings) {
         if (name.equals(setting.getName())) {
            return setting instanceof SliderSetting ? (SliderSetting)setting : null;
         }
      }

      throw new IllegalStateException("Watermark has no setting " + name);
   }

   private static void registerRenderer() {
      if (listener == null) {
         listener = new Object() {
            @SubscribeEvent
            public void onChestDraw(Pre event) {
               if (event.gui == WatermarkModule.mc.field_71462_r && WatermarkModule.replacesChestScreen()) {
                  ChestStealerModule.instance.visualSession().replacedScreen = true;
                  event.setCanceled(true);
               }
            }

            @SubscribeEvent
            public void onChestMouse(net.minecraftforge.client.event.GuiScreenEvent.MouseInputEvent.Pre event) {
               if (event.gui == WatermarkModule.mc.field_71462_r && WatermarkModule.replacesChestScreen()) {
                  event.setCanceled(true);
               }
            }

            @SubscribeEvent
            public void onChestKey(net.minecraftforge.client.event.GuiScreenEvent.KeyboardInputEvent.Pre event) {
               if (event.gui == WatermarkModule.mc.field_71462_r
                  && WatermarkModule.replacesChestScreen()
                  && Keyboard.getEventKey() != 1
                  && Keyboard.getEventKey() != WatermarkModule.mc.field_71474_y.field_151445_Q.func_151463_i()) {
                  event.setCanceled(true);
               }
            }

            @SubscribeEvent
            public void onIslandMouse(net.minecraftforge.client.event.GuiScreenEvent.MouseInputEvent.Pre event) {
               if (event.gui == WatermarkModule.mc.field_71462_r && Mouse.getEventButton() == 0 && WatermarkModule.islandVisible()) {
                  if (!Mouse.getEventButtonState()) {
                     if (WatermarkModule.ISLAND.releaseCountdownClick()) {
                        event.setCanceled(true);
                     }
                  } else {
                     boolean countdown = WatermarkModule.countdownControlsVisible();
                     boolean music = WatermarkModule.islandChatVisible() && MusicIsland.hasTrack();
                     if (countdown || music) {
                        ScaledResolution resolution = new ScaledResolution(WatermarkModule.mc);
                        float x = (float)(Mouse.getEventX() * resolution.func_78326_a()) / WatermarkModule.mc.field_71443_c;
                        float y = resolution.func_78328_b() - (float)(Mouse.getEventY() * resolution.func_78328_b()) / WatermarkModule.mc.field_71440_d - 1.0F;
                        if (countdown && WatermarkModule.ISLAND.countdownClick(x, y) || music && WatermarkModule.ISLAND.musicClick(x, y)) {
                           event.setCanceled(true);
                        }
                     }
                  }
               }
            }

            @SubscribeEvent
            public void onRenderTick(RenderTickEvent event) {
               if (event.phase == Phase.END && WatermarkModule.instance != null) {
                  boolean overlay = Overlay.canRender();
                  boolean countdownOverScreen = WatermarkModule.countdownControlsVisible();
                  if (overlay || countdownOverScreen || WatermarkModule.islandChatVisible() && MusicIsland.hasTrack()) {
                     ClickGuiModule.sync();
                     NowPlaying.setEnabled(WatermarkModule.instance.isEnabled() && WatermarkModule.instance.nowPlaying() || NotificationsModule.needsMedia());
                     HudViewMotion.render(() -> WatermarkModule.renderHud(overlay || countdownOverScreen, overlay));
                  } else {
                     WatermarkModule.ISLAND.hideTabList();
                  }
               }
            }
         };
         MinecraftForge.EVENT_BUS.register(listener);
      }
   }

   public static void renderHud(boolean island, boolean infoBar) {
      if (instance != null) {
         GuiFont.begin();

         try {
            if (infoBar) {
               INFO_BAR.render(instance);
            }

            if (island) {
               if (islandVisible()) {
                  ISLAND.render(instance, false);
               } else {
                  ISLAND.hideTabList();
               }
            }
         } finally {
            GuiFont.end();
         }
      }
   }

   @Override
   public void guiButtonToggled(ButtonSetting button) {
      if (button == editPosition) {
         mc.func_147108_a(new IslandPositionEditor());
      } else if (button == editIslandText && !samsaraMode() && mc.field_71462_r != null) {
         mc.func_147108_a(new IslandTextEditor(mc.field_71462_r, this));
      } else if (button == showLogo && !samsaraMode()) {
         ISLAND.refreshIdleLabel();
      }
   }

   @Override
   public void onEnable() {
      ISLAND.reset();
      INFO_BAR.reset();
   }

   @Override
   public void onDisable() {
      NowPlaying.setEnabled(false);
   }

   private static boolean islandChatVisible() {
      return mc.field_71441_e != null
         && mc.field_71439_g != null
         && !mc.field_71474_y.field_74319_N
         && !mc.field_71474_y.field_74330_P
         && mc.field_71462_r instanceof GuiChat;
   }

   public static boolean islandVisible() {
      return showIsland == null || showIsland.isToggled();
   }

   public static boolean countdownVisible() {
      return instance != null && instance.isEnabled() && islandVisible() && CountdownModule.active() != null;
   }

   public static boolean countdownControlsVisible() {
      if (!countdownVisible() || mc.field_71474_y.field_74319_N || mc.field_71474_y.field_74330_P) {
         return false;
      } else {
         return mc.field_71462_r instanceof OnyxClickGui
            ? ((OnyxClickGui)mc.field_71462_r).countdownHudReady()
            : mc.field_71462_r instanceof ClickGui || mc.field_71462_r instanceof SamsaraClickGui || islandChatVisible();
      }
   }

   public static Island island() {
      return ISLAND;
   }

   public static float topHudBottom(float left, float right, float bottom) {
      if (instance != null && instance.isEnabled()) {
         float edge = 0.0F;
         if (instance.infoPanel() && INFO_BAR.left() < right && INFO_BAR.left() + INFO_BAR.width() > left && INFO_BAR.top() < bottom) {
            edge = INFO_BAR.top() + INFO_BAR.height();
         }

         if (islandVisible() && ISLAND.left() < right && ISLAND.left() + ISLAND.width() > left && ISLAND.top() < bottom + edge) {
            edge = Math.max(edge, ISLAND.top() + ISLAND.height());
         }

         return edge;
      } else {
         return 0.0F;
      }
   }

   public static boolean chestStealerEnabled() {
      return instance != null && instance.isEnabled() && chestStealer != null && chestStealer.isToggled();
   }

   public static boolean replacesChestScreen() {
      return !samsaraMode()
         && islandVisible()
         && chestStealerEnabled()
         && mc.field_71441_e != null
         && !mc.field_71474_y.field_74319_N
         && !mc.field_71474_y.field_74330_P
         && mc.field_71462_r instanceof GuiChest
         && ChestStealerModule.instance != null
         && ChestStealerModule.instance.visualSession() != null;
   }

   public static float chestStealerScaleFactor() {
      return chestStealerScale == null ? 1.0F : (float)chestStealerScale.getInput();
   }

   public boolean announceToggles() {
      return moduleToggles == null || moduleToggles.isToggled();
   }

   public String islandText() {
      return this.islandText;
   }

   public void setIslandText(String value) {
      String text = ChatAllowedCharacters.func_71565_a(value).trim();
      int length = Math.min(64, text.length());
      if (length > 0 && Character.isHighSurrogate(text.charAt(length - 1))) {
         length--;
      }

      this.islandText = length == 0 ? "NeoRaven" : text.substring(0, length);
   }

   public boolean logo() {
      return showLogo == null || showLogo.isToggled();
   }

   public boolean frosted() {
      return frostedGlass == null || frostedGlass.isToggled();
   }

   public boolean scaffoldGauge() {
      return scaffoldBlocks == null || scaffoldBlocks.isToggled();
   }

   public boolean nowPlaying() {
      return nowPlaying == null || nowPlaying.isToggled();
   }

   public static int islandStyleIndex() {
      return islandStyle == null ? 0 : Math.round((float)islandStyle.getInput());
   }

   public static boolean samsaraMode() {
      return islandStyleIndex() == 1;
   }

   public float samsaraPositionX() {
      return samsaraX == null ? 50.0F : (float)samsaraX.getInput();
   }

   public float samsaraPositionY() {
      return samsaraY == null ? 0.0F : (float)samsaraY.getInput();
   }

   public boolean bedProgress() {
      return bedProgress == null || bedProgress.isToggled();
   }

   public boolean gappleProgress() {
      return gappleProgress == null || gappleProgress.isToggled();
   }

   public boolean velocityDelay() {
      return velocityDelay == null || velocityDelay.isToggled();
   }

   public boolean debug() {
      return debug != null && debug.isToggled();
   }

   public boolean debugMove() {
      return debugMove == null || debugMove.isToggled();
   }

   public boolean debugLanding() {
      return debugLanding == null || debugLanding.isToggled();
   }

   public boolean debugAttack() {
      return debugAttack == null || debugAttack.isToggled();
   }

   public boolean debugHurt() {
      return debugHurt == null || debugHurt.isToggled();
   }

   @Override
   public ArrayList<Setting> getSettings() {
      int key = (samsaraMode() ? 1 : 0) | (this.debug() ? 2 : 0);
      if (this.visibleSettings == null || key != this.visibleKey) {
         this.visibleKey = key;
         this.visibleSettings = this.buildVisible(key);
      }

      return this.visibleSettings;
   }

   private ArrayList<Setting> buildVisible(int key) {
      boolean samsara = (key & 1) != 0;
      boolean debugRows = (key & 2) != 0;
      ArrayList<Setting> visible = new ArrayList<>(this.settings.size());

      for (Setting setting : this.settings) {
         String name = setting.getName();
         if (isSharedIslandSetting(name)) {
            visible.add(setting);
         } else if (!samsara && !isHiddenSamsaraSetting(name) && (!isDebugSubSetting(name) || debugRows)) {
            visible.add(setting);
         }
      }

      return visible;
   }

   private static boolean isSharedIslandSetting(String name) {
      return "Island".equals(name) || "Edit position".equals(name);
   }

   private static boolean isHiddenSamsaraSetting(String name) {
      return name != null && name.startsWith("Samsara:");
   }

   @Override
   public ArrayList<Setting> persistedSettings() {
      return this.settings;
   }

   private static boolean isDebugSubSetting(String name) {
      return "Debug: Move".equals(name) || "Debug: Landing".equals(name) || "Debug: Attack".equals(name) || "Debug: Hurt".equals(name);
   }

   public boolean flyBps() {
      return flyBps == null || flyBps.isToggled();
   }

   public static boolean islandOwnsFlyBps() {
      WatermarkModule module = instance;
      return module != null && module.isEnabled() && module.flyBps() && islandVisible();
   }

   public boolean infoPanel() {
      return !samsaraMode() && (infoPanel == null || infoPanel.isToggled());
   }

   public boolean infoFps() {
      return infoFps == null || infoFps.isToggled();
   }

   public boolean infoPing() {
      return infoPing == null || infoPing.isToggled();
   }

   public boolean infoServer() {
      return infoServer == null || infoServer.isToggled();
   }

   public float holdSeconds() {
      return hold == null ? 0.8F : (float)hold.getInput();
   }

   public float islandScale() {
      if (samsaraMode()) {
         return 1.0F;
      } else {
         return islandScale == null ? 1.0F : (float)islandScale.getInput();
      }
   }

   public static float miniSizeFactor() {
      return miniSize == null ? 1.0F : (float)miniSize.getInput();
   }

   public static boolean musicShowsLyric() {
      return musicDisplay != null && Math.round(musicDisplay.getInput()) == 1L;
   }

   public float positionX() {
      if (samsaraMode()) {
         return this.samsaraPositionX();
      } else {
         return positionX == null ? 50.0F : (float)positionX.getInput();
      }
   }

   public float positionY() {
      if (samsaraMode()) {
         return this.samsaraPositionY();
      } else {
         return positionY == null ? 0.0F : (float)positionY.getInput();
      }
   }

   public float lowBlockCount() {
      return lowBlocks == null ? 32.0F : (float)lowBlocks.getInput();
   }

   public void setPosition(float percentX, float percentY) {
      if (samsaraMode()) {
         if (samsaraX != null) {
            samsaraX.setValue(percentX);
         }

         if (samsaraY != null) {
            samsaraY.setValue(percentY);
         }
      } else {
         if (positionX != null) {
            positionX.setValue(percentX);
         }

         if (positionY != null) {
            positionY.setValue(percentY);
         }
      }
   }

   public static boolean replacesTablist() {
      return !samsaraMode() && islandVisible() && instance != null && instance.isEnabled() && tablist != null && tablist.isToggled() && Overlay.canRender();
   }

   public static boolean tablistHeld() {
      Minecraft mc = Minecraft.func_71410_x();
      return replacesTablist() && mc.field_71462_r == null && mc.func_147114_u() != null && mc.field_71474_y.field_74321_H.func_151470_d();
   }

   public static boolean tablistFrosted() {
      return tablistFrostedGlass == null || tablistFrostedGlass.isToggled();
   }

   public static boolean tablistShowsServerText() {
      return tablistServerText == null || tablistServerText.isToggled();
   }

   public static boolean tablistShowsPing() {
      return tablistShowPing == null || tablistShowPing.isToggled();
   }

   public static float tablistScaleFactor() {
      return tablistScale == null ? 1.0F : (float)tablistScale.getInput();
   }
}
