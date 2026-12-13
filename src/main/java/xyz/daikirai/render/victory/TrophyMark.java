package xyz.daikirai.render.victory;

import org.lwjgl.opengl.GL11;
import static xyz.daikirai.render.WorldRenderState.color;

/** Four bevel-ended chevrons, with the split crown at the top. */
final class TrophyMark {
    private static final double[][] CHEVRON = {
            {-.62, .76}, {-.62, .44}, {-.18, .0}, {.18, .0},
            {.62, .44}, {.62, .76}, {0, .16}
    };
    private static final double[][] CROWN = {
            {-.62, .76}, {-.62, .44}, {-.18, 0}, {.13, 0}
    };
    private static final double[][] GEM = {
            {.05, .27}, {.22, .1}, {.48, .36}, {.48, .69}
    };

    static void draw(double opacity, double pulse) {
        draw(opacity, pulse, false);
    }

    static void draw(double opacity, double pulse, boolean glass) {
        for (int pass = 0; pass < 3; pass++) {
            if (pass == 0) {
                GL11.glDepthMask(!glass);
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                if (glass) color(0xffda72, opacity * .095);
                else color(0x261b0d, opacity * .91);
            } else {
                GL11.glDepthMask(false);
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
                GL11.glLineWidth(pass == 1 ? 3.5f : 1.35f);
                color(pass == 1 ? 0xffad32 : 0xffeda7, opacity * (pass == 1 ? .16 + .17 * pulse : 1));
            }
            shape(pass, .09);
        }
    }

    static void flat(double opacity, boolean burst) {
        for (int pass = 0; pass < 3; pass++) {
            if (pass == 0) {
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                color(burst ? 0xffb308 : 0xa3540f, opacity * (burst ? 1 : .66));
            } else {
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
                GL11.glLineWidth(pass == 1 ? 5 : 1.6f);
                color(pass == 1 ? 0xff7206 : 0xffca44, opacity * (pass == 1 ? .32 : .9));
            }
            shape(pass, 0);
        }
    }

    private static void shape(int pass, double depth) {
        for (int side = 0; side < 4; side++) {
            GL11.glPushMatrix();
            GL11.glRotated(90 * side, 0, 0, 1);
            GL11.glTranslated(0, .26, 0);
            if (side == 0) {
                prism(CROWN, pass, depth);
                prism(GEM, pass, depth);
            } else prism(CHEVRON, pass, depth);
            GL11.glPopMatrix();
        }
    }

    private static void face(double[][] points, int pass, double z) {
        if (pass == 0 && points == CHEVRON) {
            GL11.glBegin(GL11.GL_TRIANGLE_FAN);
            vertex(points[6], z);
            for (int i = 0; i < 6; i++) vertex(points[i], z);
        } else {
            GL11.glBegin(pass == 0 ? GL11.GL_QUADS : GL11.GL_LINE_LOOP);
            for (double[] point : points) vertex(point, z);
        }
        GL11.glEnd();
    }

    private static void prism(double[][] points, int pass, double depth) {
        face(points, pass, -depth);
        if (depth == 0) return;
        face(points, pass, depth);
        GL11.glBegin(pass == 0 ? GL11.GL_QUADS : GL11.GL_LINES);
        for (int i = 0; i < points.length; i++) {
            vertex(points[i], -depth);
            vertex(points[i], depth);
            if (pass == 0) {
                double[] next = points[(i + 1) % points.length];
                vertex(next, depth);
                vertex(next, -depth);
            }
        }
        GL11.glEnd();
    }

    private static void vertex(double[] point, double z) {
        GL11.glVertex3d(point[0], point[1], z);
    }
}
