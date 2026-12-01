package xyz.daikirai.via.modern;

import com.google.gson.*;
import com.viaversion.viabackwards.protocol.v26_3to26_2.Protocol26_3To26_2;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.FullMappings;
import com.viaversion.viaversion.api.minecraft.Holder;
import com.viaversion.viaversion.api.minecraft.SoundEvent;
import com.viaversion.viaversion.api.minecraft.Particle;
import com.viaversion.viaversion.api.minecraft.Vector3d;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.*;
import java.lang.reflect.*;
import java.security.Permission;
import java.util.*;
import net.minecraft.client.audio.*;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.S27PacketExplosion;
import net.minecraft.util.BlockPos;
import net.minecraft.util.Vec3;
import sun.misc.Unsafe;

/** Real 47 -> 777 codecs, native sound JSON parser, and sound generation isolation. No audio device. */
public final class ViaModernSoundCheck {
    private static int assertions;
    public static void main(String[] args) throws Exception {
        System.setSecurityManager(new SecurityManager() {
            public void checkPermission(Permission permission) { }
            public void checkConnect(String host, int port) { throw new SecurityException("No sockets"); }
            public void checkListen(int port) { throw new SecurityException("No sockets"); }
        });
        int exit = 0;
        try {
            ViaClient.load(new File(args[0]), "modern-sound-check");
            require(ViaClient.ready(), "Via initialized: " + ViaClient.problem());
            ViaModernSoundProtocol.install();
            Field installed = ViaModernSoundProtocol.class.getDeclaredField("installed"); installed.setAccessible(true);
            require(installed.getBoolean(null), "Sound bridge installed after complete mappings");
            assets();
            Class<?> fixture = Class.forName("xyz.daikirai.via.modern.ViaMovementOrderCheck$Fixture");
            Constructor<?> ctor = fixture.getDeclaredConstructor(); ctor.setAccessible(true);
            Object replay = ctor.newInstance();
            Field uf = fixture.getDeclaredField("user"), cf = fixture.getDeclaredField("channel"); uf.setAccessible(true); cf.setAccessible(true);
            Method close = fixture.getDeclaredMethod("close"); close.setAccessible(true);
            try {
                UserConnection user = (UserConnection)uf.get(replay); EmbeddedChannel channel = (EmbeddedChannel)cf.get(replay);
                packets(user, channel);
                windExplosions(user, channel);
            }
            finally { close.invoke(replay); }
            generations();
            System.out.println("PASS ViaModernSoundCheck (" + assertions + " assertions; full real downgrade pipeline, totem status35, native sound parser, 111 original OGG headers and packet-owned wind bursts; no sockets or audio device)");
        } catch (Throwable failure) { failure.printStackTrace(); exit = 1; }
        System.exit(exit);
    }
    private static void assets() throws Exception {
        Gson gson = new GsonBuilder().registerTypeAdapter(SoundList.class, new SoundListSerializer()).create();
        JsonObject root;
        try (Reader reader = new InputStreamReader(ViaModernSoundCheck.class.getResourceAsStream("/assets/boop/sounds.json"), "UTF-8")) {
            root = new JsonParser().parse(reader).getAsJsonObject();
        }
        Set<String> files = new HashSet<String>();
        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            SoundList list = gson.fromJson(entry.getValue(), SoundList.class);
            require(list.getSoundCategory() != null && !list.getSoundList().isEmpty(), "Native 1.8 parser accepts category and samples: " + entry.getKey());
            for (JsonElement sample : entry.getValue().getAsJsonObject().getAsJsonArray("sounds"))
                files.add(sample.getAsJsonObject().get("name").getAsString());
        }
        require(root.entrySet().size() == 450, "All 45 events registered for ten modern source categories");
        require(files.size() == 111, "111 distinct original sound samples bundled");
        for (String event : new String[]{"block.respawn_anchor.ambient", "block.respawn_anchor.charge",
                "block.respawn_anchor.deplete", "block.respawn_anchor.set_spawn"}) {
            for (String source : new String[]{"master", "music", "record", "weather", "block", "hostile", "neutral", "player", "ambient", "voice"}) {
                require(root.has("modern." + source + "." + event), "26.3 respawn-anchor event registered in " + source + ": " + event);
            }
        }
        for (String event : new String[]{"entity.wind_charge.throw", "entity.wind_charge.wind_burst", "entity.breeze.charge", "entity.breeze.shoot", "entity.breeze.wind_burst"}) {
            require(ViaModernSoundProtocol.supports(event), "Wind event intercepted before any legacy fallback: " + event);
            JsonArray sounds = root.getAsJsonObject("modern.block." + event).getAsJsonArray("sounds");
            for (JsonElement sample : sounds)
                require(!sample.getAsJsonObject().get("name").getAsString().contains("explode"), "No old explosion sample substituted for wind: " + event);
        }
        require(root.getAsJsonObject("modern.block.entity.wind_charge.wind_burst").getAsJsonArray("sounds")
                .get(0).getAsJsonObject().get("pitch").getAsFloat() == 1.25F, "Official wind-charge per-sample pitch retained");
        require(root.getAsJsonObject("modern.block.entity.breeze.wind_burst").getAsJsonArray("sounds")
                .get(0).getAsJsonObject().get("pitch").getAsFloat() == 1.2F, "Official breeze per-sample pitch retained");
        JsonObject manifest;
        try (Reader reader = new InputStreamReader(ViaModernSoundCheck.class.getResourceAsStream("/assets/boop/modern_wind_charge_sound_import.json"), "UTF-8")) {
            manifest = new JsonParser().parse(reader).getAsJsonObject();
        }
        require(manifest.getAsJsonArray("samples").size() == 11, "11 official wind-charge/breeze sample hashes recorded");
        for (JsonElement entry : manifest.getAsJsonArray("samples")) {
            JsonObject sample = entry.getAsJsonObject();
            try (InputStream stream = ViaModernSoundCheck.class.getResourceAsStream("/" + sample.get("path").getAsString())) {
                java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-1");
                byte[] chunk = new byte[8192]; int read, bytes = 0;
                while ((read = stream.read(chunk)) != -1) { digest.update(chunk, 0, read); bytes += read; }
                StringBuilder hash = new StringBuilder(); for (byte b : digest.digest()) hash.append(String.format("%02x", b & 255));
                require(hash.toString().equals(sample.get("sha1").getAsString()) && bytes == sample.get("bytes").getAsInt(),
                        "Bundled bytes match exact official 26.3 sample: " + sample.get("asset").getAsString());
            }
        }
        for (String file : files) {
            String resource = "/assets/" + file.replace(':', '/') + ".ogg";
            resource = resource.replace("/boop/", "/boop/sounds/");
            try (InputStream stream = ViaModernSoundCheck.class.getResourceAsStream(resource)) {
                require(stream != null && stream.read() == 'O' && stream.read() == 'g' && stream.read() == 'g' && stream.read() == 'S', "Bundled OGG exists: " + file);
            }
        }
    }
    private static ByteBuf packet(ClientboundPackets26_3 type) throws Exception {
        ByteBuf buffer = Unpooled.buffer(); Types.VAR_INT.writePrimitive(buffer, type.getId()); return buffer;
    }
    private static int receive(EmbeddedChannel channel, ByteBuf packet) {
        try { channel.writeInbound(packet); }
        catch (Exception exception) {
            boolean cancelled = false;
            for (Throwable cause = exception; cause != null; cause = cause.getCause())
                if (cause instanceof com.viaversion.viaversion.exception.CancelCodecException) cancelled = true;
            if (!cancelled) throw exception;
        }
        channel.runPendingTasks();
        int count = 0; Object value;
        while ((value = channel.readInbound()) != null) { count++; if (value instanceof ByteBuf) ((ByteBuf)value).release(); }
        return count;
    }
    private static void packets(UserConnection user, EmbeddedChannel channel) throws Exception {
        Protocol26_3To26_2 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol26_3To26_2.class);
        FullMappings mappings = protocol.getMappingData().getFullSoundMappings();
        ViaModernSoundProtocol.Storage state = ViaModernSoundProtocol.storage(user); state.pending.clear();
        String[] names;
        try (Reader reader = new InputStreamReader(ViaModernSoundCheck.class.getResourceAsStream("/assets/boop/modern_sound_catalog.json"), "UTF-8")) {
            names = new Gson().fromJson(reader, String[].class);
        }
        for (String name : names) {
            int id = mappings.id(name); require(id >= 0, "Exact source registry identifier: " + name);
            ByteBuf buffer = packet(ClientboundPackets26_3.SOUND);
            Types.SOUND_EVENT.write(buffer, Holder.of(id)); Types.VAR_INT.writePrimitive(buffer, 7);
            buffer.writeInt(-81); buffer.writeInt(520); buffer.writeInt(39); buffer.writeFloat(.75F); buffer.writeFloat(1.25F); buffer.writeLong(123L);
            require(receive(channel, buffer) == 0, "One modern sound emits no duplicate legacy packet: " + name);
            ViaModernSoundProtocol.Event event = state.pending.poll();
            require(event != null && event.name.equals(name) && event.source == 7 && event.entity == -1
                    && event.x == -81 / 8.0F && event.y == 65 && event.z == 39 / 8.0F
                    && event.volume == .75F && event.pitch == 1.25F && state.pending.isEmpty(), "Complete source fields preserved: " + name);
        }
        ByteBuf buffer = packet(ClientboundPackets26_3.SOUND_ENTITY);
        Types.SOUND_EVENT.write(buffer, Holder.of(new SoundEvent("minecraft:item.crossbow.shoot", null)));
        Types.VAR_INT.writePrimitive(buffer, 5); Types.VAR_INT.writePrimitive(buffer, 42); buffer.writeFloat(1); buffer.writeFloat(.9F); buffer.writeLong(7);
        require(receive(channel, buffer) == 0, "Direct sound holder remains a modern sound and cancels legacy substitute");
        ViaModernSoundProtocol.Event event = state.pending.poll();
        require(event != null && event.entity == 42 && event.source == 5 && event.name.equals("item.crossbow.shoot"), "Entity sound retains source id and category");
        buffer = packet(ClientboundPackets26_3.ENTITY_EVENT); buffer.writeInt(42); buffer.writeByte(35);
        require(receive(channel, buffer) == 0, "Totem status suppresses old guardian substitute");
        event = state.pending.poll();
        require(event != null && event.name.equals("item.totem.use") && event.entity == 42 && event.volume == 1 && event.pitch == 1,
                "Status35 plays the actual totem event without requiring a server SOUND packet");
        buffer = packet(ClientboundPackets26_3.STOP_SOUND); buffer.writeByte(3); Types.VAR_INT.writePrimitive(buffer, 7); Types.STRING.write(buffer, "minecraft:item.crossbow.shoot");
        receive(channel, buffer); event = state.pending.poll();
        require(event != null && event.kind == 1 && event.name.equals("item.crossbow.shoot") && event.source == 7, "Stop sound preserves event and source filter");
        buffer = packet(ClientboundPackets26_3.SOUND);
        Types.SOUND_EVENT.write(buffer, Holder.of(mappings.id("entity.experience_orb.pickup"))); Types.VAR_INT.writePrimitive(buffer, 7);
        buffer.writeInt(0); buffer.writeInt(520); buffer.writeInt(0); buffer.writeFloat(1); buffer.writeFloat(1); buffer.writeLong(0);
        require(receive(channel, buffer) == 1 && state.pending.isEmpty(), "Unbundled events retain normal legacy translation");
        require(ViaModernSoundProtocol.location("minecraft:item.totem.use", 9).toString().equals("boop:modern.voice.item.totem.use"), "Voice category alias exists without unsupported native enum");
    }
    private static ByteBuf explosion(String name, Vector3d push, boolean playSound) throws Exception {
        Protocol26_3To26_2 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol26_3To26_2.class);
        int id = protocol.getMappingData().getFullSoundMappings().id(name);
        int particle = protocol.getMappingData().getParticleMappings().id("gust_emitter_small");
        require(id >= 0 && particle >= 0, "Official explosion sound/particle registry identities: " + name);
        ByteBuf buffer = packet(ClientboundPackets26_3.EXPLODE);
        buffer.writeDouble(-10.125); buffer.writeDouble(65.5); buffer.writeDouble(4.875);
        buffer.writeFloat(1.2F); buffer.writeInt(23); buffer.writeBoolean(push != null);
        if (push != null) { buffer.writeDouble(push.x()); buffer.writeDouble(push.y()); buffer.writeDouble(push.z()); }
        protocol.getParticleRewriter().particleType().write(buffer, new Particle(particle));
        Types.SOUND_EVENT.write(buffer, Holder.of(id)); Types.VAR_INT.writePrimitive(buffer, 0); buffer.writeBoolean(playSound);
        return buffer;
    }
    private static void windExplosions(UserConnection user, EmbeddedChannel channel) throws Exception {
        ViaModernSoundProtocol.Storage state = ViaModernSoundProtocol.storage(user); state.pending.clear();
        Vector3d push = new Vector3d(.1234567890123, 1.234567890123, -.456789012345);
        for (String name : new String[]{"entity.wind_charge.wind_burst", "entity.breeze.wind_burst"}) {
            ByteBuf buffer = explosion(name, push, true);
            int reader = buffer.readerIndex();
            ViaWindChargeExplosionProtocol.Source captured = ViaWindChargeExplosionProtocol.capture(user, buffer);
            require(buffer.readerIndex() == reader && captured != null, "Capture reads a duplicate without consuming the source packet");
            channel.writeInbound(buffer); channel.runPendingTasks();
            Object value = channel.readInbound();
            Object extra = channel.readInbound();
            require(value instanceof S27PacketExplosion && extra == null, "Wind burst retains one native S27 packet for listeners; got "
                    + (value == null ? "null" : value.getClass().getName()) + (value instanceof ByteBuf ? ": " + io.netty.buffer.ByteBufUtil.hexDump((ByteBuf)value) : "")
                    + "; extra=" + extra);
            S27PacketExplosion packet = (S27PacketExplosion)value;
            ViaWindChargeExplosionProtocol.Source source = ViaWindChargeExplosionProtocol.source(packet, user);
            require(source != null && source.name.equals(name) && source.playSound && source.particle.endsWith("gust_emitter_small")
                    && source.x == -10.125 && source.y == 65.5 && source.z == 4.875, "Original wind sound/particle stay bound even with nonzero trigger-block count");
            require(source.push.x() == push.x() && source.push.y() == push.y() && source.push.z() == push.z(), "All three source push doubles survive float downgrade");
            require(ViaWindChargeExplosionProtocol.source(packet, null) == null, "Reconnect rejects source metadata owned by another connection");
            Field unsafeField = Unsafe.class.getDeclaredField("theUnsafe"); unsafeField.setAccessible(true);
            EntityPlayerSP player = (EntityPlayerSP)((Unsafe)unsafeField.get(null)).allocateInstance(EntityPlayerSP.class);
            player.motionX = .5; player.motionY = -.125; player.motionZ = .25;
            ViaWindChargeExplosionProtocol.applyImpulse(source, packet, player);
            require(player.motionX == .5 + push.x() && player.motionY == -.125 + push.y() && player.motionZ == .25 + push.z(),
                    "Native application adds the exact source impulse once to existing movement");
            ByteBuf modified = Unpooled.buffer();
            new S27PacketExplosion(packet.getX(), packet.getY(), packet.getZ(), packet.getStrength(),
                    Collections.<BlockPos>emptyList(), new Vec3(0, 0, 0)).writePacketData(new PacketBuffer(modified));
            packet.readPacketData(new PacketBuffer(modified)); modified.release();
            require(ViaWindChargeExplosionProtocol.source(packet, user) == source, "Clearing native push preserves original wind sound identity");
            player.motionX = .5; player.motionY = -.125; player.motionZ = .25;
            ViaWindChargeExplosionProtocol.applyImpulse(source, packet, player);
            require(player.motionX == .5 && player.motionY == -.125 && player.motionZ == .25, "Listener-cleared wind motion stays zero without reverting to legacy explosion audio");
            modified = Unpooled.buffer();
            new S27PacketExplosion(packet.getX(), packet.getY(), packet.getZ(), packet.getStrength(),
                    Collections.<BlockPos>emptyList(), new Vec3(push.x() * .5, push.y() * .5, push.z() * .5)).writePacketData(new PacketBuffer(modified));
            packet.readPacketData(new PacketBuffer(modified)); modified.release();
            require(ViaWindChargeExplosionProtocol.source(packet, user) == source, "Scaled push still owns its official wind sound");
            ViaWindChargeExplosionProtocol.applyImpulse(source, packet, player);
            require(player.motionX == .5 + packet.func_149149_c() && player.motionY == -.125 + packet.func_149144_d()
                    && player.motionZ == .25 + packet.func_149147_e(), "Listener-scaled native push is honored on all axes");
            require(state.pending.isEmpty(), "Wind packet never schedules an independent asynchronous motion/sound event");
        }
        channel.writeInbound(explosion("entity.wind_charge.wind_burst", null, false)); channel.runPendingTasks();
        Object value = channel.readInbound();
        require(value instanceof S27PacketExplosion, "Silent wind effects keep native packet scheduling");
        ViaWindChargeExplosionProtocol.Source silent = ViaWindChargeExplosionProtocol.source((S27PacketExplosion)value, user);
        require(silent != null && !silent.playSound && silent.push == null, "Silent flag and absent push survive independently of particle effects");
        channel.pipeline().addBefore(channel.pipeline().lastContext().name(), "wind-cancel-check", new io.netty.channel.ChannelInboundHandlerAdapter() {
            @Override public void channelRead(io.netty.channel.ChannelHandlerContext ctx, Object msg) throws Exception {
                if (!(msg instanceof S27PacketExplosion)) ctx.fireChannelRead(msg);
            }
        });
        channel.writeInbound(explosion("entity.wind_charge.wind_burst", push, true)); channel.runPendingTasks();
        require(channel.readInbound() == null && state.pending.isEmpty(), "A cancelled native wind packet leaves no asynchronous effect to apply later");
        channel.pipeline().remove("wind-cancel-check");
        require(ViaWindChargeExplosionProtocol.currentDecode() == null, "Wind decode scope is cleared before the next source frame");
        channel.writeInbound(explosion("entity.generic.explode", push, true)); channel.runPendingTasks();
        value = channel.readInbound();
        require(value instanceof ByteBuf, "Normal explosion keeps the existing separate legacy sound");
        ByteBuf ordinarySound = (ByteBuf)value;
        require(Types.VAR_INT.readPrimitive(ordinarySound) == 0x29, "Only wind-generated fallback sound is suppressed"); ordinarySound.release();
        value = channel.readInbound();
        require(value instanceof ByteBuf && channel.readInbound() == null, "Normal explosion remains an unmodified native byte-frame on the original path");
        ByteBuf ordinary = (ByteBuf)value;
        require(Types.VAR_INT.readPrimitive(ordinary) == 0x27, "Normal explosion retains native packet id");
        S27PacketExplosion packet = new S27PacketExplosion(); packet.readPacketData(new PacketBuffer(ordinary));
        require(!ordinary.isReadable() && ViaWindChargeExplosionProtocol.source(packet, user) == null && state.pending.isEmpty(),
                "Cancelled wind metadata cannot leak into the next ordinary explosion"); ordinary.release();
    }
    private static void generations() {
        ViaModernSoundProtocol.Storage state = new ViaModernSoundProtocol.Storage(); Object oldWorld = new Object(), newWorld = new Object();
        ViaModernSoundProtocol.Event old = state.offer("item.totem.use", 7, 1, 0, 0, 0, 1, 1);
        require(state.accepts(old, oldWorld), "First publication binds only on main thread");
        require(!state.accepts(old, newWorld), "Native world identity prevents cross-world publication");
        state.reset();
        require(!state.accepts(old, oldWorld), "A received respawn invalidates previously queued audio immediately");
        ViaModernSoundProtocol.Event fresh = state.offer("item.totem.use", 7, 1, 0, 0, 0, 1, 1);
        require(state.accepts(fresh, newWorld) && !state.accepts(fresh, oldWorld), "New generation binds to new world and rejects old world");
        require(!ViaModernSoundProtocol.supports("custom:item.totem.use"), "Custom server sound namespaces are not replaced");
    }
    private static void require(boolean condition, String message) {
        assertions++; if (!condition) throw new AssertionError(message);
    }
}
