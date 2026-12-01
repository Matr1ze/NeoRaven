package xyz.daikirai.via.modern;

import xyz.daikirai.mixin.via.client.MixinLocaleOffhandVia;
import java.io.*;
import java.lang.reflect.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.Permission;
import java.util.*;
import java.util.zip.*;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.lib.*;
import org.spongepowered.asm.lib.tree.*;
import org.spongepowered.asm.mixin.injection.InjectionPoint;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.points.BeforeInvoke;
import org.spongepowered.asm.mixin.refmap.IMixinContext;

/**
 * Offline native Controls I18n and installed Mixin/OptiFine anchor regression.
 * Args: repo-root vanilla-client.jar optifine.jar named-development.jar mappings.tiny
 * Does not launch Minecraft, create a display, connect to a server, or write game options.
 */
public final class ViaOffhandTranslationCheck implements Opcodes {
    private static final String KEY = "key.boop.swapOffhand";
    private static final String[] SMITHING = {"boop.smithing.template", "boop.smithing.base", "boop.smithing.addition", "boop.smithing.result"};
    private static final String OWNER = "net/minecraft/client/resources/Locale";
    private static int assertions;

    private ViaOffhandTranslationCheck() { }

    public static void main(String[] args) throws Exception {
        if (args.length != 5) throw new IllegalArgumentException("Expected five fixture paths");
        System.setSecurityManager(new SecurityManager() {
            @Override public void checkPermission(Permission permission) { }
            @Override public void checkConnect(String host, int port) { throw new SecurityException("No sockets"); }
            @Override public void checkListen(int port) { throw new SecurityException("No listeners"); }
            @Override public void checkAccept(String host, int port) { throw new SecurityException("No accept"); }
            @Override public void checkWrite(String file) { throw new SecurityException("Read-only regression"); }
            @Override public void checkDelete(String file) { throw new SecurityException("Read-only regression"); }
        });
        File runtime = new File(BeforeInvoke.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        require("OneConfig-2.3.4.jar".equals(runtime.getName()), "Actual installed Mixin runtime is first on classpath");
        try (ZipFile jar = new ZipFile(runtime)) {
            require("0.7.11".equals(field(read(jar, "org/spongepowered/asm/launch/MixinBootstrap.class"), "VERSION").value), "Installed Mixin version is 0.7.11");
        }

        nativeI18n();
        missingResourceFallback();
        Path repo = Paths.get(args[0]);
        String config = new String(Files.readAllBytes(repo.resolve("src/main/resources/clickgui.mixins.json")), StandardCharsets.UTF_8);
        String enabled = "\"client.MixinLocaleOffhandVia\"";
        require(config.indexOf(enabled) >= 0 && config.indexOf(enabled) == config.lastIndexOf(enabled), "Exactly one configured native Locale mixin");
        ClassNode mixin = readResource("xyz/daikirai/mixin/via/client/MixinLocaleOffhandVia.class");
        MethodNode handler = method(mixin, "boop$loadOffhandKeyName", null);
        AnnotationNode inject = annotation(handler.visibleAnnotations, "Lorg/spongepowered/asm/mixin/injection/Inject;");
        require(((List<?>) value(inject, "method")).equals(Collections.singletonList("loadLocaleDataFiles")), "Hook targets the native reload lifecycle");
        require(Integer.valueOf(1).equals(value(inject, "require")) && Integer.valueOf(1).equals(value(inject, "allow")), "Exactly one reload hook is required");
        AnnotationNode at = (AnnotationNode) ((List<?>) value(inject, "at")).get(0);
        require("INVOKE".equals(value(at, "value")), "Fallback runs at native Unicode calculation");
        require(("L" + OWNER + ";checkUnicode()V").equals(value(at, "target")), "Exact native checkUnicode target is declared");
        require(handler.desc.equals("(Lnet/minecraft/client/resources/IResourceManager;Ljava/util/List;Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V"), "Callback signature matches native arguments");
        FieldNode shadow = null;
        for (Object item : mixin.fields) if (((FieldNode) item).desc.equals("Ljava/util/Map;")) {
            if (shadow != null) throw new AssertionError("Ambiguous translation shadow");
            shadow = (FieldNode) item;
        }
        if (shadow == null) throw new AssertionError("Missing translation shadow");
        require("Ljava/util/Map;".equals(shadow.desc) && (shadow.access & ACC_STATIC) == 0, "Shadow is native instance translation map");

        Mapping mapping = localeMapping(Paths.get(args[4]));
        try (ZipFile vanilla = new ZipFile(args[1]); ZipFile optifine = new ZipFile(args[2]); ZipFile development = new ZipFile(args[3]);
             URLClassLoader loader = new URLClassLoader(new URL[] {new File(args[2]).toURI().toURL()}, ViaOffhandTranslationCheck.class.getClassLoader())) {
            target("vanilla 1.8.9", read(vanilla, mapping.name + ".class"), mapping.loadName, mapping.loadDesc, mapping.unicodeName, mapping.properties);
            target("installed OptiFine M5", patched(loader, vanilla, optifine, mapping.name), mapping.loadName, mapping.loadDesc, mapping.unicodeName, mapping.properties);
            target("named Forge development", read(development, OWNER + ".class"), "loadLocaleDataFiles", "(Lnet/minecraft/client/resources/IResourceManager;Ljava/util/List;)V", "checkUnicode", "properties");
        }
        ClassNode helper = readResource("xyz/daikirai/via/modern/ViaOffhandTranslations.class");
        for (Object item : helper.methods) for (AbstractInsnNode instruction : ((MethodNode) item).instructions.toArray()) {
            if (instruction instanceof MethodInsnNode) {
                String owner = ((MethodInsnNode) instruction).owner;
                require(!owner.startsWith("net/minecraft/") && !owner.startsWith("net/minecraftforge/"), "Translation helper cannot mutate native bindings or settings");
            }
        }
        System.out.println("PASS ViaOffhandTranslationCheck (" + assertions + " assertions; no game launched, no sockets, no file writes)");
    }

    @SuppressWarnings("unchecked")
    private static void nativeI18n() throws Exception {
        final List<String> requests = new ArrayList<String>();
        IResourceManager resources = new IResourceManager() {
            @Override public Set<String> getResourceDomains() { return Collections.singleton("minecraft"); }
            @Override public IResource getResource(ResourceLocation location) throws IOException { throw new FileNotFoundException(location.toString()); }
            @Override public List<IResource> getAllResources(ResourceLocation location) {
                requests.add(location.toString()); return Collections.emptyList();
            }
        };
        net.minecraft.client.resources.Locale locale = new net.minecraft.client.resources.Locale();
        Field localeMap = net.minecraft.client.resources.Locale.class.getDeclaredField("properties");
        localeMap.setAccessible(true);
        Map<String, String> translations = (Map<String, String>) localeMap.get(locale);
        Method setLocale = I18n.class.getDeclaredMethod("setLocale", net.minecraft.client.resources.Locale.class);
        setLocale.setAccessible(true); setLocale.invoke(null, locale);
        MixinLocaleOffhandVia callback = new MixinLocaleOffhandVia() { };
        Field shadow = null;
        for (Field candidate : MixinLocaleOffhandVia.class.getDeclaredFields()) if (candidate.getType() == Map.class) {
            if (shadow != null) throw new AssertionError("Ambiguous translation shadow");
            shadow = candidate;
        }
        if (shadow == null) throw new AssertionError("Missing translation shadow");
        shadow.setAccessible(true); shadow.set(callback, translations);
        Method hook = MixinLocaleOffhandVia.class.getDeclaredMethod("boop$loadOffhandKeyName", IResourceManager.class, List.class, CallbackInfo.class);
        hook.setAccessible(true);

        String[] codes = {"en_US", "zh_CN", "zh_TW", "de_DE", "zh_CN", "en_US"};
        String[] texts = {"Swap Main Hand and Offhand", "交换主手和副手", "交換主手與副手", "Swap Main Hand and Offhand", "交换主手和副手", "Swap Main Hand and Offhand"};
        String[][] smithingTexts = {{"Template", "Gear", "Material", "Result"}, {"模板", "装备", "材料", "结果"},
                {"模板", "裝備", "材料", "結果"}, {"Template", "Gear", "Material", "Result"},
                {"模板", "装备", "材料", "结果"}, {"Template", "Gear", "Material", "Result"}};
        for (int i = 0; i < codes.length; i++) {
            List<String> languages = codes[i].equals("en_US") ? Collections.singletonList("en_US") : Arrays.asList("en_US", codes[i]);
            locale.loadLocaleDataFiles(resources, languages);
            require(KEY.equals(I18n.format(KEY)), "Negative control reproduces raw key without a registered boop pack: " + codes[i]);
            for (String key : SMITHING) require(key.equals(I18n.format(key)), "Negative control reproduces missing smithing label " + key);
            translations.put("key.forward", "Unrelated original control");
            hook.invoke(callback, resources, languages, new CallbackInfo("loadLocaleDataFiles", false));
            require(texts[i].equals(I18n.format(KEY)), "Actual native I18n resolves fresh selection after reload: " + codes[i]);
            for (int label = 0; label < SMITHING.length; label++)
                require(smithingTexts[i][label].equals(I18n.format(SMITHING[label])), "Actual native I18n resolves smithing label " + SMITHING[label] + " in " + codes[i]);
            require("Unrelated original control".equals(I18n.format("key.forward")) && translations.size() == 6, "Only the five missing native Boop labels are added: " + codes[i]);
        }
        for (String request : requests) require(!request.startsWith("boop:"), "Native resource manager never discovers unregistered boop classpath assets");
        translations.put(KEY, "User resource-pack label");
        hook.invoke(callback, resources, Arrays.asList("en_US", "zh_CN"), new CallbackInfo("loadLocaleDataFiles", false));
        require("User resource-pack label".equals(I18n.format(KEY)), "User resource-pack translation takes priority");
        for (int label = 0; label < SMITHING.length; label++) {
            String key = SMITHING[label];
            translations.remove(key);
            hook.invoke(callback, resources, Arrays.asList("en_US", "zh_CN"), new CallbackInfo("loadLocaleDataFiles", false));
            require(smithingTexts[1][label].equals(I18n.format(key)), "Existing offhand override never skips a missing smithing label " + key);
            translations.put(key, "Pack label " + label);
        }
        hook.invoke(callback, resources, Arrays.asList("en_US", "zh_TW"), new CallbackInfo("loadLocaleDataFiles", false));
        for (int label = 0; label < SMITHING.length; label++)
            require(("Pack label " + label).equals(I18n.format(SMITHING[label])), "Each smithing pack override independently takes priority " + SMITHING[label]);
        require("missing.unrelated.key".equals(I18n.format("missing.unrelated.key")), "Other missing keys retain native behavior");
        System.out.println("Native I18n checks: en_US, zh_CN, zh_TW, unknown-locale English fallback, repeated language switches and pack override passed.");
    }

    private static void missingResourceFallback() throws Exception {
        final byte[] helperBytes = bytes(ViaOffhandTranslationCheck.class.getClassLoader().getResourceAsStream("xyz/daikirai/via/modern/ViaOffhandTranslations.class"));
        ClassLoader loader = new ClassLoader(null) {
            @Override protected Class<?> findClass(String name) throws ClassNotFoundException {
                if (!name.equals("xyz.daikirai.via.modern.ViaOffhandTranslations")) throw new ClassNotFoundException(name);
                return defineClass(name, helperBytes, 0, helperBytes.length);
            }
        };
        Class<?> helper = Class.forName("xyz.daikirai.via.modern.ViaOffhandTranslations", true, loader);
        require(loader.getResource("assets/boop/lang/en_US.lang") == null, "Missing-resource fixture has no packaged language assets");
        Map<String, String> translations = new HashMap<String, String>();
        helper.getMethod("loadFallback", Map.class, List.class).invoke(null, translations, Arrays.asList("en_US", "zh_CN"));
        require("Swap Main Hand and Offhand".equals(translations.get(KEY)), "Broken/missing assets retain a readable English label");
        String[] smithing = {"Template", "Gear", "Material", "Result"};
        for (int i = 0; i < SMITHING.length; i++) require(smithing[i].equals(translations.get(SMITHING[i])), "Broken/missing assets retain readable English smithing label " + SMITHING[i]);
        require(translations.size() == 5, "Assetless fallback adds exactly five scoped labels");
    }

    private static void target(String label, ClassNode owner, String loadName, String descriptor, String unicodeName, String properties) {
        MethodNode load = method(owner, loadName, descriptor);
        require("Ljava/util/Map;".equals(field(owner, properties).desc), label + " shadow target matches Map");
        method(owner, unicodeName, "()V");
        AnnotationNode at = new AnnotationNode("Lorg/spongepowered/asm/mixin/injection/At;");
        at.visit("value", "INVOKE"); at.visit("target", "L" + owner.name + ";" + unicodeName + "()V");
        IMixinContext context = (IMixinContext) java.lang.reflect.Proxy.newProxyInstance(
                ViaOffhandTranslationCheck.class.getClassLoader(), new Class<?>[] {IMixinContext.class}, new InvocationHandler() {
            @Override public Object invoke(Object proxy, Method method, Object[] args) {
                if (method.getName().equals("getOption")) return Boolean.FALSE;
                if (method.getName().equals("getClassRef") || method.getName().equals("getClassName")) return "xyz/daikirai/mixin/via/client/MixinLocaleOffhandVia";
                if (method.getName().equals("getReferenceMapper") || method.getName().equals("getMixin")) return null;
                throw new UnsupportedOperationException(method.getName());
            }
        });
        InjectionPoint point = InjectionPoint.parse(context, load, new AnnotationNode("Lorg/spongepowered/asm/mixin/injection/Inject;"), at);
        require(point instanceof BeforeInvoke, label + " uses installed Mixin0.7.11 INVOKE parser");
        Collection<AbstractInsnNode> selected = new ArrayList<AbstractInsnNode>();
        point.find(load.desc, load.instructions, selected);
        require(selected.size() == 1, label + " selects exactly one checkUnicode call");
        AbstractInsnNode selectedNode = selected.iterator().next();
        int domainsAt = -1, checkAt = load.instructions.indexOf(selectedNode);
        for (AbstractInsnNode instruction : load.instructions.toArray()) if (instruction instanceof MethodInsnNode) {
            MethodInsnNode call = (MethodInsnNode) instruction;
            if (call.desc.equals("()Ljava/util/Set;")) domainsAt = load.instructions.indexOf(instruction);
        }
        require(domainsAt >= 0 && domainsAt < checkAt, label + " fallback runs after normal resource-domain loading");
        System.out.println(label + ": actual runtime INVOKE matches=1; fallback precedes checkUnicode and follows native pack loading.");
    }

    @SuppressWarnings("unchecked")
    private static ClassNode patched(URLClassLoader loader, final ZipFile vanilla, ZipFile optifine, String name) throws Exception {
        ZipEntry delta = optifine.getEntry("patch/" + name + ".class.xdelta");
        if (delta == null) return read(vanilla, name + ".class");
        Class<?> patcher = loader.loadClass("optifine.Patcher"), provider = loader.loadClass("optifine.IResourceProvider");
        Object resource = java.lang.reflect.Proxy.newProxyInstance(loader, new Class<?>[] {provider}, new InvocationHandler() {
            @Override public Object invoke(Object proxy, Method method, Object[] args) throws Exception {
                if (!method.getName().equals("getResourceStream")) throw new UnsupportedOperationException(method.getName());
                String key = (String) args[0]; while (key.startsWith("/")) key = key.substring(1);
                ZipEntry entry = vanilla.getEntry(key); return entry == null ? null : vanilla.getInputStream(entry);
            }
        });
        Map<String, String> config = (Map<String, String>) patcher.getMethod("getConfigurationMap", ZipFile.class).invoke(null, optifine);
        Object patterns = patcher.getMethod("getConfigurationPatterns", Map.class).invoke(null, config);
        byte[] patched = (byte[]) patcher.getMethod("applyPatch", String.class, byte[].class, patterns.getClass(), Map.class, provider).invoke(null, name + ".class", bytes(optifine.getInputStream(delta)), patterns, config, resource);
        ClassNode result = new ClassNode(); new ClassReader(patched).accept(result, 0);
        System.out.println("Applied installed OptiFine xdelta offline: " + name + ".class"); return result;
    }

    private static Mapping localeMapping(Path path) throws IOException {
        Mapping result = new Mapping(); boolean current = false;
        for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
            String[] p = line.split("\t");
            if (p.length >= 4 && p[0].equals("c")) { current = p[3].equals(OWNER); if (current) result.name = p[1]; }
            else if (current && p.length >= 6 && p[1].equals("m")) {
                if (p[5].equals("loadLocaleDataFiles")) {result.loadName = p[3]; result.loadDesc = p[2];}
                if (p[5].equals("checkUnicode")) result.unicodeName = p[3];
            } else if (current && p.length >= 6 && p[1].equals("f") && p[5].equals("properties")) result.properties = p[3];
        }
        require(result.name != null && result.loadName != null && result.unicodeName != null && result.properties != null, "Native Locale members are mapped explicitly");
        return result;
    }

    private static final class Mapping { String name, loadName, loadDesc, unicodeName, properties; }
    private static ClassNode read(ZipFile zip, String entry) throws IOException { ZipEntry e = zip.getEntry(entry); if (e == null) throw new AssertionError("Missing fixture " + entry); ClassNode node = new ClassNode(); new ClassReader(bytes(zip.getInputStream(e))).accept(node, 0); return node; }
    private static ClassNode readResource(String path) throws IOException { ClassNode node = new ClassNode(); new ClassReader(bytes(ViaOffhandTranslationCheck.class.getClassLoader().getResourceAsStream(path))).accept(node, 0); return node; }
    private static byte[] bytes(InputStream source) throws IOException { try (InputStream input = source; ByteArrayOutputStream output = new ByteArrayOutputStream()) { byte[] data = new byte[8192]; for (int n; (n = input.read(data)) != -1;) output.write(data, 0, n); return output.toByteArray(); } }
    private static MethodNode method(ClassNode owner, String name, String desc) { for (Object item : owner.methods) { MethodNode method = (MethodNode) item; if (method.name.equals(name) && (desc == null || method.desc.equals(desc))) return method; } throw new AssertionError("Missing method " + owner.name + "." + name + desc); }
    private static FieldNode field(ClassNode owner, String name) { for (Object item : owner.fields) { FieldNode field = (FieldNode) item; if (field.name.equals(name)) return field; } throw new AssertionError("Missing field " + owner.name + "." + name); }
    private static AnnotationNode annotation(List<?> annotations, String desc) { if (annotations != null) for (Object item : annotations) if (((AnnotationNode) item).desc.equals(desc)) return (AnnotationNode) item; throw new AssertionError("Missing annotation " + desc); }
    private static Object value(AnnotationNode node, String key) { if (node.values != null) for (int i = 0; i < node.values.size(); i += 2) if (key.equals(node.values.get(i))) return node.values.get(i + 1); return null; }
    private static void require(boolean passed, String message) { assertions++; if (!passed) throw new AssertionError(message); }
}
