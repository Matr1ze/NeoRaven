package xyz.daikirai.gui.onyx.render;

public final class Spring {
   private static final float STEP_SECONDS = 0.008F;
   private static final float MAX_SECONDS = 0.05F;
   private float value;
   private float velocity;
   private float target;
   private static final float STIFFNESS = 260.0F;
   private static final float DAMPING = 18.0F;

   public Spring(float initial) {
      this.value = initial;
      this.target = initial;
   }

   public float value() {
      return this.value;
   }

   public float target() {
      return this.target;
   }

   public Spring target(float value) {
      this.target = value;
      return this;
   }

   public Spring impulse(float velocity) {
      this.velocity += velocity;
      return this;
   }

   public void set(float value) {
      this.value = value;
      this.target = value;
      this.velocity = 0.0F;
   }

   public void update(float deltaMs) {
      float seconds = Math.min(Math.max(deltaMs, 0.0F) / 1000.0F, 0.05F);
      if (!(seconds <= 0.0F)) {
         int steps = Math.max(1, (int)Math.ceil(seconds / 0.008F));
         float step = seconds / steps;

         for (int i = 0; i < steps; i++) {
            float acceleration = -260.0F * (this.value - this.target) - 18.0F * this.velocity;
            this.velocity += acceleration * step;
            this.value = this.value + this.velocity * step;
         }
      }
   }

   public boolean settled() {
      return Math.abs(this.value - this.target) < 5.0E-4F && Math.abs(this.velocity) < 0.01F;
   }
}
