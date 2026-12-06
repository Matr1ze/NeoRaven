package xyz.daikirai.render.weaponmodel;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Loader;
import org.apache.logging.log4j.LogManager;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

/** Evaluates the selected YSM model once and draws it relative to its animated grip locators. */
final class YsmHandRenderer {
    private static final String ROOT = "com.elfmcys.yesstevemodel.";
    private static boolean initialized;
    private static Bridge bridge;

    private YsmHandRenderer() {}

    static Frame prepare(AbstractClientPlayer player, float partialTicks) {
        if (!initialized) {
            initialized = true;
            if (Loader.isModLoaded("yes_steve_model")) {
                try {
                    bridge = new Bridge();
                } catch (ReflectiveOperationException | LinkageError error) {
                    fail(error);
                }
            }
        }
        if (bridge == null) return null;
        try {
            return bridge.prepare(player, partialTicks);
        } catch (ReflectiveOperationException | LinkageError error) {
            fail(error);
            return null;
        }
    }

    private static void fail(Throwable error) {
        LogManager.getLogger("WeaponModel").warn("YSM hand retargeting unavailable", error);
        bridge = null;
    }

    static final class Frame {
        private final Object model;
        private final Object geometry;
        private final ResourceLocation texture;
        private final Matrix4f right;
        private final Matrix4f left;

        private Frame(Object model, Object geometry, ResourceLocation texture, Matrix4f right, Matrix4f left) {
            this.model = model;
            this.geometry = geometry;
            this.texture = texture;
            this.right = right;
            this.left = left;
        }

        boolean draw(boolean rightHand, Matrix4f target) {
            Matrix4f inverseGrip = rightHand ? right : left;
            if (inverseGrip == null || bridge == null) return false;
            boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
            boolean rescale = GL11.glIsEnabled(GL12.GL_RESCALE_NORMAL);
            int sourceRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
            int destRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
            int sourceAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
            int destAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
            GlStateManager.pushMatrix();
            try {
                WeaponMeshRenderer.multiply(target.mul(inverseGrip, new Matrix4f()));
                Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
                GlStateManager.enableRescaleNormal();
                GlStateManager.enableBlend();
                GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
                bridge.draw.invoke(bridge.geoRenderer, model, geometry, rightHand ? 2 : 1, 1F, 1F, 1F, 1F);
                return true;
            } catch (ReflectiveOperationException | LinkageError error) {
                fail(error);
                return false;
            } finally {
                GlStateManager.popMatrix();
                GlStateManager.tryBlendFuncSeparate(sourceRgb, destRgb, sourceAlpha, destAlpha);
                if (blend) GlStateManager.enableBlend();
                else GlStateManager.disableBlend();
                if (rescale) GlStateManager.enableRescaleNormal();
                else GlStateManager.disableRescaleNormal();
            }
        }
    }

    private static final class Bridge {
        private final Object renderer;
        private final Object geoRenderer;
        private final Method available, disableModel, disableHands;
        private final Method getData, hasModel, modelId, textureName, variables;
        private final Method getPack, getArms, getTexture, getEntity, applyVariables, animate, currentModel, reset;
        private final Method updatePivots, transforms, rightBones, leftBones, pivotX, pivotY, pivotZ;
        private final Method draw;
        private final Field boneIndex, customRight, customLeft;

        private Bridge() throws ReflectiveOperationException {
            Class<?> hand = type("client.render.FirstPersonHandRenderer");
            Class<?> data = type("capability.PlayerData");
            Class<?> pack = type("resource.YsmPack");
            Class<?> geometry = type("geckolib3.geo.render.built.GeoModel");
            Class<?> entity = type("client.entity.PlayerGeoEntity");
            Class<?> animated = type("geckolib3.geo.animated.AnimatedGeoModel");
            Class<?> bone = type("geckolib3.core.processor.IBone");
            Class<?> config = type("config.GeneralConfig");

            renderer = hand.getField("INSTANCE").get(null);
            geoRenderer = field(hand, "renderer").get(renderer);
            available = type("YesSteveModel").getMethod("isAvailable");
            disableModel = config.getMethod("isDisableSelfModel");
            disableHands = config.getMethod("isDisableSelfHands");
            getData = data.getMethod("get", EntityPlayer.class);
            hasModel = data.getMethod("hasModel");
            modelId = data.getMethod("getModelId");
            textureName = data.getMethod("getTextureName");
            variables = data.getMethod("getModelVariables", String.class);
            getPack = type("resource.YSMResourceManager").getMethod("getPack", String.class);
            getArms = pack.getMethod("getArmGeoModel");
            getTexture = pack.getMethod("getTexture", String.class);
            getEntity = hand.getDeclaredMethod("getOrCreate", AbstractClientPlayer.class, pack, geometry);
            getEntity.setAccessible(true);
            applyVariables = entity.getMethod("applyPersistentVariables", Map.class);
            animate = entity.getMethod("processAnimationImpl", float.class, boolean.class);
            currentModel = entity.getMethod("getCurrentModel");
            reset = entity.getMethod("resetAnimationState");
            updatePivots = animated.getMethod("updateAbsolutePivots");
            transforms = animated.getMethod("getAbsoluteTransforms");
            rightBones = animated.getMethod("rightHandBones");
            leftBones = animated.getMethod("leftHandBones");
            pivotX = bone.getMethod("getPivotX");
            pivotY = bone.getMethod("getPivotY");
            pivotZ = bone.getMethod("getPivotZ");
            boneIndex = field(type("geckolib3.geo.animated.AnimatedGeoBone"), "boneIndex");
            customRight = geometry.getField("hasCustomRightHand");
            customLeft = geometry.getField("hasCustomLeftHand");
            draw = geoRenderer.getClass().getMethod("render", animated, geometry, int.class,
                    float.class, float.class, float.class, float.class);
        }

        private Frame prepare(AbstractClientPlayer player, float partialTicks) throws ReflectiveOperationException {
            if (!(Boolean) available.invoke(null) || (Boolean) disableModel.invoke(null)
                    || (Boolean) disableHands.invoke(null)) return null;
            Object data = getData.invoke(null, player);
            if (data == null || !(Boolean) hasModel.invoke(data)) return null;
            String id = (String) modelId.invoke(data);
            Object pack = getPack.invoke(null, id);
            if (pack == null) return null;
            Object geometry = getArms.invoke(pack);
            if (geometry == null) return null;

            Object entity = getEntity.invoke(renderer, player, pack, geometry);
            applyVariables.invoke(entity, variables.invoke(data, id));
            animate.invoke(entity, partialTicks, true);
            Object model = currentModel.invoke(entity);
            if (model == null) return null;

            updatePivots.invoke(model);
            Matrix4f[] absolute = (Matrix4f[]) transforms.invoke(model);
            Matrix4f right = customRight.getBoolean(geometry) ? inverseGrip(rightBones, model, absolute) : null;
            Matrix4f left = customLeft.getBoolean(geometry) ? inverseGrip(leftBones, model, absolute) : null;
            reset.invoke(entity);
            if (right == null && left == null) return null;
            ResourceLocation texture = (ResourceLocation) getTexture.invoke(pack, textureName.invoke(data));
            return new Frame(model, geometry, texture, right, left);
        }

        private Matrix4f inverseGrip(Method bones, Object model, Matrix4f[] transforms) throws ReflectiveOperationException {
            List<?> chain = (List<?>) bones.invoke(model);
            if (chain.isEmpty()) return null;
            Object locator = chain.get(chain.size() - 1);
            Matrix4f local = boneTransform(locator, transforms);
            Vector3f grip = local.getTranslation(new Vector3f());
            Vector3f along = new Vector3f(0F, -1F, 0F);
            if (chain.size() > 1) {
                Object forearm = chain.get(chain.size() - 2);
                along.set(grip).sub(boneTransform(forearm, transforms).getTranslation(new Vector3f()));
                if (along.lengthSquared() < 1E-6F) along.set(0F, -1F, 0F);
            }
            return gripFrame(grip, along.normalize(), new Vector3f(-local.m00(), -local.m01(), -local.m02())).invert();
        }

        private Matrix4f boneTransform(Object bone, Matrix4f[] transforms) throws ReflectiveOperationException {
            // YSM's absolute matrices transform geometry around the pivot, so add the pivot
            // back to obtain the same origin its item locator uses.
            return new Matrix4f(transforms[boneIndex.getInt(bone)]).translate(
                    (float) pivotX.invoke(bone) / 16F, (float) pivotY.invoke(bone) / 16F,
                    (float) pivotZ.invoke(bone) / 16F);
        }

        private static Class<?> type(String name) throws ClassNotFoundException {
            return Class.forName(ROOT + name);
        }

        private static Field field(Class<?> type, String name) throws NoSuchFieldException {
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        }
    }

    private static Matrix4f gripFrame(Vector3f grip, Vector3f along, Vector3f side) {
        side.fma(-along.dot(side), along);
        if (side.lengthSquared() < 1E-6F) {
            side.set(Math.abs(along.x) < .9F ? 1F : 0F, 0F, Math.abs(along.x) < .9F ? 0F : 1F);
            side.fma(-along.dot(side), along);
        }
        side.normalize();
        Vector3f forward = new Vector3f(side).cross(along);
        return new Matrix4f(side.x, side.y, side.z, 0F, along.x, along.y, along.z, 0F,
                forward.x, forward.y, forward.z, 0F, grip.x, grip.y, grip.z, 1F);
    }
}

