package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v1_17to1_16_4.Protocol1_17To1_16_4;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.StorableObject;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v1_16_1to1_16_2.packet.ClientboundPackets1_16_2;
import com.viaversion.viaversion.protocols.v1_16_1to1_16_2.packet.ServerboundPackets1_16_2;
import com.viaversion.viaversion.protocols.v1_16_4to1_17.packet.ClientboundPackets1_17;
import com.viaversion.viaversion.protocols.v1_16_4to1_17.packet.ServerboundPackets1_17;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ViaPingBridge {
   private static volatile boolean installed;

   private ViaPingBridge() {
   }

   public static boolean installed() {
      return installed;
   }

   static void install() {
      try {
         Protocol1_17To1_16_4 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol1_17To1_16_4.class);
         if (protocol == null) {
            ViaClient.LOGGER.warn("ViaBackwards 1.17 protocol missing; pings keep ViaBackwards' default handling");
            return;
         }

         protocol.registerClientbound(ClientboundPackets1_17.PING, ClientboundPackets1_16_2.CONTAINER_ACK, wrapper -> {
            int id = wrapper.read(Types.INT);
            short shortId = ids(wrapper.user()).toShort(id);
            wrapper.write(Types.UNSIGNED_BYTE, (short)0);
            wrapper.write(Types.SHORT, shortId);
            wrapper.write(Types.BOOLEAN, false);
         }, true);
         protocol.registerServerbound(ServerboundPackets1_16_2.CONTAINER_ACK, ServerboundPackets1_17.PONG, wrapper -> {
            byte window = wrapper.read(Types.BYTE);
            short shortId = wrapper.read(Types.SHORT);
            boolean accepted = wrapper.read(Types.BOOLEAN);
            Integer id = window == 0 && accepted ? ids(wrapper.user()).resolve(shortId) : null;
            if (id == null) {
               wrapper.cancel();
            } else {
               wrapper.write(Types.INT, id);
            }
         }, true);
         installed = true;
      } catch (Throwable t) {
         ViaClient.LOGGER.error("Could not install the 1.17+ ping bridge; pings keep ViaBackwards' default handling", t);
      }
   }

   private static ViaPingBridge.PingIds ids(UserConnection user) {
      ViaPingBridge.PingIds ids = user.get(ViaPingBridge.PingIds.class);
      if (ids == null) {
         ids = new ViaPingBridge.PingIds();
         user.put(ids);
      }

      return ids;
   }

   static final class PingIds implements StorableObject {
      private static final int LIMIT = 4096;
      private final Map<Short, Integer> waiting = new LinkedHashMap<>();
      private short next = -32768;

      synchronized short toShort(int id) {
         short shortId = (short)id;
         if (shortId != id || this.waiting.containsKey(shortId)) {
            shortId = this.standIn();
         }

         this.waiting.put(shortId, id);
         if (this.waiting.size() > 4096) {
            Iterator<Short> oldest = this.waiting.keySet().iterator();
            oldest.next();
            oldest.remove();
         }

         return shortId;
      }

      synchronized Integer resolve(short shortId) {
         return this.waiting.remove(shortId);
      }

      private short standIn() {
         for (int tries = 0; tries < 65536; tries++) {
            short candidate = this.next++;
            if (!this.waiting.containsKey(candidate)) {
               return candidate;
            }
         }

         return this.next;
      }
   }
}
