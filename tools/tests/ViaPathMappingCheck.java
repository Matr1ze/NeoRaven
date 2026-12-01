package xyz.daikirai.via.modern;

import com.viaversion.viarewind.protocol.v1_9to1_8.Protocol1_9To1_8;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.minecraft.BlockChangeRecord;
import com.viaversion.viaversion.api.minecraft.BlockChangeRecord1_8;
import com.viaversion.viaversion.api.minecraft.chunks.*;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.connection.UserConnectionImpl;
import com.viaversion.viaversion.platform.ViaDecodeHandler;
import com.viaversion.viaversion.protocol.ProtocolPipelineImpl;
import com.viaversion.viaversion.protocols.v1_8to1_9.packet.ClientboundPackets1_9;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import sun.misc.Unsafe;

import java.io.*;
import java.lang.reflect.*;
import java.security.Permission;
import java.util.*;
import java.util.zip.ZipFile;

/** Actual Rewind replacement/chunk/decoder and compiled native collision-handler replay. */
public final class ViaPathMappingCheck implements Opcodes {
    private static int assertions;
    private static boolean modernShape;
    public static boolean shapeEnabled() { return modernShape; }

    public static void main(String[] args) {
        int exit = 0;
        try {
            System.setSecurityManager(new SecurityManager() {
                public void checkPermission(Permission p) { }
                public void checkConnect(String h, int p) { throw new SecurityException("No sockets permitted"); }
                public void checkListen(int p) { throw new SecurityException("No sockets permitted"); }
                public void checkAccept(String h, int p) { throw new SecurityException("No sockets permitted"); }
            });
            ViaClient.load(new File(args[0]), "path-replay");
            require(ViaClient.ready(), "Via initializes offline");
            mappingAndDecoderReplay();
            actualCollisionHandler(args[1]);
            System.out.println("PASS ViaPathMappingCheck (" + assertions + " assertions; no sockets opened)");
        } catch (Throwable failure) { exit = 1; failure.printStackTrace(); }
        finally { System.exit(exit); }
    }

    private static void mappingAndDecoderReplay() throws Exception {
        Protocol1_9To1_8 rewind = Via.getManager().getProtocolManager().getProtocol(Protocol1_9To1_8.class);
        EmbeddedChannel channel = new EmbeddedChannel(new ChannelDuplexHandler());
        UserConnectionImpl user = new UserConnectionImpl(channel, true);
        new ProtocolPipelineImpl(user);
        user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v1_8);
        user.getProtocolInfo().setServerProtocolVersion(ProtocolVersion.v26_3);
        user.getProtocolInfo().setClientState(State.PLAY);
        user.getProtocolInfo().setServerState(State.PLAY);
        user.getProtocolInfo().getPipeline().add(rewind);
        ViaSession session = new ViaSession(ProtocolVersion.v26_3, user);
        channel.attr(ViaSession.KEY).set(session);
        channel.pipeline().addFirst(ViaDecodeHandler.NAME, new ViaClientDecodeHandler(user, session));
        try {
            require(rewind.getItemRewriter().handleBlockId(208 << 4) == 32, "Outside decode preserves Rewind grass fallback");
            ViaModernPathMapping.install();
            ViaModernPathMapping.install();
            UserConnectionImpl old = (UserConnectionImpl) ViaModernPathMapping.beginDecode(user);
            try {
                for (int meta = 0; meta < 16; meta++) {
                    require(rewind.getItemRewriter().handleBlockId((208 << 4) | meta) == 960,
                            "All grass-path states preserve modern 15/16 substitute");
                }
                for (int id : new int[]{0, 1, 2, 3, 60, 65, 106, 165}) for (int meta = 0; meta < 16; meta++) {
                    require(rewind.getItemRewriter().handleBlockId((id << 4) | meta) == ((id << 4) | meta),
                            "Unrelated native blocks retain actual mapping");
                }
                ChunkSection section = new ChunkSectionImpl(true);
                DataPalette palette = section.palette(PaletteType.BLOCKS);
                palette.addId(0);
                palette.setIdAt(1, 2, 3, 208 << 4);
                palette.setIdAt(4, 2, 3, 2 << 4);
                ChunkSection[] sections = new ChunkSection[16]; sections[0] = section;
                BaseChunk chunk = new BaseChunk(0, 0, true, false, 1, sections, new int[256], new ArrayList<>());
                rewind.getItemRewriter().handleChunk(chunk);
                require(palette.idAt(1, 2, 3) == 960, "Actual chunk palette uses same path substitution");
                require(palette.idAt(4, 2, 3) == 32, "Adjacent genuine grass remains full-height grass");
                UserConnectionImpl nested = (UserConnectionImpl) ViaModernPathMapping.beginDecode(null);
                try { require(rewind.getItemRewriter().handleBlockId(208 << 4) == 32, "Nested unrelated decoding falls back"); }
                finally { ViaModernPathMapping.endDecode(nested); }
                require(rewind.getItemRewriter().handleBlockId(208 << 4) == 960, "Nested context restores original connection");
                for (ProtocolVersion target : new ProtocolVersion[]{ProtocolVersion.v1_8, ProtocolVersion.v1_9, ProtocolVersion.v1_21_5}) {
                    user.getProtocolInfo().setServerProtocolVersion(target);
                    require(rewind.getItemRewriter().handleBlockId(208 << 4) == 32, "Other targets keep original mapping");
                }
                user.getProtocolInfo().setServerProtocolVersion(ProtocolVersion.v26_3);
                for (State state : new State[]{State.LOGIN, State.CONFIGURATION}) {
                    user.getProtocolInfo().setServerState(state);
                    require(rewind.getItemRewriter().handleBlockId(208 << 4) == 32, "Server prePLAY retains fallback");
                    user.getProtocolInfo().setServerState(State.PLAY);
                    user.getProtocolInfo().setClientState(state);
                    require(rewind.getItemRewriter().handleBlockId(208 << 4) == 32, "Client prePLAY retains fallback");
                    user.getProtocolInfo().setClientState(State.PLAY);
                }
                user.setActive(false);
                require(rewind.getItemRewriter().handleBlockId(208 << 4) == 32, "Inactive connection retains fallback");
                user.setActive(true);
            } finally { ViaModernPathMapping.endDecode(old); }
            require(rewind.getItemRewriter().handleBlockId(208 << 4) == 32, "Context removed on finally");
            ByteBuf input = Unpooled.buffer();
            Types.VAR_INT.writePrimitive(input, ClientboundPackets1_9.BLOCK_UPDATE.getId());
            Types.BLOCK_POSITION1_8.write(input, new BlockPosition(2, 64, 3));
            Types.VAR_INT.writePrimitive(input, 208 << 4);
            channel.writeInbound(input);
            ByteBuf output = (ByteBuf) channel.readInbound();
            require(output != null, "Actual decode produces native block update");
            try {
                require(Types.VAR_INT.readPrimitive(output) == 0x23, "Native block update packet ID");
                require(Types.BLOCK_POSITION1_8.read(output).equals(new BlockPosition(2, 64, 3)), "Block position preserved");
                require(Types.VAR_INT.readPrimitive(output) == 960, "Decoder establishes path mapping context");
                require(!output.isReadable(), "No trailing packet data introduced");
            } finally { output.release(); }
            require(rewind.getItemRewriter().handleBlockId(208 << 4) == 32, "Decoder cleans context after success");
            input = Unpooled.buffer();
            Types.VAR_INT.writePrimitive(input, ClientboundPackets1_9.CHUNK_BLOCKS_UPDATE.getId());
            Types.INT.writePrimitive(input, -2); Types.INT.writePrimitive(input, 3);
            Types.BLOCK_CHANGE_ARRAY.write(input, new BlockChangeRecord[]{
                    new BlockChangeRecord1_8(1, 64, 2, 208 << 4), new BlockChangeRecord1_8(2, 64, 2, 2 << 4)});
            channel.writeInbound(input);
            output = (ByteBuf) channel.readInbound();
            require(output != null, "Actual decode produces native multi block update");
            try {
                require(Types.VAR_INT.readPrimitive(output) == 0x22, "Native multi block update packet ID");
                require(Types.INT.readPrimitive(output) == -2 && Types.INT.readPrimitive(output) == 3, "Chunk coordinates preserved");
                BlockChangeRecord[] records = Types.BLOCK_CHANGE_ARRAY.read(output);
                require(records.length == 2, "Multi block update count preserved");
                require(records[0].getBlockId() == 960, "Multi block path uses correct substitute");
                require(records[1].getBlockId() == 32, "Multi block adjacent grass preserved");
                require(!output.isReadable(), "No multi block trailing data introduced");
            } finally { output.release(); }
            require(rewind.getItemRewriter().handleBlockId(208 << 4) == 32, "Decoder cleans context after multi block update");
        } finally {
            channel.finish();
            Object leftover;
            while ((leftover = channel.readInbound()) != null) io.netty.util.ReferenceCountUtil.release(leftover);
            while ((leftover = channel.readOutbound()) != null) io.netty.util.ReferenceCountUtil.release(leftover);
        }
    }

    private static void actualCollisionHandler(String officialJar) throws Exception {
        // Read the real official shape constructor; do not substitute a guessed full block.
        try (ZipFile zip = new ZipFile(officialJar)) {
            byte[] bytes = bytes(zip.getInputStream(zip.getEntry("net/minecraft/world/level/block/PathBlock.class")));
            bytes[6] = 0; bytes[7] = 52;
            ClassNode path = new ClassNode(); new ClassReader(bytes).accept(path, 0);
            boolean exact = false;
            for (Object o : path.methods) {
                MethodNode m = (MethodNode) o;
                if (!m.name.equals("<clinit>")) continue;
                for (AbstractInsnNode n : m.instructions.toArray()) if (n instanceof MethodInsnNode) {
                    MethodInsnNode call = (MethodInsnNode) n;
                    if (call.name.equals("column") && call.desc.equals("(DDD)Lnet/minecraft/world/phys/shapes/VoxelShape;")) {
                        require(((LdcInsnNode) n.getPrevious()).cst.equals(15D), "Official path upper Y is 15 pixels");
                        require(n.getPrevious().getPrevious().getOpcode() == DCONST_0, "Official path starts at zero");
                        require(((LdcInsnNode) n.getPrevious().getPrevious().getPrevious()).cst.equals(16D), "Official path width is 16 pixels");
                        exact = true;
                    }
                }
            }
            require(exact, "Official path shape constructor found");
        }
        String owner = "xyz/daikirai/via/modern/PathCollisionFixture";
        ClassNode source = new ClassNode();
        new ClassReader("xyz.daikirai.mixin.via.block.MixinBlockFarmlandVia").accept(source, 0);
        MethodNode handler = null;
        for (Object o : source.methods) if (((MethodNode) o).name.equals("boop$modernFarmlandCollision")) handler = (MethodNode) o;
        require(handler != null, "Compiled production handler exists");
        handler.access = ACC_PUBLIC | ACC_STATIC;
        // Remove the unused instance receiver: shift all original locals down by one.
        for (AbstractInsnNode n : handler.instructions.toArray()) {
            if (n instanceof VarInsnNode) ((VarInsnNode) n).var--;
            if (n instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) n;
                if (call.owner.equals("xyz/daikirai/via/modern/ViaHooks")) {
                    require(call.name.equals("usesModernCollisionShapes"), "Only compatibility eligibility is replaced in fixture");
                    call.owner = "xyz/daikirai/via/modern/ViaPathMappingCheck"; call.name = "shapeEnabled";
                }
            }
        }
        handler.localVariables = null;
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS | ClassWriter.COMPUTE_FRAMES);
        writer.visit(V1_8, ACC_PUBLIC, owner, null, "java/lang/Object", null);
        handler.accept(writer); writer.visitEnd();
        Class<?> fixture = new FixtureLoader().define(owner, writer.toByteArray());
        Method run = fixture.getDeclaredMethods()[0];
        Field uf = Unsafe.class.getDeclaredField("theUnsafe"); uf.setAccessible(true); Unsafe unsafe = (Unsafe) uf.get(null);
        String worldName = "xyz/daikirai/via/modern/PathWorldFixture";
        writer = new ClassWriter(0); writer.visit(V1_8, ACC_PUBLIC, worldName, null, "net/minecraft/world/World", null); writer.visitEnd();
        World world = (World) unsafe.allocateInstance(new FixtureLoader().define(worldName, writer.toByteArray()));
        Field remote = World.class.getField("isRemote");
        unsafe.putBoolean(world, unsafe.objectFieldOffset(remote), true);
        for (boolean modern : new boolean[]{false, true}) {
            modernShape = modern;
            for (int y : new int[]{-64, 0, 64, 255}) {
                BlockPos pos = new BlockPos(-12, y, 31);
                CallbackInfoReturnable<AxisAlignedBB> cb = new CallbackInfoReturnable<>("shape", true);
                run.invoke(null, world, pos, null, cb);
                require(cb.isCancelled() == modern, "Only modern connection overrides collision");
                if (modern) {
                    AxisAlignedBB box = cb.getReturnValue();
                    require(box.minX == -12 && box.maxX == -11 && box.minZ == 31 && box.maxZ == 32,
                            "Compiled collision handler preserves full horizontal footprint");
                    require(box.minY == y && box.maxY == y + .9375D, "Compiled collision height matches official path");
                    AxisAlignedBB player = new AxisAlignedBB(-11.8, y + 2, 31.2, -11.2, y + 3.8, 31.8);
                    require(player.minY + box.calculateYOffset(player, -2D) == y + .9375D,
                            "Actual native collision primitive lands on correct path height");
                }
            }
        }
        modernShape = true;
        unsafe.putBoolean(world, unsafe.objectFieldOffset(remote), false);
        CallbackInfoReturnable<AxisAlignedBB> cb = new CallbackInfoReturnable<>("shape", true);
        run.invoke(null, world, new BlockPos(0, 0, 0), null, cb);
        require(!cb.isCancelled(), "Server-side world remains untouched");
    }

    private static byte[] bytes(InputStream input) throws IOException {
        try (InputStream in = input; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] b = new byte[8192]; int n; while ((n = in.read(b)) != -1) out.write(b, 0, n); return out.toByteArray();
        }
    }
    private static void require(boolean ok, String message) { assertions++; if (!ok) throw new AssertionError(message); }
    private static final class FixtureLoader extends ClassLoader {
        FixtureLoader() { super(ViaPathMappingCheck.class.getClassLoader()); }
        Class<?> define(String name, byte[] b) { return defineClass(name.replace('/', '.'), b, 0, b.length); }
    }
}
