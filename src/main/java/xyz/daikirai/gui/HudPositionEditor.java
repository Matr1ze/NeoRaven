package xyz.daikirai.gui;

import java.util.Arrays;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraftforge.fml.client.config.GuiButtonExt;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.module.HudModule;
import xyz.daikirai.module.SettingsModule;
import xyz.daikirai.util.RenderUtils;
import xyz.daikirai.util.Theme;

public class HudPositionEditor extends HudEditor {
   private static final String HELP = "Edit the HUD position by dragging.";
   private final String[] example = new String[]{"This is an", "example", "HUD"};
   private int x = 5;
   private int y = 70;
   private int left;
   private int top;
   private int right;
   private int bottom;
   private boolean dragging;
   private int dragStartX;
   private int dragStartY;
   private int dragFromX;
   private int dragFromY;
   private GuiButtonExt resetButton;
   private GuiButtonExt alignButton;

   protected void func_146286_b(int mx, int my, int button) {
      super.func_146286_b(mx, my, button);
      if (button == 0) {
         this.dragging = false;
      }
   }

   protected void func_146273_a(int mx, int my, int button, long time) {
      super.func_146273_a(mx, my, button, time);
      if (HudModule.alignRight.isToggled()) {
         mx += 50;
      }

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

   public void func_73866_w_() {
      super.func_73866_w_();
      this.resetButton = new GuiButtonExt(1, this.field_146294_l - 90, this.field_146295_m - 25, 85, 20, UiLanguage.text("Reset position"));
      this.field_146292_n.add(this.resetButton);
      this.alignButton = new GuiButtonExt(
         2,
         this.field_146294_l - 90,
         this.field_146295_m - 47,
         85,
         20,
         UiLanguage.format("Align: %s", UiLanguage.text(HudModule.alignRight.isToggled() ? "Right" : "Left"))
      );
      this.field_146292_n.add(this.alignButton);
      this.x = HudModule.posX;
      this.y = HudModule.posY;
      this.initPos(this.x, this.y);
   }

   @Override
   public void func_73863_a(int mx, int my, float p) {
      super.func_73863_a(mx, my, p);
      this.drawExample(this.example);
      this.left = this.x;
      this.top = this.y;
      HudModule.posX = this.left;
      HudModule.posY = this.top;
      int tx = RenderUtils.scaledWidth / 2 - 84;
      int ty = RenderUtils.scaledHeight / 2 - 20;
      InfoHudEditor.rainbowText(UiLanguage.text("Edit the HUD position by dragging."), '-', tx, ty, 2L, 0L, true, this.field_146297_k.field_71466_p);
   }

   protected void func_146284_a(GuiButton b) {
      if (b == this.resetButton) {
         if (HudModule.alignRight.isToggled()) {
            this.x = HudModule.posX = this.field_146294_l - 5;
         } else {
            HudModule.posX = 5;
            this.x = 5;
         }

         HudModule.posY = 70;
         this.y = 70;
      } else if (b == this.alignButton) {
         HudModule.alignRight.toggle();
         this.alignButton.field_146126_j = UiLanguage.format("Align: %s", UiLanguage.text(HudModule.alignRight.isToggled() ? "Right" : "Left"));
      }
   }

   public void func_146281_b() {
      this.closed(HudModule.posX, HudModule.posY);
   }

   private void drawExample(String[] lines) {
      lines = Arrays.stream(lines).map(UiLanguage::text).toArray(String[]::new);
      FontRenderer fr = this.field_146297_k.field_71466_p;
      float sc = (float)HudModule.scale.getInput();
      int lh = Math.round((fr.field_78288_b + 2) * sc);
      int w = 0;

      for (String s : lines) {
         int n = Math.round(fr.func_78256_a(s) * sc);
         if (n > w) {
            w = n;
         }
      }

      this.right = this.left + w;
      this.bottom = this.top + lh * lines.length;
      float fx = this.left / sc;
      float fy = this.top / sc;
      GlStateManager.func_179094_E();
      if (sc != 1.0F) {
         GlStateManager.func_179152_a(sc, sc, 1.0F);
      }

      float ly = fy;
      float offset = 0.0F;

      for (String s : lines) {
         float lx = fx;
         if (HudModule.alignRight.isToggled()) {
            lx -= fr.func_78256_a(s);
         }

         int rgb = HudModule.theme.getRGB(offset);
         offset = HudModule.theme == Theme.RAINBOW
            ? (float)(offset - 240.0 * SettingsModule.themeOffset.getInput())
            : (float)(offset - SettingsModule.themeOffset.getInput());
         fr.func_175065_a(s, lx, ly, rgb, true);
         RenderUtils.resetColor();
         ly += fr.field_78288_b + 2;
      }

      GlStateManager.func_179121_F();
   }
}
