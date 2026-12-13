package xyz.daikirai.render.victory;

import java.nio.FloatBuffer;
import org.lwjgl.BufferUtils;
import xyz.daikirai.gui.onyx.render.Shader;

import static java.lang.Math.*;
import static org.lwjgl.opengl.GL11.*;
import static xyz.daikirai.render.WorldRenderState.color;
import static xyz.daikirai.render.WorldRenderState.mix;
import static xyz.daikirai.render.victory.VictoryScene.smooth;

/** Gold grade over the world, with an elevation sweep on the far depth plane. */
final class ChampionsSky {
    private static Shader sky;
    private final FloatBuffer view = BufferUtils.createFloatBuffer(16);

    void render(double time, double entry, double fade) {
        double strength = smooth(.02, .73, entry) * fade;
        tint(strength);
        if (entry <= .17) return;

        glPushMatrix();
        view.clear();
        glGetFloat(GL_MODELVIEW_MATRIX, view);
        view.put(12, 0).put(13, 0).put(14, 0);
        view.rewind();
        glLoadMatrix(view);
        glDepthRange(1, 1);
        if (sky == null) sky = Shader.load("onyx_champions_sky");
        if (sky.valid()) {
            sky.use();
            sky.uniform1f("uTime", (float) time);
        }
        // Vertex colours also provide a moving gold sky on fixed-function renderers.
        for (int band = -16; band < 16; band++) {
            double low = PI * band / 32, high = PI * (band + 1) / 32;
            glBegin(GL_QUAD_STRIP);
            for (int i = 0; i <= 48; i++) {
                double angle = i * PI / 24;
                point(angle, low, time, entry, fade);
                point(angle, high, time, entry, fade);
            }
            glEnd();
        }
        Shader.unbind();
        glDepthRange(0, 1);
        glPopMatrix();
    }

    private static void point(double angle, double latitude, double time, double entry, double fade) {
        double y = sin(latitude);
        double front = .17 + .64 * max(0, y) + .035 * (1 + sin(7 * angle)) * cos(latitude);
        double cover = smooth(front, front + .12, entry);
        double wave = .5 + .5 * cos(11 * y - 4 * time + .4 * sin(5 * angle));
        int shade = mix(0x210904, 0xe48a21, .42 * wave * wave + .56 * (1 - cover));
        color(shade, cover * fade);
        glVertex3d(16 * cos(latitude) * sin(angle), 16 * y, 16 * cos(latitude) * cos(angle));
    }

    private static void tint(double strength) {
        glMatrixMode(GL_PROJECTION);
        glPushMatrix();
        glLoadIdentity();
        glMatrixMode(GL_MODELVIEW);
        glPushMatrix();
        glLoadIdentity();
        glDisable(GL_DEPTH_TEST);
        glBlendFunc(GL_ZERO, GL_SRC_COLOR);
        color(mix(0xffffff, 0xc37b52, strength), 1);
        glRectd(-1, -1, 1, 1);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        glBegin(GL_TRIANGLE_FAN);
        color(0xec7e17, .12 * strength);
        glVertex2d(0, 0);
        color(0x200500, .42 * strength);
        for (int i = 0; i <= 48; i++) glVertex2d(1.5 * cos(i * PI / 24), 1.5 * sin(i * PI / 24));
        glEnd();
        glEnable(GL_DEPTH_TEST);
        glPopMatrix();
        glMatrixMode(GL_PROJECTION);
        glPopMatrix();
        glMatrixMode(GL_MODELVIEW);
    }
}
