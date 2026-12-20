package xyz.daikirai.render.victory;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.client.audio.ISound.AttenuationType;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.INetHandler;
import net.minecraft.network.NetworkManager;
import net.minecraft.util.ResourceLocation;

public final class VictoryPlayback {
   private static final Minecraft MC = Minecraft.func_71410_x();
   private static final ResourceLocation MUSIC = new ResourceLocation("clickgui", "victory");
   private static final ResourceLocation ECLIPSE = new ResourceLocation("clickgui", "victory_eclipse");
   private static volatile VictoryPlayback active;
   private static ISound protectedTrack;
   private final NetHandlerPlayClient connection = MC.func_147114_u();
   private final VictoryScene scene;
   private final long start;
   private VictoryPlayback.Track sound;
   private volatile boolean waitEnabled;
   private volatile boolean kickDeferred;
   private boolean transferred;
   private boolean interrupted;

   public VictoryPlayback(VictoryScene scene, boolean waitEnabled, long start) {
      this.scene = scene;
      this.start = start;
      this.waitEnabled = waitEnabled;
      this.sound = new VictoryPlayback.Track(MUSIC, start, 19.0);
      MC.func_147118_V().func_147682_a(this.sound);
      active = this;
   }

   public boolean canRestart() {
      return !this.kickDeferred && !this.interrupted && !this.transferred;
   }

   public void enterEclipse(long now) {
      this.sound.fadeOut(now);
      this.sound = new VictoryPlayback.Track(ECLIPSE, now, 37.0);
      MC.func_147118_V().func_147682_a(this.sound);
   }

   private boolean canWait() {
      return this.waitEnabled && System.nanoTime() - this.start >= 8000000000L;
   }

   public static void beforeTransfer(INetHandler handler) {
      VictoryPlayback playback = active;
      if (playback != null && handler == playback.connection && !playback.interrupted) {
         if (!playback.canWait()) {
            playback.interrupted = true;
         } else {
            playback.transferred = true;
            playback.scene.prepareTransfer();
         }
      }
   }

   public boolean continuing() {
      return this.transferred && !this.interrupted && this.connection == MC.func_147114_u();
   }

   public static void stopWorldSounds(SoundHandler handler, boolean changingWorld) {
      VictoryPlayback playback = active;
      if (changingWorld && playback != null && playback.continuing()) {
         protectedTrack = playback.sound;
      }

      try {
         handler.func_147690_c();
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
         playback.kickDeferred = true;
      }
   }

   public static boolean deferKick(NetworkManager manager) {
      VictoryPlayback playback = active;
      return playback != null && playback.kickDeferred && playback.connection == MC.func_147114_u() && playback.connection.func_147298_b() == manager;
   }

   public boolean shouldFinish(boolean waitForMusic, boolean sceneFinished, long now) {
      if (this.connection == MC.func_147114_u() && !this.interrupted) {
         boolean waiting = this.transferred || this.kickDeferred;
         if (!waitForMusic && waiting) {
            return true;
         } else {
            this.waitEnabled = waitForMusic;
            boolean playing = !this.sound.func_147667_k() && MC.func_147118_V().func_147692_c(this.sound);
            if (!playing && now - this.sound.started > 500000000L) {
               this.waitEnabled = false;
               return sceneFinished || waiting;
            } else {
               return sceneFinished && (!playing || (now - this.sound.started) * 1.0E-9 >= this.sound.duration + 1.0);
            }
         }
      } else {
         return true;
      }
   }

   public void finish() {
      if (active == this) {
         active = null;
         this.sound.fadeOut(System.nanoTime());
      }
   }

   static final class Track extends MovingSound {
      private static final double CROSSFADE = 0.65;
      private static final double END_FADE = 1.1;
      private final long started;
      private final double duration;
      private long fadeStarted;

      Track(ResourceLocation resource, long started, double duration) {
         super(resource);
         this.started = started;
         this.duration = duration;
         this.field_147666_i = AttenuationType.NONE;
         this.field_147662_b = 0.001F;
      }

      void fadeOut(long now) {
         if (this.fadeStarted == 0L) {
            this.fadeStarted = now;
         }
      }

      public void func_73660_a() {
         long now = System.nanoTime();
         double elapsed = (now - this.started) * 1.0E-9;
         double gain = VictoryScene.smooth(0.0, 0.65, elapsed) * (1.0 - VictoryScene.smooth(this.duration - 1.1, this.duration, elapsed));
         if (this.fadeStarted != 0L) {
            gain *= 1.0 - VictoryScene.smooth(0.0, 0.65, (now - this.fadeStarted) * 1.0E-9);
         }

         this.field_147662_b = (float)gain;
         this.field_147668_j = gain == 0.0 && (elapsed >= this.duration || this.fadeStarted != 0L);
      }
   }
}
