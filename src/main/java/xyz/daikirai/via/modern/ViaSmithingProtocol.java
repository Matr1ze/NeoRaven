package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v1_14to1_13_2.Protocol1_14To1_13_2;
import com.viaversion.viabackwards.protocol.v1_19_4to1_19_3.Protocol1_19_4To1_19_3;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.StorableObject;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.AbstractProtocol;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.packet.mapping.PacketMapping;
import com.viaversion.viaversion.api.protocol.packet.mapping.PacketMappings;
import com.viaversion.viaversion.api.protocol.remapper.PacketHandler;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v1_13_2to1_14.packet.ClientboundPackets1_14;
import com.viaversion.viaversion.protocols.v1_19_1to1_19_3.packet.ServerboundPackets1_19_3;
import com.viaversion.viaversion.protocols.v1_19_3to1_19_4.packet.ClientboundPackets1_19_4;
import java.lang.reflect.Field;

/** Carries the four-slot smithing menu through the two stages that cannot represent it. */
public final class ViaSmithingProtocol {
    public static final String GUI_ID = "boop:smithing";
    private static boolean installed;
    private ViaSmithingProtocol() { }

    static void install() throws ReflectiveOperationException {
        if (installed) return;
        final Protocol1_19_4To1_19_3 modern = Via.getManager().getProtocolManager().getProtocol(Protocol1_19_4To1_19_3.class);
        final Protocol1_14To1_13_2 legacy = Via.getManager().getProtocolManager().getProtocol(Protocol1_14To1_13_2.class);
        PacketMappings client = mappings(modern, "clientboundMappings");
        PacketMapping open = required(client, ClientboundPackets1_19_4.OPEN_SCREEN.getId());
        final PacketHandler originalOpen = open.handler();
        open.setHandler(wrapper -> {
            if (ViaNativePlayerState.usesModernCollisionShapes(wrapper.user())) {
                int window = wrapper.passthrough(Types.VAR_INT);
                int type = wrapper.passthrough(Types.VAR_INT);
                storage(wrapper.user()).window = type == 21 ? window : -1;
                if (type == 21) {
                    // ViaBackwards normally cancels the new template/base/addition/result menu.
                    // A neutral generic type transports it until the string-based legacy stage.
                    wrapper.set(Types.VAR_INT, 1, 0);
                    modern.getComponentRewriter().passthroughAndProcess(wrapper);
                    return;
                }
                wrapper.resetReader();
            }
            if (originalOpen != null) originalOpen.handle(wrapper);
        });

        PacketMapping oldOpen = required(mappings(legacy, "clientboundMappings"), ClientboundPackets1_14.OPEN_SCREEN.getId());
        final PacketHandler originalOldOpen = oldOpen.handler();
        oldOpen.setHandler(wrapper -> {
            if (ViaNativePlayerState.usesModernCollisionShapes(wrapper.user())) {
                int window = wrapper.passthrough(Types.VAR_INT);
                if (storage(wrapper.user()).window == window) {
                    wrapper.read(Types.VAR_INT); // neutral numeric menu type
                    com.viaversion.viaversion.libs.gson.JsonElement title = wrapper.read(Types.COMPONENT);
                    wrapper.clearPacket();
                    wrapper.write(Types.UNSIGNED_BYTE, (short) window);
                    wrapper.write(Types.STRING, GUI_ID);
                    legacy.getComponentRewriter().processText(wrapper.user(), title);
                    wrapper.write(Types.COMPONENT, title);
                    wrapper.write(Types.UNSIGNED_BYTE, (short) 4);
                    return;
                }
                wrapper.resetReader();
            }
            if (originalOldOpen != null) originalOldOpen.handle(wrapper);
        });
        clearOn(client, ClientboundPackets1_19_4.CONTAINER_CLOSE.getId());
        clearOn(mappings(modern, "serverboundMappings"), ServerboundPackets1_19_3.CONTAINER_CLOSE.getId());
        clearOn(client, ClientboundPackets1_19_4.LOGIN.getId());
        clearOn(client, ClientboundPackets1_19_4.RESPAWN.getId());
        installed = true;
    }

    private static void clearOn(PacketMappings mappings, int id) {
        PacketMapping mapping = required(mappings, id);
        final PacketHandler original = mapping.handler();
        mapping.setHandler(wrapper -> {
            Storage storage = wrapper.user().get(Storage.class);
            // Closing either side ends this transient menu identity. Do not reinterpret the
            // original close payload: different chain stages retain BYTE versus UNSIGNED_BYTE.
            if (storage != null) storage.window = -1;
            if (original != null) original.handle(wrapper);
        });
    }
    static Storage storage(UserConnection user) {
        Storage storage = user.get(Storage.class);
        if (storage == null) { storage = new Storage(); user.put(storage); }
        return storage;
    }
    static final class Storage implements StorableObject { int window = -1; }
    private static PacketMappings mappings(AbstractProtocol<?, ?, ?, ?> protocol, String name) throws ReflectiveOperationException {
        Field field = AbstractProtocol.class.getDeclaredField(name); field.setAccessible(true);
        return (PacketMappings) field.get(protocol);
    }
    private static PacketMapping required(PacketMappings mappings, int id) {
        PacketMapping mapping = mappings.mappedPacket(State.PLAY, id);
        if (mapping == null) throw new IllegalStateException("Missing smithing bridge mapping " + id);
        return mapping;
    }
}
