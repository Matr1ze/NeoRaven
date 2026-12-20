package xyz.daikirai.music;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;

public final class CoverCache {
   private static final int MAX_TEXTURES = 256;
   private static final int MAX_BYTES = 512;
   private static final int TIMEOUT_CONNECT = 8000;
   private static final int TIMEOUT_READ = 12000;
   private static final Map<String, ResourceLocation> TEXTURES = new LinkedHashMap<String, ResourceLocation>(16, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Entry<String, ResourceLocation> eldest) {
         if (this.size() > 256) {
            Minecraft.func_71410_x().func_110434_K().func_147645_c(eldest.getValue());
            return true;
         } else {
            return false;
         }
      }
   };
   private static final Set<String> IN_FLIGHT = new HashSet<>();
   private static final Set<String> FAILED = new HashSet<>();
   private static final Map<String, byte[]> READY = new ConcurrentHashMap<>();
   private static final Map<String, byte[]> BYTES = new LinkedHashMap<String, byte[]>(16, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Entry<String, byte[]> eldest) {
         return this.size() > 512;
      }
   };
   private static final Map<String, Integer> DOMINANT = new ConcurrentHashMap<>();
   private static final Map<String, Integer> ARTWORK = new ConcurrentHashMap<>();
   private static final Map<String, Integer> AVERAGE = new ConcurrentHashMap<>();
   private static final Map<String, BufferedImage> PENDING = new HashMap<>();
   private static final ExecutorService POOL = Executors.newFixedThreadPool(4, runnable -> {
      Thread thread = new Thread(runnable, "neoraven-covers");
      thread.setDaemon(true);
      return thread;
   });
   private static int counter;

   private CoverCache() {
   }

   public static ResourceLocation get(String url) {
      if (url != null && !url.isEmpty() && !FAILED.contains(url)) {
         ResourceLocation texture = TEXTURES.get(url);
         if (texture != null) {
            return texture;
         }

         byte[] bytes = READY.remove(url);
         if (bytes == null) {
            bytes = BYTES.get(url);
         }

         if (bytes != null) {
            texture = upload(url, bytes);
            if (texture != null) {
               return texture;
            }
         } else if (!IN_FLIGHT.contains(url)) {
            download(url);
         }

         return null;
      } else {
         return null;
      }
   }

   static byte[] encodedCover(String url) {
      return BYTES.get(url);
   }

   public static void tick() {
      if (!PENDING.isEmpty()) {
         List<String> done = new ArrayList<>();

         for (Entry<String, BufferedImage> entry : PENDING.entrySet()) {
            Minecraft.func_71410_x().func_110434_K().func_110579_a(location(entry.getKey()), new DynamicTexture(entry.getValue()));
            done.add(entry.getKey());
         }

         for (String url : done) {
            PENDING.remove(url);
         }
      }
   }

   private static ResourceLocation upload(String url, byte[] bytes) {
      try {
         BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
         if (image == null) {
            FAILED.add(url);
            return null;
         }

         Minecraft.func_71410_x().func_110434_K().func_110579_a(location(url), new DynamicTexture(image));
         ResourceLocation texture = location(url);
         TEXTURES.put(url, texture);
         BYTES.put(url, bytes);
         int dominant = computeDominant(image);
         ARTWORK.put(url, ArtworkColors.dominant(image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth())));
         AVERAGE.put(url, computeAverage(image));
         if (dominant != 0) {
            DOMINANT.put(url, dominant);
         }

         return texture;
      } catch (Throwable t) {
         FAILED.add(url);
         return null;
      }
   }

   private static ResourceLocation location(String url) {
      return new ResourceLocation("neoraven/cover/" + Integer.toHexString(url.hashCode()));
   }

   private static void download(String url) {
      IN_FLIGHT.add(url);
      POOL.execute(new Runnable() {
         @Override
         public void run() {
            HttpURLConnection connection = null;

            try {
               connection = (HttpURLConnection)new URL(url).openConnection();
               connection.setConnectTimeout(8000);
               connection.setReadTimeout(12000);
               connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)");
               connection.setRequestProperty("Referer", "https://music.163.com");
               InputStream in = connection.getInputStream();
               ByteArrayOutputStream buffer = new ByteArrayOutputStream();
               byte[] chunk = new byte[8192];

               int read;
               while ((read = in.read(chunk)) > 0) {
                  buffer.write(chunk, 0, read);
               }

               in.close();
               CoverCache.READY.put(url, buffer.toByteArray());
            } catch (Throwable t) {
               CoverCache.FAILED.add(url);
            } finally {
               if (connection != null) {
                  connection.disconnect();
               }

               CoverCache.IN_FLIGHT.remove(url);
            }
         }
      });
   }

   public static int resident() {
      return TEXTURES.size();
   }

   public static int dominant(String url) {
      if (url != null && !url.isEmpty()) {
         Integer value = DOMINANT.get(url);
         return value == null ? 0 : value;
      } else {
         return 0;
      }
   }

   public static int artworkColor(String url) {
      Integer color = url == null ? null : ARTWORK.get(url);
      return color == null ? 0 : color;
   }

   public static int average(String url) {
      if (url != null && !url.isEmpty()) {
         Integer value = AVERAGE.get(url);
         return value == null ? 0 : value;
      } else {
         return 0;
      }
   }

   private static int computeAverage(BufferedImage image) {
      long r = 0L;
      long g = 0L;
      long b = 0L;
      long count = 0L;
      int step = Math.max(1, Math.min(image.getWidth(), image.getHeight()) / 32);

      for (int y = 0; y < image.getHeight(); y += step) {
         for (int x = 0; x < image.getWidth(); x += step) {
            int pixel = image.getRGB(x, y);
            if (pixel >>> 24 >= 128) {
               r += pixel >> 16 & 0xFF;
               g += pixel >> 8 & 0xFF;
               b += pixel & 0xFF;
               count++;
            }
         }
      }

      return count == 0L ? 0 : 0xFF000000 | (int)(r / count) << 16 | (int)(g / count) << 8 | (int)(b / count);
   }

   private static int computeDominant(BufferedImage image) {
      try {
         int stepX = Math.max(1, image.getWidth() / 32);
         int stepY = Math.max(1, image.getHeight() / 32);
         double sin = 0.0;
         double cos = 0.0;
         double weight = 0.0;

         for (int y = 0; y < image.getHeight(); y += stepY) {
            for (int x = 0; x < image.getWidth(); x += stepX) {
               int rgb = image.getRGB(x, y);
               int r = rgb >> 16 & 0xFF;
               int g = rgb >> 8 & 0xFF;
               int b = rgb & 0xFF;
               float[] hsb = Color.RGBtoHSB(r, g, b, null);
               if (!(hsb[1] < 0.14F) && !(hsb[2] < 0.1F)) {
                  double w = hsb[1] * (0.35 + hsb[2]);
                  double angle = hsb[0] * Math.PI * 2.0;
                  sin += Math.sin(angle) * w;
                  cos += Math.cos(angle) * w;
                  weight += w;
               }
            }
         }

         if (weight < 0.75) {
            return 0;
         }

         double hue = Math.atan2(sin, cos) / (Math.PI * 2);
         if (hue < 0.0) {
            hue++;
         }

         int argb = Color.HSBtoRGB((float)hue, 0.62F, 0.78F);
         return 0xFF000000 | argb & 16777215;
      } catch (Throwable t) {
         return 0;
      }
   }

   public static synchronized int nextId() {
      return ++counter;
   }
}
