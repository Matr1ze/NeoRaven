package xyz.daikirai.via.modern;

import com.viaversion.viarewind.protocol.v1_9to1_8.Protocol1_9To1_8;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.entitydata.EntityData;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.protocol.AbstractProtocol;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.packet.ServerboundPacketType;
import com.viaversion.viaversion.api.protocol.packet.mapping.PacketMapping;
import com.viaversion.viaversion.api.protocol.packet.mapping.PacketMappings;
import com.viaversion.viaversion.api.protocol.remapper.PacketHandler;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v1_8to1_9.packet.ClientboundPackets1_9;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Field;
import java.util.List;

/** Observe modern-only data at its last lossless protocol stage, preserving every original rewriter. */
public final class ViaOffhandProtocol {
    private static volatile boolean installed;
    private ViaOffhandProtocol() { }
    static boolean installed() { return installed; }

    static void install() throws ReflectiveOperationException {
        if (installed) return;
        final Protocol1_9To1_8 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol1_9To1_8.class);
        if (protocol == null) throw new IllegalStateException("ViaRewind 1.9 protocol unavailable");
        Field field = AbstractProtocol.class.getDeclaredField("clientboundMappings");
        field.setAccessible(true);
        PacketMappings mappings = (PacketMappings)field.get(protocol);
        Field serverboundField = AbstractProtocol.class.getDeclaredField("serverboundMappings");
        serverboundField.setAccessible(true);
        PacketMappings serverboundMappings = (PacketMappings)serverboundField.get(protocol);
        for (ClientboundPackets1_9 type : new ClientboundPackets1_9[] {
                ClientboundPackets1_9.CONTAINER_SET_SLOT,ClientboundPackets1_9.CONTAINER_SET_CONTENT,
                ClientboundPackets1_9.SET_EQUIPPED_ITEM,ClientboundPackets1_9.SET_ENTITY_DATA,
                ClientboundPackets1_9.ANIMATE,ClientboundPackets1_9.ENTITY_EVENT,
                ClientboundPackets1_9.REMOVE_ENTITIES,ClientboundPackets1_9.LOGIN,ClientboundPackets1_9.RESPAWN,ClientboundPackets1_9.COOLDOWN}) {
            if (mappings.mappedPacket(State.PLAY,type.getId())==null) throw new IllegalStateException("Missing Rewind mapping for "+type);
        }
        observe(mappings, ClientboundPackets1_9.CONTAINER_SET_SLOT, wrapper -> {
            byte window = wrapper.passthrough(Types.BYTE);
            short slot = wrapper.passthrough(Types.SHORT);
            Item item = wrapper.passthrough(Types.ITEM1_8);
            if (window == 0 && slot == 45) postItem(protocol, wrapper.user(), ViaOffhandStorage.LOCAL_ITEM, 0, item);
        });
        observe(mappings, ClientboundPackets1_9.CONTAINER_SET_CONTENT, wrapper -> {
            short window = wrapper.passthrough(Types.UNSIGNED_BYTE);
            Item[] items = wrapper.passthrough(Types.ITEM1_8_SHORT_ARRAY);
            if (window == 0 && items.length > 45) postItem(protocol, wrapper.user(), ViaOffhandStorage.LOCAL_ITEM, 0, items[45]);
        });
        observe(mappings, ClientboundPackets1_9.SET_EQUIPPED_ITEM, wrapper -> {
            int entity = wrapper.passthrough(Types.VAR_INT);
            int slot = wrapper.passthrough(Types.VAR_INT);
            Item item = wrapper.passthrough(Types.ITEM1_8);
            if (slot == 1) postItem(protocol, wrapper.user(), ViaOffhandStorage.REMOTE_ITEM, entity, item);
        });
        observe(mappings, ClientboundPackets1_9.SET_ENTITY_DATA, wrapper -> {
            int entity = wrapper.passthrough(Types.VAR_INT);
            List<EntityData> data = wrapper.passthrough(Types.ENTITY_DATA_LIST1_9);
            for (EntityData entry : data) {
                if (entry.id() == 0 && entry.getValue() instanceof Byte) {
                    storage(wrapper.user()).offer(ViaOffhandStorage.ELYTRA_FLAGS, entity, null,
                            ((Byte)entry.getValue()).byteValue() & 255);
                }
                if (entry.id() == 5 /* 1.9 hand state; index 6 is health */ && entry.getValue() instanceof Byte) {
                    int flags = ((Byte)entry.getValue()).byteValue();
                    storage(wrapper.user()).offer(ViaOffhandStorage.USE_FLAGS, entity, null, flags);
                }
            }
        });
        observe(mappings, ClientboundPackets1_9.ANIMATE, wrapper -> {
            int entity = wrapper.passthrough(Types.VAR_INT);
            short animation = wrapper.passthrough(Types.UNSIGNED_BYTE);
            if (animation == 3) storage(wrapper.user()).offer(ViaOffhandStorage.SWING, entity, null, 0);
        });
        observe(mappings, ClientboundPackets1_9.ENTITY_EVENT, wrapper -> {
            int entity = wrapper.passthrough(Types.INT);
            byte event = wrapper.passthrough(Types.BYTE);
            if (event == 9 || event == 30) storage(wrapper.user()).offer(ViaOffhandStorage.FINISH, entity, null, 0);
        });
        observe(mappings,ClientboundPackets1_9.COOLDOWN,wrapper -> {
            int item=wrapper.passthrough(Types.VAR_INT);
            int ticks=wrapper.passthrough(Types.VAR_INT);
            if(item==442) storage(wrapper.user()).offer(ViaOffhandStorage.COOLDOWN,item,null,ticks);
        });
        observe(mappings, ClientboundPackets1_9.REMOVE_ENTITIES, wrapper -> {
            int[] ids = wrapper.passthrough(Types.VAR_INT_ARRAY_PRIMITIVE);
            for (int id : ids) storage(wrapper.user()).offer(ViaOffhandStorage.REMOVE, id, null, 0);
        });
        observe(mappings, ClientboundPackets1_9.LOGIN, wrapper -> storage(wrapper.user()).offer(ViaOffhandStorage.RESET, 0, null, 0));
        observe(mappings, ClientboundPackets1_9.RESPAWN, wrapper -> storage(wrapper.user()).offer(ViaOffhandStorage.RESET, 0, null, 0));
        allowFallFlyingCommand(serverboundMappings);
        installed = true;
    }

    /** Rewind normally discards action 8, which did not exist on its vanilla 1.8 client. */
    private static void allowFallFlyingCommand(PacketMappings mappings) {
        // The mapping table is indexed by its INPUT (native 1.8) id, not the 1.9 output id.
        // 1.9 PLAYER_COMMAND's id aliases 1.8 COMMAND_SUGGESTION and corrupts tab completion.
        ServerboundPacketType type = com.viaversion.viaversion.protocols.v1_8to1_9.packet.ServerboundPackets1_8.PLAYER_COMMAND;
        PacketMapping mapping = mappings.mappedPacket(State.PLAY, type.getId());
        if (mapping == null) throw new IllegalStateException("Missing Rewind mapping for PLAYER_COMMAND");
        final PacketHandler original = mapping.handler();
        mapping.setHandler(wrapper -> {
            if (ViaNativePlayerState.usesModernCollisionShapes(wrapper.user())) {
                wrapper.passthrough(Types.VAR_INT); // entity id
                int action = wrapper.passthrough(Types.VAR_INT);
                wrapper.passthrough(Types.VAR_INT); // horse jump boost / reserved data
                if (action == 8) return; // START_FALL_FLYING; retain all newer protocol stages
                wrapper.resetReader();
            }
            if (original != null) original.handle(wrapper);
        });
    }

    private static void observe(PacketMappings mappings, ClientboundPackets1_9 type, final PacketHandler observer) {
        PacketMapping mapping = mappings.mappedPacket(State.PLAY, type.getId());
        if (mapping == null) throw new IllegalStateException("Missing Rewind mapping for " + type);
        final PacketHandler original = mapping.handler();
        mapping.setHandler(wrapper -> {
            if (ViaNativePlayerState.usesModernCollisionShapes(wrapper.user())) {
                // Passthrough buffers typed fields; resetReader restores that exact prefix for the
                // original handler. No raw ByteBuf position or shared packet payload is guessed.
                observer.handle(wrapper);
                wrapper.resetReader();
            }
            if (original != null) original.handle(wrapper);
        });
    }

    private static void postItem(Protocol1_9To1_8 protocol, UserConnection user, int kind, int entity, Item item) throws com.viaversion.viaversion.exception.InformativeException {
        Item rewritten = protocol.getItemRewriter().handleItemToClient(user, item == null ? null : item.copy());
        ByteBuf encoded = Unpooled.buffer();
        try {
            Types.ITEM1_8.write(encoded, rewritten);
            byte[] bytes = new byte[encoded.readableBytes()];
            encoded.readBytes(bytes);
            storage(user).offer(kind, entity, bytes, 0);
        } finally { encoded.release(); }
    }

    static ViaOffhandStorage storage(UserConnection user) {
        synchronized (user) {
            ViaOffhandStorage storage = user.get(ViaOffhandStorage.class);
            if (storage == null) { storage = new ViaOffhandStorage(); user.put(storage); }
            return storage;
        }
    }
}
