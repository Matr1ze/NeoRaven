package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.connection.ProtocolInfo;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.packet.PacketType;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.packet.provider.PacketTypeMap;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v1_12_2to1_13.rewriter.ItemPacketRewriter1_13;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Transports the actual 1.8 Forge handshake through modern plugin channels.
 * Some proxies encode FML|HS as legacy:fml|hs, which Via's 1.13 identifier validator
 * rejects because of the pipe. The FML payload format itself has not changed.
 * Incoming legacy aliases are accepted, but replies use Via's canonical fml:hs/fml:mp
 * mappings: returning the invalid legacy alias cannot be decoded by the peer's Via.
 * All other messages keep Via's normal handling. No Forge message is synthesized.
 */
final class ViaForgePayloadBridge {
    private static final String[] NATIVE = {"FML|HS", "FML", "FML|MP", "FORGE"};
    private static final String[] MODERN = {"legacy:fml|hs", "legacy:fml", "legacy:fml|mp", "legacy:forge"};

    private ViaForgePayloadBridge() { }

    /** Modern vanilla protocol translation does not implement the legacy Forge login protocol. */
    static ByteBuf handshake(ViaSession session, ByteBuf packet, ByteBufAllocator allocator) throws Exception {
        if (!session.user.isClientSide() || session.target.olderThan(ProtocolVersion.v1_13)
                || session.user.getProtocolInfo().getClientState() != State.HANDSHAKE) return null;
        ByteBuf copy = packet.duplicate();
        if (Types.VAR_INT.readPrimitive(copy) != 0 || Types.VAR_INT.readPrimitive(copy) != 47) return null;
        String host = Types.STRING.read(copy);
        int port = copy.readUnsignedShort();
        int intent = Types.VAR_INT.readPrimitive(copy);
        String marker = "\0FML\0";
        if (intent != 2 || copy.isReadable() || !host.endsWith(marker)) return null;
        ByteBuf result = allocator.buffer(packet.readableBytes());
        try {
            Types.VAR_INT.writePrimitive(result, 0);
            Types.VAR_INT.writePrimitive(result, 47); // Via still performs the actual version rewrite.
            Types.STRING.write(result, host.substring(0, host.length() - marker.length()));
            result.writeShort(port);
            Types.VAR_INT.writePrimitive(result, intent);
            return result;
        } catch (Exception | Error failure) {
            result.release();
            throw failure;
        }
    }

    /** Returns a new owned buffer, or null when Via should handle the original packet. */
    static ByteBuf incoming(UserConnection user, ByteBuf packet, ByteBufAllocator allocator) throws Exception {
        Protocol<?, ?, ?, ?> protocol = modernProtocol(user);
        if (protocol == null) return null;
        PacketType type = protocol.getPacketTypesProvider().unmappedClientboundType(State.PLAY, "CUSTOM_PAYLOAD");
        if (type == null) return null;
        return rewrite(packet, allocator, type.getId(), 0x3F, true);
    }

    /** Returns a new owned buffer, or null when Via should handle the original packet. */
    static ByteBuf outgoing(UserConnection user, ByteBuf packet, ByteBufAllocator allocator) throws Exception {
        Protocol<?, ?, ?, ?> protocol = modernProtocol(user);
        if (protocol == null) return null;
        PacketTypeMap<?> types = protocol.getPacketTypesProvider().mappedServerboundPacketTypes().get(State.PLAY);
        PacketType type = types == null ? null : types.typeByName("CUSTOM_PAYLOAD");
        if (type == null) return null;
        return rewrite(packet, allocator, 0x17, type.getId(), false);
    }

    private static Protocol<?, ?, ?, ?> modernProtocol(UserConnection user) {
        ProtocolInfo info = user.getProtocolInfo();
        if (!user.isClientSide() || !user.shouldTransformPacket()
                || !ProtocolVersion.v1_8.equals(info.protocolVersion())
                || info.serverProtocolVersion() == null
                || info.serverProtocolVersion().olderThan(ProtocolVersion.v1_13)
                || info.getClientState() != State.PLAY || info.getServerState() != State.PLAY) return null;
        List<Protocol> pipes = info.getPipeline().pipes();
        for (int i = pipes.size() - 1; i >= 0; i--) {
            if (!pipes.get(i).isBaseProtocol()) return pipes.get(i);
        }
        return null;
    }

    private static ByteBuf rewrite(ByteBuf packet, ByteBufAllocator allocator,
                                   int sourceId, int targetId, boolean incoming) throws Exception {
        ByteBuf copy = packet.duplicate();
        if (Types.VAR_INT.readPrimitive(copy) != sourceId) return null;
        String channel = Types.STRING.read(copy);
        String rewritten = forgeChannel(channel, incoming);
        byte[] registration = null;
        if (rewritten == null) {
            boolean register = channel.equals(incoming ? "minecraft:register" : "REGISTER");
            boolean unregister = channel.equals(incoming ? "minecraft:unregister" : "UNREGISTER");
            if (!register && !unregister) return null;
            String[] channels = copy.toString(copy.readerIndex(), copy.readableBytes(), StandardCharsets.UTF_8).split("\0");
            boolean containsForge = false;
            for (String entry : channels) containsForge |= forgeChannel(entry, incoming) != null;
            if (!containsForge) return null;
            List<String> translated = new ArrayList<>();
            for (String entry : channels) {
                String mapped = forgeChannel(entry, incoming);
                if (mapped == null) mapped = incoming
                        ? ItemPacketRewriter1_13.getOldPluginChannelId(entry)
                        : ItemPacketRewriter1_13.getNewPluginChannelId(entry);
                if (mapped != null) translated.add(mapped);
            }
            registration = String.join("\0", translated).getBytes(StandardCharsets.UTF_8);
            rewritten = incoming ? (register ? "REGISTER" : "UNREGISTER")
                    : (register ? "minecraft:register" : "minecraft:unregister");
        }

        ByteBuf result = allocator.buffer(copy.readableBytes() + 128);
        try {
            Types.VAR_INT.writePrimitive(result, targetId);
            Types.STRING.write(result, rewritten);
            if (registration == null) result.writeBytes(copy, copy.readerIndex(), copy.readableBytes());
            else result.writeBytes(registration);
            return result;
        } catch (Exception | Error failure) {
            result.release();
            throw failure;
        }
    }

    private static String forgeChannel(String channel, boolean incoming) {
        if (!incoming) {
            // These are the two Forge entries shipped in channelmappings-1.13.json.
            // A proxy's incoming legacy alias is not a reversible outgoing mapping.
            if (!"FML|HS".equals(channel) && !"FML|MP".equals(channel)) return null;
            return ItemPacketRewriter1_13.getNewPluginChannelId(channel);
        }
        for (int i = 0; i < MODERN.length; i++) if (MODERN[i].equals(channel)) return NATIVE[i];
        return null;
    }
}
