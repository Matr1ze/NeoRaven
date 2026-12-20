package xyz.daikirai.gui.onyx.render;

import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import xyz.daikirai.gui.ClickGui;
import xyz.daikirai.gui.onyx.OnyxClickGui;
import xyz.daikirai.gui.samsara.SamsaraClickGui;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.render.WatermarkModule;
import xyz.daikirai.music.MusicScreen;

public final class ClickGuiBlur {
   private static WeakReference<GuiScreen> screen = new WeakReference<>(null);
   private static long openedAt;
   private static long closingAt;
   private static long duration;
   private static float closingFrom;
   private static boolean selected;
   private static boolean closeSelected;

   private ClickGuiBlur() {
   }

   public static void screenOpening(GuiScreen previous, GuiScreen next) {
      if (!(next instanceof OnyxClickGui) && !(next instanceof SamsaraClickGui) && !(next instanceof ClickGui) && !(next instanceof MusicScreen)) {
         if (next == null && previous == screen.get()) {
            screen.clear();
         }
      } else {
         if (next == screen.get() && previous != null && previous != next) {
            openedAt = System.nanoTime() - duration;
            closingAt = 0L;
            closeSelected = false;
            return;
         }

         screen = new WeakReference<>(next);
         selected = islandOff();
         closeSelected = false;
         openedAt = System.nanoTime();
         duration = ClickGuiModule.transitionDuration() * 1000000L;
         closingAt = 0L;
      }
   }

   public static boolean enabled(GuiScreen gui) {
      return selected && gui != null && gui == screen.get();
   }

   public static boolean selectClose(GuiScreen gui) {
      if (gui != null && gui == screen.get()) {
         if (!closeSelected) {
            boolean blur = islandOff();
            if (blur && !selected) {
               openedAt = System.nanoTime() - duration;
            }

            selected = blur;
            closeSelected = true;
         }

         return selected;
      } else {
         return false;
      }
   }

   private static boolean islandOff() {
      WatermarkModule watermark = WatermarkModule.instance;
      return watermark == null || !watermark.isEnabled() || !WatermarkModule.islandVisible();
   }

   public static boolean deferClose() {
      long now = System.nanoTime();
      if (closingAt == 0L) {
         closingFrom = progress(now);
         duration = ClickGuiModule.transitionDuration() * 1000000L;
         closingAt = now;
      }

      return progress(now) > 0.0F;
   }

   public static boolean finishClosing(GuiScreen gui) {
      if (enabled(gui) && closingAt != 0L && !(progress(System.nanoTime()) > 0.0F)) {
         Minecraft mc = Minecraft.func_71410_x();
         if (mc.field_71462_r != gui) {
            return false;
         }

         mc.func_147108_a(null);
         return true;
      } else {
         return false;
      }
   }

   public static boolean interactive(GuiScreen gui) {
      return !enabled(gui) || closingAt == 0L && progress(System.nanoTime()) >= 1.0F;
   }

   public static float visibility(GuiScreen gui) {
      return enabled(gui) ? eased(progress(System.nanoTime())) : 1.0F;
   }

   static float scale(GuiScreen gui) {
      return zoom(visibility(gui));
   }

   static float zoom(float visibility) {
      return 1.0F + 0.15F * (1.0F - visibility);
   }

   public static void draw(GuiScreen gui, Runnable drawPanels) {
      float eased = visibility(gui);
      if (eased >= 1.0F) {
         drawPanels.run();
      } else {
         GuiOpenAnimation.drawBlurred(gui.field_146294_l, gui.field_146295_m, drawPanels, eased, zoom(eased));
      }
   }

   private static float progress(long now) {
      if (duration == 0L) {
         return closingAt == 0L ? 1.0F : 0.0F;
      } else {
         return closingAt == 0L
            ? Math.min(1.0F, (float)(now - openedAt) / (float)duration)
            : Math.max(0.0F, closingFrom - (float)(now - closingAt) / (float)duration);
      }
   }

   static float eased(float progress) {
      float remaining = 1.0F - progress;
      return 1.0F - remaining * remaining * remaining;
   }
}
