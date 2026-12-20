package xyz.daikirai.via.modern;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import javax.vecmath.Matrix4f;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ItemTransformVec3f;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.client.model.IFlexibleBakedModel;
import net.minecraftforge.client.model.IPerspectiveAwareModel;
import org.apache.commons.lang3.tuple.Pair;

class ViaModernBlockItemModel implements IFlexibleBakedModel {
   private final IBakedModel source;
   private final ItemCameraTransforms transforms;
   private final List<BakedQuad> general;
   private final EnumMap<EnumFacing, List<BakedQuad>> faces = new EnumMap<>(EnumFacing.class);

   static IBakedModel wrap(IBakedModel source, int[] tints) {
      return new ViaModernBlockItemModel.Perspective(source, tints, null, false, null);
   }

   static IBakedModel special(IBakedModel source, ItemCameraTransforms transforms, int[] tints, float[] matrix) {
      return new ViaModernBlockItemModel.Perspective(source, tints, transforms, true, matrix);
   }

   private ViaModernBlockItemModel(IBakedModel source, int[] tints, ItemCameraTransforms transforms, boolean normals, float[] matrix) {
      this.source = source;
      this.transforms = transforms;
      this.general = colour(source.func_177550_a(), tints, normals, matrix);

      for (EnumFacing face : EnumFacing.values()) {
         this.faces.put(face, colour(source.func_177551_a(face), tints, normals, matrix));
      }
   }

   private static List<BakedQuad> colour(List<BakedQuad> quads, int[] tints, boolean normals, float[] matrix) {
      if (quads != null && !quads.isEmpty()) {
         List<BakedQuad> result = new ArrayList<>(quads.size());

         for (BakedQuad quad : quads) {
            int[] data = (int[])quad.func_178209_a().clone();
            int tint = quad.func_178211_c();
            int rgb = tint >= 0 && tint < tints.length ? tints[tint] : 16777215;
            EnumFacing face = quad.func_178210_d();
            if (matrix != null) {
               face = EnumFacing.func_176737_a(
                  matrix[0] * face.func_82601_c() + matrix[1] * face.func_96559_d() + matrix[2] * face.func_82599_e(),
                  matrix[4] * face.func_82601_c() + matrix[5] * face.func_96559_d() + matrix[6] * face.func_82599_e(),
                  matrix[8] * face.func_82601_c() + matrix[9] * face.func_96559_d() + matrix[10] * face.func_82599_e()
               );
            }

            for (int vertex = 0; vertex < 4; vertex++) {
               int stride = data.length / 4;
               int offset = vertex * stride;
               if (matrix != null) {
                  float x = Float.intBitsToFloat(data[offset]);
                  float y = Float.intBitsToFloat(data[offset + 1]);
                  float z = Float.intBitsToFloat(data[offset + 2]);
                  data[offset] = Float.floatToRawIntBits(matrix[0] * x + matrix[1] * y + matrix[2] * z + matrix[3]);
                  data[offset + 1] = Float.floatToRawIntBits(matrix[4] * x + matrix[5] * y + matrix[6] * z + matrix[7]);
                  data[offset + 2] = Float.floatToRawIntBits(matrix[8] * x + matrix[9] * y + matrix[10] * z + matrix[11]);
               }

               int colour = data[offset + 3];
               int r = (colour & 0xFF) * (rgb >> 16 & 0xFF) / 255;
               int g = (colour >> 8 & 0xFF) * (rgb >> 8 & 0xFF) / 255;
               int b = (colour >> 16 & 0xFF) * (rgb & 0xFF) / 255;
               data[offset + 3] = colour & 0xFF000000 | b << 16 | g << 8 | r;
               if (normals && stride == 7) {
                  data[offset + 6] = face.func_82601_c() * 127 & 0xFF | (face.func_96559_d() * 127 & 0xFF) << 8 | (face.func_82599_e() * 127 & 0xFF) << 16;
               }
            }

            result.add(new BakedQuad(data, -1, face));
         }

         return Collections.unmodifiableList(result);
      } else {
         return Collections.emptyList();
      }
   }

   public List<BakedQuad> func_177550_a() {
      return this.general;
   }

   public List<BakedQuad> func_177551_a(EnumFacing face) {
      return this.faces.get(face);
   }

   public boolean func_177555_b() {
      return this.source.func_177555_b();
   }

   public boolean func_177556_c() {
      return this.source.func_177556_c();
   }

   public boolean func_177553_d() {
      return false;
   }

   public TextureAtlasSprite func_177554_e() {
      return this.source.func_177554_e();
   }

   public ItemCameraTransforms func_177552_f() {
      return this.transforms == null ? this.source.func_177552_f() : this.transforms;
   }

   public VertexFormat getFormat() {
      return this.source instanceof IFlexibleBakedModel ? ((IFlexibleBakedModel)this.source).getFormat() : DefaultVertexFormats.field_176599_b;
   }

   static Matrix4f guiMatrix(Matrix4f modern, boolean gui3d) {
      Matrix4f nativeBase = scale(gui3d ? 20.0F : 32.0F, gui3d ? 20.0F : 32.0F, gui3d ? -20.0F : -32.0F);
      if (gui3d) {
         nativeBase.mul(rotation(0, 210.0F));
         nativeBase.mul(rotation(1, -135.0F));
      } else {
         nativeBase.mul(rotation(0, 180.0F));
      }

      nativeBase.invert();
      nativeBase.mul(scale(16.0F, -16.0F, 16.0F));
      if (modern != null) {
         nativeBase.mul(modern);
      }

      nativeBase.mul(scale(2.0F, 2.0F, 2.0F));
      return nativeBase;
   }

   static Matrix4f itemMatrix(ItemTransformVec3f transform, boolean modern) {
      Matrix4f result = new Matrix4f();
      result.setIdentity();
      result.m03 = transform.field_178365_c.x;
      result.m13 = transform.field_178365_c.y;
      result.m23 = transform.field_178365_c.z;
      if (modern) {
         result.mul(rotation(0, transform.field_178364_b.x));
         result.mul(rotation(1, transform.field_178364_b.y));
      } else {
         result.mul(rotation(1, transform.field_178364_b.y));
         result.mul(rotation(0, transform.field_178364_b.x));
      }

      result.mul(rotation(2, transform.field_178364_b.z));
      result.mul(scale(transform.field_178363_d.x, transform.field_178363_d.y, transform.field_178363_d.z));
      return result;
   }

   private static Matrix4f scale(float x, float y, float z) {
      Matrix4f result = new Matrix4f();
      result.setIdentity();
      result.m00 = x;
      result.m11 = y;
      result.m22 = z;
      return result;
   }

   private static Matrix4f rotation(int axis, float degrees) {
      Matrix4f result = new Matrix4f();
      float radians = (float)Math.toRadians(degrees);
      if (axis == 0) {
         result.rotX(radians);
      } else if (axis == 1) {
         result.rotY(radians);
      } else {
         result.rotZ(radians);
      }

      return result;
   }

   private static final class Perspective extends ViaModernBlockItemModel implements IPerspectiveAwareModel {
      private final IPerspectiveAwareModel perspective;
      private final int[] tints;

      Perspective(IBakedModel source, int[] tints, ItemCameraTransforms transforms, boolean normals, float[] matrix) {
         super(source, tints, transforms, normals, matrix);
         this.perspective = transforms == null && source instanceof IPerspectiveAwareModel ? (IPerspectiveAwareModel)source : null;
         this.tints = tints;
      }

      public Pair<? extends IFlexibleBakedModel, Matrix4f> handlePerspective(TransformType type) {
         Pair<? extends IFlexibleBakedModel, Matrix4f> value = this.perspective == null
            ? Pair.of(this, itemMatrix(this.func_177552_f().func_181688_b(type), type == TransformType.GUI))
            : this.perspective.handlePerspective(type);
         IFlexibleBakedModel model = value.getLeft() != this.perspective && value.getLeft() != this
            ? (value.getLeft() == null ? null : (IFlexibleBakedModel)wrap((IBakedModel)value.getLeft(), this.tints))
            : this;
         Matrix4f pose = (Matrix4f)value.getRight();
         if (type == TransformType.FIRST_PERSON) {
            pose = new Matrix4f();
            pose.setIdentity();
         }

         if (type == TransformType.GUI) {
            ItemTransformVec3f raw = this.func_177552_f().field_178354_e;
            if (raw != ItemTransformVec3f.field_178366_a) {
               pose = itemMatrix(raw, true);
            }

            pose = guiMatrix(pose, this.func_177556_c());
         }

         return Pair.of(model, pose);
      }
   }
}
