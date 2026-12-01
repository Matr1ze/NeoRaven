package xyz.daikirai.via.modern;

import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

/** Replays the compiled HUD drawItem method with recorded rendering boundaries; no GL context. */
public final class ViaShieldGuiCheck implements Opcodes {
    private static final String SOURCE = "xyz/daikirai/util/RenderUtils";
    private static final String ROOT = "xyz/daikirai/via/modern/ViaShieldGuiCheck$";
    private static final String TARGET = "xyz/daikirai/via/modern/ShieldGuiReplay";
    private static int assertions;

    public static void main(String[] args) throws Exception {
        Method draw = replay().getMethod("drawItem", ItemStack.class, float.class, float.class);
        for (boolean enchanted : new boolean[]{false, true}) {
            for (boolean fail : new boolean[]{false, true}) {
                run(draw, true, false, enchanted, fail);
                run(draw, false, false, enchanted, fail);
                run(draw, false, true, enchanted, fail);
            }
        }
        Probe.reset(false, false);
        draw.invoke(null, new Object[]{null, 1F, 2F});
        require(Probe.events.isEmpty(), "Null stack never changes renderer state");
        System.out.println("PASS ViaShieldGuiCheck (" + assertions + " assertions; compiled production drawItem replayed; no display or sockets)");
    }

    private static void run(Method draw, boolean shield, boolean gui3d, boolean enchanted, boolean fail) throws Exception {
        ItemStack stack = new ItemStack(new TestItem(enchanted));
        if (shield) {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("VR|Protocol1_9To1_8|id", 442);
            stack.setTagCompound(tag);
        }
        require(ViaModernItemUsePhysics.isShield(stack) == shield, "Actual modern source identity selects shield only");
        Probe.reset(gui3d, fail);
        float x = 12.375F, y = -7.625F;
        try {
            draw.invoke(null, stack, x, y);
            require(!fail, "Successful draw returns normally");
        } catch (InvocationTargetException failure) {
            require(fail && failure.getCause() instanceof IllegalStateException,
                    "Draw failure propagates after both finally blocks");
        }
        require(Probe.client.renderer.zLevel == 27.25F, "Caller renderer zLevel is restored");
        require(Probe.depth == 0 && Probe.pushes == 1 && Probe.pops == 1, "Matrix is restored on return and exception");
        require(Probe.filterSets == 1 && Probe.filterRestores == 1, "Atlas filtering is restored on return and exception");
        require(!Probe.rescale && !Probe.lighting, "Outer cleanup disables item rescale and lighting");
        require(Probe.statesOpened == (enchanted ? 1 : 0) && Probe.statesClosed == (enchanted ? 1 : 0),
                "Enchanted-state scope closes even after early return or exception");
        require(Probe.rendererZAtDraw == -100F, "GUI or legacy renderer receives the intended HUD zLevel");
        require(Probe.events.indexOf("pop") < Probe.events.indexOf("filterRestore"), "Inner matrix cleanup precedes outer texture cleanup");
        require(Probe.events.get(Probe.events.size() - 1).equals("color"), "Final color reset always executes");
        if (shield) {
            require(Probe.guiDraws == 1 && Probe.legacyDraws == 0 && Probe.cameraTransforms == 0,
                    "Shield uses the native GUI entry exactly once and bypasses legacy model rendering");
            require(Probe.drawn == stack && Probe.guiX == 0 && Probe.guiY == 0, "Original shield reaches GUI hook at local origin");
            require(Probe.transforms.size() == 1, "Shield receives no legacy icon rotations or scales");
            float[] translation = Probe.transforms.get(0);
            require(translation[0] == x && translation[1] == y && translation[2] == 0F,
                    "Fractional HUD coordinates survive without an extra depth translation");
        } else {
            require(Probe.guiDraws == 0 && Probe.legacyDraws == 1 && Probe.cameraTransforms == 1,
                    "Ordinary items retain the previous camera/model path");
            require(Probe.drawn == stack, "Ordinary renderer receives original item");
            require(Probe.transforms.size() == (gui3d ? 7 : 6), "Ordinary item retains its complete legacy transform sequence");
            require(Probe.transforms.get(0)[0] == x && Probe.transforms.get(0)[1] == y,
                    "Ordinary fractional coordinates remain intact");
            require(Probe.rotations == (gui3d ? 2 : 1) && Probe.scales == 3,
                    "Ordinary flat and 3D icon rotations and scale counts remain intact");
        }
    }

    private static Class<?> replay() throws Exception {
        ClassNode source = new ClassNode();
        try (InputStream input = ViaShieldGuiCheck.class.getClassLoader().getResourceAsStream(SOURCE + ".class")) {
            if (input == null) throw new AssertionError("Compile production main classes before this check");
            new ClassReader(input).accept(source, 0);
        }
        Map<String, String> types = new LinkedHashMap<String, String>();
        types.put(SOURCE, TARGET);
        types.put("net/minecraft/client/Minecraft", ROOT + "Client");
        types.put("net/minecraft/client/renderer/entity/RenderItem", ROOT + "Renderer");
        types.put("net/minecraft/client/renderer/ItemModelMesher", ROOT + "Mesher");
        types.put("net/minecraft/client/renderer/texture/TextureManager", ROOT + "Textures");
        types.put("net/minecraft/client/renderer/texture/ITextureObject", ROOT + "Texture");
        types.put("net/minecraft/client/resources/model/IBakedModel", ROOT + "Model");
        types.put("net/minecraft/util/ResourceLocation", "java/lang/String");
        types.put("xyz/daikirai/render/HandState", ROOT + "State");
        types.put("net/minecraft/client/renderer/GlStateManager", ROOT + "Probe");
        types.put("net/minecraft/client/renderer/RenderHelper", ROOT + "Probe");
        types.put("net/minecraft/client/renderer/texture/TextureMap", ROOT + "Probe");
        types.put("net/minecraft/client/renderer/OpenGlHelper", ROOT + "Probe");
        types.put("net/minecraftforge/client/ForgeHooksClient", ROOT + "Probe");
        types.put("xyz/daikirai/gui/onyx/render/Shader", ROOT + "Probe");
        ClassNode target = new ClassNode();
        target.version = V1_8;
        target.access = ACC_PUBLIC | ACC_SUPER;
        target.name = TARGET;
        target.superName = "java/lang/Object";
        target.fields.add(new FieldNode(ACC_PUBLIC | ACC_STATIC, "mc", "L" + ROOT + "Client;", null, null));
        for (Object entry : source.methods) {
            MethodNode method = (MethodNode) entry;
            if (!method.name.equals("drawItem") || !method.desc.equals("(Lnet/minecraft/item/ItemStack;FF)V")) continue;
            method.localVariables = null;
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (instruction instanceof FrameNode || instruction instanceof LineNumberNode) {
                    method.instructions.remove(instruction);
                } else if (instruction instanceof TypeInsnNode) {
                    TypeInsnNode type = (TypeInsnNode) instruction;
                    type.desc = replace(type.desc, types);
                } else if (instruction instanceof FieldInsnNode) {
                    FieldInsnNode field = (FieldInsnNode) instruction;
                    field.owner = replace(field.owner, types);
                    field.desc = replace(field.desc, types);
                } else if (instruction instanceof MethodInsnNode) {
                    MethodInsnNode call = (MethodInsnNode) instruction;
                    if (call.owner.equals(SOURCE) && call.name.equals("resetColor")) call.owner = ROOT + "Probe";
                    call.owner = replace(call.owner, types);
                    call.desc = replace(call.desc, types);
                    if (call.getOpcode() == INVOKEINTERFACE && call.owner.startsWith(ROOT)) {
                        call.setOpcode(INVOKEVIRTUAL);
                        call.itf = false;
                    }
                }
            }
            target.methods.add(method);
        }
        require(target.methods.size() == 1, "Exact compiled production drawItem entry is present");
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        target.accept(writer);
        Class<?> runtime = new Loader().define(writer.toByteArray());
        runtime.getField("mc").set(null, Probe.client);
        return runtime;
    }

    private static String replace(String value, Map<String, String> types) {
        for (Map.Entry<String, String> type : types.entrySet()) value = value.replace(type.getKey(), type.getValue());
        return value;
    }
    private static void require(boolean value, String message) {
        assertions++;
        if (!value) throw new AssertionError(message);
    }
    public static final class Loader extends ClassLoader {
        Class<?> define(byte[] bytes) { return defineClass(TARGET.replace('/', '.'), bytes, 0, bytes.length); }
    }
    public static final class TestItem extends Item {
        private final boolean enchanted;
        TestItem(boolean value) { enchanted = value; }
        @Override public boolean hasEffect(ItemStack stack) { return enchanted; }
    }
    public static final class Client {
        final Renderer renderer = new Renderer();
        final Textures textures = new Textures();
        public Renderer getRenderItem() { return renderer; }
        public Textures getTextureManager() { return textures; }
    }
    public static final class Renderer {
        public float zLevel = 27.25F;
        public Mesher getItemModelMesher() { return new Mesher(); }
        public void renderItemIntoGUI(ItemStack stack, int x, int y) {
            Probe.guiDraws++; Probe.guiX = x; Probe.guiY = y; draw(stack);
        }
        public void renderItem(ItemStack stack, Model model) { Probe.legacyDraws++; draw(stack); }
        private void draw(ItemStack stack) {
            Probe.drawn = stack; Probe.rendererZAtDraw = zLevel;
            if (Probe.fail) throw new IllegalStateException("Synthetic renderer failure");
        }
    }
    public static final class Mesher { public Model getItemModel(ItemStack stack) { return new Model(); } }
    public static final class Model { public boolean isGui3d() { return Probe.gui3d; } }
    public static final class Textures {
        public void bindTexture(String resource) { Probe.events.add("bind"); }
        public Texture getTexture(String resource) { return new Texture(); }
    }
    public static final class Texture {
        public void setBlurMipmap(boolean blur, boolean mipmap) { Probe.filterSets++; Probe.events.add("filterSet"); }
        public void restoreLastBlurMipmap() { Probe.filterRestores++; Probe.events.add("filterRestore"); }
    }
    public static final class State {
        public State() { Probe.statesOpened++; }
        public void close() { Probe.statesClosed++; Probe.events.add("stateClose"); }
    }
    public static final class Probe {
        public static final Client client = new Client();
        public static final int defaultTexUnit = 33984;
        public static final String locationBlocksTexture = "atlas";
        static int depth, pushes, pops, filterSets, filterRestores, statesOpened, statesClosed;
        static int guiDraws, legacyDraws, cameraTransforms, rotations, scales, guiX, guiY;
        static boolean gui3d, fail, rescale, lighting;
        static float rendererZAtDraw;
        static ItemStack drawn;
        static final List<String> events = new ArrayList<String>();
        static final List<float[]> transforms = new ArrayList<float[]>();
        static void reset(boolean model3d, boolean failure) {
            depth = pushes = pops = filterSets = filterRestores = statesOpened = statesClosed = 0;
            guiDraws = legacyDraws = cameraTransforms = rotations = scales = 0;
            gui3d = model3d; fail = failure; rescale = lighting = false;
            drawn = null; rendererZAtDraw = Float.NaN; events.clear(); transforms.clear();
            client.renderer.zLevel = 27.25F;
        }
        public static Model handleCameraTransforms(Model model, ItemCameraTransforms.TransformType type) {
            cameraTransforms++; return model;
        }
        public static void pushMatrix() { depth++; pushes++; events.add("push"); }
        public static void popMatrix() { depth--; pops++; events.add("pop"); }
        public static void translate(float x, float y, float z) { transforms.add(new float[]{x, y, z}); }
        public static void scale(float x, float y, float z) { scales++; transforms.add(new float[]{x, y, z}); }
        public static void rotate(float angle, float x, float y, float z) { rotations++; transforms.add(new float[]{angle,x,y,z}); }
        public static void enableRescaleNormal() { rescale = true; }
        public static void disableRescaleNormal() { rescale = false; }
        public static void enableLighting() { lighting = true; }
        public static void disableLighting() { lighting = false; }
        public static void enableGUIStandardItemLighting() { lighting = true; }
        public static void disableStandardItemLighting() { lighting = false; }
        public static void color(float r, float g, float b, float a) { events.add("color"); }
        public static void resetColor() { color(1F,1F,1F,1F); }
        public static void unbind() { events.add("unbind"); }
        public static void setActiveTexture(int unit) { }
        public static void enableTexture2D() { }
        public static void enableBlend() { }
        public static void disableBlend() { }
        public static void tryBlendFuncSeparate(int src, int dst, int srcAlpha, int dstAlpha) { }
        public static void blendFunc(int src, int dst) { }
        public static void enableAlpha() { }
        public static void alphaFunc(int function, float ref) { }
        public static void enableDepth() { }
        public static void depthMask(boolean value) { }
        public static void depthFunc(int value) { }
        public static void matrixMode(int value) { }
    }
}
