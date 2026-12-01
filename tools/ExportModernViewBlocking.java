import java.nio.file.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import com.google.gson.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Export exact official predicates after binding the owned JAR's vanilla block tags. */
public final class ExportModernViewBlocking {
    private static final Map<String,Set<String>> tags=new HashMap<>();
    private static final Map<String,JsonArray> definitions=new HashMap<>();
    private static Set<String> resolve(String tag){
        if(tags.containsKey(tag))return tags.get(tag);
        Set<String> values=new HashSet<>();tags.put(tag,values);
        JsonArray rows=definitions.get(tag);if(rows==null)throw new IllegalStateException("Missing vanilla tag "+tag);
        for(JsonElement row:rows){String name=row.isJsonObject()?row.getAsJsonObject().get("id").getAsString():row.getAsString();if(name.startsWith("#"))values.addAll(resolve(name.substring(1)));else values.add(name);}
        return values;
    }
    public static void main(String[] args)throws Exception{
        SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
        try(ZipFile jar=new ZipFile(args[0])){
            for(ZipEntry entry:Collections.list(jar.entries()))if(entry.getName().startsWith("data/minecraft/tags/block/")&&entry.getName().endsWith(".json")){
                JsonObject root=JsonParser.parseReader(new InputStreamReader(jar.getInputStream(entry),"UTF-8")).getAsJsonObject();
                definitions.put("minecraft:"+entry.getName().substring(26,entry.getName().length()-5),root.getAsJsonArray("values"));
            }
        }
        for(String tag:definitions.keySet())resolve(tag);
        java.lang.reflect.Method bind=Holder.Reference.class.getDeclaredMethod("bindTags",Collection.class);bind.setAccessible(true);
        for(Block block:BuiltInRegistries.BLOCK){
            String name=BuiltInRegistries.BLOCK.getKey(block).toString();List<TagKey<Block>> membership=new ArrayList<>();
            for(Map.Entry<String,Set<String>> tag:tags.entrySet())if(tag.getValue().contains(name))membership.add(TagKey.create(Registries.BLOCK,Identifier.parse(tag.getKey())));
            bind.invoke(block.builtInRegistryHolder(),membership);
        }
        JsonObject out=new JsonObject();out.addProperty("version",SharedConstants.getCurrentVersion().name());
        out.addProperty("source","Owned official 26.3 client JAR; vanilla block tags bound; BlockState.isViewBlocking at origin with outside/covering near-plane boxes");
        JsonArray modes=new JsonArray();int[] counts=new int[3];
        for(BlockState state:Block.BLOCK_STATE_REGISTRY){
            int id=Block.getId(state);while(modes.size()<=id)modes.add(JsonNull.INSTANCE);
            boolean outside=state.isViewBlocking(EmptyBlockGetter.INSTANCE,BlockPos.ZERO,new AABB(2,2,2,3,3,3));
            boolean covering=state.isViewBlocking(EmptyBlockGetter.INSTANCE,BlockPos.ZERO,new AABB(-1,-1,-1,2,2,2));
            int mode=outside?1:covering?2:0;if(state.getRenderShape()==RenderShape.INVISIBLE)mode=0;
            modes.set(id,new JsonPrimitive(mode));counts[mode]++;
        }
        out.add("modes",modes);out.addProperty("mode0","never blocks view");out.addProperty("mode1","blocks view");out.addProperty("mode2","near plane intersects official occlusion union");
        Files.writeString(Path.of(args[1]),new Gson().toJson(out));System.out.println("Exported "+modes.size()+" states: "+Arrays.toString(counts));
    }
}
