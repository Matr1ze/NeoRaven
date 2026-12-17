package xyz.daikirai.gui.onyx.menu.splash.pixel;

import java.util.Arrays;

/** Even-odd scan conversion. Horizontal coverage is analytic, vertical coverage is sampled. */
final class Contour {
    private static final int AA=8;
    private final int w, h, ox, oy;
    private final int[] counts;
    private final float[][] cuts;
    final float[] coverage;
    private double x,y,mx,my;
    private int top, bottom;

    Contour(int w,int h,int ox,int oy) {
        this.w=w; this.h=h; this.ox=ox; this.oy=oy;
        counts=new int[h*AA];
        cuts=new float[h*AA][8];
        coverage=new float[w*h];
        reset();
    }

    void reset() {
        if (bottom>top) {
            Arrays.fill(counts,top,bottom,0);
            Arrays.fill(coverage,top/AA*w,(bottom+AA-1)/AA*w,0);
        }
        top=h*AA;
        bottom=0;
    }

    void move(double a,double b) { x=mx=a; y=my=b; }
    void close() { line(mx,my); }
    void line(double a,double b) {
        double y0=(y+oy)*AA, y1=(b+oy)*AA;
        int from=Math.max(0,(int)Math.ceil(Math.min(y0,y1)-.5));
        int to=Math.min(h*AA,(int)Math.ceil(Math.max(y0,y1)-.5));
        if (to>from) {
            top=Math.min(top,from); bottom=Math.max(bottom,to);
            double slope=(a-x)/(y1-y0);
            for(int j=from;j<to;j++) {
                int i=counts[j]++;
                if(i==cuts[j].length) cuts[j]=Arrays.copyOf(cuts[j],i*2);
                cuts[j][i]=(float)(x+ox+(j+.5-y0)*slope);
            }
        }
        x=a; y=b;
    }
    void quad(double a,double b,double c,double d) {
        curve((x+2*a)/3,(y+2*b)/3,(c+2*a)/3,(d+2*b)/3,c,d);
    }
    void curve(double a,double b,double c,double d,double ex,double ey) {
        double sx=x,sy=y;
        int n=Math.max(5,(int)Math.ceil(3*Math.sqrt(Math.hypot(ex-x,ey-y))));
        for(int i=1;i<=n;i++) {
            double t=(double)i/n, u=1-t;
            line(u*u*u*sx+3*u*t*(u*a+t*c)+t*t*t*ex,
                 u*u*u*sy+3*u*t*(u*b+t*d)+t*t*t*ey);
        }
    }
    void fill() {
        for(int i=top;i<bottom;i++) {
            int count=counts[i], offset=(i/AA)*w;
            float[] row=cuts[i];
            Arrays.sort(row,0,count);
            for(int j=0;j+1<count;j+=2) {
                float l=Math.max(0,row[j]),r=Math.min(w,row[j+1]);
                if(l>=r) continue;
                int a=(int)l,b=(int)r;
                if (a==b) coverage[offset+a]+=(r-l)/AA;
                else {
                    coverage[offset+a]+=(a+1-l)/AA;
                    for(int k=a+1;k<b;k++) coverage[offset+k]+=1f/AA;
                    if(b<w) coverage[offset+b]+=(r-b)/AA;
                }
            }
        }
    }
}
