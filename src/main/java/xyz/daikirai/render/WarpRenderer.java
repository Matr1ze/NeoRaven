package xyz.daikirai.render;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Matrix4f;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.module.render.WarpTransitionModule;

/** Block-wireframe teleport transition: the depth buffer is unprojected into one-block cells that light up around a centre. */
public final class WarpRenderer {
    private final Minecraft mc = Minecraft.getMinecraft();
    private Shader composite;
    private int scene = -1, depth = -1;
    private int width, height;
    private boolean failed;
    private final FloatBuffer matrixBuffer = BufferUtils.createFloatBuffer(16);
    private final Matrix4f projection = new Matrix4f(), view = new Matrix4f(), inverse = new Matrix4f();

    public void reset() { failed = false; }

    public void dispose() {
        for (int texture : new int[]{scene, depth}) if (texture != -1) GL11.glDeleteTextures(texture);
        scene = depth = -1;
        width = height = 0;
    }

    public void render(WarpTransitionModule settings) {
        Framebuffer target = mc.getFramebuffer();
        if (failed || !OpenGlHelper.shadersSupported || !OpenGlHelper.isFramebufferEnabled() || target == null) return;
        int previousFbo = GL11.glGetInteger(0x8CA6);
        if (previousFbo != target.framebufferObject) return;
        // Capture the camera before the fullscreen pass replaces its matrices.
        matrixBuffer.clear();
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, matrixBuffer);
        projection.load(matrixBuffer);
        matrixBuffer.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, matrixBuffer);
        view.load(matrixBuffer);
        Matrix4f.mul(projection, view, inverse);
        if (Matrix4f.invert(inverse, inverse) == null) return;
        // World geometry is drawn relative to the viewer. Cells are anchored on a whole block near the
        // centre, which keeps the shader's coordinates small and its cell borders exact.
        double ax = Math.floor(settings.centerX), ay = Math.floor(settings.centerY), az = Math.floor(settings.centerZ);
        float offX = (float) (mc.getRenderManager().viewerPosX - ax);
        float offY = (float) (mc.getRenderManager().viewerPosY - ay);
        float offZ = (float) (mc.getRenderManager().viewerPosZ - az);
        int matrix = GL11.glGetInteger(GL11.GL_MATRIX_MODE);
        int[] previousTexture = new int[2];
        try (WorldRenderState state = new WorldRenderState(true)) {
            for (int unit = 0; unit < previousTexture.length; unit++) {
                GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + unit);
                previousTexture[unit] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            }
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPushMatrix();
            try {
                if (composite == null) composite = Shader.load("onyx_warp", "onyx_fog_composite");
                if (!composite.valid()) { failed = true; return; }
                ensure(target.framebufferWidth, target.framebufferHeight);
                OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, previousFbo);
                bind(0, scene);
                GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
                bind(0, depth);
                GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
                GL11.glLoadIdentity();
                GL11.glOrtho(0, 1, 0, 1, -1, 1);
                GL11.glMatrixMode(GL11.GL_MODELVIEW);
                GL11.glLoadIdentity();
                GL11.glDisable(GL11.GL_BLEND);
                GL11.glDisable(GL11.GL_DEPTH_TEST);
                GL11.glEnable(GL11.GL_TEXTURE_2D);
                GL11.glViewport(0, 0, width, height);
                composite.use();
                composite.uniform1i("SceneSampler", 0);
                composite.uniform1i("DepthSampler", 1);
                composite.uniform4f("uInverse0", inverse.m00, inverse.m01, inverse.m02, inverse.m03);
                composite.uniform4f("uInverse1", inverse.m10, inverse.m11, inverse.m12, inverse.m13);
                composite.uniform4f("uInverse2", inverse.m20, inverse.m21, inverse.m22, inverse.m23);
                composite.uniform4f("uInverse3", inverse.m30, inverse.m31, inverse.m32, inverse.m33);
                composite.uniform3f("uOffset", offX, offY, offZ);
                composite.uniform3f("uPlayer", (float) (settings.centerX - ax), (float) (settings.centerY - ay), (float) (settings.centerZ - az));
                composite.uniform4f("uState", settings.radius, settings.sceneMix, settings.fade, 0.0F);
                composite.uniform1f("uMode", (float) settings.mode);
                composite.uniform1f("uMax", settings.far > 0 ? settings.far : (float) settings.maxRadius.getInput());
                composite.uniform2f("uPixel", 1.0F / width, 1.0F / height);
                bind(1, depth);
                bind(0, scene);
                quad();
            } finally {
                OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, previousFbo);
                GL11.glMatrixMode(GL11.GL_PROJECTION);
                GL11.glPopMatrix();
                GL11.glMatrixMode(matrix);
                restoreTextures(previousTexture);
            }
        } catch (RuntimeException error) {
            failed = true;
            dispose();
            System.err.println("[onyx] Warp Transition disabled after render failure: " + error);
        }
    }

    /** Puts unit bindings back and keeps GlStateManager's per-unit texture cache in step with the driver. */
    private static void restoreTextures(int[] previous) {
        for (int unit = 0; unit < previous.length; unit++) {
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + unit);
            GlStateManager.bindTexture(previous[unit]);
        }
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
    }

    private void ensure(int w, int h) {
        if (width == w && height == h && scene != -1) return;
        dispose();
        scene = texture(w, h, false);
        depth = texture(w, h, true);
        width = w;
        height = h;
    }

    private static int texture(int width, int height, boolean depth) {
        int texture = GL11.glGenTextures();
        bind(0, texture);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, depth ? 33190 : 32856, width, height, 0,
                depth ? GL11.GL_DEPTH_COMPONENT : GL11.GL_RGBA, depth ? GL11.GL_FLOAT : GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        int filter = depth ? GL11.GL_NEAREST : GL11.GL_LINEAR;
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, 0x812F);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, 0x812F);
        return texture;
    }

    private static void bind(int unit, int texture) {
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + unit);
        GlStateManager.bindTexture(texture);
    }

    private static void quad() {
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0, 0); GL11.glVertex2f(0, 0);
        GL11.glTexCoord2f(1, 0); GL11.glVertex2f(1, 0);
        GL11.glTexCoord2f(1, 1); GL11.glVertex2f(1, 1);
        GL11.glTexCoord2f(0, 1); GL11.glVertex2f(0, 1);
        GL11.glEnd();
    }
}
