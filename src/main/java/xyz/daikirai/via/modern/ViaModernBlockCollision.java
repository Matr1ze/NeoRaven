package xyz.daikirai.via.modern;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockFarmland;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockSnow;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumFacing.Axis;
import net.minecraft.util.EnumFacing.AxisDirection;
import net.minecraft.world.World;

public final class ViaModernBlockCollision {
   private ViaModernBlockCollision() {
   }

   public static boolean fenceConnection(BlockFence fence, World world, BlockPos neighbor, EnumFacing direction) {
      IBlockState state = world.func_180495_p(neighbor);
      Block block = state.func_177230_c();
      if (block instanceof BlockFence) {
         return block.func_149688_o() == fence.func_149688_o();
      }

      if (block instanceof BlockFenceGate) {
         return ((EnumFacing)state.func_177229_b(BlockFenceGate.field_176387_N)).func_176740_k() != direction.func_176740_k();
      }

      if (block instanceof BlockLeaves
         || block == Blocks.field_180401_cv
         || block == Blocks.field_150423_aK
         || block == Blocks.field_150428_aP
         || block == Blocks.field_150440_ba) {
         return false;
      }

      if (block != Blocks.field_150425_aM && (!(block instanceof BlockSnow) || (Integer)state.func_177229_b(BlockSnow.field_176315_a) != 8)) {
         if (block instanceof BlockFarmland) {
            return false;
         }

         List<AxisAlignedBB> nativePieces = new ArrayList<>();
         AxisAlignedBB query = new AxisAlignedBB(
            neighbor.func_177958_n() - 1,
            neighbor.func_177956_o() - 1,
            neighbor.func_177952_p() - 1,
            neighbor.func_177958_n() + 2,
            neighbor.func_177956_o() + 2,
            neighbor.func_177952_p() + 2
         );
         block.func_180638_a(world, neighbor, state, query, nativePieces, null);
         List<double[]> pieces = new ArrayList<>(nativePieces.size());

         for (AxisAlignedBB p : nativePieces) {
            pieces.add(
               new double[]{
                  p.field_72340_a - neighbor.func_177958_n(),
                  p.field_72338_b - neighbor.func_177956_o(),
                  p.field_72339_c - neighbor.func_177952_p(),
                  p.field_72336_d - neighbor.func_177958_n(),
                  p.field_72337_e - neighbor.func_177956_o(),
                  p.field_72334_f - neighbor.func_177952_p()
               }
            );
         }

         EnumFacing face = direction.func_176734_d();
         int axis = face.func_176740_k() == Axis.X ? 0 : (face.func_176740_k() == Axis.Y ? 1 : 2);
         return ViaModernCollisionShapes.coversFace(axis, face.func_176743_c() == AxisDirection.POSITIVE, pieces);
      } else {
         return true;
      }
   }
}
