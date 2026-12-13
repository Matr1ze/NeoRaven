package xyz.daikirai.via.modern;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import javax.vecmath.Matrix4f;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.client.model.IFlexibleBakedModel;
import net.minecraftforge.client.model.IPerspectiveAwareModel;
import org.apache.commons.lang3.tuple.Pair;

/** Adds a material-colored icon decoration while retaining the selected pack/base model. */
public final class ViaArmorTrimItemModels {
    private static final String[] PALETTES = {"amethyst", "copper", "copper_darker", "diamond", "diamond_darker",
            "emerald", "gold", "gold_darker", "iron", "iron_darker", "lapis", "netherite", "netherite_darker",
            "quartz", "redstone", "resin"};
    private static final Map<IBakedModel, Map<IBakedModel, IBakedModel>> CACHE =
            new IdentityHashMap<IBakedModel, Map<IBakedModel, IBakedModel>>();
    private static IBakedModel generation;

    private ViaArmorTrimItemModels() { }

    public static List<ModelResourceLocation> locations() {
        List<ModelResourceLocation> result = new ArrayList<ModelResourceLocation>();
        for (String piece : new String[]{"helmet", "chestplate", "leggings", "boots"})
            for (String material : PALETTES) result.add(location(piece, material));
        return result;
    }

    public static ModelResourceLocation overlayLocation(ItemStack stack) {
        String piece = ViaArmorTrims.piece(stack), palette = ViaArmorTrims.palette(stack);
        return piece == null || palette == null ? null : location(piece, palette);
    }

    private static ModelResourceLocation location(String piece, String material) {
        return new ModelResourceLocation("boop:armor_trim/" + piece + "_" + material, "inventory");
    }

    public static IBakedModel select(ItemStack stack, ModelManager manager, IBakedModel ordinary) {
        ModelResourceLocation location = overlayLocation(stack);
        if (location == null || manager == null || ordinary == null || ordinary.isBuiltInRenderer()) return ordinary;
        IBakedModel missing = manager.getMissingModel();
        if (generation != missing) { generation = missing; CACHE.clear(); }
        IBakedModel overlay = manager.getModel(location);
        if (overlay == null || overlay == missing || overlay.isBuiltInRenderer()) return ordinary;
        if (ordinary instanceof Composite) ordinary = ((Composite) ordinary).base;
        Map<IBakedModel, IBakedModel> byOverlay = CACHE.get(ordinary);
        if (byOverlay == null) { byOverlay = new IdentityHashMap<IBakedModel, IBakedModel>(); CACHE.put(ordinary, byOverlay); }
        IBakedModel result = byOverlay.get(overlay);
        if (result == null) { result = combine(ordinary, overlay); byOverlay.put(overlay, result); }
        return result;
    }

    static IBakedModel combine(IBakedModel base, IBakedModel overlay) {
        IBakedModel untinted = ViaUntintedItemModel.wrap(overlay);
        if (base instanceof IPerspectiveAwareModel) return new Perspective((IPerspectiveAwareModel) base, untinted);
        if (base instanceof IFlexibleBakedModel) return new Flexible((IFlexibleBakedModel) base, untinted);
        return new Composite(base, untinted);
    }

    private static class Composite implements IBakedModel {
        final IBakedModel base, overlay;
        private final List<BakedQuad> general;
        private final Map<EnumFacing, List<BakedQuad>> faces = new EnumMap<EnumFacing, List<BakedQuad>>(EnumFacing.class);

        Composite(IBakedModel base, IBakedModel overlay) {
            this.base = base; this.overlay = overlay;
            general = merge(base.getGeneralQuads(), overlay.getGeneralQuads());
            for (EnumFacing face : EnumFacing.values()) faces.put(face, merge(base.getFaceQuads(face), overlay.getFaceQuads(face)));
        }
        private static List<BakedQuad> merge(List<BakedQuad> a, List<BakedQuad> b) {
            List<BakedQuad> result = new ArrayList<BakedQuad>();
            if (a != null) result.addAll(a);
            if (b != null) result.addAll(b);
            return Collections.unmodifiableList(result);
        }
        public List<BakedQuad> getGeneralQuads() { return general; }
        public List<BakedQuad> getFaceQuads(EnumFacing face) { return faces.get(face); }
        public boolean isAmbientOcclusion() { return base.isAmbientOcclusion(); }
        public boolean isGui3d() { return base.isGui3d(); }
        public boolean isBuiltInRenderer() { return base.isBuiltInRenderer(); }
        public TextureAtlasSprite getParticleTexture() { return base.getParticleTexture(); }
        public ItemCameraTransforms getItemCameraTransforms() { return base.getItemCameraTransforms(); }
    }

    private static class Flexible extends Composite implements IFlexibleBakedModel {
        private final IFlexibleBakedModel flexible;
        Flexible(IFlexibleBakedModel base, IBakedModel overlay) { super(base, overlay); flexible = base; }
        public VertexFormat getFormat() { return flexible.getFormat(); }
    }

    private static final class Perspective extends Flexible implements IPerspectiveAwareModel {
        private final IPerspectiveAwareModel perspective;
        private final Map<ItemCameraTransforms.TransformType, IFlexibleBakedModel> originals =
                new EnumMap<ItemCameraTransforms.TransformType, IFlexibleBakedModel>(ItemCameraTransforms.TransformType.class);
        private final Map<ItemCameraTransforms.TransformType, IFlexibleBakedModel> views =
                new EnumMap<ItemCameraTransforms.TransformType, IFlexibleBakedModel>(ItemCameraTransforms.TransformType.class);
        Perspective(IPerspectiveAwareModel base, IBakedModel overlay) { super(base, overlay); perspective = base; }
        public Pair<? extends IFlexibleBakedModel, Matrix4f> handlePerspective(ItemCameraTransforms.TransformType type) {
            Pair<? extends IFlexibleBakedModel, Matrix4f> result = perspective.handlePerspective(type);
            IFlexibleBakedModel original = result.getLeft();
            if (original == perspective) return Pair.of(this, result.getRight());
            if (original == null) return result;
            IFlexibleBakedModel view = views.get(type);
            if (originals.get(type) != original || view == null) {
                view = (IFlexibleBakedModel) combine(original, overlay);
                originals.put(type, original); views.put(type, view);
            }
            return Pair.of(view, result.getRight());
        }
    }
}
