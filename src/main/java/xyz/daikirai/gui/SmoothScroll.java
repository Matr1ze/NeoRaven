package xyz.daikirai.gui;

public final class SmoothScroll {
   private static final double TIME_CONSTANT_NS = 4.5E7;
   private static final long IDLE_RESET_NS = 300000000L;
   private float position;
   private long lastFrame;

   public float position() {
      return this.position;
   }

   public float update(float target) {
      long now = System.nanoTime();
      long elapsed = now - this.lastFrame;
      if (this.lastFrame != 0L && elapsed < 300000000L) {
         float remaining = (float)Math.exp(-elapsed / 4.5E7);
         this.position = target + (this.position - target) * remaining;
         if (Math.abs(this.position - target) < 0.01F) {
            this.position = target;
         }
      } else {
         this.position = target;
      }

      this.lastFrame = now;
      return this.position;
   }

   public void snap(float position) {
      this.position = position;
      this.lastFrame = System.nanoTime();
   }
}
