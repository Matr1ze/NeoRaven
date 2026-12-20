package xyz.daikirai.via.modern.platform;

import com.viaversion.viabackwards.protocol.v1_21_2to1_21.storage.PlayerStorage;
import com.viaversion.viabackwards.protocol.v1_21_2to1_21.task.PlayerPacketsTickTask;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.platform.PlatformTask;
import com.viaversion.viaversion.connection.StorableObjectTask;
import com.viaversion.viaversion.platform.UserConnectionViaVersionPlatform;
import java.io.File;
import java.util.logging.Logger;
import xyz.daikirai.via.modern.ViaNativePlayerState;

public final class NeoRavenViaPlatform extends UserConnectionViaVersionPlatform {
   private static volatile String version = "dev";
   private volatile NeoRavenViaPlatform.ClientTickTask playerPacketsTick;

   public NeoRavenViaPlatform(File folder, String clientVersion) {
      super(folder);
      if (clientVersion != null) {
         version = clientVersion;
      }
   }

   @Override
   public PlatformTask<?> runRepeatingSync(Runnable runnable, long period) {
      if (runnable instanceof PlayerPacketsTickTask && period == 1L) {
         NeoRavenViaPlatform.ClientTickTask previous = this.playerPacketsTick;
         if (previous != null) {
            previous.cancel();
         }

         NeoRavenViaPlatform.ClientTickTask task = new NeoRavenViaPlatform.ClientTickTask(
            new NeoRavenViaPlatform.NativePlayerPacketsTickTask((PlayerPacketsTickTask)runnable)
         );
         this.playerPacketsTick = task;
         this.getLogger().info("Modern player packet ticks follow the native client tick boundary");
         return task;
      } else {
         return super.runRepeatingSync(runnable, period);
      }
   }

   public void onClientTickEnd() {
      NeoRavenViaPlatform.ClientTickTask task = this.playerPacketsTick;
      if (task != null) {
         task.run();
      }
   }

   @Override
   public Logger createLogger(String name) {
      return new JulToLog4j(name);
   }

   @Override
   public String getPlatformName() {
      return "NeoRaven";
   }

   @Override
   public String getPlatformVersion() {
      return version;
   }

   private static final class ClientTickTask implements PlatformTask<Runnable> {
      private final Runnable runnable;
      private volatile boolean cancelled;

      private ClientTickTask(Runnable runnable) {
         this.runnable = runnable;
      }

      private void run() {
         if (!this.cancelled) {
            this.runnable.run();
         }
      }

      @Override
      public void cancel() {
         this.cancelled = true;
      }
   }

   private static final class NativePlayerPacketsTickTask extends StorableObjectTask<PlayerStorage> {
      private final PlayerPacketsTickTask fallback;

      private NativePlayerPacketsTickTask(PlayerPacketsTickTask fallback) {
         super(PlayerStorage.class);
         this.fallback = fallback;
      }

      public void run(UserConnection connection, PlayerStorage player) {
         if (!ViaNativePlayerState.finishTick(connection, player)) {
            this.fallback.run(connection, player);
         }
      }
   }
}
