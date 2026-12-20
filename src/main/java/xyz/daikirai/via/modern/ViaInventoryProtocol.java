package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v1_17_1to1_17.Protocol1_17_1To1_17;
import com.viaversion.viabackwards.protocol.v1_17to1_16_4.Protocol1_17To1_16_4;
import com.viaversion.viabackwards.protocol.v1_17to1_16_4.storage.PlayerLastCursorItem;
import com.viaversion.viabackwards.protocol.v1_17to1_16_4.storage.ProtocolStorables1_17;
import com.viaversion.viarewind.protocol.v1_9to1_8.Protocol1_9To1_8;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.StorableObject;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.protocol.AbstractProtocol;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.packet.mapping.PacketMapping;
import com.viaversion.viaversion.api.protocol.packet.mapping.PacketMappings;
import com.viaversion.viaversion.api.protocol.remapper.PacketHandler;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v1_16_1to1_16_2.packet.ServerboundPackets1_16_2;
import com.viaversion.viaversion.protocols.v1_16_4to1_17.packet.ServerboundPackets1_17;
import com.viaversion.viaversion.protocols.v1_17to1_17_1.packet.ClientboundPackets1_17_1;
import com.viaversion.viaversion.protocols.v1_8to1_9.packet.ClientboundPackets1_9;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;

public final class ViaInventoryProtocol {
   private static volatile boolean installed;

   private ViaInventoryProtocol() {
   }

   static boolean installed() {
      return installed;
   }

   static void install() throws ReflectiveOperationException {
      if (!installed) {
         Protocol1_17To1_16_4 prediction = Via.getManager().getProtocolManager().getProtocol(Protocol1_17To1_16_4.class);
         Protocol1_17_1To1_17 states = Via.getManager().getProtocolManager().getProtocol(Protocol1_17_1To1_17.class);
         PacketMapping click = required(mappings(prediction, "serverboundMappings"), ServerboundPackets1_16_2.CONTAINER_CLICK.getId());
         PacketHandler original = click.handler();
         click.setHandler(wrapper -> {
            if (nativeClient(wrapper.user())) {
               byte window = wrapper.passthrough(Types.BYTE);
               short slot = wrapper.passthrough(Types.SHORT);
               byte button = wrapper.passthrough(Types.BYTE);
               short action = wrapper.passthrough(Types.SHORT);
               int mode = wrapper.passthrough(Types.VAR_INT);
               wrapper.passthrough(Types.ITEM1_13_2);
               ViaInventoryBridge.Prediction captured = storage(wrapper.user()).take(window & 255, action, button, mode);
               if (captured != null && captured.changed.size() <= 128) {
                  Map<Short, Item> changed = new LinkedHashMap<>();

                  for (Entry<Short, Item> entry : captured.changed.entrySet()) {
                     changed.put(entry.getKey(), to1_17(wrapper.user(), entry.getValue()));
                  }

                  Item carried = to1_17(wrapper.user(), captured.carried);
                  wrapper.clearPacket();
                  wrapper.write(Types.BYTE, window);
                  wrapper.write(Types.SHORT, slot);
                  wrapper.write(Types.BYTE, button);
                  wrapper.write(Types.VAR_INT, mode);
                  wrapper.write(Types.VAR_INT, changed.size());

                  for (Entry<Short, Item> entry : changed.entrySet()) {
                     wrapper.write(Types.SHORT, entry.getKey());
                     wrapper.write(Types.ITEM1_13_2, entry.getValue());
                  }

                  wrapper.write(Types.ITEM1_13_2, carried);
                  PlayerLastCursorItem cursor = wrapper.user().<ProtocolStorables1_17>storables(prediction).playerLastCursorItem();
                  if (cursor != null) {
                     cursor.setLastCursorItem(carried);
                  }

                  if (wrapper.user().getProtocolInfo().getPipeline().contains(Protocol1_17_1To1_17.class)) {
                     storage(wrapper.user()).preciseClick = wrapper;
                  }

                  return;
               }

               wrapper.resetReader();
            }

            if (original != null) {
               original.handle(wrapper);
            }
         });
         PacketMappings client = mappings(states, "clientboundMappings");
         observe(client, ClientboundPackets1_17_1.CONTAINER_SET_SLOT.getId(), wrapper -> {
            int window = wrapper.passthrough(Types.BYTE) & 255;
            int state = wrapper.passthrough(Types.VAR_INT);
            if (window != 255 && window != 254) {
               storage(wrapper.user()).stateIds.put(window, state);
            }
         });
         observe(client, ClientboundPackets1_17_1.CONTAINER_SET_CONTENT.getId(), wrapper -> {
            int window = wrapper.passthrough(Types.UNSIGNED_BYTE);
            int state = wrapper.passthrough(Types.VAR_INT);
            storage(wrapper.user()).stateIds.put(window, state);
         });
         observe(client, ClientboundPackets1_17_1.CONTAINER_CLOSE.getId(), wrapper -> storage(wrapper.user()).close(wrapper.passthrough(Types.UNSIGNED_BYTE)));
         PacketMappings reset = mappings(Via.getManager().getProtocolManager().getProtocol(Protocol1_9To1_8.class), "clientboundMappings");
         observe(reset, ClientboundPackets1_9.LOGIN.getId(), wrapper -> storage(wrapper.user()).reset());
         observe(reset, ClientboundPackets1_9.RESPAWN.getId(), wrapper -> storage(wrapper.user()).reset());
         PacketMappings server = mappings(states, "serverboundMappings");
         observe(server, ServerboundPackets1_17.CONTAINER_CLOSE.getId(), wrapper -> storage(wrapper.user()).close(wrapper.passthrough(Types.BYTE) & 255));
         PacketMapping stateClick = required(server, ServerboundPackets1_17.CONTAINER_CLICK.getId());
         PacketHandler originalState = stateClick.handler();
         stateClick.setHandler(wrapper -> {
            ViaInventoryProtocol.Storage storage = storage(wrapper.user());
            boolean precise = storage.preciseClick == wrapper;
            if (precise) {
               storage.preciseClick = null;
            }

            if (originalState != null) {
               originalState.handle(wrapper);
            }

            if (precise) {
               int window = wrapper.get(Types.BYTE, 0) & 255;
               Integer state = storage.stateIds.get(window);
               wrapper.set(Types.VAR_INT, 0, state == null ? 0 : state);
            }
         });
         installed = true;
      }
   }

   private static boolean nativeClient(UserConnection user) {
      return user.getProtocolInfo().protocolVersion().getVersion() == 47;
   }

   private static Item to1_17(UserConnection user, Item nativeItem) {
      Item item = nativeItem == null ? null : nativeItem.copy();

      for (Protocol protocol : user.getProtocolInfo().getPipeline().pipes()) {
         if (!protocol.isBaseProtocol() && protocol.getItemRewriter() != null) {
            item = protocol.getItemRewriter().handleItemToServer(user, item);
         }

         if (protocol instanceof Protocol1_17To1_16_4) {
            return item;
         }
      }

      throw new IllegalStateException("Missing 1.17 inventory prediction stage");
   }

   private static void observe(PacketMappings mappings, int id, PacketHandler observer) {
      PacketMapping mapping = required(mappings, id);
      PacketHandler original = mapping.handler();
      mapping.setHandler(wrapper -> {
         if (nativeClient(wrapper.user())) {
            observer.handle(wrapper);
            wrapper.resetReader();
         }

         if (original != null) {
            original.handle(wrapper);
         }
      });
   }

   private static PacketMappings mappings(AbstractProtocol<?, ?, ?, ?> protocol, String name) throws ReflectiveOperationException {
      Field field = AbstractProtocol.class.getDeclaredField(name);
      field.setAccessible(true);
      return (PacketMappings)field.get(protocol);
   }

   private static PacketMapping required(PacketMappings mappings, int id) {
      PacketMapping mapping = mappings.mappedPacket(State.PLAY, id);
      if (mapping == null) {
         throw new IllegalStateException("Missing modern inventory mapping " + id);
      } else {
         return mapping;
      }
   }

   static ViaInventoryProtocol.Storage storage(UserConnection user) {
      synchronized (user) {
         ViaInventoryProtocol.Storage storage = user.get(ViaInventoryProtocol.Storage.class);
         if (storage == null) {
            storage = new ViaInventoryProtocol.Storage();
            user.put(storage);
         }

         return storage;
      }
   }

   private static final class Pending {
      final int window;
      final int button;
      final int mode;
      final ViaInventoryBridge.Prediction prediction;

      Pending(int window, int button, int mode, ViaInventoryBridge.Prediction prediction) {
         this.window = window;
         this.button = button;
         this.mode = mode;
         this.prediction = prediction;
      }
   }

   static final class Storage implements StorableObject {
      private final Map<Long, ViaInventoryProtocol.Pending> pending = new LinkedHashMap<>();
      final Map<Integer, Integer> stateIds = new HashMap<>();
      PacketWrapper preciseClick;

      synchronized void record(int window, short action, int button, int mode, ViaInventoryBridge.Prediction prediction) {
         this.pending.put(key(window, action), new ViaInventoryProtocol.Pending(window, button, mode, prediction));

         while (this.pending.size() > 128) {
            this.pending.remove(this.pending.keySet().iterator().next());
         }
      }

      synchronized ViaInventoryBridge.Prediction take(int window, short action, int button, int mode) {
         ViaInventoryProtocol.Pending value = this.pending.remove(key(window, action));
         return value != null && value.button == button && value.mode == mode ? value.prediction : null;
      }

      synchronized void close(int window) {
         this.stateIds.remove(window);
         Iterator<ViaInventoryProtocol.Pending> iterator = this.pending.values().iterator();

         while (iterator.hasNext()) {
            if (iterator.next().window == window) {
               iterator.remove();
            }
         }

         this.preciseClick = null;
      }

      synchronized void reset() {
         this.pending.clear();
         this.stateIds.clear();
         this.preciseClick = null;
      }

      private static long key(int window, short action) {
         return (long)window << 16 | action & 65535L;
      }
   }
}
