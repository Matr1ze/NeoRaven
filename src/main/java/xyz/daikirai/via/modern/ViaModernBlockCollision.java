package xyz.daikirai.via.modern;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockFarmland;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockSnow;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/** Connection information discarded by the modern-to-legacy fence block-state translation. */
public final class ViaModernBlockCollision {
    private ViaModernBlockCollision() { }

    public static boolean fenceConnection(BlockFence fence, World world, BlockPos neighbor, EnumFacing direction) {
        IBlockState state = world.getBlockState(neighbor);
        Block block = state.getBlock();
        if (block instanceof BlockFence) return block.getMaterial() == fence.getMaterial();
        if (block instanceof BlockFenceGate) {
            return state.getValue(BlockFenceGate.FACING).getAxis() != direction.getAxis();
        }
        if (block instanceof BlockLeaves || block == Blocks.barrier || block == Blocks.pumpkin
                || block == Blocks.lit_pumpkin || block == Blocks.melon_block) return false;
        // These two blocks have a full support shape despite their shortened collision shape.
        if (block == Blocks.soul_sand || block instanceof BlockSnow && state.getValue(BlockSnow.LAYERS) == 8) return true;
        if (block instanceof BlockFarmland) return false;
        List<AxisAlignedBB> nativePieces = new ArrayList<AxisAlignedBB>();
        AxisAlignedBB query = new AxisAlignedBB(neighbor.getX() - 1, neighbor.getY() - 1, neighbor.getZ() - 1,
                neighbor.getX() + 2, neighbor.getY() + 2, neighbor.getZ() + 2);
        block.addCollisionBoxesToList(world, neighbor, state, query, nativePieces, null);
        List<double[]> pieces = new ArrayList<double[]>(nativePieces.size());
        for (AxisAlignedBB p : nativePieces) pieces.add(new double[] {p.minX - neighbor.getX(), p.minY - neighbor.getY(),
                p.minZ - neighbor.getZ(), p.maxX - neighbor.getX(), p.maxY - neighbor.getY(), p.maxZ - neighbor.getZ()});
        EnumFacing face = direction.getOpposite();
        int axis = face.getAxis() == EnumFacing.Axis.X ? 0 : face.getAxis() == EnumFacing.Axis.Y ? 1 : 2;
        return ViaModernCollisionShapes.coversFace(axis, face.getAxisDirection() == EnumFacing.AxisDirection.POSITIVE, pieces);
    }
}
