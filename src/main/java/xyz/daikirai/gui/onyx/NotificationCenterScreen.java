package xyz.daikirai.gui.onyx;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.hud.HudPass;
import xyz.daikirai.gui.onyx.hud.HudReturn;
import xyz.daikirai.gui.onyx.hud.NotificationHistory;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.menu.MenuBackground;
import xyz.daikirai.gui.onyx.menu.MenuClock;
import xyz.daikirai.gui.onyx.menu.MenuTheme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.render.NotificationCenterModule;
import xyz.daikirai.music.CoverCache;
import xyz.daikirai.music.MusicIsland;
import xyz.daikirai.music.MusicManager;
import xyz.daikirai.music.MusicScreen;
import xyz.daikirai.music.MusicTypeface;
import xyz.daikirai.music.Song;

public final class NotificationCenterScreen extends GuiScreen {
   private static final float CARD_W = 330.0F;
   private static final float MUSIC_Y = 172.0F;
   private static final float MINI_SCALE = 1.1148648F;
   private static final float MUSIC_H = 144.93243F;
   private static final float LIST_Y = 355.93243F;
   private static final float ROW_H = 58.0F;
   private static final float ROW_GAP = 6.0F;
   private static final SimpleDateFormat CLOCK = new SimpleDateFormat("HH:mm");
   private static Shader wallpaper;
   private final GuiScreen parent;
   private final UI ui = new UI();
   private final NotificationBackdrop backdrop = new NotificationBackdrop();
   private final Anim reveal = new Anim(0.0F);
   private final Anim artwork = new Anim(0.0F);
   private final Anim musicPresence = new Anim(0.0F);
   private final Anim noticePresence = new Anim(0.0F);
   private final Anim clockPosition = new Anim(4.0F);
   private final Anim clockSize = new Anim(0.78F);
   private final Anim musicPosition = new Anim(172.0F);
   private final Anim listPosition = new Anim(355.93243F);
   private float musicY = 172.0F;
   private float listY = 355.93243F;
   private boolean musicVisible;
   private boolean noticesVisible;
   private boolean contentInitialized;
   private boolean hudReturning;
   private final NotificationScroll scrolling = new NotificationScroll();
   private final Map<Long, NotificationCenterScreen.Card> cards = new HashMap<>();
   private final List<NotificationCenterScreen.Card> drawOrder = new ArrayList<>();
   private final String draft;
   private final int cursor;
   private final int selection;
   private boolean closing;
   private boolean dragging;
   private boolean initialDrag;
   private boolean seeking;
   private boolean moved;
   private boolean closeTap;
   private float scale;
   private float designW;
   private float designH;
   private float left;
   private float listHeight;
   private float scroll;
   private float mx;
   private float my;
   private float startY;
   private float startReveal;
   private float pressX;
   private float pressY;
   private float lastY;
   private float velocity;
   private long lastFrame;
   private long lastDrag;
   private String coverUrl;
   private ResourceLocation cover;
   private int seed;
   private int paletteSeed;
   private int pageInk;
   private int pageSoft;
   private boolean dark;
   private boolean paletteDark;
   private Scheme palette;
   private Object backgroundKey;
   private ResourceLocation backgroundCover;
   private int backgroundSeed;
   private boolean backgroundDark;
   private float backgroundArtwork = -1.0F;
   private float offset;
   private long backgroundAt;
   private float backgroundBlur = -1.0F;

   public NotificationCenterScreen(GuiScreen parent) {
      HudReturn.cancel();
      this.parent = parent;
      GuiTextField field = chatField(parent);
      this.draft = field == null ? null : field.func_146179_b();
      this.cursor = field == null ? 0 : field.func_146198_h();
      this.selection = field == null ? 0 : field.func_146186_n();
      this.reveal.to(1.0F, 440.0F, Ease.EMPHASIZED);
   }

   public NotificationCenterScreen(GuiScreen parent, float startY, float currentY) {
      this(parent);
      this.startY = startY;
      this.lastY = currentY;
      this.dragging = this.initialDrag = true;
      this.reveal.set(Material.clamp((currentY - startY) / Math.max(1.0F, parent.field_146295_m * 0.65F), 0.0F, 1.0F));
      this.lastDrag = System.nanoTime();
   }

   private static GuiTextField chatField(GuiScreen screen) {
      return screen instanceof GuiChat
         ? (GuiTextField)ReflectionHelper.getPrivateValue(GuiChat.class, (GuiChat)screen, new String[]{"inputField", "field_146415_a"})
         : null;
   }

   public void func_73866_w_() {
      this.layout();
      this.lastFrame = 0L;
   }

   private void layout() {
      float fit = Math.min(this.field_146294_l / 780.0F, this.field_146295_m / 600.0F);
      this.scale = Math.max(0.1F, Math.min(fit * NotificationCenterModule.scale(), this.field_146295_m / 500.0F));
      this.scale = Math.min(this.scale, Math.max(0.1F, (this.field_146294_l - 24.0F) / 330.0F));
      this.designW = this.field_146294_l / this.scale;
      this.designH = this.field_146295_m / this.scale;
      this.left = (this.designW - 330.0F) * 0.5F;
      this.listHeight = Math.max(62.0F, this.designH - this.listY - 40.0F);
      this.clampScroll(NotificationHistory.snapshot().size());
   }

   public void close() {
      if (!this.closing) {
         this.closing = true;
         this.dragging = this.seeking = false;
         this.reveal.to(0.0F, 310.0F, Ease.EMPHASIZED);
      }
   }

   public void func_146281_b() {
      this.backdrop.dispose();
   }

   private void returnToParent() {
      if (this.field_146297_k.field_71441_e != null && !this.hudReturning) {
         HudReturn.arm();
      }

      this.field_146297_k.func_147108_a((GuiScreen)(this.field_146297_k.field_71441_e == null ? new GuiMainMenu() : this.parent));
      GuiTextField field = chatField(this.field_146297_k.field_71462_r);
      if (field != null && this.draft != null) {
         field.func_146180_a(this.draft);
         field.func_146190_e(this.cursor);
         field.func_146199_i(this.selection);
      }
   }

   public boolean func_73868_f() {
      return this.parent != null && this.parent.func_73868_f();
   }

   public void func_73863_a(int mouseX, int mouseY, float partialTicks) {
      if (this.field_146297_k.field_71441_e != null && this.field_146297_k.field_71439_g != null) {
         ClickGuiModule.sync();
         this.layout();
         long now = System.nanoTime();
         float dt = this.lastFrame == 0L ? 16.0F : Math.min(100.0F, (float)(now - this.lastFrame) / 1000000.0F);
         this.lastFrame = now;
         if (this.dragging || this.seeking) {
            float x = (float)(Mouse.getX() * this.field_146294_l) / this.field_146297_k.field_71443_c;
            float y = this.field_146295_m - (float)(Mouse.getY() * this.field_146295_m) / this.field_146297_k.field_71440_d - 1.0F;
            if (Mouse.isButtonDown(0)) {
               this.move(x, y);
            } else {
               this.release(x, y);
            }
         }

         this.reveal.update(dt);
         if (this.closing && this.reveal.isDone()) {
            this.returnToParent();
         } else {
            float progress = this.reveal.value();
            this.offset = (progress - 1.0F) * this.field_146295_m;
            this.mx = mouseX / this.scale;
            this.my = (mouseY - this.offset) / this.scale;
            if (progress < 0.999F && this.parent != null) {
               this.parent.func_73863_a(mouseX, mouseY, partialTicks);
            }

            MusicManager music = MusicManager.get();
            Song song = music.current();
            String url = song == null ? null : song.cover(600);
            if (url == null ? this.coverUrl != null : !url.equals(this.coverUrl)) {
               this.coverUrl = url;
               this.cover = null;
            }

            this.cover = this.coverUrl == null ? null : CoverCache.get(this.coverUrl);
            if (this.cover == null && song != null) {
               this.cover = CoverCache.get(song.cover(96));
            }

            if (this.cover == null && song != null) {
               this.cover = CoverCache.get(song.cover(300));
            }

            int sampled = CoverCache.artworkColor(this.coverUrl);
            if (sampled == 0) {
               sampled = CoverCache.average(this.coverUrl);
            }

            if (sampled == 0 && song != null) {
               sampled = CoverCache.artworkColor(song.cover(300));
            }

            if (sampled == 0 && song != null) {
               sampled = CoverCache.average(song.cover(300));
            }

            if (sampled == 0 && song != null) {
               sampled = CoverCache.artworkColor(song.cover(96));
            }

            if (sampled == 0 && song != null) {
               sampled = CoverCache.average(song.cover(96));
            }

            music.observePlayback();
            boolean keepMusic = song != null && !music.pausedFor(10000L);
            this.dark = MenuTheme.dark();
            this.seed = keepMusic && sampled != 0 ? sampled : MenuBackground.averageColor();
            if (this.palette == null || this.seed != this.paletteSeed || this.dark != this.paletteDark) {
               this.palette = Scheme.artwork(this.seed, this.dark);
               this.paletteSeed = this.seed;
               this.paletteDark = this.dark;
            }

            this.pageInk = this.palette.onSurface;
            this.pageSoft = this.palette.onSurfaceVariant;
            if (!this.contentInitialized) {
               this.artwork.set(keepMusic ? 1.0F : 0.0F);
               this.contentInitialized = true;
            }

            this.artwork.to(keepMusic ? 1.0F : 0.0F, 500.0F, Ease.STANDARD);
            this.artwork.update(dt);
            MusicIsland.tick(dt, true);
            this.updateContentLayout(dt, keepMusic, !NotificationHistory.snapshot().isEmpty());
            this.updateBackdrop(now);
            if (this.closing && progress <= 0.5F && !this.field_146297_k.field_71474_y.field_74319_N && !this.field_146297_k.field_71474_y.field_74330_P) {
               if (!this.hudReturning) {
                  HudReturn.arm();
                  this.hudReturning = true;
               }

               HudReturn.shadePass(true);

               try {
                  HudPass.renderNotificationReturn(partialTicks);
               } finally {
                  HudReturn.shadePass(false);
               }
            }

            this.ui.begin();
            this.ui.push();
            this.ui.translate(0.0F, this.offset);
            this.ui.scale(this.scale, 0.0F, 0.0F);
            this.ui.push();
            this.ui.scale(1.0F / this.scale, 0.0F, 0.0F);
            if (this.backdrop.ready()) {
               this.backdrop
                  .draw(
                     this.ui,
                     this.field_146294_l,
                     this.field_146295_m,
                     this.palette.surface,
                     this.offset * this.field_146297_k.field_71440_d / this.field_146295_m
                  );
            } else {
               this.drawWallpaper();
            }

            this.ui.pop();
            this.ui.push();
            this.ui.translate(this.designW * 0.5F - 320.0F * this.clockSize.value(), this.clockPosition.value());
            this.ui.scale(this.clockSize.value(), 0.0F, 0.0F);
            MenuClock.draw(this.ui, 1.0F, 1.0F, this.pageInk, this.pageSoft);
            this.ui.pop();
            if (this.musicPresence.value() > 0.001F) {
               this.drawMusic(music, song);
            }

            this.drawNotifications(dt);
            this.ui.rounded(this.designW * 0.5F - 38.0F, this.designH - 14.0F, 76.0F, 3.5F, 2.0F, Material.withAlpha(this.pageInk, 0.7F));
            this.ui.icon("\ue5cd", this.designW - 27.0F, 25.0F, 18.0F, this.pageInk);
            this.ui.pop();
            this.ui.end();
         }
      } else {
         this.field_146297_k.func_147108_a(new GuiMainMenu());
      }
   }

   private void updateContentLayout(float dt, boolean playing, boolean notices) {
      this.musicVisible = playing;
      this.noticesVisible = notices;
      this.musicPresence.to(playing ? 1.0F : 0.0F, 280.0F, Ease.STANDARD);
      this.musicPresence.update(dt);
      this.noticePresence.to(notices ? 1.0F : 0.0F, 280.0F, Ease.STANDARD);
      this.noticePresence.update(dt);
      float bottomMusic = this.designH - 144.93243F - 42.0F;
      float large = Math.min(1.35F, (this.designW - 40.0F) / 440.0F);
      float size = notices ? 0.78F : large;
      float center = playing ? (40.0F + bottomMusic - 24.0F) * 0.5F : this.designH * 0.5F;
      float anchor = MenuClock.style() == 1 ? 128.0F : 144.0F;
      this.clockSize.to(size, 620.0F, Ease.EMPHASIZED);
      this.clockSize.update(dt);
      this.clockPosition.to(notices ? 4.0F : center - anchor * size, 620.0F, Ease.EMPHASIZED);
      this.clockPosition.update(dt);
      this.musicPosition.to(notices ? 172.0F : bottomMusic, 620.0F, Ease.EMPHASIZED);
      this.musicPosition.update(dt);
      this.listPosition.to(playing ? 355.93243F : 194.0F, 620.0F, Ease.EMPHASIZED);
      this.listPosition.update(dt);
      this.musicY = this.musicPosition.value();
      this.listY = this.listPosition.value();
      this.listHeight = Math.max(62.0F, this.designH - this.listY - 40.0F);
      if (!playing) {
         this.seeking = false;
      }
   }

   private void updateBackdrop(long now) {
      boolean resized = this.backdrop.resize();
      float blurRadius = Blur.samplingRadius();
      boolean changed = this.backgroundKey != MenuBackground.current()
         || this.backgroundCover != this.cover
         || this.backgroundSeed != this.seed
         || this.backgroundDark != this.dark
         || this.backgroundBlur != blurRadius;
      boolean animated = !this.artwork.isDone()
         || this.artwork.value() < 1.0F
            && (MenuBackground.current() == MenuBackground.Style.CLOUDS || MenuBackground.current() == MenuBackground.Style.GRADIENT);
      if (resized
         || !this.backdrop.ready()
         || changed
         || animated && now - this.backgroundAt >= 33333333L
         || this.backgroundArtwork != this.artwork.value() && this.artwork.isDone()) {
         this.backdrop.capture(() -> {
            this.ui.begin();
            this.drawWallpaper();
            this.ui.end();
         });
         this.backgroundKey = MenuBackground.current();
         this.backgroundCover = this.cover;
         this.backgroundSeed = this.seed;
         this.backgroundDark = this.dark;
         this.backgroundArtwork = this.artwork.value();
         this.backgroundAt = now;
         this.backgroundBlur = blurRadius;
      }
   }

   private void drawWallpaper() {
      MenuBackground.drawRawInto(this.ui, MenuBackground.current(), this.field_146294_l, this.field_146295_m);
      GlStateManager.func_179120_a(770, 771, 1, 771);
      if (this.artwork.value() > 0.001F) {
         this.drawArtwork(this.artwork.value());
      }

      this.ui.gradient(0.0F, 0.0F, this.field_146294_l, this.field_146295_m, this.dark ? 1342706464 : -1795162113, this.dark ? 2013795104 : -1325400065);
   }

   private void drawArtwork(float alpha) {
      if (wallpaper == null) {
         wallpaper = Shader.load("onyx_notification_cover", "onyx_clouds");
      }

      this.ui.alphaPush(alpha);
      int edge = Material.mix(this.seed, this.dark ? -16248029 : -788485, this.dark ? 0.38F : 0.45F);
      if (this.cover != null && wallpaper.valid()) {
         GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
         this.field_146297_k.func_110434_K().func_110577_a(this.cover);
         GlStateManager.func_179098_w();
         wallpaper.use();
         wallpaper.uniform1i("Sampler0", 0);
         wallpaper.uniform1f("uAspect", (float)this.field_146294_l / Math.max(1, this.field_146295_m));
         wallpaper.uniform1f("uAlpha", alpha);
         wallpaper.uniformColor("uSeed", this.seed);
         wallpaper.uniformColor("uDark", edge);
         GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
         GL11.glBegin(7);
         GL11.glTexCoord2f(0.0F, 0.0F);
         GL11.glVertex2f(0.0F, 0.0F);
         GL11.glTexCoord2f(0.0F, 1.0F);
         GL11.glVertex2f(0.0F, this.field_146295_m);
         GL11.glTexCoord2f(1.0F, 1.0F);
         GL11.glVertex2f(this.field_146294_l, this.field_146295_m);
         GL11.glTexCoord2f(1.0F, 0.0F);
         GL11.glVertex2f(this.field_146294_l, 0.0F);
         GL11.glEnd();
         Shader.unbind();
         GlStateManager.func_179090_x();
      } else {
         this.ui.gradient(0.0F, 0.0F, this.field_146294_l, this.field_146295_m, this.seed, edge);
         if (this.cover != null) {
            float side = Math.min(this.field_146294_l, this.field_146295_m) * 0.95F;
            this.ui.imageRounded(this.cover, (this.field_146294_l - side) / 2.0F, (this.field_146295_m - side) / 2.0F, side, side, 22.0F, -1073741825);
         }
      }

      this.ui.alphaPop();
   }

   private void glass(float x, float y, float w, float h, float radius) {
      this.glass(x, y, w, h, radius, 1.0F);
   }

   private void glass(float x, float y, float w, float h, float radius, float alpha) {
      int tint = Material.withAlpha(this.palette.surfaceContainerHigh, alpha);
      float backdropOffset = this.offset * this.field_146297_k.field_71440_d / this.field_146295_m;
      if (!this.backdrop.dispersion(this.ui, x, y, w, h, radius, tint, backdropOffset)) {
         if (!this.backdrop.glass(this.ui, x, y, w, h, radius, tint, backdropOffset)) {
            this.ui.rounded(x, y, w, h, radius, Material.withAlpha(this.palette.surfaceContainerHigh, 0.96F * alpha));
         }

         this.ui.outline(x, y, w, h, radius, 0.6F, Material.withAlpha(this.palette.outlineVariant, 0.35F * alpha));
      }
   }

   private void drawMusic(MusicManager music, Song song) {
      this.glass(this.left, this.musicY, 330.0F, 144.93243F, 23.0F, this.musicPresence.value());
      this.ui.alphaPush(this.musicPresence.value());
      this.ui.push();
      this.ui.translate(this.left, this.musicY);
      if (song != null) {
         MusicIsland.draw(this.ui, this.palette, 330.0F, 144.93243F, 1.0F, 1.1148648F, this.cover, true);
      }

      this.ui.pop();
      this.ui.alphaPop();
   }

   private void drawNotifications(float dt) {
      List<NotificationHistory.Record> records = NotificationHistory.snapshot();
      this.clampScroll(records.size());
      this.scrolling.update(dt);
      this.scroll = this.scrolling.position();
      this.updateCards(records, dt);
      if (!(this.noticePresence.value() < 0.001F)) {
         this.ui.alphaPush(this.noticePresence.value());
         this.ui.text(MusicTypeface.HEADLINE, UiLanguage.isChinese() ? "通知中心" : "Notifications", this.left + 3.0F, this.listY - 19.0F, this.pageInk, 0);
         if (!records.isEmpty()) {
            this.ui.text(Typeface.MICRO, Integer.toString(records.size()), this.left + 75.0F, this.listY - 19.0F, this.pageSoft, 0);
            this.ui.circle(this.left + 330.0F - 12.0F, this.listY - 20.0F, 11.0F, Material.withAlpha(this.pageInk, 0.12F));
            this.ui.icon("\ue5cd", this.left + 330.0F - 12.0F, this.listY - 20.0F, 14.0F, this.pageInk);
         }

         this.ui.scissorPush(this.left - 6.0F, this.listY, 344.0F, this.listHeight);

         for (NotificationCenterScreen.Card card : this.drawOrder) {
            if (!(card.alpha < 0.01F)) {
               float y = card.y;
               NotificationHistory.Record record = card.record;
               this.ui.push();
               this.ui.translate(this.left + card.inset, y);
               this.ui.scale(card.scale, 0.0F, 0.0F);
               this.ui.translate(-this.left, -y);
               this.glass(this.left, y, 330.0F, 58.0F, 18.0F, card.alpha);
               this.ui.alphaPush(card.alpha * Material.clamp(1.0F - card.depth * 3.0F, 0.0F, 1.0F));
               int accent = record.accent == null ? record.level.color(this.palette) : record.accent;
               this.ui.rounded(this.left + 12.0F, y + 14.0F, 32.0F, 32.0F, 10.0F, Material.withAlpha(accent, 0.17F));
               this.ui.icon(record.level.icon, this.left + 28.0F, y + 30.0F, 19.0F, accent);
               this.ui
                  .text(
                     MusicTypeface.CARD_TITLE,
                     this.ui.truncate(MusicTypeface.CARD_TITLE, record.title, 208.0F),
                     this.left + 54.0F,
                     y + 21.0F,
                     this.palette.onSurface,
                     0
                  );
               String message = record.message == null ? "" : record.message.replace('\n', ' ');
               this.ui
                  .text(
                     MusicTypeface.CAPTION,
                     this.ui.truncate(MusicTypeface.CAPTION, message, 244.0F),
                     this.left + 54.0F,
                     y + 40.0F,
                     this.palette.onSurfaceVariant,
                     0
                  );
               this.ui.text(Typeface.TINY, age(record.time), this.left + 330.0F - 16.0F, y + 17.0F, this.palette.onSurfaceVariant, 2);
               this.ui.icon("\ue5cd", this.left + 330.0F - 17.0F, y + 41.0F, 12.0F, Material.withAlpha(this.palette.onSurfaceVariant, 0.7F));
               this.ui.alphaPop();
               this.ui.pop();
            }
         }

         this.ui.scissorPop();
         float contentHeight = this.contentHeight(records.size());
         if (contentHeight > this.listHeight) {
            float thumb = Math.max(18.0F, this.listHeight * this.listHeight / contentHeight);
            this.ui
               .rounded(
                  this.left + 330.0F + 7.0F,
                  this.listY + (this.listHeight - thumb) * this.scroll / (contentHeight - this.listHeight),
                  2.0F,
                  thumb,
                  1.0F,
                  Material.withAlpha(this.pageInk, 0.45F)
               );
         }

         this.ui.alphaPop();
      }
   }

   private void updateCards(List<NotificationHistory.Record> records, float dt) {
      this.drawOrder.clear();

      for (NotificationCenterScreen.Card card : this.cards.values()) {
         card.present = false;
      }

      float top = this.listY + 12.0F;
      float bottom = Math.max(top, this.listY + this.listHeight - 58.0F - 12.0F);

      for (int i = 0; i < records.size(); i++) {
         NotificationHistory.Record record = records.get(i);
         NotificationCenterScreen.Card card = this.cards.get(record.id);
         if (card == null) {
            card = new NotificationCenterScreen.Card(record);
            this.cards.put(record.id, card);
         }

         card.present = true;
         card.row.to(i * 64.0F, 420.0F, Ease.EMPHASIZED);
         card.appear.to(1.0F, 380.0F, Ease.STANDARD);
         card.appear.update(dt);
         card.row.update(dt);
         float raw = top + card.row.value() - this.scroll;
         float overflow = raw < top ? top - raw : Math.max(0.0F, raw - bottom);
         card.depth = overflow / 64.0F;
         float compression = 1.0F - (float)Math.exp(-overflow / 64.0F);
         card.y = raw < top ? top - 12.0F * compression : (raw > bottom ? bottom + 12.0F * compression : raw);
         card.inset = 12.0F * compression;
         card.scale = 1.0F - 2.0F * card.inset / 330.0F;
         card.alpha = card.appear.value() * Material.clamp(3.0F - card.depth, 0.0F, 1.0F);
         this.drawOrder.add(card);
      }

      this.cards.values().removeIf(cardx -> !cardx.present);
      this.drawOrder.sort(Comparator.<NotificationCenterScreen.Card>comparingDouble(cardx -> cardx.depth).reversed());
   }

   private float contentHeight(int count) {
      return count == 0 ? 0.0F : count * 64.0F - 6.0F + 24.0F;
   }

   private static String age(long time) {
      long seconds = Math.max(0L, System.currentTimeMillis() - time) / 1000L;
      return seconds < 60L ? UiLanguage.text("Just now") : (seconds < 3600L ? UiLanguage.format("%d min ago", seconds / 60L) : CLOCK.format(new Date(time)));
   }

   private void clampScroll(int count) {
      this.scrolling.clampTo(Math.max(0.0F, this.contentHeight(count) - this.listHeight));
      this.scroll = this.scrolling.position();
   }

   private void scrollWheel(float steps) {
      this.scrolling.wheel(steps, Math.max(0.0F, this.contentHeight(NotificationHistory.snapshot().size()) - this.listHeight));
   }

   protected void func_73869_a(char character, int key) {
      if (key == 1 || NotificationCenterModule.boundKey(key)) {
         NotificationCenterModule.consumeBind();
         this.close();
      }
   }

   public void func_146274_d() throws IOException {
      float x = (float)(Mouse.getEventX() * this.field_146294_l) / this.field_146297_k.field_71443_c;
      float y = this.field_146295_m - (float)(Mouse.getEventY() * this.field_146295_m) / this.field_146297_k.field_71440_d - 1.0F;
      int button = Mouse.getEventButton();
      if (!this.closing) {
         if (Mouse.getEventButtonState() && NotificationCenterModule.boundMouse(button)) {
            NotificationCenterModule.consumeBind();
            this.close();
         } else {
            int wheel = Mouse.getEventDWheel();
            if (this.noticesVisible
               && wheel != 0
               && !this.dragging
               && !this.seeking
               && x / this.scale >= this.left
               && x / this.scale <= this.left + 330.0F + 14.0F
               && (y - this.offset) / this.scale >= this.listY
               && (y - this.offset) / this.scale < this.listY + this.listHeight) {
               this.scrollWheel(wheel / 120.0F);
            }

            if (button == 0) {
               if (Mouse.getEventButtonState()) {
                  this.press(x, y);
               } else {
                  this.release(x, y);
               }
            } else if (Mouse.isButtonDown(0)) {
               this.move(x, y);
            }
         }
      }
   }

   private void press(float x, float y) {
      if (!(this.reveal.value() < 0.98F)) {
         this.mx = x / this.scale;
         this.my = y / this.scale;
         this.pressX = this.mx;
         this.pressY = this.my;
         this.moved = false;
         this.closeTap = this.mx > this.designW - 48.0F && this.my < 48.0F || this.my > this.designH - 28.0F;
         if (!this.closeTap || !(this.my < 48.0F)) {
            if (this.musicVisible
               && this.mx >= this.left + 50.16892F
               && this.mx <= this.left + 330.0F - 50.16892F
               && Math.abs(this.my - (this.musicY + 80.27026F)) < 11.148648F
               && MusicManager.get().current() != null
               && MusicManager.get().durationMs() > 0L) {
               this.seeking = true;
               this.seek(this.mx);
            } else {
               boolean onMusic = this.musicVisible
                  && this.mx >= this.left
                  && this.mx <= this.left + 330.0F
                  && this.my >= this.musicY
                  && this.my <= this.musicY + 144.93243F;
               boolean onNotices = this.noticesVisible
                  && this.mx >= this.left
                  && this.mx <= this.left + 330.0F
                  && this.my >= this.listY - 33.0F
                  && this.my <= this.listY + this.listHeight;
               if (!onMusic && !onNotices) {
                  this.dragging = true;
                  this.initialDrag = false;
                  this.startY = this.lastY = y;
                  this.startReveal = this.reveal.value();
                  this.lastDrag = System.nanoTime();
                  this.velocity = 0.0F;
               }
            }
         }
      }
   }

   private void move(float x, float y) {
      if (this.seeking) {
         this.seek(x / this.scale);
      } else {
         if (Math.abs(x / this.scale - this.pressX) + Math.abs(y / this.scale - this.pressY) > 8.0F) {
            this.moved = true;
         }

         if (this.dragging) {
            long now = System.nanoTime();
            if (Math.abs(y - this.lastY) > 0.01F) {
               this.velocity = (y - this.lastY) / Math.max(1.0F, (float)(now - this.lastDrag) / 1000000.0F);
               this.lastDrag = now;
               this.lastY = y;
            }

            this.reveal
               .set(Material.clamp((this.initialDrag ? 0.0F : this.startReveal) + (y - this.startY) / Math.max(1.0F, this.field_146295_m * 0.65F), 0.0F, 1.0F));
         }
      }
   }

   private void release(float x, float y) {
      if (this.seeking) {
         this.seek(x / this.scale);
         this.seeking = false;
      } else if (this.dragging) {
         this.move(x, y);
         if (!this.initialDrag && !this.moved && this.closeTap) {
            this.close();
         } else {
            boolean open = this.initialDrag ? this.reveal.value() >= 0.18F : this.reveal.value() > 0.78F;
            if (System.nanoTime() - this.lastDrag < 120000000L && Math.abs(this.velocity) > 0.4F) {
               open = this.velocity > 0.0F;
            }

            this.dragging = this.initialDrag = false;
            if (open) {
               this.reveal.to(1.0F, 340.0F, Ease.EMPHASIZED);
            } else {
               this.close();
            }
         }
      } else if (!this.closing && !this.moved && !(this.reveal.value() < 0.98F)) {
         this.mx = x / this.scale;
         this.my = y / this.scale;
         if (!(Math.abs(this.mx - this.pressX) + Math.abs(this.my - this.pressY) > 8.0F)) {
            if ((!(this.mx > this.designW - 48.0F) || !(this.my < 48.0F)) && !(this.my > this.designH - 28.0F)) {
               if (!(this.mx < this.left) && !(this.mx > this.left + 330.0F)) {
                  MusicManager music = MusicManager.get();
                  if (this.musicVisible && this.my >= this.musicY && this.my <= this.musicY + 144.93243F) {
                     float xMini = (this.mx - this.left) / 1.1148648F;
                     float yMini = (this.my - this.musicY) / 1.1148648F;
                     if (music.current() != null) {
                        MusicIsland.click(xMini, yMini);
                     } else if (Math.abs(xMini - 266.0F) < 20.0F && Math.abs(yMini - 104.0F) < 20.0F) {
                        this.field_146297_k.func_147108_a(new MusicScreen());
                     }
                  } else if (this.noticesVisible && this.my > this.listY - 33.0F && this.my < this.listY - 6.0F && this.mx > this.left + 330.0F - 32.0F) {
                     NotificationHistory.clear();
                     this.scrolling.reset();
                     this.scroll = 0.0F;
                  } else if (this.noticesVisible && this.my >= this.listY && this.my < this.listY + this.listHeight) {
                     for (int i = this.drawOrder.size() - 1; i >= 0; i--) {
                        NotificationCenterScreen.Card card = this.drawOrder.get(i);
                        if (!(card.alpha < 0.1F)) {
                           float localX = (this.mx - this.left - card.inset) / card.scale;
                           float localY = (this.my - card.y) / card.scale;
                           if (!(localX < 0.0F) && !(localX > 330.0F) && !(localY < 0.0F) && !(localY > 58.0F)) {
                              if (card.depth < 0.2F && localX > 296.0F && localY >= 30.0F && localY <= 54.0F) {
                                 NotificationHistory.dismiss(card.record.id);
                              }
                              break;
                           }
                        }
                     }
                  }
               }
            } else {
               this.close();
            }
         }
      }
   }

   private void seek(float x) {
      MusicManager music = MusicManager.get();
      float fraction = Material.clamp(((x - this.left) / 1.1148648F - 45.0F) / 206.0F, 0.0F, 1.0F);
      music.seek((long)((float)music.durationMs() * fraction));
   }

   private static final class Card {
      final NotificationHistory.Record record;
      final Anim row = new Anim(0.0F);
      final Anim appear = new Anim(0.0F);
      float y;
      float inset;
      float scale;
      float alpha;
      float depth;
      boolean present;

      Card(NotificationHistory.Record record) {
         this.record = record;
      }
   }
}
