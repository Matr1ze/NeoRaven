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
import org.spongepowered.asm.lib.Type;
import org.spongepowered.asm.lib.tree.*;
import org.spongepowered.asm.mixin.injection.InjectionPoint;
import org.spongepowered.asm.mixin.injection.points.BeforeReturn;
import org.spongepowered.asm.mixin.injection.struct.InjectionPointData;

/** Actual installed Mixin 0.7.11/OptiFine bytecode checks. Same six args as offhand runtime check. */
public final class ViaNetheriteSwordRuntimeCompatibilityCheck implements Opcodes {
    private static int assertions;
    private static final String MESHER="net/minecraft/client/renderer/ItemModelMesher";
    private ViaNetheriteSwordRuntimeCompatibilityCheck() { }

    public static void main(String[] args)throws Exception {
        if(args.length!=6)throw new IllegalArgumentException("Expected evidence-dir, vanilla.jar, OptiFine.jar, named-Forge.jar, built.jar-or-classes, mappings.tiny");
        System.setSecurityManager(new SecurityManager(){
            public void checkPermission(Permission p) { }
            public void checkConnect(String h,int p){throw new SecurityException("No sockets");}
            public void checkListen(int p){throw new SecurityException("No listeners");}
            public void checkAccept(String h,int p){throw new SecurityException("No accept");}
        });
        File runtime=new File(InjectionPoint.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        require(runtime.getName().equals("OneConfig-2.3.4.jar"),"Selector comes from installed startup runtime");
        require(InjectionPoint.class.getProtectionDomain().getCodeSource().getLocation().equals(ClassReader.class.getProtectionDomain().getCodeSource().getLocation()),"Selector and shaded ASM share installed runtime");
        try(ZipFile zip=new ZipFile(runtime)) {
            ClassNode bootstrap=read(zip,"org/spongepowered/asm/launch/MixinBootstrap.class");
            boolean version=false;for(Object f:bootstrap.fields)if(((FieldNode)f).name.equals("VERSION"))version="0.7.11".equals(((FieldNode)f).value);
            require(version,"Actual Mixin runtime VERSION=0.7.11");
        }
        Map<String,String> classes=new HashMap<String,String>();String obfMethod=null,obfDesc=null;String current=null;
        for(String line:Files.readAllLines(Paths.get(args[5]),StandardCharsets.UTF_8)) {
            String[] p=line.split("\t");
            if(p.length>=4&&p[0].equals("c")){current=p[3];classes.put(current,p[1]);}
            else if(p.length>=6&&p[1].equals("m")&&MESHER.equals(current)&&p[5].equals("getItemModel")&&Type.getArgumentTypes(p[2]).length==1){obfMethod=p[3];obfDesc=p[2];}
        }
        require(obfMethod!=null,"Exact one-argument ItemStack mesher overload is mapped");
        try(ZipFile vanilla=new ZipFile(args[1]);ZipFile of=new ZipFile(args[2]);ZipFile dev=new ZipFile(args[3]);URLClassLoader patcher=new URLClassLoader(new URL[]{new File(args[2]).toURI().toURL()},ViaNetheriteSwordRuntimeCompatibilityCheck.class.getClassLoader())) {
            ClassNode original=read(vanilla,classes.get(MESHER)+".class");
            ClassNode patched=patched(patcher,vanilla,of,classes.get(MESHER));
            ClassNode named=read(dev,MESHER+".class");
            checkReturns("native",method(original,obfMethod,obfDesc));
            checkReturns("OptiFine M5",method(patched,obfMethod,obfDesc));
            checkReturns("Forge development",method(named,"getItemModel","(Lnet/minecraft/item/ItemStack;)Lnet/minecraft/client/resources/model/IBakedModel;"));
            ClassNode forge=read(dev,"net/minecraftforge/client/ItemModelMesherForge.class");
            for(Object m:forge.methods){MethodNode value=(MethodNode)m;require(!(value.name.equals("getItemModel")&&Type.getArgumentTypes(value.desc).length==1),"Forge inherits shared overload");}
            for(String renderer:new String[]{"net/minecraft/client/renderer/entity/RenderItem","net/minecraft/client/renderer/entity/RenderEntityItem"}) {
                ClassNode render=patched(patcher,vanilla,of,classes.get(renderer));int calls=0;
                for(Object m:render.methods)for(AbstractInsnNode i:((MethodNode)m).instructions.toArray())if(i instanceof MethodInsnNode){MethodInsnNode call=(MethodInsnNode)i;if(call.owner.equals(classes.get(MESHER))&&call.name.equals(obfMethod)&&call.desc.equals(obfDesc))calls++;}
                require(calls>=1,"Installed OptiFine "+renderer+" reaches shared mesher overload");
            }
        }
        ClassNode mixin=readProduction(args[4],"xyz/daikirai/mixin/via/client/MixinItemModelMesherVia.class");
        boolean found=false;
        for(Object m:mixin.methods){MethodNode value=(MethodNode)m;if(!value.name.equals("boop$modernSwordModel"))continue;found=true;
            AnnotationNode inject=annotation(value,"Lorg/spongepowered/asm/mixin/injection/Inject;");
            require(Boolean.TRUE.equals(value(inject,"cancellable")),"Built hook is cancellable");
            require(Integer.valueOf(1).equals(value(inject,"require")),"Built hook requires a real target");
            List<?> methods=(List<?>)value(inject,"method");require(methods.size()==1,"Built hook selects one exact overload");
            Object at=value(inject,"at");AnnotationNode point=(AnnotationNode)((List<?>)at).get(0);
            require("RETURN".equals(value(point,"value")),"Built hook uses all actual object return sites");
        }
        require(found,"Final artifact contains compiled shared hook");
        System.out.println("PASS ViaNetheriteSwordRuntimeCompatibilityCheck ("+assertions+" assertions; no sockets opened)");
    }

    private static void checkReturns(String label,MethodNode method){
        InjectionPointData data=new InjectionPointData(null,method,new AnnotationNode("Lorg/spongepowered/asm/mixin/injection/Inject;"),"RETURN",Collections.<String>emptyList(),"","",-1,0,"");
        List<AbstractInsnNode> selected=new ArrayList<AbstractInsnNode>();new BeforeReturn(data).find(method.desc,method.instructions,selected);
        require(!selected.isEmpty(),label+" Mixin0.7.11 RETURN selector finds real sites");
        int actual=0;for(AbstractInsnNode i:method.instructions.toArray())if(i.getOpcode()==ARETURN)actual++;
        require(actual==selected.size(),label+" selector covers every return of the exact object overload");
        System.out.println(label+" ItemModelMesher: "+actual+" ARETURN selected");
    }
    @SuppressWarnings("unchecked") private static ClassNode patched(URLClassLoader loader,final ZipFile vanilla,ZipFile optifine,String name)throws Exception {
        ZipEntry delta=optifine.getEntry("patch/"+name+".class.xdelta");if(delta==null)return read(vanilla,name+".class");
        Class<?> patcher=loader.loadClass("optifine.Patcher"),provider=loader.loadClass("optifine.IResourceProvider");
        Object resource=java.lang.reflect.Proxy.newProxyInstance(loader,new Class<?>[]{provider},(p,m,args)->{String key=(String)args[0];while(key.startsWith("/"))key=key.substring(1);ZipEntry e=vanilla.getEntry(key);return e==null?null:vanilla.getInputStream(e);});
        Map<String,String> config=(Map<String,String>)patcher.getMethod("getConfigurationMap",ZipFile.class).invoke(null,optifine);
        Object patterns=patcher.getMethod("getConfigurationPatterns",Map.class).invoke(null,config);
        byte[] bytes=(byte[])patcher.getMethod("applyPatch",String.class,byte[].class,patterns.getClass(),Map.class,provider).invoke(null,name+".class",bytes(optifine.getInputStream(delta)),patterns,config,resource);
        ClassNode node=new ClassNode();new ClassReader(bytes).accept(node,0);return node;
    }
    private static ClassNode readProduction(String path,String entry)throws Exception{File f=new File(path);if(f.isDirectory()){ClassNode n=new ClassNode();new ClassReader(Files.readAllBytes(f.toPath().resolve(entry))).accept(n,0);return n;}try(ZipFile zip=new ZipFile(f)){return read(zip,entry);}}
    private static ClassNode read(ZipFile zip,String name)throws Exception{ZipEntry entry=zip.getEntry(name);if(entry==null)throw new AssertionError(name);ClassNode n=new ClassNode();new ClassReader(bytes(zip.getInputStream(entry))).accept(n,0);return n;}
    private static byte[] bytes(InputStream input)throws IOException{try(InputStream in=input;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];for(int n;(n=in.read(b))!=-1;)out.write(b,0,n);return out.toByteArray();}}
    private static MethodNode method(ClassNode n,String name,String desc){for(Object m:n.methods){MethodNode v=(MethodNode)m;if(v.name.equals(name)&&v.desc.equals(desc))return v;}throw new AssertionError(n.name+"."+name+desc);}
    private static AnnotationNode annotation(MethodNode m,String desc){for(Object a:m.visibleAnnotations){AnnotationNode n=(AnnotationNode)a;if(n.desc.equals(desc))return n;}throw new AssertionError(desc);}
    private static Object value(AnnotationNode n,String key){if(n.values!=null)for(int i=0;i<n.values.size();i+=2)if(key.equals(n.values.get(i)))return n.values.get(i+1);return null;}
    private static void require(boolean ok,String message){assertions++;if(!ok)throw new AssertionError(message);}
}
