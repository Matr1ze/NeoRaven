package xyz.daikirai.mixin.via.block;

import xyz.daikirai.via.modern.ViaModernBubbleColumns;
import java.util.Random;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws the column particles lost when modern bubble blocks are translated to legacy water. */
@Mixin(BlockLiquid.class)
public abstract class MixinBlockLiquidBubbleVia {
    @Inject(method = "randomDisplayTick", at = @At("HEAD"), require = 1)
    private void boop$modernBubbleParticles(World world, BlockPos pos, IBlockState state,
                                            Random random, CallbackInfo callback) {
        ViaModernBubbleColumns.randomDisplay(world, pos, random);
    }
}
