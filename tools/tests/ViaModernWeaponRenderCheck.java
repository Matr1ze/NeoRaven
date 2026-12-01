package xyz.daikirai.via.modern;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.*;
import java.security.Permission;
import java.util.*;
import javax.imageio.ImageIO;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.resources.model.*;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.*;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;
import sun.misc.Unsafe;

/** Offline real-stack regression for shield resource geometry and all crossbow use states. */
public final class ViaModernWeaponRenderCheck {
    private static int assertions;
    public static void main(String[] args) throws Exception {
        int exit=0;
        try { run(Paths.get(args[0])); } catch(Throwable failure) {failure.printStackTrace();exit=1;}
        System.exit(exit);
    }
    private static void run(Path repository) throws Exception {
        System.setSecurityManager(new SecurityManager(){public void checkPermission(Permission p){}
            public void checkConnect(String h,int p){throw new SecurityException("No sockets");}
            public void checkListen(int p){throw new SecurityException("No listeners");}});
        Field registered=Bootstrap.class.getDeclaredField("alreadyRegistered");registered.setAccessible(true);registered.setBoolean(null,true);
        net.minecraft.block.Block.registerBlocks();net.minecraft.item.Item.registerItems();
        ItemStack bow=new ItemStack(Items.bow);NBTTagCompound tag=new NBTTagCompound();tag.setInteger("VB|Protocol1_14To1_13_2|id",856);bow.setTagCompound(tag);
        require(ViaModernItemUsePhysics.isCrossbow(bow),"Uses real crossbow substitute and reversible source identity");
        require(ViaModernItemModels.crossbowVariant(bow,0).equals("crossbow"),"Idle crossbow remains idle");
        for(int ticks=1;ticks<=100;ticks++)require(ViaModernItemModels.crossbowVariant(bow,ticks).equals(ticks>=25?"crossbow_pulling_2":ticks>=15?"crossbow_pulling_1":"crossbow_pulling_0"),"Normal 25-tick crossbow charge stage at "+ticks);
        NBTTagList enchants=new NBTTagList();NBTTagCompound enchant=new NBTTagCompound();enchant.setString("id","minecraft:quick_charge");enchant.setShort("lvl",(short)3);enchants.appendTag(enchant);tag.setTag("VB|Protocol1_14To1_13_2|Enchantments",enchants);
        require(ViaModernItemModels.crossbowVariant(bow,6).equals("crossbow_pulling_1"),"Backed-up Quick Charge advances draw at native fraction");
        require(ViaModernItemModels.crossbowVariant(bow,10).equals("crossbow_pulling_2"),"Quick Charge III finishes in 10 ticks");
        tag.setBoolean("Charged",true);require(ViaModernItemModels.crossbowVariant(bow,60).equals("crossbow_arrow"),"Loaded crossbow never returns to draw pose");
        NBTTagList projectiles=new NBTTagList();NBTTagCompound rocket=new NBTTagCompound();rocket.setString("id","minecraft:firework_rocket");projectiles.appendTag(rocket);tag.setTag("ChargedProjectiles",projectiles);
        require(ViaModernItemModels.crossbowVariant(bow,0).equals("crossbow_firework"),"Firework projectile has its own charged model");
        tag.removeTag("ChargedProjectiles");tag.setBoolean("Charged",false);
        Player player=(Player)unsafe().allocateInstance(Player.class);player.use=bow;player.remaining=71980;
        require(ViaModernItemModels.activeUseTicks(player,bow)==20,"Main-hand model uses actual active stack duration");
        require(ViaModernItemModels.activeUseTicks(player,bow.copy())==0,"Other item sharing source identity does not inherit draw");
        require(ViaModernItemModels.activeUseTicks(null,bow)==0,"No player implies no invented use state");
        ItemStack other=new ItemStack(Items.apple);ViaOffhandState.set(player,other);ViaOffhandState.begin(player,72000);
        player.use=bow;player.remaining=71980;
        require(ViaModernItemModels.activeUseTicks(player,bow)==0,"Using opposite hand cannot animate main crossbow");
        ViaOffhandState.stop(player);ViaOffhandState.set(player,bow);ViaOffhandState.begin(player,71980);
        require(ViaModernItemModels.activeUseTicks(player,bow)==20,"Offhand crossbow uses actual offhand draw count");
        FakeManager manager=(FakeManager)unsafe().allocateInstance(FakeManager.class);manager.model=model();manager.missing=model();IBakedModel nativeModel=model();
        require(ViaModernItemModels.selectEntityModel(bow,player,manager,nativeModel)==manager.model,"Entity selector resolves modern model instead of native bow");
        require(manager.requested.toString().equals("boop:modern/crossbow_pulling_2#inventory"),"Quick Charge model reaches actual model manager");
        manager.model=manager.missing;require(ViaModernItemModels.selectEntityModel(bow,player,manager,nativeModel)==nativeModel,"Missing optional model preserves safe native fallback");
        ViaOffhandState.stop(player);ViaOffhandState.clear();
        Path resource=repository.resolve("src/main/resources/assets/boop/textures/entity/shield_base_nopattern.png");
        require(ImageIO.read(resource.toFile()).getWidth()==64&&ImageIO.read(resource.toFile()).getHeight()==64,"Shield texture matches Unfair 64x64 model UVs");
        shieldHandTransforms(repository);
        for(String variant:new String[]{"crossbow_standby","crossbow_pulling_0","crossbow_pulling_1","crossbow_pulling_2","crossbow_arrow","crossbow_firework"}) {
            Path modelPath=repository.resolve("src/main/resources/assets/boop/models/item/modern/"+variant+".json");
            JsonObject modelJson=new JsonParser().parse(new String(Files.readAllBytes(modelPath),java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            String textureName=modelJson.getAsJsonObject("textures").get("layer0").getAsString();
            int namespace=textureName.indexOf(':');
            Path texturePath=repository.resolve("src/main/resources/assets/"+textureName.substring(0,namespace)
                    +"/textures/"+textureName.substring(namespace+1)+".png");
            require(Files.isRegularFile(modelPath)&&Files.isRegularFile(texturePath)&&ImageIO.read(texturePath.toFile())!=null,"Crossbow state has a shipped readable model and texture: "+variant);
        }
        Path unfair=Paths.get("D:/项目/Unfair-master/src/main/resources/assets/minecraft/textures/entity/shield_base_nopattern.png");
        if(Files.exists(unfair))require(Arrays.equals(Files.readAllBytes(resource),Files.readAllBytes(unfair)),"Shipped shield texture exactly matches requested local Unfair source");
        ClassNode renderer=read("xyz/daikirai/mixin/via/client/MixinRenderItemModernVia");
        for(String method:new String[]{"boop$crossbowUseModel","boop$unfairShieldGui","boop$unfairShieldModel"}){
            MethodNode hook=method(renderer,method);AnnotationNode inject=hook.visibleAnnotations.get(0);
            require("HEAD".equals(value((AnnotationNode)((List<?>)value(inject,"at")).get(0),"value")),"Special renderer owns native entry before proxy branch: "+method);
        }
        ClassNode geometry=read("xyz/daikirai/via/modern/ViaModernShieldRenderer$ModelShield");int boxes=0;
        for(AbstractInsnNode insn:method(geometry,"<init>").instructions.toArray())if(insn instanceof MethodInsnNode&&((MethodInsnNode)insn).name.equals("addBox"))boxes++;
        require(boxes==2,"Actual special renderer contains Unfair plate and handle rather than banner geometry");
        System.out.println("PASS ViaModernWeaponRenderCheck ("+assertions+" assertions; no sockets opened)");
    }
    private static void shieldHandTransforms(Path repository) throws Exception {
        require(ViaModernShieldRenderer.firstPersonTranslationX(false,false)==-10F
                        &&ViaModernShieldRenderer.firstPersonTranslationX(true,false)==10F,
                "26.3 unblocked shield translations mirror the left hand instead of pushing both shields to one side");
        require(ViaModernShieldRenderer.firstPersonTranslationX(false,true)==-15F
                        &&ViaModernShieldRenderer.firstPersonTranslationX(true,true)==5F,
                "26.3 blocking shield translations mirror the left hand instead of pushing both shields to one side");
        Path path=repository.resolve("src/main/resources/assets/boop/models/item/modern/shield.json");
        JsonObject display=new JsonParser().parse(new String(Files.readAllBytes(path),java.nio.charset.StandardCharsets.UTF_8))
                .getAsJsonObject().getAsJsonObject("display");
        JsonObject gui=display.getAsJsonObject("gui");
        require(gui.getAsJsonArray("rotation").get(0).getAsFloat()==15F
                        &&gui.getAsJsonArray("rotation").get(1).getAsFloat()==-25F
                        &&gui.getAsJsonArray("rotation").get(2).getAsFloat()==-5F
                        &&gui.getAsJsonArray("translation").get(0).getAsFloat()==2F
                        &&gui.getAsJsonArray("translation").get(1).getAsFloat()==3F
                        &&gui.getAsJsonArray("scale").get(0).getAsFloat()==.65F,
                "Inventory and hotbar shield icon retain the 26.3 GUI model transform");
    }
    public static final class Player extends EntityPlayerSP {
        ItemStack use;int remaining;public Player(){super(null,null,null,null);}
        public ItemStack getItemInUse(){return use;}public int getItemInUseCount(){return remaining;}
        public boolean isUsingItem(){return use!=null;}public void setItemInUse(ItemStack stack,int count){use=stack;remaining=count;}
        public void clearItemInUse(){use=null;remaining=0;}
    }
    public static final class FakeManager extends ModelManager {
        IBakedModel model,missing;ModelResourceLocation requested;public FakeManager(){super(null);}
        public IBakedModel getModel(ModelResourceLocation location){requested=location;return model;}
        public IBakedModel getMissingModel(){return missing;}
    }
    private static IBakedModel model(){return(IBakedModel)Proxy.newProxyInstance(ViaModernWeaponRenderCheck.class.getClassLoader(),new Class[]{IBakedModel.class},(proxy,method,args)->{
        if(method.getReturnType()==boolean.class)return false;if(List.class.isAssignableFrom(method.getReturnType()))return Collections.emptyList();return null;});}
    private static Object value(AnnotationNode a,String key){for(int i=0;i<a.values.size();i+=2)if(a.values.get(i).equals(key))return a.values.get(i+1);throw new AssertionError(key);}
    private static ClassNode read(String name)throws Exception{try(InputStream in=ViaModernWeaponRenderCheck.class.getClassLoader().getResourceAsStream(name+".class")){ClassNode node=new ClassNode();new ClassReader(in).accept(node,0);return node;}}
    private static MethodNode method(ClassNode node,String name){for(Object method:node.methods)if(((MethodNode)method).name.equals(name))return(MethodNode)method;throw new AssertionError(name);}
    private static Unsafe unsafe()throws Exception{Field field=Unsafe.class.getDeclaredField("theUnsafe");field.setAccessible(true);return(Unsafe)field.get(null);}
    private static void require(boolean condition,String message){assertions++;if(!condition)throw new AssertionError(message);}
}
