package xyz.daikirai.mixin.via.block;

import xyz.daikirai.via.modern.ViaHooks;
import net.minecraft.block.BlockSlime;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Modern stepOn runs after travel and drag; suppress only the obsolete native early callback. */
@Mixin(BlockSlime.class)
public abstract class MixinBlockSlimeVia {
    @Inject(method = "onEntityCollidedWithBlock", at = @At("HEAD"), cancellable = true, require = 1)
    private void boop$deferSlimeStep(World world, BlockPos pos, Entity entity, CallbackInfo callback) {
        if (entity instanceof EntityLivingBase && ViaHooks.nativeModernTerrainPhysics((EntityLivingBase) entity)) callback.cancel();
    }
}
