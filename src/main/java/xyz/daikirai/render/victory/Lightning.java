package xyz.daikirai.render.victory;

import java.util.Random;
import org.lwjgl.opengl.GL11;
import static java.lang.Math.*;
import static xyz.daikirai.render.WorldRenderState.color;

/** Tapered hot cores and wider additive halos batched into a single triangle stream per discharge. */
final class Lightning {
    static void strike(double time, double height, double flash) {
        Random random = new Random((long) (time * 26));
        double end = max(1.1, 15 - 14 * (time - .91) / .1) - height;
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        GL11.glBegin(GL11.GL_TRIANGLES);
        bolt(random, 0, 24, 0, end, .092, flash, 38, .32);
        for (int i = 0; i < 5; i++) {
            double x = (i % 2 == 0 ? 1 : -1) * (1 + random.nextDouble() * 3.7);
            double y = 6 - random.nextDouble() * 9;
            bolt(random, 0, y, x * .67, y - 2.6, .03, flash, 9, .36);
            if (time >= 1.0) bolt(random, 0, end, x * .56, end + random.nextDouble() * 2,
                    .033, flash, 6, .24);
        }
        if (time >= 1.0) {
            flare(0, end, 1.62, flash);
            flare(0, end, .84, flash);
            double spread = min(1, (time - 1.0) / .31);
            random.setSeed(31);
            for (int i = 0; i < 32; i++) {
                double x = (random.nextDouble() * 2 - 1) * spread * 2.5;
                double y = end - .7 + random.nextDouble() * spread * 1.35;
                flare(x, y, .24 + random.nextDouble() * .48, flash * .36);
            }
            impact(spread, height, flash);
        }
        GL11.glEnd();
    }

    private static void impact(double spread, double height, double flash) {
        // A broken wave of facets travels from the hands up the lower hemisphere.
        Random random = new Random(19);
        double radius = height - 1.82;
        double angle = spread * PI * .56;
        double extent = radius * sin(angle);
        double y = -radius * cos(angle);
        for (int i = 0; i < 16; i++) {
            double x = extent * (i / 8.0 - 1);
            double tip = x + extent * random.nextDouble() * .2;
            double top = y + random.nextDouble() * 1.3;
            segment(x, y, tip, top, .003, .029, flash);
            segment(tip, top, x + extent / 8, y, .029, .003, flash);
            flare(tip, top, .22, flash);
        }
    }

    static void burst(double beats, double crescendo, double alpha) {
        // Sparse double-time accents become overlapping, sustained discharges.
        int accent = (int) (beats * 2);
        GL11.glBegin(GL11.GL_TRIANGLES);
        for (int index = max(0, accent - 1); index <= accent; index++) {
            if (index < 12 && (index == 2 || index == 3 || index == 6 || index == 7)) continue;
            double age = beats * 2 - index;
            double intensity = alpha * max(0, 1 - age / (.92 + crescendo * .48));
            if ((index & 1) == 1) intensity *= .44 + .29 * crescendo;
            if (intensity < .02) continue;
            Random random = new Random(12345L + index * 7919L + (long) (age * 3.8));
            int count = 4 + (int) (crescendo * 5) + index % 3;
            double rotation = index * 2.4 + age * .37;
            for (int i = 0; i < count; i++) {
                double angle = rotation + (i + random.nextDouble() * .8) * PI * 2 / count;
                double length = .72 + random.nextDouble() * .3;
                double start = .14 + random.nextDouble() * (.37 - .28 * crescendo);
                double x = length * cos(angle), y = length * sin(angle);
                double width = (.0038 + .0017 * crescendo) * (.6 + random.nextDouble() * .8);
                double power = intensity * (1 - .18 * crescendo) * (.6 + random.nextDouble() * .52);
                bolt(random, start * cos(angle), start * sin(angle), x, y, width, power, 10, .068);
                double fork = angle + .48 * (random.nextDouble() - .5);
                bolt(random, x, y, .64 * cos(fork), .64 * sin(fork), width * .72, power, 6, .077);
                flare(x, y, .046, power * .34);
            }
        }
        GL11.glEnd();
    }

    private static void bolt(Random random, double x, double y, double endX, double endY,
                             double width, double power, int steps, double jitter) {
        double dx = (endX - x) / steps, dy = (endY - y) / steps;
        double lastWidth = width * .27;
        for (int i = steps - 1; i >= 0; i--) {
            double nx = endX - dx * i, ny = endY - dy * i;
            if (i != 0) {
                nx += (random.nextDouble() * 2 - 1) * jitter;
                ny += (random.nextDouble() * 2 - 1) * jitter;
            }
            double nextWidth = i == 0 ? 0 : width * (.24 + random.nextDouble());
            segment(x, y, nx, ny, lastWidth, nextWidth, power);
            if (nextWidth > width * .75) flare(nx, ny, nextWidth * 6, power * .46);
            if (i > 1 && random.nextDouble() < .24) {
                double sx = nx + dx + (random.nextDouble() - .5) * jitter * 4;
                double sy = ny + dy + (random.nextDouble() - .5) * jitter * 4;
                segment(nx, ny, sx, sy, nextWidth, width * .35, power * .86);
                segment(sx, sy, sx + dx * 1.7, sy + dy * 1.7, width * .35, 0, power * .86);
            }
            x = nx;
            y = ny;
            lastWidth = nextWidth;
        }
    }

    private static void segment(double x, double y, double nx, double ny, double a, double b, double power) {
        double length = max(.00001, hypot(nx - x, ny - y));
        double u = (y - ny) / length, v = (nx - x) / length;
        for (int side = -1; side <= 1; side += 2) {
            double ax = x + u * a * side, ay = y + v * a * side;
            double bx = nx + u * b * side, by = ny + v * b * side;
            color(0xfff1b1, power * 1.65);
            GL11.glVertex2d(x, y);
            GL11.glVertex2d(nx, ny);
            GL11.glVertex2d(ax, ay);
            GL11.glVertex2d(ax, ay);
            GL11.glVertex2d(nx, ny);
            GL11.glVertex2d(bx, by);
            color(0xffc855, power * .26);
            GL11.glVertex2d(x, y);
            GL11.glVertex2d(nx, ny);
            color(0xf59520, 0);
            GL11.glVertex2d(x + u * a * side * 7, y + v * a * side * 7);
            GL11.glVertex2d(x + u * a * side * 7, y + v * a * side * 7);
            color(0xffc855, power * .26);
            GL11.glVertex2d(nx, ny);
            color(0xf59520, 0);
            GL11.glVertex2d(nx + u * b * side * 7, ny + v * b * side * 7);
        }
    }

    private static void flare(double x, double y, double radius, double alpha) {
        for (int i = 0; i < 20; i++) {
            color(0xfff4bd, alpha);
            GL11.glVertex2d(x, y);
            color(0xffb231, 0);
            GL11.glVertex2d(x + radius * cos(i * PI / 10), y + radius * sin(i * PI / 10));
            GL11.glVertex2d(x + radius * cos((i + 1) * PI / 10), y + radius * sin((i + 1) * PI / 10));
        }
    }
}
