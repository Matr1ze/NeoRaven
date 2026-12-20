package xyz.daikirai.via.modern;

public final class ViaSwimmingAnimation {
   private float swimAmount;
   private float swimAmountO;

   public void tick(boolean swimming) {
      this.swimAmountO = this.swimAmount;
      this.swimAmount = swimming ? Math.min(1.0F, this.swimAmount + 0.09F) : Math.max(0.0F, this.swimAmount - 0.09F);
   }

   public float amount(float partial) {
      return lerp(partial, this.swimAmountO, this.swimAmount);
   }

   public static float bodyPitch(float amount, float pitch, boolean inWater) {
      return lerp(amount, 0.0F, inWater ? -90.0F - pitch : -90.0F);
   }

   public static void pose(ViaSwimmingAnimation.Pose pose, float walk, float amount, boolean fallFlying, boolean usingItem, boolean rightBusy, boolean leftBusy) {
      if (!fallFlying) {
         pose.head.xRot = rotLerpRad(amount, pose.head.xRot, (float) (-Math.PI / 4));
      }

      float phase = walk % 26.0F;
      float right = rightBusy ? 0.0F : amount;
      float left = leftBusy ? 0.0F : amount;
      if (!usingItem) {
         if (phase < 14.0F) {
            pose.leftArm.xRot = rotLerpRad(left, pose.leftArm.xRot, 0.0F);
            pose.rightArm.xRot = lerp(right, pose.rightArm.xRot, 0.0F);
            pose.leftArm.yRot = rotLerpRad(left, pose.leftArm.yRot, (float) Math.PI);
            pose.rightArm.yRot = lerp(right, pose.rightArm.yRot, (float) Math.PI);
            pose.leftArm.zRot = rotLerpRad(left, pose.leftArm.zRot, (float) Math.PI + 1.8707964F * quadraticArmUpdate(phase) / quadraticArmUpdate(14.0F));
            pose.rightArm.zRot = lerp(right, pose.rightArm.zRot, (float) Math.PI - 1.8707964F * quadraticArmUpdate(phase) / quadraticArmUpdate(14.0F));
         } else if (phase < 22.0F) {
            float progress = (phase - 14.0F) / 8.0F;
            pose.leftArm.xRot = rotLerpRad(left, pose.leftArm.xRot, (float) (Math.PI / 2) * progress);
            pose.rightArm.xRot = lerp(right, pose.rightArm.xRot, (float) (Math.PI / 2) * progress);
            pose.leftArm.yRot = rotLerpRad(left, pose.leftArm.yRot, (float) Math.PI);
            pose.rightArm.yRot = lerp(right, pose.rightArm.yRot, (float) Math.PI);
            pose.leftArm.zRot = rotLerpRad(left, pose.leftArm.zRot, 5.012389F - 1.8707964F * progress);
            pose.rightArm.zRot = lerp(right, pose.rightArm.zRot, 1.2707963F + 1.8707964F * progress);
         } else if (phase < 26.0F) {
            float progress = (phase - 22.0F) / 4.0F;
            pose.leftArm.xRot = rotLerpRad(left, pose.leftArm.xRot, (float) (Math.PI / 2) - (float) (Math.PI / 2) * progress);
            pose.rightArm.xRot = lerp(right, pose.rightArm.xRot, (float) (Math.PI / 2) - (float) (Math.PI / 2) * progress);
            pose.leftArm.yRot = rotLerpRad(left, pose.leftArm.yRot, (float) Math.PI);
            pose.rightArm.yRot = lerp(right, pose.rightArm.yRot, (float) Math.PI);
            pose.leftArm.zRot = rotLerpRad(left, pose.leftArm.zRot, (float) Math.PI);
            pose.rightArm.zRot = lerp(right, pose.rightArm.zRot, (float) Math.PI);
         }
      }

      pose.leftLeg.xRot = lerp(amount, pose.leftLeg.xRot, 0.3F * cos(walk * 0.33333334F + (float) Math.PI));
      pose.rightLeg.xRot = lerp(amount, pose.rightLeg.xRot, 0.3F * cos(walk * 0.33333334F));
   }

   private static float quadraticArmUpdate(float phase) {
      return -65.0F * phase + phase * phase;
   }

   public static float lerp(float partial, float from, float to) {
      return from + partial * (to - from);
   }

   public static float rotLerpRad(float partial, float from, float to) {
      float difference = to - from;

      while (difference < (float) -Math.PI) {
         difference += (float) (Math.PI * 2);
      }

      while (difference >= (float) Math.PI) {
         difference -= (float) (Math.PI * 2);
      }

      return from + partial * difference;
   }

   public static float cos(double angle) {
      return ViaElytraPhysics.cos(angle);
   }

   public static final class Part {
      public float xRot;
      public float yRot;
      public float zRot;
   }

   public static final class Pose {
      public final ViaSwimmingAnimation.Part head = new ViaSwimmingAnimation.Part();
      public final ViaSwimmingAnimation.Part rightArm = new ViaSwimmingAnimation.Part();
      public final ViaSwimmingAnimation.Part leftArm = new ViaSwimmingAnimation.Part();
      public final ViaSwimmingAnimation.Part rightLeg = new ViaSwimmingAnimation.Part();
      public final ViaSwimmingAnimation.Part leftLeg = new ViaSwimmingAnimation.Part();
   }
}
