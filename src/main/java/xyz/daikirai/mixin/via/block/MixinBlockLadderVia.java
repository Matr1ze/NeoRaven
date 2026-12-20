package xyz.daikirai.mixin.via.block;

import net.minecraft.block.BlockLadder;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernFluidMovement;

@Mixin(BlockLadder.class)
public abstract class MixinBlockLadderVia {
   @Inject(method = "getCollisionBoundingBox", at = @At("HEAD"), cancellable = true, require = 1, expect = 1, allow = 1)
   private void boop$ladderCollision(World world, BlockPos pos, IBlockState state, CallbackInfoReturnable<AxisAlignedBB> callback) {
      AxisAlignedBB modern = boop$modernLadderBox(world, pos, state);
      if (modern != null) {
         callback.setReturnValue(modern);
      }
   }

   @Inject(method = "getSelectedBoundingBox", at = @At("HEAD"), cancellable = true, require = 1, expect = 1, allow = 1)
   private void boop$ladderOutline(World world, BlockPos pos, CallbackInfoReturnable<AxisAlignedBB> callback) {
      AxisAlignedBB modern = boop$modernLadderBox(world, pos, world.func_180495_p(pos));
      if (modern != null) {
         callback.setReturnValue(modern);
      }
   }

   @Unique
   private static AxisAlignedBB boop$modernLadderBox(World world, BlockPos pos, IBlockState state) {
      if (world != null
         && world.field_72995_K
         && ViaHooks.nativeModernTerrainPhysics(Minecraft.func_71410_x().field_71439_g)
         && state.func_177230_c() instanceof BlockLadder) {
         EnumFacing facing = (EnumFacing)state.func_177229_b(BlockLadder.field_176382_a);
         double[] b = ViaModernFluidMovement.ladderBounds(facing.func_176745_a(), pos.func_177958_n(), pos.func_177956_o(), pos.func_177952_p());
         return b == null ? null : new AxisAlignedBB(b[0], b[1], b[2], b[3], b[4], b[5]);
      } else {
         return null;
      }
   }
}
