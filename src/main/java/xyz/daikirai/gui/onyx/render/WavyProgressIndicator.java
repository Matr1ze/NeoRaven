package xyz.daikirai.gui.onyx.render;

import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Theme;

public final class WavyProgressIndicator {
   private static final float TAU = (float) (Math.PI * 2);
   private static final float DEFAULT_WAVELENGTH = 24.0F;
   private static final float DEFAULT_AMPLITUDE = 1.0F;
   private static final float DEFAULT_SPEED = 24.0F;
   private static Shader shader;
   private static boolean shaderFailed;

   private WavyProgressIndicator() {
   }

   public static void drawLinear(UI ui, float x, float y, float width, float height, float progress) {
      drawLinear(ui, x, y, width, height, progress, WavyProgressIndicator.Style.material());
   }

   public static void drawLinear(UI ui, float x, float y, float width, float height, float progress, WavyProgressIndicator.Style style) {
      if (valid(ui, width, height)) {
         style = style == null ? WavyProgressIndicator.Style.material() : style;
         float value = unit(progress);
         float stroke = linearStroke(height);
         float amplitude = style.amplitude * Math.max(0.0F, (height - stroke) * 0.5F);
         float trackY = y + (height - stroke) * 0.5F;
         if (value <= 0.0F) {
            ui.rounded(x, trackY, width, stroke, stroke * 0.5F, style.trackColor);
         } else if (value >= 1.0F) {
            boolean drawn = drawWave(ui, x, y, width, height, false, 0.0F, 1.0F, 0.0F, stroke, 0.0F, style, phase(style));
            if (!drawn) {
               ui.rounded(x, trackY, width, stroke, stroke * 0.5F, style.indicatorColor);
            }
         } else {
            float waveAmplitude = amplitude * determinateAmplitude(value);
            float wavePhase = phase(style);
            boolean drawn = drawWave(ui, x, y, width, height, false, 0.0F, value, 0.0F, stroke, waveAmplitude, style, wavePhase);
            float trackStartX;
            if (!drawn) {
               float fillWidth = Math.max(0.0F, width * value);
               ui.rounded(x, trackY, fillWidth, stroke, stroke * 0.5F, style.indicatorColor);
               trackStartX = x + fillWidth;
            } else {
               trackStartX = x + stroke + value * (width - stroke);
            }

            float remaining = x + width - trackStartX;
            if (remaining > 0.0F) {
               ui.rounded(trackStartX, trackY, remaining, stroke, stroke * 0.5F, style.trackColor);
            }
         }
      }
   }

   public static void drawLinearIndeterminate(UI ui, float x, float y, float width, float height) {
      drawLinearIndeterminate(ui, x, y, width, height, WavyProgressIndicator.Style.material());
   }

   public static void drawLinearIndeterminate(UI ui, float x, float y, float width, float height, WavyProgressIndicator.Style style) {
      if (valid(ui, width, height)) {
         style = style == null ? WavyProgressIndicator.Style.material() : style;
         float stroke = linearStroke(height);
         float amplitude = style.amplitude * Math.max(0.0F, (height - stroke) * 0.5F);
         float trackY = y + (height - stroke) * 0.5F;
         float t = cycle((float)(seconds() * 0.34F), 2.0F);
         float travel = t < 1.0F ? t : 2.0F - t;
         travel = travel * travel * (3.0F - 2.0F * travel);
         float segment = 0.18F + 0.24F * (0.5F + 0.5F * (float)Math.sin(seconds() * 1.8F));
         float start = travel * (1.0F - segment);
         ui.rounded(x, trackY, width, stroke, stroke * 0.5F, style.trackColor);
         boolean drawn = drawWave(ui, x, y, width, height, false, start, start + segment, 0.0F, stroke, amplitude, style, phase(style));
         if (!drawn) {
            float fillWidth = width * segment;
            ui.rounded(x + width * start, trackY, fillWidth, stroke, stroke * 0.5F, style.indicatorColor);
         }
      }
   }

   public static void drawCircular(UI ui, float centerX, float centerY, float diameter, float progress) {
      float stroke = Math.min(4.0F, Math.max(1.0F, diameter * 0.12F));
      drawCircular(ui, centerX, centerY, diameter, stroke, progress, WavyProgressIndicator.Style.material());
   }

   public static void drawCircular(UI ui, float centerX, float centerY, float diameter, float stroke, float progress, WavyProgressIndicator.Style style) {
      if (valid(ui, diameter, diameter) && !(stroke <= 0.0F)) {
         style = style == null ? WavyProgressIndicator.Style.material() : style;
         float value = unit(progress);
         stroke = Math.min(stroke, diameter * 0.25F);
         float outer = diameter * 0.5F;
         float maxAmplitude = Math.min(Math.max(0.0F, (outer - stroke) * 0.5F), diameter * 0.1F);
         float amplitude = style.amplitude * maxAmplitude * determinateAmplitude(value);
         float baseRadius = Math.max(stroke, outer - stroke * 0.5F - maxAmplitude);
         float trackRadius = baseRadius + stroke * 0.5F;
         ui.outline(centerX - trackRadius, centerY - trackRadius, trackRadius * 2.0F, trackRadius * 2.0F, trackRadius, stroke, style.trackColor);
         if (!(value <= 0.0F)) {
            if (value >= 1.0F) {
               ui.outline(centerX - trackRadius, centerY - trackRadius, trackRadius * 2.0F, trackRadius * 2.0F, trackRadius, stroke, style.indicatorColor);
            } else {
               boolean drawn = drawWave(
                  ui, centerX - outer, centerY - outer, diameter, diameter, true, 0.0F, value, baseRadius, stroke, amplitude, style, phase(style)
               );
               if (!drawn) {
                  drawFallbackArc(ui, centerX, centerY, baseRadius, stroke, 0.0F, value, style.indicatorColor);
               }
            }
         }
      }
   }

   public static void drawCircularIndeterminate(UI ui, float centerX, float centerY, float diameter) {
      float stroke = Math.min(4.0F, Math.max(1.0F, diameter * 0.12F));
      drawCircularIndeterminate(ui, centerX, centerY, diameter, stroke, WavyProgressIndicator.Style.material());
   }

   public static void drawCircularIndeterminate(UI ui, float centerX, float centerY, float diameter, float stroke, WavyProgressIndicator.Style style) {
      if (valid(ui, diameter, diameter) && !(stroke <= 0.0F)) {
         style = style == null ? WavyProgressIndicator.Style.material() : style;
         stroke = Math.min(stroke, diameter * 0.25F);
         float outer = diameter * 0.5F;
         float maxAmplitude = Math.min(Math.max(0.0F, (outer - stroke) * 0.5F), diameter * 0.1F);
         float amplitude = style.amplitude * maxAmplitude;
         float baseRadius = Math.max(stroke, outer - stroke * 0.5F - maxAmplitude);
         float trackRadius = baseRadius + stroke * 0.5F;
         ui.outline(centerX - trackRadius, centerY - trackRadius, trackRadius * 2.0F, trackRadius * 2.0F, trackRadius, stroke, style.trackColor);
         double time = seconds();
         float start = (float)(time * 0.18F % 1.0);
         float sweep = 0.2F + 0.16F * (0.5F + 0.5F * (float)Math.sin(time * 1.7F));
         boolean drawn = drawWave(
            ui, centerX - outer, centerY - outer, diameter, diameter, true, start, sweep, baseRadius, stroke, amplitude, style, phase(style)
         );
         if (!drawn) {
            drawFallbackArc(ui, centerX, centerY, baseRadius, stroke, start, sweep, style.indicatorColor);
         }
      }
   }

   private static boolean drawWave(
      UI ui,
      float x,
      float y,
      float width,
      float height,
      boolean circular,
      float start,
      float end,
      float baseRadius,
      float stroke,
      float amplitude,
      WavyProgressIndicator.Style style,
      float phase
   ) {
      if (!(ui.alpha() <= 0.0F) && (circular || !(end <= start)) && (!circular || !(end <= 0.0F))) {
         Shader wave = shader();
         if (wave != null && wave.valid()) {
            float alpha = Material.alpha(style.indicatorColor) / 255.0F * ui.alpha();
            wave.use();
            wave.uniform2f("uHalfExtents", width * 0.5F, height * 0.5F);
            wave.uniform1i("uCircular", circular ? 1 : 0);
            wave.uniform1f("uStart", start);
            wave.uniform1f("uEnd", end);
            wave.uniform1f("uBaseRadius", baseRadius);
            wave.uniform1f("uThickness", stroke);
            wave.uniform1f("uAmplitude", amplitude);
            wave.uniform1f("uWavelength", style.wavelength);
            wave.uniform1f("uPhase", phase);
            int color = style.indicatorColor;
            GlStateManager.func_179090_x();
            GL11.glColor4f(Material.red(color) / 255.0F, Material.green(color) / 255.0F, Material.blue(color) / 255.0F, alpha);
            float centerX = x + width * 0.5F;
            float centerY = y + height * 0.5F;
            GL11.glBegin(7);
            vertex(x, y, centerX, centerY);
            vertex(x, y + height, centerX, centerY);
            vertex(x + width, y + height, centerX, centerY);
            vertex(x + width, y, centerX, centerY);
            GL11.glEnd();
            Shader.unbind();
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.func_179117_G();
            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private static void vertex(float x, float y, float centerX, float centerY) {
      GL11.glTexCoord2f(x - centerX, y - centerY);
      GL11.glVertex2f(x, y);
   }

   private static void drawFallbackArc(UI ui, float centerX, float centerY, float radius, float stroke, float start, float sweep, int color) {
      int segments = Math.max(8, (int)Math.ceil(Math.abs(sweep) * Math.PI * 2.0 * radius / 2.0));
      float a0 = start * (float) (Math.PI * 2) - (float) (Math.PI / 2);
      float span = sweep * (float) (Math.PI * 2);
      int alphaColor = Material.scaleAlpha(color, ui.alpha());
      GL11.glBegin(5);

      for (int i = 0; i <= segments; i++) {
         float t = (float)i / segments;
         float angle = a0 + span * t;
         float cos = (float)Math.cos(angle);
         float sin = (float)Math.sin(angle);
         setColor(alphaColor);
         GL11.glVertex2f(centerX + cos * (radius + stroke * 0.5F), centerY + sin * (radius + stroke * 0.5F));
         setColor(alphaColor);
         GL11.glVertex2f(centerX + cos * (radius - stroke * 0.5F), centerY + sin * (radius - stroke * 0.5F));
      }

      GL11.glEnd();
      resetColor();
   }

   private static void setColor(int color) {
      GL11.glColor4f(Material.red(color) / 255.0F, Material.green(color) / 255.0F, Material.blue(color) / 255.0F, Material.alpha(color) / 255.0F);
   }

   private static void resetColor() {
      GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
      GlStateManager.func_179117_G();
   }

   private static float linearStroke(float height) {
      return Math.min(height, Math.max(1.0F, Math.min(4.0F, height * 0.36F)));
   }

   private static float determinateAmplitude(float progress) {
      if (progress <= 0.1F || progress >= 0.95F) {
         return 0.0F;
      } else if (progress < 0.14F) {
         return (progress - 0.1F) / 0.04F;
      } else {
         return progress > 0.9F ? (0.95F - progress) / 0.05F : 1.0F;
      }
   }

   private static float unit(float value) {
      return Float.isNaN(value) ? 0.0F : Material.clamp(value, 0.0F, 1.0F);
   }

   private static float phase(WavyProgressIndicator.Style style) {
      double value = seconds() * style.speed / style.wavelength * (float) (Math.PI * 2);
      return (float)(value % (float) (Math.PI * 2));
   }

   private static double seconds() {
      return System.nanoTime() / 1.0E9;
   }

   private static float cycle(float value, float length) {
      float result = value % length;
      return result < 0.0F ? result + length : result;
   }

   private static boolean valid(UI ui, float width, float height) {
      return ui != null
         && width > 0.0F
         && height > 0.0F
         && !Float.isNaN(width)
         && !Float.isNaN(height)
         && !Float.isInfinite(width)
         && !Float.isInfinite(height);
   }

   private static Shader shader() {
      if (shader == null && !shaderFailed) {
         shader = Shader.load("onyx_wavy_progress", "onyx_shape");
         shaderFailed = !shader.valid();
      }

      return shader;
   }

   public static final class Style {
      public final float wavelength;
      public final float amplitude;
      public final float speed;
      public final int indicatorColor;
      public final int trackColor;

      public Style(float wavelength, float amplitude, float speed, int indicatorColor, int trackColor) {
         this.wavelength = !Float.isNaN(wavelength) && !Float.isInfinite(wavelength) ? Math.max(4.0F, wavelength) : 24.0F;
         this.amplitude = !Float.isNaN(amplitude) && !Float.isInfinite(amplitude) ? Material.clamp(amplitude, 0.0F, 1.0F) : 1.0F;
         this.speed = !Float.isNaN(speed) && !Float.isInfinite(speed) ? speed : 24.0F;
         this.indicatorColor = indicatorColor;
         this.trackColor = trackColor;
      }

      public static WavyProgressIndicator.Style material() {
         return new WavyProgressIndicator.Style(24.0F, 1.0F, 24.0F, Theme.scheme().primary, Theme.scheme().primaryContainer);
      }
   }
}
