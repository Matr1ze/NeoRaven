package xyz.daikirai.gui.onyx.render;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.BufferUtils;

public final class Shader {
   private static final String ROOT = "/assets/onyx/shaders/core/";
   private static final int LOG_SIZE = 1024;
   private static final Pattern INCLUDE = Pattern.compile("(?m)^#include \"([a-z0-9_]+\\.glsl)\"[ \\t]*\\r?$");
   private final String name;
   private String vertexName;
   private final Map<String, Integer> uniforms = new HashMap<>();
   private final FloatBuffer buffer = BufferUtils.createFloatBuffer(4);
   private int program;
   private boolean valid;

   private Shader(String name) {
      this.name = name;
   }

   public static Shader load(String name) {
      return load(name, name);
   }

   public static Shader load(String name, String vertexName) {
      Shader shader = new Shader(name);
      shader.vertexName = vertexName;

      try {
         shader.compile();
      } catch (Throwable t) {
         System.err.println("[onyx] failed to build shader '" + name + "': " + t);
         shader.valid = false;
      }

      return shader;
   }

   private void compile() throws IOException {
      if (!OpenGlHelper.field_148824_g) {
         System.err.println("[onyx] shaders unsupported, '" + this.name + "' disabled");
      } else {
         int vertex = this.compileShader(OpenGlHelper.field_153209_q, this.vertexName + ".vsh");
         int fragment = this.compileShader(OpenGlHelper.field_153210_r, this.name + ".fsh");
         if (vertex != 0 && fragment != 0) {
            this.program = OpenGlHelper.func_153183_d();
            OpenGlHelper.func_153178_b(this.program, vertex);
            OpenGlHelper.func_153178_b(this.program, fragment);
            OpenGlHelper.func_153179_f(this.program);
            OpenGlHelper.func_153180_a(vertex);
            OpenGlHelper.func_153180_a(fragment);
            if (OpenGlHelper.func_153175_a(this.program, OpenGlHelper.field_153207_o) == 0) {
               System.err.println("[onyx] failed to link shader '" + this.name + "': " + OpenGlHelper.func_153166_e(this.program, 1024));
               OpenGlHelper.func_153187_e(this.program);
               this.program = 0;
            } else {
               this.valid = true;
            }
         } else {
            if (vertex != 0) {
               OpenGlHelper.func_153180_a(vertex);
            }

            if (fragment != 0) {
               OpenGlHelper.func_153180_a(fragment);
            }
         }
      }
   }

   private int compileShader(int type, String file) throws IOException {
      int shader = OpenGlHelper.func_153195_b(type);
      OpenGlHelper.func_153169_a(shader, source(file));
      OpenGlHelper.func_153170_c(shader);
      if (OpenGlHelper.func_153157_c(shader, OpenGlHelper.field_153208_p) == 0) {
         System.err.println("[onyx] failed to compile '" + file + "': " + OpenGlHelper.func_153158_d(shader, 1024));
         OpenGlHelper.func_153180_a(shader);
         return 0;
      } else {
         return shader;
      }
   }

   private static ByteBuffer source(String file) throws IOException {
      Matcher includes = INCLUDE.matcher(read(file));
      StringBuffer source = new StringBuffer();

      while (includes.find()) {
         includes.appendReplacement(source, Matcher.quoteReplacement(read(includes.group(1))));
      }

      includes.appendTail(source);
      byte[] bytes = source.toString().getBytes(StandardCharsets.UTF_8);
      ByteBuffer buffer = BufferUtils.createByteBuffer(bytes.length);
      ((Buffer)buffer.put(bytes)).flip();
      return buffer;
   }

   private static String read(String file) throws IOException {
      try (InputStream in = Shader.class.getResourceAsStream("/assets/onyx/shaders/core/" + file)) {
         if (in == null) {
            throw new IOException("Missing shader resource " + file);
         }

         ByteArrayOutputStream source = new ByteArrayOutputStream();
         byte[] chunk = new byte[4096];

         int length;
         while ((length = in.read(chunk)) != -1) {
            source.write(chunk, 0, length);
         }

         return new String(source.toByteArray(), StandardCharsets.UTF_8);
      }
   }

   public boolean valid() {
      return this.valid;
   }

   public void use() {
      if (this.valid) {
         OpenGlHelper.func_153161_d(this.program);
      }
   }

   public static void unbind() {
      if (OpenGlHelper.field_148824_g) {
         OpenGlHelper.func_153161_d(0);
      }
   }

   private int location(String uniform) {
      if (!this.valid) {
         return -1;
      }

      Integer cached = this.uniforms.get(uniform);
      if (cached == null) {
         cached = OpenGlHelper.func_153194_a(this.program, uniform);
         this.uniforms.put(uniform, cached);
      }

      return cached;
   }

   public void uniform1f(String uniform, float value) {
      int location = this.location(uniform);
      if (location >= 0) {
         ((Buffer)this.buffer).clear();
         ((Buffer)this.buffer.put(value)).flip();
         OpenGlHelper.func_153168_a(location, this.buffer);
      }
   }

   public void uniform2f(String uniform, float x, float y) {
      int location = this.location(uniform);
      if (location >= 0) {
         ((Buffer)this.buffer).clear();
         ((Buffer)this.buffer.put(x).put(y)).flip();
         OpenGlHelper.func_153177_b(location, this.buffer);
      }
   }

   public void uniform3f(String uniform, float x, float y, float z) {
      int location = this.location(uniform);
      if (location >= 0) {
         ((Buffer)this.buffer).clear();
         ((Buffer)this.buffer.put(x).put(y).put(z)).flip();
         OpenGlHelper.func_153191_c(location, this.buffer);
      }
   }

   public void uniform4f(String uniform, float x, float y, float z, float w) {
      int location = this.location(uniform);
      if (location >= 0) {
         ((Buffer)this.buffer).clear();
         ((Buffer)this.buffer.put(x).put(y).put(z).put(w)).flip();
         OpenGlHelper.func_153159_d(location, this.buffer);
      }
   }

   public void uniform1i(String uniform, int value) {
      int location = this.location(uniform);
      if (location >= 0) {
         OpenGlHelper.func_153163_f(location, value);
      }
   }

   public void uniformColor(String uniform, int argb) {
      this.uniform3f(uniform, (argb >> 16 & 0xFF) / 255.0F, (argb >> 8 & 0xFF) / 255.0F, (argb & 0xFF) / 255.0F);
   }
}
