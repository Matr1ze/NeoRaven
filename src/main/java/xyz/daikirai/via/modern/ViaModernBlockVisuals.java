package xyz.daikirai.via.modern;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.resources.model.WeightedBakedModel;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumWorldBlockLayer;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.event.TextureStitchEvent.Pre;
import net.minecraftforge.client.model.IModel;
import net.minecraftforge.client.model.ModelLoaderRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public final class ViaModernBlockVisuals {
   private static JsonObject definitions;
   private static JsonArray states;
   private static volatile IBakedModel[] baked = new IBakedModel[0];
   private static volatile boolean[] fluidOverlay = new boolean[0];

   private static JsonObject load(String name) throws IOException {
      try (InputStream in = ViaModernBlockVisuals.class.getResourceAsStream("/assets/boop/via/" + name)) {
         if (in == null) {
            throw new IOException("Missing modern visual catalog " + name);
         } else {
            return new JsonParser().parse(new InputStreamReader(in, "UTF-8")).getAsJsonObject();
         }
      }
   }

   @SubscribeEvent
   public void stitch(Pre event) {
      try {
         definitions = load("modern-block-visuals.json");
         ViaModernSpecialBlockVisuals.stitch(event.map);

         for (JsonElement texture : definitions.getAsJsonArray("textures")) {
            ViaModernTextureResolver.register(event.map, new ResourceLocation(texture.getAsString()));
         }
      } catch (Exception failure) {
         ViaClient.LOGGER.error("Modern block texture registration failed", failure);
      }
   }

   @SubscribeEvent
   public void bake(ModelBakeEvent event) {
      if (definitions != null) {
         try (InputStream in = ViaModernBlockVisuals.class.getResourceAsStream("/assets/boop/via/blockstates-26.3.json")) {
            states = new JsonParser().parse(new InputStreamReader(in, "UTF-8")).getAsJsonArray();
            IBakedModel[] result = new IBakedModel[states.size()];
            boolean[] fluids = new boolean[states.size()];
            Map<String, IBakedModel> cache = new HashMap<>();
            JsonObject blocks = definitions.getAsJsonObject("blockstates");
            int supported = 0;

            for (int id = 0; id < result.length; id++) {
               JsonElement row = states.get(id);
               if (!row.isJsonNull()) {
                  JsonArray state = row.getAsJsonArray();
                  String name = state.get(0).getAsString();
                  JsonObject block = blocks.getAsJsonObject(name);
                  if (block != null) {
                     JsonObject properties = state.get(1).getAsJsonObject();
                     fluids[id] = hasFluidOverlay(name, properties);
                     List<IBakedModel> parts = new ArrayList<>();
                     if (block.has("variants")) {
                        for (Entry<String, JsonElement> variant : block.getAsJsonObject("variants").entrySet()) {
                           if (matchesVariant(variant.getKey(), properties)) {
                              IBakedModel model = bake("boop:modern/" + name + "#" + variant.getKey(), cache);
                              if (model != null) {
                                 parts.add(model);
                              }
                              break;
                           }
                        }
                     }

                     if (block.has("multipart")) {
                        for (JsonElement entry : block.getAsJsonArray("multipart")) {
                           JsonObject part = entry.getAsJsonObject();
                           if (!part.has("when") || matches(part.getAsJsonObject("when"), properties)) {
                              IBakedModel model = bake(part.get("baked").getAsString(), cache);
                              if (model != null) {
                                 parts.add(model);
                              }
                           }
                        }
                     }

                     if (!parts.isEmpty()) {
                        result[id] = parts.size() == 1 ? parts.get(0) : new ViaModernBlockVisuals.Composite(parts);
                        supported++;
                     }
                  }
               }
            }

            int special = ViaModernSpecialBlockVisuals.bake(Minecraft.func_71410_x().func_147117_R(), result);
            fluidOverlay = fluids;
            baked = result;
            ViaClient.LOGGER
               .info(
                  "Modern world visuals ready: {} ordinary source states, {} special source states, {} baked variant groups",
                  new Object[]{supported, special, cache.size()}
               );
         } catch (Exception failure) {
            baked = new IBakedModel[0];
            ViaClient.LOGGER.error("Modern block model baking failed", failure);
         }
      }
   }

   private static IBakedModel bake(String key, Map<String, IBakedModel> cache) {
      if (cache.containsKey(key)) {
         return cache.get(key);
      }

      IBakedModel model = null;

      try {
         IModel raw = ModelLoaderRegistry.getModel(new ModelResourceLocation(key));
         if (raw == ModelLoaderRegistry.getMissingModel()) {
            cache.put(key, null);
            return null;
         }

         model = raw.bake(
            raw.getDefaultState(),
            DefaultVertexFormats.field_176600_a,
            location -> ViaModernTextureResolver.sprite(Minecraft.func_71410_x().func_147117_R(), location)
         );
         if (model.func_177553_d() || !hasGeometry(model)) {
            model = null;
         }
      } catch (Exception failure) {
         ViaClient.LOGGER.debug("Modern block visual keeps native fallback for {}: {}", new Object[]{key, failure.toString()});
      }

      cache.put(key, model);
      return model;
   }

   private static boolean hasGeometry(IBakedModel model) {
      if (!model.func_177550_a().isEmpty()) {
         return true;
      }

      for (EnumFacing face : EnumFacing.values()) {
         if (!model.func_177551_a(face).isEmpty()) {
            return true;
         }
      }

      return false;
   }

   static boolean matchesVariant(String key, JsonObject props) {
      if (!key.equals("normal") && !key.isEmpty()) {
         for (String pair : key.split(",")) {
            String[] kv = pair.split("=", 2);
            if (kv.length != 2 || !props.has(kv[0]) || !props.get(kv[0]).getAsString().equals(kv[1])) {
               return false;
            }
         }

         return true;
      } else {
         return true;
      }
   }

   static boolean matches(JsonObject condition, JsonObject props) {
      for (Entry<String, JsonElement> e : condition.entrySet()) {
         if (e.getKey().equals("OR") || e.getKey().equals("AND")) {
            boolean any = false;
            boolean all = true;

            for (JsonElement child : e.getValue().getAsJsonArray()) {
               boolean ok = matches(child.getAsJsonObject(), props);
               any |= ok;
               all &= ok;
            }

            if (e.getKey().equals("OR") ? !any : !all) {
               return false;
            }
         } else {
            if (!props.has(e.getKey())) {
               return false;
            }

            String actual = props.get(e.getKey()).getAsString();
            boolean ok = false;

            for (String value : e.getValue().getAsString().split("\\|")) {
               ok |= value.equals(actual);
            }

            if (!ok) {
               return false;
            }
         }
      }

      return true;
   }

   public static IBakedModel model(BlockPos pos) {
      int id = ViaModernStairConnections.state(pos);
      IBakedModel[] models = baked;
      if (id >= 0 && id < models.length) {
         IBakedModel model = models[id];
         long seed = MathHelper.func_180186_a(pos);
         return model instanceof ViaModernBlockVisuals.Composite ? ((ViaModernBlockVisuals.Composite)model).select(seed) : alternative(model, seed);
      } else {
         return null;
      }
   }

   public static boolean hasModel(int source) {
      IBakedModel[] models = baked;
      return source >= 0 && source < models.length && models[source] != null;
   }

   public static boolean hasFluidOverlay(int source) {
      boolean[] fluids = fluidOverlay;
      return source >= 0 && source < fluids.length && fluids[source];
   }

   public static boolean renderSourceModelThisPass(int source, EnumWorldBlockLayer layer) {
      return !hasFluidOverlay(source) || layer == null || layer == ViaModernBlockRenderCatalog.renderLayer(source, layer);
   }

   public static boolean renderFluidOverlayThisPass(int source, EnumWorldBlockLayer layer) {
      return hasFluidOverlay(source) && (layer == null || layer == EnumWorldBlockLayer.TRANSLUCENT);
   }

   private static boolean hasFluidOverlay(String name, JsonObject properties) {
      return properties.has("waterlogged") && properties.get("waterlogged").getAsBoolean()
         ? true
         : name.equals("seagrass") || name.equals("tall_seagrass") || name.equals("kelp") || name.equals("kelp_plant");
   }

   public static int renderType(Block block, BlockPos pos) {
      int nativeType = block.func_149645_b();
      if (ViaModernBlockRenderCatalog.invisible(ViaModernWorldProtocol.state(pos))) {
         return -1;
      } else {
         return block == Blocks.field_150350_a && nativeType == -1 && model(pos) != null ? 3 : nativeType;
      }
   }

   private static IBakedModel alternative(IBakedModel model, long seed) {
      return model instanceof WeightedBakedModel ? ((WeightedBakedModel)model).func_177564_a(seed) : model;
   }

   private static final class Composite implements IBakedModel {
      private final List<BakedQuad> general = new ArrayList<>();
      private final EnumMap<EnumFacing, List<BakedQuad>> faces = new EnumMap<>(EnumFacing.class);
      private final IBakedModel first;
      private final List<IBakedModel> parts;
      private final boolean weighted;

      Composite(List<IBakedModel> parts) {
         this.parts = parts;
         this.first = parts.get(0);
         boolean random = false;

         for (EnumFacing f : EnumFacing.values()) {
            this.faces.put(f, new ArrayList<>());
         }

         for (IBakedModel part : parts) {
            random |= part instanceof WeightedBakedModel;
            this.general.addAll(part.func_177550_a());

            for (EnumFacing f : EnumFacing.values()) {
               this.faces.get(f).addAll(part.func_177551_a(f));
            }
         }

         this.weighted = random;
      }

      IBakedModel select(long seed) {
         if (!this.weighted) {
            return this;
         }

         List<IBakedModel> selected = new ArrayList<>(this.parts.size());

         for (IBakedModel part : this.parts) {
            selected.add(ViaModernBlockVisuals.alternative(part, seed));
         }

         return new ViaModernBlockVisuals.Composite(selected);
      }

      public List<BakedQuad> func_177551_a(EnumFacing face) {
         return this.faces.get(face);
      }

      public List<BakedQuad> func_177550_a() {
         return this.general;
      }

      public boolean func_177555_b() {
         return this.first.func_177555_b();
      }

      public boolean func_177556_c() {
         return true;
      }

      public boolean func_177553_d() {
         return false;
      }

      public TextureAtlasSprite func_177554_e() {
         return this.first.func_177554_e();
      }

      public ItemCameraTransforms func_177552_f() {
         return this.first.func_177552_f();
      }
   }
}
