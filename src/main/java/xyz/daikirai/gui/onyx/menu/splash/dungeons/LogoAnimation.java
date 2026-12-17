package xyz.daikirai.gui.onyx.menu.splash.dungeons;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

/**
 * Java 8 animation, independent of Forge, OpenGL and AWT.
 * One instance per renderer. All times in seconds. pixels() is a reusable
 * opaque ARGB rectangle. Centre it over a full screen of background().
 */
public final class LogoAnimation {
    public static final int FPS = 30, FRAMES = 130;
    public static final double DURATION = FRAMES / (double)FPS;
    public static final double FADE_SECONDS = 5.0 / FPS;
    private static final int[] INTRO = {0,0,8,43,92,158,219,255};
    private static final int[] OUTRO = {255,228,189,124,46,0};
    private static final int[] SUBTITLE = {7,70,147,221,255};
    private final Outline[] poses = new Outline[85];
    private final Outline studios = Wordmark.studios();
    private int width, height, background;
    private int[] pixels;
    private Rasterizer raster;
    private int lastPose=-1, lastAlpha=-1, lastLight=-1;

    public LogoAnimation() throws IOException {
        InputStream raw = LogoAnimation.class.getResourceAsStream("/assets/clickgui/splash/motion.bin");
        if (raw==null) throw new IOException("Missing /assets/clickgui/splash/motion.bin");
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(raw))) {
            if (in.readInt()!=0x44535631 || in.readUnsignedByte()!=70)
                throw new IOException("Unknown motion format");
            for (int i=0; i<70; i++) {
                int frame=in.readUnsignedByte(), count=in.readUnsignedByte();
                if (frame>83 || count==0 || poses[frame]!=null) throw new IOException("Invalid pose");
                Outline path = new Outline();
                for (int j=0; j<count; j++) {
                    int n=in.readUnsignedShort();
                    if (n<3 || n>4096) throw new IOException("Invalid contour");
                    for (int k=0; k<n; k++) {
                        double x=256+in.readUnsignedShort()/16.0, y=248+in.readUnsignedShort()/16.0;
                        if (k==0) path.move(x,y);
                        else path.line(x,y);
                    }
                    path.close();
                }
                path.light = new byte[Rasterizer.GRID_W * Rasterizer.GRID_H];
                in.readFully(path.light);
                poses[frame] = path;
            }
        }
        if (poses[7]==null) throw new IOException("Missing opening pose");
        for (int i=0; i<7; i++) poses[i]=poses[7];
        for (int i=8; i<84; i++) if (poses[i]==null) poses[i]=poses[i-1];
        poses[84]=Wordmark.mojang();
    }

    /** Use the original timing, including the final fade and black frame. */
    public boolean render(double seconds, int screenWidth, int screenHeight) {
        int frame = frameAt(seconds);
        int brightness = frame<7 ? INTRO[frame] : (frame<124 ? 255 : OUTRO[frame-124]);
        return draw(frame, brightness, screenWidth, screenHeight);
    }

    /**
     * Hold the completed logo while Forge is busy. Use a negative ending time
     * until Forge signals completion, then pass seconds since that signal.
     * Returns true only when the texture needs updating.
     */
    public boolean renderLoading(double elapsed, double ending, int screenWidth, int screenHeight) {
        // Freeze the current pose if startup completes during the animation.
        int frame=frameAt(elapsed-Math.max(0,ending));
        int level=frame<7 ? INTRO[frame] : 255;
        if (ending>=0) level=level*OUTRO[Math.min(5,frameAt(ending))]/255;
        return draw(frame,level,screenWidth,screenHeight);
    }

    private static int frameAt(double seconds) {
        return Math.min(FRAMES-1,Math.max(0,(int)(seconds*FPS+1e-6)));
    }

    private boolean draw(int frame, int light, int w, int h) {
        int unit = Math.max(16,Math.min(96,(int)Math.ceil(fit(w,h)*32)));
        int number = frame<9 ? 7 : (frame>=57 && frame<64 ? 57 : Math.min(frame,84));
        int alpha = frame<77 ? 0 : SUBTITLE[Math.min(4,frame-77)];
        if (width!=24*unit) {
            width=24*unit;
            height=7*unit;
            pixels=new int[width*height];
            raster=new Rasterizer(width);
        } else if (number==lastPose && alpha==lastAlpha && light==lastLight) {
            return false;
        }
        // BT.709 reference red, measured from the background.
        int r=(241*light+127)/255, g=(49*light+127)/255, b=(61*light+127)/255;
        background=0xff000000 | r<<16 | g<<8 | b;
        Arrays.fill(pixels, background);
        if (light>0) {
            raster.paint(pixels,poses[number],background,light,255);
            raster.paint(pixels,studios,background,light,alpha);
        }
        lastPose=number;
        lastAlpha=alpha;
        lastLight=light;
        return true;
    }

    /** Scale the 16:9 design canvas uniformly, extending only the red background. */
    public static double fit(int width, int height) {
        return Math.min(width/1280.0,height/720.0);
    }
    public int width() { return width; }
    public int height() { return height; }
    public int background() { return background; }
    public int[] pixels() { return pixels; }
}
