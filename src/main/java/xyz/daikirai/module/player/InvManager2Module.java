package xyz.daikirai.module.player;

import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.inventory.ContainerPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C0EPacketClickWindow;
import net.minecraft.world.WorldSettings.GameType;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.InvItemUtil;
import xyz.daikirai.util.PlayerUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.concurrent.ThreadLocalRandom;

import org.lwjgl.input.Mouse;

/**
 * Myau's {@code InvManager}, ported to this client and kept as {@code InvManager2}:
 * the OpenB4 InvManager keeps the plain name and the {@code InvManager} profile key.
 *
 * <p>The manager only acts while the survival player inventory is open. Once the open delay has
 * passed it performs exactly one container click per tick, in this order:</p>
 *
 * <ol>
 *   <li><b>Auto armour</b>: for each of the four armour pieces, if the best candidate is not the
 *       worn slot, either shift-click the worn piece away (or drop it when the inventory is full)
 *       or shift-click the candidate into the armour slot. Throttled by
 *       {@code Auto armor interval} (in ticks, {@code 0} = every tick).</li>
 *   <li><b>Hotbar assignment</b>: sword, pickaxe, shovel, axe, blocks, projectiles (falling back to
 *       a fishing rod), golden apples and the bow are swapped into their configured hotbar slot
 *       with the mode-2 swap. Each category claims its slot once, so two categories can never fight
 *       over the same slot, and the first category that needs a swap ends the tick.</li>
 *   <li><b>Drop trash</b>: blocks and projectiles above their configured limits, and anything that
 *       is not a special item (potions, pearls, food, spawn eggs, stars), is dropped from the
 *       backpack; items already assigned to a slot, armour and the hotbar are never dropped.</li>
 * </ol>
 *
 * <p>Every container click — the manager's own and the player's manual ones — restarts the
 * randomised {@code Min delay}..{@code Max delay} cooldown through the outgoing click packet, which
 * is Myau's {@code WindowClickEvent} hook. Candidate search, durability cut-off (30 points) and the
 * value weights live in {@link InvItemUtil}.</p>
 *
 * <p><b>Silent sort</b> (added on top of the original module) runs the same pass with no screen
 * open at all — armour, hotbar and {@code Drop trash} included — and keeps going until nothing is
 * left to sort or drop. It re-arms whenever the inventory changes, so loot picked up in a fight is
 * filed away without ever opening the backpack. The clicks go to container window {@code 0}, which
 * already is the player inventory on both sides.</p>
 *
 * <p><b>Silent swing</b> keeps the module's item handling out of the first person view: drops send
 * only the swing packet, and the opening tick of any swing that lands in the same tick as a module
 * click is cleared. The player's own attack animation is left alone.</p>
 */
public final class InvManager2Module extends Module {

    private final SliderSetting minDelay;
    private final SliderSetting maxDelay;
    private final SliderSetting openDelay;
    private final ButtonSetting autoArmor;
    private final SliderSetting autoArmorInterval;
    private final ButtonSetting dropTrash;
    private final ButtonSetting silentSwing;
    private final ButtonSetting checkDurability;
    private final SliderSetting swordSlot;
    private final SliderSetting pickaxeSlot;
    private final SliderSetting shovelSlot;
    private final SliderSetting axeSlot;
    private final SliderSetting blocksSlot;
    private final SliderSetting blockLimit;
    private final SliderSetting projectileSlot;
    private final SliderSetting projectileLimit;
    private final SliderSetting goldAppleSlot;
    private final SliderSetting bowSlot;
    private final ButtonSetting silentSort;
    private final SliderSetting silentDelay;

    private int actionDelay;
    private int openTicks;
    private boolean inventoryOpen;
    private long lastArmorAction;
    private boolean clicked;

    /** Silent pass state: armed by an inventory change, ends when nothing is left to do. */
    private boolean silentActive;
    private boolean screenWasOpen;
    private int silentSettle;
    private int silentIdle;
    private int silentActions;
    private int lastSilentSignature;

    private static final int SILENT_IDLE_TICKS = 6;
    private static final int SILENT_ACTION_CAP = 40;

    public InvManager2Module(int key) {
        super("InvManager2", Category.player, key);
        minDelay = range("Min delay", 1, 0, 20);
        maxDelay = range("Max delay", 2, 0, 20);
        openDelay = range("Open delay", 1, 0, 20);
        autoArmor = toggle("Auto armor", true);
        autoArmorInterval = childRange(autoArmor, "Auto armor interval", 0, 0, 100);
        dropTrash = toggle("Drop trash", false);
        silentSwing = toggle("Silent swing", false);
        checkDurability = toggle("Check durability", true);
        swordSlot = range("Sword slot", 1, 0, 9);
        pickaxeSlot = range("Pickaxe slot", 3, 0, 9);
        shovelSlot = range("Shovel slot", 4, 0, 9);
        axeSlot = range("Axe slot", 5, 0, 9);
        blocksSlot = range("Blocks slot", 2, 0, 9);
        blockLimit = childRange(dropTrash, "Block limit", 128, 64, 2304);
        projectileSlot = range("Projectile slot", 7, 0, 9);
        projectileLimit = childRange(dropTrash, "Projectile limit", 64, 16, 2304);
        goldAppleSlot = range("Gold apple slot", 9, 0, 9);
        bowSlot = range("Bow slot", 8, 0, 9);
        silentSort = toggle("Silent sort", false);
        silentDelay = childRange(silentSort, "Silent delay", 2, 0, 20);
    }

    private ButtonSetting toggle(String name, boolean initial) {
        ButtonSetting setting = new ButtonSetting(name, initial);
        registerSetting(setting);
        return setting;
    }

    private SliderSetting range(String name, int initial, int min, int max) {
        SliderSetting setting = new SliderSetting(name, "", "", initial, min, max, 1, null, null);
        registerSetting(setting);
        return setting;
    }

    /** Registered under {@code parent}, so the row only shows while that toggle is on. */
    private SliderSetting childRange(ButtonSetting parent, String name, int initial, int min, int max) {
        SliderSetting setting = range(name, initial, min, max);
        setting.nestInOnyx(parent, name);
        return setting;
    }

    /** InvMove's {@code Only with inventory manager} gate: the manager will act on this inventory. */
    public static boolean handlesInventory() {
        Module module = ModuleManager.enabled("InvManager2");
        if (!(module instanceof InvManager2Module)) {
            return false;
        }
        return ((InvManager2Module) module).hasWork();
    }

    private boolean hasWork() {
        return autoArmor.isToggled() || dropTrash.isToggled() || slot(swordSlot) > 0 || slot(pickaxeSlot) > 0
                || slot(shovelSlot) > 0 || slot(axeSlot) > 0 || slot(blocksSlot) > 0
                || slot(projectileSlot) > 0 || slot(goldAppleSlot) > 0 || slot(bowSlot) > 0;
    }

    @Override
    public void onDisable() {
        actionDelay = 0;
        openTicks = 0;
        inventoryOpen = false;
        silentActive = false;
        screenWasOpen = false;
        silentSettle = 0;
        silentIdle = 0;
        silentActions = 0;
        lastSilentSignature = 0;
    }

    @Override
    public void onUpdate() {
        if (actionDelay > 0) {
            actionDelay--;
        }
        if (openTicks > 0) {
            openTicks--;
        }
        if (mc.currentScreen != null) {
            screenWasOpen = true;
        }

        boolean playerInventory = mc.currentScreen instanceof GuiInventory
                && ((GuiInventory) mc.currentScreen).inventorySlots instanceof ContainerPlayer;
        if (!playerInventory) {
            inventoryOpen = false;
            silentTick();
            return;
        }
        if (!inventoryOpen) {
            inventoryOpen = true;
            openTicks = slot(openDelay) + 1;
            lastArmorAction = System.currentTimeMillis();
        }
        if (openTicks > 0 || actionDelay > 0 || !validGameMode()) {
            return;
        }
        manageInventory();
    }

    /**
     * Background pass: keeps sorting, equipping and dropping with no screen open at all.
     *
     * <p>In 1.8.9 the player inventory already is container window {@code 0} on both sides, so
     * {@code windowClick} works with no screen open and there is nothing to "open" or close. The
     * pass arms whenever the inventory signature changes (new loot, a broken tool, an emptied
     * slot) and when a screen closes, runs the same {@link #manageInventory()} pass as the open
     * inventory — armour, hotbar and {@code Drop trash} — one click per cooldown tick, and ends
     * once nothing is left to do or the action cap is reached. It then stays quiet until the
     * inventory changes again.</p>
     */
    private void silentTick() {
        if (!silentSort.isToggled()) {
            silentActive = false;
            return;
        }
        if (mc.currentScreen != null) {
            return;
        }
        if (screenWasOpen) {
            screenWasOpen = false;
            armSilent();
        }
        if (mc.thePlayer.openContainer != mc.thePlayer.inventoryContainer) {
            return;
        }
        if (!silentActive) {
            if (inventorySignature() == lastSilentSignature) {
                return;
            }
            armSilent();
        }
        if (silentSettle > 0) {
            silentSettle--;
            return;
        }
        if (actionDelay > 0) {
            return;
        }
        if (!validGameMode()) {
            endSilent();
            return;
        }
        if (manageInventory()) {
            silentIdle = 0;
            if (++silentActions >= SILENT_ACTION_CAP) {
                endSilent();
            }
        } else if (++silentIdle >= SILENT_IDLE_TICKS) {
            endSilent();
        }
    }

    private void armSilent() {
        silentActive = true;
        silentIdle = 0;
        silentActions = 0;
        silentSettle = slot(silentDelay) + 1;
    }

    private void endSilent() {
        silentActive = false;
        silentIdle = 0;
        silentActions = 0;
        lastSilentSignature = inventorySignature();
    }

    /**
     * Cheap fingerprint of the 40 inventory slots (armour included). Damage is part of it on
     * purpose: a pickaxe running down to the durability cut-off has to re-arm the pass.
     */
    private int inventorySignature() {
        int hash = 7;
        for (int i = 0; i < 40; i++) {
            ItemStack stack = mc.thePlayer.inventory.getStackInSlot(i);
            hash = hash * 31 + i;
            if (stack == null) {
                continue;
            }
            hash = hash * 31 + Item.getIdFromItem(stack.getItem());
            hash = hash * 31 + stack.stackSize;
            hash = hash * 31 + stack.getItemDamage();
            hash = hash * 31 + (stack.hasTagCompound() ? stack.getTagCompound().hashCode() : 0);
        }
        return hash;
    }

    /**
     * Any outgoing container click restarts the randomised cooldown, including clicks the player
     * makes by hand (Myau's {@code WindowClickEvent}).
     */
    @Override
    public boolean onSendPacket(Packet<?> packet) {
        if (packet instanceof C0EPacketClickWindow) {
            restartDelay();
        }
        return true;
    }

    private void restartDelay() {
        int min = slot(minDelay);
        int max = Math.max(min, slot(maxDelay));
        actionDelay = ThreadLocalRandom.current().nextInt(min + 1, max + 2);
    }

    private boolean validGameMode() {
        GameType type = mc.playerController.getCurrentGameType();
        return type == GameType.SURVIVAL || type == GameType.ADVENTURE;
    }

    // ------------------------------------------------------------------ //
    // The Myau pass
    // ------------------------------------------------------------------ //

    /** Runs one manager pass; {@code true} when it clicked something. */
    private boolean manageInventory() {
        clicked = false;
        ArrayList<Integer> equippedArmorSlots = new ArrayList<Integer>(Arrays.asList(-1, -1, -1, -1));
        ArrayList<Integer> inventoryArmorSlots = new ArrayList<Integer>(Arrays.asList(-1, -1, -1, -1));
        for (int i = 0; i < 4; i++) {
            equippedArmorSlots.set(i, InvItemUtil.findArmorSlot(i, true));
            inventoryArmorSlots.set(i, InvItemUtil.findArmorSlot(i, false));
        }
        boolean durability = checkDurability.isToggled();

        int preferredSwordSlot = slot(swordSlot) - 1;
        int inventorySwordSlot = InvItemUtil.findSwordSlot(preferredSwordSlot, durability);
        if (inventorySwordSlot == -1) {
            inventorySwordSlot = InvItemUtil.findSwordSlot(preferredSwordSlot, false);
        }
        int preferredPickaxeSlot = slot(pickaxeSlot) - 1;
        int inventoryPickaxeSlot = InvItemUtil.findToolSlot("pickaxe", preferredPickaxeSlot, durability);
        if (inventoryPickaxeSlot == -1) {
            inventoryPickaxeSlot = InvItemUtil.findToolSlot("pickaxe", preferredPickaxeSlot, false);
        }
        int preferredShovelSlot = slot(shovelSlot) - 1;
        int inventoryShovelSlot = InvItemUtil.findToolSlot("shovel", preferredShovelSlot, durability);
        if (inventoryShovelSlot == -1) {
            inventoryShovelSlot = InvItemUtil.findToolSlot("shovel", preferredShovelSlot, false);
        }
        int preferredAxeSlot = slot(axeSlot) - 1;
        int inventoryAxeSlot = InvItemUtil.findToolSlot("axe", preferredAxeSlot, durability);
        if (inventoryAxeSlot == -1) {
            inventoryAxeSlot = InvItemUtil.findToolSlot("axe", preferredAxeSlot, false);
        }
        int preferredBlocksSlot = slot(blocksSlot) - 1;
        int inventoryBlocksSlot = InvItemUtil.findTypeSlot(preferredBlocksSlot, InvItemUtil.ItemType.Block);
        int preferredProjectileSlot = slot(projectileSlot) - 1;
        int inventoryProjectileSlot = InvItemUtil.findTypeSlot(preferredProjectileSlot,
                InvItemUtil.ItemType.Projectile);
        if (inventoryProjectileSlot == -1) {
            inventoryProjectileSlot = InvItemUtil.findTypeSlot(preferredProjectileSlot,
                    InvItemUtil.ItemType.FishRod);
        }
        int preferredGoldAppleSlot = slot(goldAppleSlot) - 1;
        int inventoryGoldAppleSlot = InvItemUtil.findTypeSlot(preferredGoldAppleSlot,
                InvItemUtil.ItemType.GoldApple);
        int preferredBowSlot = slot(bowSlot) - 1;
        int inventoryBowSlot = InvItemUtil.findBowSlot(preferredBowSlot, durability);
        if (inventoryBowSlot == -1) {
            inventoryBowSlot = InvItemUtil.findBowSlot(preferredBowSlot, false);
        }

        if (autoArmor.isToggled() && System.currentTimeMillis() - lastArmorAction
                >= slot(autoArmorInterval) * 50L) {
            for (int i = 0; i < 4; i++) {
                int equippedSlot = equippedArmorSlots.get(i);
                int inventorySlot = inventoryArmorSlots.get(i);
                if (equippedSlot == -1 && inventorySlot == -1) {
                    continue;
                }
                int playerArmorSlot = 39 - i;
                if (equippedSlot == playerArmorSlot || inventorySlot == playerArmorSlot) {
                    continue;
                }
                if (mc.thePlayer.inventory.getStackInSlot(playerArmorSlot) != null) {
                    if (mc.thePlayer.inventory.getFirstEmptyStack() != -1) {
                        click(playerArmorSlot, 0, 1);
                    } else {
                        dropStack(playerArmorSlot);
                    }
                } else {
                    int armorToEquipSlot = equippedSlot != -1 ? equippedSlot : inventorySlot;
                    click(armorToEquipSlot, 0, 1);
                    lastArmorAction = System.currentTimeMillis();
                }
                return true;
            }
        }

        LinkedHashSet<Integer> usedHotbarSlots = new LinkedHashSet<Integer>();
        if (swapInto(preferredSwordSlot, inventorySwordSlot, usedHotbarSlots)) return true;
        if (swapInto(preferredPickaxeSlot, inventoryPickaxeSlot, usedHotbarSlots)) return true;
        if (swapInto(preferredShovelSlot, inventoryShovelSlot, usedHotbarSlots)) return true;
        if (swapInto(preferredAxeSlot, inventoryAxeSlot, usedHotbarSlots)) return true;
        if (swapInto(preferredBlocksSlot, inventoryBlocksSlot, usedHotbarSlots)) return true;
        if (swapInto(preferredProjectileSlot, inventoryProjectileSlot, usedHotbarSlots)) return true;
        if (swapInto(preferredGoldAppleSlot, inventoryGoldAppleSlot, usedHotbarSlots)) return true;
        if (swapInto(preferredBowSlot, inventoryBowSlot, usedHotbarSlots)) return true;

        if (dropTrash.isToggled()) {
            dropTrash(equippedArmorSlots, inventoryArmorSlots, inventorySwordSlot, inventoryPickaxeSlot,
                    inventoryShovelSlot, inventoryAxeSlot, inventoryBlocksSlot, inventoryProjectileSlot,
                    inventoryGoldAppleSlot, inventoryBowSlot);
        }
        return clicked;
    }

    /**
     * Claims {@code preferredHotbarSlot} and, when the item is not there yet, swaps it in with the
     * mode-2 container click. Returns {@code true} when a click was made this tick.
     */
    private boolean swapInto(int preferredHotbarSlot, int inventorySlot, LinkedHashSet<Integer> used) {
        if (preferredHotbarSlot < 0 || preferredHotbarSlot > 8 || inventorySlot == -1
                || used.contains(preferredHotbarSlot)) {
            return false;
        }
        used.add(preferredHotbarSlot);
        if (inventorySlot == preferredHotbarSlot) {
            return false;
        }
        click(inventorySlot, preferredHotbarSlot, 2);
        return true;
    }

    private void dropTrash(ArrayList<Integer> equippedArmorSlots, ArrayList<Integer> inventoryArmorSlots,
                           int sword, int pickaxe, int shovel, int axe, int blocksSlot, int projectileSlot,
                           int goldApple, int bow) {
        int currentBlocks = stackSize(blocksSlot);
        int currentProjectiles = stackSize(projectileSlot);
        int maximumBlocks = slot(blockLimit);
        int maximumProjectiles = slot(projectileLimit);
        for (int i = 0; i < 36; i++) {
            if (equippedArmorSlots.contains(i) || inventoryArmorSlots.contains(i) || sword == i || pickaxe == i
                    || shovel == i || axe == i || blocksSlot == i || projectileSlot == i || goldApple == i
                    || bow == i) {
                continue;
            }
            ItemStack stack = mc.thePlayer.inventory.getStackInSlot(i);
            if (stack == null) {
                continue;
            }
            boolean block = InvItemUtil.isBlock(stack);
            boolean projectile = InvItemUtil.isProjectile(stack);
            if (block) {
                currentBlocks += stack.stackSize;
            }
            if (projectile) {
                currentProjectiles += stack.stackSize;
            }
            if (block ? currentBlocks > maximumBlocks
                    : projectile ? currentProjectiles > maximumProjectiles
                    : InvItemUtil.isNotSpecialItem(stack)) {
                dropStack(i);
                return;
            }
        }
    }

    // ------------------------------------------------------------------ //
    // Container plumbing
    // ------------------------------------------------------------------ //

    /** Player inventory index to open-container slot id, as Myau converts it. */
    private static int convertSlotIndex(int slot) {
        if (slot >= 36) {
            return 8 - (slot - 36);
        }
        return slot <= 8 ? slot + 36 : slot;
    }

    private void click(int inventorySlot, int button, int mode) {
        clicked = true;
        mc.playerController.windowClick(mc.thePlayer.inventoryContainer.windowId,
                convertSlotIndex(inventorySlot), button, mode, mc.thePlayer);
        // The packet hook normally does this; setting it here keeps the cooldown even if the send
        // path is short-circuited by another module.
        restartDelay();
        suppressLocalSwing();
    }

    private void dropStack(int inventorySlot) {
        click(inventorySlot, 1, 4);
        PlayerUtils.swing(silentSwing.isToggled(), false);
        suppressLocalSwing();
    }

    /**
     * Silent swing has to be invisible in the first person view, not only on the wire. The packet
     * sent above covers the hand animation this module would start; this also clears the opening
     * tick of a swing that something else started in the same tick as the module's click — a
     * server echo of the swing packet, or another module swinging alongside it.
     *
     * <p>The player's own animation is never touched: a held attack button or an attack in flight
     * means the movement belongs to the player, not to the manager.</p>
     */
    private void suppressLocalSwing() {
        if (!silentSwing.isToggled() || PlayerUtils.attacking || Mouse.isButtonDown(0)) {
            return;
        }
        if (mc.thePlayer != null && mc.thePlayer.isSwingInProgress && mc.thePlayer.swingProgressInt <= 1) {
            mc.thePlayer.isSwingInProgress = false;
            mc.thePlayer.swingProgressInt = 0;
        }
    }

    private int stackSize(int slot) {
        if (slot == -1) {
            return 0;
        }
        ItemStack stack = mc.thePlayer.inventory.getStackInSlot(slot);
        return stack == null ? 0 : stack.stackSize;
    }

    private static int slot(SliderSetting setting) {
        return setting == null ? 0 : (int) setting.getInput();
    }
}
