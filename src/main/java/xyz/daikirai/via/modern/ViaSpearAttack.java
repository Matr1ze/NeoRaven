package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v26_3to26_2.Protocol26_3To26_2;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.item.ItemStack;
import xyz.daikirai.mixin.via.client.PlayerControllerMPOffhandAccessor;

public final class ViaSpearAttack {
   private static final int[] ATTACK_TICKS = new int[]{13, 15, 18, 19, 19, 21, 23};
   private static WeakReference<Object> session = new WeakReference<>(null);
   private static WeakReference<EntityPlayerSP> owner = new WeakReference<>(null);
   private static int lastAttackTick;
   private static boolean attacked;

   private ViaSpearAttack() {
   }

   public static boolean holding(EntityPlayerSP player) {
      return player != null && ViaModernItemUsePhysics.isSpear(player.func_70694_bm()) && ViaHooks.nativeModernInteractionPackets(player);
   }

   public static boolean click(EntityPlayerSP player) {
      if (!holding(player)) {
         return false;
      }

      Object identity = ViaHooks.nativeInteractionSessionIdentity(player);
      if (identity == null) {
         return true;
      }

      if (identity != session.get() || player != owner.get()) {
         session = new WeakReference<>(identity);
         owner = new WeakReference<>(player);
         attacked = false;
      }

      if (!player.func_175149_v() && !player.func_71039_bw()) {
         ItemStack stack = player.func_70694_bm();
         int elapsed = player.field_70173_aa - lastAttackTick;
         if (attacked && elapsed >= 0 && elapsed < attackTicks(stack)) {
            return true;
         }

         Minecraft minecraft = Minecraft.func_71410_x();
         if (minecraft.field_71442_b == null) {
            return true;
         }

         ((PlayerControllerMPOffhandAccessor)minecraft.field_71442_b).boop$syncOffhandMainSlot();
         ViaHooks.onNativeSpearAttack(player);
         lastAttackTick = player.field_70173_aa;
         attacked = true;
         Object previous = ViaNativeInteractionSwing.enter(player);

         try {
            player.func_71038_i();
         } finally {
            ViaNativeInteractionSwing.restore(previous);
         }

         ViaModernSoundProtocol.localSpearAttack(player, stack);
         return true;
      } else {
         return true;
      }
   }

   static int attackTicks(ItemStack stack) {
      return ATTACK_TICKS[stack.func_77978_p().func_74762_e("VB|Protocol1_21_11To1_21_9|id") - 1296];
   }

   public static void send(UserConnection user) {
      if (ViaNativePlayerState.usesModernInteractionPackets(user)) {
         PacketWrapper packet = PacketWrapper.create(ServerboundPackets26_3.PLAYER_ACTION, user);
         packet.write(Types.VAR_INT, 8);
         packet.write(Types.BLOCK_POSITION1_14, new BlockPosition(0, 0, 0));
         packet.write(Types.UNSIGNED_BYTE, (short)0);
         packet.write(Types.VAR_INT, 0);
         packet.sendToServer(Protocol26_3To26_2.class);
      }
   }
}
