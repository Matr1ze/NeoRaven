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
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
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

public final class ViaArmorTrimItemModels {
   private static final String[] PALETTES = new String[]{
      "amethyst",
      "copper",
      "copper_darker",
      "diamond",
      "diamond_darker",
      "emerald",
      "gold",
      "gold_darker",
      "iron",
      "iron_darker",
      "lapis",
      "netherite",
      "netherite_darker",
      "quartz",
      "redstone",
      "resin"
   };
   private static final Map<IBakedModel, Map<IBakedModel, IBakedModel>> CACHE = new IdentityHashMap<>();
   private static IBakedModel generation;

   private ViaArmorTrimItemModels() {
   }

   public static List<ModelResourceLocation> locations() {
      List<ModelResourceLocation> result = new ArrayList<>();

      for (String piece : new String[]{"helmet", "chestplate", "leggings", "boots"}) {
         for (String material : PALETTES) {
            result.add(location(piece, material));
         }
      }

      return result;
   }

   public static ModelResourceLocation overlayLocation(ItemStack stack) {
      String piece = ViaArmorTrims.piece(stack);
      String palette = ViaArmorTrims.palette(stack);
      return piece != null && palette != null ? location(piece, palette) : null;
   }

   private static ModelResourceLocation location(String piece, String material) {
      return new ModelResourceLocation("boop:armor_trim/" + piece + "_" + material, "inventory");
   }

   public static IBakedModel select(ItemStack stack, ModelManager manager, IBakedModel ordinary) {
      ModelResourceLocation location = overlayLocation(stack);
      if (location != null && manager != null && ordinary != null && !ordinary.func_177553_d()) {
         IBakedModel missing = manager.func_174951_a();
         if (generation != missing) {
            generation = missing;
            CACHE.clear();
         }

         IBakedModel overlay = manager.func_174953_a(location);
         if (overlay != null && overlay != missing && !overlay.func_177553_d()) {
            if (ordinary instanceof ViaArmorTrimItemModels.Composite) {
               ordinary = ((ViaArmorTrimItemModels.Composite)ordinary).base;
            }

            Map<IBakedModel, IBakedModel> byOverlay = CACHE.get(ordinary);
            if (byOverlay == null) {
               byOverlay = new IdentityHashMap<>();
               CACHE.put(ordinary, byOverlay);
            }

            IBakedModel result = byOverlay.get(overlay);
            if (result == null) {
               result = combine(ordinary, overlay);
               byOverlay.put(overlay, result);
            }

            return result;
         } else {
            return ordinary;
         }
      } else {
         return ordinary;
      }
   }

   static IBakedModel combine(IBakedModel base, IBakedModel overlay) {
      IBakedModel untinted = ViaUntintedItemModel.wrap(overlay);
      if (base instanceof IPerspectiveAwareModel) {
         return new ViaArmorTrimItemModels.Perspective((IPerspectiveAwareModel)base, untinted);
      } else {
         return base instanceof IFlexibleBakedModel
            ? new ViaArmorTrimItemModels.Flexible((IFlexibleBakedModel)base, untinted)
            : new ViaArmorTrimItemModels.Composite(base, untinted);
      }
   }

   private static class Composite implements IBakedModel {
      final IBakedModel base;
      final IBakedModel overlay;
      private final List<BakedQuad> general;
      private final Map<EnumFacing, List<BakedQuad>> faces = new EnumMap<>(EnumFacing.class);

      Composite(IBakedModel base, IBakedModel overlay) {
         this.base = base;
         this.overlay = overlay;
         this.general = merge(base.func_177550_a(), overlay.func_177550_a());

         for (EnumFacing face : EnumFacing.values()) {
            this.faces.put(face, merge(base.func_177551_a(face), overlay.func_177551_a(face)));
         }
      }

      private static List<BakedQuad> merge(List<BakedQuad> a, List<BakedQuad> b) {
         List<BakedQuad> result = new ArrayList<>();
         if (a != null) {
            result.addAll(a);
         }

         if (b != null) {
            result.addAll(b);
         }

         return Collections.unmodifiableList(result);
      }

      public List<BakedQuad> func_177550_a() {
         return this.general;
      }

      public List<BakedQuad> func_177551_a(EnumFacing face) {
         return this.faces.get(face);
      }

      public boolean func_177555_b() {
         return this.base.func_177555_b();
      }

      public boolean func_177556_c() {
         return this.base.func_177556_c();
      }

      public boolean func_177553_d() {
         return this.base.func_177553_d();
      }

      public TextureAtlasSprite func_177554_e() {
         return this.base.func_177554_e();
      }

      public ItemCameraTransforms func_177552_f() {
         return this.base.func_177552_f();
      }
   }

   private static class Flexible extends ViaArmorTrimItemModels.Composite implements IFlexibleBakedModel {
      private final IFlexibleBakedModel flexible;

      Flexible(IFlexibleBakedModel base, IBakedModel overlay) {
         super(base, overlay);
         this.flexible = base;
      }

      public VertexFormat getFormat() {
         return this.flexible.getFormat();
      }
   }

   private static final class Perspective extends ViaArmorTrimItemModels.Flexible implements IPerspectiveAwareModel {
      private final IPerspectiveAwareModel perspective;
      private final Map<TransformType, IFlexibleBakedModel> originals = new EnumMap<>(TransformType.class);
      private final Map<TransformType, IFlexibleBakedModel> views = new EnumMap<>(TransformType.class);

      Perspective(IPerspectiveAwareModel base, IBakedModel overlay) {
         super(base, overlay);
         this.perspective = base;
      }

      public Pair<? extends IFlexibleBakedModel, Matrix4f> handlePerspective(TransformType type) {
         Pair<? extends IFlexibleBakedModel, Matrix4f> result = this.perspective.handlePerspective(type);
         IFlexibleBakedModel original = (IFlexibleBakedModel)result.getLeft();
         if (original == this.perspective) {
            return Pair.of(this, result.getRight());
         }

         if (original == null) {
            return result;
         }

         IFlexibleBakedModel view = this.views.get(type);
         if (this.originals.get(type) != original || view == null) {
            view = (IFlexibleBakedModel)ViaArmorTrimItemModels.combine(original, this.overlay);
            this.originals.put(type, original);
            this.views.put(type, view);
         }

         return Pair.of(view, result.getRight());
      }
   }
}
