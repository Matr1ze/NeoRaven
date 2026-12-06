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
import org.lwjgl.util.vector.Vector4f;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.module.render.WarpTransitionModule;

/**
 * Block-wireframe teleport transition: the depth buffer is unprojected into one-block cells that
 * light up around a centre. The inward sweep runs over a departure frame captured once (colour,
 * depth and camera), so it keeps showing the old world after the client has already moved; the
 * outward reveal composites the live new world every frame.
 */
public final class WarpRenderer {
    private final Minecraft mc = Minecraft.getMinecraft();
    private Shader composite;
    private boolean failed;
    /** Live copies for the reveal, refreshed every frame. */
    private int scene = -1, depth = -1, width, height;
    private final Matrix4f inverse = new Matrix4f();
    private final float[] offset = new float[3], player = new float[3];
    /** The captured departure frame for the sweep. */
    private int frozenScene = -1, frozenDepth = -1, frozenWidth, frozenHeight;
    private boolean frozen;
    private final Matrix4f frozenInverse = new Matrix4f();
    private final float[] frozenOffset = new float[3], frozenPlayer = new float[3];
    /** Camera distance of the farthest non-sky pixel in the captured frame, 0 when unknown. */
    private float farthest;
    private FloatBuffer depthRead;

    private final FloatBuffer matrixBuffer = BufferUtils.createFloatBuffer(16);
    private final IntBuffer viewportBuffer = BufferUtils.createIntBuffer(16);
    private final Matrix4f projection = new Matrix4f(), view = new Matrix4f();

    public void reset() { failed = false; frozen = false; }

    public void dispose() {
        for (int texture : new int[]{scene, depth, frozenScene, frozenDepth}) if (texture != -1) GL11.glDeleteTextures(texture);
        scene = depth = frozenScene = frozenDepth = -1;
        width = height = frozenWidth = frozenHeight = 0;
        frozen = false;
    }

    private boolean usable(Framebuffer target) {
        return !failed && target != null && OpenGlHelper.shadersSupported && OpenGlHelper.isFramebufferEnabled();
    }

    /** Copies the world as drawn this frame. Call from RenderWorldLastEvent, before the hand. */
    public boolean capture(WarpTransitionModule settings) {
        frozen = false;
        Framebuffer target = mc.getFramebuffer();
        if (!usable(target)) return false;
        if (GL11.glGetInteger(0x8CA6) != target.framebufferObject) return false;
        if (!cameraInverse(frozenInverse)) return false;
        anchor(settings, frozenOffset, frozenPlayer);
        int w = target.framebufferWidth, h = target.framebufferHeight;
        int[] previousTexture = saveTextures();
        try {
            if (frozenScene == -1 || frozenWidth != w || frozenHeight != h) {
                if (frozenScene != -1) GL11.glDeleteTextures(frozenScene);
                if (frozenDepth != -1) GL11.glDeleteTextures(frozenDepth);
                frozenScene = texture(w, h, false);
                frozenDepth = texture(w, h, true);
                frozenWidth = w;
                frozenHeight = h;
            }
            bind(0, frozenScene);
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, w, h);
            bind(0, frozenDepth);
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, w, h);
            frozen = true;
            farthest = measureFarthest(w, h);
        } catch (RuntimeException error) {
            System.err.println("[onyx] Warp Transition capture failed: " + error);
        } finally {
            restoreTextures(previousTexture);
        }
        return frozen;
    }

    /** Farthest terrain distance (blocks) in the last captured frame; 0 when nothing was measured. */
    public float farthest() { return farthest; }

    /**
     * Reads the current depth buffer once and returns the camera distance of the farthest pixel
     * that is not sky, sampling a coarse grid. Runs only on the capture frame.
     */
    private float measureFarthest(int w, int h) {
        try {
            int count = w * h;
            if (depthRead == null || depthRead.capacity() < count) depthRead = BufferUtils.createFloatBuffer(count);
            depthRead.clear();
            GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
            GL11.glReadPixels(0, 0, w, h, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, depthRead);
            Vector4f ndc = new Vector4f(), out = new Vector4f();
            int step = Math.max(2, Math.min(w, h) / 120);
            float best = 0.0F;
            for (int y = 0; y < h; y += step) {
                for (int x = 0; x < w; x += step) {
                    float d = depthRead.get(y * w + x);
                    if (d >= 0.99999F) continue; // sky
                    ndc.set((x + 0.5F) / w * 2.0F - 1.0F, (y + 0.5F) / h * 2.0F - 1.0F, d * 2.0F - 1.0F, 1.0F);
                    Matrix4f.transform(frozenInverse, ndc, out);
                    if (Math.abs(out.w) < 1e-6F) continue;
                    float px = out.x / out.w, py = out.y / out.w, pz = out.z / out.w;
                    float dist = (float) Math.sqrt(px * px + py * py + pz * pz);
                    if (dist > best) best = dist;
                }
            }
            return best;
        } catch (RuntimeException error) {
            System.err.println("[onyx] Warp Transition depth measure failed: " + error);
            return 0.0F;
        }
    }

    /**
     * useFrozen: draw the captured departure frame over whatever is on screen (RenderTickEvent END);
     * falls back to plain black when nothing was captured. Otherwise composite the live world
     * (RenderWorldLastEvent).
     */
    public void render(WarpTransitionModule settings, boolean useFrozen) {
        Framebuffer target = mc.getFramebuffer();
        if (target == null) return;
        int previousFbo = GL11.glGetInteger(0x8CA6);
        if (useFrozen) {
            if (!frozen || !usable(target)) { black(target, previousFbo); return; }
        } else {
            if (!usable(target) || previousFbo != target.framebufferObject) return;
            if (!cameraInverse(inverse)) return;
            anchor(settings, offset, player);
        }
        Matrix4f inv = useFrozen ? frozenInverse : inverse;
        float[] off = useFrozen ? frozenOffset : offset;
        float[] pl = useFrozen ? frozenPlayer : player;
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
                int sceneTexture, depthTexture, tw, th;
                if (useFrozen) {
                    sceneTexture = frozenScene;
                    depthTexture = frozenDepth;
                    tw = frozenWidth;
                    th = frozenHeight;
                } else {
                    ensure(target.framebufferWidth, target.framebufferHeight);
                    bind(0, scene);
                    GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
                    bind(0, depth);
                    GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
                    sceneTexture = scene;
                    depthTexture = depth;
                    tw = width;
                    th = height;
                }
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
                composite.uniform4f("uInverse0", inv.m00, inv.m01, inv.m02, inv.m03);
                composite.uniform4f("uInverse1", inv.m10, inv.m11, inv.m12, inv.m13);
                composite.uniform4f("uInverse2", inv.m20, inv.m21, inv.m22, inv.m23);
                composite.uniform4f("uInverse3", inv.m30, inv.m31, inv.m32, inv.m33);
                composite.uniform3f("uOffset", off[0], off[1], off[2]);
                composite.uniform3f("uPlayer", pl[0], pl[1], pl[2]);
                composite.uniform4f("uState", settings.radius, settings.sceneMix, settings.fade, 0.0F);
                composite.uniform1f("uMode", (float) settings.mode);
                composite.uniform1f("uMax", settings.far > 0 ? settings.far : 64.0F);
                composite.uniform2f("uPixel", 1.0F / tw, 1.0F / th);
                bind(1, depthTexture);
                bind(0, sceneTexture);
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

    /** Plain black over the whole frame: the fallback when no departure frame could be captured. */
    private void black(Framebuffer target, int previousFbo) {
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

    /** inverse(projection x modelview) of the camera currently loaded. */
    private boolean cameraInverse(Matrix4f out) {
        matrixBuffer.clear();
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, matrixBuffer);
        projection.load(matrixBuffer);
        matrixBuffer.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, matrixBuffer);
        view.load(matrixBuffer);
        Matrix4f.mul(projection, view, out);
        return Matrix4f.invert(out, out) != null;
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

    /** Puts unit bindings back and keeps GlStateManager's per-unit texture cache in step with the driver. */
    private static void restoreTextures(int[] previous) {
        for (int unit = 0; unit < previous.length; unit++) {
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + unit);
            GlStateManager.bindTexture(previous[unit]);
        }
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
    }

    /** Live textures only; the captured departure frame is kept. */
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
