package xyz.daikirai.render.victory;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.INetHandler;
import net.minecraft.network.NetworkManager;
import net.minecraft.util.ResourceLocation;

/** Post-match wait belongs to the presentation. All world updates and replies stay live. */
public final class VictoryPlayback {
    private static final Minecraft MC = Minecraft.getMinecraft();
    private static final ResourceLocation MUSIC = new ResourceLocation("clickgui", "victory");
    private static final ResourceLocation ECLIPSE = new ResourceLocation("clickgui", "victory_eclipse");
    private static volatile VictoryPlayback active;
    private static ISound protectedTrack;
    private final NetHandlerPlayClient connection;
    private final VictoryScene scene;
    private final long start;
    private Track sound;
    private volatile boolean waitEnabled;
    private volatile boolean kickDeferred;
    private boolean transferred;
    private boolean interrupted;

    public VictoryPlayback(VictoryScene scene, boolean waitEnabled, long start) {
        this.connection = MC.getNetHandler();
        this.scene = scene;
        this.start = start;
        this.waitEnabled = waitEnabled;
        sound = new Track(MUSIC, start, VictoryScene.DURATION);
        MC.getSoundHandler().playSound(sound);
        active = this;
    }

    public boolean canRestart() {
        return !kickDeferred && !interrupted && !transferred;
    }

    public void enterEclipse(long now) {
        sound.fadeOut(now);
        sound = new Track(ECLIPSE, now, EclipseSky.DURATION);
        MC.getSoundHandler().playSound(sound);
    }

    private boolean canWait() {
        return waitEnabled && System.nanoTime() - start >= 8_000_000_000L;
    }

    /** Called after vanilla has switched onto the client thread, before changing the player. */
    public static void beforeTransfer(INetHandler handler) {
        VictoryPlayback playback = active;
        if (playback == null || handler != playback.connection || playback.interrupted) return;
        if (!playback.canWait()) {
            playback.interrupted = true;
            return;
        }
        playback.transferred = true;
        playback.scene.prepareTransfer();
    }

    public boolean continuing() {
        return transferred && !interrupted && connection == MC.getNetHandler();
    }

    public static void stopWorldSounds(SoundHandler handler, boolean changingWorld) {
        VictoryPlayback playback = active;
        if (changingWorld && playback != null && playback.continuing()) {
            protectedTrack = playback.sound;
        }
        try {
            handler.stopSounds();
        } finally {
            protectedTrack = null;
        }
    }

    public static ISound protectedTrack() {
        return protectedTrack;
    }

    public static void disconnected(INetHandler handler) {
        VictoryPlayback playback = active;
        if (playback != null && playback.connection == handler && playback.canWait()) {
            // Only the local disconnect screen waits. Vanilla closes the channel immediately.
            playback.kickDeferred = true;
        }
    }

    public static boolean deferKick(NetworkManager manager) {
        VictoryPlayback playback = active;
        return playback != null && playback.kickDeferred && playback.connection == MC.getNetHandler()
                && playback.connection.getNetworkManager() == manager;
    }

    public boolean shouldFinish(boolean waitForMusic, boolean sceneFinished, long now) {
        if (connection != MC.getNetHandler() || interrupted) return true;
        boolean waiting = transferred || kickDeferred;
        if (!waitForMusic && waiting) return true;
        waitEnabled = waitForMusic;
        boolean playing = !sound.isDonePlaying() && MC.getSoundHandler().isSoundPlaying(sound);
        if (!playing && now - sound.started > 500_000_000L) {
            waitEnabled = false;
            return sceneFinished || waiting;
        }
        return sceneFinished && (!playing || (now - sound.started) * 1e-9 >= sound.duration + 1);
    }

    public void finish() {
        if (active != this) return;
        active = null;
        sound.fadeOut(System.nanoTime());
    }

    /** Non-positional score with a moving gain, driven by Minecraft's sound tick. */
    private static final class Track extends MovingSound {
        private static final double CROSSFADE = .65;
        private static final double END_FADE = 1.1;
        private final long started;
        private final double duration;
        private long fadeStarted;

        Track(ResourceLocation resource, long started, double duration) {
            super(resource);
            this.started = started;
            this.duration = duration;
            attenuationType = AttenuationType.NONE;
            // SoundManager skips starting sources whose initial gain is exactly zero.
            volume = .001F;
        }

        void fadeOut(long now) {
            if (fadeStarted == 0) fadeStarted = now;
        }

        @Override public void update() {
            long now = System.nanoTime();
            double elapsed = (now - started) * 1e-9;
            double gain = VictoryScene.smooth(0, CROSSFADE, elapsed)
                    * (1 - VictoryScene.smooth(duration - END_FADE, duration, elapsed));
            if (fadeStarted != 0) {
                gain *= 1 - VictoryScene.smooth(0, CROSSFADE, (now - fadeStarted) * 1e-9);
            }
            volume = (float) gain;
            donePlaying = gain == 0 && (elapsed >= duration || fadeStarted != 0);
        }
    }
}
