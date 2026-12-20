package xyz.daikirai.via.modern;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map.Entry;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;

final class ViaModernEntityCatalog {
   private static JsonObject catalog;

   private ViaModernEntityCatalog() {
   }

   static JsonObject definition(String kind) throws IOException {
      if (catalog == null) {
         catalog = json("modern-entities.json").getAsJsonObject("entities");
      }

      return catalog.getAsJsonObject(kind);
   }

   static ResourceLocation texture(String value) {
      ResourceLocation location = new ResourceLocation(value);
      String path = location.func_110623_a();
      return "boop".equals(location.func_110624_b()) && path.startsWith("modern/entity/")
         ? new ResourceLocation(location.func_110624_b(), "textures/" + path)
         : location;
   }

   private static JsonObject json(String path) throws IOException {
      try (InputStream in = ViaModernEntityCatalog.class.getResourceAsStream("/assets/boop/via/" + path)) {
         if (in == null) {
            throw new IOException("Missing modern geometry " + path);
         } else {
            return new JsonParser().parse(new InputStreamReader(in, "UTF-8")).getAsJsonObject();
         }
      }
   }

   static final class Geometry extends ModelBase {
      final ViaModernEntityCatalog.Part adult;
      final ViaModernEntityCatalog.Part baby;

      Geometry(JsonObject definition) throws IOException {
         this.adult = new ViaModernEntityCatalog.Part("root", ViaModernEntityCatalog.json("entity_models/" + definition.get("model").getAsString()));
         this.baby = definition.has("babyModel")
            ? new ViaModernEntityCatalog.Part("root", ViaModernEntityCatalog.json("entity_models/" + definition.get("babyModel").getAsString()))
            : null;
      }

      public void func_78088_a(Entity entity, float limb, float amount, float age, float yaw, float pitch, float scale) {
         GlStateManager.func_179094_E();

         try {
            if (this.field_78091_s && this.baby == null) {
               GlStateManager.func_179152_a(0.5F, 0.5F, 0.5F);
               GlStateManager.func_179109_b(0.0F, 24.0F * scale, 0.0F);
            }

            (this.field_78091_s && this.baby != null ? this.baby : this.adult).render(limb, amount, age, yaw, pitch, scale);
         } finally {
            GlStateManager.func_179121_F();
         }
      }
   }

   private static final class Part {
      final String name;
      final float[] pose = new float[9];
      final float[][] quads;
      final List<ViaModernEntityCatalog.Part> children = new ArrayList<>();

      Part(String name, JsonObject data) {
         this.name = name;
         JsonArray p = data.getAsJsonArray("pose");

         for (int i = 0; i < this.pose.length; i++) {
            this.pose[i] = p.get(i).getAsFloat();
         }

         JsonArray q = data.getAsJsonArray("quads");
         this.quads = new float[q.size()][];

         for (int i = 0; i < this.quads.length; i++) {
            JsonArray face = q.get(i).getAsJsonArray();
            this.quads[i] = new float[face.size()];

            for (int j = 0; j < face.size(); j++) {
               this.quads[i][j] = face.get(j).getAsFloat();
            }
         }

         for (Entry<String, JsonElement> e : data.getAsJsonObject("children").entrySet()) {
            this.children.add(new ViaModernEntityCatalog.Part(e.getKey(), e.getValue().getAsJsonObject()));
         }
      }

      void render(float limb, float amount, float age, float yaw, float pitch, float scale) {
         GlStateManager.func_179094_E();

         try {
            GlStateManager.func_179109_b(this.pose[0] * scale, this.pose[1] * scale, this.pose[2] * scale);
            float x = this.pose[3];
            float y = this.pose[4];
            float z = this.pose[5];
            if (this.name.equals("head")) {
               x += pitch * (float) (Math.PI / 180.0);
               y += yaw * (float) (Math.PI / 180.0);
            }

            if (this.name.contains("leg") || this.name.equals("left_arm") || this.name.equals("right_arm")) {
               boolean opposite = this.name.contains("left_front")
                  || this.name.contains("right_hind")
                  || this.name.equals("right_leg")
                  || this.name.equals("left_arm");
               x += (float)Math.cos(limb * 0.6662F + (opposite ? (float) Math.PI : 0.0F)) * 1.4F * amount;
            }

            GlStateManager.func_179114_b(z * 180.0F / (float) Math.PI, 0.0F, 0.0F, 1.0F);
            GlStateManager.func_179114_b(y * 180.0F / (float) Math.PI, 0.0F, 1.0F, 0.0F);
            GlStateManager.func_179114_b(x * 180.0F / (float) Math.PI, 1.0F, 0.0F, 0.0F);
            GlStateManager.func_179152_a(this.pose[6], this.pose[7], this.pose[8]);
            if (this.quads.length > 0) {
               WorldRenderer buffer = Tessellator.func_178181_a().func_178180_c();
               buffer.func_181668_a(7, DefaultVertexFormats.field_181710_j);

               for (float[] face : this.quads) {
                  for (int v = 0; v < 4; v++) {
                     int i = 3 + v * 5;
                     buffer.func_181662_b(face[i] * scale, face[i + 1] * scale, face[i + 2] * scale)
                        .func_181673_a(face[i + 3], face[i + 4])
                        .func_181663_c(face[0], face[1], face[2])
                        .func_181675_d();
                  }
               }

               Tessellator.func_178181_a().func_78381_a();
            }

            for (ViaModernEntityCatalog.Part child : this.children) {
               child.render(limb, amount, age, yaw, pitch, scale);
            }
         } finally {
            GlStateManager.func_179121_F();
         }
      }
   }
}
