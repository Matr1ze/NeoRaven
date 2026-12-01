package xyz.daikirai.mixin.via.entity;

import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernCollisionPhysics;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

/** Replaces only native collision resolution, preserving moveEntity's original pre/post processing. */
@Mixin(Entity.class)
public abstract class MixinEntityCollisionVia {
    @Unique
    private final Deque<double[]> boop$collisionFrames = new ArrayDeque<double[]>();

    @Shadow private void resetPositionToBB() { throw new AssertionError(); }

    @Redirect(method = "moveEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getCollidingBoundingBoxes(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/AxisAlignedBB;)Ljava/util/List;",
            ordinal = 3), require = 1, expect = 1, allow = 1)
    private List<AxisAlignedBB> boop$resolveCollision(World world, Entity entity, AxisAlignedBB query,
                                                    double x, double y, double z) {
        boolean modern = entity instanceof EntityPlayerSP
                && ViaHooks.nativeModernTerrainPhysics((EntityPlayerSP) entity);
        if (!modern && boop$collisionFrames.isEmpty()) return world.getCollidingBoundingBoxes(entity, query);
        double[] frame = new double[16];
        boop$collisionFrames.push(frame);
        try {
            if (!modern) return world.getCollidingBoundingBoxes(entity, query);
            frame[7] = entity.motionX;
            frame[8] = entity.motionZ;
            AxisAlignedBB original = entity.getEntityBoundingBox();
            double[] box = boop$bounds(original);
            List<double[]> obstacles = boop$bounds(world.getCollidingBoundingBoxes(entity, query));
            double[] result = ViaModernCollisionPhysics.collide(box, x, y, z, obstacles);
            double[] stepQuery = ViaModernCollisionPhysics.stepQuery(box, x, y, z, result, entity.stepHeight, entity.onGround);
            if (stepQuery != null) {
                AxisAlignedBB raisedQuery = new AxisAlignedBB(stepQuery[0], stepQuery[1], stepQuery[2],
                        stepQuery[3], stepQuery[4], stepQuery[5]);
                result = ViaModernCollisionPhysics.step(box, x, y, z, result, entity.stepHeight,
                        boop$bounds(world.getCollidingBoundingBoxes(entity, raisedQuery)));
            }
            frame[0] = 1.0D;
            frame[1] = result[0];
            frame[2] = result[1];
            frame[3] = result[2];
            frame[4] = x;
            frame[5] = y;
            frame[6] = z;
            frame[9] = ViaModernCollisionPhysics.appliesMovement(x, y, z, result) ? 1.0D : 0.0D;
            if (frame[9] == 0.0D) System.arraycopy(box, 0, frame, 10, 6);
            // This adapter is consumed only by the three redirected initial offset loops below.
            // Native stepping is disabled for this frame; no adapter enters another world query.
            return Collections.singletonList(original);
        } catch (RuntimeException | Error failure) {
            boop$collisionFrames.pop();
            throw failure;
        }
    }

    @Redirect(method = "moveEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/AxisAlignedBB;calculateYOffset(Lnet/minecraft/util/AxisAlignedBB;D)D",
            ordinal = 0), require = 1, expect = 1, allow = 1)
    private double boop$resolvedY(AxisAlignedBB obstacle, AxisAlignedBB box, double original) {
        double[] frame = boop$collisionFrames.peek();
        return frame != null && frame[0] != 0.0D ? frame[2] : obstacle.calculateYOffset(box, original);
    }

    @Redirect(method = "moveEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/AxisAlignedBB;calculateXOffset(Lnet/minecraft/util/AxisAlignedBB;D)D",
            ordinal = 0), require = 1, expect = 1, allow = 1)
    private double boop$resolvedX(AxisAlignedBB obstacle, AxisAlignedBB box, double original) {
        double[] frame = boop$collisionFrames.peek();
        return frame != null && frame[0] != 0.0D ? frame[1] : obstacle.calculateXOffset(box, original);
    }

    @Redirect(method = "moveEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/AxisAlignedBB;calculateZOffset(Lnet/minecraft/util/AxisAlignedBB;D)D",
            ordinal = 0), require = 1, expect = 1, allow = 1)
    private double boop$resolvedZ(AxisAlignedBB obstacle, AxisAlignedBB box, double original) {
        double[] frame = boop$collisionFrames.peek();
        return frame != null && frame[0] != 0.0D ? frame[3] : obstacle.calculateZOffset(box, original);
    }

    @Redirect(method = "moveEntity", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;stepHeight:F",
            opcode = Opcodes.GETFIELD, ordinal = 0), require = 1, expect = 1, allow = 1)
    private float boop$skipNativeStep(Entity entity) {
        double[] frame = boop$collisionFrames.peek();
        return frame != null && frame[0] != 0.0D ? 0.0F : entity.stepHeight;
    }

    @Redirect(method = "moveEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/Entity;resetPositionToBB()V", ordinal = 1),
            require = 1, expect = 1, allow = 1)
    private void boop$applyResolvedPosition(Entity entity) {
        double[] frame = boop$collisionFrames.peek();
        if (frame != null && frame[0] != 0.0D && frame[9] == 0.0D) {
            // 26.3 Entity.move's length-squared guard suppresses only the position commit.
            // Keep the resolved locals for collision flags, support lookup and restitution.
            entity.setEntityBoundingBox(new AxisAlignedBB(frame[10], frame[11], frame[12],
                    frame[13], frame[14], frame[15]));
        } else resetPositionToBB();
    }

    @Redirect(method = "moveEntity", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;isCollidedHorizontally:Z",
            opcode = Opcodes.PUTFIELD, ordinal = 0), require = 1, expect = 1, allow = 1)
    private void boop$modernHorizontalCollision(Entity entity, boolean original) {
        double[] frame = boop$collisionFrames.peek();
        entity.isCollidedHorizontally = frame != null && frame[0] != 0.0D
                ? !ViaModernCollisionPhysics.horizontalEqual(frame[4], frame[1])
                    || !ViaModernCollisionPhysics.horizontalEqual(frame[6], frame[3]) : original;
    }

    @Redirect(method = "moveEntity", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;motionX:D",
            opcode = Opcodes.PUTFIELD, ordinal = 1), require = 1, expect = 1, allow = 1)
    private void boop$modernStopX(Entity entity, double original) {
        double[] frame = boop$collisionFrames.peek();
        entity.motionX = frame != null && frame[0] != 0.0D
                && ViaModernCollisionPhysics.horizontalEqual(frame[4], frame[1]) ? frame[7] : original;
    }

    @Redirect(method = "moveEntity", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;motionZ:D",
            opcode = Opcodes.PUTFIELD, ordinal = 1), require = 1, expect = 1, allow = 1)
    private void boop$modernStopZ(Entity entity, double original) {
        double[] frame = boop$collisionFrames.peek();
        entity.motionZ = frame != null && frame[0] != 0.0D
                && ViaModernCollisionPhysics.horizontalEqual(frame[6], frame[3]) ? frame[8] : original;
    }

    @Inject(method = "moveEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;canTriggerWalking()Z"),
            require = 1, expect = 1, allow = 1)
    private void boop$finishCollision(double x, double y, double z, CallbackInfo callback) {
        // This unconditional point follows native collision flags, velocity clearing and onLanded,
        // and precedes walking/block effects. HEAD cancellation and noClip never create a frame.
        boop$collisionFrames.poll();
    }

    @Unique
    private static double[] boop$bounds(AxisAlignedBB box) {
        return new double[] { box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ };
    }

    @Unique
    private static List<double[]> boop$bounds(List<AxisAlignedBB> boxes) {
        List<double[]> bounds = new ArrayList<double[]>(boxes.size());
        for (AxisAlignedBB box : boxes) bounds.add(boop$bounds(box));
        return bounds;
    }
}
