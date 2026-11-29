package xyz.daikirai.gui.onyx.menu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import xyz.daikirai.gui.onyx.LoadingOverlay;
import xyz.daikirai.gui.onyx.render.UI;

import java.nio.IntBuffer;

/** A live connecting screen or a copy of the last frame shown before returning. */
final class ServerCardFrame {
    private static final int FRAMEBUFFER_BINDING = 0x8CA6;
    private static final IntBuffer VIEWPORT = BufferUtils.createIntBuffer(16);

    private Framebuffer loading;
    private int snapshot;
    private int sourceWidth;
    private int sourceHeight;

    void renderConnection(Minecraft mc, int width, int height, String title, String address) {
        if (!OpenGlHelper.isFramebufferEnabled()) {
            return;
        }
        int previous = GL11.glGetInteger(FRAMEBUFFER_BINDING);
        VIEWPORT.clear();
        GL11.glGetInteger(GL11.GL_VIEWPORT, VIEWPORT);
        try {
            if (loading == null) {
                loading = new Framebuffer(mc.displayWidth, mc.displayHeight, false);
            } else if (loading.framebufferWidth != mc.displayWidth || loading.framebufferHeight != mc.displayHeight) {
                loading.createBindFramebuffer(mc.displayWidth, mc.displayHeight);
            }
            loading.bindFramebuffer(true);
            sourceWidth = width;
            sourceHeight = height;
            LoadingOverlay.renderConnecting(width, height, title, address, -1, -1);
        } finally {
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, previous);
            GlStateManager.viewport(VIEWPORT.get(0), VIEWPORT.get(1), VIEWPORT.get(2), VIEWPORT.get(3));
        }
    }

    void capturePrevious(Minecraft mc) {
        if (!mc.isCallingFromMinecraftThread() || mc.displayWidth <= 0 || mc.displayHeight <= 0) {
            return;
        }
        ScaledResolution resolution = new ScaledResolution(mc);
        sourceWidth = resolution.getScaledWidth();
        sourceHeight = resolution.getScaledHeight();
        boolean useFramebuffer = OpenGlHelper.isFramebufferEnabled();
        int previousFramebuffer = useFramebuffer ? GL11.glGetInteger(FRAMEBUFFER_BINDING) : 0;
        int previousUnit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        if (useFramebuffer) {
            mc.getFramebuffer().bindFramebuffer(false);
        }
        int previousReadBuffer = GL11.glGetInteger(GL11.GL_READ_BUFFER);
        try {
            GL11.glReadBuffer(useFramebuffer ? OpenGlHelper.GL_COLOR_ATTACHMENT0 : GL11.GL_FRONT);
            snapshot = GL11.glGenTextures();
            GlStateManager.bindTexture(snapshot);
            // A presented frame is opaque even where the game's framebuffer stored another alpha.
            GL11.glCopyTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGB8, 0, 0,
                    mc.displayWidth, mc.displayHeight, 0);
            if (GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH) == 0) {
                GlStateManager.deleteTexture(snapshot);
                snapshot = 0;
            }
        } finally {
            GlStateManager.bindTexture(previousTexture);
            GlStateManager.setActiveTexture(previousUnit);
            GL11.glReadBuffer(previousReadBuffer);
            if (useFramebuffer) {
                OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, previousFramebuffer);
            }
        }
    }

    boolean draw(UI ui, float x, float y, float width, float height, float radius) {
        int texture = snapshot;
        if (texture == 0 && loading != null && OpenGlHelper.isFramebufferEnabled()) {
            texture = loading.framebufferTexture;
        }
        if (texture <= 0) {
            return false;
        }
        float scale = Math.min(width / sourceWidth, height / sourceHeight);
        // Preserve the page's aspect ratio and extend its outermost pixels to the card edges.
        float side = Math.max(0.0F, (width / (sourceWidth * scale) - 1.0F) / 2.0F);
        float vertical = Math.max(0.0F, (height / (sourceHeight * scale) - 1.0F) / 2.0F);
        ui.imageRounded(texture, x, y, width, height, radius,
                -side, 1.0F + vertical, 1.0F + side, -vertical, 0xFFFFFFFF);
        return true;
    }

    void release() {
        if (loading != null) {
            if (OpenGlHelper.isFramebufferEnabled()) {
                int previous = GL11.glGetInteger(FRAMEBUFFER_BINDING);
                int released = loading.framebufferObject;
                loading.deleteFramebuffer();
                if (previous != released) {
                    OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, previous);
                }
            } else {
                GlStateManager.deleteTexture(loading.framebufferTexture);
                OpenGlHelper.glDeleteFramebuffers(loading.framebufferObject);
            }
            loading = null;
        }
        if (snapshot != 0) {
            GlStateManager.deleteTexture(snapshot);
            snapshot = 0;
        }
    }
}
