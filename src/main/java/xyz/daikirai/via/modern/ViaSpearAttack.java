package xyz.daikirai.via.modern;

import xyz.daikirai.mixin.via.client.PlayerControllerMPOffhandAccessor;
import com.viaversion.viabackwards.protocol.v26_3to26_2.Protocol26_3To26_2;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.item.ItemStack;
import java.lang.ref.WeakReference;

/** A modern spear stabs before hit-result dispatch; its legacy sword carrier must never mine. */
public final class ViaSpearAttack {
    // Copper's float attack-speed rounds its full-charge delay just above 17 ticks.
    private static final int[] ATTACK_TICKS = {13, 15, 18, 19, 19, 21, 23};
    private static WeakReference<Object> session = new WeakReference<Object>(null);
    private static WeakReference<EntityPlayerSP> owner = new WeakReference<EntityPlayerSP>(null);
    private static int lastAttackTick;
    private static boolean attacked;

    private ViaSpearAttack() { }

    public static boolean holding(EntityPlayerSP player) {
        return player != null && ViaModernItemUsePhysics.isSpear(player.getHeldItem())
                && ViaHooks.nativeModernInteractionPackets(player);
    }

    /** Return true even for a rejected stab so no legacy hit, mining or miss branch can follow. */
    public static boolean click(EntityPlayerSP player) {
        if (!holding(player)) return false;
        Object identity = ViaHooks.nativeInteractionSessionIdentity(player);
        if (identity == null) return true;
        if (identity != session.get() || player != owner.get()) {
            session = new WeakReference<Object>(identity);
            owner = new WeakReference<EntityPlayerSP>(player);
            attacked = false;
        }
        if (player.isSpectator() || player.isUsingItem()) return true;
        ItemStack stack = player.getHeldItem();
        int elapsed = player.ticksExisted - lastAttackTick;
        if (attacked && elapsed >= 0 && elapsed < attackTicks(stack)) return true;
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.playerController == null) return true;
        ((PlayerControllerMPOffhandAccessor) minecraft.playerController).boop$syncOffhandMainSlot();
        ViaHooks.onNativeSpearAttack(player);
        lastAttackTick = player.ticksExisted;
        attacked = true;
        Object previous = ViaNativeInteractionSwing.enter(player);
        try {
            player.swingItem();
        } finally {
            ViaNativeInteractionSwing.restore(previous);
        }
        ViaModernSoundProtocol.localSpearAttack(player, stack);
        return true;
    }

    static int attackTicks(ItemStack stack) {
        return ATTACK_TICKS[stack.getTagCompound().getInteger("VB|Protocol1_21_11To1_21_9|id") - 1296];
    }

    /** Official piercingAttack uses STAB(8), origin, DOWN and sequence 0, without PUNCH. */
    public static void send(UserConnection user) {
        if (!ViaNativePlayerState.usesModernInteractionPackets(user)) return;
        PacketWrapper packet = PacketWrapper.create(ServerboundPackets26_3.PLAYER_ACTION, user);
        packet.write(Types.VAR_INT, 8);
        packet.write(Types.BLOCK_POSITION1_14, new BlockPosition(0, 0, 0));
        packet.write(Types.UNSIGNED_BYTE, (short) 0);
        packet.write(Types.VAR_INT, 0);
        packet.sendToServer(Protocol26_3To26_2.class);
    }
}
