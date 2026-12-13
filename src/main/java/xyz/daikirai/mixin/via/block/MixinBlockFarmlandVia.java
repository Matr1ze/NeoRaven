package xyz.daikirai.mixin.via.block;

import xyz.daikirai.via.modern.ViaHooks;
import net.minecraft.block.BlockFarmland;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Native farmland renders at 15/16 but incorrectly collides at full height for modern servers. */
@Mixin(BlockFarmland.class)
public abstract class MixinBlockFarmlandVia {
    @Inject(method = "getCollisionBoundingBox", at = @At("HEAD"), cancellable = true,
            require = 1, expect = 1, allow = 1)
    private void boop$modernFarmlandCollision(World world, BlockPos pos, IBlockState state,
                                             CallbackInfoReturnable<AxisAlignedBB> callback) {
        if (world == null || !world.isRemote || !ViaHooks.usesModernCollisionShapes()) return;
        callback.setReturnValue(new AxisAlignedBB(pos.getX(), pos.getY(), pos.getZ(),
                pos.getX() + 1D, pos.getY() + 15D / 16D, pos.getZ() + 1D));
    }
}
