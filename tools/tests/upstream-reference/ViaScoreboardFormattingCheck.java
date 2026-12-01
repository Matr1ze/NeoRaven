package xyz.daikirai.via.modern;

import net.minecraft.client.gui.FontRenderer;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import sun.misc.Unsafe;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.security.Permission;
import java.util.Arrays;
import java.util.zip.ZipFile;

/** Executes the compiled production private sanitizer; does not initialize any Boop module or game. */
public final class ViaScoreboardFormattingCheck implements Opcodes {
    private static final String SOURCE = "boop/boop/module/modules/render/Scoreboard";
    private static final String FIXTURE = "xyz/daikirai/via/modern/ScoreboardFormattingOracle";
    private static int assertions;

    public static void main(String[] args) throws Exception {
        SecurityManager previous = System.getSecurityManager();
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission permission) { }
            @Override public void checkConnect(String host, int port) { throw new AssertionError("No sockets permitted"); }
            @Override public void checkListen(int port) { throw new AssertionError("No sockets permitted"); }
            @Override public void checkAccept(String host, int port) { throw new AssertionError("No sockets permitted"); }
        });
        try {
            Class<?> oracle = productionSanitizer(args.length > 0 && args[0].endsWith(".jar") ? args[0] : null);
            Object target = oracle.newInstance();
            Method sanitize = oracle.getMethod("sanitizeFormatting", String.class);
            FontRenderer nativeFont = nativeFont();
            String[][] cases = {
                    {"\u00a7u", ""}, {"\u00a7j", ""}, {"\u00a7h", ""},
                    {"\u00a7u\u00a7j\u00a7h", ""}, {"\u00a7U", ""},
                    {"\u00a7ePurse: 119,538,\u00a7j590", "\u00a7ePurse: 119,538,590"},
                    {"\u00a7eSKYBLOCK\u00a7h GUEST", "\u00a7eSKYBLOCK GUEST"},
                    {"11/25/26\u00a7u m7Sv", "11/25/26 m7Sv"},
                    {"\u00a7aAquATM's Island", "\u00a7aAquATM's Island"},
                    {"\u00a7a\u00a7lvalid\u00a7r", "\u00a7a\u00a7lvalid\u00a7r"},
                    {"\u00a7x\u00a71\u00a72\u00a73\u00a74\u00a75\u00a76", "\u00a71\u00a72\u00a73\u00a74\u00a75\u00a76"},
                    {"\u00a7x\u00a71\u00a72\u00a73\u00a74\u00a75\u00a76Hex", "\u00a71\u00a72\u00a73\u00a74\u00a75\u00a76Hex"},
                    {"literal \u00a7? text", "literal  text"},
                    {"A\u00a7", "A"}, {"", ""}, {null, ""},
                    {"\u00a7f\u4e2d\u6587\u00a7j\u4f4d\u7f6e", "\u00a7f\u4e2d\u6587\u4f4d\u7f6e"}
            };
            for (String[] test : cases) {
                String actual = (String) sanitize.invoke(target, test[0]);
                require(actual.equals(test[1]), "Production sanitizer content mismatch for " + escape(test[0]));
                if (test[0] != null && !test[0].endsWith("\u00a7") && test[0].indexOf('\u4e2d') < 0) {
                    require(nativeFont.getStringWidth(actual) == nativeFont.getStringWidth(test[0]),
                            "Native visible width changes for " + escape(test[0]));
                }
            }
            for (String code : new String[] {"\u00a7u", "\u00a7j", "\u00a7h", "\u00a7x"}) {
                require(nativeFont.getStringWidth(code) == 0, "Actual native renderer consumes unknown formatting pair " + escape(code));
            }
            System.out.println("Executed compiled production sanitizeFormatting/isFormattingCode; AntiObfuscate dependency isolated as disabled.");
            System.out.println("Raw u/j/h entry codes, prefix/suffix joins, valid formatting and full hex sequences verified with actual native FontRenderer.getStringWidth.");
            System.out.println("PASS ViaScoreboardFormattingCheck (" + assertions + " assertions; no sockets opened)");
        } finally { System.setSecurityManager(previous); }
    }

    private static Class<?> productionSanitizer(String finalJar) throws Exception {
        ClassNode original = new ClassNode();
        try (ZipFile zip = finalJar == null ? null : new ZipFile(finalJar);
             InputStream in = zip == null
                     ? ViaScoreboardFormattingCheck.class.getClassLoader().getResourceAsStream(SOURCE + ".class")
                     : zip.getInputStream(zip.getEntry(SOURCE + ".class"))) {
            require(in != null, "Compiled production Scoreboard class exists");
            new ClassReader(in).accept(original, ClassReader.SKIP_FRAMES | ClassReader.SKIP_DEBUG);
        }
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        writer.visit(V1_8, ACC_PUBLIC, FIXTURE, null, "java/lang/Object", null);
        MethodVisitor ctor = writer.visitMethod(ACC_PUBLIC, "<init>", "()V", null, null);
        ctor.visitCode(); ctor.visitVarInsn(ALOAD, 0); ctor.visitMethodInsn(INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        ctor.visitInsn(RETURN); ctor.visitMaxs(0, 0); ctor.visitEnd();
        int copied = 0;
        for (Object item : original.methods) {
            MethodNode method = (MethodNode) item;
            if (!method.name.equals("sanitizeFormatting") && !method.name.equals("isFormattingCode")) continue;
            method.access = ACC_PUBLIC;
            for (AbstractInsnNode insn : method.instructions.toArray()) if (insn instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) insn;
                if (call.owner.equals(SOURCE)) call.owner = FIXTURE;
            }
            method.accept(writer); copied++;
        }
        require(copied == 2, "Both actual production private methods copied without rewriting their instructions");
        MethodVisitor strip = writer.visitMethod(ACC_PRIVATE, "stripObfuscation", "(Ljava/lang/String;)Ljava/lang/String;", null, null);
        strip.visitCode(); strip.visitVarInsn(ALOAD, 1); strip.visitInsn(ARETURN); strip.visitMaxs(0, 0); strip.visitEnd();
        writer.visitEnd(); final byte[] generated = writer.toByteArray();
        return new ClassLoader(ViaScoreboardFormattingCheck.class.getClassLoader()) {
            Class<?> define() { return defineClass(FIXTURE.replace('/', '.'), generated, 0, generated.length); }
        }.define();
    }

    private static FontRenderer nativeFont() throws Exception {
        Field field = Unsafe.class.getDeclaredField("theUnsafe"); field.setAccessible(true);
        FontRenderer font = (FontRenderer) ((Unsafe) field.get(null)).allocateInstance(FontRenderer.class);
        Field widths = FontRenderer.class.getDeclaredField("charWidth"); widths.setAccessible(true);
        int[] table = new int[256]; Arrays.fill(table, 6); widths.set(font, table);
        return font;
    }

    private static String escape(String text) {
        return text == null ? "null" : text.replace("\u00a7", "\\u00a7");
    }

    private static void require(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }
}
