package xyz.daikirai.mixin.via.world;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.daikirai.via.modern.ViaModernBlockSelection;

@Mixin(World.class)
public abstract class MixinWorldModernSelectionVia {
   @Inject(
      method = "rayTraceBlocks(Lnet/minecraft/util/Vec3;Lnet/minecraft/util/Vec3;ZZZ)Lnet/minecraft/util/MovingObjectPosition;",
      at = @At("HEAD"),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$beginSourceRay(
      Vec3 from, Vec3 to, boolean liquids, boolean ignoreEmpty, boolean lastMiss, CallbackInfoReturnable<MovingObjectPosition> callback
   ) {
      ViaModernBlockSelection.beginRay((World)(Object)this, from, to);
   }

   @Inject(
      method = "rayTraceBlocks(Lnet/minecraft/util/Vec3;Lnet/minecraft/util/Vec3;ZZZ)Lnet/minecraft/util/MovingObjectPosition;",
      at = @At("RETURN"),
      require = 1
   )
   private void boop$endSourceRay(
      Vec3 from, Vec3 to, boolean liquids, boolean ignoreEmpty, boolean lastMiss, CallbackInfoReturnable<MovingObjectPosition> callback
   ) {
      ViaModernBlockSelection.endRay();
   }

   @Redirect(
      method = "rayTraceBlocks(Lnet/minecraft/util/Vec3;Lnet/minecraft/util/Vec3;ZZZ)Lnet/minecraft/util/MovingObjectPosition;",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getBlockState(Lnet/minecraft/util/BlockPos;)Lnet/minecraft/block/state/IBlockState;"),
      require = 2,
      expect = 2,
      allow = 2
   )
   private IBlockState boop$captureSourceRay(World world, BlockPos pos) {
      ViaModernBlockSelection.rayPosition(pos);
      return world.func_180495_p(pos);
   }

   @Redirect(
      method = "rayTraceBlocks(Lnet/minecraft/util/Vec3;Lnet/minecraft/util/Vec3;ZZZ)Lnet/minecraft/util/MovingObjectPosition;",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;canCollideCheck(Lnet/minecraft/block/state/IBlockState;Z)Z"),
      require = 2,
      expect = 2,
      allow = 2
   )
   private boolean boop$sourceRayEnabled(Block block, IBlockState state, boolean liquids) {
      AxisAlignedBB[] boxes = ViaModernBlockSelection.boxes((World)(Object)this, ViaModernBlockSelection.rayPosition());
      return boxes == null ? block.func_176209_a(state, liquids) : boxes.length != 0;
   }

   @Redirect(
      method = "rayTraceBlocks(Lnet/minecraft/util/Vec3;Lnet/minecraft/util/Vec3;ZZZ)Lnet/minecraft/util/MovingObjectPosition;",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/block/Block;getCollisionBoundingBox(Lnet/minecraft/world/World;Lnet/minecraft/util/BlockPos;Lnet/minecraft/block/state/IBlockState;)Lnet/minecraft/util/AxisAlignedBB;"
      ),
      require = 2,
      expect = 2,
      allow = 2
   )
   private AxisAlignedBB boop$sourceRayBounds(Block block, World world, BlockPos pos, IBlockState state) {
      AxisAlignedBB[] boxes = ViaModernBlockSelection.boxes(world, pos);
      return boxes == null ? block.func_180640_a(world, pos, state) : ViaModernBlockSelection.bounds(boxes);
   }

   @Redirect(
      method = "rayTraceBlocks(Lnet/minecraft/util/Vec3;Lnet/minecraft/util/Vec3;ZZZ)Lnet/minecraft/util/MovingObjectPosition;",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/block/Block;collisionRayTrace(Lnet/minecraft/world/World;Lnet/minecraft/util/BlockPos;Lnet/minecraft/util/Vec3;Lnet/minecraft/util/Vec3;)Lnet/minecraft/util/MovingObjectPosition;"
      ),
      require = 2,
      expect = 2,
      allow = 2
   )
   private MovingObjectPosition boop$sourceRayClip(Block block, World world, BlockPos pos, Vec3 from, Vec3 to) {
      AxisAlignedBB[] boxes = ViaModernBlockSelection.boxes(world, pos);
      return boxes == null ? block.func_180636_a(world, pos, from, to) : ViaModernBlockSelection.clipRay(world, boxes, pos, from, to);
   }
}
