package xyz.daikirai.via;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import io.netty.channel.Channel;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.ClientBrandRetriever;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.player.EnumPlayerModelParts;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Loader;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xyz.daikirai.gui.onyx.menu.ViaProtocolScreen;
import xyz.daikirai.via.modern.ViaClient;
import xyz.daikirai.via.modern.ViaConnect;
import xyz.daikirai.via.modern.ViaSession;
import xyz.daikirai.via.modern.ViaVersions;

public final class ViaCompatibility {
   private static final Logger LOG = LogManager.getLogger("NeoRaven/Via");
   private static final ProtocolVersion NATIVE = ProtocolVersion.v1_8;
   private static volatile ProtocolVersion target = NATIVE;
   private static Path targetFile;
   private static boolean initialized;

   private ViaCompatibility() {
   }

   public static synchronized void initialize(File gameDirectory) {
      if (!initialized) {
         initialized = true;
         File legacyFolder = new File(gameDirectory, "ViaMCP");
         targetFile = new File(legacyFolder, "target.txt").toPath();
         target = readTarget();
         ViaClient.helloSource = () -> {
            GameSettings settings = Minecraft.func_71410_x().field_71474_y;
            int parts = 0;

            for (EnumPlayerModelParts part : settings.func_178876_d()) {
               parts |= part.func_179327_a();
            }

            return new ViaClient.Hello(
               settings.field_74363_ab,
               settings.field_151451_c,
               settings.field_74343_n.func_151428_a(),
               settings.field_74344_o,
               parts,
               ClientBrandRetriever.getClientModName()
            );
         };
         ViaClient.start(new File(gameDirectory, "config/NeoRaven/via"), "1.0.0", Loader.isModLoaded("viaforge"));
         MinecraftForge.EVENT_BUS.register(new ViaMenuButton());
      }
   }

   public static boolean available() {
      return ViaClient.ready();
   }

   public static List<ProtocolVersion> versions() {
      List<ProtocolVersion> supported = new ArrayList<>();
      supported.add(NATIVE);

      for (ProtocolVersion version : ViaVersions.selectable()) {
         if (version.newerThan(NATIVE)) {
            supported.add(version);
         }
      }

      return Collections.unmodifiableList(supported);
   }

   public static ProtocolVersion target() {
      return target;
   }

   public static String name(ProtocolVersion version) {
      return version != null && !version.equalTo(NATIVE) ? version.getName() : "1.8.9";
   }

   public static String protocolLabel() {
      return "Protocol " + name(target);
   }

   public static void openSelector(GuiScreen parent) {
      Minecraft.func_71410_x().func_147108_a(new ViaProtocolScreen(parent));
   }

   public static void select(ProtocolVersion version) throws IOException {
      if (version == null || !versions().contains(version)) {
         throw new IOException("Protocol is not ready or not supported");
      }

      if (!version.equalTo(target)) {
         if (targetFile == null) {
            throw new IOException("Via has not initialized");
         }

         Files.createDirectories(targetFile.getParent());
         Path temporary = Files.createTempFile(targetFile.getParent(), "target-", ".tmp");

         try {
            Files.write(temporary, Collections.singletonList(Integer.toString(version.getVersion())), StandardCharsets.UTF_8);

            try {
               Files.move(temporary, targetFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
               Files.move(temporary, targetFile, StandardCopyOption.REPLACE_EXISTING);
            }

            target = version;
         } finally {
            Files.deleteIfExists(temporary);
         }
      }
   }

   private static ProtocolVersion readTarget() {
      try {
         if (Files.isRegularFile(targetFile)) {
            ProtocolVersion version = ProtocolVersion.getProtocol(Integer.parseInt(new String(Files.readAllBytes(targetFile), StandardCharsets.UTF_8).trim()));
            if (version.isKnown() && version.newerThanOrEqualTo(NATIVE)) {
               return version;
            }
         }
      } catch (IOException | NumberFormatException e) {
         LOG.warn("Unable to read the saved Via target", e);
      }

      return NATIVE;
   }

   public static void attach(Channel channel) {
      if (channel != null && ViaClient.state() != ViaClient.State.DISABLED) {
         ProtocolVersion selected = ViaConnect.takeForcedTarget(target);
         if (selected != null && !selected.equalTo(NATIVE) && ViaSession.of(channel) == null) {
            if (!ViaClient.ready() && !ViaClient.await(60000L)) {
               channel.close();
               LOG.error("Cannot connect using {}: {}", new Object[]{selected.getName(), ViaClient.problem()});
            } else {
               if (channel.pipeline().get("decoder") != null && channel.pipeline().get("encoder") != null) {
                  ViaClient.attach(channel, selected);
                  if (ViaSession.of(channel) == null) {
                     channel.close();
                  }
               }
            }
         }
      }
   }

   public static void reorderAfterCompression(Channel channel) {
      ViaClient.afterCompression(channel);
   }

   public static boolean usesMovement1206(NetworkManager network) {
      ViaSession session = network == null ? null : ViaSession.of(network.channel());
      return session != null && session.target.newerThanOrEqualTo(ProtocolVersion.v1_20_5);
   }

   public static void flushAttackSwing(NetworkManager network) {
      ViaSession session = network == null ? null : ViaSession.of(network.channel());
      if (session != null) {
         ViaClient.finishNativeAttack();
      }
   }

   public static void playPlacementSound(World world, double x, double y, double z, String sound, float volume, float pitch) {
      if (world instanceof WorldClient && ViaClient.clientPlacesSounds()) {
         ((WorldClient)world).func_72980_b(x, y, z, sound, volume, pitch, false);
      } else {
         world.func_72908_a(x, y, z, sound, volume, pitch);
      }
   }

   static UserConnection connection(Channel channel) {
      ViaSession session = ViaSession.of(channel);
      return session == null ? null : session.user;
   }

   public static S08PacketPlayerPosLook restorePositionCorrection(Channel channel, S08PacketPlayerPosLook packet) {
      return packet;
   }
}
