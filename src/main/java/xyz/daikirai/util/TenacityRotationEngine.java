package xyz.daikirai.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.MathHelper;

/**
 * Per-module copy of Tenacity's {@code RotationManager} / {@code RotationUtil} smoothing pipeline,
 * used by the Tenacity clients of KillAura2 and Scaffold2.
 *
 * <p>Upstream is a static singleton fed from its own event bus: modules call
 * {@code setRotations(target, speed, MovementFix[, raycast])} from PreUpdate, the manager smooths
 * before MotionEvent, and MotionEvent publishes the result. NeoRaven polls rotations once per tick
 * from {@code getRotations}; this engine keeps the same state machine, with the module driving
 * {@link #setRotations} during its tick, {@link #advance} for the manager's own PreUpdate pass and
 * {@link #finishTick} for the MotionEvent reset.</p>
 */
public final class TenacityRotationEngine {
    public static final int OFF = 0;
    public static final int NORMAL = 1;
    public static final int TRADITIONAL = 2;
    public static final int BACKWARDS_SPRINT = 3;
    /** Not a Tenacity enum member: opts into NeoRaven's own MoveFix remap for this module's rotations. */
    public static final int STRICT = 4;

    public interface RayPredicate {
        boolean test(float yaw, float pitch);
    }

    private static final Minecraft mc = Minecraft.getMinecraft();

    public boolean active;
    public float[] rotations;
    public float[] lastRotations;
    public float[] targetRotations;
    private double rotationSpeed;
    private int movementFix = OFF;
    private RayPredicate raycast;
    private float randomAngle;
    private float offsetX;
    private float offsetY;
    private boolean smoothed;
    /** True for the tick whose rotations were handed to MotionEvent, including the tick active turns off. */
    private boolean published;

    /** Drops every bit of state; the next request starts again from the player's camera. */
    public void reset() {
        active = false;
        rotations = null;
        lastRotations = null;
        targetRotations = null;
        rotationSpeed = 0.0D;
        movementFix = OFF;
        raycast = null;
        randomAngle = 0.0F;
        offsetX = 0.0F;
        offsetY = 0.0F;
        smoothed = false;
        published = false;
    }

    /** Stops publishing rotations without discarding the smoothed angles. */
    public void stop() {
        active = false;
        smoothed = false;
        raycast = null;
        published = false;
    }

    public float[] targetRotation() {
        return targetRotations == null ? null : new float[]{targetRotations[0], targetRotations[1]};
    }

    public int movementFix() {
        return movementFix;
    }

    /** Tenacity's KillAura Snap path forces a fresh smoothing pass. */
    public void markUnsmoothed() {
        smoothed = false;
    }

    /**
     * Mirrors {@code RotationManager.setRotations}: the first call in a tick smooths immediately
     * toward the new target, later calls in the same tick only replace the target.
     */
    public void setRotations(float yaw, float pitch, double speed, int fix, RayPredicate predicate) {
        EntityPlayerSP player = mc.thePlayer;
        if (player == null) {
            return;
        }
        if (rotations == null || lastRotations == null) {
            rotations = new float[]{player.rotationYaw, player.rotationPitch};
            lastRotations = new float[]{player.rotationYaw, player.rotationPitch};
        }
        targetRotations = new float[]{yaw, pitch};
        rotationSpeed = speed * 18.0D;
        movementFix = fix;
        raycast = predicate;
        active = true;
        if (!smoothed) {
            smooth();
        }
    }

    /** Mirrors {@code RotationManager.onPreUpdate}: the manager's own pass after module updates. */
    public void advance() {
        if (!active) {
            return;
        }
        EntityPlayerSP player = mc.thePlayer;
        if (player == null) {
            return;
        }
        if (rotations == null || lastRotations == null || targetRotations == null) {
            rotations = new float[]{player.rotationYaw, player.rotationPitch};
            lastRotations = new float[]{player.rotationYaw, player.rotationPitch};
            targetRotations = new float[]{player.rotationYaw, player.rotationPitch};
        }
        if (!smoothed) {
            smooth();
        }
        if (movementFix == BACKWARDS_SPRINT && rotations != null) {
            backwardsSprint(player);
        }
    }

    /**
     * Mirrors {@code RotationManager.onMotionEvent(PRE)} at the end of the tick: the published
     * angle becomes the next starting point and the smoothed flag is cleared for the next tick.
     */
    public void finishTick() {
        EntityPlayerSP player = mc.thePlayer;
        boolean wasActive = active && rotations != null;
        published = wasActive;
        if (wasActive && player != null) {
            float yawDiff = Math.abs((rotations[0] - player.rotationYaw) % 360.0F);
            float pitchDiff = Math.abs(rotations[1] - player.rotationPitch);
            if (yawDiff < 1.0F && pitchDiff < 1.0F) {
                float previousYaw = lastRotations == null ? player.rotationYaw : lastRotations[0];
                float previousPitch = lastRotations == null ? player.rotationPitch : lastRotations[1];
                float[] fixed = applySensitivityPatch(player.rotationYaw, player.rotationPitch, previousYaw, previousPitch);
                float yaw = fixed[0] + MathHelper.wrapAngleTo180_float(player.rotationYaw - fixed[0]);
                player.rotationYaw = yaw;
                active = false;
            }
            lastRotations = new float[]{rotations[0], rotations[1]};
        } else if (player != null) {
            // Upstream's inactive MotionEvent branch restarts from the camera, never from a stale request.
            lastRotations = new float[]{player.rotationYaw, player.rotationPitch};
        }
        smoothed = false;
        raycast = null;
        if (player != null) {
            targetRotations = new float[]{player.rotationYaw, player.rotationPitch};
        }
    }

    /** Angles to publish as the silent server rotation, or null when nothing is requested. */
    public float[] serverRotation() {
        if (!published || rotations == null) {
            return null;
        }
        return new float[]{rotations[0], rotations[1]};
    }

    /** True while this tick's smoothed angles are the ones being published to MotionEvent. */
    public boolean publishing() {
        return published && rotations != null;
    }

    /** Mirrors {@code RotationManager.getRotation()}: current smoothed rotation, else the camera. */
    public float[] currentRotation() {
        if (active && rotations != null) {
            return new float[]{rotations[0], rotations[1]};
        }
        EntityPlayerSP player = mc.thePlayer;
        return player == null ? new float[]{0.0F, 0.0F} : new float[]{player.rotationYaw, player.rotationPitch};
    }

    /** RotationUtil.applySensitivityPatch(rotation) against the last reported rotation. */
    public float[] sensitivityPatch(float yaw, float pitch) {
        EntityPlayerSP player = mc.thePlayer;
        if (player == null) {
            return new float[]{yaw, pitch};
        }
        float previousYaw = RotationManager.lastYaw;
        float previousPitch = RotationManager.lastPitch;
        if (previousYaw == 0.0F && previousPitch == 0.0F && (player.rotationYaw != 0.0F || player.rotationPitch != 0.0F)) {
            previousYaw = player.rotationYaw;
            previousPitch = player.rotationPitch;
        }
        return applySensitivityPatch(yaw, pitch, previousYaw, previousPitch);
    }

    /** RotationUtil.applySensitivityPatch(rotation, previousRotation). */
    public static float[] applySensitivityPatch(float yaw, float pitch, float previousYaw, float previousPitch) {
        float mouseSensitivity = (float) (mc.gameSettings.mouseSensitivity * (1.0D + Math.random() / 10000000.0D) * 0.6F + 0.2F);
        double multiplier = mouseSensitivity * mouseSensitivity * mouseSensitivity * 8.0F * 0.15D;
        if (multiplier == 0.0D) {
            return new float[]{yaw, MathHelper.clamp_float(pitch, -90.0F, 90.0F)};
        }
        float fixedYaw = previousYaw + (float) (Math.round((yaw - previousYaw) / multiplier) * multiplier);
        float fixedPitch = previousPitch + (float) (Math.round((pitch - previousPitch) / multiplier) * multiplier);
        return new float[]{fixedYaw, MathHelper.clamp_float(fixedPitch, -90.0F, 90.0F)};
    }

    private void smooth() {
        EntityPlayerSP player = mc.thePlayer;
        if (player == null || rotations == null || lastRotations == null || targetRotations == null) {
            smoothed = true;
            return;
        }
        float targetYaw = targetRotations[0];
        float targetPitch = targetRotations[1];

        if (raycast != null && (Math.abs(targetYaw - rotations[0]) > 5.0F || Math.abs(targetPitch - rotations[1]) > 5.0F)) {
            float trueYaw = targetRotations[0];
            float truePitch = targetRotations[1];
            double speed = (Math.random() * Math.random() * Math.random()) * 20.0D;
            randomAngle += (float) ((20.0D + (float) (Math.random() - 0.5D) * (Math.random() * Math.random() * Math.random() * 360.0D))
                    * (player.ticksExisted / 10 % 2 == 0 ? -1 : 1));
            offsetX += (float) (-MathHelper.sin((float) Math.toRadians(randomAngle)) * speed);
            offsetY += (float) (MathHelper.cos((float) Math.toRadians(randomAngle)) * speed);
            targetYaw += offsetX;
            targetPitch += offsetY;

            if (!raycast.test(targetYaw, targetPitch)) {
                randomAngle = (float) Math.toDegrees(Math.atan2((double) trueYaw - targetYaw, (double) targetPitch - truePitch)) - 180.0F;
                targetYaw -= offsetX;
                targetPitch -= offsetY;
                offsetX += (float) (-MathHelper.sin((float) Math.toRadians(randomAngle)) * speed);
                offsetY += (float) (MathHelper.cos((float) Math.toRadians(randomAngle)) * speed);
                targetYaw += offsetX;
                targetPitch += offsetY;
            }
            if (!raycast.test(targetYaw, targetPitch)) {
                offsetX = 0.0F;
                offsetY = 0.0F;
                targetYaw = (float) (trueYaw + Math.random() * 2.0D);
                targetPitch = (float) (truePitch + Math.random() * 2.0D);
            }
        }

        rotations = smoothRotation(lastRotations, new float[]{targetYaw, targetPitch}, rotationSpeed + Math.random());
        smoothed = true;
    }

    /** RotationUtil.smooth(lastRotation, targetRotation, speed). */
    private static float[] smoothRotation(float[] lastRotation, float[] targetRotation, double speed) {
        float yaw = targetRotation[0];
        float pitch = targetRotation[1];
        if (speed != 0.0D) {
            float[] move = moveRotation(lastRotation, targetRotation, speed);
            yaw = lastRotation[0] + move[0];
            pitch = lastRotation[1] + move[1];
            int loops = (int) (Minecraft.getDebugFPS() / 20.0F + Math.random() * 10.0D);
            for (int i = 1; i <= loops; ++i) {
                if (Math.abs(move[0]) + Math.abs(move[1]) > 0.0001D) {
                    yaw += (float) ((Math.random() - 0.5D) / 1000.0D);
                    pitch -= (float) (Math.random() / 200.0D);
                }
                float previousYaw = RotationManager.lastYaw;
                float previousPitch = RotationManager.lastPitch;
                EntityPlayerSP player = mc.thePlayer;
                if (previousYaw == 0.0F && previousPitch == 0.0F && player != null && (player.rotationYaw != 0.0F || player.rotationPitch != 0.0F)) {
                    previousYaw = player.rotationYaw;
                    previousPitch = player.rotationPitch;
                }
                float[] fixed = applySensitivityPatch(yaw, pitch, previousYaw, previousPitch);
                yaw = fixed[0];
                pitch = Math.max(-90.0F, Math.min(90.0F, fixed[1]));
            }
        } else {
            yaw = targetRotation[0];
            pitch = targetRotation[1];
        }
        return new float[]{yaw, pitch};
    }

    /** RotationUtil.move(lastRotation, targetRotation, speed): per-tick angular step. */
    private static float[] moveRotation(float[] lastRotation, float[] targetRotation, double speed) {
        if (speed == 0.0D) {
            return new float[]{0.0F, 0.0F};
        }
        double deltaYaw = MathHelper.wrapAngleTo180_float(targetRotation[0] - lastRotation[0]);
        double deltaPitch = targetRotation[1] - lastRotation[1];
        double distance = Math.sqrt(deltaYaw * deltaYaw + deltaPitch * deltaPitch);
        if (distance == 0.0D) {
            return new float[]{0.0F, 0.0F};
        }
        double distributionYaw = Math.abs(deltaYaw / distance);
        double distributionPitch = Math.abs(deltaPitch / distance);
        double maxYaw = speed * distributionYaw;
        double maxPitch = speed * distributionPitch;
        float moveYaw = (float) Math.max(Math.min(deltaYaw, maxYaw), -maxYaw);
        float movePitch = (float) Math.max(Math.min(deltaPitch, maxPitch), -maxPitch);
        return new float[]{moveYaw, movePitch};
    }

    /** RotationManager.onPreUpdate's BACKWARDS_SPRINT branch. */
    private void backwardsSprint(EntityPlayerSP player) {
        float rotationYaw = player.rotationYaw;
        float moveForward = player.movementInput.moveForward;
        float moveStrafe = player.movementInput.moveStrafe;
        if (moveForward < 0.0F) {
            rotationYaw += 180.0F;
        }
        float forward = 1.0F;
        if (moveForward < 0.0F) {
            forward = -0.5F;
        } else if (moveForward > 0.0F) {
            forward = 0.5F;
        }
        if (moveStrafe > 0.0F) {
            rotationYaw -= 90.0F * forward;
        }
        if (moveStrafe < 0.0F) {
            rotationYaw += 90.0F * forward;
        }
        float direction = (float) Math.toDegrees(Math.toRadians(rotationYaw));
        if (Math.abs(rotations[0] % 360.0F - direction % 360.0F) > 45.0F) {
            KeyBinding.setKeyBindState(mc.gameSettings.keyBindSprint.getKeyCode(), false);
            player.setSprinting(false);
        }
    }
}
