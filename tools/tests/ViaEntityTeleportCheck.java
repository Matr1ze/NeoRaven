package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import com.viaversion.viarewind.protocol.v1_9to1_8.Protocol1_9To1_8;
import com.viaversion.viarewind.protocol.v1_9to1_8.storage.EntityTracker1_9;
import com.viaversion.viaversion.api.minecraft.entities.EntityTypes1_9;
import com.viaversion.viaversion.libs.fastutil.ints.IntArrayList;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.S18PacketEntityTeleport;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.Permission;

/** Real 26.3 entity movement payloads must be completely consumed by the native S18 reader. */
public final class ViaEntityTeleportCheck {
    private static int assertions;
    private static final class Fixture implements AutoCloseable {
        final Object shared;
        final EmbeddedChannel channel;
        final UserConnection user;
        Fixture() throws Exception {
            Class<?> type = Class.forName("xyz.daikirai.via.modern.ViaMovementOrderCheck$Fixture");
            Constructor<?> ctor = type.getDeclaredConstructor(); ctor.setAccessible(true);
            shared = ctor.newInstance();
            Field channelField = type.getDeclaredField("channel"); channelField.setAccessible(true);
            channel = (EmbeddedChannel) channelField.get(shared);
            Field userField = type.getDeclaredField("user"); userField.setAccessible(true);
            user = (UserConnection) userField.get(shared);
        }
        @Override public void close() throws Exception {
            Method close = shared.getClass().getDeclaredMethod("close"); close.setAccessible(true); close.invoke(shared);
        }
    }
    public static void main(String[] args) {
        int exit = 0;
        try {
            System.setSecurityManager(new SecurityManager() {
                @Override public void checkPermission(Permission permission) { }
                @Override public void checkConnect(String host, int port) { throw new SecurityException("No sockets in entity teleport replay"); }
                @Override public void checkListen(int port) { throw new SecurityException("No listeners in entity teleport replay"); }
                @Override public void checkAccept(String host, int port) { throw new SecurityException("No accepts in entity teleport replay"); }
            });
            File config = new File(args[0]); config.mkdirs();
            Files.write(new File(config, "viaversion.yml").toPath(), "checkforupdates: false\ncheck-for-updates: false\n".getBytes(StandardCharsets.UTF_8));
            ViaClient.load(config, "entity-teleport-replay");
            require(ViaClient.ready(), "Actual Via bootstrap: " + ViaClient.problem());
            ViaClient.setDebug(false);
            for (int kind = 0; kind < 4; kind++) {
                boolean teleport = kind == 2;
                boolean vehicle = kind == 3;
                try (Fixture f = new Fixture()) {
                    if (vehicle) {
                        EntityTracker1_9 tracker = (EntityTracker1_9) f.user.getEntityTracker(Protocol1_9To1_8.class);
                        tracker.addEntity(123, EntityTypes1_9.EntityType.MINECART);
                        tracker.setPassengers(123, new IntArrayList(new int[] { 1 }));
                    }
                    ByteBuf packet = Unpooled.buffer();
                    Types.VAR_INT.writePrimitive(packet, (vehicle ? ClientboundPackets26_3.MOVE_VEHICLE : teleport ? ClientboundPackets26_3.TELEPORT_ENTITY : ClientboundPackets26_3.ENTITY_POSITION_SYNC).getId());
                    if (!vehicle) Types.VAR_INT.writePrimitive(packet, 123);
                    if (!teleport && !vehicle) {
                        Types.VAR_INT.writePrimitive(packet, kind); // PositionPath.LINEAR / STEPPED
                        if (kind == 1) {
                            Types.VAR_INT.writePrimitive(packet, 2); // Two absolute position steps.
                            packet.writeDouble(9D).writeDouble(64D).writeDouble(-8D);
                            Types.VAR_INT.writePrimitive(packet, 1);
                        }
                    }
                    packet.writeDouble(10.25D).writeDouble(64.5D).writeDouble(-8.75D);
                    if (kind == 1) Types.VAR_INT.writePrimitive(packet, 4);
                    if (teleport) packet.writeDouble(0D).writeDouble(0D).writeDouble(0D);
                    packet.writeFloat(43.25F).writeFloat(-21.5F);
                    if (teleport) packet.writeInt(0); // Absolute position, rotation, velocity.
                    if (!vehicle) packet.writeBoolean(true);
                    f.channel.writeInbound(packet); f.channel.runPendingTasks();
                    int count = 0;
                    Object next;
                    while ((next = f.channel.readInbound()) != null) {
                        require(next instanceof ByteBuf, "Actual native codec bytes");
                        ByteBuf translated = (ByteBuf) next;
                        try {
                            int id = Types.VAR_INT.readPrimitive(translated);
                            System.out.println((teleport ? "TELEPORT_ENTITY" : "ENTITY_POSITION_SYNC") + " -> native=" + id + " bytes=" + translated.readableBytes());
                            if (id == 0x18) {
                                S18PacketEntityTeleport nativePacket = new S18PacketEntityTeleport();
                                nativePacket.readPacketData(new PacketBuffer(translated));
                                require(!translated.isReadable(), "Native S18 consumes complete movement payload; trailing=" + translated.readableBytes());
                                require(nativePacket.getEntityId() == 123, "Entity id retained");
                                require(nativePacket.getX() == 328 && nativePacket.getY() == 2064 && nativePacket.getZ() == -280, "Native fixed-point coordinates retained");
                                count++;
                            } else if (id == 0x12 && teleport) {
                                S12PacketEntityVelocity velocity = new S12PacketEntityVelocity();
                                velocity.readPacketData(new PacketBuffer(translated));
                                require(!translated.isReadable(), "Native S12 consumes the separate velocity effect");
                            } else throw new AssertionError("Unexpected native packet " + id);
                        } finally { translated.release(); }
                    }
                    require(count == 1, "Exactly one native teleport per server entity move");
                }
            }
            if (args.length > 1) official(Paths.get(args[1]));
            System.out.println("PASS ViaEntityTeleportCheck (" + assertions + " assertions; no sockets opened)");
        } catch (Throwable failure) { failure.printStackTrace(); exit = 1; }
        finally { System.exit(exit); }
    }
    private static void official(Path fixtures) throws Exception {
        for (int entity : new int[] { 1, 9002, 9003, 9004 }) {
            for (String kind : new String[] { "linear", "stepped", "teleport" }) {
                try (Fixture f = new Fixture()) {
                    if (entity != 1) {
                        receive(f, fixtures.resolve("spawn_" + entity + ".bin"), ClientboundPackets26_3.ADD_ENTITY);
                        Object spawn;
                        while ((spawn = f.channel.readInbound()) != null) ((ByteBuf) spawn).release();
                        EntityTracker1_9 tracker = (EntityTracker1_9) f.user.getEntityTracker(Protocol1_9To1_8.class);
                        require(tracker.hasEntity(entity), "Official spawn reaches native tracker: " + entity);
                    }
                    receive(f, fixtures.resolve(kind + "_" + entity + ".bin"), kind.equals("teleport") ? ClientboundPackets26_3.TELEPORT_ENTITY : ClientboundPackets26_3.ENTITY_POSITION_SYNC);
                    int count = decode(f, entity, entity == 9004 ? 2070 : 2064);
                    require(count == 1, "Official " + kind + " has exactly one native entity teleport: " + entity);
                    if (entity == 9004) {
                        EntityTracker1_9 tracker = (EntityTracker1_9) f.user.getEntityTracker(Protocol1_9To1_8.class);
                        tracker.setPassengers(entity, new IntArrayList(new int[] { 1 }));
                        receive(f, fixtures.resolve("vehicle.bin"), ClientboundPackets26_3.MOVE_VEHICLE);
                        require(decode(f, entity, 2070) == 1, "Official mounted vehicle has one complete native teleport");
                    }
                }
            }
        }
    }
    private static void receive(Fixture f, Path payload, ClientboundPackets26_3 type) throws Exception {
        ByteBuf packet = Unpooled.buffer();
        Types.VAR_INT.writePrimitive(packet, type.getId()); packet.writeBytes(Files.readAllBytes(payload));
        f.channel.writeInbound(packet); f.channel.runPendingTasks();
    }
    private static int decode(Fixture f, int entity, int y) throws Exception {
        int count = 0; Object next;
        while ((next = f.channel.readInbound()) != null) {
            ByteBuf translated = (ByteBuf) next;
            try {
                int id = Types.VAR_INT.readPrimitive(translated);
                if (id == 0x18) {
                    S18PacketEntityTeleport packet = new S18PacketEntityTeleport(); packet.readPacketData(new PacketBuffer(translated));
                    require(!translated.isReadable(), "Official registered entity S18 leaves no trailing bytes; entity=" + entity + " extra=" + translated.readableBytes());
                    require(packet.getEntityId() == entity, "Official entity id retained");
                    require(packet.getX() == 328 && packet.getY() == y && packet.getZ() == -280, "Official entity fixed-point position retained");
                    count++;
                } else if (id == 0x12) {
                    S12PacketEntityVelocity velocity = new S12PacketEntityVelocity(); velocity.readPacketData(new PacketBuffer(translated));
                    require(!translated.isReadable(), "Official velocity effect has no trailing bytes");
                } else throw new AssertionError("Unexpected registered-entity movement packet " + id);
            } finally { translated.release(); }
        }
        return count;
    }
    private static void require(boolean condition, String message) { assertions++; if (!condition) throw new AssertionError(message); }
}
