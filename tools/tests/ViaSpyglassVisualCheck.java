package xyz.daikirai.via.modern;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.Reader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.Permission;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;
import sun.misc.Unsafe;

/** Production camera handlers and scope geometry, without constructing a game or calling OpenGL. */
public final class ViaSpyglassVisualCheck {
    private static final String VISUAL="xyz/daikirai/via/modern/ViaSpyglass";
    private static final String CAMERA="xyz/daikirai/mixin/via/client/MixinEntityRendererSpyglassVia";
    private static final String HUD="xyz/daikirai/mixin/via/client/MixinGuiIngameSpyglassVia";
    private static final String RUNTIME="xyz/daikirai/via/modern/SpyglassVisualReplay";
    private static final String SELECTOR="xyz/daikirai/via/modern/ViaSpyglassVisualCheck$Selector";
    private static int assertions;

    public static void main(String[] args) throws Exception {
        System.setSecurityManager(new SecurityManager(){
            @Override public void checkPermission(Permission permission){ }
            @Override public void checkConnect(String host,int port){throw new SecurityException("No sockets");}
            @Override public void checkListen(int port){throw new SecurityException("No listeners");}
            @Override public void checkAccept(String host,int port){throw new SecurityException("No accept");}
        });
        anchors();
        configuration(args.length==0?".":args[0]);
        Class<?> runtime=replayClass();
        geometry(runtime);
        camera(runtime);
        System.out.println("PASS ViaSpyglassVisualCheck ("+assertions+" assertions; exact native anchors, production camera replay, first-person gates, scope bounds/animation; no game/display/socket started)");
    }

    private static void anchors() throws Exception {
        ClassNode renderer=read("net/minecraft/client/renderer/EntityRenderer");
        MethodNode camera=method(renderer,"updateCameraAndRender","(FJ)V");
        int sensitivityConstants=0;
        for(AbstractInsnNode insn:camera.instructions.toArray())if(insn instanceof LdcInsnNode&&Float.valueOf(8F).equals(((LdcInsnNode)insn).cst))sensitivityConstants++;
        require(sensitivityConstants==1,"The real updateCameraAndRender has exactly one 8F mouse-sensitivity factor");
        require(calls(method(renderer,"updateFovModifierHand","()V"),"net/minecraft/client/entity/AbstractClientPlayer","getFovModifier","()F")==1,
                "FOV redirect resolves exactly one native movement-modifier call");
        ClassNode forge=read("net/minecraftforge/client/GuiIngameForge");
        require(method(forge,"renderHelmet","(Lnet/minecraft/client/gui/ScaledResolution;F)V")!=null,"Helmet hook matches the actual Forge descriptor");
        require(method(forge,"renderCrosshairs","(II)V")!=null,"Original Forge crosshair descriptor remains available");
        MethodNode overlay=method(forge,"renderGameOverlay","(F)V");
        require(calls(overlay,"net/minecraftforge/client/GuiIngameForge","renderHelmet","(Lnet/minecraft/client/gui/ScaledResolution;F)V")==1,
                "Forge's real overlay contains one helmet-layer dispatch");
        require(calls(overlay,"net/minecraftforge/client/GuiIngameForge","renderCrosshairs","(II)V")==1,
                "Forge's real overlay contains one crosshair-layer dispatch");
        ClassNode mixin=read(CAMERA);
        AnnotationNode fov=annotation(method(mixin,"boop$spyglassFov",null),"Redirect");
        require("updateFovModifierHand".equals(first(value(fov,"method"))),"FOV mixin targets the movement modifier update");
        require(Integer.valueOf(1).equals(value(fov,"require"))&&Integer.valueOf(1).equals(value(fov,"allow")),"FOV injector fails closed if its unique target drifts");
        AnnotationNode sensitivity=annotation(method(mixin,"boop$spyglassSensitivity",null),"ModifyConstant");
        require("updateCameraAndRender".equals(first(value(sensitivity,"method"))),"Sensitivity mixin targets the native mouse-input method");
        require(Integer.valueOf(1).equals(value(sensitivity,"require"))&&Integer.valueOf(1).equals(value(sensitivity,"allow")),"Sensitivity injector verifies its exact native constant");
        require(calls(method(mixin,"boop$spyglassFrame",null),VISUAL,"beginFrame","(Lnet/minecraft/client/Minecraft;)V")==1,
                "One frame callback advances the production animation once");
        ClassNode hud=read(HUD);
        for(Object value:hud.methods){
            MethodNode handler=(MethodNode)value;
            if(handler.visibleAnnotations==null)continue;
            for(Object raw:handler.visibleAnnotations){
                AnnotationNode annotation=(AnnotationNode)raw;
                require(!"renderCrosshairs".equals(first(value(annotation,"method"))),"Spyglass HUD preserves the official vanilla crosshair instead of canceling it");
            }
        }
        MethodNode render=method(read(VISUAL),"render","(Lnet/minecraft/client/gui/ScaledResolution;)V");
        int hideGui=-1,firstGl=-1,index=0;
        for(AbstractInsnNode insn:render.instructions.toArray()){
            if(insn instanceof FieldInsnNode&&((FieldInsnNode)insn).owner.equals("net/minecraft/client/settings/GameSettings")&&((FieldInsnNode)insn).name.equals("hideGUI"))hideGui=index;
            if(firstGl<0&&insn instanceof MethodInsnNode&&((MethodInsnNode)insn).owner.startsWith("org/lwjgl/opengl/"))firstGl=index;
            index++;
        }
        require(hideGui>=0&&firstGl>hideGui,"F1/hideGUI is checked before any scope GL call even if Forge dispatches the helmet layer");
        MethodNode hand=method(read("xyz/daikirai/mixin/via/client/MixinItemRendererOffhandVia"),"boop$renderUnfairMainShield",null);
        require(calls(hand,VISUAL,"firstPerson","(Lnet/minecraft/client/Minecraft;)Z")==1,
                "The existing cancellable first-person hand renderer consults scope state");
    }

    private static void configuration(String root) throws Exception {
        JsonObject config;
        try(Reader reader=Files.newBufferedReader(Paths.get(root,"src/main/resources/clickgui.mixins.json"),StandardCharsets.UTF_8)){
            config=new JsonParser().parse(reader).getAsJsonObject();
        }
        JsonArray client=config.getAsJsonArray("client");
        for(String name:new String[]{"via.client.MixinEntityRendererSpyglassVia","via.client.MixinGuiIngameSpyglassVia"}){
            int count=0;for(JsonElement element:client)if(name.equals(element.getAsString()))count++;
            require(count==1,"Mixin config registers "+name+" exactly once");
        }
        require(!config.has("plugin"), "NeoRaven uses its native Mixin config without Boop optional-mod gates");
    }

    /** Keep production branching and arithmetic; substitute only connection and item-identity boundaries. */
    private static Class<?> replayClass() throws Exception {
        ClassNode target=new ClassNode();target.version=Opcodes.V1_8;target.access=Opcodes.ACC_PUBLIC|Opcodes.ACC_SUPER;
        target.name=RUNTIME;target.superName="java/lang/Object";
        target.fields.add(new FieldNode(Opcodes.ACC_PUBLIC,"mc","Lnet/minecraft/client/Minecraft;",null,null));
        for(Object value:read(VISUAL).methods){
            MethodNode method=(MethodNode)value;
            if(!(method.name.equals("firstPerson")||method.name.equals("bounds")||method.name.equals("animateScale")))continue;
            method.access=Opcodes.ACC_PUBLIC|Opcodes.ACC_STATIC;
            for(AbstractInsnNode insn:method.instructions.toArray()){
                if(insn instanceof MethodInsnNode){MethodInsnNode call=(MethodInsnNode)insn;
                    if(call.owner.equals("xyz/daikirai/via/modern/ViaOffhandBridge")||call.owner.equals("xyz/daikirai/via/modern/ViaOffhandState")||call.owner.equals("xyz/daikirai/via/modern/ViaModernItemUsePhysics"))call.owner=SELECTOR;
                }
                if(insn instanceof FrameNode)method.instructions.remove(insn);
            }
            target.methods.add(method);
        }
        for(Object value:read(CAMERA).methods){
            MethodNode method=(MethodNode)value;
            if(!(method.name.equals("boop$spyglassFov")||method.name.equals("boop$spyglassSensitivity")))continue;
            method.access=Opcodes.ACC_PUBLIC;method.visibleAnnotations=method.invisibleAnnotations=null;
            for(AbstractInsnNode insn:method.instructions.toArray()){
                if(insn instanceof FieldInsnNode&&((FieldInsnNode)insn).owner.equals(CAMERA))((FieldInsnNode)insn).owner=RUNTIME;
                if(insn instanceof MethodInsnNode&&((MethodInsnNode)insn).owner.equals(VISUAL))((MethodInsnNode)insn).owner=RUNTIME;
                if(insn instanceof FrameNode)method.instructions.remove(insn);
            }
            target.methods.add(method);
        }
        ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_FRAMES|ClassWriter.COMPUTE_MAXS);target.accept(writer);
        return new ClassLoader(ViaSpyglassVisualCheck.class.getClassLoader()){
            Class<?> define(byte[] bytes){return defineClass(null,bytes,0,bytes.length);}
        }.define(writer.toByteArray());
    }

    private static void geometry(Class<?> runtime) throws Exception {
        Method bounds=runtime.getMethod("bounds",int.class,int.class,float.class);
        for(int[] screen:new int[][]{{1920,1080},{1080,1920},{854,480},{321,241},{1,1},{0,0}})for(float scale:new float[]{.5F,.75F,1F,1.125F}){
            int[] b=(int[])bounds.invoke(null,screen[0],screen[1],scale);
            int size=(int)(Math.min(screen[0],screen[1])*scale);
            require(b.length==4&&b[2]-b[0]==size&&b[3]-b[1]==size,"Landscape/portrait/odd-sized scope is a square");
            require(Math.abs((screen[0]-b[2])-b[0])<=1&&Math.abs((screen[1]-b[3])-b[1])<=1,"Scope stays centered to the nearest integer pixel");
        }
        int[] wide=(int[])bounds.invoke(null,1920,1080,1.125F);
        require(wide[0]>0&&wide[1]<0&&wide[2]<1920&&wide[3]>1080,"Final widescreen scope crops past the short edge and leaves only side bars");
        Method animate=runtime.getMethod("animateScale",float.class,float.class,boolean.class);
        close((Float)animate.invoke(null,.5F,0F,true),.5F,"Zero elapsed time preserves the initial scope");
        close((Float)animate.invoke(null,.5F,1F,true),.8125F,"One tick uses the official half-tick interpolation fraction");
        close((Float)animate.invoke(null,.5F,2F,true),1.125F,"Two elapsed ticks reach the official target scale");
        close((Float)animate.invoke(null,.5F,Float.POSITIVE_INFINITY,true),1.125F,"Large frame gap clamps interpolation without overshoot");
        for(float delta:new float[]{Float.NaN,-1F,Float.NEGATIVE_INFINITY})close((Float)animate.invoke(null,.75F,delta,true),.75F,"Invalid negative/NaN frame time cannot reverse scope animation");
        for(float initial:new float[]{Float.NaN,Float.POSITIVE_INFINITY,Float.NEGATIVE_INFINITY})close((Float)animate.invoke(null,initial,0F,true),.5F,"Nonfinite persisted animation scale safely resets");
        for(float initial:new float[]{.5F,.9F,1.125F,Float.NaN})close((Float)animate.invoke(null,initial,1F,false),.5F,"Release always resets the next scope animation");
        float scale=.5F;
        for(int frame=0;frame<120;frame++){
            float next=(Float)animate.invoke(null,scale,1F/3F,true);
            require(next>=scale&&next<=1.125F,"Normal frame cadence approaches target monotonically");scale=next;
        }
        require(scale>1.124F,"Normal frame cadence converges to the official target");
    }

    private static void camera(Class<?> runtime) throws Exception {
        Minecraft mc=(Minecraft)unsafe().allocateInstance(Minecraft.class);
        mc.gameSettings=(GameSettings)unsafe().allocateInstance(GameSettings.class);
        net.minecraft.client.multiplayer.WorldClient world=(net.minecraft.client.multiplayer.WorldClient)unsafe().allocateInstance(net.minecraft.client.multiplayer.WorldClient.class);
        mc.theWorld=world;
        Player player=(Player)unsafe().allocateInstance(Player.class);mc.thePlayer=player;
        Field view=Minecraft.class.getDeclaredField("renderViewEntity");view.setAccessible(true);view.set(mc,player);
        ItemStack item=(ItemStack)unsafe().allocateInstance(ItemStack.class);
        ItemStack other=(ItemStack)unsafe().allocateInstance(ItemStack.class);
        Selector.spyglass=item;Selector.modern=true;Selector.equivalent=false;Selector.offhandUsing=false;Selector.offhand=null;
        player.use=item;player.held=item;
        Object renderer=unsafe().allocateInstance(runtime);runtime.getField("mc").set(renderer,mc);
        Method first=runtime.getMethod("firstPerson",Minecraft.class);
        Method fov=runtime.getMethod("boop$spyglassFov",AbstractClientPlayer.class);
        Method sensitivity=runtime.getMethod("boop$spyglassSensitivity",float.class);
        require((Boolean)first.invoke(null,mc),"Living local first-person player using a confirmed modern spyglass scopes");
        mc.gameSettings.hideGUI=true;require((Boolean)first.invoke(null,mc),"F1 hides the HUD without changing the actual scope FOV/input state");mc.gameSettings.hideGUI=false;
        for(boolean modern:new boolean[]{false,true})for(boolean smooth:new boolean[]{false,true})for(int perspective:new int[]{0,1,2}){
            Selector.modern=modern;mc.gameSettings.smoothCamera=smooth;mc.gameSettings.thirdPersonView=perspective;
            boolean scoping=modern&&perspective==0;player.fovReads=0;
            close((Float)fov.invoke(renderer,player),scoping?.1F:.73F,"Only the actual first-person modern scope substitutes FOV");
            require(player.fovReads==(scoping?0:1),"Unscoped branch evaluates the original movement FOV exactly once");
            close((Float)sensitivity.invoke(renderer,8F),scoping&&!smooth?1F:8F,"Spyglass reduces native mouse factor only outside smooth-camera mode");
        }
        Selector.modern=true;mc.gameSettings.smoothCamera=false;mc.gameSettings.thirdPersonView=0;
        player.isDead=true;require(!(Boolean)first.invoke(null,mc),"Dead player cannot leave a stale scope active");player.isDead=false;
        player.spectator=true;require(!(Boolean)first.invoke(null,mc),"Spectators cannot scope from a stale held-use flag");player.spectator=false;
        player.use=null;require(!(Boolean)first.invoke(null,mc),"Release clears scoping on the current frame");player.use=item;
        player.use=other;player.held=other;require(!(Boolean)first.invoke(null,mc),"An ordinary held item cannot inherit a previous spyglass's active view");player.use=item;player.held=item;
        player.held=other;require(!(Boolean)first.invoke(null,mc),"Switching the selected main-hand source ends scoping immediately");
        Selector.equivalent=true;require((Boolean)first.invoke(null,mc),"Equivalent server-confirmed slot replacement preserves active scoping");Selector.equivalent=false;
        Selector.offhandUsing=true;Selector.offhand=item;require((Boolean)first.invoke(null,mc),"Active offhand spyglass ignores the unrelated main-hand stack");
        Selector.offhand=other;require(!(Boolean)first.invoke(null,mc),"Changed offhand source cannot retain old scope state");
        Selector.offhandUsing=false;Selector.offhand=null;player.held=item;
        view.set(mc,null);require(!(Boolean)first.invoke(null,mc),"Detached render-view camera does not inherit the local scope");view.set(mc,player);
        mc.theWorld=null;require(!(Boolean)first.invoke(null,mc),"World unload ends active scope");
        require(!(Boolean)first.invoke(null,new Object[]{null}),"Missing client is a safe inactive scope");
        mc.theWorld=world;mc.thePlayer=null;require(!(Boolean)first.invoke(null,mc),"Missing player is a safe inactive scope");
    }

    public static final class Selector {
        static boolean modern,offhandUsing,equivalent;
        static ItemStack spyglass,offhand;
        public static boolean active(){return modern;}
        public static boolean using(EntityPlayer player){return offhandUsing;}
        public static ItemStack get(EntityPlayer player){return offhand;}
        public static boolean isSpyglass(ItemStack stack){return stack==spyglass&&stack!=null;}
        public static boolean sameSourceItem(ItemStack first,ItemStack second){return first!=null&&second!=null&&(first==second||equivalent);}
    }

    public static class Player extends EntityPlayerSP {
        ItemStack use,held;boolean spectator;int fovReads;
        public Player(){super(null,null,null,null);}
        @Override public boolean isSpectator(){return spectator;}
        @Override public boolean isUsingItem(){return use!=null;}
        @Override public ItemStack getItemInUse(){return use;}
        @Override public ItemStack getHeldItem(){return held;}
        @Override public float getFovModifier(){fovReads++;return .73F;}
    }

    private static ClassNode read(String name) throws Exception {
        InputStream input=ViaSpyglassVisualCheck.class.getClassLoader().getResourceAsStream(name+".class");
        if(input==null)throw new AssertionError("Missing class resource "+name);
        try{ClassNode node=new ClassNode();new ClassReader(input).accept(node,0);return node;}finally{input.close();}
    }
    private static MethodNode method(ClassNode node,String name,String descriptor){
        for(Object value:node.methods){MethodNode method=(MethodNode)value;if(method.name.equals(name)&&(descriptor==null||method.desc.equals(descriptor)))return method;}
        throw new AssertionError("Missing exact method "+node.name+"."+name+descriptor);
    }
    private static int calls(MethodNode method,String owner,String name,String descriptor){int count=0;for(AbstractInsnNode insn:method.instructions.toArray())if(insn instanceof MethodInsnNode){MethodInsnNode call=(MethodInsnNode)insn;if(call.owner.equals(owner)&&call.name.equals(name)&&call.desc.equals(descriptor))count++;}return count;}
    private static AnnotationNode annotation(MethodNode method,String suffix){if(method.visibleAnnotations!=null)for(Object value:method.visibleAnnotations){AnnotationNode annotation=(AnnotationNode)value;if(annotation.desc.endsWith("/"+suffix+";"))return annotation;}throw new AssertionError("Missing "+suffix+" annotation on "+method.name);}
    private static Object value(AnnotationNode annotation,String name){if(annotation.values!=null)for(int i=0;i<annotation.values.size();i+=2)if(name.equals(annotation.values.get(i)))return annotation.values.get(i+1);return null;}
    private static Object first(Object value){return value instanceof java.util.List?((java.util.List<?>)value).get(0):value;}
    private static Unsafe unsafe() throws Exception{Field field=Unsafe.class.getDeclaredField("theUnsafe");field.setAccessible(true);return(Unsafe)field.get(null);}
    private static void close(float actual,float expected,String message){require(Math.abs(actual-expected)<.00001F,message+": "+actual+" != "+expected);}
    private static void require(boolean condition,String message){assertions++;if(!condition)throw new AssertionError(message);}
}
