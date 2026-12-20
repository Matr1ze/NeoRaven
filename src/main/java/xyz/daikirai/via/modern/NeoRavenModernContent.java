package xyz.daikirai.via.modern;

import net.minecraftforge.common.MinecraftForge;

public final class NeoRavenModernContent {
   private static boolean registered;

   private NeoRavenModernContent() {
   }

   public static synchronized void register() {
      if (!registered) {
         ViaModernBlocks.register();
         ViaTotemContent.register();
         ViaModernItemModels.registerModelVariants();
         MinecraftForge.EVENT_BUS.register(new ViaModernParticleTextures());
         registered = true;
      }
   }
}
