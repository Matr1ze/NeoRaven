package xyz.daikirai.music;

import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Spring;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;

final class FullscreenLyricView {
   private static final long ROW_DELAY_NANOS = 24000000L;
   private static final long MIN_INTERLUDE_MS = 4800L;
   private static final long CUE_TOLERANCE_MS = 24L;
   private static final int INK = -395521;
   private final Anim interlude = new Anim(0.0F);
   private final List<FullscreenLyricView.Row> rows = new ArrayList<>();
   private List<LyricLine> sheet = Collections.emptyList();
   private float measuredWidth;
   private float measuredScale;
   private float clarity;
   private int activeIndex = -1;
   private int focusIndex = -1;
   private long focusChangedAt;
   private boolean stagger;
   private int browseIndex;
   private long browseUntil;
   private long lastPosition = -1L;
   private int interludeBefore = -1;
   private long interludeStart;
   private long interludeEnd;
   private float anchor;
   private Song clockSong;
   private long clockSample;
   private long clockSampleAt;
   private long lyricClock;
   private final boolean compact;

   FullscreenLyricView() {
      this(false);
   }

   FullscreenLyricView(boolean compact) {
      this.compact = compact;
   }

   long lyricPosition(Song song, long position, boolean advancing, long now) {
      if (this.clockSong != song || !advancing || position < this.clockSample || position - this.clockSample > 250L) {
         this.clockSong = song;
         this.lyricClock = position;
         this.clockSampleAt = now;
      }

      if (this.clockSample != position) {
         this.clockSample = position;
         this.clockSampleAt = now;
      }

      if (advancing) {
         this.lyricClock = Math.max(this.lyricClock, position + Math.min(28L, (now - this.clockSampleAt) / 1000000L));
      }

      return this.lyricClock;
   }

   void draw(
      UI ui,
      List<LyricLine> lines,
      long position,
      boolean hasTrack,
      boolean loading,
      float scale,
      boolean animated,
      boolean scrubbing,
      float x,
      float top,
      float w,
      float h,
      float mouseX,
      float mouseY,
      long now,
      float delta
   ) {
      boolean rebuilt = this.prepare(lines, w - 32.0F, scale);
      this.anchor = top + h * (this.compact ? 0.5F : 0.29F);
      if (this.rows.isEmpty()) {
         this.activeIndex = this.focusIndex = -1;
         this.lastPosition = -1L;
         this.browseUntil = 0L;
         if (hasTrack) {
            String message = loading ? "Loading lyrics…" : "No lyrics available";
            ui.text(MusicTypeface.HEADLINE, UiLanguage.text(message), x + w / 2.0F, top + h * 0.46F, -4079929, 1);
         }
      } else {
         int current = this.lineAt(position);
         boolean jumped = this.lastPosition < 0L || position + 80L < this.lastPosition || position - this.lastPosition > 650L;
         if (rebuilt || jumped || scrubbing) {
            this.browseUntil = 0L;
         }

         boolean browsing = now < this.browseUntil;
         boolean inBreak = this.updateInterlude(current, position, !animated || rebuilt || scrubbing, delta);
         this.activeIndex = inBreak ? -1 : current;
         int reading = browsing ? this.browseIndex : (inBreak ? current + 1 : Math.max(0, current));
         boolean snap = !animated || rebuilt || scrubbing || this.lastPosition < 0L || jumped && Math.abs(reading - this.focusIndex) > 3;
         this.lastPosition = position;
         if (snap || reading != this.focusIndex) {
            this.stagger = !snap && !jumped && !browsing && this.focusIndex >= 0 && reading == this.focusIndex + 1;
            this.focusIndex = reading;
            this.focusChangedAt = now;
         }

         boolean overLyrics = mouseX >= x && mouseX < x + w && mouseY >= top && mouseY < top + h;
         float focusRate = animated && !snap ? 1.0F - (float)Math.exp(-delta / 115.0F) : 1.0F;
         float clarityRate = animated && !snap ? 1.0F - (float)Math.exp(-delta / 125.0F) : 1.0F;
         this.clarity = this.clarity + ((overLyrics ? 1.0F : 0.0F) - this.clarity) * clarityRate;
         FullscreenLyricView.Row focus = this.rows.get(this.focusIndex);
         float shift = -focus.top;
         float reserved = 46.0F * scale * this.interlude.value();
         if (this.compact) {
            float overflow = Math.max(0.0F, focus.height - (h - 76.0F));
            float offset = focus.height * 0.5F + overflow * (focus.line.progress(position) - 0.5F);
            shift -= offset * (1.0F - this.interlude.value()) + reserved * 0.45F;
         }

         for (int i = 0; i < this.rows.size(); i++) {
            FullscreenLyricView.Row row = this.rows.get(i);
            float targetFocus = i == this.activeIndex ? 1.0F : 0.0F;
            row.focus = row.focus + (targetFocus - row.focus) * focusRate;
            if (snap) {
               row.motion.set(shift);
            } else {
               long staggerDelay = this.stagger ? Math.min(5, Math.max(0, i - this.focusIndex)) * 24000000L : 0L;
               if (now - this.focusChangedAt >= staggerDelay) {
                  row.motion.target(shift);
               }

               row.motion.update(delta);
            }

            float gapSpace = this.interludeBefore >= 0 && i >= this.interludeBefore ? reserved : 0.0F;
            row.y = this.anchor + row.top + row.motion.value() + gapSpace - row.focus * 2.0F;
            row.zoom = animated ? 1.0F + row.focus * 0.042F : 1.0F;
         }

         int ink = this.compact ? Theme.scheme().onSurface : -395521;
         ui.scissorPush(x, top, w, h);

         try {
            for (int i = 0; i < this.rows.size(); i++) {
               FullscreenLyricView.Row row = this.rows.get(i);
               float bottom = row.y + row.height * row.zoom;
               if (!(bottom < top) && !(row.y >= top + h)) {
                  boolean hovered = overLyrics && mouseY >= row.y && mouseY < bottom;
                  float hoverStrength = hovered ? 1.0F : 0.0F;
                  row.hover = row.hover + (hoverStrength - row.hover) * clarityRate;
                  float distance = Math.abs(i - Math.max(0, current));
                  float idle = Math.max(0.26F, 0.62F - 0.1F * distance);
                  float opacity = idle + (1.0F - idle) * Math.max(row.focus, row.hover * 0.88F);
                  float softness = Math.min(2.5F, 1.04F + distance * 0.32F) * scale * (1.0F - row.focus) * (1.0F - this.clarity);
                  if (this.compact) {
                     softness *= 0.65F;
                  }

                  if (row.hover > 0.015F) {
                     float visible = edgeFade((row.y + bottom) / 2.0F, Math.min(row.height, 38.0F), top, top + h);
                     ui.rounded(x, row.y - 3.0F, w, bottom - row.y + 6.0F, 12.0F, Material.withAlpha(-395521, 0.14F * row.hover * visible));
                  }

                  drawRow(
                     ui,
                     row,
                     x + 8.0F + row.focus * 2.0F,
                     position,
                     ink,
                     opacity,
                     softness,
                     i == this.activeIndex || i == current - 1 && row.focus > 0.08F,
                     animated,
                     top,
                     top + h
                  );
               }
            }

            if (this.interludeBefore >= 0 && reserved > 0.2F) {
               float center = this.rows.get(this.interludeBefore).y - reserved * 0.55F;
               this.drawInterlude(ui, x + 11.0F, center, scale, position, animated, top, top + h, ink);
            }
         } finally {
            ui.scissorPop();
         }
      }
   }

   void browse(int steps, long now) {
      if (!this.rows.isEmpty()) {
         int start = now < this.browseUntil ? this.browseIndex : Math.max(0, this.focusIndex);
         this.browseIndex = Math.max(0, Math.min(this.rows.size() - 1, start + steps));
         this.browseUntil = now + 3500000000L;
      }
   }

   void follow() {
      this.browseUntil = 0L;
   }

   long timeAt(float y, List<LyricLine> currentSheet) {
      if (this.sheet != currentSheet) {
         return -1L;
      }

      for (int i = this.rows.size() - 1; i >= 0; i--) {
         FullscreenLyricView.Row row = this.rows.get(i);
         if (y >= row.y && y < row.y + row.height * row.zoom) {
            return row.line.timeMs;
         }
      }

      return -1L;
   }

   private int lineAt(long position) {
      int low = 0;
      int high = this.rows.size() - 1;

      while (low <= high) {
         int mid = low + high >>> 1;
         if (this.rows.get(mid).line.timeMs <= position + 24L) {
            low = mid + 1;
         } else {
            high = mid - 1;
         }
      }

      return high;
   }

   private boolean updateInterlude(int current, long position, boolean snap, float delta) {
      int next = current + 1;
      long start = current < 0 ? 0L : this.rows.get(current).voiceEnd + 470L;
      long end = next < this.rows.size() ? this.rows.get(next).line.timeMs : 0L;
      boolean visible = end - start >= 4800L && position >= start && position < end;
      if (visible) {
         if (this.interludeBefore != next) {
            this.interlude.set(0.0F);
            this.interludeBefore = next;
         }

         this.interludeStart = start;
         this.interludeEnd = end;
      }

      if (snap) {
         this.interlude.set(visible ? 1.0F : 0.0F);
      } else {
         this.interlude.to(visible ? 1.0F : 0.0F, visible ? 260.0F : 320.0F, Ease.STANDARD).update(delta);
      }

      if (!visible && this.interlude.isDone()) {
         this.interludeBefore = -1;
      }

      return visible;
   }

   private boolean prepare(List<LyricLine> lines, float width, float scale) {
      if (this.sheet == lines && this.measuredWidth == width && this.measuredScale == scale) {
         return false;
      }

      this.sheet = lines;
      this.measuredWidth = width;
      this.measuredScale = scale;
      Typeface.Style mainStyle = MusicTypeface.style(33.0F * scale, 41.0F * scale, true);
      Typeface.Style translationStyle = this.compact
         ? MusicTypeface.style(21.0F * scale, 27.0F * scale, false)
         : MusicTypeface.style(16.0F * scale, 22.0F * scale, false);
      BreakIterator breaks = BreakIterator.getLineInstance(Locale.ROOT);
      this.rows.clear();
      this.interludeBefore = -1;
      this.interlude.set(0.0F);
      float top = 0.0F;

      for (LyricLine line : lines) {
         FullscreenLyricText.Line main = new FullscreenLyricText.Line(line.text, mainStyle, line.words, line.sourceWordTimings);
         String subtitle = line.translation.isEmpty() ? line.romanisation : line.translation;
         FullscreenLyricText.Line sub = new FullscreenLyricText.Line(subtitle, translationStyle, Collections.emptyList(), false);
         List<FullscreenLyricText.Run> primary = wrap(main, width, breaks);
         List<FullscreenLyricText.Run> secondary = wrap(sub, width, breaks);
         float height = Math.max(1, primary.size()) * mainStyle.lineHeight + secondary.size() * translationStyle.lineHeight;
         long voiceEnd = line.endMs;
         if (line.sourceWordTimings) {
            voiceEnd = line.timeMs + 400L;

            for (LyricWord word : line.words) {
               voiceEnd = Math.max(voiceEnd, word.endMs);
            }
         }

         this.rows.add(new FullscreenLyricView.Row(line, primary, secondary, top, height, voiceEnd));
         top += height + (this.compact ? 16.0F : 26.0F) * scale;
      }

      return true;
   }

   private static List<FullscreenLyricText.Run> wrap(FullscreenLyricText.Line line, float width, BreakIterator breaks) {
      String text = line.text;
      if (text.isEmpty()) {
         return Collections.emptyList();
      }

      List<FullscreenLyricText.Run> runs = new ArrayList<>();
      breaks.setText(text);
      int start = 0;

      while (start < text.length()) {
         if (Character.isWhitespace(text.charAt(start))) {
            start++;
         } else {
            int end = start;

            for (int next = breaks.following(start); next != -1 && !(line.width(start, trimEnd(text, start, next)) > width); next = breaks.next()) {
               end = next;
            }

            if (end == start) {
               end += Character.charCount(text.codePointAt(end));

               while (end < text.length()) {
                  int next = end + Character.charCount(text.codePointAt(end));
                  if (line.width(start, next) > width) {
                     break;
                  }

                  end = next;
               }
            }

            runs.add(new FullscreenLyricText.Run(line, start, trimEnd(text, start, end)));
            start = end;
         }
      }

      return runs;
   }

   private static int trimEnd(String text, int start, int end) {
      while (end > start && Character.isWhitespace(text.charAt(end - 1))) {
         end--;
      }

      return end;
   }

   private static void drawRow(
      UI ui,
      FullscreenLyricView.Row row,
      float x,
      long position,
      int ink,
      float opacity,
      float softness,
      boolean highlight,
      boolean animated,
      float top,
      float bottom
   ) {
      ui.push();

      try {
         ui.scale(row.zoom, x, row.y);
         float y = row.y;

         for (FullscreenLyricText.Run run : row.main) {
            float pitch = run.line.style.lineHeight;
            float center = y + pitch / 2.0F;
            run.draw(ui, x, center, ink, opacity * rowFade(row, center, pitch, top, bottom), softness, position, highlight, animated);
            y += pitch;
         }

         for (FullscreenLyricText.Run run : row.subtitle) {
            float pitch = run.line.style.lineHeight;
            float center = y + pitch / 2.0F;
            run.draw(ui, x, center, ink, opacity * 0.77F * rowFade(row, center, pitch, top, bottom), softness * 0.63F, position, false, animated);
            y += pitch;
         }
      } finally {
         ui.pop();
      }
   }

   private void drawInterlude(UI ui, float x, float y, float scale, long position, boolean animated, float top, float bottom, int ink) {
      float opacity = this.interlude.value() * edgeFade(y, 14.0F * scale, top, bottom);
      float progress = Material.clamp((float)(position - this.interludeStart) / (float)(this.interludeEnd - this.interludeStart), 0.0F, 1.0F);

      for (int i = 0; i < 3; i++) {
         float fill = FullscreenLyricText.smooth(progress * 3.0F - i);
         float wave = animated ? 0.5F + 0.5F * (float)Math.sin(position * 0.0055 - i * 1.7F) : 0.0F;
         ui.circle(
            x + i * 16.0F * scale,
            y - wave * 1.7F * scale,
            (3.6F + wave * 0.9F) * scale,
            Material.withAlpha(ink, opacity * (0.24F + 0.56F * fill + 0.14F * wave))
         );
      }
   }

   private static float rowFade(FullscreenLyricView.Row row, float center, float height, float top, float bottom) {
      return edgeFade(row.y + (center - row.y) * row.zoom, height * row.zoom, top, bottom);
   }

   private static float edgeFade(float center, float height, float top, float bottom) {
      float margin = Math.min(center - top, bottom - center) - height * 0.5F;
      return FullscreenLyricText.smooth(margin / 38.0F);
   }

   private static final class Row {
      final LyricLine line;
      final List<FullscreenLyricText.Run> main;
      final List<FullscreenLyricText.Run> subtitle;
      final float top;
      final float height;
      final long voiceEnd;
      final Spring motion = new Spring(0.0F);
      float y;
      float focus;
      float hover;
      float zoom;

      Row(LyricLine line, List<FullscreenLyricText.Run> main, List<FullscreenLyricText.Run> subtitle, float top, float height, long voiceEnd) {
         this.line = line;
         this.main = main;
         this.subtitle = subtitle;
         this.top = top;
         this.height = height;
         this.voiceEnd = voiceEnd;
      }
   }
}
