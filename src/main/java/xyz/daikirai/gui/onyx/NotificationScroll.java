package xyz.daikirai.gui.onyx;

final class NotificationScroll {
   private float position;
   private float target;
   private float velocity;

   float position() {
      return this.position;
   }

   float target() {
      return this.target;
   }

   void wheel(float steps, float maximum) {
      this.target = clamp(this.target - steps * 48.0F, maximum);
   }

   void clampTo(float maximum) {
      this.target = clamp(this.target, maximum);
      this.position = clamp(this.position, maximum);
      if (this.position == 0.0F && this.velocity < 0.0F || this.position == maximum && this.velocity > 0.0F) {
         this.velocity = 0.0F;
      }
   }

   void reset() {
      this.position = this.target = this.velocity = 0.0F;
   }

   void update(float milliseconds) {
      float dt = Math.max(0.0F, milliseconds) / 1000.0F;
      float displacement = this.position - this.target;
      float impulse = this.velocity + 18.0F * displacement;
      float decay = (float)Math.exp(-18.0F * dt);
      this.position = this.target + (displacement + impulse * dt) * decay;
      this.velocity = (this.velocity - 18.0F * impulse * dt) * decay;
      if (Math.abs(this.position - this.target) < 0.02F && Math.abs(this.velocity) < 0.1F) {
         this.position = this.target;
         this.velocity = 0.0F;
      }
   }

   private static float clamp(float value, float maximum) {
      return Math.max(0.0F, Math.min(value, maximum));
   }
}
