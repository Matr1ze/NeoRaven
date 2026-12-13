package xyz.daikirai.gui.onyx.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import xyz.daikirai.module.ClickGuiModule;

/** Applies the shared camera-follow and visor perspective to client HUD passes. */
public final class HudViewMotion {
    private static final Minecraft mc = Minecraft.getMinecraft();
    private static float offsetX;
    private static float offsetY;
    private static float cameraTiltX;
    private static float cameraTiltY;
    private static float previousYaw;
    private static float previousPitch;
    private static boolean hasPreviousView;
    private static long previousUpdate;
    private static int renderDepth;
    private static boolean elementOriented;

    private HudViewMotion() {
    }

    public static void render(Runnable hud) {
        if (mc.thePlayer == null || ClickGuiModule.hudViewMotion == null
                || ClickGuiModule.threeDimensionalHud == null || ClickGuiModule.hudMotionAmount == null
                || ClickGuiModule.threeDimensionalHudTilt == null) {
            hud.run();
            return;
        }

        updateMotion();
        boolean motion = ClickGuiModule.hudViewMotion.isToggled();
        boolean threeDimensional = ClickGuiModule.threeDimensionalHud.isToggled();
        if (!motion && !threeDimensional) {
            hud.run();
            return;
        }

        // HUD renderers often call setupOverlayRendering themselves. Start from the same
        // orthographic projection and reapply the effect after every such reset.
        mc.entityRenderer.setupOverlayRendering();
        GlStateManager.pushMatrix();
        if (threeDimensional) {
            GlStateManager.matrixMode(org.lwjgl.opengl.GL11.GL_PROJECTION);
            GlStateManager.pushMatrix();
            GlStateManager.matrixMode(org.lwjgl.opengl.GL11.GL_MODELVIEW);
        }
        renderDepth++;
        afterOverlaySetup();
        try {
            hud.run();
        } finally {
            renderDepth--;
            if (threeDimensional) {
                GlStateManager.matrixMode(org.lwjgl.opengl.GL11.GL_PROJECTION);
                GlStateManager.popMatrix();
                GlStateManager.matrixMode(org.lwjgl.opengl.GL11.GL_MODELVIEW);
            }
            GlStateManager.popMatrix();
        }
    }

    /** Called at the tail of EntityRenderer.setupOverlayRendering while a HUD pass is active. */
    public static void afterOverlaySetup() {
        if (renderDepth <= 0) return;
        if (ClickGuiModule.threeDimensionalHud.isToggled()) setupPerspectiveProjection();
        GlStateManager.matrixMode(org.lwjgl.opengl.GL11.GL_MODELVIEW);
        applyTransform();
    }

    /** Starts orientation tracking for one of the UI-backed HUD components. */
    public static void beginElement() {
        elementOriented = false;
    }

    /** Turns the component's plane toward the screen center based on its horizontal anchor. */
    public static void orientElement(float x) {
        if (renderDepth <= 0 || elementOriented || !ClickGuiModule.threeDimensionalHud.isToggled()) return;
        elementOriented = true;

        ScaledResolution resolution = new ScaledResolution(mc);
        float centerX = resolution.getScaledWidth() * 0.5f;
        float halfWidth = Math.max(1.0f, centerX);
        float side = clamp((x - centerX) / halfWidth, -1.0f, 1.0f);
        float tilt = (float) ClickGuiModule.threeDimensionalHudTilt.getInput();
        float inwardYaw = -side * tilt;

        GlStateManager.translate(x, 0.0f, 0.0f);
        GlStateManager.rotate(inwardYaw, 0.0f, 1.0f, 0.0f);
        GlStateManager.translate(-x, 0.0f, 0.0f);
    }

    private static void setupPerspectiveProjection() {
        ScaledResolution resolution = new ScaledResolution(mc);
        double near = 1.0;
        double distance = 2000.0;
        double scale = near / distance;
        double width = resolution.getScaledWidth();
        double height = resolution.getScaledHeight();
        GlStateManager.matrixMode(org.lwjgl.opengl.GL11.GL_PROJECTION);
        GlStateManager.loadIdentity();
        org.lwjgl.opengl.GL11.glFrustum(0.0, width * scale, height * scale, 0.0, near, 4000.0);
        GlStateManager.matrixMode(org.lwjgl.opengl.GL11.GL_MODELVIEW);
    }

    private static void applyTransform() {
        boolean motion = ClickGuiModule.hudViewMotion.isToggled();
        boolean threeDimensional = ClickGuiModule.threeDimensionalHud.isToggled();
        ScaledResolution resolution = new ScaledResolution(mc);
        float centerX = resolution.getScaledWidth() * 0.5f;
        float centerY = resolution.getScaledHeight() * 0.5f;
        GlStateManager.translate(centerX + (motion ? offsetX : 0.0f),
                centerY + (motion ? offsetY : 0.0f), 0.0f);
        if (threeDimensional) {
            float tilt = (float) ClickGuiModule.threeDimensionalHudTilt.getInput();
            GlStateManager.rotate(clamp(tilt + cameraTiltX, -20.0f, 20.0f), 1.0f, 0.0f, 0.0f);
            GlStateManager.rotate(clamp(cameraTiltY, -8.0f, 8.0f), 0.0f, 1.0f, 0.0f);
            GlStateManager.scale(0.96f, 0.96f, 1.0f);
        }
        GlStateManager.translate(-centerX, -centerY, 0.0f);
    }

    private static void updateMotion() {
        long now = System.currentTimeMillis();
        float yaw = mc.getRenderManager().playerViewY;
        float pitch = mc.getRenderManager().playerViewX;
        if (hasPreviousView) {
            float yawDelta = wrapDegrees(yaw - previousYaw);
            float pitchDelta = pitch - previousPitch;
            float strength = (float) ClickGuiModule.hudMotionAmount.getInput();
            offsetX = clamp(offsetX - yawDelta * strength, -22.0f, 22.0f);
            offsetY = clamp(offsetY + pitchDelta * strength, -16.0f, 16.0f);
            cameraTiltX = clamp(cameraTiltX + pitchDelta * 0.35f, -8.0f, 8.0f);
            cameraTiltY = clamp(cameraTiltY - yawDelta * 0.35f, -8.0f, 8.0f);
            long elapsed = Math.max(0L, Math.min(100L, now - previousUpdate));
            float decay = (float) Math.exp(-elapsed / 230.0);
            offsetX *= decay;
            offsetY *= decay;
            cameraTiltX *= decay;
            cameraTiltY *= decay;
        }
        previousYaw = yaw;
        previousPitch = pitch;
        previousUpdate = now;
        hasPreviousView = true;
    }

    private static float wrapDegrees(float angle) {
        while (angle >= 180.0f) angle -= 360.0f;
        while (angle < -180.0f) angle += 360.0f;
        return angle;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
