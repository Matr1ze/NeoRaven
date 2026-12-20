package xyz.daikirai.module.render;

import java.awt.Color;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.entity.player.EntityPlayer;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.HudBlur;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.util.Render3D;

public class RadarModule extends Module {
   private static RadarModule instance;
   private final HudTransition transition = new HudTransition();
   public static ButtonSetting showTracerLines;
   private final UI ui = new UI();
   private int scale = 2;

   public RadarModule(int key) {
      super("Radar", Category.render, key);
      instance = this;
   }

   @Override
   public void link() {
      showTracerLines = (ButtonSetting)ModuleManager.setting(this, "Show tracer lines");
   }

   @Override
   public void onUpdate() {
      this.scale = new ScaledResolution(mc).func_78325_e();
   }

   public static void renderHud() {
      if (instance != null) {
         instance.transition.render(instance.isEnabled(), instance::draw);
      }
   }

   private void draw() {
      ClickGuiModule.sync();
      boolean dispersion = false;
      if (HudBlur.texture() > 0 || Theme.hudDispersion()) {
         if (Theme.hudDispersion()) {
            Blur.prepare();
         }

         this.ui.begin();

         try {
            dispersion = this.ui.hudDispersion(5.0F, 70.0F, 100.0F, 100.0F, 8.0F, -15395557);
         } finally {
            this.ui.end();
         }
      }

      if (!dispersion) {
         Gui.func_73734_a(5, 70, 105, 170, 2097152000);
         Gui.func_73734_a(4, 69, 106, 70, -1);
         Gui.func_73734_a(4, 170, 106, 171, -1);
         Gui.func_73734_a(4, 70, 5, 170, -1);
         Gui.func_73734_a(105, 70, 106, 170, -1);
      }

      Render3D.circle(55.5, 122.0, 5.0, 3, -1);
      GL11.glPushMatrix();
      GL11.glEnable(3089);
      GL11.glScissor(5 * this.scale, mc.field_71440_d - this.scale * 170, 105 * this.scale - this.scale * 5, this.scale * 100);

      for (EntityPlayer p : mc.field_71441_e.field_73010_i) {
         if (p != mc.field_71439_g && p.field_70725_aQ == 0 && !BotCheck.isBot(p)) {
            double d = p.func_70068_e(mc.field_71439_g);
            if (d <= 360.0) {
               double d6 = p.field_70165_t - mc.field_71439_g.field_70165_t;
               double d7 = p.field_70161_v - mc.field_71439_g.field_70161_v;
               double d8 = Math.atan2(d6, d7) * (float) (180.0 / Math.PI);
               double d9 = (mc.field_71439_g.field_70177_z + d8) % 360.0;
               double d10 = d / 5.0;
               double d11 = d10 * Math.sin(Math.toRadians(d9));
               double d12 = d10 * Math.cos(Math.toRadians(d9));
               if (showTracerLines.isToggled()) {
                  GL11.glPushMatrix();
                  GL11.glEnable(3042);
                  GL11.glEnable(2848);
                  GL11.glDisable(2929);
                  GL11.glDisable(3553);
                  GL11.glBlendFunc(770, 771);
                  GL11.glEnable(3042);
                  GL11.glLineWidth(0.5F);
                  GL11.glColor3d(1.0, 1.0, 1.0);
                  GL11.glBegin(2);
                  GL11.glVertex2d(55.5, 122.0);
                  GL11.glVertex2d(55.5 - d11, 122.0 - d12);
                  GL11.glEnd();
                  GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
                  GL11.glDisable(3042);
                  GL11.glEnable(3553);
                  GL11.glEnable(2929);
                  GL11.glDisable(2848);
                  GL11.glDisable(3042);
                  GL11.glPopMatrix();
               }

               Render3D.circle(55.5 - d11, 122.0 - d12, 3.0, 4, Color.red.getRGB());
            }
         }
      }

      GL11.glDisable(3089);
      GL11.glPopMatrix();
   }
}
