package xyz.daikirai.via.modern;

import com.google.gson.*;
import java.io.*;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import org.joml.Matrix4f;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import sun.misc.Unsafe;

/** Compares production transforms with fixtures executed by the actual local 26.3 game class. */
public final class ViaModernWeaponAnimationCheck {
    private static int assertions;
    private static float maxError;
    public static void main(String[] args) throws Exception {
        Field registered=net.minecraft.init.Bootstrap.class.getDeclaredField("alreadyRegistered");
        registered.setAccessible(true);registered.setBoolean(null,true);
        net.minecraft.block.Block.registerBlocks();net.minecraft.item.Item.registerItems();
        String helper="xyz.daikirai.via.modern.ViaModernWeaponRenderer";
        ClassLoader replay=new ClassLoader(ViaModernWeaponAnimationCheck.class.getClassLoader()) {
            @Override protected Class<?> loadClass(String name, boolean resolve)throws ClassNotFoundException {
                if(!name.startsWith(helper))return super.loadClass(name,resolve);
                Class<?> loaded=findLoadedClass(name);if(loaded!=null)return loaded;
                try(InputStream stream=getParent().getResourceAsStream(name.replace('.','/')+".class")) {
                    ClassNode node=new ClassNode();new ClassReader(stream).accept(node,0);
                    for(Object value:node.methods)for(AbstractInsnNode instruction:((MethodNode)value).instructions.toArray())
                        if(instruction instanceof MethodInsnNode){MethodInsnNode call=(MethodInsnNode)instruction;
                            if(call.owner.equals("net/minecraft/client/renderer/GlStateManager"))call.owner="xyz/daikirai/via/modern/ViaModernWeaponAnimationCheck$MatrixProbe";
                        }
                    ClassWriter writer=new ClassWriter(0);node.accept(writer);
                    loaded=defineClass(name,writer.toByteArray(),0,writer.toByteArray().length);if(resolve)resolveClass(loaded);return loaded;
                }catch(IOException e){throw new ClassNotFoundException(name,e);}
            }
        };
        Class<?> renderer=replay.loadClass(helper),params=replay.loadClass(helper+"$SpearParams");
        Constructor<?> construct=params.getDeclaredConstructor(ItemStack.class,float.class);construct.setAccessible(true);
        Method use=renderer.getDeclaredMethod("firstPersonUse",int.class,params);use.setAccessible(true);
        String[] fields={"raise","start","middle","end","sway","lower","back","intensity","slow","fast"};
        JsonArray fixtures=new JsonParser().parse(new String(Files.readAllBytes(Paths.get(args[0])),StandardCharsets.UTF_8)).getAsJsonArray();
        for(JsonElement fixture:fixtures){JsonObject row=fixture.getAsJsonObject();int id=row.get("id").getAsInt();float time=row.get("ticks").getAsFloat();
            ItemStack stack=spear(id);Object value=construct.newInstance(stack,time);
            for(int i=0;i<fields.length;i++){Field field=params.getDeclaredField(fields[i]);field.setAccessible(true);
                near(field.getFloat(value),row.getAsJsonArray("params").get(i).getAsFloat(),.0005F,"Official spear use parameter "+fields[i]+" at "+id+"/"+time);}
            for(int side:new int[]{-1,1}){MatrixProbe.matrix.identity();use.invoke(null,side,value);
                float[] actual=new float[16];MatrixProbe.matrix.get(actual);JsonArray expected=row.getAsJsonArray(side<0?"left":"right");
                for(int i=0;i<16;i++)near(actual[i],expected.get(i).getAsFloat(),.001F,"Official spear hand matrix at "+id+"/"+time+"/"+side+"/"+i);
            }
        }
        hands();
        ClassNode living=read("net/minecraft/entity/EntityLivingBase");int returns=0;
        for(Object method:living.methods)if(((MethodNode)method).name.equals("getArmSwingAnimationEnd"))
            for(AbstractInsnNode insn:((MethodNode)method).instructions.toArray())if(insn.getOpcode()==Opcodes.IRETURN)returns++;
        require(returns==1,"Spear duration injects the actual single native return");
        System.out.println("PASS ViaModernWeaponAnimationCheck ("+assertions+" assertions; "+fixtures.size()+" vanilla samples; max numerical error "+maxError+")");
    }
    private static void hands()throws Exception {
        Player player=(Player)unsafe().allocateInstance(Player.class);
        player.held=new ItemStack(Items.stick);player.remaining=0;
        ViaOffhandState.clear();
        require(ViaModernWeaponRenderer.shouldRenderHand(player,true),"Ordinary items display both hands");
        ItemStack crossbow=new ItemStack(Items.bow);NBTTagCompound tag=new NBTTagCompound();tag.setInteger("VB|Protocol1_14To1_13_2|id",856);tag.setBoolean("Charged",true);crossbow.setTagCompound(tag);
        player.held=crossbow;
        require(!ViaModernWeaponRenderer.shouldRenderHand(player,true),"Loaded main crossbow hides offhand");
        require(ViaModernWeaponRenderer.shouldRenderHand(player,false),"Loaded main crossbow keeps main hand");
        tag.setBoolean("Charged",false);player.active=crossbow;player.remaining=71990;
        require(!ViaModernWeaponRenderer.shouldRenderHand(player,true),"Main crossbow charge hides offhand");
        require(ViaModernWeaponRenderer.using(player,crossbow.copy(),false),"Authoritative replacement retains the same translated weapon animation");
        near(ViaModernWeaponRenderer.elapsed(player,crossbow,false,.5F),9.5F,0F,"Partial-tick use clock matches modern remaining duration");
        player.held=new ItemStack(Items.stick);ViaOffhandState.set(player,crossbow);ViaOffhandState.begin(player,72000);
        require(ViaModernWeaponRenderer.shouldRenderHand(player,true)&&!ViaModernWeaponRenderer.shouldRenderHand(player,false),"Offhand crossbow charge hides main hand");
        ViaOffhandState.clear();player.remaining=0;player.active=null;
        for(int id=1296;id<=1302;id++)require(ViaModernItemUsePhysics.isSpear(spear(id)),"Each spear has a verified translated identity");
        require(!ViaModernWeaponRenderer.handles(new ItemStack(Items.diamond_sword)),"Ordinary sword keeps native rendering");
        NBTTagCompound backup=new NBTTagCompound(),kinetic=new NBTTagCompound();kinetic.setInteger("delay_ticks",20);backup.setTag("kinetic_weapon",kinetic);
        ItemStack custom=spear(1296);custom.getTagCompound().setTag("VB|Protocol1_21_11To1_21_9|backup",backup);
        ViaModernWeaponRenderer.SpearParams p=new ViaModernWeaponRenderer.SpearParams(custom,10F);
        near(p.raise,.5F,0F,"Custom component overrides material delay");
    }
    private static ItemStack spear(int id){
        Item[] carriers={Items.wooden_sword,Items.stone_sword,Items.iron_sword,Items.iron_sword,Items.golden_sword,Items.diamond_sword,Items.diamond_sword};
        ItemStack stack=new ItemStack(carriers[id-1296]);NBTTagCompound tag=new NBTTagCompound();tag.setInteger("VB|Protocol1_21_11To1_21_9|id",id);stack.setTagCompound(tag);return stack;
    }
    public static class MatrixProbe {
        static Matrix4f matrix=new Matrix4f();
        public static void translate(float x,float y,float z){matrix.translate(x,y,z);}
        public static void rotate(float angle,float x,float y,float z){matrix.rotate(angle*(float)Math.PI/180F,x,y,z);}
        public static void scale(float x,float y,float z){matrix.scale(x,y,z);}
    }
    public static class Player extends EntityPlayerSP {
        ItemStack held,active;int remaining;
        public Player(){super(null,null,null,null);}
        @Override public ItemStack getHeldItem(){return held;}
        @Override public ItemStack getItemInUse(){return active;}
        @Override public int getItemInUseCount(){return remaining;}
        @Override public boolean isUsingItem(){return remaining>0;}
        @Override public void setItemInUse(ItemStack stack,int duration){active=stack;remaining=duration;}
        @Override public void clearItemInUse(){active=null;remaining=0;}
    }
    private static ClassNode read(String name)throws IOException{try(InputStream in=ViaModernWeaponAnimationCheck.class.getClassLoader().getResourceAsStream(name+".class")){ClassNode node=new ClassNode();new ClassReader(in).accept(node,0);return node;}}
    private static Unsafe unsafe()throws Exception{Field field=Unsafe.class.getDeclaredField("theUnsafe");field.setAccessible(true);return(Unsafe)field.get(null);}
    private static void require(boolean pass,String message){assertions++;if(!pass)throw new AssertionError(message);}
    private static void near(float actual,float expected,float epsilon,String message){maxError=Math.max(maxError,Math.abs(actual-expected));require(Float.isFinite(actual)&&Math.abs(actual-expected)<=epsilon,message+": "+actual+" != "+expected);}
}
