package xyz.daikirai.mixin.via.block;

import xyz.daikirai.via.modern.ViaHooks;
import net.minecraft.block.BlockSoulSand;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Modern soul sand uses one move speedFactor, not one multiplier per overlapping block. */
@Mixin(BlockSoulSand.class)
public abstract class MixinBlockSoulSandVia {
    @Inject(method = "onEntityCollidedWithBlock", at = @At("HEAD"), cancellable = true, require = 1)
    private void boop$deferSoulSandFactor(World world, BlockPos pos, IBlockState state, Entity entity, CallbackInfo callback) {
        if (entity instanceof EntityLivingBase && ViaHooks.nativeModernTerrainPhysics((EntityLivingBase) entity)) callback.cancel();
    }
}
