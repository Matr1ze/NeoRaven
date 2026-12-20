package xyz.daikirai.mixin.via.block;

import net.minecraft.block.BlockFarmland;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.daikirai.via.modern.ViaHooks;

@Mixin(BlockFarmland.class)
public abstract class MixinBlockFarmlandVia {
   @Inject(method = "getCollisionBoundingBox", at = @At("HEAD"), cancellable = true, require = 1, expect = 1, allow = 1)
   private void boop$modernFarmlandCollision(World world, BlockPos pos, IBlockState state, CallbackInfoReturnable<AxisAlignedBB> callback) {
      if (world != null && world.field_72995_K && ViaHooks.usesModernCollisionShapes()) {
         callback.setReturnValue(
            new AxisAlignedBB(
               pos.func_177958_n(),
               pos.func_177956_o(),
               pos.func_177952_p(),
               pos.func_177958_n() + 1.0,
               pos.func_177956_o() + 0.9375,
               pos.func_177952_p() + 1.0
            )
         );
      }
   }
}
