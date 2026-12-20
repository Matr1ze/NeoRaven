package xyz.daikirai.module.render;

import java.io.InputStream;
import java.util.Scanner;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.util.BlockPos;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.ARBFramebufferObject;
import org.lwjgl.opengl.EXTFramebufferObject;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.SliderSetting;

public final class CinematicModule extends Module {
   private int program;
   private int color;
   private int depth;
   private int width;
   private int height;
   private int scene;
   private int geometry;
   private int pixel;
   private int controls;
   private boolean highQuality;
   private SliderSetting quality;
   private SliderSetting ao;
   private SliderSetting bloom;
   private SliderSetting lens;
   private SliderSetting adaptation;
   private long previous;
   private float exposure;
   private Object world;

   public CinematicModule(int key) {
      super("Cinematic", Category.render, key);
   }

   @Override
   public void link() {
      this.quality = this.setting("Quality");
      this.ao = this.setting("Ambient occlusion");
      this.bloom = this.setting("Bloom");
      this.lens = this.setting("Lens distortion");
      this.adaptation = this.setting("Eye adaptation");
   }

   private SliderSetting setting(String name) {
      return (SliderSetting)ModuleManager.setting(this, name);
   }

   private int shader(int type, String source) {
      int id = GL20.glCreateShader(type);
      GL20.glShaderSource(id, source);
      GL20.glCompileShader(id);
      if (GL20.glGetShaderi(id, 35713) == 0) {
         String error = GL20.glGetShaderInfoLog(id, 4096);
         GL20.glDeleteShader(id);
         throw new IllegalStateException(error);
      } else {
         return id;
      }
   }

   private void init(boolean high) {
      this.highQuality = high;
      String file = high ? "cinematic-high.frag" : "cinematic.frag";

      try (
         InputStream input = this.getClass().getResourceAsStream("/assets/clickgui/shaders/" + file);
         Scanner reader = new Scanner(input, "UTF-8");
      ) {
         this.program = GL20.glCreateProgram();
         int vertex = this.shader(
            35633,
            "#version 120\nvarying vec2 uv; varying vec4 projection; void main(){projection=vec4(gl_ProjectionMatrix[0][0],gl_ProjectionMatrix[1][1],gl_ProjectionMatrix[2][2],gl_ProjectionMatrix[3][2]);gl_Position=gl_Vertex;uv=gl_Vertex.xy*.5+.5;}"
         );
         GL20.glAttachShader(this.program, vertex);
         GL20.glDeleteShader(vertex);
         int fragment = this.shader(35632, reader.useDelimiter("\\A").next());
         GL20.glAttachShader(this.program, fragment);
         GL20.glDeleteShader(fragment);
         GL20.glLinkProgram(this.program);
         if (GL20.glGetProgrami(this.program, 35714) == 0) {
            throw new IllegalStateException(GL20.glGetProgramInfoLog(this.program, 4096));
         }

         this.scene = GL20.glGetUniformLocation(this.program, "scene");
         this.geometry = GL20.glGetUniformLocation(this.program, "geometry");
         this.pixel = GL20.glGetUniformLocation(this.program, "pixel");
         this.controls = GL20.glGetUniformLocation(this.program, "controls");
         this.color = GL11.glGenTextures();
         this.depth = GL11.glGenTextures();
      } catch (Exception ex) {
         throw new IllegalStateException("Cinematic initialization failed", ex);
      }
   }

   private void capture(int unit, int texture, int format, int filter, boolean resize) {
      GL13.glActiveTexture(unit);
      GL11.glBindTexture(3553, texture);
      if (resize) {
         GL11.glTexParameteri(3553, 10241, filter);
         GL11.glTexParameteri(3553, 10240, filter);
         GL11.glTexParameteri(3553, 10242, 33071);
         GL11.glTexParameteri(3553, 10243, 33071);
         GL11.glCopyTexImage2D(3553, 0, format, 0, 0, this.width, this.height, 0);
      } else {
         GL11.glCopyTexSubImage2D(3553, 0, 0, 0, 0, 0, this.width, this.height);
      }
   }

   @SubscribeEvent(priority = EventPriority.LOWEST)
   public void render(RenderWorldLastEvent event) {
      if (mc.field_71439_g != null
         && OpenGlHelper.func_148822_b()
         && GLContext.getCapabilities().OpenGL20
         && !mc.field_71474_y.field_74337_g
         && GL11.glGetInteger(36006) == mc.func_147110_a().field_147616_f) {
         int oldProgram = GL11.glGetInteger(35725);
         int oldUnit = GL11.glGetInteger(34016);
         GL11.glPushAttrib(286976);

         try {
            boolean high = this.quality.getInput() >= 1.0;
            if (this.program != 0 && high != this.highQuality) {
               this.onDisable();
            }

            if (this.program == 0) {
               this.init(high);
            }

            boolean resize = this.width != mc.field_71443_c || this.height != mc.field_71440_d;
            this.width = mc.field_71443_c;
            this.height = mc.field_71440_d;
            this.capture(33984, this.color, 32849, 9729, resize);
            if (this.highQuality && this.bloom.getInput() > 0.0) {
               GL11.glTexParameteri(3553, 33085, 5);
               GL11.glTexParameteri(3553, 10241, 9987);
               if (GLContext.getCapabilities().OpenGL30) {
                  GL30.glGenerateMipmap(3553);
               } else if (GLContext.getCapabilities().GL_ARB_framebuffer_object) {
                  ARBFramebufferObject.glGenerateMipmap(3553);
               } else {
                  EXTFramebufferObject.glGenerateMipmapEXT(3553);
               }
            }

            this.capture(33985, this.depth, 33190, 9728, resize);
            long now = System.nanoTime();
            float light = mc.field_71441_e
               .func_175724_o(
                  new BlockPos(mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70163_u + mc.field_71439_g.func_70047_e(), mc.field_71439_g.field_70161_v)
               );
            float target = 1.3F - 0.42F * light;
            if (this.world != mc.field_71441_e) {
               this.exposure = target;
            } else {
               this.exposure = (float)(
                  this.exposure
                     + (target - this.exposure) * (1.0 - Math.exp(-Math.min(0.2, (now - this.previous) * 1.0E-9) * (target < this.exposure ? 3.0 : 1.1)))
               );
            }

            this.world = mc.field_71441_e;
            this.previous = now;
            GL20.glUseProgram(this.program);
            GL20.glUniform1i(this.scene, 0);
            GL20.glUniform1i(this.geometry, 1);
            GL20.glUniform2f(this.pixel, 1.0F / this.width, 1.0F / this.height);
            GL20.glUniform4f(
               this.controls,
               (float)this.ao.getInput(),
               (float)this.bloom.getInput(),
               (float)this.lens.getInput(),
               1.0F + (this.exposure - 1.0F) * (float)this.adaptation.getInput()
            );
            GL11.glDisable(2929);
            GL11.glDisable(3008);
            GL11.glDisable(3042);
            GL11.glDisable(2884);
            GL11.glDepthMask(false);
            GL11.glBegin(4);
            GL11.glVertex2f(-1.0F, -1.0F);
            GL11.glVertex2f(3.0F, -1.0F);
            GL11.glVertex2f(-1.0F, 3.0F);
            GL11.glEnd();
         } catch (RuntimeException ex) {
            LogManager.getLogger("Cinematic").error("Post processing failed", ex);
            this.disable();
         } finally {
            GL20.glUseProgram(oldProgram);
            GL11.glPopAttrib();
            GL13.glActiveTexture(oldUnit);
         }
      }
   }

   @Override
   public void onDisable() {
      if (this.program != 0) {
         GL20.glDeleteProgram(this.program);
      }

      if (this.color != 0) {
         GL11.glDeleteTextures(this.color);
      }

      if (this.depth != 0) {
         GL11.glDeleteTextures(this.depth);
      }

      this.program = this.color = this.depth = this.width = this.height = 0;
      this.world = null;
   }
}
