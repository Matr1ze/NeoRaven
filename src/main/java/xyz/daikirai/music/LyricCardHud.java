package xyz.daikirai.music;

import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.hud.ChatHudDrag;
import xyz.daikirai.gui.onyx.hud.HudViewMotion;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.HudBlur;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.render.LyricCardModule;
import xyz.daikirai.module.render.WatermarkModule;

public final class LyricCardHud {
   private static final float WIDTH = 260.0F;
   private static final float HEIGHT = 78.0F;
   private static final float MARGIN = 6.0F;
   private static final float INSET = 7.0F;
   private static final float COVER = 64.0F;
   private static final float LYRICS_X = 80.0F;
   private static final float LYRIC_SCALE = 0.38F;
   private static final Pattern INSTRUMENTAL = Pattern.compile("[纯純]音[乐樂]\\s*[,，]?\\s*[请請]欣[赏賞][。.!！]?", 256);
   private final Anim collapse = new Anim(0.0F);
   private final Anim artFade = new Anim(0.0F);
   private List<LyricLine> checkedSheet;
   private UI ui;
   private Song song;
   private String coverUrl;
   private ResourceLocation cover;
   private FullscreenLyricView timeline;
   private long lastFrame;

   public void reset() {
      ChatHudDrag.release(this);
      this.timeline = null;
      this.song = null;
      this.cover = null;
      this.checkedSheet = null;
      this.collapse.set(0.0F);
      this.artFade.set(0.0F);
      this.lastFrame = 0L;
   }

   private static boolean instrumental(List<LyricLine> lines) {
      for (LyricLine line : lines) {
         if (INSTRUMENTAL.matcher(line.text.trim()).matches()) {
            return true;
         }
      }

      return false;
   }

   public void render(LyricCardModule module) {
      MusicManager player = MusicManager.get();
      Song track = player.current();
      long position = player.positionMs();
      long duration = player.durationMs();
      if (track != null && player.engine().hasTrack() && (player.isPlaying() || duration <= 0L || position < duration)) {
         if (player.isLoadingTrack()) {
            ChatHudDrag.release(this);
            this.lastFrame = 0L;
         } else {
            if (track != this.song) {
               this.song = track;
               this.coverUrl = track.cover(300);
               this.timeline = new FullscreenLyricView(true);
               this.checkedSheet = null;
            }

            long now = System.nanoTime();
            float delta = this.lastFrame == 0L ? 0.0F : Math.min(100.0F, (float)(now - this.lastFrame) / 1000000.0F);
            this.lastFrame = now;
            List<LyricLine> lines = player.lyrics();
            if (lines != this.checkedSheet && !player.lyricsLoading()) {
               this.checkedSheet = lines;
               boolean fold = instrumental(lines);
               this.collapse.to(fold ? 1.0F : 0.0F, fold ? 540.0F : 460.0F, Ease.LINEAR);
            }

            this.collapse.update(delta);
            float phase = this.collapse.value();
            float lyricsAlpha = 1.0F - FullscreenLyricText.smooth(phase / 0.43F);
            float slide = FullscreenLyricText.smooth((phase - 0.24F) / 0.76F);
            float insetX = 91.0F * slide;
            float panelWidth = 260.0F - 2.0F * insetX;
            float background = (float)module.opacity.getInput() / 100.0F;
            Minecraft mc = Minecraft.func_71410_x();
            ScaledResolution screen = new ScaledResolution(mc);
            float availableX = screen.func_78326_a() - 12.0F;
            float availableY = screen.func_78328_b() - 12.0F;
            float scale = Math.min((float)module.scale.getInput() / 100.0F, Math.min(availableX / 260.0F, availableY / 78.0F));
            if (!(scale <= 0.0F)) {
               float w = 260.0F * scale;
               float h = 78.0F * scale;
               float travelX = availableX - w;
               float travelY = availableY - h;
               float x = 6.0F + travelX * (float)module.positionX.getInput() / 100.0F;
               float y = 6.0F + travelY * (float)module.positionY.getInput() / 100.0F;
               if (module.positionY.getInput() == 0.0) {
                  y += Math.min(travelY, WatermarkModule.topHudBottom(x, x + w, y + h));
               }

               ChatHudDrag.update(this, screen, x + insetX * scale, y, panelWidth * scale, h, (left, top) -> {
                  if (travelX > 0.0F) {
                     module.positionX.setValue(Material.clamp((left - insetX * scale - 6.0F) * 100.0F / travelX, 0.0F, 100.0F));
                  }

                  if (travelY > 0.0F) {
                     module.positionY.setValue(Material.clamp((top - 6.0F) * 100.0F / travelY, 0.0F, 100.0F));
                  }
               });
               if (this.ui == null) {
                  this.ui = new UI();
               }

               GlStateManager.func_179094_E();
               mc.field_71460_t.func_78478_c();
               if (background > 0.0F && Theme.frost() && HudBlur.texture() <= 0) {
                  Blur.prepare();
               }

               this.ui.begin();

               try {
                  HudViewMotion.orientElement(x + w / 2.0F);
                  this.ui.translate(x, y);
                  this.ui.scale(scale, 0.0F, 0.0F);
                  if (background > 0.0F) {
                     this.ui.alphaPush(background);
                     this.ui.hudBackground(insetX, 0.0F, panelWidth, 78.0F, 13.0F, Theme.scheme().surfaceContainerHigh, true, 0.64F);
                     this.ui.alphaPop();
                  }

                  this.drawCover(insetX + 7.0F, delta);
                  if (!(lyricsAlpha <= 0.0F)) {
                     this.ui.alphaPush(lyricsAlpha);
                     if (lines.isEmpty()) {
                        float width = 164.0F;
                        String subtitle = player.lyricsLoading() ? UiLanguage.text("Loading lyrics…") : track.artist;
                        this.ui
                           .text(
                              MusicTypeface.HEADLINE,
                              this.ui.truncate(MusicTypeface.HEADLINE, track.name, width),
                              84.0F,
                              subtitle.isEmpty() ? 39.0F : 30.0F,
                              Theme.scheme().onSurface,
                              0
                           );
                        this.ui
                           .text(
                              MusicTypeface.CAPTION, this.ui.truncate(MusicTypeface.CAPTION, subtitle, width), 84.0F, 49.0F, Theme.scheme().onSurfaceVariant, 0
                           );
                     } else {
                        long display = this.timeline.lyricPosition(track, position, player.isPlaying() && !player.engine().isBuffering(), now);
                        this.ui.scale(0.38F, 0.0F, 0.0F);
                        this.timeline
                           .draw(
                              this.ui,
                              lines,
                              display,
                              true,
                              false,
                              player.lyricScale(),
                              player.lyricAnimation(),
                              false,
                              210.52632F,
                              0.0F,
                              455.26315F,
                              205.26315F,
                              -1.0F,
                              -1.0F,
                              now,
                              delta
                           );
                     }

                     this.ui.alphaPop();
                     return;
                  }
               } finally {
                  this.ui.end();
                  GlStateManager.func_179121_F();
               }
            }
         }
      } else {
         this.reset();
      }
   }

   private void drawCover(float left, float delta) {
      ResourceLocation art = CoverCache.get(this.coverUrl);
      if (this.cover != art) {
         this.cover = art;
         this.artFade.set(0.0F);
         if (this.cover != null) {
            this.artFade.to(1.0F, 320.0F, Ease.STANDARD);
         }
      }

      this.artFade.update(delta);
      if (this.cover == null || !this.artFade.isDone()) {
         this.ui.rounded(left, 7.0F, 64.0F, 64.0F, 8.0F, Theme.scheme().surfaceContainerHighest);
         this.ui.icon("\ue405", left + 32.0F, 39.0F, 24.0F, Theme.scheme().onSurfaceVariant);
      }

      if (this.cover != null) {
         this.ui.imageRounded(this.cover, left, 7.0F, 64.0F, 64.0F, 8.0F, Material.withAlpha(-1, this.artFade.value()));
      }
   }
}
