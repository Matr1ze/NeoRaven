package xyz.daikirai.via.modern;

import java.lang.ref.WeakReference;

public final class ViaCosmeticSwordUseState {
   private WeakReference<Object> player;
   private WeakReference<Object> stack;
   private WeakReference<Object> session;

   public void begin(Object player, Object stack, Object session) {
      this.clear();
      if (player != null && stack != null && session != null) {
         this.player = new WeakReference<>(player);
         this.stack = new WeakReference<>(stack);
         this.session = new WeakReference<>(session);
      }
   }

   public boolean active(Object player, Object stack, Object session) {
      return player != null
         && stack != null
         && session != null
         && this.player != null
         && this.stack != null
         && this.session != null
         && this.player.get() == player
         && this.stack.get() == stack
         && this.session.get() == session;
   }

   public boolean finish(Object player, Object stack, Object session) {
      boolean paired = this.active(player, stack, session);
      this.clear();
      return paired;
   }

   public void clear() {
      this.player = this.stack = this.session = null;
   }
}
