package xyz.daikirai.via.modern;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.Pbuffer;
import org.lwjgl.opengl.PixelFormat;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;
import sun.misc.Unsafe;

/** Real offscreen GL draw through Forge RenderItem, including both native glint passes. */
public final class ViaModernWeaponGlintCheck {
    private static int assertions;
    private static int color = 0xFF8C8C8C;
    private static Object renderer;
    private static Method render;
    private static ItemStack stack;
    private static final IBakedModel MODEL = new Model();
    private static Textures textures;

    public static void main(String[] args) throws Exception {
        Pbuffer buffer = new Pbuffer(32, 32, new PixelFormat().withDepthBits(24), null, null);
        try {
            buffer.makeCurrent();
            OpenGlHelper.initializeTextures();
            textures = new Textures();
            Class<?> replay = replay();
            Field unsafeField = Unsafe.class.getDeclaredField("theUnsafe");
            unsafeField.setAccessible(true);
            renderer = ((Unsafe) unsafeField.get(null)).allocateInstance(replay);
            Field manager = replay.getDeclaredField("textureManager");
            manager.setAccessible(true);
            manager.set(renderer, textures);
            render = replay.getMethod("renderItem", ItemStack.class, IBakedModel.class);
            stack = new ItemStack(new Item() {
                public boolean hasEffect(ItemStack item) { return true; }
            });

            int[] broken = draw(false), fixed = draw(true);
            require(GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA) == GL11.GL_ONE, "Native glint restores standard alpha source despite legacy state cache");
            require(GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA) == GL11.GL_ZERO, "Native glint restores standard alpha destination despite legacy state cache");
            require(broken[0] == broken[1], "Negative control reproduces uniform gray weapon overlay");
            require(fixed[0] != fixed[1], "Gray configured glint preserves red/blue base texture");
            color = 0xFF603090;
            int[] colored = draw(true);
            require(colored[0] != colored[1], "Colored glint preserves base texture");
            require(colored[0] != fixed[0], "Glint color still changes the rendered result");
            for (boolean enabled : new boolean[]{false, true}) {
                if (enabled) GlStateManager.enableBlend(); else GlStateManager.disableBlend();
                GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ZERO, GL11.GL_ZERO, GL11.GL_ONE);
                ViaModernWeaponRenderer.withItemBlending(new Runnable() {
                    public void run() {
                        require(GL11.glIsEnabled(GL11.GL_BLEND), "Draw enables blending");
                        GlStateManager.blendFunc(GL11.GL_SRC_COLOR, GL11.GL_ONE);
                    }
                });
                restored(enabled);
                try {
                    ViaModernWeaponRenderer.withItemBlending(new Runnable() {
                        public void run() { throw new IllegalStateException("expected"); }
                    });
                    throw new AssertionError("Expected draw failure");
                } catch (IllegalStateException expected) {
                    restored(enabled);
                }
            }
            try (InputStream stream = ViaModernWeaponRenderer.class.getResourceAsStream("ViaModernWeaponRenderer.class")) {
                ClassNode node = new ClassNode();
                new ClassReader(stream).accept(node, 0);
                boolean connected = false;
                for (Object value : node.methods) {
                    MethodNode method = (MethodNode) value;
                    if (!method.name.equals("renderLitModel")) continue;
                    for (AbstractInsnNode instruction : method.instructions.toArray()) if (instruction instanceof MethodInsnNode)
                        connected |= ((MethodInsnNode) instruction).name.equals("withItemBlending");
                }
                require(connected, "Both held weapon paths use the verified blend scope");
            }
            require(GL11.glGetError() == GL11.GL_NO_ERROR, "Offscreen draw has no GL errors");
            System.out.println("PASS ViaModernWeaponGlintCheck (" + assertions + " assertions; native Forge glint passes; gray negative control; offscreen GL " + GL11.glGetString(GL11.GL_RENDERER) + ")");
        } finally {
            buffer.destroy();
        }
    }

    private static void restored(boolean enabled) {
        require(GL11.glIsEnabled(GL11.GL_BLEND) == enabled, "Prior blend enable restored");
        require(GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB) == GL11.GL_ONE, "Prior RGB source restored");
        require(GL11.glGetInteger(GL14.GL_BLEND_DST_RGB) == GL11.GL_ZERO, "Prior RGB destination restored");
        require(GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA) == GL11.GL_ZERO, "Prior alpha source restored");
        require(GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA) == GL11.GL_ONE, "Prior alpha destination restored");
    }

    private static int[] draw(boolean fixed) throws Exception {
        GL11.glViewport(0, 0, 32, 32);
        GlStateManager.matrixMode(GL11.GL_PROJECTION); GlStateManager.loadIdentity();
        GL11.glOrtho(-.25, .25, -.25, .25, -1, 1);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW); GlStateManager.loadIdentity();
        GlStateManager.disableLighting(); GlStateManager.disableCull();
        GlStateManager.enableTexture2D(); GlStateManager.enableDepth();
        GlStateManager.depthMask(true); GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.disableBlend(); GlStateManager.color(1, 1, 1, 1);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        textures.bindTexture(new ResourceLocation("minecraft", "textures/atlas/blocks.png"));
        Runnable draw = new Runnable() {
            public void run() {
                try { render.invoke(renderer, stack, MODEL); }
                catch (Exception failure) { throw new RuntimeException(failure); }
            }
        };
        if (fixed) ViaModernWeaponRenderer.withItemBlending(draw); else draw.run();
        ByteBuffer pixels = BufferUtils.createByteBuffer(32 * 32 * 4);
        GL11.glReadPixels(0, 0, 32, 32, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);
        return new int[]{rgb(pixels, 8, 16), rgb(pixels, 24, 16)};
    }

    private static int rgb(ByteBuffer pixels, int x, int y) {
        int offset = (y * 32 + x) * 4;
        return (pixels.get(offset) & 255) << 16 | (pixels.get(offset + 1) & 255) << 8 | pixels.get(offset + 2) & 255;
    }

    public static int glintColor() { return color; }
    public static long systemTime() { return 1000L; }

    private static Class<?> replay() throws Exception {
        final String name = "net.minecraft.client.renderer.entity.RenderItem";
        return new ClassLoader(ViaModernWeaponGlintCheck.class.getClassLoader()) {
            protected Class<?> loadClass(String type, boolean resolve) throws ClassNotFoundException {
                if (!type.equals(name)) return super.loadClass(type, resolve);
                try (InputStream stream = getParent().getResourceAsStream(type.replace('.', '/') + ".class")) {
                    ClassNode node = new ClassNode(); new ClassReader(stream).accept(node, 0);
                    // Same two colour arguments GlintColorizer replaces; freeze only the clock.
                    for (Object value : node.methods) {
                        MethodNode method = (MethodNode) value;
                        if (!method.name.equals("renderEffect")) continue;
                        for (AbstractInsnNode instruction : method.instructions.toArray()) {
                            if (instruction instanceof LdcInsnNode && Integer.valueOf(-8372020).equals(((LdcInsnNode) instruction).cst))
                                method.instructions.set(instruction, new MethodInsnNode(Opcodes.INVOKESTATIC, "xyz/daikirai/via/modern/ViaModernWeaponGlintCheck", "glintColor", "()I", false));
                            if (instruction instanceof MethodInsnNode && ((MethodInsnNode) instruction).name.equals("getSystemTime")) {
                                ((MethodInsnNode) instruction).owner = "xyz/daikirai/via/modern/ViaModernWeaponGlintCheck";
                                ((MethodInsnNode) instruction).name = "systemTime";
                            }
                        }
                    }
                    ClassWriter writer = new ClassWriter(0); node.accept(writer);
                    byte[] bytes = writer.toByteArray(); return defineClass(type, bytes, 0, bytes.length);
                } catch (Exception failure) { throw new ClassNotFoundException(type, failure); }
            }
        }.loadClass(name);
    }

    private static void require(boolean pass, String message) {
        assertions++; if (!pass) throw new AssertionError(message);
    }

    private static final class Textures extends TextureManager {
        final int base = texture(false), glint = texture(true);
        Textures() { super(null); }
        public void bindTexture(ResourceLocation location) {
            GlStateManager.bindTexture(location.getResourcePath().contains("enchanted_item_glint") ? glint : base);
        }
        private static int texture(boolean glint) {
            int id = GL11.glGenTextures(); GlStateManager.bindTexture(id);
            ByteBuffer pixels = BufferUtils.createByteBuffer(8);
            pixels.put(new byte[]{(byte)(glint ? 255 : 128), 0, 0, (byte)255,
                    0, 0, (byte)(glint ? 255 : 128), (byte)255});
            if (glint) { pixels.clear(); for (int i=0;i<8;i++) pixels.put((byte)255); }
            pixels.flip();
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, 2, 1, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            return id;
        }
    }

    private static final class Model implements IBakedModel {
        final List<BakedQuad> quads;
        Model() {
            int[] vertices = new int[28];
            float[][] positions = {{0,0,0},{1,0,0},{1,1,0},{0,1,0}};
            for (int i=0;i<4;i++) {
                for (int j=0;j<3;j++) vertices[i*7+j] = Float.floatToRawIntBits(positions[i][j]);
                vertices[i*7+3] = -1;
                vertices[i*7+4] = Float.floatToRawIntBits(positions[i][0]);
                vertices[i*7+5] = Float.floatToRawIntBits(positions[i][1]);
            }
            quads = Collections.singletonList(new BakedQuad(vertices, -1, EnumFacing.SOUTH));
        }
        public List<BakedQuad> getFaceQuads(EnumFacing face) { return Collections.emptyList(); }
        public List<BakedQuad> getGeneralQuads() { return quads; }
        public boolean isAmbientOcclusion() { return false; }
        public boolean isGui3d() { return false; }
        public boolean isBuiltInRenderer() { return false; }
        public TextureAtlasSprite getParticleTexture() { return null; }
        public ItemCameraTransforms getItemCameraTransforms() { return ItemCameraTransforms.DEFAULT; }
    }
}
