package xyz.daikirai.gui;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraftforge.fml.client.config.GuiButtonExt;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.module.minigames.BridgeInfoModule;
import xyz.daikirai.util.RenderUtils;

public class BridgeInfoEditor extends HudEditor {
   private static final String HELP = "Edit the HUD position by dragging.";
   private static final String EXAMPLE = "Enemy: Player123-Distance to goal: 17.2-Enemy distance to goal: 16.3-Blocks: 98";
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

   public void func_73866_w_() {
      super.func_73866_w_();
      this.resetButton = new GuiButtonExt(1, this.field_146294_l - 90, 5, 85, 20, UiLanguage.text("Reset position"));
      this.field_146292_n.add(this.resetButton);
      this.x = BridgeInfoModule.posX;
      this.y = BridgeInfoModule.posY;
      this.initPos(this.x, this.y);
   }

   @Override
   public void func_73863_a(int mx, int my, float p) {
      super.func_73863_a(mx, my, p);
      int x = this.x;
      int y = this.y;
      int r = x + 140;
      int b = y + 41;
      this.drawExample(this.field_146297_k.field_71466_p, "Enemy: Player123-Distance to goal: 17.2-Enemy distance to goal: 16.3-Blocks: 98");
      this.left = x;
      this.top = y;
      this.right = r;
      this.bottom = b;
      BridgeInfoModule.posX = x;
      BridgeInfoModule.posY = y;
      int tx = RenderUtils.scaledWidth / 2 - 84;
      int ty = RenderUtils.scaledHeight / 2 - 20;
      InfoHudEditor.rainbowText(UiLanguage.text("Edit the HUD position by dragging."), '-', tx, ty, 2L, 0L, true, this.field_146297_k.field_71466_p);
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

   protected void func_146286_b(int mx, int my, int button) {
      super.func_146286_b(mx, my, button);
      if (button == 0) {
         this.dragging = false;
      }
   }

   private void drawExample(FontRenderer fr, String s) {
      int x = this.left;
      int y = this.top;

      for (String line : UiLanguage.text(s).split("-")) {
         fr.func_175065_a(line, x, y, -16725816, true);
         y += fr.field_78288_b + 2;
      }
   }

   protected void func_146284_a(GuiButton b) {
      if (b == this.resetButton) {
         BridgeInfoModule.posX = 5;
         this.x = 5;
         BridgeInfoModule.posY = 70;
         this.y = 70;
      }
   }

   public void func_146281_b() {
      this.closed(BridgeInfoModule.posX, BridgeInfoModule.posY);
   }
}
