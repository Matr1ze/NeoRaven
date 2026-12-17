package xyz.daikirai.gui.onyx.menu.splash.pixel;

import static xyz.daikirai.gui.onyx.menu.splash.pixel.Keys.*;

/** The timeline is expressed in fractional source frames and is independent of render FPS. */
final class Motion {
    static double clamp(double t) { return t<=0?0:t>=1?1:t; }
    static double range(double t,double a,double b) { return clamp((t-a)/(b-a)); }
    static double smooth(double u) { return u*u*(3-2*u); }
    static double mix(double a,double b,double t) { return a+(b-a)*t; }
    private static double slope(double[][] a,int j,int k) {
        return (a[j+1][k]-a[j][k])/(a[j+1][0]-a[j][0]);
    }
    private static double tangent(double[][] a,int j,int k) {
        if(j==0) return slope(a,0,k);
        if(j==a.length-1) return slope(a,j-1,k);
        double l=slope(a,j-1,k),r=slope(a,j,k);
        return l*r<=0?0:2*l*r/(l+r);
    }
    /** Piecewise cubic Hermite interpolation with no overshoot at reversals. */
    static void at(double[][] keys,double f,double[] out) {
        int j=0;
        while(j<keys.length-2 && f>keys[j+1][0]) j++;
        double[] a=keys[j],b=keys[j+1];
        double u=range(f,a[0],b[0]), scale=u*(1-u)*(b[0]-a[0]);
        for(int k=1;k<a.length;k++)
            out[k-1]=mix(a[k],b[k],smooth(u))+scale*((1-u)*tangent(keys,j,k)-u*tangent(keys,j+1,k));
    }

    private final double[] v=new double[20];
    private final double[] outer=new double[26], inner=new double[26];

    /** Evaluate a subsegment's endpoints and endpoint derivatives to obtain its cubic controls. */
    private static int trim(double[][] data,double from,double to,double size,double[] out) {
        int last=0;
        for(int i=(int)from;i<Math.ceil(to);i++) {
            double u=Math.max(0,from-i),v=Math.min(1,to-i);
            int j=3*i;
            for(int axis=0;axis<2;axis++) {
                double a=data[j][axis],b=data[j+1][axis],c=data[j+2][axis],d=data[j+3][axis];
                double x=3*(b-a), y=3*(a-2*b+c), z=-a+3*b-3*c+d;
                double start=a+u*(x+u*(y+u*z)), end=a+v*(x+v*(y+v*z));
                int idx=last+axis;
                out[idx]=size*start;
                out[idx+2]=size*(start+(v-u)*(x+u*(2*y+3*u*z))/3);
                out[idx+4]=size*(end-(v-u)*(x+v*(2*y+3*v*z))/3);
                out[idx+6]=size*end;
            }
            last+=6;
        }
        return last;
    }
    private void letter(Contour p,double f) {
        at(f<46?WITHDRAW:RETURNG,f,v);
        double s=v[5], l=v[4]*s, t=f<46?range(f,41,42):0;
        int a=trim(OUTER,v[0],v[2],s,outer), b=trim(INNER,v[1],v[3],s,inner);
        p.move(mix(l,outer[0],t),mix(-13.35*s,outer[1],t));
        p.line(outer[0],outer[1]);
        for(int i=2;i<a;i+=6) curve(p,outer,i);
        p.line(inner[b],inner[b+1]);
        for(int i=b-2;i>=4;i-=6)
            p.curve(inner[i],inner[i+1],inner[i-2],inner[i-1],inner[i-4],inner[i-3]);
        p.line(mix(Math.min(l,36.8*s),inner[0],t),mix(13.14*s,inner[1],t));
    }
    private static void curve(Contour p,double[] v,int i) {
        p.curve(v[i],v[i+1],v[i+2],v[i+3],v[i+4],v[i+5]);
    }
    private void star(Contour p,double f) {
        at(FLIGHT,f,v);
        double x=v[0],y=v[1],r=v[2],theta=Math.toRadians(v[3]);
        double h=1-v[4]*(1-.054*range(f,57,62)*(1-range(f,74,78)));
        double a=r*Math.cos(theta),b=r*Math.sin(theta);
        p.move(x+a,y+b);
        for(int i=0;i<4;i++) {
            p.curve(x+a*h,y+b*h,x-b*h,y+a*h,x-b,y+a);
            double old=a; a=-b; b=old;
        }
    }
    void outline(Contour p,double f) {
        p.reset();
        if(f<=45 || f>=86) letter(p,f);
        else if(f>=49 && f<=82.2) star(p,f);
        else {
            boolean landing=f>82.2;
            at(landing?LANDING:FOLD,f,v);
            p.move(v[0],v[1]);
            if(landing) p.line(v[2],v[3]);
            int j=landing?4:2;
            curve(p,v,j); p.line(v[j+6],v[j+7]); curve(p,v,j+8);
            if(landing) p.line(v[18],v[19]);
        }
        p.close(); p.fill();
    }
}
