package xyz.daikirai.mixin.via.entity;

import java.util.List;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernEdgeCollision;

@Mixin(Entity.class)
public abstract class MixinEntityMovementVia {
   @Redirect(
      method = "moveEntity",
      at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;onGround:Z", opcode = 180, ordinal = 0),
      require = 1,
      expect = 1,
      allow = 1
   )
   private boolean boop$modernEdgeSupport(Entity entity, double movementX, double movementY, double movementZ) {
      if (!boop$usesModernEdge(entity)) {
         return entity.field_70122_E;
      }

      EntityPlayerSP player = (EntityPlayerSP)entity;
      boolean clear = true;
      if (ViaModernEdgeCollision.needsSupportProbe(
         player.field_71075_bZ.field_75100_b, movementY, player.field_70122_E, player.field_70143_R, player.field_70138_W
      )) {
         AxisAlignedBB probe = boop$footBox(player, 0.0, 0.0, (double)player.field_70138_W - player.field_70143_R);
         clear = player.field_70170_p.func_72945_a(player, probe).isEmpty();
      }

      return ViaModernEdgeCollision.shouldClip(
         player.field_71075_bZ.field_75100_b, movementY, player.field_70122_E, player.field_70143_R, player.field_70138_W, clear
      );
   }

   @Redirect(
      method = "moveEntity",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/World;getCollidingBoundingBoxes(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/AxisAlignedBB;)Ljava/util/List;",
         ordinal = 0
      ),
      require = 1,
      expect = 1,
      allow = 1
   )
   private List<AxisAlignedBB> boop$modernEdgeX(World world, Entity entity, AxisAlignedBB nativeBox, double movementX, double movementY, double movementZ) {
      return boop$edgeCollisions(world, entity, nativeBox, movementX, 0.0);
   }

   @Redirect(
      method = "moveEntity",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/World;getCollidingBoundingBoxes(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/AxisAlignedBB;)Ljava/util/List;",
         ordinal = 1
      ),
      require = 1,
      expect = 1,
      allow = 1
   )
   private List<AxisAlignedBB> boop$modernEdgeZ(World world, Entity entity, AxisAlignedBB nativeBox, double movementX, double movementY, double movementZ) {
      return boop$edgeCollisions(world, entity, nativeBox, 0.0, movementZ);
   }

   @Redirect(
      method = "moveEntity",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/World;getCollidingBoundingBoxes(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/AxisAlignedBB;)Ljava/util/List;",
         ordinal = 2
      ),
      require = 1,
      expect = 1,
      allow = 1
   )
   private List<AxisAlignedBB> boop$modernEdgeXZ(World world, Entity entity, AxisAlignedBB nativeBox, double movementX, double movementY, double movementZ) {
      return boop$edgeCollisions(world, entity, nativeBox, movementX, movementZ);
   }

   private static boolean boop$usesModernEdge(Entity entity) {
      return entity instanceof EntityPlayerSP && ViaHooks.nativeMovementPhysicsMode((EntityPlayerSP)entity) == 2;
   }

   private static List<AxisAlignedBB> boop$edgeCollisions(World world, Entity entity, AxisAlignedBB nativeBox, double movementX, double movementZ) {
      AxisAlignedBB query = boop$usesModernEdge(entity) ? boop$footBox(entity, movementX, movementZ, entity.field_70138_W) : nativeBox;
      return world.func_72945_a(entity, query);
   }

   private static AxisAlignedBB boop$footBox(Entity entity, double movementX, double movementZ, double depth) {
      AxisAlignedBB box = entity.func_174813_aQ();
      double[] bounds = ViaModernEdgeCollision.footBox(
         box.field_72340_a, box.field_72338_b, box.field_72339_c, box.field_72336_d, box.field_72334_f, movementX, movementZ, depth
      );
      return new AxisAlignedBB(bounds[0], bounds[1], bounds[2], bounds[3], bounds[4], bounds[5]);
   }
}
