package xyz.daikirai.gui.onyx.menu;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;

final class ProtocolCover extends AbstractTexture {
   private static final String ROOT = "/assets/clickgui/textures/menu/";
   private static final String[] NAMES = new String[]{"cover-189", "cover-1206"};
   private final String resource;

   private ProtocolCover(String resource) {
      this.resource = resource;
   }

   static ResourceLocation[][] register() {
      ResourceLocation[][] locations = new ResourceLocation[NAMES.length][2];

      for (int i = 0; i < NAMES.length; i++) {
         locations[i][0] = load("protocol/" + NAMES[i], "/assets/clickgui/textures/menu/" + NAMES[i] + ".png");
         locations[i][1] = load("protocol/" + NAMES[i] + "-frost", "/assets/clickgui/textures/menu/" + NAMES[i] + "-frost.png");
      }

      return locations;
   }

   private static ResourceLocation load(String path, String resource) {
      ResourceLocation location = new ResourceLocation("clickgui", path);
      if (Minecraft.func_71410_x().func_110434_K().func_110581_b(location) == null) {
         Minecraft.func_71410_x().func_110434_K().func_110579_a(location, new ProtocolCover(resource));
      }

      return location;
   }

   public void func_110551_a(IResourceManager manager) throws IOException {
      InputStream in = ProtocolCover.class.getResourceAsStream(this.resource);
      if (in == null) {
         throw new FileNotFoundException(this.resource);
      }

      try {
         TextureUtil.func_110989_a(this.func_110552_b(), TextureUtil.func_177053_a(in), false, false);
      } catch (IOException e) {
         throw e;
      } catch (Exception e) {
         throw new IOException(this.resource, e);
      } finally {
         try {
            in.close();
         } catch (IOException var11) {
         }
      }
   }
}
