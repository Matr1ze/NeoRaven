package xyz.daikirai.gui.onyx.menu.splash.dungeons;

import java.io.InputStream;
import java.util.concurrent.locks.LockSupport;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;

/** Optional audio. Device selection and decoding never run on the splash thread. */
public final class Chime implements Runnable {
    private final long origin;
    private volatile boolean cancelled;

    private Chime(long origin) { this.origin=origin; }

    public static Chime start(long origin) {
        Chime sound=new Chime(origin);
        Thread thread=new Thread(sound, "Dungeons splash sound");
        thread.setDaemon(true);
        thread.start();
        return sound;
    }

    public void stop() { cancelled=true; }

    @Override public void run() {
        Clip clip = null;
        try (InputStream in=Chime.class.getResourceAsStream("/assets/clickgui/splash/chime.pcm")) {
            if (in==null) return;
            byte[] pcm=new byte[32000*4*5];
            int n=0;
            while (!cancelled && n<pcm.length) {
                int read=in.read(pcm,n,pcm.length-n);
                if (read<0) break;
                n+=read;
            }
            if (cancelled) return;
            clip=AudioSystem.getClip();
            clip.open(new AudioFormat(32000,16,2,true,false),pcm,0,n-n%4);
            long offset=Math.max(0L,(System.nanoTime()-origin)/1000);
            if (cancelled || offset>=clip.getMicrosecondLength()) return;
            clip.setMicrosecondPosition(offset);
            clip.start();
            while (!cancelled && System.nanoTime()-origin<4400000000L) {
                LockSupport.parkNanos(10000000L);
            }
        } catch (Exception | LinkageError ex) {
            System.err.println("[DungeonsSplash] Audio unavailable: "+ex);
        } finally {
            if (clip!=null) clip.close();
        }
    }
}
