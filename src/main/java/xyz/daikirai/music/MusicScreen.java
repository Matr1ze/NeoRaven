package xyz.daikirai.music;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.Profiles;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.hud.HudPass;
import xyz.daikirai.gui.onyx.hud.Island;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.ClickGuiBlur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.ImeOverlay;
import xyz.daikirai.gui.onyx.render.Spring;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.gui.onyx.render.WavyProgressIndicator;
import xyz.daikirai.module.render.LyricCardModule;
import xyz.daikirai.module.render.MusicLyricsModule;
import xyz.daikirai.module.render.WatermarkModule;

public final class MusicScreen extends GuiScreen {
   private static final float W = 840.0F;
   private static final float H = 520.0F;
   private static final float RADIUS = 28.0F;
   private static final float RAIL_X = 8.0F;
   private static final float RAIL_Y = 8.0F;
   private static final float RAIL_W = 42.0F;
   private static final float RAIL_H = 504.0F;
   private static final float CT_X = 70.0F;
   private static final float CT_Y = 56.0F;
   private static final float CT_W = 750.0F;
   private static final float CT_H = 380.0F;
   private static final float MINI_X = 58.0F;
   private static final float MINI_Y = 436.0F;
   private static final float MINI_W = 774.0F;
   private static final float MINI_H = 84.0F;
   private static final float ROW_PITCH = 64.0F;
   private static final String I_HOME = "\ue88a";
   private static final String I_SEARCH = "\ue8b6";
   private static final String I_PERSON = "\ue7fd";
   private static final String I_SETTINGS = "\ue8b8";
   private static final String I_PLAY = "\ue037";
   private static final String I_PAUSE = "\ue034";
   private static final String I_NEXT = "\ue044";
   private static final String I_PREV = "\ue045";
   private static final String I_REPEAT = "\ue040";
   private static final String I_REPEAT_ONE = "\ue041";
   private static final String I_SHUFFLE = "\ue043";
   private static final String I_VOLUME = "\ue050";
   private static final String I_VOLUME_OFF = "\ue04f";
   private static final String I_CLOSE = "\ue5cd";
   private static final String I_BACK = "\ue5c4";
   private static final String I_REFRESH = "\ue5d5";
   private static final String I_LYRICS = "\ue8d2";
   private static final String I_FULLSCREEN = "\ue5d0";
   private static final String I_MUSIC = "\ue405";
   private static final String I_CHECK = "\ue5ca";
   private static final Typeface.Style DISPLAY = MusicTypeface.DISPLAY;
   private static final Typeface.Style SEARCH = MusicTypeface.SEARCH;
   private static final Typeface.Style ROW = MusicTypeface.ROW;
   private static final Typeface.Style ROW_SUB = MusicTypeface.ROW_SUB;
   private static final Typeface.Style CARD_TITLE = MusicTypeface.CARD_TITLE;
   private final MusicManager manager = MusicManager.get();
   private final UI ui = new UI();
   private final LyricPanel lyricPanel = new LyricPanel(this);
   private final List<MusicScreen.Hit> hits = new ArrayList<>();
   private final Anim open = new Anim(0.0F);
   private final Anim scrim = new Anim(0.0F);
   private final Spring scroll = new Spring(0.0F);
   private final Spring hover = new Spring(0.0F);
   private MusicScreen.Page page = MusicScreen.Page.HOME;
   private Scheme scheme;
   private int coverSeed;
   private float scale = 1.0F;
   private float gx;
   private float gy;
   private float mouseX;
   private float mouseY;
   private float delta = 16.0F;
   private long lastFrame;
   private boolean initialized;
   private boolean closing;
   private boolean closeCommitted;
   private boolean returnMini;
   private boolean endpointMini;
   private float[] islandBounds;
   private float[] closingBounds;
   private float drawX;
   private float drawY;
   private float drawScale;
   private float shellX;
   private float shellY;
   private float shellW;
   private float shellH;
   private float contentHeight;
   private float contentTop;
   private boolean contentScrollable;
   private float lastMouseX;
   private float lastMouseY;
   private float homeCoverPosition;
   private float homeCoverTarget;
   private float homeCoverY = -1000.0F;
   private boolean draggingHomeCovers;
   private float homeCoverDragX;
   private float homeCoverDragStart;
   private float homeCoverPressX;
   private float homeCoverPressY;
   private String searchText = "";
   private boolean searchFocused;
   private long searchTypedAt;
   private long caretAt;
   private boolean draggingProgress;
   private float progressPreview = -1.0F;
   private boolean draggingVolume;
   private MusicScreen.SliderHit draggingSlider;
   private float searchRectX;
   private float searchRectY;
   private float searchRectW;
   private float searchRectH;
   private boolean playlistOpen;
   private boolean lyricOpen;
   private boolean qrOpen;
   private boolean settingsSavesVolume;
   private boolean coverDark;
   private static final Ease OPEN_CURVE = Ease.EMPHASIZED;
   private static final Ease CLOSE_CURVE = Ease.STANDARD;
   private static final float OPEN_MS = 420.0F;
   private static final float CLOSE_MS = 280.0F;

   public MusicScreen() {
      MusicManager.get().boot();
   }

   public UI ui() {
      return this.ui;
   }

   public Scheme scheme() {
      return this.scheme == null ? Theme.scheme() : this.scheme;
   }

   public float delta() {
      return this.delta;
   }

   public boolean lyricTranslation() {
      return true;
   }

   boolean mouseIn(float x, float y, float w, float h) {
      return this.mouseX >= x && this.mouseX < x + w && this.mouseY >= y && this.mouseY < y + h;
   }

   void setLyricOpen(boolean value) {
      this.lyricOpen = value;
      if (value) {
         this.lyricPanel.reset();
      }
   }

   public boolean func_73868_f() {
      return false;
   }

   public void func_73866_w_() {
      super.func_73866_w_();
      this.scale = this.fitScale();
      this.lastFrame = System.nanoTime();
      if (!this.initialized) {
         Island island = WatermarkModule.island();
         this.islandBounds = island.width() > 0.0F ? new float[]{island.left(), island.top(), island.width(), island.height()} : island.measure();
         this.endpointMini = !WatermarkModule.countdownVisible() && this.islandBounds[3] / this.islandBounds[2] > 0.3F && MusicIsland.hasTrack();
         this.open.set(0.0F);
         this.open.to(1.0F, 420.0F, Ease.LINEAR);
         this.scrim.set(0.0F);
         this.scrim.to(1.0F, 320.0F, Ease.STANDARD);
         this.initialized = true;
      } else if (this.closing) {
         this.islandBounds = WatermarkModule.island().measure();
      }

      Blur.request();
      this.layout();
   }

   private float fitScale() {
      float fit = Math.min(this.field_146294_l * 0.92F / 840.0F, this.field_146295_m * 0.92F / 520.0F);
      float base = Math.min(Theme.scale(), fit);
      return Math.max(0.1F, Math.min(base * MusicModule.guiScale(), fit));
   }

   private void layout() {
      float virtualWidth = this.field_146294_l / this.scale;
      float virtualHeight = this.field_146295_m / this.scale;
      this.gx = Math.round((virtualWidth - 840.0F) / 2.0F);
      this.gy = Math.round((virtualHeight - 520.0F) / 2.0F);
   }

   private void tick() {
      long now = System.nanoTime();
      this.delta = Math.min((float)(now - this.lastFrame) / 1000000.0F, 100.0F);
      this.lastFrame = now;
      this.open.update(this.delta);
      this.scrim.update(this.delta);
      this.hover.update(this.delta);
      MusicIsland.tick(this.delta);
      this.lyricPanel.tick(this.delta);
      this.tickSearch();
      this.tickScheme();
      this.tickScale();
      this.scroll.update(this.delta);
      if (this.contentScrollable) {
         float max = Math.max(0.0F, this.contentHeight - 380.0F);
         if (this.scroll.target() > max) {
            this.scroll.target(max);
         }

         if (this.scroll.value() > max) {
            this.scroll.set(max);
         }
      } else if (this.scroll.value() != 0.0F) {
         this.scroll.set(0.0F);
      }
   }

   private void tickScale() {
      float wanted = this.fitScale();
      if (Math.abs(wanted - this.scale) > 0.001F) {
         this.scale = wanted;
         this.layout();
      }
   }

   private void tickSearch() {
      if (this.searchFocused && !this.searchText.isEmpty()) {
         if (System.currentTimeMillis() - this.searchTypedAt > 320L && !this.searchText.equals(this.manager.searchQuery())) {
            this.manager.search(this.searchText);
            this.manager.rememberSearch(this.searchText);
            this.page = MusicScreen.Page.SEARCH;
         }
      }
   }

   private void applySearch(String query) {
      this.searchText = query == null ? "" : query;
      this.searchFocused = false;
      this.searchTypedAt = System.currentTimeMillis();
      this.manager.rememberSearch(this.searchText);
      this.manager.search(this.searchText);
      this.page = MusicScreen.Page.SEARCH;
      this.scroll.set(0.0F);
   }

   private void drawSearchHistory(Scheme current) {
      if (this.searchFocused && this.searchText.isEmpty() && !(this.searchRectW <= 0.0F)) {
         List<String> history = this.manager.searchHistory();
         if (!history.isEmpty()) {
            int rows = Math.min(6, history.size());
            float x = this.searchRectX;
            float w = Math.max(260.0F, this.searchRectW);
            float y = this.searchRectY + 46.0F;
            float h = rows * 30.0F + 42.0F;
            this.ui.rounded(x, y, w, h, 14.0F, current.surfaceContainerHighest);
            this.ui.outline(x, y, w, h, 14.0F, 1.0F, Material.withAlpha(current.outline, 0.6F));
            float after = this.historyRows(current, x + 6.0F, y + 6.0F, w - 12.0F, 6);
            this.clearHistoryRow(current, x + 6.0F, after + 2.0F, w - 12.0F);
         }
      }
   }

   private float historyRows(Scheme current, float x, float y, float w, int limit) {
      List<String> history = this.manager.searchHistory();
      int rows = Math.min(limit, history.size());

      for (int i = 0; i < rows; i++) {
         final String query = history.get(i);
         float rowY = y + i * 30.0F;
         boolean hovered = this.inside(x, rowY, w, 28.0F);
         if (hovered) {
            this.ui.rounded(x, rowY, w, 28.0F, 10.0F, Material.withAlpha(current.onSurface, 0.06F));
         }

         this.ui.icon("\ue8b6", x + 18.0F, rowY + 14.0F, 13.0F, current.onSurfaceVariant);
         this.ui.text(MusicTypeface.BODY, this.ui.truncate(MusicTypeface.BODY, query, w - 60.0F), x + 34.0F, rowY + 14.0F, current.onSurface, 0);
         this.hits.add(new MusicScreen.Hit(x, rowY, w, 28.0F, new Runnable() {
            @Override
            public void run() {
               MusicScreen.this.applySearch(query);
            }
         }));
      }

      return y + rows * 30.0F;
   }

   private void clearHistoryRow(Scheme current, float x, float y, float w) {
      boolean hovered = this.inside(x, y, w, 26.0F);
      if (hovered) {
         this.ui.rounded(x, y, w, 26.0F, 10.0F, Material.withAlpha(current.onSurface, 0.06F));
      }

      this.ui.text(MusicTypeface.CAPTION, "清空搜索记录", x + w - 14.0F, y + 13.0F, Material.withAlpha(current.onSurfaceVariant, 0.9F), 2);
      this.hits.add(new MusicScreen.Hit(x, y, w, 26.0F, new Runnable() {
         @Override
         public void run() {
            MusicScreen.this.manager.clearSearchHistory();
         }
      }));
   }

   private void tickScheme() {
      if (!this.manager.coverTint()) {
         if (this.scheme != Theme.scheme()) {
            this.scheme = Theme.scheme();
         }
      } else {
         Song song = this.manager.current();
         int seed = 0;
         if (song != null) {
            seed = CoverCache.dominant(song.cover(300));
         }

         if (seed == 0) {
            seed = Theme.accent();
         }

         boolean dark = Theme.dark();
         if (this.scheme == null || seed != this.coverSeed || this.coverDark != dark) {
            this.coverSeed = seed;
            this.coverDark = dark;
            this.scheme = Scheme.of(seed, 0.35F, dark);
         }
      }
   }

   public void func_73863_a(int rawMouseX, int rawMouseY, float partialTicks) {
      if (ClickGuiBlur.finishClosing(this)) {
         this.closeCommitted = true;
         MusicIsland.returned();
         WatermarkModule.island().returnFromMusic(this.returnMini);
      } else {
         this.tick();
         if (this.closing && this.open.isDone()) {
            this.closeCommitted = true;
            MusicIsland.returned();
            WatermarkModule.island().returnFromMusic(this.returnMini);
            this.field_146297_k.func_147108_a(null);
         } else {
            this.updateMouse(rawMouseX, rawMouseY);
            this.hits.clear();
            this.contentHeight = 0.0F;
            this.ui.begin();

            try {
               this.drawBackdrop();
            } finally {
               this.ui.end();
            }

            HudPass.render(partialTicks);
            ClickGuiBlur.draw(this, () -> {
               this.ui.begin();

               try {
                  this.drawMorph();
               } finally {
                  this.ui.end();
               }
            });
         }
      }
   }

   private float morph() {
      if (ClickGuiBlur.enabled(this)) {
         return 1.0F;
      }

      float progress = this.open.progress();
      float eased = (this.closing ? CLOSE_CURVE : OPEN_CURVE).get(Material.clamp(progress, 0.0F, 1.0F));
      return this.closing ? 1.0F - eased : eased;
   }

   private void drawMorph() {
      float k = Material.clamp(this.morph(), 0.0F, 1.0F);
      float targetX = this.closing ? this.closingBounds[0] : this.gx * this.scale;
      float targetY = this.closing ? this.closingBounds[1] : this.gy * this.scale;
      float targetW = this.closing ? this.closingBounds[2] : 840.0F * this.scale;
      float targetH = this.closing ? this.closingBounds[3] : 520.0F * this.scale;
      this.shellX = this.islandBounds[0] + (targetX - this.islandBounds[0]) * k;
      this.shellY = this.islandBounds[1] + (targetY - this.islandBounds[1]) * k;
      this.shellW = this.islandBounds[2] + (targetW - this.islandBounds[2]) * k;
      this.shellH = this.islandBounds[3] + (targetH - this.islandBounds[3]) * k;
      float smallRadius = this.endpointMini ? 24.0F * this.islandBounds[2] / MusicIsland.miniWidth() : this.islandBounds[3] / 2.0F;
      float radius = smallRadius + (28.0F * this.scale - smallRadius) * k;
      Scheme current = this.scheme();
      int color = Material.mix(Theme.scheme().surfaceContainerHigh, current.surfaceContainer, k);
      this.ui.shadow(this.shellX, this.shellY, this.shellW, this.shellH, radius, Math.round(3.0F + k));
      this.ui.rounded(this.shellX, this.shellY, this.shellW, this.shellH, radius, color);
      if (Theme.frost() && Blur.ready()) {
         this.ui.frost(this.shellX, this.shellY, this.shellW, this.shellH, radius, color, 0.58F + 0.35F * k);
      }

      this.drawMorphArtwork(k);
      this.drawMorphWindow(k, radius);
   }

   private void drawMorphArtwork(float k) {
      float alpha = 1.0F - Material.clamp(k * 3.0F, 0.0F, 1.0F);
      if (!(alpha <= 0.003F)) {
         this.ui.scissorPush(this.shellX - 1.5F, this.shellY - 1.5F, Math.max(0.0F, this.shellW + 3.0F), Math.max(0.0F, this.shellH + 3.0F));
         if (this.endpointMini && MusicIsland.hasTrack()) {
            this.drawMorphArtworkBox(MusicIsland.miniWidth(), MusicIsland.miniHeight(), alpha, false);
         } else {
            Island island = WatermarkModule.island();
            this.drawMorphArtworkBox(island.designWidth(), island.designHeight(), alpha, true);
         }

         this.ui.scissorPop();
      }
   }

   private void drawMorphArtworkBox(float designWidth, float designHeight, float alpha, boolean islandRow) {
      if (!(designWidth < 1.0F) && !(designHeight < 1.0F)) {
         float endpoint = Math.min(this.islandBounds[2] / designWidth, this.islandBounds[3] / designHeight);
         float fit = Math.min(this.shellW / designWidth, this.shellH / designHeight);
         float factor = Math.min(endpoint, fit);
         this.ui.push();
         this.ui.translate(this.shellX + (this.shellW - designWidth * factor) / 2.0F, this.shellY + (this.shellH - designHeight * factor) / 2.0F);
         this.ui.scale(factor, 0.0F, 0.0F);
         this.ui.alphaPush(alpha);
         if (islandRow) {
            WatermarkModule.island().snapshot(this.ui, Theme.scheme(), WatermarkModule.instance == null || WatermarkModule.instance.logo());
         } else {
            MusicIsland.draw(this.ui, Theme.scheme(), designWidth, designHeight, 1.0F);
         }

         this.ui.alphaPop();
         this.ui.pop();
      }
   }

   private void drawMorphWindow(float k, float radius) {
      float alpha = Material.clamp((k - 0.15F) / 0.65F, 0.0F, 1.0F);
      if (!(alpha <= 0.003F)) {
         float inset = radius * (1.0F - k) * 0.3F + 1.0F;
         this.drawScale = this.scale;
         this.drawX = this.gx * this.scale;
         this.drawY = this.gy * this.scale;
         this.ui.scissorPush(this.shellX + inset, this.shellY + inset, Math.max(0.0F, this.shellW - inset * 2.0F), Math.max(0.0F, this.shellH - inset * 2.0F));
         this.ui.push();
         this.ui.translate(this.shellX, this.shellY + (1.0F - k) * -8.0F);
         this.ui.scale(this.drawScale, 0.0F, 0.0F);
         this.ui.alphaPush(alpha);
         this.drawWindow();
         this.ui.alphaPop();
         this.ui.pop();
         this.ui.scissorPop();
      }
   }

   public boolean deferClose() {
      if (this.closeCommitted) {
         return false;
      }

      if (!this.closing) {
         this.closingBounds = this.shellW > 0.0F ? new float[]{this.shellX, this.shellY, this.shellW, this.shellH} : (float[])this.islandBounds.clone();
         this.closing = true;
         this.returnMini = !WatermarkModule.countdownVisible() && MusicIsland.hasTrack();
         this.endpointMini = this.returnMini;
         Island island = WatermarkModule.island();
         island.returnFromMusic(this.returnMini);
         this.islandBounds = island.measure();
         this.open.to(0.0F, 280.0F, Ease.LINEAR);
         this.scrim.to(0.0F, 220.0F, Ease.DECELERATE);
         this.draggingProgress = this.draggingVolume = false;
         this.draggingSlider = null;
      }

      return true;
   }

   private boolean interactive() {
      return ClickGuiBlur.enabled(this) ? ClickGuiBlur.interactive(this) : !this.closing && this.open.isDone();
   }

   private void drawBackdrop() {
      Scheme current = this.scheme();
      if (this.field_146297_k.field_71441_e != null && this.field_146297_k.field_71439_g != null) {
         if (Theme.frost()) {
            Blur.prepare();
         }

         this.ui.rect(0.0F, 0.0F, this.field_146294_l, this.field_146295_m, Theme.scrim(this.scrim.value()));
      } else {
         this.ui.rect(0.0F, 0.0F, this.field_146294_l, this.field_146295_m, current.surface);
         this.ui.gradient(0.0F, 0.0F, this.field_146294_l, this.field_146295_m, current.surfaceContainerLow, current.surface);
      }
   }

   private void drawWindow() {
      Scheme current = this.scheme();
      this.ui.scissorPush(1.0F, 1.0F, 838.0F, 518.0F);
      this.drawRail(current);
      this.drawHeader(current);
      if (this.lyricOpen) {
         this.lyricPanel.draw(this.ui, current, 70.0F, 56.0F, 750.0F, 380.0F);
      } else if (this.playlistOpen) {
         this.drawPlaylist(current);
      } else {
         this.drawContent(current);
      }

      this.drawMiniBar(current);
      this.drawSearchHistory(current);
      if (this.qrOpen) {
         this.drawQrOverlay(current);
      }

      this.ui.scissorPop();
   }

   private void drawRail(Scheme current) {
      MusicScreen.Page[] pages = new MusicScreen.Page[]{MusicScreen.Page.HOME, MusicScreen.Page.SEARCH, MusicScreen.Page.MINE, MusicScreen.Page.SETTINGS};
      String[] icons = new String[]{"\ue88a", "\ue8b6", "\ue7fd", "\ue8b8"};
      String[] labels = new String[]{"推荐", "搜索", "我的", "设置"};
      float cx = 29.0F;

      for (int i = 0; i < pages.length; i++) {
         final MusicScreen.Page target = pages[i];
         boolean selected = this.page == target && !this.playlistOpen && !this.lyricOpen;
         float top = 18.0F + i * 56.0F;
         float iconY = top + 16.0F;
         boolean hovered = this.mouseX >= 8.0F && this.mouseX < 50.0F && this.mouseY >= top && this.mouseY < top + 56.0F;
         if (selected) {
            this.ui.rounded(cx - 19.0F, iconY - 14.0F, 38.0F, 28.0F, 14.0F, Material.withAlpha(current.secondaryContainer, 0.95F));
         } else if (hovered) {
            this.ui.rounded(cx - 19.0F, iconY - 14.0F, 38.0F, 28.0F, 14.0F, Material.withAlpha(current.onSurface, 0.08F));
         }

         int iconColor = selected ? current.onSecondaryContainer : current.onSurfaceVariant;
         this.ui.icon(icons[i], cx, iconY, 19.0F, iconColor);
         this.ui.text(MusicTypeface.MICRO, labels[i], cx, top + 40.0F, selected ? current.onSurface : Material.withAlpha(current.onSurfaceVariant, 0.85F), 1);
         this.hits.add(new MusicScreen.Hit(8.0F, top, 42.0F, 56.0F, new Runnable() {
            @Override
            public void run() {
               MusicScreen.this.page = target;
               MusicScreen.this.playlistOpen = false;
               MusicScreen.this.lyricOpen = false;
               MusicScreen.this.qrOpen = false;
               MusicScreen.this.scroll.set(0.0F);
            }
         }));
      }

      this.ui.icon("\ue5cf", cx, 482.0F, 22.0F, current.onSurfaceVariant);
      this.ui.text(MusicTypeface.MICRO, "收起", cx, 503.0F, current.onSurfaceVariant, 1);
      this.hits.add(new MusicScreen.Hit(8.0F, 462.0F, 42.0F, 48.0F, () -> this.field_146297_k.func_147108_a(null)));
   }

   private void drawHeader(Scheme current) {
      String title = this.playlistOpen
         ? this.manager.playlistTitle()
         : (
            this.lyricOpen
               ? "歌词"
               : (
                  this.page == MusicScreen.Page.HOME
                     ? "推荐"
                     : (this.page == MusicScreen.Page.SEARCH ? "搜索" : (this.page == MusicScreen.Page.MINE ? "我的" : "设置"))
               )
         );
      boolean showSearch = !this.playlistOpen && !this.lyricOpen;
      float titleWidth = showSearch ? 96.0F : 300.0F;
      this.ui.text(DISPLAY, this.ui.truncate(DISPLAY, title, titleWidth), 86.0F, 28.0F, current.onSurface, 0);
      float avatarSize = 40.0F;
      float avatarX = 816.0F - avatarSize;
      float searchX = 198.0F;
      float searchW = Math.min(400.0F, avatarX - 24.0F - searchX);
      float searchY = 8.0F;
      this.searchRectX = searchX;
      this.searchRectY = searchY;
      this.searchRectW = showSearch ? searchW : 0.0F;
      this.searchRectH = 40.0F;
      boolean focused = this.searchFocused;
      if (showSearch) {
         this.ui.rounded(searchX, searchY, searchW, 40.0F, 20.0F, focused ? current.surfaceContainerHighest : current.surfaceContainerHigh);
         if (focused) {
            this.ui.outline(searchX, searchY, searchW, 40.0F, 20.0F, 2.0F, Material.withAlpha(current.primary, 0.9F));
         }

         this.ui.icon("\ue8b6", searchX + 20.0F, searchY + 20.0F, 17.0F, current.onSurfaceVariant);
         String displayed = this.searchText.isEmpty() ? "搜索歌曲、歌手" : this.searchText;
         int textColor = this.searchText.isEmpty() ? Material.withAlpha(current.onSurfaceVariant, 0.75F) : current.onSurface;
         float textSpace = this.searchText.isEmpty() ? 52.0F : 84.0F;
         this.ui.text(SEARCH, this.ui.truncate(SEARCH, displayed, searchW - textSpace), searchX + 38.0F, searchY + 20.0F, textColor, 0);
         if (focused) {
            ImeOverlay.anchor(searchX + 38.0F + Math.min(SEARCH.width(this.searchText), searchW - 48.0F), searchY, 40.0F);
         }

         if (focused && System.currentTimeMillis() / 530L % 2L == 0L) {
            float caretX = searchX + 38.0F + SEARCH.width(this.searchText) + 1.0F;
            this.ui.rect(caretX, searchY + 12.0F, 1.6F, 16.0F, current.primary);
         }

         this.hits.add(new MusicScreen.Hit(searchX, searchY, searchW, 40.0F, new Runnable() {
            @Override
            public void run() {
               MusicScreen.this.searchFocused = true;
               MusicScreen.this.caretAt = System.currentTimeMillis();
            }
         }));
         if (!this.searchText.isEmpty()) {
            float clearX = searchX + searchW - 30.0F;
            float clearY = searchY + 10.0F;
            boolean clearHovered = this.inside(clearX, clearY, 22.0F, 22.0F);
            if (clearHovered) {
               this.ui.rounded(clearX - 1.0F, clearY - 1.0F, 24.0F, 24.0F, 12.0F, Material.withAlpha(current.onSurface, 0.1F));
            }

            this.ui.icon("\ue5cd", clearX + 10.0F, clearY + 10.0F, 14.0F, current.onSurfaceVariant);
            this.hits.add(new MusicScreen.Hit(clearX, clearY, 22.0F, 22.0F, new Runnable() {
               @Override
               public void run() {
                  MusicScreen.this.searchText = "";
                  MusicScreen.this.searchFocused = true;
                  MusicScreen.this.caretAt = System.currentTimeMillis();
               }
            }));
         }
      }

      Profile profile = this.manager.profile();
      this.ui.rounded(avatarX, searchY, avatarSize, avatarSize, avatarSize / 2.0F, Material.withAlpha(current.surfaceContainerHighest, 1.0F));
      if (profile != null) {
         ResourceLocation avatar = CoverCache.get(profile.avatar(80));
         if (avatar != null) {
            this.ui.imageRounded(avatar, avatarX, searchY, avatarSize, avatarSize, avatarSize / 2.0F, -1);
         } else {
            this.ui.icon("\ue7fd", avatarX + avatarSize / 2.0F, searchY + avatarSize / 2.0F, 20.0F, current.onSurfaceVariant);
         }
      } else {
         this.ui.icon("\ue7fd", avatarX + avatarSize / 2.0F, searchY + avatarSize / 2.0F, 20.0F, current.onSurfaceVariant);
      }

      this.hits.add(new MusicScreen.Hit(avatarX, searchY, avatarSize, avatarSize, new Runnable() {
         @Override
         public void run() {
            MusicScreen.this.page = MusicScreen.Page.MINE;
            MusicScreen.this.playlistOpen = false;
            MusicScreen.this.lyricOpen = false;
            MusicScreen.this.qrOpen = MusicScreen.this.manager.profile() == null;
            MusicScreen.this.scroll.set(0.0F);
         }
      }));
   }

   private void drawContent(Scheme current) {
      this.ui.scissorPush(70.0F, 56.0F, 750.0F, 380.0F);
      float y = 56.0F - this.scroll.value();
      switch (this.page) {
         case HOME:
            y = this.drawHome(current, y);
            break;
         case SEARCH:
            y = this.drawSearchPage(current, y);
            break;
         case MINE:
            y = this.drawMine(current, y);
            break;
         default:
            y = this.drawSettings(current, y);
      }

      this.contentHeight = y - (56.0F - this.scroll.value()) + 12.0F;
      this.contentScrollable = this.contentHeight > 380.0F;
      this.ui.scissorPop();
   }

   private float drawHome(Scheme current, float y) {
      this.ui.text(DISPLAY, this.greeting(), 78.0F, y + 18.0F, current.onSurface, 0);
      y += 44.0F;
      y = this.section(current, "推荐歌单", y);
      this.homeLayoutChip(current, y);
      this.homeCoverY = -1000.0F;
      List<Playlist> home = this.manager.home();
      if (home.isEmpty()) {
         this.ui.text(MusicTypeface.BODY, this.manager.homeLoading() ? "正在加载…" : "暂无推荐（登录后可看到每日推荐）", 78.0F, y + 12.0F, current.onSurfaceVariant, 0);
         y += 40.0F;
      } else if (this.manager.coverFlow()) {
         y = this.drawHomeCarousel(current, home, y);
      } else {
         y = this.grid(current, home, y, 5, true);
      }

      y += 8.0F;
      List<Playlist> mine = this.manager.myPlaylists();
      if (!mine.isEmpty()) {
         y = this.section(current, "我的歌单", y);
         y = this.grid(current, mine, y, 5, true);
      }

      return y;
   }

   private void homeLayoutChip(Scheme current, float y) {
      float w = 92.0F;
      float h = 24.0F;
      float x = 820.0F - w - 8.0F;
      float cy = y - 30.0F;
      boolean hovered = this.inside(x, cy, w, h);
      this.ui.rounded(x, cy, w, h, 12.0F, Material.withAlpha(current.surfaceContainerHighest, hovered ? 0.95F : 0.72F));
      this.ui.text(MusicTypeface.LABEL_TIGHT, this.manager.coverFlow() ? "封面流" : "普通样式", x + w / 2.0F, cy + h / 2.0F, current.onSurfaceVariant, 1);
      this.hits.add(new MusicScreen.Hit(x, cy, w, h, new Runnable() {
         @Override
         public void run() {
            MusicScreen.this.manager.toggleCoverFlow();
            MusicScreen.this.homeCoverPosition = 0.0F;
            MusicScreen.this.homeCoverTarget = 0.0F;
            MusicScreen.this.scroll.set(0.0F);
         }
      }));
   }

   private float drawHomeCarousel(Scheme current, List<Playlist> playlists, float y) {
      float stageY = y + 4.0F;
      float stageH = 258.0F;
      float centerX = 445.0F;
      float centerY = stageY + 112.0F;
      this.homeCoverY = stageY;
      int maxIndex = Math.max(0, playlists.size() - 1);
      this.homeCoverTarget = Material.clamp(this.homeCoverTarget, 0.0F, maxIndex);
      float ease = Math.min(1.0F, Math.max(0.08F, this.delta / 90.0F));
      this.homeCoverPosition = this.homeCoverPosition + (this.homeCoverTarget - this.homeCoverPosition) * ease;
      if (Math.abs(this.homeCoverTarget - this.homeCoverPosition) < 0.002F) {
         this.homeCoverPosition = this.homeCoverTarget;
      }

      return this.drawPerspectiveCarousel(current, playlists, y, stageY, 258.0F, 445.0F, centerY, maxIndex);
   }

   private float drawPerspectiveCarousel(
      Scheme current, List<Playlist> playlists, float y, float stageY, float stageH, float centerX, float centerY, int maxIndex
   ) {
      this.ui.rounded(78.0F, stageY, 734.0F, stageH, 22.0F, Material.withAlpha(current.surfaceContainer, 0.62F));
      final int count = playlists.size();
      List<Integer> order = new ArrayList<>();
      int first = Math.max(0, (int)Math.floor(this.homeCoverPosition) - 8);
      int last = Math.min(count - 1, (int)Math.ceil(this.homeCoverPosition) + 8);

      for (int i = first; i <= last; i++) {
         order.add(i);
      }

      Collections.sort(order, new Comparator<Integer>() {
         public int compare(Integer a, Integer b) {
            return Float.compare(MusicScreen.this.depthFor(a, count), MusicScreen.this.depthFor(b, count));
         }
      });

      for (Integer value : order) {
         int i = value;
         float[] pose = this.poseFor(i, count);
         float x = pose[0];
         float yy = pose[1];
         float z = pose[2];
         float yaw = pose[3];
         float pitch = pose[4];
         float size = pose[5];
         float focus = Math.max(0.0F, 1.0F - Math.abs(i - this.homeCoverPosition));
         this.drawPerspectiveAlbum(
            current,
            playlists.get(i),
            centerX,
            centerY,
            x,
            yy,
            z,
            yaw,
            pitch,
            size * (1.0F + focus * 0.06F),
            Math.max(0.3F, 1.0F - Math.abs(i - this.homeCoverPosition) * 0.07F)
         );
         float[] bounds = this.projectedBounds(centerX, centerY, x, yy, z, yaw, pitch, size);
         final int itemIndex = i;
         this.hits.add(new MusicScreen.Hit(bounds[0] - 8.0F, bounds[1] - 8.0F, bounds[2] - bounds[0] + 16.0F, bounds[3] - bounds[1] + 16.0F, new Runnable() {
            @Override
            public void run() {
               if (Math.abs(itemIndex - MusicScreen.this.homeCoverPosition) > 0.48F) {
                  MusicScreen.this.homeCoverTarget = itemIndex;
               } else {
                  Playlist selected = playlists.get(itemIndex);
                  MusicScreen.this.manager.openPlaylist(selected.id, selected.name);
                  MusicScreen.this.playlistOpen = true;
                  MusicScreen.this.lyricOpen = false;
                  MusicScreen.this.scroll.set(0.0F);
               }
            }
         }));
      }

      int selected = Material.clamp(Math.round(this.homeCoverPosition), 0, maxIndex);
      Playlist focus = playlists.get(selected);
      this.ui.text(MusicTypeface.HEADLINE, this.ui.truncate(MusicTypeface.HEADLINE, focus.name, 650.0F), centerX, stageY + 216.0F, current.onSurface, 1);
      this.ui.text(MusicTypeface.CAPTION, focus.trackCount + " 首歌   ·   滚轮或拖动切换", centerX, stageY + 239.0F, current.onSurfaceVariant, 1);
      return y + stageH + 6.0F;
   }

   private float depthFor(int index, int count) {
      return -6.0F - (index / 2 - this.homeCoverPosition / 2.0F) * 3.15F;
   }

   private float[] poseFor(int i, int count) {
      float d = i - this.homeCoverPosition;
      float x = i % 2 == 0 ? -3.0F : 3.0F;
      float y = 0.0F;
      float z = -6.0F - (i / 2 - this.homeCoverPosition / 2.0F) * 3.15F;
      float yaw = i % 2 == 0 ? 0.95F : -0.95F;
      float pitch = 0.0F;
      float size = 0.92F;
      float focus = Math.max(0.0F, 1.0F - Math.abs(d));
      x *= 1.0F - focus * 0.2F;
      y *= 1.0F - focus * 0.15F;
      z += focus * 0.7F;
      return new float[]{x, y, z, yaw, pitch, size};
   }

   private void drawPerspectiveAlbum(
      Scheme scheme, Playlist playlist, float cx, float cy, float x, float y, float z, float yaw, float pitch, float size, float alpha
   ) {
      float[] p = this.projectedCorners(cx, cy, x, y, z, yaw, pitch, size);
      ResourceLocation cover = CoverCache.get(playlist.cover(320));
      if (cover != null) {
         this.ui.albumQuad(cover, p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], alpha);
      } else {
         this.ui.rounded((p[0] + p[2] + p[4] + p[6]) / 4.0F - 36.0F, (p[1] + p[3] + p[5] + p[7]) / 4.0F - 36.0F, 72.0F, 72.0F, 12.0F, scheme.primaryContainer);
      }
   }

   private float[] projectedCorners(float cx, float cy, float x, float y, float z, float yaw, float pitch, float size) {
      float[] out = new float[8];
      float focal = 225.0F;
      float cosY = (float)Math.cos(yaw);
      float sinY = (float)Math.sin(yaw);
      float cosP = (float)Math.cos(pitch);
      float sinP = (float)Math.sin(pitch);
      float[][] q = new float[][]{{-size, size}, {-size, -size}, {size, -size}, {size, size}};

      for (int i = 0; i < 4; i++) {
         float lx = q[i][0];
         float ly = q[i][1];
         float rx = lx * cosY;
         float rz = -lx * sinY;
         float ry = ly * cosP - rz * sinP;
         float zz = ly * sinP + rz * cosP + z;
         float k = focal / Math.max(0.5F, -zz);
         out[i * 2] = cx + (x + rx) * k;
         out[i * 2 + 1] = cy - (y + ry) * k;
      }

      return out;
   }

   private float[] projectedBounds(float cx, float cy, float x, float y, float z, float yaw, float pitch, float size) {
      float[] p = this.projectedCorners(cx, cy, x, y, z, yaw, pitch, size);
      float minX = p[0];
      float maxX = p[0];
      float minY = p[1];
      float maxY = p[1];

      for (int i = 1; i < 4; i++) {
         minX = Math.min(minX, p[i * 2]);
         maxX = Math.max(maxX, p[i * 2]);
         minY = Math.min(minY, p[i * 2 + 1]);
         maxY = Math.max(maxY, p[i * 2 + 1]);
      }

      return new float[]{minX, minY, maxX, maxY};
   }

   private boolean overHomeCovers() {
      return this.manager.coverFlow()
         && this.page == MusicScreen.Page.HOME
         && !this.playlistOpen
         && !this.manager.home().isEmpty()
         && this.mouseX >= 78.0F
         && this.mouseX <= 812.0F
         && this.mouseY >= this.homeCoverY
         && this.mouseY <= this.homeCoverY + 258.0F;
   }

   private String greeting() {
      int hour = Calendar.getInstance().get(11);
      if (hour < 5) {
         return "夜深了";
      } else if (hour < 11) {
         return "早上好";
      } else if (hour < 14) {
         return "中午好";
      } else {
         return hour < 18 ? "下午好" : "晚上好";
      }
   }

   private float section(Scheme current, String title, float y) {
      this.ui.text(MusicTypeface.HEADLINE, title, 78.0F, y + 14.0F, current.onSurface, 0);
      return y + 32.0F;
   }

   private float grid(Scheme current, List<Playlist> playlists, float y, int columns, boolean withTitle) {
      float gap = 10.0F;
      float available = 734.0F;
      float cardW = (available - gap * (columns - 1)) / columns;
      float cardH = cardW + (withTitle ? 38.0F : 0.0F);
      int rows = (playlists.size() + columns - 1) / columns;

      for (int i = 0; i < playlists.size(); i++) {
         Playlist playlist = playlists.get(i);
         int column = i % columns;
         int row = i / columns;
         float x = 78.0F + column * (cardW + gap);
         float cy = y + row * (cardH + gap);
         boolean hovered = this.inside(x, cy, cardW, cardH);
         if (hovered) {
            this.ui.rounded(x - 2.0F, cy - 2.0F, cardW + 4.0F, cardH + 4.0F, 18.0F, Material.withAlpha(current.onSurface, 0.06F));
         }

         this.ui.rounded(x, cy, cardW, cardH, 16.0F, current.surfaceContainerHigh);
         ResourceLocation cover = CoverCache.get(playlist.cover(220));
         if (cover != null) {
            this.ui.imageRounded(cover, x + 5.0F, cy + 5.0F, cardW - 10.0F, cardW - 10.0F, 12.0F, -1);
         } else {
            this.ui.rounded(x + 5.0F, cy + 5.0F, cardW - 10.0F, cardW - 10.0F, 12.0F, Material.withAlpha(current.primaryContainer, 0.55F));
            this.ui.icon("\ue405", x + cardW / 2.0F, cy + cardW / 2.0F, 22.0F, Material.withAlpha(current.onPrimaryContainer, 0.8F));
         }

         this.ui.text(CARD_TITLE, this.ui.truncate(CARD_TITLE, playlist.name, cardW - 16.0F), x + 8.0F, cy + cardW + 2.0F, current.onSurface, 0);
         this.ui.text(MusicTypeface.CAPTION, playlist.trackCount + " 首", x + 8.0F, cy + cardW + 20.0F, Material.withAlpha(current.onSurfaceVariant, 0.9F), 0);
         final long id = playlist.id;
         final String name = playlist.name;
         this.hits.add(new MusicScreen.Hit(x, cy, cardW, cardH, new Runnable() {
            @Override
            public void run() {
               MusicScreen.this.manager.openPlaylist(id, name);
               MusicScreen.this.playlistOpen = true;
               MusicScreen.this.lyricOpen = false;
               MusicScreen.this.scroll.set(0.0F);
            }
         }));
      }

      return y + rows * (cardH + gap);
   }

   private float drawSearchPage(Scheme current, float y) {
      String query = this.manager.searchQuery();
      if (query.isEmpty()) {
         List<String> history = this.manager.searchHistory();
         if (history.isEmpty()) {
            this.ui.text(MusicTypeface.BODY, "输入关键字搜索网易云音乐", 78.0F, y + 16.0F, current.onSurfaceVariant, 0);
            return y + 40.0F;
         } else {
            y = this.section(current, "最近搜索", y);
            float after = this.historyRows(current, 78.0F, y, 734.0F, 6);
            this.clearHistoryRow(current, 78.0F, after + 2.0F, 734.0F);
            return after + 34.0F;
         }
      } else {
         List<Song> results = this.manager.searchResults();
         if (this.manager.searching() && results.isEmpty()) {
            this.ui.text(MusicTypeface.BODY, "正在搜索…", 78.0F, y + 16.0F, current.onSurfaceVariant, 0);
            return y + 40.0F;
         } else if (results.isEmpty()) {
            String message = this.manager.searchError() != null ? this.manager.searchError() : "没有找到结果";
            this.ui.text(MusicTypeface.BODY, message, 78.0F, y + 16.0F, current.onSurfaceVariant, 0);
            return y + 40.0F;
         } else {
            this.ui
               .text(MusicTypeface.LABEL, "找到 " + results.size() + " 首  ·  " + query, 78.0F, y + 12.0F, Material.withAlpha(current.onSurfaceVariant, 0.9F), 0);
            y += 28.0F;
            return this.songList(current, results, y, null);
         }
      }
   }

   private float drawMine(Scheme current, float y) {
      Profile profile = this.manager.profile();
      if (profile == null) {
         float cardH = 132.0F;
         this.ui.rounded(78.0F, y, 734.0F, cardH, 20.0F, current.surfaceContainerHigh);
         this.ui.text(MusicTypeface.HEADLINE_LARGE, "登录网易云音乐", 98.0F, y + 34.0F, current.onSurface, 0);
         this.ui.text(MusicTypeface.BODY, "扫码登录后可同步歌单、查看每日推荐", 98.0F, y + 62.0F, current.onSurfaceVariant, 0);
         this.button(current, "扫码登录", 98.0F, y + 86.0F, 132.0F, 36.0F, true, new Runnable() {
            @Override
            public void run() {
               MusicScreen.this.qrOpen = true;
               MusicScreen.this.manager.startQrLogin();
            }
         });
         y += cardH + 12.0F;
         if (!this.manager.myPlaylists().isEmpty()) {
            y = this.section(current, "我的歌单", y);
            y = this.grid(current, this.manager.myPlaylists(), y, 5, true);
         }

         return y;
      } else {
         this.ui.rounded(78.0F, y, 734.0F, 96.0F, 20.0F, current.surfaceContainerHigh);
         ResourceLocation avatar = CoverCache.get(profile.avatar(160));
         if (avatar != null) {
            this.ui.imageRounded(avatar, 94.0F, y + 20.0F, 56.0F, 56.0F, 28.0F, -1);
         } else {
            this.ui.circle(122.0F, y + 48.0F, 28.0F, Material.withAlpha(current.primaryContainer, 0.8F));
            this.ui.icon("\ue7fd", 122.0F, y + 48.0F, 22.0F, current.onPrimaryContainer);
         }

         this.ui
            .text(
               MusicTypeface.HEADLINE_LARGE, this.ui.truncate(MusicTypeface.HEADLINE_LARGE, profile.nickname, 320.0F), 166.0F, y + 38.0F, current.onSurface, 0
            );
         this.ui
            .text(
               MusicTypeface.BODY,
               profile.vipType > 0 ? "VIP 会员" : "普通用户",
               166.0F,
               y + 62.0F,
               profile.vipType > 0 ? Material.withAlpha(-670398, 1.0F) : current.onSurfaceVariant,
               0
            );
         this.button(current, "退出登录", 690.0F, y + 30.0F, 106.0F, 36.0F, false, new Runnable() {
            @Override
            public void run() {
               MusicScreen.this.manager.logout();
            }
         });
         y += 108.0F;
         y = this.section(current, "我的歌单", y);
         List<Playlist> mine = this.manager.myPlaylists();
         if (mine.isEmpty()) {
            this.ui.text(MusicTypeface.BODY, this.manager.myPlaylistsLoading() ? "正在加载…" : "暂无歌单", 78.0F, y + 12.0F, current.onSurfaceVariant, 0);
            return y + 40.0F;
         } else {
            return this.grid(current, mine, y, 5, true);
         }
      }
   }

   private float drawSettings(Scheme current, float y) {
      MusicManager m = this.manager;
      y = this.settingRowHeader(current, "播放", y);
      y = this.sliderRow(current, "音量", Math.round(m.volume() * 100.0F) + "%", y, m.volume(), 0.0F, 1.0F, new MusicScreen.FloatSetter() {
         @Override
         public void set(float value) {
            MusicScreen.this.manager.setVolume(value);
         }
      });
      y = this.chipRow(
         current,
         "音质",
         new String[]{"标准", "较高", "极高", "无损"},
         new String[]{"standard", "higher", "exhigh", "lossless"},
         new String[]{m.streamLevel()},
         1,
         y,
         new MusicScreen.StringSetter() {
            @Override
            public void set(String value) {
               MusicScreen.this.manager.setStreamLevel(value);
            }
         }
      );
      y = this.settingRowHeader(current, "外观", y);
      y = this.switchRow(current, "封面取色", "整个界面按专辑封面重新配色", y, m.coverTint(), new MusicScreen.BooleanSetter() {
         @Override
         public void set(boolean value) {
            MusicScreen.this.manager.setCoverTint(value);
         }
      });
      y = this.sliderRow(
         current, "歌词字号", String.format("%.0f%%", m.lyricScale() * 100.0F), y, (m.lyricScale() - 0.8F) / 0.6F, 0.0F, 1.0F, new MusicScreen.FloatSetter() {
            @Override
            public void set(float value) {
               MusicScreen.this.manager.setLyricScale(0.8F + value * 0.6F);
            }
         }
      );
      y = this.switchRow(current, "歌词动效", "逐字扫光、行滚动与呼吸放大", y, m.lyricAnimation(), new MusicScreen.BooleanSetter() {
         @Override
         public void set(boolean value) {
            MusicScreen.this.manager.setLyricAnimation(value);
         }
      });
      MusicLyricsModule lyricsHud = MusicLyricsModule.instance;
      if (lyricsHud != null) {
         y = this.switchRow(current, "HUD 歌词", "在游戏画面上显示同步歌词。", y, lyricsHud.isEnabled(), value -> {
            if (value) {
               lyricsHud.enable();
            } else {
               lyricsHud.disable();
            }

            Profiles.markModified();
         });
      }

      LyricCardModule lyricCard = LyricCardModule.instance;
      if (lyricCard != null) {
         y = this.switchRow(current, "歌词卡片", "在屏幕顶部显示封面和全屏播放器的动态歌词。", y, lyricCard.isEnabled(), value -> {
            if (value) {
               lyricCard.enable();
            } else {
               lyricCard.disable();
            }

            Profiles.markModified();
         });
      }

      if (WatermarkModule.musicDisplay != null) {
         y = this.switchRow(
            current, "灵动岛歌词", "在灵动岛上显示当前歌词。", y, WatermarkModule.musicShowsLyric(), value -> WatermarkModule.musicDisplay.setValue(value ? 1.0 : 0.0)
         );
      }

      y = this.settingRowHeader(current, "3D 歌词", y);
      final MusicManager.Lyrics3DSettings l3 = m.lyrics3d;
      y = this.switchRow(current, "3D 歌词", "把当前歌词漂在世界里（歌词来自内置播放器）", y, l3.enabled, new MusicScreen.BooleanSetter() {
         @Override
         public void set(boolean value) {
            l3.enabled = value;
            MusicScreen.this.manager.saveSettings();
         }
      });
      if (l3.enabled) {
         y = this.sliderRow(current, "字号", Math.round(l3.scale * 100.0F) + "%", y, (l3.scale - 0.5F) / 1.5F, 0.0F, 1.0F, new MusicScreen.FloatSetter() {
            @Override
            public void set(float value) {
               l3.scale = 0.5F + value * 1.5F;
               MusicScreen.this.manager.saveSettings();
            }
         });
         y = this.sliderRow(current, "距离", Math.round(l3.distance) + " 格", y, (l3.distance - 3.0F) / 37.0F, 0.0F, 1.0F, new MusicScreen.FloatSetter() {
            @Override
            public void set(float value) {
               l3.distance = 3.0F + value * 37.0F;
               MusicScreen.this.manager.saveSettings();
            }
         });
         y = this.sliderRow(current, "左右位置", String.format("%.1f", l3.offsetX), y, (l3.offsetX + 8.0F) / 16.0F, 0.0F, 1.0F, new MusicScreen.FloatSetter() {
            @Override
            public void set(float value) {
               l3.offsetX = -8.0F + value * 16.0F;
               MusicScreen.this.manager.saveSettings();
            }
         });
         y = this.sliderRow(current, "上下位置", String.format("%.1f", l3.offsetY), y, (l3.offsetY + 6.0F) / 12.0F, 0.0F, 1.0F, new MusicScreen.FloatSetter() {
            @Override
            public void set(float value) {
               l3.offsetY = -6.0F + value * 12.0F;
               MusicScreen.this.manager.saveSettings();
            }
         });
         y = this.sliderRow(current, "散布角度", Math.round(l3.spread) + "°", y, l3.spread / 60.0F, 0.0F, 1.0F, new MusicScreen.FloatSetter() {
            @Override
            public void set(float value) {
               l3.spread = value * 60.0F;
               MusicScreen.this.manager.saveSettings();
            }
         });
         y = this.switchRow(current, "发光", "暗处更醒目", y, l3.glow, new MusicScreen.BooleanSetter() {
            @Override
            public void set(boolean value) {
               l3.glow = value;
               MusicScreen.this.manager.saveSettings();
            }
         });
         y = this.switchRow(current, "手绘抖动", "逐字低频抖动", y, l3.wiggle, new MusicScreen.BooleanSetter() {
            @Override
            public void set(boolean value) {
               l3.wiggle = value;
               MusicScreen.this.manager.saveSettings();
            }
         });
         y = this.switchRow(current, "逐字弹出", "唱到哪个字就弹出哪个字", y, l3.wordPop, new MusicScreen.BooleanSetter() {
            @Override
            public void set(boolean value) {
               l3.wordPop = value;
               MusicScreen.this.manager.saveSettings();
            }
         });
         y = this.switchRow(current, "彩虹色", "唱过的字按彩虹渐变", y, l3.rainbow, new MusicScreen.BooleanSetter() {
            @Override
            public void set(boolean value) {
               l3.rainbow = value;
               MusicScreen.this.manager.saveSettings();
            }
         });
         y = this.switchRow(current, "中文翻译", "关闭后只显示原语言歌词", y, l3.translation, new MusicScreen.BooleanSetter() {
            @Override
            public void set(boolean value) {
               l3.translation = value;
               MusicScreen.this.manager.saveSettings();
            }
         });
         y = this.switchRow(current, "跟随视角", "关闭后固定在原处，出视野时自动拉回", y, l3.followView, new MusicScreen.BooleanSetter() {
            @Override
            public void set(boolean value) {
               l3.followView = value;
               MusicScreen.this.manager.saveSettings();
            }
         });
      }

      y = this.settingRowHeader(current, "缓存", y);
      y = this.switchRow(current, "自动清理缓存", "超过上限时清理，正在播放的那首不动", y, m.autoCleanCache(), new MusicScreen.BooleanSetter() {
         @Override
         public void set(boolean value) {
            MusicScreen.this.manager.setAutoCleanCache(value);
         }
      });
      y = this.sliderRow(
         current,
         "缓存上限",
         m.cacheLimitMb() + " MB",
         y,
         Math.max(0.0F, Math.min(1.0F, (m.cacheLimitMb() - 128.0F) / 3968.0F)),
         0.0F,
         1.0F,
         new MusicScreen.FloatSetter() {
            @Override
            public void set(float value) {
               int mb = Math.round((128.0F + value * 3968.0F) / 32.0F) * 32;
               MusicScreen.this.manager.setCacheLimitMb(mb);
            }
         }
      );
      this.ui.text(MusicTypeface.BODY, "当前占用 " + String.format("%.1f MB", (float)m.cacheBytes() / 1048576.0F), 90.0F, y + 18.0F, current.onSurfaceVariant, 0);
      this.button(current, "立即清理", 696.0F, y + 2.0F, 96.0F, 32.0F, false, new Runnable() {
         @Override
         public void run() {
            MusicScreen.this.manager.cleanCacheNow();
         }
      });
      y += 44.0F;
      y = this.settingRowHeader(current, "账号", y);
      boolean logged = m.profile() != null;
      this.button(current, logged ? "退出登录" : "扫码登录", 78.0F, y + 6.0F, 132.0F, 38.0F, !logged, new Runnable() {
         @Override
         public void run() {
            if (MusicScreen.this.manager.profile() != null) {
               MusicScreen.this.manager.logout();
            } else {
               MusicScreen.this.qrOpen = true;
               MusicScreen.this.manager.startQrLogin();
            }
         }
      });
      this.ui.text(MusicTypeface.BODY, logged ? "已登录：" + m.profile().nickname : "未登录，仅能播放试听/免费曲目", 226.0F, y + 25.0F, current.onSurfaceVariant, 0);
      y += 56.0F;
      this.ui.text(MusicTypeface.CAPTION, "音频输出：Java Sound（独立于游戏 OpenAL 混音）", 78.0F, y + 10.0F, Material.withAlpha(current.onSurfaceVariant, 0.7F), 0);
      return y + 28.0F;
   }

   private float settingRowHeader(Scheme current, String title, float y) {
      this.ui.text(MusicTypeface.LABEL, title, 78.0F, y + 12.0F, Material.withAlpha(current.primary, 0.95F), 0);
      return y + 30.0F;
   }

   private float drawPlaylist(Scheme current) {
      this.ui.scissorPush(70.0F, 56.0F, 750.0F, 380.0F);
      float y = 62.0F;
      this.ui.circle(94.0F, y + 14.0F, 16.0F, Material.withAlpha(current.onSurface, 0.08F));
      this.ui.icon("\ue5c4", 94.0F, y + 14.0F, 16.0F, current.onSurface);
      this.hits.add(new MusicScreen.Hit(74.0F, y - 2.0F, 40.0F, 32.0F, new Runnable() {
         @Override
         public void run() {
            MusicScreen.this.playlistOpen = false;
            MusicScreen.this.scroll.set(0.0F);
         }
      }));
      this.ui
         .text(
            MusicTypeface.LABEL,
            this.manager.playlistLoading() ? "加载中…" : this.manager.playlistTracks().size() + " 首",
            118.0F,
            y + 14.0F,
            current.onSurfaceVariant,
            0
         );
      y += 38.0F;
      this.ui.scissorPush(70.0F, y, 750.0F, 436.0F - y);
      float start = y - this.scroll.value();
      float end = this.songList(current, this.manager.playlistTracks(), start, this.manager.playlistTitle());
      this.ui.scissorPop();
      this.contentHeight = end - start + 12.0F;
      this.contentScrollable = this.contentHeight > 436.0F - y;
      this.ui.scissorPop();
      return 0.0F;
   }

   private float songList(Scheme current, List<Song> songs, float y, String header) {
      if (songs.isEmpty()) {
         this.ui.text(MusicTypeface.BODY, this.manager.playlistLoading() ? "正在加载曲目…" : "这里还没有歌曲", 78.0F, y + 16.0F, current.onSurfaceVariant, 0);
         return y + 44.0F;
      }

      Song playing = this.manager.current();

      for (int i = 0; i < songs.size(); i++) {
         final Song song = songs.get(i);
         float rowY = y + i * 64.0F;
         if (!(rowY + 64.0F < 48.0F) && !(rowY > 444.0F)) {
            boolean isCurrent = playing != null && playing.id == song.id && this.manager.isPlaying();
            boolean hovered = this.inside(78.0F, rowY, 734.0F, 58.0F);
            if (hovered || isCurrent) {
               this.ui
                  .rounded(78.0F, rowY, 734.0F, 58.0F, 14.0F, Material.withAlpha(isCurrent ? current.primary : current.onSurface, isCurrent ? 0.16F : 0.06F));
            }

            ResourceLocation cover = CoverCache.get(song.cover(120));
            float coverX = 90.0F;
            float coverY = rowY + 6.0F;
            if (cover != null) {
               this.ui.rounded(coverX, coverY, 44.0F, 44.0F, 10.0F, current.surfaceContainerHighest);
               this.ui.imageRounded(cover, coverX, coverY, 44.0F, 44.0F, 10.0F, -1);
            } else {
               this.ui.rounded(coverX, coverY, 44.0F, 44.0F, 10.0F, Material.withAlpha(current.primaryContainer, 0.5F));
               this.ui.icon("\ue405", coverX + 22.0F, coverY + 22.0F, 18.0F, Material.withAlpha(current.onPrimaryContainer, 0.85F));
            }

            int titleColor = isCurrent ? current.primary : current.onSurface;
            this.ui.text(ROW, this.ui.truncate(ROW, song.name, 530.0F), coverX + 60.0F, rowY + 20.0F, titleColor, 0);
            this.ui
               .text(ROW_SUB, this.ui.truncate(ROW_SUB, song.artist + "  ·  " + song.album, 530.0F), coverX + 60.0F, rowY + 38.0F, current.onSurfaceVariant, 0);
            this.ui.text(MusicTypeface.CAPTION, duration(song.durationMs), 796.0F, rowY + 29.0F, Material.withAlpha(current.onSurfaceVariant, 0.85F), 2);
            this.hits.add(new MusicScreen.Hit(78.0F, rowY, 734.0F, 58.0F, new Runnable() {
               @Override
               public void run() {
                  MusicScreen.this.manager.play(song, songs);
                  MusicScreen.this.lyricPanel.reset();
               }
            }));
         }
      }

      return y + songs.size() * 64.0F;
   }

   private static String duration(long ms) {
      if (ms <= 0L) {
         return "--:--";
      }

      long seconds = ms / 1000L;
      return String.format("%d:%02d", seconds / 60L, seconds % 60L);
   }

   static String clock(long ms) {
      long seconds = Math.max(0L, ms) / 1000L;
      long remainder = seconds % 60L;
      return seconds / 60L + (remainder < 10L ? ":0" : ":") + remainder;
   }

   private void drawMiniBar(Scheme current) {
      float px = 62.0F;
      float py = 440.0F;
      float pw = 766.0F;
      float ph = 76.0F;
      this.ui.shadow(px, py, pw, ph, 18.0F, 2);
      this.ui.rounded(px, py, pw, ph, 18.0F, Material.withAlpha(current.surfaceContainerHigh, 0.97F));
      if (Theme.frost() && Blur.ready()) {
         this.ui.frost(px, py, pw, ph, 18.0F, current.surfaceContainerHigh, 0.82F);
      }

      Song song = this.manager.current();
      long duration = this.manager.durationMs();
      float progress = duration > 0L ? Math.min(1.0F, (float)this.manager.positionMs() / (float)duration) : 0.0F;
      if (this.progressPreview >= 0.0F) {
         progress = this.progressPreview;
      }

      float trackX = px + 14.0F;
      float trackW = pw - 28.0F - 104.0F;
      float trackY = py + 9.0F;
      if (song != null) {
         WavyProgressIndicator.Style style = new WavyProgressIndicator.Style(
            40.0F, 0.42F, 28.0F, current.primary, Material.withAlpha(current.secondaryContainer, 0.9F)
         );
         WavyProgressIndicator.drawLinear(this.ui, trackX, trackY - 4.0F, trackW, 9.0F, progress, style);
         this.hits.add(new MusicScreen.ProgressHit(trackX, trackY - 12.0F, trackW, 26.0F, trackX, trackW));
         long shownPosition = this.progressPreview >= 0.0F && duration > 0L ? (long)((float)duration * this.progressPreview) : this.manager.positionMs();
         String time = clock(shownPosition) + " / " + clock(duration);
         this.ui.text(MusicTypeface.CAPTION, time, px + pw - 14.0F, trackY, Material.withAlpha(current.onSurfaceVariant, 0.95F), 2);
      }

      float coverSize = 52.0F;
      float coverX = px + 14.0F;
      float coverY = py + 18.0F;
      this.ui.rounded(coverX, coverY, coverSize, coverSize, 12.0F, current.surfaceContainerHighest);
      if (song != null) {
         ResourceLocation cover = CoverCache.get(song.cover(160));
         if (cover != null) {
            this.ui.imageRounded(cover, coverX, coverY, coverSize, coverSize, 12.0F, -1);
         } else {
            this.ui.icon("\ue405", coverX + coverSize / 2.0F, coverY + coverSize / 2.0F, 20.0F, Material.withAlpha(current.onSurfaceVariant, 0.8F));
         }
      }

      this.hits.add(new MusicScreen.Hit(coverX, coverY, coverSize, coverSize, new Runnable() {
         @Override
         public void run() {
            if (MusicScreen.this.manager.current() != null) {
               MusicScreen.this.lyricOpen = !MusicScreen.this.lyricOpen;
               MusicScreen.this.lyricPanel.reset();
            }
         }
      }));
      float textX = coverX + coverSize + 14.0F;
      float textW = 240.0F;
      String title = song == null ? "未在播放" : song.name;
      String artist = song == null ? "网易云音乐" : song.artist;
      this.ui.text(ROW, this.ui.truncate(ROW, title, textW), textX, py + 30.0F, song == null ? current.onSurfaceVariant : current.onSurface, 0);
      this.ui.text(ROW_SUB, this.ui.truncate(ROW_SUB, artist, textW), textX, py + 50.0F, Material.withAlpha(current.onSurfaceVariant, 0.9F), 0);
      float centerX = px + pw / 2.0F;
      float buttonY = py + ph / 2.0F;
      this.transportButton(current, "\ue045", centerX - 84.0F, buttonY, 34.0F, new Runnable() {
         @Override
         public void run() {
            MusicScreen.this.manager.previous();
            MusicScreen.this.lyricPanel.reset();
         }
      });
      boolean playing = this.manager.isPlaying();
      this.ui.shadow(centerX - 28.0F, buttonY - 17.0F, 56.0F, 34.0F, 17.0F, 1);
      this.ui.rounded(centerX - 28.0F, buttonY - 17.0F, 56.0F, 34.0F, 17.0F, current.primary);
      this.ui.icon(playing ? "\ue034" : "\ue037", centerX, buttonY, 20.0F, current.onPrimary);
      this.hits.add(new MusicScreen.Hit(centerX - 28.0F, buttonY - 17.0F, 56.0F, 34.0F, new Runnable() {
         @Override
         public void run() {
            MusicScreen.this.manager.togglePlay();
         }
      }));
      this.transportButton(current, "\ue044", centerX + 84.0F, buttonY, 34.0F, new Runnable() {
         @Override
         public void run() {
            MusicScreen.this.manager.next();
            MusicScreen.this.lyricPanel.reset();
         }
      });
      float rightX = px + pw - 34.0F;
      boolean fullscreenHovered = this.inside(rightX - 18.0F, buttonY - 16.0F, 36.0F, 32.0F);
      this.ui.rounded(rightX - 18.0F, buttonY - 16.0F, 36.0F, 32.0F, 12.0F, fullscreenHovered ? current.primary : current.secondaryContainer);
      this.ui.icon("\ue5d0", rightX, buttonY, 21.0F, fullscreenHovered ? current.onPrimary : current.onSecondaryContainer);
      this.hits
         .add(new MusicScreen.Hit(rightX - 18.0F, buttonY - 16.0F, 36.0F, 32.0F, () -> this.field_146297_k.func_147108_a(new FullscreenLyricsScreen(this))));
      if (fullscreenHovered) {
         String label = UiLanguage.text("Fullscreen lyrics");
         float labelW = this.ui.width(MusicTypeface.LABEL, label) + 18.0F;
         float labelRight = rightX + 18.0F;
         this.ui.rounded(labelRight - labelW, buttonY - 43.0F, labelW, 22.0F, 8.0F, current.inverseSurface);
         this.ui.text(MusicTypeface.LABEL, label, labelRight - labelW / 2.0F, buttonY - 32.0F, current.inverseOnSurface, 1);
      }

      rightX -= 46.0F;
      this.transportButton(current, "\ue8d2", rightX, buttonY, 30.0F, new Runnable() {
         @Override
         public void run() {
            if (MusicScreen.this.manager.current() != null) {
               MusicScreen.this.lyricOpen = !MusicScreen.this.lyricOpen;
               MusicScreen.this.lyricPanel.reset();
            }
         }
      });
      rightX -= 42.0F;
      String modeIcon = this.manager.repeat() == MusicManager.Repeat.ONE ? "\ue041" : "\ue040";
      int modeColor = this.manager.repeat() == MusicManager.Repeat.OFF ? Material.withAlpha(current.onSurfaceVariant, 0.75F) : current.primary;
      this.ui.icon(modeIcon, rightX, buttonY, 19.0F, this.manager.shuffle() ? current.primary : modeColor);
      this.hits.add(new MusicScreen.Hit(rightX - 16.0F, buttonY - 16.0F, 32.0F, 32.0F, new Runnable() {
         @Override
         public void run() {
            MusicScreen.this.manager.cycleRepeat();
         }
      }));
      rightX -= 42.0F;
      this.ui
         .icon(
            this.manager.shuffle() ? "\ue043" : "\ue043",
            rightX,
            buttonY,
            19.0F,
            this.manager.shuffle() ? current.primary : Material.withAlpha(current.onSurfaceVariant, 0.75F)
         );
      this.hits.add(new MusicScreen.Hit(rightX - 16.0F, buttonY - 16.0F, 32.0F, 32.0F, new Runnable() {
         @Override
         public void run() {
            MusicScreen.this.manager.toggleShuffle();
         }
      }));
      rightX -= 44.0F;
      this.ui.icon(this.manager.volume() <= 0.001F ? "\ue04f" : "\ue050", rightX, buttonY, 19.0F, Material.withAlpha(current.onSurfaceVariant, 0.9F));
      this.hits.add(new MusicScreen.VolumeHit(rightX - 16.0F, buttonY - 16.0F, 32.0F, 32.0F, px + pw - 150.0F));
      if (this.manager.isLoadingTrack() || this.manager.engine().isBuffering()) {
         this.ui.text(MusicTypeface.CAPTION, this.manager.isLoadingTrack() ? "缓冲中…" : "解码中…", textX, py + 68.0F, Material.withAlpha(current.primary, 0.9F), 0);
      } else if (this.manager.playbackError() != null) {
         this.ui
            .text(
               MusicTypeface.CAPTION, this.ui.truncate(MusicTypeface.CAPTION, this.manager.playbackError(), textW + 40.0F), textX, py + 68.0F, current.error, 0
            );
      }
   }

   private void transportButton(Scheme current, String icon, float x, float y, float size, Runnable action) {
      boolean hovered = this.inside(x - size / 2.0F, y - size / 2.0F, size, size);
      if (hovered) {
         this.ui.circle(x, y, size / 2.0F + 2.0F, Material.withAlpha(current.onSurface, 0.08F));
      }

      this.ui.icon(icon, x, y, size * 0.62F, current.onSurface);
      this.hits.add(new MusicScreen.Hit(x - size / 2.0F, y - size / 2.0F, size, size, action));
   }

   private void drawQrOverlay(Scheme current) {
      this.ui.rect(0.0F, 0.0F, 840.0F, 520.0F, Material.withAlpha(0, 0.55F));
      float cardW = 340.0F;
      float cardH = 420.0F;
      float x = (840.0F - cardW) / 2.0F;
      float y = (520.0F - cardH) / 2.0F;
      this.ui.shadow(x, y, cardW, cardH, 24.0F, 3);
      this.ui.rounded(x, y, cardW, cardH, 24.0F, current.surfaceContainerHigh);
      this.ui.text(MusicTypeface.HEADLINE_LARGE, "扫码登录网易云", 420.0F, y + 30.0F, current.onSurface, 1);
      this.ui.circle(x + cardW - 28.0F, y + 26.0F, 14.0F, Material.withAlpha(current.onSurface, 0.08F));
      this.ui.icon("\ue5cd", x + cardW - 28.0F, y + 26.0F, 15.0F, current.onSurface);
      this.hits.add(new MusicScreen.Hit(x + cardW - 42.0F, y + 12.0F, 28.0F, 28.0F, new Runnable() {
         @Override
         public void run() {
            MusicScreen.this.qrOpen = false;
            MusicScreen.this.manager.cancelQrLogin();
         }
      }));
      float qrSize = 220.0F;
      float qrX = 420.0F - qrSize / 2.0F;
      float qrY = y + 70.0F;
      this.ui.rounded(qrX - 10.0F, qrY - 10.0F, qrSize + 20.0F, qrSize + 20.0F, 16.0F, -1);
      boolean[][] matrix = this.manager.qrMatrix();
      if (matrix != null && matrix.length > 0) {
         int modules = matrix.length;
         float cell = qrSize / modules;
         this.ui.push();
         this.ui.scissorPush(qrX, qrY, qrSize, qrSize);

         for (int row = 0; row < modules; row++) {
            for (int col = 0; col < modules; col++) {
               if (matrix[row][col]) {
                  this.ui.rect(qrX + col * cell, qrY + row * cell, cell + 0.4F, cell + 0.4F, -15658735);
               }
            }
         }

         this.ui.scissorPop();
         this.ui.pop();
      } else {
         this.ui.text(MusicTypeface.BODY, "二维码生成中…", 420.0F, qrY + qrSize / 2.0F, Material.withAlpha(current.onSurfaceVariant, 0.9F), 1);
      }

      MusicManager.QrState state = this.manager.qrState();
      int color = current.onSurfaceVariant;
      String status;
      switch (state) {
         case WAITING:
            status = "打开网易云音乐 App 扫描二维码";
            break;
         case SCANNED:
            status = "已扫码，请在手机上确认登录";
            color = current.primary;
            break;
         case SUCCESS:
            status = "登录成功";
            color = current.primary;
            break;
         case EXPIRED:
            status = "二维码已过期，请刷新";
            color = current.error;
            break;
         case ERROR:
            status = this.manager.qrError() == null ? "登录失败" : this.manager.qrError();
            color = current.error;
            break;
         default:
            status = "正在获取二维码…";
      }

      this.ui.text(MusicTypeface.BODY, status, 420.0F, qrY + qrSize + 30.0F, color, 1);
      this.ui
         .text(
            MusicTypeface.CAPTION, "登录信息仅保存在 .minecraft/keystrokes/music/", 420.0F, qrY + qrSize + 50.0F, Material.withAlpha(current.onSurfaceVariant, 0.7F), 1
         );
      if (state == MusicManager.QrState.EXPIRED || state == MusicManager.QrState.ERROR) {
         this.button(current, "刷新二维码", 360.0F, y + cardH - 52.0F, 120.0F, 36.0F, true, new Runnable() {
            @Override
            public void run() {
               MusicScreen.this.manager.startQrLogin();
            }
         });
      }
   }

   private void button(Scheme current, String label, float x, float y, float w, float h, boolean filled, Runnable action) {
      boolean hovered = this.inside(x, y, w, h);
      int background = filled
         ? (hovered ? Material.mix(current.primary, -1, 0.1F) : current.primary)
         : Material.withAlpha(current.onSurface, hovered ? 0.1F : 0.04F);
      this.ui.rounded(x, y, w, h, h / 2.0F, background);
      this.ui.text(MusicTypeface.LABEL_TIGHT, label, x + w / 2.0F, y + h / 2.0F, filled ? current.onPrimary : current.onSurface, 1);
      this.hits.add(new MusicScreen.Hit(x, y, w, h, action));
   }

   private float switchRow(Scheme current, String title, String description, float y, boolean value, MusicScreen.BooleanSetter setter) {
      float height = 56.0F;
      boolean hovered = this.inside(78.0F, y, 734.0F, height);
      if (hovered) {
         this.ui.rounded(78.0F, y, 734.0F, height, 12.0F, Material.withAlpha(current.onSurface, 0.05F));
      }

      this.ui.text(MusicTypeface.HEADLINE, title, 90.0F, y + 20.0F, current.onSurface, 0);
      this.ui.text(MusicTypeface.BODY, description, 90.0F, y + 40.0F, current.onSurfaceVariant, 0);
      float trackW = 44.0F;
      float trackH = 24.0F;
      float trackX = 792.0F - trackW;
      float trackY = y + height / 2.0F - trackH / 2.0F;
      this.ui.rounded(trackX, trackY, trackW, trackH, trackH / 2.0F, value ? current.primary : current.surfaceContainerHighest);
      if (!value) {
         this.ui.outline(trackX, trackY, trackW, trackH, trackH / 2.0F, 1.5F, current.outline);
      }

      float knob = value ? trackW - trackH + 4.0F : 4.0F;
      this.ui.circle(trackX + knob + trackH / 2.0F - 7.0F, trackY + trackH / 2.0F, 8.0F, value ? current.onPrimary : current.outline);
      this.hits.add(new MusicScreen.Hit(78.0F, y, 734.0F, height, new Runnable() {
         @Override
         public void run() {
            setter.set(!value);
         }
      }));
      return y + height;
   }

   private float sliderRow(Scheme current, String title, String valueLabel, float y, float value, float min, float max, MusicScreen.FloatSetter setter) {
      float height = 52.0F;
      this.ui.text(MusicTypeface.HEADLINE, title, 90.0F, y + 18.0F, current.onSurface, 0);
      this.ui.text(MusicTypeface.CAPTION, valueLabel, 792.0F, y + 18.0F, current.onSurfaceVariant, 2);
      float trackX = 90.0F;
      float trackW = 694.0F;
      float trackY = y + 36.0F;
      this.ui.rounded(trackX, trackY, trackW, 4.0F, 2.0F, current.surfaceContainerHighest);
      this.ui.rounded(trackX, trackY, Math.max(4.0F, trackW * value), 4.0F, 2.0F, current.primary);
      this.ui.circle(trackX + trackW * value, trackY + 2.0F, 7.0F, current.primary);
      this.hits.add(new MusicScreen.SliderHit(trackX, y + 24.0F, trackW, 26.0F, min, max, setter));
      return y + height;
   }

   private float chipRow(
      Scheme current, String title, String[] labels, String[] values, String[] selected, int unused, float y, MusicScreen.StringSetter setter
   ) {
      float height = 52.0F;
      this.ui.text(MusicTypeface.HEADLINE, title, 90.0F, y + 18.0F, current.onSurface, 0);
      float x = 90.0F;
      float chipY = y + 30.0F;

      for (int i = 0; i < labels.length; i++) {
         final String value = values[i];
         float chipW = MusicTypeface.LABEL.width(labels[i]) + 26.0F;
         boolean active = selected.length > 0 && value.equals(selected[0]);
         boolean hovered = this.inside(x, chipY, chipW, 26.0F);
         this.ui.rounded(x, chipY, chipW, 26.0F, 13.0F, active ? current.secondaryContainer : Material.withAlpha(current.onSurface, hovered ? 0.1F : 0.04F));
         if (!active) {
            this.ui.outline(x, chipY, chipW, 26.0F, 13.0F, 1.0F, current.outlineVariant);
         }

         this.ui
            .text(MusicTypeface.LABEL_TIGHT, labels[i], x + chipW / 2.0F, chipY + 13.0F, active ? current.onSecondaryContainer : current.onSurfaceVariant, 1);
         this.hits.add(new MusicScreen.Hit(x, chipY, chipW, 26.0F, new Runnable() {
            @Override
            public void run() {
               setter.set(value);
            }
         }));
         x += chipW + 8.0F;
      }

      return y + height + 8.0F;
   }

   private boolean inside(float x, float y, float w, float h) {
      return this.mouseX >= x && this.mouseX < x + w && this.mouseY >= y && this.mouseY < y + h;
   }

   private void updateMouse(int guiX, int guiY) {
      this.mouseX = (guiX - this.drawX) / Math.max(0.01F, this.drawScale);
      this.mouseY = (guiY - this.drawY) / Math.max(0.01F, this.drawScale);
      this.lastMouseX = this.mouseX;
      this.lastMouseY = this.mouseY;
   }

   private float toLocalX(float guiX) {
      return guiX / this.scale - this.gx;
   }

   private float toLocalY(float guiY) {
      return guiY / this.scale - this.gy;
   }

   protected void func_73864_a(int guiX, int guiY, int button) throws IOException {
      if (this.interactive()) {
         super.func_73864_a(guiX, guiY, button);
         this.updateMouse(guiX, guiY);
         if (button == 0) {
            if (this.overHomeCovers()) {
               this.draggingHomeCovers = true;
               this.homeCoverDragX = this.mouseX;
               this.homeCoverPressX = this.mouseX;
               this.homeCoverPressY = this.mouseY;
               this.homeCoverDragStart = this.homeCoverTarget;
            } else {
               for (int i = this.hits.size() - 1; i >= 0; i--) {
                  MusicScreen.Hit hit = this.hits.get(i);
                  if (hit.contains(this.mouseX, this.mouseY)) {
                     if (hit instanceof MusicScreen.ProgressHit) {
                        this.draggingProgress = true;
                        this.progressPreview = ((MusicScreen.ProgressHit)hit).fraction(this.mouseX);
                     } else if (hit instanceof MusicScreen.VolumeHit) {
                        this.draggingVolume = true;
                        this.manager.setVolume(((MusicScreen.VolumeHit)hit).fraction(this.mouseX));
                     } else if (hit instanceof MusicScreen.SliderHit) {
                        this.draggingSlider = (MusicScreen.SliderHit)hit;
                        this.draggingSlider.apply(this.mouseX);
                     } else {
                        this.searchFocused = this.mouseX >= this.searchRectX
                           && this.mouseX < this.searchRectX + this.searchRectW
                           && this.mouseY >= this.searchRectY
                           && this.mouseY < this.searchRectY + this.searchRectH;
                        if (hit.action != null) {
                           hit.action.run();
                        }
                     }

                     return;
                  }
               }

               if (!this.lyricOpen || !this.lyricPanel.mouseClicked(this.mouseX, this.mouseY)) {
                  if (this.searchFocused && !this.searchText.isEmpty()) {
                     this.manager.rememberSearch(this.searchText);
                  }

                  this.searchFocused = false;
               }
            }
         }
      }
   }

   protected void func_146286_b(int guiX, int guiY, int button) {
      this.updateMouse(guiX, guiY);
      if (this.draggingHomeCovers) {
         this.draggingHomeCovers = false;
         if (Math.abs(this.mouseX - this.homeCoverPressX) < 6.0F && Math.abs(this.mouseY - this.homeCoverPressY) < 6.0F) {
            for (int i = this.hits.size() - 1; i >= 0; i--) {
               MusicScreen.Hit hit = this.hits.get(i);
               if (hit.contains(this.mouseX, this.mouseY)) {
                  if (hit.action != null) {
                     hit.action.run();
                  }
                  break;
               }
            }
         }
      }

      if (this.draggingProgress && this.progressPreview >= 0.0F) {
         long duration = this.manager.durationMs();
         if (duration > 0L) {
            this.manager.seek((long)((float)duration * this.progressPreview));
         }
      }

      this.draggingProgress = false;
      this.draggingVolume = false;
      this.draggingSlider = null;
      this.progressPreview = -1.0F;
   }

   protected void func_146273_a(int guiX, int guiY, int button, long timeSinceLastClick) {
      this.updateMouse(guiX, guiY);
      if (this.draggingHomeCovers) {
         this.homeCoverTarget = Material.clamp(
            this.homeCoverDragStart + (this.homeCoverDragX - this.mouseX) / 168.0F, 0.0F, Math.max(0, this.manager.home().size() - 1)
         );
      } else if (this.draggingProgress) {
         for (MusicScreen.Hit hit : this.hits) {
            if (hit instanceof MusicScreen.ProgressHit) {
               this.progressPreview = ((MusicScreen.ProgressHit)hit).fraction(this.mouseX);
               break;
            }
         }
      } else if (this.draggingVolume) {
         for (MusicScreen.Hit hit : this.hits) {
            if (hit instanceof MusicScreen.VolumeHit) {
               this.manager.setVolume(((MusicScreen.VolumeHit)hit).fraction(this.mouseX));
               break;
            }
         }
      } else if (this.draggingSlider != null) {
         this.draggingSlider.apply(this.mouseX);
      }
   }

   public void func_146274_d() throws IOException {
      if (this.interactive()) {
         super.func_146274_d();
         int wheel = Mouse.getEventDWheel();
         if (wheel != 0) {
            float guiX = (float)(Mouse.getEventX() * this.field_146294_l) / this.field_146297_k.field_71443_c;
            float guiY = this.field_146295_m - (float)(Mouse.getEventY() * this.field_146295_m) / this.field_146297_k.field_71440_d - 1.0F;
            this.updateMouse((int)guiX, (int)guiY);
            if (this.overHomeCovers()) {
               this.homeCoverTarget = Material.clamp(this.homeCoverTarget - wheel / 120.0F, 0.0F, Math.max(0, this.manager.home().size() - 1));
            } else if (!this.lyricOpen) {
               if (!(this.mouseX < 70.0F) && !(this.mouseX > 820.0F) && !(this.mouseY < 56.0F) && !(this.mouseY > 436.0F)) {
                  if (this.contentScrollable) {
                     float max = Math.max(0.0F, this.contentHeight - 380.0F);
                     float target = this.scroll.target() - wheel / 120.0F * 48.0F;
                     this.scroll.target(Material.clamp(target, 0.0F, max));
                  }
               }
            } else {
               float amount = wheel / 120.0F;
               if (amount > 0.0F && this.mouseX > 70.0F && this.mouseX < 820.0F) {
                  this.lyricPanel.nudge(-1.0F);
               } else if (amount < 0.0F) {
                  this.lyricPanel.nudge(1.0F);
               }
            }
         }
      }
   }

   public boolean isImeTextInputFocused() {
      return this.searchFocused && this.interactive();
   }

   protected void func_73869_a(char typed, int key) throws IOException {
      if (!this.closing) {
         if (key == 1) {
            if (this.searchFocused) {
               this.searchFocused = false;
            } else if (this.qrOpen) {
               this.qrOpen = false;
               this.manager.cancelQrLogin();
            } else if (this.lyricOpen) {
               this.lyricOpen = false;
            } else if (this.playlistOpen) {
               this.playlistOpen = false;
            } else {
               this.field_146297_k.func_147108_a(null);
            }
         } else if (this.interactive()) {
            if (this.searchFocused) {
               if (key == 14) {
                  if (!this.searchText.isEmpty()) {
                     this.searchText = this.searchText.substring(0, this.searchText.length() - 1);
                     this.searchTypedAt = System.currentTimeMillis();
                  }

                  return;
               }

               if (key == 28) {
                  this.manager.search(this.searchText);
                  this.manager.rememberSearch(this.searchText);
                  this.page = MusicScreen.Page.SEARCH;
                  return;
               }

               if (key == 47 && GuiScreen.func_146271_m()) {
                  String clipboard = GuiScreen.func_146277_j();
                  if (clipboard != null) {
                     this.searchText = this.searchText + clipboard.replace('\n', ' ');
                     this.searchTypedAt = System.currentTimeMillis();
                  }

                  return;
               }

               if (typed >= ' ' && typed != 127) {
                  if (this.searchText.length() < 48) {
                     this.searchText = this.searchText + typed;
                     this.searchTypedAt = System.currentTimeMillis();
                     this.page = MusicScreen.Page.SEARCH;
                  }

                  return;
               }
            }

            if (key == 57) {
               this.manager.togglePlay();
            } else if (key == 200) {
               this.manager.setVolume(Math.min(1.0F, this.manager.volume() + 0.05F));
            } else if (key == 208) {
               this.manager.setVolume(Math.max(0.0F, this.manager.volume() - 0.05F));
            } else if (key == 203) {
               this.manager.previous();
            } else if (key == 205) {
               this.manager.next();
            } else if (key == 211) {
               this.manager.togglePlay();
            } else {
               if (key == 209) {
                  this.lyricOpen = !this.lyricOpen && this.manager.current() != null;
                  this.lyricPanel.reset();
               }
            }
         }
      }
   }

   public void func_146281_b() {
      Blur.request();
      this.manager.saveSettings();
   }

   interface BooleanSetter {
      void set(boolean var1);
   }

   interface FloatSetter {
      void set(float var1);
   }

   private static class Hit {
      final float x;
      final float y;
      final float w;
      final float h;
      final Runnable action;

      Hit(float x, float y, float w, float h, Runnable action) {
         this.x = x;
         this.y = y;
         this.w = w;
         this.h = h;
         this.action = action;
      }

      boolean contains(float mx, float my) {
         return mx >= this.x && mx < this.x + this.w && my >= this.y && my < this.y + this.h;
      }
   }

   private enum Page {
      HOME,
      SEARCH,
      MINE,
      SETTINGS;
   }

   private static final class ProgressHit extends MusicScreen.Hit {
      private final float trackX;
      private final float trackW;

      ProgressHit(float x, float y, float w, float h, float trackX, float trackW) {
         super(x, y, w, h, null);
         this.trackX = trackX;
         this.trackW = trackW;
      }

      float fraction(float mouseX) {
         return Material.clamp((mouseX - this.trackX) / this.trackW, 0.0F, 1.0F);
      }
   }

   private static final class SliderHit extends MusicScreen.Hit {
      private final float min;
      private final float max;
      private final MusicScreen.FloatSetter setter;

      SliderHit(float x, float y, float w, float h, float min, float max, MusicScreen.FloatSetter setter) {
         super(x, y, w, h, null);
         this.min = min;
         this.max = max;
         this.setter = setter;
      }

      void apply(float mouseX) {
         float t = Material.clamp((mouseX - this.x) / this.w, 0.0F, 1.0F);
         this.setter.set(this.min + (this.max - this.min) * t);
      }
   }

   interface StringSetter {
      void set(String var1);
   }

   private static final class VolumeHit extends MusicScreen.Hit {
      private final float startX;

      VolumeHit(float x, float y, float w, float h, float startX) {
         super(x, y, w, h, null);
         this.startX = startX;
      }

      float fraction(float mouseX) {
         return Material.clamp((mouseX - this.startX) / 120.0F, 0.0F, 1.0F);
      }
   }
}
