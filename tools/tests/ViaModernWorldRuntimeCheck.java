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
import org.spongepowered.asm.mixin.refmap.*;
import org.spongepowered.asm.mixin.injection.struct.Target;

/** Checks production injection annotations with installed OneConfig selectors and OptiFine-patched targets. */
public final class ViaModernWorldRuntimeCheck implements Opcodes {
    private static int assertions;
    private static final String ROOT="xyz/daikirai/mixin/via/";
    private static final Map<String,Mapping> mappings=new HashMap<String,Mapping>();
    public static void main(String[] args)throws Exception{
        if(args.length!=5)throw new IllegalArgumentException("vanilla.jar optifine.jar production-classes-or-jar mappings.tiny named-forge.jar");
        System.setSecurityManager(new SecurityManager(){public void checkPermission(Permission p){}public void checkConnect(String h,int p){throw new SecurityException("No sockets");}public void checkListen(int p){throw new SecurityException("No listeners");}});
        File runtime=new File(InjectionPoint.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        require(runtime.getName().equals("OneConfig-2.3.4.jar"),"Installed startup runtime required");
        try(ZipFile zip=new ZipFile(runtime)){ClassNode bootstrap=read(zip,"org/spongepowered/asm/launch/MixinBootstrap.class");boolean version=false;for(Object f:bootstrap.fields){FieldNode field=(FieldNode)f;if(field.name.equals("VERSION"))version="0.7.11".equals(field.value);}require(version,"Installed Mixin is 0.7.11");}
        readMappings(Paths.get(args[3]));
        try(ZipFile vanilla=new ZipFile(args[0]);ZipFile optifine=new ZipFile(args[1]);ZipFile development=new ZipFile(args[4]);URLClassLoader loader=new URLClassLoader(new URL[]{new File(args[1]).toURI().toURL()},ViaModernWorldRuntimeCheck.class.getClassLoader())){
            String[][] checks={
                {"MixinBlockRendererDispatcherModernVia","net/minecraft/client/renderer/BlockRendererDispatcher","boop$sourceBlockModel"},
                {"MixinBlockRendererDispatcherModernVia","net/minecraft/client/renderer/BlockRendererDispatcher","boop$renderSourceBlock"},
                {"MixinRenderChunkModernVia","net/minecraft/client/renderer/chunk/RenderChunk","boop$captureSourceRenderPosition"},
                {"MixinRenderChunkModernVia","net/minecraft/client/renderer/chunk/RenderChunk","boop$renderSourceAirProxy"}
            };
            for(String[] check:checks){
                ClassNode mixin=production(args[2],ROOT+(check[0].indexOf('/')<0?"client/":"")+check[0]);MethodNode handler=method(mixin,check[2],null);AnnotationNode injection=annotation(handler);
                require(injection!=null,"Production annotation exists: "+check[0]+"."+check[2]);
                Mapping map=mappings.get(check[1]);require(map!=null,"Mapped owner: "+check[1]);
                String selector=(String)((List<?>)value(injection,"method")).get(0);
                String name=selector,desc=null;int start=selector.indexOf('(');if(start>=0){name=selector.substring(0,start);desc=selector.substring(start);}
                // Tiny records the shared onUpdate name on Entity, not every overriding class.
                // Looking across unrelated global overloads can select EntityFireworkRocket.b().
                Member target=resolve(name.equals("onUpdate") ? "net/minecraft/entity/Entity" : check[1],name,desc);
                require(target!=null,"Exact target mapping: "+selector);
                String bytecodeOwner=check[0].startsWith("entity/MixinEntityFirework")?"net/minecraft/entity/Entity":check[1];
                if(check[0].startsWith("entity/MixinEntityFirework")){target=resolve(bytecodeOwner,name,desc);require(target!=null,"Inherited Entity.onUpdate mapping exists");}
                Mapping bytecodeMap=mappings.get(bytecodeOwner);ClassNode nativeClass=read(vanilla,bytecodeMap.official+".class"),patchedClass=patched(loader,vanilla,optifine,bytecodeMap.official),devClass=read(development,bytecodeOwner+".class");
                MethodNode nativeMethod=method(nativeClass,target.official,target.officialDesc),patchedMethod=method(patchedClass,target.official,target.officialDesc),devMethod=method(devClass,name,desc);
                Object point=value(injection,"at");AnnotationNode at=point instanceof List?(AnnotationNode)((List<?>)point).get(0):(AnnotationNode)point;
                int nativeCount=select(nativeClass,nativeMethod,at,true),patchedCount=select(patchedClass,patchedMethod,at,true),devCount=select(devClass,devMethod,at,false);
                int minimum=value(injection,"require")==null?1:((Number)value(injection,"require")).intValue();
                Object allow=value(injection,"allow");int maximum=allow==null?Integer.MAX_VALUE:((Number)allow).intValue();
                require(nativeCount>=minimum&&nativeCount<=maximum,"Native required selector count for "+check[2]+": "+nativeCount);
                require(patchedCount>=minimum&&patchedCount<=maximum,"OptiFine required selector count for "+check[2]+": "+patchedCount);
                require(devCount>=minimum&&devCount<=maximum,"Forge required selector count for "+check[2]+": "+devCount);
                System.out.println(check[0]+"."+check[2]+": vanilla="+nativeCount+", OptiFine M5="+patchedCount+", Forge="+devCount);
            }
            String[][] renderMixins={
                {"MixinRenderChunkModernVia","net/minecraft/client/renderer/chunk/RenderChunk"},
                {"MixinBlockRendererDispatcherModernVia","net/minecraft/client/renderer/BlockRendererDispatcher"},
                {"MixinBlockModelRendererModernVia","net/minecraft/client/renderer/BlockModelRenderer"},
                {"MixinChunkRenderWorkerModernVia","net/minecraft/client/renderer/chunk/ChunkRenderWorker"},
                {"MixinRenderItemModernVia","net/minecraft/client/renderer/entity/RenderItem"},
                {"MixinRenderManagerModernEntityVia","net/minecraft/client/renderer/entity/RenderManager"}
            };
            for(String[] check:renderMixins){
                ClassNode mixin=production(args[2],ROOT+"client/"+check[0]);
                Mapping map=mappings.get(check[1]);
                ClassNode[] targets={read(vanilla,map.official+".class"),patched(loader,vanilla,optifine,map.official),read(development,check[1]+".class")};
                for(int i=0;i<targets.length;i++)validateHandlers(check[0],check[1],mixin,targets[i],i!=2,i==1);
            }
        }
        System.out.println("PASS ViaModernWorldRuntimeCheck ("+assertions+" assertions; actual OneConfig 0.7.11 selectors, CallbackInjector descriptor validation and OptiFine M5 target bytes; no sockets opened)");
    }
    /** Selector counts alone do not detect an @Inject handler with incompatible arguments. */
    private static void validateHandlers(String mixinName,String owner,ClassNode mixin,ClassNode target,boolean obfuscated,boolean optifine)throws Exception{
        for(Object item:mixin.methods){
            MethodNode handler=(MethodNode)item;AnnotationNode injection=annotation(handler);if(injection==null)continue;
            for(Object selectorValue:(List<?>)value(injection,"method")){
                String selector=(String)selectorValue,name=selector,desc=null;int open=selector.indexOf('(');
                if(open>=0){name=selector.substring(0,open);desc=selector.substring(open);}
                boolean remap=!Boolean.FALSE.equals(value(injection,"remap"));Member mapped=remap?resolve(owner,name,desc):null;
                String targetName=obfuscated&&mapped!=null?mapped.official:name;
                String targetDesc=obfuscated&&mapped!=null?mapped.officialDesc:desc==null?null:obfuscated?officialDesc(desc):desc;
                int matched=0;
                for(Object methodValue:target.methods){
                    MethodNode targetMethod=(MethodNode)methodValue;
                    if(!targetMethod.name.equals(targetName)||(targetDesc!=null&&!targetMethod.desc.equals(targetDesc)))continue;
                    matched++;
                    if(injection.desc.endsWith("/Inject;")){
                        String actual=obfuscated?officialDesc(handler.desc):handler.desc;
                        require(callbackAccepted(target,targetMethod,handler,actual),mixinName+"."+handler.name+" callback descriptor "+actual+" rejected for "+target.name+"."+targetMethod.name+targetMethod.desc);
                    }else{
                        Object point=value(injection,"at");AnnotationNode at=point instanceof List?(AnnotationNode)((List<?>)point).get(0):(AnnotationNode)point;
                        Object invoked=value(at,"target");if(!(invoked instanceof String))continue;
                        String call=(String)invoked;int end=call.indexOf(';'),args=call.indexOf('(');String callOwner=call.substring(1,end),callName=call.substring(end+1,args),callDesc=call.substring(args);
                        if(obfuscated&&!Boolean.FALSE.equals(value(at,"remap"))){Member m=resolve(callOwner,callName,callDesc);require(m!=null,"Redirect invocation maps: "+call);callName=m.official;callDesc=m.officialDesc;callOwner=mappings.get(callOwner).official;}
                        else if(obfuscated){callDesc=officialDesc(callDesc);Mapping callMap=mappings.get(callOwner);if(callMap!=null)callOwner=callMap.official;}
                        for(AbstractInsnNode ins=targetMethod.instructions.getFirst();ins!=null;ins=ins.getNext())if(ins instanceof MethodInsnNode){
                            MethodInsnNode callNode=(MethodInsnNode)ins;
                            if(!callNode.owner.equals(callOwner)||!callNode.name.equals(callName)||!callNode.desc.equals(callDesc))continue;
                            String expected=callNode.getOpcode()==INVOKESTATIC?callDesc:"(L"+callOwner+";"+callDesc.substring(1);
                            String actual=obfuscated?officialDesc(handler.desc):handler.desc;
                            require(expected.equals(actual),mixinName+"."+handler.name+" redirect descriptor "+actual+" does not match "+expected);
                        }
                    }
                }
                if(mixinName.equals("MixinRenderChunkModernVia")&&handler.name.equals("boop$sourceOptifineSection")){
                    require(matched==(optifine?1:0),"OptiFine section helper target exists only on OptiFine: "+target.name);
                    if(optifine)System.out.println("OptiFine section callback accepted by installed Mixin: "+handler.desc+" -> "+targetName+targetDesc);
                }
                if(injection.desc.endsWith("/Inject;")&&!Integer.valueOf(0).equals(value(injection,"require")))require(matched>0,"Required callback target exists: "+mixinName+"."+handler.name+" in "+target.name);
            }
        }
    }
    /** Run the installed Mixin's own callback descriptor check on each actual target method. */
    private static boolean callbackAccepted(ClassNode owner,MethodNode method,MethodNode handler,String descriptor)throws Exception{
        Class<?> injector=Class.forName("org.spongepowered.asm.mixin.injection.callback.CallbackInjector");
        Class<?> callback=Class.forName("org.spongepowered.asm.mixin.injection.callback.CallbackInjector$Callback");
        Class<?> unsafeClass=Class.forName("sun.misc.Unsafe");Field instance=unsafeClass.getDeclaredField("theUnsafe");instance.setAccessible(true);
        Object outer=unsafeClass.getMethod("allocateInstance",Class.class).invoke(instance.get(null),injector);
        Field stat=Class.forName("org.spongepowered.asm.mixin.injection.code.Injector").getDeclaredField("isStatic");stat.setAccessible(true);stat.setBoolean(outer,(handler.access&ACC_STATIC)!=0);
        Target target=new Target(owner,method);
        Constructor<?> constructor=callback.getDeclaredConstructors()[0];constructor.setAccessible(true);
        Object check=constructor.newInstance(outer,handler,target,target.addInjectionNode(method.instructions.getFirst()),null,false);
        Method validate=callback.getDeclaredMethod("checkDescriptor",String.class);validate.setAccessible(true);
        return (Boolean)validate.invoke(check,descriptor);
    }
    private static int select(final ClassNode owner,MethodNode method,AnnotationNode original,boolean obfuscated)throws Exception{
        AnnotationNode at=new AnnotationNode(original.desc);at.values=new ArrayList<Object>(original.values);
        Object target=value(at,"target");if(obfuscated&&!Boolean.FALSE.equals(value(at,"remap"))&&target instanceof String){String text=(String)target;int end=text.indexOf(';'),open=text.indexOf('(');String className=text.substring(1,end),name=text.substring(end+1,open),desc=text.substring(open);Member member=resolve(className,name,desc);require(member!=null,"Invocation mapping exists: "+text);set(at,"target","L"+mappings.get(className).official+";"+member.official+member.officialDesc);}
        IMixinContext context=(IMixinContext)java.lang.reflect.Proxy.newProxyInstance(ViaModernWorldRuntimeCheck.class.getClassLoader(),new Class<?>[]{IMixinContext.class},(proxy,m,args)->{
            if(m.getName().equals("getOption"))return false;if(m.getName().equals("getReferenceMapper"))return ReferenceMapper.DEFAULT_MAPPER;if(m.getReturnType()==String.class)return owner.name;if(m.getReturnType()==int.class)return 1000;return null;
        });
        InjectionPoint point=InjectionPoint.parse(context,method,new AnnotationNode("Lorg/spongepowered/asm/mixin/injection/Inject;"),at);
        Collection<AbstractInsnNode> selected=new ArrayList<AbstractInsnNode>();point.find(method.desc,method.instructions,selected);return selected.size();
    }
    private static Member resolve(String owner,String name,String desc){
        Mapping map=mappings.get(owner);if(name.equals("<init>"))return new Member(name,desc,name,officialDesc(desc));
        if(map!=null)for(Member member:map.methods)if(member.named.equals(name)&&(desc==null||member.namedDesc.equals(desc)))return member;
        Member inherited=null;for(Mapping candidate:mappings.values())for(Member member:candidate.methods)if(member.named.equals(name)&&(desc==null||member.namedDesc.equals(desc))){if(inherited==null)inherited=member;else if(Objects.equals(inherited.officialDesc,member.officialDesc)&&member.official.compareTo(inherited.official)<0)inherited=member;}return inherited;
    }
    private static String officialDesc(String desc){if(desc==null)return null;for(Map.Entry<String,Mapping> entry:mappings.entrySet())desc=desc.replace("L"+entry.getKey()+";","L"+entry.getValue().official+";");return desc;}
    private static String namedDesc(String desc){for(Map.Entry<String,Mapping> entry:mappings.entrySet())desc=desc.replace("L"+entry.getValue().official+";","L"+entry.getKey()+";");return desc;}
    private static void readMappings(Path path)throws IOException{
        List<String> lines=Files.readAllLines(path,StandardCharsets.UTF_8);for(String line:lines){String[] p=line.split("\t");if(p.length>=4&&p[0].equals("c"))mappings.put(p[3],new Mapping(p[1]));}
        Mapping current=null;for(String line:lines){String[] p=line.split("\t");if(p.length>=4&&p[0].equals("c"))current=mappings.get(p[3]);else if(current!=null&&p.length>=6&&p[1].equals("m"))current.methods.add(new Member(p[5],namedDesc(p[2]),p[3],p[2]));}
    }
    private static ClassNode patched(URLClassLoader loader,final ZipFile vanilla,ZipFile optifine,String name)throws Exception{
        ZipEntry delta=optifine.getEntry("patch/"+name+".class.xdelta");if(delta==null){ZipEntry direct=optifine.getEntry(name+".class");return direct==null?read(vanilla,name+".class"):read(optifine,name+".class");}
        Class<?> patcher=loader.loadClass("optifine.Patcher"),provider=loader.loadClass("optifine.IResourceProvider");
        Object resources=java.lang.reflect.Proxy.newProxyInstance(loader,new Class<?>[]{provider},(proxy,m,args)->{String key=(String)args[0];while(key.startsWith("/"))key=key.substring(1);ZipEntry entry=vanilla.getEntry(key);return entry==null?null:vanilla.getInputStream(entry);});
        Map<?,?> config=(Map<?,?>)patcher.getMethod("getConfigurationMap",ZipFile.class).invoke(null,optifine);Object patterns=patcher.getMethod("getConfigurationPatterns",Map.class).invoke(null,config);
        byte[] bytes=(byte[])patcher.getMethod("applyPatch",String.class,byte[].class,patterns.getClass(),Map.class,provider).invoke(null,name+".class",bytes(optifine.getInputStream(delta)),patterns,config,resources);ClassNode node=new ClassNode();new ClassReader(bytes).accept(node,0);return node;
    }
    private static ClassNode production(String path,String entry)throws Exception{if(Files.isDirectory(Paths.get(path))){ClassNode node=new ClassNode();new ClassReader(Files.readAllBytes(Paths.get(path).resolve(entry+".class"))).accept(node,0);return node;}try(ZipFile zip=new ZipFile(path)){return read(zip,entry+".class");}}
    private static ClassNode read(ZipFile zip,String entry)throws Exception{ZipEntry e=zip.getEntry(entry);if(e==null)throw new AssertionError("Missing "+entry);ClassNode node=new ClassNode();new ClassReader(bytes(zip.getInputStream(e))).accept(node,0);return node;}
    private static byte[] bytes(InputStream input)throws IOException{try(InputStream in=input;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];for(int n;(n=in.read(b))!=-1;)out.write(b,0,n);return out.toByteArray();}}
    private static MethodNode method(ClassNode node,String name,String desc){for(Object o:node.methods){MethodNode m=(MethodNode)o;if(m.name.equals(name)&&(desc==null||m.desc.equals(desc)))return m;}throw new AssertionError("Missing method "+node.name+"."+name+desc);}
    private static AnnotationNode annotation(MethodNode method){if(method.visibleAnnotations!=null)for(Object o:method.visibleAnnotations){AnnotationNode a=(AnnotationNode)o;if(a.desc.equals("Lorg/spongepowered/asm/mixin/injection/Inject;")||a.desc.equals("Lorg/spongepowered/asm/mixin/injection/Redirect;"))return a;}return null;}
    private static Object value(AnnotationNode a,String key){if(a.values!=null)for(int i=0;i<a.values.size();i+=2)if(a.values.get(i).equals(key))return a.values.get(i+1);return null;}
    private static void set(AnnotationNode a,String key,Object value){for(int i=0;i<a.values.size();i+=2)if(a.values.get(i).equals(key)){a.values.set(i+1,value);return;}a.visit(key,value);}
    private static final class Mapping{final String official;final List<Member> methods=new ArrayList<Member>();Mapping(String official){this.official=official;}}
    private static final class Member{final String named,namedDesc,official,officialDesc;Member(String n,String d,String o,String od){named=n;namedDesc=d;official=o;officialDesc=od;}}
    private static void require(boolean ok,String message){assertions++;if(!ok)throw new AssertionError(message);}
}
