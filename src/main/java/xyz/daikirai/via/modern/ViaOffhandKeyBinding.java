package xyz.daikirai.via.modern;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.fml.client.registry.ClientRegistry;

public final class ViaOffhandKeyBinding {
   private static KeyBinding swap;

   private ViaOffhandKeyBinding() {
   }

   public static void tick() {
      Minecraft mc = Minecraft.func_71410_x();
      if (mc.field_71474_y != null) {
         if (swap == null) {
            swap = new KeyBinding("key.boop.swapOffhand", 33, "key.categories.inventory");
            ClientRegistry.registerKeyBinding(swap);
            File options = new File(mc.field_71412_D, "options.txt");
            if (options.isFile()) {
               String line;
               try (BufferedReader reader = new BufferedReader(new FileReader(options))) {
                  while ((line = reader.readLine()) != null) {
                     if (line.startsWith("key_key.boop.swapOffhand:")) {
                        swap.func_151462_b(Integer.parseInt(line.substring(line.indexOf(58) + 1)));
                        KeyBinding.func_74508_b();
                        break;
                     }
                  }
               } catch (IOException | NumberFormatException failure) {
                  ViaClient.LOGGER.warn("Could not read offhand key binding", failure);
               }
            }
         }

         while (swap.func_151468_f()) {
            if (mc.field_71462_r == null && mc.field_71439_g != null && mc.field_71441_e != null) {
               ViaOffhandBridge.swap(mc.field_71439_g);
            }
         }
      }
   }
}
