package xyz.daikirai.mixin.via.entity;

import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernEdgeCollision;
import xyz.daikirai.via.modern.ViaModernMovementPhysics;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;

/** Adapts only the existing native sneak-edge guards and their first three support queries. */
@Mixin(Entity.class)
public abstract class MixinEntityMovementVia {
    @Redirect(method = "moveEntity", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;onGround:Z",
            opcode = Opcodes.GETFIELD, ordinal = 0), require = 1, expect = 1, allow = 1)
    private boolean boop$modernEdgeSupport(Entity entity, double movementX, double movementY, double movementZ) {
        if (!boop$usesModernEdge(entity)) return entity.onGround;
        EntityPlayerSP player = (EntityPlayerSP) entity;
        boolean clear = true;
        if (ViaModernEdgeCollision.needsSupportProbe(player.capabilities.isFlying, movementY,
                player.onGround, player.fallDistance, player.stepHeight)) {
            AxisAlignedBB probe = boop$footBox(player, 0.0D, 0.0D, player.stepHeight - (double) player.fallDistance);
            clear = player.worldObj.getCollidingBoundingBoxes(player, probe).isEmpty();
        }
        return ViaModernEdgeCollision.shouldClip(player.capabilities.isFlying, movementY,
                player.onGround, player.fallDistance, player.stepHeight, clear);
    }

    @Redirect(method = "moveEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getCollidingBoundingBoxes(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/AxisAlignedBB;)Ljava/util/List;",
            ordinal = 0), require = 1, expect = 1, allow = 1)
    private List<AxisAlignedBB> boop$modernEdgeX(World world, Entity entity, AxisAlignedBB nativeBox,
                                               double movementX, double movementY, double movementZ) {
        return boop$edgeCollisions(world, entity, nativeBox, movementX, 0.0D);
    }

    @Redirect(method = "moveEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getCollidingBoundingBoxes(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/AxisAlignedBB;)Ljava/util/List;",
            ordinal = 1), require = 1, expect = 1, allow = 1)
    private List<AxisAlignedBB> boop$modernEdgeZ(World world, Entity entity, AxisAlignedBB nativeBox,
                                               double movementX, double movementY, double movementZ) {
        return boop$edgeCollisions(world, entity, nativeBox, 0.0D, movementZ);
    }

    @Redirect(method = "moveEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getCollidingBoundingBoxes(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/AxisAlignedBB;)Ljava/util/List;",
            ordinal = 2), require = 1, expect = 1, allow = 1)
    private List<AxisAlignedBB> boop$modernEdgeXZ(World world, Entity entity, AxisAlignedBB nativeBox,
                                                double movementX, double movementY, double movementZ) {
        return boop$edgeCollisions(world, entity, nativeBox, movementX, movementZ);
    }

    private static boolean boop$usesModernEdge(Entity entity) {
        return entity instanceof EntityPlayerSP
                && ViaHooks.nativeMovementPhysicsMode((EntityPlayerSP) entity) == ViaModernMovementPhysics.MODERN_HORIZONTAL_VECTOR;
    }

    private static List<AxisAlignedBB> boop$edgeCollisions(World world, Entity entity, AxisAlignedBB nativeBox,
                                                          double movementX, double movementZ) {
        AxisAlignedBB query = boop$usesModernEdge(entity)
                ? boop$footBox(entity, movementX, movementZ, entity.stepHeight) : nativeBox;
        return world.getCollidingBoundingBoxes(entity, query);
    }

    private static AxisAlignedBB boop$footBox(Entity entity, double movementX, double movementZ, double depth) {
        AxisAlignedBB box = entity.getEntityBoundingBox();
        double[] bounds = ViaModernEdgeCollision.footBox(box.minX, box.minY, box.minZ, box.maxX, box.maxZ,
                movementX, movementZ, depth);
        return new AxisAlignedBB(bounds[0], bounds[1], bounds[2], bounds[3], bounds[4], bounds[5]);
    }
}
