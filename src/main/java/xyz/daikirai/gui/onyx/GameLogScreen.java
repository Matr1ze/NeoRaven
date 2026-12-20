package xyz.daikirai.gui.onyx;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.GuiScreen;
import org.apache.logging.log4j.Level;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.GameLog;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.hud.HudPass;
import xyz.daikirai.gui.onyx.hud.HudViewMotion;
import xyz.daikirai.gui.onyx.hud.Island;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.GameLogModule;
import xyz.daikirai.module.render.WatermarkModule;

public final class GameLogScreen extends GuiScreen {
   private static final float W = 510.0F;
   private static final float H = 278.0F;
   private static final float HEADER = 43.0F;
   private static final float PAD = 14.0F;
   private static final float SCREEN_PAD = 10.0F;
   private static final float TEXT_X = 112.0F;
   private static final float ROW_H = 14.0F;
   private static final int ROWS = 15;
   private static final int SCROLL_STEP = 3;
   private static final float LIVE_X = 364.0F;
   private static final float CLOSE_X = 479.0F;
   private static final Typeface.Style BODY = Typeface.custom(9.0F, 10.0F, 14.0F, false);
   private static final Typeface.Style TIME = Typeface.google(9.0F, 14.0F, true);
   private final GameLogModule module;
   private final GuiScreen parent;
   private final boolean floating;
   private final UI ui = new UI();
   private final Anim reveal = new Anim(0.0F);
   private final ArrayDeque<GameLogScreen.Row> rows = new ArrayDeque<>();
   private List<GameLog.Entry> entries = Collections.emptyList();
   private long revision;
   private long scrollEnd = Long.MAX_VALUE;
   private long frameAt;
   private boolean rowsDirty = true;
   private boolean closing;
   private boolean dragging;
   private float dragX;
   private float dragY;
   private float scale;
   private float left;
   private float top;
   private float[] origin;

   public GameLogScreen(GameLogModule module, GuiScreen parent, boolean floating) {
      this.module = module;
      this.parent = parent;
      this.floating = floating;
   }

   public void func_73866_w_() {
      if (this.parent != null && (this.parent.field_146294_l != this.field_146294_l || this.parent.field_146295_m != this.field_146295_m)) {
         this.parent.func_146280_a(this.field_146297_k, this.field_146294_l, this.field_146295_m);
      }

      Island island = WatermarkModule.island();
      this.origin = island.measure();
      if (this.frameAt == 0L) {
         if (island.width() > 0.0F && island.height() > 0.0F) {
            this.origin = new float[]{island.left(), island.top(), island.width(), island.height()};
         }

         this.reveal.to(1.0F, 360.0F, Ease.EMPHASIZED);
      }

      this.frameAt = System.nanoTime();
      this.dragging = false;
      float fit = Math.min((this.field_146294_l - 20.0F) / 510.0F, (this.field_146295_m - 20.0F) / 278.0F);
      this.scale = Math.max(0.04F, Theme.screenScale(fit));
      WatermarkModule watermark = WatermarkModule.instance;
      boolean samsara = WatermarkModule.samsaraMode();
      float x = watermark == null ? 0.5F : (samsara ? watermark.samsaraPositionX() : watermark.positionX()) / 100.0F;
      float y = watermark == null ? 0.0F : (samsara ? watermark.samsaraPositionY() : watermark.positionY()) / 100.0F;
      this.left = 10.0F + this.availableX() * (this.floating ? this.module.floatingX() : Material.clamp(x, 0.0F, 1.0F));
      this.top = 10.0F + this.availableY() * (this.floating ? this.module.floatingY() : Material.clamp(y, 0.0F, 1.0F));
      Blur.request();
   }

   public boolean func_73868_f() {
      return false;
   }

   public void func_73863_a(int mouseX, int mouseY, float partialTicks) {
      long now = System.nanoTime();
      this.reveal.update((float)(now - this.frameAt) / 1000000.0F);
      this.frameAt = now;
      if (this.closing && this.reveal.isDone()) {
         if (this.parent instanceof OnyxClickGui) {
            ((OnyxClickGui)this.parent).resumeAfterOverlay();
         }

         this.field_146297_k.func_147108_a(this.parent);
      } else {
         if (this.parent != null) {
            this.parent.func_73863_a(-1000, -1000, partialTicks);
            if (this.field_146297_k.field_71462_r != this) {
               return;
            }
         }

         if (Theme.frost()) {
            Blur.prepare();
         }

         if (this.parent == null && !this.field_146297_k.field_71474_y.field_74319_N && !this.field_146297_k.field_71474_y.field_74330_P) {
            HudPass.render(partialTicks);
            if (this.floating) {
               HudViewMotion.render(() -> WatermarkModule.renderHud(true, false));
            }
         }

         this.refreshRows();
         float amount = this.reveal.value();
         float sx = this.floating ? this.left : mix(this.origin[0], this.left, amount);
         float sy = this.floating ? this.top + (1.0F - amount) * 9.0F : mix(this.origin[1], this.top, amount);
         float sw = this.floating ? 510.0F * this.scale : mix(this.origin[2], 510.0F * this.scale, amount);
         float sh = this.floating ? 278.0F * this.scale : mix(this.origin[3], 278.0F * this.scale, amount);
         float radius = this.floating ? 18.0F * this.scale : mix(this.origin[3] / 2.0F, 20.0F * this.scale, amount);
         Scheme scheme = Theme.scheme();
         this.ui.begin();

         try {
            if (this.floating) {
               this.ui.alphaPush(amount);
            }

            this.ui.overlayBackground(sx, sy, sw, sh, radius, scheme.surfaceContainerHigh, true, 0.62F);
            this.ui.outline(sx, sy, sw, sh, radius, 0.65F * this.scale, Material.withAlpha(scheme.outline, 0.48F));
            if (!this.floating && amount < 0.35F) {
               this.drawIsland(sx, sy, sw, sh, scheme, 1.0F - amount / 0.35F);
            }

            this.ui.scissorPush(sx, sy, sw, sh);
            this.ui.push();
            this.ui.translate(sx + (sw - 510.0F * this.scale) / 2.0F, sy);
            this.ui.scale(this.scale, 0.0F, 0.0F);
            this.ui.alphaPush(this.floating ? 1.0F : Material.clamp((amount - 0.25F) / 0.65F, 0.0F, 1.0F));
            this.drawContents(scheme, (mouseX - this.left) / this.scale, (mouseY - this.top) / this.scale);
            this.ui.alphaPop();
            this.ui.pop();
            this.ui.scissorPop();
            if (this.floating) {
               this.ui.alphaPop();
            }
         } finally {
            this.ui.end();
         }
      }
   }

   private void drawIsland(float x, float y, float w, float h, Scheme scheme, float alpha) {
      Island island = WatermarkModule.island();
      float dw = island.designWidth();
      float dh = island.designHeight();
      if (!(dw <= 0.0F) && !(dh <= 0.0F) && WatermarkModule.instance != null && WatermarkModule.instance.isEnabled()) {
         float factor = Math.min(this.origin[2] / dw, this.origin[3] / dh);
         this.ui.push();
         this.ui.translate(x + (w - dw * factor) / 2.0F, y + (h - dh * factor) / 2.0F);
         this.ui.scale(factor, 0.0F, 0.0F);
         this.ui.alphaPush(alpha);
         island.snapshot(this.ui, scheme, WatermarkModule.instance.logo());
         this.ui.alphaPop();
         this.ui.pop();
      }
   }

   private void drawContents(Scheme scheme, float mx, float my) {
      float middle = 21.5F;
      this.ui.circle(25.0F, middle, 12.0F, scheme.primaryContainer);
      this.ui.icon("\ue312", 25.0F, middle, 13.0F, scheme.onPrimaryContainer);
      this.ui.text(Typeface.HEADLINE, UiLanguage.text("Game Console"), 46.0F, middle, scheme.onSurface, 0);
      boolean following = this.scrollEnd == Long.MAX_VALUE;
      boolean hover = !this.closing && inside(mx, my, 364.0F, 9.0F, 105.0F, 25.0F);
      this.ui
         .rounded(
            364.0F, 9.0F, 105.0F, 25.0F, 13.0F, following ? scheme.secondaryContainer : (hover ? scheme.surfaceContainerHighest : scheme.surfaceContainer)
         );
      this.ui
         .text(
            Typeface.CAPTION,
            UiLanguage.text(following ? "Live log" : "Follow live"),
            416.5F,
            middle,
            following ? scheme.onSecondaryContainer : scheme.primary,
            1
         );
      if (!this.closing && inside(mx, my, 467.0F, 9.0F, 24.0F, 25.0F)) {
         this.ui.circle(479.0F, middle, 12.0F, Material.withAlpha(scheme.onSurface, 0.1F));
      }

      this.ui.icon("\ue5cd", 479.0F, middle, 14.0F, scheme.onSurfaceVariant);
      this.ui.rect(14.0F, 43.0F, 482.0F, 0.65F, Material.withAlpha(scheme.outline, 0.45F));
      if (this.rows.isEmpty()) {
         this.ui.text(BODY, UiLanguage.text("Waiting for log messages…"), 14.0F, 63.0F, scheme.onSurfaceVariant, 0);
      }

      float y = 56.0F;

      for (GameLogScreen.Row row : this.rows) {
         if (row.first) {
            this.ui.text(TIME, row.entry.time, 14.0F, y, scheme.onSurfaceVariant, 0);
            int levelInk = row.entry.level.intLevel() <= Level.ERROR.intLevel()
               ? scheme.error
               : (row.entry.level == Level.WARN ? scheme.tertiary : scheme.primary);
            this.ui.text(TIME, row.entry.level.name(), 69.0F, y, levelInk, 0);
         }

         this.ui.text(BODY, row.message, 112.0F, y, scheme.onSurface, 0);
         y += 14.0F;
      }
   }

   private void refreshRows() {
      List<GameLog.Entry> snapshot = GameLog.since(this.revision);
      if (snapshot != null && !snapshot.isEmpty()) {
         this.entries = snapshot;
         this.revision = this.entries.get(this.entries.size() - 1).sequence;
         this.rowsDirty = true;
      }

      if (this.rowsDirty) {
         this.rowsDirty = false;
         this.rows.clear();

         for (int i = this.endIndex(); i >= 0 && this.rows.size() < 15; i--) {
            GameLog.Entry entry = this.entries.get(i);
            float textWidth = 384.0F;
            List<String> wrapped = this.ui.wrap(BODY, Text.strip(entry.text), textWidth, 15);

            for (int j = wrapped.size() - 1; j >= 0 && this.rows.size() < 15; j--) {
               this.rows.addFirst(new GameLogScreen.Row(entry, this.ui.truncate(BODY, wrapped.get(j), textWidth), j == 0));
            }
         }
      }
   }

   private int endIndex() {
      if (this.entries.isEmpty()) {
         return -1;
      }

      long index = this.scrollEnd - this.entries.get(0).sequence;
      return (int)Math.max(0L, Math.min(this.entries.size() - 1, index));
   }

   private void scroll(int direction) {
      if (!this.entries.isEmpty()) {
         int index = Material.clamp(this.endIndex() + direction, 0, this.entries.size() - 1);
         this.scrollEnd = index == this.entries.size() - 1 ? Long.MAX_VALUE : this.entries.get(index).sequence;
         this.rowsDirty = true;
      }
   }

   private void follow() {
      this.scrollEnd = Long.MAX_VALUE;
      this.rowsDirty = true;
   }

   protected void func_73864_a(int mouseX, int mouseY, int button) {
      if (!this.closing && button == 0 && !(this.reveal.value() < 0.9F)) {
         float x = (mouseX - this.left) / this.scale;
         float y = (mouseY - this.top) / this.scale;
         if (inside(x, y, 467.0F, 9.0F, 24.0F, 25.0F)) {
            this.dismiss();
         } else if (inside(x, y, 364.0F, 9.0F, 105.0F, 25.0F)) {
            this.follow();
         } else if (this.floating && inside(x, y, 0.0F, 0.0F, 510.0F, 43.0F)) {
            this.dragging = true;
            this.dragX = mouseX - this.left;
            this.dragY = mouseY - this.top;
         }
      }
   }

   protected void func_146273_a(int mouseX, int mouseY, int button, long elapsed) {
      if (this.dragging && button == 0 && !this.closing) {
         this.left = Material.clamp(mouseX - this.dragX, 10.0F, 10.0F + this.availableX());
         this.top = Material.clamp(mouseY - this.dragY, 10.0F, 10.0F + this.availableY());
         this.module
            .rememberPosition(
               this.availableX() > 0.0F ? (this.left - 10.0F) / this.availableX() : this.module.floatingX(),
               this.availableY() > 0.0F ? (this.top - 10.0F) / this.availableY() : this.module.floatingY()
            );
      }
   }

   protected void func_146286_b(int mouseX, int mouseY, int button) {
      if (button == 0) {
         this.dragging = false;
      }
   }

   public void func_146274_d() throws IOException {
      super.func_146274_d();
      int wheel = Mouse.getEventDWheel();
      if (!this.closing && wheel != 0) {
         float x = (float)(Mouse.getEventX() * this.field_146294_l) / this.field_146297_k.field_71443_c;
         float y = this.field_146295_m - (float)(Mouse.getEventY() * this.field_146295_m) / this.field_146297_k.field_71440_d - 1.0F;
         if (inside(x, y, this.left, this.top, 510.0F * this.scale, 278.0F * this.scale)) {
            this.scroll(Integer.signum(wheel) * -3);
         }
      }
   }

   protected void func_73869_a(char typedChar, int keyCode) {
      if (keyCode != 1 && (keyCode == 0 || keyCode != this.module.getKeycode() || Keyboard.isRepeatEvent())) {
         if (!this.closing) {
            if (keyCode == 201) {
               this.scroll(-15);
            }

            if (keyCode == 209) {
               this.scroll(15);
            }

            if (keyCode == 207) {
               this.follow();
            }
         }
      } else {
         this.dismiss();
      }
   }

   public void dismiss() {
      if (!this.closing) {
         this.closing = true;
         this.dragging = false;
         this.reveal.to(0.0F, 230.0F, Ease.STANDARD);
      }
   }

   public void func_146281_b() {
      this.module.screenClosed(this);
   }

   private float availableX() {
      return Math.max(0.0F, this.field_146294_l - 20.0F - 510.0F * this.scale);
   }

   private float availableY() {
      return Math.max(0.0F, this.field_146295_m - 20.0F - 278.0F * this.scale);
   }

   private static float mix(float a, float b, float progress) {
      return a + (b - a) * progress;
   }

   private static boolean inside(float x, float y, float left, float top, float w, float h) {
      return x >= left && x < left + w && y >= top && y < top + h;
   }

   private static final class Row {
      final GameLog.Entry entry;
      final String message;
      final boolean first;

      Row(GameLog.Entry entry, String message, boolean first) {
         this.entry = entry;
         this.message = message;
         this.first = first;
      }
   }
}
