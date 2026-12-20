package xyz.daikirai.via.modern;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

public final class ViaModernBubbleColumns {
   private ViaModernBubbleColumns() {
   }

   private static ViaModernBubbleColumns.Data load() {
      try (InputStream in = ViaModernBubbleColumns.class.getResourceAsStream("/assets/boop/via/blockstates-26.3.json")) {
         if (in == null) {
            throw new IOException("Missing modern source-state identities");
         }

         JsonArray states = new JsonParser().parse(new InputStreamReader(in, "UTF-8")).getAsJsonArray();
         ViaModernBubbleColumns.Data data = new ViaModernBubbleColumns.Data();
         data.direction = new byte[states.size()];
         data.fluid = new boolean[states.size()];

         for (int i = 0; i < states.size(); i++) {
            JsonElement element = states.get(i);
            if (!element.isJsonNull()) {
               JsonArray row = element.getAsJsonArray();
               String name = row.get(0).getAsString();
               JsonObject properties = row.get(1).getAsJsonObject();
               if (name.equals("bubble_column")) {
                  data.direction[i] = (byte)(properties.get("drag").getAsBoolean() ? -1 : 1);
               }

               data.fluid[i] = name.equals("water")
                  || name.equals("lava")
                  || name.equals("bubble_column")
                  || name.equals("kelp")
                  || name.equals("kelp_plant")
                  || name.equals("seagrass")
                  || name.equals("tall_seagrass")
                  || properties.has("waterlogged") && properties.get("waterlogged").getAsBoolean();
            }
         }

         return data;
      } catch (Exception failure) {
         ViaClient.LOGGER.error("Modern bubble-column metadata unavailable; retaining native water", failure);
         return new ViaModernBubbleColumns.Data();
      }
   }

   static int direction(int source) {
      byte[] directions = ViaModernBubbleColumns.Holder.DATA.direction;
      return source >= 0 && source < directions.length ? directions[source] : 0;
   }

   static boolean containsFluid(int source) {
      boolean[] fluids = ViaModernBubbleColumns.Holder.DATA.fluid;
      return source >= 0 && source < fluids.length && fluids[source];
   }

   public static void afterTravel(EntityLivingBase entity) {
      if (ViaHooks.nativeBubbleColumnEffectsAfterTravel(entity)) {
         apply(entity);
      }
   }

   public static void afterMove(EntityLivingBase entity) {
      if (!ViaHooks.nativeBubbleColumnEffectsAfterTravel(entity)) {
         apply(entity);
      }
   }

   public static void randomDisplay(World world, BlockPos pos, Random random) {
      if (world != null && world.field_72995_K && pos != null && random != null && random.nextInt(4) == 0) {
         ViaSession session = ViaClient.currentSession();
         if (session != null && ViaBubbleColumnProtocol.active(session.user)) {
            boolean exact = ViaNativePlayerState.usesModernTerrainPhysics(session.user);
            int direction = columnDirection(pos, exact);
            if (direction != 0) {
               double x = pos.func_177958_n() + 0.25 + random.nextDouble() * 0.5;
               double y = pos.func_177956_o() + random.nextDouble();
               double z = pos.func_177952_p() + 0.25 + random.nextDouble() * 0.5;
               world.func_175688_a(
                  EnumParticleTypes.WATER_BUBBLE,
                  x,
                  y,
                  z,
                  (random.nextDouble() - 0.5) * 0.02,
                  direction > 0 ? 0.06 : -0.06,
                  (random.nextDouble() - 0.5) * 0.02,
                  new int[0]
               );
            }
         }
      }
   }

   public static void apply(EntityLivingBase entity) {
      if (eligible(entity)) {
         boolean exact = ViaHooks.nativeModernTerrainPhysics(entity);
         boolean post = ViaHooks.nativeBubbleColumnEffectsAfterTravel(entity);
         boolean openPredicate = ViaHooks.nativeBubbleColumnOpenSurface(entity);
         World world = entity.field_70170_p;
         double inset = ViaHooks.nativeBubbleColumnInset(entity);
         AxisAlignedBB box = entity.func_174813_aQ().func_72331_e(inset, inset, inset);
         int minX = MathHelper.func_76128_c(box.field_72340_a);
         int maxX = MathHelper.func_76128_c(box.field_72336_d);
         int minY = MathHelper.func_76128_c(box.field_72338_b);
         int maxY = MathHelper.func_76128_c(box.field_72337_e);
         int minZ = MathHelper.func_76128_c(box.field_72339_c);
         int maxZ = MathHelper.func_76128_c(box.field_72334_f);
         if (world.func_175707_a(new BlockPos(minX, minY, minZ), new BlockPos(maxX, maxY + 1, maxZ))) {
            for (int a = post ? minZ : minX; a <= (post ? maxZ : maxX); a++) {
               for (int y = minY; y <= maxY; y++) {
                  for (int c = post ? minX : minZ; c <= (post ? maxX : maxZ); c++) {
                     int x = post ? c : a;
                     int z = post ? a : c;
                     BlockPos pos = new BlockPos(x, y, z);
                     int direction = columnDirection(pos, exact);
                     if (direction != 0) {
                        boolean surface = openSurface(world, pos.func_177984_a(), exact, openPredicate);
                        entity.field_70181_x = velocity(entity.field_70181_x, direction < 0, surface);
                        if (!surface) {
                           entity.field_70143_R = 0.0F;
                        }
                     }
                  }
               }
            }
         }
      }
   }

   static boolean openSurface(World world, BlockPos above) {
      return openSurface(world, above, true, true);
   }

   private static boolean openSurface(World world, BlockPos above, boolean exact, boolean openPredicate) {
      if (exact) {
         int source = ViaModernWorldProtocol.state(above);
         if (containsFluid(source)) {
            return false;
         }

         IBlockState nativeState = world.func_180495_p(above);
         if (source < 0 && nativeState.func_177230_c().func_149688_o().func_76224_d()) {
            return false;
         }

         AxisAlignedBB cell = new AxisAlignedBB(
            above.func_177958_n(),
            above.func_177956_o(),
            above.func_177952_p(),
            above.func_177958_n() + 1.0,
            above.func_177956_o() + 1.0,
            above.func_177952_p() + 1.0
         );
         List<AxisAlignedBB> boxes = new ArrayList<>(1);
         if (!ViaModernWorldCollision.append(source, above, cell, boxes, null)) {
            nativeState.func_177230_c().func_180638_a(world, above, nativeState, cell, boxes, null);
         }

         return boxes.isEmpty();
      } else {
         int kind = ViaBubbleColumnProtocol.at(above);
         if (kind >= 1 && kind <= 3) {
            return false;
         }

         IBlockState state = world.func_180495_p(above);
         if (openPredicate) {
            if (state.func_177230_c().func_149688_o().func_76224_d()) {
               return false;
            }

            List<AxisAlignedBB> boxes = new ArrayList<>(1);
            AxisAlignedBB cell = new AxisAlignedBB(
               above.func_177958_n(),
               above.func_177956_o(),
               above.func_177952_p(),
               above.func_177958_n() + 1.0,
               above.func_177956_o() + 1.0,
               above.func_177952_p() + 1.0
            );
            state.func_177230_c().func_180638_a(world, above, state, cell, boxes, null);
            return boxes.isEmpty();
         } else {
            return kind == 0 && state.func_177230_c() == Blocks.field_150350_a;
         }
      }
   }

   public static boolean inColumn(EntityLivingBase entity) {
      if (!eligible(entity)) {
         return false;
      }

      boolean exact = ViaHooks.nativeModernTerrainPhysics(entity);
      double inset = ViaHooks.nativeBubbleColumnInset(entity);
      AxisAlignedBB box = entity.func_174813_aQ().func_72331_e(inset, inset, inset);
      int x1 = MathHelper.func_76128_c(box.field_72340_a);
      int x2 = MathHelper.func_76128_c(box.field_72336_d);
      int y1 = MathHelper.func_76128_c(box.field_72338_b);
      int y2 = MathHelper.func_76128_c(box.field_72337_e);
      int z1 = MathHelper.func_76128_c(box.field_72339_c);
      int z2 = MathHelper.func_76128_c(box.field_72334_f);
      if (!entity.field_70170_p.func_175707_a(new BlockPos(x1, y1, z1), new BlockPos(x2, y2, z2))) {
         return false;
      }

      for (int z = z1; z <= z2; z++) {
         for (int y = y1; y <= y2; y++) {
            for (int x = x1; x <= x2; x++) {
               if (columnDirection(new BlockPos(x, y, z), exact) != 0) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private static boolean eligible(EntityLivingBase entity) {
      return entity != null && ViaHooks.nativeBubbleColumnPhysics(entity) && !entity.field_70145_X && !entity.field_70128_L && entity.field_70170_p != null;
   }

   private static int columnDirection(BlockPos pos, boolean exact) {
      if (exact) {
         return direction(ViaModernWorldProtocol.state(pos));
      }

      int kind = ViaBubbleColumnProtocol.at(pos);
      return kind == 2 ? 1 : (kind == 3 ? -1 : 0);
   }

   public static double velocity(double y, boolean dragDown, boolean surface) {
      return dragDown ? Math.max(surface ? -0.9 : -0.3, y - 0.03) : Math.min(surface ? 1.8 : 0.7, y + (surface ? 0.1 : 0.06));
   }

   private static final class Data {
      byte[] direction = new byte[0];
      boolean[] fluid = new boolean[0];

      private Data() {
      }
   }

   private static final class Holder {
      static final ViaModernBubbleColumns.Data DATA = ViaModernBubbleColumns.load();
   }
}
