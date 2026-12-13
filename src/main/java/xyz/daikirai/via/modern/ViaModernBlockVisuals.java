package xyz.daikirai.via.modern;

import com.google.gson.*;
import java.io.*;
import java.util.*;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.model.*;
import net.minecraft.init.Blocks;
import net.minecraft.util.*;
import net.minecraft.util.EnumWorldBlockLayer;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.model.IModel;
import net.minecraftforge.client.model.ModelLoaderRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Bakes source variants/multipart models through Forge's native model loader and atlas. */
public final class ViaModernBlockVisuals {
    private static JsonObject definitions;
    private static JsonArray states;
    private static volatile IBakedModel[] baked=new IBakedModel[0];
    private static volatile boolean[] fluidOverlay=new boolean[0];
    private static JsonObject load(String name)throws IOException{
        try(InputStream in=ViaModernBlockVisuals.class.getResourceAsStream("/assets/boop/via/"+name)){
            if(in==null)throw new IOException("Missing modern visual catalog "+name);
            return new JsonParser().parse(new InputStreamReader(in,"UTF-8")).getAsJsonObject();
        }
    }
    @SubscribeEvent public void stitch(TextureStitchEvent.Pre event){
        try{
            definitions=load("modern-block-visuals.json");
            ViaModernSpecialBlockVisuals.stitch(event.map);
            for(JsonElement texture:definitions.getAsJsonArray("textures"))ViaModernTextureResolver.register(event.map,new ResourceLocation(texture.getAsString()));
        }catch(Exception failure){ViaClient.LOGGER.error("Modern block texture registration failed",failure);}
    }
    @SubscribeEvent public void bake(ModelBakeEvent event){
        if(definitions==null)return;
        try(InputStream in=ViaModernBlockVisuals.class.getResourceAsStream("/assets/boop/via/blockstates-26.3.json")){
            states=new JsonParser().parse(new InputStreamReader(in,"UTF-8")).getAsJsonArray();
            IBakedModel[] result=new IBakedModel[states.size()];boolean[] fluids=new boolean[states.size()];Map<String,IBakedModel> cache=new HashMap<String,IBakedModel>();
            JsonObject blocks=definitions.getAsJsonObject("blockstates");int supported=0;
            for(int id=0;id<result.length;id++){
                JsonElement row=states.get(id);if(row.isJsonNull())continue;
                JsonArray state=row.getAsJsonArray();String name=state.get(0).getAsString();JsonObject block=blocks.getAsJsonObject(name);if(block==null)continue;
                JsonObject properties=state.get(1).getAsJsonObject();fluids[id]=hasFluidOverlay(name,properties);List<IBakedModel> parts=new ArrayList<IBakedModel>();
                if(block.has("variants"))for(Map.Entry<String,JsonElement> variant:block.getAsJsonObject("variants").entrySet()){
                    if(matchesVariant(variant.getKey(),properties)){
                        IBakedModel model=bake("boop:modern/"+name+"#"+variant.getKey(),cache);if(model!=null)parts.add(model);break;
                    }
                }
                if(block.has("multipart"))for(JsonElement entry:block.getAsJsonArray("multipart")){
                    JsonObject part=entry.getAsJsonObject();if(part.has("when")&&!matches(part.getAsJsonObject("when"),properties))continue;
                    IBakedModel model=bake(part.get("baked").getAsString(),cache);if(model!=null)parts.add(model);
                }
                if(!parts.isEmpty()){result[id]=parts.size()==1?parts.get(0):new Composite(parts);supported++;}
            }
            int special=ViaModernSpecialBlockVisuals.bake(Minecraft.getMinecraft().getTextureMapBlocks(),result);
            fluidOverlay=fluids;baked=result;ViaClient.LOGGER.info("Modern world visuals ready: {} ordinary source states, {} special source states, {} baked variant groups",supported,special,cache.size());
        }catch(Exception failure){baked=new IBakedModel[0];ViaClient.LOGGER.error("Modern block model baking failed",failure);}
    }
    private static IBakedModel bake(String key,Map<String,IBakedModel> cache){
        if(cache.containsKey(key))return cache.get(key);
        IBakedModel model=null;
        try{
            IModel raw=ModelLoaderRegistry.getModel(new ModelResourceLocation(key));
            if(raw==ModelLoaderRegistry.getMissingModel()){cache.put(key,null);return null;}
            model=raw.bake(raw.getDefaultState(),DefaultVertexFormats.BLOCK,
                    location->ViaModernTextureResolver.sprite(Minecraft.getMinecraft().getTextureMapBlocks(),location));
            if(model.isBuiltInRenderer()||!hasGeometry(model))model=null;
        }catch(Exception failure){ViaClient.LOGGER.debug("Modern block visual keeps native fallback for {}: {}",key,failure.toString());}
        cache.put(key,model);return model;
    }
    private static boolean hasGeometry(IBakedModel model){
        if(!model.getGeneralQuads().isEmpty())return true;
        for(EnumFacing face:EnumFacing.values())if(!model.getFaceQuads(face).isEmpty())return true;
        return false;
    }
    static boolean matchesVariant(String key,JsonObject props){
        if(key.equals("normal")||key.isEmpty())return true;
        for(String pair:key.split(",")){String[] kv=pair.split("=",2);if(kv.length!=2||!props.has(kv[0])||!props.get(kv[0]).getAsString().equals(kv[1]))return false;}return true;
    }
    static boolean matches(JsonObject condition,JsonObject props){
        for(Map.Entry<String,JsonElement> e:condition.entrySet()){
            if(e.getKey().equals("OR")||e.getKey().equals("AND")){
                boolean any=false,all=true;for(JsonElement child:e.getValue().getAsJsonArray()){boolean ok=matches(child.getAsJsonObject(),props);any|=ok;all&=ok;}
                if(!(e.getKey().equals("OR")?any:all))return false;
            }else{
                if(!props.has(e.getKey()))return false;String actual=props.get(e.getKey()).getAsString();boolean ok=false;
                for(String value:e.getValue().getAsString().split("\\|"))ok|=value.equals(actual);if(!ok)return false;
            }
        }return true;
    }
    public static IBakedModel model(BlockPos pos){
        int id=ViaModernStairConnections.state(pos);IBakedModel[] models=baked;if(id<0||id>=models.length)return null;
        IBakedModel model=models[id];
        long seed=MathHelper.getPositionRandom(pos);
        return model instanceof Composite?((Composite)model).select(seed):alternative(model,seed);
    }
    /** Admission checks must not construct weighted multipart models while visiting chunk layers. */
    public static boolean hasModel(int source){
        IBakedModel[] models=baked;return source>=0&&source<models.length&&models[source]!=null;
    }
    /** Whether the source block carries a fluid in addition to its own model. */
    public static boolean hasFluidOverlay(int source){boolean[] fluids=fluidOverlay;return source>=0&&source<fluids.length&&fluids[source];}
    /** Draw waterlogged block geometry in its own pass, leaving the proxy fluid for the translucent pass. */
    public static boolean renderSourceModelThisPass(int source,EnumWorldBlockLayer layer){
        return !hasFluidOverlay(source)||layer==null||layer==ViaModernBlockRenderCatalog.renderLayer(source,layer);
    }
    public static boolean renderFluidOverlayThisPass(int source,EnumWorldBlockLayer layer){
        return hasFluidOverlay(source)&&(layer==null||layer==EnumWorldBlockLayer.TRANSLUCENT);
    }
    private static boolean hasFluidOverlay(String name,JsonObject properties){
        if(properties.has("waterlogged")&&properties.get("waterlogged").getAsBoolean())return true;
        return name.equals("seagrass")||name.equals("tall_seagrass")||name.equals("kelp")||name.equals("kelp_plant");
    }
    /** Never promotes genuine source air or native tile-entity renderers to ordinary models. */
    public static int renderType(Block block,BlockPos pos){
        int nativeType=block.getRenderType();
        if(ViaModernBlockRenderCatalog.invisible(ViaModernWorldProtocol.state(pos)))return -1;
        return block==Blocks.air&&nativeType==-1&&model(pos)!=null?3:nativeType;
    }
    private static IBakedModel alternative(IBakedModel model,long seed){return model instanceof WeightedBakedModel?((WeightedBakedModel)model).getAlternativeModel(seed):model;}
    private static final class Composite implements IBakedModel {
        private final List<BakedQuad> general=new ArrayList<BakedQuad>();
        private final EnumMap<EnumFacing,List<BakedQuad>> faces=new EnumMap<EnumFacing,List<BakedQuad>>(EnumFacing.class);
        private final IBakedModel first;
        private final List<IBakedModel> parts;
        private final boolean weighted;
        Composite(List<IBakedModel> parts){this.parts=parts;first=parts.get(0);boolean random=false;for(EnumFacing f:EnumFacing.values())faces.put(f,new ArrayList<BakedQuad>());for(IBakedModel part:parts){random|=part instanceof WeightedBakedModel;general.addAll(part.getGeneralQuads());for(EnumFacing f:EnumFacing.values())faces.get(f).addAll(part.getFaceQuads(f));}weighted=random;}
        IBakedModel select(long seed){if(!weighted)return this;List<IBakedModel> selected=new ArrayList<IBakedModel>(parts.size());for(IBakedModel part:parts)selected.add(alternative(part,seed));return new Composite(selected);}
        public List<BakedQuad> getFaceQuads(EnumFacing face){return faces.get(face);}
        public List<BakedQuad> getGeneralQuads(){return general;}
        public boolean isAmbientOcclusion(){return first.isAmbientOcclusion();}
        public boolean isGui3d(){return true;}
        public boolean isBuiltInRenderer(){return false;}
        public TextureAtlasSprite getParticleTexture(){return first.getParticleTexture();}
        public ItemCameraTransforms getItemCameraTransforms(){return first.getItemCameraTransforms();}
    }
}
