package xyz.daikirai.mixin.via.block;

import java.util.List;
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
import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernBlockCollision;
import xyz.daikirai.via.modern.ViaModernCollisionShapes;

@Mixin(BlockFence.class)
public abstract class MixinBlockFenceVia {
   @Inject(method = "addCollisionBoxesToList", at = @At("HEAD"), cancellable = true, require = 1, expect = 1, allow = 1)
   private void boop$modernFenceCollisions(
      World world, BlockPos pos, IBlockState state, AxisAlignedBB mask, List<AxisAlignedBB> result, Entity entity, CallbackInfo callback
   ) {
      if (world != null && world.field_72995_K && ViaHooks.nativeModernTerrainPhysics(Minecraft.func_71410_x().field_71439_g)) {
         BlockFence fence = (BlockFence)(Object)this;
         double[][] pieces = ViaModernCollisionShapes.fenceBounds(
            pos.func_177958_n(),
            pos.func_177956_o(),
            pos.func_177952_p(),
            ViaModernBlockCollision.fenceConnection(fence, world, pos.func_177978_c(), EnumFacing.NORTH),
            ViaModernBlockCollision.fenceConnection(fence, world, pos.func_177974_f(), EnumFacing.EAST),
            ViaModernBlockCollision.fenceConnection(fence, world, pos.func_177968_d(), EnumFacing.SOUTH),
            ViaModernBlockCollision.fenceConnection(fence, world, pos.func_177976_e(), EnumFacing.WEST)
         );

         for (double[] b : pieces) {
            AxisAlignedBB box = new AxisAlignedBB(b[0], b[1], b[2], b[3], b[4], b[5]);
            if (box.func_72326_a(mask)) {
               result.add(box);
            }
         }

         callback.cancel();
      }
   }
}
