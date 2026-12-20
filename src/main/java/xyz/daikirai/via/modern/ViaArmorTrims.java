package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.protocols.v1_20_3to1_20_5.storage.ArmorTrimStorage;
import com.viaversion.viaversion.util.KeyMappings;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;

public final class ViaArmorTrims {
   private static final Set<String> PATTERNS = new HashSet<>(
      Arrays.asList(
         "bolt",
         "coast",
         "dune",
         "eye",
         "flow",
         "host",
         "raiser",
         "rib",
         "sentry",
         "shaper",
         "silence",
         "snout",
         "spire",
         "tide",
         "vex",
         "ward",
         "wayfinder",
         "wild"
      )
   );
   private static final Set<String> MATERIALS = new HashSet<>(
      Arrays.asList("amethyst", "copper", "diamond", "emerald", "gold", "iron", "lapis", "netherite", "quartz", "redstone", "resin")
   );
   private static final Set<String> DARKER = new HashSet<>(Arrays.asList("copper", "diamond", "gold", "iron", "netherite"));
   private static final Map<String, ResourceLocation> TEXTURES = new ConcurrentHashMap<>();

   private ViaArmorTrims() {
   }

   public static ResourceLocation texture(ItemStack stack, int layer) {
      return texture(stack, layer, null);
   }

   static ResourceLocation texture(ItemStack stack, int layer, UserConnection user) {
      if (stack != null && stack.field_77994_a > 0 && stack.func_77973_b() instanceof ItemArmor) {
         ItemArmor armor = (ItemArmor)stack.func_77973_b();
         if (layer != (armor.field_77881_a == 2 ? 2 : 1)) {
            return null;
         }

         String pattern = pattern(stack, user);
         String material = palette(stack, user);
         if (pattern != null && material != null) {
            String path = "textures/trims/entity/" + (layer == 2 ? "humanoid_leggings/" : "humanoid/") + pattern + "_" + material + ".png";
            ResourceLocation resource = TEXTURES.get(path);
            if (resource == null) {
               resource = new ResourceLocation("minecraft", path);
               TEXTURES.put(path, resource);
            }

            return resource;
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   public static String pattern(ItemStack stack) {
      return pattern(stack, null);
   }

   static String pattern(ItemStack stack, UserConnection user) {
      NBTTagCompound trim = trim(stack);
      if (trim == null) {
         return null;
      }

      String pattern = entry(trim, "pattern", "asset_id", user);
      return PATTERNS.contains(pattern) ? pattern : null;
   }

   public static String palette(ItemStack stack) {
      return palette(stack, null);
   }

   static String palette(ItemStack stack, UserConnection user) {
      NBTTagCompound trim = trim(stack);
      if (trim != null && pattern(stack, user) != null) {
         String material = entry(trim, "material", "asset_name", user);
         if (!MATERIALS.contains(material)) {
            return null;
         }

         ItemArmor armor = (ItemArmor)stack.func_77973_b();
         int layer = armor.field_77881_a == 2 ? 2 : 1;
         String base = armor.func_82812_d().name().toLowerCase(Locale.ROOT);
         String ordinary = "";
         if (!ordinary.equals(ViaModernArmorModels.texturePath(stack, layer, null, ordinary))) {
            base = "netherite";
         }

         if (material.equals(base) && DARKER.contains(material)) {
            material = material + "_darker";
         }

         return material;
      } else {
         return null;
      }
   }

   public static String piece(ItemStack stack) {
      if (stack != null && stack.func_77973_b() instanceof ItemArmor) {
         switch (((ItemArmor)stack.func_77973_b()).field_77881_a) {
            case 0:
               return "helmet";
            case 1:
               return "chestplate";
            case 2:
               return "leggings";
            case 3:
               return "boots";
            default:
               return null;
         }
      } else {
         return null;
      }
   }

   private static NBTTagCompound trim(ItemStack stack) {
      if (stack != null && stack.field_77994_a > 0 && stack.func_77973_b() instanceof ItemArmor) {
         NBTTagCompound tag = stack.func_77978_p();
         if (tag == null) {
            return null;
         }

         if (tag.func_150297_b("Trim", 10)) {
            return tag.func_74775_l("Trim");
         }

         if (tag.func_150297_b("VB|Protocol1_20To1_19_4|Trim", 10)) {
            return tag.func_74775_l("VB|Protocol1_20To1_19_4|Trim");
         }

         if (!tag.func_150297_b("VV|DataComponents", 10)) {
            return null;
         }

         NBTTagCompound components = tag.func_74775_l("VV|DataComponents");
         return components.func_150297_b("trim", 10) ? components.func_74775_l("trim") : null;
      } else {
         return null;
      }
   }

   private static String entry(NBTTagCompound trim, String key, String inlineKey, UserConnection user) {
      String value;
      if (trim.func_150297_b(key, 8)) {
         value = trim.func_74779_i(key);
      } else if (trim.func_150297_b(key, 99)) {
         if (user == null) {
            ViaSession session = ViaClient.currentSession();
            user = session == null ? null : session.user;
         }

         ArmorTrimStorage registry = user == null ? null : user.get(ArmorTrimStorage.class);
         if (registry == null) {
            return "";
         }

         KeyMappings mappings = key.equals("pattern") ? registry.trimPatterns() : registry.trimMaterials();
         if (mappings == null) {
            return "";
         }

         int id = trim.func_74762_e(key);
         if (id < 0) {
            return "";
         }

         try {
            value = mappings.idToKey(id);
         } catch (IndexOutOfBoundsException missing) {
            return "";
         }

         if (value == null) {
            return "";
         }
      } else {
         if (!trim.func_150297_b(key, 10)) {
            return "";
         }

         NBTTagCompound entry = trim.func_74775_l(key);
         if (entry.func_150297_b(inlineKey, 8)) {
            value = entry.func_74779_i(inlineKey);
         } else if (key.equals("pattern") && entry.func_150297_b("assetId", 8)) {
            value = entry.func_74779_i("assetId");
         } else {
            if (!key.equals("material") || !entry.func_150297_b("palette_id", 8)) {
               return "";
            }

            value = entry.func_74779_i("palette_id");
            if (value.startsWith("minecraft:trim/")) {
               value = value.substring("minecraft:trim/".length());
            }
         }
      }

      if (value.startsWith("minecraft:")) {
         return value.substring("minecraft:".length());
      } else {
         return value.indexOf(58) < 0 ? value : "";
      }
   }
}
