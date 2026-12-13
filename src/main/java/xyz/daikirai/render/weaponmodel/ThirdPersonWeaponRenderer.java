package xyz.daikirai.render.weaponmodel;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

public final class ThirdPersonWeaponRenderer {
    private ThirdPersonWeaponRenderer() {}

    public static void drawPose(ModelPlayer model, PlayerMotionPose pose, float yaw, float pitch, float scale) {
        Quaternionf head = new Quaternionf(pose.head.rotation)
                .rotateYXZ((float) Math.toRadians(yaw), (float) Math.toRadians(pitch), 0F);
        drawPart(model.bipedHead, pose.head, head, scale);
        drawPart(model.bipedHeadwear, pose.head, head, scale);
        drawPart(model.bipedBody, pose.body, pose.body.rotation, scale);
        drawPart(model.bipedBodyWear, pose.body, pose.body.rotation, scale);
        if (pose.overrideArms) {
            drawLimb(model.bipedRightArm, pose.rightUpperArm, pose.rightForearm, true);
            drawLimb(model.bipedRightArmwear, pose.rightUpperArm, pose.rightForearm, true);
            drawLimb(model.bipedLeftArm, pose.leftUpperArm, pose.leftForearm, true);
            drawLimb(model.bipedLeftArmwear, pose.leftUpperArm, pose.leftForearm, true);
        } else {
            model.bipedRightArm.render(scale);
            model.bipedRightArmwear.render(scale);
            model.bipedLeftArm.render(scale);
            model.bipedLeftArmwear.render(scale);
        }
        drawLimb(model.bipedRightLeg, pose.rightThigh, pose.rightShin, false);
        drawLimb(model.bipedRightLegwear, pose.rightThigh, pose.rightShin, false);
        drawLimb(model.bipedLeftLeg, pose.leftThigh, pose.leftShin, false);
        drawLimb(model.bipedLeftLegwear, pose.leftThigh, pose.leftShin, false);
    }

    private static void drawPart(ModelRenderer part, PlayerMotionPose.PartTransform pose, Quaternionf rotation, float scale) {
        if (!part.showModel || part.isHidden) return;
        float px = part.rotationPointX;
        float py = part.rotationPointY;
        float pz = part.rotationPointZ;
        float ax = part.rotateAngleX;
        float ay = part.rotateAngleY;
        float az = part.rotateAngleZ;
        GlStateManager.pushMatrix();
        try {
            part.setRotationPoint(0F, 0F, 0F);
            part.rotateAngleX = part.rotateAngleY = part.rotateAngleZ = 0F;
            GlStateManager.translate(pose.originPx.x * scale, pose.originPx.y * scale, pose.originPx.z * scale);
            WeaponMeshRenderer.multiply(new Matrix4f().rotation(rotation));
            part.render(scale);
        } finally {
            part.setRotationPoint(px, py, pz);
            part.rotateAngleX = ax;
            part.rotateAngleY = ay;
            part.rotateAngleZ = az;
            GlStateManager.popMatrix();
        }
    }

    private static void drawLimb(ModelRenderer part, Matrix4f upper, Matrix4f lower, boolean arm) {
        if (!part.showModel || part.isHidden) return;
        PlayerLimbSlicer.SegmentedLimb limb = PlayerLimbSlicer.getSegmented(part, arm);
        if (limb == null) return;
        drawHalf(limb, upper, false);
        drawHalf(limb, lower, true);
    }

    private static void drawHalf(PlayerLimbSlicer.SegmentedLimb limb, Matrix4f matrix, boolean lower) {
        GlStateManager.pushMatrix();
        try {
            WeaponMeshRenderer.multiply(matrix);
            limb.draw(lower);
        } finally {
            GlStateManager.popMatrix();
        }
    }

    public static void drawWeapon(ModelBiped model, PlayerMotionPose pose, BlockDeltaAssetManager.LoadedWeapon weapon,
                                  String clip, double time, float scale, boolean metallic, float glint, float light,
                                  boolean sneaking) {
        if (pose != null && pose.overrideArms && pose.hasCustomWeapon) {
            WeaponMeshRenderer.multiply(pose.weaponAttachMatrix);
        } else {
            if (sneaking) GlStateManager.translate(0F, .203125F, 0F);
            model.postRenderArm(.0625F);
            GlStateManager.translate(0F, .625F, 0F);
            GlStateManager.rotate(-90F, 1F, 0F, 0F);
            GlStateManager.rotate(180F, 0F, 1F, 0F);
        }
        drawMesh(weapon, clip, time, scale, metallic, glint, light);
    }

    public static void drawMesh(BlockDeltaAssetManager.LoadedWeapon weapon, String clip, double time,
                                float scale, boolean metallic, float glint, float light) {
        GlStateManager.scale(scale, scale, scale);
        WeaponAnimationSet.BoneTrackSet tracks = weapon.thirdPersonAnims;
        WeaponAnimationSet.BoneClip active = tracks == null ? null : tracks.getClip(clip);
        if (active == null && tracks != null) active = tracks.getClip("idle");
        if (active != null && tracks.boneCount == weapon.worldModel.bones.length) {
            tracks.sample(active, time, active.name.endsWith("idle"), weapon.tpBoneTrsScratch);
            weapon.worldModel.skin(weapon.tpBoneTrsScratch);
        } else {
            weapon.worldModel.skin(null);
        }
        WeaponMeshRenderer.draw(weapon.worldModel, weapon, clip, metallic, glint, light);
    }
}
