package xyz.daikirai.via.modern.platform;

import xyz.daikirai.via.modern.ViaNativePlayerState;
import com.viaversion.viabackwards.protocol.v1_21_2to1_21.storage.PlayerStorage;
import com.viaversion.viabackwards.protocol.v1_21_2to1_21.task.PlayerPacketsTickTask;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.platform.PlatformTask;
import com.viaversion.viaversion.connection.StorableObjectTask;
import com.viaversion.viaversion.platform.UserConnectionViaVersionPlatform;

import java.io.File;
import java.util.logging.Logger;

/**
 * The ViaVersion platform for this client: one translated connection per server connection, all
 * client side. Configs live in the folder given (config/NeoRaven/via). Custom payloads and connection
 * details are never sent, so the server is not told that translation happens here.
 */
public final class NeoRavenViaPlatform extends UserConnectionViaVersionPlatform {
    private static volatile String version = "dev";
    private volatile ClientTickTask playerPacketsTick;

    public NeoRavenViaPlatform(File folder, String clientVersion) {
        super(folder);
        if (clientVersion != null) version = clientVersion;
    }

    @Override
    public PlatformTask<?> runRepeatingSync(Runnable runnable, long period) {
        if (runnable instanceof PlayerPacketsTickTask && period == 1) {
            ClientTickTask previous = playerPacketsTick;
            if (previous != null) previous.cancel();
            ClientTickTask task = new ClientTickTask(new NativePlayerPacketsTickTask((PlayerPacketsTickTask) runnable));
            playerPacketsTick = task;
            getLogger().info("Modern player packet ticks follow the native client tick boundary");
            return task;
        }
        return super.runRepeatingSync(runnable, period);
    }

    /** Called after Minecraft has submitted this tick's packets to the channel event loop. */
    public void onClientTickEnd() {
        ClientTickTask task = playerPacketsTick;
        if (task != null) task.run();
    }

    private static final class NativePlayerPacketsTickTask extends StorableObjectTask<PlayerStorage> {
        private final PlayerPacketsTickTask fallback;

        private NativePlayerPacketsTickTask(PlayerPacketsTickTask fallback) {
            super(PlayerStorage.class);
            this.fallback = fallback;
        }

        @Override
        public void run(UserConnection connection, PlayerStorage player) {
            if (!ViaNativePlayerState.finishTick(connection, player)) fallback.run(connection, player);
        }
    }

    private static final class ClientTickTask implements PlatformTask<Runnable> {
        private final Runnable runnable;
        private volatile boolean cancelled;

        private ClientTickTask(Runnable runnable) {
            this.runnable = runnable;
        }

        private void run() {
            if (!cancelled) runnable.run();
        }

        @Override
        public void cancel() {
            cancelled = true;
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
}
