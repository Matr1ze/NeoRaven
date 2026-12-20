package xyz.daikirai.mixin.via.block;

import net.minecraft.block.BlockLilyPad;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernCollisionShapes;

@Mixin(BlockLilyPad.class)
public abstract class MixinBlockLilyPadVia {
   @Inject(method = "getCollisionBoundingBox", at = @At("HEAD"), cancellable = true, require = 1)
   private void boop$modernLilyPadCollision(World world, BlockPos pos, IBlockState state, CallbackInfoReturnable<AxisAlignedBB> callback) {
      if (world != null && world.field_72995_K) {
         double[] bounds = ViaModernCollisionShapes.lilyPadBounds(
            ViaHooks.usesModernCollisionShapes(), pos.func_177958_n(), pos.func_177956_o(), pos.func_177952_p()
         );
         if (bounds != null) {
            callback.setReturnValue(new AxisAlignedBB(bounds[0], bounds[1], bounds[2], bounds[3], bounds[4], bounds[5]));
         }
      }
   }
}
