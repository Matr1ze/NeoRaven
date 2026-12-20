package xyz.daikirai.gui;

import java.awt.Color;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.RenderUtils;

public class SliderComponent extends Component {
   public boolean heldDown;
   public float o;
   public float width;
   public SliderSetting sliderSetting;
   public float y;
   public float x;
   public int maxBar = 84;
   public ModuleComponent p;

   public SliderComponent(SliderSetting sliderSetting, ModuleComponent b, float o) {
      this.sliderSetting = sliderSetting;
      this.p = b;
      this.x = b.categoryComponent.getX() + b.categoryComponent.getWidth();
      this.y = b.categoryComponent.getY() + b.offset;
      this.o = o;
   }

   @Override
   public float getHeight() {
      return 17.0F;
   }

   @Override
   public void mouseReleased(int x, int y, int m) {
      this.heldDown = false;
   }

   @Override
   public void updatePosition(int mousePosX, int mousePosY) {
      float w = this.p.categoryComponent.getWidth();
      this.x = this.p.categoryComponent.getX();
      this.y = this.p.categoryComponent.getY() + this.o;
      double min = this.sliderSetting.getMin();
      double max = this.sliderSetting.getMax();
      if (this.heldDown) {
         double d = Math.min(w - 8.0F, Math.max(0.0F, mousePosX - 2 - this.x));
         double n = d / (w - 8.0F) * (max - min) + min;
         this.width = (float)((w - 8.0F) * (n - min) / (max - min));
         this.sliderSetting.setValue(roundToPrecision(n, 2));
         this.sliderSetting.setVisualInput(n);
      } else {
         double v = this.sliderSetting.getVisualInput();
         this.width = (float)((w - 8.0F) * (v - min) / (max - min));
      }
   }

   @Override
   public boolean mouseClicked(int x, int y, int b) {
      if (!this.p.opened) {
         return false;
      }

      if (b != 0) {
         return false;
      }

      if (!this.isLeftHalf(x, y) && !this.isRightHalf(x, y)) {
         return false;
      }

      this.heldDown = true;
      return true;
   }

   public static double roundToPrecision(double v, int p) {
      if (p < 0) {
         return 0.0;
      }

      BigDecimal bd = new BigDecimal(v);
      bd = bd.setScale(p, RoundingMode.HALF_UP);
      return bd.doubleValue();
   }

   @Override
   public void setOffset(float n) {
      this.o = n;
   }

   @Override
   public void render(int mouseX, int mouseY) {
      CategoryComponent c = this.p.categoryComponent;
      RenderUtils.roundedRect(c.getX() + 4.0F, c.getY() + this.o + 11.0F, c.getX() + c.getWidth() - 4.0F, c.getY() + this.o + 15.0F, 4.0F, -12302777);
      float l = c.getX() + 4.0F;
      float r = c.getX() + 4.0F + this.width;
      if (r - l > this.maxBar) {
         r = l + this.maxBar;
      } else if (r < l) {
         r = l;
      }

      RenderUtils.roundedRect(
         l,
         c.getY() + this.o + 11.0F,
         r,
         c.getY() + this.o + 15.0F,
         4.0F,
         Color.getHSBColor((float)(System.currentTimeMillis() % 11000L) / 11000.0F, 0.75F, 0.9F).getRGB()
      );
      GL11.glPushMatrix();
      GL11.glScaled(0.5, 0.5, 0.5);
      mc.field_71466_p
         .func_175063_a(
            UiLanguage.text(this.sliderSetting.getName()) + ": " + UiLanguage.text(this.sliderSetting.getDisplay(true)),
            (int)((c.getX() + 4.0F) * 2.0F),
            (int)((c.getY() + this.o + 3.0F) * 2.0F),
            -1
         );
      GL11.glPopMatrix();
   }

   public boolean isLeftHalf(int x, int y) {
      float w = this.p.categoryComponent.getWidth();
      return x > this.x && x < this.x + (w / 2.0F + 1.0F) && y > this.y && y < this.y + 16.0F;
   }

   public boolean isRightHalf(int x, int y) {
      float w = this.p.categoryComponent.getWidth();
      return x > this.x + w / 2.0F && x < this.x + w && y > this.y && y < this.y + 16.0F;
   }

   @Override
   public void onGuiClosed() {
      this.heldDown = false;
   }
}
