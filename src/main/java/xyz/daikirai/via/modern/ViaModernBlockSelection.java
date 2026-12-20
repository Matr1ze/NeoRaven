package xyz.daikirai.via.modern;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

public final class ViaModernBlockSelection {
   private static final AxisAlignedBB[] EMPTY = new AxisAlignedBB[0];
   private static volatile ViaModernBlockSelection.Catalog catalog;
   private static final ThreadLocal<ViaModernBlockSelection.Ray> RAYS = new ThreadLocal<>();

   private ViaModernBlockSelection() {
   }

   public static void beginRay(World world, Vec3 from, Vec3 to) {
      RAYS.set(new ViaModernBlockSelection.Ray(world, from, to, RAYS.get()));
   }

   public static void endRay() {
      ViaModernBlockSelection.Ray ray = RAYS.get();
      if (ray != null && ray.previous != null) {
         RAYS.set(ray.previous);
      } else {
         RAYS.remove();
      }
   }

   public static void rayPosition(BlockPos pos) {
      ViaModernBlockSelection.Ray ray = RAYS.get();
      if (ray != null) {
         ray.position = pos;
      }
   }

   public static BlockPos rayPosition() {
      ViaModernBlockSelection.Ray ray = RAYS.get();
      return ray == null ? null : ray.position;
   }

   public static MovingObjectPosition clipRay(World world, AxisAlignedBB[] boxes, BlockPos pos, Vec3 from, Vec3 to) {
      ViaModernBlockSelection.Ray ray = RAYS.get();
      return ray != null && ray.world == world ? clip(boxes, pos, ray.from, ray.to) : clip(boxes, pos, from, to);
   }

   private static ViaModernBlockSelection.Catalog catalog() {
      ViaModernBlockSelection.Catalog loaded = catalog;
      if (loaded != null) {
         return loaded;
      }

      synchronized (ViaModernBlockSelection.class) {
         if (catalog != null) {
            return catalog;
         }

         loaded = new ViaModernBlockSelection.Catalog();

         try (
            InputStream in = ViaModernBlockSelection.class.getResourceAsStream("/assets/boop/via/collision-shapes-26.3.json");
            InputStream names = ViaModernBlockSelection.class.getResourceAsStream("/assets/boop/via/blockstates-26.3.json");
         ) {
            JsonObject data = new JsonParser().parse(new InputStreamReader(in, "UTF-8")).getAsJsonObject();
            JsonArray ids = data.getAsJsonArray("outlineStates");
            JsonArray shapes = data.getAsJsonArray("outlineShapes");
            JsonArray offsets = data.getAsJsonArray("outlineOffsets");
            loaded.states = new int[ids.size()];
            loaded.shapes = new AxisAlignedBB[shapes.size()][];
            loaded.offsets = new double[ids.size()][2];
            loaded.fluids = new boolean[ids.size()];

            for (int id = 0; id < ids.size(); id++) {
               loaded.states[id] = ids.get(id).getAsInt();
               if (offsets != null) {
                  JsonArray o = offsets.get(id).getAsJsonArray();
                  loaded.offsets[id][0] = o.get(0).getAsDouble();
                  loaded.offsets[id][1] = o.get(1).getAsDouble();
               }
            }

            for (int i = 0; i < shapes.size(); i++) {
               JsonArray boxes = shapes.get(i).getAsJsonArray();
               AxisAlignedBB[] bounds = new AxisAlignedBB[boxes.size()];

               for (int j = 0; j < boxes.size(); j++) {
                  JsonArray b = boxes.get(j).getAsJsonArray();
                  bounds[j] = new AxisAlignedBB(
                     b.get(0).getAsDouble(),
                     b.get(1).getAsDouble(),
                     b.get(2).getAsDouble(),
                     b.get(3).getAsDouble(),
                     b.get(4).getAsDouble(),
                     b.get(5).getAsDouble()
                  );
               }

               loaded.shapes[i] = bounds;
            }

            JsonArray registry = new JsonParser().parse(new InputStreamReader(names, "UTF-8")).getAsJsonArray();

            for (int i = 0; i < registry.size() && i < loaded.fluids.length; i++) {
               if (!registry.get(i).isJsonNull()) {
                  String name = registry.get(i).getAsJsonArray().get(0).getAsString();
                  loaded.fluids[i] = name.equals("water") || name.equals("lava");
               }
            }
         } catch (Exception failure) {
            ViaClient.LOGGER.error("Modern outline catalog unavailable", failure);
            loaded = new ViaModernBlockSelection.Catalog();
         }

         catalog = loaded;
         return loaded;
      }
   }

   public static AxisAlignedBB[] boxes(World world, BlockPos pos) {
      return world != null && world.field_72995_K && pos != null ? boxes(ViaModernStairConnections.state(pos), pos) : null;
   }

   static AxisAlignedBB[] boxes(int id, BlockPos pos) {
      ViaModernBlockSelection.Catalog data = catalog();
      if (id >= 0 && id < data.states.length && !data.fluids[id]) {
         int shape = data.states[id];
         if (shape >= 0 && shape < data.shapes.length) {
            AxisAlignedBB[] local = data.shapes[shape];
            if (local.length == 0) {
               return EMPTY;
            }

            double[] offset = ViaModernWorldCollision.offset(pos.func_177958_n(), pos.func_177952_p(), (float)data.offsets[id][0], (float)data.offsets[id][1]);
            AxisAlignedBB[] result = new AxisAlignedBB[local.length];

            for (int i = 0; i < result.length; i++) {
               result[i] = local[i].func_72317_d(pos.func_177958_n() + offset[0], pos.func_177956_o() + offset[1], pos.func_177952_p() + offset[2]);
            }

            return result;
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   public static AxisAlignedBB bounds(AxisAlignedBB[] boxes) {
      AxisAlignedBB result = null;

      for (AxisAlignedBB box : boxes) {
         result = result == null ? box : result.func_111270_a(box);
      }

      return result;
   }

   public static MovingObjectPosition clip(AxisAlignedBB[] boxes, BlockPos pos, Vec3 from, Vec3 to) {
      double dx = to.field_72450_a - from.field_72450_a;
      double dy = to.field_72448_b - from.field_72448_b;
      double dz = to.field_72449_c - from.field_72449_c;
      if (dx * dx + dy * dy + dz * dz < 1.0E-7) {
         return null;
      }

      Vec3 biased = from.func_72441_c(dx * 0.001, dy * 0.001, dz * 0.001);

      for (AxisAlignedBB box : boxes) {
         if (biased.field_72450_a >= box.field_72340_a
            && biased.field_72450_a < box.field_72336_d
            && biased.field_72448_b >= box.field_72338_b
            && biased.field_72448_b < box.field_72337_e
            && biased.field_72449_c >= box.field_72339_c
            && biased.field_72449_c < box.field_72334_f) {
            return new MovingObjectPosition(biased, EnumFacing.func_176737_a((float)dx, (float)dy, (float)dz).func_176734_d(), pos);
         }
      }

      double[] best = new double[]{1.0};
      EnumFacing face = null;

      for (AxisAlignedBB box : boxes) {
         if (dx > 1.0E-7) {
            face = plane(
               best,
               face,
               dx,
               dy,
               dz,
               box.field_72340_a,
               box.field_72338_b,
               box.field_72337_e,
               box.field_72339_c,
               box.field_72334_f,
               EnumFacing.WEST,
               from.field_72450_a,
               from.field_72448_b,
               from.field_72449_c
            );
         } else if (dx < -1.0E-7) {
            face = plane(
               best,
               face,
               dx,
               dy,
               dz,
               box.field_72336_d,
               box.field_72338_b,
               box.field_72337_e,
               box.field_72339_c,
               box.field_72334_f,
               EnumFacing.EAST,
               from.field_72450_a,
               from.field_72448_b,
               from.field_72449_c
            );
         }

         if (dy > 1.0E-7) {
            face = plane(
               best,
               face,
               dy,
               dz,
               dx,
               box.field_72338_b,
               box.field_72339_c,
               box.field_72334_f,
               box.field_72340_a,
               box.field_72336_d,
               EnumFacing.DOWN,
               from.field_72448_b,
               from.field_72449_c,
               from.field_72450_a
            );
         } else if (dy < -1.0E-7) {
            face = plane(
               best,
               face,
               dy,
               dz,
               dx,
               box.field_72337_e,
               box.field_72339_c,
               box.field_72334_f,
               box.field_72340_a,
               box.field_72336_d,
               EnumFacing.UP,
               from.field_72448_b,
               from.field_72449_c,
               from.field_72450_a
            );
         }

         if (dz > 1.0E-7) {
            face = plane(
               best,
               face,
               dz,
               dx,
               dy,
               box.field_72339_c,
               box.field_72340_a,
               box.field_72336_d,
               box.field_72338_b,
               box.field_72337_e,
               EnumFacing.NORTH,
               from.field_72449_c,
               from.field_72450_a,
               from.field_72448_b
            );
         } else if (dz < -1.0E-7) {
            face = plane(
               best,
               face,
               dz,
               dx,
               dy,
               box.field_72334_f,
               box.field_72340_a,
               box.field_72336_d,
               box.field_72338_b,
               box.field_72337_e,
               EnumFacing.SOUTH,
               from.field_72449_c,
               from.field_72450_a,
               from.field_72448_b
            );
         }
      }

      return face == null ? null : new MovingObjectPosition(from.func_72441_c(best[0] * dx, best[0] * dy, best[0] * dz), face, pos);
   }

   private static EnumFacing plane(
      double[] best,
      EnumFacing old,
      double delta,
      double deltaA,
      double deltaB,
      double edge,
      double minA,
      double maxA,
      double minB,
      double maxB,
      EnumFacing face,
      double start,
      double startA,
      double startB
   ) {
      double t = (edge - start) / delta;
      double a = startA + t * deltaA;
      double b = startB + t * deltaB;
      if (t > 0.0 && t < best[0] && a > minA - 1.0E-7 && a < maxA + 1.0E-7 && b > minB - 1.0E-7 && b < maxB + 1.0E-7) {
         best[0] = t;
         return face;
      } else {
         return old;
      }
   }

   private static final class Catalog {
      int[] states = new int[0];
      AxisAlignedBB[][] shapes = new AxisAlignedBB[0][];
      double[][] offsets = new double[0][];
      boolean[] fluids = new boolean[0];

      private Catalog() {
      }
   }

   private static final class Ray {
      final World world;
      final Vec3 from;
      final Vec3 to;
      final ViaModernBlockSelection.Ray previous;
      BlockPos position;

      Ray(World world, Vec3 from, Vec3 to, ViaModernBlockSelection.Ray previous) {
         this.world = world;
         this.from = from;
         this.to = to;
         this.previous = previous;
      }
   }
}
