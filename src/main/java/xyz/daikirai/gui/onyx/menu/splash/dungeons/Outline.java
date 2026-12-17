package xyz.daikirai.gui.onyx.menu.splash.dungeons;

import java.util.Arrays;

/** Closed contours in 1280 x 720 design coordinates. Holes use the even-odd rule. */
final class Outline {
    float[] edges = new float[512];
    int used;
    byte[] light;
    private double x, y, startX, startY;

    Outline move(double x, double y) {
        this.x = startX = x;
        this.y = startY = y;
        return this;
    }

    Outline line(double endX, double endY) {
        if (y != endY) {
            if (used == edges.length) edges = Arrays.copyOf(edges, used * 2);
            edges[used++] = (float) (x - 256);
            edges[used++] = (float) (y - 248);
            edges[used++] = (float) (endX - 256);
            edges[used++] = (float) (endY - 248);
        }
        x = endX;
        y = endY;
        return this;
    }

    Outline close() { return line(startX, startY); }

    Outline quad(double cx, double cy, double ex, double ey) {
        return curve((x+2*cx)/3, (y+2*cy)/3, (ex+2*cx)/3, (ey+2*cy)/3, ex, ey);
    }

    Outline curve(double ax, double ay, double bx, double by, double ex, double ey) {
        double sx = x, sy = y;
        int n = Math.max(5, (int) Math.ceil(2.8 * Math.sqrt(Math.hypot(ex-sx, ey-sy))));
        for (int i = 1; i <= n; i++) {
            double t = i / (double) n, s = 1-t;
            line(s*s*s*sx + 3*s*s*t*ax + 3*s*t*t*bx + t*t*t*ex,
                 s*s*s*sy + 3*s*s*t*ay + 3*s*t*t*by + t*t*t*ey);
        }
        return this;
    }

    void oval(double cx, double cy, double rx, double ry) {
        double ax = rx * 0.55228475, ay = ry * 0.55228475;
        move(cx+rx, cy).curve(cx+rx,cy+ay, cx+ax,cy+ry, cx,cy+ry)
            .curve(cx-ax,cy+ry, cx-rx,cy+ay, cx-rx,cy)
            .curve(cx-rx,cy-ay, cx-ax,cy-ry, cx,cy-ry)
            .curve(cx+ax,cy-ry, cx+rx,cy-ay, cx+rx,cy).close();
    }
}
