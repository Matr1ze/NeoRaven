package xyz.daikirai.mixin.via.world;

import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import xyz.daikirai.via.modern.ViaModernWorldCollision;

@Mixin(World.class)
public abstract class MixinWorldModernCollisionVia {
   @Redirect(
      method = "getCollidingBoundingBoxes",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/block/Block;addCollisionBoxesToList(Lnet/minecraft/world/World;Lnet/minecraft/util/BlockPos;Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/AxisAlignedBB;Ljava/util/List;Lnet/minecraft/entity/Entity;)V"
      ),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$sourceEntityCollisions(
      Block block, World world, BlockPos pos, IBlockState state, AxisAlignedBB query, List<AxisAlignedBB> result, Entity entity
   ) {
      if (!ViaModernWorldCollision.append(world, pos, state, query, result, entity)) {
         block.func_180638_a(world, pos, state, query, result, entity);
      }
   }

   @Redirect(
      method = "getCollisionBoxes",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/block/Block;addCollisionBoxesToList(Lnet/minecraft/world/World;Lnet/minecraft/util/BlockPos;Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/AxisAlignedBB;Ljava/util/List;Lnet/minecraft/entity/Entity;)V"
      ),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$sourceBlockCollisions(
      Block block, World world, BlockPos pos, IBlockState state, AxisAlignedBB query, List<AxisAlignedBB> result, Entity entity
   ) {
      if (!ViaModernWorldCollision.append(world, pos, state, query, result, entity)) {
         block.func_180638_a(world, pos, state, query, result, entity);
      }
   }
}
