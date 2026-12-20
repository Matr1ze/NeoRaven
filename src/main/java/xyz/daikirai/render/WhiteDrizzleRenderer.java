package xyz.daikirai.render;

import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.EntityRainFX;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import xyz.daikirai.module.render.RainReflectionsModule;

public final class WhiteDrizzleRenderer {
   private static final int RADIUS = 10;
   private static final int HEIGHT = 20;
   private ResourceLocation texture;
   private double viewX;
   private double viewY;
   private double viewZ;
   private double time;
   private double windX;
   private double windZ;
   private double velocityX;
   private double velocityZ;
   private double opacity;
   private double length;
   private int count;
   private int blockX;
   private int blockZ;
   private int skyLight;
   private int blockLight;
   private boolean bound;
   private boolean hasColumn;
   private boolean pending;

   public static void splash(World world, double x, double y, double z) {
      if (Math.random() < 0.25) {
         Minecraft.func_71410_x().field_71452_i.func_78873_a(new WhiteDrizzleRenderer.Splash(world, x, y, z));
         RainReflectionsModule.splash(world, x, y, z);
      }
   }

   public WhiteDrizzleRenderer begin(float partialTicks, double density, double opacity, double length, double breeze) {
      Minecraft mc = Minecraft.func_71410_x();
      Entity view = mc.func_175606_aa();
      if (view != null && mc.field_71441_e != null) {
         float strength = mc.field_71441_e.func_72867_j(partialTicks);
         if (strength <= 0.0F) {
            return null;
         }

         this.viewX = view.field_70142_S + (view.field_70165_t - view.field_70142_S) * partialTicks;
         this.viewY = view.field_70137_T + (view.field_70163_u - view.field_70137_T) * partialTicks + view.func_70047_e();
         this.viewZ = view.field_70136_U + (view.field_70161_v - view.field_70136_U) * partialTicks;
         this.time = ((double)view.field_70173_aa + partialTicks) / 20.0;
         this.opacity = opacity * strength;
         this.length = length;
         this.count = (int)Math.round(30.0 * density);
         this.windX = 0.16 * breeze * Math.sin(2.1 * this.time);
         this.windZ = 0.14 * breeze * Math.sin(1.7 * this.time + 1.0);
         this.velocityX = 0.16 * breeze * 2.1 * Math.cos(2.1 * this.time);
         this.velocityZ = 0.14 * breeze * 1.7 * Math.cos(1.7 * this.time + 1.0);
         return this;
      } else {
         return null;
      }
   }

   public void startBatch() {
      this.endBatch();
      this.hasColumn = false;
   }

   public void endBatch() {
      if (this.bound) {
         GlStateManager.func_179092_a(516, 0.1F);
         this.bound = false;
      }
   }

   public void column(BlockPos pos, int light) {
      this.blockX = pos.func_177958_n();
      this.blockZ = pos.func_177952_p();
      this.skyLight = light >>> 16;
      this.blockLight = Math.max(176, light & 65535);
      this.hasColumn = this.pending = true;
   }

   public boolean hasColumn() {
      return this.hasColumn;
   }

   public WorldRenderer vertex(WorldRenderer buffer, double bottom) {
      if (this.pending) {
         this.pending = false;
         if (!this.bound) {
            TextureManager textures = Minecraft.func_71410_x().func_110434_K();
            if (this.texture == null) {
               this.texture = textures.func_110578_a("drizzle", streak());
            }

            textures.func_110577_a(this.texture);
            GlStateManager.func_179092_a(516, 0.008F);
            this.bound = true;
         }

         this.drawColumn(buffer, bottom);
      }

      return buffer.func_181662_b(this.blockX, 0.0, this.blockZ);
   }

   private void drawColumn(WorldRenderer buffer, double bottom) {
      double dx = this.blockX + 0.5 - this.viewX;
      double dz = this.blockZ + 0.5 - this.viewZ;
      if (!(dx * dx + dz * dz > 121.0) && !(bottom > this.viewY + 10.0)) {
         int seed = this.blockX * 73428767 ^ this.blockZ * 912931;

         for (int i = 0; i < this.count; i++) {
            WhiteDrizzleRenderer.Strand drop = WhiteDrizzleRenderer.Strand.SAMPLES[seed + i & WhiteDrizzleRenderer.Strand.SAMPLES.length - 1];
            double y = drop.phase - drop.speed * this.time;
            double size = this.length * drop.size;
            y -= 20.0 * Math.floor((y - this.viewY) / 20.0 + 0.5);
            if (!(y + size <= bottom)) {
               double driftX = 3.0 * drop.x * (1.0 - drop.x);
               double driftZ = 3.0 * drop.z * (1.0 - drop.z);
               double x = this.blockX + drop.x + this.windX * driftX;
               double z = this.blockZ + drop.z + this.windZ * driftZ;
               double rx = x - this.viewX;
               double rz = z - this.viewZ;
               double radial = Math.sqrt(rx * rx + rz * rz);
               if (!(radial < 0.7) && !(radial >= 10.0)) {
                  double fade = Math.min(1.0, (radial - 0.7) / 1.5) * (1.0 - radial * radial / 100.0);
                  fade *= Math.min(1.0, (10.0 - Math.abs(y - this.viewY)) * 0.5);
                  float alpha = (float)(this.opacity * fade * drop.brightness);
                  if (!(alpha < 0.01F)) {
                     double width = (0.009 + 0.0014 * radial) / radial;
                     double wx = -rz * width;
                     double wz = rx * width;
                     double clipped = Math.max(0.0, bottom - y);
                     double sx = this.velocityX * driftX / drop.speed;
                     double sz = this.velocityZ * driftZ / drop.speed;
                     double lowX = x - clipped * sx;
                     double lowZ = z - clipped * sz;
                     double highX = x - size * sx;
                     double highZ = z - size * sz;
                     double v = clipped / size;
                     buffer.func_181662_b(lowX - wx, y + clipped, lowZ - wz)
                        .func_181673_a(0.0, v)
                        .func_181666_a(1.0F, 1.0F, 1.0F, alpha)
                        .func_181671_a(this.skyLight, this.blockLight)
                        .func_181675_d();
                     buffer.func_181662_b(lowX + wx, y + clipped, lowZ + wz)
                        .func_181673_a(1.0, v)
                        .func_181666_a(1.0F, 1.0F, 1.0F, alpha)
                        .func_181671_a(this.skyLight, this.blockLight)
                        .func_181675_d();
                     buffer.func_181662_b(highX + wx, y + size, highZ + wz)
                        .func_181673_a(1.0, 1.0)
                        .func_181666_a(1.0F, 1.0F, 1.0F, alpha)
                        .func_181671_a(this.skyLight, this.blockLight)
                        .func_181675_d();
                     buffer.func_181662_b(highX - wx, y + size, highZ - wz)
                        .func_181673_a(0.0, 1.0)
                        .func_181666_a(1.0F, 1.0F, 1.0F, alpha)
                        .func_181671_a(this.skyLight, this.blockLight)
                        .func_181675_d();
                  }
               }
            }
         }
      }
   }

   private static DynamicTexture streak() {
      DynamicTexture texture = new DynamicTexture(16, 64);
      int[] pixels = texture.func_110565_c();

      for (int y = 0; y < 64; y++) {
         double t = y / 63.0;
         double alpha = Math.min(1.0, t * 10.0) * Math.pow(1.0 - t, 0.75);

         for (int x = 0; x < 16; x++) {
            double r = (x - 7.5) / (3.6 - 1.8 * t);
            int a = (int)Math.round(255.0 * alpha * Math.exp(-r * r));
            pixels[y * 16 + x] = a << 24 | 16777215;
         }
      }

      texture.func_110564_a();
      texture.func_174936_b(true, false);
      return texture;
   }

   private static final class Splash extends EntityRainFX {
      Splash(World world, double x, double y, double z) {
         super(world, x, y, z);
         this.func_70536_a(5);
         this.field_82339_as = 0.42F;
         this.field_70544_f = 0.34F;
         this.field_70181_x *= 0.65;
      }
   }

   private static final class Strand {
      static final WhiteDrizzleRenderer.Strand[] SAMPLES = new WhiteDrizzleRenderer.Strand[4096];
      final double x;
      final double z;
      final double speed;
      final double phase;
      final double size;
      final double brightness;

      Strand(Random random) {
         this.x = random.nextDouble();
         this.z = random.nextDouble();
         this.speed = 4.7 + 2.9 * random.nextDouble();
         this.phase = 20.0 * random.nextDouble();
         this.size = 0.13 + 0.17 * random.nextDouble();
         this.brightness = 0.55 + 0.45 * random.nextDouble();
      }

      static {
         Random random = new Random(8753L);

         for (int i = 0; i < SAMPLES.length; i++) {
            SAMPLES[i] = new WhiteDrizzleRenderer.Strand(random);
         }
      }
   }
}
