package xyz.daikirai.via.modern;

import java.util.*;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.client.model.IFlexibleBakedModel;
import net.minecraftforge.client.model.IPerspectiveAwareModel;
import org.apache.commons.lang3.tuple.Pair;
import javax.vecmath.Matrix4f;

/** Bakes official item tint colours into vertices so a downgraded carrier cannot recolour them. */
class ViaModernBlockItemModel implements IFlexibleBakedModel {
    private final IBakedModel source;
    private final ItemCameraTransforms transforms;
    private final List<BakedQuad> general;
    private final EnumMap<EnumFacing,List<BakedQuad>> faces=new EnumMap<EnumFacing,List<BakedQuad>>(EnumFacing.class);

    static IBakedModel wrap(IBakedModel source,int[] tints) {
        return new Perspective(source,tints,null,false,null);
    }

    static IBakedModel special(IBakedModel source,ItemCameraTransforms transforms,int[] tints,float[] matrix) {
        return new Perspective(source,tints,transforms,true,matrix);
    }

    private ViaModernBlockItemModel(IBakedModel source,int[] tints,ItemCameraTransforms transforms,boolean normals,float[] matrix) {
        this.source=source;this.transforms=transforms;
        general=colour(source.getGeneralQuads(),tints,normals,matrix);
        for(EnumFacing face:EnumFacing.values())faces.put(face,colour(source.getFaceQuads(face),tints,normals,matrix));
    }

    private static List<BakedQuad> colour(List<BakedQuad> quads,int[] tints,boolean normals,float[] matrix) {
        if(quads==null||quads.isEmpty())return Collections.emptyList();
        List<BakedQuad> result=new ArrayList<BakedQuad>(quads.size());
        for(BakedQuad quad:quads) {
            int[] data=quad.getVertexData().clone();
            int tint=quad.getTintIndex(),rgb=tint>=0&&tint<tints.length?tints[tint]:0xFFFFFF;
            EnumFacing face=quad.getFace();
            if(matrix!=null)face=EnumFacing.getFacingFromVector(
                    matrix[0]*face.getFrontOffsetX()+matrix[1]*face.getFrontOffsetY()+matrix[2]*face.getFrontOffsetZ(),
                    matrix[4]*face.getFrontOffsetX()+matrix[5]*face.getFrontOffsetY()+matrix[6]*face.getFrontOffsetZ(),
                    matrix[8]*face.getFrontOffsetX()+matrix[9]*face.getFrontOffsetY()+matrix[10]*face.getFrontOffsetZ());
            for(int vertex=0;vertex<4;vertex++) {
                int stride=data.length/4,offset=vertex*stride;
                if(matrix!=null) {
                    float x=Float.intBitsToFloat(data[offset]),y=Float.intBitsToFloat(data[offset+1]),z=Float.intBitsToFloat(data[offset+2]);
                    data[offset]=Float.floatToRawIntBits(matrix[0]*x+matrix[1]*y+matrix[2]*z+matrix[3]);
                    data[offset+1]=Float.floatToRawIntBits(matrix[4]*x+matrix[5]*y+matrix[6]*z+matrix[7]);
                    data[offset+2]=Float.floatToRawIntBits(matrix[8]*x+matrix[9]*y+matrix[10]*z+matrix[11]);
                }
                int colour=data[offset+3],r=(colour&255)*((rgb>>16)&255)/255,g=((colour>>8)&255)*((rgb>>8)&255)/255,b=((colour>>16)&255)*(rgb&255)/255;
                data[offset+3]=(colour&0xFF000000)|(b<<16)|(g<<8)|r;
                if(normals&&stride==7)data[offset+6]=(face.getFrontOffsetX()*127&255)|((face.getFrontOffsetY()*127&255)<<8)|((face.getFrontOffsetZ()*127&255)<<16);
            }
            result.add(new BakedQuad(data,-1,face));
        }
        return Collections.unmodifiableList(result);
    }

    public List<BakedQuad> getGeneralQuads(){return general;}
    public List<BakedQuad> getFaceQuads(EnumFacing face){return faces.get(face);}
    public boolean isAmbientOcclusion(){return source.isAmbientOcclusion();}
    public boolean isGui3d(){return source.isGui3d();}
    public boolean isBuiltInRenderer(){return false;}
    public TextureAtlasSprite getParticleTexture(){return source.getParticleTexture();}
    public ItemCameraTransforms getItemCameraTransforms(){return transforms==null?source.getItemCameraTransforms():transforms;}
    public VertexFormat getFormat(){return source instanceof IFlexibleBakedModel?((IFlexibleBakedModel)source).getFormat():DefaultVertexFormats.ITEM;}

    /**
     * Modern GUI transforms are complete poses, whereas 1.8 first applies a cube rotation,
     * a different cube/icon scale and a further half scale in RenderItem.renderItem.
     * Cancel that native baseline before applying the official XYZ pose exactly once.
     * Keeping this in the model also covers inventory, hotbar and other native GUI callers.
     */
    static Matrix4f guiMatrix(Matrix4f modern,boolean gui3d) {
        Matrix4f nativeBase=scale(gui3d?20F:32F,gui3d?20F:32F,gui3d?-20F:-32F);
        if(gui3d) {
            nativeBase.mul(rotation(0,210F));
            nativeBase.mul(rotation(1,-135F));
        } else nativeBase.mul(rotation(0,180F));
        nativeBase.invert();
        nativeBase.mul(scale(16F,-16F,16F));
        if(modern!=null)nativeBase.mul(modern);
        nativeBase.mul(scale(2F,2F,2F));
        return nativeBase;
    }

    static Matrix4f itemMatrix(ItemTransformVec3f transform,boolean modern) {
        Matrix4f result=new Matrix4f();result.setIdentity();
        result.m03=transform.translation.x;result.m13=transform.translation.y;result.m23=transform.translation.z;
        if(modern) {
            result.mul(rotation(0,transform.rotation.x));
            result.mul(rotation(1,transform.rotation.y));
        } else {
            result.mul(rotation(1,transform.rotation.y));
            result.mul(rotation(0,transform.rotation.x));
        }
        result.mul(rotation(2,transform.rotation.z));
        result.mul(scale(transform.scale.x,transform.scale.y,transform.scale.z));
        return result;
    }

    private static Matrix4f scale(float x,float y,float z) {
        Matrix4f result=new Matrix4f();result.setIdentity();result.m00=x;result.m11=y;result.m22=z;return result;
    }

    private static Matrix4f rotation(int axis,float degrees) {
        Matrix4f result=new Matrix4f();float radians=(float)Math.toRadians(degrees);
        if(axis==0)result.rotX(radians);else if(axis==1)result.rotY(radians);else result.rotZ(radians);
        return result;
    }

    private static final class Perspective extends ViaModernBlockItemModel implements IPerspectiveAwareModel {
        private final IPerspectiveAwareModel perspective;private final int[] tints;
        Perspective(IBakedModel source,int[] tints,ItemCameraTransforms transforms,boolean normals,float[] matrix) {
            super(source,tints,transforms,normals,matrix);
            perspective=transforms==null&&source instanceof IPerspectiveAwareModel?(IPerspectiveAwareModel)source:null;
            this.tints=tints;
        }
        public Pair<? extends IFlexibleBakedModel,Matrix4f> handlePerspective(ItemCameraTransforms.TransformType type) {
            Pair<? extends IFlexibleBakedModel,Matrix4f> value=perspective==null
                    ?Pair.of(this,itemMatrix(getItemCameraTransforms().getTransform(type),type==ItemCameraTransforms.TransformType.GUI))
                    :perspective.handlePerspective(type);
            IFlexibleBakedModel model=value.getLeft()==perspective||value.getLeft()==this?this
                    :value.getLeft()==null?null:(IFlexibleBakedModel)wrap(value.getLeft(),tints);
            Matrix4f pose=value.getRight();
            if(type==ItemCameraTransforms.TransformType.FIRST_PERSON) {
                // The 1.8 hand renderer already applies its native held-item scale and pose.
                // Modern block JSON adds another small first-person scale, making blocks much
                // smaller than ordinary 1.8 block items. Preserve model geometry, not that
                // second camera-space scale/rotation; GUI and dropped-item poses stay modern.
                pose=new Matrix4f();
                pose.setIdentity();
            }
            if(type==ItemCameraTransforms.TransformType.GUI) {
                // Forge's vanilla-model wrapper also stores the raw JSON transform, but its
                // perspective matrix has already used 1.8's YXZ order. Read the raw pose for
                // modern XYZ; generated layer models expose DEFAULT and retain their matrix.
                ItemTransformVec3f raw=getItemCameraTransforms().gui;
                if(raw!=ItemTransformVec3f.DEFAULT)pose=itemMatrix(raw,true);
                pose=guiMatrix(pose,isGui3d());
            }
            return Pair.of(model,pose);
        }
    }
}
