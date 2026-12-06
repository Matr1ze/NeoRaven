package xyz.daikirai.client;

import java.lang.ref.WeakReference;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.DataWatcher;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.network.play.server.S1CPacketEntityMetadata;

/** Records the last 20 local-player ticks using only the server's item-use metadata. */
public final class BlockRateTracker {
    private static final int WINDOW_TICKS = 20;
    private static final int WINDOW_MASK = (1 << WINDOW_TICKS) - 1;
    private static final int USING_ITEM_FLAG = 1 << 4;
    private static WeakReference<EntityPlayerSP> player = new WeakReference<>(null);
    private static boolean usingItem;
    private static int samples;
    private static int sampleCount;

    private BlockRateTracker() {
    }

    public static void sample(EntityPlayerSP current) {
        track(current);
        int blocking = usingItem && holdsSword(current) ? 1 : 0;
        samples = ((samples << 1) | blocking) & WINDOW_MASK;
        sampleCount = Math.min(sampleCount + 1, WINDOW_TICKS);
    }

    public static float fraction(EntityPlayerSP current) {
        track(current);
        return sampleCount == 0 ? 0.0F : Integer.bitCount(samples) / (float) sampleCount;
    }

    public static boolean holdsSword(EntityPlayerSP current) {
        ItemStack held = current.getHeldItem();
        return held != null && held.getItem() instanceof ItemSword;
    }

    public static void metadataReceived(S1CPacketEntityMetadata packet) {
        EntityPlayerSP current = Minecraft.getMinecraft().thePlayer;
        if (current == null || current.getEntityId() != packet.getEntityId()) return;

        List<DataWatcher.WatchableObject> updates = packet.func_149376_c();
        if (updates == null) return;
        for (DataWatcher.WatchableObject entry : updates) {
            if (entry.getDataValueId() == 0 && entry.getObjectType() == 0) {
                track(current);
                ItemStack held = current.getHeldItem();
                Item item = held == null ? null : held.getItem();
                usingItem = (((Byte) entry.getObject()) & USING_ITEM_FLAG) != 0
                        && (item instanceof ItemSword || item instanceof ItemBow
                        || item instanceof ItemFood || item instanceof ItemPotion);
                return;
            }
        }
    }

    public static void equipmentReceived(int entityId) {
        EntityPlayerSP current = Minecraft.getMinecraft().thePlayer;
        if (current == null || current.getEntityId() != entityId) return;

        track(current);
        usingItem = false;
    }

    private static void track(EntityPlayerSP current) {
        if (current == player.get()) return;

        player = new WeakReference<>(current);
        usingItem = false;
        samples = 0;
        sampleCount = 0;
    }
}
