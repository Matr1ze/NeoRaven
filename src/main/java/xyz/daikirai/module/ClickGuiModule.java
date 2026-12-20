package xyz.daikirai.module;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.MathHelper;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.ClientConfig;
import xyz.daikirai.client.Profiles;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.CategoryComponent;
import xyz.daikirai.gui.ClickGui;
import xyz.daikirai.gui.Component;
import xyz.daikirai.gui.ModuleComponent;
import xyz.daikirai.gui.onyx.OnyxClickGui;
import xyz.daikirai.gui.onyx.Panel;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.menu.FontSelectScreen;
import xyz.daikirai.gui.onyx.menu.MenuTheme;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.samsara.SamsaraClickGui;
import xyz.daikirai.module.movement.TimerModule;
import xyz.daikirai.module.player.AntiAFKModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.GuiColor;
import xyz.daikirai.util.MoveUtils;
import xyz.daikirai.util.RenderUtils;

public final class ClickGuiModule extends Module {
   public static final String NAME = "Click GUI";
   public static ClickGuiModule instance;
   private static final ClickGuiModule.Style[] STYLE_ORDER = ClickGuiModule.Style.values();
   private final EnumMap<ClickGuiModule.Style, List<Setting>> styleSettings = new EnumMap<>(ClickGuiModule.Style.class);
   private final EnumMap<ClickGuiModule.Style, ArrayList<Setting>> visibleSettings = new EnumMap<>(ClickGuiModule.Style.class);
   private final List<ArrayList<Setting>> samsaraSettings = new ArrayList<>();
   private SliderSetting style;
   private SliderSetting transitionDuration;
   private SliderSetting samsaraLayout;
   private SliderSetting samsaraInterface;
   private SliderSetting samsaraScale;
   private ButtonSetting resetSamsara;
   private final ButtonSetting fontSettings = new ButtonSetting("Font");
   private final SliderSetting languageSettings = new SliderSetting("Client language", "", "", 0.0, 0.0, 1.0, 1.0, new String[]{"English", "简体中文"}, null) {
      @Override
      public double getInput() {
         return UiLanguage.isChinese() ? 1.0 : 0.0;
      }

      @Override
      public void setValue(double value) {
         UiLanguage.Language language = value >= 0.5 ? UiLanguage.Language.CHINESE : UiLanguage.Language.ENGLISH;
         if (language != UiLanguage.current()) {
            UiLanguage.select(language);
         }
      }
   };
   private SamsaraClickGui samsaraScreen;
   public static SliderSetting accent;
   public static SliderSetting backgroundTint;
   public static SliderSetting backgroundOpacity;
   public static SliderSetting blur;
   public static SliderSetting hudBlurOpacity;
   public static ButtonSetting hudBlurBloom;
   public static SliderSetting hudBlurStrength;
   public static SliderSetting hudBloomStrength;
   public static SliderSetting hudShadowStrength;
   public static SliderSetting interfaceScale;
   public static SliderSetting appearance;
   public static ButtonSetting hudTextColor;
   private static ButtonSetting hudDispersion;
   public static ButtonSetting translucentHudBlur;
   public static ButtonSetting softHudBlur;
   public static ButtonSetting followGuiScale;
   public static ButtonSetting frostedGlass;
   public static ButtonSetting liquidGlass;
   public static ButtonSetting hudViewMotion;
   public static SliderSetting hudMotionAmount;
   public static ButtonSetting threeDimensionalHud;
   public static SliderSetting threeDimensionalHudTilt;
   public static ButtonSetting toggleSound;
   public static SliderSetting soundStyle;
   public static ButtonSetting resetWindow;
   public static GuiColor watermarkColor = new GuiColor(57, 146, 229, 255);
   public static GuiColor closedOutlineLeft = new GuiColor(81, 99, 149, 255);
   public static GuiColor closedOutlineRight = new GuiColor(97, 67, 133, 255);
   public static GuiColor categoryNameColor = new GuiColor(220, 220, 220, 255);
   public static GuiColor red = new GuiColor(250, 95, 85, 255);
   public static GuiColor green = new GuiColor(135, 238, 144, 255);
   public static GuiColor enabledColor = new GuiColor(24, 154, 255, 255);
   public static GuiColor disabledColor = new GuiColor(192, 192, 192, 255);
   public static GuiColor scriptColor = new GuiColor(116, 202, 255, 255);
   public static GuiColor errorColor = new GuiColor(255, 80, 80, 255);
   public static GuiColor darkFill = new GuiColor(0, 0, 0, 110);
   public static GuiColor lightFill = new GuiColor(0, 0, 0, 130);
   public static GuiColor categoryFill = darkFill;
   public static GuiColor rainbowLeft = new GuiColor(2L, 0L, 130);
   public static GuiColor rainbowRight = new GuiColor(2L, 700L, 130);
   public static GuiColor whiteOutline = new GuiColor(255, 255, 255, 150);
   public static GuiColor outlineLeft = rainbowLeft;
   public static GuiColor outlineRight = rainbowRight;
   public static ClickGuiModule.Scale guiScale = ClickGuiModule.Scale.Normal;
   public static float blurStrength = 1.7F;
   public static int previousGuiScale;
   private static boolean classicScaleApplied;
   public static boolean movementActive;
   public static SliderSetting scale;
   public static SliderSetting backgroundBlur;
   public static SliderSetting scrollSpeed;
   public static ButtonSetting allowMovement;
   public static ButtonSetting allowRotating;
   public static ButtonSetting darkBackground;
   public static ButtonSetting hidePlayerModel;
   public static ButtonSetting hideWatermark;
   public static ButtonSetting liteMode;
   public static ButtonSetting rainbowOutlines;
   public static ButtonSetting resetPositions;
   public static ButtonSetting saveCategoryPositions;

   public ClickGuiModule(int key) {
      super("Click GUI", Category.client, key);
      instance = this;
      this.languageSettings.notSaved();
      this.languageSettings.describeInOnyx(null, null, Setting.OnyxControl.SEGMENTED);

      for (ClickGuiModule.Style group : ClickGuiModule.Style.values()) {
         this.styleSettings.put(group, new ArrayList<>());
      }
   }

   void registerStyleSetting(String group, Setting setting) {
      this.styleSettings.get(ClickGuiModule.Style.valueOf(group.toUpperCase(Locale.ROOT))).add(setting);
      this.registerSetting(setting);
   }

   private Setting require(ClickGuiModule.Style group, String name) {
      for (Setting setting : this.styleSettings.get(group)) {
         if (setting.getName().equals(name)) {
            return setting;
         }
      }

      throw new IllegalStateException(group + " is missing " + name);
   }

   private ClickGuiModule.Style selectedStyle() {
      return STYLE_ORDER[(int)this.style.getInput()];
   }

   @Override
   public ArrayList<Setting> getSettings() {
      if (this.style == null) {
         return this.settings;
      } else {
         return this.selectedStyle() == ClickGuiModule.Style.SAMSARA
            ? this.samsaraSettings.get(this.samsaraLayout())
            : this.visibleSettings.get(this.selectedStyle());
      }
   }

   public List<Setting> classicSettings() {
      return this.visibleSettings.get(ClickGuiModule.Style.CLASSIC);
   }

   @Override
   public ArrayList<Setting> persistedSettings() {
      return this.settings;
   }

   public int samsaraLayout() {
      return (int)this.samsaraLayout.getInput();
   }

   public boolean samsaraGlass() {
      return this.samsaraLayout() == 1 && this.samsaraInterface.getInput() == 0.0;
   }

   public float samsaraScale() {
      return (float)this.samsaraScale.getInput();
   }

   public String profileSettingKey(Setting setting) {
      for (ClickGuiModule.Style group : ClickGuiModule.Style.values()) {
         if (this.styleSettings.get(group).contains(setting)) {
            return group.name() + "." + setting.getName();
         }
      }

      return setting.getName();
   }

   public void migrateProfile(JsonArray modules) {
      JsonObject classic = null;
      JsonObject onyx = null;

      for (JsonElement entry : modules) {
         JsonObject row = entry.getAsJsonObject();
         if (row.has("name") && !row.get("name").isJsonNull()) {
            String name = row.get("name").getAsString();
            if ("Click GUI".equals(name)) {
               return;
            }

            if ("Gui".equals(name)) {
               classic = row;
            }

            if ("Onyx ClickGUI".equals(name)) {
               onyx = row;
            }
         }
      }

      if (classic != null || onyx != null) {
         boolean useClassic = classic != null && (onyx == null || binding(onyx) == 0 && binding(classic) != 0);
         JsonObject source = useClassic ? classic : onyx;
         JsonObject merged = new JsonObject();
         merged.addProperty("name", "Click GUI");
         merged.addProperty("Style", useClassic ? 1 : 0);
         merged.addProperty("keybind", binding(source));

         for (String property : new String[]{"hidden", "holdBind"}) {
            if (source.has(property)) {
               merged.add(property, source.get(property));
            }
         }

         this.copyLegacySettings(classic, ClickGuiModule.Style.CLASSIC, merged);
         this.copyLegacySettings(onyx, ClickGuiModule.Style.ONYX, merged);
         modules.add(merged);
      }
   }

   private void copyLegacySettings(JsonObject source, ClickGuiModule.Style group, JsonObject merged) {
      if (source != null) {
         for (Setting row : this.styleSettings.get(group)) {
            if (source.has(row.getName())) {
               merged.add(this.profileSettingKey(row), source.get(row.getName()));
            }
         }
      }
   }

   private static int binding(JsonObject source) {
      JsonElement key = source.get("keybind");
      return key != null && key.isJsonPrimitive() && key.getAsJsonPrimitive().isNumber() ? key.getAsInt() : 0;
   }

   @Override
   public void link() {
      accent = (SliderSetting)this.require(ClickGuiModule.Style.ONYX, "Accent");
      backgroundTint = (SliderSetting)this.require(ClickGuiModule.Style.ONYX, "Background tint");
      backgroundOpacity = (SliderSetting)this.require(ClickGuiModule.Style.ONYX, "Background opacity");
      blur = (SliderSetting)this.require(ClickGuiModule.Style.ONYX, "Blur");
      interfaceScale = (SliderSetting)this.require(ClickGuiModule.Style.ONYX, "Scale");
      appearance = (SliderSetting)this.require(ClickGuiModule.Style.ONYX, "Appearance");
      appearance.notSaved();
      hudTextColor = (ButtonSetting)this.require(ClickGuiModule.Style.ONYX, "HUD text color");
      hudDispersion = (ButtonSetting)this.require(ClickGuiModule.Style.ONYX, "HUD dispersion");
      translucentHudBlur = (ButtonSetting)this.require(ClickGuiModule.Style.ONYX, "Translucent HUD blur");
      softHudBlur = (ButtonSetting)this.require(ClickGuiModule.Style.ONYX, "Soft HUD blur");
      hudBlurBloom = (ButtonSetting)this.require(ClickGuiModule.Style.ONYX, "HUD Blur + Bloom");
      hudBlurStrength = (SliderSetting)this.require(ClickGuiModule.Style.ONYX, "HUD blur strength");
      hudBloomStrength = (SliderSetting)this.require(ClickGuiModule.Style.ONYX, "HUD bloom strength");
      hudShadowStrength = (SliderSetting)this.require(ClickGuiModule.Style.ONYX, "HUD shadow strength");
      hudBlurBloom.describeInOnyx(hudBlurBloom.getName(), null, Setting.OnyxControl.DEFAULT);
      hudBlurStrength.nestInOnyx(hudBlurBloom, hudBlurStrength.getName());
      hudBloomStrength.nestInOnyx(hudBlurBloom, hudBloomStrength.getName());
      hudShadowStrength.nestInOnyx(hudBlurBloom, hudShadowStrength.getName());
      hudBlurOpacity = (SliderSetting)this.require(ClickGuiModule.Style.ONYX, "HUD blur opacity");
      followGuiScale = (ButtonSetting)this.require(ClickGuiModule.Style.ONYX, "Follow GUI scale");
      frostedGlass = (ButtonSetting)this.require(ClickGuiModule.Style.ONYX, "Frosted glass");
      liquidGlass = (ButtonSetting)this.require(ClickGuiModule.Style.ONYX, "Liquid Glass");
      toggleSound = (ButtonSetting)this.require(ClickGuiModule.Style.ONYX, "Toggle sound");
      soundStyle = (SliderSetting)this.require(ClickGuiModule.Style.ONYX, "Sound style");
      resetWindow = (ButtonSetting)this.require(ClickGuiModule.Style.ONYX, "Reset window");
      scale = (SliderSetting)this.require(ClickGuiModule.Style.CLASSIC, "Scale");
      backgroundBlur = (SliderSetting)this.require(ClickGuiModule.Style.CLASSIC, "Background blur");
      scrollSpeed = (SliderSetting)this.require(ClickGuiModule.Style.CLASSIC, "Scroll speed");
      allowMovement = (ButtonSetting)this.require(ClickGuiModule.Style.CLASSIC, "Allow movement");
      allowRotating = (ButtonSetting)this.require(ClickGuiModule.Style.CLASSIC, "Allow rotating");
      darkBackground = (ButtonSetting)this.require(ClickGuiModule.Style.CLASSIC, "Dark background");
      hidePlayerModel = (ButtonSetting)this.require(ClickGuiModule.Style.CLASSIC, "Hide player model");
      hideWatermark = (ButtonSetting)this.require(ClickGuiModule.Style.CLASSIC, "Hide watermark");
      liteMode = (ButtonSetting)this.require(ClickGuiModule.Style.CLASSIC, "Lite mode");
      rainbowOutlines = (ButtonSetting)this.require(ClickGuiModule.Style.CLASSIC, "Rainbow outlines");
      resetPositions = (ButtonSetting)this.require(ClickGuiModule.Style.CLASSIC, "Reset positions");
      saveCategoryPositions = (ButtonSetting)this.require(ClickGuiModule.Style.CLASSIC, "Save category positions");
      saveCategoryPositions.notSaved();
      this.transitionDuration = (SliderSetting)ModuleManager.setting(this, "Transition duration");
      hudViewMotion = (ButtonSetting)ModuleManager.setting(this, "View motion");
      hudMotionAmount = (SliderSetting)ModuleManager.setting(this, "Motion amount");
      threeDimensionalHud = (ButtonSetting)ModuleManager.setting(this, "3D HUD");
      threeDimensionalHudTilt = (SliderSetting)ModuleManager.setting(this, "3D tilt");
      this.style = (SliderSetting)this.settings.get(0);
      this.samsaraLayout = (SliderSetting)this.require(ClickGuiModule.Style.SAMSARA, "Samsara layout");
      this.samsaraInterface = (SliderSetting)this.require(ClickGuiModule.Style.SAMSARA, "Interface");
      this.samsaraScale = (SliderSetting)this.require(ClickGuiModule.Style.SAMSARA, "Scale");
      this.resetSamsara = (ButtonSetting)this.require(ClickGuiModule.Style.SAMSARA, "Reset Samsara layout");

      for (ClickGuiModule.Style group : ClickGuiModule.Style.values()) {
         ArrayList<Setting> visible = new ArrayList<>();
         visible.add(this.style);
         if (group == ClickGuiModule.Style.ONYX) {
            visible.add(this.languageSettings);
         }

         visible.add(this.transitionDuration);
         visible.add(hudViewMotion);
         visible.add(hudMotionAmount);
         visible.add(threeDimensionalHud);
         visible.add(threeDimensionalHudTilt);
         if (group == ClickGuiModule.Style.ONYX) {
            visible.add(this.fontSettings);
         }

         visible.addAll(this.styleSettings.get(group));
         this.visibleSettings.put(group, visible);
      }

      for (int layout = 0; layout < this.samsaraLayout.options.length; layout++) {
         ArrayList<Setting> visible = new ArrayList<>(this.visibleSettings.get(ClickGuiModule.Style.SAMSARA));
         visible.add(2, accent);
         visible.add(3, appearance);
         visible.add(4, liquidGlass);
         visible.add(5, hudDispersion);
         visible.add(6, translucentHudBlur);
         visible.add(7, softHudBlur);
         visible.add(8, hudBlurOpacity);
         visible.add(9, frostedGlass);
         visible.addAll(8, Arrays.asList(hudBlurBloom, hudBlurStrength, hudBloomStrength, hudShadowStrength));
         if (layout != 1) {
            visible.remove(this.samsaraInterface);
         }

         this.samsaraSettings.add(visible);
      }

      syncModeFromMenu(MenuTheme.dark());
      sync();
   }

   public static long transitionDuration() {
      return instance != null && instance.transitionDuration != null ? (long)instance.transitionDuration.getInput() : 320L;
   }

   @Override
   public void guiButtonToggled(ButtonSetting b) {
      if (b == this.fontSettings && mc.field_71462_r instanceof OnyxClickGui) {
         mc.func_147108_a(new FontSelectScreen(mc.field_71462_r));
      } else if (b != hudBlurBloom && b != softHudBlur && b != translucentHudBlur) {
         if (b == liquidGlass) {
            exclusiveHudGlass(liquidGlass);
            syncLiquidGlass();
         } else if (b == resetWindow) {
            Panel.resetOffset();
         } else if (b == this.resetSamsara) {
            if (this.samsaraScreen == null) {
               this.samsaraScreen = new SamsaraClickGui(this);
            }

            this.samsaraScreen.resetLayouts();
         } else {
            if (b == rainbowOutlines) {
               if (rainbowOutlines.isToggled()) {
                  outlineLeft = rainbowLeft;
                  outlineRight = rainbowRight;
                  return;
               }

               outlineLeft = outlineRight = whiteOutline;
            } else if (b == darkBackground) {
               categoryFill = darkBackground.isToggled() ? darkFill : lightFill;
            } else if (b == resetPositions) {
               resetPositions();
            } else if (b == saveCategoryPositions) {
               ClientConfig.save();
            }
         }
      } else {
         if (b.isToggled()) {
            if (b == hudBlurBloom) {
               softHudBlur.set(false);
               translucentHudBlur.set(false);
            } else {
               hudBlurBloom.set(false);
            }
         }

         exclusiveHudGlass(b);
         sync();
      }
   }

   public static boolean toggleSound() {
      return toggleSound == null || toggleSound.isToggled();
   }

   public static int soundStyle() {
      return soundStyle == null ? 0 : (int)Math.round(soundStyle.getInput());
   }

   public static boolean leverSound() {
      return soundStyle() == 1;
   }

   public static void sync() {
      if (liquidGlass != null && translucentHudBlur != null && liquidGlass.isToggled() && translucentHudBlur.isToggled()) {
         translucentHudBlur.set(false);
      }

      if (accent != null) {
         int index = (int)accent.getInput();
         index = Material.clamp(index, 0, Theme.ACCENTS.length - 1);
         Theme.accent(Theme.ACCENTS[index]);
      }

      if (backgroundTint != null) {
         Theme.tint((float)(backgroundTint.getInput() / 100.0));
      }

      if (backgroundOpacity != null) {
         Theme.panelOpacity((float)(backgroundOpacity.getInput() / 100.0));
      }

      if (blur != null) {
         Theme.blur((float)(blur.getInput() / 100.0));
         Blur.radius(8.0F * Theme.blur());
      }

      if (interfaceScale != null) {
         Theme.scale((float)interfaceScale.getInput());
      }

      if (followGuiScale != null) {
         Theme.followGuiScale(followGuiScale.isToggled());
      }

      if (frostedGlass != null) {
         Theme.frost(frostedGlass.isToggled());
      }

      syncLiquidGlass();
      if (hudTextColor != null) {
         Theme.hudTextColor(hudTextColor.isToggled());
      }

      if (hudDispersion != null) {
         Theme.hudDispersion(hudDispersion.isToggled());
      }

      if (translucentHudBlur != null) {
         Theme.translucentHudBlur(translucentHudBlur.isToggled());
      }

      if (softHudBlur != null) {
         Theme.softHudBlur(softHudBlur.isToggled());
      }

      if (hudBlurBloom != null) {
         Theme.hudBlurBloom(
            hudBlurBloom.isToggled(),
            (float)hudBlurStrength.getInput() * 0.01F,
            (float)hudBloomStrength.getInput() * 0.01F,
            (float)hudShadowStrength.getInput() * 0.01F
         );
      }

      if (hudBlurOpacity != null) {
         Theme.hudBlurOpacity((float)(hudBlurOpacity.getInput() / 100.0));
      }

      if (appearance != null) {
         int mode = appearanceMode();
         Theme.translucent(mode == 2);
         MenuTheme.setDark(mode != 1);
         MenuTheme.setGlass(mode == 2);
      }

      syncModeFromMenu(MenuTheme.dark());
   }

   private static void exclusiveHudGlass(ButtonSetting enabled) {
      ButtonSetting other = enabled == liquidGlass ? translucentHudBlur : (enabled == translucentHudBlur ? liquidGlass : null);
      if (other != null && enabled.isToggled() && other.isToggled()) {
         other.set(false);
         Profiles.markModified();
         if (other == liquidGlass) {
            syncLiquidGlass();
         }
      }
   }

   private static void syncLiquidGlass() {
      if (liquidGlass != null && Theme.liquidGlass() != liquidGlass.isToggled()) {
         Theme.liquidGlass(liquidGlass.isToggled());
         Blur.request();
      }
   }

   private static int appearanceMode() {
      return Material.clamp((int)Math.round(appearance.getInput()), 0, 2);
   }

   public static void syncModeFromMenu(boolean dark) {
      if (appearance != null) {
         double wanted = MenuTheme.glass() ? 2.0 : (dark ? 0.0 : 1.0);
         if (appearance.getInput() != wanted) {
            appearance.value = wanted;
            appearance.input = wanted;
         }
      }
   }

   public static void restoreScale() {
      if (classicScaleApplied) {
         classicScaleApplied = false;
         mc.field_71474_y.field_74335_Z = previousGuiScale;
         RenderUtils.updateResolution();
      }
   }

   public static void updateMovement() {
      if (mc.field_71462_r instanceof ClickGui && mc.field_71439_g != null) {
         boolean consoleClosed = !CommandLineModule.open;
         boolean move = allowMovement.isToggled() && consoleClosed;
         boolean rotate = allowRotating.isToggled() && consoleClosed;
         if (move) {
            setMoveKeys(false);
            if (ModuleManager.enabled("AntiAFK") != null) {
               AntiAFKModule.pressKeys();
            }
         } else if (movementActive) {
            setMoveKeys(true);
         }

         if (rotate) {
            rotate();
         }

         movementActive = move;
      } else {
         movementActive = false;
      }
   }

   private static void setMoveKeys(boolean release) {
      KeyBinding[] keys = new KeyBinding[]{
         mc.field_71474_y.field_74351_w,
         mc.field_71474_y.field_74368_y,
         mc.field_71474_y.field_74366_z,
         mc.field_71474_y.field_74370_x,
         mc.field_71474_y.field_74314_A,
         mc.field_71474_y.field_74311_E
      };

      for (KeyBinding k : keys) {
         KeyBinding.func_74510_a(k.func_151463_i(), !release && GameSettings.func_100015_a(k));
      }
   }

   private static void rotate() {
      float yaw = 0.0F;
      float pitch = 0.0F;
      if (Keyboard.isKeyDown(205)) {
         yaw += 8.0F;
      }

      if (Keyboard.isKeyDown(203)) {
         yaw -= 8.0F;
      }

      if (Keyboard.isKeyDown(200)) {
         pitch -= 5.0F;
      }

      if (Keyboard.isKeyDown(208)) {
         pitch += 5.0F;
      }

      if (yaw != 0.0F) {
         yaw = (float)(yaw + (Math.random() - 0.5));
         mc.field_71439_g.field_70177_z += yaw;
      }

      if (pitch != 0.0F) {
         pitch = (float)(pitch + (Math.random() - 0.5));
         mc.field_71439_g.field_70125_A = MathHelper.func_76131_a(mc.field_71439_g.field_70125_A + pitch, -90.0F, 90.0F);
      }
   }

   public static void applyScale() {
      classicScaleApplied = true;
      previousGuiScale = mc.field_71474_y.field_74335_Z;
      if (previousGuiScale != guiScale.guiScale) {
         mc.field_71474_y.field_74335_Z = guiScale.guiScale;
      }

      RenderUtils.updateResolution();
   }

   public static void resetPositions() {
      float y = 5.0F;

      for (CategoryComponent c : ClickGui.categories) {
         for (Component comp : c.modules) {
            ModuleComponent m = (ModuleComponent)comp;
            if (m.opened) {
               m.toggleOpen();
            }
         }

         c.setX(5.0F);
         c.setY(y);
         c.setOpened(false);
         y += 20.0F;
      }
   }

   @Override
   public void guiUpdate() {
      sync();
      guiScale = ClickGuiModule.Scale.values()[(int)scale.getInput()];
      blurStrength = (float)(3.4 * (backgroundBlur.getInput() / 100.0));
      updateMovement();
   }

   private ClickGuiModule.Style screenStyle(GuiScreen current) {
      if (current instanceof ClickGui) {
         return ClickGuiModule.Style.CLASSIC;
      } else if (current instanceof OnyxClickGui) {
         return ClickGuiModule.Style.ONYX;
      } else {
         return current instanceof SamsaraClickGui ? ClickGuiModule.Style.SAMSARA : null;
      }
   }

   public void updateScreenStyle(GuiScreen current) {
      if (current == mc.field_71462_r && this.screenStyle(current) != this.selectedStyle() && !Mouse.isButtonDown(0)) {
         this.openSelected();
      }
   }

   @Override
   public boolean canBeEnabled() {
      if (this.screenStyle(mc.field_71462_r) != null) {
         return false;
      } else if (this.selectedStyle() == ClickGuiModule.Style.CLASSIC && TimerModule.slowed() && TimerModule.instance.getKeycode() != 0) {
         Chat.moduleMessage(this, "&cDisable timer to open GUI!");
         return false;
      } else {
         return true;
      }
   }

   @Override
   public void onEnable() {
      try {
         this.openSelected();
      } finally {
         this.disable();
      }
   }

   private void openSelected() {
      switch (this.selectedStyle()) {
         case CLASSIC:
            if (mc.field_71441_e != null && TimerModule.speed > 0.0F) {
               MoveUtils.resetTimer();
            }

            this.guiUpdate();
            applyScale();
            ClickGui.instance.initMain();
            mc.func_147108_a(ClickGui.instance);
            break;
         case SAMSARA:
            if (this.samsaraScreen == null) {
               this.samsaraScreen = new SamsaraClickGui(this);
            }

            mc.func_147108_a(this.samsaraScreen);
            break;
         default:
            sync();
            mc.func_147108_a(new OnyxClickGui());
      }
   }

   public enum Scale {
      Small(1),
      Normal(2),
      Large(3);

      public final int guiScale;

      Scale(int guiScale) {
         this.guiScale = guiScale;
      }
   }

   private enum Style {
      ONYX,
      CLASSIC,
      SAMSARA;
   }
}
