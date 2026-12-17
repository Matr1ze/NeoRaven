package xyz.daikirai.gui.onyx.menu.splash.pixel;

import java.util.Arrays;
import static xyz.daikirai.gui.onyx.menu.splash.pixel.PixelAnimation.*;
import static xyz.daikirai.gui.onyx.menu.splash.pixel.Motion.*;
import static xyz.daikirai.gui.onyx.menu.splash.pixel.Pigment.*;

/** Quarter-resolution separable bloom, plus three falloff lights. Buffers are reused. */
final class Glow {
    private static final int GW=W/4, GH=H/4, N=GW*GH;
    private static final double[] LOC={0,.17,.33,.53,.72,.91,1}, VALUE={1,.78,.43,.187,.075,.015,0};
    private static final float[] FALLOFF=new float[4097];
    static {
        for(int i=0;i<FALLOFF.length;i++)
            FALLOFF[i]=(float)sample(Math.sqrt(i/4096.),LOC,VALUE);
    }
    private final int[] light=new int[N],colours=new int[2];
    private final float[] channel=new float[N],temp=new float[N];
    private final float[] narrow=kernel(4.6/4),broad=kernel(17./4);
    private final double[] params=new double[6];

    private static float[] kernel(double sigma) {
        int r=(int)Math.ceil(sigma*3);
        float[] k=new float[r*2+1];
        float sum=0;
        for(int i=-r;i<=r;i++) sum+=k[i+r]=(float)Math.exp(-i*i/(2*sigma*sigma));
        for(int i=0;i<k.length;i++) k[i]/=sum;
        return k;
    }
    private void cloud(double cx,double cy,double radius,double strength,int colour) {
        cx=(cx+CX-2)*.25; cy=(cy+CY-2)*.25; radius*=.25;
        double factor=4096/(radius*radius);
        for(int y=Math.max(0,(int)(cy-radius));y<=Math.min(GH-1,cy+radius);y++) {
            double sy=(y-cy)*(y-cy)*factor;
            for(int x=Math.max(0,(int)(cx-radius));x<=Math.min(GW-1,cx+radius);x++) {
                int distance=(int)(sy+(x-cx)*(x-cx)*factor);
                if(distance>4096) continue;
                int i=y*GW+x;
                light[i]=screen(light[i],blend(0,colour,strength*FALLOFF[distance]));
            }
        }
    }
    private void blur(float[] k,int shift,double strength,int left,int right,int top,int bottom) {
        int radius=k.length/2;
        int x1=Math.max(radius,left-radius),x2=Math.min(GW-radius,right+radius);
        for(int y=top;y<bottom;y++) {
            for(int x=x1;x<x2;x++) {
                int i=y*GW+x;
                float value=0;
                for(int j=0;j<k.length;j++) value+=channel[i+j-radius]*k[j];
                temp[i]=value;
            }
        }
        for(int y=Math.max(0,top-radius);y<Math.min(GH,bottom+radius);y++) {
            int j0=Math.max(0,top-y+radius),j1=Math.min(k.length,bottom-y+radius);
            for(int x=x1;x<x2;x++) {
                int i=y*GW+x;
                float value=0;
                for(int j=j0;j<j1;j++) value+=temp[i+(j-radius)*GW]*k[j];
                light[i]=screen(light[i],((int)(value*strength+.5))<<shift);
            }
        }
    }
    void render(double f,int[] pixels,int[] ink,int x0,int y0,int x1,int y1) {
        at(Keys.RADIANCE,f,params);
        if(params[3]<=0) return;
        Arrays.fill(light,0);
        double x=params[0],y=params[1],r=params[2];
        double lift=range(f,46,51)*(1-range(f,85,90));
        palette(Keys.TINT,f,colours);
        for(int i=0;i<2;i++) {
            double dx=(2*i-1)*r*.122;
            cloud(x+dx,y-.49*dx,r*.885,params[3]*(.597+.159*lift),colours[i]);
        }
        cloud(x,y,1.24*r,params[3]*(.29+.034*lift),0xede9ff);
        int left=x0/4,top=y0/4,right=(x1+3)/4,bottom=(y1+3)/4;
        for(int shift=0;shift<=16;shift+=8) {
            Arrays.fill(channel,0);
            for(int j=y0;j<y1;j++) {
                int p=(j/4)*GW;
                for(int i=x0;i<x1;i++) channel[p+i/4]+=((ink[j*W+i]>>>shift)&255)/16f;
            }
            blur(broad,shift,params[4]*(1+.51*lift),left,right,top,bottom);
            blur(narrow,shift,params[5]*(1+.38*lift),left,right,top,bottom);
        }
        // Upsample only nonzero cells; far corners remain black.
        for(int j=0;j<GH-1;j++) {
            for(int i=0;i<GW-1;i++) {
                int k=j*GW+i, a=light[k],b=light[k+1],c=light[k+GW],d=light[k+GW+1];
                if((a|b|c|d)==0) continue;
                for(int row=0;row<4;row++) {
                    int lo=blend(a,c,(row+.5)/4),hi=blend(b,d,(row+.5)/4);
                    int p=(j*4+2+row)*W+i*4+2;
                    for(int z=0;z<4;z++) pixels[p+z]=blend(lo,hi,(z+.5)/4);
                }
            }
        }
    }
}
