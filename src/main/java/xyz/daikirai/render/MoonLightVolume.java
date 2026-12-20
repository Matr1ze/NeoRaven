package xyz.daikirai.render;

import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.util.Arrays;
import net.minecraft.util.MathHelper;
import net.minecraft.util.BlockPos.MutableBlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import org.lwjgl.BufferUtils;

final class MoonLightVolume {
   static final int SIDE = 20;
   static final int SLICE = 400;
   static final int SIZE = 8000;
   private static final int MID = 10;
   private static final int CENTER = 4210;
   private static final int[] STEPS = new int[]{-1, 1, -20, 20, -400, 400};
   private final MutableBlockPos pos = new MutableBlockPos();
   private final byte[] distance = new byte[8000];
   private final int[] queue = new int[8000];
   final ByteBuffer pixels = BufferUtils.createByteBuffer(8000);
   private int x;
   private int y;
   private int z;
   private int range;
   private int sky;
   private long tick;
   boolean dirty;
   boolean lit;

   void update(World world, double px, double py, double pz, float radius, int skyDarkening) {
      int bx = MathHelper.func_76128_c(px);
      int by = MathHelper.func_76128_c(py);
      int bz = MathHelper.func_76128_c(pz);
      int reach = (int)Math.ceil(radius);
      long now = world.func_82737_E();
      if (bx != this.x || by != this.y || bz != this.z || reach != this.range || this.sky != skyDarkening || now < this.tick || now - this.tick >= 5L) {
         this.x = bx;
         this.y = by;
         this.z = bz;
         this.range = reach;
         this.sky = skyDarkening;
         this.tick = now;
         this.dirty = true;
         this.lit = false;
         Arrays.fill(this.distance, (byte)-1);
         ((Buffer)this.pixels).clear();

         for (int i = 0; i < 8000; i += 8) {
            this.pixels.putLong(0L);
         }

         ((Buffer)this.pixels).flip();
         this.queue[0] = 4210;
         this.distance[4210] = 0;
         int end = 1;

         for (int i = 0; i < end; i++) {
            int n = this.queue[i];
            int dx = n % 20 - 10;
            int dy = n / 400 - 10;
            int dz = n / 20 % 20 - 10;
            if (Math.abs(dx) <= this.range && Math.abs(dy) <= this.range && Math.abs(dz) <= this.range) {
               this.pos.func_181079_c(this.x + dx, this.y + dy, this.z + dz);
               if (world.func_175667_e(this.pos) && !world.func_180495_p(this.pos).func_177230_c().func_149662_c()) {
                  int ambient = Math.max(world.func_175642_b(EnumSkyBlock.BLOCK, this.pos), world.func_175642_b(EnumSkyBlock.SKY, this.pos) - this.sky);
                  float darkness = MathHelper.func_76131_a((14 - ambient) * 0.1F, 0.0F, 1.0F);
                  int extra = this.distance[n] - Math.abs(dx) - Math.abs(dy) - Math.abs(dz);
                  int value = Math.round(255.0F * darkness * darkness / (1.0F + extra * extra));
                  this.pixels.put(n, (byte)value);
                  this.lit |= value > 0;
                  if (this.distance[n] < this.range * 2) {
                     for (int step : STEPS) {
                        int neighbor = n + step;
                        if (this.distance[neighbor] == -1) {
                           this.distance[neighbor] = (byte)(this.distance[n] + 1);
                           this.queue[end++] = neighbor;
                        }
                     }
                  }
               }
            }
         }
      }
   }
}
