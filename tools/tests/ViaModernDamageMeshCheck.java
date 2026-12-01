package xyz.daikirai.via.modern;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.*;
import net.minecraft.util.*;
/** Bake actual imported honey geometry and apply the native breaking-sprite builder used by the hook. */
public final class ViaModernDamageMeshCheck {
    private static int assertions;
    public static void main(String[] args)throws Exception{
        ModelBlock raw;try(Reader r=Files.newBufferedReader(Paths.get(args[0],"src/main/resources/assets/boop/models/modern/block/honey_block.json"))){raw=ModelBlock.deserialize(r);}
        FaceBakery bakery=new FaceBakery();TextureAtlasSprite sourceSprite=new Sprite("source"),damageSprite=new Sprite("damage");
        final List<BakedQuad> originals=new ArrayList<BakedQuad>();
        for(BlockPart part:raw.getElements())for(Map.Entry<EnumFacing,BlockPartFace> face:part.mapFaces.entrySet())originals.add(bakery.makeBakedQuad(part.positionFrom,part.positionTo,face.getValue(),sourceSprite,face.getKey(),ModelRotation.X0_Y0,part.partRotation,false,part.shade));
        IBakedModel source=new IBakedModel(){
            public List<BakedQuad> getGeneralQuads(){return originals;}public List<BakedQuad> getFaceQuads(EnumFacing face){return Collections.emptyList();}
            public boolean isAmbientOcclusion(){return false;}public boolean isGui3d(){return true;}public boolean isBuiltInRenderer(){return false;}
            public TextureAtlasSprite getParticleTexture(){return sourceSprite;}public ItemCameraTransforms getItemCameraTransforms(){return ItemCameraTransforms.DEFAULT;}
        };
        IBakedModel damage=new SimpleBakedModel.Builder(source,damageSprite).makeBakedModel();
        require(originals.size()==12&&damage.getGeneralQuads().size()==12,"Honey's outer and inset source geometry both reach the damage layer");
        boolean inset=false;
        for(int i=0;i<originals.size();i++){
            int[] before=originals.get(i).getVertexData(),after=damage.getGeneralQuads().get(i).getVertexData();require(before.length==after.length,"Native breaking model retains source vertex format");
            for(int v=0;v<4;v++)for(int axis=0;axis<3;axis++){
                require(before[v*7+axis]==after[v*7+axis],"Breaking sprite cannot replace source vertex geometry");
                float coordinate=Float.intBitsToFloat(after[v*7+axis]);if(coordinate==0.0625F||coordinate==0.9375F)inset=true;
            }
        }
        require(inset,"Modern 1/16 inset survives; no legacy full cube stand-in");
        System.out.println("PASS ViaModernDamageMeshCheck ("+assertions+" assertions; actual imported honey quads through native SimpleBakedModel breaking sprite builder; no OpenGL)");
    }
    private static final class Sprite extends TextureAtlasSprite{Sprite(String name){super("boop:test_"+name);setIconWidth(16);setIconHeight(16);initSprite(16,16,0,0,false);}}
    private static void require(boolean value,String message){assertions++;if(!value)throw new AssertionError(message);}
}
