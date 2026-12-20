package xyz.daikirai.gui.onyx.render;

public final class Anim {
   private float value;
   private float target;
   private float start;
   private float duration;
   private float elapsed;
   private Ease ease = Ease.DECELERATE;

   public Anim(float initial) {
      this.value = initial;
      this.target = initial;
   }

   public Anim to(float newTarget, float durationMs, Ease easing) {
      if (newTarget == this.target) {
         return this;
      }

      this.start = this.value();
      this.target = newTarget;
      this.duration = Math.max(durationMs, 0.0F);
      this.ease = easing == null ? Ease.LINEAR : easing;
      this.elapsed = 0.0F;
      return this;
   }

   public float target() {
      return this.target;
   }

   public void set(float v) {
      this.value = v;
      this.target = v;
      this.duration = 0.0F;
      this.elapsed = 0.0F;
   }

   public void update(float deltaMs) {
      if (!this.isDone()) {
         this.elapsed = Math.min(this.elapsed + deltaMs, this.duration);
      }
   }

   public boolean isDone() {
      return this.duration <= 0.0F || this.elapsed >= this.duration;
   }

   public float value() {
      return this.duration <= 0.0F ? this.target : this.start + (this.target - this.start) * this.ease.get(this.elapsed / this.duration);
   }

   public float progress() {
      return this.duration <= 0.0F ? 1.0F : Math.min(this.elapsed / this.duration, 1.0F);
   }
}
