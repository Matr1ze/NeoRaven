package xyz.daikirai.via.modern;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.client.resources.ResourcePackRepository;
import net.minecraft.client.resources.ResourcePackRepository.Entry;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.event.TextureStitchEvent.Pre;
import net.minecraftforge.client.model.IModel;
import net.minecraftforge.client.model.ModelLoaderRegistry;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public final class ViaModernTextureResolver {
   private static final String[] COLORS = new String[]{
      "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"
   };
   private static final String[] WOODS = new String[]{"oak", "spruce", "birch", "jungle", "acacia", "dark_oak"};
   private static final Map<String, String> LEGACY = legacyAliases();
   private static final Map<ResourceLocation, ResourceLocation> SELECTED = new HashMap<>();
   private static List<IResourcePack> activePacks = Collections.emptyList();
   private final Map<ModelResourceLocation, IModel> itemModels = new HashMap<>();

   public static void beginReload() {
      SELECTED.clear();
      List<IResourcePack> packs = new ArrayList<>();
      ResourcePackRepository repository = Minecraft.func_71410_x().func_110438_M();
      if (repository != null) {
         IResourcePack server = repository.func_148530_e();
         if (server != null) {
            packs.add(server);
         }

         List<Entry> selected = repository.func_110613_c();

         for (int i = selected.size() - 1; i >= 0; i--) {
            packs.add(selected.get(i).func_110514_c());
         }
      }

      activePacks = packs;
   }

   public static ResourceLocation select(ResourceLocation supplemental) {
      ResourceLocation selected = SELECTED.get(supplemental);
      if (selected == null) {
         selected = select(supplemental, activePacks);
         SELECTED.put(supplemental, selected);
      }

      return selected;
   }

   static ResourceLocation select(ResourceLocation supplemental, List<IResourcePack> packs) {
      if ("boop".equals(supplemental.func_110624_b())
         && (supplemental.func_110623_a().startsWith("modern/") || supplemental.func_110623_a().startsWith("modern_block_items/"))) {
         List<ResourceLocation> choices = candidates(supplemental);

         for (IResourcePack pack : packs) {
            for (ResourceLocation candidate : choices) {
               ResourceLocation file = new ResourceLocation(candidate.func_110624_b(), "textures/" + candidate.func_110623_a() + ".png");
               if (pack.func_110589_b(file)) {
                  return candidate;
               }
            }
         }

         return supplemental;
      } else {
         return supplemental;
      }
   }

   public static void register(TextureMap map, ResourceLocation supplemental) {
      map.func_174942_a(supplemental);
      ResourceLocation selected = select(supplemental);
      if (!selected.equals(supplemental)) {
         map.func_174942_a(selected);
      }
   }

   public static TextureAtlasSprite sprite(TextureMap map, ResourceLocation supplemental) {
      TextureAtlasSprite selected = map.func_110572_b(select(supplemental).toString());
      return selected == map.func_174944_f() ? map.func_110572_b(supplemental.toString()) : selected;
   }

   static List<ResourceLocation> candidates(ResourceLocation supplemental) {
      Set<ResourceLocation> result = new LinkedHashSet<>();
      result.add(supplemental);
      String source = supplemental.func_110623_a();
      String path = source.substring(source.startsWith("modern_block_items/") ? "modern_block_items/".length() : "modern/".length());
      boolean block = path.startsWith("blocks/") || path.startsWith("block/");
      boolean item = path.startsWith("items/") || path.startsWith("item/");
      String name = !block && !item ? path : path.substring(path.indexOf(47) + 1);
      if (block) {
         String legacy = LEGACY.containsKey(name) ? LEGACY.get(name) : name;
         result.add(new ResourceLocation("minecraft", "blocks/" + legacy));
         result.add(new ResourceLocation("minecraft", "blocks/" + name));
         result.add(new ResourceLocation("minecraft", "block/" + name));
      } else {
         result.add(new ResourceLocation("minecraft", "items/" + name));
         result.add(new ResourceLocation("minecraft", "item/" + name));
         if ("totem_of_undying".equals(name)) {
            result.add(new ResourceLocation("minecraft", "items/totem"));
            result.add(new ResourceLocation("minecraft", "item/totem"));
         }
      }

      return new ArrayList<>(result);
   }

   private static Map<String, String> legacyAliases() {
      Map<String, String> map = new HashMap<>();

      for (String color : COLORS) {
         String old = color.equals("light_gray") ? "silver" : color;
         map.put(color + "_wool", "wool_colored_" + old);
         map.put(color + "_terracotta", "hardened_clay_stained_" + old);
         map.put(color + "_stained_glass", "glass_" + old);
         map.put(color + "_stained_glass_pane_top", "glass_pane_top_" + old);
      }

      for (String wood : WOODS) {
         map.put(wood + "_planks", "planks_" + wood);
         map.put(wood + "_log", "log_" + wood);
         map.put(wood + "_log_top", "log_" + wood + "_top");
         map.put(wood + "_leaves", "leaves_" + wood);
         map.put(wood + "_sapling", "sapling_" + wood);
      }

      String[][] aliases = new String[][]{
         {"grass_block_top", "grass_top"},
         {"grass_block_side", "grass_side"},
         {"grass_block_side_overlay", "grass_side_overlay"},
         {"grass_block_snow", "grass_side_snowed"},
         {"dirt_path_top", "grass_path_top"},
         {"dirt_path_side", "grass_path_side"},
         {"bricks", "brick"},
         {"nether_bricks", "nether_brick"},
         {"stone_bricks", "stonebrick"},
         {"mossy_stone_bricks", "stonebrick_mossy"},
         {"cracked_stone_bricks", "stonebrick_cracked"},
         {"chiseled_stone_bricks", "stonebrick_carved"},
         {"mossy_cobblestone", "cobblestone_mossy"},
         {"smooth_stone", "stone_slab_top"},
         {"smooth_stone_slab_side", "stone_slab_side"},
         {"cut_sandstone", "sandstone_smooth"},
         {"chiseled_sandstone", "sandstone_carved"},
         {"cut_red_sandstone", "red_sandstone_smooth"},
         {"chiseled_red_sandstone", "red_sandstone_carved"},
         {"lily_pad", "waterlily"},
         {"short_grass", "tallgrass"},
         {"tall_grass_top", "double_plant_grass_top"},
         {"tall_grass_bottom", "double_plant_grass_bottom"},
         {"large_fern_top", "double_plant_fern_top"},
         {"large_fern_bottom", "double_plant_fern_bottom"},
         {"red_bed_head_up", "bed_head_top"},
         {"red_bed_head_east", "bed_head_side"},
         {"red_bed_head_west", "bed_head_side"},
         {"bed_head_north", "bed_head_end"},
         {"red_bed_foot_up", "bed_feet_top"},
         {"red_bed_foot_east", "bed_feet_side"},
         {"red_bed_foot_west", "bed_feet_side"},
         {"red_bed_foot_south", "bed_feet_end"},
         {"bed_down", "bed_feet"}
      };

      for (String[] alias : aliases) {
         map.put(alias[0], alias[1]);
      }

      return map;
   }

   @SubscribeEvent(priority = EventPriority.HIGHEST)
   public void stitch(Pre event) {
      beginReload();
      this.itemModels.clear();

      for (ModelResourceLocation location : ViaModernItemModels.modernLocations()) {
         if ("boop".equals(location.func_110624_b())) {
            try {
               IModel raw = ModelLoaderRegistry.getModel(new ResourceLocation(location.func_110624_b(), "item/" + location.func_110623_a()));
               if (raw != ModelLoaderRegistry.getMissingModel()) {
                  this.itemModels.put(location, raw);

                  for (ResourceLocation texture : raw.getTextures()) {
                     register(event.map, texture);
                  }
               }
            } catch (Exception failure) {
               ViaClient.LOGGER.debug("Modern item texture keeps native model for {}: {}", new Object[]{location, failure.toString()});
            }
         }
      }
   }

   @SubscribeEvent(priority = EventPriority.LOW)
   public void bake(ModelBakeEvent event) {
      TextureMap atlas = Minecraft.func_71410_x().func_147117_R();

      for (java.util.Map.Entry<ModelResourceLocation, IModel> entry : this.itemModels.entrySet()) {
         try {
            IModel raw = entry.getValue();
            IBakedModel model = raw.bake(raw.getDefaultState(), DefaultVertexFormats.field_176599_b, texture -> sprite(atlas, texture));
            model = ViaModernWeaponModel.wrap(entry.getKey(), model, Minecraft.func_71410_x().func_110442_L());
            if (model != null && !model.func_177553_d()) {
               event.modelRegistry.func_82595_a(entry.getKey(), model);
            }
         } catch (Exception failure) {
            ViaClient.LOGGER.debug("Modern item rebake keeps original model for {}: {}", new Object[]{entry.getKey(), failure.toString()});
         }
      }

      ViaModernItemModels.bakeSpecialBlockItems(event);
   }
}
