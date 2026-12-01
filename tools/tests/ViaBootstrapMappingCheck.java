package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.data.MappingData;
import com.viaversion.viaversion.api.protocol.AbstractProtocol;
import com.viaversion.viaversion.api.protocol.packet.ClientboundPacketType;
import com.viaversion.viaversion.api.protocol.packet.ServerboundPacketType;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.protocol.ProtocolManagerImpl;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.security.Permission;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** Checks real asynchronous protocol registration, then an independent offline Via bootstrap. */
public final class ViaBootstrapMappingCheck {
    private static int assertions;

    public static void main(String[] args) {
        int exit = 0;
        try {
            System.setSecurityManager(new SecurityManager() {
                @Override public void checkPermission(Permission permission) { }
                @Override public void checkConnect(String host, int port) { throw new SecurityException("No sockets in bootstrap replay"); }
                @Override public void checkListen(int port) { throw new SecurityException("No listeners in bootstrap replay"); }
                @Override public void checkAccept(String host, int port) { throw new SecurityException("No accepts in bootstrap replay"); }
            });
            ViaClient.load(new File(args[0]), "mapping-bootstrap-check");
            require(ViaClient.ready(), "Actual offline bootstrap succeeds: " + ViaClient.problem());
            require(ViaOffhandProtocol.installed(), "Offhand observer is installed before READY");
            for (Class<?> type : new Class<?>[] {
                    ViaModernBlockProtocol.class, ViaModernEntityProtocol.class, ViaModernWorldProtocol.class }) {
                Field installed = type.getDeclaredField("installed");
                installed.setAccessible(true);
                require(installed.getBoolean(null), type.getSimpleName() + " is installed before READY");
            }
            for (int iteration = 0; iteration < 3; iteration++) delayedRegistration();
            System.out.println("PASS ViaBootstrapMappingCheck (" + assertions + " assertions; real async protocol registration; no sockets opened)");
        } catch (Throwable failure) {
            failure.printStackTrace();
            exit = 1;
        } finally {
            System.exit(exit);
        }
    }

    private static void delayedRegistration() throws Exception {
        final CountDownLatch started = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final WaitingManager manager = new WaitingManager();
        final DelayedProtocol protocol = new DelayedProtocol(started, release);
        final CountDownLatch returned = new CountDownLatch(1);
        final AtomicReference<Throwable> failure = new AtomicReference<Throwable>();
        Thread waiter = null;
        try {
            manager.registerProtocol(protocol, ProtocolVersion.v1_9, ProtocolVersion.v1_8);
            require(started.await(5, TimeUnit.SECONDS), "Real mapping loader starts asynchronously");
            require(!protocol.hasRegisteredClientbound(State.PLAY, 0x71), "registerProtocol returns before delayed registerPackets");
            waiter = new Thread(() -> {
                try { ViaClient.completeProtocolMappings(manager); }
                catch (Throwable thrown) { failure.set(thrown); }
                finally { returned.countDown(); }
            }, "mapping-completion-check");
            waiter.setDaemon(true);
            waiter.start();
            require(manager.waitEntered.await(5, TimeUnit.SECONDS), "Bootstrap joins the actual protocol's future");
            require(returned.getCount() == 1 && !protocol.hasRegisteredClientbound(State.PLAY, 0x71),
                    "Bootstrap cannot return or install a bridge before its mapping exists");
            release.countDown();
            require(returned.await(5, TimeUnit.SECONDS), "Bootstrap continues when mapping registration completes");
            require(failure.get() == null, "Mapping completion propagates no unexpected failure: " + failure.get());
            require(protocol.hasRegisteredClientbound(State.PLAY, 0x71), "Packet mappings exist after the bootstrap barrier");
            require(manager.getMappingLoaderFuture(DelayedProtocol.class).isDone(), "Actual mapping future completed");
        } finally {
            release.countDown();
            if (waiter != null) waiter.join(5000);
            manager.completeMappingDataLoading(DelayedProtocol.class);
            manager.checkForMappingCompletion(true);
        }
    }

    private static final class WaitingManager extends ProtocolManagerImpl {
        final CountDownLatch waitEntered = new CountDownLatch(1);
        @Override public void completeMappingDataLoading(Class<? extends com.viaversion.viaversion.api.protocol.Protocol> protocol) {
            waitEntered.countDown();
            super.completeMappingDataLoading(protocol);
        }
    }

    private static final class DelayedProtocol extends AbstractProtocol<ClientboundPacketType, ClientboundPacketType,
            ServerboundPacketType, ServerboundPacketType> {
        private final MappingData mappingData;

        DelayedProtocol(final CountDownLatch started, final CountDownLatch release) {
            mappingData = (MappingData) Proxy.newProxyInstance(MappingData.class.getClassLoader(),
                    new Class<?>[] { MappingData.class }, (proxy, method, arguments) -> {
                        if (method.getName().equals("load")) {
                            started.countDown();
                            if (!release.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Mapping test gate timed out");
                            return null;
                        }
                        if (method.getName().equals("toString")) return "DelayedMappingData";
                        if (method.getReturnType() == int.class) return 0;
                        if (method.getReturnType() == boolean.class) return false;
                        return null;
                    });
        }

        @Override public MappingData getMappingData() { return mappingData; }
        @Override protected void registerPackets() { registerClientbound(State.PLAY, 0x71, 0x72, wrapper -> { }); }
    }

    private static void require(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }
}
