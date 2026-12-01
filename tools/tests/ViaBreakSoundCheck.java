package xyz.daikirai.via.modern;

import java.io.InputStream;
import java.lang.reflect.*;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.*;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.particle.EffectRenderer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import sun.misc.Unsafe;

/** Replays the compiled local break hook without an audio device, GL context or connection. */
public final class ViaBreakSoundCheck implements Opcodes {
    private static int assertions;
    public static void main(String[] args) throws Exception {
        Field boot = Bootstrap.class.getDeclaredField("alreadyRegistered");
        boot.setAccessible(true); boot.setBoolean(null, true);
        Block.registerBlocks(); net.minecraft.item.Item.registerItems();
        ClassNode node = new ClassNode();
        try (InputStream in = ViaBreakSoundCheck.class.getClassLoader().getResourceAsStream(
                "xyz/daikirai/mixin/via/client/MixinPlayerControllerMPBreakSoundVia.class")) {
            if (in == null) throw new AssertionError("Missing compiled break sound mixin");
            new ClassReader(in).accept(node, 0);
        }
        node.name = "xyz/daikirai/via/modern/BreakSoundReplay";
        node.access = ACC_PUBLIC;
        node.visibleAnnotations = null; node.invisibleAnnotations = null;
        for (Object entry : node.methods) {
            MethodNode method = (MethodNode) entry;
            method.access = ACC_PUBLIC;
            method.visibleAnnotations = null; method.invisibleAnnotations = null;
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) insn;
                if (call.owner.equals("net/minecraft/client/Minecraft") && call.name.equals("getMinecraft")
                        || call.owner.equals("xyz/daikirai/via/modern/ViaOffhandBridge") && call.name.equals("active"))
                    call.owner = "xyz/daikirai/via/modern/ViaBreakSoundCheck$Probe";
            }
        }
        ClassWriter writer = new ClassWriter(0); node.accept(writer);
        Class<?> replay = new Loader().define(writer.toByteArray());
        Object target = replay.newInstance();
        Method feedback = replay.getMethod("boop$localBreakFeedback", World.class, int.class, BlockPos.class, int.class);
        Probe.mc = (Minecraft) unsafe().allocateInstance(Minecraft.class);
        Sounds sounds = (Sounds) unsafe().allocateInstance(Sounds.class);
        Effects effects = (Effects) unsafe().allocateInstance(Effects.class);
        NativeWorld world = (NativeWorld) unsafe().allocateInstance(NativeWorld.class);
        Field handler = Minecraft.class.getDeclaredField("mcSoundHandler");
        handler.setAccessible(true); handler.set(Probe.mc, sounds); Probe.mc.effectRenderer = effects;
        BlockPos pos = new BlockPos(12, 64, -4);
        Probe.connected = true;
        for (IBlockState state : new IBlockState[]{Blocks.stone.getDefaultState(), Blocks.planks.getStateFromMeta(3),
                Blocks.glass.getDefaultState(), Blocks.wool.getStateFromMeta(14), Blocks.sand.getDefaultState()}) {
            sounds.calls = effects.calls = world.calls = 0;
            feedback.invoke(target, world, 2001, pos, Block.getStateId(state));
            require(sounds.calls == 1 && effects.calls == 1 && world.calls == 0, "One sound and one particle dispatch per local break");
            require(sounds.last.getSoundLocation().toString().equals("minecraft:" + state.getBlock().stepSound.getBreakSound()), "Native resource-pack break sound identity");
            require(sounds.last.getVolume() == (state.getBlock().stepSound.getVolume()+1F)/2F
                    && sounds.last.getPitch() == state.getBlock().stepSound.getFrequency()*.8F, "Vanilla break volume and pitch");
            require(sounds.last.getXPosF() == 12.5F && sounds.last.getYPosF() == 64.5F && sounds.last.getZPosF() == -3.5F, "Sound centered on destroyed block");
            require(effects.state == state && effects.pos.equals(pos), "Native state metadata retained for particles");
        }
        sounds.calls = effects.calls = world.calls = 0;
        feedback.invoke(target, world, 2001, pos, Block.getStateId(Blocks.air.getDefaultState()));
        require(sounds.calls == 0 && effects.calls == 0, "Air makes no false break feedback");
        feedback.invoke(target, world, 1000, pos, 17);
        require(world.calls == 1 && world.effect == 1000 && world.data == 17, "Other effects keep native dispatch");
        Probe.connected = false;
        feedback.invoke(target, world, 2001, pos, Block.getStateId(Blocks.stone.getDefaultState()));
        require(world.calls == 2 && sounds.calls == 0, "Native-version connections keep original break dispatch");
        System.out.println("PASS ViaBreakSoundCheck (" + assertions + " assertions; compiled feedback handler replay; no audio device or sockets)");
    }
    public static final class Probe {
        static Minecraft mc; static boolean connected;
        public static Minecraft getMinecraft() { return mc; }
        public static boolean active() { return connected; }
    }
    public static class Sounds extends SoundHandler {
        int calls; ISound last;
        public Sounds() { super(null, null); }
        @Override public void playSound(ISound sound) { calls++; last = sound; }
    }
    public static class Effects extends EffectRenderer {
        int calls; IBlockState state; BlockPos pos;
        public Effects() { super(null, null); }
        @Override public void addBlockDestroyEffects(BlockPos at, IBlockState value) { calls++; pos = at; state = value; }
    }
    public static class NativeWorld extends WorldClient {
        int calls, effect, data;
        public NativeWorld() { super(null, null, 0, null, null); }
        @Override public void playAuxSFX(int id, BlockPos pos, int value) { calls++; effect = id; data = value; }
    }
    private static Unsafe unsafe() throws Exception { Field f=Unsafe.class.getDeclaredField("theUnsafe"); f.setAccessible(true); return (Unsafe)f.get(null); }
    private static final class Loader extends ClassLoader { Class<?> define(byte[] bytes) { return defineClass(null, bytes, 0, bytes.length); } }
    private static void require(boolean pass, String message) { assertions++; if (!pass) throw new AssertionError(message); }
}
