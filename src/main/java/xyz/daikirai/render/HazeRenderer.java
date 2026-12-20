package xyz.daikirai.render;

import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import net.minecraft.world.EnumSkyBlock;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.module.render.HazeFilterModule;

public final class HazeRenderer {
   private final Minecraft mc = Minecraft.func_71410_x();
   private Shader down;
   private Shader up;
   private Shader composite;
   private int scene = -1;
   private int half = -1;
   private int quarter = -1;
   private int depth = -1;
   private int halfFbo = -1;
   private int quarterFbo = -1;
   private int width;
   private int height;
   private boolean failed;
   private long previous;
   private final FloatBuffer matrixBuffer = BufferUtils.createFloatBuffer(16);
   private static final long SCAN_INTERVAL = 120L;
   private static final int SCAN_RADIUS = 10;
   private static final int SCAN_UP = 7;
   private static final int SCAN_DOWN = 4;
   private static final int SCAN_NODES = 4500;
   private static final int ENCODE_SPACE = 16384;
   private static final int[][] NEIGHBOR = new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
   private boolean[] visited = new boolean[0];
   private int[] queue = new int[0];
   private long lastScan;
   private float scan = 1.0F;
   private float env = 1.0F;
   private float adapted = 1.0F;
   private float flash;

   public void reset() {
      this.failed = false;
      this.previous = 0L;
      this.lastScan = 0L;
      this.scan = this.env = this.adapted = 1.0F;
      this.flash = 0.0F;
   }

   public void dispose() {
      if (this.halfFbo != -1) {
         OpenGlHelper.func_153174_h(this.halfFbo);
      }

      if (this.quarterFbo != -1) {
         OpenGlHelper.func_153174_h(this.quarterFbo);
      }

      for (int texture : new int[]{this.scene, this.half, this.quarter, this.depth}) {
         if (texture != -1) {
            GL11.glDeleteTextures(texture);
         }
      }

      this.scene = this.half = this.quarter = this.depth = this.halfFbo = this.quarterFbo = -1;
      this.width = this.height = 0;
   }

   public void render(HazeFilterModule settings, float partialTicks) {
      Framebuffer target = this.mc.func_147110_a();
      if (!this.failed && OpenGlHelper.field_148824_g && OpenGlHelper.func_148822_b() && target != null) {
         if (!(settings.intensity.getInput() <= 0.0)) {
            int previousFbo = GL11.glGetInteger(36006);
            if (previousFbo == target.field_147616_f) {
               ((Buffer)this.matrixBuffer).clear();
               GL11.glGetFloat(2983, this.matrixBuffer);
               float proj22 = this.matrixBuffer.get(10);
               float proj32 = this.matrixBuffer.get(14);
               this.updateEnvironment();
               float range = Math.max(32.0F, this.mc.field_71474_y.field_151451_c * 16.0F * 0.8F);
               int matrix = GL11.glGetInteger(2976);
               int[] previousTexture = new int[3];

               try (WorldRenderState state = new WorldRenderState(true)) {
                  for (int unit = 0; unit < previousTexture.length; unit++) {
                     GlStateManager.func_179138_g(OpenGlHelper.field_77478_a + unit);
                     previousTexture[unit] = GL11.glGetInteger(32873);
                  }

                  GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
                  GL11.glMatrixMode(5889);
                  GL11.glPushMatrix();

                  try {
                     if (this.down == null) {
                        this.down = Shader.load("onyx_fog_down");
                        this.up = Shader.load("onyx_fog_up");
                        this.composite = Shader.load("onyx_haze", "onyx_fog_composite");
                     }

                     if (this.down.valid() && this.up.valid() && this.composite.valid()) {
                        this.ensure(target.field_147621_c, target.field_147618_d);
                        OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, previousFbo);
                        bind(0, this.scene);
                        GL11.glCopyTexSubImage2D(3553, 0, 0, 0, 0, 0, this.width, this.height);
                        bind(0, this.depth);
                        GL11.glCopyTexSubImage2D(3553, 0, 0, 0, 0, 0, this.width, this.height);
                        GL11.glLoadIdentity();
                        GL11.glOrtho(0.0, 1.0, 0.0, 1.0, -1.0, 1.0);
                        GL11.glMatrixMode(5888);
                        GL11.glLoadIdentity();
                        GL11.glDisable(3042);
                        GL11.glDisable(2929);
                        GL11.glEnable(3553);
                        int hw = Math.max(1, this.width / 2);
                        int hh = Math.max(1, this.height / 2);
                        int qw = Math.max(1, hw / 2);
                        int qh = Math.max(1, hh / 2);
                        pass(this.down, this.scene, this.halfFbo, hw, hh, this.width, this.height);
                        pass(this.down, this.half, this.quarterFbo, qw, qh, hw, hh);
                        pass(this.up, this.quarter, this.halfFbo, hw, hh, qw, qh);
                        OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, previousFbo);
                        GL11.glViewport(0, 0, this.width, this.height);
                        this.composite.use();
                        this.composite.uniform1i("SceneSampler", 0);
                        this.composite.uniform1i("BlurSampler", 1);
                        this.composite.uniform1i("DepthSampler", 2);
                        this.composite
                           .uniform4f(
                              "uParams",
                              (float)settings.intensity.getInput(),
                              (float)settings.dispersion.getInput(),
                              (float)settings.overexposure.getInput(),
                              (float)settings.softness.getInput()
                           );
                        this.composite.uniform4f("uAdapt", settings.adaptive.isToggled() ? 1.0F : 0.0F, this.env, range, this.flash);
                        this.composite.uniform4f("uExtra", (float)settings.exitFlash.getInput(), 0.0F, 0.0F, 0.0F);
                        this.composite.uniform2f("uProj", proj22, proj32);
                        bind(2, this.depth);
                        bind(1, this.half);
                        bind(0, this.scene);
                        GL11.glDisable(3042);
                        quad();
                        return;
                     }

                     this.failed = true;
                  } finally {
                     OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, previousFbo);
                     GL11.glMatrixMode(5889);
                     GL11.glPopMatrix();
                     GL11.glMatrixMode(matrix);
                     restoreTextures(previousTexture);
                  }
               } catch (RuntimeException error) {
                  this.failed = true;
                  this.dispose();
                  System.err.println("[onyx] Haze Filter disabled after render failure: " + error);
               }
            }
         }
      }
   }

   private void updateEnvironment() {
      long now = System.nanoTime();
      double dt = this.previous == 0L ? 0.016666666666666666 : Math.min(0.25, (now - this.previous) * 1.0E-9);
      this.previous = now;
      long clock = System.currentTimeMillis();
      if (clock - this.lastScan >= 120L) {
         this.lastScan = clock;
         this.scan = this.flood(this.mc.field_71439_g);
      }

      BlockPos eye = new BlockPos(
         this.mc.field_71439_g.field_70165_t, this.mc.field_71439_g.field_70163_u + this.mc.field_71439_g.func_70047_e(), this.mc.field_71439_g.field_70161_v
      );
      float eyeSky = this.mc.field_71441_e.func_175642_b(EnumSkyBlock.SKY, eye) / 15.0F;
      float target = Math.max(0.0F, Math.min(1.0F, this.scan * 0.75F + eyeSky * 0.25F));
      this.env = this.env + (target - this.env) * (float)(1.0 - Math.exp(-dt / 0.25));
      this.env = Math.max(0.0F, Math.min(1.0F, this.env));
      float tau = this.env > this.adapted ? 1.15F : 2.6F;
      this.adapted = this.adapted + (this.env - this.adapted) * (float)(1.0 - Math.exp(-dt / tau));
      this.flash = Math.max(0.0F, Math.min(1.0F, (this.env - this.adapted) * 1.7F));
   }

   private float flood(EntityPlayer player) {
      int ox = MathHelper.func_76128_c(player.field_70165_t);
      int oy = MathHelper.func_76128_c(player.field_70163_u + player.func_70047_e());
      int oz = MathHelper.func_76128_c(player.field_70161_v);
      int w = 21;
      int h = 12;
      if (this.visited.length < 16384) {
         this.visited = new boolean[16384];
         this.queue = new int[16384];
      }

      Arrays.fill(this.visited, 0, 16384, false);
      int cy = -1;

      for (int dy = 0; dy >= -3; dy--) {
         if (this.skyAt(ox, oy + dy, oz) >= 0) {
            cy = dy;
            break;
         }
      }

      if (cy < 0) {
         return 0.0F;
      }

      int head = 0;
      int tail = 0;
      int nodes = 0;
      int start = encode(10, cy + 4, 10);
      this.visited[start] = true;
      this.queue[tail++] = start;
      double weighted = 0.0;
      double weights = 0.0;

      while (head < tail && nodes++ < 4500) {
         int packed = this.queue[head++];
         int zi = packed & 31;
         int yi = packed >> 5 & 15;
         int xi = packed >> 9 & 31;
         int x = ox + xi - 10;
         int y = oy + yi - 4;
         int z = oz + zi - 10;
         int sky = this.skyAt(x, y, z);
         if (sky >= 0) {
            int dist = Math.abs(xi - 10) + Math.abs(yi - cy - 4) + Math.abs(zi - 10);
            double weight = 1.0 / (1.0 + dist * 0.3);
            weighted += sky / 15.0 * weight;
            weights += weight;

            for (int d = 0; d < 6; d++) {
               int nx = x + NEIGHBOR[d][0];
               int ny = y + NEIGHBOR[d][1];
               int nz = z + NEIGHBOR[d][2];
               int nxi = nx - ox + 10;
               int nyi = ny - oy + 4;
               int nzi = nz - oz + 10;
               if (nxi >= 0 && nxi < w && nyi >= 0 && nyi < h && nzi >= 0 && nzi < w) {
                  int neighbour = encode(nxi, nyi, nzi);
                  if (!this.visited[neighbour]) {
                     this.visited[neighbour] = true;
                     this.queue[tail++] = neighbour;
                  }
               }
            }
         }
      }

      return weights <= 0.0 ? 0.0F : (float)(weighted / weights);
   }

   private int skyAt(int x, int y, int z) {
      BlockPos pos = new BlockPos(x, y, z);
      return this.mc.field_71441_e.func_180495_p(pos).func_177230_c().func_149688_o().func_76230_c()
         ? -1
         : this.mc.field_71441_e.func_175642_b(EnumSkyBlock.SKY, pos);
   }

   private static int encode(int xi, int yi, int zi) {
      return xi << 9 | yi << 5 | zi;
   }

   private static void restoreTextures(int[] previous) {
      for (int unit = 0; unit < previous.length; unit++) {
         GlStateManager.func_179138_g(OpenGlHelper.field_77478_a + unit);
         GlStateManager.func_179144_i(previous[unit]);
      }

      GlStateManager.func_179138_g(OpenGlHelper.field_77478_a);
   }

   private void ensure(int w, int h) {
      if (this.width != w || this.height != h || this.half == -1) {
         this.dispose();
         this.scene = texture(w, h, false);
         this.half = texture(Math.max(1, w / 2), Math.max(1, h / 2), false);
         this.quarter = texture(Math.max(1, w / 4), Math.max(1, h / 4), false);
         this.depth = texture(w, h, true);
         this.halfFbo = framebuffer(this.half);
         this.quarterFbo = framebuffer(this.quarter);
         this.width = w;
         this.height = h;
      }
   }

   private static int texture(int width, int height, boolean depth) {
      int texture = GL11.glGenTextures();
      bind(0, texture);
      GL11.glTexImage2D(3553, 0, depth ? 33190 : 32856, width, height, 0, depth ? 6402 : 6408, depth ? 5126 : 5121, (ByteBuffer)null);
      GL11.glTexParameteri(3553, 10241, 9729);
      GL11.glTexParameteri(3553, 10240, 9729);
      GL11.glTexParameteri(3553, 10242, 33071);
      GL11.glTexParameteri(3553, 10243, 33071);
      return texture;
   }

   private static int framebuffer(int texture) {
      int fbo = OpenGlHelper.func_153165_e();
      OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, fbo);
      OpenGlHelper.func_153188_a(OpenGlHelper.field_153198_e, OpenGlHelper.field_153200_g, 3553, texture, 0);
      if (OpenGlHelper.func_153167_i(OpenGlHelper.field_153198_e) != OpenGlHelper.field_153202_i) {
         OpenGlHelper.func_153174_h(fbo);
         throw new IllegalStateException("Incomplete haze framebuffer");
      } else {
         return fbo;
      }
   }

   private static void bind(int unit, int texture) {
      GlStateManager.func_179138_g(OpenGlHelper.field_77478_a + unit);
      GlStateManager.func_179144_i(texture);
   }

   private static void pass(Shader shader, int texture, int fbo, int w, int h, int sourceW, int sourceH) {
      OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, fbo);
      GL11.glViewport(0, 0, w, h);
      bind(0, texture);
      shader.use();
      shader.uniform1i("Sampler0", 0);
      shader.uniform2f("uSourceSize", sourceW, sourceH);
      quad();
   }

   private static void quad() {
      GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
      GL11.glBegin(7);
      GL11.glTexCoord2f(0.0F, 0.0F);
      GL11.glVertex2f(0.0F, 0.0F);
      GL11.glTexCoord2f(1.0F, 0.0F);
      GL11.glVertex2f(1.0F, 0.0F);
      GL11.glTexCoord2f(1.0F, 1.0F);
      GL11.glVertex2f(1.0F, 1.0F);
      GL11.glTexCoord2f(0.0F, 1.0F);
      GL11.glVertex2f(0.0F, 1.0F);
      GL11.glEnd();
   }
}
