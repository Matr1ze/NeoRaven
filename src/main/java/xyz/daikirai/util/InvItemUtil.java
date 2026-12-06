package xyz.daikirai.util;

import com.google.common.collect.Multimap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockAnvil;
import net.minecraft.block.BlockBasePressurePlate;
import net.minecraft.block.BlockBed;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockButton;
import net.minecraft.block.BlockCactus;
import net.minecraft.block.BlockCarpet;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockEndPortal;
import net.minecraft.block.BlockEndPortalFrame;
import net.minecraft.block.BlockFalling;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockJukebox;
import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockLever;
import net.minecraft.block.BlockPane;
import net.minecraft.block.BlockPumpkin;
import net.minecraft.block.BlockRailBase;
import net.minecraft.block.BlockRedstoneDiode;
import net.minecraft.block.BlockRedstoneWire;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockSlime;
import net.minecraft.block.BlockSnow;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.BlockTNT;
import net.minecraft.block.BlockTorch;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.BlockTripWire;
import net.minecraft.block.BlockTripWireHook;
import net.minecraft.block.BlockVine;
import net.minecraft.block.BlockWall;
import net.minecraft.block.BlockWeb;
import net.minecraft.block.BlockWorkbench;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemAppleGold;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemEgg;
import net.minecraft.item.ItemEnderPearl;
import net.minecraft.item.ItemFishingRod;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemMonsterPlacer;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemSnowball;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraft.potion.PotionEffect;

import java.util.ArrayList;
import java.util.Iterator;

/**
 * Slot search and item scoring helpers, ported from Myau's {@code util.ItemUtil}.
 *
 * <p>The ported {@code InvManager} picks gear by <em>value</em> instead of by a hand written
 * scoring table, so these helpers keep Myau's exact weights: sword damage from the attribute map
 * plus Sharpness/Fire Aspect, tool speed from the material plus Efficiency, armour from the
 * reduction amount plus Protection/Feather Falling/Projectile Protection, and bow value from
 * Power/Flame/Infinity. Everything scans the 36 inventory slots around the given hotbar slot, so a
 * hotbar preference only decides where the search starts, not what counts as usable.</p>
 */
public final class InvItemUtil {

    private static final Minecraft mc = Minecraft.getMinecraft();
    private static final ArrayList<Integer> SPECIAL_POTIONS = new SpecialPotions();

    private InvItemUtil() {
    }

    // ------------------------------------------------------------------ //
    // Item classes
    // ------------------------------------------------------------------ //

    /** {@code false} for potions, pearls, food, spawn eggs and stars that must never be dropped. */
    public static boolean isNotSpecialItem(ItemStack itemStack) {
        if (itemStack == null) {
            return false;
        }
        Item item = itemStack.getItem();
        if (item instanceof ItemPotion) {
            for (PotionEffect effect : ((ItemPotion) item).getEffects(itemStack)) {
                if (SPECIAL_POTIONS.contains(effect.getPotionID())) {
                    return false;
                }
            }
            return true;
        }
        if (item instanceof ItemEnderPearl) {
            return false;
        }
        if (item instanceof ItemFood && item != Items.spider_eye) {
            return false;
        }
        if (item instanceof ItemMonsterPlacer) {
            return false;
        }
        return item != Items.nether_star;
    }

    /** Blocks worth keeping as building material: solid and not interactable. */
    public static boolean isBlock(ItemStack itemStack) {
        if (itemStack == null || itemStack.stackSize < 1) {
            return false;
        }
        Item item = itemStack.getItem();
        return item instanceof ItemBlock && isContainerBlock((ItemBlock) item);
    }

    public static boolean isProjectile(ItemStack itemStack) {
        if (itemStack == null || itemStack.stackSize < 1) {
            return false;
        }
        Item item = itemStack.getItem();
        return item instanceof ItemEgg || item instanceof ItemSnowball;
    }

    private static boolean isContainerBlock(ItemBlock itemBlock) {
        Block block = itemBlock.getBlock();
        return !isInteractable(block) && isSolid(block);
    }

    /** Blocks that open something or can be toggled; they are kept even when they are solid. */
    public static boolean isInteractable(Block block) {
        if (block instanceof BlockContainer || block instanceof BlockWorkbench || block instanceof BlockAnvil) {
            return true;
        }
        if (block instanceof BlockBed || block instanceof BlockLever || block instanceof BlockJukebox) {
            return true;
        }
        if (block instanceof BlockDoor) {
            return block.getMaterial() != Material.iron;
        }
        return block instanceof BlockTrapDoor || block instanceof BlockFenceGate || block instanceof BlockFence
                || block instanceof BlockButton;
    }

    /** Myau's notion of a block that can be stacked into a wall; decorative shapes are excluded. */
    public static boolean isSolid(Block block) {
        if (block instanceof BlockStairs || block instanceof BlockSlab || block instanceof BlockEndPortalFrame
                || block instanceof BlockEndPortal || block instanceof BlockVine || block instanceof BlockPumpkin
                || block instanceof BlockCactus || block instanceof BlockBush || block instanceof BlockFalling
                || block instanceof BlockWeb || block instanceof BlockPane || block instanceof BlockCarpet
                || block instanceof BlockSnow || block instanceof BlockFence || block instanceof BlockFenceGate
                || block instanceof BlockWall || block instanceof BlockLadder || block instanceof BlockTorch
                || block instanceof BlockRedstoneWire || block instanceof BlockRedstoneDiode
                || block instanceof BlockBasePressurePlate || block instanceof BlockTripWire
                || block instanceof BlockTripWireHook || block instanceof BlockRailBase || block instanceof BlockSlime) {
            return false;
        }
        return !(block instanceof BlockTNT);
    }

    // ------------------------------------------------------------------ //
    // Scoring
    // ------------------------------------------------------------------ //

    public static double attackBonus(ItemStack itemStack) {
        double bonus = 0.0D;
        if (itemStack == null) {
            return 0.0D;
        }
        Multimap<String, AttributeModifier> modifiers = itemStack.getAttributeModifiers();
        for (String attribute : modifiers.keySet()) {
            if (!attribute.equals("generic.attackDamage")) {
                continue;
            }
            Iterator<AttributeModifier> iterator = modifiers.get(attribute).iterator();
            if (iterator.hasNext()) {
                bonus += iterator.next().getAmount();
            }
            break;
        }
        if (itemStack.isItemEnchanted()) {
            bonus += EnchantmentHelper.getEnchantmentLevel(Enchantment.fireAspect.effectId, itemStack);
            bonus += EnchantmentHelper.getEnchantmentLevel(Enchantment.sharpness.effectId, itemStack) * 1.25D;
        }
        return bonus;
    }

    public static float toolEfficiency(ItemStack itemStack) {
        float efficiency = 1.0F;
        if (itemStack != null && itemStack.getItem() instanceof ItemTool) {
            efficiency = ((ItemTool) itemStack.getItem()).getToolMaterial().getEfficiencyOnProperMaterial();
            int level;
            if (efficiency > 1.0F && (level = EnchantmentHelper.getEnchantmentLevel(Enchantment.efficiency.effectId,
                    itemStack)) > 0) {
                efficiency += level * level + 1;
            }
        }
        return efficiency;
    }

    public static float toolEfficiency(ItemStack itemStack, Block block) {
        float efficiency = 1.0F;
        if (itemStack != null) {
            efficiency = itemStack.canHarvestBlock(block) || !(itemStack.getItem() instanceof ItemPickaxe)
                    ? itemStack.getStrVsBlock(block) : 1.0F;
            int level;
            if (itemStack.getItem() instanceof ItemTool && efficiency > 1.0F
                    && (level = EnchantmentHelper.getEnchantmentLevel(Enchantment.efficiency.effectId, itemStack)) > 0) {
                efficiency += level * level + 1;
            }
        }
        return efficiency;
    }

    public static double armorProtection(ItemStack itemStack) {
        double protection = 0.0D;
        if (itemStack != null && itemStack.getItem() instanceof ItemArmor) {
            protection += ((ItemArmor) itemStack.getItem()).damageReduceAmount;
            if (itemStack.isItemEnchanted()) {
                protection += EnchantmentHelper.getEnchantmentLevel(Enchantment.protection.effectId, itemStack) * 0.8D;
                protection += EnchantmentHelper.getEnchantmentLevel(Enchantment.featherFalling.effectId, itemStack) * 0.05D;
                protection += EnchantmentHelper.getEnchantmentLevel(Enchantment.projectileProtection.effectId, itemStack) * 0.01D;
            }
        }
        return protection;
    }

    public static double bowAttackBonus(ItemStack itemStack) {
        double bonus = 0.0D;
        if (itemStack != null && itemStack.getItem() instanceof ItemBow) {
            bonus = 2.0D;
            if (itemStack.isItemEnchanted()) {
                int power = EnchantmentHelper.getEnchantmentLevel(Enchantment.power.effectId, itemStack);
                if (power > 0) {
                    bonus += (power + 1) * 0.25D;
                }
                bonus += EnchantmentHelper.getEnchantmentLevel(Enchantment.flame.effectId, itemStack) * 0.25D;
                bonus += EnchantmentHelper.getEnchantmentLevel(Enchantment.infinity.effectId, itemStack) * 0.05D;
            }
        }
        return bonus;
    }

    // ------------------------------------------------------------------ //
    // Slot search (indices are player inventory slots: 0-8 hotbar, 9-35 main, 36-39 armour)
    // ------------------------------------------------------------------ //

    public static int findSwordSlot(int startSlot, boolean checkDurability) {
        int bestSlot = -1;
        double bestBonus = 0.0D;
        if (startSlot < 0) {
            return bestSlot;
        }
        for (int i = 0; i < 36; i++) {
            int slot = (startSlot + i) % 36;
            ItemStack stack = mc.thePlayer.inventory.getStackInSlot(slot);
            if (stack == null || !(stack.getItem() instanceof ItemSword)) {
                continue;
            }
            if (checkDurability && tooDamaged(stack)) {
                continue;
            }
            double bonus = attackBonus(stack);
            if (bonus > bestBonus) {
                bestSlot = slot;
                bestBonus = bonus;
            }
        }
        return bestSlot;
    }

    public static int findBowSlot(int startSlot, boolean checkDurability) {
        int bestSlot = -1;
        double bestBonus = 0.0D;
        if (startSlot < 0) {
            return bestSlot;
        }
        for (int i = 0; i < 36; i++) {
            int slot = (startSlot + i) % 36;
            ItemStack stack = mc.thePlayer.inventory.getStackInSlot(slot);
            if (stack == null || !(stack.getItem() instanceof ItemBow)) {
                continue;
            }
            if (checkDurability && tooDamaged(stack)) {
                continue;
            }
            double bonus = bowAttackBonus(stack);
            if (bonus > bestBonus) {
                bestSlot = slot;
                bestBonus = bonus;
            }
        }
        return bestSlot;
    }

    public static int findToolSlot(String toolClass, int startSlot, boolean checkDurability) {
        int bestSlot = -1;
        float bestEfficiency = 1.0F;
        if (startSlot < 0) {
            return bestSlot;
        }
        for (int i = 0; i < 36; i++) {
            int slot = (startSlot + i) % 36;
            ItemStack stack = mc.thePlayer.inventory.getStackInSlot(slot);
            if (stack == null || !(stack.getItem() instanceof ItemTool)) {
                continue;
            }
            if (!stack.getItem().getToolClasses(stack).contains(toolClass)) {
                continue;
            }
            if (checkDurability && tooDamaged(stack)) {
                continue;
            }
            float efficiency = toolEfficiency(stack);
            if (efficiency > bestEfficiency) {
                bestSlot = slot;
                bestEfficiency = efficiency;
            }
        }
        return bestSlot;
    }

    /** Best armour of one type; the armour slots 36-39 are included, so this also finds worn gear. */
    public static int findArmorSlot(int armorType, boolean checkDurability) {
        int bestSlot = -1;
        double bestProtection = 0.0D;
        for (int i = 0; i < 40; i++) {
            ItemStack stack = mc.thePlayer.inventory.getStackInSlot(i);
            if (stack == null || !(stack.getItem() instanceof ItemArmor)) {
                continue;
            }
            if (((ItemArmor) stack.getItem()).armorType != armorType) {
                continue;
            }
            if (checkDurability && tooDamaged(stack)) {
                continue;
            }
            double protection = armorProtection(stack);
            if (protection >= bestProtection) {
                bestSlot = i;
                bestProtection = protection;
            }
        }
        return bestSlot;
    }

    public static int findTypeSlot(int startSlot, ItemType type) {
        int bestSlot = -1;
        int bestSize = 0;
        if (startSlot < 0) {
            startSlot = 0;
        }
        for (int i = 0; i < 36; i++) {
            int slot = (startSlot + i) % 36;
            ItemStack stack = mc.thePlayer.inventory.getStackInSlot(slot);
            if (stack == null || !type.contains(stack) || bestSize >= stack.stackSize) {
                continue;
            }
            bestSlot = slot;
            bestSize = stack.stackSize;
        }
        return bestSlot;
    }

    /** Total amount of one item type across the whole inventory. */
    public static int countType(ItemType type) {
        int total = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.thePlayer.inventory.getStackInSlot(i);
            if (stack != null && type.contains(stack)) {
                total += stack.stackSize;
            }
        }
        return total;
    }

    /** Myau keeps a tool only while at least 30 durability points remain. */
    private static boolean tooDamaged(ItemStack stack) {
        return stack.isItemDamaged() && stack.getMaxDamage() - stack.getItemDamage() < 30;
    }

    private static final class SpecialPotions extends ArrayList<Integer> {
        private SpecialPotions() {
            add(1);   // speed
            add(3);   // haste
            add(5);   // strength
            add(6);   // instant health
            add(8);   // jump boost
            add(10);  // regeneration
            add(11);  // resistance
            add(12);  // fire resistance
            add(14);  // invisibility
            add(21);  // health boost
            add(22);  // absorption
        }
    }

    /** Item families the manager keeps a hotbar slot for. */
    public enum ItemType {
        Block {
            @Override
            public boolean contains(ItemStack itemStack) {
                return isBlock(itemStack);
            }
        },
        Projectile {
            @Override
            public boolean contains(ItemStack itemStack) {
                return isProjectile(itemStack);
            }
        },
        FishRod {
            @Override
            public boolean contains(ItemStack itemStack) {
                return itemStack.getItem() instanceof ItemFishingRod;
            }
        },
        GoldApple {
            @Override
            public boolean contains(ItemStack itemStack) {
                return itemStack.getItem() instanceof ItemAppleGold;
            }
        },
        Arrow {
            @Override
            public boolean contains(ItemStack itemStack) {
                return itemStack.getItem() == Items.arrow;
            }
        };

        public abstract boolean contains(ItemStack itemStack);
    }
}
