package xyz.daikirai.module;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.renderer.GlStateManager;
import xyz.daikirai.gui.HudPositionEditor;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.HudBlur;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.render.ArrayListModule;
import xyz.daikirai.module.render.CustomGuiModule;
import xyz.daikirai.module.render.HealthHeartsModule;
import xyz.daikirai.module.render.KeybindsModule;
import xyz.daikirai.module.render.LyricCardModule;
import xyz.daikirai.module.render.MusicLyricsModule;
import xyz.daikirai.module.render.NotificationsModule;
import xyz.daikirai.module.render.PotionHudModule;
import xyz.daikirai.module.render.TargetHudModule;
import xyz.daikirai.module.render.WatermarkModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.RenderUtils;
import xyz.daikirai.util.Theme;

public class HudModule extends Module {
   public static final String INFO_SEPARATOR = "§7 ";
   public static final int ANIM_MS = 135;
   public static final float SLIDE = 12.0F;
   public static HudModule.Outline outline = HudModule.Outline.Left;
   public static Theme theme = Theme.DEFAULT;
   public static int posX = 5;
   public static int posY = 70;
   public static int fontHeight;
   public static int lineHeight;
   public static SliderSetting outlineSetting;
   public static SliderSetting scale;
   public static SliderSetting themeSetting;
   private static UI backdrop;
   public static ButtonSetting editPosition;
   public static ButtonSetting alignRight;
   public static ButtonSetting alphabeticalSort;
   public static ButtonSetting animate;
   public static ButtonSetting drawBackground;
   public static ButtonSetting lowercase;
   public static ButtonSetting removeClosetModules;
   public static ButtonSetting removeRenderModules;
   public static ButtonSetting removeScripts;
   public static ButtonSetting showModuleInfo;
   private static final HudTransition TRANSITION = new HudTransition();

   public HudModule(int key) {
      super("HUD", Category.render, key);
      backdrop = new UI();
      fontHeight = mc.field_71466_p.field_78288_b;
      lineHeight = fontHeight + 1;
   }

   @Override
   public void link() {
      outlineSetting = (SliderSetting)ModuleManager.setting(this, "Outline");
      scale = (SliderSetting)ModuleManager.setting(this, "Scale");
      themeSetting = (SliderSetting)ModuleManager.setting(this, "Theme");
      editPosition = (ButtonSetting)ModuleManager.setting(this, "Edit position");
      alignRight = (ButtonSetting)ModuleManager.setting(this, "Align right");
      alphabeticalSort = (ButtonSetting)ModuleManager.setting(this, "Alphabetical sort");
      animate = (ButtonSetting)ModuleManager.setting(this, "Animate");
      drawBackground = (ButtonSetting)ModuleManager.setting(this, "Draw background");
      lowercase = (ButtonSetting)ModuleManager.setting(this, "Lowercase");
      removeClosetModules = (ButtonSetting)ModuleManager.setting(this, "Remove closet modules");
      removeRenderModules = (ButtonSetting)ModuleManager.setting(this, "Remove render modules");
      removeScripts = (ButtonSetting)ModuleManager.setting(this, "Remove scripts");
      showModuleInfo = (ButtonSetting)ModuleManager.setting(this, "Show module info");
   }

   @Override
   public void guiButtonToggled(ButtonSetting b) {
      if (b == editPosition) {
         mc.func_147108_a(new HudPositionEditor());
      }
   }

   @Override
   public void guiUpdate() {
      theme = Theme.values()[(int)themeSetting.getInput()];
      outline = HudModule.Outline.values()[(int)outlineSetting.getInput()];
   }

   public static void renderHud() {
      Module module = ModuleManager.get("HUD");
      if (module != null) {
         TRANSITION.render(module.isEnabled(), HudModule::render);
      }
   }

   public static float slide(Module m, long now) {
      if (!animate.isToggled()) {
         return 0.0F;
      } else {
         float f = !alignRight.isToggled() ? -12.0F : 12.0F;
         if (!m.isEnabled()) {
            long l = now - m.hudDisabledAt;
            return l >= 135L ? f : f * ((float)l / 135.0F);
         } else {
            long l = now - m.hudEnabledAt;
            return l >= 135L ? 0.0F : f * (1.0F - (float)l / 135.0F);
         }
      }
   }

   public static float height(Module m, long now) {
      if (!animate.isToggled()) {
         return m.isEnabled() ? lineHeight : 0.0F;
      } else if (m.isEnabled()) {
         long l = now - m.hudEnabledAt;
         return l < 135L ? lineHeight * ((float)l / 135.0F) : lineHeight;
      } else {
         long l = now - m.hudDisabledAt;
         return l < 135L ? lineHeight * (1.0F - (float)l / 135.0F) : 0.0F;
      }
   }

   public static float visibility(Module m, long now) {
      if (animate == null || !animate.isToggled()) {
         return m.isEnabled() ? 1.0F : 0.0F;
      } else if (m.isEnabled()) {
         long l = now - m.hudEnabledAt;
         return l < 135L ? 0.1F + 0.9F * ((float)l / 135.0F) : 1.0F;
      } else {
         long l = now - m.hudDisabledAt;
         return l < 135L ? 1.0F - 0.9F * ((float)l / 135.0F) : 0.0F;
      }
   }

   public static List<Module> listed() {
      ArrayList<Module> list = new ArrayList<>(ModuleManager.hudOrder);
      Iterator<Module> it = list.iterator();

      while (it.hasNext()) {
         Module m = it.next();
         if (m.isHidden()
            || m == ModuleManager.hud
            || m == ModuleManager.gui
            || m == ModuleManager.commandLine
            || m instanceof WatermarkModule
            || m instanceof KeybindsModule
            || m instanceof NotificationsModule
            || m instanceof CustomGuiModule
            || m instanceof TargetHudModule
            || m instanceof PotionHudModule
            || m instanceof HealthHeartsModule
            || m instanceof MusicLyricsModule
            || m instanceof LyricCardModule
            || m instanceof ArrayListModule) {
            it.remove();
         } else if (removeClosetModules.isToggled() && m.isCloset()) {
            it.remove();
         } else if (removeRenderModules.isToggled() && m.moduleCategory() == Category.render) {
            it.remove();
         } else if (removeScripts.isToggled() && m.isScript()) {
            it.remove();
         } else {
            Module velocity = ModuleManager.get("Velocity");
            Module antiKb = ModuleManager.get("AntiKnockback");
            if (m == velocity && antiKb != null && antiKb.isEnabled()) {
               it.remove();
            }
         }
      }

      return list;
   }

   public static void sort() {
      if (alphabeticalSort.isToggled()) {
         ModuleManager.hudOrder.sort((a, b) -> a.getName().compareTo(b.getName()));
      } else {
         ModuleManager.hudOrder.sort((a, b) -> mc.field_71466_p.func_78256_a(b.getDisplayName()) - mc.field_71466_p.func_78256_a(a.getDisplayName()));
      }
   }

   public static void render() {
      List<Module> all = listed();
      long now = System.currentTimeMillis();
      ArrayList<Module> mods = new ArrayList<>();
      ArrayList<Float> heights = new ArrayList<>();
      ArrayList<Float> alphas = new ArrayList<>();

      for (Module m : all) {
         float h = height(m, now);
         if (!(h <= 0.0F)) {
            float a = visibility(m, now);
            if (!(a <= 0.1)) {
               mods.add(m);
               heights.add(h);
               alphas.add(a);
            }
         }
      }

      float sc = (float)scale.getInput();
      ClickGuiModule.sync();
      boolean softBlur = HudBlur.texture() > 0;
      boolean dispersion = !mods.isEmpty() && drawBackground.isToggled() && !softBlur && xyz.daikirai.gui.onyx.material.Theme.hudDispersion();
      if (dispersion) {
         Blur.prepare();
         dispersion = backdrop.dispersionReady();
      }

      if (dispersion || softBlur) {
         backdrop.begin();

         try {
            drawRows(mods, heights, alphas, now, sc, true, true);
         } finally {
            backdrop.end();
         }
      }

      drawRows(mods, heights, alphas, now, sc, dispersion || softBlur, false);
   }

   private static void drawRows(List<Module> mods, List<Float> heights, List<Float> alphas, long now, float sc, boolean dispersion, boolean backdropOnly) {
      float x0 = posX / sc;
      float y = posY / sc;
      float offset = 0.0F;
      float lastWidth = 0.0F;
      int last = mods.size() - 1;

      for (int i = 0; i < mods.size(); i++) {
         Module m = mods.get(i);
         float h = heights.get(i);
         float a = alphas.get(i);
         float slide = slide(m, now);
         int rgb = theme.getRGB(offset);
         if (theme != Theme.RAINBOW) {
            offset = (float)(offset - SettingsModule.themeOffset.getInput());
         } else {
            offset = (float)(offset - 240.0 * SettingsModule.themeOffset.getInput());
         }

         int alpha = (int)(a * 255.0F) & 0xFF;
         int color = RenderUtils.withAlpha(rgb, alpha);
         String s = m.getDisplayName();
         float w = mc.field_71466_p.func_78256_a(s);
         float x = !alignRight.isToggled() ? x0 : x0 - w;
         float ty = y + (h - fontHeight) / 2.0F;
         GlStateManager.func_179094_E();
         if (sc != 1.0F) {
            GlStateManager.func_179152_a(sc, sc, 1.0F);
         }

         GlStateManager.func_179109_b(slide / sc, 0.0F, 0.0F);
         float bgA = (a - 0.1F) / 0.9F;
         int bg = ((int)(26.0F + bgA * 64.0F) & 0xFF) << 24;
         if (backdropOnly || !dispersion && drawBackground.isToggled()) {
            float l = x - 1.0F;
            float r = x + w;
            if (outline.left) {
               l -= 0.5F;
            } else if (outline.right) {
               r += 0.5F;
            } else if (outline == HudModule.Outline.Full) {
               r += 0.5F;
               l -= 0.5F;
            }

            if (backdropOnly) {
               backdrop.alphaPush(a);
               backdrop.hudDispersion(l, ty - 1.0F, r - l, fontHeight + 1.0F, 0.0F, -485157605);
               backdrop.alphaPop();
            } else {
               rect(l, ty + fontHeight, r, ty - 1.0F, bg);
            }
         }

         if (backdropOnly) {
            GlStateManager.func_179121_F();
            y += h;
         } else {
            if (outline != HudModule.Outline.None) {
               if (outline == HudModule.Outline.Full) {
                  fullOutline(i, x, ty, w, lastWidth, color, bg, last);
               } else {
                  if (outline.left) {
                     leftOutline(i, x, ty, w, lastWidth, color, bg);
                  } else if (outline.right) {
                     rightOutline(i, x, ty, w, lastWidth, color, bg);
                  }

                  if (outline.bottom && i == last) {
                     float l = x - 2.5F;
                     float r = x + w + 1.5F;
                     if (outline == HudModule.Outline.Bottom_left) {
                        r -= 1.5F;
                     } else {
                        l += 1.5F;
                     }

                     bottomLine(l, r, ty, color);
                  }
               }
            }

            RenderUtils.shadowText(s, x, ty, color);
            GlStateManager.func_179121_F();
            y += h;
            lastWidth = w;
         }
      }
   }

   private static void rect(float f, float f2, float f3, float f4, int n) {
      RenderUtils.beginRect();
      RenderUtils.rawRect(f, f2, f3, f4, n);
      RenderUtils.endRect();
   }

   private static void fullOutline(int n, float f, float f2, float f3, float f4, int n2, int n3, int n4) {
      RenderUtils.beginRect();
      RenderUtils.rawRect(f - 2.5F, f2 + fontHeight, f - 1.5F, f2 - 1.0F, n2);
      RenderUtils.rawRect(f + f3 + 0.5F, f2 + fontHeight, f + f3 + 1.5F, f2 - 1.0F, n2);
      if (!drawBackground.isToggled()) {
         RenderUtils.rawRect(f + f3 + 1.5F, f2 + fontHeight, f + f3 + 2.0F, f2 - 1.0F, n3);
         RenderUtils.rawRect(f - 1.5F, f2 + fontHeight, f - 1.0F, f2 - 1.0F, n3);
      }

      if (n == 0) {
         RenderUtils.rawRect(f - 2.5F, f2 - 1.0F, f + f3 + 1.5F, f2 - 1.0F - 1.0F, n2);
      } else if (alignRight.isToggled()) {
         RenderUtils.rawRect(f - 2.5F - (f4 - f3), f2 - 1.0F + 1.0F, f - 2.5F, f2 - 1.0F, n2);
      } else {
         RenderUtils.rawRect(f + f3 + 1.5F + (f4 - f3), f2 - 1.0F + 1.0F, f + f3 + 1.5F, f2 - 1.0F, n2);
      }

      RenderUtils.endRect();
      if (n == n4) {
         bottomLine(f - 2.5F, f + f3 + 1.5F, f2, n2);
      }
   }

   private static void leftOutline(int n, float f, float f2, float f3, float f4, int n2, int n3) {
      RenderUtils.beginRect();
      RenderUtils.rawRect(f - 2.5F, f2 + fontHeight, f - 1.5F, f2 - 1.0F, n2);
      if (!drawBackground.isToggled()) {
         RenderUtils.rawRect(f - 1.5F, f2 + fontHeight, f - 1.0F, f2 - 1.0F, n3);
      }

      if (n > 0 && alignRight.isToggled()) {
         RenderUtils.rawRect(f - 2.5F - (f4 - f3), f2 - 1.0F + 1.0F, f - 2.5F, f2 - 1.0F, n2);
      }

      RenderUtils.endRect();
   }

   private static void rightOutline(int n, float f, float f2, float f3, float f4, int n2, int n3) {
      RenderUtils.beginRect();
      RenderUtils.rawRect(f + f3 + 0.5F, f2 + fontHeight, f + f3 + 1.5F, f2 - 1.0F, n2);
      if (!drawBackground.isToggled()) {
         RenderUtils.rawRect(f + f3 + 1.5F, f2 + fontHeight, f + f3 + 2.0F, f2 - 1.0F, n3);
      }

      if (n > 0 && !alignRight.isToggled()) {
         RenderUtils.rawRect(f + f3 + 1.5F + (f4 - f3), f2 - 1.0F + 1.0F, f + f3 + 1.5F, f2 - 1.0F, n2);
      }

      RenderUtils.endRect();
   }

   private static void bottomLine(float f, float f2, float f3, int n) {
      rect(f, f3 + fontHeight, f2, f3 + fontHeight + 1.0F, n);
   }

   public enum Outline {
      None(false, false, false),
      Full(false, false, false),
      Left(true, false, false),
      Bottom_left(true, false, true),
      Right(false, true, false),
      Bottom_right(false, true, true);

      public final boolean left;
      public final boolean right;
      public final boolean bottom;

      Outline(boolean left, boolean right, boolean bottom) {
         this.left = left;
         this.right = right;
         this.bottom = bottom;
      }
   }
}
