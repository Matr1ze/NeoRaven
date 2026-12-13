package xyz.daikirai.render;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Matrix4f;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.module.render.WarpTransitionModule;

/** Composites the inward sweep and outward reveal over live world frames. */
public final class WarpRenderer {
    private final Minecraft mc = Minecraft.getMinecraft();
    private Shader composite;
    private boolean failed;
    /** Live copies for the reveal, refreshed every frame. */
    private int scene = -1, depth = -1, width, height;
    private final Matrix4f inverse = new Matrix4f(), live = new Matrix4f();
    private final float[] offset = new float[3], player = new float[3];
    private final FloatBuffer matrixBuffer = BufferUtils.createFloatBuffer(16);
    private final IntBuffer viewportBuffer = BufferUtils.createIntBuffer(16);
    private final Matrix4f projection = new Matrix4f(), view = new Matrix4f();

    public void reset() { failed = false; }

    public void dispose() {
        for (int texture : new int[]{scene, depth}) if (texture != -1) GL11.glDeleteTextures(texture);
        scene = depth = -1;
        width = height = 0;
    }

    public void render(WarpTransitionModule settings) {
        Framebuffer target = mc.getFramebuffer();
        if (failed || target == null || !OpenGlHelper.shadersSupported || !OpenGlHelper.isFramebufferEnabled()) return;
        int previousFbo = GL11.glGetInteger(0x8CA6);
        if (previousFbo != target.framebufferObject) return;
        cameraForward(live);
        if (Matrix4f.invert(live, inverse) == null) return;
        anchor(settings, offset, player);
        int matrix = GL11.glGetInteger(GL11.GL_MATRIX_MODE);
        viewportBuffer.clear();
        GL11.glGetInteger(GL11.GL_VIEWPORT, viewportBuffer);
        int vx = viewportBuffer.get(0), vy = viewportBuffer.get(1), vw = viewportBuffer.get(2), vh = viewportBuffer.get(3);
        int[] previousTexture = saveTextures();
        try (WorldRenderState state = new WorldRenderState(true)) {
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPushMatrix();
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPushMatrix();
            try {
                if (composite == null) composite = Shader.load("onyx_warp", "onyx_fog_composite");
                if (!composite.valid()) { failed = true; return; }
                OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, target.framebufferObject);
                ensure(target.framebufferWidth, target.framebufferHeight);
                bind(0, scene);
                GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
                bind(0, depth);
                GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
                GL11.glMatrixMode(GL11.GL_PROJECTION);
                GL11.glLoadIdentity();
                GL11.glOrtho(0, 1, 0, 1, -1, 1);
                GL11.glMatrixMode(GL11.GL_MODELVIEW);
                GL11.glLoadIdentity();
                GL11.glDisable(GL11.GL_BLEND);
                GL11.glDisable(GL11.GL_DEPTH_TEST);
                GL11.glEnable(GL11.GL_TEXTURE_2D);
                GL11.glViewport(0, 0, target.framebufferWidth, target.framebufferHeight);
                composite.use();
                composite.uniform1i("SceneSampler", 0);
                composite.uniform1i("DepthSampler", 1);
                matrix("uInverse", inverse);
                composite.uniform1f("uReproject", 0.0F);
                composite.uniform3f("uOffset", offset[0], offset[1], offset[2]);
                composite.uniform3f("uPlayer", player[0], player[1], player[2]);
                composite.uniform4f("uState", settings.radius, settings.sceneMix, settings.fade, 0.0F);
                composite.uniform1f("uMode", (float) settings.mode);
                composite.uniform1f("uMax", settings.far > 0 ? settings.far : 64.0F);
                composite.uniform2f("uPixel", 1.0F / width, 1.0F / height);
                bind(1, depth);
                bind(0, scene);
                GL11.glColor4f(1, 1, 1, 1);
                quad();
            } finally {
                OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, previousFbo);
                GL11.glViewport(vx, vy, vw, vh);
                GL11.glMatrixMode(GL11.GL_MODELVIEW);
                GL11.glPopMatrix();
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

    /** Column-major upload as four vec4 uniforms (name0..name3). */
    private void matrix(String name, Matrix4f m) {
        composite.uniform4f(name + "0", m.m00, m.m01, m.m02, m.m03);
        composite.uniform4f(name + "1", m.m10, m.m11, m.m12, m.m13);
        composite.uniform4f(name + "2", m.m20, m.m21, m.m22, m.m23);
        composite.uniform4f(name + "3", m.m30, m.m31, m.m32, m.m33);
    }

    /** Covers the gap between the sweep and the reveal. */
    public void black() {
        Framebuffer target = mc.getFramebuffer();
        if (target == null) return;
        int previousFbo = GL11.glGetInteger(0x8CA6);
        boolean fbo = OpenGlHelper.isFramebufferEnabled();
        int matrix = GL11.glGetInteger(GL11.GL_MATRIX_MODE);
        try (WorldRenderState state = new WorldRenderState(true)) {
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPushMatrix();
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPushMatrix();
            try {
                if (fbo) OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, target.framebufferObject);
                OpenGlHelper.glUseProgram(0);
                GL11.glMatrixMode(GL11.GL_PROJECTION);
                GL11.glLoadIdentity();
                GL11.glOrtho(0, 1, 0, 1, -1, 1);
                GL11.glMatrixMode(GL11.GL_MODELVIEW);
                GL11.glLoadIdentity();
                GL11.glDisable(GL11.GL_BLEND);
                GL11.glDisable(GL11.GL_DEPTH_TEST);
                GL11.glDisable(GL11.GL_TEXTURE_2D);
                GL11.glColor4f(0, 0, 0, 1);
                quad();
                GL11.glColor4f(1, 1, 1, 1);
                GL11.glEnable(GL11.GL_TEXTURE_2D);
            } finally {
                if (fbo) OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, previousFbo);
                GL11.glMatrixMode(GL11.GL_MODELVIEW);
                GL11.glPopMatrix();
                GL11.glMatrixMode(GL11.GL_PROJECTION);
                GL11.glPopMatrix();
                GL11.glMatrixMode(matrix);
            }
        } catch (RuntimeException error) {
            System.err.println("[onyx] Warp Transition black overlay failed: " + error);
        }
    }

    /** projection x modelview of the camera currently loaded. */
    private void cameraForward(Matrix4f out) {
        matrixBuffer.clear();
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, matrixBuffer);
        projection.load(matrixBuffer);
        matrixBuffer.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, matrixBuffer);
        view.load(matrixBuffer);
        Matrix4f.mul(projection, view, out);
    }

    /** Cells are anchored on a whole block near the centre: small shader coordinates, exact borders. */
    private void anchor(WarpTransitionModule settings, float[] off, float[] pl) {
        double ax = Math.floor(settings.centerX), ay = Math.floor(settings.centerY), az = Math.floor(settings.centerZ);
        off[0] = (float) (mc.getRenderManager().viewerPosX - ax);
        off[1] = (float) (mc.getRenderManager().viewerPosY - ay);
        off[2] = (float) (mc.getRenderManager().viewerPosZ - az);
        pl[0] = (float) (settings.centerX - ax);
        pl[1] = (float) (settings.centerY - ay);
        pl[2] = (float) (settings.centerZ - az);
    }

    private static int[] saveTextures() {
        int[] previous = new int[2];
        for (int unit = 0; unit < previous.length; unit++) {
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + unit);
            previous[unit] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        }
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        return previous;
    }

    private static void restoreTextures(int[] previous) {
        for (int unit = 0; unit < previous.length; unit++) {
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + unit);
            GlStateManager.bindTexture(previous[unit]);
        }
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
    }

    private void ensure(int w, int h) {
        if (width == w && height == h && scene != -1) return;
        if (scene != -1) GL11.glDeleteTextures(scene);
        if (depth != -1) GL11.glDeleteTextures(depth);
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
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0, 0); GL11.glVertex2f(0, 0);
        GL11.glTexCoord2f(1, 0); GL11.glVertex2f(1, 0);
        GL11.glTexCoord2f(1, 1); GL11.glVertex2f(1, 1);
        GL11.glTexCoord2f(0, 1); GL11.glVertex2f(0, 1);
        GL11.glEnd();
    }
}
