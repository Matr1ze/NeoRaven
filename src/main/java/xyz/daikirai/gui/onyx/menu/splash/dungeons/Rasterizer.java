package xyz.daikirai.gui.onyx.menu.splash.dungeons;

import java.util.Arrays;

/**
 * Software scan converter for the small logo region. Eight vertical samples,
 * analytic horizontal coverage. No fonts, AWT or graphics context required.
 */
final class Rasterizer {
    private static final int SAMPLES = 8;
    static final int GRID_W = 257, GRID_H = 57;
    private final int width, height;
    private final float scale;
    private final float[][] hits;
    private final int[] counts;
    private final float[] coverage;
    private final int[] lightX;
    private final float[] blendX;

    Rasterizer(int width) {
        this.width = width;
        height = width * 7 / 24;
        scale = width / 768f;
        coverage = new float[width];
        hits = new float[height*SAMPLES][32];
        counts = new int[hits.length];
        lightX = new int[width];
        blendX = new float[width];
        for (int x=0; x<width; x++) {
            float u = (x+.5f)/(3*scale);
            lightX[x] = (int) u;
            blendX[x] = u - lightX[x];
        }
    }

    void paint(int[] pixels, Outline shape, int bg, int white, int alpha) {
        if (alpha == 0) return;
        Arrays.fill(counts, 0);
        float[] e = shape.edges;
        int top = hits.length, bottom = 0;
        for (int i=0; i<shape.used; i+=4) {
            float x = e[i]*scale, y = e[i+1]*scale*SAMPLES;
            float x2 = e[i+2]*scale, y2 = e[i+3]*scale*SAMPLES;
            // Half-open intervals count a vertex once even at a shared corner.
            int a = Math.max(0,(int)Math.ceil(Math.min(y,y2)-.5));
            int b = Math.min(hits.length,(int)Math.ceil(Math.max(y,y2)-.5));
            if (b<=a) continue;
            top = Math.min(top,a);
            bottom = Math.max(bottom,b);
            float slope = (x2-x)/(y2-y);
            for (int j=a; j<b; j++) {
                int k = counts[j]++;
                if (k==hits[j].length) hits[j]=Arrays.copyOf(hits[j],2*k);
                hits[j][k] = x+(j+.5f-y)*slope;
            }
        }
        final int br = (bg>>16)&255, bgc=(bg>>8)&255, bb=bg&255;
        for (int y=top/SAMPLES; y<(bottom+SAMPLES-1)/SAMPLES; y++) {
            Arrays.fill(coverage, 0);
            for (int sy=y*SAMPLES; sy<(y+1)*SAMPLES; sy++) {
                float[] row = hits[sy];
                int n = counts[sy];
                Arrays.sort(row,0,n);
                for (int k=0; k+1<n; k+=2) {
                    float left = Math.max(0,row[k]), right = Math.min(width,row[k+1]);
                    if (right<=left) continue;
                    int a=(int)left, b=(int)right;
                    if (a==b) {
                        coverage[a]+=right-left;
                    } else {
                        coverage[a]+=a+1-left;
                        for (int x=a+1; x<b; x++) coverage[x]++;
                        if (b<width) coverage[b]+=right-b;
                    }
                }
            }
            float v = Math.min(GRID_H-1.001f,(y+.5f)/(3*scale));
            int base = (int)v*GRID_W;
            float mix = v-(int)v;
            for (int x=0; x<width; x++) {
                if (coverage[x]<=0) continue;
                int a = Math.min(alpha,(int)(coverage[x]*alpha/SAMPLES+.5f));
                int l = white;
                if (shape.light!=null) {
                    int ix = base+lightX[x];
                    float t = blendX[x];
                    byte[] f=shape.light;
                    float lo=(f[ix]&255)*(1-t)+(f[ix+1]&255)*t;
                    float hi=(f[ix+GRID_W]&255)*(1-t)+(f[ix+GRID_W+1]&255)*t;
                    l = (int)((lo+mix*(hi-lo))*white/255f+.5f);
                }
                int r=(br*(255-a)+l*a+127)/255;
                int g=(bgc*(255-a)+l*a+127)/255;
                int b=(bb*(255-a)+l*a+127)/255;
                pixels[y*width+x] = 0xff000000 | r<<16 | g<<8 | b;
            }
        }
    }
}
