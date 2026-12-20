package xyz.daikirai.via.modern;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumWorldBlockLayer;
import net.minecraft.util.EnumFacing.Axis;
import net.minecraft.util.EnumFacing.AxisDirection;
import net.minecraft.world.IBlockAccess;

public final class ViaModernBlockRenderCatalog {
   private static final ViaModernBlockRenderCatalog.State[] STATES;
   private static final byte[] VIEW_BLOCKING;
   private static final double[][][] SHAPES;
   private static final Map<Long, Integer> SKIPS;
   private static final Set<Integer> LEAVES;
   private static final ConcurrentHashMap<Long, Boolean> VISIBILITY = new ConcurrentHashMap<>();
   private static final double EPSILON = 1.0E-7;

   private ViaModernBlockRenderCatalog() {
   }

   public static boolean invisible(int source) {
      ViaModernBlockRenderCatalog.State state = state(source);
      return state != null && state.invisible;
   }

   public static boolean blocksView(int source, BlockPos pos, AxisAlignedBB nearPlane, boolean nativeValue) {
      source = ViaModernStairConnections.resolve(source, pos);
      if (source >= 0 && source < VIEW_BLOCKING.length) {
         int mode = VIEW_BLOCKING[source];
         if (mode != 2) {
            return mode == 1;
         }

         ViaModernBlockRenderCatalog.State state = state(source);
         if (state != null && state.shape >= 0 && state.shape < SHAPES.length && nearPlane != null) {
            for (double[] box : SHAPES[state.shape]) {
               if (new AxisAlignedBB(
                     box[0] + pos.func_177958_n(),
                     box[1] + pos.func_177956_o(),
                     box[2] + pos.func_177952_p(),
                     box[3] + pos.func_177958_n(),
                     box[4] + pos.func_177956_o(),
                     box[5] + pos.func_177952_p()
                  )
                  .func_72326_a(nearPlane)) {
                  return true;
               }
            }

            return false;
         } else {
            return nativeValue;
         }
      } else {
         return nativeValue;
      }
   }

   public static boolean opaque(int source, boolean nativeValue) {
      ViaModernBlockRenderCatalog.State state = state(source);
      return state == null ? nativeValue : state.solid;
   }

   public static EnumWorldBlockLayer renderLayer(int source, EnumWorldBlockLayer nativeValue) {
      if (ViaModernSpecialBlockVisuals.replacesNativeRenderer(source)) {
         return EnumWorldBlockLayer.CUTOUT_MIPPED;
      }

      ViaModernBlockRenderCatalog.State state = state(source);
      return state != null && state.layer != null ? state.layer : nativeValue;
   }

   public static boolean shouldRenderFace(Block block, IBlockAccess world, BlockPos neighbour, EnumFacing direction) {
      int source = ViaModernStairConnections.state(neighbour.func_177972_a(direction.func_176734_d()));
      boolean nativeValue = block.func_176225_a(world, neighbour, direction);
      if (!ViaModernBlockVisuals.hasModel(source)) {
         return nativeValue;
      }

      Minecraft client = Minecraft.func_71410_x();
      boolean fancyLeaves = client != null && client.field_71474_y != null && client.field_71474_y.field_74347_j;
      return visibleFace(source, ViaModernStairConnections.state(neighbour), direction, nativeValue, fancyLeaves);
   }

   static boolean visibleFace(int source, int neighbour, EnumFacing direction, boolean nativeValue) {
      return visibleFace(source, neighbour, direction, nativeValue, false);
   }

   private static boolean visibleFace(int source, int neighbour, EnumFacing direction, boolean nativeValue, boolean fancyLeaves) {
      ViaModernBlockRenderCatalog.State own = state(source);
      ViaModernBlockRenderCatalog.State other = state(neighbour);
      if (own != null && other != null) {
         if ((other.fullFaces & 1 << direction.func_176734_d().ordinal()) != 0) {
            return false;
         }

         Integer skip = SKIPS.get(pairKey(source, neighbour));
         if (skip == null || (skip & 1 << direction.ordinal()) == 0 || fancyLeaves && LEAVES.contains(source) && LEAVES.contains(neighbour)) {
            if (own.shape >= 0 && own.shape < SHAPES.length && other.shape >= 0 && other.shape < SHAPES.length) {
               long key = (long)own.shape << 35 | (long)other.shape << 3 | direction.ordinal();
               Boolean cached = VISIBILITY.get(key);
               if (cached != null) {
                  return cached;
               }

               boolean visible = visibleShapeFace(own.shape, other.shape, direction);
               if (VISIBILITY.size() < 65536) {
                  VISIBILITY.putIfAbsent(key, visible);
               }

               return visible;
            } else {
               return nativeValue;
            }
         } else {
            return false;
         }
      } else {
         return nativeValue;
      }
   }

   private static long pairKey(int source, int neighbour) {
      return (long)source << 32 | neighbour & 4294967295L;
   }

   private static boolean visibleShapeFace(int own, int other, EnumFacing direction) {
      List<double[]> second = face(SHAPES[other], direction.func_176734_d());
      if (second.isEmpty()) {
         return true;
      }

      List<double[]> first = face(SHAPES[own], direction);
      if (first.isEmpty()) {
         return true;
      }

      for (double[] rectangle : first) {
         if (uncovered(rectangle, second)) {
            return true;
         }
      }

      return false;
   }

   private static ViaModernBlockRenderCatalog.State state(int id) {
      return id >= 0 && id < STATES.length ? STATES[id] : null;
   }

   private static EnumWorldBlockLayer layer(String value) {
      if ("translucent".equalsIgnoreCase(value)) {
         return EnumWorldBlockLayer.TRANSLUCENT;
      } else if ("cutout".equalsIgnoreCase(value) || "cutout_mipped".equalsIgnoreCase(value)) {
         return EnumWorldBlockLayer.CUTOUT_MIPPED;
      } else {
         return "solid".equalsIgnoreCase(value) ? EnumWorldBlockLayer.SOLID : null;
      }
   }

   private static List<double[]> face(double[][] boxes, EnumFacing direction) {
      int axis = direction.func_176740_k() == Axis.X ? 0 : (direction.func_176740_k() == Axis.Y ? 1 : 2);
      int a = (axis + 1) % 3;
      int b = (axis + 2) % 3;
      boolean positive = direction.func_176743_c() == AxisDirection.POSITIVE;
      List<double[]> result = new ArrayList<>();

      for (double[] box : boxes) {
         if (positive ? !(box[axis + 3] < 0.9999999) && !(box[axis] > 0.9999999) : !(box[axis] > 1.0E-7) && !(box[axis + 3] < 1.0E-7)) {
            result.add(new double[]{Math.max(0.0, box[a]), Math.max(0.0, box[b]), Math.min(1.0, box[a + 3]), Math.min(1.0, box[b + 3])});
         }
      }

      return result;
   }

   static boolean uncovered(double[] rectangle, List<double[]> cover) {
      List<double[]> remaining = new ArrayList<>();
      remaining.add(rectangle);

      for (double[] mask : cover) {
         List<double[]> next = new ArrayList<>();

         for (double[] r : remaining) {
            double x0 = Math.max(r[0], mask[0]);
            double y0 = Math.max(r[1], mask[1]);
            double x1 = Math.min(r[2], mask[2]);
            double y1 = Math.min(r[3], mask[3]);
            if (!(x0 >= x1 - 1.0E-7) && !(y0 >= y1 - 1.0E-7)) {
               add(next, r[0], r[1], x0, r[3]);
               add(next, x1, r[1], r[2], r[3]);
               add(next, x0, r[1], x1, y0);
               add(next, x0, y1, x1, r[3]);
            } else {
               next.add(r);
            }
         }

         if (next.isEmpty()) {
            return false;
         }

         remaining = next;
      }

      return !remaining.isEmpty();
   }

   private static void add(List<double[]> target, double x0, double y0, double x1, double y1) {
      if (x1 > x0 + 1.0E-7 && y1 > y0 + 1.0E-7) {
         target.add(new double[]{x0, y0, x1, y1});
      }
   }

   static {
      ViaModernBlockRenderCatalog.State[] states = new ViaModernBlockRenderCatalog.State[0];
      byte[] viewBlocking = new byte[0];
      double[][][] shapes = new double[0][][];
      Map<Long, Integer> skips = new HashMap<>();
      Set<Integer> leaves = new HashSet<>();

      try (InputStream in = ViaModernBlockRenderCatalog.class.getResourceAsStream("/assets/boop/via/block-render-26.3.json")) {
         if (in == null) {
            throw new IOException("Missing official block render catalog");
         }

         JsonObject root = new JsonParser().parse(new InputStreamReader(in, "UTF-8")).getAsJsonObject();
         JsonArray columns = root.getAsJsonArray("columns");
         JsonArray rows = root.getAsJsonArray("states");
         JsonObject layers = root.has("layers") ? root.getAsJsonObject("layers") : new JsonObject();

         JsonArray identities;
         try (InputStream source = ViaModernBlockRenderCatalog.class.getResourceAsStream("/assets/boop/via/blockstates-26.3.json")) {
            if (source == null) {
               throw new IOException("Missing source-state identities");
            }

            identities = new JsonParser().parse(new InputStreamReader(source, "UTF-8")).getAsJsonArray();
         }

         try (InputStream source = ViaModernBlockRenderCatalog.class.getResourceAsStream("/assets/boop/via/view-blocking-26.3.json")) {
            if (source == null) {
               throw new IOException("Missing official view-blocking predicates");
            }

            JsonArray modes = new JsonParser().parse(new InputStreamReader(source, "UTF-8")).getAsJsonObject().getAsJsonArray("modes");
            viewBlocking = new byte[modes.size()];

            for (int i = 0; i < modes.size(); i++) {
               viewBlocking[i] = modes.get(i).getAsByte();
            }
         }

         Map<String, Integer> fields = new HashMap<>();

         for (int i = 0; i < columns.size(); i++) {
            fields.put(columns.get(i).getAsString(), i);
         }

         states = new ViaModernBlockRenderCatalog.State[rows.size()];

         for (int i = 0; i < rows.size(); i++) {
            if (!rows.get(i).isJsonNull()) {
               JsonArray row = rows.get(i).getAsJsonArray();
               String name = i < identities.size() && !identities.get(i).isJsonNull() ? identities.get(i).getAsJsonArray().get(0).getAsString() : "";
               EnumWorldBlockLayer pass = fields.containsKey("layer")
                  ? layer(row.get(fields.get("layer")).getAsString())
                  : (layers.has(name) ? layer(layers.get(name).getAsString()) : null);
               states[i] = new ViaModernBlockRenderCatalog.State(
                  "INVISIBLE".equals(row.get(fields.get("renderShape")).getAsString())
                     && !name.equals("water")
                     && !name.equals("lava")
                     && !name.equals("bubble_column"),
                  row.get(fields.get("solidRender")).getAsBoolean(),
                  row.get(fields.get("canOcclude")).getAsBoolean(),
                  row.get(fields.get("occlusionShape")).getAsInt(),
                  pass,
                  fields.containsKey("faceFullMask")
                     ? row.get(fields.get("faceFullMask")).getAsInt()
                     : (row.get(fields.get("solidRender")).getAsBoolean() ? 63 : 0)
               );
            }
         }

         JsonArray unions = root.getAsJsonArray("occlusionShapes");
         shapes = new double[unions.size()][][];

         for (int i = 0; i < unions.size(); i++) {
            JsonArray boxes = unions.get(i).getAsJsonArray();
            shapes[i] = new double[boxes.size()][6];

            for (int j = 0; j < boxes.size(); j++) {
               for (int k = 0; k < 6; k++) {
                  shapes[i][j][k] = boxes.get(j).getAsJsonArray().get(k).getAsDouble();
               }
            }
         }

         try (InputStream source = ViaModernBlockRenderCatalog.class.getResourceAsStream("/assets/boop/via/block-face-skips-26.3.json")) {
            if (source == null) {
               throw new IOException("Missing official face skip predicates");
            }

            JsonObject predicates = new JsonParser().parse(new InputStreamReader(source, "UTF-8")).getAsJsonObject();

            for (JsonElement value : predicates.getAsJsonArray("pairs")) {
               JsonArray pair = value.getAsJsonArray();
               skips.put(pairKey(pair.get(0).getAsInt(), pair.get(1).getAsInt()), pair.get(2).getAsInt());
            }

            for (JsonElement value : predicates.getAsJsonArray("leaves")) {
               leaves.add(value.getAsInt());
            }
         }
      } catch (Exception failure) {
         ViaClient.LOGGER.error("Modern block render metadata unavailable; keeping native admission", failure);
      }

      STATES = states;
      VIEW_BLOCKING = viewBlocking;
      SHAPES = shapes;
      SKIPS = Collections.unmodifiableMap(skips);
      LEAVES = Collections.unmodifiableSet(leaves);
   }

   private static final class State {
      final boolean invisible;
      final boolean solid;
      final boolean occludes;
      final int shape;
      final int fullFaces;
      final EnumWorldBlockLayer layer;

      State(boolean invisible, boolean solid, boolean occludes, int shape, EnumWorldBlockLayer layer, int fullFaces) {
         this.invisible = invisible;
         this.solid = solid;
         this.occludes = occludes;
         this.shape = shape;
         this.layer = layer;
         this.fullFaces = fullFaces;
      }
   }
}
