import com.google.gson.*;
import java.lang.reflect.Field;
import java.nio.file.*;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.*;

/** Run against the owned, exact 26.3 client and its libraries; never opens a world or a socket. */
public final class ExportModernCollisionCatalog {
    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion(); Bootstrap.bootStrap();
        JsonObject out = new JsonObject(), dynamic = new JsonObject(), contextShapes = new JsonObject();
        JsonArray states = new JsonArray(), shapes = new JsonArray(), unsupported = new JsonArray(), offsets = new JsonArray();
        JsonArray outlineStates=new JsonArray(),outlineShapes=new JsonArray(),outlineOffsets=new JsonArray(),outlineDynamic=new JsonArray();
        Map<String,Integer> ids = new LinkedHashMap<>(),outlineIds=new LinkedHashMap<>();
        int known=0, shifted=0;
        for (BlockState state : Block.BLOCK_STATE_REGISTRY) {
            int id=Block.getId(state); while(states.size()<=id)states.add(JsonNull.INSTANCE);
            Block block=state.getBlock(); String name=BuiltInRegistries.BLOCK.getKey(block).getPath();
            boolean offset=name.equals("bamboo")||name.equals("pointed_dripstone")||name.equals("sulfur_spike");
            int shape=-1; float maxOffset=0;
            if (!block.hasDynamicShape() || offset) {
                VoxelShape exact=state.getCollisionShape(EmptyBlockGetter.INSTANCE,BlockPos.ZERO,CollisionContext.empty());
                if(offset&&appliesOffset(state,exact,true)){ Vec3 zero=state.getOffset(BlockPos.ZERO);exact=exact.move(-zero.x,-zero.y,-zero.z);maxOffset=maxOffset(block);shifted++; }
                JsonArray boxes=boxes(exact); String key=boxes.toString(); Integer old=ids.get(key);
                if(old==null){old=shapes.size();ids.put(key,old);shapes.add(boxes);}shape=old;known++;
            } else {
                JsonArray info=new JsonArray();info.add(name);
                JsonObject props=new JsonObject();String text=state.toString();int begin=text.indexOf('[');if(begin>=0)for(String part:text.substring(begin+1,text.length()-1).split(",")){String[] pair=part.split("=",2);props.addProperty(pair[0],pair[1]);}
                info.add(props);dynamic.add(Integer.toString(id),info);
                if(!name.equals("scaffolding")&&!name.equals("powder_snow")){JsonArray missing=new JsonArray();missing.add(id);missing.add(state.toString());unsupported.add(missing);}
            }
            JsonArray row=new JsonArray();row.add(shape);row.add(block.getFriction());row.add(block.getSpeedFactor());row.add(block.getJumpFactor());row.add(maxOffset);row.add(name);row.add(block.getBounceRestitution());row.add(block.getFallDistanceReduction());states.set(id,row);
            while(outlineStates.size()<=id){outlineStates.add(-1);outlineOffsets.add(JsonNull.INSTANCE);}
            JsonArray off=new JsonArray();off.add(0);off.add(0);outlineOffsets.set(id,off);
            if(block.hasDynamicShape())outlineDynamic.add(id);
            if(!name.endsWith("shulker_box")&&!name.equals("moving_piston"))try{
                VoxelShape exact=state.getShape(EmptyBlockGetter.INSTANCE,BlockPos.ZERO,CollisionContext.empty());
                if(appliesOffset(state,exact,false)){Vec3 zero=state.getOffset(BlockPos.ZERO);exact=exact.move(-zero.x,-zero.y,-zero.z);off.set(0,new JsonPrimitive(maxOffset(block)));off.set(1,new JsonPrimitive(zero.y!=0?maxVerticalOffset(block):0));}
                JsonArray boxes=boxes(exact);String key=boxes.toString();Integer old=outlineIds.get(key);if(old==null){old=outlineShapes.size();outlineIds.put(key,old);outlineShapes.add(boxes);}outlineStates.set(id,new JsonPrimitive(old));
            }catch(Exception failure){System.err.println("Outline unsupported "+state+": "+failure);}
        }
        for(String field:new String[]{"SHAPE_STABLE","SHAPE_UNSTABLE_BOTTOM","SHAPE_BELOW_BLOCK"}){
            Field f=ScaffoldingBlock.class.getDeclaredField(field);f.setAccessible(true);contextShapes.add(field,boxes((VoxelShape)f.get(null)));
        }
        Field powder=PowderSnowBlock.class.getDeclaredField("FALLING_COLLISION_SHAPE");powder.setAccessible(true);contextShapes.add("POWDER_FALLING",boxes((VoxelShape)powder.get(null)));
        for(Block block:new Block[]{Blocks.BAMBOO,Blocks.POINTED_DRIPSTONE,Blocks.SULFUR_SPIKE})for(int x:new int[]{-30000000,-31337,-1,0,1,12345,29999999})for(int z:new int[]{-12345,0,45213}){
            Vec3 offset=block.defaultBlockState().getOffset(new BlockPos(x,72,z));JsonArray row=new JsonArray();row.add(maxOffset(block));row.add(x);row.add(z);row.add(offset.x);row.add(offset.z);offsets.add(row);
        }
        out.addProperty("version","26.3");out.addProperty("staticStates",known);out.addProperty("positionOffsetStates",shifted);
        out.add("shapes",shapes);out.add("states",states);out.add("dynamic",dynamic);out.add("contextShapes",contextShapes);out.add("offsetFixtures",offsets);out.add("unsupported",unsupported);
        out.add("outlineStates",outlineStates);out.add("outlineShapes",outlineShapes);out.add("outlineOffsets",outlineOffsets);out.add("outlineDynamic",outlineDynamic);
        Path target=Path.of(args[0]);Files.createDirectories(target.getParent());Files.writeString(target,new Gson().toJson(out));
        System.out.println("Exported "+states.size()+" official states; "+known+" state/position shapes ("+shifted+" offset), "+shapes.size()+" unions; 33 entity-context states; "+unsupported.size()+" block-entity-dependent states retain native fallback");
    }
    private static JsonArray boxes(VoxelShape shape){JsonArray out=new JsonArray();for(AABB b:shape.toAabbs()){JsonArray a=new JsonArray();for(double n:new double[]{b.minX,b.minY,b.minZ,b.maxX,b.maxY,b.maxZ})a.add(n);out.add(a);}return out;}
    private static float maxOffset(Block block)throws Exception{java.lang.reflect.Method m=net.minecraft.world.level.block.state.BlockBehaviour.class.getDeclaredMethod("getMaxHorizontalOffset");m.setAccessible(true);return (Float)m.invoke(block);}
    private static float maxVerticalOffset(Block block)throws Exception{java.lang.reflect.Method m=net.minecraft.world.level.block.state.BlockBehaviour.class.getDeclaredMethod("getMaxVerticalOffset");m.setAccessible(true);return (Float)m.invoke(block);}
    /** Some upper double-plant states expose an offset function but deliberately return an unshifted shape. */
    private static boolean appliesOffset(BlockState state,VoxelShape atZero,boolean collision){
        if(!state.hasOffsetFunction()||atZero.isEmpty())return false;
        BlockPos probe=new BlockPos(1003,77,-444);Vec3 zero=state.getOffset(BlockPos.ZERO),other=state.getOffset(probe);
        VoxelShape atProbe=collision?state.getCollisionShape(EmptyBlockGetter.INSTANCE,probe,CollisionContext.empty()):state.getShape(EmptyBlockGetter.INSTANCE,probe,CollisionContext.empty());
        if(same(atZero,atProbe))return false;
        if(same(atZero.move(other.x-zero.x,other.y-zero.y,other.z-zero.z),atProbe))return true;
        throw new IllegalStateException("Position-dependent shape is not the advertised state offset: "+state);
    }
    private static boolean same(VoxelShape a,VoxelShape b){
        List<AABB> aa=a.toAabbs(),bb=b.toAabbs();if(aa.size()!=bb.size())return false;
        for(int i=0;i<aa.size();i++){AABB p=aa.get(i),q=bb.get(i);double[] x={p.minX,p.minY,p.minZ,p.maxX,p.maxY,p.maxZ},y={q.minX,q.minY,q.minZ,q.maxX,q.maxY,q.maxZ};for(int axis=0;axis<6;axis++)if(Math.abs(x[axis]-y[axis])>1E-10D)return false;}return true;
    }
}
