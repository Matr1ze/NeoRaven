package xyz.daikirai.gui;

import java.io.IOException;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import xyz.daikirai.client.Profiles;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.util.Blur;
import xyz.daikirai.util.RenderUtils;

public class HudEditor extends GuiScreen {
   private int startX;
   private int startY;

   public void closed(int x, int y) {
      if (x != this.startX || y != this.startY) {
         Profiles.markModified();
      }
   }

   protected void func_73869_a(char c, int key) {
      if (key == 1 || key == ModuleManager.gui.getKeycode()) {
         this.field_146297_k.func_147108_a(null);
      }
   }

   public boolean func_73868_f() {
      return false;
   }

   public void func_73863_a(int x, int y, float p) {
      if (ClickGuiModule.darkBackground.isToggled()) {
         func_73734_a(0, 0, this.field_146294_l, this.field_146295_m, -1089466352);
      }

      if (ClickGuiModule.backgroundBlur.getInput() > 0.0) {
         Blur.get().startStencil();
         Gui.func_73734_a(0, 0, RenderUtils.scaledWidth, RenderUtils.scaledHeight, -1);
         Blur.get().render(2, ClickGuiModule.blurStrength);
      }

      try {
         this.func_146269_k();
      } catch (IOException var5) {
      }

      int wy = this.field_146295_m + 18 - 30;
      Watermark.render(4, wy, false);
      super.func_73863_a(x, y, p);
   }

   public void initPos(int x, int y) {
      this.startX = x;
      this.startY = y;
   }

   public void func_73876_c() {
      ClickGuiModule.updateMovement();
   }
}
