package xyz.daikirai.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.InfoHudEditor;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.SettingsModule;
import xyz.daikirai.util.RenderUtils;

public final class InfoHud {
   private static final Minecraft mc = Minecraft.func_71410_x();
   private static final List<InfoHud.Line> lines = new ArrayList<>();
   private static final List<InfoHud.Line> pool = new ArrayList<>();
   private static int poolUsed;
   private static int width;
   private static int leftColumn;
   private static int rightColumn;
   private static int gap;
   private static boolean hasItems;
   private static int targetWidth = -1;
   private static int targetLeft;
   private static int targetRight;
   private static float curWidth;
   private static float curLeft;
   private static float curRight;
   private static float fromWidth;
   private static float fromLeft;
   private static float fromRight;
   private static long animStart;
   private static final HudTransition TRANSITION = new HudTransition();
   private static final List<InfoHud.Line> lastLines = new ArrayList<>();
   private static int lastWidth;
   private static int lastLeft;
   private static int lastRight;
   private static int lastGap;
   private static boolean lastHasItems;

   private InfoHud() {
   }

   private static void clear() {
      lines.clear();
      rightColumn = 0;
      leftColumn = 0;
      poolUsed = 0;
      width = 0;
      hasItems = false;
   }

   public static void add(InfoHud.Line line) {
      if (line != null) {
         if (line.columns) {
            gap = mc.field_71466_p.func_78263_a(' ') * 2;
            leftColumn = Math.max(leftColumn, line.leftWidth);
            rightColumn = Math.max(rightColumn, line.rightWidth);
            if (line.item != null) {
               hasItems = true;
            }

            width = Math.max(width, leftColumn + gap + rightColumn + (hasItems ? gap + 10 : 0));
         } else if (line.width > width) {
            width = line.width;
         }

         lines.add(line);
      }
   }

   private static void animate(int w, int left, int right, boolean animate) {
      long now = System.currentTimeMillis();
      if (animate && targetWidth != -1) {
         float f = Math.min(1.0F, (float)(now - animStart) / 100.0F);
         f = f * f * (3.0F - 2.0F * f);
         curWidth = fromWidth + (targetWidth - fromWidth) * f;
         curLeft = fromLeft + (targetLeft - fromLeft) * f;
         curRight = fromRight + (targetRight - fromRight) * f;
         if (w != targetWidth || left != targetLeft || right != targetRight) {
            fromWidth = curWidth;
            fromLeft = curLeft;
            fromRight = curRight;
            targetWidth = w;
            targetLeft = left;
            targetRight = right;
            animStart = now;
         }
      } else {
         targetWidth = w;
         curWidth = fromWidth = targetWidth;
         targetLeft = left;
         curLeft = fromLeft = targetLeft;
         targetRight = right;
         curRight = fromRight = targetRight;
         animStart = now;
      }
   }

   public static void render(boolean visible) {
      if (visible) {
         if (!lines.isEmpty()) {
            lastLines.clear();
            lastLines.addAll(lines);
            lastWidth = width;
            lastLeft = leftColumn;
            lastRight = rightColumn;
            lastGap = gap;
            lastHasItems = hasItems;
         }

         TRANSITION.render(!lines.isEmpty(), InfoHud::drawLast);
         if (TRANSITION.reveal() <= 0.0F && lines.isEmpty()) {
            lastLines.clear();
         }
      }

      clear();
   }

   private static void drawLast() {
      int n = lastLines.size();
      if (n != 0) {
         boolean background = SettingsModule.background != SettingsModule.Background.None;
         animate(lastWidth, lastLeft, lastRight, background);
         float w = curWidth;
         float left = curLeft;
         float right = curRight;
         int x = InfoHudEditor.hudX;
         int y = InfoHudEditor.defaultY();
         float x1 = x - 5;
         float x2 = x + w + 5.0F - 1.0F;
         float y1 = y - 5;
         float y2 = y + (n - 1) * 12 + mc.field_71466_p.field_78288_b + 5;
         boolean soft = UI.drawSoftHudBackdrop(
            x1, y1, x2 - x1 - 0.5F, y2 - y1 - 1.5F, SettingsModule.background == SettingsModule.Background.Rect ? 0.0F : 6.0F, -15395555
         );
         boolean shadow = !background;
         if (background) {
            if (!soft && SettingsModule.background == SettingsModule.Background.Rect) {
               RenderUtils.rect(x1, y1, x2 - 0.5F, y2 - 1.5F, 2097152000);
            } else if (!soft) {
               if (x1 <= 0.0F) {
                  x1 = -3.0F;
               }

               if (x2 > RenderUtils.scaledWidth) {
                  x2 = RenderUtils.scaledWidth + 3;
               }

               RenderUtils.roundedRect(x1, y1, x2 - 0.5F, y2 - 1.5F, 8.0F, 2097152000);
            }

            scissor(x1, y1, x2 - 0.5F, y2 - 1.5F);
         }

         for (int i = 0; i < n; i++) {
            InfoHud.Line line = lastLines.get(i);
            if (!line.columns) {
               mc.field_71466_p.func_175065_a(line.left, x, y + i * 12, -1, shadow);
            }
         }

         if (background) {
            scissor(x, y1, x + left, y2 - 1.5F);
         }

         for (int i = 0; i < n; i++) {
            InfoHud.Line line = lastLines.get(i);
            if (line.columns) {
               mc.field_71466_p.func_175065_a(line.left, x, y + i * 12, -1, shadow);
            }
         }

         if (background) {
            scissor(x1, y1, x2 - 0.5F, y2 - 1.5F);
         }

         float rx = x + left + gap;

         for (int i = 0; i < n; i++) {
            InfoHud.Line line = lastLines.get(i);
            if (line.columns) {
               mc.field_71466_p.func_175065_a(line.right, rx + right - line.rightWidth, y + i * 12, -1, shadow);
            }
         }

         if (lastHasItems) {
            float ix = (rx + right + gap) * 1.6F;
            GlStateManager.func_179094_E();
            GlStateManager.func_179152_a(0.625F, 0.625F, 0.625F);

            for (int i = 0; i < n; i++) {
               InfoHud.Line line = lastLines.get(i);
               if (line.columns && line.item != null) {
                  float iy = (y + i * 12 - 0.5F) * 1.6F;
                  GL11.glDepthFunc(519);
                  RenderUtils.drawItem(line.item, ix, iy);
               }
            }

            GL11.glDepthFunc(515);
            GlStateManager.func_179121_F();
         }

         if (background) {
            GL11.glDisable(3089);
         }

         RenderUtils.resetColor();
      }
   }

   private static void scissor(float x1, float y1, float x2, float y2) {
      int scale = RenderUtils.scaleFactor;
      int a = Math.max(0, (int)Math.floor(x1 * scale));
      int b = Math.min(mc.field_71443_c, (int)Math.ceil(x2 * scale));
      int c = Math.max(0, (int)Math.floor(mc.field_71440_d - y2 * scale));
      int d = Math.min(mc.field_71440_d, (int)Math.ceil(mc.field_71440_d - y1 * scale));
      GL11.glEnable(3089);
      GL11.glScissor(a, c, Math.max(0, b - a), Math.max(0, d - c));
   }

   private static InfoHud.Line pooled() {
      InfoHud.Line line;
      if (poolUsed < pool.size()) {
         line = pool.get(poolUsed);
      } else {
         line = new InfoHud.Line();
         pool.add(line);
      }

      poolUsed++;
      return line;
   }

   public static void add(String text) {
      InfoHud.Line line = pooled();
      line.set(text);
      add(line);
   }

   public static InfoHud.Line line(String left, String right, ItemStack item) {
      InfoHud.Line line = new InfoHud.Line();
      line.set(left, right, item);
      return line;
   }

   public static final class Line {
      boolean columns;
      String left;
      String right;
      ItemStack item;
      int leftWidth;
      int rightWidth;
      int width;

      void set(String left, String right, ItemStack item) {
         this.columns = true;
         this.left = Chat.color(left);
         this.right = Chat.color(right);
         this.item = item;
         this.leftWidth = InfoHud.mc.field_71466_p.func_78256_a(this.left);
         this.rightWidth = InfoHud.mc.field_71466_p.func_78256_a(this.right);
      }

      void set(String text) {
         this.columns = false;
         this.left = Chat.color(text);
         this.right = null;
         this.item = null;
         this.width = this.leftWidth = InfoHud.mc.field_71466_p.func_78256_a(this.left);
      }
   }
}
