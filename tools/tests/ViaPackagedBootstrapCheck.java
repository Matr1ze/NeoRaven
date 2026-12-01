package xyz.daikirai.via.modern;

import com.viaversion.viaaprilfools.api.AprilFoolsProtocolVersion;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.ProtocolManager;
import com.viaversion.viaversion.api.protocol.ProtocolPathEntry;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import java.io.File;
import java.net.URL;
import java.security.Permission;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Loads the actual shaded artifact, with no loose Via jars or project classes to mask missing classes. */
public final class ViaPackagedBootstrapCheck {
    private static int assertions;

    public static void main(String[] args) {
        int exit = 0;
        try {
            if (args.length != 2) throw new IllegalArgumentException("Expected configuration directory and packaged jar");
            File artifact = new File(args[1]).getCanonicalFile();
            packaged(artifact, ViaClient.class);
            packaged(artifact, Via.class);
            packaged(artifact, com.viaversion.viabackwards.ViaBackwardsPlatformImpl.class);
            packaged(artifact, com.viaversion.viarewind.ViaRewindPlatformImpl.class);
            packaged(artifact, net.raphimc.vialegacy.ViaLegacyPlatformImpl.class);
            packaged(artifact, com.viaversion.viaaprilfools.ViaAprilFoolsPlatformImpl.class);

            System.setSecurityManager(new SecurityManager() {
                @Override public void checkPermission(Permission permission) { }
                @Override public void checkConnect(String host, int port) { throw new SecurityException("No sockets in packaged bootstrap check"); }
                @Override public void checkListen(int port) { throw new SecurityException("No listeners in packaged bootstrap check"); }
                @Override public void checkAccept(String host, int port) { throw new SecurityException("No accepts in packaged bootstrap check"); }
            });
            // This calls the production ViaBackwards/Rewind/Legacy/AprilFools initialization and its mapping barrier.
            ViaClient.load(new File(args[0]), "packaged-bootstrap-check");
            require(ViaClient.ready(), "Packaged ViaClient reaches READY: " + ViaClient.problem());

            ProtocolManager manager = Via.getManager().getProtocolManager();
            int completed = 0;
            for (Protocol<?, ?, ?, ?> protocol : manager.getProtocols()) {
                packaged(artifact, protocol.getClass());
                CompletableFuture<Void> future = manager.getMappingLoaderFuture(protocol.getClass());
                if (future != null) {
                    require(future.isDone(), "Mapping future completed before READY: " + protocol.getClass().getName());
                    require(!future.isCompletedExceptionally(), "Mapping future succeeded: " + protocol.getClass().getName());
                    completed++;
                }
            }
            require(completed > 0 || manager.hasLoadedMappings(), "Mapping loading completed or has tracked completed futures");
            path(artifact, manager, ProtocolVersion.v1_9);
            path(artifact, manager, ProtocolVersion.v26_3);
            require(!AprilFoolsProtocolVersion.PROTOCOLS.isEmpty(), "AprilFools versions are registered");
            for (ProtocolVersion version : AprilFoolsProtocolVersion.PROTOCOLS) path(artifact, manager, version);
            require(ViaOffhandProtocol.installed(), "Offhand bridge is installed before READY");
            for (Class<?> type : new Class<?>[] {ViaModernBlockProtocol.class, ViaModernEntityProtocol.class,
                    ViaModernSoundProtocol.class, ViaModernWorldProtocol.class}) {
                java.lang.reflect.Field installed = type.getDeclaredField("installed");
                installed.setAccessible(true);
                require(installed.getBoolean(null), type.getSimpleName() + " is installed before READY");
            }
            System.out.println("PASS ViaPackagedBootstrapCheck (" + assertions + " assertions; "
                    + manager.getProtocols().size() + " registered protocols; shaded artifact only; no sockets opened)");
        } catch (Throwable failure) {
            failure.printStackTrace();
            exit = 1;
        } finally {
            System.exit(exit);
        }
    }

    private static void path(File artifact, ProtocolManager manager, ProtocolVersion target) throws Exception {
        List<ProtocolPathEntry> path = manager.getProtocolPath(ProtocolVersion.v1_8, target);
        require(path != null && !path.isEmpty(), "1.8 translation path exists for " + target.getName());
        for (ProtocolPathEntry entry : path) {
            packaged(artifact, entry.protocol().getClass());
            manager.completeMappingDataLoading(entry.protocol().getClass());
        }
    }

    private static void packaged(File artifact, Class<?> type) throws Exception {
        URL location = type.getProtectionDomain().getCodeSource().getLocation();
        File actual = new File(location.toURI()).getCanonicalFile();
        require(artifact.equals(actual), type.getName() + " came from " + actual + ", expected " + artifact);
    }

    private static void require(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }
}
