package xyz.daikirai.module.render;

import java.awt.Color;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.WorldRenderState;

public final class ChinaHatModule extends VisualModule {
   private final SliderSetting radius = this.slider("Radius", 0.65, 0.2, 3.0, 0.05, "");
   private final SliderSetting height = this.slider("Height", 0.35, 0.05, 1.5, 0.05, "");
   private final SliderSetting offset = this.slider("Offset", -0.02, -0.5, 1.5, 0.02, "");
   private final SliderSetting tilt = this.slider("Tilt", 100.0, 0.0, 100.0, 5.0, "%");
   private final SliderSetting colors = this.mode("Colors", 0, "Static", "Gradient", "Rainbow");
   private final ColorSetting color = this.color("Color", -10178561);
   private final ColorSetting second = this.color("Second color", -4949761, 36.0F);
   private final SliderSetting colorSpeed = this.slider("Color speed", 40.0, 0.0, 360.0, 5.0, " deg/s");
   private final SliderSetting opacity = this.slider("Opacity", 90.0, 5.0, 100.0, 5.0, "%");
   private final SliderSetting spinSpeed = this.slider("Spin speed", 65.0, 0.0, 360.0, 5.0, " deg/s");
   private final ButtonSetting glow = this.toggle("Glow", true);
   private final ButtonSetting trail = this.toggle("Trail", true);
   private final SliderSetting trailLength = this.slider("Trail length", 350.0, 20.0, 360.0, 10.0, " deg");
   private final ButtonSetting throughWalls = this.toggle("Through walls", false);
   private long last;
   private double spinPhase;
   private double colorPhase;

   public ChinaHatModule(int key) {
      super("ChinaHat", key);
   }

   @Override
   public void onEnable() {
      this.last = 0L;
      this.spinPhase = this.colorPhase = 0.0;
   }

   @Override
   public void onDisable() {
      this.last = 0L;
      this.spinPhase = this.colorPhase = 0.0;
   }

   @SubscribeEvent
   public void render(RenderWorldLastEvent event) {
      EntityPlayer player = mc.field_71439_g;
      if (mc.field_71441_e != null && player != null && mc.func_175606_aa() != null) {
         long now = System.nanoTime();
         double dt = this.last == 0L ? 0.0 : Math.min(0.25, (now - this.last) / 1.0E9);
         this.last = now;
         this.spinPhase = (this.spinPhase + Math.toRadians(this.spinSpeed.getInput()) * dt) % (Math.PI * 2);
         this.colorPhase = (this.colorPhase + Math.toRadians(this.colorSpeed.getInput()) * dt) % (Math.PI * 2);
         if (mc.field_71474_y.field_74320_O != 0 && player.func_70089_S()) {
            Vec3 p = WorldRenderState.position(player, event.partialTicks).func_178788_d(WorldRenderState.camera(event.partialTicks));
            float yaw = player.field_70758_at + MathHelper.func_76142_g(player.field_70759_as - player.field_70758_at) * event.partialTicks;
            float pitch = player.field_70127_C + MathHelper.func_76142_g(player.field_70125_A - player.field_70127_C) * event.partialTicks;

            try (WorldRenderState state = new WorldRenderState(this.throughWalls.isToggled())) {
               GL11.glTranslated(p.field_72450_a, p.field_72448_b + 1.5 - (player.func_70093_af() ? 0.22 : 0.0), p.field_72449_c);
               GL11.glRotatef(-yaw, 0.0F, 1.0F, 0.0F);
               GL11.glRotated(pitch * this.tilt.getInput() / 100.0, 1.0, 0.0, 0.0);
               GL11.glTranslated(0.0, player.field_70131_O + this.offset.getInput() - 1.5, 0.0);
               this.surface(false);
               if (this.trail.isToggled()) {
                  this.surface(true);
               }

               if (this.glow.isToggled()) {
                  this.halo();
               }

               GL11.glLineWidth(2.0F);
               GL11.glBegin(3);

               for (int i = 0; i <= 48; i++) {
                  this.vertex(i * Math.PI / 24.0, 0.0, 1.0, 0.0, 1.0, false);
               }

               GL11.glEnd();
               if (this.trail.isToggled()) {
                  GL11.glBegin(3);

                  for (int band = 0; band <= 8; band++) {
                     this.vertex(this.spinPhase, band / 8.0, 1.01, 0.012, 1.0, false);
                  }

                  GL11.glEnd();
               }
            }
         }
      } else {
         this.last = 0L;
      }
   }

   private void surface(boolean wake) {
      double span = Math.toRadians(this.trailLength.getInput());
      GL11.glBegin(7);

      for (int i = 0; i < 48; i++) {
         double a = wake ? this.spinPhase - span * i / 48.0 : i * Math.PI / 24.0;
         double b = wake ? this.spinPhase - span * (i + 1) / 48.0 : (i + 1) * Math.PI / 24.0;
         double alphaA = wake ? smooth(1.0 - i / 48.0) * 0.8 : 0.7;
         double alphaB = wake ? smooth(1.0 - (i + 1) / 48.0) * 0.8 : 0.7;

         for (int band = 0; band < 8; band++) {
            double t = band / 8.0;
            double next = (band + 1) / 8.0;
            double scale = wake ? 1.01 : 1.0;
            double lift = wake ? 0.012 : 0.0;
            this.vertex(a, t, scale, lift, alphaA, wake);
            this.vertex(a, next, scale, lift, alphaA, wake);
            this.vertex(b, next, scale, lift, alphaB, wake);
            this.vertex(b, t, scale, lift, alphaB, wake);
         }
      }

      GL11.glEnd();
   }

   private void halo() {
      GL11.glBlendFunc(770, 1);
      GL11.glBegin(7);

      for (int i = 0; i < 48; i++) {
         double a = i * Math.PI / 24.0;
         double b = (i + 1) * Math.PI / 24.0;
         this.vertex(a, 0.0, 1.0, 0.0, 0.22, false);
         this.vertex(b, 0.0, 1.0, 0.0, 0.22, false);
         this.vertex(b, 0.0, 1.07, 0.0, 0.0, false);
         this.vertex(a, 0.0, 1.07, 0.0, 0.0, false);
         this.vertex(a, 0.0, 1.0, 0.0, 0.22, false);
         this.vertex(b, 0.0, 1.0, 0.0, 0.22, false);
         this.vertex(b, 0.14, 1.0, 0.0, 0.0, false);
         this.vertex(a, 0.14, 1.0, 0.0, 0.0, false);
      }

      GL11.glEnd();
      GL11.glBlendFunc(770, 771);
   }

   private static double smooth(double t) {
      return t * t * (3.0 - 2.0 * t);
   }

   private int angularColor(double angle) {
      if (this.colors.getInput() == 1.0) {
         return WorldRenderState.mix(this.color.color(), this.second.color(), 0.5 - 0.5 * Math.cos(angle + this.colorPhase));
      } else if (this.colors.getInput() == 2.0) {
         int c = this.color.color();
         float[] hsv = Color.RGBtoHSB(c >> 16 & 0xFF, c >> 8 & 0xFF, c & 0xFF, null);
         return Color.HSBtoRGB(hsv[0] + (float)((angle + this.colorPhase) / (Math.PI * 2)), hsv[1], hsv[2]);
      } else {
         return this.color.color();
      }
   }

   private void vertex(double angle, double t, double scale, double lift, double alpha, boolean wake) {
      int c = this.angularColor(angle);
      if (wake) {
         c = WorldRenderState.mix(c, -1, 0.35 * alpha / 0.8);
      }

      WorldRenderState.color(c, this.opacity.getInput() / 100.0 * alpha);
      double r = this.radius.getInput() * (1.0 - t) * scale;
      double y = this.height.getInput() * (Math.pow(t, 1.35) + 0.12 * Math.pow(1.0 - t, 5.0) + lift);
      GL11.glVertex3d(r * Math.cos(angle), y, r * Math.sin(angle));
   }
}
