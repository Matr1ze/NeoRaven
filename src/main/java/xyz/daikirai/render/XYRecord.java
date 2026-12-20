package xyz.daikirai.render;

public final class XYRecord {
   private final float x;
   private final float y;
   private final float alpha;

   public XYRecord(float x, float y, float alpha) {
      this.x = x;
      this.y = y;
      this.alpha = alpha;
   }

   public float x() {
      return this.x;
   }

   public float y() {
      return this.y;
   }

   public float alphaMul() {
      return this.alpha;
   }
}
