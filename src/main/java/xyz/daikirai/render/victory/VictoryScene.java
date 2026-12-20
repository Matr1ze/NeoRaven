package xyz.daikirai.render.victory;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.render.WorldRenderState;

public final class VictoryScene {
   private static final Minecraft MC = Minecraft.func_71410_x();
   private static final double BEAT = 0.631578947368421;
   static final double DURATION = 19.0;
   private static final double RADIUS = 5.2;
   private static final double BOTTOM = 1.82;
   private static final double ENTRY_RADIUS = 1.35;
   private static final long ENTRY_DELAY = 850000000L;
   private static final int SECTORS = 128;
   private static final double[] COS = new double[129];
   private static final double[] SIN = new double[129];
   private Vec3 origin;
   private final ResourceLocation skin;
   private final VictoryPlayer player;
   private final long start;
   private Vec3 startingPosition;
   private Vec3 entry;
   private long enteredAt;
   private Vec3 departure;
   private float departureYaw;
   private EclipseSky eclipse;

   public VictoryScene(Vec3 origin, ResourceLocation skin, boolean slim, long start) {
      this.origin = origin;
      this.skin = skin;
      this.start = start;
      this.startingPosition = MC.field_71439_g.func_174791_d();
      this.player = new VictoryPlayer(
         slim, Math.toDegrees(Math.atan2(MC.field_71439_g.field_70165_t - origin.field_72450_a, MC.field_71439_g.field_70161_v - origin.field_72449_c)) - 130.0
      );
   }

   public void dispose() {
      if (this.eclipse != null) {
         this.eclipse.dispose();
      }
   }

   void prepareTransfer() {
      if (this.departure == null && MC.field_71439_g != null) {
         this.departure = MC.field_71439_g.func_174791_d();
         this.departureYaw = MC.field_71439_g.field_70177_z;
      }
   }

   public void resumeAfterTransfer() {
      if (this.departure != null) {
         float turn = MC.field_71439_g.field_70177_z - this.departureYaw;
         this.origin = this.moveAnchor(this.origin, turn);
         this.startingPosition = this.moveAnchor(this.startingPosition, turn);
         if (this.entry != null) {
            this.entry = this.moveAnchor(this.entry, turn);
         }

         if (this.eclipse != null) {
            this.eclipse.move(this.entry, turn);
         }

         this.departure = null;
      }
   }

   private Vec3 moveAnchor(Vec3 point, float turn) {
      Vec3 offset = point.func_178788_d(this.departure).func_178785_b((float)(-Math.toRadians(turn)));
      return MC.field_71439_g.func_174791_d().func_178787_e(offset);
   }

   public boolean finished(long now) {
      return this.eclipse != null ? this.eclipse.finished(now) : this.entry == null && (now - this.start) * 1.0E-9 >= 19.0;
   }

   public boolean checkEntry(long now) {
      if (this.eclipse != null || now - this.start < 1650000000L || this.finished(now)) {
         return false;
      }

      if (this.entry == null) {
         Vec3 feet = MC.field_71439_g.func_174791_d();
         if (feet.func_72436_e(this.startingPosition) < 0.09) {
            return false;
         } else {
            double dx = feet.field_72450_a - this.origin.field_72450_a;
            double dz = feet.field_72449_c - this.origin.field_72449_c;
            double dy = feet.field_72448_b + MC.field_71439_g.func_70047_e() - this.origin.field_72448_b - 1.82 - 5.2;
            double entryRadius = 5.7;
            double horizontal = dx * dx + dz * dz;
            if (!(horizontal > 1.8225000000000002) && !(horizontal + dy * dy > entryRadius * entryRadius)) {
               this.enteredAt = now;
               this.entry = feet;
               return false;
            } else {
               return false;
            }
         }
      } else {
         if (now - this.enteredAt < 850000000L) {
            return false;
         }

         this.eclipse = new EclipseSky(now, MC.field_71439_g.field_70177_z, this.entry);
         return true;
      }
   }

   public void render(long now, boolean showGiant) {
      if (this.eclipse != null) {
         this.eclipse.render(now, showGiant);
      } else {
         double time = (now - this.start) * 1.0E-9;
         if (!(time < 0.0) && !(time >= 19.0)) {
            double fade = 1.0 - smooth(18.7, 19.0, time);
            double strike = smooth(0.91, 1.01, time) * (1.0 - smooth(1.07, 1.39, time));
            double lift = smooth(0.82, 1.52, time);
            double radius = 5.2 * (0.72 + 0.28 * smooth(0.0, 0.35, time));
            double height = radius + 1.82 + 0.9 * (1.0 - smooth(0.0, 0.32, time));
            RenderManager camera = MC.func_175598_ae();
            double x = this.origin.field_72450_a - camera.field_78730_l;
            double y = this.origin.field_72448_b - camera.field_78731_m;
            double z = this.origin.field_72449_c - camera.field_78728_n;
            double vertical = y + height - MC.func_175606_aa().func_70047_e();
            double distance = Math.sqrt(x * x + z * z + vertical * vertical);
            TextureManager textures = MC.func_110434_K();
            ITextureObject texture = textures.func_110581_b(this.skin);
            if (texture == null) {
               textures.func_110577_a(this.skin);
               texture = textures.func_110581_b(this.skin);
            }

            try (WorldRenderState ignored = new WorldRenderState(false)) {
               GL11.glTranslated(x, y, z);
               if (texture != null) {
                  this.player.render(texture.func_110552_b(), lift, strike, fade);
               }

               GL11.glTranslated(0.0, height, 0.0);
               GL11.glRotated(Math.toDegrees(Math.atan2(-x, -z)), 0.0, 1.0, 0.0);
               GL11.glPushMatrix();
               GL11.glRotated(Math.toDegrees(Math.atan2(vertical, Math.hypot(x, z))), 1.0, 0.0, 0.0);
               GL11.glScaled(radius, radius, radius);
               double visibility = smooth(0.95, 1.12, distance / radius) * smooth(0.0, 0.13, time) * fade;
               if (visibility > 0.0) {
                  orb(time, radius / distance, visibility, strike);
               }

               GL11.glPopMatrix();
               if (strike > 0.0) {
                  Lightning.strike(time, height, strike);
               }
            }
         }
      }
   }

   private static void orb(double time, double tangent, double alpha, double strike) {
      double projected = 1.0 / Math.sqrt(Math.max(0.16, 1.0 - tangent * tangent));
      double beats = (time - 1.645) / 0.631578947368421;
      double phase = beats - Math.floor(beats);
      double crescendo = smooth(3.8, 6.25, time);
      double pulse = beats < 0.0 ? 0.0 : Math.exp(-phase * 5.0);
      double power = 0.12 * strike + 0.18 * pulse + crescendo * (0.18 + 0.09 * Math.cos(phase * 4.0 * Math.PI));
      sphere(tangent, alpha, power);
      GL11.glScaled(projected, projected, projected);
      GL11.glBlendFunc(770, 1);
      if (time > 1.24) {
         double reveal = smooth(1.24, 1.76, time);
         lattice(time, alpha * reveal);
         if (beats >= 0.0) {
            Lightning.burst(beats, crescendo, alpha);
         }

         double scale = (0.201 + 0.047 * pulse + 0.046 * crescendo) * reveal;
         GL11.glScaled(scale, scale, scale);
         GL11.glRotated(-10.0 + 6.0 * Math.sin(time * 1.2), 0.0, 0.0, 1.0);
         GL11.glRotated((time - 1.78) * 57.0, 0.0, 1.0, 0.0);
         TrophyMark.draw(alpha * reveal, pulse);
      }
   }

   private static void sphere(double tangent, double alpha, double power) {
      double limit = Math.acos(Math.min(1.0, tangent));

      for (int ring = 0; ring < 24; ring++) {
         double a = limit * ring / 24.0;
         double b = limit * (ring + 1) / 24.0;
         double ra = Math.sin(a);
         double rb = Math.sin(b);
         double za = Math.cos(a);
         double zb = Math.cos(b);
         GL11.glBegin(8);

         for (int i = 0; i <= 128; i++) {
            shade(ring, alpha, power);
            GL11.glVertex3d(ra * COS[i], ra * SIN[i], za);
            shade(ring + 1, alpha, power);
            GL11.glVertex3d(rb * COS[i], rb * SIN[i], zb);
         }

         GL11.glEnd();
      }
   }

   private static void shade(int ring, double alpha, double power) {
      double rim = smooth(18.0, 24.0, ring);
      int base = WorldRenderState.mix(262919, 1578013, smooth(7.0, 22.0, ring));
      WorldRenderState.color(WorldRenderState.mix(base, 12095026, power * (0.86 - 0.5 * rim)), alpha * (0.92 - 0.13 * rim - 0.79 * smooth(20.0, 24.0, ring)));
   }

   private static void lattice(double time, double alpha) {
      GL11.glPushMatrix();
      GL11.glRotated(time * 2.5, 0.0, 0.0, 1.0);
      GL11.glLineWidth(1.0F);
      GL11.glBegin(1);

      for (int i = 0; i < 16; i++) {
         double a = i * Math.PI / 8.0;
         double b = a + (Math.PI / 8);
         double r = 0.73 + 0.045 * Math.sin(5.0 * a + time * 0.7);
         double next = 0.73 + 0.045 * Math.sin(5.0 * b + time * 0.7);
         double tip = a + 0.14 + 0.05 * Math.cos(3.0 * a);
         WorldRenderState.color(12863036, alpha * (0.28 + 0.12 * Math.cos(3.0 * a + time)));
         point(a, r);
         point(b, next);
         point(a, r);
         point(tip, 0.94);
         point(tip, 0.94);
         point(b, next);
         point(a, r);
         WorldRenderState.color(9580592, alpha * 0.05);
         point(a + 0.21, 0.55);
      }

      GL11.glEnd();
      GL11.glPopMatrix();
   }

   private static void point(double angle, double radius) {
      GL11.glVertex2d(Math.cos(angle) * radius, Math.sin(angle) * radius);
   }

   static double smooth(double from, double to, double time) {
      double t = Math.max(0.0, Math.min(1.0, (time - from) / (to - from)));
      return t * t * (3.0 - 2.0 * t);
   }

   static {
      for (int i = 0; i <= 128; i++) {
         COS[i] = Math.cos((Math.PI * 2) * i / 128.0);
         SIN[i] = Math.sin((Math.PI * 2) * i / 128.0);
      }
   }
}
