package xyz.daikirai.util;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.util.BlockPos.MutableBlockPos;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;

public final class WorldUtils {
   private static final Minecraft mc = Minecraft.func_71410_x();
   private static final MutableBlockPos scratch = new MutableBlockPos();

   private WorldUtils() {
   }

   public static IBlockState getState(BlockPos pos) {
      return mc.field_71441_e.func_180495_p(pos);
   }

   public static Block getBlock(BlockPos pos) {
      return getState(pos).func_177230_c();
   }

   public static boolean clearLine(Vec3 from, Vec3 to) {
      MovingObjectPosition hit = rayTrace(from, to);
      return hit == null || hit.field_72313_a != MovingObjectType.BLOCK;
   }

   public static MovingObjectPosition rayTrace(Vec3 from, Vec3 to) {
      int x = MathHelper.func_76128_c(from.field_72450_a);
      int y = MathHelper.func_76128_c(from.field_72448_b);
      int z = MathHelper.func_76128_c(from.field_72449_c);
      scratch.func_181079_c(x, y, z);
      IBlockState state = mc.field_71441_e.func_180495_p(scratch);
      Block block = state.func_177230_c();
      MovingObjectPosition hit;
      if (block.func_176209_a(state, false) && (hit = block.func_180636_a(mc.field_71441_e, scratch, from, to)) != null) {
         return hit;
      }

      int ex = MathHelper.func_76128_c(to.field_72450_a);
      int ey = MathHelper.func_76128_c(to.field_72448_b);
      int ez = MathHelper.func_76128_c(to.field_72449_c);
      double d = from.field_72450_a;
      double d2 = from.field_72448_b;
      double d3 = from.field_72449_c;
      double d4 = to.field_72450_a - d;
      double d5 = to.field_72448_b - d2;
      double d6 = to.field_72449_c - d3;
      int n7 = 200;

      while (n7-- >= 0) {
         if (x == ex && y == ey && z == ez) {
            return null;
         }

         boolean bx = true;
         boolean by = true;
         boolean bz = true;
         double d7 = 999.0;
         double d8 = 999.0;
         double d9 = 999.0;
         if (ex > x) {
            d7 = x + 1;
         } else if (ex < x) {
            d7 = x;
         } else {
            bx = false;
         }

         if (ey > y) {
            d8 = y + 1;
         } else if (ey < y) {
            d8 = y;
         } else {
            by = false;
         }

         if (ez > z) {
            d9 = z + 1;
         } else if (ez < z) {
            d9 = z;
         } else {
            bz = false;
         }

         double d10 = 999.0;
         double d11 = 999.0;
         double d12 = 999.0;
         if (bx) {
            d10 = (d7 - d) / d4;
         }

         if (by) {
            d11 = (d8 - d2) / d5;
         }

         if (bz) {
            d12 = (d9 - d3) / d6;
         }

         if (d10 == -0.0) {
            d10 = -1.0E-4;
         }

         if (d11 == -0.0) {
            d11 = -1.0E-4;
         }

         if (d12 == -0.0) {
            d12 = -1.0E-4;
         }

         EnumFacing facing;
         if (d10 < d11 && d10 < d12) {
            facing = ex > x ? EnumFacing.WEST : EnumFacing.EAST;
            d = d7;
            d2 += d5 * d10;
            d3 += d6 * d10;
         } else if (d11 < d12) {
            facing = ey > y ? EnumFacing.DOWN : EnumFacing.UP;
            d += d4 * d11;
            d2 = d8;
            d3 += d6 * d11;
         } else {
            facing = ez > z ? EnumFacing.NORTH : EnumFacing.SOUTH;
            d += d4 * d12;
            d2 += d5 * d12;
            d3 = d9;
         }

         x = MathHelper.func_76128_c(d) - (facing == EnumFacing.EAST ? 1 : 0);
         y = MathHelper.func_76128_c(d2) - (facing == EnumFacing.UP ? 1 : 0);
         z = MathHelper.func_76128_c(d3) - (facing == EnumFacing.SOUTH ? 1 : 0);
         scratch.func_181079_c(x, y, z);
         IBlockState state2 = mc.field_71441_e.func_180495_p(scratch);
         Block block2 = state2.func_177230_c();
         MovingObjectPosition hit2;
         if (block2.func_176209_a(state2, false) && (hit2 = block2.func_180636_a(mc.field_71441_e, scratch, new Vec3(d, d2, d3), to)) != null) {
            return hit2;
         }
      }

      return null;
   }

   public static MovingObjectPosition rayTraceBlocks(double range, float yaw, float pitch) {
      Vec3 eyes = new Vec3(mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70163_u + mc.field_71439_g.func_70047_e(), mc.field_71439_g.field_70161_v);
      float var11;
      float f3 = MathHelper.func_76134_b((var11 = yaw * (float) (-Math.PI / 180.0)) - (float) Math.PI);
      float f4 = MathHelper.func_76126_a(var11 - (float) Math.PI);
      float var12;
      float f5 = -MathHelper.func_76134_b(var12 = pitch * (float) (-Math.PI / 180.0));
      float f6 = MathHelper.func_76126_a(var12);
      Vec3 dir = new Vec3(f4 * f5, f6, f3 * f5);
      Vec3 end = eyes.func_72441_c(dir.field_72450_a * range, dir.field_72448_b * range, dir.field_72449_c * range);
      return mc.field_71441_e.func_147447_a(eyes, end, false, false, false);
   }

   public static int dropSide(Entity entity, int previous) {
      double dx = entity.field_70165_t - mc.field_71439_g.field_70165_t;
      double dz = entity.field_70161_v - mc.field_71439_g.field_70161_v;
      double len = Math.sqrt(dx * dx + dz * dz);
      if (len < 0.001) {
         return -1;
      }

      double var40;
      double px = -(var40 = dz / len);
      double var39;
      double pz = var39 = dx / len;
      double y = entity.field_70163_u;
      int minusSide = 0;
      int plusSide = 0;
      int behind = 0;

      for (int n4 : new int[]{1, 2, 3, 4, 6, 8}) {
         int weight = n4 < 6 ? 2 : 1;
         double bx = entity.field_70165_t + var39 * n4;
         double bz = entity.field_70161_v + var40 * n4;

         for (int i = -1; i <= 1; i++) {
            double x = bx + px * i;
            double z = bz + pz * i;
            if (mc.field_71441_e.func_72901_a(new Vec3(x, y, z), new Vec3(x, y - 6.0, z), true) == null) {
               behind += weight;
            }
         }

         double mx = entity.field_70165_t - px * n4;
         double mz = entity.field_70161_v - pz * n4;

         for (int i = -1; i <= 1; i++) {
            double x = mx + var39 * i;
            double z = mz + var40 * i;
            if (mc.field_71441_e.func_72901_a(new Vec3(x, y, z), new Vec3(x, y - 6.0, z), true) == null) {
               minusSide += weight;
            }
         }

         double qx = entity.field_70165_t + px * n4;
         double qz = entity.field_70161_v + pz * n4;

         for (int i = -1; i <= 1; i++) {
            double x = qx + var39 * i;
            double z = qz + var40 * i;
            if (mc.field_71441_e.func_72901_a(new Vec3(x, y, z), new Vec3(x, y - 6.0, z), true) == null) {
               plusSide += weight;
            }
         }
      }

      if (minusSide == 0 && plusSide == 0) {
         return -1;
      } else if (behind >= minusSide && behind >= plusSide) {
         return -1;
      } else if (minusSide == plusSide && previous != -1) {
         return previous;
      } else {
         return minusSide > plusSide ? 0 : 1;
      }
   }

   public static double distanceSq(double x, double y, double z, Vec3 p) {
      double d4 = x - p.field_72450_a;
      double d5 = y - p.field_72448_b;
      double d6 = z - p.field_72449_c;
      return d4 * d4 + d5 * d5 + d6 * d6;
   }

   public static double behind(double x, double z, double dirX, double dirZ, Vec3 p) {
      double d5 = p.field_72450_a - x;
      double d6 = p.field_72449_c - z;
      return -(d5 * dirX + d6 * dirZ);
   }
}
