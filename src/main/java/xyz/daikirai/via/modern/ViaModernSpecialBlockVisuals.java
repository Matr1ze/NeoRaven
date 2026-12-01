package xyz.daikirai.via.modern;

import com.google.gson.*;
import java.io.*;
import java.util.*;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.util.*;

/** Official static block-entity meshes exported before adapting them to the 1.8 atlas. */
public final class ViaModernSpecialBlockVisuals {
    private static JsonObject definitions;
    private static volatile int[] bindings=new int[0];
    private static volatile IBakedModel[] meshes=new IBakedModel[0];
    private ViaModernSpecialBlockVisuals() { }

    static void stitch(TextureMap atlas) {
        definitions=null;bindings=new int[0];
        try(InputStream in=ViaModernSpecialBlockVisuals.class.getResourceAsStream("/assets/boop/via/modern-special-blocks.json")) {
            if(in==null)return;
            definitions=new JsonParser().parse(new InputStreamReader(in,"UTF-8")).getAsJsonObject();
            for(JsonElement texture:definitions.getAsJsonArray("textures"))ViaModernTextureResolver.register(atlas,new ResourceLocation(texture.getAsString()));
        } catch(Exception failure) {
            definitions=null;ViaClient.LOGGER.error("Modern special-block texture registration failed",failure);
        }
    }

    static int bake(TextureMap atlas,IBakedModel[] states) {
        if(definitions==null)return 0;
        JsonArray sourceModels=definitions.getAsJsonArray("models"),sourceTextures=definitions.getAsJsonArray("textures");
        TextureAtlasSprite[] textures=new TextureAtlasSprite[sourceTextures.size()];
        for(int i=0;i<textures.length;i++)textures[i]=ViaModernTextureResolver.sprite(atlas,new ResourceLocation(sourceTextures.get(i).getAsString()));
        IBakedModel[] models=new IBakedModel[sourceModels.size()];
        for(int i=0;i<models.length;i++)try {
            JsonObject source=sourceModels.get(i).getAsJsonObject();
            List<BakedQuad> quads=new ArrayList<BakedQuad>();
            TextureAtlasSprite particle=null;
            for(JsonElement element:source.getAsJsonArray("quads")) {
                JsonArray quad=element.getAsJsonArray();
                if(quad.size()!=24)throw new IOException("Expected texture, normal and four position/UV vertices");
                TextureAtlasSprite texture=textures[quad.get(0).getAsInt()];if(particle==null)particle=texture;
                EnumFacing face=EnumFacing.getFacingFromVector(quad.get(1).getAsFloat(),quad.get(2).getAsFloat(),quad.get(3).getAsFloat());
                int[] data=new int[28];
                for(int vertex=0;vertex<4;vertex++) {
                    int input=4+vertex*5,output=vertex*7;
                    for(int axis=0;axis<3;axis++)data[output+axis]=Float.floatToRawIntBits(quad.get(input+axis).getAsFloat());
                    data[output+3]=-1;
                    data[output+4]=Float.floatToRawIntBits(texture.getInterpolatedU(quad.get(input+3).getAsDouble()*16.0D));
                    data[output+5]=Float.floatToRawIntBits(texture.getInterpolatedV(quad.get(input+4).getAsDouble()*16.0D));
                }
                quads.add(new BakedQuad(data,-1,face));
            }
            if(particle!=null&&!quads.isEmpty())models[i]=new Mesh(quads,particle);
        } catch(Exception failure) {
            ViaClient.LOGGER.error("Modern special-block mesh {} failed",i,failure);
        }
        JsonArray sourceStates=definitions.getAsJsonArray("states");int[] mapped=new int[states.length];Arrays.fill(mapped,-1);int count=0;
        for(int id=0;id<states.length&&id<sourceStates.size();id++) {
            int index=sourceStates.get(id).getAsInt();
            if(index>=0&&index<models.length&&models[index]!=null){states[id]=models[index];mapped[id]=index;count++;}
        }
        meshes=models;bindings=mapped;return count;
    }

    public static boolean replacesNativeRenderer(int source) {
        int[] states=bindings;return source>=0&&source<states.length&&states[source]>=0;
    }

    static IBakedModel itemSource(int source) {
        int[] states=bindings;IBakedModel[] models=meshes;
        if(source<0||source>=states.length)return null;
        int id=states[source];return id<0||id>=models.length?null:models[id];
    }

    private static final class Mesh implements IBakedModel {
        private final List<BakedQuad> quads;private final TextureAtlasSprite particle;
        Mesh(List<BakedQuad> quads,TextureAtlasSprite particle){this.quads=Collections.unmodifiableList(quads);this.particle=particle;}
        public List<BakedQuad> getFaceQuads(EnumFacing face){return Collections.emptyList();}
        public List<BakedQuad> getGeneralQuads(){return quads;}
        public boolean isAmbientOcclusion(){return false;}
        public boolean isGui3d(){return true;}
        public boolean isBuiltInRenderer(){return false;}
        public TextureAtlasSprite getParticleTexture(){return particle;}
        public ItemCameraTransforms getItemCameraTransforms(){return ItemCameraTransforms.DEFAULT;}
    }
}
