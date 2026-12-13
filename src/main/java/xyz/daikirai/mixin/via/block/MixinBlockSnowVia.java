package xyz.daikirai.mixin.via.block;

import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernCollisionShapes;
import net.minecraft.block.BlockSnow;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keep snow layer one's empty shape empty, rather than contributing a native zero-height plane. */
@Mixin(BlockSnow.class)
public abstract class MixinBlockSnowVia {
    @Inject(method = "getCollisionBoundingBox", at = @At("HEAD"), cancellable = true,
            require = 1, expect = 1, allow = 1)
    private void boop$modernSnowCollision(World world, BlockPos pos, IBlockState state,
                                          CallbackInfoReturnable<AxisAlignedBB> callback) {
        if (world == null || !world.isRemote || !ViaHooks.nativeModernTerrainPhysics(Minecraft.getMinecraft().thePlayer)) return;
        double[] b = ViaModernCollisionShapes.snowLayerBounds(state.getValue(BlockSnow.LAYERS), pos.getX(), pos.getY(), pos.getZ());
        callback.setReturnValue(b == null ? null : new AxisAlignedBB(b[0], b[1], b[2], b[3], b[4], b[5]));
    }
}
