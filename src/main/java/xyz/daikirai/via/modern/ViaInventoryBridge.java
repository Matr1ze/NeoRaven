package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerBrewingStand;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.Packet;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.C0EPacketClickWindow;

/** Captures the actual native click prediction before its C0E enters the ordinary Via pipeline. */
public final class ViaInventoryBridge {
    private ViaInventoryBridge() { }

    public static boolean active() {
        ViaSession session = ViaClient.currentSession();
        return ViaInventoryProtocol.installed() && session != null && session.user.isActive()
                && session.target.newerThanOrEqualTo(ProtocolVersion.v1_17);
    }

    /** Explicit modern stack components and the wind charge's otherwise misleading snowball carrier. */
    public static int stackLimit(ItemStack stack, int nativeLimit) {
        NBTTagCompound tag = stack == null ? null : stack.getTagCompound();
        if (tag != null && tag.hasKey("VV|DataComponents", 10)) {
            NBTTagCompound components = tag.getCompoundTag("VV|DataComponents");
            if (components.hasKey("max_stack_size", 3))
                return Math.max(1, Math.min(99, components.getInteger("max_stack_size")));
        }
        String source = ViaPearlCooldown.identity(stack);
        if (ViaPearlCooldown.WIND_CHARGE.equals(source)) return 64;
        if ("minecraft:shield".equals(source) || "minecraft:goat_horn".equals(source)) return 1;
        return nativeLimit;
    }

    public static ItemStack[] before(Container container) {
        ItemStack[] before = new ItemStack[container.inventorySlots.size()];
        for (int i = 0; i < before.length; i++) {
            ItemStack item = container.getSlot(i).getStack();
            before[i] = item == null ? null : item.copy();
        }
        return before;
    }

    /** Modern SWAP exchanges an occupied chest slot directly with the hotbar. */
    public static ItemStack click(Container container, int index, int button, int mode, EntityPlayer player) {
        if (mode != 2 || index < 0 || index >= container.inventorySlots.size()
                || !((button >= 0 && button < 9) || button == 40))
            return container.slotClick(index, button, mode, player);
        Slot slot = container.getSlot(index);
        if (button == 40 ? slot.inventory instanceof ViaOffhandInventory : slot.isHere(player.inventory, button)) return null;
        ItemStack hotbar = button == 40 ? ViaOffhandState.get(player) : player.inventory.getStackInSlot(button);
        ItemStack clicked = slot.getStack();
        if (hotbar == null) {
            if (clicked != null && slot.canTakeStack(player)) {
                // Native output slots count crafted/taken items in decrStackSize.
                ItemStack taken = slot.decrStackSize(clicked.stackSize);
                setSwapItem(player, button, taken);
                slot.putStack(null);
                slot.onPickupFromSlot(player, taken);
            }
        } else if (slot.isItemValid(hotbar) && (clicked == null || slot.canTakeStack(player))) {
            int limit = Math.min(hotbar.getMaxStackSize(), slot.getItemStackLimit(hotbar));
            if (limit <= 0) return null;
            if (hotbar.stackSize > limit) {
                slot.putStack(hotbar.splitStack(limit));
                if (clicked != null) {
                    slot.onPickupFromSlot(player, clicked);
                    if (!player.inventory.addItemStackToInventory(clicked))
                        player.dropPlayerItemWithRandomChoice(clicked, true);
                }
            } else {
                setSwapItem(player, button, clicked);
                slot.putStack(hotbar);
                if (clicked != null) slot.onPickupFromSlot(player, clicked);
            }
        }
        return null;
    }

    private static void setSwapItem(EntityPlayer player, int button, ItemStack stack) {
        if (button == 40) ViaOffhandState.set(player, stack);
        else player.inventory.setInventorySlotContents(button, stack);
        player.inventory.markDirty();
    }

    public static Prediction after(Container container, EntityPlayer player, ItemStack[] before) {
        Map<Short, Item> changed = new LinkedHashMap<Short, Item>();
        for (int i = 0; i < before.length; i++) {
            ItemStack now = container.getSlot(i).getStack();
            if (!ItemStack.areItemStacksEqual(before[i], now)) {
                // 1.9 inserted the fuel slot into the brewing stand; ViaRewind adjusts
                // the click itself, and predictions must use the same modern indices.
                int slot = container instanceof ContainerBrewingStand && i >= 4 ? i + 1 : i;
                changed.put((short) slot, encode(now));
            }
        }
        return new Prediction(changed, encode(player.inventory.getItemStack()));
    }

    public static void attach(Packet<?> packet, Prediction prediction) {
        if (prediction == null || !(packet instanceof C0EPacketClickWindow) || !active()) return;
        record(ViaClient.currentSession().user, (C0EPacketClickWindow) packet, prediction);
    }

    static void record(UserConnection user, C0EPacketClickWindow packet, Prediction prediction) {
        ViaInventoryProtocol.storage(user).record(packet.getWindowId(), packet.getActionNumber(),
                packet.getUsedButton(), packet.getMode(), prediction);
    }

    private static Item encode(ItemStack stack) {
        ByteBuf bytes = Unpooled.buffer();
        try {
            new PacketBuffer(bytes).writeItemStackToBuffer(stack == null ? null : stack.copy());
            return Types.ITEM1_8.read(bytes);
        } catch (Exception failure) {
            throw new IllegalStateException("Could not preserve a native inventory prediction", failure);
        } finally { bytes.release(); }
    }

    public static final class Prediction {
        final Map<Short, Item> changed;
        final Item carried;
        Prediction(Map<Short, Item> changed, Item carried) {
            this.changed = changed;
            this.carried = carried;
        }
    }
}
