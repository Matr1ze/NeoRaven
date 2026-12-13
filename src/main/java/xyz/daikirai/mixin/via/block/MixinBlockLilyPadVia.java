package xyz.daikirai.mixin.via.block;

import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernCollisionShapes;
import net.minecraft.block.BlockLilyPad;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Uses the selected server's lily-pad collision without mutating the shared legacy block. */
@Mixin(BlockLilyPad.class)
public abstract class MixinBlockLilyPadVia {
    @Inject(method = "getCollisionBoundingBox", at = @At("HEAD"), cancellable = true, require = 1)
    private void boop$modernLilyPadCollision(World world, BlockPos pos, IBlockState state,
                                             CallbackInfoReturnable<AxisAlignedBB> callback) {
        if (world == null || !world.isRemote) return;
        double[] bounds = ViaModernCollisionShapes.lilyPadBounds(
                ViaHooks.usesModernCollisionShapes(), pos.getX(), pos.getY(), pos.getZ());
        if (bounds != null) {
            callback.setReturnValue(new AxisAlignedBB(
                    bounds[0], bounds[1], bounds[2], bounds[3], bounds[4], bounds[5]));
        }
    }
}
