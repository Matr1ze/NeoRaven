package xyz.daikirai.via.modern;

import net.minecraft.block.Block;
import net.minecraft.block.BlockIce;
import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.EnumFacing.Plane;
import net.minecraft.world.World;

public final class ViaModernWaterState {
   private ViaModernWaterState() {
   }

   public static double depth(Entity entity) {
      return scan(entity, false);
   }

   public static boolean update(Entity entity) {
      return scan(entity, true) > 0.0;
   }

   public static boolean waterAt(World world, BlockPos pos) {
      return isWater(world.func_180495_p(pos));
   }

   public static boolean fluidAt(World world, BlockPos pos) {
      return world.func_180495_p(pos).func_177230_c().func_149688_o().func_76224_d();
   }

   public static boolean eyeInWater(Entity entity) {
      double eyeY = entity.field_70163_u + entity.func_70047_e();
      BlockPos pos = new BlockPos(entity.field_70165_t, eyeY, entity.field_70161_v);
      IBlockState state = entity.field_70170_p.func_180495_p(pos);
      if (!isWater(state)) {
         return false;
      }

      BlockPos above = pos.func_177984_a();
      float height = state.func_177229_b(BlockLiquid.field_176367_b) == 0
            && entity.field_70170_p.func_180495_p(above).func_177230_c().isSideSolid(entity.field_70170_p, above, EnumFacing.DOWN)
         ? 1.0F
         : height(entity.field_70170_p, pos, state);
      return eyeY >= pos.func_177956_o() && eyeY <= (double)pos.func_177956_o() + height;
   }

   public static boolean onClimbable(EntityLivingBase entity) {
      if (entity instanceof EntityPlayer && ((EntityPlayer)entity).func_175149_v()) {
         return false;
      } else {
         BlockPos pos = new BlockPos(entity.field_70165_t, entity.field_70163_u, entity.field_70161_v);
         IBlockState state = entity.field_70170_p.func_180495_p(pos);
         Block block = state.func_177230_c();
         if (block == Blocks.field_150468_ap || block == Blocks.field_150395_bd) {
            return true;
         } else if (block instanceof BlockTrapDoor && (Boolean)state.func_177229_b(BlockTrapDoor.field_176283_b)) {
            IBlockState below = entity.field_70170_p.func_180495_p(pos.func_177977_b());
            return below.func_177230_c() == Blocks.field_150468_ap
               && below.func_177229_b(BlockLadder.field_176382_a) == state.func_177229_b(BlockTrapDoor.field_176284_a);
         } else {
            return false;
         }
      }
   }

   private static double scan(Entity entity, boolean push) {
      World world = entity.field_70170_p;
      AxisAlignedBB original = entity.func_174813_aQ();
      AxisAlignedBB box = original.func_72331_e(0.001, 0.001, 0.001);
      int minX = MathHelper.func_76128_c(box.field_72340_a);
      int minY = MathHelper.func_76128_c(box.field_72338_b);
      int minZ = MathHelper.func_76128_c(box.field_72339_c);
      int maxX = MathHelper.func_76143_f(box.field_72336_d) - 1;
      int maxY = MathHelper.func_76143_f(box.field_72337_e) - 1;
      int maxZ = MathHelper.func_76143_f(box.field_72334_f) - 1;
      if (!world.func_175707_a(new BlockPos(minX - 1, minY, minZ - 1), new BlockPos(maxX + 1, maxY, maxZ + 1))) {
         return 0.0;
      }

      double depth = 0.0;
      double sumX = 0.0;
      double sumY = 0.0;
      double sumZ = 0.0;
      int count = 0;

      for (int x = minX; x <= maxX; x++) {
         for (int y = minY; y <= maxY; y++) {
            for (int z = minZ; z <= maxZ; z++) {
               BlockPos pos = new BlockPos(x, y, z);
               IBlockState state = world.func_180495_p(pos);
               if (isWater(state)) {
                  double surface = (double)y + height(world, pos, state);
                  if (!(surface < box.field_72338_b)) {
                     depth = Math.max(depth, surface - original.field_72338_b);
                     if (push) {
                        double[] flow = flow(world, pos, state);
                        double scale = depth < 0.4 ? depth : 1.0;
                        sumX += flow[0] * scale;
                        sumY += flow[1] * scale;
                        sumZ += flow[2] * scale;
                        count++;
                     }
                  }
               }
            }
         }
      }

      if (push && entity.func_96092_aw()) {
         double[] current = ViaModernFluidMovement.current(sumX, sumY, sumZ, count, entity.field_70159_w, entity.field_70179_y);
         entity.field_70159_w = entity.field_70159_w + current[0];
         entity.field_70181_x = entity.field_70181_x + current[1];
         entity.field_70179_y = entity.field_70179_y + current[2];
      }

      return depth;
   }

   private static boolean isWater(IBlockState state) {
      return state.func_177230_c() instanceof BlockLiquid && state.func_177230_c().func_149688_o() == Material.field_151586_h;
   }

   private static float ownHeight(IBlockState state) {
      return isWater(state) ? ViaModernFluidMovement.ownWaterHeight((Integer)state.func_177229_b(BlockLiquid.field_176367_b)) : 0.0F;
   }

   private static float height(World world, BlockPos pos, IBlockState state) {
      return isWater(world.func_180495_p(pos.func_177984_a())) ? 1.0F : ownHeight(state);
   }

   private static boolean affectsFlow(IBlockState state) {
      Material material = state.func_177230_c().func_149688_o();
      return material != Material.field_151587_i;
   }

   private static double[] flow(World world, BlockPos pos, IBlockState state) {
      double x = 0.0;
      double z = 0.0;
      float currentHeight = ownHeight(state);

      for (EnumFacing facing : Plane.HORIZONTAL) {
         BlockPos neighbor = pos.func_177972_a(facing);
         IBlockState adjacent = world.func_180495_p(neighbor);
         if (affectsFlow(adjacent)) {
            float otherHeight = ownHeight(adjacent);
            float difference = 0.0F;
            if (otherHeight == 0.0F) {
               Block adjacentBlock = adjacent.func_177230_c();
               if (!ViaModernFluidMovement.blocksFluidFlow(Block.func_149682_b(adjacentBlock), adjacentBlock.func_149688_o().func_76230_c())) {
                  IBlockState below = world.func_180495_p(neighbor.func_177977_b());
                  if (affectsFlow(below)) {
                     otherHeight = ownHeight(below);
                     if (otherHeight > 0.0F) {
                        difference = currentHeight - (otherHeight - 0.8888889F);
                     }
                  }
               }
            } else if (otherHeight > 0.0F) {
               difference = currentHeight - otherHeight;
            }

            if (difference != 0.0F) {
               x += facing.func_82601_c() * difference;
               z += facing.func_82599_e() * difference;
            }
         }
      }

      double[] flow = new double[]{x, 0.0, z};
      if ((Integer)state.func_177229_b(BlockLiquid.field_176367_b) >= 8) {
         for (EnumFacing facing : Plane.HORIZONTAL) {
            BlockPos adjacent = pos.func_177972_a(facing);
            if (solidFace(world, adjacent, facing) || solidFace(world, adjacent.func_177984_a(), facing)) {
               flow = ViaModernFluidMovement.normalized(flow[0], flow[1], flow[2]);
               flow[1] += -6.0;
               break;
            }
         }
      }

      return ViaModernFluidMovement.normalized(flow[0], flow[1], flow[2]);
   }

   private static boolean solidFace(World world, BlockPos pos, EnumFacing face) {
      IBlockState state = world.func_180495_p(pos);
      Block block = state.func_177230_c();
      return !isWater(state) && !(block instanceof BlockIce) && block.isSideSolid(world, pos, face);
   }
}
