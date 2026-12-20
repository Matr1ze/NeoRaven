package xyz.daikirai.via.modern;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.List;
import java.util.Map.Entry;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;

public final class ViaModernWorldCollision {
   private static final double[][] EMPTY = new double[0][];
   private static final double[][] CUBE = new double[][]{{0.0, 0.0, 0.0, 1.0, 1.0, 1.0}};

   private ViaModernWorldCollision() {
   }

   private static ViaModernWorldCollision.Data load() {
      ViaModernWorldCollision.Data data = new ViaModernWorldCollision.Data();

      try (InputStream in = ViaModernWorldCollision.class.getResourceAsStream("/assets/boop/via/collision-shapes-26.3.json")) {
         if (in == null) {
            throw new IOException("Missing official modern collision catalog");
         }

         JsonObject root = new JsonParser().parse(new InputStreamReader(in, "UTF-8")).getAsJsonObject();
         JsonArray states = root.getAsJsonArray("states");
         JsonArray shapes = root.getAsJsonArray("shapes");
         data.shape = new int[states.size()];
         data.factors = new float[states.size()][];
         data.names = new String[states.size()];
         data.dynamic = new JsonArray[states.size()];
         Arrays.fill(data.shape, -1);
         data.shapes = new double[shapes.size()][][];

         for (int i = 0; i < shapes.size(); i++) {
            data.shapes[i] = boxes(shapes.get(i).getAsJsonArray());
         }

         for (int i = 0; i < states.size(); i++) {
            if (!states.get(i).isJsonNull()) {
               JsonArray row = states.get(i).getAsJsonArray();
               data.shape[i] = row.get(0).getAsInt();
               data.factors[i] = new float[]{
                  row.get(1).getAsFloat(),
                  row.get(2).getAsFloat(),
                  row.get(3).getAsFloat(),
                  row.get(4).getAsFloat(),
                  row.get(6).getAsFloat(),
                  row.get(7).getAsFloat()
               };
               data.names[i] = row.get(5).getAsString().intern();
            }
         }

         for (Entry<String, JsonElement> e : root.getAsJsonObject("dynamic").entrySet()) {
            data.dynamic[Integer.parseInt(e.getKey())] = e.getValue().getAsJsonArray();
         }

         JsonObject context = root.getAsJsonObject("contextShapes");
         data.scaffoldStable = boxes(context.getAsJsonArray("SHAPE_STABLE"));
         data.scaffoldBottom = boxes(context.getAsJsonArray("SHAPE_UNSTABLE_BOTTOM"));
         data.powderFalling = boxes(context.getAsJsonArray("POWDER_FALLING"));
         return data;
      } catch (Exception failure) {
         ViaClient.LOGGER.error("Official modern collision catalog failed to load; retaining native shapes", failure);
         return new ViaModernWorldCollision.Data();
      }
   }

   private static double[][] boxes(JsonArray rows) {
      double[][] out = new double[rows.size()][6];

      for (int i = 0; i < out.length; i++) {
         for (int j = 0; j < 6; j++) {
            out[i][j] = rows.get(i).getAsJsonArray().get(j).getAsDouble();
         }
      }

      return out;
   }

   public static boolean active(World world) {
      if (world != null && world.field_72995_K) {
         Minecraft client = Minecraft.func_71410_x();
         return client != null && client.field_71441_e == world && ViaClient.usesModernTerrainPhysics();
      } else {
         return false;
      }
   }

   public static String stateName(int source) {
      ViaModernWorldCollision.Data d = ViaModernWorldCollision.Holder.DATA;
      return source >= 0 && source < d.names.length ? d.names[source] : null;
   }

   public static float factor(int source, int parameter, float fallback) {
      ViaModernWorldCollision.Data d = ViaModernWorldCollision.Holder.DATA;
      return source >= 0 && source < d.factors.length && d.factors[source] != null ? d.factors[source][parameter] : fallback;
   }

   public static float factor(World world, BlockPos pos, int parameter, float fallback) {
      return active(world) ? factor(ViaModernWorldProtocol.state(pos), parameter, fallback) : fallback;
   }

   public static double landingVelocity(int source, double velocityY, double resolvedY, boolean onGround, boolean suppressBounce) {
      return onGround && !suppressBounce ? ViaModernTerrainPhysics.slimeBounce(velocityY, resolvedY) * factor(source, 4, 0.0F) : 0.0;
   }

   public static boolean append(World world, BlockPos pos, IBlockState nativeState, AxisAlignedBB query, List<AxisAlignedBB> result, Entity entity) {
      return active(world) && world.func_175723_af().func_177746_a(pos) ? append(ViaModernStairConnections.state(pos), pos, query, result, entity) : false;
   }

   static boolean append(int source, BlockPos pos, AxisAlignedBB query, List<AxisAlignedBB> result, Entity entity) {
      ViaModernWorldCollision.Data d = ViaModernWorldCollision.Holder.DATA;
      if (source >= 0 && source < d.shape.length) {
         double[][] local = (double[][])null;
         double[] shift = new double[]{0.0, 0.0, 0.0};
         if (d.shape[source] >= 0) {
            local = d.shapes[d.shape[source]];
            float max = d.factors[source][3];
            if (max > 0.0F) {
               shift = offset(pos.func_177958_n(), pos.func_177952_p(), max, 0.0F);
            }
         } else if (d.dynamic[source] != null) {
            JsonArray descriptor = d.dynamic[source];
            String name = descriptor.get(0).getAsString();
            if (name.equals("scaffolding")) {
               JsonObject props = descriptor.get(1).getAsJsonObject();
               if (entity != null && (!above(entity, pos, 1.0) || entity.func_70093_af())) {
                  if (props.get("distance").getAsInt() != 0 && props.get("bottom").getAsBoolean() && above(entity, pos, 0.0)) {
                     local = d.scaffoldBottom;
                  } else {
                     local = EMPTY;
                  }
               } else {
                  local = d.scaffoldStable;
               }
            } else if (name.equals("powder_snow")) {
               if (entity != null && entity.field_70143_R > 2.5F) {
                  local = d.powderFalling;
               } else if (!(entity instanceof EntityFallingBlock) && (!walksOnPowder(entity) || !above(entity, pos, 1.0) || entity.func_70093_af())) {
                  local = EMPTY;
               } else {
                  local = CUBE;
               }
            }
         }

         if (local == null) {
            return false;
         }

         append(local, pos, shift, query, result);
         return true;
      } else {
         return false;
      }
   }

   static void append(double[][] local, BlockPos pos, double[] shift, AxisAlignedBB query, List<AxisAlignedBB> result) {
      for (double[] b : local) {
         AxisAlignedBB box = new AxisAlignedBB(
            pos.func_177958_n() + b[0] + shift[0],
            pos.func_177956_o() + b[1] + shift[1],
            pos.func_177952_p() + b[2] + shift[2],
            pos.func_177958_n() + b[3] + shift[0],
            pos.func_177956_o() + b[4] + shift[1],
            pos.func_177952_p() + b[5] + shift[2]
         );
         if (box.func_72326_a(query)) {
            result.add(box);
         }
      }
   }

   private static boolean above(Entity entity, BlockPos pos, double height) {
      return entity.func_174813_aQ().field_72338_b > pos.func_177956_o() + height - 1.0E-5;
   }

   private static boolean walksOnPowder(Entity entity) {
      if (!(entity instanceof EntityLivingBase)) {
         return false;
      }

      ItemStack boots = ((EntityLivingBase)entity).func_71124_b(1);
      return boots != null && boots.func_77973_b() == Items.field_151021_T;
   }

   public static double[] offset(int x, int z, float maxHorizontal, float maxVertical) {
      long seed = x * 3129871 ^ z * 116129781L;
      seed = seed * seed * 42317861L + seed * 11L;
      seed >>= 16;
      double dx = ((float)(seed & 15L) / 15.0F - 0.5) * 0.5;
      double dz = ((float)(seed >> 8 & 15L) / 15.0F - 0.5) * 0.5;
      double dy = maxVertical == 0.0F ? 0.0 : ((float)(seed >> 4 & 15L) / 15.0F - 1.0) * maxVertical;
      return new double[]{Math.max(-maxHorizontal, Math.min(maxHorizontal, dx)), dy, Math.max(-maxHorizontal, Math.min(maxHorizontal, dz))};
   }

   private static final class Data {
      int[] shape = new int[0];
      float[][] factors = new float[0][];
      String[] names = new String[0];
      JsonArray[] dynamic = new JsonArray[0];
      double[][][] shapes = new double[0][][];
      double[][] scaffoldStable;
      double[][] scaffoldBottom;
      double[][] powderFalling;

      private Data() {
      }
   }

   private static final class Holder {
      static final ViaModernWorldCollision.Data DATA = ViaModernWorldCollision.load();
   }
}
