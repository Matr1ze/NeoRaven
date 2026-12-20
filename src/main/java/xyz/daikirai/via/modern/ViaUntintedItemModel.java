package xyz.daikirai.via.modern;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import javax.vecmath.Matrix4f;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.client.model.IFlexibleBakedModel;
import net.minecraftforge.client.model.IPerspectiveAwareModel;
import org.apache.commons.lang3.tuple.Pair;

class ViaUntintedItemModel implements IBakedModel {
   private final IBakedModel source;
   private final List<BakedQuad> general;
   private final Map<EnumFacing, List<BakedQuad>> faces = new EnumMap<>(EnumFacing.class);

   static IBakedModel wrap(IBakedModel source) {
      if (source.func_177553_d()) {
         return source;
      }

      boolean tinted = tinted(source.func_177550_a());

      for (EnumFacing face : EnumFacing.values()) {
         tinted |= tinted(source.func_177551_a(face));
      }

      if (!tinted) {
         return source;
      } else if (source instanceof IPerspectiveAwareModel) {
         return new ViaUntintedItemModel.Perspective((IPerspectiveAwareModel)source);
      } else {
         return source instanceof IFlexibleBakedModel ? new ViaUntintedItemModel.Flexible((IFlexibleBakedModel)source) : new ViaUntintedItemModel(source);
      }
   }

   private ViaUntintedItemModel(IBakedModel source) {
      this.source = source;
      this.general = clearTint(source.func_177550_a());

      for (EnumFacing face : EnumFacing.values()) {
         this.faces.put(face, clearTint(source.func_177551_a(face)));
      }
   }

   private static boolean tinted(List<BakedQuad> quads) {
      if (quads != null) {
         for (BakedQuad quad : quads) {
            if (quad.func_178212_b()) {
               return true;
            }
         }
      }

      return false;
   }

   private static List<BakedQuad> clearTint(List<BakedQuad> quads) {
      if (quads != null && !quads.isEmpty()) {
         List<BakedQuad> result = new ArrayList<>(quads.size());

         for (BakedQuad quad : quads) {
            result.add(quad.func_178212_b() ? new BakedQuad(quad.func_178209_a(), -1, quad.func_178210_d()) : quad);
         }

         return Collections.unmodifiableList(result);
      } else {
         return Collections.emptyList();
      }
   }

   public List<BakedQuad> func_177551_a(EnumFacing face) {
      return this.faces.get(face);
   }

   public List<BakedQuad> func_177550_a() {
      return this.general;
   }

   public boolean func_177555_b() {
      return this.source.func_177555_b();
   }

   public boolean func_177556_c() {
      return this.source.func_177556_c();
   }

   public boolean func_177553_d() {
      return this.source.func_177553_d();
   }

   public TextureAtlasSprite func_177554_e() {
      return this.source.func_177554_e();
   }

   public ItemCameraTransforms func_177552_f() {
      return this.source.func_177552_f();
   }

   private static class Flexible extends ViaUntintedItemModel implements IFlexibleBakedModel {
      private final IFlexibleBakedModel flexible;

      Flexible(IFlexibleBakedModel source) {
         super(source);
         this.flexible = source;
      }

      public VertexFormat getFormat() {
         return this.flexible.getFormat();
      }
   }

   private static final class Perspective extends ViaUntintedItemModel.Flexible implements IPerspectiveAwareModel {
      private final IPerspectiveAwareModel perspective;
      private final Map<TransformType, IFlexibleBakedModel> originals = new EnumMap<>(TransformType.class);
      private final Map<TransformType, IFlexibleBakedModel> views = new EnumMap<>(TransformType.class);

      Perspective(IPerspectiveAwareModel source) {
         super(source);
         this.perspective = source;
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
            view = (IFlexibleBakedModel)wrap(original);
            this.originals.put(type, original);
            this.views.put(type, view);
         }

         return Pair.of(view, result.getRight());
      }
   }
}
