package xyz.daikirai.via.modern;

import java.io.*;
import java.lang.reflect.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import org.spongepowered.asm.lib.*;
import org.spongepowered.asm.lib.tree.*;
import org.spongepowered.asm.mixin.injection.points.BeforeReturn;
import org.spongepowered.asm.mixin.injection.struct.InjectionPointData;
import org.spongepowered.asm.mixin.refmap.*;

/** Actual OneConfig 0.7.11 return selectors against Forge and OptiFine M5 class bytes. */
public final class ViaArmorRuntimeCompatibilityCheck {
    private static int assertions;
    private static final String LAYER = "net/minecraft/client/renderer/entity/layers/LayerArmorBase";
    private static final String DESC = "(Lnet/minecraft/entity/Entity;Lnet/minecraft/item/ItemStack;ILjava/lang/String;)Lnet/minecraft/util/ResourceLocation;";
    public static void main(String[] args) throws Exception {
        if (args.length != 5) throw new IllegalArgumentException("vanilla optifine production mappings named-forge");
        File runtime = new File(BeforeReturn.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        require(runtime.getName().equals("OneConfig-2.3.4.jar"), "Actual installed Mixin runtime");
        Map<String,String> names = new HashMap<String,String>();
        for (String line : Files.readAllLines(Paths.get(args[3]), StandardCharsets.UTF_8)) {
            String[] p = line.split("\t");
            if (p.length >= 4 && p[0].equals("c")) names.put(p[1], p[3]);
        }
        String official = null;
        for (Map.Entry<String,String> e : names.entrySet()) if (e.getValue().equals(LAYER)) official = e.getKey();
        require(official != null, "Actual LayerArmorBase mapping exists");
        try (ZipFile vanilla = new ZipFile(args[0]); ZipFile optifine = new ZipFile(args[1]);
             ZipFile production = new ZipFile(args[2]); ZipFile development = new ZipFile(args[4]);
             URLClassLoader loader = new URLClassLoader(new URL[]{new File(args[1]).toURI().toURL()}, ViaArmorRuntimeCompatibilityCheck.class.getClassLoader())) {
            ClassNode patched = patched(loader, vanilla, optifine, official);
            ClassNode forge = read(development, LAYER + ".class");
            MethodNode ofMethod = armor(patched, names);
            MethodNode forgeMethod = armor(forge, names);
            require(directHook(forgeMethod) == 1, "Negative control: original direct Forge invocation exists in development");
            require(directHook(ofMethod) == 0, "Reproduces crash: original direct Forge invocation absent in actual OptiFine M5");
            selector(forge, forgeMethod, "Forge development");
            selector(patched, ofMethod, "Actual OptiFine M5");
            ClassNode mixin = read(production, "xyz/daikirai/mixin/via/client/MixinLayerArmorBaseVia.class");
            MethodNode handler = null;
            for (Object m : mixin.methods) if (((MethodNode)m).name.equals("boop$modernArmorTexture")) handler = (MethodNode)m;
            require(handler != null, "Final remapped JAR contains handler");
            AnnotationNode inject = annotation(handler, "Lorg/spongepowered/asm/mixin/injection/Inject;");
            require(Boolean.FALSE.equals(value(inject,"remap")) && Boolean.TRUE.equals(value(inject,"cancellable")), "Unmapped Forge overload and cancellable return");
            require(Integer.valueOf(1).equals(value(inject,"require")), "Required injection remains enabled");
            require(((List<?>)value(inject,"method")).equals(Collections.singletonList("getArmorResource" + DESC)), "Final method selector has exact Forge descriptor");
            AnnotationNode at = (AnnotationNode)((List<?>)value(inject,"at")).get(0);
            require("RETURN".equals(value(at,"value")), "Final JAR uses return selector");
            require(handler.desc.equals("(Lnet/minecraft/entity/Entity;Lnet/minecraft/item/ItemStack;ILjava/lang/String;Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable;)V"), "Final callback descriptor matches runtime target arguments");
        }
        System.out.println("PASS ViaArmorRuntimeCompatibilityCheck (" + assertions + " assertions; actual OneConfig 0.7.11 / OptiFine M5; offline)");
    }
    private static void selector(final ClassNode owner, MethodNode method, String label) {
        IMixinContext context = (IMixinContext)java.lang.reflect.Proxy.newProxyInstance(ViaArmorRuntimeCompatibilityCheck.class.getClassLoader(), new Class<?>[]{IMixinContext.class}, (proxy, m, args) -> {
            if (m.getName().equals("getOption")) return false;
            if (m.getName().equals("getReferenceMapper")) return ReferenceMapper.DEFAULT_MAPPER;
            if (m.getReturnType() == String.class) return owner.name;
            if (m.getReturnType() == int.class) return 1000;
            return null;
        });
        InjectionPointData data = new InjectionPointData(context, method, new AnnotationNode("Lorg/spongepowered/asm/mixin/injection/Inject;"), "RETURN", Collections.<String>emptyList(), "", "", -1, 0, "");
        Collection<AbstractInsnNode> selected = new ArrayList<AbstractInsnNode>();
        new BeforeReturn(data).find(method.desc, method.instructions, selected);
        require(selected.size() >= 1, label + " required return injection succeeds");
        for (AbstractInsnNode n : selected) require(n.getOpcode() == Opcodes.ARETURN, label + " resource return opcode");
        System.out.println(label + ": matching returns=" + selected.size() + ", direct Forge calls=" + directHook(method));
    }
    private static MethodNode armor(ClassNode node, Map<String,String> names) {
        for (Object m : node.methods) {
            MethodNode method = (MethodNode)m;
            String descriptor = method.desc;
            for (Map.Entry<String,String> e : names.entrySet()) descriptor = descriptor.replace("L"+e.getKey()+";", "L"+e.getValue()+";");
            if (method.name.equals("getArmorResource") && descriptor.equals(DESC)) return method;
        }
        throw new AssertionError("Missing Forge armor overload in " + node.name);
    }
    private static int directHook(MethodNode method) {
        int count=0;
        for (AbstractInsnNode insn : method.instructions.toArray()) if (insn instanceof MethodInsnNode) {
            MethodInsnNode call=(MethodInsnNode)insn;
            if (call.owner.equals("net/minecraftforge/client/ForgeHooksClient") && call.name.equals("getArmorTexture")) count++;
        }
        return count;
    }
    private static ClassNode patched(URLClassLoader loader, final ZipFile vanilla, ZipFile optifine, String name) throws Exception {
        ZipEntry delta = optifine.getEntry("patch/" + name + ".class.xdelta");
        if (delta == null) return read(optifine, name + ".class");
        Class<?> patcher = loader.loadClass("optifine.Patcher"), provider = loader.loadClass("optifine.IResourceProvider");
        Object resources = java.lang.reflect.Proxy.newProxyInstance(loader, new Class<?>[]{provider}, (proxy, method, args) -> {
            String key=(String)args[0]; while(key.startsWith("/"))key=key.substring(1);
            ZipEntry entry=vanilla.getEntry(key);return entry==null?null:vanilla.getInputStream(entry);
        });
        Map<?,?> config=(Map<?,?>)patcher.getMethod("getConfigurationMap",ZipFile.class).invoke(null,optifine);
        Object patterns=patcher.getMethod("getConfigurationPatterns",Map.class).invoke(null,config);
        byte[] bytes=(byte[])patcher.getMethod("applyPatch",String.class,byte[].class,patterns.getClass(),Map.class,provider).invoke(null,name+".class",bytes(optifine.getInputStream(delta)),patterns,config,resources);
        ClassNode node=new ClassNode();new ClassReader(bytes).accept(node,0);return node;
    }
    private static ClassNode read(ZipFile zip,String path)throws Exception{ZipEntry e=zip.getEntry(path);if(e==null)throw new AssertionError("Missing "+path);ClassNode node=new ClassNode();new ClassReader(bytes(zip.getInputStream(e))).accept(node,0);return node;}
    private static byte[] bytes(InputStream stream)throws IOException{try(InputStream in=stream;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];for(int n;(n=in.read(b))>=0;)out.write(b,0,n);return out.toByteArray();}}
    private static AnnotationNode annotation(MethodNode m,String desc){for(Object o:m.visibleAnnotations)if(((AnnotationNode)o).desc.equals(desc))return(AnnotationNode)o;throw new AssertionError(desc);}
    private static Object value(AnnotationNode a,String key){if(a.values!=null)for(int i=0;i<a.values.size();i+=2)if(key.equals(a.values.get(i)))return a.values.get(i+1);return null;}
    private static void require(boolean ok,String message){assertions++;if(!ok)throw new AssertionError(message);}
}
