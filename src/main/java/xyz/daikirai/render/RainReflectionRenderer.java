package xyz.daikirai.render;

import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.util.BlockPos.MutableBlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.WorldChunkManager;
import net.minecraft.world.chunk.Chunk;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GLContext;
import org.lwjgl.util.vector.Matrix4f;
import xyz.daikirai.gui.onyx.render.Shader;

public final class RainReflectionRenderer {
   private static final int EXPOSURE_SIZE = 112;
   private static final int EXPOSURE_REFRESH_TICKS = 10;
   private final Minecraft mc = Minecraft.func_71410_x();
   private final IntBuffer viewport = BufferUtils.createIntBuffer(16);
   private final FloatBuffer matrix = BufferUtils.createFloatBuffer(16);
   private final Matrix4f projection = new Matrix4f();
   private final Matrix4f view = new Matrix4f();
   private final Matrix4f camera = new Matrix4f();
   private final ByteBuffer exposure = BufferUtils.createByteBuffer(25088);
   private final MutableBlockPos column = new MutableBlockPos();
   private World exposureWorld;
   private long exposureTick;
   private int exposureX;
   private int exposureZ;
   private boolean exposureDirty;
   private boolean hasWetColumns;
   private boolean cinematicExposure;
   private final WaterSurfaceDepth water = new WaterSurfaceDepth();
   private Shader classic;
   private Shader cinematic;
   private Shader composite;
   private int depth;
   private int wetColumns;
   private int reflection;
   private int reflectionTarget;
   private int width;
   private int height;
   private boolean failed;

   public void reset() {
      this.failed = false;
   }

   public void dispose() {
      this.disposeTargets();
      this.exposureWorld = null;
   }

   public void render(float partialTicks, float rain, RainSurface film) {
      if (!this.failed && !this.mc.field_71474_y.field_74337_g && OpenGlHelper.func_148822_b() && GLContext.getCapabilities().OpenGL20) {
         Framebuffer scene = this.mc.func_147110_a();
         if (scene != null
            && scene.field_147617_g > 0
            && scene.field_147616_f > 0
            && GL11.glGetInteger(36006) == scene.field_147616_f
            && GL11.glGetInteger(32937) <= 1
            && GL11.glGetInteger(3414) != 0) {
            GL11.glGetInteger(2978, this.viewport);
            int w = this.viewport.get(2);
            int h = this.viewport.get(3);
            if (this.viewport.get(0) == 0 && this.viewport.get(1) == 0 && w >= 2 && h >= 2 && w == scene.field_147622_a && h == scene.field_147620_b) {
               GL11.glGetFloat(2983, (FloatBuffer)((Buffer)this.matrix).clear());
               this.projection.load(this.matrix);
               GL11.glGetFloat(2982, (FloatBuffer)((Buffer)this.matrix).clear());
               this.view.load(this.matrix);
               if (Matrix4f.invert(this.view, this.camera) != null) {
                  RenderManager origin = this.mc.func_175598_ae();
                  double eyeX = origin.field_78730_l + this.camera.m30;
                  double eyeZ = origin.field_78728_n + this.camera.m32;
                  if (film != null) {
                     if (this.cinematic == null) {
                        this.cinematic = Shader.load("onyx_rain_cinematic", "onyx_floating_fog");
                     }

                     if (!this.cinematic.valid()) {
                        film = null;
                     }
                  }

                  this.updateExposure(this.mc.field_71441_e, eyeX, eyeZ, film != null);
                  if (this.hasWetColumns) {
                     boolean splitFramebuffer = GLContext.getCapabilities().OpenGL30 || GLContext.getCapabilities().GL_ARB_framebuffer_object;
                     int previousRead = splitFramebuffer ? GL11.glGetInteger(36010) : scene.field_147616_f;

                     try (WorldRenderState state = new WorldRenderState(true)) {
                        int texture0 = GL11.glGetInteger(32873);
                        OpenGlHelper.func_77473_a(OpenGlHelper.field_77478_a + 1);
                        int texture1 = GL11.glGetInteger(32873);
                        OpenGlHelper.func_77473_a(OpenGlHelper.field_77478_a + 2);
                        int texture2 = GL11.glGetInteger(32873);

                        try {
                           GL11.glDisable(3089);
                           GL11.glDisable(2960);
                           GL11.glDisable(3058);
                           GL11.glColorMask(true, true, true, true);
                           GL14.glBlendEquation(32774);
                           this.draw(scene, w, h, rain, partialTicks, eyeX, origin.field_78731_m + this.camera.m31, eyeZ, film);
                        } finally {
                           OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, scene.field_147616_f);
                           if (splitFramebuffer && previousRead != scene.field_147616_f) {
                              OpenGlHelper.func_153171_g(36008, previousRead);
                           }

                           bind(2, texture2);
                           bind(1, texture1);
                           bind(0, texture0);
                        }
                     } catch (RuntimeException error) {
                        this.failed = true;
                        this.dispose();
                        System.err.println("[onyx] Rain Reflections disabled after render failure: " + error);
                     }
                  }
               }
            }
         }
      }
   }

   private void updateExposure(World world, double eyeX, double eyeZ, boolean film) {
      int minX = (MathHelper.func_76128_c(eyeX) & -16) - 48;
      int minZ = (MathHelper.func_76128_c(eyeZ) & -16) - 48;
      long tick = world.func_82737_E();
      if (film != this.cinematicExposure
         || world != this.exposureWorld
         || minX != this.exposureX
         || minZ != this.exposureZ
         || tick < this.exposureTick
         || tick - this.exposureTick >= 10L) {
         this.exposureWorld = world;
         this.cinematicExposure = film;
         this.exposureTick = tick;
         this.exposureX = minX;
         this.exposureZ = minZ;
         this.hasWetColumns = false;
         this.exposureDirty = true;
         WorldChunkManager biomes = world.func_72959_q();

         for (int cz = 0; cz < 112; cz += 16) {
            for (int cx = 0; cx < 112; cx += 16) {
               Chunk chunk = world.func_72964_e(minX + cx >> 4, minZ + cz >> 4);

               for (int z = cz; z < cz + 16; z++) {
                  for (int x = cx; x < cx + 16; x++) {
                     int offset = (z * 112 + x) * 2;
                     int sample = chunk.func_76621_g() ? 0 : this.exposedGround(chunk, biomes, minX + x, minZ + z);
                     this.exposure.put(offset, (byte)sample);
                     this.exposure.put(offset + 1, (byte)(sample >>> 8));
                     this.hasWetColumns |= sample != 0;
                  }
               }
            }
         }

         if (film) {
            this.water.update(this.exposure, 112, minX, minZ);
         }
      }
   }

   private int exposedGround(Chunk chunk, WorldChunkManager biomes, int x, int z) {
      this.column.func_181079_c(x, 0, z);
      BiomeGenBase biome = chunk.func_177411_a(this.column, biomes);
      if (!biome.func_76738_d()) {
         return 0;
      }

      int top = chunk.func_177440_h(this.column).func_177956_o();
      if (top >= 1 && top <= 256) {
         this.column.func_181079_c(x, top - 1, z);
         Material material = chunk.func_177428_a(this.column).func_149688_o();
         if (biomes.func_76939_a(biome.func_180626_a(this.column), top) < 0.15F) {
            return 0;
         } else if (this.cinematicExposure
            && material == Material.field_151586_h
            && (Integer)chunk.func_177435_g(this.column).func_177229_b(BlockLiquid.field_176367_b) == 0) {
            return 32768 | top - 1;
         } else {
            return material.func_76220_a() && !material.func_76224_d() && material != Material.field_151584_j ? 0xFF00 | top - 1 : 0;
         }
      } else {
         return 0;
      }
   }

   private void draw(Framebuffer scene, int w, int h, float rain, float partial, double eyeX, double eyeY, double eyeZ, RainSurface film) {
      if (this.classic == null) {
         this.classic = Shader.load("onyx_rain_reflection", "onyx_floating_fog");
      }

      Shader trace = film == null ? this.classic : this.cinematic;
      if (this.composite == null) {
         this.composite = Shader.load("onyx_rain_reflection_composite", "onyx_floating_fog");
      }

      if (trace.valid() && this.composite.valid()) {
         this.ensureTargets(w, h);
         if (this.exposureDirty) {
            bind(2, this.wetColumns);
            GL11.glTexSubImage2D(3553, 0, 0, 0, 112, 112, 6410, 5121, this.exposure);
            this.exposureDirty = false;
         }

         OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, scene.field_147616_f);
         bind(0, this.depth);
         GL11.glCopyTexSubImage2D(3553, 0, 0, 0, 0, 0, w, h);
         if (film != null) {
            this.water.draw(this.depth, this.mc.func_175598_ae());
         }

         int halfW = (w + 1) / 2;
         int halfH = (h + 1) / 2;
         OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, this.reflectionTarget);
         GL11.glViewport(0, 0, halfW, halfH);
         GL11.glDisable(3042);
         bind(1, scene.field_147617_g);
         bind(2, this.wetColumns);
         trace.use();
         trace.uniform1i("DepthSampler", 0);
         trace.uniform1i("SceneSampler", 1);
         trace.uniform1i("ExposureSampler", 2);
         trace.uniform2f("uPixel", 1.0F / w, 1.0F / h);
         trace.uniform2f("uDepthProjection", this.projection.m22, this.projection.m32);
         trace.uniform4f("uFrustum", this.projection.m00, this.projection.m11, this.projection.m20, this.projection.m21);
         trace.uniform3f("uWorldX", this.camera.m00, this.camera.m10, this.camera.m20);
         trace.uniform3f("uWorldY", this.camera.m01, this.camera.m11, this.camera.m21);
         trace.uniform3f("uWorldZ", this.camera.m02, this.camera.m12, this.camera.m22);
         trace.uniform4f("uExposure", (float)(eyeX - this.exposureX), (float)eyeY, (float)(eyeZ - this.exposureZ), 112.0F);
         trace.uniform2f("uNoiseOrigin", wrap(eyeX), wrap(eyeZ));
         Vec3 sky = this.mc.field_71441_e.func_72833_a(this.mc.func_175606_aa(), partial);
         trace.uniform3f("uSky", (float)sky.field_72450_a, (float)sky.field_72448_b, (float)sky.field_72449_c);
         trace.uniform2f("uRain", rain, ((float)(this.mc.field_71441_e.func_82737_E() % 1200L) + partial) / 1200.0F);
         if (film != null) {
            film.upload(trace, eyeX, eyeY, eyeZ, partial);
         }

         quad();
         OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, scene.field_147616_f);
         GL11.glViewport(0, 0, w, h);
         bind(1, this.reflection);
         this.composite.use();
         this.composite.uniform1i("DepthSampler", 0);
         this.composite.uniform1i("ReflectionSampler", 1);
         this.composite.uniform1i("uCinematic", film == null ? 0 : 1);
         this.composite.uniform2f("uDepthProjection", this.projection.m22, this.projection.m32);
         this.composite.uniform2f("uPixel", 1.0F / w, 1.0F / h);
         this.composite.uniform2f("uReflectionSize", halfW, halfH);
         GL11.glEnable(3042);
         OpenGlHelper.func_148821_a(1, 771, 0, 1);
         quad();
      } else {
         throw new IllegalStateException("Rain Reflections shader unavailable");
      }
   }

   private void ensureTargets(int w, int h) {
      if (this.width != w || this.height != h || this.reflectionTarget <= 0) {
         this.disposeTargets();
         this.depth = texture(w, h, 33190, 6402, 5125);
         this.wetColumns = texture(112, 112, 32837, 6410, 5121);
         this.exposureDirty = true;
         this.reflection = texture((w + 1) / 2, (h + 1) / 2, 32856, 6408, 5121);
         this.reflectionTarget = OpenGlHelper.func_153165_e();
         OpenGlHelper.func_153171_g(OpenGlHelper.field_153198_e, this.reflectionTarget);
         OpenGlHelper.func_153188_a(OpenGlHelper.field_153198_e, OpenGlHelper.field_153200_g, 3553, this.reflection, 0);
         if (OpenGlHelper.func_153167_i(OpenGlHelper.field_153198_e) != OpenGlHelper.field_153202_i) {
            throw new IllegalStateException("Incomplete Rain Reflections framebuffer");
         }

         this.width = w;
         this.height = h;
      }
   }

   private void disposeTargets() {
      this.water.dispose();
      if (this.reflectionTarget > 0) {
         OpenGlHelper.func_153174_h(this.reflectionTarget);
      }

      if (this.reflection > 0) {
         GL11.glDeleteTextures(this.reflection);
      }

      if (this.depth > 0) {
         GL11.glDeleteTextures(this.depth);
      }

      if (this.wetColumns > 0) {
         GL11.glDeleteTextures(this.wetColumns);
      }

      this.reflectionTarget = this.reflection = this.depth = this.wetColumns = this.width = this.height = 0;
   }

   private static int texture(int w, int h, int internal, int format, int type) {
      int texture = GL11.glGenTextures();
      bind(0, texture);
      GL11.glTexImage2D(3553, 0, internal, w, h, 0, format, type, (ByteBuffer)null);
      GL11.glTexParameteri(3553, 10241, 9728);
      GL11.glTexParameteri(3553, 10240, 9728);
      GL11.glTexParameteri(3553, 10242, 33071);
      GL11.glTexParameteri(3553, 10243, 33071);
      return texture;
   }

   private static void bind(int unit, int texture) {
      OpenGlHelper.func_77473_a(OpenGlHelper.field_77478_a + unit);
      GL11.glBindTexture(3553, texture);
   }

   private static float wrap(double position) {
      return (float)(position - Math.floor(position / 1024.0) * 1024.0);
   }

   private static void quad() {
      GL11.glBegin(4);
      GL11.glTexCoord2f(0.0F, 0.0F);
      GL11.glVertex2f(-1.0F, -1.0F);
      GL11.glTexCoord2f(2.0F, 0.0F);
      GL11.glVertex2f(3.0F, -1.0F);
      GL11.glTexCoord2f(0.0F, 2.0F);
      GL11.glVertex2f(-1.0F, 3.0F);
      GL11.glEnd();
   }
}
