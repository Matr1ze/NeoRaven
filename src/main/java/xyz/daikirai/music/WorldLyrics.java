package xyz.daikirai.music;

import java.awt.Color;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.entity.Entity;
import net.minecraft.util.Vec3;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.gui.onyx.render.TtfFont;
import xyz.daikirai.gui.onyx.render.Typeface;

public final class WorldLyrics {
   private static final String FONT_RESOURCE = "/assets/clickgui/font/misans-medium.ttf";
   private static final float FONT_SIZE = 32.0F;
   private static final float LINE_HEIGHT = 40.0F;
   private static final float MAX_WIDTH = 460.0F;
   private static final float TRANSLATION_SCALE = 0.72F;
   private static final long FADE_NS = 400000000L;
   private static final int WIGGLE_FPS = 8;
   private static final double GROUND_MARGIN = 0.75;
   private static final float BASE_SCALE = 0.021F;
   private static Typeface.Style style;
   private static Typeface.Style translationStyle;
   private static boolean stylesTried;
   private static final Random RANDOM = new Random();
   private static WorldLyrics.Floating active;
   private static final List<WorldLyrics.Floating> fading = new ArrayList<>();
   private static List<LyricLine> lyricsRef;
   private static int lastIndex = -1;
   private static long lastFrameNanos;

   private WorldLyrics() {
   }

   public static void reset() {
      active = null;
      fading.clear();
      lyricsRef = null;
      lastIndex = -1;
      lastFrameNanos = 0L;
   }

   public static boolean isAnimating() {
      return active != null || !fading.isEmpty();
   }

   public static void render(float partialTicks) {
      Minecraft mc = Minecraft.func_71410_x();
      MusicManager manager = MusicManager.get();
      MusicManager.Lyrics3DSettings l3 = manager.lyrics3d;
      if (l3.enabled && mc.field_71439_g != null && mc.field_71441_e != null) {
         long now = System.nanoTime();
         float delta = lastFrameNanos == 0L ? 16.0F : Math.min((float)(now - lastFrameNanos) / 1000000.0F, 100.0F);
         lastFrameNanos = now;
         List<LyricLine> lines = manager.lyrics();
         if (lines != lyricsRef) {
            lyricsRef = lines;
            lastIndex = -1;
            fading.clear();
            if (active != null) {
               active.fadeStart = now;
               fading.add(active);
               active = null;
            }
         }

         long position = manager.positionMs();
         boolean playing = manager.isPlaying() && manager.current() != null;
         if (playing && !lines.isEmpty()) {
            int index = LyricPanel.indexAt(lines, position);
            if (index != lastIndex) {
               lastIndex = index;
               if (active != null) {
                  active.fadeStart = now;
                  fading.add(active);
               }

               active = null;
               if (index >= 0) {
                  LyricLine line = lines.get(index);
                  if (!line.text.trim().isEmpty()) {
                     active = new WorldLyrics.Floating(line, l3);
                  }
               }
            }
         } else {
            if (active != null) {
               active.fadeStart = now;
               fading.add(active);
               active = null;
            }

            lastIndex = -1;
         }

         if (active != null || !fading.isEmpty()) {
            Entity view = mc.func_175606_aa();
            if (view != null) {
               Vec3 eye = eye(view, partialTicks);
               Vec3 look = view.func_70676_i(partialTicks);
               if (active != null) {
                  follow(active, l3, eye, look, delta);
               }

               Scheme scheme = Theme.scheme();
               float rainbowPhase = (float)(now / 1.0E9 * 0.08 % 1.0);

               try (WorldLyrics.TextState state = new WorldLyrics.TextState()) {
                  for (int i = fading.size() - 1; i >= 0; i--) {
                     WorldLyrics.Floating f = fading.get(i);
                     float t = (float)(now - f.fadeStart) / 4.0E8F;
                     if (t >= 1.0F) {
                        fading.remove(i);
                     } else {
                        draw(f, l3, scheme, position, (1.0F - t) * (1.0F - t), t * 0.45F, rainbowPhase);
                     }
                  }

                  if (active != null) {
                     draw(active, l3, scheme, position, 1.0F, 0.0F, rainbowPhase);
                  }
               }
            }
         }
      } else {
         reset();
      }
   }

   private static Vec3 eye(Entity view, float partialTicks) {
      return new Vec3(
         view.field_70169_q + (view.field_70165_t - view.field_70169_q) * partialTicks,
         view.field_70167_r + (view.field_70163_u - view.field_70167_r) * partialTicks + view.func_70047_e(),
         view.field_70166_s + (view.field_70161_v - view.field_70166_s) * partialTicks
      );
   }

   private static void follow(WorldLyrics.Floating f, MusicManager.Lyrics3DSettings l3, Vec3 eye, Vec3 look, float delta) {
      double yawOffset = Math.toRadians(f.spreadYaw);
      double pitchOffset = Math.toRadians(f.spreadPitch);
      double dx = look.field_72450_a * Math.cos(yawOffset) + look.field_72449_c * Math.sin(yawOffset);
      double dz = -look.field_72450_a * Math.sin(yawOffset) + look.field_72449_c * Math.cos(yawOffset);
      double dy = look.field_72448_b;
      double horizontal = Math.sqrt(dx * dx + dz * dz);
      double elevation = Math.atan2(dy, horizontal) + pitchOffset;
      double cosPitch = Math.cos(elevation);
      double sinPitch = Math.sin(elevation);
      double hx = horizontal > 1.0E-6 ? dx / horizontal : 0.0;
      double hz = horizontal > 1.0E-6 ? dz / horizontal : 1.0;
      double lx = look.field_72450_a;
      double ly = look.field_72448_b;
      double lz = look.field_72449_c;
      double horizontal2 = Math.sqrt(lx * lx + lz * lz);
      double rightX;
      double rightZ;
      if (horizontal2 < 1.0E-6) {
         rightX = 1.0;
         rightZ = 0.0;
      } else {
         rightX = -lz / horizontal2;
         rightZ = lx / horizontal2;
      }

      double upX = -ly * lx / Math.max(1.0E-6, horizontal2);
      double upZ = -ly * lz / Math.max(1.0E-6, horizontal2);
      double distance = l3.distance;
      double offsetX = l3.offsetX;
      double offsetY = l3.offsetY;
      double targetX = eye.field_72450_a + hx * cosPitch * distance + rightX * offsetX + upX * offsetY;
      double targetY = eye.field_72448_b + sinPitch * distance + horizontal2 * offsetY;
      double targetZ = eye.field_72449_c + hz * cosPitch * distance + rightZ * offsetX + upZ * offsetY;
      double floor = eye.field_72448_b - 0.75;
      if (targetY < floor) {
         targetY = floor;
      }

      if (!f.placed) {
         f.x = targetX;
         f.y = targetY;
         f.z = targetZ;
         f.placed = true;
      } else if (l3.followView) {
         float k = 1.0F - (float)Math.exp(-delta / 90.0F);
         f.x = f.x + (targetX - f.x) * k;
         f.y = f.y + (targetY - f.y) * k;
         f.z = f.z + (targetZ - f.z) * k;
      }
   }

   private static void draw(WorldLyrics.Floating f, MusicManager.Lyrics3DSettings l3, Scheme scheme, long position, float alpha, float lift, float rainbowPhase) {
      Minecraft mc = Minecraft.func_71410_x();
      Entity view = mc.func_175606_aa();
      float eyeHeight = view == null ? 1.62F : view.func_70047_e();
      double camX = mc.func_175598_ae().field_78730_l;
      double camY = mc.func_175598_ae().field_78731_m + eyeHeight;
      double camZ = mc.func_175598_ae().field_78728_n;
      double px = f.x;
      double py = f.y + lift;
      double pz = f.z;
      double dx = px - camX;
      double dy = py - camY;
      double dz = pz - camZ;
      float yaw = (float)Math.toDegrees(Math.atan2(-dx, dz));
      float pitch = (float)Math.toDegrees(Math.atan2(-dy, Math.sqrt(dx * dx + dz * dz)));
      float pixels = 0.021F * l3.scale * (l3.distance / 12.0F);
      GlStateManager.func_179094_E();
      GlStateManager.func_179109_b((float)dx, (float)dy, (float)dz);
      GlStateManager.func_179114_b(-yaw, 0.0F, 1.0F, 0.0F);
      GlStateManager.func_179114_b(pitch, 1.0F, 0.0F, 0.0F);
      GlStateManager.func_179152_a(-pixels, -pixels, pixels);

      try {
         GlStateManager.func_179094_E();
         GlStateManager.func_179109_b(1.6F, 1.6F, 0.0F);
         drawGlyphs(f, l3, scheme, position, alpha * 0.45F, rainbowPhase, 1.0F, true);
         GlStateManager.func_179121_F();
         if (l3.glow && alpha > 0.02F) {
            GlStateManager.func_179120_a(770, 1, 1, 0);
            drawGlyphs(f, l3, scheme, position, alpha * 0.22F, rainbowPhase, 1.12F, false);
            GlStateManager.func_179120_a(770, 771, 1, 0);
         }

         drawGlyphs(f, l3, scheme, position, alpha, rainbowPhase, 1.0F, false);
         if (l3.translation) {
            drawTranslation(f, scheme, alpha, position);
         }
      } finally {
         GlStateManager.func_179121_F();
      }
   }

   private static void drawGlyphs(
      WorldLyrics.Floating f, MusicManager.Lyrics3DSettings l3, Scheme scheme, long position, float alpha, float rainbowPhase, float spread, boolean shadow
   ) {
      Typeface.Style style = style();
      long elapsed = position - f.line.timeMs;
      long frame = System.currentTimeMillis() * 8L / 1000L;
      float amount = l3.wiggle ? 1.0F : 0.0F;

      for (WorldLyrics.Glyph g : f.glyphs) {
         long appear;
         float sung;
         if (g.word >= 0) {
            LyricWord word = f.line.words.get(g.word);
            appear = word.startMs - f.line.timeMs;
            sung = word.progress(position);
         } else {
            appear = g.appearMs;
            sung = f.line.progress(position);
         }

         long t = elapsed - appear;
         if (t >= 0L) {
            float appearK = Material.clamp((float)t / 160.0F, 0.0F, 1.0F);
            appearK = appearK * appearK * (3.0F - 2.0F * appearK);
            float pop = l3.wordPop && g.word >= 0 ? 1.0F + 0.55F * (1.0F - Material.clamp((float)t / 160.0F, 0.0F, 1.0F)) : 1.0F;
            float a = appearK * alpha;
            if (!(a <= 0.02F)) {
               float jitterX = 0.0F;
               float jitterY = 0.0F;
               if (amount > 0.001F) {
                  jitterX = hash(g.index, frame, 2) * 0.8F * amount;
                  jitterY = hash(g.index, frame, 3) * 1.6F * amount;
               }

               float lift = (1.0F - appearK) * 5.0F;
               int color = shadow ? Material.withAlpha(0, a) : color(scheme, g, f, sung, a, rainbowPhase);
               float centerX = g.x + g.width * 0.5F;
               float centerY = g.y + 20.0F;
               GlStateManager.func_179094_E();
               GlStateManager.func_179109_b(centerX + jitterX, centerY + jitterY - lift, 0.0F);
               if (spread != 1.0F) {
                  GlStateManager.func_179152_a(spread, spread, 1.0F);
               }

               GlStateManager.func_179152_a(pop, pop, 1.0F);
               GlStateManager.func_179109_b(-centerX, -centerY, 0.0F);
               GlStateManager.func_179094_E();
               GlStateManager.func_179109_b(g.x, g.y, 0.0F);
               GlStateManager.func_179152_a(style.scale(), style.scale(), 1.0F);
               style.draw(g.text, color);
               GlStateManager.func_179121_F();
               GlStateManager.func_179121_F();
            }
         }
      }
   }

   private static void drawTranslation(WorldLyrics.Floating f, Scheme scheme, float alpha, long position) {
      if (!f.translation.isEmpty()) {
         Typeface.Style style = translationStyle();
         long elapsed = position - f.line.timeMs;
         float appear = Material.clamp((float)elapsed / 400.0F, 0.0F, 1.0F);
         appear = appear * appear * (3.0F - 2.0F * appear);
         float a = alpha * appear;
         if (!(a <= 0.02F)) {
            int base = Material.withAlpha(-1, a * 0.75F);
            float y = f.rowsHeight * 0.5F + 8.0F;

            for (String row : f.translation) {
               float width = style.width(row);
               GlStateManager.func_179094_E();
               GlStateManager.func_179109_b(-width * 0.5F, y, 0.0F);
               GlStateManager.func_179152_a(style.scale(), style.scale(), 1.0F);
               style.draw(row, base);
               GlStateManager.func_179121_F();
               y += 28.800001F;
            }
         }
      }
   }

   private static int color(Scheme scheme, WorldLyrics.Glyph g, WorldLyrics.Floating f, float sung, float alpha, float rainbowPhase) {
      if (f.rainbow) {
         return rainbow(g.index, f.glyphs.size(), alpha, rainbowPhase);
      }

      int ink = -1;
      int rgb = Material.mix(ink, Material.mix(scheme.primary, ink, 0.25F), Material.clamp(sung, 0.0F, 1.0F));
      float a = alpha * (0.34F + 0.66F * Material.clamp(sung, 0.0F, 1.0F));
      return Material.withAlpha(rgb, a);
   }

   private static int rainbow(int index, int total, float alpha, float phase) {
      float u = total <= 1 ? 0.5F : (float)index / (total - 1);
      float hue = (u * 0.6F + phase) % 1.0F;
      int rgb = Color.HSBtoRGB(hue, 0.55F, 1.0F) & 16777215;
      return Material.withAlpha(rgb, alpha);
   }

   private static float hash(int index, long frame, int salt) {
      long h = index * -7046029254386353131L ^ frame * -4658895280553007687L ^ salt * -7723592293110705685L;
      h ^= h >>> 33;
      h *= -49064778989728563L;
      h ^= h >>> 33;
      return (int)(h & 65535L) / 32768.0F - 1.0F;
   }

   private static Typeface.Style style() {
      if (!stylesTried) {
         stylesTried = true;
         TtfFont font = TtfFont.load("/assets/clickgui/font/misans-medium.ttf", 32.0F, 1.0F, 4096);
         if (font != null) {
            style = Typeface.fromFont(font, 32.0F, 40.0F);
         }
      }

      return style != null ? style : MusicTypeface.HEADLINE;
   }

   private static Typeface.Style translationStyle() {
      if (translationStyle == null) {
         translationStyle = Typeface.fromFont(style().font(), 23.04F, 28.800001F);
      }

      return translationStyle;
   }

   private static List<String> wrap(String text, float maxWidth) {
      Typeface.Style style = style();
      List<String> rows = new ArrayList<>();
      if (text != null && !text.isEmpty()) {
         StringBuilder current = new StringBuilder();

         for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            current.append(c);
            if (style.width(current.toString()) > maxWidth && current.length() > 1) {
               int space = current.lastIndexOf(" ");
               int cut = space > 0 ? space : current.length() - 1;
               rows.add(current.substring(0, cut));
               String rest = current.substring(cut);
               current.setLength(0);
               current.append(rest);
               if (rows.size() >= 3) {
                  break;
               }
            }
         }

         if (current.length() > 0) {
            rows.add(current.toString());
         }

         return rows;
      } else {
         return rows;
      }
   }

   private static final class Floating {
      final LyricLine line;
      final List<WorldLyrics.Glyph> glyphs = new ArrayList<>();
      final List<String> translation = new ArrayList<>();
      final float spreadYaw;
      final float spreadPitch;
      final float rowsHeight;
      final boolean rainbow;
      long fadeStart;
      double x;
      double y;
      double z;
      boolean placed;

      Floating(LyricLine line, MusicManager.Lyrics3DSettings l3) {
         this.line = line;
         float spread = l3.spread;
         this.spreadYaw = (WorldLyrics.RANDOM.nextFloat() * 2.0F - 1.0F) * spread;
         this.spreadPitch = (WorldLyrics.RANDOM.nextFloat() * 2.0F - 1.0F) * spread * 0.35F;
         this.rainbow = l3.rainbow;
         this.rowsHeight = this.layout();
         if (l3.translation) {
            String extra = line.translation.isEmpty() ? line.romanisation : line.translation;
            if (!extra.isEmpty()) {
               this.translation.addAll(WorldLyrics.wrap(extra, 529.0F));
            }
         }
      }

      private float layout() {
         Typeface.Style style = WorldLyrics.style();
         String text = this.line.text;
         int[] wordOf = new int[text.length()];
         Arrays.fill(wordOf, -1);
         int cursor = 0;

         for (int w = 0; w < this.line.words.size() && cursor < text.length(); w++) {
            String word = this.line.words.get(w).text;

            while (cursor < text.length() && Character.isWhitespace(text.charAt(cursor))) {
               cursor++;
            }

            for (int k = 0; k < word.length() && cursor < text.length(); k++) {
               wordOf[cursor++] = w;
            }
         }

         List<String> rows = WorldLyrics.wrap(text, 460.0F);
         List<Integer> starts = new ArrayList<>();
         int start = 0;

         for (String row : rows) {
            starts.add(start);
            start += row.length();
         }

         int total = 0;

         for (String row : rows) {
            total += row.length();
         }

         long duration = Math.max(400L, this.line.endMs - this.line.timeMs);
         long reveal = Math.min(Math.max(250L, total * 55L), (long)(duration * 0.6));
         float top = -(rows.size() * 40.0F) / 2.0F;
         int index = 0;

         for (int r = 0; r < rows.size(); r++) {
            String row = rows.get(r);
            float width = style.width(row);
            float x = -width * 0.5F;
            float y = top + r * 40.0F;
            int offset = starts.get(r);

            for (int i = 0; i < row.length(); i++) {
               char c = row.charAt(i);
               float advance = style.width(String.valueOf(c));
               if (c != ' ') {
                  int global = offset + i;
                  int word = global < wordOf.length ? wordOf[global] : -1;
                  long appear = word >= 0
                     ? this.line.words.get(word).startMs - this.line.timeMs
                     : (total <= 1 ? 0L : (long)((float)index / Math.max(1, total - 1) * (float)reveal));
                  this.glyphs.add(new WorldLyrics.Glyph(c, x, y, advance, word, index, appear));
               }

               x += advance;
               index++;
            }
         }

         return rows.size() * 40.0F;
      }
   }

   private static final class Glyph {
      final String text;
      final float x;
      final float y;
      final float width;
      final int word;
      final int index;
      final long appearMs;

      Glyph(char c, float x, float y, float width, int word, int index, long appearMs) {
         this.text = String.valueOf(c);
         this.x = x;
         this.y = y;
         this.width = width;
         this.word = word;
         this.index = index;
         this.appearMs = appearMs;
      }
   }

   private static final class TextState implements AutoCloseable {
      private final int active = GL11.glGetInteger(34016);
      private final int matrixMode = GL11.glGetInteger(2976);
      private final int program = OpenGlHelper.field_148824_g ? GL11.glGetInteger(35725) : 0;
      private final int src = GL11.glGetInteger(32969);
      private final int dst = GL11.glGetInteger(32968);
      private final int srcAlpha = GL11.glGetInteger(32971);
      private final int dstAlpha = GL11.glGetInteger(32970);
      private final int[] textures = new int[Math.max(1, Math.min(32, GL11.glGetInteger(34018)))];
      private final boolean[] textured = new boolean[this.textures.length];
      private final FloatBuffer color = BufferUtils.createFloatBuffer(16);

      TextState() {
         GL11.glGetFloat(2816, this.color);
         GL11.glPushAttrib(1048575);

         for (int unit = 0; unit < this.textures.length; unit++) {
            OpenGlHelper.func_77473_a(OpenGlHelper.field_77478_a + unit);
            this.textures[unit] = GL11.glGetInteger(32873);
            this.textured[unit] = GL11.glIsEnabled(3553);
            if (unit != 0) {
               GL11.glDisable(3553);
            }
         }

         activeTexture(OpenGlHelper.field_77478_a);
         GL11.glMatrixMode(5890);
         GL11.glPushMatrix();
         GL11.glLoadIdentity();
         GL11.glMatrixMode(5888);
         GL11.glPushMatrix();
         Shader.unbind();
         GL11.glDisable(2912);
         GL11.glDisable(2896);
         GL11.glDisable(3008);
         GL11.glDisable(3058);
         GL11.glDisable(2884);
         GL11.glEnable(3553);
         GL11.glEnable(3042);
         GL11.glDepthMask(false);
         OpenGlHelper.func_148821_a(770, 771, 1, 0);
         GL11.glTexEnvi(8960, 8704, 8448);
         GL11.glBindTexture(3553, 0);
         GlStateManager.func_179144_i(0);
      }

      @Override
      public void close() {
         GL11.glMatrixMode(5888);
         GL11.glPopMatrix();
         activeTexture(OpenGlHelper.field_77478_a);
         GL11.glMatrixMode(5890);
         GL11.glPopMatrix();
         GlStateManager.func_179120_a(this.src, this.dst, this.srcAlpha, this.dstAlpha);
         GlStateManager.func_179117_G();
         GlStateManager.func_179131_c(this.color.get(0), this.color.get(1), this.color.get(2), this.color.get(3));

         for (int unit = 0; unit < this.textures.length; unit++) {
            GlStateManager.func_179138_g(OpenGlHelper.field_77478_a + unit);
            GL11.glBindTexture(3553, this.textures[unit]);
            GlStateManager.func_179144_i(this.textures[unit]);
            GlStateManager.func_179090_x();
            if (this.textured[unit]) {
               GlStateManager.func_179098_w();
            }
         }

         GL11.glPopAttrib();
         if (OpenGlHelper.field_148824_g) {
            OpenGlHelper.func_153161_d(this.program);
         }

         activeTexture(this.active);
         GL11.glMatrixMode(this.matrixMode);
      }

      private static void activeTexture(int unit) {
         GlStateManager.func_179138_g(unit == OpenGlHelper.field_77478_a ? OpenGlHelper.field_77476_b : OpenGlHelper.field_77478_a);
         GlStateManager.func_179138_g(unit);
      }
   }
}
