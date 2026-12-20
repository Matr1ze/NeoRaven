package xyz.daikirai.render;

import java.util.Arrays;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import xyz.daikirai.gui.onyx.render.Shader;

public final class RainSurface {
   private static final int STEPS = 12;
   private static final int DROPS = 8;
   private static final String[] RING_NAMES = new String[20];
   private static final String[] AMPLITUDE_NAMES = new String[20];
   private final Map<EntityPlayer, RainSurface.Footfall> players = new WeakHashMap<>();
   private final RainSurface.Ring[] rings = new RainSurface.Ring[20];
   private int stepIndex;
   private int dropIndex;
   private int tick;
   private float wetness;
   private World world;

   public void clear() {
      if (this.world != null) {
         this.world = null;
         this.players.clear();
         Arrays.fill(this.rings, null);
         this.wetness = 0.0F;
      }
   }

   public boolean wet() {
      return this.wetness > 0.001F;
   }

   public void tick(World current) {
      float rain = current.func_72867_j(1.0F);
      if (current != this.world) {
         this.clear();
         this.world = current;
         this.wetness = rain;
      }

      this.tick++;
      this.wetness = rain > this.wetness ? Math.min(rain, this.wetness + 0.008F) : Math.max(rain, this.wetness - 0.0025F);
      if (!this.wet()) {
         if (!this.players.isEmpty()) {
            this.players.clear();
         }
      } else {
         Entity camera = Minecraft.func_71410_x().func_175606_aa();
         if (camera != null) {
            for (EntityPlayer player : this.world.field_73010_i) {
               if (!player.func_175149_v() && !player.func_82150_aj() && !(player.func_70068_e(camera) > 1024.0)) {
                  RainSurface.Footfall foot = this.players.computeIfAbsent(player, RainSurface.Footfall::new);
                  double dx = player.field_70165_t - foot.x;
                  double dz = player.field_70161_v - foot.z;
                  double stride = Math.sqrt(dx * dx + dz * dz);
                  if (player.field_70122_E && !(stride > 2.0)) {
                     foot.distance += stride;
                     if (!foot.grounded || foot.distance >= 1.45) {
                        float radius = !foot.grounded ? 1.65F : (player.func_70051_ag() ? 1.1F : 0.82F);
                        this.rings[this.stepIndex] = new RainSurface.Ring(player.field_70165_t, player.field_70163_u, player.field_70161_v, this.tick, radius);
                        this.stepIndex = (this.stepIndex + 1) % 12;
                        foot.distance = 0.0;
                     }
                  } else {
                     foot.distance = 0.0;
                  }

                  foot.x = player.field_70165_t;
                  foot.z = player.field_70161_v;
                  foot.grounded = player.field_70122_E;
               } else {
                  this.players.remove(player);
               }
            }
         }
      }
   }

   public void splash(World source, double x, double y, double z) {
      if (source == this.world && this.wet() && !(Math.random() >= 0.03)) {
         this.rings[12 + this.dropIndex] = new RainSurface.Ring(x, y, z, this.tick, 0.38F);
         this.dropIndex = (this.dropIndex + 1) % 8;
      }
   }

   void upload(Shader shader, double eyeX, double eyeY, double eyeZ, float partial) {
      int count = 0;

      for (RainSurface.Ring ring : this.rings) {
         if (ring != null) {
            float age = (this.tick - ring.start + partial) / (ring.radius < 0.5F ? 10 : 18);
            if (!(age < 0.0F) && !(age >= 1.0F)) {
               shader.uniform4f(RING_NAMES[count], (float)(ring.x - eyeX), (float)(ring.y - eyeY), (float)(ring.z - eyeZ), ring.radius * age);
               shader.uniform1f(AMPLITUDE_NAMES[count], ring.radius * (1.0F - age) * (1.0F - age));
               count++;
            }
         }
      }

      shader.uniform1i("uRingCount", count);
      shader.uniform1f("uWetness", this.wetness);
   }

   static {
      for (int i = 0; i < RING_NAMES.length; i++) {
         RING_NAMES[i] = "uRing[" + i + "]";
         AMPLITUDE_NAMES[i] = "uAmplitude[" + i + "]";
      }
   }

   private static final class Footfall {
      double x;
      double z;
      double distance;
      boolean grounded;

      Footfall(EntityPlayer player) {
         this.x = player.field_70165_t;
         this.z = player.field_70161_v;
         this.grounded = player.field_70122_E;
      }
   }

   private static final class Ring {
      final double x;
      final double y;
      final double z;
      final int start;
      final float radius;

      Ring(double x, double y, double z, int start, float radius) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.start = start;
         this.radius = radius;
      }
   }
}
