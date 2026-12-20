package xyz.daikirai.gui.onyx.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.render.WatermarkModule;

final class CountdownIsland {
   static final float WIDTH = 192.0F;
   static final float HEIGHT = 52.0F;
   static final float RADIUS = 18.0F;
   static final float COMPACT_WIDTH = 91.0F;
   static final float COMPACT_HEIGHT = 24.0F;
   private static final float COMPACT_END_PADDING = 8.0F;
   private static final float CENTER_Y = 26.0F;
   private static final float TOGGLE_X = 137.0F;
   private static final float CANCEL_X = 170.0F;
   private static final float BUTTON_RADIUS = 12.5F;
   private static final String HOURGLASS = "\ue88c";
   private static final String PAUSE = "\ue034";
   private static final String PLAY = "\ue037";
   private static final Typeface.Style TIME = Typeface.google(16.0F, 20.0F, true);
   private static final Typeface.Style COMPACT_TIME = Typeface.google(12.0F, 16.0F, true);
   private static final Typeface.Style LABEL = Typeface.custom(9.0F, 8.5F, 12.0F, true);
   private float x;
   private float y;
   private float scale;

   void setHitArea(float left, float top, float width, float height) {
      this.scale = fit(width, height);
      this.x = left + (width - 192.0F * this.scale) / 2.0F;
      this.y = top + (height - 52.0F * this.scale) / 2.0F;
   }

   void clearHitArea() {
      this.scale = 0.0F;
   }

   CountdownIsland.Button buttonAt(float mouseX, float mouseY) {
      if (this.scale <= 0.0F) {
         return CountdownIsland.Button.NONE;
      } else {
         float localX = (mouseX - this.x) / this.scale;
         float localY = (mouseY - this.y) / this.scale;
         if (insideButton(localX, localY, 137.0F)) {
            return CountdownIsland.Button.TOGGLE;
         } else {
            return insideButton(localX, localY, 170.0F) ? CountdownIsland.Button.CANCEL : CountdownIsland.Button.NONE;
         }
      }
   }

   CountdownIsland.Button hovered(Minecraft mc, ScaledResolution resolution) {
      if (!WatermarkModule.countdownControlsVisible()) {
         return CountdownIsland.Button.NONE;
      }

      float mouseX = (float)(Mouse.getX() * resolution.func_78326_a()) / mc.field_71443_c;
      float mouseY = resolution.func_78328_b() - (float)(Mouse.getY() * resolution.func_78328_b()) / mc.field_71440_d - 1.0F;
      return this.buttonAt(mouseX, mouseY);
   }

   static void drawCompact(UI ui, Scheme scheme, float width, float height, String time) {
      float scale = fit(width, height, 91.0F, 24.0F);
      if (!(scale <= 0.0F)) {
         ui.push();
         ui.translate(0.0F, (height - 24.0F * scale) / 2.0F);
         ui.scale(scale, 0.0F, 0.0F);
         ui.icon("\ue88c", 15.0F, 12.0F, 14.0F, scheme.primary);
         ui.text(COMPACT_TIME, time, width / scale - 8.0F, 12.0F, scheme.onSurface, 2);
         ui.pop();
      }
   }

   static void draw(UI ui, Scheme scheme, float width, float height, String time, boolean paused, CountdownIsland.Button hover) {
      float scale = fit(width, height);
      ui.push();
      ui.translate((width - 192.0F * scale) / 2.0F, (height - 52.0F * scale) / 2.0F);
      ui.scale(scale, 0.0F, 0.0F);
      ui.icon("\ue88c", 23.0F, 26.0F, 20.0F, scheme.primary);
      ui.text(TIME, time, 42.0F, 20.0F, scheme.onSurface, 0);
      ui.text(LABEL, UiLanguage.text(paused ? "Countdown paused" : "Counting down"), 42.0F, 37.0F, scheme.onSurfaceVariant, 0);
      int accent = Theme.accent();
      int toggleInk = Material.lstarFromArgb(accent) >= 50.0 ? -16777216 : -1;
      int toggleFill = hover == CountdownIsland.Button.TOGGLE ? Material.mix(accent, toggleInk, 0.08F) : accent;
      ui.circle(137.0F, 26.0F, 12.5F, toggleFill);
      ui.icon(paused ? "\ue037" : "\ue034", 137.0F, 26.0F, 16.0F, toggleInk);
      ui.circle(170.0F, 26.0F, 12.5F, Material.withAlpha(scheme.onSurface, hover == CountdownIsland.Button.CANCEL ? 0.3F : 0.19F));
      ui.icon("\ue5cd", 170.0F, 26.0F, 15.0F, scheme.onSurface);
      ui.pop();
   }

   private static float fit(float width, float height) {
      return fit(width, height, 192.0F, 52.0F);
   }

   private static float fit(float width, float height, float designWidth, float designHeight) {
      return Math.max(0.0F, Math.min(width / designWidth, height / designHeight));
   }

   private static boolean insideButton(float x, float y, float centerX) {
      float dx = x - centerX;
      float dy = y - 26.0F;
      return dx * dx + dy * dy <= 156.25F;
   }

   enum Button {
      NONE,
      TOGGLE,
      CANCEL;
   }
}
