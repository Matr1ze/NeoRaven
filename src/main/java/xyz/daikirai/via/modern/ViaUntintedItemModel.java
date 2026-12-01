package xyz.daikirai.via.modern;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.client.model.IFlexibleBakedModel;
import net.minecraftforge.client.model.IPerspectiveAwareModel;
import org.apache.commons.lang3.tuple.Pair;
import javax.vecmath.Matrix4f;

/** Fully colored modern icons must not inherit potion, egg, block or leather proxy tint. */
class ViaUntintedItemModel implements IBakedModel {
    private final IBakedModel source;
    private final List<BakedQuad> general;
    private final Map<EnumFacing, List<BakedQuad>> faces =
            new EnumMap<EnumFacing, List<BakedQuad>>(EnumFacing.class);

    static IBakedModel wrap(IBakedModel source) {
        if (source.isBuiltInRenderer()) return source;
        boolean tinted = tinted(source.getGeneralQuads());
        for (EnumFacing face : EnumFacing.values()) tinted |= tinted(source.getFaceQuads(face));
        if (!tinted) return source;
        if (source instanceof IPerspectiveAwareModel)
            return new Perspective((IPerspectiveAwareModel) source);
        if (source instanceof IFlexibleBakedModel) return new Flexible((IFlexibleBakedModel) source);
        return new ViaUntintedItemModel(source);
    }

    private ViaUntintedItemModel(IBakedModel source) {
        this.source = source;
        this.general = clearTint(source.getGeneralQuads());
        for (EnumFacing face : EnumFacing.values()) faces.put(face, clearTint(source.getFaceQuads(face)));
    }

    private static boolean tinted(List<BakedQuad> quads) {
        if (quads != null) for (BakedQuad quad : quads) if (quad.hasTintIndex()) return true;
        return false;
    }

    private static List<BakedQuad> clearTint(List<BakedQuad> quads) {
        if (quads == null || quads.isEmpty()) return Collections.emptyList();
        List<BakedQuad> result = new ArrayList<BakedQuad>(quads.size());
        for (BakedQuad quad : quads) result.add(quad.hasTintIndex()
                ? new BakedQuad(quad.getVertexData(), -1, quad.getFace()) : quad);
        return Collections.unmodifiableList(result);
    }

    public List<BakedQuad> getFaceQuads(EnumFacing face) { return faces.get(face); }
    public List<BakedQuad> getGeneralQuads() { return general; }
    public boolean isAmbientOcclusion() { return source.isAmbientOcclusion(); }
    public boolean isGui3d() { return source.isGui3d(); }
    public boolean isBuiltInRenderer() { return source.isBuiltInRenderer(); }
    public TextureAtlasSprite getParticleTexture() { return source.getParticleTexture(); }
    public ItemCameraTransforms getItemCameraTransforms() { return source.getItemCameraTransforms(); }

    /** Forge's generated models carry their vertex format separately from the vanilla model. */
    private static class Flexible extends ViaUntintedItemModel implements IFlexibleBakedModel {
        private final IFlexibleBakedModel flexible;

        Flexible(IFlexibleBakedModel source) {
            super(source);
            flexible = source;
        }

        public VertexFormat getFormat() { return flexible.getFormat(); }
    }

    /**
     * Generated Forge items return DEFAULT from getItemCameraTransforms(); their real hand
     * matrices live here. Keep this interface visible to ForgeHooksClient after removing tint.
     */
    private static final class Perspective extends Flexible implements IPerspectiveAwareModel {
        private final IPerspectiveAwareModel perspective;
        private final Map<ItemCameraTransforms.TransformType, IFlexibleBakedModel> originals =
                new EnumMap<ItemCameraTransforms.TransformType, IFlexibleBakedModel>(ItemCameraTransforms.TransformType.class);
        private final Map<ItemCameraTransforms.TransformType, IFlexibleBakedModel> views =
                new EnumMap<ItemCameraTransforms.TransformType, IFlexibleBakedModel>(ItemCameraTransforms.TransformType.class);

        Perspective(IPerspectiveAwareModel source) {
            super(source);
            perspective = source;
        }

        public Pair<? extends IFlexibleBakedModel, Matrix4f> handlePerspective(ItemCameraTransforms.TransformType type) {
            Pair<? extends IFlexibleBakedModel, Matrix4f> result = perspective.handlePerspective(type);
            IFlexibleBakedModel original = result.getLeft();
            // The usual generated model returns itself. Returning this view avoids both lost
            // tint protection and recursively wrapping the same perspective model.
            if (original == perspective) return Pair.of(this, result.getRight());
            if (original == null) return result;
            IFlexibleBakedModel view = views.get(type);
            if (originals.get(type) != original || view == null) {
                view = (IFlexibleBakedModel) wrap(original);
                originals.put(type, original);
                views.put(type, view);
            }
            return Pair.of(view, result.getRight());
        }
    }
}
