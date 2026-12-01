package xyz.daikirai.via.modern;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.vecmath.Matrix4f;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ModelBlock;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.IFlexibleBakedModel;
import net.minecraftforge.client.model.IPerspectiveAwareModel;
import org.apache.commons.lang3.tuple.Pair;

/** Keeps modern weapon display data alongside Forge's generated perspective model. */
final class ViaModernWeaponModel implements IPerspectiveAwareModel {
    private final IBakedModel source;
    private final ItemCameraTransforms transforms;

    private ViaModernWeaponModel(IBakedModel source,ItemCameraTransforms transforms) {
        this.source=source;
        this.transforms=transforms;
    }

    static IBakedModel wrap(ModelResourceLocation location,IBakedModel model,IResourceManager resources) throws IOException {
        if(model==null||!"boop".equals(location.getResourceDomain()))return model;
        String name=location.getResourcePath();
        if(!name.startsWith("modern/crossbow")&&!name.endsWith("_spear_in_hand"))return model;
        ResourceLocation path=new ResourceLocation(location.getResourceDomain(),"item/"+name);
        ModelBlock parsed=read(resources,path,new HashSet<ResourceLocation>());
        return new ViaModernWeaponModel(model,parsed.getAllTransforms());
    }

    private static ModelBlock read(IResourceManager resources,ResourceLocation path,Set<ResourceLocation> parents) throws IOException {
        if(parents.size()>=32||!parents.add(path))throw new IOException("Cyclic weapon model parent: "+path);
        ResourceLocation file=new ResourceLocation(path.getResourceDomain(),"models/"+path.getResourcePath()+".json");
        ModelBlock model;
        try(Reader reader=new InputStreamReader(resources.getResource(file).getInputStream(),StandardCharsets.UTF_8)) {
            model=ModelBlock.deserialize(reader);
        }
        ResourceLocation parent=model.getParentLocation();
        if(parent!=null&&!parent.getResourcePath().startsWith("builtin/"))model.parent=read(resources,parent,parents);
        return model;
    }

    // ItemLayerModel.BakedItemModel returns DEFAULT here. Its perspective matrix alone
    // has already combined legacy YXZ rotations, losing the original modern XYZ pose.
    // Read raw display values once per resource bake so custom first-person rendering
    // applies the active pack's authored rotation, translation and scale exactly once.
    public ItemCameraTransforms getItemCameraTransforms(){return transforms;}
    public List<BakedQuad> getGeneralQuads(){return source.getGeneralQuads();}
    public List<BakedQuad> getFaceQuads(EnumFacing face){return source.getFaceQuads(face);}
    public boolean isAmbientOcclusion(){return source.isAmbientOcclusion();}
    public boolean isGui3d(){return source.isGui3d();}
    public boolean isBuiltInRenderer(){return source.isBuiltInRenderer();}
    public TextureAtlasSprite getParticleTexture(){return source.getParticleTexture();}
    public VertexFormat getFormat(){return source instanceof IFlexibleBakedModel?((IFlexibleBakedModel)source).getFormat():DefaultVertexFormats.ITEM;}

    public Pair<? extends IFlexibleBakedModel,Matrix4f> handlePerspective(ItemCameraTransforms.TransformType type) {
        if(source instanceof IPerspectiveAwareModel) {
            Pair<? extends IFlexibleBakedModel,Matrix4f> selected=((IPerspectiveAwareModel)source).handlePerspective(type);
            IBakedModel mesh=selected.getLeft();
            return Pair.of(mesh==source?this:mesh==null?null:new ViaModernWeaponModel(mesh,transforms),selected.getRight());
        }
        return IPerspectiveAwareModel.MapWrapper.handlePerspective(this,
                IPerspectiveAwareModel.MapWrapper.getTransforms(transforms),type);
    }
}
