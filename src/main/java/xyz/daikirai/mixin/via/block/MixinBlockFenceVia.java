package xyz.daikirai.mixin.via.block;

import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernBlockCollision;
import xyz.daikirai.via.modern.ViaModernCollisionShapes;
import net.minecraft.block.BlockFence;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Rebuild the fence's modern connection arms without mutating the singleton Block bounds. */
@Mixin(BlockFence.class)
public abstract class MixinBlockFenceVia {
    @Inject(method = "addCollisionBoxesToList", at = @At("HEAD"), cancellable = true,
            require = 1, expect = 1, allow = 1)
    private void boop$modernFenceCollisions(World world, BlockPos pos, IBlockState state, AxisAlignedBB mask,
                                            List<AxisAlignedBB> result, Entity entity, CallbackInfo callback) {
        if (world == null || !world.isRemote || !ViaHooks.nativeModernTerrainPhysics(Minecraft.getMinecraft().thePlayer)) return;
        BlockFence fence = (BlockFence) (Object) this;
        double[][] pieces = ViaModernCollisionShapes.fenceBounds(pos.getX(), pos.getY(), pos.getZ(),
                ViaModernBlockCollision.fenceConnection(fence, world, pos.north(), EnumFacing.NORTH),
                ViaModernBlockCollision.fenceConnection(fence, world, pos.east(), EnumFacing.EAST),
                ViaModernBlockCollision.fenceConnection(fence, world, pos.south(), EnumFacing.SOUTH),
                ViaModernBlockCollision.fenceConnection(fence, world, pos.west(), EnumFacing.WEST));
        for (double[] b : pieces) {
            AxisAlignedBB box = new AxisAlignedBB(b[0], b[1], b[2], b[3], b[4], b[5]);
            if (box.intersectsWith(mask)) result.add(box);
        }
        callback.cancel();
    }
}
