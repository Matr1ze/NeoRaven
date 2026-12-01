package xyz.daikirai.via.modern;

import java.io.*;
import java.lang.reflect.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.Permission;
import java.util.*;
import java.util.zip.*;
import org.spongepowered.asm.lib.*;
import org.spongepowered.asm.lib.tree.*;
import org.spongepowered.asm.mixin.injection.InjectionPoint;
import org.spongepowered.asm.mixin.injection.callback.CallbackInjector;
import org.spongepowered.asm.mixin.injection.code.Injector;
import org.spongepowered.asm.mixin.injection.struct.Target;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import org.spongepowered.asm.mixin.injection.invoke.arg.ArgsClassGenerator;
import org.spongepowered.asm.mixin.injection.points.*;
import org.spongepowered.asm.mixin.injection.struct.InjectionPointData;
import org.spongepowered.asm.mixin.refmap.*;
import org.spongepowered.asm.mixin.MixinEnvironment;
import sun.misc.Unsafe;

/** Actual installed Mixin0.7.11 selectors and Args generator, vanilla/OptiFine/native bytecode. */
public final class ViaEntityDimensionsRuntimeCheck implements Opcodes {
    private static final String SKELETON = "net/minecraft/entity/monster/EntitySkeleton";
    private static int assertions;
    public static void main(String[] args) throws Exception {
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission p) { }
            @Override public void checkConnect(String h, int p) { throw new SecurityException("No sockets"); }
            @Override public void checkListen(int p) { throw new SecurityException("No sockets"); }
            @Override public void checkAccept(String h, int p) { throw new SecurityException("No sockets"); }
        });
        File runtime = new File(BeforeFinalReturn.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        require(runtime.getName().equals("OneConfig-2.3.4.jar"), "Actual installed runtime, not development Mixin");
        try (ZipFile zip = new ZipFile(runtime)) {
            ClassNode bootstrap = read(zip, "org/spongepowered/asm/launch/MixinBootstrap.class");
            boolean version = false;
            for (Object item : bootstrap.fields) { FieldNode field = (FieldNode) item; if (field.name.equals("VERSION")) version = "0.7.11".equals(field.value); }
            require(version, "Actual runtime VERSION is 0.7.11");
        }
        Map<String, Mapping> mappings = mappings(Paths.get(args[3]));
        Mapping skeleton = mappings.get(SKELETON), entity = mappings.get("net/minecraft/entity/Entity");
        inheritMethod(mappings, skeleton, "onLivingUpdate", "()V");
        inheritMethod(mappings, skeleton, "setSkeletonType", "(I)V");
        String target = "L" + skeleton.official + ";" + entity.methods.get("setSize").replace("|", "");
        try (ZipFile vanilla = new ZipFile(args[0]); ZipFile optifine = new ZipFile(args[1]);
             URLClassLoader loader = new URLClassLoader(new URL[]{new File(args[1]).toURI().toURL()}, ViaEntityDimensionsRuntimeCheck.class.getClassLoader())) {
            ClassNode original = read(vanilla, skeleton.official + ".class");
            ClassNode patched = patched(loader, vanilla, optifine, skeleton.official);
            selectors(original, skeleton, target, "actual vanilla");
            selectors(patched, skeleton, target, "actual OptiFine M5");
            try (ZipFile development = new ZipFile(args[4])) {
                Mapping named = new Mapping(SKELETON); named.methods.put("onLivingUpdate", "onLivingUpdate"); named.methods.put("setSkeletonType", "setSkeletonType");
                selectors(read(development, SKELETON + ".class"), named,
                        "L" + SKELETON + ";setSize(FF)V", "named development");
            }
            ClassNode production = production(args[2], "xyz/daikirai/mixin/via/entity/MixinEntitySkeletonDimensionsVia.class");
            AnnotationNode modify = annotation(method(production, "boop$modernSkeletonSize"), "Lorg/spongepowered/asm/mixin/injection/ModifyArgs;");
            require(Integer.valueOf(3).equals(value(modify, "require")) && Integer.valueOf(3).equals(value(modify, "allow")), "Compiled ModifyArgs requires all three actual size invocations");
            AnnotationNode inject = annotation(method(production, "boop$synchronizeModernSkeletonSize"), "Lorg/spongepowered/asm/mixin/injection/Inject;");
            Object points = value(inject, "at"); AnnotationNode at = (AnnotationNode) ((List<?>) points).get(0);
            require("TAIL".equals(value(at, "value")), "Compiled synchronization uses actual runtime TAIL");
            require(Integer.valueOf(2).equals(value(inject, "require")) && Integer.valueOf(2).equals(value(inject, "allow")), "Compiled synchronization requires one point in each non-constructor method");
            AnnotationNode init = annotation(method(production, "boop$initializeModernSkeletonSize"), "Lorg/spongepowered/asm/mixin/injection/Inject;");
            AnnotationNode initAt = (AnnotationNode) ((List<?>) value(init, "at")).get(0);
            require("RETURN".equals(value(initAt, "value")), "Constructor uses RETURN, the only selector permitted by actual Mixin 0.7.11 CallbackInjector");
            require(((List<?>) value(init, "method")).equals(Collections.singletonList("<init>")), "Constructor injection is isolated from non-constructor TAIL sites");
            require(Integer.valueOf(1).equals(value(init, "require")) && Integer.valueOf(1).equals(value(init, "allow")), "Exactly one constructor return required");
            // Only the DEBUG_VERIFY option is consulted by the actual generator.
            // Provide that inert environment without bootstrapping a game host.
            Field unsafeField = Unsafe.class.getDeclaredField("theUnsafe"); unsafeField.setAccessible(true);
            Unsafe unsafe = (Unsafe) unsafeField.get(null);
            MixinEnvironment environment = (MixinEnvironment) unsafe.allocateInstance(MixinEnvironment.class);
            Field options = MixinEnvironment.class.getDeclaredField("options"); options.setAccessible(true); options.set(environment, new boolean[MixinEnvironment.Option.values().length]);
            Field current = MixinEnvironment.class.getDeclaredField("currentEnvironment"); current.setAccessible(true); current.set(null, environment);
            ArgsClassGenerator generator = new ArgsClassGenerator();
            String name = generator.getClassName("(FF)V"); byte[] generated = generator.generate(name);
            Class<?> wrapper = new FixtureLoader().define(name, generated);
            Args actualArgs = (Args) wrapper.getMethod("of", float.class, float.class).invoke(null, .72F, 2.535F);
            actualArgs.set(0, .7F); actualArgs.set(1, 2.4F);
            require(Float.valueOf(.7F).equals(actualArgs.get(0)) && Float.valueOf(2.4F).equals(actualArgs.get(1)), "Actual0.7.11 generated (FF)V wrapper accepts both float replacements");
        }
        System.out.println("PASS ViaEntityDimensionsRuntimeCheck (" + assertions + " assertions; actual OneConfig0.7.11 and OptiFine M5; no sockets opened)");
    }
    private static void selectors(ClassNode owner, Mapping map, String target, String label) {
        IMixinContext context = (IMixinContext) java.lang.reflect.Proxy.newProxyInstance(ViaEntityDimensionsRuntimeCheck.class.getClassLoader(), new Class<?>[]{IMixinContext.class}, (proxy, method, args) -> {
            if (method.getName().equals("getOption")) return false;
            if (method.getName().equals("getReferenceMapper")) return ReferenceMapper.DEFAULT_MAPPER;
            if (method.getReturnType() == String.class) return owner.name;
            if (method.getReturnType() == int.class) return 1000;
            return null;
        });
        int invokes = 0, tails = 0;
        for (String name : new String[]{"<init>", "onLivingUpdate", "setSkeletonType"}) {
            MethodNode method = method(owner, name.equals("<init>") ? name : map.methods.get(name));
            InjectionPointData tail = new InjectionPointData(context, method, new AnnotationNode("Lorg/spongepowered/asm/mixin/injection/Inject;"), name.equals("<init>") ? "RETURN" : "TAIL", Collections.<String>emptyList(), "", "", -1, 0, "");
            Collection<AbstractInsnNode> selected = new ArrayList<AbstractInsnNode>();
            InjectionPoint point = name.equals("<init>") ? new BeforeReturn(tail) : new BeforeFinalReturn(tail);
            point.find(method.desc, method.instructions, selected);
            require(selected.size() == 1, label + " " + name + " actual return selector finds exactly one return"); tails += selected.size();
            if (name.equals("<init>")) {
                // Execute the actual guard that rejected TAIL during the reported game startup.
                try {
                    Field unsafeField = Unsafe.class.getDeclaredField("theUnsafe"); unsafeField.setAccessible(true);
                    Unsafe unsafe = (Unsafe) unsafeField.get(null);
                    CallbackInjector injector = (CallbackInjector) unsafe.allocateInstance(CallbackInjector.class);
                    Field classNode = Injector.class.getDeclaredField("classNode"); classNode.setAccessible(true); classNode.set(injector, owner);
                    Constructor<Target> constructor = Target.class.getDeclaredConstructor(ClassNode.class, MethodNode.class); constructor.setAccessible(true);
                    Target targetMethod = constructor.newInstance(owner, method);
                    Method sanity = CallbackInjector.class.getDeclaredMethod("sanityCheck", Target.class, List.class); sanity.setAccessible(true);
                    sanity.invoke(injector, targetMethod, Collections.singletonList(point));
                    require(true, label + " actual Mixin0.7.11 constructor sanityCheck accepts RETURN");
                } catch (Exception failure) { throw new AssertionError(label + " constructor guard rejected production selector", failure); }
            }
            if (!name.equals("<init>")) {
                InjectionPointData invoke = new InjectionPointData(context, method, new AnnotationNode("Lorg/spongepowered/asm/mixin/injection/ModifyArgs;"), "INVOKE", Collections.<String>emptyList(), target, "", -1, 0, "");
                selected.clear(); new BeforeInvoke(invoke).find(method.desc, method.instructions, selected);
                require(selected.size() == (name.equals("setSkeletonType") ? 2 : 1), label + " " + name + " actual setSize invocation selector"); invokes += selected.size();
            }
        }
        require(invokes == 3 && tails == 3, label + " exactly three size sites and three final returns");
        System.out.println(label + ": ModifyArgs=" + invokes + ", TAIL=" + tails);
    }
    private static ClassNode patched(URLClassLoader loader, final ZipFile vanilla, ZipFile optifine, String name) throws Exception {
        ZipEntry delta = optifine.getEntry("patch/" + name + ".class.xdelta"); if (delta == null) return read(vanilla, name + ".class");
        Class<?> patcher = loader.loadClass("optifine.Patcher"), provider = loader.loadClass("optifine.IResourceProvider");
        Object resources = java.lang.reflect.Proxy.newProxyInstance(loader, new Class<?>[]{provider}, (proxy, method, args) -> {
            String key = (String) args[0]; while (key.startsWith("/")) key = key.substring(1); ZipEntry entry = vanilla.getEntry(key); return entry == null ? null : vanilla.getInputStream(entry);
        });
        Map<?, ?> configuration = (Map<?, ?>) patcher.getMethod("getConfigurationMap", ZipFile.class).invoke(null, optifine);
        Object patterns = patcher.getMethod("getConfigurationPatterns", Map.class).invoke(null, configuration);
        byte[] result = (byte[]) patcher.getMethod("applyPatch", String.class, byte[].class, patterns.getClass(), Map.class, provider).invoke(null, name + ".class", bytes(optifine.getInputStream(delta)), patterns, configuration, resources);
        ClassNode node = new ClassNode(); new ClassReader(result).accept(node, 0); return node;
    }
    private static ClassNode read(ZipFile zip, String path) throws Exception { ClassNode node = new ClassNode(); new ClassReader(bytes(zip.getInputStream(zip.getEntry(path)))).accept(node, 0); return node; }
    private static ClassNode production(String path, String entry) throws Exception { if (Files.isDirectory(Paths.get(path))) { ClassNode node = new ClassNode(); new ClassReader(Files.readAllBytes(Paths.get(path, entry))).accept(node, 0); return node; } try (ZipFile zip = new ZipFile(path)) { return read(zip, entry); } }
    private static byte[] bytes(InputStream input) throws IOException { try (InputStream in = input; ByteArrayOutputStream out = new ByteArrayOutputStream()) { byte[] buffer = new byte[8192]; for (int n; (n = in.read(buffer)) >= 0;) out.write(buffer, 0, n); return out.toByteArray(); } }
    private static MethodNode method(ClassNode owner, String name) { String[] parts = name.split("\\|", 2); for (Object item : owner.methods) { MethodNode method = (MethodNode) item; if (method.name.equals(parts[0]) && (parts.length == 1 || parts[1].equals(method.desc))) return method; } throw new AssertionError("Missing " + owner.name + "." + name); }
    private static AnnotationNode annotation(MethodNode method, String desc) { for (Object item : method.visibleAnnotations) { AnnotationNode annotation = (AnnotationNode) item; if (annotation.desc.equals(desc)) return annotation; } throw new AssertionError("Missing " + desc); }
    private static Object value(AnnotationNode annotation, String key) { if (annotation.values != null) for (int n = 0; n < annotation.values.size(); n += 2) if (key.equals(annotation.values.get(n))) return annotation.values.get(n + 1); return null; }
    private static Map<String, Mapping> mappings(Path path) throws IOException { Map<String, Mapping> result = new HashMap<String, Mapping>(); Mapping current = null; for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) { String[] parts = line.split("\t"); if (parts.length >= 4 && parts[0].equals("c")) { current = new Mapping(parts[1]); result.put(parts[3], current); } else if (current != null && parts.length >= 6 && parts[1].equals("m") && !current.methods.containsKey(parts[5])) current.methods.put(parts[5], parts[3] + "|" + parts[2]); } return result; }
    private static void inheritMethod(Map<String, Mapping> mappings, Mapping owner, String name, String desc) { if (owner.methods.containsKey(name)) return; Set<String> candidates = new HashSet<String>(); for (Mapping mapping : mappings.values()) { String value = mapping.methods.get(name); if (value != null && value.endsWith("|" + desc)) candidates.add(value); } if (candidates.size() != 1) throw new AssertionError("Ambiguous inherited method " + name + ": " + candidates); owner.methods.put(name, candidates.iterator().next()); }
    private static final class Mapping { final String official; final Map<String, String> methods = new HashMap<String, String>(); Mapping(String name) { official = name; } }
    private static final class FixtureLoader extends ClassLoader { Class<?> define(String name, byte[] bytes) { return defineClass(name, bytes, 0, bytes.length); } }
    private static void require(boolean pass, String message) { assertions++; if (!pass) throw new AssertionError(message); }
}
