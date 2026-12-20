package xyz.daikirai.gui.onyx.hud;

import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.M3ShapeMorphProgress;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.setting.SliderSetting;

public final class BlockRateHud {
   private static final float WIDTH = 128.0F;
   private static final float HEIGHT = 54.0F;
   private static final float MINI_HEIGHT = 24.0F;
   private static final float MINI_PADDING = 10.0F;
   private static final float MINI_TEXT_GAP = 7.0F;
   private static final float MARGIN = 6.0F;
   private static final Typeface.Style RATE = Typeface.custom(24.0F, 24.0F, 28.0F, true);
   private final UI ui = new UI();
   private final Anim progress = new Anim(0.0F);
   private WeakReference<EntityPlayerSP> player = new WeakReference<>(null);
   private M3ShapeMorphProgress ring;
   private long lastFrame;

   public void draw(Minecraft mc, float rate, boolean mini, SliderSetting size, SliderSetting horizontal, SliderSetting vertical) {
      String title = UiLanguage.text("Block Rate");
      float cardWidth = mini ? 20.0F + Typeface.LABEL.width(title) + 7.0F + Typeface.BODY_MEDIUM.width("100%") : 128.0F;
      float cardHeight = mini ? 24.0F : 54.0F;
      ScaledResolution screen = new ScaledResolution(mc);
      float availableWidth = screen.func_78326_a() - 12.0F;
      float availableHeight = screen.func_78328_b() - 12.0F;
      float scale = Math.min((float)size.getInput(), Math.min(availableWidth / cardWidth, availableHeight / cardHeight));
      if (!(scale <= 0.0F)) {
         float width = cardWidth * scale;
         float height = cardHeight * scale;
         float travelX = availableWidth - width;
         float travelY = availableHeight - height;
         float x = position(horizontal, travelX);
         float y = position(vertical, travelY);
         ChatHudDrag.update(this, screen, x, y, width, height, (left, top) -> {
            if (travelX > 0.0F) {
               horizontal.setValue((left - 6.0F) / travelX * 100.0F);
            }

            if (travelY > 0.0F) {
               vertical.setValue((top - 6.0F) / travelY * 100.0F);
            }
         });
         x = position(horizontal, travelX);
         y = position(vertical, travelY);
         long now = System.nanoTime();
         if (this.player.get() == mc.field_71439_g && now - this.lastFrame <= 500000000L) {
            this.progress.to(rate, 155.0F, Ease.EMPHASIZED_DECELERATE).update((float)(now - this.lastFrame) / 1000000.0F);
         } else {
            this.player = new WeakReference<>(mc.field_71439_g);
            this.progress.set(rate);
         }

         this.lastFrame = now;
         float displayed = this.progress.value();
         String percent = Math.round(displayed * 100.0F) + "%";
         ClickGuiModule.sync();
         Scheme scheme = Theme.scheme();
         int titleColor = Theme.hudTextColor() ? scheme.primary : scheme.onSurfaceVariant;
         GlStateManager.func_179094_E();

         try {
            mc.field_71460_t.func_78478_c();
            if (Theme.frost()) {
               Blur.prepare();
            }

            this.ui.begin();
            this.ui.translate(x + width / 2.0F, y);
            this.ui.scale(scale, 0.0F, 0.0F);
            this.ui.translate(-cardWidth / 2.0F, 0.0F);
            this.ui.hudBackground(0.0F, 0.0F, cardWidth, cardHeight, mini ? 12.0F : 19.0F, scheme.surfaceContainerHigh, true, 0.64F);
            if (mini) {
               float centerY = 12.0F;
               this.ui.text(Typeface.LABEL, title, 10.0F, centerY, titleColor, 0);
               this.ui.text(Typeface.BODY_MEDIUM, percent, cardWidth - 10.0F, centerY, scheme.primary, 2);
            } else {
               if (this.ring == null) {
                  this.ring = new M3ShapeMorphProgress();
               }

               this.ring.drawSoftBurst(this.ui, 26.0F, 27.0F, 33.0F, scheme.primary, displayed, 1.0F);
               this.ui.icon("\ue8e8", 26.0F, 26.0F, 14.0F, scheme.primary);
               this.ui.text(Typeface.LABEL, title, 51.0F, 16.0F, titleColor, 0);
               this.ui.text(RATE, percent, 50.0F, 34.0F, scheme.primary, 0);
            }
         } finally {
            this.ui.end();
            GlStateManager.func_179121_F();
            GlStateManager.func_179120_a(770, 771, 1, 0);
            GlStateManager.func_179097_i();
         }
      }
   }

   private static float position(SliderSetting setting, float travel) {
      return 6.0F + Math.max(0.0F, travel) * (float)setting.getInput() / 100.0F;
   }
}
