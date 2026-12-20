package xyz.daikirai.via.modern;

import java.util.List;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;

final class ViaModernParticle extends EntityFX {
   private final String source;
   private final String name;
   private final float baseScale;
   private final int frameCount;
   private final boolean atlasTexture;
   private int startDelay;

   ViaModernParticle(World world, String source, double x, double y, double z, double motionX, double motionY, double motionZ) {
      this(world, source, x, y, z, motionX, motionY, motionZ, null);
   }

   ViaModernParticle(World world, String source, double x, double y, double z, double motionX, double motionY, double motionZ, List<Object> arguments) {
      super(world, x, y, z, motionX, motionY, motionZ);
      this.source = source == null ? "" : source;
      this.name = normalize(this.source);
      this.baseScale = scale(this.name);
      this.frameCount = ViaModernParticleTextures.frameCount(this.source);
      this.startDelay = this.name.equals("shriek") ? firstInt(arguments, 0) : 0;
      this.field_70544_f = this.baseScale;
      this.field_70547_e = lifetime(this.name, world);
      this.field_70545_g = gravity(this.name);
      this.field_70145_X = true;
      TextureAtlasSprite sprite = this.frameCount > 0 ? ViaModernParticleTextures.sprite(this.source, 0) : null;
      this.atlasTexture = sprite != null;
      if (this.atlasTexture) {
         this.func_180435_a(sprite);
      } else {
         this.func_70536_a(textureIndex(this.name));
         this.colourFallback(this.name);
      }

      if (this.name.equals("shriek")) {
         motionY = 0.1;
      }
   }

   public int func_70537_b() {
      return this.atlasTexture ? 1 : 0;
   }

   private static String normalize(String source) {
      return source.startsWith("minecraft:") ? source.substring(10) : source;
   }

   private static int lifetime(String name, World world) {
      if (name.equals("gust")) {
         return 12 + world.field_73012_v.nextInt(4);
      } else if (name.equals("small_gust") || name.equals("gust_emitter_small")) {
         return 12 + world.field_73012_v.nextInt(4);
      } else if (name.equals("sonic_boom")) {
         return 16;
      } else if (name.equals("shriek")) {
         return 30;
      } else if (name.equals("trial_spawner_detection") || name.equals("trial_spawner_detection_ominous")) {
         return 8 + world.field_73012_v.nextInt(8);
      } else if (isLeaf(name)) {
         return 80 + world.field_73012_v.nextInt(40);
      } else if (name.equals("noxious_gas")) {
         return 25 + world.field_73012_v.nextInt(16);
      } else if (name.equals("sulfur_bubbles")) {
         return 40 + world.field_73012_v.nextInt(20);
      } else if (name.equals("geyser_plume")) {
         return 20;
      } else if (name.equals("geyser_base") || name.equals("geyser_poof")) {
         return 10;
      } else if (name.equals("sulfur_cube_goo")) {
         return 20;
      } else if (name.equals("vault_connection") || name.equals("trial_omen")) {
         return 30;
      } else if (name.equals("ominous_spawning")) {
         return 30;
      } else if (name.equals("sculk_charge")) {
         return 20;
      } else if (name.equals("sculk_charge_pop")) {
         return 12;
      } else {
         return name.equals("infested") ? 8 : 14 + world.field_73012_v.nextInt(8);
      }
   }

   private static float scale(String name) {
      if (name.equals("gust")) {
         return 1.0F;
      } else if (name.equals("small_gust") || name.equals("gust_emitter_small")) {
         return 0.15F;
      } else if (name.equals("sculk_charge")) {
         return 1.5F;
      } else if (name.equals("sculk_charge_pop")) {
         return 1.0F;
      } else if (name.equals("shriek")) {
         return 0.85F;
      } else if (name.equals("sonic_boom")) {
         return 1.5F;
      } else if (name.equals("trial_spawner_detection") || name.equals("trial_spawner_detection_ominous")) {
         return 0.75F;
      } else if (isLeaf(name)) {
         return 0.45F;
      } else if (name.equals("noxious_gas")) {
         return 0.45F;
      } else if (name.equals("sulfur_bubbles")) {
         return 0.35F;
      } else if (name.startsWith("geyser_")) {
         return name.equals("geyser_plume") ? 0.65F : 0.4F;
      } else if (name.equals("sulfur_cube_goo")) {
         return 0.65F;
      } else if (name.equals("vault_connection") || name.equals("trial_omen")) {
         return 0.45F;
      } else {
         return name.equals("ominous_spawning") ? 0.65F : 0.25F;
      }
   }

   private static float gravity(String name) {
      if (name.equals("trial_spawner_detection") || name.equals("trial_spawner_detection_ominous")) {
         return -0.1F;
      } else if (isLeaf(name)) {
         return 0.035F;
      } else if (name.equals("noxious_gas") || name.equals("sulfur_bubbles") || name.equals("geyser_plume")) {
         return -0.1F;
      } else if (name.equals("geyser_base") || name.equals("geyser_poof")) {
         return -0.02F;
      } else {
         return name.equals("infested") ? 0.04F : 0.0F;
      }
   }

   private static int textureIndex(String name) {
      if (name.contains("gust") || name.equals("wind")) {
         return 65;
      } else {
         return !name.contains("sculk") && !name.contains("shriek") && !name.contains("sonic") && !name.contains("trial") && !name.contains("ominous")
            ? 33
            : 49;
      }
   }

   private static boolean isLeaf(String name) {
      return name.equals("leaf_litter")
         || name.equals("cherry_leaves")
         || name.equals("pale_oak_leaves")
         || name.equals("red_poplar_leaves")
         || name.equals("orange_poplar_leaves")
         || name.equals("yellow_poplar_leaves")
         || name.equals("tinted_leaves");
   }

   private static int firstInt(List<Object> values, int fallback) {
      return values != null && !values.isEmpty() && values.get(0) instanceof Number ? Math.max(0, Math.min(200, ((Number)values.get(0)).intValue())) : fallback;
   }

   private void colourFallback(String name) {
      if (name.contains("gust") || name.equals("wind")) {
         this.field_70552_h = 0.68F;
         this.field_70553_i = 0.92F;
         this.field_70551_j = 1.0F;
      } else if (!name.contains("sculk") && !name.contains("shriek") && !name.contains("sonic") && !name.contains("trial") && !name.contains("ominous")) {
         this.field_70552_h = 0.82F;
         this.field_70553_i = 0.94F;
         this.field_70551_j = 0.78F;
      } else {
         this.field_70552_h = 0.42F;
         this.field_70553_i = 0.28F;
         this.field_70551_j = 0.96F;
      }

      this.field_82339_as = 1.0F;
   }

   public int func_70070_b(float partialTicks) {
      return !this.name.equals("gust")
            && !this.name.equals("small_gust")
            && !this.name.equals("sonic_boom")
            && !this.name.equals("shriek")
            && !this.name.equals("glow")
            && !this.name.equals("wax_on")
            && !this.name.equals("wax_off")
            && !this.name.equals("scrape")
            && !this.name.equals("electric_spark")
            && !this.name.equals("vault_connection")
            && !this.name.equals("trial_omen")
         ? super.func_70070_b(partialTicks)
         : 15728880;
   }

   public void func_70071_h_() {
      this.field_70169_q = this.field_70165_t;
      this.field_70167_r = this.field_70163_u;
      this.field_70166_s = this.field_70161_v;
      if (this.startDelay > 0) {
         this.startDelay--;
      } else if (this.field_70546_d++ >= this.field_70547_e) {
         this.func_70106_y();
      } else {
         if (!this.name.equals("gust") && !this.name.equals("small_gust") && !this.name.equals("sonic_boom")) {
            this.func_70091_d(this.field_70159_w, this.field_70181_x, this.field_70179_y);
         }

         float friction = !this.name.equals("sculk_charge")
               && !this.name.equals("sculk_charge_pop")
               && !this.name.equals("glow")
               && !this.name.equals("wax_on")
               && !this.name.equals("wax_off")
               && !this.name.equals("scrape")
               && !this.name.equals("electric_spark")
               && !this.name.equals("trial_spawner_detection")
               && !this.name.equals("trial_spawner_detection_ominous")
               && !this.name.equals("noxious_gas")
               && !this.name.equals("sulfur_bubbles")
               && !this.name.startsWith("geyser_")
            ? (isLeaf(this.name) ? 0.99F : 0.94F)
            : 0.96F;
         this.field_70159_w *= friction;
         this.field_70181_x *= friction;
         this.field_70179_y *= friction;
         if (this.field_70545_g != 0.0F) {
            this.field_70181_x = this.field_70181_x - this.field_70545_g * 0.04;
         }

         float life = (float)this.field_70546_d / this.field_70547_e;
         if (this.name.equals("sonic_boom") || this.name.equals("shriek")) {
            this.field_70544_f = this.baseScale * (0.25F + 0.75F * life);
            this.field_82339_as = Math.max(0.0F, 1.0F - life);
         } else if (this.name.equals("trial_spawner_detection") || this.name.equals("trial_spawner_detection_ominous")) {
            this.field_70544_f = this.baseScale * (0.2F + 0.8F * (1.0F - life));
            this.field_82339_as = 1.0F;
         } else if (isLeaf(this.name)) {
            this.field_70544_f = this.baseScale;
            this.field_82339_as = 1.0F;
         } else {
            this.field_70544_f = this.baseScale * (life < 0.18F ? life / 0.18F : 1.0F - Math.max(0.0F, life - 0.78F) / 0.22F);
            this.field_82339_as = !this.name.equals("glow")
                  && !this.name.equals("wax_on")
                  && !this.name.equals("wax_off")
                  && !this.name.equals("scrape")
                  && !this.name.equals("electric_spark")
               ? 1.0F
               : Math.max(0.0F, 1.0F - life);
         }

         if (this.atlasTexture) {
            int frame = Math.min(this.frameCount - 1, this.field_70546_d * this.frameCount / Math.max(1, this.field_70547_e));
            TextureAtlasSprite sprite = ViaModernParticleTextures.sprite(this.source, frame);
            if (sprite != null) {
               this.func_180435_a(sprite);
            }
         }
      }
   }

   public void func_180434_a(
      WorldRenderer renderer, Entity camera, float partialTicks, float rotationX, float rotationZ, float rotationYZ, float rotationXY, float rotationXZ
   ) {
      if (this.startDelay <= 0) {
         super.func_180434_a(renderer, camera, partialTicks, rotationX, rotationZ, rotationYZ, rotationXY, rotationXZ);
      }
   }
}
