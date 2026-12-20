package xyz.daikirai.render;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

public final class HaloSprites {
   private static final String ROOT = "/assets/clickgui/halo/";
   private static final Map<String, List<Integer>> CACHE = new HashMap<>();
   public static final double LAYER_SPACING = 0.08;
   public static final double LAYER_SPACING_NARROW = 0.06;

   private HaloSprites() {
   }

   public static List<Integer> layers(String style) {
      List<Integer> cached = CACHE.get(style);
      if (cached != null) {
         return cached;
      }

      List<Integer> textures = new ArrayList<>();

      for (int layer = 0; layer < 3; layer++) {
         String resource = "/assets/clickgui/halo/" + style + "/layer" + layer + ".png";
         if (HaloSprites.class.getResource(resource) == null) {
            break;
         }

         int texture = load(resource);
         if (texture <= 0) {
            break;
         }

         textures.add(texture);
      }

      CACHE.put(style, textures);
      return textures;
   }

   private static int load(String resource) {
      try (InputStream in = HaloSprites.class.getResourceAsStream(resource)) {
         if (in == null) {
            System.err.println("[halo] missing sprite " + resource);
            return 0;
         }

         BufferedImage image = ImageIO.read(in);
         if (image == null) {
            return 0;
         }

         DynamicTexture texture = new DynamicTexture(image);
         Minecraft.func_71410_x()
            .func_110434_K()
            .func_110579_a(new ResourceLocation("clickgui", "halo/" + resource.substring("/assets/clickgui/halo/".length())), texture);
         int id = texture.func_110552_b();
         GlStateManager.func_179144_i(id);
         GL11.glTexParameteri(3553, 10241, 9729);
         GL11.glTexParameteri(3553, 10240, 9729);
         GL11.glTexParameteri(3553, 10242, 10496);
         GL11.glTexParameteri(3553, 10243, 10496);
         GlStateManager.func_179144_i(0);
         return id;
      } catch (Throwable t) {
         System.err.println("[halo] sprite failed: " + resource + " - " + t);
         return 0;
      }
   }
}
