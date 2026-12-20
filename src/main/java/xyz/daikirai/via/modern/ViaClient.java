package xyz.daikirai.via.modern;

import com.viaversion.viaaprilfools.ViaAprilFoolsPlatformImpl;
import com.viaversion.viabackwards.ViaBackwardsPlatformImpl;
import com.viaversion.viabackwards.protocol.v1_20_2to1_20.Protocol1_20_2To1_20;
import com.viaversion.viarewind.ViaRewindPlatformImpl;
import com.viaversion.viaversion.ViaManagerImpl;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.ProtocolManager;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.commands.ViaCommandHandler;
import com.viaversion.viaversion.connection.UserConnectionImpl;
import com.viaversion.viaversion.platform.NoopInjector;
import com.viaversion.viaversion.platform.ViaChannelInitializer;
import com.viaversion.viaversion.protocol.ProtocolPipelineImpl;
import com.viaversion.viaversion.protocols.v1_20to1_20_2.packet.ServerboundConfigurationPackets1_20_2;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelPipeline;
import java.io.File;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.crypto.Cipher;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.NettyEncryptingDecoder;
import net.raphimc.vialegacy.ViaLegacyPlatformImpl;
import net.raphimc.vialegacy.api.LegacyProtocolVersion;
import net.raphimc.vialegacy.netty.PreNettyLengthPrepender;
import net.raphimc.vialegacy.netty.PreNettyLengthRemover;
import net.raphimc.vialegacy.protocol.release.r1_6_4tor1_7_2_5.storage.ProtocolMetadataStorage;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xyz.daikirai.via.modern.platform.NeoRavenViaPlatform;
import xyz.daikirai.via.modern.platform.NeoRavenViaPlatformLoader;

public final class ViaClient {
   static final Logger LOGGER = LogManager.getLogger("NeoRaven/Via");
   private static final CountDownLatch DONE = new CountDownLatch(1);
   private static volatile ViaClient.State state = ViaClient.State.OFF;
   private static volatile String problem;
   private static volatile boolean DEBUG = Boolean.getBoolean("neoraven.viaDebug");
   public static volatile Callable<ViaClient.Hello> helloSource = () -> new ViaClient.Hello("en_US", 8, 0, true, 127, "vanilla");

   private ViaClient() {
   }

   static void setDebug(boolean enabled) {
      DEBUG = enabled;
      LOGGER.info("Connection diagnostics {}; reconnect to capture a complete trace", new Object[]{enabled ? "enabled" : "disabled"});
   }

   static boolean debugging() {
      return DEBUG;
   }

   static void debug(String format, Object... arguments) {
      if (DEBUG) {
         LOGGER.info("[debug] " + format, arguments);
      }
   }

   public static ViaClient.State state() {
      return state;
   }

   public static String problem() {
      return problem;
   }

   public static boolean ready() {
      return state == ViaClient.State.READY;
   }

   public static void onClientTickEnd() {
      if (ready()) {
         ViaModernWorldProtocol.flushRenderUpdates();
         if (Via.getPlatform() instanceof NeoRavenViaPlatform) {
            ((NeoRavenViaPlatform)Via.getPlatform()).onClientTickEnd();
         }
      }
   }

   public static int nativeReminderTicks(int original) {
      ViaSession session = ready() ? currentSession() : null;
      return session == null ? original : ViaNativePlayerState.reminderTicks(session.user, original);
   }

   public static double nativePositionThreshold(double original) {
      ViaSession session = ready() ? currentSession() : null;
      return session == null ? original : ViaNativePlayerState.positionThreshold(session.user, original);
   }

   public static boolean usesModernCollisionShapes() {
      ViaSession session = ready() ? currentSession() : null;
      return session != null && ViaNativePlayerState.usesModernCollisionShapes(session.user);
   }

   public static boolean usesModernSneakTiming() {
      ViaSession session = ready() ? currentSession() : null;
      return session != null && ViaNativePlayerState.usesModernSneakTiming(session.user);
   }

   public static boolean usesModernTerrainPhysics() {
      ViaSession session = ready() ? currentSession() : null;
      return session != null && ViaNativePlayerState.usesModernTerrainPhysics(session.user);
   }

   public static Object nativeInteractionSessionIdentity() {
      ViaSession session = ready() ? currentSession() : null;
      return session != null && ViaNativePlayerState.usesModernInteractionPackets(session.user) ? session.user : null;
   }

   public static void finishNativeAttack() {
      ViaSession session = ready() ? currentSession() : null;
      if (session != null && ViaNativePlayerState.usesModernInteractionPackets(session.user)) {
         dispatchNative(session, () -> ViaNativeAttackOrder.finishAttack(session.user));
      }
   }

   public static void sendNativeSpearAttack() {
      ViaSession session = ready() ? currentSession() : null;
      if (session != null && ViaNativePlayerState.usesModernInteractionPackets(session.user)) {
         dispatchNative(session, () -> ViaSpearAttack.send(session.user));
      }
   }

   public static int nativeMovementPhysicsMode() {
      ViaSession session = ready() ? currentSession() : null;
      return session == null ? 0 : ViaNativePlayerState.movementPhysicsMode(session.user);
   }

   public static void captureNativeInput(int flags, Object nativePlayer) {
      ViaSession session = ready() ? currentSession() : null;
      if (session != null && ViaNativePlayerState.isModernConnection(session.user)) {
         dispatchNative(session, () -> ViaNativePlayerState.captureInput(session.user, flags, nativePlayer));
      }
   }

   public static void captureNativeInput(int flags, Object nativePlayer, boolean horizontalCollision) {
      ViaSession session = ready() ? currentSession() : null;
      if (session != null && ViaNativePlayerState.isModernConnection(session.user)) {
         dispatchNative(session, () -> {
            ViaNativePlayerState.captureInput(session.user, flags, nativePlayer);
            ViaMovementPacketGuard.captureNativeFlags(session.user, nativePlayer, horizontalCollision);
         });
      }
   }

   public static void captureNativeUseRotation(float yaw, float pitch) {
      ViaSession session = ready() ? currentSession() : null;
      if (session != null && ViaNativePlayerState.isModernConnection(session.user)) {
         dispatchNative(session, () -> ViaNativePlayerState.captureRotation(session.user, yaw, pitch));
      }
   }

   private static void dispatchNative(ViaSession session, Runnable update) {
      Channel channel = session.user.getChannel();
      if (channel != null && channel.isOpen()) {
         if (channel.eventLoop().inEventLoop()) {
            update.run();
         } else {
            channel.eventLoop().execute(update);
         }
      }
   }

   public static void start(File folder, String clientVersion) {
      ViaHooks.start(folder, clientVersion);
   }

   public static synchronized void start(File folder, String clientVersion, boolean otherViaPresent) {
      if (state == ViaClient.State.OFF) {
         if (otherViaPresent) {
            state = ViaClient.State.DISABLED;
            problem = "检测到 ViaForge，已停用内置 Via";
            LOGGER.warn("ViaForge is installed: the built-in cross-version support stays off.");
            DONE.countDown();
         } else {
            state = ViaClient.State.LOADING;
            Thread thread = new Thread(() -> load(folder, clientVersion), "NeoRaven-Via-Init");
            thread.setDaemon(true);
            thread.start();
         }
      }
   }

   static void load(File folder, String clientVersion) {
      long started = System.currentTimeMillis();

      try {
         writeDefaults(folder);
         ViaManagerImpl.initAndLoad(
            new NeoRavenViaPlatform(folder, clientVersion), new NoopInjector(), new ViaCommandHandler(false), new NeoRavenViaPlatformLoader(), () -> {
               new ViaBackwardsPlatformImpl();
               new ViaRewindPlatformImpl();
               new ViaLegacyPlatformImpl();
               new ViaAprilFoolsPlatformImpl();
            }
         );
         completeProtocolMappings(Via.getManager().getProtocolManager());
         ViaPingBridge.install();
         ViaSignUpdateProtocol.install();

         try {
            ViaInventoryProtocol.install();
         } catch (ReflectiveOperationException | IllegalStateException failure) {
            LOGGER.error("Modern inventory prediction bridge could not be installed", failure);
         }

         try {
            ViaSmithingProtocol.install();
         } catch (ReflectiveOperationException | IllegalStateException failure) {
            LOGGER.error("Modern smithing menu bridge could not be installed", failure);
         }

         try {
            ViaBubbleColumnProtocol.install();
         } catch (ReflectiveOperationException | IllegalStateException failure) {
            LOGGER.error("Modern bubble-column bridge could not be installed", failure);
         }

         try {
            ViaModernBlockProtocol.install();
         } catch (ReflectiveOperationException | IllegalStateException failure) {
            LOGGER.error("Local modern block bridge could not be installed", failure);
         }

         try {
            ViaModernPathMapping.install();
         } catch (ReflectiveOperationException | IllegalStateException failure) {
            LOGGER.warn("Modern path collision mapping could not be installed", failure);
         }

         try {
            ViaOffhandProtocol.install();
         } catch (ReflectiveOperationException | IllegalStateException failure) {
            LOGGER.error("Modern offhand inventory bridge could not be installed", failure);
         }

         try {
            ViaPearlCooldown.install();
         } catch (ReflectiveOperationException | IllegalStateException failure) {
            LOGGER.error("Modern item cooldown bridge could not be installed", failure);
         }

         try {
            ViaModernEntityProtocol.install();
         } catch (ReflectiveOperationException | IllegalStateException failure) {
            LOGGER.error("Modern entity visuals/rocket bridge could not be installed", failure);
         }

         try {
            ViaModernSoundProtocol.install();
         } catch (ReflectiveOperationException | IllegalStateException failure) {
            LOGGER.error("Modern sound bridge could not be installed", failure);
         }

         try {
            ViaModernWorldProtocol.install();
         } catch (ReflectiveOperationException | IllegalStateException failure) {
            LOGGER.error("Modern world visual bridge could not be installed", failure);
         }

         state = ViaClient.State.READY;
         LOGGER.info("Cross-version support ready in {} ms ({} versions)", new Object[]{System.currentTimeMillis() - started, ViaVersions.selectable().size()});
      } catch (Throwable t) {
         state = ViaClient.State.FAILED;
         problem = "Via 加载失败：" + t;
         LOGGER.error("Cross-version support failed to load; connections stay on 1.8", t);
      } finally {
         DONE.countDown();
      }
   }

   static void completeProtocolMappings(ProtocolManager manager) {
      for (Protocol<?, ?, ?, ?> protocol : manager.getProtocols()) {
         manager.completeMappingDataLoading((Class<? extends Protocol>)protocol.getClass());
      }
   }

   public static boolean await(long millis) {
      if (state == ViaClient.State.OFF) {
         return false;
      }

      try {
         DONE.await(millis, TimeUnit.MILLISECONDS);
      } catch (InterruptedException e) {
         Thread.currentThread().interrupt();
      }

      return ready();
   }

   private static void writeDefaults(File folder) {
      if (folder.isDirectory() || folder.mkdirs()) {
         writeIfMissing(new File(folder, "viaversion.yml"), "checkforupdates: false\n");
         writeIfMissing(new File(folder, "viabackwards.yml"), "handle-pings-as-inv-acknowledgements: true\nadd-custom-enchants-into-lore: true\n");
      }
   }

   private static void writeIfMissing(File file, String content) {
      if (!file.exists()) {
         try (Writer writer = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8)) {
            writer.write(content);
         } catch (Exception e) {
            LOGGER.warn("Could not write {}", new Object[]{file, e});
         }
      }
   }

   public static void inject(Channel channel, Object networkManager) {
      attach(channel, ViaConnect.boundTarget(networkManager));
   }

   public static void attach(Channel channel, ProtocolVersion target) {
      if (channel != null && ViaSession.of(channel) == null) {
         ViaDiagnostics.install(channel);
         if (target == null || !target.equalTo(ViaVersions.nativeVersion())) {
            debug("inject: channel={} target={} path={}", channel, target, target == null ? "-" : ViaVersions.describePath(target));
            if (target != null) {
               if (!ready()) {
                  LOGGER.warn("Translation to {} was asked for but ViaVersion is not ready; this connection stays on 1.8", new Object[]{target.getName()});
                  ViaConnect.notifyLater("跨版本未就绪", "这次按 1.8 连接");
               } else {
                  try {
                     UserConnection user = new UserConnectionImpl(channel, true);
                     new ProtocolPipelineImpl(user);
                     ViaSession session = new ViaSession(target, user);
                     channel.attr(ViaSession.KEY).set(session);
                     ChannelPipeline pipeline = channel.pipeline();
                     debug("inject: pipeline before = {}", pipeline.names());
                     pipeline.addBefore("decoder", "via-decoder", new ViaClientDecodeHandler(user, session));
                     pipeline.addBefore("encoder", "via-encoder", new ViaClientEncodeHandler(user, session));
                     ViaDiagnostics.installWire(channel);
                     pipeline.addAfter("decoder", "boop_via_status", new ViaStatusFix(target));
                     if (target.olderThanOrEqualTo(LegacyProtocolVersion.r1_6_4)) {
                        pipeline.addBefore("splitter", "vialegacy-pre-netty-length-prepender", new PreNettyLengthPrepender(user));
                        pipeline.addBefore("prepender", "vialegacy-pre-netty-length-remover", new PreNettyLengthRemover(user));
                     }

                     debug("inject: pipeline after = {}", pipeline.names());
                     debug(
                        "inject: protocolInfo client={} server={} chain={}",
                        user.getProtocolInfo().getProtocolVersion(),
                        user.getProtocolInfo().getServerProtocolVersion(),
                        user.getProtocolInfo().getPipeline().pipes()
                     );
                     LOGGER.info("Translating this connection to {}", new Object[]{target.getName()});
                  } catch (Throwable t) {
                     channel.attr(ViaSession.KEY).remove();
                     LOGGER.error("Could not set up translation to {}; the connection stays on 1.8", new Object[]{target.getName(), t});
                     ViaConnect.notifyLater("跨版本转换没能启动", "这次按 1.8 连接（" + t.getClass().getSimpleName() + "）");
                     if (t instanceof LinkageError) {
                        throw (LinkageError)t;
                     }
                  }
               }
            }
         }
      }
   }

   public static void afterCompression(Channel channel) {
      ViaDiagnostics.log(channel, "compression changed; pipeline before=" + channel.pipeline().names());
      if (ViaSession.of(channel) != null) {
         ViaChannelInitializer.reorderPipeline(channel.pipeline(), "compress", "decompress");
         ViaDiagnostics.installWire(channel);
         ViaDiagnostics.log(channel, "compression reordered; pipeline after=" + channel.pipeline().names());
      }
   }

   public static boolean legacyEncryption(Channel channel) {
      ViaSession session = ViaSession.of(channel);
      return session != null && session.target.olderThanOrEqualTo(LegacyProtocolVersion.r1_6_4);
   }

   public static void enableLegacyEncryption(Channel channel, Cipher decrypt, ChannelHandler encoder) {
      ViaSession session = ViaSession.of(channel);
      if (session != null) {
         session.pendingDecryption = decrypt;
         channel.pipeline().addBefore("vialegacy-pre-netty-length-remover", "encrypt", encoder);
      }
   }

   public static void enableLegacyDecryption(Channel channel) {
      ViaSession session = ViaSession.of(channel);
      if (session != null && session.pendingDecryption != null) {
         Cipher cipher = session.pendingDecryption;
         session.pendingDecryption = null;
         channel.pipeline().addBefore("vialegacy-pre-netty-length-prepender", "decrypt", new NettyEncryptingDecoder(cipher));
      }
   }

   public static boolean skipLegacySessionJoin(Channel channel) {
      ViaSession session = ViaSession.of(channel);
      if (session != null && session.target.olderThanOrEqualTo(LegacyProtocolVersion.r1_6_4)) {
         ProtocolMetadataStorage metadata = session.user.get(ProtocolMetadataStorage.class);
         return metadata != null && !metadata.isAuthenticate();
      } else {
         return false;
      }
   }

   public static ProtocolVersion currentTarget() {
      ViaSession session = currentSession();
      return session == null ? null : session.target;
   }

   static ViaSession currentSession() {
      try {
         NetHandlerPlayClient handler = Minecraft.func_71410_x().func_147114_u();
         return handler == null ? null : ViaSession.of(handler.func_147298_b().channel());
      } catch (RuntimeException e) {
         return null;
      }
   }

   public static boolean atLeast(ProtocolVersion version) {
      ProtocolVersion target = currentTarget();
      return target != null && target.newerThanOrEqualTo(version);
   }

   static void sendConfigurationHello(Channel channel) throws Exception {
      ViaSession session = ViaSession.of(channel);
      if (session != null && session.target.newerThanOrEqualTo(ProtocolVersion.v1_20_2)) {
         ViaClient.Hello hello = helloSource.call();
         PacketWrapper information = PacketWrapper.create(ServerboundConfigurationPackets1_20_2.CLIENT_INFORMATION, session.user);
         String language = hello.language == null ? "en_US" : hello.language;
         information.write(Types.STRING, language.length() > 16 ? language.substring(0, 16) : language);
         information.write(Types.BYTE, (byte)Math.max(2, Math.min(32, hello.viewDistance)));
         information.write(Types.VAR_INT, hello.chatVisibility);
         information.write(Types.BOOLEAN, hello.colors);
         information.write(Types.UNSIGNED_BYTE, (short)(hello.skinParts & 0xFF));
         information.write(Types.VAR_INT, 1);
         information.write(Types.BOOLEAN, false);
         information.write(Types.BOOLEAN, true);
         information.scheduleSendToServer(Protocol1_20_2To1_20.class);
         ByteBuf text = Unpooled.buffer();
         Types.STRING.write(text, hello.brand == null ? "vanilla" : hello.brand);
         byte[] data = new byte[text.readableBytes()];
         text.readBytes(data);
         text.release();
         PacketWrapper payload = PacketWrapper.create(ServerboundConfigurationPackets1_20_2.CUSTOM_PAYLOAD, session.user);
         payload.write(Types.STRING, "minecraft:brand");
         payload.write(Types.REMAINING_BYTES, data);
         payload.scheduleSendToServer(Protocol1_20_2To1_20.class);
         LOGGER.info("Configuration phase: sent client settings and brand to the {} server", new Object[]{session.target.getName()});
      }
   }

   public static String loginStage(Channel channel) {
      ViaSession session = ViaSession.of(channel);
      if (session == null) {
         return null;
      } else {
         String dialog = ViaDialogs.stage(session);
         if (dialog != null) {
            return dialog;
         } else {
            return session.configurationSince > 0L ? "正在同步服务器配置…" : null;
         }
      }
   }

   static boolean configurationHelloSent(Channel channel) {
      ViaSession session = ViaSession.of(channel);
      return session != null && session.configurationHelloSent;
   }

   public static boolean clientPlacesSounds() {
      return atLeast(ProtocolVersion.v1_9);
   }

   public static int chatLimit(int vanilla) {
      return atLeast(ProtocolVersion.v1_11) ? 256 : vanilla;
   }

   public static String debugLine() {
      ProtocolVersion target = currentTarget();
      return target == null ? null : "Boop Via: " + target.getName() + " (" + target.getOriginalVersion() + ")";
   }

   static boolean viaLoaded() {
      return Via.isLoaded();
   }

   public static final class Hello {
      final String language;
      final String brand;
      final int viewDistance;
      final int chatVisibility;
      final int skinParts;
      final boolean colors;

      public Hello(String language, int viewDistance, int chatVisibility, boolean colors, int skinParts, String brand) {
         this.language = language;
         this.viewDistance = viewDistance;
         this.chatVisibility = chatVisibility;
         this.colors = colors;
         this.skinParts = skinParts;
         this.brand = brand;
      }
   }

   public enum State {
      OFF,
      LOADING,
      READY,
      FAILED,
      DISABLED;
   }
}
