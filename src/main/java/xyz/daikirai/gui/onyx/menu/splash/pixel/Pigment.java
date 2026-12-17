package xyz.daikirai.gui.onyx.menu.splash.pixel;

import static xyz.daikirai.gui.onyx.menu.splash.pixel.Motion.*;
import static xyz.daikirai.gui.onyx.menu.splash.pixel.Keys.*;

/** Colour fields evaluated in design coordinates. All blending is in sRGB. */
final class Pigment {
    static int blend(int a,int b,double w) {
        if(w<=0) return a;
        if(w>=1) return b;
        int u=(int)(w*256+.5),v=256-u;
        return (((a&0xff00ff)*v+(b&0xff00ff)*u+0x800080)>>>8&0xff00ff)
             | (((a&0x00ff00)*v+(b&0x00ff00)*u+0x008000)>>>8&0x00ff00);
    }
    static int screen(int a,int b) {
        int r=((a>>16)&255),g=(a>>8)&255,l=a&255;
        r+=((255-r)*((b>>16)&255)+127)/255;
        g+=((255-g)*((b>>8)&255)+127)/255;
        l+=((255-l)*(b&255)+127)/255;
        return r<<16|g<<8|l;
    }
    static void palette(int[][] rows,double frame,int[] out) {
        int i=0;
        while(i<rows.length-2 && frame*10>rows[i+1][0]) i++;
        double u=range(frame*10,rows[i][0],rows[i+1][0]);
        for(int k=1;k<rows[i].length;k++) out[k-1]=blend(rows[i][k],rows[i+1][k],u);
    }
    static double sample(double t,double[] pos,double[] val) {
        int i=1;
        while(i<pos.length-1 && t>pos[i]) i++;
        return mix(val[i-1],val[i],range(t,pos[i-1],pos[i]));
    }

    private static final double[] TOP={0,.23,.5,.73,1}, BOTTOM={0,.19,.35,.51,.72,.86,1};
    private static final double[] WEST={0,.14,.29,.5,.68,.83,1}, EAST={0,.24,.48,.65,.84,1};
    private static final double[] WA={0,.72,1,1,1,.75,0}, EA={1,1,1,.96,.31,0};
    private static final double[] LOBE={0,.2,.55,1}, FADE={1,.96,.48,0};
    private static final double[][] FORM={{47,-7.5,-59,46},{48,-3.7,-77,30},{49,-1.3,-88.5,24.3}};
    private static final double[][] ROTATION={{47,0},{54,0},{57,-17},{63,-10},{68,0},{74,24},{76,44},{82.2,70}};
    private final int[] stops=new int[25];
    private final double[] values=new double[5];
    private boolean star;
    private double solid,cx,cy,cos,sin;

    void prepare(double f) {
        star=f>=47 && f<=82.2;
        if(star) {
            palette(SPECTRUM,f,stops);
            at(f<49?FORM:FLIGHT,f,values);
            cx=values[0]; cy=values[1]; double radius=values[2];
            at(ROTATION,f,values);
            double theta=Math.toRadians(values[0]);
            cos=Math.cos(theta)/radius; sin=Math.sin(theta)/radius;
        } else {
            solid=Math.max(1-range(f,31.6,38.25),range(f,93.7,98.5));
            if(solid<1) palette(RIBBON,f,stops);
        }
    }
    private int ramp(int start,double[] pos,double t) {
        int j=1;
        while(j<pos.length-1 && t>pos[j]) j++;
        return blend(stops[start+j-1],stops[start+j],range(t,pos[j-1],pos[j]));
    }
    private static int logo(double x,double y) {
        if(x>=0) return y< -18?0xf95e32:blend(0x3281f8,0x25844d,range(y,14.7+.757*x,15.9+.757*x));
        int upper=blend(0xf95e32,0xffb51b,range(y,14.4+.76667*x,15.6+.76667*x));
        return blend(upper,0x25844d,range(y,-15.6-.771875*x,-14.4-.771875*x));
    }
    private int flow(double x,double y) {
        int c=y<0?ramp(0,TOP,(x+62)/116):ramp(5,BOTTOM,(x+60)/120);
        if(x<0) {
            double u=(y+57)/114;
            c=blend(c,ramp(12,WEST,u),sample(u,WEST,WA)*range(x,-16,-45));
        } else if(y>=-27) {
            double u=(y+18)/76;
            c=blend(c,ramp(19,EAST,u),sample(u,EAST,EA)*(y<18?1:range(x,12,45)));
        }
        return c;
    }
    private int beam(int base,int i,double x,double y) {
        double d=x*x+y*y;
        return d>=1?base:blend(base,stops[i],sample(Math.sqrt(d),LOBE,FADE));
    }
    int colour(double x,double y) {
        if(!star) {
            int flat=logo(x,y);
            return solid>=1?flat:blend(flow(x,y),flat,solid);
        }
        double a=(x-cx)*cos+(y-cy)*sin,b=(y-cy)*cos-(x-cx)*sin;
        double u=clamp(.5+(.61566148*a-.78801075*b)/1.38);
        int c=u<.5?blend(stops[0],stops[1],2*u):blend(stops[1],stops[2],2*u-1);
        c=beam(c,3,a,b+1); c=beam(c,4,a-1,b);
        c=beam(c,5,a,b-1); return beam(c,6,a+1,b);
    }
}
