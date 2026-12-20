package xyz.daikirai.gui.onyx.menu;

import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import javax.imageio.ImageIO;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.TextureUtil;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.client.ClientConfig;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.gui.onyx.render.UI;

public final class MenuBackground {
   private static final File FILE = new File(ClientConfig.DIR, "menu_background.txt");
   private static final float OVERSCAN = 1.12F;
   private static final float PARALLAX_X = 1.0F;
   private static final float PARALLAX_Y = 0.72F;
   private static final float FOLLOW_MS = 90.0F;
   private static MenuBackground.Style current = read();
   private static float targetX;
   private static float targetY;
   private static float followX;
   private static float followY;
   private static long followFrame;
   private static Shader mica;
   private static boolean micaTried;
   private static final Map<String, Integer> textures = new HashMap<>();
   private static final Map<String, Integer> averages = new HashMap<>();

   private MenuBackground() {
   }

   public static MenuBackground.Style[] styles() {
      List<MenuBackground.Style> list = new ArrayList<>();

      for (MenuBackground.Style style : MenuBackground.Style.values()) {
         if (!style.wallpaper() || MenuBackground.class.getResource(style.still.resource) != null) {
            list.add(style);
         }
      }

      return list.toArray(new MenuBackground.Style[list.size()]);
   }

   public static MenuBackground.Style current() {
      return current;
   }

   public static void select(MenuBackground.Style style) {
      if (style != null && style != current) {
         current = style;
         write(style);
         releaseExcept(style);
      }
   }

   public static boolean stillUploaded() {
      return current.wallpaper() && textures.containsKey(current.still.resource);
   }

   public static int averageColor() {
      if (current.wallpaper()) {
         Integer average = averages.get(current.still.resource);
         if (average != null) {
            return average;
         }
      }

      return Theme.accent();
   }

   private static void releaseExcept(MenuBackground.Style keep) {
      String wanted = keep.wallpaper() ? keep.still.resource : null;

      for (Entry<String, Integer> entry : new HashMap<>(textures).entrySet()) {
         if (!entry.getKey().equals(wanted)) {
            TextureUtil.func_147942_a(entry.getValue());
            textures.remove(entry.getKey());
         }
      }
   }

   public static void mouse(int mouseX, int mouseY, int width, int height) {
      targetX = width <= 0 ? 0.0F : Math.max(-1.0F, Math.min(1.0F, mouseX * 2.0F / width - 1.0F));
      targetY = height <= 0 ? 0.0F : Math.max(-1.0F, Math.min(1.0F, mouseY * 2.0F / height - 1.0F));
   }

   private static void follow() {
      long now = System.currentTimeMillis();
      float dt = followFrame == 0L ? 16.0F : Math.min(100.0F, (float)(now - followFrame));
      followFrame = now;
      float k = 1.0F - (float)Math.exp(-dt / 90.0F);
      followX = followX + (targetX - followX) * k;
      followY = followY + (targetY - followY) * k;
   }

   public static void draw(UI ui, int width, int height) {
      draw(ui, width, height, false);
   }

   public static void draw(UI ui, int width, int height, boolean light) {
      follow();
      drawInto(ui, current, 0.0F, 0.0F, width, height, light, System.currentTimeMillis(), true);
      if (current.wallpaper() && !light) {
         ui.rect(0.0F, 0.0F, width, height, 1073741824);
      }
   }

   public static void drawInto(UI ui, MenuBackground.Style style, float x, float y, float w, float h, boolean light, long timeMs) {
      drawInto(ui, style, x, y, w, h, light, timeMs, false);
   }

   private static void drawInto(UI ui, MenuBackground.Style style, float x, float y, float w, float h, boolean light, long timeMs, boolean parallax) {
      if (style != null && !(w <= 0.0F) && !(h <= 0.0F)) {
         ui.push();
         ui.translate(x, y);

         try {
            if (style.wallpaper()) {
               drawStill(style, ui, w, h, parallax);
            } else if (style != MenuBackground.Style.GRADIENT && !light) {
               shaderBackdrop(ui, w, h, parallax, false);
            } else {
               shaderBackdrop(ui, w, h, parallax, true);
            }
         } finally {
            ui.pop();
         }
      }
   }

   private static int texture(MenuBackground.Still still) {
      Integer id = textures.get(still.resource);
      if (id != null) {
         return id;
      }

      InputStream in = MenuBackground.class.getResourceAsStream(still.resource);
      if (in == null) {
         return -1;
      }

      try {
         BufferedImage image = ImageIO.read(in);
         if (image == null) {
            return -1;
         }

         averages.put(still.resource, average(image));
         int uploaded = TextureUtil.func_110989_a(TextureUtil.func_110996_a(), image, false, false);
         if (uploaded > 0) {
            textures.put(still.resource, uploaded);
         }

         return uploaded;
      } catch (Exception e) {
         return -1;
      } finally {
         try {
            in.close();
         } catch (Exception var15) {
         }
      }
   }

   private static int average(BufferedImage image) {
      long r = 0L;
      long g = 0L;
      long b = 0L;
      int count = 0;
      int stepX = Math.max(1, image.getWidth() / 32);
      int stepY = Math.max(1, image.getHeight() / 18);

      for (int y = 0; y < image.getHeight(); y += stepY) {
         for (int x = 0; x < image.getWidth(); x += stepX) {
            int rgb = image.getRGB(x, y);
            r += rgb >> 16 & 0xFF;
            g += rgb >> 8 & 0xFF;
            b += rgb & 0xFF;
            count++;
         }
      }

      return count == 0 ? -8355712 : 0xFF000000 | (int)(r / count) << 16 | (int)(g / count) << 8 | (int)(b / count);
   }

   private static void shaderBackdrop(UI ui, float w, float h, boolean parallax, boolean gradient) {
      float dx = 0.0F;
      float dy = 0.0F;
      if (parallax) {
         float over = 0.060000002F;
         dx = followX * w * over * 1.0F;
         dy = followY * h * over * 0.72F;
         ui.translate(-0.060000002F * w + dx, -0.060000002F * h + dy);
      }

      float dw = w * (parallax ? 1.12F : 1.0F);
      float dh = h * (parallax ? 1.12F : 1.0F);
      if (gradient) {
         AndroidWallpaper.draw(ui, Math.round(dw), Math.round(dh));
      } else {
         MenuBackdrop.draw(ui, Math.round(dw), Math.round(dh));
      }
   }

   private static void drawStill(MenuBackground.Style style, UI ui, float w, float h, boolean parallax) {
      drawStill(style, ui, w, h, parallax, false);
   }

   public static void drawRawInto(UI ui, MenuBackground.Style style, float w, float h) {
      if (style != null && style.wallpaper()) {
         drawStill(style, ui, w, h, false, true);
      } else {
         drawInto(ui, style, 0.0F, 0.0F, w, h, true, System.currentTimeMillis());
      }
   }

   private static void drawStill(MenuBackground.Style style, UI ui, float w, float h, boolean parallax, boolean raw) {
      MenuBackground.Still still = style.still;
      int id = texture(still);
      if (id > 0) {
         float u0 = 0.0F;
         float u1 = 1.0F;
         float v0 = 0.0F;
         float v1 = 1.0F;
         float imageAspect = 1.7777778F;
         float rectAspect = w / h;
         if (rectAspect > imageAspect) {
            float visible = imageAspect / rectAspect;
            v0 = (1.0F - visible) * 0.5F;
            v1 = v0 + visible;
         } else {
            float visible = rectAspect / imageAspect;
            u0 = (1.0F - visible) * 0.5F;
            u1 = u0 + visible;
         }

         if (parallax) {
            float cx = (u0 + u1) * 0.5F;
            float cy = (v0 + v1) * 0.5F;
            float halfW = (u1 - u0) * 0.5F / 1.12F;
            float halfH = (v1 - v0) * 0.5F / 1.12F;
            float marginU = (u1 - u0) * 0.5F - halfW;
            float marginV = (v1 - v0) * 0.5F - halfH;
            cx += followX * marginU * 1.0F;
            cy += followY * marginV * 0.72F;
            u0 = cx - halfW;
            u1 = cx + halfW;
            v0 = cy - halfH;
            v1 = cy + halfH;
         }

         int mode = raw ? 0 : MenuTheme.blurMode();
         if (mode == 2 && parallax) {
            drawQuad(id, u0, v0, u1, v1, w, h);
            Blur.prepare();
            Scheme scheme = Theme.scheme();
            ui.frost(0.0F, 0.0F, w, h, 0.0F, scheme.surface, 0.55F);
         } else if (mode != 0 && mica()) {
            drawMica(id, u0, v0, u1, v1, w, h);
         } else {
            drawQuad(id, u0, v0, u1, v1, w, h);
         }
      }
   }

   private static void drawQuad(int id, float u0, float v0, float u1, float v1, float w, float h) {
      GlStateManager.func_179098_w();
      GlStateManager.func_179147_l();
      GlStateManager.func_179120_a(770, 771, 1, 0);
      GlStateManager.func_179144_i(id);
      GL11.glTexParameteri(3553, 10241, 9729);
      GL11.glTexParameteri(3553, 10240, 9729);
      GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
      GL11.glBegin(7);
      GL11.glTexCoord2f(u0, v0);
      GL11.glVertex2f(0.0F, 0.0F);
      GL11.glTexCoord2f(u0, v1);
      GL11.glVertex2f(0.0F, h);
      GL11.glTexCoord2f(u1, v1);
      GL11.glVertex2f(w, h);
      GL11.glTexCoord2f(u1, v0);
      GL11.glVertex2f(w, 0.0F);
      GL11.glEnd();
      GlStateManager.func_179090_x();
      GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
   }

   private static boolean mica() {
      if (!micaTried) {
         micaTried = true;
         mica = Shader.load("menu_mica");
      }

      return mica != null && mica.valid();
   }

   private static void drawMica(int id, float u0, float v0, float u1, float v1, float w, float h) {
      Scheme scheme = Theme.scheme();
      int tint = MenuTheme.dark() ? scheme.surface : scheme.surfaceBright;
      mica.use();
      mica.uniform1i("Sampler0", 0);
      mica.uniform2f("uTexel", 5.2083336E-4F, 9.259259E-4F);
      mica.uniform1f("uRadius", 38.0F);
      mica.uniform3f("uTint", (tint >> 16 & 0xFF) / 255.0F, (tint >> 8 & 0xFF) / 255.0F, (tint & 0xFF) / 255.0F);
      mica.uniform1f("uTintAmount", MenuTheme.dark() ? 0.4F : 0.3F);
      mica.uniform1f("uDesaturate", 0.22F);
      GlStateManager.func_179098_w();
      GlStateManager.func_179147_l();
      GlStateManager.func_179120_a(770, 771, 1, 0);
      GlStateManager.func_179144_i(id);
      GL11.glTexParameteri(3553, 10241, 9729);
      GL11.glTexParameteri(3553, 10240, 9729);
      GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
      GL11.glBegin(7);
      GL11.glTexCoord2f(u0, v0);
      GL11.glVertex2f(0.0F, 0.0F);
      GL11.glTexCoord2f(u0, v1);
      GL11.glVertex2f(0.0F, h);
      GL11.glTexCoord2f(u1, v1);
      GL11.glVertex2f(w, h);
      GL11.glTexCoord2f(u1, v0);
      GL11.glVertex2f(w, 0.0F);
      GL11.glEnd();
      Shader.unbind();
      GlStateManager.func_179090_x();
      GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
   }

   public static String label(MenuBackground.Style style) {
      return style.label;
   }

   public static String hint(MenuBackground.Style style) {
      return style.hint;
   }

   private static MenuBackground.Style read() {
      try {
         if (FILE.isFile()) {
            BufferedReader reader = new BufferedReader(new FileReader(FILE));

            try {
               String line = reader.readLine();
               if (line != null) {
                  String value = line.trim().toLowerCase(Locale.ROOT);

                  for (MenuBackground.Style style : MenuBackground.Style.values()) {
                     if (style.name().toLowerCase(Locale.ROOT).equals(value)) {
                        return style;
                     }
                  }
               }
            } finally {
               reader.close();
            }
         }
      } catch (Exception var12) {
      }

      return MenuBackground.Style.RAINY;
   }

   private static void write(MenuBackground.Style style) {
      try {
         File parent = FILE.getParentFile();
         if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            return;
         }

         FileWriter writer = new FileWriter(FILE, false);

         try {
            writer.write(style.name() + "\n");
         } finally {
            writer.close();
         }
      } catch (Exception var7) {
      }
   }

   private static final class Still {
      final String resource;

      Still(String resource) {
         this.resource = resource;
      }
   }

   public enum Style {
      CLOUDS("Onyx clouds", "Theme coloured cloud shader", null),
      GRADIENT("Android gradient", "Flat wallpaper in the accent colour", null),
      CYRENE("Cyrene", "Wallpaper Engine scene, 1920x1080 still", new MenuBackground.Still("/assets/clickgui/textures/menu/cyrene.png")),
      RAINY("Rainy Day", "Wallpaper Engine scene, 1920x1080 still", new MenuBackground.Still("/assets/clickgui/textures/menu/rainy.png"));

      final String label;
      final String hint;
      final MenuBackground.Still still;

      Style(String label, String hint, MenuBackground.Still still) {
         this.label = label;
         this.hint = hint;
         this.still = still;
      }

      boolean wallpaper() {
         return this.still != null;
      }
   }
}
