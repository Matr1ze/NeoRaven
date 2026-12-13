package xyz.daikirai.render.victory;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.util.Vec3;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;
import org.lwjgl.util.vector.Matrix4f;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.render.WorldRenderState;

import static java.lang.Math.*;
import static xyz.daikirai.render.WorldRenderState.color;
import static xyz.daikirai.render.WorldRenderState.mix;
import static xyz.daikirai.render.victory.VictoryScene.smooth;

/** The second act is anchored to the direction of entry, so the player can look around it. */
final class EclipseSky {
    static final double DURATION = 37;
    private static final double SWEEP_END = .88;
    private static final double SKY_TILT = -51;
    private static final double SKY_COS = cos(toRadians(SKY_TILT));
    private static final double SKY_SIN = sin(toRadians(SKY_TILT));
    private static final int SEGMENTS = 128;
    private static Shader tint;
    private int sceneTexture, width, height;
    private int depthTexture, depthWidth, depthHeight;
    private static final double[] COS = new double[SEGMENTS + 1];
    private static final double[] SIN = new double[SEGMENTS + 1];
    static {
        for (int i = 0; i <= SEGMENTS; i++) {
            COS[i] = cos(2 * PI * i / SEGMENTS);
            SIN[i] = sin(2 * PI * i / SEGMENTS);
        }
    }

    private final FloatBuffer view = BufferUtils.createFloatBuffer(16);
    private final Matrix4f projection = new Matrix4f();
    private final Matrix4f model = new Matrix4f();
    private final Matrix4f inverse = new Matrix4f();
    private Vec3 origin;
    private final long start;
    private float yaw;
    private final Fragment[] belt = new Fragment[1380];
    private final GiantPlayer giant = new GiantPlayer();

    EclipseSky(long now, float yaw, Vec3 origin) {
        start = now;
        this.yaw = yaw;
        this.origin = origin;
        Random random = new Random(176);
        for (int i = 0; i < belt.length; i++) belt[i] = new Fragment(random);
    }

    void move(Vec3 anchor, float turn) {
        origin = anchor;
        yaw += turn;
    }

    boolean finished(long now) {
        return (now - start) * 1e-9 >= DURATION;
    }

    void dispose() {
        if (sceneTexture != 0) GL11.glDeleteTextures(sceneTexture);
        sceneTexture = 0;
        releaseDepth();
    }

    void render(long now, boolean showGiant) {
        double time = (now - start) * 1e-9;
        if (time < 0 || time >= DURATION) return;
        double alpha = 1 - smooth(DURATION - 1.15, DURATION, time);
        double rise = smooth(.42, 1.67, time);
        double beat = (time - .325) * 95 / 60;
        double pulse = exp(-5 * (beat - floor(beat)));
        Minecraft mc = Minecraft.getMinecraft();
        ITextureObject skin = showGiant ? mc.getTextureManager().getTexture(mc.thePlayer.getLocationSkin()) : null;
        try (WorldRenderState ignored = new WorldRenderState(false)) {
            GL11.glDepthRange(1, 1);
            GL11.glDepthFunc(GL11.GL_GREATER);
            tintWorld(mc, time, alpha);
            view.clear();
            GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, view);
            view.put(12, 0).put(13, 0).put(14, 0);
            view.rewind();
            GL11.glLoadMatrix(view);
            // The complementary depth test draws the sky behind the tinted geometry.
            GL11.glDepthFunc(GL11.GL_LEQUAL);
            GL11.glRotated(-yaw, 0, 1, 0);
            GL11.glRotated(SKY_TILT, 1, 0, 0);
            double radius = (.82 + .008 * pulse) * rise;
            if (time > .23) dome(radius, alpha, pulse, time);
            if (rise > 0) {
                GL11.glBegin(GL11.GL_QUADS);
                for (Fragment rock : belt) rock.draw(time, radius, alpha * rise);
                GL11.glEnd();
            }
            if (showGiant && time > .95) {
                giant.render(skin, time, pulse, alpha * smooth(.95, 2.24, time));
            }
        }
    }

    private void tintWorld(Minecraft mc, double time, double alpha) {
        if (tint == null) tint = Shader.load("onyx_victory_red", "onyx_hud_blur");
        if (!tint.valid()) {
            tintWithoutShader(time, alpha);
            return;
        }
        int w = mc.displayWidth, h = mc.displayHeight;
        boolean sweeping = time < SWEEP_END;
        if (!sweeping) releaseDepth();
        boolean useDepth = sweeping && copyDepth(w, h);
        if (sceneTexture == 0) sceneTexture = newTexture();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, sceneTexture);
        if (width != w || height != h) {
            width = w;
            height = h;
            GL11.glCopyTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, 0, 0, w, h, 0);
        } else {
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, w, h);
        }
        tint.use();
        tint.uniform1i("SceneSampler", 0);
        tint.uniform1i("DepthSampler", 1);
        tint.uniform1f("uStrength", (float) alpha);
        tint.uniform1f("uTime", (float) min(time, SWEEP_END));
        tint.uniform1f("uUseDepth", useDepth ? 1 : 0);
        if (useDepth) {
            RenderManager camera = mc.getRenderManager();
            tint.uniform3f("uOffset", (float) (camera.viewerPosX - origin.xCoord),
                    (float) (camera.viewerPosY - origin.yCoord), (float) (camera.viewerPosZ - origin.zCoord));
            tint.uniform4f("uInverse0", inverse.m00, inverse.m01, inverse.m02, inverse.m03);
            tint.uniform4f("uInverse1", inverse.m10, inverse.m11, inverse.m12, inverse.m13);
            tint.uniform4f("uInverse2", inverse.m20, inverse.m21, inverse.m22, inverse.m23);
            tint.uniform4f("uInverse3", inverse.m30, inverse.m31, inverse.m32, inverse.m33);
        }
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glRectf(-1, -1, 1, 1);
        GL11.glEnable(GL11.GL_BLEND);
        Shader.unbind();
    }

    private boolean copyDepth(int w, int h) {
        view.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, view);
        model.load(view);
        view.clear();
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, view);
        projection.load(view);
        Matrix4f.mul(projection, model, inverse);
        if (Matrix4f.invert(inverse, inverse) == null) return false;

        OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit + 1);
        if (depthTexture == 0) depthTexture = newTexture();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, depthTexture);
        if (w != depthWidth || h != depthHeight) {
            depthWidth = w;
            depthHeight = h;
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL14.GL_DEPTH_COMPONENT24, w, h, 0,
                    GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, (ByteBuffer) null);
        }
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, w, h);
        OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
        return true;
    }

    private void releaseDepth() {
        if (depthTexture == 0) return;
        GL11.glDeleteTextures(depthTexture);
        depthTexture = depthWidth = depthHeight = 0;
    }

    private static int newTexture() {
        int texture = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        return texture;
    }

    private static void tintWithoutShader(double time, double alpha) {
        double top = min(1, -1 + 2.24 * time / SWEEP_END);
        double base = max(-1, min(1, -1.24 + 2.24 * time / SWEEP_END));
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glBlendFunc(GL11.GL_ZERO, GL11.GL_SRC_COLOR);
        tintStrip(base, top, mix(0xffffff, 0xff2330, alpha), 1, 0xffffff, 1);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        tintStrip(base, top, 0xe0070d, .14 * alpha, 0xe0070d, 0);
        GL11.glPopMatrix();
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPopMatrix();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
    }

    private static void tintStrip(double base, double top, int rgb, double alpha, int clear, double clearAlpha) {
        color(rgb, alpha);
        GL11.glRectd(-1, -1, 1, base);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2d(-1, base);
        GL11.glVertex2d(1, base);
        color(clear, clearAlpha);
        GL11.glVertex2d(1, top);
        GL11.glVertex2d(-1, top);
        GL11.glEnd();
    }

    // Angular bands follow the silhouette of the planet, with a narrow hot edge and a dark core.
    private static void dome(double radius, double alpha, double pulse, double time) {
        double flash = 1 - smooth(.23, .72, time);
        int red = mix(0xf70b24, 0xff5660, flash * .84 + pulse * .12);
        int rim = mix(0xff1829, 0xff9b79, .15 + pulse * .22);
        double edge = max(.002, radius);
        GL11.glBegin(GL11.GL_QUADS);
        band(0, edge * .55, 0x030207, 0x0c0106, alpha, time);
        band(edge * .55, edge * .8, 0x0c0106, 0x300109, alpha, time);
        band(edge * .8, edge * .95, 0x300109, 0x72000b, alpha, time);
        band(edge * .95, edge, 0x72000b, 0xa10010, alpha, time);
        band(edge, edge + .009, 0xa10010, rim, alpha, time);
        band(edge + .009, edge + .09, rim, red, alpha, time);
        band(edge + .09, 1.62, red, 0xca0419, alpha, time);
        band(1.62, 2.3, 0xca0419, 0x97031a, alpha, time);
        band(2.3, PI, 0x97031a, 0x590118, alpha, time);
        GL11.glEnd();
    }

    private static void band(double a, double b, int inner, int outer, double alpha, double time) {
        int steps = time < SWEEP_END ? max(1, (int) ceil((b - a) / .12)) : 1;
        double r = sin(a), z = cos(a);
        int shade = inner;
        for (int step = 1; step <= steps; step++) {
            double part = (double) step / steps;
            double angle = a + (b - a) * part;
            double nextR = sin(angle), nextZ = cos(angle);
            int nextShade = mix(inner, outer, part);
            for (int i = 0; i < SEGMENTS; i++) {
                skyVertex(i, r, z, shade, alpha, time);
                skyVertex(i + 1, r, z, shade, alpha, time);
                skyVertex(i + 1, nextR, nextZ, nextShade, alpha, time);
                skyVertex(i, nextR, nextZ, nextShade, alpha, time);
            }
            r = nextR;
            z = nextZ;
            shade = nextShade;
        }
    }

    private static void skyVertex(int segment, double r, double z, int shade, double alpha, double time) {
        double y = SIN[segment] * r;
        color(shade, alpha * skyCoverage(time, y, z));
        GL11.glVertex3d(COS[segment] * r * 16, y * 16, z * 16);
    }

    private static double skyCoverage(double time, double y, double z) {
        if (time >= SWEEP_END) return 1;
        double elevation = y * SKY_COS - z * SKY_SIN;
        double arrival = .23 + .52 * max(0, elevation);
        return smooth(arrival, arrival + .13, time);
    }

    private static final class Fragment {
        private final double angle, offset, speed, spin, size, aspect;
        private final int shade;

        Fragment(Random random) {
            angle = random.nextDouble() * 2 * PI;
            offset = random.nextGaussian() * .047 + .075;
            speed = .052 + random.nextDouble() * .045;
            spin = random.nextDouble() * 1.5 - .75;
            size = .0015 + .017 * pow(random.nextDouble(), 6);
            aspect = .36 + random.nextDouble() * .55;
            shade = mix(0x180511, 0x8b0616, random.nextDouble());
        }

        void draw(double time, double radius, double alpha) {
            double a = angle + time * speed;
            double distance = radius + offset + .023 * sin(a * 3 + time * .18);
            double x = cos(a) * sin(distance), y = sin(a) * sin(distance), z = cos(distance);
            alpha *= skyCoverage(time, y, z);
            if (alpha <= 0) return;
            double tilt = angle * 7 + time * spin;
            double u = cos(tilt) * size, v = sin(tilt) * size;
            double dx = -v * aspect, dy = u * aspect;
            double depth = size * (.52 + .29 * sin(tilt));
            color(shade, alpha * .86);
            GL11.glVertex3d(x - u, y - v, z);
            GL11.glVertex3d(x + dx, y + dy, z);
            GL11.glVertex3d(x + u, y + v, z);
            GL11.glVertex3d(x - dx, y - dy, z);
            color(0x16050e, alpha * .91);
            GL11.glVertex3d(x - u, y - v, z);
            GL11.glVertex3d(x - dx, y - dy, z);
            GL11.glVertex3d(x - dx - depth, y - dy - depth, z);
            GL11.glVertex3d(x - u - depth, y - v - depth, z);
            color(0x4a0611, alpha * .9);
            GL11.glVertex3d(x - dx, y - dy, z);
            GL11.glVertex3d(x + u, y + v, z);
            GL11.glVertex3d(x + u - depth, y + v - depth, z);
            GL11.glVertex3d(x - dx - depth, y - dy - depth, z);
        }
    }
}
