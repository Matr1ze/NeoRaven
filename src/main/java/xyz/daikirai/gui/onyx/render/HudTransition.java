package xyz.daikirai.gui.onyx.render;

import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.multiplayer.WorldClient;
import xyz.daikirai.module.ClickGuiModule;

public final class HudTransition {
   private WeakReference<WorldClient> world = new WeakReference<>(null);
   private boolean shown;
   private float from;
   private float reveal;
   private long changedAt;
   private long duration;

   public float reveal() {
      return this.reveal;
   }

   public void render(boolean visible, Runnable draw) {
      Minecraft mc = Minecraft.func_71410_x();
      if (mc.field_71441_e != null) {
         if (this.world.get() != mc.field_71441_e) {
            this.world = new WeakReference<>(mc.field_71441_e);
            this.shown = false;
            this.from = 0.0F;
            this.duration = 0L;
         }

         long now = System.nanoTime();
         if (visible != this.shown) {
            this.from = this.progress(now);
            this.shown = visible;
            this.changedAt = now;
            this.duration = ClickGuiModule.transitionDuration() * 1000000L;
         }

         float progress = this.progress(now);
         this.reveal = ClickGuiBlur.eased(progress);
         if (progress >= 1.0F) {
            draw.run();
         } else if (progress > 0.0F) {
            ScaledResolution screen = new ScaledResolution(mc);
            GuiOpenAnimation.drawBlurred(screen.func_78326_a(), screen.func_78328_b(), draw, this.reveal, 1.0F);
         }
      }
   }

   private float progress(long now) {
      if (this.duration == 0L) {
         return this.shown ? 1.0F : 0.0F;
      }

      float distance = (float)(now - this.changedAt) / (float)this.duration;
      return this.shown ? Math.min(1.0F, this.from + distance) : Math.max(0.0F, this.from - distance);
   }
}
