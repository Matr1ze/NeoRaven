package xyz.daikirai.render;

import java.lang.ref.WeakReference;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.Arrays;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;
import org.lwjgl.util.vector.Matrix4f;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.util.Render3D;

/** Color visible surfaces before the ESP mask is drawn. World positions are relative to viewerPos. */
public final class MoonEntityLights {
    private static final int LIMIT = 8;
    private static final int SIDE = MoonLightVolume.SIDE, SLICE = MoonLightVolume.SLICE;
    private final MoonLightVolume[] fields = new MoonLightVolume[LIMIT];
    private final Entity[] nearest = new Entity[LIMIT];
    private final double[] distances = new double[LIMIT];
    private final float[] positions = new float[3 * LIMIT];
    private final IntBuffer viewport = BufferUtils.createIntBuffer(16);
    private final FloatBuffer matrix = BufferUtils.createFloatBuffer(16);
    private final Matrix4f projection = new Matrix4f(), view = new Matrix4f(), inverse = new Matrix4f();
    private WeakReference<World> world = new WeakReference<>(null);
    private Shader shader;
    private int scene, depth, atlas, width, height;
    private boolean failed;

    public boolean allocated() {
        return atlas != 0 || world.get() != null;
    }

    public void release() {
        if (scene != 0) GL11.glDeleteTextures(scene);
        if (depth != 0) GL11.glDeleteTextures(depth);
        if (atlas != 0) GL11.glDeleteTextures(atlas);
        scene = depth = atlas = width = height = 0;
        Arrays.fill(fields, null);
        world.clear();
        failed = false;
    }

    private int collect(Minecraft mc, Predicate<Entity> filter, float radius) {
        int count = 0;
        RenderManager rm = mc.getRenderManager();
        for (Entity e : mc.theWorld.loadedEntityList) {
            if (!filter.test(e)) continue;
            double d = e.getDistanceSq(rm.viewerPosX, rm.viewerPosY, rm.viewerPosZ);
            if (d > 48 * 48 || (count == LIMIT && d >= distances[LIMIT - 1])) continue;
            if (e != mc.thePlayer && !Render3D.isVisible(e.getEntityBoundingBox().expand(radius, radius, radius))) continue;
            int index = Math.min(count, LIMIT - 1);
            while (index > 0 && distances[index - 1] > d) {
                nearest[index] = nearest[index - 1];
                distances[index] = distances[index - 1];
                index--;
            }
            nearest[index] = e;
            distances[index] = d;
            count = Math.min(LIMIT, count + 1);
        }
        return count;
    }

    public void render(float partial, Predicate<Entity> filter, int rgb, float radius, float strength) {
        Minecraft mc = Minecraft.getMinecraft();
        if (failed || mc.gameSettings.anaglyph) return;
        Framebuffer fb = mc.getFramebuffer();
        int w = mc.displayWidth, h = mc.displayHeight;
        if (fb == null || fb.framebufferObject <= 0 || GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING) != fb.framebufferObject
                || GL11.glGetInteger(GL13.GL_SAMPLES) > 1 || GL11.glGetInteger(GL11.GL_DEPTH_BITS) == 0) return;
        GL11.glGetInteger(GL11.GL_VIEWPORT, viewport);
        if (viewport.get(0) != 0 || viewport.get(1) != 0 || viewport.get(2) != w || viewport.get(3) != h) return;
        if (world.get() != mc.theWorld) {
            Arrays.fill(fields, null);
            world = new WeakReference<>(mc.theWorld);
        }
        radius = MathHelper.clamp_float(radius, 2F, 8F);
        int count = collect(mc, filter, radius);
        if (count == 0) return;
        RenderManager rm = mc.getRenderManager();
        int sky = mc.theWorld.calculateSkylightSubtracted(partial);
        boolean lit = false;
        for (int i = 0; i < count; i++) {
            Entity e = nearest[i];
            nearest[i] = null;
            double x = e.lastTickPosX + (e.posX - e.lastTickPosX) * partial;
            double y = e.lastTickPosY + (e.posY - e.lastTickPosY) * partial + e.height * .5;
            double z = e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * partial;
            positions[3 * i] = (float) (x - rm.viewerPosX);
            positions[3 * i + 1] = (float) (y - rm.viewerPosY);
            positions[3 * i + 2] = (float) (z - rm.viewerPosZ);
            if (fields[i] == null) fields[i] = new MoonLightVolume();
            fields[i].update(mc.theWorld, x, y, z, radius, sky);
            lit |= fields[i].lit;
        }
        if (!lit) return;
        if (shader == null) shader = Shader.load("moon_entity_light", "onyx_hud_blur");
        if (!shader.valid()) return;
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, (FloatBuffer) matrix.clear());
        projection.load(matrix);
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, (FloatBuffer) matrix.clear());
        view.load(matrix);
        Matrix4f.mul(projection, view, inverse);
        if (Matrix4f.invert(inverse, inverse) == null) return;

        try (WorldRenderState ignored = new WorldRenderState(true)) {
            GL11.glDisable(GL11.GL_BLEND);
            int old0 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit + 1);
            int old1 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit + 2);
            int old2 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            try {
                draw(w, h, count, rm, rgb, radius, strength);
            } finally {
                bind(2, old2);
                bind(1, old1);
                bind(0, old0);
            }
        } catch (RuntimeException error) {
            release();
            failed = true;
            System.err.println("[onyx] Moon dynamic lights disabled: " + error);
        }
    }

    private static void bind(int unit, int id) {
        OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit + unit);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, id);
    }

    private static int texture(int unit) {
        int id = GL11.glGenTextures();
        bind(unit, id);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        return id;
    }

    private void draw(int w, int h, int count, RenderManager rm, int rgb, float radius, float strength) {
        if (atlas == 0) {
            scene = texture(0);
            depth = texture(1);
            atlas = texture(2);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_LUMINANCE8, SLICE, SIDE * LIMIT,
                    0, GL11.GL_LUMINANCE, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        }
        bind(0, scene);
        if (width != w || height != h) {
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, w, h, 0, GL11.GL_RGBA,
                    GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
            bind(1, depth);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL14.GL_DEPTH_COMPONENT24, w, h, 0,
                    GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, (ByteBuffer) null);
            width = w;
            height = h;
            bind(0, scene);
        }
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, w, h);
        bind(1, depth);
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, w, h);
        bind(2, atlas);
        shader.use();
        shader.uniform1i("scene", 0);
        shader.uniform1i("depthMap", 1);
        shader.uniform1i("volumes", 2);
        shader.uniformColor("tint", rgb);
        shader.uniform1f("radius", radius);
        shader.uniform1f("strength", strength);
        shader.uniform3f("origin", (float) (rm.viewerPosX - Math.floor(rm.viewerPosX)),
                (float) (rm.viewerPosY - Math.floor(rm.viewerPosY)), (float) (rm.viewerPosZ - Math.floor(rm.viewerPosZ)));
        shader.uniform4f("inv0", inverse.m00, inverse.m01, inverse.m02, inverse.m03);
        shader.uniform4f("inv1", inverse.m10, inverse.m11, inverse.m12, inverse.m13);
        shader.uniform4f("inv2", inverse.m20, inverse.m21, inverse.m22, inverse.m23);
        shader.uniform4f("inv3", inverse.m30, inverse.m31, inverse.m32, inverse.m33);
        int active = 0;
        for (int i = 0; i < count; ++i) {
            MoonLightVolume field = fields[i];
            if (!field.lit) continue;
            if (field.dirty) {
                GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, i * SIDE, SLICE, SIDE,
                        GL11.GL_LUMINANCE, GL11.GL_UNSIGNED_BYTE, field.pixels);
                field.dirty = false;
            }
            shader.uniform4f("lights[" + active++ + "]", positions[3*i], positions[3*i+1], positions[3*i+2], i);
        }
        shader.uniform1i("count", active);
        GL11.glRectf(-1, -1, 1, 1);
    }
}
