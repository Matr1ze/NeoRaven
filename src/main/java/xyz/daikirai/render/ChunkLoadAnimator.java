package xyz.daikirai.render;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.util.BlockPos;
import xyz.daikirai.module.render.ChunkAnimationModule;

public final class ChunkLoadAnimator {
   private static final Map<RenderChunk, ChunkLoadAnimator.Entry> ENTRIES = new WeakHashMap<>();
   private static Object world;

   private ChunkLoadAnimator() {
   }

   public static void clear() {
      ENTRIES.clear();
      world = null;
   }

   public static void stopAnimations() {
      for (ChunkLoadAnimator.Entry entry : ENTRIES.values()) {
         entry.done = true;
      }
   }

   public static void positioned(RenderChunk chunk) {
      ENTRIES.remove(chunk);
      ChunkAnimationModule m = ChunkAnimationModule.instance;
      Minecraft mc = Minecraft.func_71410_x();
      if (m != null && m.isEnabled() && mc.field_71439_g != null) {
         ENTRIES.put(chunk, new ChunkLoadAnimator.Entry(chunk.func_178568_j(), mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70161_v));
      }
   }

   public static void render(RenderChunk chunk) {
      ChunkAnimationModule m = ChunkAnimationModule.instance;
      Minecraft mc = Minecraft.func_71410_x();
      if (mc.field_71441_e != null && mc.field_71439_g != null) {
         if (world != mc.field_71441_e) {
            ENTRIES.clear();
            world = mc.field_71441_e;
         }

         BlockPos pos = chunk.func_178568_j();
         ChunkLoadAnimator.Entry e = ENTRIES.get(chunk);
         if (e == null || !e.pos.equals(pos)) {
            e = new ChunkLoadAnimator.Entry(pos, mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70161_v);
            ENTRIES.put(chunk, e);
         }

         if (m == null || !m.isEnabled()) {
            e.done = true;
         } else if (!e.done) {
            if (e.start == 0L) {
               e.start = System.nanoTime();
               e.mode = (int)m.effect.getInput();
               e.duration = m.duration.getInput() * 1000000.0;
               e.distance = m.distance.getInput();
               e.ease = (int)m.easing.getInput();
               double dx = pos.func_177958_n() + 8 - mc.field_71439_g.field_70165_t;
               double dz = pos.func_177952_p() + 8 - mc.field_71439_g.field_70161_v;
               if (m.skipNearby.isToggled() && dx * dx + dz * dz <= 4096.0) {
                  e.done = true;
                  return;
               }

               if (e.mode == 8) {
                  e.direction(mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70161_v);
               }

               double length = Math.sqrt(dx * dx + dz * dz);
               e.flyX = length > 1.0E-4 ? dx / length : 0.0;
               e.flyZ = length > 1.0E-4 ? dz / length : 1.0;
            }

            double t = (System.nanoTime() - e.start) / e.duration;
            if (t >= 1.0) {
               e.done = true;
            } else {
               double remaining = 1.0 - ease(t, e.ease);
               switch (e.mode) {
                  case 0:
                     GlStateManager.func_179137_b(0.0, -e.distance * remaining, 0.0);
                     break;
                  case 1:
                     GlStateManager.func_179137_b(0.0, e.distance * remaining, 0.0);
                     break;
                  case 2:
                     GlStateManager.func_179137_b(e.flyX * e.distance * remaining, 0.0, e.flyZ * e.distance * remaining);
                     break;
                  case 3:
                     double scale = Math.max(0.001, 1.0 - remaining);
                     GlStateManager.func_179109_b(8.0F, 8.0F, 8.0F);
                     GlStateManager.func_179139_a(scale, 1.0, scale);
                     GlStateManager.func_179109_b(-8.0F, -8.0F, -8.0F);
                     break;
                  case 4:
                     GlStateManager.func_179137_b(0.0, -pos.func_177956_o() * remaining, 0.0);
                     break;
                  case 5:
                     GlStateManager.func_179137_b(0.0, (256 - pos.func_177956_o()) * remaining, 0.0);
                     break;
                  case 6:
                     double offset = pos.func_177956_o() < mc.field_71441_e.field_73011_w.getHorizon() ? -pos.func_177956_o() : 256 - pos.func_177956_o();
                     GlStateManager.func_179137_b(0.0, offset * remaining, 0.0);
                     break;
                  default:
                     GlStateManager.func_179137_b(e.sideX * 200 * remaining, 0.0, e.sideZ * 200 * remaining);
               }
            }
         }
      } else {
         clear();
      }
   }

   private static double ease(double t, int mode) {
      switch (mode) {
         case 1:
            return Math.sin(t * Math.PI / 2.0);
         case 2:
            return t * t;
         case 3:
            return Math.pow(2.0, -t) * (1.0 - t) * Math.sin((Math.PI * 6) * t - (Math.PI / 2)) + 1.0;
         default:
            return t;
      }
   }

   private static final class Entry {
      final BlockPos pos;
      long start;
      boolean done;
      int mode;
      int ease;
      int sideX;
      int sideZ;
      double duration;
      double distance;
      double flyX;
      double flyZ;

      Entry(BlockPos pos, double x, double z) {
         this.pos = pos;
         this.direction(x, z);
      }

      void direction(double x, double z) {
         double dx = this.pos.func_177958_n() + 8 - x;
         double dz = this.pos.func_177952_p() + 8 - z;
         this.sideX = Math.abs(dx) > Math.abs(dz) ? (dx > 0.0 ? 1 : -1) : 0;
         this.sideZ = this.sideX == 0 ? (dz > 0.0 ? 1 : -1) : 0;
      }
   }
}
