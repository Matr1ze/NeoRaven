package xyz.daikirai.music;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.UI;

final class FullscreenLyricsScreen extends GuiScreen {
   private static final int TEXT = -461316;
   private static final int MUTED = -4080695;
   private final MusicScreen parent;
   private final MusicManager player = MusicManager.get();
   private final UI ui = new UI();
   private final FullscreenLyricView timeline = new FullscreenLyricView();
   private final FullscreenMusicBackdrop backdrop = new FullscreenMusicBackdrop();
   private final Anim artFade = new Anim(0.0F);
   private ResourceLocation cover;
   private Scheme playbackPalette;
   private int playbackSeed;
   private long lastFrame;
   private float scale;
   private float viewWidth;
   private float viewHeight;
   private float coverX;
   private float coverY;
   private float coverSize;
   private float seekY;
   private float transportY;
   private float volumeY;
   private float lyricsX;
   private float lyricsHeight;
   private float backWidth;
   private float mouseX;
   private float mouseY;
   private Song seekSong;
   private float seekPreview;
   private boolean draggingVolume;

   FullscreenLyricsScreen(MusicScreen parent) {
      this.parent = parent;
   }

   public boolean func_73868_f() {
      return false;
   }

   public void func_73866_w_() {
      this.scale = Math.min(Math.max(1, this.field_146294_l) / 900.0F, Math.max(1, this.field_146295_m) / 540.0F);
      this.viewWidth = this.field_146294_l / this.scale;
      this.viewHeight = this.field_146295_m / this.scale;
      float playbackWidth = this.viewWidth * 0.43F;
      this.coverSize = Math.min(playbackWidth * 0.74F, this.viewHeight * 0.5F);
      this.coverX = (playbackWidth - this.coverSize) / 2.0F + this.viewWidth * 0.018F;
      this.coverY = (this.viewHeight - this.coverSize - 149.0F) / 2.0F;
      this.seekY = this.coverY + this.coverSize + 63.0F;
      this.transportY = this.seekY + 48.0F;
      this.volumeY = this.transportY + 40.0F;
      this.lyricsX = this.viewWidth * 0.47F;
      this.lyricsHeight = this.viewHeight - 76.0F;
      this.lastFrame = System.nanoTime();
   }

   public void func_73863_a(int guiX, int guiY, float partialTicks) {
      this.mouseX = guiX / this.scale;
      this.mouseY = guiY / this.scale;
      long now = System.nanoTime();
      float delta = Math.min(100.0F, (float)(now - this.lastFrame) / 1000000.0F);
      this.lastFrame = now;
      Song song = this.player.current();
      if (this.seekSong != null && (this.seekSong != song || !this.canSeek())) {
         this.seekSong = null;
      }

      long duration = this.player.durationMs();
      boolean buffering = this.player.isLoadingTrack();
      boolean playing = !buffering && this.player.isPlaying();
      boolean animated = this.player.lyricAnimation();
      long position = this.seekSong != null ? (long)((float)duration * this.seekPreview) : (buffering ? 0L : this.player.positionMs());
      long displayPosition = this.timeline.lyricPosition(song, position, playing && this.seekSong == null && !this.player.engine().isBuffering(), now);
      List<LyricLine> lines = song == null ? Collections.emptyList() : this.player.lyrics();
      String url = song == null ? "" : song.cover(300);
      ResourceLocation artwork = CoverCache.get(url);
      if (this.cover != artwork) {
         this.cover = artwork;
         this.artFade.set(0.0F);
         if (this.cover != null) {
            this.artFade.to(1.0F, 320.0F, Ease.STANDARD);
         }
      }

      this.artFade.update(delta);
      boolean tintArtwork = this.player.coverTint();
      int seed = tintArtwork ? CoverCache.artworkColor(url) : 0;
      if (seed == 0) {
         seed = Theme.scheme().primary;
      }

      if (this.playbackPalette == null || this.playbackSeed != seed) {
         this.playbackSeed = seed;
         this.playbackPalette = Scheme.of(seed, 0.0F);
      }

      this.ui.begin();
      this.ui.push();

      try {
         this.ui.scale(this.scale, 0.0F, 0.0F);
         this.backdrop.draw(this.ui, this.viewWidth, this.viewHeight, url, seed, tintArtwork, animated, playing, delta);
         this.drawPlayback(song, seed, position, duration, buffering);
         float divider = this.lyricsX - 18.0F;
         this.ui.gradient(divider, 59.0F, 1.0F, (this.viewHeight - 118.0F) / 2.0F, 16777215, 620756991);
         this.ui.gradient(divider, this.viewHeight / 2.0F, 1.0F, (this.viewHeight - 118.0F) / 2.0F, 620756991, 16777215);
         this.timeline
            .draw(
               this.ui,
               lines,
               displayPosition,
               song != null,
               this.player.lyricsLoading(),
               this.player.lyricScale(),
               animated,
               this.seekSong != null,
               this.lyricsX,
               52.0F,
               this.viewWidth - this.lyricsX - 30.0F,
               this.lyricsHeight,
               this.mouseX,
               this.mouseY,
               now,
               delta
            );
         this.drawBackButton();
      } finally {
         this.ui.pop();
         this.ui.end();
      }
   }

   private void drawPlayback(Song song, int seed, long position, long duration, boolean buffering) {
      float coverBottom = this.coverY + this.coverSize;
      float center = this.coverX + this.coverSize / 2.0F;
      int accent = Material.mix(-790791, seed, 0.31F);
      this.ui.shadow(this.coverX, this.coverY, this.coverSize, this.coverSize, 17.0F, 3);
      this.ui.rounded(this.coverX, this.coverY, this.coverSize, this.coverSize, 17.0F, Material.mix(-14343374, seed, 0.17F));
      if (this.cover == null || !this.artFade.isDone()) {
         this.ui.icon("\ue405", center, this.coverY + this.coverSize / 2.0F, 58.0F, Material.withAlpha(-461316, (1.0F - this.artFade.value()) * 0.65F));
      }

      if (this.cover != null) {
         this.ui.imageRounded(this.cover, this.coverX, this.coverY, this.coverSize, this.coverSize, 17.0F, Material.withAlpha(-1, this.artFade.value()));
      }

      String title = song == null ? UiLanguage.text("No track playing") : song.name;
      String status = buffering ? UiLanguage.text("Buffering track…") : this.player.playbackError();
      String artist = status != null ? status : (song == null ? "" : song.artist);
      this.ui
         .text(
            MusicTypeface.HEADLINE_LARGE, this.ui.truncate(MusicTypeface.HEADLINE_LARGE, title, this.coverSize), this.coverX, coverBottom + 22.0F, -461316, 0
         );
      this.ui.text(MusicTypeface.ROW_SUB, this.ui.truncate(MusicTypeface.ROW_SUB, artist, this.coverSize), this.coverX, coverBottom + 42.0F, -4080695, 0);
      MusicIsland.drawPlaybackProgress(
         this.ui,
         this.coverX,
         this.seekY,
         this.coverSize,
         duration > 0L ? (float)position / (float)duration : 0.0F,
         this.playbackPalette.primary,
         this.canSeek() ? 1442840575 : 687865855
      );
      this.ui.text(MusicTypeface.CARD_CLOCK, MusicScreen.clock(position), this.coverX, this.seekY + 13.0F, -4080695, 0);
      String remaining = duration > 0L ? "−" + MusicScreen.clock(duration - position) : "–:––";
      this.ui.text(MusicTypeface.CARD_CLOCK, remaining, this.coverX + this.coverSize, this.seekY + 13.0F, -4080695, 2);
      this.transportButton("\ue045", center - 61.0F, this.transportY, song != null);
      boolean hovered = song != null && this.overButton(center, this.transportY, 23.0F);
      int buttonColor = hovered ? Material.mix(this.playbackPalette.primary, -461316, 0.15F) : this.playbackPalette.primary;
      this.ui.circle(center, this.transportY, 23.0F, song == null ? 956301311 : buttonColor);
      this.ui.icon(this.player.isPlaying() ? "\ue034" : "\ue037", center, this.transportY, 27.0F, song == null ? 1711276031 : this.playbackPalette.onPrimary);
      this.transportButton("\ue044", center + 61.0F, this.transportY, song != null);
      this.ui.icon(this.player.volume() > 0.0F ? "\ue04d" : "\ue04f", this.coverX + 6.0F, this.volumeY, 13.0F, -4080695);
      this.ui.icon("\ue050", this.coverX + this.coverSize - 6.0F, this.volumeY, 14.0F, -4080695);
      this.drawVolume(this.coverX + 21.0F, this.coverSize - 42.0F, accent);
   }

   private void drawVolume(float x, float w, int accent) {
      float fill = w * this.player.volume();
      this.ui.rounded(x, this.volumeY - 2.0F, w, 4.0F, 2.0F, 1442840575);
      if (fill > 0.0F) {
         this.ui.rounded(x, this.volumeY - 2.0F, fill, 4.0F, 2.0F, accent);
      }

      if (this.draggingVolume || this.overSlider(x, this.volumeY, w)) {
         this.ui.circle(x + fill, this.volumeY, 4.5F, -461316);
      }
   }

   private void transportButton(String icon, float x, float y, boolean enabled) {
      if (enabled && this.overButton(x, y, 17.0F)) {
         this.ui.circle(x, y, 17.0F, 570425343);
      }

      this.ui.icon(icon, x, y, 22.0F, enabled ? -461316 : 1711276031);
   }

   private void drawBackButton() {
      String label = UiLanguage.text("Back to player");
      this.backWidth = this.ui.width(MusicTypeface.LABEL, label) + 40.0F;
      float x = this.viewWidth - this.backWidth - 24.0F;
      this.ui.rounded(x, 17.0F, this.backWidth, 27.0F, 13.5F, this.overBack() ? 1157627903 : 654311423);
      this.ui.icon("\ue5d1", x + 16.0F, 30.5F, 16.0F, -461316);
      this.ui.text(MusicTypeface.LABEL, label, x + 30.0F, 30.5F, -461316, 0);
   }

   protected void func_73864_a(int x, int y, int button) {
      if (button == 0) {
         this.mouseX = x / this.scale;
         this.mouseY = y / this.scale;
         float center = this.coverX + this.coverSize / 2.0F;
         if (this.overBack()) {
            this.field_146297_k.func_147108_a(this.parent);
         } else if (this.canSeek() && this.overSlider(this.coverX, this.seekY, this.coverSize)) {
            this.seekSong = this.player.current();
            this.seekPreview = this.fraction(this.coverX, this.coverSize);
            this.timeline.follow();
         } else if (this.overSlider(this.coverX + 21.0F, this.volumeY, this.coverSize - 42.0F)) {
            this.draggingVolume = true;
            this.player.engine().setVolume(this.fraction(this.coverX + 21.0F, this.coverSize - 42.0F));
         } else if (this.overButton(center, this.transportY, 23.0F)) {
            this.player.togglePlay();
         } else if (this.overButton(center - 61.0F, this.transportY, 17.0F)) {
            this.player.previous();
         } else if (this.overButton(center + 61.0F, this.transportY, 17.0F)) {
            this.player.next();
         } else if (this.canSeek() && this.overLyrics()) {
            long time = this.timeline.timeAt(this.mouseY, this.player.lyrics());
            if (time >= 0L) {
               this.seek(time);
            }
         }
      }
   }

   protected void func_146273_a(int x, int y, int button, long elapsed) {
      if (button == 0) {
         this.mouseX = x / this.scale;
         if (this.seekSong != null) {
            this.seekPreview = this.fraction(this.coverX, this.coverSize);
         }

         if (this.draggingVolume) {
            this.player.engine().setVolume(this.fraction(this.coverX + 21.0F, this.coverSize - 42.0F));
         }
      }
   }

   protected void func_146286_b(int x, int y, int button) {
      if (button == 0) {
         this.mouseX = x / this.scale;
         if (this.seekSong != null && this.seekSong == this.player.current() && this.canSeek()) {
            this.seek((long)((float)this.player.durationMs() * this.fraction(this.coverX, this.coverSize)));
         }

         this.seekSong = null;
         if (this.draggingVolume) {
            this.draggingVolume = false;
            this.player.setVolume(this.fraction(this.coverX + 21.0F, this.coverSize - 42.0F));
         }
      }
   }

   public void func_146274_d() throws IOException {
      super.func_146274_d();
      int wheel = Mouse.getEventDWheel();
      if (wheel != 0) {
         this.mouseX = (float)(Mouse.getEventX() * this.field_146294_l) / this.field_146297_k.field_71443_c / this.scale;
         this.mouseY = (this.field_146295_m - (float)(Mouse.getEventY() * this.field_146295_m) / this.field_146297_k.field_71440_d - 1.0F) / this.scale;
         if (this.seekSong == null && this.overLyrics()) {
            int steps = Math.max(1, Math.abs(wheel) / 120);
            this.timeline.browse(wheel > 0 ? -steps : steps, System.nanoTime());
         }
      }
   }

   protected void func_73869_a(char typed, int key) {
      switch (key) {
         case 1:
            this.field_146297_k.func_147108_a(this.parent);
            break;
         case 57:
            this.player.togglePlay();
            break;
         case 200:
            this.player.setVolume(Math.min(1.0F, this.player.volume() + 0.05F));
            break;
         case 203:
            this.player.previous();
            break;
         case 205:
            this.player.next();
            break;
         case 208:
            this.player.setVolume(Math.max(0.0F, this.player.volume() - 0.05F));
      }
   }

   public void func_146281_b() {
      this.backdrop.close();
      if (this.draggingVolume) {
         this.player.saveSettings();
      }
   }

   private boolean canSeek() {
      return this.player.current() != null && !this.player.isLoadingTrack() && this.player.engine().hasTrack() && this.player.durationMs() > 0L;
   }

   private void seek(long time) {
      this.player.seek(time);
      this.timeline.follow();
   }

   private float fraction(float x, float w) {
      return Material.clamp((this.mouseX - x) / w, 0.0F, 1.0F);
   }

   private boolean overBack() {
      return this.mouseX >= this.viewWidth - 24.0F - this.backWidth && this.mouseX <= this.viewWidth - 24.0F && this.mouseY >= 17.0F && this.mouseY <= 44.0F;
   }

   private boolean overLyrics() {
      return this.mouseX >= this.lyricsX && this.mouseX < this.viewWidth - 30.0F && this.mouseY >= 52.0F && this.mouseY < 52.0F + this.lyricsHeight;
   }

   private boolean overButton(float x, float y, float radius) {
      float dx = x - this.mouseX;
      float dy = y - this.mouseY;
      return dx * dx + dy * dy <= radius * radius;
   }

   private boolean overSlider(float x, float y, float w) {
      return this.mouseX >= x - 4.0F && this.mouseX <= x + w + 4.0F && Math.abs(this.mouseY - y) <= 7.0F;
   }
}
