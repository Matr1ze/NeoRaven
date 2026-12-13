package xyz.daikirai.via.modern;

import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Items;
import net.minecraft.nbt.NBTTagCompound;

/** Reads reversible Via item metadata, never the legacy substitute's display name or item id. */
public final class ViaModernItemUsePhysics {
    private static final String SHIELD_ID = "VR|Protocol1_9To1_8|id";
    private static final String CROSSBOW_ID = "VB|Protocol1_14To1_13_2|id";
    private static final String SPYGLASS_ID = "VB|Protocol1_17To1_16_4|id";
    private static final String TOTEM_ID = "VB|Protocol1_11To1_10|id";
    private static final String SPEAR_ID = "VB|Protocol1_21_11To1_21_9|id";
    private static final String USE_EFFECTS = "VB|Protocol1_21_11To1_21_9|backup";

    private ViaModernItemUsePhysics() { }

    public static boolean isShield(ItemStack stack) {
        return originalId(stack, SHIELD_ID, 442);
    }

    public static boolean isCrossbow(ItemStack stack) {
        return originalId(stack, CROSSBOW_ID, 856);
    }

    /** Verified 1.17 and 26.3 downgrade chains preserve this marker on a native stick. */
    public static boolean isSpyglass(ItemStack stack) {
        return stack != null && stack.stackSize > 0 && stack.getItem() == Items.stick
                && originalId(stack, SPYGLASS_ID, 799);
    }

    /** A totem is passive; the native horse-armor carrier must never decide offhand use. */
    public static boolean isPassiveTotem(ItemStack stack) {
        return stack != null && stack.stackSize > 0 && stack.getItem() == Items.golden_horse_armor
                && originalId(stack, TOTEM_ID, 449);
    }

    /** Exact original spear identity and its verified full-chain sword carrier, including damage. */
    public static boolean isSpear(ItemStack stack) {
        if (stack == null || stack.stackSize <= 0) return false;
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null || !tag.hasKey(SPEAR_ID, 3)) return false;
        switch (tag.getInteger(SPEAR_ID)) {
            case 1296: return stack.getItem() == Items.wooden_sword;
            case 1297: return stack.getItem() == Items.stone_sword;
            case 1298:
            case 1299: return stack.getItem() == Items.iron_sword;
            case 1300: return stack.getItem() == Items.golden_sword;
            case 1301:
            case 1302: return stack.getItem() == Items.diamond_sword;
            default: return false;
        }
    }

    /** The official kinetic-weapon use lasts 72000 ticks, never the carrier's local block logic. */
    public static int continuousUseDuration(ItemStack stack) {
        if (isSpyglass(stack)) return 1200;
        return isShield(stack) || isSpear(stack) || isCrossbow(stack)
                ? 72000 : stack == null ? 0 : Math.max(1, stack.getMaxItemUseDuration());
    }

    private static boolean originalId(ItemStack stack, String key, int id) {
        NBTTagCompound tag = stack == null ? null : stack.getTagCompound();
        return tag != null && tag.hasKey(key, 3) && tag.getInteger(key) == id;
    }

    /** Modern keeps using the same item after an authoritative slot update replaces its stack. */
    public static boolean sameSourceItem(ItemStack first, ItemStack second) {
        if (first == null || second == null || first.stackSize <= 0 || second.stackSize <= 0
                || first.getItem() != second.getItem()) return false;
        return sameOriginalIds(first.getTagCompound(), second.getTagCompound())
                && sameOriginalIds(second.getTagCompound(), first.getTagCompound());
    }

    private static boolean sameOriginalIds(NBTTagCompound first, NBTTagCompound second) {
        if (first == null) return true;
        for (String key : first.getKeySet()) {
            if ((key.startsWith("VB|") || key.startsWith("VR|")) && key.endsWith("|id")) {
                if (second == null || !first.getTag(key).equals(second.getTag(key))) return false;
            }
        }
        return true;
    }

    /** Any translated replacement stays out of the explicitly vanilla-sword cosmetic path. */
    public static boolean hasTranslatedIdentity(ItemStack stack) {
        NBTTagCompound tag = stack == null ? null : stack.getTagCompound();
        if (tag == null) return false;
        for (String key : tag.getKeySet()) {
            if ((key.startsWith("VB|") || key.startsWith("VR|")) && key.endsWith("|id")) return true;
            if ((key.startsWith("VB|") || key.startsWith("VV|")) && key.endsWith("|backup")
                    && tag.hasKey(key, 10)) {
                NBTTagCompound backup = tag.getCompoundTag(key);
                if (backup.hasKey("use_effects") || backup.hasKey("consumable")
                        || backup.hasKey("blocks_attacks") || backup.hasKey("use_remainder")) return true;
            }
        }
        return false;
    }

    /** A loaded crossbow fires once on use; it must not enter the legacy bow's draw animation. */
    public static boolean isChargedCrossbow(ItemStack stack) {
        if (!isCrossbow(stack)) return false;
        NBTTagCompound tag = stack.getTagCompound();
        return tag.getBoolean("Charged") || tag.hasKey("ChargedProjectiles", 9)
                && tag.getTagList("ChargedProjectiles", 10).tagCount() != 0;
    }

    /** Modern clients wait for the server's completion; the old client finishes food by itself. */
    public static boolean awaitsServerCompletion(ItemStack stack) {
        if (stack == null) return false;
        EnumAction action = stack.getItemUseAction();
        return action == EnumAction.EAT || action == EnumAction.DRINK;
    }

    /** Modern ranged weapons also search the opposite held hand before the inventory. */
    public static boolean isHeldProjectile(ItemStack stack, boolean crossbow) {
        return stack != null && stack.stackSize > 0
                && (stack.getItem() == Items.arrow || crossbow && stack.getItem() == Items.fireworks);
    }

    public static float speedMultiplier(ItemStack stack) {
        NBTTagCompound effects = useEffects(stack);
        // Default components are absent from the item patch and therefore from Via's backup.
        // Item.Properties.spear installs UseEffects(true, false, 1) in the official 26.3 jar.
        if (effects == null) return isSpear(stack) ? 1F : .2F;
        if (!effects.hasKey("speed_multiplier", 99)) return .2F;
        float value = effects.getFloat("speed_multiplier");
        return !Float.isNaN(value) && !Float.isInfinite(value) && value >= 0F && value <= 1F ? value : .2F;
    }

    public static boolean canSprint(ItemStack stack) {
        NBTTagCompound effects = useEffects(stack);
        return effects == null ? isSpear(stack) : effects.getBoolean("can_sprint");
    }

    private static NBTTagCompound useEffects(ItemStack stack) {
        NBTTagCompound tag = stack == null ? null : stack.getTagCompound();
        if (tag == null || !tag.hasKey(USE_EFFECTS, 10)) return null;
        NBTTagCompound backup = tag.getCompoundTag(USE_EFFECTS);
        return backup.hasKey("use_effects", 10) ? backup.getCompoundTag("use_effects") : null;
    }
}
