package xyz.daikirai.gui.onyx.menu.splash.pixel;

import java.util.Arrays;
import static xyz.daikirai.gui.onyx.menu.splash.pixel.Motion.*;
import static xyz.daikirai.gui.onyx.menu.splash.pixel.Pigment.*;

/**
 * Pure Java 8 animation. One instance per renderer. Time always belongs to the caller.
 * No Minecraft, AWT, classpath assets, disk access or thread creation in this package.
 */
public final class PixelAnimation {
    public static final double PREVIEW_SECONDS=311.0/30;
    static final int W=512,H=640,CX=256,CY=400;
    private static final double BAR_START=177.3;
    private final Motion motion=new Motion();
    private final Pigment paint=new Pigment();
    private final Glow glow=new Glow();
    private final Sparks sparks=new Sparks();
    private final Contour path=new Contour(W,H,CX,CY);
    private final int[] ink=new int[W*H];
    private final double[] barPosition=new double[1];
    private final float[] footerAlpha;
    private final double size;
    private final boolean showAndroid;
    private double lastShape=-1;
    private int lastOpacity=-1,lastBar=-1;

    /** Pixels are opaque ARGB, top row first. Only upload again if revision changed. */
    public static final class Tile {
        public final int width,height;
        public final int[] pixels;
        public float left,top,drawWidth,drawHeight;
        public boolean visible;
        public int revision;
        private Tile(int width,int height) {
            this.width=width; this.height=height;
            pixels=new int[width*height];
        }
        private void place(double cx,double cy,double ox,double oy,double s) {
            left=(float)(cx-ox*s); top=(float)(cy-oy*s);
            drawWidth=(float)(width*s); drawHeight=(float)(height*s);
        }
    }
    public final Tile logo=new Tile(W,H);
    public final Tile signature=new Tile(288,96);
    public final Tile bar=new Tile(192,16);
    private final Tile[] tiles={logo,signature,bar};
    public Tile[] tiles() { return tiles; }

    public PixelAnimation() { this(1,true); }
    public PixelAnimation(double size,boolean showAndroid) {
        this.size=Double.isFinite(size)?Math.max(.5,Math.min(1.4,size)):1;
        this.showAndroid=showAndroid;
        Contour footer=new Contour(signature.width,signature.height,144,24);
        Signature.draw(footer);
        footer.fill();
        footerAlpha=footer.coverage;
    }
    /** Once the intro has played, continue the indeterminate bar until Forge closes. */
    public void render(double seconds,int width,int height) {
        double f=Math.max(0,seconds)*30;
        double scale=Math.min(width,height)/960.0*size;
        double cx=width*.5,cy=height*.5;
        logo.place(cx,cy,CX,CY,scale);
        logo.visible=true;
        // Anchor the wordmark to the bottom rather than shrinking the whole portrait frame.
        double margin=Math.min(height*.0432,83*scale);
        signature.place(cx,height-margin-56.32*scale,144,24,scale);
        bar.place(cx,cy+176*scale,96,8,scale);
        // Clock-based sampling caps raster work at 60 Hz without slowing down on missed frames.
        double frame=(f<=31 || f>=114)?0:Math.floor(f*2+1e-6)/2;
        if(lastShape!=frame) {
            drawLogo(frame);
            lastShape=frame;
            logo.revision++;
        }
        int opacity=(int)(255*Math.min(range(f,120.85,135.6),range(f,163.05,148.6))+.5);
        signature.visible=showAndroid && opacity>0;
        if(signature.visible && opacity!=lastOpacity) {
            for(int i=0;i<footerAlpha.length;i++) {
                int v=Math.min(255,(int)(footerAlpha[i]*opacity+.5));
                signature.pixels[i]=0xff000000|v*0x010101;
            }
            lastOpacity=opacity;
            signature.revision++;
        }
        bar.visible=f>BAR_START;
        if(bar.visible) updateBar(f);
    }

    private void drawLogo(double f) {
        int[] dst=logo.pixels;
        Arrays.fill(dst,0xff000000);
        motion.outline(path,f);
        paint.prepare(f);
        // Bounds of all poses. The wider area surrounding them is reserved for the halo.
        int x0=CX-84,x1=CX+105,y0=CY-216,y1=CY+94;
        for(int y=y0;y<y1;y++) {
            for(int x=x0;x<x1;x++) {
                int i=y*W+x;
                float a=path.coverage[i];
                ink[i]=a>0?blend(0,paint.colour(x+.5-CX,y+.5-CY),a):0;
            }
        }
        if(f>37.5 && f<95.5) glow.render(f,dst,ink,x0,y0,x1,y1);
        if(f>55 && f<114) sparks.draw(f,dst);
        for(int y=y0;y<y1;y++) {
            for(int x=x0;x<x1;x++) {
                int i=y*W+x;
                double a=path.coverage[i];
                dst[i]=0xff000000 | (ink[i]+blend(0,dst[i]&0xffffff,1-a));
            }
        }
        // The two effects work with RGB only. Set the alpha byte for clients using ARGB images.
        if(f>37.5 && f<114) for(int i=0;i<dst.length;i++) dst[i]|=0xff000000;
    }

    private void updateBar(double f) {
        double t=f<221.91?f-177.75:f<266.32?f-221.91:(f-266.32)%44.32;
        int sample=t>=29.55?60:(int)Math.floor(t*2);
        if(lastBar==sample && bar.revision>0) return;
        lastBar=sample;
        at(Keys.TRAILING,t,barPosition);
        double a=barPosition[0];
        at(Keys.LEADING,t,barPosition);
        double b=barPosition[0];
        double op=range(f,BAR_START,178);
        for(int y=0;y<16;y++) {
            double dy=y-7.5;
            for(int x=0;x<192;x++) {
                double dx=x+.5-11;
                double v=66*line(dx,dy,0,170);
                if(b>a) v+=(105-v)*line(dx,dy,a,b);
                bar.pixels[y*192+x]=0xff000000|((int)(v*op+.5)*0x10101);
            }
        }
        bar.revision++;
    }
    private static double line(double x,double y,double a,double b) {
        double r=Math.min(2.15,(b-a)*.5);
        double dx=Math.max(0,Math.max(a+r-x,x-b+r));
        return smooth(clamp(.5+(r-Math.sqrt(dx*dx+y*y))/2.9));
    }
}
