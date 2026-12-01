package xyz.daikirai.via.modern;

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.minecraft.BlockChangeRecord;
import com.viaversion.viaversion.api.minecraft.BlockChangeRecord1_8;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.minecraft.chunks.*;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.ProtocolPathEntry;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.types.chunk.ChunkType1_16;
import com.viaversion.viaversion.api.type.types.chunk.ChunkType1_8;
import com.viaversion.viaversion.connection.UserConnectionImpl;
import com.viaversion.viaversion.platform.ViaDecodeHandler;
import com.viaversion.viaversion.protocol.ProtocolPipelineImpl;
import com.viaversion.viaversion.protocols.v1_15_2to1_16.packet.ClientboundPackets1_16;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.S23PacketBlockChange;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.fml.common.*;
import net.minecraftforge.fml.common.registry.GameData;
import net.minecraftforge.fml.common.registry.PersistentRegistryManager;
import sun.misc.Unsafe;

import java.io.File;
import java.lang.reflect.Field;
import java.security.Permission;
import java.util.ArrayList;
import java.util.List;

/** Actual Forge registration, native wire readback, and Via decoder block/chunk replay. */
public final class ViaModernBlockProtocolCheck {
    private static int assertions;
    private static Block soil;
    private static int nativeState;

    public static void main(String[] args) {
        int exit = 0;
        try {
            System.setSecurityManager(new SecurityManager() {
                public void checkPermission(Permission p) { }
                public void checkConnect(String h, int p) { throw new SecurityException("No sockets"); }
                public void checkListen(int p) { throw new SecurityException("No sockets"); }
                public void checkAccept(String h, int p) { throw new SecurityException("No sockets"); }
            });
            registration();
            ViaClient.load(new File(args[0]), "soul-soil-replay");
            require(ViaClient.ready(), "Actual Via initializes offline: " + ViaClient.problem());
            ViaModernBlockProtocol.install();
            ViaModernBlockProtocol.install();
            decoderReplay();
            fullChainReplay();
            System.out.println("Validated actual Forge registration/frozen snapshot, native wire readback and Via decoder.");
            System.out.println("PASS ViaModernBlockProtocolCheck (" + assertions + " assertions; no sockets opened)");
        } catch (Throwable t) { t.printStackTrace(); exit = 1; }
        finally { System.exit(exit); }
    }

    private static void registration() throws Exception {
        Field boot = Bootstrap.class.getDeclaredField("alreadyRegistered"); boot.setAccessible(true); boot.setBoolean(null, true);
        Block.registerBlocks();
        // Supply only the lifecycle context normally installed by FML. Registry callbacks are real.
        Field uf = Unsafe.class.getDeclaredField("theUnsafe"); uf.setAccessible(true); Unsafe unsafe = (Unsafe) uf.get(null);
        Loader loader = (Loader) unsafe.allocateInstance(Loader.class);
        field(Loader.class, "instance").set(null, loader);
        LoadController controller = new LoadController(loader);
        field(Loader.class, "modController").set(loader, controller);
        field(LoadController.class, "state").set(controller, LoaderState.PREINITIALIZATION);
        ModMetadata meta = new ModMetadata(); meta.modId = "clickgui"; meta.name = "NeoRaven"; meta.version = "test";
        field(LoadController.class, "activeContainer").set(controller, new DummyModContainer(meta));
        field(net.minecraftforge.fml.relauncher.FMLRelaunchLog.class, "myLog").set(
                net.minecraftforge.fml.relauncher.FMLRelaunchLog.log, org.apache.logging.log4j.LogManager.getLogger("FML"));
        field(net.minecraftforge.fml.relauncher.FMLRelaunchLog.class, "configured").setBoolean(null, true);
        require(xyz.daikirai.ClickGuiMod.class.getAnnotation(Mod.class).clientSideOnly(), "Forge entry point is client only");
        require(xyz.daikirai.ClickGuiMod.class.getMethod("preInit", net.minecraftforge.fml.common.event.FMLPreInitializationEvent.class)
                .getAnnotation(Mod.EventHandler.class) != null, "Registration uses actual preInit lifecycle annotation");
        ViaModernBlocks.register();
        soil = Block.blockRegistry.getObject(new ResourceLocation("clickgui", "soul_soil"));
        require(soil != null && soil != Blocks.air, "Actual GameRegistry allocates namespaced soul soil");
        require(ViaModernBlocks.isSoulSoil(soil), "Registered object is the exact soul-soil identity");
        require(!ViaModernBlocks.isSoulSoil(Blocks.soul_sand), "Soul sand keeps original native block");
        int id = Block.getIdFromBlock(soil);
        nativeState = ViaModernBlocks.soulSoilStateId();
        require(id > 197 && id < 4096, "Forge assigns a free block id within native chunk range");
        require(nativeState == id << 4, "Native wire ID uses block-state registry, not particle encoding");
        require(Block.BLOCK_STATE_IDS.getByValue(nativeState) == soil.getDefaultState(), "State registry reverse lookup is immediate");
        require(soil.isFullCube() && soil.isOpaqueCube(), "Soul soil is a rendered solid full cube");
        require(net.minecraft.item.Item.getItemFromBlock(soil) == null, "Local block does not add or replace an inventory item");
        net.minecraft.client.renderer.block.statemap.BlockStateMapper mapper = new net.minecraft.client.renderer.block.statemap.BlockStateMapper();
        require(mapper.putAllStateModelLocations().get(soil.getDefaultState()).toString().equals("clickgui:soul_soil#normal"),
                "Actual native state mapper resolves new blockstate model without a custom mapper");
        require(soil.getCollisionBoundingBox(null, new BlockPos(2, 64, 3), soil.getDefaultState()).maxY == 65D,
                "Soul soil has modern full-height collision");
        require(Blocks.soul_sand.getCollisionBoundingBox(null, new BlockPos(2, 64, 3), Blocks.soul_sand.getDefaultState()).maxY == 64.875D,
                "Soul sand retains distinct 14/16 collision");
        ViaModernBlocks.register();
        require(Block.getIdFromBlock(soil) == id, "Registration is idempotent");
        ExtendedBlockStorage storage = new ExtendedBlockStorage(64, true);
        storage.set(1, 2, 3, soil.getDefaultState());
        require(storage.get(1, 2, 3) == soil.getDefaultState(), "Actual native chunk storage round trips custom state");
        require(storage.getData()[(2 << 8) | (3 << 4) | 1] == nativeState, "Native chunk backing char uses same wire ID");
        PersistentRegistryManager.freezeData();
        Class<?> registryType = Class.forName("net.minecraftforge.fml.common.registry.PersistentRegistryManager$PersistentRegistry");
        Object frozen = field(registryType, "FROZEN").get(null);
        java.lang.reflect.Method getRegistry = registryType.getDeclaredMethod("getRegistry", ResourceLocation.class, Class.class);
        getRegistry.setAccessible(true);
        net.minecraftforge.fml.common.registry.FMLControlledNamespacedRegistry<?> frozenBlocks =
                (net.minecraftforge.fml.common.registry.FMLControlledNamespacedRegistry<?>) getRegistry.invoke(
                        frozen, new ResourceLocation("minecraft", "blocks"), Block.class);
        require(PersistentRegistryManager.isFrozen(frozenBlocks), "Actual Forge frozen registry created");
        require(frozenBlocks.getObject(new ResourceLocation("clickgui", "soul_soil")) == soil,
                "Actual frozen registry snapshot includes local block");
    }

    private static void decoderReplay() throws Exception {
        EmbeddedChannel channel = new EmbeddedChannel(new ChannelDuplexHandler());
        UserConnectionImpl user = new UserConnectionImpl(channel, true);
        ProtocolPipelineImpl pipeline = new ProtocolPipelineImpl(user);
        user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_8);
        // Exercise the real loss-producing 1.16->1.8 chain in the verified 26.3 compatibility mode.
        user.getProtocolInfo().setServerProtocolVersion(ProtocolVersion.v26_3);
        user.getProtocolInfo().setClientState(State.PLAY); user.getProtocolInfo().setServerState(State.PLAY);
        List<Protocol> protocols = new ArrayList<>();
        for (ProtocolPathEntry entry : Via.getManager().getProtocolManager().getProtocolPath(ProtocolVersion.v1_8, ProtocolVersion.v1_16)) {
            Via.getManager().getProtocolManager().completeMappingDataLoading(entry.protocol().getClass());
            protocols.add(entry.protocol());
        }
        pipeline.add(protocols);
        com.viaversion.viabackwards.protocol.v1_16_2to1_16_1.storage.BiomeStorage biomes =
                new com.viaversion.viabackwards.protocol.v1_16_2to1_16_1.storage.BiomeStorage();
        biomes.addBiome("minecraft:plains", 0); user.put(biomes);
        ViaSession session = new ViaSession(ProtocolVersion.v26_3, user); channel.attr(ViaSession.KEY).set(session);
        channel.pipeline().addFirst(ViaDecodeHandler.NAME, new ViaClientDecodeHandler(user, session));
        try {
            block(channel, 4001, true);
            block(channel, 4000, false);
            block(channel, 0, false);
            multi(channel);
            chunk(channel, true, false);
            chunk(channel, false, false);
            chunk(channel, true, true);
            // A different target keeps the original Via fallback.
            user.getProtocolInfo().setServerProtocolVersion(ProtocolVersion.v1_16);
            block(channel, 4001, false);
            user.getProtocolInfo().setServerProtocolVersion(ProtocolVersion.v26_3);
            for (State prePlay : new State[] {State.LOGIN, State.CONFIGURATION}) {
                user.getProtocolInfo().setServerState(prePlay);
                ViaModernBlockProtocol.Decode gated = ViaModernBlockProtocol.beginDecode(user);
                require(gated == null && ViaModernBlockProtocol.beginDecode(null) == null, "Server prePLAY cannot establish block substitution context");
                user.getProtocolInfo().setServerState(State.PLAY);
                user.getProtocolInfo().setClientState(prePlay);
                gated = ViaModernBlockProtocol.beginDecode(user);
                require(gated == null && ViaModernBlockProtocol.beginDecode(null) == null, "Client prePLAY cannot establish block substitution context");
                user.getProtocolInfo().setClientState(State.PLAY);
            }
            user.setActive(false);
            require(ViaModernBlockProtocol.beginDecode(user) == null && ViaModernBlockProtocol.beginDecode(null) == null,
                    "Inactive connection cannot establish block substitution context");
            user.setActive(true);
            ViaModernBlockProtocol.Decode previous = ViaModernBlockProtocol.beginDecode(user);
            require(previous == null, "Successful decoder always removes thread context");
            ViaModernBlockProtocol.Decode nested = ViaModernBlockProtocol.beginDecode(null);
            require(nested != null, "Nested decode saves outer packet context");
            ViaModernBlockProtocol.endDecode(nested);
            require(ViaModernBlockProtocol.beginDecode(null) == nested, "Nested decode restores the same outer context");
            ViaModernBlockProtocol.endDecode(previous);
            ByteBuf broken = Unpooled.buffer();
            Types.VAR_INT.writePrimitive(broken, ClientboundPackets1_16.BLOCK_UPDATE.getId());
            boolean failed = false;
            try { channel.writeInbound(broken); } catch (Exception expected) { failed = true; }
            require(failed, "Malformed block payload fails in the real decoder");
            previous = ViaModernBlockProtocol.beginDecode(null);
            require(previous == null, "Exceptional decoder path also removes thread context");
            ViaModernBlockProtocol.endDecode(previous);
        } finally {
            channel.finish();
            Object leftover;
            while ((leftover = channel.readInbound()) != null) io.netty.util.ReferenceCountUtil.release(leftover);
            while ((leftover = channel.readOutbound()) != null) io.netty.util.ReferenceCountUtil.release(leftover);
        }
    }

    private static void block(EmbeddedChannel channel, int state, boolean expectedSoil) throws Exception {
        blockPacket(channel, ClientboundPackets1_16.BLOCK_UPDATE.getId(), state, expectedSoil);
    }

    private static void blockPacket(EmbeddedChannel channel, int packetId, int state, boolean expectedSoil) throws Exception {
        ByteBuf in = packet(packetId);
        Types.BLOCK_POSITION1_14.write(in, new BlockPosition(-31, 64, 50)); Types.VAR_INT.writePrimitive(in, state);
        channel.writeInbound(in);
        ByteBuf out = next(channel, 0x23);
        try {
            S23PacketBlockChange nativePacket = new S23PacketBlockChange();
            nativePacket.readPacketData(new PacketBuffer(out));
            require(nativePacket.getBlockPosition().equals(new BlockPos(-31, 64, 50)), "Native S23 preserves signed position");
            require(ViaModernBlocks.isSoulSoil(nativePacket.getBlockState().getBlock()) == expectedSoil,
                    "Actual S23 reads correct soul-soil identity for source state " + state + " / " + expectedSoil);
            if (state == 4000) require(nativePacket.getBlockState().getBlock() == Blocks.soul_sand, "Adjacent source soul sand stays native soul sand");
            if (state == 0) require(nativePacket.getBlockState().getBlock() == Blocks.air, "Replacing soil with air removes local block normally");
            require(!out.isReadable(), "Single block update retains exact native payload length");
        } finally { out.release(); }
    }

    private static void fullChainReplay() throws Exception {
        EmbeddedChannel channel = new EmbeddedChannel(new ChannelDuplexHandler());
        UserConnectionImpl user = new UserConnectionImpl(channel, true);
        ProtocolPipelineImpl pipeline = new ProtocolPipelineImpl(user);
        user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_8);
        user.getProtocolInfo().setServerProtocolVersion(ProtocolVersion.v26_3);
        user.getProtocolInfo().setClientState(State.PLAY); user.getProtocolInfo().setServerState(State.PLAY);
        List<Protocol> protocols = new ArrayList<>();
        for (ProtocolPathEntry entry : Via.getManager().getProtocolManager().getProtocolPath(ProtocolVersion.v1_8, ProtocolVersion.v26_3)) {
            Via.getManager().getProtocolManager().completeMappingDataLoading(entry.protocol().getClass()); protocols.add(entry.protocol());
        }
        pipeline.add(protocols);
        ViaSession session = new ViaSession(ProtocolVersion.v26_3, user); channel.attr(ViaSession.KEY).set(session);
        channel.pipeline().addFirst(ViaDecodeHandler.NAME, new ViaClientDecodeHandler(user, session));
        try {
            // ViaVersion/Mappings mapping-26.3.json: blockstates[8669] = "soul_soil".
            int sourceId = com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3.BLOCK_UPDATE.getId();
            blockPacket(channel, sourceId, 8669, true);
            blockPacket(channel, sourceId, 8668, false);
            blockPacket(channel, sourceId, 0, false);
            require(ViaModernBlockProtocol.beginDecode(null) == null, "Full 26.3->1.8 chain also releases decode context");
            // Use the declared server's actual wire format: a 1.16 LIGHT_UPDATE id
            // aliases 26.3 EXPLODE before the full decoder starts translating it.
            ByteBuf light = packet(com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3.LIGHT_UPDATE.getId());
            Types.VAR_INT.writePrimitive(light, -2); Types.VAR_INT.writePrimitive(light, 3);
            for (int i = 0; i < 4; i++) Types.LONG_ARRAY_PRIMITIVE.write(light, new long[0]);
            Types.VAR_INT.writePrimitive(light, 0); // Sky-light update count.
            Types.VAR_INT.writePrimitive(light, 0); // Block-light update count.
            channel.writeInbound(light);
            require(channel.readInbound() == null, "Real Via consumes a valid light-update packet before native output");
            require(ViaModernBlockProtocol.beginDecode(null) == null, "Cancelled/consumed decoder packet removes thread context");
        } finally {
            channel.finish(); Object leftover;
            while ((leftover = channel.readInbound()) != null) io.netty.util.ReferenceCountUtil.release(leftover);
            while ((leftover = channel.readOutbound()) != null) io.netty.util.ReferenceCountUtil.release(leftover);
        }
    }

    private static void multi(EmbeddedChannel channel) throws Exception {
        ByteBuf in = packet(ClientboundPackets1_16.CHUNK_BLOCKS_UPDATE.getId());
        Types.INT.writePrimitive(in, -2); Types.INT.writePrimitive(in, 3);
        Types.BLOCK_CHANGE_ARRAY.write(in, new BlockChangeRecord[] {
                new BlockChangeRecord1_8(1, 64, 2, 4001), new BlockChangeRecord1_8(2, 64, 2, 4000),
                new BlockChangeRecord1_8(1, 64, 2, 0), new BlockChangeRecord1_8(1, 64, 2, 4001)});
        channel.writeInbound(in);
        ByteBuf out = next(channel, 0x22);
        try {
            require(Types.INT.readPrimitive(out) == -2 && Types.INT.readPrimitive(out) == 3, "Multi update preserves chunk coordinates");
            BlockChangeRecord[] changes = Types.BLOCK_CHANGE_ARRAY.read(out);
            require(changes.length == 4, "Multi update record count retained");
            require(changes[0].getBlockId() == nativeState && changes[3].getBlockId() == nativeState,
                    "Both soul-soil records restore exact local state");
            require(changes[1].getBlockId() == 88 << 4, "Adjacent soul sand not conflated with soil");
            require(changes[2].getBlockId() == 0, "Same-position air record remains air between two soul records");
            require(!out.isReadable(), "Multi update has no trailing data");
        } finally { out.release(); }
    }

    private static void chunk(EmbeddedChannel channel, boolean full, boolean globalPalette) throws Exception {
        ChunkSection[] sections = new ChunkSection[16];
        ChunkSection section = new ChunkSectionImpl(true); sections[4] = section;
        DataPalette palette = section.palette(PaletteType.BLOCKS); palette.addId(0);
        if (globalPalette) for (int i = 1; i < 400; i++) palette.setIdAt(i, i);
        palette.setIdAt(1, 2, 3, 4001); palette.setIdAt(2, 2, 3, 4000); palette.setIdAt(3, 2, 3, 1);
        section.setNonAirBlocksCount(globalPalette ? 400 : 3);
        BaseChunk chunk = new BaseChunk(-2, 3, full, false, 1 << 4, sections, full ? new int[1024] : null,
                new CompoundTag(), new ArrayList<>());
        ByteBuf in = packet(ClientboundPackets1_16.LEVEL_CHUNK.getId()); ChunkType1_16.TYPE.write(in, chunk);
        channel.writeInbound(in);
        ByteBuf out = next(channel, 0x21);
        try {
            Chunk decoded = new ChunkType1_8(true).read(out);
            require(decoded.getX() == -2 && decoded.getZ() == 3, "Chunk keeps signed coordinates");
            require(decoded.isFullChunk() == full, "Chunk ground-up flag is retained");
            DataPalette nativePalette = decoded.getSections()[4].palette(PaletteType.BLOCKS);
            require(nativePalette.idAt(1, 2, 3) == nativeState, "Actual chunk conversion preserves local soil (full=" + full + ", global=" + globalPalette + ")");
            require(nativePalette.idAt(2, 2, 3) == 88 << 4, "Same chunk preserves genuine native soul sand");
            require(nativePalette.idAt(3, 2, 3) == 1 << 4, "Same chunk preserves stone");
            char[] nativeData = new char[4096];
            for (int i = 0; i < 4096; i++) nativeData[i] = (char) nativePalette.idAt(i);
            ExtendedBlockStorage storage = new ExtendedBlockStorage(64, true); storage.setData(nativeData);
            require(storage.get(1, 2, 3).getBlock() == soil, "Native chunk readback resolves soil object");
            require(!out.isReadable(), "Chunk retains exact native payload length");
        } finally { out.release(); }
    }

    private static ByteBuf packet(int id) throws Exception { ByteBuf b = Unpooled.buffer(); Types.VAR_INT.writePrimitive(b, id); return b; }
    private static ByteBuf next(EmbeddedChannel channel, int expectedId) throws Exception {
        Object value = channel.readInbound(); require(value instanceof ByteBuf, "Real Via decoder produces a native payload");
        ByteBuf out = (ByteBuf) value;
        require(Types.VAR_INT.readPrimitive(out) == expectedId, "Real Via decoder retains native packet type"); return out;
    }
    private static Field field(Class<?> owner, String name) throws Exception { Field f = owner.getDeclaredField(name); f.setAccessible(true); return f; }
    private static void require(boolean value, String message) { assertions++; if (!value) throw new AssertionError(message); }
}
