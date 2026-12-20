package xyz.daikirai.mixin.via.block;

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
import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernCollisionShapes;

@Mixin(BlockSnow.class)
public abstract class MixinBlockSnowVia {
   @Inject(method = "getCollisionBoundingBox", at = @At("HEAD"), cancellable = true, require = 1, expect = 1, allow = 1)
   private void boop$modernSnowCollision(World world, BlockPos pos, IBlockState state, CallbackInfoReturnable<AxisAlignedBB> callback) {
      if (world != null && world.field_72995_K && ViaHooks.nativeModernTerrainPhysics(Minecraft.func_71410_x().field_71439_g)) {
         double[] b = ViaModernCollisionShapes.snowLayerBounds(
            (Integer)state.func_177229_b(BlockSnow.field_176315_a), pos.func_177958_n(), pos.func_177956_o(), pos.func_177952_p()
         );
         callback.setReturnValue(b == null ? null : new AxisAlignedBB(b[0], b[1], b[2], b[3], b[4], b[5]));
      }
   }
}
