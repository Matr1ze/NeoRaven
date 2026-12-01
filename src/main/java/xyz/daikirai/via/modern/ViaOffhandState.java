package xyz.daikirai.via.modern;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

/** Main-thread hand state; native inventory clicks predict changes and server updates reconcile them. */
public final class ViaOffhandState {
    private static final Map<EntityPlayer, Entry> PLAYERS = new WeakHashMap<EntityPlayer, Entry>();
    private ViaOffhandState() { }

    public static ItemStack get(EntityPlayer player) {
        Entry entry = PLAYERS.get(player);
        return entry == null ? null : entry.item;
    }

    /** Tracks the selected hand, so a server stack replacement can be rebound safely. */
    public static boolean using(EntityPlayer player) {
        Entry entry = PLAYERS.get(player);
        return entry != null && entry.using && entry.item != null;
    }

    public static ItemStack useStack(EntityPlayer player) { return using(player) ? get(player) : null; }

    /** Remaining duration, matching EntityPlayer.getItemInUseCount. */
    public static int useTicks(EntityPlayer player) {
        Entry entry = PLAYERS.get(player);
        if (entry == null || !entry.using) return 0;
        return player.isUsingItem() ? player.getItemInUseCount() : entry.remaining;
    }

    public static float swingProgress(EntityPlayer player, float partialTicks) {
        Entry entry = PLAYERS.get(player);
        if (entry == null) return 0F;
        float difference = entry.swing - entry.previousSwing;
        if (difference < 0F) difference += 1F;
        return entry.previousSwing + difference * partialTicks;
    }

    public static void swing(EntityPlayer player) {
        Entry entry = entry(player);
        if (entry.swingTicks < 0 || entry.swingTicks >= 3) entry.swingTicks = 0;
    }

    public static void begin(EntityPlayer player, int duration) {
        Entry entry = entry(player);
        if (entry.item == null) return;
        entry.using = true;
        entry.remaining = duration;
        player.setItemInUse(entry.item, duration);
    }

    /** Server completion/release never consumes a legacy substitute locally. */
    public static void stop(EntityPlayer player) {
        Entry entry = PLAYERS.get(player);
        if (entry == null || !entry.using) return;
        entry.using = false;
        entry.remaining = 0;
        player.clearItemInUse();
    }

    /** Native release callback already owns clearing itemInUse. */
    public static void released(EntityPlayer player) {
        Entry entry=PLAYERS.get(player);
        if(entry!=null){entry.using=false;entry.remaining=0;}
    }
    static void shieldCooldown(EntityPlayer player,int ticks) { entry(player).shieldCooldown=Math.max(0,ticks); }
    public static boolean shieldCoolingDown(EntityPlayer player) { Entry entry=PLAYERS.get(player); return entry!=null && entry.shieldCooldown>0; }

    static void set(EntityPlayer player, ItemStack item) {
        Entry entry = entry(player);
        ItemStack previous = entry.item;
        entry.item = item != null && item.stackSize > 0 ? item : null;
        if (entry.using && (!ViaModernItemUsePhysics.sameSourceItem(previous, entry.item)
                || ViaModernItemUsePhysics.awaitsServerCompletion(previous) && entry.item.stackSize < previous.stackSize)) stop(player);
    }

    static void setRemote(EntityPlayer player, ItemStack item) {
        Entry entry = entry(player);
        if (entry.using && entry.item == null && item != null) entry.remaining = ViaModernItemUsePhysics.continuousUseDuration(item);
        entry.item = item != null && item.stackSize > 0 ? item : null;
    }

    static void remoteUse(EntityPlayer player, boolean using) {
        Entry entry = entry(player);
        if (entry.using == using) return;
        entry.using = using;
        entry.remaining = entry.using ? entry.item == null ? 72000 : ViaModernItemUsePhysics.continuousUseDuration(entry.item) : 0;
    }

    static void tick(EntityPlayer localPlayer) {
        for (Map.Entry<EntityPlayer, Entry> value : PLAYERS.entrySet()) {
            Entry entry = value.getValue();
            entry.previousSwing = entry.swing;
            if (entry.swingTicks >= 0 && ++entry.swingTicks >= 6) entry.swingTicks = -1;
            entry.swing = entry.swingTicks < 0 ? 0F : entry.swingTicks / 6F;
            if (entry.using && entry.remaining > 0) --entry.remaining;
            if (entry.shieldCooldown>0) --entry.shieldCooldown;
            if (value.getKey() == localPlayer && entry.using && !localPlayer.isUsingItem()) {
                entry.using = false;
                entry.remaining = 0;
            }
        }
    }

    static void remove(EntityPlayer player) { if (player != null) { stop(player); PLAYERS.remove(player); } }
    static void clear() { PLAYERS.clear(); }
    private static Entry entry(EntityPlayer player) {
        Entry entry = PLAYERS.get(player);
        if (entry == null) { entry = new Entry(); PLAYERS.put(player, entry); }
        return entry;
    }
    private static final class Entry {
        ItemStack item;
        boolean using;
        int remaining;
        int shieldCooldown;
        int swingTicks = -1;
        float swing, previousSwing;
    }
}
