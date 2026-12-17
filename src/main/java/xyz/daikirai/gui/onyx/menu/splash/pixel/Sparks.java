package xyz.daikirai.gui.onyx.menu.splash.pixel;

import static xyz.daikirai.gui.onyx.menu.splash.pixel.Motion.*;
import static xyz.daikirai.gui.onyx.menu.splash.pixel.Pigment.*;
import static xyz.daikirai.gui.onyx.menu.splash.pixel.PixelAnimation.*;

/** Explicit trajectories keep the preview and the Forge render identical. */
final class Sparks {
    private final double[][] tracks=new double[Keys.DUST.length+Keys.SPRAY.length][9];
    Sparks() {
        for(int i=0;i<Keys.DUST.length;i++) {
            double[] p=Keys.DUST[i];
            double age=5.1-i%4*.65;
            init(i,61-age,p[4]+age,age,4,p[0],p[1],p[2],p[3],2.61+i%3*.34,.48+i%4*.052,11.4);
        }
        for(int i=0;i<Keys.SPRAY.length;i++) {
            double[] p=Keys.SPRAY[i];
            init(i+Keys.DUST.length,p[0],13+i*17%12,(i<27?85:i<47?90:94)-p[0],5,
                p[1],p[2],p[3],p[4],1.66+(i*31%14)*.088,.37+i*33%17*.017,7.2);
        }
    }
    private void init(int i,double birth,double life,double age,double dt,double x,double y,
                      double vx,double vy,double radius,double power,double k) {
        double drift=1-Math.exp(-age/k);
        double s=1/(1-Math.exp(-(age+dt)/k)-drift);
        double[] t=tracks[i];
        t[0]=birth; t[1]=life; t[2]=x-vx*s*drift; t[3]=y-vy*s*drift;
        t[4]=vx*s; t[5]=vy*s; t[6]=radius; t[7]=power; t[8]=k;
    }
    void draw(double f,int[] pixels) {
        for(double[] t:tracks) {
            double age=f-t[0],u=age/t[1];
            if(u<=0 || u>=1) continue;
            double d=1-Math.exp(-age/t[8]);
            double cx=CX+t[2]+t[4]*d,cy=CY+t[3]+t[5]*d;
            double r=t[6]*(.94+.17*smooth(range(age,0,3)))*(1-.62*u);
            double power=t[7]*smooth(range(age,0,3.2))*(1-smooth(range(u,.58,1)));
            for(int y=Math.max(0,(int)(cy-r));y<Math.min(H,cy+r);y++) {
                for(int x=Math.max(0,(int)(cx-r));x<Math.min(W,cx+r);x++) {
                    double dx=x+.5-cx,dy=y+.5-cy;
                    double z=Math.sqrt(dx*dx+dy*dy)/r;
                    if(z>=1) continue;
                    double a=z<.27?1-.07*z/.27:z<.55?.93-1.5*(z-.27):.51*(1-z)/.45;
                    int i=y*W+x;
                    pixels[i]=screen(pixels[i],blend(0,blend(0xffffff,0xbedaff,z),a*power));
                }
            }
        }
    }
}
