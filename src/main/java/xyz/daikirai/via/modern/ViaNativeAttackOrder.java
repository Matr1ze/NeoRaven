package xyz.daikirai.via.modern;

import com.viaversion.viarewind.protocol.v1_9to1_8.storage.PlayerPositionTracker;
import com.viaversion.viaversion.api.connection.UserConnection;

public final class ViaNativeAttackOrder {
   private ViaNativeAttackOrder() {
   }

   public static void finishAttack(UserConnection connection) {
      if (ViaNativePlayerState.usesModernInteractionPackets(connection)) {
         PlayerPositionTracker position = connection.get(PlayerPositionTracker.class);
         if (position != null) {
            position.sendAnimations();
         }
      }
   }
}
