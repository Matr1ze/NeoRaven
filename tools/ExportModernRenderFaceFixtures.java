import java.nio.file.*;
import java.util.*;
import java.lang.reflect.Method;
import com.google.gson.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Executes the official skip predicates and face renderer to build the legacy-port oracle. */
public final class ExportModernRenderFaceFixtures {
    public static void main(String[] args)throws Exception {
        SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
        List<BlockState> states=new ArrayList<>(),visual=new ArrayList<>(),special=new ArrayList<>();
        Set<String> owners=new TreeSet<>();
        for(BlockState state:Block.BLOCK_STATE_REGISTRY) {
            states.add(state);Class<?> owner=state.getBlock().getClass();
            if(state.getRenderShape()==net.minecraft.world.level.block.RenderShape.MODEL)visual.add(state);
            while(owner!=null) {
                try {
                    owner.getDeclaredMethod("skipRendering",BlockState.class,BlockState.class,Direction.class);
                    if(!owner.getName().equals("net.minecraft.world.level.block.state.BlockBehaviour")&&!owner.equals(Block.class)){special.add(state);owners.add(owner.getName());}
                    break;
                } catch(NoSuchMethodException absent){owner=owner.getSuperclass();}
            }
        }
        JsonObject rules=new JsonObject();JsonArray pairs=new JsonArray(),leaves=new JsonArray();
        for(BlockState own:special) {
            if(own.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock)leaves.add(Block.getId(own));
            for(BlockState neighbour:special) {
                int mask=0;for(Direction side:Direction.values())if(own.skipRendering(neighbour,side))mask|=1<<side.ordinal();
                if(mask!=0){JsonArray row=new JsonArray();row.add(Block.getId(own));row.add(Block.getId(neighbour));row.add(mask);pairs.add(row);}
            }
        }
        rules.addProperty("version",SharedConstants.getCurrentVersion().name());rules.add("pairs",pairs);rules.add("leaves",leaves);
        Files.writeString(Path.of(args[0]),new Gson().toJson(rules));
        JsonArray fixtures=new JsonArray();Random random=new Random(20261127L);
        for(int i=0;i<60000;i++) {
            BlockState own=visual.get(random.nextInt(visual.size())),neighbour=i<20000?own:states.get(random.nextInt(states.size()));
            Direction face=Direction.values()[random.nextInt(6)];add(fixtures,own,neighbour,face);
        }
        List<BlockState> visualSpecial=new ArrayList<>();for(BlockState state:special)if(state.getRenderShape()==net.minecraft.world.level.block.RenderShape.MODEL)visualSpecial.add(state);
        for(int i=0;i<20000;i++){BlockState own=visualSpecial.get(random.nextInt(visualSpecial.size())),other=special.get(random.nextInt(special.size()));Direction face=Direction.values()[random.nextInt(6)];add(fixtures,own,other,face);}
        Files.writeString(Path.of(args[1]),new Gson().toJson(fixtures));
        System.out.println("Official skip predicates: "+owners+"; states="+special.size()+"; skip pairs="+pairs.size()+"; face fixtures="+fixtures.size());
    }
    private static void add(JsonArray fixtures,BlockState own,BlockState neighbour,Direction face){JsonArray row=new JsonArray();row.add(Block.getId(own));row.add(Block.getId(neighbour));row.add(face.ordinal());row.add(Block.shouldRenderFace(own,neighbour,face));fixtures.add(row);}
}
