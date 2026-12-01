package xyz.daikirai.via.modern;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.block.model.ItemTransformVec3f;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;

/**
 * Adapted from the user-provided local Unfair ModernShieldRenderer and ModelShield.
 * Applies the hand-specific transforms that the 1.8 item model format cannot
 * represent. GUI, ground and fixed transforms remain owned by the model JSON.
 */
public final class ViaModernShieldRenderer {
    private static final float MODEL_UNIT = 0.0625F;
    private static final ResourceLocation TEXTURE = new ResourceLocation("boop", "textures/entity/shield_base_nopattern.png");
    private static ModelShield model;

    private ViaModernShieldRenderer() {
    }

    public static void renderFirstPerson(EntityPlayer player, ItemStack shield, boolean leftHand,
                                         boolean blocking, float equipProgress, float swingProgress) {
        int side = leftHand ? -1 : 1;

        if (!blocking) {
            float swingRoot = MathHelper.sqrt_float(swingProgress);
            float x = -0.4F * MathHelper.sin(swingRoot * (float) Math.PI);
            float y = 0.2F * MathHelper.sin(swingRoot * ((float) Math.PI * 2.0F));
            float z = -0.2F * MathHelper.sin(swingProgress * (float) Math.PI);
            GlStateManager.translate(side * x, y, z);
        }

        GlStateManager.translate(side * 0.56F, -0.52F - equipProgress * 0.6F, -0.72F);

        if (!blocking) {
            float swingSquared = MathHelper.sin(swingProgress * swingProgress * (float) Math.PI);
            float swingRoot = MathHelper.sin(MathHelper.sqrt_float(swingProgress) * (float) Math.PI);
            GlStateManager.rotate(side * (45.0F - swingSquared * 20.0F), 0.0F, 1.0F, 0.0F);
            GlStateManager.rotate(side * swingRoot * -20.0F, 0.0F, 0.0F, 1.0F);
            GlStateManager.rotate(swingRoot * -80.0F, 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate(side * -45.0F, 0.0F, 1.0F, 0.0F);
        }

        if (blocking) {
            // Match the 26.3 shield_blocking.json transforms. The left-hand
            // shield mirrors only the X translation; it keeps the same rotation.
            applyTransform(0.0F, 180.0F, -5.0F, firstPersonTranslationX(leftHand, true), 5.0F, -11.0F, 1.25F);
        } else {
            // Match the 26.3 shield.json transforms for both hands.
            applyTransform(0.0F, 180.0F, 5.0F, firstPersonTranslationX(leftHand, false),
                    leftHand ? 0.0F : 2.0F, -10.0F, 1.25F);
        }

        renderModel(player, shield);
    }

    public static void renderThirdPerson(EntityLivingBase entity, ItemStack shield, boolean leftHand) {
        boolean blocking = isActivelyBlocking(entity, shield);

        if (blocking) {
            if (leftHand) {
                applyTransform(45.0F, -155.0F, 0.0F, -11.51F, 7.0F, 2.5F, 1.0F);
            } else {
                applyTransform(45.0F, 155.0F, 0.0F, -3.49F, 11.0F, -2.0F, 1.0F);
            }
        } else if (leftHand) {
            applyTransform(0.0F, -90.0F, 0.0F, -10.0F, 6.0F, 12.0F, 1.0F);
        } else {
            applyTransform(0.0F, 90.0F, 0.0F, 10.0F, 6.0F, -4.0F, 1.0F);
        }

        renderModel(entity, shield);
    }

    public static boolean isActivelyBlocking(EntityLivingBase entity, ItemStack shield) {
        if (!(entity instanceof EntityPlayer)) {
            return false;
        }

        EntityPlayer player = (EntityPlayer) entity;
        ItemStack active = ViaOffhandState.using(player) ? ViaOffhandState.useStack(player) : player.getItemInUse();
        return (ViaOffhandState.using(player) ? ViaOffhandState.useTicks(player) : player.getItemInUseCount()) > 0
                && active != null
                && ViaModernItemUsePhysics.isShield(active)
                && (active == shield || ItemStack.areItemStacksEqual(active, shield));
    }

    private static void applyTransform(float rotationX, float rotationY, float rotationZ,
                                       float translationX, float translationY, float translationZ,
                                       float scale) {
        GlStateManager.translate(translationX * MODEL_UNIT, translationY * MODEL_UNIT, translationZ * MODEL_UNIT);
        // 1.21.11 Transformation uses Quaternionf.rotationXYZ.
        GlStateManager.rotate(rotationX, 1.0F, 0.0F, 0.0F);
        GlStateManager.rotate(rotationY, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(rotationZ, 0.0F, 0.0F, 1.0F);
        GlStateManager.scale(scale, scale, scale);
    }

    static float firstPersonTranslationX(boolean leftHand, boolean blocking) {
        return blocking ? (leftHand ? 5.0F : -15.0F) : (leftHand ? 10.0F : -10.0F);
    }

    private static void renderModel(EntityLivingBase entity, ItemStack shield) {
        // Use the modern special-model coordinate path. The legacy generic
        // item wrapper has an extra half-scale and 180 degree Y rotation.
        renderDirectModel();
    }

    /** The Unfair special-model path, before the legacy builtin-item half-scale wrapper. */
    public static void renderDirectModel() {
        if (model == null) model = new ModelShield();
        boolean culling = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(-0.5F, -0.5F, -0.5F);
            Minecraft.getMinecraft().getTextureManager().bindTexture(TEXTURE);
            GlStateManager.disableCull();
            GlStateManager.scale(1F, -1F, -1F);
            GlStateManager.color(1F, 1F, 1F, 1F);
            model.plate.render(MODEL_UNIT);
            model.handle.render(MODEL_UNIT);
        } finally {
            GlStateManager.popMatrix();
            if (culling) GlStateManager.enableCull();
            else GlStateManager.disableCull();
            Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
        }
    }

    public static void renderGui(int x, int y, float z, ItemTransformVec3f transform) {
        GlStateManager.pushMatrix();
        try {
            GlStateManager.enableRescaleNormal();
            GlStateManager.enableAlpha();
            GlStateManager.alphaFunc(516, .1F);
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(770, 771);
            GlStateManager.disableLighting();
            GlStateManager.translate(x + 8F, y + 8F, 100F + z);
            GlStateManager.scale(16F, -16F, 16F);
            GlStateManager.translate(transform.translation.x, transform.translation.y, transform.translation.z);
            GlStateManager.rotate(transform.rotation.x, 1F, 0F, 0F);
            GlStateManager.rotate(transform.rotation.y, 0F, 1F, 0F);
            GlStateManager.rotate(transform.rotation.z, 0F, 0F, 1F);
            GlStateManager.scale(transform.scale.x, transform.scale.y, transform.scale.z);
            renderDirectModel();
        } finally {
            GlStateManager.disableAlpha();
            GlStateManager.disableRescaleNormal();
            GlStateManager.disableLighting();
            GlStateManager.popMatrix();
        }
    }

    /** Same arm anchor as Unfair, applied before its left/right shield transform. */
    public static void handAnchor(boolean leftHand) {
        GlStateManager.rotate(-90F, 1F, 0F, 0F);
        GlStateManager.rotate(180F, 0F, 1F, 0F);
        GlStateManager.translate(leftHand ? -.0625F : .0625F, .125F, -.625F);
    }

    private static final class ModelShield extends ModelBase {
        final ModelRenderer plate, handle;
        ModelShield() {
            textureWidth = textureHeight = 64;
            plate = new ModelRenderer(this, 0, 0);
            plate.setTextureSize(64, 64);
            plate.addBox(-6F, -11F, -2F, 12, 22, 1);
            handle = new ModelRenderer(this, 26, 0);
            handle.setTextureSize(64, 64);
            handle.addBox(-1F, -3F, -1F, 2, 6, 6);
        }
    }
}
