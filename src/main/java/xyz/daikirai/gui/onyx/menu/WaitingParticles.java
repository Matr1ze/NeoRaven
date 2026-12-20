package xyz.daikirai.gui.onyx.menu;

final class WaitingParticles {
   static final int COUNT = 112;
   private static final float STEP = 0.008333334F;
   final float[] x = new float[112];
   final float[] y = new float[112];
   final float[] vx = new float[112];
   final float[] vy = new float[112];
   final float[] radius = new float[112];
   final float[] brightness = new float[112];
   private final float[] speed = new float[112];
   private final float[] phase = new float[112];
   private float accumulator;
   private float age;
   private float lastWidth;
   private float lastHeight;
   private boolean active;

   boolean active() {
      return this.active;
   }

   float age() {
      return this.age;
   }

   void reset() {
      this.active = false;
      this.accumulator = this.age = 0.0F;
   }

   void emit(float cx, float cy, float width, float height) {
      this.reset();
      this.active = true;
      this.lastWidth = width;
      this.lastHeight = height;

      for (int i = 0; i < 112; i++) {
         double angle = (Math.PI * 2) * (i + random(i, 1) * 0.8F) / 112.0;
         float dx = (float)Math.cos(angle);
         float dy = (float)Math.sin(angle);
         float offset = 3.0F + 9.0F * random(i, 2);
         float launch = 265.0F + 180.0F * random(i, 3);
         this.x[i] = cx + dx * offset;
         this.y[i] = cy + dy * offset;
         this.vx[i] = dx * launch;
         this.vy[i] = dy * launch;
         this.radius[i] = 0.8F + 1.3F * random(i, 4);
         this.brightness[i] = 0.3F + 0.42F * random(i, 5);
         this.speed[i] = 62.0F + 100.0F * random(i, 6);
         this.phase[i] = (float)((Math.PI * 2) * random(i, 7));
      }
   }

   void update(float elapsed, float targetX, float targetY, float width, float height) {
      if (this.active && !(width <= 0.0F) && !(height <= 0.0F)) {
         if (width != this.lastWidth || height != this.lastHeight) {
            float sx = width / this.lastWidth;
            float sy = height / this.lastHeight;

            for (int i = 0; i < 112; i++) {
               this.x[i] = this.x[i] * sx;
               this.y[i] = this.y[i] * sy;
               this.vx[i] = this.vx[i] * sx;
               this.vy[i] = this.vy[i] * sy;
            }

            this.lastWidth = width;
            this.lastHeight = height;
         }

         targetX = Math.max(0.0F, Math.min(width, targetX));
         targetY = Math.max(0.0F, Math.min(height, targetY));
         this.accumulator = this.accumulator + Math.max(0.0F, Math.min(0.1F, elapsed));

         while (this.accumulator + 1.0E-6F >= 0.008333334F) {
            this.accumulator = Math.max(0.0F, this.accumulator - 0.008333334F);
            this.age += 0.008333334F;

            for (int i = 0; i < 112; i++) {
               float dx = targetX - this.x[i];
               float dy = targetY - this.y[i];
               float distance = (float)Math.sqrt(dx * dx + dy * dy);
               float nx;
               float ny;
               if (distance < 0.001F) {
                  nx = (float)Math.cos(this.phase[i]);
                  ny = (float)Math.sin(this.phase[i]);
               } else {
                  nx = dx / distance;
                  ny = dy / distance;
               }

               float tx = -ny;
               float ty = nx;
               float radialSpeed = this.vx[i] * nx + this.vy[i] * ny;
               float tangentSpeed = this.vx[i] * tx + this.vy[i] * ty;
               float attraction = Math.min(1250.0F, 95.0F + distance * 0.85F);
               float radial = attraction - radialSpeed * 0.75F;
               float wanted = this.speed[i]
                  * (1.0F + 0.29F * (float)Math.sin(this.age * 0.83F + this.phase[i]) + 0.16F * (float)Math.sin(this.age * 1.37F + this.phase[i] * 2.0F));
               float turn = (wanted - tangentSpeed) * 1.65F;
               this.vx[i] = this.vx[i] + (nx * radial + tx * turn) * 0.008333334F;
               this.vy[i] = this.vy[i] + (ny * radial + ty * turn) * 0.008333334F;
               this.vx[i] = this.vx[i] + (Math.max(0.0F, 12.0F - this.x[i]) - Math.max(0.0F, this.x[i] - width + 12.0F)) * 12.0F * 0.008333334F;
               this.vy[i] = this.vy[i] + (Math.max(0.0F, 12.0F - this.y[i]) - Math.max(0.0F, this.y[i] - height + 12.0F)) * 12.0F * 0.008333334F;
               this.x[i] = this.x[i] + this.vx[i] * 0.008333334F;
               this.y[i] = this.y[i] + this.vy[i] * 0.008333334F;
            }
         }
      }
   }

   private static float random(int index, int salt) {
      int value = (index + 1) * 73244475 ^ salt * 668265261;
      value ^= value >>> 16;
      value *= 73244475;
      value ^= value >>> 16;
      return (value & 16777215) / 1.6777216E7F;
   }
}
