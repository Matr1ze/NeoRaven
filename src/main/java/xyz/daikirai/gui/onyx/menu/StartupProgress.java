package xyz.daikirai.gui.onyx.menu;

public final class StartupProgress {
   private static final float[] BOUNDS = new float[]{0.0F, 0.12F, 0.32F, 0.68F, 0.84F, 0.94F, 0.985F};
   private volatile int requestedPhase;
   private int phase = -1;
   private long phaseStarted;
   private float greatest;

   public void advance(String state) {
      int next;
      if ("CONSTRUCTING".equals(state)) {
         next = 1;
      } else if ("PREINITIALIZATION".equals(state)) {
         next = 2;
      } else if ("INITIALIZATION".equals(state)) {
         next = 3;
      } else if ("POSTINITIALIZATION".equals(state)) {
         next = 4;
      } else {
         if (!"AVAILABLE".equals(state)) {
            return;
         }

         next = 5;
      }

      this.requestedPhase = Math.max(this.requestedPhase, next);
   }

   public float sample(float localProgress, long now) {
      int next = this.requestedPhase;
      if (this.phase != next) {
         this.phase = next;
         this.phaseStarted = now;
      }

      float elapsed = (float)Math.max(0L, now - this.phaseStarted) / 1.0E9F;
      float activity = Math.max(Math.max(0.0F, Math.min(1.0F, localProgress)) * 0.7F, 0.97F * (1.0F - (float)Math.exp(-elapsed / 14.0F)));
      float target = BOUNDS[this.phase] + (BOUNDS[this.phase + 1] - BOUNDS[this.phase]) * activity;
      this.greatest = Math.max(this.greatest, target);
      return this.greatest;
   }
}
