package xyz.daikirai.via.modern;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ModelBlock;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.model.ISmartItemModel;
import org.apache.logging.log4j.LogManager;

public final class ViaModernItemModels {
   private static final String NETHERITE_SWORD_SOURCE_ID = "VB|Protocol1_16To1_15_2|id";
   private static final int NETHERITE_SWORD_1_16_ID = 606;
   private static final ModelResourceLocation NETHERITE_SWORD_MODEL = new ModelResourceLocation("netherite_sword", "inventory");
   private static final ModelResourceLocation FARMLAND_MODEL = new ModelResourceLocation("farmland", "inventory");
   private static final Map<String, Map<Integer, List<ViaModernItemModels.Entry>>> CATALOG = loadCatalog("modern-items.json", "boop:modern/[a-z0-9_]+", false);
   private static final Map<String, Map<Integer, List<ViaModernItemModels.Entry>>> BLOCK_CATALOG = loadCatalog(
      "modern-block-items.json", "boop:modern_block_items/[a-z0-9_]+", true
   );

   private ViaModernItemModels() {
   }

   static String sourceIdentifier(ItemStack stack) {
      ViaModernItemModels.Entry entry = entry(stack);
      return entry != null ? entry.identifier : (isNetheriteSword(stack) ? "minecraft:netherite_sword" : null);
   }

   static String legacyIdentifier(int itemId) {
      Map<Integer, List<ViaModernItemModels.Entry>> legacy = CATALOG.get("VR|Protocol1_9To1_8|id");
      List<ViaModernItemModels.Entry> entries = legacy == null ? null : legacy.get(itemId);
      return entries != null && !entries.isEmpty() ? entries.get(0).identifier : null;
   }

   public static IBakedModel withoutProxyTint(IBakedModel model) {
      return ViaUntintedItemModel.wrap(model);
   }

   public static boolean isNetheriteSword(ItemStack stack) {
      if (stack != null && stack.field_77994_a > 0 && stack.func_77973_b() == Items.field_151048_u) {
         NBTTagCompound tag = stack.func_77978_p();
         return tag != null
            && tag.func_150297_b("VB|Protocol1_16To1_15_2|id", 3)
            && matchesSourceIdentity(Item.func_150891_b(stack.func_77973_b()), "VB|Protocol1_16To1_15_2|id", tag.func_74762_e("VB|Protocol1_16To1_15_2|id"));
      } else {
         return false;
      }
   }

   static boolean matchesSourceIdentity(int proxyItemId, String sourceIdKey, int sourceItemId) {
      return proxyItemId == Item.func_150891_b(Items.field_151048_u) && "VB|Protocol1_16To1_15_2|id".equals(sourceIdKey) && sourceItemId == 606;
   }

   public static ModelResourceLocation modelLocation(ItemStack stack) {
      ViaModernItemModels.Entry entry = entry(stack);
      return entry != null ? entry.model : (isNativeFarmland(stack) ? FARMLAND_MODEL : (isNetheriteSword(stack) ? NETHERITE_SWORD_MODEL : null));
   }

   private static boolean isNativeFarmland(ItemStack stack) {
      return stack != null && stack.field_77994_a > 0 && stack.func_77973_b() == Item.func_150898_a(Blocks.field_150458_ak);
   }

   public static void registerModelVariants() {
      List<String> models = new ArrayList<>();
      models.add("diamond_sword");
      models.add("netherite_sword");
      models.add("farmland");

      for (String variant : new String[]{"crossbow_pulling_0", "crossbow_pulling_1", "crossbow_pulling_2", "crossbow_arrow", "crossbow_firework"}) {
         models.add("boop:modern/" + variant);
      }

      for (ModelResourceLocation location : modernLocations()) {
         String name = location.func_110624_b() + ":" + location.func_110623_a();
         if (!models.contains(name)) {
            models.add(name);
         }
      }

      ModelBakery.addVariantName(Items.field_151048_u, models.toArray(new String[models.size()]));
   }

   static List<ModelResourceLocation> modernLocations() {
      Set<ModelResourceLocation> result = new LinkedHashSet<>();
      result.add(NETHERITE_SWORD_MODEL);

      for (String variant : new String[]{"crossbow_pulling_0", "crossbow_pulling_1", "crossbow_pulling_2", "crossbow_arrow", "crossbow_firework"}) {
         result.add(new ModelResourceLocation("boop:modern/" + variant, "inventory"));
      }

      for (ViaModernItemModels.Entry entry : allEntries(CATALOG)) {
         entry.locations(result);
         if (entry.model.func_110623_a().endsWith("_spear")) {
            result.add(new ModelResourceLocation(entry.model.func_110624_b() + ":" + entry.model.func_110623_a() + "_in_hand", "inventory"));
         }
      }

      for (ViaModernItemModels.Entry entry : allEntries(BLOCK_CATALOG)) {
         entry.locations(result);
      }

      result.addAll(ViaArmorTrimItemModels.locations());
      return new ArrayList<>(result);
   }

   public static IBakedModel selectModel(ItemStack stack, ModelManager manager, IBakedModel ordinary) {
      ViaModernItemModels.Entry entry = entry(stack);
      ModelResourceLocation location = entry != null
         ? entry.model
         : (isNativeFarmland(stack) ? FARMLAND_MODEL : (isNetheriteSword(stack) ? NETHERITE_SWORD_MODEL : null));
      IBakedModel selected = ordinary;
      if (location != null && manager != null) {
         IBakedModel modern = manager.func_174953_a(location);
         if (modern != null && modern != manager.func_174951_a()) {
            if (modern instanceof ISmartItemModel) {
               modern = ((ISmartItemModel)modern).handleItemState(stack);
            }

            if (modern != null && modern != manager.func_174951_a()) {
               selected = entry == null ? modern : entry.untinted(modern);
            }
         }
      }

      return ViaArmorTrimItemModels.select(stack, manager, selected);
   }

   public static IBakedModel selectEntityModel(ItemStack stack, EntityLivingBase entity, ModelManager manager, IBakedModel ordinary) {
      if (ViaModernItemUsePhysics.isSpear(stack)) {
         ModelResourceLocation location = modelLocation(stack);
         if (location == null) {
            return ordinary;
         }

         IBakedModel model = manager.func_174953_a(
            new ModelResourceLocation(location.func_110624_b() + ":" + location.func_110623_a() + "_in_hand", "inventory")
         );
         return model != null && model != manager.func_174951_a() ? ViaUntintedItemModel.wrap(model) : ordinary;
      } else {
         if (!ViaModernItemUsePhysics.isCrossbow(stack)) {
            return ordinary;
         }

         String variant = crossbowVariant(stack, activeUseTicks(entity, stack));
         IBakedModel model = manager.func_174953_a(new ModelResourceLocation("boop:modern/" + variant, "inventory"));
         return model != null && model != manager.func_174951_a() ? ViaUntintedItemModel.wrap(model) : ordinary;
      }
   }

   static int activeUseTicks(EntityLivingBase entity, ItemStack stack) {
      if (!(entity instanceof EntityPlayer)) {
         return 0;
      } else {
         EntityPlayer player = (EntityPlayer)entity;
         boolean offhand = ViaOffhandState.using(player) && ViaOffhandState.get(player) == stack;
         ItemStack active = offhand ? stack : player.func_71011_bu();
         if (active == stack && (!ViaOffhandState.using(player) || offhand)) {
            int remaining = offhand ? ViaOffhandState.useTicks(player) : player.func_71052_bv();
            return remaining > 0 ? Math.max(0, ViaModernItemUsePhysics.continuousUseDuration(stack) - remaining) : 0;
         } else {
            return 0;
         }
      }
   }

   static String crossbowVariant(ItemStack stack, int useTicks) {
      if (!ViaModernItemUsePhysics.isChargedCrossbow(stack)) {
         if (useTicks <= 0) {
            return "crossbow";
         }

         int charge = crossbowChargeDuration(stack);
         float progress = (float)useTicks / charge;
         return progress >= 1.0F ? "crossbow_pulling_2" : (progress >= 0.58F ? "crossbow_pulling_1" : "crossbow_pulling_0");
      } else {
         NBTTagCompound tag = stack.func_77978_p();
         NBTTagList projectiles = tag.func_150295_c("ChargedProjectiles", 10);

         for (int i = 0; i < projectiles.func_74745_c(); i++) {
            String id = projectiles.func_150305_b(i).func_74779_i("id");
            if ("minecraft:firework_rocket".equals(id) || "minecraft:fireworks".equals(id)) {
               return "crossbow_firework";
            }
         }

         return "crossbow_arrow";
      }
   }

   public static int crossbowChargeDuration(ItemStack stack) {
      return Math.max(1, 25 - 5 * quickCharge(stack));
   }

   private static int quickCharge(ItemStack stack) {
      NBTTagCompound tag = stack.func_77978_p();
      if (tag == null) {
         return 0;
      }

      int level = 0;

      for (String key : tag.func_150296_c()) {
         if (key.equals("Enchantments") || key.endsWith("|Enchantments")) {
            NBTTagList enchants = tag.func_150295_c(key, 10);

            for (int i = 0; i < enchants.func_74745_c(); i++) {
               NBTTagCompound enchant = enchants.func_150305_b(i);
               if ("minecraft:quick_charge".equals(enchant.func_74779_i("id"))) {
                  level = Math.max(level, Math.min(5, enchant.func_74762_e("lvl")));
               }
            }
         }
      }

      return level;
   }

   static int catalogSize() {
      return allEntries(CATALOG).size();
   }

   static int blockCatalogSize() {
      return allEntries(BLOCK_CATALOG).size();
   }

   static int placementState(ItemStack stack) {
      if (stack != null && stack.field_77994_a > 0 && stack.func_77973_b() instanceof ItemBlock && stack.func_77978_p() != null) {
         ViaModernItemModels.Entry block = entry(BLOCK_CATALOG, stack, stack.func_77978_p(), Item.func_150891_b(stack.func_77973_b()));
         Integer state = block == null ? null : ViaModernItemModels.PlacementStates.STATES.get(block.sourceItemId);
         return state == null ? -1 : state;
      } else {
         return -1;
      }
   }

   private static List<ViaModernItemModels.Entry> allEntries(Map<String, Map<Integer, List<ViaModernItemModels.Entry>>> catalog) {
      List<ViaModernItemModels.Entry> result = new ArrayList<>();

      for (Map<Integer, List<ViaModernItemModels.Entry>> group : catalog.values()) {
         for (List<ViaModernItemModels.Entry> entries : group.values()) {
            result.addAll(entries);
         }
      }

      return result;
   }

   static void bakeSpecialBlockItems(ModelBakeEvent event) {
      for (ViaModernItemModels.Entry entry : allEntries(BLOCK_CATALOG)) {
         bakeSpecialBlockItem(event, entry);

         for (ViaModernItemModels.Entry variant : entry.cases) {
            bakeSpecialBlockItem(event, variant);
         }
      }
   }

   private static void bakeSpecialBlockItem(ModelBakeEvent event, ViaModernItemModels.Entry entry) {
      if (entry.specialState >= 0) {
         IBakedModel source = ViaModernSpecialBlockVisuals.itemSource(entry.specialState);
         if (source != null) {
            try {
               ResourceLocation file = new ResourceLocation(entry.model.func_110624_b(), "models/item/" + entry.model.func_110623_a() + ".json");

               ItemCameraTransforms transforms;
               try (InputStream stream = Minecraft.func_71410_x().func_110442_L().func_110536_a(file).func_110527_b()) {
                  transforms = ModelBlock.func_178307_a(new InputStreamReader(stream, StandardCharsets.UTF_8)).func_181682_g();
               }

               event.modelRegistry.func_82595_a(entry.model, ViaModernBlockItemModel.special(source, transforms, entry.tints, entry.specialTransform));
            } catch (Exception failure) {
               LogManager.getLogger("Boop").warn("Could not bake modern block item " + entry.model, failure);
            }
         }
      }
   }

   private static ViaModernItemModels.Entry entry(ItemStack stack) {
      if (stack != null && stack.field_77994_a > 0 && stack.func_77973_b() != null) {
         NBTTagCompound tag = stack.func_77978_p();
         if (tag == null) {
            return null;
         } else {
            int proxyId = Item.func_150891_b(stack.func_77973_b());
            ViaModernItemModels.Entry block = entry(BLOCK_CATALOG, stack, tag, proxyId);
            ViaModernItemModels.Entry ordinary = entry(CATALOG, stack, tag, proxyId);
            if (block == null) {
               return ordinary;
            } else if (ordinary == null) {
               return block;
            } else {
               return block.priority <= ordinary.priority && (block.priority != ordinary.priority || block.property == null) ? ordinary : block;
            }
         }
      } else {
         return null;
      }
   }

   private static ViaModernItemModels.Entry entry(
      Map<String, Map<Integer, List<ViaModernItemModels.Entry>>> catalog, ItemStack stack, NBTTagCompound tag, int proxyId
   ) {
      ViaModernItemModels.Entry best = null;
      int score = -1;
      boolean ambiguous = false;

      for (Map.Entry<String, Map<Integer, List<ViaModernItemModels.Entry>>> group : catalog.entrySet()) {
         if (tag.func_150297_b(group.getKey(), 3)) {
            List<ViaModernItemModels.Entry> choices = group.getValue().get(tag.func_74762_e(group.getKey()));
            if (choices != null) {
               for (ViaModernItemModels.Entry candidate : choices) {
                  if (candidate.proxyId == proxyId && (!candidate.matchData || stack.func_77952_i() == candidate.proxyData) && candidate.identityMatches(tag)) {
                     int specificity = candidate.identity.size();
                     if (best != null && candidate.priority <= best.priority && (candidate.priority != best.priority || specificity <= score)) {
                        if (candidate.priority == best.priority && specificity == score && !best.model.equals(candidate.model)) {
                           ambiguous = true;
                        }
                     } else {
                        best = candidate;
                        score = specificity;
                        ambiguous = false;
                     }
                  }
               }
            }
         }
      }

      return best != null && !ambiguous ? best.select(tag) : null;
   }

   private static Map<String, Map<Integer, List<ViaModernItemModels.Entry>>> loadCatalog(String resource, String modelPattern, boolean blockItem) {
      Map<String, Map<Integer, List<ViaModernItemModels.Entry>>> result = new LinkedHashMap<>();

      try (InputStream stream = ViaModernItemModels.class.getClassLoader().getResourceAsStream("assets/boop/via/" + resource)) {
         if (stream == null) {
            return result;
         }

         JsonObject root = new JsonParser().parse(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
         if (root.get("schema").getAsInt() != 1) {
            throw new IllegalArgumentException("Unknown catalog schema");
         }

         for (JsonElement value : root.getAsJsonArray("items")) {
            JsonObject item = value.getAsJsonObject();
            String key = item.get("sourceKey").getAsString();
            if (!key.startsWith("VB|") && !key.startsWith("VR|") || !key.endsWith("|id")) {
               throw new IllegalArgumentException("Invalid modern source identity");
            }

            Map<Integer, List<ViaModernItemModels.Entry>> group = result.get(key);
            if (group == null) {
               group = new LinkedHashMap<>();
               result.put(key, group);
            }

            int id = item.get("sourceId").getAsInt();
            List<ViaModernItemModels.Entry> entries = group.get(id);
            if (entries == null) {
               entries = new ArrayList<>();
               group.put(id, entries);
            }

            ViaModernItemModels.Entry entry = new ViaModernItemModels.Entry(item, null, blockItem, modelPattern);
            entry.identity.put(key, id);
            if (blockItem && item.has("wireNbt") && !item.get("wireNbt").isJsonNull()) {
               NBTTagCompound wire = JsonToNBT.func_180713_a(item.get("wireNbt").getAsString());

               for (String marker : wire.func_150296_c()) {
                  if ((marker.startsWith("VB|") || marker.startsWith("VR|"))
                     && (marker.endsWith("|id") || marker.endsWith("|data"))
                     && wire.func_150297_b(marker, 99)) {
                     entry.identity.put(marker, wire.func_74762_e(marker));
                  }
               }
            }

            for (ViaModernItemModels.Entry existing : entries) {
               if (existing.proxyId == entry.proxyId
                  && existing.proxyData == entry.proxyData
                  && existing.matchData == entry.matchData
                  && existing.identity.equals(entry.identity)) {
                  throw new IllegalArgumentException("Duplicate modern item identity: " + entry.model);
               }
            }

            entries.add(entry);
         }
      } catch (Exception failure) {
         result.clear();
         LogManager.getLogger("Boop").warn("Could not load modern item catalog " + resource, failure);
      }

      return result;
   }

   private static final class Entry {
      final int proxyId;
      final int proxyData;
      final int priority;
      final int sourceItemId;
      final String identifier;
      final boolean matchData;
      final boolean blockItem;
      final ModelResourceLocation model;
      final int specialState;
      final int[] tints;
      final float[] specialTransform;
      final Map<String, Integer> identity = new LinkedHashMap<>();
      final List<ViaModernItemModels.Entry> cases = new ArrayList<>();
      final String property;
      final List<String> values = new ArrayList<>();
      IBakedModel source;
      IBakedModel visual;

      Entry(JsonObject data, ViaModernItemModels.Entry parent, boolean blockItem, String modelPattern) {
         this.identifier = parent != null ? parent.identifier : "minecraft:" + data.get("name").getAsString();
         String name = data.get("model").getAsString();
         if (!name.matches(modelPattern)) {
            throw new IllegalArgumentException("Invalid modern item model " + name);
         }

         this.model = new ModelResourceLocation(name, "inventory");
         this.proxyId = parent == null ? data.get("proxyId").getAsInt() : parent.proxyId;
         this.proxyData = parent == null ? data.get("proxyData").getAsInt() : parent.proxyData;
         this.sourceItemId = parent != null ? parent.sourceItemId : (data.has("fullChain26_3Id") ? data.get("fullChain26_3Id").getAsInt() : -1);
         this.priority = parent != null
            ? parent.priority
            : (data.has("serverVersion") ? data.get("serverVersion").getAsInt() : ProtocolVersion.v1_9.getVersion());
         this.matchData = parent == null ? data.has("matchData") && data.get("matchData").getAsBoolean() : parent.matchData;
         this.blockItem = blockItem;
         this.specialState = data.has("specialState") ? data.get("specialState").getAsInt() : -1;
         JsonArray colours = data.has("tints") ? data.getAsJsonArray("tints") : null;
         this.tints = new int[colours == null ? 0 : colours.size()];

         for (int i = 0; i < this.tints.length; i++) {
            this.tints[i] = colours.get(i).getAsInt();
         }

         if (data.has("specialTransform")) {
            JsonArray matrix = data.getAsJsonArray("specialTransform");
            if (matrix.size() != 16) {
               throw new IllegalArgumentException("Expected a 4x4 special item transform");
            }

            this.specialTransform = new float[16];

            for (int i = 0; i < 16; i++) {
               this.specialTransform[i] = matrix.get(i).getAsFloat();
               if (!Float.isFinite(this.specialTransform[i])) {
                  throw new IllegalArgumentException("Nonfinite special item transform");
               }
            }
         } else {
            this.specialTransform = null;
         }

         this.property = data.has("property") ? data.get("property").getAsString() : null;
         if (data.has("values")) {
            for (JsonElement value : data.getAsJsonArray("values")) {
               this.values.add(value.getAsString());
            }
         }

         if (data.has("caseModels")) {
            for (JsonElement value : data.getAsJsonArray("caseModels")) {
               this.cases.add(new ViaModernItemModels.Entry(value.getAsJsonObject(), this, blockItem, modelPattern));
            }
         }
      }

      boolean identityMatches(NBTTagCompound tag) {
         for (Map.Entry<String, Integer> marker : this.identity.entrySet()) {
            if (!tag.func_150297_b(marker.getKey(), 99) || tag.func_74762_e(marker.getKey()) != marker.getValue()) {
               return false;
            }
         }

         return true;
      }

      ViaModernItemModels.Entry select(NBTTagCompound tag) {
         NBTTagCompound state = tag.func_74775_l("BlockStateTag");

         for (ViaModernItemModels.Entry variant : this.cases) {
            if (variant.property != null && state.func_150297_b(variant.property, 8) && variant.values.contains(state.func_74779_i(variant.property))) {
               return variant;
            }
         }

         return this;
      }

      void locations(Set<ModelResourceLocation> result) {
         result.add(this.model);

         for (ViaModernItemModels.Entry variant : this.cases) {
            variant.locations(result);
         }
      }

      IBakedModel untinted(IBakedModel model) {
         if (this.source != model) {
            this.visual = this.blockItem ? ViaModernBlockItemModel.wrap(model, this.tints) : ViaUntintedItemModel.wrap(model);
            this.source = model;
         }

         return this.visual;
      }
   }

   private static final class PlacementStates {
      static final Map<Integer, Integer> STATES = load();

      private static Map<Integer, Integer> load() {
         Map<Integer, Integer> result = new LinkedHashMap<>();

         try (InputStream stream = ViaModernItemModels.class.getResourceAsStream("/assets/boop/via/modern-placement-states.json")) {
            if (stream == null) {
               return result;
            }

            JsonObject root = new JsonParser().parse(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            if (root.get("schema").getAsInt() != 1) {
               throw new IllegalArgumentException("Unknown placement catalog schema");
            }

            for (JsonElement value : root.getAsJsonArray("items")) {
               JsonObject row = value.getAsJsonObject();
               int state = row.get("stateId").getAsInt();
               if (state < 0 || state >= 65535 || result.put(row.get("itemId").getAsInt(), state) != null) {
                  throw new IllegalArgumentException("Invalid or duplicate placement identity");
               }
            }
         } catch (Exception failure) {
            result.clear();
            LogManager.getLogger("Boop").warn("Could not load modern placement catalog", failure);
         }

         return result;
      }
   }
}
