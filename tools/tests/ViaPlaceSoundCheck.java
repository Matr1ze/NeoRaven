package xyz.daikirai.via.modern;

import java.io.InputStream;
import java.lang.reflect.Method;
import net.minecraft.world.World;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** Replays the compiled ItemBlock sound redirect without audio, GL or a live server. */
public final class ViaPlaceSoundCheck implements Opcodes {
    private static int assertions;

    public static void main(String[] args) throws Exception {
        ClassNode node = new ClassNode();
        try (InputStream in = ViaPlaceSoundCheck.class.getClassLoader().getResourceAsStream(
                "xyz/daikirai/mixin/via/client/MixinItemBlockPlaceSoundVia.class")) {
            require(in != null, "Compiled placement sound mixin exists");
            new ClassReader(in).accept(node, 0);
        }
        node.name = "xyz/daikirai/via/modern/PlaceSoundReplay";
        node.access = ACC_PUBLIC;
        node.visibleAnnotations = null;
        node.invisibleAnnotations = null;
        boolean redirected = false;
        for (Object entry : node.methods) {
            MethodNode method = (MethodNode) entry;
            method.access = ACC_PUBLIC;
            method.visibleAnnotations = null;
            method.invisibleAnnotations = null;
            for (Object instruction : method.instructions.toArray()) {
                if (!(instruction instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (call.owner.equals("xyz/daikirai/via/modern/ViaHooks") && call.name.equals("placeSound")) {
                    call.owner = "xyz/daikirai/via/modern/ViaPlaceSoundCheck$Probe";
                    redirected = true;
                }
            }
        }
        require(redirected, "Placement redirects through ViaHooks.placeSound");
        ClassWriter writer = new ClassWriter(0);
        node.accept(writer);
        Class<?> replay = new Loader().define(writer.toByteArray());
        Object target = replay.newInstance();
        Method handler = replay.getMethod("boop$localModernPlaceSound", World.class,
                double.class, double.class, double.class, String.class, float.class, float.class);
        Probe.reset();
        handler.invoke(target, null, 12.5D, 64.5D, -3.5D, "minecraft:block.stone.place", .9F, .8F);
        require(Probe.calls == 1, "Exactly one placement sound dispatch");
        require(Probe.world == null && Probe.x == 12.5D && Probe.y == 64.5D && Probe.z == -3.5D,
                "World and centered block position are preserved");
        require("minecraft:block.stone.place".equals(Probe.sound) && Probe.volume == .9F && Probe.pitch == .8F,
                "Native sound id, volume and pitch are preserved");
        System.out.println("PASS ViaPlaceSoundCheck (" + assertions + " assertions; no audio device or server)");
    }

    public static final class Probe {
        static int calls;
        static World world;
        static double x, y, z;
        static String sound;
        static float volume, pitch;

        public static void placeSound(World atWorld, double atX, double atY, double atZ,
                                      String id, float gain, float tone) {
            calls++;
            world = atWorld;
            x = atX;
            y = atY;
            z = atZ;
            sound = id;
            volume = gain;
            pitch = tone;
        }

        static void reset() {
            calls = 0;
            world = null;
            sound = null;
        }
    }

    private static final class Loader extends ClassLoader {
        Class<?> define(byte[] bytes) { return defineClass(null, bytes, 0, bytes.length); }
    }

    private static void require(boolean pass, String message) {
        assertions++;
        if (!pass) throw new AssertionError(message);
    }
}
