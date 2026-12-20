package xyz.daikirai.module.render;

import java.util.ArrayList;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import net.minecraftforge.fml.common.gameevent.TickEvent.RenderTickEvent;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.gui.ArrayListPositionEditor;
import xyz.daikirai.gui.ColorEditor;
import xyz.daikirai.gui.onyx.hud.ArrayListHud;
import xyz.daikirai.gui.onyx.hud.HudViewMotion;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;

public final class ArrayListModule extends Module {
   public static ArrayListModule instance;
   private static final ArrayListHud HUD = new ArrayListHud();
   private static Object listener;
   private final SliderSetting mode = this.mode("Mode", 0, "Onyx", "Moon");
   private final SliderSetting style = this.mode("Style", 0, "Accent Bar", "Pills", "Text");
   private final SliderSetting animation = this.mode("Animation", 2, "Slide", "Fade", "Slide + Fade", "Scale");
   private final SliderSetting sort = this.mode("Sort", 0, "Longest first", "Shortest first", "A-Z");
   private final SliderSetting colors = this.mode("Colors", 0, "Accent", "Static", "Fade", "Gradient", "Rainbow", "Category");
   private final ColorSetting color = this.colorSetting(new ColorSetting("Color", -8630785));
   private final ColorSetting firstColor = this.colorSetting(new ColorSetting("First Color", -8630785));
   private final ColorSetting secondColor = this.colorSetting(new ColorSetting("Second Color", Theme::hudHighlight));
   private final SliderSetting colorSpeed = this.slider("Color speed", 1.0, 0.1, 5.0, 0.1, "x");
   private final SliderSetting colorSpread = this.slider("Color spread", 12.0, 0.0, 60.0, 1.0, " deg");
   private final ButtonSetting suffix = this.flag("Suffix", true);
   private final ButtonSetting lowercase = this.flag("Lowercase", false);
   private final ButtonSetting showCombat = this.flag("Show combat", true);
   private final ButtonSetting showMovement = this.flag("Show movement", true);
   private final ButtonSetting showPlayer = this.flag("Show player", true);
   private final ButtonSetting showRender = this.flag("Show render", true);
   private final ButtonSetting showOther = this.flag("Show other categories", false);
   private final ButtonSetting background = this.flag("Background", true);
   private final SliderSetting backgroundStyle = this.mode("Background style", 1, "Card", "Rows");
   private final ButtonSetting blur = this.flag("Blur", true);
   private final ButtonSetting dispersionBlur = this.flag("Dispersion blur", true);
   private final SliderSetting dispersionStrength = this.slider("Dispersion strength", 160.0, 50.0, 300.0, 5.0, "%");
   private final ButtonSetting textShadow = this.flag("Text shadow", true);
   private final ButtonSetting outline = this.flag("Outline", false);
   private final SliderSetting scale = this.slider("Scale", 1.0, 0.5, 2.0, 0.05, "x");
   private final SliderSetting rowSpacing = this.slider("Row spacing", 0.0, 0.0, 6.0, 0.5, "");
   private final SliderSetting animationSpeed = this.slider("Animation speed", 1.0, 0.25, 3.0, 0.05, "x");
   private final SliderSetting positionX = this.slider("Position X", 100.0, 0.0, 100.0, 0.01, "%");
   private final SliderSetting positionY = this.slider("Position Y", 12.0, 0.0, 100.0, 0.01, "%");
   private final ButtonSetting editPosition = this.button("Edit position");
   private final ArrayList<Setting> onyxSettings = new ArrayList<>(this.settings);
   public final ArrayListModule.MoonSettings moon = new ArrayListModule.MoonSettings();
   private final ArrayList<Setting> moonSettings = new ArrayList<>();

   public ArrayListModule(int key) {
      super("ArrayList", Category.render, key);
      instance = this;
      this.moonSettings.add(this.mode);
      this.moonSettings.addAll(this.settings.subList(this.onyxSettings.size(), this.settings.size()));
   }

   public boolean isMoon() {
      return this.mode.getInput() == 1.0;
   }

   @Override
   public ArrayList<Setting> getSettings() {
      return this.isMoon() ? this.moonSettings : this.onyxSettings;
   }

   @Override
   public ArrayList<Setting> persistedSettings() {
      return this.settings;
   }

   public String profileSettingKey(Setting setting) {
      return this.onyxSettings.contains(setting) ? setting.getName() : "Moon." + setting.getName();
   }

   public void resetProfileMode() {
      this.mode.setValue(this.mode.defaultValue);
   }

   private SliderSetting slider(String name, double value, double min, double max, double step, String suffix) {
      SliderSetting setting = new SliderSetting(name, "", suffix, value, min, max, step, null, null);
      this.registerSetting(setting);
      return setting;
   }

   private SliderSetting mode(String name, int value, String... options) {
      SliderSetting setting = new SliderSetting(name, "", "", value, 0.0, options.length - 1, 1.0, options, null);
      this.registerSetting(setting);
      return setting;
   }

   private ButtonSetting flag(String name, boolean value) {
      ButtonSetting setting = new ButtonSetting(name, value);
      this.registerSetting(setting);
      return setting;
   }

   private ButtonSetting button(String name) {
      ButtonSetting setting = new ButtonSetting(name);
      this.registerSetting(setting);
      return setting;
   }

   private ColorSetting colorSetting(ColorSetting setting) {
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
               if (event.phase == Phase.END && ArrayListModule.instance != null) {
                  if (Overlay.canRender()) {
                     ClickGuiModule.sync();
                     HudViewMotion.render(() -> ArrayListModule.HUD.render(ArrayListModule.instance, false));
                  }
               }
            }
         };
         MinecraftForge.EVENT_BUS.register(listener);
      }
   }

   @Override
   public void guiButtonToggled(ButtonSetting setting) {
      if (setting == this.editPosition || setting == this.moon.editPosition) {
         mc.func_147108_a(new ArrayListPositionEditor());
      } else if (setting instanceof ColorSetting) {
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

   public static ArrayListHud hud() {
      return HUD;
   }

   public static void renderHud() {
      if (instance != null) {
         HUD.render(instance, false);
      }
   }

   public int style() {
      return (int)this.style.getInput();
   }

   public int animation() {
      return (int)this.animation.getInput();
   }

   public int sortMode() {
      return (int)this.sort.getInput();
   }

   public int colors() {
      return (int)this.colors.getInput();
   }

   public ColorSetting color() {
      return this.color;
   }

   public ColorSetting firstColor() {
      return this.firstColor;
   }

   public ColorSetting secondColor() {
      return this.secondColor;
   }

   public float colorSpeed() {
      return (float)this.colorSpeed.getInput();
   }

   public float colorSpread() {
      return (float)this.colorSpread.getInput();
   }

   public boolean suffix() {
      return this.suffix.isToggled();
   }

   public boolean lowercase() {
      return this.lowercase.isToggled();
   }

   public boolean background() {
      return this.background.isToggled();
   }

   public int backgroundStyle() {
      return (int)this.backgroundStyle.getInput();
   }

   public boolean blur() {
      return this.blur.isToggled();
   }

   public boolean dispersionBlur() {
      return this.dispersionBlur.isToggled();
   }

   public float dispersionStrength() {
      return (float)this.dispersionStrength.getInput() / 100.0F;
   }

   public boolean textShadow() {
      return this.textShadow.isToggled();
   }

   public boolean outline() {
      return this.outline.isToggled();
   }

   public float scale() {
      return (float)(this.isMoon() ? this.moon.scale : this.scale).getInput();
   }

   public void setScale(float value) {
      (this.isMoon() ? this.moon.scale : this.scale).setValue(value);
   }

   public float rowSpacing() {
      return (float)(this.isMoon() ? this.moon.rowSpacing : this.rowSpacing).getInput();
   }

   public float animationSpeed() {
      return (float)(this.isMoon() ? this.moon.animationSpeed : this.animationSpeed).getInput();
   }

   public float positionX() {
      return (float)(this.isMoon() ? this.moon.positionX : this.positionX).getInput();
   }

   public float positionY() {
      return (float)(this.isMoon() ? this.moon.positionY : this.positionY).getInput();
   }

   public void setPosition(float percentX, float percentY) {
      (this.isMoon() ? this.moon.positionX : this.positionX).setValue(percentX);
      (this.isMoon() ? this.moon.positionY : this.positionY).setValue(percentY);
   }

   public boolean includes(Module module) {
      if (module == this || module == ModuleManager.hud || module == ModuleManager.gui || module == ModuleManager.commandLine) {
         return false;
      }

      if (!module.isHidden() && !module.isProfile() && !module.isScript()) {
         boolean moonMode = this.isMoon();
         switch (module.moduleCategory()) {
            case combat:
               return (moonMode ? this.moon.showCombat : this.showCombat).isToggled();
            case movement:
               return (moonMode ? this.moon.showMovement : this.showMovement).isToggled();
            case player:
               return (moonMode ? this.moon.showPlayer : this.showPlayer).isToggled();
            case render:
               return (moonMode ? this.moon.showRender : this.showRender).isToggled();
            default:
               return (moonMode ? this.moon.showOther : this.showOther).isToggled();
         }
      } else {
         return false;
      }
   }

   public final class MoonSettings {
      public final SliderSetting suffixStyle = ArrayListModule.this.mode("Suffix style", 0, "Space", "Dash", "Brackets", "None");
      public final ButtonSetting lowercase = ArrayListModule.this.flag("Lowercase", false);
      public final ButtonSetting shadow = ArrayListModule.this.flag("Text shadow", true);
      public final SliderSetting colors = ArrayListModule.this.mode("Colors", 1, "Static", "Gradient", "Pulse", "Rainbow", "Category");
      public final ColorSetting color = ArrayListModule.this.colorSetting(new ColorSetting("Color", -7491848));
      public final ColorSetting secondColor = ArrayListModule.this.colorSetting(new ColorSetting("Second Color", -25397, 75.0F));
      public final SliderSetting colorSpeed = ArrayListModule.this.slider("Color speed", 0.8, 0.1, 3.0, 0.1, "x");
      public final ButtonSetting background = ArrayListModule.this.flag("Background", true);
      public final ButtonSetting blur = ArrayListModule.this.flag("Blur", true);
      public final SliderSetting backgroundShape = ArrayListModule.this.mode("Background shape", 0, "Stepped", "Rows");
      public final ColorSetting backgroundColor = ArrayListModule.this.colorSetting(
         new ColorSetting("Background color", () -> Theme.scheme().surfaceContainerHigh)
      );
      public final SliderSetting backgroundOpacity = ArrayListModule.this.slider("Background opacity", 70.0, 0.0, 100.0, 1.0, "%");
      public final SliderSetting cornerRadius = ArrayListModule.this.slider("Corner radius", 3.0, 0.0, 6.0, 0.5, "");
      public final SliderSetting sidebar = ArrayListModule.this.mode("Sidebar", 1, "None", "Right", "Left", "Outline");
      public final ButtonSetting sidebarSync = ArrayListModule.this.flag("Sync sidebar color", true);
      public final ColorSetting sidebarColor = ArrayListModule.this.colorSetting(new ColorSetting("Sidebar color", -1));
      public final SliderSetting sidebarWidth = ArrayListModule.this.slider("Sidebar width", 1.5, 0.5, 3.0, 0.25, "");
      public final SliderSetting padding = ArrayListModule.this.slider("Horizontal padding", 5.0, 3.0, 9.0, 0.5, "");
      private final SliderSetting rowSpacing = ArrayListModule.this.slider("Row spacing", 2.0, 0.0, 8.0, 0.5, "");
      private final SliderSetting animationSpeed = ArrayListModule.this.slider("Animation speed", 1.0, 0.25, 3.0, 0.05, "x");
      private final SliderSetting scale = ArrayListModule.this.slider("Scale", 1.0, 0.5, 2.0, 0.05, "x");
      private final SliderSetting positionX = ArrayListModule.this.slider("Position X", 98.0, 0.0, 100.0, 0.01, "%");
      private final SliderSetting positionY = ArrayListModule.this.slider("Position Y", 4.0, 0.0, 100.0, 0.01, "%");
      private final ButtonSetting editPosition = ArrayListModule.this.button("Edit position");
      private final ButtonSetting showCombat = ArrayListModule.this.flag("Show combat", true);
      private final ButtonSetting showMovement = ArrayListModule.this.flag("Show movement", true);
      private final ButtonSetting showPlayer = ArrayListModule.this.flag("Show player", true);
      private final ButtonSetting showRender = ArrayListModule.this.flag("Show render", true);
      private final ButtonSetting showOther = ArrayListModule.this.flag("Show other categories", true);

      private MoonSettings() {
         this.blur.nestInOnyx(this.background, "Blur");
         this.backgroundShape.nestInOnyx(this.background, "Background shape");
         this.backgroundColor.nestInOnyx(this.background, "Background color");
         this.backgroundOpacity.nestInOnyx(this.background, "Background opacity");
         this.cornerRadius.nestInOnyx(this.background, "Corner radius");
      }
   }
}
