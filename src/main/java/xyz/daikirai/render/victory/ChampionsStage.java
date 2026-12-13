package xyz.daikirai.render.victory;

import static java.lang.Math.*;
import static org.lwjgl.opengl.GL11.*;
import static xyz.daikirai.render.WorldRenderState.color;
import static xyz.daikirai.render.victory.VictoryScene.smooth;

/** World-space surfaces anchored at the final elimination. */
final class ChampionsStage {
    private static final int SIDES = 20;
    private static final int BANDS = 6;
    private static final int SEGMENTS = 32;
    private static final double[] SIN = new double[SEGMENTS + 1];
    private static final double[] COS = new double[SEGMENTS + 1];
    static {
        for (int i = 0; i <= SEGMENTS; i++) {
            SIN[i] = sin(i * 2 * PI / SEGMENTS);
            COS[i] = cos(i * 2 * PI / SEGMENTS);
        }
    }
    private static final double FLOOR_RADIUS = 4.05;
    private static final double MARK_RADIUS = 2.05;

    static void dome(double time, double gold, double fade) {
        double radius = 8.35 * (1 - exp(-8 * time));
        glPushMatrix();
        glScaled(radius, radius, radius);
        glRotated(1.6 * time, 0, 1, 0);
        color(0x060411, (.44 - .15 * gold) * fade);
        for (int band = 0; band < BANDS; band++) {
            glBegin(GL_TRIANGLE_STRIP);
            for (int i = 0; i <= SIDES; i++) {
                node(i, band);
                node(i, band + 1);
            }
            glEnd();
        }
        glBlendFunc(GL_SRC_ALPHA, GL_ONE);
        glLineWidth(1);
        glBegin(GL_LINES);
        for (int band = 0; band < BANDS; band++) {
            for (int i = 0; i < SIDES; i++) {
                color(0xffdfb8, fade * (.095 + .07 * sin(i * 8 + band * 13 + time)));
                node(i, band);
                node(i + 1, band);
                node(i, band);
                node(i, band + 1);
                if (band < BANDS - 1) {
                    node(i + 1, band);
                    node(i, band + 1);
                }
            }
        }
        glEnd();
        glPopMatrix();
    }

    private static void node(int i, int band) {
        double angle = (i + band * .5) * 2 * PI / SIDES;
        double height = band * PI / (2 * BANDS) + .061 * sin(7 * angle) * sin(band * PI / BANDS);
        glVertex3d(cos(height) * cos(angle), sin(height), cos(height) * sin(angle));
    }

    static void floor(double age, double heading, double fade) {
        double growth = 1 - exp(-12 * age);
        double ignition = 1 - smooth(.04, .36, age);
        glPushMatrix();
        glTranslated(0, .022, 0);
        glRotated(heading, 0, 1, 0);
        glRotated(-90, 1, 0, 0);
        glScaled(FLOOR_RADIUS * growth, FLOOR_RADIUS * growth, 1);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        glBegin(GL_TRIANGLE_FAN);
        color(0x3a170b, fade);
        glVertex2d(0, 0);
        color(0x10070f, fade * .96);
        for (int i = 0; i <= 128; i++) glVertex2d(cos(i * PI / 64), sin(i * PI / 64));
        glEnd();
        glBlendFunc(GL_SRC_ALPHA, GL_ONE);
        ring(.995, 1, fade, fade);
        ring(.88, .995, 0, .13 * fade);
        ring(1, 1.24, (.09 + ignition) * fade, 0);
        if (ignition > 0) ring(0, 1, ignition, ignition);
        glTranslated(0, 0, .012);
        glScaled(MARK_RADIUS / FLOOR_RADIUS, MARK_RADIUS / FLOOR_RADIUS, 1);
        TrophyMark.flat(fade, false);
        glPopMatrix();
    }

    private static void ring(double inner, double outer, double low, double high) {
        glBegin(GL_QUAD_STRIP);
        for (int i = 0; i <= 128; i++) {
            double x = cos(i * PI / 64), y = sin(i * PI / 64);
            color(0xffb02e, low);
            glVertex2d(inner * x, inner * y);
            color(0xffd977, high);
            glVertex2d(outer * x, outer * y);
        }
        glEnd();
    }

    static void screens(double age, double heading, int skin, double fade, double lights) {
        double spread = smooth(.025, .51, age);
        if (spread == 0) return;
        double flare = 1 - smooth(.27, .83, age);
        glPushMatrix();
        glRotated(heading + 6 * sin(age * .59), 0, 1, 0);
        glTranslated(0, .13 + 1.36 * spread, 0);
        glScaled(.26 + .74 * spread, spread, .26 + .74 * spread);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        glDepthMask(true);
        for (int i = 0; i < 4; i++) {
            glRotated(90, 0, 1, 0);
            color(0x280b08, fade);
            panel(-1, 1, 0, 1, 0, 0, 0, 0, 0);
        }
        glDepthMask(false);
        for (int i = 0; i < 4; i++) {
            glRotated(90, 0, 1, 0);
            if (skin != 0) portrait(skin, fade, 1);
            glBlendFunc(GL_SRC_ALPHA, GL_ONE);
            color(0xff8114, fade * .79 * flare);
            panel(-1, 1, 0, 1, .014, 0, 0, 0, 0);
            glLineWidth(1);
            glBegin(GL_LINES);
            for (int j = -63; j <= 63; j++) {
                double x = j / 64.0;
                double light = pow(.5 + .5 * cos(6 * x - age * 3), 8);
                color(0xff7e0e, (.05 + light * .19 + flare * .31) * fade);
                point(x, 0, .019);
                point(x, 1, .019);
            }
            color(0xffc055, (.46 + flare) * fade);
            for (int edge = 0; edge <= 1; edge++) {
                for (int j = 0; j < SEGMENTS; j++) {
                    point(2.0 * j / SEGMENTS - 1, edge, .02);
                    point(2.0 * (j + 1) / SEGMENTS - 1, edge, .02);
                }
                point(2 * edge - 1, 0, .02);
                point(2 * edge - 1, 1, .02);
            }
            glEnd();
            if (lights > 0) {
                // The inner face is seen from below the trophy.
                if (skin != 0) portrait(skin, .77 * lights * fade, -1);
                glBlendFunc(GL_SRC_ALPHA, GL_ONE);
                color(0xff941e, .18 * lights * fade);
                glBegin(GL_LINES);
                for (int j = -48; j <= 48; j++) {
                    point(j / 49.0, 0, -.022);
                    point(j / 49.0, 1, -.022);
                }
                glEnd();
            }
        }
        if (lights > 0) spotlights(age, lights * fade);
        glPopMatrix();
    }

    private static void spotlights(double time, double alpha) {
        glPushMatrix();
        glRotated(45, 0, 1, 0);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE);
        for (int gap = 0; gap < 4; gap++) {
            double sweep = sin(time * 1.38 + gap * PI / 2);
            for (int lamp = -1; lamp <= 1; lamp++) {
                double x = .21 * lamp;
                double targetX = lamp * 2.35 + 1.64 * sweep;
                double targetZ = 1.85 + .95 * cos(time * 1.12 + gap + lamp);
                double power = alpha * (.82 + .18 * sin(time * 4.7 + gap + lamp * .36));
                glPushMatrix();
                glTranslated(x, -.54, 3.08);
                cone(targetX - x, targetZ - 3.08, power);
                glPopMatrix();
            }
            glRotated(90, 0, 1, 0);
        }
        glPopMatrix();
    }

    // Soft-edged shafts converge on moving pools of light just above the stage.
    private static void cone(double dx, double dz, double alpha) {
        double drop = 4.68;
        for (int layer = 0; layer < 14; layer++) {
            double radius = .25 + .085 * layer;
            glBegin(GL_QUAD_STRIP);
            for (int j = 0; j <= SEGMENTS; j++) {
                double x = SIN[j], z = COS[j];
                color(0xffb64a, .019 * alpha);
                glVertex3d(.075 * x, 0, .075 * z);
                color(0xff8f1c, .002 * alpha);
                glVertex3d(dx + radius * x, -drop, dz + radius * z);
            }
            glEnd();
        }
        glBegin(GL_TRIANGLE_FAN);
        color(0xffed9c, alpha);
        glVertex3d(0, 0, 0);
        color(0xff9a18, 0);
        for (int i = 0; i <= SEGMENTS; i++) glVertex3d(.24 * SIN[i], 0, .24 * COS[i]);
        glEnd();
        glBegin(GL_TRIANGLE_FAN);
        color(0xffa638, .36 * alpha);
        glVertex3d(dx, -drop, dz);
        color(0xff7911, 0);
        for (int i = 0; i <= SEGMENTS; i++) {
            glVertex3d(dx + 1.5 * SIN[i], -drop, dz + 1.5 * COS[i]);
        }
        glEnd();
    }

    // Project the winner's head, hat and shoulders onto each flared LED panel.
    private static void portrait(int skin, double fade, int side) {
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        glEnable(GL_TEXTURE_2D);
        glBindTexture(GL_TEXTURE_2D, skin);
        color(0x9f410d, fade);
        panel(-.49, -.29, .21, 1, .005 * side, 0, 8, 8, 16);
        panel(-.51, -.3, .19, 1, .008 * side, 32, 8, 40, 16);
        color(0xffa027, fade);
        panel(-.29, .43, .21, 1, .005 * side, 8, 8, 16, 16);
        panel(-.3, .45, .19, 1, .008 * side, 40, 8, 48, 16);
        color(0xd4410a, fade);
        panel(-.4, .4, 0, .21, .005 * side, 20, 20, 28, 22);
        panel(-.8, -.4, 0, .21, .005 * side, 44, 20, 48, 22);
        panel(.4, .8, 0, .21, .005 * side, 36, 52, 40, 54);
        glDisable(GL_TEXTURE_2D);
        color(0x4b0b03, fade * .38);
        panel(-1, 1, 0, 1, .012 * side, 0, 0, 0, 0);
    }

    private static void panel(double left, double right, double bottom, double top, double depth,
                              double u0, double v0, double u1, double v1) {
        glBegin(GL_QUAD_STRIP);
        for (int i = 0; i <= SEGMENTS; i++) {
            double t = i / (double) SEGMENTS;
            double x = left + (right - left) * t;
            double u = (u0 + (u1 - u0) * t) / 64;
            glTexCoord2d(u, v0 / 64);
            point(x, top, depth);
            glTexCoord2d(u, v1 / 64);
            point(x, bottom, depth);
        }
        glEnd();
    }

    private static void point(double x, double y, double depth) {
        double radius = 2.16 + .80 * y + depth;
        glVertex3d(radius * sin(x * .65), (y - .5) * 1.72, radius * cos(x * .65));
    }
}
