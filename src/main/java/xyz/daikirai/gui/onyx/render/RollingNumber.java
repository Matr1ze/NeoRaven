package xyz.daikirai.gui.onyx.render;

import net.minecraft.client.renderer.GlStateManager;

public final class RollingNumber {
   private final DigitRoll roll = new DigitRoll();
   private String context = "";

   public void reset() {
      this.roll.clear();
      this.context = "";
   }

   public void draw(UI ui, String context, Typeface.Style style, String text, float x, float y, int color, int align) {
      this.drawAt(ui, context, style, text, x, y, color, align, System.nanoTime() / 1000000L);
   }

   public void drawAt(UI ui, String context, Typeface.Style style, String text, float x, float y, int color, int align, long now) {
      if (!this.context.equals(context)) {
         this.reset();
         this.context = context;
      }

      if (text != null && text.indexOf(167) < 0) {
         this.roll.update(text, now);
         if (!this.roll.active(now)) {
            ui.text(style, text, x, y, color, align);
         } else {
            float width = style.width(text);
            float left = align == 1 ? x - width / 2.0F : (align == 2 ? x - width : x);
            int runIndex = 0;
            int spanStart = 0;

            for (int i = 0; i < text.length(); i++) {
               while (runIndex < this.roll.runs().size() && i >= this.roll.runs().get(runIndex).end) {
                  runIndex++;
               }

               char c = text.charAt(i);
               DigitRoll.Digit digit = null;
               if (c >= '0' && c <= '9') {
                  DigitRoll.Run run = this.roll.runs().get(runIndex);
                  digit = this.roll.digit(runIndex, run.end - i - 1);
               }

               if (digit != null && digit.active(now)) {
                  if (spanStart < i) {
                     ui.text(style, text.substring(spanStart, i), left + start(style, text, spanStart), y, color, 0);
                  }

                  this.drawDigit(ui, style, digit, left + start(style, text, i) + style.width(String.valueOf(c)) / 2.0F, y, color, now);
                  spanStart = i + 1;
               }
            }

            if (spanStart < text.length()) {
               ui.text(style, text.substring(spanStart), left + start(style, text, spanStart), y, color, 0);
            }

            for (DigitRoll.Digit digit : this.roll.digits()) {
               if (digit.to == ' ' && digit.active(now)) {
                  DigitRoll.Run run = this.roll.runs().get(digit.run);
                  float advance = style.width(String.valueOf(digit.from));
                  float start = left + style.width(text.substring(0, run.start));
                  this.drawDigit(ui, style, digit, start - (digit.place - (run.end - run.start) + 0.5F) * advance, y, color, now);
               }
            }
         }
      } else {
         this.reset();
         ui.text(style, text, x, y, color, align);
      }
   }

   private static float start(Typeface.Style style, String text, int index) {
      return index == 0 ? 0.0F : style.width(text.substring(0, index + 1)) - style.width(text.substring(index, index + 1));
   }

   private void drawDigit(UI ui, Typeface.Style style, DigitRoll.Digit digit, float x, float y, int color, long now) {
      DigitRoll.Frame frame = digit.at(now);
      float reference = style.font().size() * style.scale() / 32.0F;
      this.paint(ui, style, digit.from, x, y, color, frame.oldAlpha, frame.oldY * reference, frame.scale, frame.blur);
      this.paint(ui, style, digit.to, x, y, color, frame.newAlpha, frame.newY * reference, frame.scale, frame.blur);
   }

   private void paint(UI ui, Typeface.Style style, char digit, float x, float y, int color, double alpha, double offset, double scale, double blur) {
      if (digit != ' ' && !(alpha <= 0.001)) {
         ui.push();

         try {
            ui.translate(0.0F, (float)offset);
            ui.scale((float)scale, x, y);
            if (blur * style.font().size() * style.scale() / 32.0 < 0.08) {
               ui.alphaPush((float)alpha);
               ui.text(style, String.valueOf(digit), x, y, color, 1);
               ui.alphaPop();
            } else {
               int a = Math.max(0, Math.min(255, Math.round((color >>> 24) * ui.alpha() * (float)alpha)));
               int ink = color & 16777215 | a << 24;
               GlStateManager.func_179109_b(x - style.width(String.valueOf(digit)) / 2.0F, y + style.ascent() / 2.0F - 7.0F * style.scale(), 0.0F);
               GlStateManager.func_179152_a(style.scale(), style.scale(), 1.0F);
               style.drawBlurredDigit(digit, ink, (float)blur * style.font().size() / 32.0F);
            }
         } finally {
            ui.pop();
         }
      }
   }
}
