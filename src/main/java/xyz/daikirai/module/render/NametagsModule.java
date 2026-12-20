package xyz.daikirai.module.render;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import net.minecraftforge.fml.common.gameevent.TickEvent.RenderTickEvent;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.gui.ColorEditor;
import xyz.daikirai.gui.onyx.hud.Nametags;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.SliderSetting;

public final class NametagsModule extends Module {
   public static NametagsModule instance;
   private static final Nametags HUD = new Nametags();
   private static Object listener;
   private final SliderSetting scale = this.slider("Scale", 1.0, 0.5, 2.0, 0.05, "x");
   private final ButtonSetting autoScale = this.flag("Auto scale", true);
   private final ButtonSetting frostedGlass = this.flag("Frosted glass", true);
   private final ButtonSetting background = this.flag("Background", true);
   private final SliderSetting backgroundOpacity = this.slider("Background opacity", 62.0, 0.0, 100.0, 1.0, "%");
   private final ColorSetting backgroundColor = this.colorSetting("Background color", -15724010, 0.0F);
   private final ColorSetting textColor = this.colorSetting("Text color", -1, 0.0F);
   private final ButtonSetting outline = this.flag("Outline", false);
   private final ButtonSetting showRank = this.flag("Show rank", true);
   private final ButtonSetting showHealth = this.flag("Show health", true);
   private final ButtonSetting showPing = this.flag("Show ping", true);
   private final ButtonSetting showDistance = this.flag("Show distance", false);
   private final ButtonSetting showItems = this.flag("Show items", true);
   private final ButtonSetting renderSelf = this.flag("Render self", false);
   private final ButtonSetting showInvis = this.flag("Show invis", false);
   private final SliderSetting distance = this.slider("Distance", 64.0, 8.0, 256.0, 4.0, "m");
   private final ButtonSetting disableInLobby = this.flag("Disable in lobby", true);

   public NametagsModule(int key) {
      super("Nametags", Category.render, key);
      instance = this;
      this.backgroundColor.setAppearance(-15724010, false);
      this.textColor.setAppearance(-1, false);
   }

   private SliderSetting slider(String name, double value, double min, double max, double step, String suffix) {
      SliderSetting setting = new SliderSetting(name, "", suffix, value, min, max, step, null, null);
      this.registerSetting(setting);
      return setting;
   }

   private ButtonSetting flag(String name, boolean value) {
      ButtonSetting setting = new ButtonSetting(name, value);
      this.registerSetting(setting);
      return setting;
   }

   private ColorSetting colorSetting(String name, int value, float hueShift) {
      ColorSetting setting = new ColorSetting(name, value, hueShift);
      this.registerSetting(setting);
      return setting;
   }

   @Override
   public void link() {
      registerRenderer();
   }

   private static void registerRenderer() {
      if (listener == null) {
         listener = new Object() {
            @SubscribeEvent
            public void onRenderTick(RenderTickEvent event) {
               if (event.phase == Phase.END && NametagsModule.instance != null) {
                  if (Overlay.canRender()) {
                     ClickGuiModule.sync();
                     NametagsModule.HUD.render(NametagsModule.instance, event.renderTickTime);
                  }
               }
            }
         };
         MinecraftForge.EVENT_BUS.register(listener);
      }
   }

   @Override
   public void guiButtonToggled(ButtonSetting setting) {
      if (setting instanceof ColorSetting) {
         mc.func_147108_a(new ColorEditor(mc.field_71462_r, (ColorSetting)setting));
      }
   }

   @Override
   public void onEnable() {
      HUD.reset();
   }

   @Override
   public void onDisable() {
   }

   public static Nametags hud() {
      return HUD;
   }

   public float scale() {
      return (float)this.scale.getInput();
   }

   public boolean autoScale() {
      return this.autoScale.isToggled();
   }

   public boolean frosted() {
      return this.frostedGlass.isToggled();
   }

   public boolean background() {
      return this.background.isToggled();
   }

   public float backgroundOpacity() {
      return (float)this.backgroundOpacity.getInput();
   }

   public ColorSetting backgroundColor() {
      return this.backgroundColor;
   }

   public ColorSetting textColor() {
      return this.textColor;
   }

   public boolean outline() {
      return this.outline.isToggled();
   }

   public boolean showRank() {
      return this.showRank.isToggled();
   }

   public boolean showHealth() {
      return this.showHealth.isToggled();
   }

   public boolean showPing() {
      return this.showPing.isToggled();
   }

   public boolean showDistance() {
      return this.showDistance.isToggled();
   }

   public boolean showItems() {
      return this.showItems.isToggled();
   }

   public boolean renderSelf() {
      return this.renderSelf.isToggled();
   }

   public boolean showInvis() {
      return this.showInvis.isToggled();
   }

   public float distance() {
      return (float)this.distance.getInput();
   }

   public boolean disableInLobby() {
      return this.disableInLobby.isToggled();
   }
}
