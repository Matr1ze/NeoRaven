package xyz.daikirai.gui;

import java.util.Arrays;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraftforge.fml.client.config.GuiButtonExt;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.module.SettingsModule;
import xyz.daikirai.util.RenderUtils;

public class InfoHudEditor extends HudEditor {
   public static int hudX = 4;
   public static int hudY = -1;
   private static final String HELP = "Edit the HUD position by dragging.";
   private final String[] example = new String[]{"This is an", "example", "HUD"};
   private GuiButtonExt resetButton;
   private int x;
   private int y;
   private boolean dragging;
   private int dragStartX;
   private int dragStartY;
   private int dragFromX;
   private int dragFromY;
   private int left;
   private int right;
   private int top;
   private int bottom;

   public static int defaultY() {
      if (hudY == -1) {
         hudY = RenderUtils.scaledHeight / 3 - 30;
      }

      return hudY;
   }

   public void func_73866_w_() {
      super.func_73866_w_();
      this.resetButton = new GuiButtonExt(1, this.field_146294_l - 90, this.field_146295_m - 25, 85, 20, UiLanguage.text("Reset position"));
      this.field_146292_n.add(this.resetButton);
      this.x = hudX;
      this.y = hudY < 0 ? defaultY() : hudY;
      this.initPos(this.x, this.y);
   }

   @Override
   public void func_73863_a(int mx, int my, float p) {
      super.func_73863_a(mx, my, p);
      this.drawExample(this.example);
      hudX = this.x;
      hudY = this.y;
      int tx = RenderUtils.scaledWidth / 2 - 84;
      int ty = RenderUtils.scaledHeight / 2 - 20;
      rainbowText(UiLanguage.text("Edit the HUD position by dragging."), '-', tx, ty, 2L, 0L, true, this.field_146297_k.field_71466_p);
   }

   protected void func_146284_a(GuiButton b) {
      if (b == this.resetButton) {
         this.x = 4;
         hudY = -1;
         this.y = defaultY();
         hudX = this.x;
         hudY = this.y;
      }
   }

   private void drawExample(String[] lines) {
      lines = Arrays.stream(lines).map(UiLanguage::text).toArray(String[]::new);
      FontRenderer fr = this.field_146297_k.field_71466_p;
      int w = 0;

      for (String s : lines) {
         int n = fr.func_78256_a(s);
         if (n > w) {
            w = n;
         }
      }

      int x1 = this.x - 5;
      int x2 = this.x + w + 5;
      int y1 = this.y - 5;
      int y2 = this.y + (lines.length - 1) * 12 + fr.field_78288_b + 5;
      this.left = x1;
      this.top = y1;
      this.right = x2;
      this.bottom = y2;
      boolean shadow = false;
      if (SettingsModule.background == SettingsModule.Background.Rect) {
         RenderUtils.rect(x1, y1, x2 - 0.5F, y2 - 1.5F, 2097152000);
      } else if (SettingsModule.background == SettingsModule.Background.Round) {
         if (x1 <= 0) {
            x1 = -3;
         }

         if (x2 > RenderUtils.scaledWidth) {
            x2 = RenderUtils.scaledWidth + 3;
         }

         RenderUtils.roundedRect(x1, y1, x2 - 0.5F, y2 - 1.5F, 8.0F, 2097152000);
      } else {
         shadow = true;
      }

      int oy = 0;

      for (String s : lines) {
         fr.func_175065_a(s, this.x, this.y + oy, -1, shadow);
         oy += 12;
      }
   }

   protected void func_146273_a(int mx, int my, int button, long time) {
      super.func_146273_a(mx, my, button, time);
      if (button == 0) {
         if (this.dragging) {
            this.x = this.dragFromX + (mx - this.dragStartX);
            this.y = this.dragFromY + (my - this.dragStartY);
         } else if (mx > this.left && mx < this.right && my > this.top && my < this.bottom) {
            this.dragging = true;
            this.dragStartX = mx;
            this.dragStartY = my;
            this.dragFromX = this.x;
            this.dragFromY = this.y;
         }
      }
   }

   public void func_146281_b() {
      this.closed(hudX, hudY);
   }

   protected void func_146286_b(int mx, int my, int button) {
      super.func_146286_b(mx, my, button);
      if (button == 0) {
         this.dragging = false;
      }
   }

   public static void rainbowText(String s, char newline, int x, int y, long speed, long lineOffset, boolean shadow, FontRenderer fr) {
      int startX = x;
      int line = 0;
      long offset = 0L;

      for (int i = 0; i < s.length(); i++) {
         char c = s.charAt(i);
         if (c == newline) {
            x = startX;
            y += fr.field_78288_b + 5;
            offset = lineOffset * ++line;
         } else {
            fr.func_175065_a(String.valueOf(c), x, y, RenderUtils.rainbow(speed, offset), shadow);
            x += fr.func_78263_a(c);
            if (c != ' ') {
               offset -= 90L;
            }
         }
      }
   }
}
