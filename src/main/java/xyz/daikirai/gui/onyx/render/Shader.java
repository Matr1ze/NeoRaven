package xyz.daikirai.gui.onyx.render;

import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.BufferUtils;

import java.io.IOException;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Minimal GLSL program wrapper, ported from Onyx's {@code render.extra.Cls}.
 *
 * <p>Onyx shipped its GUI shaders as plain glsl 120 sources next to the fonts; they are now
 * part of this resource pack ({@code assets/onyx/shaders/core}) and compiled through the same
 * {@link OpenGlHelper} entry points.</p>
 */
public final class Shader {

    private static final String ROOT = "/assets/onyx/shaders/core/";
    private static final int LOG_SIZE = 1024;
    private static final Pattern INCLUDE = Pattern.compile("(?m)^#include \"([a-z0-9_]+\\.glsl)\"[ \\t]*\\r?$");

    private final String name;
    private String vertexName;
    private final Map<String, Integer> uniforms = new HashMap<String, Integer>();
    private final FloatBuffer buffer = BufferUtils.createFloatBuffer(4);
    private int program;
    private boolean valid;

    private Shader(String name) {
        this.name = name;
    }

    /** Loads and links {@code name.vsh}/{@code name.fsh}, disabling itself on failure. */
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
        if (!OpenGlHelper.shadersSupported) {
            System.err.println("[onyx] shaders unsupported, '" + name + "' disabled");
            return;
        }
        int vertex = compileShader(OpenGlHelper.GL_VERTEX_SHADER, vertexName + ".vsh");
        int fragment = compileShader(OpenGlHelper.GL_FRAGMENT_SHADER, name + ".fsh");
        if (vertex == 0 || fragment == 0) {
            if (vertex != 0) {
                OpenGlHelper.glDeleteShader(vertex);
            }
            if (fragment != 0) {
                OpenGlHelper.glDeleteShader(fragment);
            }
            return;
        }

        this.program = OpenGlHelper.glCreateProgram();
        OpenGlHelper.glAttachShader(program, vertex);
        OpenGlHelper.glAttachShader(program, fragment);
        OpenGlHelper.glLinkProgram(program);
        OpenGlHelper.glDeleteShader(vertex);
        OpenGlHelper.glDeleteShader(fragment);

        if (OpenGlHelper.glGetProgrami(program, OpenGlHelper.GL_LINK_STATUS) == 0) {
            System.err.println("[onyx] failed to link shader '" + name + "': "
                    + OpenGlHelper.glGetProgramInfoLog(program, LOG_SIZE));
            OpenGlHelper.glDeleteProgram(program);
            this.program = 0;
            return;
        }
        this.valid = true;
    }

    private int compileShader(int type, String file) throws IOException {
        int shader = OpenGlHelper.glCreateShader(type);
        OpenGlHelper.glShaderSource(shader, source(file));
        OpenGlHelper.glCompileShader(shader);
        if (OpenGlHelper.glGetShaderi(shader, OpenGlHelper.GL_COMPILE_STATUS) == 0) {
            System.err.println("[onyx] failed to compile '" + file + "': "
                    + OpenGlHelper.glGetShaderInfoLog(shader, LOG_SIZE));
            OpenGlHelper.glDeleteShader(shader);
            return 0;
        }
        return shader;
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
        buffer.put(bytes).flip();
        return buffer;
    }

    private static String read(String file) throws IOException {
        try (InputStream in = Shader.class.getResourceAsStream(ROOT + file)) {
            if (in == null) throw new IOException("Missing shader resource " + file);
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
        return valid;
    }

    public void use() {
        if (valid) {
            OpenGlHelper.glUseProgram(program);
        }
    }

    public static void unbind() {
        if (OpenGlHelper.shadersSupported) {
            OpenGlHelper.glUseProgram(0);
        }
    }

    private int location(String uniform) {
        if (!valid) {
            return -1;
        }
        Integer cached = uniforms.get(uniform);
        if (cached == null) {
            cached = OpenGlHelper.glGetUniformLocation(program, uniform);
            uniforms.put(uniform, cached);
        }
        return cached;
    }

    public void uniform1f(String uniform, float value) {
        int location = location(uniform);
        if (location >= 0) {
            buffer.clear();
            buffer.put(value).flip();
            OpenGlHelper.glUniform1(location, buffer);
        }
    }

    public void uniform2f(String uniform, float x, float y) {
        int location = location(uniform);
        if (location >= 0) {
            buffer.clear();
            buffer.put(x).put(y).flip();
            OpenGlHelper.glUniform2(location, buffer);
        }
    }

    public void uniform3f(String uniform, float x, float y, float z) {
        int location = location(uniform);
        if (location >= 0) {
            buffer.clear();
            buffer.put(x).put(y).put(z).flip();
            OpenGlHelper.glUniform3(location, buffer);
        }
    }

    public void uniform4f(String uniform, float x, float y, float z, float w) {
        int location = location(uniform);
        if (location >= 0) {
            buffer.clear();
            buffer.put(x).put(y).put(z).put(w).flip();
            OpenGlHelper.glUniform4(location, buffer);
        }
    }

    public void uniform1i(String uniform, int value) {
        int location = location(uniform);
        if (location >= 0) {
            OpenGlHelper.glUniform1i(location, value);
        }
    }

    /** Sets a colour uniform from an ARGB int (alpha dropped). */
    public void uniformColor(String uniform, int argb) {
        uniform3f(uniform,
                (argb >> 16 & 0xFF) / 255.0F,
                (argb >> 8 & 0xFF) / 255.0F,
                (argb & 0xFF) / 255.0F);
    }
}
