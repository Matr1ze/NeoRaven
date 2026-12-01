import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;

/** Generate actual official VoxelShape.clip results in the owned 26.3 Java runtime. */
public final class ExportModernSelectionFixtures {
    public static void main(String[] args)throws Exception{
        SharedConstants.tryDetectVersion();Bootstrap.bootStrap();Random random=new Random(0x26_3);
        JsonArray out=new JsonArray();
        for(Block block:BuiltInRegistries.BLOCK)for(BlockState state:block.getStateDefinition().getPossibleStates()){
            int id=Block.getId(state);String name=BuiltInRegistries.BLOCK.getKey(block).getPath();
            if(id%13!=0||name.endsWith("shulker_box")||name.equals("moving_piston")||name.equals("water")||name.equals("lava"))continue;
            BlockPos pos=new BlockPos(random.nextInt(50)-25,random.nextInt(50)-25,random.nextInt(50)-25);
            VoxelShape shape;try{shape=state.getShape(EmptyBlockGetter.INSTANCE,pos,CollisionContext.empty());}catch(Exception ignored){continue;}
            for(int ray=0;ray<8;ray++){
                Vec3 from=ray<2?new Vec3(.5,.5,.5):new Vec3(random.nextDouble()*3-1,random.nextDouble()*3-1,random.nextDouble()*3-1);
                Vec3 to=new Vec3(random.nextDouble()*3-1,random.nextDouble()*3-1,random.nextDouble()*3-1);
                if(ray==0)to=from.add(1.0E-5,0,0);
                if(ray==2){from=new Vec3(-2,.5,.5);to=new Vec3(2,.5,.5);}
                from=from.add(pos.getX(),pos.getY(),pos.getZ());to=to.add(pos.getX(),pos.getY(),pos.getZ());
                BlockHitResult hit=shape.clip(from,to,pos);JsonArray row=new JsonArray();row.add(id);row.add(pos.getX());row.add(pos.getY());row.add(pos.getZ());
                for(double d:new double[]{from.x,from.y,from.z,to.x,to.y,to.z})row.add(d);
                if(hit==null)row.add(JsonNull.INSTANCE);else{JsonArray value=new JsonArray();value.add(hit.getDirection().getName());Vec3 h=hit.getLocation();value.add(h.x);value.add(h.y);value.add(h.z);row.add(value);}out.add(row);
            }
        }
        Files.writeString(Path.of(args[0]),new Gson().toJson(out));System.out.println("Exported "+out.size()+" official VoxelShape.clip ray fixtures");
    }
}
