package xyz.daikirai.module.other;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.client.Chat;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.MathUtils;
import xyz.daikirai.util.PlayerUtils;

public class HitParticlesModule extends Module {
   public static SliderSetting intensity;
   public static SliderSetting primary;
   public static SliderSetting secondary;
   public static ButtonSetting disableReachHits;
   public static ButtonSetting playersOnly;
   public static ButtonSetting weaponOnly;
   private static HitParticlesModule.Type primaryType = HitParticlesModule.Type.SHARPNESS;
   private static HitParticlesModule.Type secondaryType = HitParticlesModule.Type.DISABLED;
   private static final HitParticlesModule.Particle[] POOL = new HitParticlesModule.Particle[100];
   private static int alive;
   private static int next;

   public HitParticlesModule(int key) {
      super("Hit Particles", Category.other, key);
   }

   @Override
   public void link() {
      intensity = (SliderSetting)ModuleManager.setting(this, "Intensity");
      primary = (SliderSetting)ModuleManager.setting(this, "Primary");
      secondary = (SliderSetting)ModuleManager.setting(this, "Secondary");
      disableReachHits = (ButtonSetting)ModuleManager.setting(this, "Disable reach hits");
      playersOnly = (ButtonSetting)ModuleManager.setting(this, "Players only");
      weaponOnly = (ButtonSetting)ModuleManager.setting(this, "Weapon only");
   }

   private static boolean heldSharpness() {
      ItemStack s = Minecraft.func_71410_x().field_71439_g.func_70694_bm();
      return s != null && EnchantmentHelper.func_77506_a(Enchantment.field_180314_l.field_77352_x, s) > 0;
   }

   @Override
   public void guiUpdate() {
      primaryType = HitParticlesModule.Type.values()[(int)primary.getInput() + 1];
      secondaryType = HitParticlesModule.Type.values()[(int)secondary.getInput()];
   }

   @SubscribeEvent
   public void onAttack(AttackEntityEvent e) {
      if (Chat.inWorld() && e.entityPlayer.field_70170_p.field_72995_K) {
         onHit(e.target);
      }
   }

   private static void onHit(Entity entity) {
      Minecraft mc = Minecraft.func_71410_x();
      if (entity instanceof EntityLivingBase) {
         if (((EntityLivingBase)entity).field_70725_aQ == 0) {
            if (!playersOnly.enabled || entity instanceof EntityPlayer) {
               if (!weaponOnly.enabled || PlayerUtils.holdingWeapon()) {
                  if (disableReachHits.enabled && mc.field_71476_x != null) {
                     Vec3 eyes = mc.func_175606_aa().func_174824_e(1.0F);
                     double reach = mc.field_71442_b.func_78749_i() ? 6.0 : 3.0;
                     if (mc.field_71476_x.field_72307_f.func_72438_d(eyes) > reach) {
                        return;
                     }
                  }

                  int n = (int)intensity.getInput();
                  primaryType.generate(entity, n);
                  if (secondaryType != HitParticlesModule.Type.DISABLED) {
                     secondaryType.generate(entity, n);
                  }
               }
            }
         }
      }
   }

   private static void burst(Entity entity, EnumParticleTypes type, int n, double radius, double speed) {
      Minecraft mc = Minecraft.func_71410_x();
      double x = entity.field_70165_t;
      double y = entity.func_174813_aQ().field_72338_b + entity.field_70131_O / 2.0F + 1.0 * entity.field_70131_O / 4.0;
      double z = entity.field_70161_v;

      for (int i = 0; i < n; i++) {
         double dx = mc.field_71441_e.field_73012_v.nextDouble() * 2.0 - 1.0;
         double dz;
         double dy;
         double len = Math.sqrt(
            dx * dx + (dy = mc.field_71441_e.field_73012_v.nextDouble() * 2.0 - 1.0) * dy + (dz = mc.field_71441_e.field_73012_v.nextDouble() * 2.0 - 1.0) * dz
         );
         if (!(len < 1.0E-4)) {
            double var23;
            double var24;
            double var25;
            mc.field_71441_e
               .func_175688_a(
                  type,
                  x + (var25 = dx / len) * radius,
                  y + (var24 = dy / len) * radius,
                  z + (var23 = dz / len) * radius,
                  var25 * speed,
                  var24 * speed,
                  var23 * speed,
                  new int[0]
               );
         }
      }
   }

   private static void spawnCute(Entity entity, int n) {
      Minecraft mc = Minecraft.func_71410_x();
      int count = 5 + n - 1;
      double x = entity.field_70165_t;
      double y = entity.func_174813_aQ().field_72338_b;
      double z = entity.field_70161_v;
      double h = entity.field_70131_O * 1.2;
      Entity view = mc.func_175606_aa();
      double dx = view.field_70165_t - x;
      double dy = view.field_70163_u + view.func_70047_e() - y;
      double dz;
      double sq = dx * dx + dy * dy + (dz = view.field_70161_v - z) * dz;
      if (sq > 1.0E-6) {
         double inv = 1.0 / Math.sqrt(sq);
         dx *= inv;
         dy *= inv;
         dz *= inv;
      } else {
         dz = 0.0;
         dy = 0.0;
         dx = 0.0;
      }

      long now = System.currentTimeMillis();

      for (int i = 0; i < count; i++) {
         HitParticlesModule.Particle p = take();
         p.x = x + (MathUtils.RANDOM.nextDouble() - 0.5) * 1.5;
         p.y = y + MathUtils.RANDOM.nextDouble() * h;
         p.z = z + (MathUtils.RANDOM.nextDouble() - 0.5) * 1.5;
         double yaw = MathUtils.RANDOM.nextDouble() * Math.PI * 2.0;
         double pitch = MathUtils.RANDOM.nextDouble() * Math.PI - (Math.PI / 2);
         double speed = (0.3 + MathUtils.RANDOM.nextDouble() * 0.7) * 1.0;
         double c = Math.cos(pitch);
         double rx = c * Math.cos(yaw) * speed;
         double ry = Math.sin(pitch) * speed;
         double rz = c * Math.sin(yaw) * speed;
         double rest = 0.4;
         p.vx = rx * rest + dx * speed * 0.6;
         p.vy = ry * rest + dy * speed * 0.6 + 0.1;
         p.vz = rz * rest + dz * speed * 0.6;
         p.size = (float)(0.15 * (0.5 + MathUtils.RANDOM.nextDouble()));
         p.shape = randomShape();
         p.born = now;
         revive(p);
      }
   }

   private static byte randomShape() {
      int n = MathUtils.RANDOM.nextInt(5);
      if (n <= 1) {
         return 0;
      } else if (n == 2) {
         return 1;
      } else {
         return (byte)(n == 3 ? 2 : 3);
      }
   }

   private static HitParticlesModule.Particle take() {
      for (int i = 0; i < POOL.length; i++) {
         int idx = next++;
         if (next >= POOL.length) {
            next = 0;
         }

         HitParticlesModule.Particle p = POOL[idx];
         if (!p.alive) {
            return p;
         }
      }

      HitParticlesModule.Particle oldest = POOL[0];

      for (int n = 1; n < POOL.length; n++) {
         HitParticlesModule.Particle p = POOL[n];
         if (p.born < oldest.born) {
            oldest = p;
         }
      }

      return oldest;
   }

   private static void revive(HitParticlesModule.Particle p) {
      if (!p.alive) {
         alive++;
      }

      p.alive = true;
   }

   private static void kill(HitParticlesModule.Particle p) {
      if (p.alive) {
         p.alive = false;
         if (alive > 0) {
            alive--;
         }
      }
   }

   @SubscribeEvent
   public void onRenderWorld(RenderWorldLastEvent e) {
      Minecraft mc = Minecraft.func_71410_x();
      if (alive > 0 && Chat.inWorld()) {
         long now = System.currentTimeMillis();
         RenderManager rm = mc.func_175598_ae();
         GlStateManager.func_179094_E();
         GlStateManager.func_179090_x();
         GlStateManager.func_179147_l();
         GlStateManager.func_179120_a(770, 771, 1, 0);
         GlStateManager.func_179129_p();
         GL11.glEnable(2848);
         GL11.glHint(3154, 4353);
         GL11.glLineWidth(2.0F);

         for (int i = 0; i < POOL.length; i++) {
            HitParticlesModule.Particle p = POOL[i];
            if (p.alive) {
               long age = now - p.born;
               if (age > 700L) {
                  kill(p);
               } else {
                  double life = age / 700.0;
                  double t = age * 0.001;
                  double px = p.x + p.vx * t;
                  double py = p.y + p.vy * t - 0.8 * t * t;
                  double pz = p.z + p.vz * t;
                  px += Math.sin(age * 0.002 + i * 1.7) * 0.05;
                  pz += Math.cos(age * 0.0015 + i * 2.3) * 0.05;
                  float alpha;
                  if (life < 0.1) {
                     double d = life * 10.0;
                     d = d * d * (3.0 - 2.0 * d);
                     alpha = (float)(0.1 + 0.9 * d);
                  } else if (life > 0.7) {
                     double d = (life - 0.7) / 0.3;
                     d = d * d * (3.0 - 2.0 * d);
                     alpha = (float)(1.0 - 0.9 * d);
                  } else {
                     alpha = 1.0F;
                  }

                  double rx = px - rm.field_78730_l;
                  double ry = py - rm.field_78731_m;
                  double rz = pz - rm.field_78728_n;
                  float b;
                  float g;
                  float r;
                  switch (i & 3) {
                     case 0:
                        r = 1.0F;
                        g = 0.45F;
                        b = 0.7F;
                        break;
                     case 1:
                        r = 1.0F;
                        g = 0.6F;
                        b = 0.8F;
                        break;
                     case 2:
                        r = 0.92F;
                        g = 0.5F;
                        b = 0.9F;
                        break;
                     default:
                        r = 1.0F;
                        g = 0.75F;
                        b = 0.88F;
                  }

                  float size = p.size * alpha;
                  GlStateManager.func_179094_E();
                  GlStateManager.func_179137_b(rx, ry, rz);
                  GlStateManager.func_179114_b(-rm.field_78735_i, 0.0F, 1.0F, 0.0F);
                  GlStateManager.func_179114_b(rm.field_78732_j, 1.0F, 0.0F, 0.0F);
                  GlStateManager.func_179114_b((float)(t * 40.0 + i * 60.0), 0.0F, 0.0F, 1.0F);
                  switch (p.shape) {
                     case 0:
                        heart(size, alpha, r, g, b);
                        break;
                     case 1:
                        star(size, alpha, r, g, b);
                        break;
                     case 2:
                        circle(size, alpha, r, g, b);
                        break;
                     case 3:
                        diamond(size, alpha, r, g, b);
                  }

                  GlStateManager.func_179121_F();
               }
            }
         }

         GL11.glDisable(2848);
         GlStateManager.func_179089_o();
         GlStateManager.func_179084_k();
         GlStateManager.func_179098_w();
         GlStateManager.func_179121_F();
         GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
      }
   }

   private static void heart(double d, float a, float r, float g, float b) {
      double s = d / 16.0;
      heartLine(s * 1.2, a * 0.125F, r, g, b);
      heartLine(s * 1.1, a * 0.25F, r, g, b);
      heartLine(s, a * 0.9F, r, g, b);
   }

   private static void heartLine(double d, float a, float r, float g, float b) {
      GlStateManager.func_179131_c(r, g, b, a);
      GL11.glBegin(3);

      for (int i = 0; i <= 20; i++) {
         double t = i * (Math.PI / 10);
         double sin = Math.sin(t);
         double x = 16.0 * sin * sin * sin * d;
         double y = (13.0 * Math.cos(t) - 5.0 * Math.cos(2.0 * t) - 2.0 * Math.cos(3.0 * t) - Math.cos(4.0 * t)) * d;
         GL11.glVertex3d(x, y, 0.0);
      }

      GL11.glEnd();
   }

   private static void star(double d, float a, float r, float g, float b) {
      double s = d / 16.0;
      starLine(s * 1.2, a * 0.125F, r, g, b);
      starLine(s * 1.1, a * 0.25F, r, g, b);
      starLine(s, a * 0.9F, r, g, b);
   }

   private static void starLine(double d, float a, float r, float g, float b) {
      GlStateManager.func_179131_c(r, g, b, a);
      GL11.glBegin(3);

      for (int i = 0; i <= 8; i++) {
         double t = i * (Math.PI / 4) - (Math.PI / 2);
         double len = (i & 1) == 0 ? 12.0 : 5.0;
         GL11.glVertex3d(Math.cos(t) * len * d, Math.sin(t) * len * d, 0.0);
      }

      GL11.glEnd();
   }

   private static void circle(double d, float a, float r, float g, float b) {
      double s = d / 16.0;
      circleFill(s * 1.3, a * 0.125F, r, g, b);
      circleFill(s * 1.15, a * 0.25F, r, g, b);
      circleFill(s, a * 0.9F, r, g, b);
   }

   private static void circleFill(double d, float a, float r, float g, float b) {
      GlStateManager.func_179131_c(r, g, b, a);
      GL11.glBegin(6);
      GL11.glVertex3d(0.0, 0.0, 0.0);

      for (int i = 0; i <= 8; i++) {
         double t = i * (Math.PI / 4);
         GL11.glVertex3d(Math.cos(t) * 8.0 * d, Math.sin(t) * 8.0 * d, 0.0);
      }

      GL11.glEnd();
   }

   private static void diamond(double d, float a, float r, float g, float b) {
      double s = d / 16.0;
      diamondLine(s * 1.2, a * 0.125F, r, g, b);
      diamondLine(s * 1.1, a * 0.25F, r, g, b);
      diamondLine(s, a * 0.9F, r, g, b);
   }

   private static void diamondLine(double d, float a, float r, float g, float b) {
      GlStateManager.func_179131_c(r, g, b, a);
      GL11.glBegin(3);
      GL11.glVertex3d(0.0, 14.0 * d, 0.0);
      GL11.glVertex3d(8.0 * d, 0.0, 0.0);
      GL11.glVertex3d(0.0, -14.0 * d, 0.0);
      GL11.glVertex3d(-8.0 * d, 0.0, 0.0);
      GL11.glVertex3d(0.0, 14.0 * d, 0.0);
      GL11.glEnd();
   }

   @Override
   public void onDisable() {
      if (alive > 0) {
         for (HitParticlesModule.Particle p : POOL) {
            p.alive = false;
         }

         alive = 0;
         next = 0;
      }
   }

   static {
      for (int i = 0; i < POOL.length; i++) {
         POOL[i] = new HitParticlesModule.Particle();
      }
   }

   private static final class Particle {
      byte shape;
      double x;
      double y;
      double z;
      double vx;
      double vy;
      double vz;
      float size;
      boolean alive;
      long born;

      private Particle() {
      }
   }

   public enum Type {
      DISABLED(null, false, 0, 0.0, 0.0),
      CRITICALS(EnumParticleTypes.CRIT, true, 0, 0.0, 0.0),
      CUTE(null, false, 0, 0.0, 0.0),
      ENCHANTMENT_TABLE(EnumParticleTypes.ENCHANTMENT_TABLE, false, 6, 0.5, 0.8),
      REDSTONE(EnumParticleTypes.REDSTONE, false, 6, 0.8, 0.1),
      SHARPNESS(EnumParticleTypes.CRIT_MAGIC, true, 0, 0.0, 0.0),
      SMOKE(EnumParticleTypes.SMOKE_NORMAL, false, 6, 0.4, 0.1),
      SMOKE_LARGE(EnumParticleTypes.SMOKE_LARGE, false, 6, 0.4, 0.1),
      SPARKS(EnumParticleTypes.FIREWORKS_SPARK, false, 6, 0.4, 0.1);

      final EnumParticleTypes particle;
      final boolean emitter;
      final int count;
      final double radius;
      final double speed;

      Type(EnumParticleTypes particle, boolean emitter, int count, double radius, double speed) {
         this.particle = particle;
         this.emitter = emitter;
         this.count = count;
         this.radius = radius;
         this.speed = speed;
      }

      void generate(Entity entity, int n) {
         if (this.emitter) {
            if (this == SHARPNESS && entity instanceof EntityPlayer && HitParticlesModule.heldSharpness()) {
               n--;
            }

            for (int i = 0; i < n; i++) {
               Minecraft.func_71410_x().field_71452_i.func_178926_a(entity, this.particle);
            }
         } else if (this == CUTE) {
            HitParticlesModule.spawnCute(entity, n);
         } else {
            HitParticlesModule.burst(entity, this.particle, this.count * n, this.radius, this.speed);
         }
      }
   }
}
