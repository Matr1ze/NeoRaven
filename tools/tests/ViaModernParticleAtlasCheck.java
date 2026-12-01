package xyz.daikirai.via.modern;

import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.security.Permission;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import sun.misc.Unsafe;

/** Real native atlas guards, actual particle construction/update, and wind playback ordering. No GL/audio. */
public final class ViaModernParticleAtlasCheck {
    private static int assertions;

    public static void main(String[] args) {
        int exit = 0;
        try {
            System.setSecurityManager(new SecurityManager() {
                public void checkPermission(Permission permission) { }
                public void checkConnect(String host, int port) { throw new SecurityException("No sockets"); }
                public void checkListen(int port) { throw new SecurityException("No listeners"); }
            });
            nativeGuards();
            actualConstructionAndUpdates();
            windPlaybackOrdering();
            System.out.println("PASS ViaModernParticleAtlasCheck (" + assertions
                    + " assertions; real EntityFX setters and constructor/update, fixed texture buckets, wind sound before particles; no GL/audio/sockets)");
        } catch (Throwable failure) { failure.printStackTrace(); exit = 1; }
        System.exit(exit);
    }

    private static void nativeGuards() throws Exception {
        Field mode = ViaModernParticle.class.getDeclaredField("atlasTexture");
        mode.setAccessible(true);
        require(mode.getType() == boolean.class && Modifier.isFinal(mode.getModifiers()),
                "A particle's atlas choice is fixed for its EffectRenderer bucket");
        EntityFX atlas = (EntityFX) unsafe().allocateInstance(ViaModernParticle.class);
        mode.setBoolean(atlas, true);
        require(atlas.getFXLayer() == 1, "Atlas sprite particles select native terrain/item layer1");
        TextureAtlasSprite sprite = sprite("boop:modern/particle/gust_0");
        atlas.setParticleIcon(sprite);
        require(icon(atlas) == sprite, "Real EntityFX accepts the modern atlas icon");
        boolean rejected = false;
        try { atlas.setParticleTextureIndex(65); } catch (RuntimeException expected) { rejected = true; }
        require(rejected, "Real native layer1 rejects the legacy sheet setter");

        EntityFX fallback = (EntityFX) unsafe().allocateInstance(ViaModernParticle.class);
        require(fallback.getFXLayer() == 0, "An unavailable atlas retains the native legacy sheet layer0");
        fallback.setParticleTextureIndex(65);
        Field x = EntityFX.class.getDeclaredField("particleTextureIndexX"); x.setAccessible(true);
        Field y = EntityFX.class.getDeclaredField("particleTextureIndexY"); y.setAccessible(true);
        require(x.getInt(fallback) == 1 && y.getInt(fallback) == 4, "Real sheet setter retains correct fallback UV indices");
        rejected = false;
        try { fallback.setParticleIcon(sprite); } catch (RuntimeException expected) { rejected = true; }
        require(rejected, "Native API guard remains real rather than mocked or disabled");
    }

    private static void actualConstructionAndUpdates() throws Exception {
        Field atlasField = ViaModernParticleTextures.class.getDeclaredField("atlas"); atlasField.setAccessible(true);
        Object saved = atlasField.get(null);
        TextureAtlasSprite first = sprite("boop:modern/particle/sonic_boom_0");
        TextureAtlasSprite next = sprite("boop:modern/particle/sonic_boom_1");
        FixedAtlas atlas = new FixedAtlas(first);
        try {
            atlasField.set(null, atlas);
            // Sonic boom's fixed lifetime and stationary update need neither a World nor OpenGL.
            ViaModernParticle modern = new ViaModernParticle(null, "minecraft:sonic_boom", 1, 2, 3, 0, 0, 0);
            require(modern.getFXLayer() == 1 && icon(modern) == first,
                    "Actual production constructor selects layer1 before calling its real atlas setter");
            atlas.sprite = next;
            modern.onUpdate();
            require(modern.getFXLayer() == 1 && icon(modern) == next,
                    "Actual frame animation retains layer1 and updates the real icon");
            atlasField.set(null, null);
            modern.onUpdate();
            require(modern.getFXLayer() == 1 && icon(modern) == next,
                    "Loss of the atlas cannot move an already-queued particle between texture buckets");

            ViaModernParticle fallback = new ViaModernParticle(null, "minecraft:sonic_boom", 1, 2, 3, 0, 0, 0);
            require(fallback.getFXLayer() == 0 && icon(fallback) == null,
                    "Actual constructor uses the native legacy sheet when no atlas exists");
            atlasField.set(null, atlas);
            fallback.onUpdate();
            require(fallback.getFXLayer() == 0 && icon(fallback) == null,
                    "A late atlas cannot switch an already-queued fallback particle into layer1");
        } finally { atlasField.set(null, saved); }
    }

    private static void windPlaybackOrdering() throws Exception {
        ClassNode particle = read("xyz/daikirai/via/modern/ViaModernParticle");
        int modeWrites = 0;
        for (Object object : particle.methods) {
            MethodNode method = (MethodNode) object;
            int index = 0, modeAt = -1, firstIcon = -1;
            for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null; instruction = instruction.getNext(), index++) {
                if (instruction instanceof FieldInsnNode) {
                    FieldInsnNode field = (FieldInsnNode) instruction;
                    if (field.getOpcode() == Opcodes.PUTFIELD && field.owner.equals(particle.name) && field.name.equals("atlasTexture")) {
                        modeWrites++;
                        require(method.name.equals("<init>"), "Texture mode never changes after construction");
                        modeAt = index;
                    }
                }
                if (instruction instanceof MethodInsnNode) {
                    MethodInsnNode call = (MethodInsnNode) instruction;
                    if (call.name.equals("setParticleIcon") && firstIcon < 0) firstIcon = index;
                }
            }
            if (method.name.equals("<init>") && firstIcon >= 0)
                require(modeAt >= 0 && modeAt < firstIcon, "Constructor sets the texture mode before native icon validation");
        }
        require(modeWrites == 1, "The immutable texture bucket is selected exactly once");

        ClassNode wind = read("xyz/daikirai/via/modern/ViaWindChargeExplosionProtocol");
        MethodNode handle = null;
        for (Object object : wind.methods) {
            MethodNode method = (MethodNode) object;
            if (method.name.equals("handle") && method.desc.equals("(Lnet/minecraft/network/play/server/S27PacketExplosion;)Z")) handle = method;
        }
        require(handle != null, "Actual packet-handling method is inspected");
        int index = 0, soundAt = -1, particleAt = -1, soundCalls = 0;
        for (AbstractInsnNode instruction = handle.instructions.getFirst(); instruction != null; instruction = instruction.getNext(), index++) {
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (call.owner.equals("xyz/daikirai/via/modern/ViaModernSoundProtocol") && call.name.equals("windBurst")) {
                    soundCalls++; soundAt = index;
                }
            }
            if (instruction instanceof TypeInsnNode && instruction.getOpcode() == Opcodes.NEW
                    && ((TypeInsnNode) instruction).desc.equals("xyz/daikirai/via/modern/ViaModernParticle")) particleAt = index;
        }
        require(soundCalls == 1 && soundAt >= 0 && particleAt >= 0 && soundAt < particleAt,
                "Wind burst sound executes before particle construction can fail; only one sound call remains");
    }

    private static final class FixedAtlas extends TextureMap {
        TextureAtlasSprite sprite;
        FixedAtlas(TextureAtlasSprite sprite) { super("textures"); this.sprite = sprite; }
        @Override public TextureAtlasSprite getAtlasSprite(String name) { return sprite; }
    }
    private static TextureAtlasSprite sprite(String name) throws Exception {
        Constructor<TextureAtlasSprite> constructor = TextureAtlasSprite.class.getDeclaredConstructor(String.class);
        constructor.setAccessible(true); return constructor.newInstance(name);
    }
    private static Object icon(EntityFX particle) throws Exception {
        Field field = EntityFX.class.getDeclaredField("particleIcon"); field.setAccessible(true); return field.get(particle);
    }
    private static Unsafe unsafe() throws Exception {
        Field field = Unsafe.class.getDeclaredField("theUnsafe"); field.setAccessible(true); return (Unsafe) field.get(null);
    }
    private static ClassNode read(String name) throws Exception {
        try (InputStream input = ViaModernParticleAtlasCheck.class.getClassLoader().getResourceAsStream(name + ".class")) {
            require(input != null, "Production class is available: " + name);
            ClassNode node = new ClassNode(); new ClassReader(input).accept(node, 0); return node;
        }
    }
    private static void require(boolean condition, String message) {
        assertions++; if (!condition) throw new AssertionError(message);
    }
}
