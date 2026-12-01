package xyz.daikirai.via.modern;

/** Official 26.3 swim blending and the three-phase breaststroke; independent of OpenGL. */
public final class ViaSwimmingAnimation {
    private float swimAmount, swimAmountO;

    public void tick(boolean swimming) {
        swimAmountO = swimAmount;
        swimAmount = swimming ? Math.min(1F, swimAmount + .09F) : Math.max(0F, swimAmount - .09F);
    }

    public float amount(float partial) { return lerp(partial, swimAmountO, swimAmount); }

    public static float bodyPitch(float amount, float pitch, boolean inWater) {
        return lerp(amount, 0F, inWater ? -90F - pitch : -90F);
    }

    public static void pose(Pose pose, float walk, float amount, boolean fallFlying,
                            boolean usingItem, boolean rightBusy, boolean leftBusy) {
        if (!fallFlying) pose.head.xRot = rotLerpRad(amount, pose.head.xRot, -.7853982F);
        float phase = walk % 26F;
        float right = rightBusy ? 0F : amount, left = leftBusy ? 0F : amount;
        if (!usingItem) {
            if (phase < 14F) {
                pose.leftArm.xRot = rotLerpRad(left, pose.leftArm.xRot, 0F);
                pose.rightArm.xRot = lerp(right, pose.rightArm.xRot, 0F);
                pose.leftArm.yRot = rotLerpRad(left, pose.leftArm.yRot, (float)Math.PI);
                pose.rightArm.yRot = lerp(right, pose.rightArm.yRot, (float)Math.PI);
                pose.leftArm.zRot = rotLerpRad(left, pose.leftArm.zRot,
                        (float)Math.PI + 1.8707964F * quadraticArmUpdate(phase) / quadraticArmUpdate(14F));
                pose.rightArm.zRot = lerp(right, pose.rightArm.zRot,
                        (float)Math.PI - 1.8707964F * quadraticArmUpdate(phase) / quadraticArmUpdate(14F));
            } else if (phase < 22F) {
                float progress = (phase - 14F) / 8F;
                pose.leftArm.xRot = rotLerpRad(left, pose.leftArm.xRot, 1.5707964F * progress);
                pose.rightArm.xRot = lerp(right, pose.rightArm.xRot, 1.5707964F * progress);
                pose.leftArm.yRot = rotLerpRad(left, pose.leftArm.yRot, (float)Math.PI);
                pose.rightArm.yRot = lerp(right, pose.rightArm.yRot, (float)Math.PI);
                pose.leftArm.zRot = rotLerpRad(left, pose.leftArm.zRot, 5.012389F - 1.8707964F * progress);
                pose.rightArm.zRot = lerp(right, pose.rightArm.zRot, 1.2707963F + 1.8707964F * progress);
            } else if (phase < 26F) {
                float progress = (phase - 22F) / 4F;
                pose.leftArm.xRot = rotLerpRad(left, pose.leftArm.xRot, 1.5707964F - 1.5707964F * progress);
                pose.rightArm.xRot = lerp(right, pose.rightArm.xRot, 1.5707964F - 1.5707964F * progress);
                pose.leftArm.yRot = rotLerpRad(left, pose.leftArm.yRot, (float)Math.PI);
                pose.rightArm.yRot = lerp(right, pose.rightArm.yRot, (float)Math.PI);
                pose.leftArm.zRot = rotLerpRad(left, pose.leftArm.zRot, (float)Math.PI);
                pose.rightArm.zRot = lerp(right, pose.rightArm.zRot, (float)Math.PI);
            }
        }
        pose.leftLeg.xRot = lerp(amount, pose.leftLeg.xRot,
                .3F * cos((double)(walk * .33333334F + (float)Math.PI)));
        pose.rightLeg.xRot = lerp(amount, pose.rightLeg.xRot, .3F * cos((double)(walk * .33333334F)));
    }

    private static float quadraticArmUpdate(float phase) { return -65F * phase + phase * phase; }
    public static float lerp(float partial, float from, float to) { return from + partial * (to - from); }
    public static float rotLerpRad(float partial, float from, float to) {
        float difference = to - from;
        while (difference < -(float)Math.PI) difference += 6.2831855F;
        while (difference >= (float)Math.PI) difference -= 6.2831855F;
        return from + partial * difference;
    }
    public static float cos(double angle) { return ViaElytraPhysics.cos(angle); }

    public static final class Part { public float xRot, yRot, zRot; }
    public static final class Pose {
        public final Part head = new Part(), rightArm = new Part(), leftArm = new Part();
        public final Part rightLeg = new Part(), leftLeg = new Part();
    }
}
