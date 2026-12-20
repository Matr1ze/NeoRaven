package xyz.daikirai.via.modern.platform;

import com.mojang.authlib.Agent;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.ProfileLookupCallback;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.Proxy;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Scanner;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.logging.Level;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.NetworkManager;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.Session;
import net.minecraftforge.fml.client.FMLClientHandler;
import net.raphimc.vialegacy.protocol.release.r1_2_4_5tor1_3_1_2.provider.OldAuthProvider;
import net.raphimc.vialegacy.protocol.release.r1_6_4tor1_7_2_5.storage.HandshakeStorage;
import xyz.daikirai.via.modern.ViaConnect;
import xyz.daikirai.via.modern.ViaSession;

final class ClientProviders {
   private ClientProviders() {
   }

   static void joinServer(String serverId) throws Exception {
      Minecraft mc = Minecraft.func_71410_x();
      Session session = mc.func_110432_I();
      mc.func_152347_ac().joinServer(session.func_148256_e(), session.func_148254_d(), serverId);
   }

   static UUID loadUuid(String playerName) {
      final UUID[] found = new UUID[1];
      new YggdrasilAuthenticationService(Proxy.NO_PROXY, UUID.randomUUID().toString())
         .createProfileRepository()
         .findProfilesByNames(new String[]{playerName}, Agent.MINECRAFT, new ProfileLookupCallback() {
            public void onProfileLookupSucceeded(GameProfile profile) {
               found[0] = profile.getId();
            }

            public void onProfileLookupFailed(GameProfile profile, Exception exception) {
            }
         });
      return found[0];
   }

   static com.viaversion.viaversion.api.minecraft.GameProfile loadProfile(UUID uuid) {
      GameProfile filled = Minecraft.func_71410_x().func_152347_ac().fillProfileProperties(new GameProfile(uuid, null), true);
      com.viaversion.viaversion.api.minecraft.GameProfile.Property[] properties = new com.viaversion.viaversion.api.minecraft.GameProfile.Property[filled.getProperties()
         .size()];
      int i = 0;

      for (Entry<String, Property> entry : filled.getProperties().entries()) {
         Property property = entry.getValue();
         properties[i++] = new com.viaversion.viaversion.api.minecraft.GameProfile.Property(property.getName(), property.getValue(), property.getSignature());
      }

      return new com.viaversion.viaversion.api.minecraft.GameProfile(filled.getName(), filled.getId(), properties);
   }

   static String betaCraftMpPass(UserConnection user) {
      HandshakeStorage handshake = user.get(HandshakeStorage.class);
      if (handshake == null) {
         return null;
      }

      try {
         String server = InetAddress.getByName(handshake.hostname()).getHostAddress() + ":" + handshake.port();
         Via.getManager().getProviders().get(OldAuthProvider.class).sendAuthRequest(user, sha1(server));
         String url = "https://api.betacraft.uk/getmppass.jsp?user="
            + URLEncoder.encode(user.getProtocolInfo().getUsername(), "UTF-8")
            + "&server="
            + URLEncoder.encode(server, "UTF-8");
         StringBuilder response = new StringBuilder();

         try (
            InputStream in = new URL(url).openStream();
            Scanner scanner = new Scanner(in, "UTF-8");
         ) {
            while (scanner.hasNext()) {
               response.append(scanner.next());
            }
         }

         String pass = response.toString();
         return !pass.contains("FAILED") && !pass.contains("SERVER NOT FOUND") ? pass : "0";
      } catch (Throwable t) {
         Via.getPlatform().getLogger().log(Level.WARNING, "BetaCraft authentication failed", t);
         return "0";
      }
   }

   private static String sha1(byte[] input) throws Exception {
      StringBuilder out = new StringBuilder();

      for (byte b : MessageDigest.getInstance("SHA-1").digest(input)) {
         out.append(String.format("%02x", b));
      }

      return out.toString();
   }

   private static String sha1(String input) throws Exception {
      return sha1(input.getBytes(StandardCharsets.UTF_8));
   }

   static void transfer(UserConnection user, String host, int port) {
      ViaSession session = ViaSession.of(user.getChannel());
      ProtocolVersion target = session != null ? session.target : null;
      String address = port == 25565 ? host : host + ":" + port;
      Minecraft mc = Minecraft.func_71410_x();
      Object handler = user.getChannel().pipeline().get("packet_handler");
      mc.func_152344_a(() -> {
         ViaConnect.forceNextTarget(target);
         if (mc.field_71441_e != null) {
            mc.field_71441_e.func_72882_A();
            mc.func_71403_a(null);
         } else if (handler instanceof NetworkManager) {
            ((NetworkManager)handler).func_150718_a(new ChatComponentText("Transferring to " + address));
         }

         FMLClientHandler.instance().connectToServer(new GuiMultiplayer(new GuiMainMenu()), new ServerData("Transfer", address, false));
      });
   }
}
