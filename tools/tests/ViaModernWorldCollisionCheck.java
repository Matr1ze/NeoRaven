package xyz.daikirai.via.modern;

import com.google.gson.*;
import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.security.Permission;
import java.util.*;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import sun.misc.Unsafe;

/** Replays the source shape catalog through production queries, with official positional fixtures. */
public final class ViaModernWorldCollisionCheck {
    private static int assertions;
    private static JsonObject catalog;
    public static void main(String[] args)throws Exception{
        System.setSecurityManager(new SecurityManager(){@Override public void checkPermission(Permission p){}@Override public void checkConnect(String h,int p){throw new SecurityException("No sockets");}@Override public void checkListen(int p){throw new SecurityException("No sockets");}});
        Field registered=net.minecraft.init.Bootstrap.class.getDeclaredField("alreadyRegistered");registered.setAccessible(true);registered.setBoolean(null,true);net.minecraft.block.Block.registerBlocks();net.minecraft.item.Item.registerItems();
        try(Reader in=Files.newBufferedReader(Paths.get(args[0],"src/main/resources/assets/boop/via/collision-shapes-26.3.json"))){catalog=new JsonParser().parse(in).getAsJsonObject();}
        JsonArray states=catalog.getAsJsonArray("states"),shapes=catalog.getAsJsonArray("shapes");
        require(states.size()==35723,"Exact official state count");
        int known=0,unknown=0;BlockPos pos=new BlockPos(-19,71,33);AxisAlignedBB all=new AxisAlignedBB(-21,69,31,-16,75,36);
        for(int state=0;state<states.size();state++){
            JsonArray row=states.get(state).getAsJsonArray();List<AxisAlignedBB> result=new ArrayList<>();boolean handled=ViaModernWorldCollision.append(state,pos,all,result,null);
            require(ViaModernWorldCollision.stateName(state).equals(row.get(5).getAsString()),"Source name id="+state);
            for(int n=0;n<3;n++)require(Float.floatToIntBits(ViaModernWorldCollision.factor(state,n,-123F))==Float.floatToIntBits(row.get(n+1).getAsFloat()),"Source material factor id="+state);
            for(int n=4;n<6;n++)require(Float.floatToIntBits(ViaModernWorldCollision.factor(state,n,-123F))==Float.floatToIntBits(row.get(n+2).getAsFloat()),"Source restitution/fall-distance factor id="+state);
            if(row.get(0).getAsInt()<0){if(handled)known++;else unknown++;continue;}
            known++;require(handled,"All static states handled id="+state);
            JsonArray exact=shapes.get(row.get(0).getAsInt()).getAsJsonArray();require(result.size()==exact.size(),"Exact source union box count id="+state);
            double[] shift=row.get(4).getAsFloat()==0?new double[3]:ViaModernWorldCollision.offset(pos.getX(),pos.getZ(),row.get(4).getAsFloat(),0);
            for(int i=0;i<result.size();i++){AxisAlignedBB box=result.get(i);double[] values={box.minX,box.minY,box.minZ,box.maxX,box.maxY,box.maxZ};for(int axis=0;axis<6;axis++)close(values[axis],exact.get(i).getAsJsonArray().get(axis).getAsDouble()+new int[]{pos.getX(),pos.getY(),pos.getZ()}[axis%3]+shift[axis%3],"Exact source coordinates id="+state);}
            List<AxisAlignedBB> absent=new ArrayList<>();require(ViaModernWorldCollision.append(state,pos,new AxisAlignedBB(200,200,200,201,201,201),absent,null)&&absent.isEmpty(),"Broad phase excludes remote geometry id="+state);
        }
        require(known==35609&&unknown==114,"Only 114 block-entity-dependent states retain fallback");
        for(JsonElement value:catalog.getAsJsonArray("offsetFixtures")){JsonArray r=value.getAsJsonArray();double[] actual=ViaModernWorldCollision.offset(r.get(1).getAsInt(),r.get(2).getAsInt(),r.get(0).getAsFloat(),0);close(actual[0],r.get(3).getAsDouble(),"Executed official X offset fixture");close(actual[2],r.get(4).getAsDouble(),"Executed official Z offset fixture");}
        require(!ViaModernWorldCollision.append(-1,pos,all,new ArrayList<AxisAlignedBB>(),null),"Unknown sentinel retains native collision");
        require(!ViaModernWorldCollision.append(65535,pos,all,new ArrayList<AxisAlignedBB>(),null),"Unobserved cells retain native collision");
        require(ViaModernWorldCollision.factor(-1,0,.8F)==.8F,"Unknown material retains native friction");
        require(!ViaModernWorldCollision.active(null),"Null world inactive");
        contexts();landing();targets();
        System.out.println("PASS ViaModernWorldCollisionCheck ("+assertions+" assertions; "+known+" source states, "+unknown+" explicit block-entity fallbacks; no sockets or OpenGL)");
    }
    private static void contexts()throws Exception{
        Field unsafeField=Unsafe.class.getDeclaredField("theUnsafe");unsafeField.setAccessible(true);Unsafe unsafe=(Unsafe)unsafeField.get(null);Player player=(Player)unsafe.allocateInstance(Player.class);
        BlockPos pos=new BlockPos(0,64,0);AxisAlignedBB all=new AxisAlignedBB(-1,63,-1,2,67,2);
        int scaffold=find("scaffolding",true),powder=find("powder_snow",false);List<AxisAlignedBB> out=new ArrayList<>();
        player.setEntityBoundingBox(new AxisAlignedBB(.2,65,.2,.8,66.8,.8));
        require(ViaModernWorldCollision.append(scaffold,pos,all,out,player)&&out.size()==catalog.getAsJsonObject("contextShapes").getAsJsonArray("SHAPE_STABLE").size(),"Scaffold top and four legs above platform");
        player.sneak=true;out.clear();require(ViaModernWorldCollision.append(scaffold,pos,all,out,player)&&out.size()==1&&out.get(0).maxY==64.125,"Sneaking through top uses lower plate");
        player.setEntityBoundingBox(new AxisAlignedBB(.2,63.5,.2,.8,65.3,.8));out.clear();require(ViaModernWorldCollision.append(scaffold,pos,all,out,player)&&out.isEmpty(),"Scaffold entered from below has empty collision");
        player.sneak=false;player.setEntityBoundingBox(new AxisAlignedBB(.2,65,.2,.8,66.8,.8));out.clear();require(ViaModernWorldCollision.append(powder,pos,all,out,player)&&out.isEmpty(),"Powder snow without leather boots is passable");
        player.fallDistance=3;out.clear();require(ViaModernWorldCollision.append(powder,pos,all,out,player)&&out.size()==1,"Powder snow catches long fall");close(out.get(0).maxY,64.0+0.8999999761581421D,"Official powder fall shape float height");
        player.fallDistance=0;player.boots=new ItemStack(Items.leather_boots);out.clear();require(ViaModernWorldCollision.append(powder,pos,all,out,player)&&out.size()==1&&out.get(0).maxY==65,"Leather boots stand on powder snow");
        player.sneak=true;out.clear();require(ViaModernWorldCollision.append(powder,pos,all,out,player)&&out.isEmpty(),"Sneak descends through powder snow");
    }
    private static int find(String name,boolean bottom){for(Map.Entry<String,JsonElement> e:catalog.getAsJsonObject("dynamic").entrySet()){JsonArray row=e.getValue().getAsJsonArray();if(row.get(0).getAsString().equals(name)&&(!bottom||row.get(1).getAsJsonObject().get("bottom").getAsBoolean()&&row.get(1).getAsJsonObject().get("distance").getAsInt()>0))return Integer.parseInt(e.getKey());}throw new AssertionError(name);}
    private static void targets()throws Exception{
        ClassNode world=read("net/minecraft/world/World");for(String name:new String[]{"getCollidingBoundingBoxes","getCollisionBoxes"}){int calls=0;for(MethodNode m:world.methods)if(m.name.equals(name))for(AbstractInsnNode n:m.instructions.toArray())if(n instanceof MethodInsnNode&&((MethodInsnNode)n).owner.equals("net/minecraft/block/Block")&&((MethodInsnNode)n).name.equals("addCollisionBoxesToList"))calls++;require(calls==1,"Exact native collision query callsite "+name);}
        ClassNode living=read("net/minecraft/entity/EntityLivingBase");int jump=0;for(MethodNode m:living.methods)if(m.name.equals("getJumpUpwardsMotion")&&m.desc.equals("()F"))for(AbstractInsnNode n:m.instructions.toArray())if(n.getOpcode()==Opcodes.FRETURN)jump++;require(jump==1,"Exact jump factor injection return");
    }
    private static void landing(){
        JsonArray states=catalog.getAsJsonArray("states");int slime=-1,honey=-1,bed=-1;
        for(int i=0;i<states.size();i++){String name=ViaModernWorldCollision.stateName(i);if(name.equals("slime_block"))slime=i;else if(name.equals("honey_block"))honey=i;else if(name.equals("red_bed"))bed=i;}
        require(slime>=0&&honey>=0&&bed>=0,"Official source bounce materials present");
        require(ViaModernWorldCollision.factor(bed,4,-1)==0.75F,"Exact 26.3 bed restitution is .75f");
        for(double v:new double[]{-.081D,-.1D,-.4D,-1.8D})for(double fraction:new double[]{0,.25,.5,1}){
            double bounce=ViaModernTerrainPhysics.slimeBounce(v,v*fraction);
            close(ViaModernWorldCollision.landingVelocity(slime,v,v*fraction,true,false),bounce,"True source slime retains compensated bounce");
            close(ViaModernWorldCollision.landingVelocity(bed,v,v*fraction,true,false),bounce*(double)0.75F,"Source bed uses exact official restitution");
            close(ViaModernWorldCollision.landingVelocity(honey,v,v*fraction,true,false),0,"Honey proxy cannot inherit slime bounce");
            close(ViaModernWorldCollision.landingVelocity(bed,v,v*fraction,true,true),0,"Shift suppresses bed bounce");
            close(ViaModernWorldCollision.landingVelocity(slime,v,v*fraction,false,false),0,"Ceiling never triggers terrain bounce");
        }
    }
    private static ClassNode read(String path)throws Exception{try(InputStream in=ViaModernWorldCollisionCheck.class.getClassLoader().getResourceAsStream(path+".class")){ClassNode node=new ClassNode();new ClassReader(in).accept(node,0);return node;}}
    public static final class Player extends EntityPlayerSP{boolean sneak;ItemStack boots;private Player(){super(null,null,null,null);}@Override public boolean isSneaking(){return sneak;}@Override public ItemStack getEquipmentInSlot(int slot){return slot==1?boots:null;}}
    private static void close(double a,double b,String message){require(Math.abs(a-b)<1E-12D,message+" actual="+a+" expected="+b);}
    private static void require(boolean ok,String message){assertions++;if(!ok)throw new AssertionError(message);}
}
