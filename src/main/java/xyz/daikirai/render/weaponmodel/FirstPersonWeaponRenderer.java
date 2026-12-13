package xyz.daikirai.render.weaponmodel;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.entity.player.EnumPlayerModelParts;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

/** Draws animated hands, weapon and camera-space props at their RBH2 transforms. */
public final class FirstPersonWeaponRenderer {
    private FirstPersonWeaponRenderer() {}

    public static void render(AbstractClientPlayer player, BlockDeltaAssetManager.LoadedWeapon weapon,
                              WeaponAnimationSet.HandPose pose, String clip, double time, boolean metallic,
                              float glint, float weaponScale, float handScale, boolean renderLeftArm,
                              float light, boolean ysmHands, float partialTicks) {
        GlStateManager.pushMatrix();
        try {
            GlStateManager.scale(-1F, 1F, -1F);
            GlStateManager.pushMatrix();
            try {
                WeaponMeshRenderer.multiply(pose.knife);
                GlStateManager.scale(weaponScale, weaponScale, weaponScale);
                WeaponMeshRenderer.draw(weapon.firstPersonModel, weapon, clip, metallic, glint, light);
            } finally {
                GlStateManager.popMatrix();
            }
            for (BlockDeltaAssetManager.LoadedProp prop : weapon.props) {
                WeaponAnimationSet.PropClipWindow window = prop.clipWindows.get(clip);
                if (window == null || time < window.start || time > window.end) continue;
                WeaponAnimationSet.BoneClip propClip = prop.anims != null && prop.anims.boneCount == prop.model.bones.length
                        ? prop.anims.getClip(clip) : null;
                if (propClip != null) prop.anims.sample(propClip, time, false, prop.boneTrsScratch);
                prop.model.skin(propClip == null ? null : prop.boneTrsScratch);
                GlStateManager.pushMatrix();
                try {
                    GlStateManager.scale(weaponScale, weaponScale, weaponScale);
                    WeaponMeshRenderer.draw(prop.model, weapon, clip, metallic, 0F, light);
                } finally {
                    GlStateManager.popMatrix();
                }
            }
            if (!player.isInvisible()) {
                Render<?> renderer = Minecraft.getMinecraft().getRenderManager().getEntityRenderObject(player);
                ModelPlayer model = renderer instanceof RenderPlayer ? ((RenderPlayer) renderer).getMainModel() : null;
                GL11.glPushAttrib(GL11.GL_ENABLE_BIT);
                GL11.glDisable(GL11.GL_CULL_FACE);
                try {
                    YsmHandRenderer.Frame ysm = ysmHands ? YsmHandRenderer.prepare(player, partialTicks) : null;
                    renderArm(model, player, true, pose.rightWrist, pose.rightForearm, handScale, ysm, pose.knife, weaponScale);
                    if (renderLeftArm) {
                        renderArm(model, player, false, pose.leftWrist, pose.leftForearm, handScale, ysm, pose.knife, weaponScale);
                    }
                } finally {
                    GL11.glPopAttrib();
                }
            }
        } finally {
            GlStateManager.popMatrix();
        }
    }

    private static void renderArm(ModelPlayer model, AbstractClientPlayer player, boolean right,
                                  Matrix4f wrist, Matrix4f forearm, float scale, YsmHandRenderer.Frame ysm,
                                  Matrix4f knife, float weaponScale) {
        Matrix4f armPose = buildFirstPersonArmMatrix(wrist, forearm, right, scale);
        if (ysm != null) {
            Vector3f grip = weaponGrip(wrist, knife, weaponScale);
            if (ysm.draw(right, new Matrix4f(armPose).setTranslation(grip))) return;
        }
        if (model == null) return;
        GlStateManager.pushMatrix();
        try {
            WeaponMeshRenderer.multiply(armPose);
            PlayerLimbSlicer.SegmentedLimb arm = PlayerLimbSlicer.getSegmented(
                    right ? model.bipedRightArm : model.bipedLeftArm, true);
            if (arm == null) return;
            PlayerLimbSlicer.SegmentedLimb sleeve = player.isWearing(
                    right ? EnumPlayerModelParts.RIGHT_SLEEVE : EnumPlayerModelParts.LEFT_SLEEVE)
                    ? PlayerLimbSlicer.getSegmented(right ? model.bipedRightArmwear : model.bipedLeftArmwear, true) : null;
            Minecraft.getMinecraft().getTextureManager().bindTexture(player.getLocationSkin());
            GlStateManager.color(1F, 1F, 1F, 1F);
            arm.draw(false);
            if (sleeve != null) sleeve.draw(false);
            GlStateManager.translate(0F, .375F, 0F);
            arm.draw(true);
            if (sleeve != null) sleeve.draw(true);
        } finally {
            GlStateManager.popMatrix();
        }
    }

    private static Vector3f weaponGrip(Matrix4f wrist, Matrix4f knife, float weaponScale) {
        Vector3f wristPosition = wrist.getTranslation(new Vector3f());
        Vector3f local = new Matrix4f(knife).invert().transformPosition(new Vector3f(wristPosition));
        float distance = local.length();
        // The YSM locator is the palm's grip. Block Delta animates the wrist just outside it.
        // Bring nearby palms onto the handle axis and preserve authored throws and hand transfers.
        if (!Float.isFinite(distance) || distance >= .20F) return wristPosition;
        float attach = Math.min(1F, (.20F - distance) / .085F);
        attach *= attach * (3F - 2F * attach);
        Vector3f contact = knife.transformPosition(new Vector3f(0F, local.y * weaponScale, 0F));
        return wristPosition.lerp(contact, attach);
    }

    /**
     * Aligns the sliced vanilla arm (+Y from elbow/shoulder 0.0 down to wrist 0.75) so its wrist
     * sits cleanly at {@code wristMat}'s position and points from {@code forearmMat} to {@code wristMat}.
     */
    private static Matrix4f buildFirstPersonArmMatrix(Matrix4f wristMat, Matrix4f forearmMat, boolean isRight, float scale) {
        Vector3f wristPos = wristMat.getTranslation(new Vector3f());
        Vector3f forearmPos = forearmMat.getTranslation(new Vector3f());

        Vector3f armDir = new Vector3f(wristPos).sub(forearmPos);
        float rawLen = armDir.length();
        if (rawLen < 1.0E-4F) {
            armDir.set(0.0F, 0.0F, 1.0F);
            rawLen = 0.25F;
        } else {
            armDir.mul(1.0F / rawLen);
        }

        // Extract twist hint from wrist matrix's local X axis
        Vector3f sideHint = new Vector3f(wristMat.m00(), wristMat.m01(), wristMat.m02());
        if (!isRight) {
            sideHint.negate();
        }
        float dot = sideHint.dot(armDir);
        sideHint.fma(-dot, armDir);
        if (sideHint.lengthSquared() < 1.0E-4F) {
            if (Math.abs(armDir.x) < .9F) sideHint.set(1F, 0F, 0F).fma(-armDir.x, armDir);
            else sideHint.set(0F, 0F, 1F).fma(-armDir.z, armDir);
        }
        sideHint.normalize();

        Vector3f zAxis = new Vector3f(sideHint).cross(armDir).normalize();
        Matrix4f rotMat = new Matrix4f(
                sideHint.x, sideHint.y, sideHint.z, 0.0F,
                armDir.x, armDir.y, armDir.z, 0.0F,
                zAxis.x, zAxis.y, zAxis.z, 0.0F,
                0.0F, 0.0F, 0.0F, 1.0F);
        Quaternionf rot = rotMat.getNormalizedRotation(new Quaternionf());

        float thickness = 0.72F * scale;
        float lengthScale = Math.max(0.55F, Math.min(1.25F, (rawLen / 0.55F))) * scale;
        float totalArmLen = 0.75F * lengthScale;
        // Place the wrist tip (local Y = 0.75 * lengthScale) slightly ahead of wristPos onto the palm/grip
        Vector3f startPos = new Vector3f(wristPos).fma(-(totalArmLen - 0.055F * scale), armDir);

        return new Matrix4f().translationRotateScale(
                startPos.x, startPos.y, startPos.z,
                rot.x, rot.y, rot.z, rot.w,
                thickness, lengthScale, thickness);
    }
}
