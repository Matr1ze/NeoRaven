package xyz.daikirai.music;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.util.ResourceLocation;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.gui.onyx.render.WavyProgressIndicator;
import xyz.daikirai.module.render.WatermarkModule;

public final class MusicIsland {
   public static final float MINI_WIDTH = 296.0F;
   public static final float MINI_HEIGHT = 130.0F;
   public static final float PROGRESS_X = 45.0F;
   public static final float PROGRESS_Y = 72.0F;
   public static final float CONTROLS_Y = 104.0F;
   private static long miniUntil;
   private static final MusicIsland.LyricDisplay islandLyrics = new MusicIsland.LyricDisplay();
   private static final MusicIsland.LyricDisplay centerLyrics = new MusicIsland.LyricDisplay();

   private MusicIsland() {
   }

   public static boolean hasTrack() {
      return MusicManager.get().current() != null;
   }

   public static float miniSize() {
      return Material.clamp(WatermarkModule.miniSizeFactor(), 0.5F, 2.0F);
   }

   public static float miniWidth() {
      return 296.0F * miniSize();
   }

   public static float miniHeight() {
      return 130.0F * miniSize();
   }

   public static boolean miniVisible() {
      return hasTrack() && (Minecraft.func_71410_x().field_71462_r instanceof GuiChat || System.nanoTime() < miniUntil);
   }

   public static void returned() {
      miniUntil = hasTrack() ? System.nanoTime() + 3000000000L : 0L;
   }

   public static float progress() {
      MusicManager manager = MusicManager.get();
      return manager.durationMs() <= 0L ? 0.0F : Material.clamp((float)manager.positionMs() / (float)manager.durationMs(), 0.0F, 1.0F);
   }

   static void drawPlaybackProgress(UI ui, float x, float centerY, float width, float progress, int indicator, int track) {
      WavyProgressIndicator.drawLinear(ui, x, centerY - 4.0F, width, 8.0F, progress, new WavyProgressIndicator.Style(22.0F, 0.85F, 22.0F, indicator, track));
   }

   public static String currentLyric() {
      return currentLyric(false);
   }

   public static String currentLyric(boolean lyricsOnly) {
      MusicManager manager = MusicManager.get();
      List<LyricLine> lines = manager.lyrics();
      long position = manager.positionMs();
      int low = 0;
      int high = lines.size() - 1;
      int index = -1;

      while (low <= high) {
         int mid = low + high >>> 1;
         if (lines.get(mid).timeMs <= position) {
            index = mid;
            low = mid + 1;
         } else {
            high = mid - 1;
         }
      }

      if (index >= 0 && !lines.get(index).text.trim().isEmpty()) {
         return lines.get(index).text;
      } else {
         Song song = manager.current();
         if (lyricsOnly) {
            return song == null ? "暂无播放" : (manager.lyricsLoading() ? "正在加载歌词…" : "暂无歌词");
         } else {
            return song == null ? "Music Player" : song.name;
         }
      }
   }

   public static void tick(float delta) {
      tick(delta, false);
   }

   public static void tick(float delta, boolean lyricsOnly) {
      CoverCache.tick();
      (lyricsOnly ? centerLyrics : islandLyrics).tick(currentLyric(lyricsOnly), delta);
   }

   public static void draw(UI ui, Scheme scheme, float width, float height, float expansion) {
      draw(ui, scheme, width, height, expansion, miniSize(), null, false);
   }

   public static void draw(UI ui, Scheme scheme, float width, float height, float expansion, float size, ResourceLocation cover, boolean lyricsOnly) {
      if (hasTrack()) {
         MusicManager manager = MusicManager.get();
         Song song = manager.current();
         float mini = Material.clamp(expansion, 0.0F, 1.0F);
         if (!(mini < 0.01F)) {
            float cardWidth = 296.0F * size;
            float cardHeight = 130.0F * size;
            ui.alphaPush(Material.clamp((mini - 0.2F) / 0.8F, 0.0F, 1.0F));
            ui.push();
            ui.translate((width - cardWidth) / 2.0F, (height - cardHeight) / 2.0F + (1.0F - mini) * -12.0F);
            ui.scale(size, 0.0F, 0.0F);
            drawCover(ui, scheme, song, 14.0F, 14.0F, 44.0F, cover);
            drawLyric(ui, scheme, 68.0F, 25.0F, 184.0F, MusicTypeface.CARD_HEADLINE, lyricsOnly ? centerLyrics : islandLyrics);
            String subtitle = song.artist.isEmpty() ? song.name : song.name + " - " + song.artist;
            ui.text(MusicTypeface.CARD_ARTIST, ui.truncate(MusicTypeface.CARD_ARTIST, subtitle, 212.0F), 68.0F, 47.0F, scheme.onSurfaceVariant, 0);
            ui.rounded(258.0F, 15.0F, 24.0F, 24.0F, 7.0F, scheme.primaryContainer);
            ui.icon("\ue405", 270.0F, 27.0F, 18.0F, scheme.onPrimaryContainer);
            drawPlaybackProgress(ui, 45.0F, 72.0F, 206.0F, progress(), scheme.primary, scheme.surfaceContainerHighest);
            ui.text(MusicTypeface.CARD_CLOCK, time(manager.positionMs()), 14.0F, 72.0F, scheme.onSurfaceVariant, 0);
            ui.text(MusicTypeface.CARD_CLOCK, time(manager.durationMs()), 282.0F, 72.0F, scheme.onSurfaceVariant, 2);
            ui.icon(
               manager.repeat() == MusicManager.Repeat.ONE ? "\ue041" : "\ue040",
               30.0F,
               104.0F,
               20.0F,
               manager.repeat() == MusicManager.Repeat.OFF ? scheme.onSurfaceVariant : scheme.primary
            );
            ui.icon("\ue045", 98.0F, 104.0F, 23.0F, scheme.onSurface);
            ui.rounded(130.0F, 86.0F, 36.0F, 36.0F, 18.0F, Material.withAlpha(scheme.onSurface, 0.1F));
            ui.outline(130.0F, 86.0F, 36.0F, 36.0F, 18.0F, 0.5F, Material.withAlpha(scheme.onSurface, 0.12F));
            ui.icon(manager.isPlaying() ? "\ue034" : "\ue037", 148.0F, 104.0F, 28.0F, scheme.onSurface);
            ui.icon("\ue044", 198.0F, 104.0F, 23.0F, scheme.onSurface);
            ui.icon("\ue5d0", 266.0F, 104.0F, 20.0F, scheme.onSurfaceVariant);
            ui.pop();
            ui.alphaPop();
         }
      }
   }

   private static void drawCover(UI ui, Scheme scheme, Song song, float x, float y, float size, ResourceLocation cover) {
      if (cover == null) {
         cover = CoverCache.get(song.cover(96));
      }

      if (cover != null) {
         ui.imageRounded(cover, x, y, size, size, size * 0.24F, -1);
      } else {
         ui.rounded(x, y, size, size, size * 0.24F, scheme.primaryContainer);
         ui.icon("\ue405", x + size / 2.0F, y + size / 2.0F, size * 0.55F, scheme.onPrimaryContainer);
      }
   }

   private static void drawLyric(UI ui, Scheme scheme, float x, float y, float maxWidth, Typeface.Style style, MusicIsland.LyricDisplay lyrics) {
      float t = lyrics.fade.value();
      ui.alphaPush(1.0F - t);
      ui.text(style, ui.truncate(style, lyrics.previous, maxWidth), x, y - t * 5.0F, scheme.onSurface, 0);
      ui.alphaPop();
      ui.alphaPush(t);
      ui.text(style, ui.truncate(style, lyrics.current, maxWidth), x, y + (1.0F - t) * 5.0F, scheme.onSurface, 0);
      ui.alphaPop();
   }

   public static boolean click(float x, float y) {
      MusicManager manager = MusicManager.get();
      if (x >= 14.0F && x <= 58.0F && y >= 14.0F && y <= 58.0F) {
         Minecraft.func_71410_x().func_147108_a(new MusicScreen());
      } else if (y >= 62.0F && y <= 82.0F && x >= 45.0F && x <= 251.0F) {
         manager.seek((long)((float)manager.durationMs() * (x - 45.0F) / 206.0F));
      } else {
         if (!(Math.abs(y - 104.0F) <= 20.0F)) {
            return false;
         }

         if (Math.abs(x - 30.0F) < 18.0F) {
            manager.cycleRepeat();
         } else if (Math.abs(x - 98.0F) < 20.0F) {
            manager.previous();
         } else if (Math.abs(x - 148.0F) < 22.0F) {
            manager.togglePlay();
         } else if (Math.abs(x - 198.0F) < 20.0F) {
            manager.next();
         } else {
            if (!(Math.abs(x - 266.0F) < 18.0F)) {
               return false;
            }

            Minecraft.func_71410_x().func_147108_a(new MusicScreen());
         }
      }

      return true;
   }

   public static String time(long millis) {
      long seconds = Math.max(0L, millis) / 1000L;
      return seconds / 60L + ":" + (seconds % 60L < 10L ? "0" : "") + seconds % 60L;
   }

   private static final class LyricDisplay {
      final Anim fade = new Anim(1.0F);
      String current = "";
      String previous = "";

      private LyricDisplay() {
      }

      void tick(String next, float delta) {
         if (!next.equals(this.current)) {
            this.previous = this.current;
            this.current = next;
            this.fade.set(0.0F);
            this.fade.to(1.0F, 240.0F, Ease.STANDARD);
         }

         this.fade.update(delta);
      }
   }
}
