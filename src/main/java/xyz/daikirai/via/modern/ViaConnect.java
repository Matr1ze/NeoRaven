package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import xyz.daikirai.mixin.via.client.IAccessorGuiConnecting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.NetworkManager;

import java.net.InetAddress;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Decides, per connection, which version to join with, and carries that decision to the Netty
 * pipeline. The connecting screen and the server list ping each build their connection on their
 * own thread through {@link NetworkManager#createNetworkManagerAndConnect}; the version travels
 * there in a thread local, is tied to the new NetworkManager the moment it exists, and is read
 * back when its channel is initialized. Nothing is stored on Minecraft's own classes.
 * <p>
 * Deciding ({@code decide*}) and opening ({@link #open}) are separate steps, so a server that is
 * down or refuses the connection is an ordinary connection error and never looks like a failure
 * of the translation itself (see ViaHooks).
 */
public final class ViaConnect {
    private ViaConnect() { }

    /** How long a connection waits for ViaVersion to finish loading at startup. */
    private static final long LOAD_WAIT_MS = 20_000L;
    private static final int DETECT_TIMEOUT_MS = 4_000;

    /** A connection the connecting screen is about to open. */
    private static final class Pending {
        final Object screen;
        final String host;
        final int port;
        final ServerData data;
        final String key;

        Pending(Object screen, String host, int port, ServerData data, String key) {
            this.screen = screen;
            this.host = host;
            this.port = port;
            this.data = data;
            this.key = key;
        }
    }

    private static volatile ServerData noted;
    private static volatile Pending pending;
    /** The connecting screen whose connection was decided last (for its cancel flag). */
    private static volatile Object deciding;
    private static volatile boolean forcedSet;
    private static volatile ProtocolVersion forced;
    private static final ThreadLocal<ProtocolVersion> NEXT = new ThreadLocal<>();
    private static final Map<NetworkManager, ProtocolVersion> BOUND = Collections.synchronizedMap(new WeakHashMap<>());
    /** How each server list entry was last pinged: AUTO, NATIVE or a version name. */
    private static final Map<ServerData, String> PING_MODE = Collections.synchronizedMap(new WeakHashMap<>());

    /** What the connecting screen shows under its title; null when there is nothing to say. */
    public static volatile String stage;
    /** The version the connection being opened uses (null: plain 1.8). */
    public static volatile ProtocolVersion connecting;

    // ------------------------------------------------------------------ connecting screen

    /** The connecting screen was built for this server entry (called before it starts connecting). */
    public static void noteServerData(ServerData data) {
        noted = data;
    }

    /** The connecting screen starts connecting to host:port (after SRV lookup), on the client thread. */
    public static void prepare(Object screen, String host, int port) {
        ServerData data = noted;
        noted = null;
        String key = ViaSettings.key(data != null ? data.serverIP : host + ":" + port);
        pending = new Pending(screen, host, port, data, key);
        stage = null;
        connecting = null;
    }

    /** The next connection uses this version whatever the settings say (a server transfer keeps its version). */
    public static void forceNextTarget(ProtocolVersion target) {
        forced = target;
        forcedSet = true;
    }

    /**
     * Decides the version for the connecting screen's connection, on its connector thread. May
     * wait for ViaVersion to finish loading or ping the server first.
     *
     * @return the version to translate to, or null for plain 1.8
     */
    static ProtocolVersion decideForScreen(InetAddress address, int port) {
        Pending p = pending;
        pending = null;
        deciding = p != null ? p.screen : null;
        ProtocolVersion target = targetForScreen(p, address, port);
        connecting = target;
        stage = null;
        if (target != null) ViaClient.LOGGER.info("Joining {}:{} as {}", p != null ? p.host : address.getHostAddress(), port, target.getName());
        return target;
    }

    /** True when the player cancelled the connecting screen while its version was being decided. */
    static boolean screenCancelled() {
        Object screen = deciding;
        deciding = null;
        // Always the GuiConnecting that prepared this; a plain cast, since the inject edition rewrites accessor calls but not instanceof.
        return screen != null && ((IAccessorGuiConnecting) screen).isConnectCancelled();
    }

    /**
     * Opens a connection that is translated to {@code target} (a ProtocolVersion). Whatever the
     * connection itself throws (refused, timed out, unknown host) goes to the caller untouched.
     */
    static NetworkManager open(Object target, InetAddress address, int port, boolean nativeTransport) {
        NEXT.set((ProtocolVersion) target);
        try {
            return NetworkManager.createNetworkManagerAndConnect(address, port, nativeTransport);
        } finally {
            NEXT.remove();
        }
    }

    private static ProtocolVersion targetForScreen(Pending p, InetAddress address, int port) {
        String host = p != null ? p.host : address.getHostAddress();
        String key = p != null ? p.key : ViaSettings.key(address.getHostAddress() + ":" + port);
        String choice = ViaSettings.choiceFor(key);

        // Every branch below is a place the decision can end, and every one of them has produced a
        // "cross-version does nothing" report at some point. Logging the inputs and the outcome of
        // each keeps a diagnosis to one log read instead of a round of guesses.
        ViaClient.debug("connect: host={} port={} key={} choice={} viaState={} ready={}",
                host, port, key, choice, ViaClient.state(), ViaClient.ready());

        if (forcedSet) {
            forcedSet = false;
            ProtocolVersion target = forced;
            forced = null;
            boolean loaded = target != null && ViaClient.await(LOAD_WAIT_MS);
            ViaClient.debug("connect: forced target={} loaded={} -> {}", target, loaded,
                    loaded ? target : "null (native)");
            return loaded ? target : null;
        }
        if (p != null && p.data != null && p.data.isOnLAN()) {
            ViaClient.debug("connect: LAN world, no translation");
            return null;
        }
        if (ViaClient.state() == ViaClient.State.OFF || ViaClient.state() == ViaClient.State.DISABLED) {
            ViaClient.debug("connect: Via is {}, no translation", ViaClient.state());
            return null;
        }
        if (ViaSettings.NATIVE.equals(choice)) {
            ViaClient.debug("connect: choice is native, no translation");
            return null;
        }

        if (!ViaClient.ready()) {
            stage = "正在加载 Via…";
            if (!ViaClient.await(LOAD_WAIT_MS)) {
                ViaClient.debug("connect: Via did not become ready within {} ms", LOAD_WAIT_MS);
                notifyLater("Via 不可用", "已按 1.8 原生连接");
                return null;
            }
            ViaClient.debug("connect: Via became ready while waiting");
        }

        ProtocolVersion target;
        if (ViaSettings.AUTO.equals(choice)) {
            Integer protocol = nativePing(p != null ? p.data : null);
            ViaClient.debug("connect: auto, nativePing={}", protocol);
            if (protocol == null) protocol = ViaDetect.cached(key);
            ViaClient.debug("connect: auto, after cache={}", protocol);
            if (protocol == null) {
                stage = "正在检测服务器版本…";
                // Announce the newest version Via can reach rather than 1.8.
                //
                // A server with its own compatibility layer answers 47 to a 1.8 handshake because
                // 1.8 genuinely works there - so the reply says "1.8 is fine" and says nothing about
                // the version the server actually runs. Auto-detection that asks as 1.8 therefore
                // never sees anything newer, always resolves to native, and a server that is on 26.3
                // looks identical to one on 1.8. Claiming the modern version is what makes the reply
                // carry the server's own number.
                Integer probe = null;
                ProtocolVersion newest = ViaVersions.newestRelease();
                if (newest != null) probe = newest.getVersion();
                ViaClient.debug("connect: probing {}:{} as protocol {}", host, port, probe);
                protocol = ViaDetect.ping(address, port, p != null ? p.host : null,
                        DETECT_TIMEOUT_MS, probe);
                ViaClient.debug("connect: probe returned {}", protocol);
                if (protocol == null) {
                    notifyLater("版本检测失败", "已按 1.8 原生连接");
                    return null;
                }
                ViaClient.LOGGER.info("Server {} reports protocol {} (probed as {})",
                        host, protocol, probe == null ? "1.8" : String.valueOf(probe));
            }
            ViaDetect.remember(key, protocol);
            target = ViaVersions.fromServerProtocol(protocol);
            ViaClient.debug("connect: protocol {} -> target {}", protocol, target);
            if (target == null && protocol != ViaVersions.nativeVersion().getVersion()) {
                notifyLater("未知的服务器版本", "协议 " + protocol + "，已按 1.8 原生连接");
            }
        } else {
            target = ViaVersions.parse(choice);
            ViaClient.debug("connect: fixed choice {} -> target {}", choice, target);
            if (target == null) {
                notifyLater("未知版本 " + choice, "已按 1.8 原生连接");
                return null;
            }
        }
        boolean nativeChosen = target == null || target.equals(ViaVersions.nativeVersion());
        ViaClient.debug("connect: final target={} native={} path={}", target, nativeChosen,
                target == null ? "-" : ViaVersions.describePath(target));
        return nativeChosen ? null : target;
    }

    /** The protocol a server list ping without translation saw for this entry, or null. */
    private static Integer nativePing(ServerData data) {
        if (data == null || data.pingToServer < 0) return null;
        String mode = PING_MODE.get(data);
        if (!ViaSettings.AUTO.equals(mode) && !ViaSettings.NATIVE.equals(mode)) return null;
        return data.version > 0 ? data.version : null;
    }

    // ------------------------------------------------------------------ server list ping

    private static final ThreadLocal<ServerData> PINGING = new ThreadLocal<>();

    /** A server list ping for this entry starts on this thread. */
    public static void pinging(ServerData server) {
        PINGING.set(server);
    }

    /**
     * Decides how a server list ping goes: translated when the entry has a fixed version (ViaVersion
     * then reports the server as compatible when it matches), plain otherwise (automatic pings see
     * the server's real protocol that way).
     *
     * @return the version to translate to, or null for plain 1.8
     */
    static ProtocolVersion decideForPing() {
        ServerData server = PINGING.get();
        PINGING.remove();
        ProtocolVersion target = null;
        String mode = ViaSettings.NATIVE;
        if (server != null && !server.isOnLAN() && ViaClient.state() != ViaClient.State.DISABLED
                && ViaClient.state() != ViaClient.State.OFF) {
            String choice = ViaSettings.choiceFor(server.serverIP);
            if (ViaSettings.AUTO.equals(choice)) {
                mode = ViaSettings.AUTO;
            } else if (!ViaSettings.NATIVE.equals(choice) && ViaClient.await(LOAD_WAIT_MS)) {
                target = ViaVersions.parse(choice);
                if (target != null && target.equals(ViaVersions.nativeVersion())) target = null;
                if (target != null) mode = target.getName();
            }
        }
        if (server != null) PING_MODE.put(server, mode);
        return target;
    }

    /** How this entry was last pinged: AUTO, NATIVE, a version name, or null when not yet. */
    public static String pingMode(ServerData data) {
        return data == null ? null : PING_MODE.get(data);
    }

    // ------------------------------------------------------------------ pipeline handoff

    /** A NetworkManager was just created on this thread: remember the version its connection uses. */
    public static NetworkManager bind(NetworkManager manager) {
        ProtocolVersion target = NEXT.get();
        if (target != null && manager != null) BOUND.put(manager, target);
        return manager;
    }

    /** For the offline end-to-end check (ViaServerTest), which builds its pipeline without the mixins. */
    static void bindForTest(NetworkManager manager, ProtocolVersion target) {
        BOUND.put(manager, target);
    }

    /** The version a NetworkManager's connection was opened for (taken once, when its pipeline is built). */
    static ProtocolVersion boundTarget(Object manager) {
        return manager == null ? null : BOUND.remove(manager);
    }

    static void notifyLater(String title, String message) {
        ViaClient.LOGGER.info("{}: {}", title, message);
        try {
            Minecraft.getMinecraft().addScheduledTask(() ->
                    notifyInChat("\u00A7c" + title + "\u00A77 " + message));
        } catch (RuntimeException ignored) {
        }
    }
    private static void notifyInChat(String message) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.thePlayer != null) {
            minecraft.thePlayer.addChatMessage(new net.minecraft.util.ChatComponentText(message));
        }
    }

    /** Consume a server transfer target without replacing NeoRaven's protocol selector. */
    public static synchronized ProtocolVersion takeForcedTarget(ProtocolVersion fallback) {
        if (!forcedSet) return fallback;
        ProtocolVersion target = forced;
        forced = null;
        forcedSet = false;
        return target == null ? ViaVersions.nativeVersion() : target;
    }

}
