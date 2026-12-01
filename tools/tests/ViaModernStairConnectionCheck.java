package xyz.daikirai.via.modern;

import com.google.gson.*;
import java.io.*;
import java.lang.reflect.Field;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.util.*;

/** Compares production resolution with the actual modern StairBlock oracle, without GL/network. */
public final class ViaModernStairConnectionCheck {
    private static int assertions;
    public static void main(String[] args)throws Exception{
        if(args.length>1){
            Path artifact=Paths.get(args[1]).toRealPath();
            for(Class<?> type:new Class<?>[]{ViaModernStairConnections.class,ViaModernBlockVisuals.class,ViaModernBlockRenderCatalog.class,ViaModernWorldCollision.class,ViaModernBlockSelection.class})
                require(Paths.get(type.getProtectionDomain().getCodeSource().getLocation().toURI()).toRealPath().equals(artifact),"Production class comes from completed artifact: "+type.getName());
        }
        JsonArray registry;
        try(InputStream in=ViaModernStairConnectionCheck.class.getResourceAsStream("/assets/boop/via/blockstates-26.3.json")){
            registry=new JsonParser().parse(new InputStreamReader(in,"UTF-8")).getAsJsonArray();
        }
        JsonArray fixtures=read(Paths.get(args[0]));int changed=0;JsonArray corner=null;
        Set<String> results=new HashSet<String>();
        for(JsonElement element:fixtures){
            JsonArray row=element.getAsJsonArray();int own=row.get(0).getAsInt(),expected=row.get(5).getAsInt();
            int actual=ViaModernStairConnections.resolve(own,row.get(1).getAsInt(),row.get(2).getAsInt(),row.get(3).getAsInt(),row.get(4).getAsInt());
            require(actual==expected,"Official StairBlock corner parity: "+row+" actual="+actual);
            JsonArray original=registry.get(own).getAsJsonArray(),resolved=registry.get(actual).getAsJsonArray();
            require(original.get(0).equals(resolved.get(0)),"Keep original stair material");
            for(Map.Entry<String,JsonElement> p:original.get(1).getAsJsonObject().entrySet())if(!p.getKey().equals("shape"))
                require(p.getValue().equals(resolved.get(1).getAsJsonObject().get(p.getKey())),"Keep stair "+p.getKey());
            results.add(resolved.get(1).getAsJsonObject().get("shape").getAsString());
            if(own!=actual){changed++;if(corner==null&&row.get(1).getAsInt()==0)corner=row;}
        }
        require(fixtures.size()>=10000&&changed>100,"Substantial official fixture set includes real corner corrections");
        require(results.size()==5,"All five modern stair shapes are exercised");
        int stairs=0;
        for(int id=0;id<registry.size();id++){
            JsonArray row=registry.get(id).getAsJsonArray();boolean stair=row.get(0).getAsString().endsWith("_stairs");
            if(!stair){require(ViaModernStairConnections.resolve(id,-1,-1,-1,-1)==id,"Non-stair states are untouched");continue;}
            stairs++;for(int side=0;side<4;side++){
                int[] neighbours={0,0,0,0};neighbours[side]=-1;
                require(ViaModernStairConnections.resolve(id,neighbours[0],neighbours[1],neighbours[2],neighbours[3])==id,"Unknown neighbour preserves received shape");
            }
            require(ViaModernStairConnections.resolve(id,65535,0,0,0)==id,"Invalid neighbour preserves received shape");
            require(ViaModernStairConnections.resolve(id,(BlockPos)null)==id,"Missing position preserves received shape");
        }
        require(stairs>1000,"Every source stair family is checked");
        require(ViaModernStairConnections.resolve(-1,0,0,0,0)==-1,"Absent source stays absent");
        require(ViaModernStairConnections.resolve(65535,0,0,0,0)==65535,"Out-of-range source stays untouched");
        require(corner!=null,"Live snapshot test has a changed stair fixture");
        snapshot(corner,registry.size());
        System.out.println("PASS ViaModernStairConnectionCheck ("+assertions+" assertions; "+fixtures.size()+" actual official StairBlock fixtures; "+stairs+" stair states; snapshot/model integration, all five shapes, material/half/waterlogging and unknown-neighbour fallbacks; no GL or sockets)");
    }

    @SuppressWarnings("unchecked")
    private static void snapshot(JsonArray row,int count)throws Exception{
        int own=row.get(0).getAsInt(),expected=row.get(5).getAsInt();BlockPos pos=new BlockPos(15,64,15);
        ViaModernWorldProtocol.Storage cache=new ViaModernWorldProtocol.Storage();
        cache.set(pos.getX(),pos.getY(),pos.getZ(),own);
        BlockPos[] neighbours={pos.north(),pos.east(),pos.south(),pos.west()};
        for(int i=0;i<4;i++){BlockPos p=neighbours[i];cache.set(p.getX(),p.getY(),p.getZ(),row.get(i+1).getAsInt());}
        Field render=ViaModernWorldProtocol.class.getDeclaredField("RENDER_SOURCE");render.setAccessible(true);
        ThreadLocal<Object> local=(ThreadLocal<Object>)render.get(null);Object previous=local.get();
        Field baked=ViaModernBlockVisuals.class.getDeclaredField("baked");baked.setAccessible(true);
        IBakedModel[] saved=(IBakedModel[])baked.get(null),models=new IBakedModel[count];
        IBakedModel received=new Marker(),resolved=new Marker();models[own]=received;models[expected]=resolved;
        try{
            local.set(cache.snapshot(pos));baked.set(null,models);
            require(ViaModernWorldProtocol.state(pos)==own,"Wire state remains original");
            require(ViaModernStairConnections.state(pos)==expected,"Snapshot resolves corner across chunk edges");
            require(ViaModernBlockVisuals.model(pos)==resolved,"Actual production model path selects resolved corner");
            require(cache.get(15,64,15)==own,"Resolution never mutates stored source state");
            for(BlockPos p:neighbours)cache.set(p.getX(),p.getY(),p.getZ(),0);
            require(ViaModernStairConnections.state(pos)==expected,"Existing immutable render snapshot keeps its neighbours");
            local.set(cache.snapshot(pos));
            int straight=ViaModernStairConnections.resolve(own,0,0,0,0);models[straight]=received;
            require(ViaModernStairConnections.state(pos)==straight,"Fresh snapshot responds to removed neighbour");
            require(ViaModernBlockVisuals.model(pos)==received,"Model reconnects after block update");
            local.set(cache.snapshot(new BlockPos(1024,64,1024)));
            require(ViaModernStairConnections.state(pos)==-1,"Unloaded snapshot does not invent a source model");
        }finally{baked.set(null,saved);if(previous==null)local.remove();else local.set(previous);}
    }
    private static final class Marker implements IBakedModel {
        public List<BakedQuad> getGeneralQuads(){return Collections.emptyList();}
        public List<BakedQuad> getFaceQuads(EnumFacing face){return Collections.emptyList();}
        public boolean isAmbientOcclusion(){return true;}
        public boolean isGui3d(){return true;}
        public boolean isBuiltInRenderer(){return false;}
        public TextureAtlasSprite getParticleTexture(){return null;}
        public ItemCameraTransforms getItemCameraTransforms(){return null;}
    }
    private static JsonArray read(Path path)throws Exception{try(Reader in=Files.newBufferedReader(path)){return new JsonParser().parse(in).getAsJsonArray();}}
    private static void require(boolean value,String message){assertions++;if(!value)throw new AssertionError(message);}
}
