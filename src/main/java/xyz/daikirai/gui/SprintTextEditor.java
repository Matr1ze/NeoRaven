package xyz.daikirai.gui;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraftforge.fml.client.config.GuiButtonExt;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.module.movement.SprintModule;

public class SprintTextEditor extends HudEditor {
   private static final String HELP = "Edit the HUD position by dragging.";
   private int x;
   private int y;
   private int x2;
   private int y2;
   private int targetX = 5;
   private int targetY = 5;
   private boolean dragging;
   private int dragStartX;
   private int dragStartY;
   private int dragFromX;
   private int dragFromY;
   private GuiButtonExt resetButton;

   public void func_146281_b() {
      this.closed(SprintModule.posX, SprintModule.posY);
   }

   @Override
   public void func_73863_a(int mx, int my, float p) {
      super.func_73863_a(mx, my, p);
      int w = this.x + this.field_146297_k.field_71466_p.func_78256_a(SprintModule.text);
      int h = this.y + this.field_146297_k.field_71466_p.field_78288_b;
      this.field_146297_k.field_71466_p.func_175063_a(SprintModule.text, this.x, this.y, -1);
      this.x = this.targetX;
      this.y = this.targetY;
      this.x2 = w;
      this.y2 = h;
      SprintModule.posX = this.x;
      SprintModule.posY = this.y;
      ScaledResolution sr = new ScaledResolution(this.field_146297_k);
      InfoHudEditor.rainbowText(
         UiLanguage.text("Edit the HUD position by dragging."),
         '-',
         sr.func_78326_a() / 2 - 84,
         sr.func_78328_b() / 2 - 20,
         2L,
         0L,
         true,
         this.field_146297_k.field_71466_p
      );
   }

   protected void func_146284_a(GuiButton b) {
      if (b == this.resetButton) {
         SprintModule.posX = 5;
         this.targetX = 5;
         SprintModule.posY = 5;
         this.targetY = 5;
      }
   }

   protected void func_146286_b(int mx, int my, int button) {
      super.func_146286_b(mx, my, button);
      if (button == 0) {
         this.dragging = false;
      }
   }

   public void func_73866_w_() {
      super.func_73866_w_();
      this.resetButton = new GuiButtonExt(1, this.field_146294_l - 90, this.field_146295_m - 25, 85, 20, UiLanguage.text("Reset position"));
      this.field_146292_n.add(this.resetButton);
      this.targetX = SprintModule.posX;
      this.targetY = SprintModule.posY;
      this.initPos(this.targetX, this.targetY);
   }

   protected void func_146273_a(int mx, int my, int button, long time) {
      super.func_146273_a(mx, my, button, time);
      if (button == 0) {
         if (this.dragging) {
            this.targetX = this.dragFromX + (mx - this.dragStartX);
            this.targetY = this.dragFromY + (my - this.dragStartY);
         } else if (mx > this.x && mx < this.x2 && my > this.y && my < this.y2) {
            this.dragging = true;
            this.dragStartX = mx;
            this.dragStartY = my;
            this.dragFromX = this.targetX;
            this.dragFromY = this.targetY;
         }
      }
   }
}
