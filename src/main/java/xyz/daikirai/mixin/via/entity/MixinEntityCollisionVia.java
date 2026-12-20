package xyz.daikirai.mixin.via.entity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaModernCollisionPhysics;

@Mixin(Entity.class)
public abstract class MixinEntityCollisionVia {
   @Unique
   private final Deque<double[]> boop$collisionFrames = new ArrayDeque<>();

   @Shadow
   private void func_174829_m() {
      throw new AssertionError();
   }

   @Redirect(
      method = "moveEntity",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/World;getCollidingBoundingBoxes(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/AxisAlignedBB;)Ljava/util/List;",
         ordinal = 3
      ),
      require = 1,
      expect = 1,
      allow = 1
   )
   private List<AxisAlignedBB> boop$resolveCollision(World world, Entity entity, AxisAlignedBB query, double x, double y, double z) {
      boolean modern = entity instanceof EntityPlayerSP && ViaHooks.nativeModernTerrainPhysics((EntityPlayerSP)entity);
      if (!modern && this.boop$collisionFrames.isEmpty()) {
         return world.func_72945_a(entity, query);
      }

      double[] frame = new double[16];
      this.boop$collisionFrames.push(frame);

      try {
         if (!modern) {
            return world.func_72945_a(entity, query);
         }

         frame[7] = entity.field_70159_w;
         frame[8] = entity.field_70179_y;
         AxisAlignedBB original = entity.func_174813_aQ();
         double[] box = boop$bounds(original);
         List<double[]> obstacles = boop$bounds(world.func_72945_a(entity, query));
         double[] result = ViaModernCollisionPhysics.collide(box, x, y, z, obstacles);
         double[] stepQuery = ViaModernCollisionPhysics.stepQuery(box, x, y, z, result, entity.field_70138_W, entity.field_70122_E);
         if (stepQuery != null) {
            AxisAlignedBB raisedQuery = new AxisAlignedBB(stepQuery[0], stepQuery[1], stepQuery[2], stepQuery[3], stepQuery[4], stepQuery[5]);
            result = ViaModernCollisionPhysics.step(box, x, y, z, result, entity.field_70138_W, boop$bounds(world.func_72945_a(entity, raisedQuery)));
         }

         frame[0] = 1.0;
         frame[1] = result[0];
         frame[2] = result[1];
         frame[3] = result[2];
         frame[4] = x;
         frame[5] = y;
         frame[6] = z;
         frame[9] = ViaModernCollisionPhysics.appliesMovement(x, y, z, result) ? 1.0 : 0.0;
         if (frame[9] == 0.0) {
            System.arraycopy(box, 0, frame, 10, 6);
         }

         return Collections.singletonList(original);
      } catch (RuntimeException | Error failure) {
         this.boop$collisionFrames.pop();
         throw failure;
      }
   }

   @Redirect(
      method = "moveEntity",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/util/AxisAlignedBB;calculateYOffset(Lnet/minecraft/util/AxisAlignedBB;D)D", ordinal = 0),
      require = 1,
      expect = 1,
      allow = 1
   )
   private double boop$resolvedY(AxisAlignedBB obstacle, AxisAlignedBB box, double original) {
      double[] frame = this.boop$collisionFrames.peek();
      return frame != null && frame[0] != 0.0 ? frame[2] : obstacle.func_72323_b(box, original);
   }

   @Redirect(
      method = "moveEntity",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/util/AxisAlignedBB;calculateXOffset(Lnet/minecraft/util/AxisAlignedBB;D)D", ordinal = 0),
      require = 1,
      expect = 1,
      allow = 1
   )
   private double boop$resolvedX(AxisAlignedBB obstacle, AxisAlignedBB box, double original) {
      double[] frame = this.boop$collisionFrames.peek();
      return frame != null && frame[0] != 0.0 ? frame[1] : obstacle.func_72316_a(box, original);
   }

   @Redirect(
      method = "moveEntity",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/util/AxisAlignedBB;calculateZOffset(Lnet/minecraft/util/AxisAlignedBB;D)D", ordinal = 0),
      require = 1,
      expect = 1,
      allow = 1
   )
   private double boop$resolvedZ(AxisAlignedBB obstacle, AxisAlignedBB box, double original) {
      double[] frame = this.boop$collisionFrames.peek();
      return frame != null && frame[0] != 0.0 ? frame[3] : obstacle.func_72322_c(box, original);
   }

   @Redirect(
      method = "moveEntity",
      at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;stepHeight:F", opcode = 180, ordinal = 0),
      require = 1,
      expect = 1,
      allow = 1
   )
   private float boop$skipNativeStep(Entity entity) {
      double[] frame = this.boop$collisionFrames.peek();
      return frame != null && frame[0] != 0.0 ? 0.0F : entity.field_70138_W;
   }

   @Redirect(
      method = "moveEntity",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;resetPositionToBB()V", ordinal = 1),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$applyResolvedPosition(Entity entity) {
      double[] frame = this.boop$collisionFrames.peek();
      if (frame != null && frame[0] != 0.0 && frame[9] == 0.0) {
         entity.func_174826_a(new AxisAlignedBB(frame[10], frame[11], frame[12], frame[13], frame[14], frame[15]));
      } else {
         this.func_174829_m();
      }
   }

   @Redirect(
      method = "moveEntity",
      at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;isCollidedHorizontally:Z", opcode = 181, ordinal = 0),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$modernHorizontalCollision(Entity entity, boolean original) {
      double[] frame = this.boop$collisionFrames.peek();
      entity.field_70123_F = frame != null && frame[0] != 0.0
         ? !ViaModernCollisionPhysics.horizontalEqual(frame[4], frame[1]) || !ViaModernCollisionPhysics.horizontalEqual(frame[6], frame[3])
         : original;
   }

   @Redirect(
      method = "moveEntity",
      at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;motionX:D", opcode = 181, ordinal = 1),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$modernStopX(Entity entity, double original) {
      double[] frame = this.boop$collisionFrames.peek();
      entity.field_70159_w = frame != null && frame[0] != 0.0 && ViaModernCollisionPhysics.horizontalEqual(frame[4], frame[1]) ? frame[7] : original;
   }

   @Redirect(
      method = "moveEntity",
      at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;motionZ:D", opcode = 181, ordinal = 1),
      require = 1,
      expect = 1,
      allow = 1
   )
   private void boop$modernStopZ(Entity entity, double original) {
      double[] frame = this.boop$collisionFrames.peek();
      entity.field_70179_y = frame != null && frame[0] != 0.0 && ViaModernCollisionPhysics.horizontalEqual(frame[6], frame[3]) ? frame[8] : original;
   }

   @Inject(method = "moveEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;canTriggerWalking()Z"), require = 1, expect = 1, allow = 1)
   private void boop$finishCollision(double x, double y, double z, CallbackInfo callback) {
      this.boop$collisionFrames.poll();
   }

   @Unique
   private static double[] boop$bounds(AxisAlignedBB box) {
      return new double[]{box.field_72340_a, box.field_72338_b, box.field_72339_c, box.field_72336_d, box.field_72337_e, box.field_72334_f};
   }

   @Unique
   private static List<double[]> boop$bounds(List<AxisAlignedBB> boxes) {
      List<double[]> bounds = new ArrayList<>(boxes.size());

      for (AxisAlignedBB box : boxes) {
         bounds.add(boop$bounds(box));
      }

      return bounds;
   }
}
