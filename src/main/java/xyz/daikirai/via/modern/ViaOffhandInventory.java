package xyz.daikirai.via.modern;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerPlayer;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

/** Native slot 45, backed by the same hand state used by equipment packets and rendering. */
public final class ViaOffhandInventory extends InventoryBasic {
    public static final int SLOT = 45;
    // Place the slot beside the lower player preview, one slot left of its old location.
    public static final int X = 80, Y = 62;
    private final EntityPlayer player;

    private ViaOffhandInventory(EntityPlayer player) {
        super("container.inventory", false, 1);
        this.player = player;
    }

    /** Legacy number-key swaps distinguish player-owned slots from chest slots by identity. */
    public static IInventory ownerInventory(Slot slot) {
        return slot.inventory instanceof ViaOffhandInventory
                ? ((ViaOffhandInventory) slot.inventory).player.inventory : slot.inventory;
    }

    public static void attach(EntityPlayer player) {
        if (player == null || !(player.inventoryContainer instanceof ContainerPlayer)) return;
        Container container = player.inventoryContainer;
        if (container.inventorySlots.size() != SLOT || container.inventoryItemStacks.size() != SLOT) return;
        Slot slot = new Slot(new ViaOffhandInventory(player), 0, X, Y);
        // Equivalent to Container.addSlotToContainer; keep its two parallel lists in sync.
        slot.slotNumber = container.inventorySlots.size();
        container.inventorySlots.add(slot);
        container.inventoryItemStacks.add(null);
    }

    public static boolean attached(EntityPlayer player) {
        return player != null && player.inventoryContainer != null
                && player.inventoryContainer.inventorySlots.size() > SLOT
                && player.inventoryContainer.getSlot(SLOT).inventory instanceof ViaOffhandInventory;
    }

    public static void detach(EntityPlayer player) {
        if (!attached(player)) return;
        Container container = player.inventoryContainer;
        // Never renumber another mod's slots.
        if (container.inventorySlots.size() == SLOT + 1 && container.inventoryItemStacks.size() == SLOT + 1) {
            container.inventorySlots.remove(SLOT);
            container.inventoryItemStacks.remove(SLOT);
        }
    }

    @Override public ItemStack getStackInSlot(int index) { return index == 0 ? ViaOffhandState.get(player) : null; }
    @Override public void setInventorySlotContents(int index, ItemStack stack) {
        if (index == 0) ViaOffhandState.set(player, stack);
        markDirty();
    }
    @Override public ItemStack decrStackSize(int index, int amount) {
        ItemStack stack = getStackInSlot(index);
        if (stack == null || amount <= 0) return null;
        if (stack.stackSize <= amount) { setInventorySlotContents(index, null); return stack; }
        ItemStack taken = stack.splitStack(amount);
        setInventorySlotContents(index, stack);
        return taken;
    }
    @Override public ItemStack removeStackFromSlot(int index) {
        ItemStack stack = getStackInSlot(index);
        setInventorySlotContents(index, null);
        return stack;
    }
    @Override public boolean isUseableByPlayer(EntityPlayer user) { return user == player; }
    @Override public void clear() { setInventorySlotContents(0, null); }
}
