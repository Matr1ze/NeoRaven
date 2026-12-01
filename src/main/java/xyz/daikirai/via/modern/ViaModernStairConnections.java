package xyz.daikirai.via.modern;

import com.google.gson.*;
import java.io.*;
import java.util.*;
import net.minecraft.util.BlockPos;

/** Rebuilds stair corners lost by legacy metadata/modern protocol bridges.
 * The wire cache stays untouched; geometry consumers share the same resolved ID.
 */
public final class ViaModernStairConnections {
    private static final String[] SHAPES={"straight","inner_left","inner_right","outer_left","outer_right"};
    private static final Stair[] STATES=load();
    private ViaModernStairConnections() { }

    private static final class Stair {
        final int facing;final boolean top;final int[] variants;
        Stair(int facing,boolean top,int[] variants){this.facing=facing;this.top=top;this.variants=variants;}
    }

    private static Stair[] load(){
        try(InputStream in=ViaModernStairConnections.class.getResourceAsStream("/assets/boop/via/blockstates-26.3.json")){
            if(in==null)throw new IOException("Missing source-state identities");
            JsonArray rows=new JsonParser().parse(new InputStreamReader(in,"UTF-8")).getAsJsonArray();
            Stair[] states=new Stair[rows.size()];Map<String,int[]> groups=new HashMap<String,int[]>();
            for(int id=0;id<rows.size();id++){
                if(rows.get(id).isJsonNull())continue;
                JsonArray row=rows.get(id).getAsJsonArray();String name=row.get(0).getAsString();
                if(!name.endsWith("_stairs"))continue;
                JsonObject props=row.get(1).getAsJsonObject();
                if(!props.has("facing")||!props.has("half")||!props.has("shape"))continue;
                int facing=facing(props.get("facing").getAsString()),shape=-1;
                for(int i=0;i<SHAPES.length;i++)if(SHAPES[i].equals(props.get("shape").getAsString()))shape=i;
                if(facing<0||shape<0)continue;
                // Keep material, waterlogging, and any future non-shape property intact.
                SortedMap<String,String> properties=new TreeMap<String,String>();
                for(Map.Entry<String,JsonElement> e:props.entrySet())if(!e.getKey().equals("shape"))properties.put(e.getKey(),e.getValue().getAsString());
                String key=name+properties.toString();int[] variants=groups.get(key);
                if(variants==null){variants=new int[SHAPES.length];Arrays.fill(variants,-1);groups.put(key,variants);}
                variants[shape]=id;states[id]=new Stair(facing,"top".equals(props.get("half").getAsString()),variants);
            }
            return states;
        }catch(Exception failure){ViaClient.LOGGER.error("Modern stair connections unavailable; retaining received shapes",failure);return new Stair[0];}
    }

    private static int facing(String value){return "north".equals(value)?0:"east".equals(value)?1:"south".equals(value)?2:"west".equals(value)?3:-1;}
    private static Stair stair(int id){return id>=0&&id<STATES.length?STATES[id]:null;}
    public static int state(BlockPos pos){return resolve(ViaModernWorldProtocol.state(pos),pos);}

    public static int resolve(int source,BlockPos pos){
        if(pos==null||stair(source)==null)return source;
        return resolve(source,ViaModernWorldProtocol.state(pos.north()),ViaModernWorldProtocol.state(pos.east()),
                ViaModernWorldProtocol.state(pos.south()),ViaModernWorldProtocol.state(pos.west()));
    }

    /** Cardinal source IDs, never already-resolved neighbours (no recursion/order dependence). */
    static int resolve(int source,int north,int east,int south,int west){
        Stair own=stair(source);if(own==null)return source;
        // An unloaded chunk/snapshot edge is not confirmed air.
        if(north<0||east<0||south<0||west<0||north>=STATES.length||east>=STATES.length||south>=STATES.length||west>=STATES.length)return source;
        int shape=0;
        Stair front=stair(neighbour(own.facing,north,east,south,west));
        if(sameHalf(own,front)&&(front.facing&1)!=(own.facing&1)
                &&canTake(own,neighbour((front.facing+2)&3,north,east,south,west))){
            shape=front.facing==((own.facing+3)&3)?3:4;
        }else{
            Stair back=stair(neighbour((own.facing+2)&3,north,east,south,west));
            if(sameHalf(own,back)&&(back.facing&1)!=(own.facing&1)
                    &&canTake(own,neighbour(back.facing,north,east,south,west))){
                shape=back.facing==((own.facing+3)&3)?1:2;
            }
        }
        int resolved=own.variants[shape];return resolved<0?source:resolved;
    }
    private static boolean sameHalf(Stair own,Stair other){return other!=null&&own.top==other.top;}
    private static boolean canTake(Stair own,int neighbour){Stair other=stair(neighbour);return !sameHalf(own,other)||own.facing!=other.facing;}
    private static int neighbour(int facing,int north,int east,int south,int west){return facing==0?north:facing==1?east:facing==2?south:west;}
}
