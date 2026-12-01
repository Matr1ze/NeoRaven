package xyz.daikirai.via.modern;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.spongepowered.asm.lib.ClassReader;
import org.spongepowered.asm.lib.tree.AbstractInsnNode;
import org.spongepowered.asm.lib.tree.AnnotationNode;
import org.spongepowered.asm.lib.tree.ClassNode;
import org.spongepowered.asm.lib.tree.MethodInsnNode;
import org.spongepowered.asm.lib.tree.MethodNode;
import org.spongepowered.asm.mixin.injection.points.BeforeInvoke;
import org.spongepowered.asm.mixin.injection.struct.InjectionPointData;
import org.spongepowered.asm.mixin.refmap.IMixinContext;
import org.spongepowered.asm.mixin.refmap.ReferenceMapper;

/** Actual installed OneConfig Mixin invocation selector over Forge and patched OptiFine M5. */
public final class ViaArmorTrimRuntimeCompatibilityCheck {
    private static int assertions;
    private static final String LAYER="net/minecraft/client/renderer/entity/layers/LayerArmorBase";
    private static final String MODEL="net/minecraft/client/model/ModelBase";
    private static final String RENDER_DESC="(Lnet/minecraft/entity/Entity;FFFFFF)V";

    public static void main(String[] args)throws Exception{
        if(args.length!=4)throw new IllegalArgumentException("vanilla optifine mappings named-forge");
        File runtime=new File(BeforeInvoke.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        require(runtime.getName().equals("OneConfig-2.3.4.jar"),"Actual installed Mixin runtime");
        Map<String,String> names=new HashMap<String,String>();
        for(String line:Files.readAllLines(Paths.get(args[2]),StandardCharsets.UTF_8)){
            String[] columns=line.split("\t");if(columns.length>=4&&columns[0].equals("c"))names.put(columns[1],columns[3]);
        }
        String official=null;
        for(Map.Entry<String,String>entry:names.entrySet())if(entry.getValue().equals(LAYER))official=entry.getKey();
        require(official!=null,"Native armor layer mapping found");
        try(ZipFile vanilla=new ZipFile(args[0]);ZipFile optifine=new ZipFile(args[1]);ZipFile forge=new ZipFile(args[3]);
            URLClassLoader loader=new URLClassLoader(new URL[]{new File(args[1]).toURI().toURL()},ViaArmorTrimRuntimeCompatibilityCheck.class.getClassLoader())){
            check(read(forge,LAYER+".class"),names,"Forge");
            check(patched(loader,vanilla,optifine,official),names,"Actual OptiFine M5");
        }
        System.out.println("PASS ViaArmorTrimRuntimeCompatibilityCheck ("+assertions+" assertions; actual OneConfig 0.7.11 / OptiFine M5; offline)");
    }
    private static void check(final ClassNode node,Map<String,String>names,String label){
        MethodNode method=null;
        String descriptor="(Lnet/minecraft/entity/EntityLivingBase;FFFFFFFI)V";
        for(Object object:node.methods){MethodNode candidate=(MethodNode)object;if(remap(candidate.desc,names).equals(descriptor)){method=candidate;break;}}
        require(method!=null,label+" renderLayer exists");
        // Match the obfuscated target exactly as the remapped injection will at runtime.
        MethodInsnNode target=null;int count=0, glints=0;
        for(AbstractInsnNode instruction:method.instructions.toArray())if(instruction instanceof MethodInsnNode){
            MethodInsnNode call=(MethodInsnNode)instruction;
            if(remap("L"+call.owner+";",names).equals("L"+MODEL+";")&&remap(call.desc,names).equals(RENDER_DESC)){
                if (count == 1) target=call;
                count++;
            }
            if(remap(call.desc,names).equals("(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/client/model/ModelBase;FFFFFFF)V")){glints++;require(count==2*glints,label+" final model draw precedes each branch's glint");}
        }
        int expected = label.equals("Forge") ? 2 : 4;
        require(count==expected&&target!=null&&glints==expected/2,label+" native model/glint layout matches Forge branch (and OptiFine's unused non-Forge fallback)");
        IMixinContext context=(IMixinContext)java.lang.reflect.Proxy.newProxyInstance(ViaArmorTrimRuntimeCompatibilityCheck.class.getClassLoader(),new Class<?>[]{IMixinContext.class},(proxy,m,args)->{
            if(m.getName().equals("getOption"))return false;
            if(m.getName().equals("getReferenceMapper"))return ReferenceMapper.DEFAULT_MAPPER;
            if(m.getReturnType()==String.class)return node.name;if(m.getReturnType()==int.class)return 1000;return null;
        });
        String member="L"+target.owner+";"+target.name+target.desc;
        InjectionPointData data=new InjectionPointData(context,method,new AnnotationNode("Lorg/spongepowered/asm/mixin/injection/Redirect;"),"INVOKE",Collections.<String>emptyList(),member,"",1,0,"");
        Collection<AbstractInsnNode>selected=new ArrayList<AbstractInsnNode>();
        new BeforeInvoke(data).find(method.desc,method.instructions,selected);
        require(selected.size()==1&&selected.iterator().next()==target,label+" actual Mixin selector resolves final model render exactly once");
        System.out.println(label+": native model render calls="+count+", selected="+selected.size());
    }
    private static String remap(String descriptor,Map<String,String>names){for(Map.Entry<String,String>entry:names.entrySet())descriptor=descriptor.replace("L"+entry.getKey()+";","L"+entry.getValue()+";");return descriptor;}
    private static ClassNode patched(URLClassLoader loader,final ZipFile vanilla,ZipFile optifine,String name)throws Exception{
        ZipEntry delta=optifine.getEntry("patch/"+name+".class.xdelta");if(delta==null)return read(optifine,name+".class");
        Class<?>patcher=loader.loadClass("optifine.Patcher"),provider=loader.loadClass("optifine.IResourceProvider");
        Object resources=java.lang.reflect.Proxy.newProxyInstance(loader,new Class<?>[]{provider},(proxy,method,args)->{
            String path=(String)args[0];while(path.startsWith("/"))path=path.substring(1);ZipEntry entry=vanilla.getEntry(path);return entry==null?null:vanilla.getInputStream(entry);
        });
        Map<?,?>config=(Map<?,?>)patcher.getMethod("getConfigurationMap",ZipFile.class).invoke(null,optifine);
        Object patterns=patcher.getMethod("getConfigurationPatterns",Map.class).invoke(null,config);
        byte[]result=(byte[])patcher.getMethod("applyPatch",String.class,byte[].class,patterns.getClass(),Map.class,provider).invoke(null,name+".class",bytes(optifine.getInputStream(delta)),patterns,config,resources);
        ClassNode node=new ClassNode();new ClassReader(result).accept(node,0);return node;
    }
    private static ClassNode read(ZipFile file,String path)throws Exception{ZipEntry entry=file.getEntry(path);if(entry==null)throw new AssertionError("Missing "+path);ClassNode node=new ClassNode();new ClassReader(bytes(file.getInputStream(entry))).accept(node,0);return node;}
    private static byte[]bytes(InputStream stream)throws Exception{try(InputStream input=stream;ByteArrayOutputStream output=new ByteArrayOutputStream()){byte[]buffer=new byte[8192];for(int n;(n=input.read(buffer))>=0;)output.write(buffer,0,n);return output.toByteArray();}}
    private static void require(boolean condition,String text){assertions++;if(!condition)throw new AssertionError(text);}
}
