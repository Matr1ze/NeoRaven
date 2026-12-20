package xyz.daikirai.music;

import java.util.Arrays;
import java.util.List;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.gui.onyx.render.TtfFont;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;

final class FullscreenLyricText {
   private static Shader shader;

   private FullscreenLyricText() {
   }

   private static void vertex(float x, float y, float u, float v, float wipe, float du, float dv, float glow, boolean shaderReady) {
      GL11.glTexCoord2f(u, v);
      if (shaderReady) {
         GL13.glMultiTexCoord4f(33986, wipe, du, dv, glow);
      }

      GL11.glVertex2f(x, y);
   }

   static float smooth(float fraction) {
      float t = Material.clamp(fraction, 0.0F, 1.0F);
      return t * t * (3.0F - 2.0F * t);
   }

   static final class Line {
      final String text;
      final Typeface.Style style;
      final float size;
      final float[] caret;
      final TtfFont[] fonts;
      final FullscreenLyricText.Timing[] timings;
      final boolean exactTimings;

      Line(String text, Typeface.Style style, List<LyricWord> words, boolean exactTimings) {
         this.text = text;
         this.style = style;
         this.exactTimings = exactTimings;
         this.size = style.font().size() * style.scale();
         this.fonts = new TtfFont[text.length()];
         this.caret = new float[text.length() + 1];

         for (int i = 0; i < text.length(); i++) {
            char character = text.charAt(i);
            TtfFont font = style.fontFor(character);
            this.fonts[i] = font;
            this.caret[i + 1] = this.caret[i] + font.advance(character) * this.size / font.size();
         }

         this.timings = this.matchTimings(words);
      }

      float width(int start, int end) {
         return this.caret[end] - this.caret[start];
      }

      private FullscreenLyricText.Timing[] matchTimings(List<LyricWord> words) {
         if (words.isEmpty()) {
            return null;
         }

         StringBuilder source = new StringBuilder();

         for (LyricWord word : words) {
            source.append(word.text);
         }

         if (!source.toString().trim().equals(this.text)) {
            return null;
         }

         int leading = 0;

         while (leading < source.length() && source.charAt(leading) <= ' ') {
            leading++;
         }

         int offset = -leading;
         FullscreenLyricText.Timing[] result = new FullscreenLyricText.Timing[this.text.length()];

         for (LyricWord word : words) {
            int start = Math.max(0, offset);
            offset += word.text.length();
            int end = Math.min(offset, this.text.length());
            if (start < end) {
               FullscreenLyricText.Timing timing = new FullscreenLyricText.Timing(word, this.caret[start], this.width(start, end));
               Arrays.fill(result, start, end, timing);
            }
         }

         return result;
      }
   }

   static final class Run {
      final FullscreenLyricText.Line line;
      final int start;
      final int end;
      final String text;
      private TtfFont.Glyph[] glyphs;

      Run(FullscreenLyricText.Line line, int start, int end) {
         this.line = line;
         this.start = start;
         this.end = end;
         this.text = line.text.substring(start, end);
      }

      void draw(UI ui, float x, float centerY, int ink, float opacity, float softness, long position, boolean highlight, boolean animated) {
         if (!(opacity < 0.005F)) {
            FullscreenLyricText.Timing[] timings = highlight ? this.line.timings : null;
            if (timings == null && softness < 0.035F) {
               ui.text(this.line.style, this.text, x, centerY, Material.withAlpha(ink, opacity), 0);
            } else {
               if (FullscreenLyricText.shader == null) {
                  FullscreenLyricText.shader = Shader.load("onyx_music_lyrics");
               }

               boolean shaderReady = FullscreenLyricText.shader.valid();
               GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
               if (this.glyphs == null) {
                  this.glyphs = new TtfFont.Glyph[this.end - this.start];

                  for (int i = this.start; i < this.end; i++) {
                     this.glyphs[i - this.start] = this.line.fonts[i].glyph(this.line.text.charAt(i));
                  }
               }

               float baseline = centerY + this.line.style.ascent() * 0.5F;
               float alpha = opacity * ui.alpha();
               float red = Material.red(ink) / 255.0F;
               float green = Material.green(ink) / 255.0F;
               float blue = Material.blue(ink) / 255.0F;
               float feather = this.line.size * 0.43F;
               TtfFont bound = null;
               GlStateManager.func_179098_w();
               if (shaderReady) {
                  FullscreenLyricText.shader.use();
                  FullscreenLyricText.shader.uniform1i("uAtlas", 0);
               }

               try {
                  for (int i = this.start; i < this.end; i++) {
                     TtfFont.Glyph glyph = this.glyphs[i - this.start];
                     if (!glyph.isEmpty()) {
                        TtfFont font = this.line.fonts[i];
                        if (bound != font) {
                           if (bound != null) {
                              GL11.glEnd();
                           }

                           font.bind();
                           GL11.glBegin(7);
                           bound = font;
                        }

                        FullscreenLyricText.Timing timing = timings == null ? null : timings[i];
                        float glyphCenter = (this.line.caret[i] + this.line.caret[i + 1]) * 0.5F;
                        float wipe = 1.0F;
                        float lift = 0.0F;
                        float grow = 1.0F;
                        float glow = 0.0F;
                        if (timing != null) {
                           wipe = timing.front(position, feather);
                           if (animated) {
                              float motion = timing.motion(position, glyphCenter);
                              float sustain = this.line.exactTimings ? timing.sustain : 0.0F;
                              float emphasis = motion * (this.line.exactTimings ? 1.0F : 0.64F);
                              lift = this.line.size * emphasis * (0.07F + 0.115F * sustain);
                              grow += emphasis * (0.03F + 0.075F * sustain);
                              glow = emphasis * (0.13F + 0.82F * sustain);
                           }
                        }

                        float fontScale = this.line.size / font.size();
                        float inkLeft = this.line.caret[i] + glyph.bearingX * fontScale;
                        float inkTop = glyph.bearingY * fontScale;
                        float glyphW = glyph.width * fontScale;
                        float glyphH = glyph.height * fontScale;
                        float sigma = !shaderReady ? 0.0F : (glow > 0.005F ? this.line.size * 0.079F : softness);
                        float padding = sigma * 2.25F;
                        float left = x + glyphCenter - this.line.caret[this.start] + (inkLeft - glyphCenter) * grow - padding;
                        float right = left + glyphW * grow + 2.0F * padding;
                        float top = baseline - lift + inkTop * grow + (grow - 1.0F) * this.line.size * 0.28F - padding;
                        float bottom = top + glyphH * grow + 2.0F * padding;
                        float du = (glyph.u1 - glyph.u0) / (glyphW * grow);
                        float dv = (glyph.v1 - glyph.v0) / (glyphH * grow);
                        float from = timing == null ? 1.0F : (wipe - inkLeft + padding / grow) / feather;
                        float to = timing == null ? 1.0F : (wipe - inkLeft - glyphW - padding / grow) / feather;
                        float brightness = !shaderReady && timing != null ? 0.49F + 0.51F * FullscreenLyricText.smooth((from + to) * 0.5F) : 1.0F;
                        GL11.glColor4f(red, green, blue, alpha * brightness);
                        if (shaderReady) {
                           GL13.glMultiTexCoord4f(33985, glyph.u0, glyph.v0, glyph.u1, glyph.v1);
                        }

                        FullscreenLyricText.vertex(left, top, glyph.u0 - padding * du, glyph.v0 - padding * dv, from, sigma * du, sigma * dv, glow, shaderReady);
                        FullscreenLyricText.vertex(
                           left, bottom, glyph.u0 - padding * du, glyph.v1 + padding * dv, from, sigma * du, sigma * dv, glow, shaderReady
                        );
                        FullscreenLyricText.vertex(
                           right, bottom, glyph.u1 + padding * du, glyph.v1 + padding * dv, to, sigma * du, sigma * dv, glow, shaderReady
                        );
                        FullscreenLyricText.vertex(right, top, glyph.u1 + padding * du, glyph.v0 - padding * dv, to, sigma * du, sigma * dv, glow, shaderReady);
                     }
                  }
               } finally {
                  if (bound != null) {
                     GL11.glEnd();
                  }

                  if (shaderReady) {
                     Shader.unbind();
                  }

                  GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
                  GlStateManager.func_179117_G();
                  GlStateManager.func_179090_x();
               }
            }
         }
      }
   }

   private static final class Timing {
      final LyricWord word;
      final float left;
      final float width;
      final float sustain;

      Timing(LyricWord word, float left, float width) {
         this.word = word;
         this.left = left;
         this.width = width;
         this.sustain = FullscreenLyricText.smooth(((float)word.duration() - 490.0F) / 910.0F);
      }

      float front(long position, float feather) {
         return this.left + (this.width + feather) * this.word.progress(position);
      }

      float motion(long position, float glyphCenter) {
         float character = Material.clamp((glyphCenter - this.left) / Math.max(this.width, 1.0F), 0.0F, 1.0F);
         double start = this.word.startMs + this.word.duration() * (0.08 + character * 0.75);
         float rise = FullscreenLyricText.smooth((float)(position - start) / 165.0F);
         float settle = 1.0F - FullscreenLyricText.smooth(((float)(position - this.word.endMs) - 45.0F) / 395.0F);
         return rise * settle;
      }
   }
}
