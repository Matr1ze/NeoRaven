package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import java.net.InetAddress;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.NetworkManager;
import net.minecraft.util.ChatComponentText;
import xyz.daikirai.mixin.via.client.IAccessorGuiConnecting;

public final class ViaConnect {
   private static final long LOAD_WAIT_MS = 20000L;
   private static final int DETECT_TIMEOUT_MS = 4000;
   private static volatile ServerData noted;
   private static volatile ViaConnect.Pending pending;
   private static volatile Object deciding;
   private static volatile boolean forcedSet;
   private static volatile ProtocolVersion forced;
   private static final ThreadLocal<ProtocolVersion> NEXT = new ThreadLocal<>();
   private static final Map<NetworkManager, ProtocolVersion> BOUND = Collections.synchronizedMap(new WeakHashMap<>());
   private static final Map<ServerData, String> PING_MODE = Collections.synchronizedMap(new WeakHashMap<>());
   public static volatile String stage;
   public static volatile ProtocolVersion connecting;
   private static final ThreadLocal<ServerData> PINGING = new ThreadLocal<>();

   private ViaConnect() {
   }

   public static void noteServerData(ServerData data) {
      noted = data;
   }

   public static void prepare(Object screen, String host, int port) {
      ServerData data = noted;
      noted = null;
      String key = ViaSettings.key(data != null ? data.field_78845_b : host + ":" + port);
      pending = new ViaConnect.Pending(screen, host, port, data, key);
      stage = null;
      connecting = null;
   }

   public static void forceNextTarget(ProtocolVersion target) {
      forced = target;
      forcedSet = true;
   }

   static ProtocolVersion decideForScreen(InetAddress address, int port) {
      ViaConnect.Pending p = pending;
      pending = null;
      deciding = p != null ? p.screen : null;
      ProtocolVersion target = targetForScreen(p, address, port);
      connecting = target;
      stage = null;
      if (target != null) {
         ViaClient.LOGGER.info("Joining {}:{} as {}", new Object[]{p != null ? p.host : address.getHostAddress(), port, target.getName()});
      }

      return target;
   }

   static boolean screenCancelled() {
      Object screen = deciding;
      deciding = null;
      return screen != null && ((IAccessorGuiConnecting)screen).isConnectCancelled();
   }

   static NetworkManager open(Object target, InetAddress address, int port, boolean nativeTransport) {
      NEXT.set((ProtocolVersion)target);

      try {
         return NetworkManager.func_181124_a(address, port, nativeTransport);
      } finally {
         NEXT.remove();
      }
   }

   private static ProtocolVersion targetForScreen(ViaConnect.Pending p, InetAddress address, int port) {
      String host = p != null ? p.host : address.getHostAddress();
      String key = p != null ? p.key : ViaSettings.key(address.getHostAddress() + ":" + port);
      String choice = ViaSettings.choiceFor(key);
      ViaClient.debug("connect: host={} port={} key={} choice={} viaState={} ready={}", host, port, key, choice, ViaClient.state(), ViaClient.ready());
      if (forcedSet) {
         forcedSet = false;
         ProtocolVersion target = forced;
         forced = null;
         boolean loaded = target != null && ViaClient.await(20000L);
         ViaClient.debug("connect: forced target={} loaded={} -> {}", target, loaded, loaded ? target : "null (native)");
         return loaded ? target : null;
      }

      if (p != null && p.data != null && p.data.func_181041_d()) {
         ViaClient.debug("connect: LAN world, no translation");
         return null;
      }

      if (ViaClient.state() == ViaClient.State.OFF || ViaClient.state() == ViaClient.State.DISABLED) {
         ViaClient.debug("connect: Via is {}, no translation", ViaClient.state());
         return null;
      }

      if ("native".equals(choice)) {
         ViaClient.debug("connect: choice is native, no translation");
         return null;
      }

      if (!ViaClient.ready()) {
         stage = "正在加载 Via…";
         if (!ViaClient.await(20000L)) {
            ViaClient.debug("connect: Via did not become ready within {} ms", 20000L);
            notifyLater("Via 不可用", "已按 1.8 原生连接");
            return null;
         }

         ViaClient.debug("connect: Via became ready while waiting");
      }

      ProtocolVersion target;
      if ("auto".equals(choice)) {
         Integer protocol = nativePing(p != null ? p.data : null);
         ViaClient.debug("connect: auto, nativePing={}", protocol);
         if (protocol == null) {
            protocol = ViaDetect.cached(key);
         }

         ViaClient.debug("connect: auto, after cache={}", protocol);
         if (protocol == null) {
            stage = "正在检测服务器版本…";
            Integer probe = null;
            ProtocolVersion newest = ViaVersions.newestRelease();
            if (newest != null) {
               probe = newest.getVersion();
            }

            ViaClient.debug("connect: probing {}:{} as protocol {}", host, port, probe);
            protocol = ViaDetect.ping(address, port, p != null ? p.host : null, 4000, probe);
            ViaClient.debug("connect: probe returned {}", protocol);
            if (protocol == null) {
               notifyLater("版本检测失败", "已按 1.8 原生连接");
               return null;
            }

            ViaClient.LOGGER.info("Server {} reports protocol {} (probed as {})", new Object[]{host, protocol, probe == null ? "1.8" : String.valueOf(probe)});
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
      ViaClient.debug("connect: final target={} native={} path={}", target, nativeChosen, target == null ? "-" : ViaVersions.describePath(target));
      return nativeChosen ? null : target;
   }

   private static Integer nativePing(ServerData data) {
      if (data != null && data.field_78844_e >= 0L) {
         String mode = PING_MODE.get(data);
         if (!"auto".equals(mode) && !"native".equals(mode)) {
            return null;
         } else {
            return data.field_82821_f > 0 ? data.field_82821_f : null;
         }
      } else {
         return null;
      }
   }

   public static void pinging(ServerData server) {
      PINGING.set(server);
   }

   static ProtocolVersion decideForPing() {
      ServerData server = PINGING.get();
      PINGING.remove();
      ProtocolVersion target = null;
      String mode = "native";
      if (server != null && !server.func_181041_d() && ViaClient.state() != ViaClient.State.DISABLED && ViaClient.state() != ViaClient.State.OFF) {
         String choice = ViaSettings.choiceFor(server.field_78845_b);
         if ("auto".equals(choice)) {
            mode = "auto";
         } else if (!"native".equals(choice) && ViaClient.await(20000L)) {
            target = ViaVersions.parse(choice);
            if (target != null && target.equals(ViaVersions.nativeVersion())) {
               target = null;
            }

            if (target != null) {
               mode = target.getName();
            }
         }
      }

      if (server != null) {
         PING_MODE.put(server, mode);
      }

      return target;
   }

   public static String pingMode(ServerData data) {
      return data == null ? null : PING_MODE.get(data);
   }

   public static NetworkManager bind(NetworkManager manager) {
      ProtocolVersion target = NEXT.get();
      if (target != null && manager != null) {
         BOUND.put(manager, target);
      }

      return manager;
   }

   static void bindForTest(NetworkManager manager, ProtocolVersion target) {
      BOUND.put(manager, target);
   }

   static ProtocolVersion boundTarget(Object manager) {
      return manager == null ? null : BOUND.remove(manager);
   }

   static void notifyLater(String title, String message) {
      ViaClient.LOGGER.info("{}: {}", new Object[]{title, message});

      try {
         Minecraft.func_71410_x().func_152344_a(() -> notifyInChat("§c" + title + "§7 " + message));
      } catch (RuntimeException var3) {
      }
   }

   private static void notifyInChat(String message) {
      Minecraft minecraft = Minecraft.func_71410_x();
      if (minecraft.field_71439_g != null) {
         minecraft.field_71439_g.func_145747_a(new ChatComponentText(message));
      }
   }

   public static synchronized ProtocolVersion takeForcedTarget(ProtocolVersion fallback) {
      if (!forcedSet) {
         return fallback;
      }

      ProtocolVersion target = forced;
      forced = null;
      forcedSet = false;
      return target == null ? ViaVersions.nativeVersion() : target;
   }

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
}
