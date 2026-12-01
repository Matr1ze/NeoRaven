package xyz.daikirai.via.modern;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.util.*;

/** Exercises the actual 1.8 model/variant parsers and face bakery without OpenGL. */
public final class ViaModernWorldVisualCheck {
    private static int assertions,faces,variants,matchedStates,geometryParts,missingModels,renderedStates,bedStates;
    private static final Map<ResourceLocation,ModelBlock> models=new HashMap<ResourceLocation,ModelBlock>();
    private static Path resources;
    public static void main(String[] args)throws Exception{
        resources=Paths.get(args[0],"src/main/resources");
        JsonObject catalog=read("assets/boop/via/modern-block-visuals.json").getAsJsonObject();
        FaceBakery bakery=new FaceBakery();Sprite sprite=new Sprite();
        try(java.util.stream.Stream<Path> files=Files.walk(resources.resolve("assets/boop/models/modern/block"))){
            for(Iterator<Path> it=files.filter(p->p.toString().endsWith(".json")).iterator();it.hasNext();){
                Path p=it.next();String relative=resources.resolve("assets/boop/models").relativize(p).toString().replace('\\','/');
                try { load(new ResourceLocation("boop:"+relative.substring(0,relative.length()-5))); }
                catch (RuntimeException failure) { throw new AssertionError("Invalid native model "+p+": "+failure, failure); }
            }
        }
        ModelBlock.checkModelHierarchy(models);
        JsonObject blocks=catalog.getAsJsonObject("blockstates");
        Set<String> nativeFallbacks=new HashSet<String>();
        for(JsonElement fallback:read("assets/boop/via/modern-world-fallback-import.json").getAsJsonObject().getAsJsonArray("nativeFallbacks"))
            nativeFallbacks.add(fallback.getAsJsonObject().get("block").getAsString());
        Map<String,Boolean> geometry=new HashMap<String,Boolean>();
        Set<String> seen=new HashSet<String>();
        for(Map.Entry<String,JsonElement> e:blocks.entrySet()){
            JsonObject block=e.getValue().getAsJsonObject();
            if(block.has("variants")){
                String location="boop:modern/"+e.getKey();
                ModelBlockDefinition definition=parse(location);
                for(Map.Entry<String,JsonElement> v:block.getAsJsonObject("variants").entrySet()){
                    ModelResourceLocation key=new ModelResourceLocation(location+"#"+v.getKey());
                    geometry.put(key.toString(),bake(definition.getVariants(key.getVariant()),bakery,sprite));seen.add(key.toString());
                }
            }
            if(block.has("multipart"))for(JsonElement p:block.getAsJsonArray("multipart")){
                String key=p.getAsJsonObject().get("baked").getAsString();
                if(seen.add(key)){ModelResourceLocation location=new ModelResourceLocation(key);geometry.put(key,bake(parse(location.getResourceDomain()+":"+location.getResourcePath()).getVariants(location.getVariant()),bakery,sprite));}
            }
        }
        JsonArray states=read("assets/boop/via/blockstates-26.3.json").getAsJsonArray();
        for(JsonElement value:states){
            if(value.isJsonNull())continue;JsonArray row=value.getAsJsonArray();String name=row.get(0).getAsString();JsonObject block=blocks.getAsJsonObject(name);
            if(block==null){require(nativeFallbacks.contains(name),"Uncatalogued source block has explicit native renderer: "+name);continue;}
            JsonObject props=row.get(1).getAsJsonObject();boolean matches=false,hasGeometry=false;
            if(name.equals("snow")){
                require(props.has("layers"),"Modern snow states use the snow-layer property: "+row);
                int layers=props.get("layers").getAsInt();
                String[] expected={"","boop:modern/snow_height2","boop:modern/snow_height4","boop:modern/snow_height6","boop:modern/snow_height8","boop:modern/snow_height10","boop:modern/snow_height12","boop:modern/snow_height14","boop:modern/snow"};
                require(layers>=1&&layers<=8,"Modern snow layer range: "+row);
                require(block.getAsJsonObject("variants").get("layers="+layers).getAsJsonObject().get("model").getAsString().equals(expected[layers]),"Snow layer uses exact-height model: "+row);
                ModelBlockDefinition.Variants nativeVariants=parse("boop:modern/snow").getVariants("layers="+layers);
                require(nativeVariants.getVariants().size()==1,"Native snow blockstate has one exact-height variant: "+row);
                for(ModelBlockDefinition.Variant variant:nativeVariants.getVariants()){
                    ModelBlock model=load(variant.getModelLocation());
                    require(model!=null&&model.getElements().size()==1,"Native snow variant resolves one cuboid: "+row);
                    BlockPart part=model.getElements().get(0);
                    require(part.positionFrom.y==0&&part.positionTo.y==layers*2,"Native snow model height follows layers: "+row);
                }
            }
            if(name.equals("snow_block"))for(ModelBlockDefinition.Variant variant:parse("boop:modern/snow_block").getVariants("normal").getVariants()){
                ModelBlock model=load(variant.getModelLocation());
                require(model!=null&&model.getElements().size()==1&&model.getElements().get(0).positionTo.y==16,"Snow block stays a full cube");
            }
            if(block.has("variants"))for(Map.Entry<String,JsonElement> v:block.getAsJsonObject("variants").entrySet())if(ViaModernBlockVisuals.matchesVariant(v.getKey(),props)){
                matches=true;hasGeometry|=Boolean.TRUE.equals(geometry.get("boop:modern/"+name+"#"+v.getKey()));
            }
            if(block.has("multipart"))for(JsonElement p:block.getAsJsonArray("multipart")){JsonObject part=p.getAsJsonObject();if(!part.has("when")||ViaModernBlockVisuals.matches(part.getAsJsonObject("when"),props)){
                matches=true;hasGeometry|=Boolean.TRUE.equals(geometry.get(part.get("baked").getAsString()));
            }}
            if(matches)matchedStates++;
            if(hasGeometry)renderedStates++;
            require(hasGeometry||(!matches&&block.has("multipart"))||nativeFallbacks.contains(name),"Every visible ordinary source state has bakeable geometry: "+row);
            if(name.endsWith("_bed")){require(hasGeometry,"Both bed parts and every facing/color bake: "+row);bedStates++;}
        }
        JsonObject entities=read("assets/boop/via/modern-entities.json").getAsJsonObject().getAsJsonObject("entities");
        for(Map.Entry<String,JsonElement> e:entities.entrySet()){
            JsonObject def=e.getValue().getAsJsonObject();
            require(Files.isRegularFile(resource(def.get("texture").getAsString(),"textures/","")),"Entity texture: "+e.getKey());
            geometry(read("assets/boop/via/entity_models/"+def.get("model").getAsString()).getAsJsonObject());
            if(def.has("babyModel"))geometry(read("assets/boop/via/entity_models/"+def.get("babyModel").getAsString()).getAsJsonObject());
            if(def.has("babyTexture"))require(Files.isRegularFile(resource(def.get("babyTexture").getAsString(),"textures/","")),"Baby texture: "+e.getKey());
        }
        require(matchedStates>25000,"Modern states resolve source variant/multipart definitions");
        require(faces>10000,"Native bakery generated geometry");
        require(bedStates==272,"All 17 bed materials, heads/feet, orientations and occupied states covered");
        System.out.println("PASS ViaModernWorldVisualCheck ("+assertions+" assertions; "+variants+" native variants, "+faces+" baked faces, "+matchedStates+" matched source states, "+renderedStates+" source states with geometry, "+bedStates+" bed states, "+entities.entrySet().size()+" entity bindings, "+missingModels+" native fallback models; no OpenGL or network)");
    }
    private static ModelBlockDefinition parse(String location)throws Exception{try(Reader r=Files.newBufferedReader(resource(location,"blockstates/",".json"),StandardCharsets.UTF_8)){return ModelBlockDefinition.parseFromReader(r);}}
    private static ModelBlock load(ResourceLocation location)throws Exception{
        if(models.containsKey(location))return models.get(location);
        if(location.getResourcePath().startsWith("builtin/"))return null;
        Path file=resource(location.toString(),"models/",".json");if(!Files.isRegularFile(file)){missingModels++;return null;}
        ModelBlock model;try(Reader r=Files.newBufferedReader(file,StandardCharsets.UTF_8)){model=ModelBlock.deserialize(r);}models.put(location,model);
        ResourceLocation parent=model.getParentLocation();if(parent!=null){load(parent);model.getParentFromMap(models);}return model;
    }
    private static boolean bake(ModelBlockDefinition.Variants group,FaceBakery bakery,Sprite sprite)throws Exception{
        int before=faces;
        for(ModelBlockDefinition.Variant variant:group.getVariants()){
            variants++;ModelBlock model=load(variant.getModelLocation());if(model==null)continue;
            for(BlockPart part:model.getElements())for(Map.Entry<EnumFacing,BlockPartFace> face:part.mapFaces.entrySet()){
                String texture=model.resolveTextureName(face.getValue().texture);
                require(!texture.equals("missingno"),"Resolved face texture "+variant.getModelLocation());
                require(Files.isRegularFile(resource(texture,"textures/",".png")),"Face texture exists "+texture);
                BakedQuad q=bakery.makeBakedQuad(part.positionFrom,part.positionTo,face.getValue(),sprite,face.getKey(),variant.getRotation(),part.partRotation,variant.isUvLocked(),part.shade);
                require(q!=null&&q.getVertexData().length>=28,"Native quad vertex data");faces++;
            }
        }
        return faces>before;
    }
    private static void geometry(JsonObject part){
        geometryParts++;JsonArray pose=part.getAsJsonArray("pose");require(pose.size()==9,"ModelPart pose");
        for(JsonElement v:pose)require(Float.isFinite(v.getAsFloat()),"Finite model pose");
        for(JsonElement q:part.getAsJsonArray("quads")){JsonArray face=q.getAsJsonArray();require(face.size()==23,"Normal plus four position/UV vertices");for(JsonElement v:face)require(Float.isFinite(v.getAsFloat()),"Finite geometry/UV");}
        for(Map.Entry<String,JsonElement> e:part.getAsJsonObject("children").entrySet())geometry(e.getValue().getAsJsonObject());
    }
    private static JsonElement read(String path)throws Exception{try(Reader r=Files.newBufferedReader(resources.resolve(path),StandardCharsets.UTF_8)){return new JsonParser().parse(r);}}
    private static Path resource(String name,String prefix,String suffix){ResourceLocation location=new ResourceLocation(name);return resources.resolve("assets/"+location.getResourceDomain()+"/"+prefix+location.getResourcePath()+suffix);}
    private static void require(boolean ok,String message){assertions++;if(!ok)throw new AssertionError(message);}
    private static final class Sprite extends TextureAtlasSprite {Sprite(){super("boop:test");setIconWidth(16);setIconHeight(16);initSprite(16,16,0,0,false);}}
}
