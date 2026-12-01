package xyz.daikirai.via.modern;

import com.google.gson.*;
import java.io.*;
import java.nio.file.*;
import java.lang.reflect.*;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import net.minecraft.util.*;

public final class ViaModernBlockSelectionCheck {
    private static int assertions;
    private static int copper;
    private static BlockPos traversed;
    public static void main(String[] args)throws Exception{
        JsonArray states;
        try(Reader reader=new InputStreamReader(ViaModernBlockSelectionCheck.class.getResourceAsStream("/assets/boop/via/blockstates-26.3.json"),"UTF-8")){
            states=new JsonParser().parse(reader).getAsJsonArray();
        }
        BlockPos origin=new BlockPos(0,0,0);int supported=0,unknown=0;
        for(int id=0;id<states.size();id++){
            AxisAlignedBB[] boxes=ViaModernBlockSelection.boxes(id,origin);if(boxes==null){unknown++;continue;}supported++;
            for(AxisAlignedBB b:boxes){
                require(Double.isFinite(b.minX)&&Double.isFinite(b.minY)&&Double.isFinite(b.minZ)&&Double.isFinite(b.maxX)&&Double.isFinite(b.maxY)&&Double.isFinite(b.maxZ),"Finite official outline coordinates");
                require(b.minX<=b.maxX&&b.minY<=b.maxY&&b.minZ<=b.maxZ,"Positive outline extents");
            }
            if(boxes.length>0)require(ViaModernBlockSelection.bounds(boxes)!=null,"Nonempty shape has native bounding union");
        }
        for(String name:new String[]{"netherite_block","copper_block","exposed_copper","weathered_copper","oxidized_copper","waxed_copper_block"}){
            int id=find(states,name,null,null);AxisAlignedBB[] boxes=ViaModernBlockSelection.boxes(id,origin);
            require(boxes!=null&&boxes.length==1,"Full cube source geometry: "+name);
            AxisAlignedBB bounds=boxes[0];require(bounds.minX==0&&bounds.minY==0&&bounds.minZ==0&&bounds.maxX==1&&bounds.maxY==1&&bounds.maxZ==1,"Exact unit cube: "+name);
            MovingObjectPosition hit=ViaModernBlockSelection.clip(boxes,origin,new Vec3(-2,.5,.5),new Vec3(2,.5,.5));
            require(hit!=null&&hit.sideHit==EnumFacing.WEST&&hit.hitVec.xCoord==0,"Correct ray face and hit point: "+name);
        }
        int slab=find(states,"cut_copper_slab","type","bottom");
        AxisAlignedBB[] slabBoxes=ViaModernBlockSelection.boxes(slab,origin);
        require(ViaModernBlockSelection.bounds(slabBoxes).maxY==.5,"Bottom copper slab uses half-height outline");
        require(ViaModernBlockSelection.clip(slabBoxes,origin,new Vec3(-2,.75,.5),new Vec3(2,.75,.5))==null,"Ray passes above lower slab");
        int stairs=find(states,"cut_copper_stairs","shape","straight");
        require(ViaModernBlockSelection.boxes(stairs,origin).length>=2,"Copper stairs preserve compound outline");
        require(ViaModernBlockSelection.boxes(find(states,"air",null,null),origin).length==0,"Known source air has empty outline");
        require(ViaModernBlockSelection.boxes(find(states,"water",null,null),origin)==null,"Fluid ray policy stays with native fluid path");
        require(ViaModernBlockSelection.boxes(-1,origin)==null&&ViaModernBlockSelection.boxes(65535,origin)==null,"Unknown positions preserve native path");
        require(supported>35000,"Official outline coverage");
        copper=find(states,"copper_block",null,null);ddaReplay();
        if(args.length>0){
            JsonArray rays;try(Reader reader=Files.newBufferedReader(Paths.get(args[0]))){rays=new JsonParser().parse(reader).getAsJsonArray();}
            for(JsonElement element:rays){
                JsonArray r=element.getAsJsonArray();int id=r.get(0).getAsInt();BlockPos p=new BlockPos(r.get(1).getAsInt(),r.get(2).getAsInt(),r.get(3).getAsInt());
                AxisAlignedBB[] boxes=ViaModernBlockSelection.boxes(id,p);require(boxes!=null,"Fixture source geometry available");
                MovingObjectPosition actual=ViaModernBlockSelection.clip(boxes,p,new Vec3(r.get(4).getAsDouble(),r.get(5).getAsDouble(),r.get(6).getAsDouble()),new Vec3(r.get(7).getAsDouble(),r.get(8).getAsDouble(),r.get(9).getAsDouble()));
                JsonElement expected=r.get(10);require((actual==null)==expected.isJsonNull(),"Official clip presence: "+r);
                if(actual!=null){JsonArray e=expected.getAsJsonArray();require(actual.sideHit.getName().equals(e.get(0).getAsString()),"Official clip face: "+r);require(Math.abs(actual.hitVec.xCoord-e.get(1).getAsDouble())<1.0E-9D&&Math.abs(actual.hitVec.yCoord-e.get(2).getAsDouble())<1.0E-9D&&Math.abs(actual.hitVec.zCoord-e.get(3).getAsDouble())<1.0E-9D,"Official clip position: "+r+" actual="+actual.hitVec);}
            }
        }
        System.out.println("PASS ViaModernBlockSelectionCheck ("+assertions+" assertions; "+supported+" official state outlines; "+unknown+" liquid/block-entity fallbacks; no OpenGL or sockets)");
    }
    private static void ddaReplay()throws Exception{
        Field boot=net.minecraft.init.Bootstrap.class.getDeclaredField("alreadyRegistered");boot.setAccessible(true);boot.setBoolean(null,true);Block.registerBlocks();
        ClassNode world=new ClassNode();try(InputStream in=World.class.getResourceAsStream("World.class")){new ClassReader(in).accept(world,ClassReader.SKIP_FRAMES);}
        MethodNode source=null;for(Object value:world.methods){MethodNode m=(MethodNode)value;if(m.name.equals("rayTraceBlocks")&&m.desc.contains(";ZZZ)")){source=m;break;}}
        require(source!=null,"Actual native DDA method available");
        String owner=ViaModernBlockSelectionCheck.class.getName().replace('.','/'),name=owner+"$DDA";
        ClassNode replay=new ClassNode();replay.version=Opcodes.V1_8;replay.access=Opcodes.ACC_PUBLIC;replay.name=name;replay.superName="java/lang/Object";
        source.name="trace";source.access=Opcodes.ACC_PUBLIC|Opcodes.ACC_STATIC;source.desc="(Lnet/minecraft/world/World;"+source.desc.substring(1);
        for(AbstractInsnNode instruction:source.instructions.toArray())if(instruction instanceof MethodInsnNode){MethodInsnNode call=(MethodInsnNode)instruction;
            if(call.owner.equals("net/minecraft/world/World")&&call.name.equals("getBlockState")){call.setOpcode(Opcodes.INVOKESTATIC);call.owner=owner;call.name="readState";call.desc="(Lnet/minecraft/world/World;Lnet/minecraft/util/BlockPos;)Lnet/minecraft/block/state/IBlockState;";call.itf=false;}
            else if(call.owner.equals("net/minecraft/block/Block")&&call.name.equals("canCollideCheck")){call.setOpcode(Opcodes.INVOKESTATIC);call.owner=owner;call.name="enabled";call.desc="(Lnet/minecraft/block/Block;Lnet/minecraft/block/state/IBlockState;Z)Z";call.itf=false;}
            else if(call.owner.equals("net/minecraft/block/Block")&&(call.name.equals("getCollisionBoundingBox")||call.name.equals("collisionRayTrace"))){String method=call.name;call.setOpcode(Opcodes.INVOKESTATIC);call.owner=owner;call.name=method.equals("collisionRayTrace")?"sourceClip":"sourceBounds";call.desc="(Lnet/minecraft/block/Block;"+call.desc.substring(1);call.itf=false;}
        }
        replay.methods.add(source);ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_FRAMES|ClassWriter.COMPUTE_MAXS);replay.accept(writer);
        Class<?> type=new ClassLoader(ViaModernBlockSelectionCheck.class.getClassLoader()){Class<?> define(byte[] bytes){return defineClass(null,bytes,0,bytes.length);}}.define(writer.toByteArray());
        Method trace=type.getMethod("trace",World.class,Vec3.class,Vec3.class,boolean.class,boolean.class,boolean.class);
        for(boolean ignoreEmpty:new boolean[]{false,true}){
            Vec3 from=new Vec3(.5,.5,.5),to=new Vec3(4.5,.5,.5);ViaModernBlockSelection.beginRay(null,from,to);
            try{MovingObjectPosition hit=(MovingObjectPosition)trace.invoke(null,null,from,to,false,ignoreEmpty,false);require(hit!=null&&hit.getBlockPos().equals(new BlockPos(2,0,0))&&hit.sideHit==EnumFacing.WEST&&hit.hitVec.xCoord==2D,"Native DDA source-air proxy preserves original ray origin and exact hitVec");}
            finally{ViaModernBlockSelection.endRay();}
        }
        require(ViaModernBlockSelection.rayPosition()==null,"Ray context is removed after traversal");
    }
    public static IBlockState readState(World world,BlockPos pos){traversed=pos;ViaModernBlockSelection.rayPosition(pos);return Blocks.air.getDefaultState();}
    public static boolean enabled(Block block,IBlockState state,boolean liquids){return traversed.equals(new BlockPos(2,0,0));}
    public static AxisAlignedBB sourceBounds(Block block,World world,BlockPos pos,IBlockState state){return pos.equals(new BlockPos(2,0,0))?ViaModernBlockSelection.bounds(ViaModernBlockSelection.boxes(copper,pos)):null;}
    public static MovingObjectPosition sourceClip(Block block,World world,BlockPos pos,Vec3 from,Vec3 to){return pos.equals(new BlockPos(2,0,0))?ViaModernBlockSelection.clipRay(world,ViaModernBlockSelection.boxes(copper,pos),pos,from,to):null;}
    private static int find(JsonArray states,String name,String key,String value){for(int id=0;id<states.size();id++){JsonArray row=states.get(id).getAsJsonArray();if(!row.get(0).getAsString().equals(name))continue;JsonObject props=row.get(1).getAsJsonObject();if(key==null||props.has(key)&&props.get(key).getAsString().equals(value))return id;}throw new AssertionError("Missing official block "+name);}
    private static void require(boolean value,String message){assertions++;if(!value)throw new AssertionError(message);}
}
