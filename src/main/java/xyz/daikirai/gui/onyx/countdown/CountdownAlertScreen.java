package xyz.daikirai.gui.onyx.countdown;

import net.minecraft.client.gui.GuiScreen;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.OnyxClickGui;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.gui.samsara.SamsaraClickGui;

public final class CountdownAlertScreen extends GuiScreen {
   private static final float DESIGN_WIDTH = 400.0F;
   private static final float DESIGN_HEIGHT = 322.0F;
   private static final float CENTER = 200.0F;
   private static final float BUTTON_WIDTH = 144.0F;
   private static final float BUTTON_TOP = 256.0F;
   private static final float BUTTON_HEIGHT = 48.0F;
   private static final Typeface.Style TITLE = Typeface.custom(24.0F, 30.0F, 38.0F, false);
   private static final Typeface.Style TIME = Typeface.googleDisplay(58.0F, 68.0F);
   private static final Typeface.Style ACTION = Typeface.custom(9.0F, 14.0F, 18.0F, true);
   private final GuiScreen parent;
   private final UI ui = new UI();
   private final Anim visibility = new Anim(0.0F);
   private Scheme scheme;
   private float scale;
   private float left;
   private float top;
   private long lastFrame;
   private boolean dismissing;

   public CountdownAlertScreen(GuiScreen parent) {
      this.parent = parent;
   }

   public void func_73866_w_() {
      if (this.parent != null && (this.parent.field_146294_l != this.field_146294_l || this.parent.field_146295_m != this.field_146295_m)) {
         this.parent.func_146280_a(this.field_146297_k, this.field_146294_l, this.field_146295_m);
      }

      this.scheme = Theme.translucent() ? Scheme.of(Theme.accent(), Theme.tint(), Theme.dark()) : Theme.scheme();
      float fit = Math.min((this.field_146294_l - 16.0F) / 400.0F, (this.field_146295_m - 16.0F) / 322.0F);
      this.scale = Math.max(0.03F, Theme.screenScale(fit));
      this.left = (this.field_146294_l - 400.0F * this.scale) / 2.0F;
      this.top = (this.field_146295_m - 322.0F * this.scale) / 2.0F;
      if (this.lastFrame == 0L) {
         this.visibility.to(1.0F, 350.0F, Ease.EMPHASIZED_DECELERATE);
      }

      this.lastFrame = System.nanoTime();
      Blur.request();
   }

   public boolean func_73868_f() {
      return false;
   }

   public void func_73863_a(int mouseX, int mouseY, float partialTicks) {
      long now = System.nanoTime();
      this.visibility.update((float)(now - this.lastFrame) / 1000000.0F);
      this.lastFrame = now;
      if (this.dismissing && this.visibility.isDone()) {
         if (this.parent instanceof OnyxClickGui) {
            ((OnyxClickGui)this.parent).resumeAfterOverlay();
         } else if (this.parent instanceof SamsaraClickGui) {
            ((SamsaraClickGui)this.parent).resumeAfterOverlay();
         }

         this.field_146297_k.func_147108_a(this.parent);
      } else {
         if (this.parent != null) {
            this.parent.func_73863_a(-1000, -1000, partialTicks);
            if (this.field_146297_k.field_71462_r != this) {
               return;
            }
         }

         boolean frosted = Theme.frost();
         if (frosted) {
            Blur.prepare();
         }

         float alpha = this.visibility.value();
         this.ui.begin();

         try {
            this.ui.alphaPush(alpha);
            this.ui
               .overlayBackground(0.0F, 0.0F, this.field_146294_l, this.field_146295_m, 0.0F, Material.withAlpha(this.scheme.surface, 0.82F), frosted, 0.68F);
            this.ui.push();
            this.ui.translate(this.left, this.top);
            this.ui.scale(this.scale, 0.0F, 0.0F);
            if (!this.dismissing) {
               this.ui.translate(0.0F, (1.0F - alpha) * 10.0F);
            }

            this.ui.rounded(145.0F, 18.0F, 110.0F, 96.0F, 36.0F, this.scheme.primaryContainer);
            this.drawClock();
            this.ui.text(TITLE, UiLanguage.text("Countdown complete"), 200.0F, 148.0F, this.scheme.onSurface, 1);
            this.ui.text(TIME, "00:00:00", 200.0F, 205.0F, this.scheme.primary, 1);
            int fill = !this.dismissing && this.buttonContains(mouseX, mouseY)
               ? Material.mix(this.scheme.primary, this.scheme.onPrimary, 0.08F)
               : this.scheme.primary;
            this.ui.rounded(128.0F, 256.0F, 144.0F, 48.0F, 24.0F, fill);
            this.ui.text(ACTION, UiLanguage.text("Done"), 200.0F, 280.0F, this.scheme.onPrimary, 1);
            this.ui.pop();
            this.ui.alphaPop();
         } finally {
            this.ui.end();
         }
      }
   }

   private void drawClock() {
      int ink = this.scheme.onPrimaryContainer;
      this.ui.outline(178.0F, 44.0F, 44.0F, 44.0F, 22.0F, 3.0F, ink);
      this.ui.rounded(198.5F, 53.0F, 3.0F, 15.0F, 1.5F, ink);
      this.ui.rounded(198.5F, 64.5F, 12.0F, 3.0F, 1.5F, ink);
   }

   private boolean buttonContains(int mouseX, int mouseY) {
      float x = (mouseX - this.left) / this.scale;
      float y = (mouseY - this.top) / this.scale;
      return Math.abs(x - 200.0F) < 72.0F && y >= 256.0F && y < 304.0F;
   }

   protected void func_73864_a(int mouseX, int mouseY, int button) {
      if (button == 0 && this.buttonContains(mouseX, mouseY)) {
         this.dismiss();
      }
   }

   protected void func_73869_a(char pressed, int key) {
      if (key == 1 || key == 28 || key == 156) {
         this.dismiss();
      }
   }

   private void dismiss() {
      if (!this.dismissing) {
         this.dismissing = true;
         this.visibility.to(0.0F, 220.0F, Ease.STANDARD);
      }
   }
}
