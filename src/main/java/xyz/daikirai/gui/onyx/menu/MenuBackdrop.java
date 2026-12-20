package xyz.daikirai.gui.onyx.menu;

import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.gui.onyx.render.UI;

public final class MenuBackdrop {
   private static Shader clouds;
   private static final long START = System.nanoTime();
   private static int seed;
   private static int deep;
   private static int mid;
   private static int accent;
   private static int glow;

   private MenuBackdrop() {
   }

   public static void draw(UI ui, int width, int height) {
      if (clouds == null) {
         clouds = Shader.load("onyx_clouds");
      }

      if (seed != Theme.accent()) {
         seed = Theme.accent();
         Material.Hct hct = Material.Hct.fromInt(seed);
         double chroma = hct.chroma * 0.6;
         deep = Material.TonalPalette.of(hct.hue - 25.0, chroma).tone(15.0);
         mid = Material.TonalPalette.of(hct.hue + 20.0, chroma).tone(27.0);
         accent = Material.TonalPalette.of(hct.hue + 60.0, chroma).tone(41.0);
         glow = Material.TonalPalette.of(hct.hue - 45.0, chroma).tone(57.0);
      }

      if (!clouds.valid()) {
         ui.gradient4(0.0F, 0.0F, width, height, 0.0F, mid, deep, deep, accent);
      } else {
         GlStateManager.func_179090_x();
         clouds.use();
         clouds.uniform1f("uAspect", (float)width / Math.max(height, 1));
         clouds.uniform1f("uTime", (float)(System.nanoTime() - START) / 1.0E9F);
         clouds.uniform1f("uOpacity", ui.alpha());
         clouds.uniformColor("uDeep", deep);
         clouds.uniformColor("uMid", mid);
         clouds.uniformColor("uAccent", accent);
         clouds.uniformColor("uGlow", glow);
         GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
         GL11.glBegin(7);
         GL11.glTexCoord2f(0.0F, 0.0F);
         GL11.glVertex2f(0.0F, 0.0F);
         GL11.glTexCoord2f(0.0F, 1.0F);
         GL11.glVertex2f(0.0F, height);
         GL11.glTexCoord2f(1.0F, 1.0F);
         GL11.glVertex2f(width, height);
         GL11.glTexCoord2f(1.0F, 0.0F);
         GL11.glVertex2f(width, 0.0F);
         GL11.glEnd();
         Shader.unbind();
      }
   }

   public static boolean ready() {
      return clouds != null && clouds.valid();
   }
}
