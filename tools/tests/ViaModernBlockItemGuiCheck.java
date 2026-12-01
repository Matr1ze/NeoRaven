package xyz.daikirai.via.modern;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.vecmath.Matrix4f;
import javax.vecmath.Vector4f;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.*;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.client.model.*;
import org.apache.commons.lang3.tuple.Pair;

/** Actual 1.8 GUI baseline + production model vs the 26.3 JOML XYZ item-pose pipeline. */
public final class ViaModernBlockItemGuiCheck {
    private static int assertions,models,points,negative;
    public static void main(String[] args)throws Exception {
        JsonObject catalog=read("assets/boop/via/modern-block-items.json");
        Set<String> paths=new LinkedHashSet<String>();
        for(JsonElement value:catalog.getAsJsonArray("items")) {
            JsonObject entry=value.getAsJsonObject();paths.add(entry.get("model").getAsString());
            if(entry.has("caseModels"))for(JsonElement variant:entry.getAsJsonArray("caseModels"))paths.add(variant.getAsJsonObject().get("model").getAsString());
        }
        for(String path:paths) {
            ModelBlock parsed;
            try(Reader reader=reader("assets/boop/models/item/"+path.substring(5)+".json")) {parsed=ModelBlock.deserialize(reader);}
            ItemCameraTransforms transforms=parsed.getAllTransforms();
            for(boolean gui3d:new boolean[]{true,false}) {
                Model original=new Model(transforms,gui3d);
                IBakedModel wrapped=ViaModernBlockItemModel.wrap(original,new int[0]);
                require(wrapped instanceof IPerspectiveAwareModel,"Every modern block item exposes the corrected GUI perspective");
                Pair<? extends IFlexibleBakedModel,Matrix4f> view=((IPerspectiveAwareModel)wrapped).handlePerspective(ItemCameraTransforms.TransformType.GUI);
                require(view.getLeft()==wrapped,"Ordinary GUI perspective preserves the selected mesh");
                verifyPose(path,transforms.gui,gui3d,view.getRight());
                IFlexibleBakedModel forgeSource=new IPerspectiveAwareModel.MapWrapper(new IFlexibleBakedModel.Wrapper(original,DefaultVertexFormats.ITEM),
                        IPerspectiveAwareModel.MapWrapper.getTransforms(transforms));
                IBakedModel forgeView=ViaModernBlockItemModel.wrap(forgeSource,new int[0]);
                verifyPose(path+" Forge MapWrapper",transforms.gui,gui3d,((IPerspectiveAwareModel)forgeView).handlePerspective(ItemCameraTransforms.TransformType.GUI).getRight());
                Matrix4f old=baseline(gui3d);old.mul(legacy(transforms.gui));old.mul(scale(.5F,.5F,.5F));old.mul(center());
                if(!same(old,official(transforms.gui)))negative++;
                for(ItemCameraTransforms.TransformType type:ItemCameraTransforms.TransformType.values())if(type!=ItemCameraTransforms.TransformType.GUI) {
                    Matrix4f other=((IPerspectiveAwareModel)wrapped).handlePerspective(type).getRight();
                    if(type==ItemCameraTransforms.TransformType.FIRST_PERSON) {
                        Matrix4f identity=new Matrix4f();identity.setIdentity();
                        require(same(other,identity),"Modern block hand pose uses the ordinary 1.8.9 baseline: "+path);
                    } else require(same(other,legacy(transforms.getTransform(type))),"Dropped-item native transform is preserved: "+path+" "+type);
                }
                IBakedModel special=ViaModernBlockItemModel.special(original,transforms,new int[0],null);
                verifyPose(path+" special",transforms.gui,gui3d,((IPerspectiveAwareModel)special).handlePerspective(ItemCameraTransforms.TransformType.GUI).getRight());
            }
            models++;
        }
        ItemTransformVec3f translated=new ItemTransformVec3f(new org.lwjgl.util.vector.Vector3f(),new org.lwjgl.util.vector.Vector3f(0,.125F,0),new org.lwjgl.util.vector.Vector3f(1,1,1));
        Flexible generated=new Flexible(legacy(translated));
        IBakedModel generatedView=ViaModernBlockItemModel.wrap(generated,new int[0]);
        Pair<? extends IFlexibleBakedModel,Matrix4f> selected=((IPerspectiveAwareModel)generatedView).handlePerspective(ItemCameraTransforms.TransformType.GUI);
        require(selected.getLeft()!=null&&selected.getLeft()!=generated.other,"A Forge generated model's alternate culled GUI mesh keeps the wrapper");
        verifyPose("generated translated amethyst",translated,false,selected.getRight());
        Pair<? extends IFlexibleBakedModel,Matrix4f> hand=((IPerspectiveAwareModel)generatedView).handlePerspective(ItemCameraTransforms.TransformType.FIRST_PERSON);
        Matrix4f identity=new Matrix4f();identity.setIdentity();
        require(same(hand.getRight(),identity),"Forge generated block hand pose uses ordinary 1.8.9 baseline");
        require(negative>100,"Old double-transform implementation fails the modern pose oracle");
        System.out.println("PASS ViaModernBlockItemGuiCheck ("+assertions+" assertions; "+models+" official model poses, "+points+" corner comparisons; old GUI baseline rejected for "+negative+" cases; JOML 26.3 pose oracle; no OpenGL or sockets)");
    }

    private static void verifyPose(String name,ItemTransformVec3f transform,boolean gui3d,Matrix4f correction) {
        Matrix4f actual=baseline(gui3d);actual.mul(correction);actual.mul(scale(.5F,.5F,.5F));actual.mul(center());
        Matrix4f expected=official(transform);
        for(int corner=0;corner<8;corner++) {
            Vector4f a=new Vector4f(corner&1,(corner>>1)&1,(corner>>2)&1,1),e=new Vector4f(a);actual.transform(a);expected.transform(e);
            require(Math.abs(a.x-e.x)<.00008F&&Math.abs(a.y-e.y)<.00008F&&Math.abs(a.z-e.z)<.00008F,"Modern GUI pose matches 26.3: "+name+" corner "+corner+" actual="+a+" expected="+e);points++;
        }
    }
    private static Matrix4f official(ItemTransformVec3f t) {
        org.joml.Matrix4f oracle=new org.joml.Matrix4f().scaling(16,-16,16)
                .translate(t.translation.x,t.translation.y,t.translation.z)
                .rotateXYZ((float)Math.toRadians(t.rotation.x),(float)Math.toRadians(t.rotation.y),(float)Math.toRadians(t.rotation.z))
                .scale(t.scale.x,t.scale.y,t.scale.z).translate(-.5F,-.5F,-.5F);
        Matrix4f result=new Matrix4f();float[] values=oracle.get(new float[16]);
        for(int row=0;row<4;row++)for(int column=0;column<4;column++)result.setElement(row,column,values[column*4+row]);return result;
    }
    private static Matrix4f baseline(boolean cube) {
        Matrix4f m=scale(cube?20:32,cube?20:32,cube?-20:-32);
        if(cube){m.mul(rotate(0,210));m.mul(rotate(1,-135));}else m.mul(rotate(0,180));return m;
    }
    private static Matrix4f legacy(ItemTransformVec3f t) {
        Matrix4f m=new Matrix4f();m.setIdentity();m.m03=t.translation.x;m.m13=t.translation.y;m.m23=t.translation.z;
        m.mul(rotate(1,t.rotation.y));m.mul(rotate(0,t.rotation.x));m.mul(rotate(2,t.rotation.z));m.mul(scale(t.scale.x,t.scale.y,t.scale.z));return m;
    }
    private static Matrix4f center(){Matrix4f m=new Matrix4f();m.setIdentity();m.m03=m.m13=m.m23=-.5F;return m;}
    private static Matrix4f scale(float x,float y,float z){Matrix4f m=new Matrix4f();m.setIdentity();m.m00=x;m.m11=y;m.m22=z;return m;}
    private static Matrix4f rotate(int axis,float degrees){Matrix4f m=new Matrix4f();float r=(float)Math.toRadians(degrees);if(axis==0)m.rotX(r);else if(axis==1)m.rotY(r);else m.rotZ(r);return m;}
    private static boolean same(Matrix4f a,Matrix4f b){for(int r=0;r<4;r++)for(int c=0;c<4;c++)if(Math.abs(a.getElement(r,c)-b.getElement(r,c))>.00008F)return false;return true;}
    private static Reader reader(String name)throws IOException {InputStream s=ViaModernBlockItemGuiCheck.class.getClassLoader().getResourceAsStream(name);if(s==null)throw new FileNotFoundException(name);return new InputStreamReader(s,StandardCharsets.UTF_8);}
    private static JsonObject read(String name)throws IOException {try(Reader r=reader(name)){return new JsonParser().parse(r).getAsJsonObject();}}
    private static void require(boolean c,String message){assertions++;if(!c)throw new AssertionError(message);}
    private static class Model implements IBakedModel {
        final ItemCameraTransforms transforms;final boolean cube;
        Model(ItemCameraTransforms t,boolean cube){transforms=t;this.cube=cube;}
        public List<BakedQuad> getGeneralQuads(){return Collections.emptyList();}
        public List<BakedQuad> getFaceQuads(EnumFacing f){return Collections.emptyList();}
        public boolean isAmbientOcclusion(){return true;}public boolean isGui3d(){return cube;}public boolean isBuiltInRenderer(){return false;}
        public TextureAtlasSprite getParticleTexture(){return null;}public ItemCameraTransforms getItemCameraTransforms(){return transforms;}
    }
    private static final class Flexible extends Model implements IPerspectiveAwareModel {
        final Matrix4f matrix;final IFlexibleBakedModel other;
        Flexible(Matrix4f matrix){super(ItemCameraTransforms.DEFAULT,false);this.matrix=matrix;other=new IFlexibleBakedModel(){
            public VertexFormat getFormat(){return DefaultVertexFormats.ITEM;}public List<BakedQuad> getGeneralQuads(){return Collections.emptyList();}public List<BakedQuad> getFaceQuads(EnumFacing f){return Collections.emptyList();}
            public boolean isAmbientOcclusion(){return true;}public boolean isGui3d(){return false;}public boolean isBuiltInRenderer(){return false;}
            public TextureAtlasSprite getParticleTexture(){return null;}public ItemCameraTransforms getItemCameraTransforms(){return ItemCameraTransforms.DEFAULT;}
        };}
        public VertexFormat getFormat(){return DefaultVertexFormats.ITEM;}
        public Pair<? extends IFlexibleBakedModel,Matrix4f> handlePerspective(ItemCameraTransforms.TransformType type){return Pair.of(other,matrix);}
    }
}
