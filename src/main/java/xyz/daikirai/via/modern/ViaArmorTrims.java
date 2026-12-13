package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.protocols.v1_20_3to1_20_5.storage.ArmorTrimStorage;
import com.viaversion.viaversion.util.KeyMappings;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;

/** The modern smithing decoration is a separate, untinted layer over worn armor. */
public final class ViaArmorTrims {
    private static final Set<String> PATTERNS = new HashSet<String>(Arrays.asList(
            "bolt", "coast", "dune", "eye", "flow", "host", "raiser", "rib", "sentry",
            "shaper", "silence", "snout", "spire", "tide", "vex", "ward", "wayfinder", "wild"));
    private static final Set<String> MATERIALS = new HashSet<String>(Arrays.asList(
            "amethyst", "copper", "diamond", "emerald", "gold", "iron", "lapis",
            "netherite", "quartz", "redstone", "resin"));
    private static final Set<String> DARKER = new HashSet<String>(Arrays.asList(
            "copper", "diamond", "gold", "iron", "netherite"));
    private static final Map<String, ResourceLocation> TEXTURES = new ConcurrentHashMap<String, ResourceLocation>();

    private ViaArmorTrims() { }

    /**
     * Reads the standard server Trim tag without modifying the wire stack. Unknown/custom
     * registry entries are left alone instead of selecting an unrelated bundled texture.
     * Via also retains inline registry definitions, which use assetId in its NBT form.
     */
    public static ResourceLocation texture(ItemStack stack, int layer) {
        return texture(stack, layer, null);
    }

    static ResourceLocation texture(ItemStack stack, int layer, UserConnection user) {
        if (stack == null || stack.stackSize <= 0 || !(stack.getItem() instanceof ItemArmor)) return null;
        ItemArmor armor = (ItemArmor) stack.getItem();
        if (layer != (armor.armorType == 2 ? 2 : 1)) return null;
        String pattern = pattern(stack, user);
        String material = palette(stack, user);
        if (pattern == null || material == null) return null;
        String path = "textures/trims/entity/" + (layer == 2 ? "humanoid_leggings/" : "humanoid/")
                + pattern + "_" + material + ".png";
        ResourceLocation resource = TEXTURES.get(path);
        if (resource == null) {
            resource = new ResourceLocation("minecraft", path);
            TEXTURES.put(path, resource);
        }
        return resource;
    }

    public static String pattern(ItemStack stack) {
        return pattern(stack, null);
    }

    static String pattern(ItemStack stack, UserConnection user) {
        NBTTagCompound trim = trim(stack);
        if (trim == null) return null;
        String pattern = entry(trim, "pattern", "asset_id", user);
        return PATTERNS.contains(pattern) ? pattern : null;
    }

    /** The palette includes vanilla's same-material darker override. */
    public static String palette(ItemStack stack) {
        return palette(stack, null);
    }

    static String palette(ItemStack stack, UserConnection user) {
        NBTTagCompound trim = trim(stack);
        if (trim == null || pattern(stack, user) == null) return null;
        String material = entry(trim, "material", "asset_name", user);
        if (!MATERIALS.contains(material)) return null;
        ItemArmor armor = (ItemArmor) stack.getItem();
        int layer = armor.armorType == 2 ? 2 : 1;
        String base = armor.getArmorMaterial().name().toLowerCase(java.util.Locale.ROOT);
        String ordinary = "";
        if (!ordinary.equals(ViaModernArmorModels.texturePath(stack, layer, null, ordinary))) base = "netherite";
        // Vanilla uses a darker palette when the decoration and armor are the same material.
        if (material.equals(base) && DARKER.contains(material)) material += "_darker";
        return material;
    }

    /** Native armorType order, which differs from equipment packet slot order. */
    public static String piece(ItemStack stack) {
        if (stack == null || !(stack.getItem() instanceof ItemArmor)) return null;
        switch (((ItemArmor) stack.getItem()).armorType) {
            case 0: return "helmet";
            case 1: return "chestplate";
            case 2: return "leggings";
            case 3: return "boots";
            default: return null;
        }
    }

    private static NBTTagCompound trim(ItemStack stack) {
        if (stack == null || stack.stackSize <= 0 || !(stack.getItem() instanceof ItemArmor)) return null;
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) return null;
        if (tag.hasKey("Trim", 10)) return tag.getCompoundTag("Trim");
        // The 1.20->1.19.4 bridge hides that release's extra patterns separately.
        if (tag.hasKey("VB|Protocol1_20To1_19_4|Trim", 10))
            return tag.getCompoundTag("VB|Protocol1_20To1_19_4|Trim");
        // Via hides post-1.20.3 registry entries here rather than emitting unsupported
        // old Trim NBT. Read its backup only; round-trip identity must remain untouched.
        if (!tag.hasKey("VV|DataComponents", 10)) return null;
        NBTTagCompound components = tag.getCompoundTag("VV|DataComponents");
        return components.hasKey("trim", 10) ? components.getCompoundTag("trim") : null;
    }

    private static String entry(NBTTagCompound trim, String key, String inlineKey, UserConnection user) {
        String value;
        if (trim.hasKey(key, 8)) value = trim.getString(key);
        else if (trim.hasKey(key, 99)) {
            if (user == null) {
                ViaSession session = ViaClient.currentSession();
                user = session == null ? null : session.user;
            }
            ArmorTrimStorage registry = user == null ? null : user.get(ArmorTrimStorage.class);
            if (registry == null) return "";
            KeyMappings mappings = key.equals("pattern") ? registry.trimPatterns() : registry.trimMaterials();
            if (mappings == null) return "";
            int id = trim.getInteger(key);
            if (id < 0) return "";
            try { value = mappings.idToKey(id); }
            catch (IndexOutOfBoundsException missing) { return ""; }
            if (value == null) return "";
        }
        else if (trim.hasKey(key, 10)) {
            NBTTagCompound entry = trim.getCompoundTag(key);
            if (entry.hasKey(inlineKey, 8)) value = entry.getString(inlineKey);
            else if (key.equals("pattern") && entry.hasKey("assetId", 8)) value = entry.getString("assetId");
            else if (key.equals("material") && entry.hasKey("palette_id", 8)) {
                value = entry.getString("palette_id");
                if (value.startsWith("minecraft:trim/")) value = value.substring("minecraft:trim/".length());
            } else return "";
        } else return "";
        if (value.startsWith("minecraft:")) return value.substring("minecraft:".length());
        return value.indexOf(':') < 0 ? value : "";
    }
}
