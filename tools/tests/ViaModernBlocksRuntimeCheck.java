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

/** Checks modern block collision, selection, and rendering injectors with the installed OneConfig runtime. */
public final class ViaModernBlocksRuntimeCheck implements Opcodes {
    private static int assertions;
    private static final String ROOT="xyz/daikirai/mixin/via/";
    private static final Map<String,Mapping> mappings=new HashMap<String,Mapping>();
    private static ZipFile namedDefinitions;
    public static void main(String[] args)throws Exception{
        if(args.length!=5)throw new IllegalArgumentException("vanilla.jar optifine.jar production-classes-or-jar mappings.tiny named-forge.jar");
        System.setSecurityManager(new SecurityManager(){public void checkPermission(Permission p){}public void checkConnect(String h,int p){throw new SecurityException("No sockets");}public void checkListen(int p){throw new SecurityException("No listeners");}});
        File runtime=new File(InjectionPoint.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        require(runtime.getName().equals("OneConfig-2.3.4.jar"),"Installed startup runtime required");
        try(ZipFile zip=new ZipFile(runtime)){ClassNode bootstrap=read(zip,"org/spongepowered/asm/launch/MixinBootstrap.class");boolean version=false;for(Object f:bootstrap.fields){FieldNode field=(FieldNode)f;if(field.name.equals("VERSION"))version="0.7.11".equals(field.value);}require(version,"Installed Mixin is 0.7.11");}
        readMappings(Paths.get(args[3]));
        try(ZipFile vanilla=new ZipFile(args[0]);ZipFile optifine=new ZipFile(args[1]);ZipFile development=new ZipFile(args[4]);URLClassLoader loader=new URLClassLoader(new URL[]{new File(args[1]).toURI().toURL()},ViaModernBlocksRuntimeCheck.class.getClassLoader())){
            namedDefinitions=development;
            Map<String,int[]> groups=new LinkedHashMap<String,int[]>();
            String[][] checks={
                {"MixinBlockRendererDispatcherModernVia","net/minecraft/client/renderer/BlockRendererDispatcher","boop$sourceBlockDamage"},
                {"MixinChunkRenderWorkerModernVia","net/minecraft/client/renderer/chunk/ChunkRenderWorker","boop$rebuildSourceSnapshot"},
                {"MixinItemRendererModernOverlayVia","net/minecraft/client/renderer/ItemRenderer","boop$sourceViewBlocking"},
                {"MixinItemRendererModernOverlayVia","net/minecraft/client/renderer/ItemRenderer","boop$sourceOverlayTexture"},
                {"world/MixinWorldModernCollisionVia","net/minecraft/world/World","boop$sourceEntityCollisions"},
                {"world/MixinWorldModernCollisionVia","net/minecraft/world/World","boop$sourceBlockCollisions"},
                {"entity/MixinEntityLivingJumpFactorVia","net/minecraft/entity/EntityLivingBase","boop$sourceJumpFactor"},
                {"world/MixinWorldModernSelectionVia","net/minecraft/world/World","boop$captureSourceRay"},
                {"world/MixinWorldModernSelectionVia","net/minecraft/world/World","boop$beginSourceRay"},
                {"world/MixinWorldModernSelectionVia","net/minecraft/world/World","boop$endSourceRay"},
                {"world/MixinWorldModernSelectionVia","net/minecraft/world/World","boop$sourceRayEnabled"},
                {"world/MixinWorldModernSelectionVia","net/minecraft/world/World","boop$sourceRayBounds"},
                {"world/MixinWorldModernSelectionVia","net/minecraft/world/World","boop$sourceRayClip"},
                {"MixinRenderGlobalModernSelectionVia","net/minecraft/client/renderer/RenderGlobal","boop$sourceOutline"},
                {"MixinRenderChunkModernVia","net/minecraft/client/renderer/chunk/RenderChunk","boop$captureSourceRenderPosition"},
                {"MixinRenderChunkModernVia","net/minecraft/client/renderer/chunk/RenderChunk","boop$renderSourceAirProxy"},
                {"MixinRenderChunkModernVia","net/minecraft/client/renderer/chunk/RenderChunk","boop$sourceChunkOcclusion"},
                {"MixinRenderChunkModernVia","net/minecraft/client/renderer/chunk/RenderChunk","boop$sourceSectionIsNotEmpty"},
                {"MixinRenderChunkModernVia","net/minecraft/client/renderer/chunk/RenderChunk","boop$sourceOptifineSection","0","1","0"},
                {"MixinRenderChunkModernVia","net/minecraft/client/renderer/chunk/RenderChunk","boop$sourceForgeLayer","0","0","1"},
                {"MixinRenderChunkModernVia","net/minecraft/client/renderer/chunk/RenderChunk","boop$sourceNativeLayer","1","1","0"},
                {"MixinRenderChunkModernVia","net/minecraft/client/renderer/chunk/RenderChunk","boop$sourceForgeTileRenderer","0","0","1"},
                {"MixinRenderChunkModernVia","net/minecraft/client/renderer/chunk/RenderChunk","boop$sourceNativeTileRenderer","1","0","0"},
                {"MixinRenderChunkModernVia","net/minecraft/client/renderer/chunk/RenderChunk","boop$sourceOptifineTileRenderer","0","1","0"},
                {"MixinBlockModelRendererModernVia","net/minecraft/client/renderer/BlockModelRenderer","boop$sourceAmbientFace","1","0","1"},
                {"MixinBlockModelRendererModernVia","net/minecraft/client/renderer/BlockModelRenderer","boop$sourceFlatFace","1","0","1"},
                {"MixinBlockModelRendererModernVia","net/minecraft/client/renderer/BlockModelRenderer","boop$sourceOptifineAmbientFace","0","1","0"},
                {"MixinBlockModelRendererModernVia","net/minecraft/client/renderer/BlockModelRenderer","boop$sourceOptifineFlatFace","0","1","0"}
            };
            for(String[] check:checks){
                ClassNode mixin=production(args[2],ROOT+(check[0].indexOf('/')<0?"client/":"")+check[0]);MethodNode handler=method(mixin,check[2],null);AnnotationNode injection=annotation(handler);
                require(injection!=null,"Production annotation exists: "+check[0]+"."+check[2]);
                Mapping map=mappings.get(check[1]);require(map!=null,"Mapped owner: "+check[1]);
                String selector=(String)((List<?>)value(injection,"method")).get(0);
                String name=selector,desc=null;int start=selector.indexOf('(');if(start>=0){name=selector.substring(0,start);desc=selector.substring(start);}
                Member target=resolve(check[1],name,desc);
                boolean extension=name.equals("renderModelSmooth")||name.equals("renderModelFlat")||name.equals("isChunkRegionEmpty");
                require(target!=null||extension,"Exact target mapping or verified OptiFine extension: "+selector);
                String bytecodeOwner=check[1];
                Mapping bytecodeMap=mappings.get(bytecodeOwner);ClassNode nativeClass=read(vanilla,bytecodeMap.official+".class"),patchedClass=patched(loader,vanilla,optifine,bytecodeMap.official),devClass=read(development,bytecodeOwner+".class");
                String officialName=target==null?name:target.official,officialMethodDesc=target==null?officialDesc(desc):target.officialDesc;
                MethodNode nativeMethod=methodOrNull(nativeClass,officialName,officialMethodDesc),patchedMethod=methodOrNull(patchedClass,officialName,officialMethodDesc),devMethod=methodOrNull(devClass,name,desc);
                Object point=value(injection,"at");AnnotationNode at=point instanceof List?(AnnotationNode)((List<?>)point).get(0):(AnnotationNode)point;
                int nativeCount=nativeMethod==null?0:select(nativeClass,nativeMethod,at,true),patchedCount=patchedMethod==null?0:select(patchedClass,patchedMethod,at,true),devCount=devMethod==null?0:select(devClass,devMethod,at,false);
                int minimum=value(injection,"require")==null?1:((Number)value(injection,"require")).intValue();
                Object allow=value(injection,"allow");int maximum=allow==null?Integer.MAX_VALUE:((Number)allow).intValue();
                require(nativeCount>=minimum&&nativeCount<=maximum,"Native required selector count for "+check[2]+": "+nativeCount);
                require(patchedCount>=minimum&&patchedCount<=maximum,"OptiFine required selector count for "+check[2]+": "+patchedCount);
                require(devCount>=minimum&&devCount<=maximum,"Forge required selector count for "+check[2]+": "+devCount);
                if(check.length==6){require(nativeCount==Integer.parseInt(check[3]),"Exact optional vanilla count "+check[2]);require(patchedCount==Integer.parseInt(check[4]),"Exact optional OptiFine count "+check[2]);require(devCount==Integer.parseInt(check[5]),"Exact optional Forge count "+check[2]);}
                AnnotationNode group=annotation(handler,"Lorg/spongepowered/asm/mixin/injection/Group;");
                if(check[0].equals("MixinBlockModelRendererModernVia"))require(group!=null,"Face renderer alternatives have a required group: "+check[2]);
                if(group!=null){
                    String key=check[0]+"."+value(group,"name");
                    int min=value(group,"min")==null?-1:((Number)value(group,"min")).intValue(),max=value(group,"max")==null?-1:((Number)value(group,"max")).intValue();
                    require(min==1&&max==1,"Exactly one face renderer path is required: "+key);
                    int[] counts=groups.get(key);if(counts==null){counts=new int[3];groups.put(key,counts);}
                    counts[0]+=nativeCount;counts[1]+=patchedCount;counts[2]+=devCount;
                }
                System.out.println(check[0]+"."+check[2]+": vanilla="+nativeCount+", OptiFine M5="+patchedCount+", Forge="+devCount);
            }
            require(groups.size()==2,"Both smooth and flat face groups were checked");
            for(Map.Entry<String,int[]> entry:groups.entrySet())for(int i=0;i<3;i++)require(entry.getValue()[i]==1,"Exactly one active injector in "+entry.getKey()+" for runtime "+i);
        }
        System.out.println("PASS ViaModernBlocksRuntimeCheck ("+assertions+" assertions; actual OneConfig 0.7.11 selectors and OptiFine M5 target bytes; no sockets opened)");
    }
    private static int select(final ClassNode owner,MethodNode method,AnnotationNode original,boolean obfuscated)throws Exception{
        AnnotationNode at=new AnnotationNode(original.desc);at.values=new ArrayList<Object>(original.values);
        Object target=value(at,"target");if(obfuscated&&target instanceof String){String text=(String)target;int end=text.indexOf(';'),open=text.indexOf('(');String className=text.substring(1,end),name=text.substring(end+1,open),desc=text.substring(open);Mapping ownerMap=mappings.get(className);if(ownerMap!=null){Member member=resolve(className,name,desc);if(member==null&&Boolean.FALSE.equals(value(at,"remap")))set(at,"target","L"+ownerMap.official+";"+name+officialDesc(desc));else{require(member!=null,"Invocation mapping exists: "+text);set(at,"target","L"+ownerMap.official+";"+member.official+member.officialDesc);}}else{set(at,"target","L"+className+";"+name+officialDesc(desc));}}
        IMixinContext context=(IMixinContext)java.lang.reflect.Proxy.newProxyInstance(ViaModernBlocksRuntimeCheck.class.getClassLoader(),new Class<?>[]{IMixinContext.class},(proxy,m,args)->{
            if(m.getName().equals("getOption"))return false;if(m.getName().equals("getReferenceMapper"))return ReferenceMapper.DEFAULT_MAPPER;if(m.getReturnType()==String.class)return owner.name;if(m.getReturnType()==int.class)return 1000;return null;
        });
        InjectionPoint point=InjectionPoint.parse(context,method,new AnnotationNode("Lorg/spongepowered/asm/mixin/injection/Inject;"),at);
        Collection<AbstractInsnNode> selected=new ArrayList<AbstractInsnNode>();point.find(method.desc,method.instructions,selected);
        if(selected.isEmpty()&&target instanceof String&&((String)target).contains("getBlockState")){
            String mapped=(String)value(at,"target"),desc=mapped.substring(mapped.indexOf('('));System.out.println("Empty selector "+owner.name+"."+method.name+method.desc+" target="+mapped);
            for(AbstractInsnNode n:method.instructions.toArray())if(n instanceof MethodInsnNode&&((MethodInsnNode)n).desc.equals(desc)){MethodInsnNode m=(MethodInsnNode)n;System.out.println("  actual same descriptor: "+m.owner+"."+m.name+m.desc);}
        }
        return selected.size();
    }
    private static Member resolve(String owner,String name,String desc){return resolve(owner,name,desc,new HashSet<String>());}
    private static Member resolve(String owner,String name,String desc,Set<String> visited){
        if(!visited.add(owner))return null;
        Mapping map=mappings.get(owner);if(name.equals("<init>"))return new Member(name,desc,name,officialDesc(desc));
        if(map!=null)for(Member member:map.methods)if(member.named.equals(name)&&(desc==null||member.namedDesc.equals(desc)))return member;
        if(namedDefinitions!=null&&namedDefinitions.getEntry(owner+".class")!=null)try{
            ClassNode node=read(namedDefinitions,owner+".class");
            for(Object value:node.interfaces){Member inherited=resolve((String)value,name,desc,visited);if(inherited!=null)return inherited;}
            if(node.superName!=null)return resolve(node.superName,name,desc,visited);
        }catch(Exception failure){throw new IllegalStateException("Cannot resolve inherited member "+owner+"."+name+desc,failure);}
        return null;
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
    private static MethodNode methodOrNull(ClassNode node,String name,String desc){for(Object o:node.methods){MethodNode m=(MethodNode)o;if(m.name.equals(name)&&(desc==null||m.desc.equals(desc)))return m;}return null;}
    private static MethodNode method(ClassNode node,String name,String desc){for(Object o:node.methods){MethodNode m=(MethodNode)o;if(m.name.equals(name)&&(desc==null||m.desc.equals(desc)))return m;}throw new AssertionError("Missing method "+node.name+"."+name+desc);}
    private static AnnotationNode annotation(MethodNode method){if(method.visibleAnnotations!=null)for(Object o:method.visibleAnnotations){AnnotationNode a=(AnnotationNode)o;if(a.desc.equals("Lorg/spongepowered/asm/mixin/injection/Inject;")||a.desc.equals("Lorg/spongepowered/asm/mixin/injection/Redirect;")||a.desc.equals("Lorg/spongepowered/asm/mixin/injection/ModifyArg;"))return a;}return null;}
    private static AnnotationNode annotation(MethodNode method,String descriptor){if(method.visibleAnnotations!=null)for(Object o:method.visibleAnnotations){AnnotationNode a=(AnnotationNode)o;if(a.desc.equals(descriptor))return a;}if(method.invisibleAnnotations!=null)for(Object o:method.invisibleAnnotations){AnnotationNode a=(AnnotationNode)o;if(a.desc.equals(descriptor))return a;}return null;}
    private static Object value(AnnotationNode a,String key){if(a.values!=null)for(int i=0;i<a.values.size();i+=2)if(a.values.get(i).equals(key))return a.values.get(i+1);return null;}
    private static void set(AnnotationNode a,String key,Object value){for(int i=0;i<a.values.size();i+=2)if(a.values.get(i).equals(key)){a.values.set(i+1,value);return;}a.visit(key,value);}
    private static final class Mapping{final String official;final List<Member> methods=new ArrayList<Member>();Mapping(String official){this.official=official;}}
    private static final class Member{final String named,namedDesc,official,officialDesc;Member(String n,String d,String o,String od){named=n;namedDesc=d;official=o;officialDesc=od;}}
    private static void require(boolean ok,String message){assertions++;if(!ok)throw new AssertionError(message);}
}
