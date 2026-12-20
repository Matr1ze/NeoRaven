package xyz.daikirai.via.modern;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

public final class ViaModernTotemEffect {
   private static final Random RANDOM = new Random();
   private static final List<ViaModernTotemEffect.Emitter> EMITTERS = new ArrayList<>();
   private static final ViaModernTotemEffect.Activation ACTIVATION = new ViaModernTotemEffect.Activation();
   private static World world;
   private static Entity localPlayer;

   private ViaModernTotemEffect() {
   }

   static void onStatus(Entity entity, Entity player, World currentWorld) {
      if (entity != null && currentWorld != null && entity.field_70170_p == currentWorld) {
         if (world != currentWorld) {
            clear();
         }

         world = currentWorld;
         EMITTERS.add(new ViaModernTotemEffect.Emitter(entity, currentWorld));
         EMITTERS.get(EMITTERS.size() - 1).spawn();
         EMITTERS.get(EMITTERS.size() - 1).age = 1;
         if (shouldActivateLocally(entity, player)) {
            localPlayer = player;
            ACTIVATION.begin(RANDOM.nextFloat() * 2.0F - 1.0F, RANDOM.nextFloat() * 2.0F - 1.0F);
         }
      }
   }

   public static void tick() {
      Minecraft mc = Minecraft.func_71410_x();
      if (world != null && (mc.field_71441_e != world || mc.field_71439_g != localPlayer && ACTIVATION.active())) {
         clear();
      }

      if (world != null && mc.field_71441_e == world) {
         ACTIVATION.tick();
         Iterator<ViaModernTotemEffect.Emitter> iterator = EMITTERS.iterator();

         while (iterator.hasNext()) {
            ViaModernTotemEffect.Emitter emitter = iterator.next();
            if (!emitter.entity.field_70128_L && emitter.entity.field_70170_p == emitter.world && emitter.age < 30) {
               emitter.spawn();
               emitter.age++;
            } else {
               iterator.remove();
            }
         }

         if (!ACTIVATION.active()) {
            localPlayer = null;
         }
      }
   }

   public static void render(float partialTicks) {
      Minecraft mc = Minecraft.func_71410_x();
      if (ACTIVATION.active() && mc.field_71439_g != null && mc.field_71439_g == localPlayer && mc.field_71441_e != null && mc.field_71441_e == world) {
         ItemStack stack = ViaTotemContent.activationStack();
         if (stack != null) {
            ScaledResolution resolution = new ScaledResolution(mc);
            int elapsed = 40 - ACTIVATION.ticks;
            float progress = animationProgress(elapsed, partialTicks);
            float angle = progress * (float) Math.PI;
            float offsetX = ACTIVATION.offX * (resolution.func_78326_a() / 4.0F);
            float offsetY = ACTIVATION.offY * (resolution.func_78328_b() / 4.0F);
            float wobble = MathHelper.func_76135_e(MathHelper.func_76126_a(angle * 2.0F));
            GlStateManager.func_179123_a();
            GlStateManager.func_179094_E();

            try {
               GlStateManager.func_179141_d();
               GlStateManager.func_179126_j();
               GlStateManager.func_179129_p();
               RenderHelper.func_74519_b();
               GlStateManager.func_179109_b(resolution.func_78326_a() / 2.0F + offsetX * wobble, resolution.func_78328_b() / 2.0F + offsetY * wobble, -50.0F);
               float scale = 50.0F + 175.0F * MathHelper.func_76126_a(angle);
               GlStateManager.func_179152_a(scale, -scale, scale);
               GlStateManager.func_179114_b(900.0F * MathHelper.func_76135_e(MathHelper.func_76126_a(angle)), 0.0F, 1.0F, 0.0F);
               GlStateManager.func_179114_b(6.0F * MathHelper.func_76134_b(progress * 8.0F), 1.0F, 0.0F, 0.0F);
               GlStateManager.func_179114_b(6.0F * MathHelper.func_76134_b(progress * 8.0F), 0.0F, 0.0F, 1.0F);
               mc.func_175599_af().func_181564_a(stack, TransformType.FIXED);
            } finally {
               GlStateManager.func_179121_F();
               GlStateManager.func_179099_b();
            }
         }
      }
   }

   static void clear() {
      ACTIVATION.reset();
      EMITTERS.clear();
      world = null;
      localPlayer = null;
   }

   static float animationProgress(int elapsed, float partialTicks) {
      float f = (elapsed + partialTicks) / 40.0F;
      float f2 = f * f;
      float f3 = f * f2;
      return 10.25F * f3 * f2 - 24.95F * f2 * f2 + 25.5F * f3 - 13.8F * f2 + 4.0F * f;
   }

   static boolean shouldActivateLocally(Object entity, Object player) {
      return entity != null && entity == player;
   }

   static final class Activation {
      private int ticks;
      private float offX;
      private float offY;

      void begin(float x, float y) {
         this.ticks = 40;
         this.offX = x;
         this.offY = y;
      }

      void tick() {
         if (this.ticks > 0) {
            this.ticks--;
         }
      }

      void reset() {
         this.ticks = 0;
         this.offX = 0.0F;
         this.offY = 0.0F;
      }

      boolean active() {
         return this.ticks > 0;
      }

      int ticks() {
         return this.ticks;
      }

      float offsetX() {
         return this.offX;
      }

      float offsetY() {
         return this.offY;
      }
   }

   private static final class Emitter {
      private final Entity entity;
      private final World world;
      private int age;

      Emitter(Entity entity, World world) {
         this.entity = entity;
         this.world = world;
      }

      void spawn() {
         Minecraft mc = Minecraft.func_71410_x();

         for (int i = 0; i < 16; i++) {
            double x = ViaModernTotemEffect.RANDOM.nextFloat() * 2.0F - 1.0F;
            double y = ViaModernTotemEffect.RANDOM.nextFloat() * 2.0F - 1.0F;
            double z = ViaModernTotemEffect.RANDOM.nextFloat() * 2.0F - 1.0F;
            if (!(x * x + y * y + z * z > 1.0)) {
               double px = this.entity.field_70165_t + x * this.entity.field_70130_N / 4.0;
               double var10001 = this.entity.field_70131_O;
               double py = this.entity.func_174813_aQ().field_72338_b + var10001 / 2.0 + y * this.entity.field_70131_O / 4.0;
               double pz = this.entity.field_70161_v + z * this.entity.field_70130_N / 4.0;
               ViaTotemContent.spawn(this.world, px, py, pz, x * 0.8, (y + 0.1) * 0.8, z * 0.8);
            }
         }
      }
   }
}
