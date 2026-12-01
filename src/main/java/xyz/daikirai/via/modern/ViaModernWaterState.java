package xyz.daikirai.via.modern;

import net.minecraft.block.Block;
import net.minecraft.block.BlockIce;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.BlockLadder;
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
import net.minecraft.world.World;

/** Adapts representable vanilla water blocks to the 26.3 fluid interaction scan. */
public final class ViaModernWaterState {
    private ViaModernWaterState() { }

    public static double depth(Entity entity) { return scan(entity, false); }

    public static boolean update(Entity entity) { return scan(entity, true) > 0.0D; }

    public static boolean waterAt(World world,BlockPos pos) { return isWater(world.getBlockState(pos)); }
    public static boolean fluidAt(World world,BlockPos pos) { return world.getBlockState(pos).getBlock().getMaterial().isLiquid(); }

    /** FluidState.getHeightForCamera fills a source up to a sturdy ceiling for eye tests only. */
    public static boolean eyeInWater(Entity entity) {
        double eyeY=entity.posY+(double)entity.getEyeHeight();
        BlockPos pos=new BlockPos(entity.posX,eyeY,entity.posZ);
        IBlockState state=entity.worldObj.getBlockState(pos);
        if (!isWater(state)) return false;
        BlockPos above=pos.up();
        float height=state.getValue(BlockLiquid.LEVEL)==0
                && entity.worldObj.getBlockState(above).getBlock().isSideSolid(entity.worldObj,above,EnumFacing.DOWN)
                ? 1F : height(entity.worldObj,pos,state);
        return eyeY>=(double)pos.getY() && eyeY<=(double)pos.getY()+(double)height;
    }

    /** 26.3 tests the feet's center block, never Forge's optional full-box ladder scan. */
    public static boolean onClimbable(EntityLivingBase entity) {
        if (entity instanceof EntityPlayer && ((EntityPlayer) entity).isSpectator()) return false;
        BlockPos pos = new BlockPos(entity.posX, entity.posY, entity.posZ);
        IBlockState state = entity.worldObj.getBlockState(pos);
        Block block = state.getBlock();
        if (block == Blocks.ladder || block == Blocks.vine) return true;
        if (!(block instanceof BlockTrapDoor) || !state.getValue(BlockTrapDoor.OPEN)) return false;
        IBlockState below = entity.worldObj.getBlockState(pos.down());
        return below.getBlock() == Blocks.ladder
                && below.getValue(BlockLadder.FACING) == state.getValue(BlockTrapDoor.FACING);
    }

    private static double scan(Entity entity, boolean push) {
        World world = entity.worldObj;
        AxisAlignedBB original = entity.getEntityBoundingBox();
        AxisAlignedBB box = original.contract(0.001D, 0.001D, 0.001D);
        int minX = MathHelper.floor_double(box.minX);
        int minY = MathHelper.floor_double(box.minY);
        int minZ = MathHelper.floor_double(box.minZ);
        int maxX = MathHelper.ceiling_double_int(box.maxX) - 1;
        int maxY = MathHelper.ceiling_double_int(box.maxY) - 1;
        int maxZ = MathHelper.ceiling_double_int(box.maxZ) - 1;
        if (!world.isAreaLoaded(new BlockPos(minX - 1, minY, minZ - 1), new BlockPos(maxX + 1, maxY, maxZ + 1))) {
            return 0.0D;
        }
        double depth = 0.0D;
        double sumX = 0.0D, sumY = 0.0D, sumZ = 0.0D;
        int count = 0;
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    IBlockState state = world.getBlockState(pos);
                    if (!isWater(state)) continue;
                    double surface = y + (double) height(world, pos, state);
                    if (surface < box.minY) continue;
                    depth = Math.max(depth, surface - original.minY);
                    if (push) {
                        double[] flow = flow(world, pos, state);
                        double scale = depth < 0.4D ? depth : 1.0D;
                        sumX += flow[0] * scale;
                        sumY += flow[1] * scale;
                        sumZ += flow[2] * scale;
                        count++;
                    }
                }
            }
        }
        if (push && entity.isPushedByWater()) {
            double[] current = ViaModernFluidMovement.current(sumX, sumY, sumZ, count, entity.motionX, entity.motionZ);
            entity.motionX += current[0];
            entity.motionY += current[1];
            entity.motionZ += current[2];
        }
        return depth;
    }

    private static boolean isWater(IBlockState state) {
        return state.getBlock() instanceof BlockLiquid && state.getBlock().getMaterial() == Material.water;
    }

    private static float ownHeight(IBlockState state) {
        return isWater(state) ? ViaModernFluidMovement.ownWaterHeight(state.getValue(BlockLiquid.LEVEL)) : 0.0F;
    }

    private static float height(World world, BlockPos pos, IBlockState state) {
        return isWater(world.getBlockState(pos.up())) ? 1.0F : ownHeight(state);
    }

    private static boolean affectsFlow(IBlockState state) {
        Material material = state.getBlock().getMaterial();
        return material != Material.lava;
    }

    private static double[] flow(World world, BlockPos pos, IBlockState state) {
        double x = 0.0D, z = 0.0D;
        float currentHeight = ownHeight(state);
        for (EnumFacing facing : EnumFacing.Plane.HORIZONTAL) {
            BlockPos neighbor = pos.offset(facing);
            IBlockState adjacent = world.getBlockState(neighbor);
            if (!affectsFlow(adjacent)) continue;
            float otherHeight = ownHeight(adjacent);
            float difference = 0.0F;
            if (otherHeight == 0.0F) {
                Block adjacentBlock = adjacent.getBlock();
                if (!ViaModernFluidMovement.blocksFluidFlow(Block.getIdFromBlock(adjacentBlock),
                        adjacentBlock.getMaterial().blocksMovement())) {
                    IBlockState below = world.getBlockState(neighbor.down());
                    if (affectsFlow(below)) {
                        otherHeight = ownHeight(below);
                        if (otherHeight > 0.0F) difference = currentHeight - (otherHeight - 0.8888889F);
                    }
                }
            } else if (otherHeight > 0.0F) {
                difference = currentHeight - otherHeight;
            }
            if (difference != 0.0F) {
                x += (double) ((float) facing.getFrontOffsetX() * difference);
                z += (double) ((float) facing.getFrontOffsetZ() * difference);
            }
        }
        double[] flow = new double[] {x, 0.0D, z};
        if (state.getValue(BlockLiquid.LEVEL) >= 8) {
            for (EnumFacing facing : EnumFacing.Plane.HORIZONTAL) {
                BlockPos adjacent = pos.offset(facing);
                if (solidFace(world, adjacent, facing) || solidFace(world, adjacent.up(), facing)) {
                    flow = ViaModernFluidMovement.normalized(flow[0], flow[1], flow[2]);
                    flow[1] += -6.0D;
                    break;
                }
            }
        }
        return ViaModernFluidMovement.normalized(flow[0], flow[1], flow[2]);
    }

    private static boolean solidFace(World world, BlockPos pos, EnumFacing face) {
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        return !isWater(state) && !(block instanceof BlockIce) && block.isSideSolid(world, pos, face);
    }
}
