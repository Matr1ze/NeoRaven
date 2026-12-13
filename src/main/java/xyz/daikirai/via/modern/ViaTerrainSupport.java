package xyz.daikirai.via.modern;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockWall;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;

import java.util.ArrayList;
import java.util.List;

/** 26.3 supporting-block lookup using the translated world's actual legacy collision pieces. */
public final class ViaTerrainSupport {
    private ViaTerrainSupport() { }

    public static void update(Entity entity, double resolvedX, double resolvedZ) {
        if (!(entity instanceof ViaTerrainSupportAccess)) return;
        ViaTerrainSupportAccess.State state = ((ViaTerrainSupportAccess) entity).boop$terrainSupportState();
        state.initialized = true;
        state.world = entity.worldObj;
        state.trackedX = entity.posX;
        state.trackedY = entity.posY;
        state.trackedZ = entity.posZ;
        if (!entity.onGround) {
            state.hasSupport = false;
            state.onGroundNoBlocks = false;
            return;
        }
        AxisAlignedBB box = entity.getEntityBoundingBox();
        AxisAlignedBB slice = new AxisAlignedBB(box.minX, box.minY - 1.0E-6D, box.minZ,
                box.maxX, box.minY, box.maxZ);
        BlockPos support = find(entity, slice);
        if (support != null || state.onGroundNoBlocks) {
            set(state, support);
        } else {
            support = find(entity, slice.offset(-resolvedX, 0.0D, -resolvedZ));
            set(state, support);
        }
        state.onGroundNoBlocks = support == null;
    }

    public static BlockPos onPos(Entity entity, float offset) {
        ViaTerrainSupportAccess.State state = null;
        if (entity instanceof ViaTerrainSupportAccess) {
            state = ((ViaTerrainSupportAccess) entity).boop$terrainSupportState();
            if (!state.initialized || state.world != entity.worldObj
                    || state.trackedX != entity.posX || state.trackedY != entity.posY || state.trackedZ != entity.posZ) {
                // Teleports and dimension changes must not reuse the previous terrain's friction.
                state.hasSupport = false;
                state.onGroundNoBlocks = false;
                update(entity, 0.0D, 0.0D);
            }
        }
        int y = ViaModernTerrainPhysics.onBlockY(entity.posY, offset);
        if (state != null && state.hasSupport) {
            BlockPos support = new BlockPos(state.x, state.y, state.z);
            if (offset <= 1.0E-5F) return support;
            Block block = entity.worldObj.getBlockState(support).getBlock();
            if(ViaModernWorldCollision.active(entity.worldObj)){
                String source=ViaModernWorldCollision.stateName(ViaModernWorldProtocol.state(support));
                if(source!=null&&((offset<=0.5F&&source.endsWith("_fence"))||source.endsWith("_wall")||source.endsWith("_fence_gate")))return support;
            }
            if ((offset <= 0.5F && block instanceof BlockFence)
                    || block instanceof BlockWall || block instanceof BlockFenceGate) return support;
            return new BlockPos(state.x, y, state.z);
        }
        return new BlockPos(MathHelper.floor_double(entity.posX), y, MathHelper.floor_double(entity.posZ));
    }

    public static float friction(Entity entity) {
        BlockPos pos=onPos(entity,0.500001F);
        return ViaModernWorldCollision.factor(entity.worldObj,pos,0,entity.worldObj.getBlockState(pos).getBlock().slipperiness);
    }

    public static boolean minorHorizontalCollision(Entity entity) {
        if (!(entity instanceof ViaTerrainSupportAccess)) return false;
        ViaTerrainSupportAccess.State state = ((ViaTerrainSupportAccess) entity).boop$terrainSupportState();
        return state.initialized && state.world == entity.worldObj && state.trackedX == entity.posX
                && state.trackedY == entity.posY && state.trackedZ == entity.posZ && state.minorHorizontalCollision;
    }

    public static float speedFactor(Entity entity) {
        // Player.getBlockSpeedFactor bypasses honey/soul-sand slowdown while gliding or flying.
        if(entity instanceof net.minecraft.entity.player.EntityPlayer) {
            net.minecraft.entity.player.EntityPlayer player=(net.minecraft.entity.player.EntityPlayer)entity;
            if(player.capabilities.isFlying || ViaElytraState.flying(player))return 1.0F;
        }
        BlockPos currentPos=new BlockPos(entity.posX,entity.posY,entity.posZ);
        Block current = entity.worldObj.getBlockState(currentPos).getBlock();
        boolean water = current.getMaterial() == Material.water;
        float factor = ViaModernTerrainPhysics.soulSandSpeedFactor(water, current == Blocks.soul_sand,
                !water && entity.worldObj.getBlockState(onPos(entity, 0.500001F)).getBlock() == Blocks.soul_sand);
        if(ViaModernWorldCollision.active(entity.worldObj)){
            int source=ViaModernWorldProtocol.state(currentPos);String name=ViaModernWorldCollision.stateName(source);
            if(name!=null){factor=ViaModernWorldCollision.factor(source,1,1.0F);if(!name.equals("water")&&!name.equals("bubble_column")&&factor==1.0F)factor=ViaModernWorldCollision.factor(ViaModernWorldProtocol.state(onPos(entity,0.500001F)),1,1.0F);}
        }
        return entity instanceof EntityLivingBase
                ? ViaModernSoulSpeed.speedFactor((EntityLivingBase) entity, factor) : factor;
    }

    public static float jumpFactor(Entity entity){
        BlockPos current=new BlockPos(entity.posX,entity.posY,entity.posZ);
        float factor=ViaModernWorldCollision.factor(entity.worldObj,current,2,1.0F);
        return factor==1.0F?ViaModernWorldCollision.factor(entity.worldObj,onPos(entity,0.500001F),2,1.0F):factor;
    }

    private static BlockPos find(Entity entity, AxisAlignedBB slice) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        List<AxisAlignedBB> boxes = new ArrayList<AxisAlignedBB>(4);
        // Fences and walls can protrude upward out of the block below the thin foot slice.
        for (int x = MathHelper.floor_double(slice.minX) - 1; x <= MathHelper.floor_double(slice.maxX) + 1; x++) {
            for (int y = MathHelper.floor_double(slice.minY) - 1; y <= MathHelper.floor_double(slice.maxY); y++) {
                for (int z = MathHelper.floor_double(slice.minZ) - 1; z <= MathHelper.floor_double(slice.maxZ) + 1; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (!entity.worldObj.isBlockLoaded(pos)) continue;
                    IBlockState blockState = entity.worldObj.getBlockState(pos);
                    boxes.clear();
                    if(!ViaModernWorldCollision.append(entity.worldObj,pos,blockState,slice,boxes,entity))
                        blockState.getBlock().addCollisionBoxesToList(entity.worldObj, pos, blockState, slice, boxes, entity);
                    if (boxes.isEmpty()) continue;
                    double distance = ViaModernTerrainPhysics.supportDistance(x, y, z, entity.posX, entity.posY, entity.posZ);
                    if (distance < bestDistance || (distance == bestDistance && (best == null || best.compareTo(pos) < 0))) {
                        best = pos;
                        bestDistance = distance;
                    }
                }
            }
        }
        return best;
    }

    private static void set(ViaTerrainSupportAccess.State state, BlockPos pos) {
        state.hasSupport = pos != null;
        if (pos != null) {
            state.x = pos.getX();
            state.y = pos.getY();
            state.z = pos.getZ();
        }
    }
}
