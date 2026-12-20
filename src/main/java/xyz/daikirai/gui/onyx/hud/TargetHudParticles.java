package xyz.daikirai.gui.onyx.hud;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.render.UI;

public final class TargetHudParticles {
   private static final float MAX_AGE = 3000.0F;
   private static final float FADE_PER_MS = 0.055555556F;
   private static final int MAX = 260;
   private static final float SPEED_MIN = 0.18F;
   private static final float SPEED_MAX = 0.4F;
   private static final float FAST_SHARE = 0.86F;
   private static final float SLOW_SHARE = 0.14F;
   private static final float FAST_TAU = 95.0F;
   private static final float SLOW_TAU = 780.0F;
   private static final float GLOW_SCALE = 1.15F;
   private static final float GLOW_PAD = 2.2F;
   private static final float GLOW_STRENGTH = 0.4F;
   private static final int SEGMENTS = 14;
   private final List<TargetHudParticles.Particle> particles = new ArrayList<>();
   private final Random random = new Random();

   public void burst(float x, float y, int count, float force, int accent, int accentAlt) {
      for (int i = 0; i < count && this.particles.size() < 260; i++) {
         TargetHudParticles.Particle particle = new TargetHudParticles.Particle();
         particle.x = x;
         particle.y = y;
         float angle = this.random.nextFloat() * (float) (Math.PI * 2);
         float speed = (0.18F + this.random.nextFloat() * 0.22F) * force;
         float cos = (float)Math.cos(angle) * speed;
         float sin = (float)Math.sin(angle) * speed;
         particle.vxFast = cos * 0.86F;
         particle.vyFast = sin * 0.86F;
         particle.vxSlow = cos * 0.14F;
         particle.vySlow = sin * 0.14F;
         particle.size = 2.0F + this.random.nextFloat() * 2.4F;
         particle.color = TargetHud.mixSrgb(accent, accentAlt, this.random.nextFloat());
         particle.alpha = 40.0F + this.random.nextFloat() * 215.0F;
         this.particles.add(particle);
      }
   }

   public void update(float deltaMs) {
      if (!this.particles.isEmpty()) {
         float ms = Material.clamp(deltaMs, 0.0F, 100.0F);
         float fastDecay = (float)Math.exp(-ms / 95.0F);
         float slowDecay = (float)Math.exp(-ms / 780.0F);
         float fastTravel = 95.0F * (1.0F - fastDecay);
         float slowTravel = 780.0F * (1.0F - slowDecay);
         Iterator<TargetHudParticles.Particle> iterator = this.particles.iterator();

         while (iterator.hasNext()) {
            TargetHudParticles.Particle particle = iterator.next();
            TargetHudParticles.Particle var9 = particle;
            var9.x = var9.x + (particle.vxFast * fastTravel + particle.vxSlow * slowTravel);
            var9 = particle;
            var9.y = var9.y + (particle.vyFast * fastTravel + particle.vySlow * slowTravel);
            var9 = particle;
            var9.vxFast = var9.vxFast * fastDecay;
            var9 = particle;
            var9.vyFast = var9.vyFast * fastDecay;
            var9 = particle;
            var9.vxSlow = var9.vxSlow * slowDecay;
            var9 = particle;
            var9.vySlow = var9.vySlow * slowDecay;
            var9 = particle;
            var9.alpha = var9.alpha - ms * 0.055555556F;
            var9 = particle;
            var9.age = var9.age + ms;
            if (particle.alpha <= 0.0F || particle.age >= 3000.0F) {
               iterator.remove();
            }
         }
      }
   }

   public void render(UI ui) {
      float alphaScale = ui.alpha();
      if (!this.particles.isEmpty() && !(alphaScale <= 0.0F)) {
         for (TargetHudParticles.Particle particle : this.particles) {
            float alpha = Material.clamp(particle.alpha / 255.0F, 0.0F, 1.0F);
            if (!(alpha <= 0.0F)) {
               ui.circle(particle.x + particle.size / 2.0F, particle.y + particle.size / 2.0F, particle.size / 2.0F, Material.withAlpha(particle.color, alpha));
            }
         }

         beginGlow();

         try {
            for (TargetHudParticles.Particle particle : this.particles) {
               float alpha = Material.clamp(particle.alpha / 255.0F, 0.0F, 1.0F) * alphaScale;
               if (alpha > 0.0F) {
                  glow(particle.x + particle.size / 2.0F, particle.y + particle.size / 2.0F, particle.size * 1.15F + 2.2F, particle.color, alpha * 0.4F);
               }
            }
         } finally {
            GL11.glPopAttrib();
         }
      }
   }

   public void clear() {
      this.particles.clear();
   }

   public static void halo(float centerX, float centerY, float radius, int color, float alpha) {
      if (!(radius <= 0.0F) && !(alpha <= 0.0F)) {
         beginGlow();

         try {
            glow(centerX, centerY, radius, color, alpha);
         } finally {
            GL11.glPopAttrib();
         }
      }
   }

   private static void beginGlow() {
      GL11.glPushAttrib(24641);
      GL11.glEnable(3042);
      GL11.glDisable(3553);
      GL11.glDisable(2896);
      GL11.glDisable(2884);
      GL11.glShadeModel(7425);
      GL11.glBlendFunc(770, 1);
   }

   private static void glow(float centerX, float centerY, float radius, int color, float alpha) {
      float r = (color >> 16 & 0xFF) / 255.0F;
      float g = (color >> 8 & 0xFF) / 255.0F;
      float b = (color & 0xFF) / 255.0F;
      float inner = radius * 0.3F;
      float middle = radius * 0.66F;
      float innerAlpha = alpha * 0.62F;
      float middleAlpha = alpha * 0.2F;
      GL11.glBegin(6);
      GL11.glColor4f(r, g, b, alpha);
      GL11.glVertex2f(centerX, centerY);

      for (int i = 0; i <= 14; i++) {
         double angle = (Math.PI * 2) * i / 14.0;
         GL11.glColor4f(r, g, b, innerAlpha);
         GL11.glVertex2f(centerX + (float)Math.cos(angle) * inner, centerY + (float)Math.sin(angle) * inner);
      }

      GL11.glEnd();
      ring(centerX, centerY, inner, middle, innerAlpha, middleAlpha, r, g, b);
      ring(centerX, centerY, middle, radius, middleAlpha, 0.0F, r, g, b);
      GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
   }

   private static void ring(float centerX, float centerY, float from, float to, float fromAlpha, float toAlpha, float r, float g, float b) {
      GL11.glBegin(5);

      for (int i = 0; i <= 14; i++) {
         double angle = (Math.PI * 2) * i / 14.0;
         float cs = (float)Math.cos(angle);
         float sn = (float)Math.sin(angle);
         GL11.glColor4f(r, g, b, fromAlpha);
         GL11.glVertex2f(centerX + cs * from, centerY + sn * from);
         GL11.glColor4f(r, g, b, toAlpha);
         GL11.glVertex2f(centerX + cs * to, centerY + sn * to);
      }

      GL11.glEnd();
   }

   private static final class Particle {
      private float x;
      private float y;
      private float vxFast;
      private float vyFast;
      private float vxSlow;
      private float vySlow;
      private float size;
      private float alpha;
      private float age;
      private int color;

      private Particle() {
      }
   }
}
