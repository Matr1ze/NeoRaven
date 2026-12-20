package xyz.daikirai.gui.onyx.hud;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import xyz.daikirai.gui.onyx.Text;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.render.NotificationsModule;

public final class Notifications {
   private static final float HEIGHT = 34.0F;
   private static final float GAP = 5.0F;
   private static final float RADIUS = 12.0F;
   private static final float MARGIN = 10.0F;
   private static final Typeface.Style TITLE = Typeface.custom(9.0F, 11.0F, 14.0F, true);
   private static final Typeface.Style SUBTITLE = Typeface.custom(9.0F, 8.0F, 10.0F, true);
   private static final Typeface.Style WAVE_SUBTITLE = Typeface.CAPTION;
   private static final Ease EXIT = Ease.NOTIFICATION_EXIT;
   private final UI ui = new UI();
   private final List<Notifications.Entry> entries = new ArrayList<>();
   private final Notifications.Entry example = new Notifications.Entry("Notifications", "Drag to move", NotificationLevel.INFO, null, 3000.0F);
   private long lastFrame;
   private float x;
   private float y;
   private float w;
   private float h;
   private final HudTransition transition = new HudTransition();

   public void post(String title, String message, NotificationLevel level, Integer accent, float hold, int maximum) {
      String cleanTitle = Text.strip(title == null ? "Notification" : title);
      String cleanMessage = message == null ? null : Text.strip(message);
      NotificationLevel safeLevel = level == null ? NotificationLevel.INFO : level;
      NotificationHistory.record(cleanTitle, cleanMessage, safeLevel, accent);
      this.entries.add(new Notifications.Entry(cleanTitle, cleanMessage, safeLevel, accent, hold));
      this.trim(maximum);
   }

   private void trim(int maximum) {
      while (this.entries.size() > Math.max(1, maximum)) {
         this.entries.remove(0);
      }
   }

   private void advance(float delta) {
      Iterator<Notifications.Entry> iterator = this.entries.iterator();

      while (iterator.hasNext()) {
         Notifications.Entry entry = iterator.next();
         entry.remaining -= delta;
         boolean expired = entry.remaining <= 0.0F;
         entry.show.to(expired ? 0.0F : 1.0F, expired ? 200.0F : 300.0F, expired ? EXIT : Ease.EMPHASIZED);
         entry.show.update(delta);
         if (expired && entry.show.isDone()) {
            iterator.remove();
         }
      }
   }

   public void render(NotificationsModule module, boolean preview) {
      if (module != null) {
         if (preview) {
            this.drawHud(module, true);
         } else {
            this.transition.render(module.isEnabled(), () -> this.drawHud(module, false));
         }
      }
   }

   private void drawHud(NotificationsModule module, boolean preview) {
      long now = System.nanoTime();
      float delta = this.lastFrame == 0L ? 16.0F : Math.min((float)(now - this.lastFrame) / 1000000.0F, 100.0F);
      this.lastFrame = now;
      this.trim(module.maxStack());
      if (!preview && module.isEnabled()) {
         this.advance(delta);
      }

      Minecraft mc = Minecraft.func_71410_x();
      boolean chat = mc.field_71462_r instanceof GuiChat;
      List<Notifications.Entry> drawn = this.entries;
      if (preview || this.entries.isEmpty() && chat) {
         this.example.show.set(1.0F);
         drawn = Collections.singletonList(this.example);
      }

      if (drawn.isEmpty()) {
         this.w = this.h = 0.0F;
         ChatHudDrag.release(this);
      } else {
         boolean wave = module.liquidWave();
         float width = 130.0F;

         for (Notifications.Entry entry : drawn) {
            float text = TITLE.width(entry.title);
            if (module.subtitles() && entry.message != null) {
               text = Math.max(text, (wave ? WAVE_SUBTITLE : SUBTITLE).width(entry.message));
            }

            width = Math.max(width, 45.0F + text);
         }

         width = Math.min(width, 240.0F);
         float height = drawn.size() * 34.0F + Math.max(0, drawn.size() - 1) * 5.0F;
         ScaledResolution resolution = new ScaledResolution(mc);
         float scale = Math.min(
            module.scale(), Math.min(Math.max(1, resolution.func_78326_a() - 20) / width, Math.max(1, resolution.func_78328_b() - 20) / height)
         );
         this.w = width * scale;
         this.h = height * scale;
         this.layout(module, resolution);
         if (!preview) {
            ChatHudDrag.update(this, resolution, this.x, this.y, this.w, this.h, (left, top) -> this.dragTo(module, left, top));
         }

         GlStateManager.func_179094_E();
         mc.field_71460_t.func_78478_c();
         if (Theme.frost() && module.frosted()) {
            Blur.prepare();
         }

         this.ui.begin();

         try {
            this.ui.push();
            this.ui.translate(this.x, this.y);
            this.ui.scale(scale, 0.0F, 0.0F);
            Scheme scheme = Theme.scheme();
            boolean bottom = module.positionY() > 50.0F;

            for (int i = 0; i < drawn.size(); i++) {
               int index = bottom ? drawn.size() - 1 - i : i;
               this.draw(module, scheme, drawn.get(i), index * 39.0F, width, wave);
            }

            this.ui.pop();
         } finally {
            this.ui.end();
            GlStateManager.func_179121_F();
            GlStateManager.func_179098_w();
            GlStateManager.func_179147_l();
            GlStateManager.func_179120_a(770, 771, 1, 0);
            GlStateManager.func_179097_i();
            GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
         }
      }
   }

   private void draw(NotificationsModule module, Scheme scheme, Notifications.Entry entry, float top, float width, boolean wave) {
      float show = entry.show.value();
      if (!(show <= 0.001F)) {
         int accent = entry.accent == null ? entry.level.color(scheme) : entry.accent;
         this.ui.alphaPush(show);
         this.ui.push();
         this.ui.translate((1.0F - show) * 14.0F, top);
         float progress = entry.hold > 0.0F ? Material.clamp(entry.remaining / entry.hold, 0.0F, 1.0F) : 0.0F;
         if (wave) {
            float phase = (1.0F - progress) * entry.hold * 0.0024F;
            this.ui
               .liquidWave(
                  0.0F, 0.0F, width, 34.0F, entry == this.example ? 0.58F : progress, phase, scheme, module.waveColor().color(), true, module.frosted()
               );
         } else {
            this.ui.shadow(0.0F, 0.0F, width, 34.0F, 12.0F, 3);
            this.ui.hudBackground(0.0F, 0.0F, width, 34.0F, 12.0F, scheme.surfaceContainerHigh, module.frosted(), 0.55F);
         }

         this.ui.icon(entry.level.icon, 18.0F, 17.0F, 16.0F, accent);
         boolean subtitle = module.subtitles() && entry.message != null;
         this.ui
            .text(
               TITLE,
               this.ui.truncate(TITLE, entry.title, width - 45.0F),
               35.0F,
               subtitle ? 11.5F : 17.0F,
               wave ? scheme.onSurface : Theme.hudText(accent, scheme.onSurface),
               0
            );
         if (subtitle) {
            Typeface.Style font = wave ? WAVE_SUBTITLE : SUBTITLE;
            this.ui.text(font, this.ui.truncate(font, entry.message, width - 45.0F), 35.0F, wave ? 23.0F : 21.5F, scheme.onSurfaceVariant, 0);
         }

         if (!wave && module.progress() && entry.hold > 0.0F) {
            this.ui.rounded(10.0F, 29.0F, (width - 20.0F) * progress, 2.0F, 1.0F, Material.withAlpha(accent, 0.85F));
         }

         this.ui.pop();
         this.ui.alphaPop();
      }
   }

   private void layout(NotificationsModule module, ScaledResolution resolution) {
      this.x = 10.0F + Math.max(0.0F, resolution.func_78326_a() - this.w - 20.0F) * Material.clamp(module.positionX(), 0.0F, 100.0F) / 100.0F;
      this.y = 10.0F + Math.max(0.0F, resolution.func_78328_b() - this.h - 20.0F) * Material.clamp(module.positionY(), 0.0F, 100.0F) / 100.0F;
   }

   public void dragTo(NotificationsModule module, float desiredX, float desiredY) {
      ScaledResolution resolution = new ScaledResolution(Minecraft.func_71410_x());
      float maxX = Math.max(0.0F, resolution.func_78326_a() - this.w - 20.0F);
      float maxY = Math.max(0.0F, resolution.func_78328_b() - this.h - 20.0F);
      module.setPosition(
         maxX > 0.0F ? Material.clamp((desiredX - 10.0F) / maxX * 100.0F, 0.0F, 100.0F) : 0.0F,
         maxY > 0.0F ? Material.clamp((desiredY - 10.0F) / maxY * 100.0F, 0.0F, 100.0F) : 0.0F
      );
      this.layout(module, resolution);
   }

   public boolean inside(float mx, float my) {
      return this.w > 0.0F && this.h > 0.0F && mx >= this.x && mx < this.x + this.w && my >= this.y && my < this.y + this.h;
   }

   public float left() {
      return this.x;
   }

   public float top() {
      return this.y;
   }

   public float width() {
      return this.w;
   }

   public float height() {
      return this.h;
   }

   public void suspend() {
      this.lastFrame = 0L;
      ChatHudDrag.release(this);
   }

   public void reset() {
      this.entries.clear();
      this.w = this.h = 0.0F;
      this.suspend();
   }

   private static final class Entry {
      final String title;
      final String message;
      final NotificationLevel level;
      final Integer accent;
      final float hold;
      float remaining;
      final Anim show = new Anim(0.0F);

      Entry(String title, String message, NotificationLevel level, Integer accent, float hold) {
         this.title = title;
         this.message = message;
         this.level = level;
         this.accent = accent;
         this.hold = this.remaining = hold;
      }
   }
}
