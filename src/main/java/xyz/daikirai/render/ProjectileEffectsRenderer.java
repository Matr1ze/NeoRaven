package xyz.daikirai.render;

import java.nio.FloatBuffer;
import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.Vec3;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.module.render.ProjectileEffectsModule.Point;

/** Camera-facing ribbons and additive procedural billboards from Gemini's Flight Effects. */
public final class ProjectileEffectsRenderer {
    private final FloatBuffer modelView = BufferUtils.createFloatBuffer(16);
    private Shader ribbon, flare, marker;
    private Vec3 camera, right, up, look;

    public void begin() {
        if (ribbon == null) {
            ribbon = Shader.load("gemini_trajectory_ribbon", "gemini_projectile");
            flare = Shader.load("gemini_projectile_flare", "gemini_projectile");
            marker = Shader.load("gemini_trajectory_landing", "gemini_projectile");
        }
        RenderManager manager = Minecraft.getMinecraft().getRenderManager();
        camera = new Vec3(manager.viewerPosX, manager.viewerPosY, manager.viewerPosZ);
        modelView.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, modelView);
        right = new Vec3(modelView.get(0), modelView.get(4), modelView.get(8)).normalize();
        up = new Vec3(modelView.get(1), modelView.get(5), modelView.get(9)).normalize();
        look = right.crossProduct(up);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
    }

    public void trail(ArrayDeque<Point> points, Vec3 head, int id, int rgb, double now,
                      double lifetime, double width, boolean sparks) {
        int count = points.size();
        if (count < 2) return;
        if (width > 0 && ribbon.valid()) {
            ribbon.use();
            strip(points, head, rgb, now, lifetime, width * 3.65, .297);
            strip(points, head, rgb, now, lifetime, width, 1.0);
        }
        if (sparks) {
            int index = 0;
            for (Point point : points) {
                if (index % 6 == Math.floorMod(id, 6) && index < count - 1) {
                    double flicker = .65 + .35 * Math.sin(now * 12 + index * 2.17);
                    flare(point.position, .095 * flicker, rgb,
                            opacity(point, now, lifetime, index, count), now + index);
                }
                index++;
            }
        }
    }

    private static double opacity(Point point, double now, double lifetime, int index, int count) {
        return Math.max(0, 1 - (now - point.time) / lifetime) * (index + 1) / count * .88;
    }

    private void strip(ArrayDeque<Point> points, Vec3 head, int rgb, double now, double lifetime,
                       double width, double intensity) {
        int count = points.size();
        int index = 0;
        Vec3 previous = null;
        double previousAlpha = 0;
        double phase = (now * .55) % 4096;
        GL11.glBegin(GL11.GL_QUADS);
        for (Point point : points) {
            Vec3 current = (head != null && index == count - 1 ? head : point.position).subtract(camera);
            double alpha = opacity(point, now, lifetime, index, count) * intensity;
            if (previous != null && previous.squareDistanceTo(current) > 1.0e-10) {
                Vec3 side = current.subtract(previous).crossProduct(look).normalize();
                if (side.lengthVector() < .001) side = right;
                double t0 = (index - 1.0) / (count - 1);
                double t1 = (double) index / (count - 1);
                double w0 = width * (.22 + .78 * t0);
                double w1 = width * (.22 + .78 * t1);
                WorldRenderState.color(rgb, previousAlpha);
                edge(previous, side, -w0, t0 * 5 - phase, -1);
                edge(previous, side, w0, t0 * 5 - phase, 1);
                WorldRenderState.color(rgb, alpha);
                edge(current, side, w1, t1 * 5 - phase, 1);
                edge(current, side, -w1, t1 * 5 - phase, -1);
            }
            previous = current;
            previousAlpha = alpha;
            index++;
        }
        GL11.glEnd();
    }

    private static void edge(Vec3 center, Vec3 side, double width, double u, double v) {
        GL11.glTexCoord2d(u, v);
        GL11.glVertex3d(center.xCoord + side.xCoord * width, center.yCoord + side.yCoord * width,
                center.zCoord + side.zCoord * width);
    }

    public void flare(Vec3 position, double size, int rgb, double alpha, double time) {
        billboard(flare, position, size, rgb, alpha, time, 0);
    }

    public void impact(Vec3 position, double size, int rgb, double alpha, double time) {
        billboard(marker, position, size, rgb, alpha, time, 2);
        flare(position, size * .72, rgb, alpha * .75, time);
    }

    private void billboard(Shader shader, Vec3 position, double size, int rgb,
                           double alpha, double time, int style) {
        if (!shader.valid() || alpha <= 0) return;
        Vec3 center = position.subtract(camera);
        double cos = Math.cos(time * .28) * size;
        double sin = Math.sin(time * .28) * size;
        Vec3 horizontal = combine(cos, sin);
        Vec3 vertical = combine(-sin, cos);
        Vec3 bottom = center.subtract(vertical);
        Vec3 top = center.add(vertical);
        shader.use();
        WorldRenderState.color(rgb, alpha);
        GL11.glBegin(GL11.GL_QUADS);
        edge(bottom, horizontal, -1, style, 0);
        edge(top, horizontal, -1, style, 1);
        edge(top, horizontal, 1, style + .999, 1);
        edge(bottom, horizontal, 1, style + .999, 0);
        GL11.glEnd();
    }

    private Vec3 combine(double x, double y) {
        return new Vec3(right.xCoord * x + up.xCoord * y, right.yCoord * x + up.yCoord * y,
                right.zCoord * x + up.zCoord * y);
    }
}
