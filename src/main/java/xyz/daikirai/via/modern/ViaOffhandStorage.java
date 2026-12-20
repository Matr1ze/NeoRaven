package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.connection.StorableObject;
import java.util.concurrent.ConcurrentLinkedQueue;

public final class ViaOffhandStorage implements StorableObject {
   static final int LOCAL_ITEM = 0;
   static final int REMOTE_ITEM = 1;
   static final int USE_FLAGS = 2;
   static final int SWING = 3;
   static final int FINISH = 4;
   static final int RESET = 5;
   static final int REMOVE = 6;
   static final int COOLDOWN = 7;
   static final int ELYTRA_FLAGS = 8;
   private static final int LIMIT = 4096;
   private final ConcurrentLinkedQueue<ViaOffhandStorage.Update> updates = new ConcurrentLinkedQueue<>();
   private int size;

   synchronized void offer(int kind, int entityId, byte[] item, int value) {
      while (this.size >= 4096) {
         if (this.updates.poll() == null) {
            this.size = 0;
            break;
         }

         this.size--;
      }

      this.updates.offer(new ViaOffhandStorage.Update(kind, entityId, item, value));
      this.size++;
   }

   synchronized ViaOffhandStorage.Update poll() {
      ViaOffhandStorage.Update update = this.updates.poll();
      if (update != null) {
         this.size--;
      }

      return update;
   }

   static final class Update {
      final int kind;
      final int entityId;
      final int value;
      final byte[] item;

      Update(int kind, int entityId, byte[] item, int value) {
         this.kind = kind;
         this.entityId = entityId;
         this.item = item;
         this.value = value;
      }
   }
}
