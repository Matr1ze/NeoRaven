package xyz.daikirai.music;

import java.util.ArrayList;
import java.util.List;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Spring;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.gui.onyx.render.WavyProgressIndicator;

final class LyricPanel {
   private static final float PITCH_BASE = 46.0F;
   private static final float FADE_LINES = 3.2F;
   private static final float EDGE_FADE = 30.0F;
   private final MusicScreen screen;
   private final Spring scroll = new Spring(0.0F);
   private final Spring scale = new Spring(1.0F);
   private static final float IDLE_LINE_ALPHA = 0.34F;
   private static final float ACTIVE_LINE_SCALE = 1.05F;
   private float[] lineAlphas = new float[0];
   private int activeIndex = -1;
   private long activeChangedAt;
   private int manualOffset;
   private long manualAt;
   private int cachedScalePercent = -1;
   private Typeface.Style activeStyle;
   private Typeface.Style idleStyle;
   private Typeface.Style translationStyle;
   private float panelX;
   private float panelY;
   private float panelW;
   private float panelH;
   private float closeX;
   private float closeY;
   private final List<float[]> lineHitBoxes = new ArrayList<>();
   private final List<Integer> lineHitIndices = new ArrayList<>();

   LyricPanel(MusicScreen screen) {
      this.screen = screen;
   }

   void reset() {
      this.activeIndex = -1;
      this.manualOffset = 0;
      this.scroll.set(0.0F);
      this.scale.set(1.0F);
   }

   void nudge(float direction) {
      this.manualOffset = (int)Material.clamp(this.manualOffset + direction, -3.0F, 3.0F);
      this.manualAt = System.currentTimeMillis();
   }

   void tick(float delta) {
      MusicManager manager = MusicManager.get();
      List<LyricLine> lines = manager.lyrics();
      int index = indexAt(lines, manager.positionMs());
      if (index != this.activeIndex) {
         this.activeIndex = index;
         this.activeChangedAt = System.currentTimeMillis();
         this.manualOffset = 0;
      }

      if (System.currentTimeMillis() - this.manualAt > 2600L) {
         this.manualOffset = 0;
      }

      float target = this.activeIndex < 0 ? 0.0F : this.activeIndex + this.manualOffset;
      this.scroll.target(target);
      this.scroll.update(delta);
      this.scale.target(1.0F);
      this.scale.update(delta);
      this.updateLineAlphas(lines, delta);
   }

   private void updateLineAlphas(List<LyricLine> lines, float delta) {
      if (this.lineAlphas.length != lines.size()) {
         this.lineAlphas = new float[lines.size()];

         for (int i = 0; i < this.lineAlphas.length; i++) {
            this.lineAlphas[i] = i == this.activeIndex ? 1.0F : 0.34F;
         }
      } else {
         float rate = 1.0F - (float)Math.exp(-Math.max(1.0F, delta) / 110.0F);

         for (int i = 0; i < this.lineAlphas.length; i++) {
            if (Math.abs(i - this.activeIndex) <= 8) {
               float wanted = i == this.activeIndex ? 1.0F : 0.34F;
               this.lineAlphas[i] = this.lineAlphas[i] + (wanted - this.lineAlphas[i]) * rate;
            }
         }
      }
   }

   private float lineAlpha(int index) {
      return index >= 0 && index < this.lineAlphas.length ? this.lineAlphas[index] : 1.0F;
   }

   static int indexAt(List<LyricLine> lines, long positionMs) {
      if (lines.isEmpty()) {
         return -1;
      }

      for (int i = 0; i < lines.size(); i++) {
         if (positionMs < lines.get(i).endMs) {
            return i;
         }
      }

      return lines.size() - 1;
   }

   void draw(UI ui, Scheme scheme, float x, float y, float w, float h) {
      this.panelX = x;
      this.panelY = y;
      this.panelW = w;
      this.panelH = h;
      this.lineHitBoxes.clear();
      this.lineHitIndices.clear();
      MusicManager manager = MusicManager.get();
      Song song = manager.current();
      if (Theme.frost() && Blur.ready()) {
         ui.rounded(x, y, w, h, 22.0F, Material.withAlpha(scheme.surfaceContainer, 0.55F));
         ui.frost(x, y, w, h, 22.0F, scheme.surfaceContainer, 0.82F);
      } else {
         ui.rounded(x, y, w, h, 22.0F, Material.withAlpha(scheme.surfaceContainer, 0.93F));
      }

      ui.gradient4(x, y, w, 120.0F, 22.0F, Material.withAlpha(scheme.primary, 0.1F), 0, 0, Material.withAlpha(scheme.primary, 0.02F));
      ui.text(
         MusicTypeface.HEADLINE, song == null ? "未在播放" : ui.truncate(MusicTypeface.HEADLINE, song.name, w - 120.0F), x + 24.0F, y + 26.0F, scheme.onSurface, 0
      );
      ui.text(
         MusicTypeface.CAPTION,
         song == null ? "" : ui.truncate(MusicTypeface.CAPTION, song.artist, w - 120.0F),
         x + 24.0F,
         y + 42.0F,
         Material.withAlpha(scheme.onSurfaceVariant, 0.9F),
         0
      );
      float closeSize = 32.0F;
      this.closeX = x + w - closeSize - 12.0F;
      this.closeY = y + 10.0F;
      boolean closeHovered = this.screen.mouseIn(this.closeX, this.closeY, closeSize, closeSize);
      if (closeHovered) {
         ui.circle(this.closeX + closeSize / 2.0F, this.closeY + closeSize / 2.0F, closeSize / 2.0F, Material.withAlpha(scheme.onSurface, 0.08F));
      }

      ui.icon("\ue5cd", this.closeX + closeSize / 2.0F, this.closeY + closeSize / 2.0F, 17.0F, Material.withAlpha(scheme.onSurface, 0.82F));
      List<LyricLine> lines = manager.lyrics();
      if (lines.isEmpty()) {
         String message = manager.lyricsLoading() ? "正在加载歌词…" : "暂无歌词";
         ui.text(MusicTypeface.BODY, message, x + w / 2.0F, y + h / 2.0F, Material.withAlpha(scheme.onSurfaceVariant, 0.9F), 1);
         if (manager.lyricsLoading()) {
            WavyProgressIndicator.drawCircularIndeterminate(ui, x + w / 2.0F, y + h / 2.0F - 30.0F, 22.0F);
         }
      } else {
         this.prepareStyles(manager.lyricScale());
         float pitch = 46.0F * manager.lyricScale();
         float centerY = y + h * 0.47F;
         long position = manager.positionMs();
         float scrollValue = this.scroll.value();
         float top = y + 56.0F;
         float bottom = y + h - 8.0F;
         ui.scissorPush(x + 4.0F, top, w - 8.0F, bottom - top);

         for (int i = 0; i < lines.size(); i++) {
            float distance = i - scrollValue;
            if (!(distance < -3.8000002F) && !(distance > 3.8000002F)) {
               LyricLine line = lines.get(i);
               float lineY = centerY + distance * pitch;
               float fade = 1.0F - Math.min(1.0F, Math.abs(distance) / 3.2F);
               float edge = Math.min(edgeFade(lineY, top, bottom, 30.0F), fade);
               float alpha = Math.max(0.0F, Math.min(fade, edge));
               if (!(alpha <= 0.01F)) {
                  boolean active = i == this.activeIndex;
                  float focus = Math.max(0.0F, Math.min(1.0F, this.lineAlpha(i)));
                  alpha *= focus;
                  if (!(alpha <= 0.01F)) {
                     if (active) {
                        ui.push();
                        ui.scale(1.05F, x + w / 2.0F, lineY);
                        this.drawLine(ui, scheme, line, i, lineY, alpha, true, position, x, w);
                        ui.pop();
                     } else {
                        this.drawLine(ui, scheme, line, i, lineY, alpha, false, position, x, w);
                     }

                     this.lineHitBoxes.add(new float[]{x + 12.0F, lineY - pitch * 0.5F, w - 24.0F, pitch});
                     this.lineHitIndices.add(i);
                  }
               }
            }
         }

         ui.scissorPop();
      }
   }

   private static float edgeFade(float lineY, float top, float bottom, float height) {
      float above = (lineY - top) / height;
      float below = (bottom - lineY) / height;
      float t = Material.clamp(Math.min(above, below), 0.0F, 1.0F);
      return t * t * (3.0F - 2.0F * t);
   }

   private void prepareStyles(float lyricScale) {
      int percent = Math.round(lyricScale * 100.0F);
      if (percent != this.cachedScalePercent || this.activeStyle == null) {
         this.cachedScalePercent = percent;
         float active = 25.0F * lyricScale;
         float idle = 20.0F * lyricScale;
         float translation = 12.0F * lyricScale;
         this.activeStyle = MusicTypeface.style(active, active * 1.3F, true);
         this.idleStyle = MusicTypeface.style(idle, idle * 1.3F, false);
         this.translationStyle = MusicTypeface.style(translation, translation * 1.35F, false);
      }
   }

   private void drawLine(
      UI ui, Scheme scheme, LyricLine line, int index, float lineY, float alpha, boolean active, long position, float panelLeft, float panelWidth
   ) {
      float layoutWidth = panelWidth - 48.0F;
      Typeface.Style style = active ? this.activeStyle : this.idleStyle;
      List<LyricWord> words = line.words;
      List<String> parts = new ArrayList<>();
      List<Integer> partStart = new ArrayList<>();
      if (style.width(line.text) <= layoutWidth) {
         parts.add(line.text);
         partStart.add(0);
      } else {
         StringBuilder current = new StringBuilder();
         int start = 0;

         for (int w = 0; w < words.size(); w++) {
            LyricWord word = words.get(w);
            String candidate = current.length() == 0 ? word.text : current.toString() + word.text;
            if (style.width(candidate) > layoutWidth && current.length() > 0) {
               parts.add(current.toString());
               partStart.add(start);
               current.setLength(0);
               start = w;
               current.append(word.text);
            } else {
               current.setLength(0);
               current.append(candidate);
            }
         }

         if (current.length() > 0) {
            parts.add(current.toString());
            partStart.add(start);
         }
      }

      if (parts.isEmpty()) {
         parts.add(line.text);
         partStart.add(0);
      }

      float wrapLineHeight = style.lineHeight * 0.62F;
      float blockHeight = parts.size() * wrapLineHeight;
      float left = panelLeft + 24.0F;
      float focusAlpha = Material.clamp(alpha, 0.0F, 1.0F);
      if (active) {
         float highlight = focusAlpha * 0.06F;
         ui.gradient4(
            panelLeft + 8.0F,
            lineY - blockHeight / 2.0F - 8.0F,
            panelWidth - 16.0F,
            blockHeight + 16.0F,
            12.0F,
            Material.withAlpha(scheme.primary, highlight),
            Material.withAlpha(scheme.primary, highlight),
            Material.withAlpha(scheme.primary, highlight),
            Material.withAlpha(scheme.primary, highlight)
         );
      }

      float baseAlpha = active ? (Theme.dark() ? 0.42F : 0.72F) : (Theme.dark() ? 0.55F : 0.68F);
      int baseColor = active
         ? Material.withAlpha(scheme.onSurface, baseAlpha * focusAlpha)
         : Material.withAlpha(scheme.onSurfaceVariant, baseAlpha * focusAlpha);
      int sungColor = active
         ? Material.withAlpha(Material.mix(scheme.primary, scheme.onSurface, 0.25F), focusAlpha)
         : Material.withAlpha(scheme.onSurfaceVariant, baseAlpha * focusAlpha);

      for (int p = 0; p < parts.size(); p++) {
         String text = parts.get(p);
         float lineTop = lineY - blockHeight / 2.0F + p * wrapLineHeight + wrapLineHeight / 2.0F;
         ui.text(style, text, left, lineTop, baseColor, 0);
         float sungWidth = sungWidthFor(words, partStart.get(p), text, style, position, active);
         if (sungWidth > 0.5F) {
            ui.scissorPush(left - 2.0F, lineTop - wrapLineHeight, sungWidth + 2.0F, wrapLineHeight * 2.0F);
            ui.text(style, text, left, lineTop, sungColor, 0);
            ui.scissorPop();
         }
      }

      String translation = line.translation.isEmpty() ? line.romanisation : line.translation;
      if (!translation.isEmpty()) {
         ui.text(
            this.translationStyle,
            ui.truncate(this.translationStyle, translation, layoutWidth),
            left,
            lineY - blockHeight / 2.0F + blockHeight + 10.0F,
            Material.withAlpha(scheme.onSurfaceVariant, alpha * (active ? 0.85F : 0.55F)),
            0
         );
      }
   }

   private static float sungWidthFor(List<LyricWord> words, int firstWord, String text, Typeface.Style style, long position, boolean active) {
      if (words.isEmpty()) {
         return 0.0F;
      }

      if (!active) {
         return words.get(0).startMs <= position ? style.width(text) : 0.0F;
      }

      float width = 0.0F;

      for (int i = firstWord; i < words.size(); i++) {
         LyricWord word = words.get(i);
         float part = style.width(word.text);
         if (position < word.endMs) {
            if (position > word.startMs) {
               float fraction = (float)(position - word.startMs) / (float)word.duration();
               width += part * Material.clamp(fraction, 0.0F, 1.0F);
            }
            break;
         }

         width += part;
      }

      return width;
   }

   boolean mouseClicked(float mouseX, float mouseY) {
      if (mouseX >= this.closeX && mouseX < this.closeX + 32.0F && mouseY >= this.closeY && mouseY < this.closeY + 32.0F) {
         this.screen.setLyricOpen(false);
         return true;
      }

      List<LyricLine> lines = MusicManager.get().lyrics();

      for (int i = 0; i < this.lineHitBoxes.size() && i < this.lineHitIndices.size(); i++) {
         float[] box = this.lineHitBoxes.get(i);
         if (mouseX >= box[0] && mouseX < box[0] + box[2] && mouseY >= box[1] && mouseY < box[1] + box[3]) {
            int index = this.lineHitIndices.get(i);
            if (index >= 0 && index < lines.size()) {
               MusicManager.get().seek(lines.get(index).timeMs);
               this.screen.setLyricOpen(true);
            }

            return true;
         }
      }

      return false;
   }
}
