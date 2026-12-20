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
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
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
import net.minecraftforge.client.model.IPerspectiveAwareModel.MapWrapper;
import org.apache.commons.lang3.tuple.Pair;

final class ViaModernWeaponModel implements IPerspectiveAwareModel {
   private final IBakedModel source;
   private final ItemCameraTransforms transforms;

   private ViaModernWeaponModel(IBakedModel source, ItemCameraTransforms transforms) {
      this.source = source;
      this.transforms = transforms;
   }

   static IBakedModel wrap(ModelResourceLocation location, IBakedModel model, IResourceManager resources) throws IOException {
      if (model != null && "boop".equals(location.func_110624_b())) {
         String name = location.func_110623_a();
         if (!name.startsWith("modern/crossbow") && !name.endsWith("_spear_in_hand")) {
            return model;
         }

         ResourceLocation path = new ResourceLocation(location.func_110624_b(), "item/" + name);
         ModelBlock parsed = read(resources, path, new HashSet<>());
         return new ViaModernWeaponModel(model, parsed.func_181682_g());
      } else {
         return model;
      }
   }

   private static ModelBlock read(IResourceManager resources, ResourceLocation path, Set<ResourceLocation> parents) throws IOException {
      if (parents.size() < 32 && parents.add(path)) {
         ResourceLocation file = new ResourceLocation(path.func_110624_b(), "models/" + path.func_110623_a() + ".json");

         ModelBlock model;
         try (Reader reader = new InputStreamReader(resources.func_110536_a(file).func_110527_b(), StandardCharsets.UTF_8)) {
            model = ModelBlock.func_178307_a(reader);
         }

         ResourceLocation parent = model.func_178305_e();
         if (parent != null && !parent.func_110623_a().startsWith("builtin/")) {
            model.field_178315_d = read(resources, parent, parents);
         }

         return model;
      } else {
         throw new IOException("Cyclic weapon model parent: " + path);
      }
   }

   public ItemCameraTransforms func_177552_f() {
      return this.transforms;
   }

   public List<BakedQuad> func_177550_a() {
      return this.source.func_177550_a();
   }

   public List<BakedQuad> func_177551_a(EnumFacing face) {
      return this.source.func_177551_a(face);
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

   public VertexFormat getFormat() {
      return this.source instanceof IFlexibleBakedModel ? ((IFlexibleBakedModel)this.source).getFormat() : DefaultVertexFormats.field_176599_b;
   }

   public Pair<? extends IFlexibleBakedModel, Matrix4f> handlePerspective(TransformType type) {
      if (this.source instanceof IPerspectiveAwareModel) {
         Pair<? extends IFlexibleBakedModel, Matrix4f> selected = ((IPerspectiveAwareModel)this.source).handlePerspective(type);
         IBakedModel mesh = (IBakedModel)selected.getLeft();
         return Pair.of(mesh == this.source ? this : (mesh == null ? null : new ViaModernWeaponModel(mesh, this.transforms)), selected.getRight());
      } else {
         return MapWrapper.handlePerspective(this, MapWrapper.getTransforms(this.transforms), type);
      }
   }
}
