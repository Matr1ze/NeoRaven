package xyz.daikirai.via.modern;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.spongepowered.asm.lib.ClassReader;
import org.spongepowered.asm.lib.Opcodes;
import org.spongepowered.asm.lib.Type;
import org.spongepowered.asm.lib.tree.AbstractInsnNode;
import org.spongepowered.asm.lib.tree.AnnotationNode;
import org.spongepowered.asm.lib.tree.ClassNode;
import org.spongepowered.asm.lib.tree.FieldNode;
import org.spongepowered.asm.lib.tree.MethodInsnNode;
import org.spongepowered.asm.lib.tree.MethodNode;
import org.spongepowered.asm.lib.tree.VarInsnNode;
import org.spongepowered.asm.mixin.injection.points.BeforeReturn;
import org.spongepowered.asm.mixin.injection.struct.InjectionPointData;
import org.spongepowered.asm.mixin.injection.struct.MemberInfo;
import org.spongepowered.asm.mixin.refmap.IMixinContext;
import org.spongepowered.asm.mixin.refmap.ReferenceMapper;

/**
 * Uses actual Mixin 0.7.11 MemberInfo and RETURN selectors over unmodified
 * named/SRG Forge bytes. This does not start Minecraft or a full Mixin transform.
 * Args: production-classes-or-jar named-forge.jar srg-forge.jar mixin-runtime.jar
 */
public final class ViaTotemOverlayRuntimeCheck implements Opcodes {
    private static final String TARGET = "net/minecraftforge/client/GuiIngameForge";
    private static final String MIXIN = "xyz/daikirai/mixin/via/client/MixinGuiIngameTotemVia";
    private static final String EFFECT = "xyz/daikirai/via/modern/ViaModernTotemEffect";
    private static final String CALLBACK = "org/spongepowered/asm/mixin/injection/callback/CallbackInfo";
    private static final String DESC = "(F)V";
    private static int assertions;

    public static void main(String[] args) throws Exception {
        if (args.length != 4) throw new IllegalArgumentException(
                "production-classes-or-jar named-forge.jar srg-forge.jar mixin-runtime.jar");
        runtime(Paths.get(args[3]));
        ClassNode mixin = read(Paths.get(args[0]), MIXIN);
        AnnotationNode definition = annotation(mixin.visibleAnnotations, mixin.invisibleAnnotations,
                "Lorg/spongepowered/asm/mixin/Mixin;");
        require(Boolean.FALSE.equals(value(definition, "remap")), "Forge target retains remap=false");
        List<?> targets = (List<?>) value(definition, "value");
        require(targets != null && targets.size() == 1 && targets.get(0) instanceof Type
                && TARGET.equals(((Type) targets.get(0)).getInternalName()),
                "Compiled Mixin targets the actual Forge HUD class");
        MethodNode handler = method(mixin, "neoraven$modernTotemOverlay");
        require(("(FL" + CALLBACK + ";)V").equals(handler.desc), "Handler accepts the float and CallbackInfo");
        require((handler.access & ACC_STATIC) == 0, "Handler retains its instance callback signature");
        AnnotationNode inject = annotation(handler.visibleAnnotations, handler.invisibleAnnotations,
                "Lorg/spongepowered/asm/mixin/injection/Inject;");
        require(Boolean.FALSE.equals(value(inject, "remap")), "Explicit MCP/SRG selectors retain remap=false");
        require(Integer.valueOf(1).equals(value(inject, "require")), "Required injection remains require=1");
        require(!Boolean.TRUE.equals(value(inject, "cancellable")), "Overlay callback remains non-cancellable");
        List<?> raw = (List<?>) value(inject, "method");
        List<String> selectors = new ArrayList<String>();
        require(raw != null, "Compiled injection supplies method selectors");
        for (Object item : raw) {
            require(item instanceof String, "Compiled method selector is a string");
            selectors.add((String) item);
        }
        require(selectors.size() == 2 && new LinkedHashSet<String>(selectors).equals(
                new LinkedHashSet<String>(Arrays.asList("renderGameOverlay(F)V", "func_175180_a(F)V"))),
                "Both exact MCP/SRG aliases retain the correct float/void descriptor");
        List<?> points = (List<?>) value(inject, "at");
        require(points != null && points.size() == 1 && points.get(0) instanceof AnnotationNode,
                "Exactly one injection-point declaration remains");
        AnnotationNode at = (AnnotationNode) points.get(0);
        require("RETURN".equals(value(at, "value")), "Overlay remains injected at RETURN");
        Object ordinal = value(at, "ordinal");
        require(ordinal == null || Integer.valueOf(-1).equals(ordinal), "RETURN selector retains all return paths");
        Object shift = value(at, "shift");
        require(shift == null || (shift instanceof String[] && "NONE".equals(((String[]) shift)[1])),
                "RETURN injection is not shifted to another instruction");
        handler(handler);

        ClassNode named = read(Paths.get(args[1]), TARGET);
        ClassNode srg = read(Paths.get(args[2]), TARGET);
        require(TARGET.equals(named.name) && TARGET.equals(srg.name), "Both fixtures are actual Forge HUD classes");
        checkTarget(named, selectors, inject, "renderGameOverlay", "Named Forge");
        checkTarget(srg, selectors, inject, "func_175180_a", "Production SRG Forge");
        require(select(named, Collections.singletonList("renderGameOverlay")).size() == 1,
                "Negative control reproduces old MCP-only selector working in development");
        require(select(srg, Collections.singletonList("renderGameOverlay")).isEmpty(),
                "Negative control reproduces old MCP-only selector matching zero production methods");
        require(select(named, Collections.singletonList("renderGameOverlay(D)V")).isEmpty()
                && select(srg, Collections.singletonList("func_175180_a(D)V")).isEmpty(),
                "Actual MemberInfo rejects wrong argument descriptors in both namespaces");
        System.out.println("PASS ViaTotemOverlayRuntimeCheck (" + assertions
                + " assertions; actual Mixin 0.7.11 MemberInfo/BeforeReturn; real named/SRG Forge bytes;"
                + " MCP-only production failure reproduced; no game or full Mixin transform started)");
    }

    private static void runtime(Path expected) throws Exception {
        File file = expected.toFile().getCanonicalFile();
        require(file.equals(new File(MemberInfo.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getCanonicalFile()),
                "MemberInfo comes from the explicitly supplied runtime");
        require(file.equals(new File(BeforeReturn.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getCanonicalFile()),
                "BeforeReturn comes from the same explicitly supplied runtime");
        ClassNode bootstrap = read(file.toPath(), "org/spongepowered/asm/launch/MixinBootstrap");
        String version = null;
        for (Object item : bootstrap.fields) {
            FieldNode field = (FieldNode) item;
            if ("VERSION".equals(field.name) && "Ljava/lang/String;".equals(field.desc)
                    && field.value instanceof String) version = (String) field.value;
        }
        require(version != null && version.startsWith("0.7.11"),
                "Actual selector runtime's MixinBootstrap.VERSION is 0.7.11");
    }

    private static void handler(MethodNode handler) {
        int renderCalls = 0, calls = 0, returns = 0;
        for (AbstractInsnNode instruction : handler.instructions.toArray()) {
            if (instruction.getOpcode() == RETURN) returns++;
            if (instruction instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                calls++;
                require(!"cancel".equals(call.name), "Handler does not cancel the native HUD");
                if (call.getOpcode() == INVOKESTATIC && EFFECT.equals(call.owner)
                        && "render".equals(call.name) && DESC.equals(call.desc)) {
                    renderCalls++;
                    AbstractInsnNode argument = instruction.getPrevious();
                    while (argument != null && argument.getOpcode() < 0) argument = argument.getPrevious();
                    require(argument instanceof VarInsnNode && argument.getOpcode() == FLOAD
                            && ((VarInsnNode) argument).var == 1, "Render receives the original partialTicks argument");
                }
            }
        }
        require(renderCalls == 1 && calls == 1, "Handler calls ViaModernTotemEffect.render(F)V exactly once");
        require(returns == 1, "Handler retains its single ordinary return");
    }

    private static void checkTarget(final ClassNode owner, List<String> selectors, AnnotationNode inject,
            String expectedName, String label) {
        Set<MethodNode> matches = select(owner, selectors);
        require(matches.size() == 1, label + " aliases select exactly one actual target method");
        MethodNode target = matches.iterator().next();
        require(expectedName.equals(target.name) && DESC.equals(target.desc), label + " selects the correct float/void overlay");
        IMixinContext context = context(owner);
        InjectionPointData data = new InjectionPointData(context, target, inject, "RETURN",
                Collections.<String>emptyList(), "", "", -1, 0, "");
        Collection<AbstractInsnNode> returns = new ArrayList<AbstractInsnNode>();
        require(new BeforeReturn(data).find(target.desc, target.instructions, returns),
                label + " actual Mixin RETURN selector finds an injection point");
        require(!returns.isEmpty(), label + " still satisfies require=1");
        for (AbstractInsnNode instruction : returns) require(instruction.getOpcode() == RETURN,
                label + " selects a void RETURN opcode");
        System.out.println(label + ": targets=" + matches.size() + ", method=" + target.name
                + target.desc + ", matching RETURN points=" + returns.size());
    }

    private static Set<MethodNode> select(ClassNode owner, List<String> selectors) {
        Set<MethodNode> selected = new LinkedHashSet<MethodNode>();
        for (String selector : selectors) {
            MemberInfo member = MemberInfo.parseAndValidate(selector, context(owner));
            for (Object item : owner.methods) {
                MethodNode method = (MethodNode) item;
                if (member.matches(owner.name, method.name, method.desc)) selected.add(method);
            }
        }
        return selected;
    }

    private static IMixinContext context(final ClassNode owner) {
        return (IMixinContext) Proxy.newProxyInstance(ViaTotemOverlayRuntimeCheck.class.getClassLoader(),
                new Class<?>[] {IMixinContext.class}, (proxy, method, arguments) -> {
                    if ("getOption".equals(method.getName())) return false;
                    if ("getReferenceMapper".equals(method.getName())) return ReferenceMapper.DEFAULT_MAPPER;
                    if (method.getReturnType() == String.class) return owner.name;
                    if (method.getReturnType() == int.class) return 1000;
                    return null;
                });
    }

    private static ClassNode read(Path source, String internalName) throws Exception {
        byte[] bytes;
        if (Files.isDirectory(source)) bytes = Files.readAllBytes(source.resolve(internalName + ".class"));
        else try (ZipFile jar = new ZipFile(source.toFile())) {
            ZipEntry entry = jar.getEntry(internalName + ".class");
            require(entry != null, "Artifact contains " + internalName);
            try (InputStream in = jar.getInputStream(entry); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                for (int count; (count = in.read(buffer)) >= 0;) out.write(buffer, 0, count);
                bytes = out.toByteArray();
            }
        }
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        return node;
    }

    private static MethodNode method(ClassNode node, String name) {
        MethodNode found = null;
        for (Object item : node.methods) if (name.equals(((MethodNode) item).name)) {
            require(found == null, "Handler name resolves uniquely");
            found = (MethodNode) item;
        }
        require(found != null, "Compiled artifact contains " + name);
        return found;
    }

    private static AnnotationNode annotation(List<?> visible, List<?> invisible, String descriptor) {
        for (List<?> list : Arrays.asList(visible, invisible)) if (list != null)
            for (Object item : list) if (descriptor.equals(((AnnotationNode) item).desc)) return (AnnotationNode) item;
        throw new AssertionError("Missing compiled annotation " + descriptor);
    }

    private static Object value(AnnotationNode annotation, String key) {
        if (annotation.values != null) for (int i = 0; i < annotation.values.size(); i += 2)
            if (key.equals(annotation.values.get(i))) return annotation.values.get(i + 1);
        return null;
    }

    private static void require(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }
}
