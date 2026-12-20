package xyz.daikirai.gui.onyx;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;

public final class Toasts {
   private static final float MAX_WIDTH = 380.0F;
   private static final float PADDING = 16.0F;
   private static final float ICON_SIZE = 16.0F;
   private static final int MAX_TOASTS = 3;
   private final List<Toasts.Toast> toasts = new ArrayList<>();

   public void show(String message) {
      this.add(message, false);
   }

   public void error(String message) {
      this.add(message, true);
   }

   private void add(String message, boolean error) {
      if (message != null && !message.isEmpty()) {
         if (this.toasts.size() >= 3) {
            this.toasts.remove(0);
         }

         this.toasts.add(new Toasts.Toast(message, error));
      }
   }

   public boolean isEmpty() {
      return this.toasts.isEmpty();
   }

   public void update(float delta) {
      Iterator<Toasts.Toast> iterator = this.toasts.iterator();

      while (iterator.hasNext()) {
         Toasts.Toast toast = iterator.next();
         toast.update(delta);
         if (toast.dead()) {
            iterator.remove();
         }
      }
   }

   public void draw(UI ui, Scheme scheme, float centerX, float bottomY) {
      float offset = 0.0F;

      for (int i = this.toasts.size() - 1; i >= 0; i--) {
         Toasts.Toast toast = this.toasts.get(i);
         toast.measure(ui);
         float alpha = toast.alpha();
         if (!(alpha <= 0.001F)) {
            float x = centerX - toast.width / 2.0F;
            float y = bottomY - 12.0F - offset - toast.height + 10.0F * (1.0F - toast.enter.value());
            ui.alphaPush(alpha);
            ui.shadow(x, y, toast.width, toast.height, 4.0F, 2);
            ui.rounded(x, y, toast.width, toast.height, 4.0F, toast.error ? scheme.errorContainer : scheme.inverseSurface);
            int color = toast.error ? scheme.onErrorContainer : scheme.inverseOnSurface;
            float textX = x + 16.0F;
            if (toast.error) {
               ui.icon("\ue001", textX + 8.0F, y + toast.height / 2.0F, 16.0F, color);
               textX += 28.0F;
            }

            float lineY = y + toast.height / 2.0F - (toast.lines.size() - 1) * 13.0F / 2.0F;

            for (String line : toast.lines) {
               ui.text(Typeface.BODY, line, textX, lineY, color, 0);
               lineY += 13.0F;
            }

            ui.alphaPop();
            offset += toast.height + 8.0F;
         }
      }
   }

   private static final class Toast {
      final String message;
      final boolean error;
      final Anim enter = new Anim(0.0F);
      final Anim exit = new Anim(0.0F);
      final List<String> lines = new ArrayList<>();
      float width;
      float height;
      float life;
      boolean leaving;

      Toast(String message, boolean error) {
         this.message = message;
         this.error = error;
         this.life = error ? 1600.0F : 800.0F;
         this.enter.to(1.0F, 300.0F, Ease.EMPHASIZED);
      }

      void measure(UI ui) {
         if (!(this.width > 0.0F)) {
            float iconWidth = this.error ? 28.0F : 0.0F;
            int maxLines = 4;
            this.lines.clear();
            this.lines.addAll(ui.wrap(Typeface.BODY, this.message, 348.0F - iconWidth, maxLines));
            float textWidth = 0.0F;

            for (String line : this.lines) {
               textWidth = Math.max(textWidth, Typeface.BODY.width(line));
            }

            this.width = Math.min(380.0F, Math.max(120.0F, textWidth + 32.0F + iconWidth));
            this.height = Math.max(34.0F, 21.0F + this.lines.size() * 13.0F);
         }
      }

      void update(float delta) {
         this.enter.update(delta);
         this.exit.update(delta);
         if (!this.leaving) {
            this.life -= delta;
            if (this.life <= 0.0F) {
               this.leaving = true;
               this.exit.to(1.0F, 200.0F, Ease.DECELERATE);
            }
         }
      }

      float alpha() {
         return Material.clamp(this.enter.value() * (1.0F - this.exit.value()), 0.0F, 1.0F);
      }

      boolean dead() {
         return this.leaving && this.exit.isDone();
      }
   }
}
