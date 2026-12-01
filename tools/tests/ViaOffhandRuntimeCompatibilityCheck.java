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
import org.spongepowered.asm.mixin.gen.*;
import org.spongepowered.asm.mixin.injection.InjectionPoint;
import org.spongepowered.asm.mixin.injection.points.*;
import org.spongepowered.asm.mixin.injection.struct.InjectionPointData;
import org.spongepowered.asm.mixin.struct.SpecialMethodInfo;
import sun.misc.Unsafe;

/**
 * Offline check using the exact installed OneConfig Mixin/ASM, the installed 1.8.9
 * client, and OptiFine's own xdelta patcher. Does not launch or initialise Minecraft.
 * Args: evidence-dir vanilla-client.jar optifine.jar named-development.jar
 *       production-classes-or-jar mappings.tiny
 */
public final class ViaOffhandRuntimeCompatibilityCheck implements Opcodes {
    private static int assertions;
    private static final String MIXINS="xyz/daikirai/mixin/via/client/";
    private static final String GUI="net/minecraft/client/gui/GuiIngame";
    private static final String ITEM="net/minecraft/client/renderer/ItemRenderer";
    private static final String LAYER="net/minecraft/client/renderer/entity/layers/LayerHeldItem";
    private static final String MODEL="net/minecraft/client/model/ModelPlayer";
    private static final List<String> calls=new ArrayList<String>();

    private ViaOffhandRuntimeCompatibilityCheck() { }

    public static void main(String[] args) throws Exception {
        if(args.length!=6) throw new IllegalArgumentException("Expected six fixture paths; see class documentation");
        System.setSecurityManager(new SecurityManager(){
            @Override public void checkPermission(Permission p) { }
            @Override public void checkConnect(String h,int p) { throw new SecurityException("No sockets"); }
            @Override public void checkListen(int p) { throw new SecurityException("No listeners"); }
            @Override public void checkAccept(String h,int p) { throw new SecurityException("No accept"); }
        });
        File runtime=new File(BeforeFinalReturn.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        require(runtime.getName().equals("OneConfig-2.3.4.jar"),"Use actual startup OneConfig runtime, not development Mixin");
        ClassNode bootstrap;
        try(ZipFile runtimeZip=new ZipFile(runtime)){bootstrap=read(runtimeZip,"org/spongepowered/asm/launch/MixinBootstrap.class");}
        require("0.7.11".equals(field(bootstrap,"VERSION").value),"Actual runtime declares Mixin VERSION 0.7.11");
        require(InjectionPoint.class.getProtectionDomain().getCodeSource().getLocation().equals(BeforeFinalReturn.class.getProtectionDomain().getCodeSource().getLocation()),"Selector and runtime classes share actual source");
        require(ClassReader.class.getProtectionDomain().getCodeSource().getLocation().equals(BeforeFinalReturn.class.getProtectionDomain().getCodeSource().getLocation()),"ASM reads target bytes from actual OneConfig runtime");
        Map<String,Mapping> mappings=readMappings(Paths.get(args[5]));
        try(ZipFile vanilla=new ZipFile(args[1]); ZipFile optifine=new ZipFile(args[2]); ZipFile development=new ZipFile(args[3]); URLClassLoader of=new URLClassLoader(new URL[]{new File(args[2]).toURI().toURL()},ViaOffhandRuntimeCompatibilityCheck.class.getClassLoader())) {
            ClassNode nativeGui=read(vanilla,mappings.get(GUI).official+".class");
            ClassNode patchedGui=patched(of,vanilla,optifine,mappings.get(GUI).official);
            ClassNode devGui=read(development,GUI+".class");
            MethodNode vanillaHotbar=method(nativeGui,mappings.get(GUI).methods.get("renderTooltip"));
            MethodNode patchedHotbar=method(patchedGui,mappings.get(GUI).methods.get("renderTooltip"));
            MethodNode devHotbar=method(devGui,"renderTooltip");
            selector("vanilla GuiIngame.renderTooltip",vanillaHotbar,2);
            selector("OptiFine M5 GuiIngame.renderTooltip",patchedHotbar,1);
            selector("development Forge GuiIngame.renderTooltip",devHotbar,2);
            require(selected(vanillaHotbar,"RETURN",1)==1,"Control: old ordinal=1 works on unmodified vanilla hotbar");
            require(selected(patchedHotbar,"RETURN",1)==0,"Negative control: old ordinal=1 selects zero actual OptiFine hotbar returns");
            require(selected(devHotbar,"RETURN",1)==1,"Negative control exposes why development-only check passed");
            ClassNode hud=readProduction(args[4],MIXINS+"MixinGuiIngameOffhandVia");
            AnnotationNode injection=annotation(method(hud,"boop$offhandSlot"),"Lorg/spongepowered/asm/mixin/injection/Inject;");
            require("TAIL".equals(value(point(injection),"value")),"Production HUD uses runtime-compatible TAIL");
            require(value(point(injection),"ordinal")==null,"Production HUD has no fixed return ordinal");
            require(Integer.valueOf(1).equals(value(injection,"require"))&&Integer.valueOf(1).equals(value(injection,"allow")),"HUD still requires exactly one injection");

            ClassNode nativeLayer=read(vanilla,mappings.get(LAYER).official+".class");
            require(optifine.getEntry("patch/"+mappings.get(LAYER).official+".class.xdelta")==null,"OptiFine M5 does not replace LayerHeldItem");
            // The inherited generic LayerRenderer mapping is not repeated under LayerHeldItem in MCP tiny.
            String nativeLayerMethod="a|(Lpr;FFFFFFF)V";
            selector("actual native/OptiFine LayerHeldItem.doRenderLayer",method(nativeLayer,nativeLayerMethod),2);
            selector("development Forge LayerHeldItem.doRenderLayer",method(read(development,LAYER+".class"),"doRenderLayer"),2);
            require(selected(method(nativeLayer,nativeLayerMethod),"RETURN",-1)==2,"Both empty-main-hand and completed native LayerHeldItem returns are injectable");
            ClassNode layer=readProduction(args[4],MIXINS+"MixinLayerHeldItemOffhandVia");
            AnnotationNode layerInjection=annotation(method(layer,"boop$renderLeftItem"),"Lorg/spongepowered/asm/mixin/injection/Inject;");
            require("RETURN".equals(value(point(layerInjection),"value")),"Layer still includes early empty-main-hand return");
            require(Integer.valueOf(2).equals(value(layerInjection,"require"))&&Integer.valueOf(2).equals(value(layerInjection,"allow")),"Layer exact two-return requirement matches actual native/OptiFine method");

            ClassNode nativeItem=read(vanilla,mappings.get(ITEM).official+".class");
            ClassNode patchedItem=patched(of,vanilla,optifine,mappings.get(ITEM).official);
            selector("actual native ItemRenderer.renderItemInFirstPerson",method(nativeItem,mappings.get(ITEM).methods.get("renderItemInFirstPerson")),1);
            MethodNode patchedFirstPerson=method(patchedItem,mappings.get(ITEM).methods.get("renderItemInFirstPerson"));
            describeReturns(patchedFirstPerson);
            selector("OptiFine M5 ItemRenderer.renderItemInFirstPerson",patchedFirstPerson,2);
            ClassNode itemMixin=readProduction(args[4],MIXINS+"MixinItemRendererOffhandVia");
            AnnotationNode firstPersonInjection=annotation(method(itemMixin,"boop$renderOffhand"),"Lorg/spongepowered/asm/mixin/injection/Inject;");
            require("TAIL".equals(value(point(firstPersonInjection),"value")),"Production first-person injection uses TAIL and respects OptiFine shaders hand-skip return");
            require(Integer.valueOf(1).equals(value(firstPersonInjection,"require"))&&Integer.valueOf(1).equals(value(firstPersonInjection,"allow")),"Production first-person injection still requires exactly one anchor");
            String useCount=mappedMethod(mappings,"net/minecraft/entity/player/EntityPlayer","getItemInUseCount");
            require(callCount(patchedFirstPerson,mappings.get("net/minecraft/client/entity/AbstractClientPlayer").official,useCount)==1,"Actual OptiFine first-person getItemInUseCount Redirect still has exactly one invocation");
            MethodNode equip=method(patchedItem,mappedMethod(mappings,ITEM,"updateEquippedItem"));
            require(equip.instructions.size()>0,"Actual OptiFine updateEquippedItem HEAD exists");
            nativeReturnHook(of,vanilla,optifine,development,mappings,"net/minecraft/client/model/ModelBiped","setRotationAngles",1);
            nativeReturnHook(of,vanilla,optifine,development,mappings,"net/minecraft/client/renderer/entity/RenderPlayer","setModelVisibilities",1);
            invokers(itemMixin,nativeItem,patchedItem,mappings.get(ITEM));
            ClassNode nativeModel=read(vanilla,mappings.get(MODEL).official+".class");
            ClassNode patchedModel=patched(of,vanilla,optifine,mappings.get(MODEL).official);
            accessor(readProduction(args[4],MIXINS+"ModelPlayerOffhandAccessor"),nativeModel,patchedModel,mappings.get(MODEL));
        }
        System.out.println("Runtime source: "+runtime.getName()+" (startup log reports Mixin 0.7.11); no Minecraft main, display, native renderer, or socket opened.");
        System.out.println("PASS ViaOffhandRuntimeCompatibilityCheck ("+assertions+" assertions; no sockets opened)");
    }

    private static void nativeReturnHook(URLClassLoader loader,ZipFile vanilla,ZipFile optifine,ZipFile development,Map<String,Mapping> mappings,String owner,String name,int expected)throws Exception {
        String obfuscated=mappedMethod(mappings,owner,name);
        selector("actual native "+owner.substring(owner.lastIndexOf('/')+1)+"."+name,method(read(vanilla,mappings.get(owner).official+".class"),obfuscated),expected);
        selector("OptiFine M5 "+owner.substring(owner.lastIndexOf('/')+1)+"."+name,method(patched(loader,vanilla,optifine,mappings.get(owner).official),obfuscated),expected);
        selector("development Forge "+owner.substring(owner.lastIndexOf('/')+1)+"."+name,method(read(development,owner+".class"),name),expected);
    }

    private static String mappedMethod(Map<String,Mapping> mappings,String owner,String name) {
        String direct=mappings.get(owner).methods.get(name);if(direct!=null)return direct;
        Set<String> inherited=new HashSet<String>();for(Mapping mapping:mappings.values()){String found=mapping.methods.get(name);if(found!=null)inherited.add(found);}
        if(inherited.size()!=1)throw new AssertionError("Ambiguous inherited mapping "+owner+"."+name+": "+inherited);
        return inherited.iterator().next();
    }

    private static int callCount(MethodNode method,String owner,String mapping) {
        String[] target=mapping.split("\\|",2);int count=0;
        for(AbstractInsnNode instruction:method.instructions.toArray())if(instruction instanceof MethodInsnNode){MethodInsnNode call=(MethodInsnNode)instruction;if(call.owner.equals(owner)&&call.name.equals(target[0])&&call.desc.equals(target[1]))count++;}
        return count;
    }

    private static void selector(String label,MethodNode method,int expected) throws Exception {
        System.out.println(label+" observed: "+method.name+method.desc+", RETURN="+selected(method,"RETURN",-1));
        require(selected(method,"RETURN",-1)==expected,label+" actual RETURN count="+expected);
        require(selected(method,"TAIL",-1)==1,label+" actual Mixin0.7.11 TAIL selects exactly one RETURN");
        require(selected(method,"TAIL",-1)==selectedByParser(method,"TAIL"),label+" runtime InjectionPoint parser resolves TAIL alias");
        System.out.println(label+": RETURN="+expected+", TAIL=1");
    }

    private static void describeReturns(MethodNode method) {
        AbstractInsnNode[] instructions=method.instructions.toArray();
        for(int index=0;index<instructions.length;index++)if(instructions[index].getOpcode()==RETURN) {
            System.out.println("OptiFine first-person RETURN instruction "+index+" preceding instructions:");
            for(int previous=Math.max(0,index-10);previous<=index;previous++) {
                AbstractInsnNode instruction=instructions[previous];String detail="";
                if(instruction instanceof MethodInsnNode) {MethodInsnNode call=(MethodInsnNode)instruction;detail=call.owner+"."+call.name+call.desc;}
                if(instruction instanceof FieldInsnNode) {FieldInsnNode field=(FieldInsnNode)instruction;detail=field.owner+"."+field.name+":"+field.desc;}
                System.out.println("  "+previous+" opcode="+instruction.getOpcode()+" "+detail);
            }
        }
    }

    private static int selected(MethodNode method,String at,int ordinal) {
        InjectionPointData data=new InjectionPointData(null,method,new AnnotationNode("Lorg/spongepowered/asm/mixin/injection/Inject;"),at,Collections.<String>emptyList(),"","",ordinal,0,"");
        InjectionPoint selector="TAIL".equals(at)?new BeforeFinalReturn(data):new BeforeReturn(data);
        Collection<AbstractInsnNode> nodes=new ArrayList<AbstractInsnNode>();
        selector.find(method.desc,method.instructions,nodes);
        return nodes.size();
    }

    private static int selectedByParser(MethodNode method,String at) {
        AnnotationNode point=new AnnotationNode("Lorg/spongepowered/asm/mixin/injection/At;");
        point.visit("value",at);
        InjectionPoint selector=InjectionPoint.parse(null,method,new AnnotationNode("Lorg/spongepowered/asm/mixin/injection/Inject;"),point);
        Collection<AbstractInsnNode> nodes=new ArrayList<AbstractInsnNode>();
        selector.find(method.desc,method.instructions,nodes);
        return nodes.size();
    }

    private static void invokers(ClassNode source,ClassNode nativeItem,ClassNode patchedItem,Mapping map) throws Exception {
        require((source.access&ACC_ABSTRACT)!=0&&(source.access&ACC_INTERFACE)==0,"ItemRenderer mixin is an abstract class");
        ClassNode fixture=fresh("xyz/daikirai/via/modern/RuntimeInvokerFixture");
        int found=0;
        for(Object candidate:source.methods) {
            MethodNode prototype=(MethodNode)candidate;
            AnnotationNode annotation=annotationOrNull(prototype,"Lorg/spongepowered/asm/mixin/gen/Invoker;");
            if(annotation==null)continue;
            found++;
            require((prototype.access&ACC_PROTECTED)!=0&&(prototype.access&ACC_ABSTRACT)!=0,"Actual invoker remains protected abstract: "+prototype.name);
            String named=(String)value(annotation,"value");
            MethodNode original=method(nativeItem,map.methods.get(named)),patched=method(patchedItem,map.methods.get(named));
            require((original.access&ACC_PRIVATE)!=0&&(patched.access&ACC_PRIVATE)!=0,"Native/OptiFine private invoker target exists: "+named);
            require(original.desc.equals(patched.desc),"OptiFine preserves invoker target descriptor: "+named);
            // Erasing different native player types to Object can collapse overloaded names.
            MethodNode stub=new MethodNode(ACC_PRIVATE,original.name+"$"+named,eraseObjects(original.desc),null,null);
            stub.instructions.add(new LdcInsnNode(named));
            stub.instructions.add(new MethodInsnNode(INVOKESTATIC,"xyz/daikirai/via/modern/ViaOffhandRuntimeCompatibilityCheck","record","(Ljava/lang/String;)V",false));
            stub.instructions.add(new InsnNode(RETURN));fixture.methods.add(stub);
            MethodNode declaration=new MethodNode(prototype.access,prototype.name,stub.desc,null,null);
            AnnotationNode invoker=new AnnotationNode("Lorg/spongepowered/asm/mixin/gen/Invoker;");invoker.visit("value",stub.name);
            AccessorInfo info=info(fixture,declaration,invoker,stub,null);
            MethodNode generated=new AccessorGeneratorMethodProxy(info).generate();
            require((generated.access&ACC_ABSTRACT)==0&&(generated.access&ACC_PROTECTED)!=0,"Actual Mixin0.7.11 generator retains protected and emits concrete invoker: "+named);
            int calls=0;
            for(AbstractInsnNode instruction:generated.instructions.toArray())if(instruction instanceof MethodInsnNode) {
                MethodInsnNode call=(MethodInsnNode)instruction;
                require(call.getOpcode()==INVOKESPECIAL&&call.owner.equals(fixture.name)&&call.name.equals(stub.name)&&call.desc.equals(stub.desc),"Actual runtime emits correct private invokespecial: "+named);calls++;
            }
            require(calls==1,"Generated invoker contains exactly one native method call: "+named);
            fixture.methods.add(generated);
        }
        require(found==7,"All four item-use and three shield ItemRenderer invokers checked");
        Class<?> type=define(fixture);Object instance=type.newInstance();
        for(Method method:type.getDeclaredMethods())if(method.getName().startsWith("boop$")) {
            method.setAccessible(true);Object[] params=new Object[method.getParameterTypes().length];
            for(int index=0;index<params.length;index++)if(method.getParameterTypes()[index]==Float.TYPE)params[index]=Float.valueOf(.25F);
            method.invoke(instance,params);
        }
        require(calls.size()==7,"Actual runtime-generated protected invokers verify and execute in JVM");
        require(new HashSet<String>(calls).size()==7,"Each runtime-generated protected invoker reaches its private helper");
    }

    private static void accessor(ClassNode mixin,ClassNode nativeModel,ClassNode patchedModel,Mapping map) throws Exception {
        require((mixin.access&ACC_INTERFACE)!=0,"ModelPlayer accessor is an interface");
        String obfuscated=map.fields.get("smallArms");
        FieldNode vanilla=field(nativeModel,obfuscated),patched=field(patchedModel,obfuscated);
        require(vanilla.desc.equals("Z")&&patched.desc.equals("Z"),"Actual native/OptiFine ModelPlayer smallArms boolean exists");
        require((vanilla.access&ACC_PRIVATE)!=0&&(patched.access&ACC_PRIVATE)!=0,"Actual native/OptiFine smallArms is private");
        MethodNode source=method(mixin,"boop$offhandSmallArms");
        AnnotationNode sourceAnnotation=annotation(source,"Lorg/spongepowered/asm/mixin/gen/Accessor;");
        require("smallArms".equals(value(sourceAnnotation,"value"))&&source.desc.equals("()Z"),"Production accessor names correct boolean field");
        ClassNode fixture=fresh("xyz/daikirai/via/modern/RuntimeAccessorFixture");
        FieldNode flag=new FieldNode(ACC_PRIVATE,obfuscated,"Z",null,null);fixture.fields.add(flag);
        MethodNode declaration=new MethodNode(source.access,source.name,source.desc,null,null);
        AnnotationNode annotation=new AnnotationNode("Lorg/spongepowered/asm/mixin/gen/Accessor;");annotation.visit("value",obfuscated);
        MethodNode generated=new AccessorGeneratorFieldGetter(info(fixture,declaration,annotation,null,flag)).generate();fixture.methods.add(generated);
        require((generated.access&ACC_ABSTRACT)==0&&(generated.access&ACC_PUBLIC)!=0,"Actual Mixin0.7.11 generator creates public concrete accessor");
        Class<?> type=define(fixture);Object instance=type.newInstance();Field field=type.getDeclaredField(obfuscated);field.setAccessible(true);
        require(Boolean.FALSE.equals(type.getMethod(source.name).invoke(instance)),"Actual runtime-generated accessor reads false");
        field.setBoolean(instance,true);require(Boolean.TRUE.equals(type.getMethod(source.name).invoke(instance)),"Actual runtime-generated accessor reads true");
    }

    /* Supply already-resolved exact target shapes, then run unmodified installed runtime generators. */
    private static AccessorInfo info(ClassNode owner,MethodNode declaration,AnnotationNode annotation,MethodNode target,FieldNode targetField)throws Exception {
        AccessorInfo info=(AccessorInfo)unsafe().allocateInstance(AccessorInfo.class);
        set(info,SpecialMethodInfo.class,"classNode",owner);set(info,SpecialMethodInfo.class,"method",declaration);set(info,SpecialMethodInfo.class,"annotation",annotation);
        set(info,AccessorInfo.class,"argTypes",Type.getArgumentTypes(declaration.desc));set(info,AccessorInfo.class,"returnType",Type.getReturnType(declaration.desc));
        if(target!=null)set(info,AccessorInfo.class,"targetMethod",target);
        if(targetField!=null) {set(info,AccessorInfo.class,"targetField",targetField);set(info,AccessorInfo.class,"targetFieldType",Type.getType(targetField.desc));}
        return info;
    }

    @SuppressWarnings("unchecked")
    private static ClassNode patched(URLClassLoader loader,final ZipFile vanilla,ZipFile optifine,String name)throws Exception {
        ZipEntry delta=optifine.getEntry("patch/"+name+".class.xdelta");
        if(delta==null)return read(vanilla,name+".class");
        Class<?> patcher=loader.loadClass("optifine.Patcher"),provider=loader.loadClass("optifine.IResourceProvider");
        Object resource=java.lang.reflect.Proxy.newProxyInstance(loader,new Class<?>[]{provider},new InvocationHandler(){
            public Object invoke(Object p,Method method,Object[] args)throws Exception {
                if(method.getName().equals("getResourceStream")) {String key=(String)args[0];while(key.startsWith("/"))key=key.substring(1);ZipEntry entry=vanilla.getEntry(key);return entry==null?null:vanilla.getInputStream(entry);}
                throw new UnsupportedOperationException(method.getName());
            }
        });
        Map<String,String> config=(Map<String,String>)patcher.getMethod("getConfigurationMap",ZipFile.class).invoke(null,optifine);
        Object patterns=patcher.getMethod("getConfigurationPatterns",Map.class).invoke(null,config);
        byte[] bytes=(byte[])patcher.getMethod("applyPatch",String.class,byte[].class,patterns.getClass(),Map.class,provider).invoke(null,name+".class",bytes(optifine.getInputStream(delta)),patterns,config,resource);
        ClassNode result=new ClassNode();new ClassReader(bytes).accept(result,0);
        System.out.println("Applied installed OptiFine xdelta offline: "+name+".class");return result;
    }

    private static ClassNode fresh(String name) {
        ClassNode node=new ClassNode();node.version=V1_8;node.access=ACC_PUBLIC|ACC_SUPER;node.name=name;node.superName="java/lang/Object";
        MethodNode constructor=new MethodNode(ACC_PUBLIC,"<init>","()V",null,null);constructor.instructions.add(new VarInsnNode(ALOAD,0));constructor.instructions.add(new MethodInsnNode(INVOKESPECIAL,"java/lang/Object","<init>","()V",false));constructor.instructions.add(new InsnNode(RETURN));node.methods.add(constructor);return node;
    }
    private static Class<?> define(ClassNode node) {ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);node.accept(writer);return new FixtureLoader().define(node.name.replace('/','.'),writer.toByteArray());}
    private static final class FixtureLoader extends ClassLoader {FixtureLoader(){super(ViaOffhandRuntimeCompatibilityCheck.class.getClassLoader());}Class<?> define(String name,byte[] bytes){return defineClass(name,bytes,0,bytes.length);}}
    public static void record(String name) {calls.add(name);}
    private static String eraseObjects(String descriptor) {return descriptor.replaceAll("L[^;]+;","Ljava/lang/Object;");}
    private static Unsafe unsafe()throws Exception {Field field=Unsafe.class.getDeclaredField("theUnsafe");field.setAccessible(true);return (Unsafe)field.get(null);}
    private static void set(Object instance,Class<?> owner,String name,Object value)throws Exception {Field field=owner.getDeclaredField(name);field.setAccessible(true);field.set(instance,value);}
    private static ClassNode read(ZipFile zip,String entry)throws Exception {ZipEntry found=zip.getEntry(entry);if(found==null)throw new AssertionError("Missing fixture class: "+entry);ClassNode node=new ClassNode();new ClassReader(bytes(zip.getInputStream(found))).accept(node,0);return node;}
    private static ClassNode readProduction(String path,String entry)throws Exception {File source=new File(path);if(source.isDirectory()){ClassNode node=new ClassNode();new ClassReader(Files.readAllBytes(source.toPath().resolve(entry+".class"))).accept(node,0);return node;}try(ZipFile zip=new ZipFile(source)){return read(zip,entry+".class");}}
    private static byte[] bytes(InputStream input)throws IOException {try(InputStream stream=input;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buffer=new byte[8192];for(int length;(length=stream.read(buffer))!=-1;)out.write(buffer,0,length);return out.toByteArray();}}
    private static MethodNode method(ClassNode node,String name) {if(name==null)throw new AssertionError("Missing mapping");String[] exact=name.split("\\|",2);for(Object candidate:node.methods){MethodNode method=(MethodNode)candidate;if(method.name.equals(exact[0])&&(exact.length==1||method.desc.equals(exact[1])))return method;}throw new AssertionError("Missing "+node.name+"."+name);}
    private static FieldNode field(ClassNode node,String name) {for(Object candidate:node.fields){FieldNode field=(FieldNode)candidate;if(field.name.equals(name))return field;}throw new AssertionError("Missing field "+node.name+"."+name);}
    private static AnnotationNode annotation(MethodNode method,String descriptor) {AnnotationNode result=annotationOrNull(method,descriptor);if(result==null)throw new AssertionError("Missing annotation on "+method.name);return result;}
    private static AnnotationNode annotationOrNull(MethodNode method,String descriptor) {if(method.visibleAnnotations!=null)for(Object candidate:method.visibleAnnotations){AnnotationNode annotation=(AnnotationNode)candidate;if(annotation.desc.equals(descriptor))return annotation;}return null;}
    private static Object value(AnnotationNode annotation,String key) {if(annotation.values!=null)for(int i=0;i<annotation.values.size();i+=2)if(key.equals(annotation.values.get(i)))return annotation.values.get(i+1);return null;}
    private static AnnotationNode point(AnnotationNode injection) {Object at=value(injection,"at");return (AnnotationNode)((List<?>)at).get(0);}
    private static Map<String,Mapping> readMappings(Path path)throws IOException {Map<String,Mapping> result=new HashMap<String,Mapping>();Mapping current=null;for(String line:Files.readAllLines(path,StandardCharsets.UTF_8)){String[] parts=line.split("\t");if(parts.length>=4&&parts[0].equals("c")){current=new Mapping(parts[1]);result.put(parts[3],current);}else if(current!=null&&parts.length>=6&&parts[1].equals("m")){if(!current.methods.containsKey(parts[5]))current.methods.put(parts[5],parts[3]+"|"+parts[2]);}else if(current!=null&&parts.length>=6&&parts[1].equals("f"))current.fields.put(parts[5],parts[3]);}return result;}
    private static final class Mapping {final String official;final Map<String,String> methods=new HashMap<String,String>(),fields=new HashMap<String,String>();Mapping(String official){this.official=official;}}
    private static void require(boolean condition,String message) {assertions++;if(!condition)throw new AssertionError(message);}
}
