package xyz.daikirai.client;

import java.io.File;

public final class FirstRun {
   private static final File CONFIG_DIR = new File(ClientConfig.DIR);
   private static boolean firstLaunch;
   private static boolean pending;

   public static void capture() {
      firstLaunch = !CONFIG_DIR.isDirectory();
      pending = firstLaunch;
      System.out.println("[onyx] first launch: " + firstLaunch + " (" + CONFIG_DIR + ")");
   }

   public static boolean isFirstLaunch() {
      return firstLaunch;
   }

   public static boolean pending() {
      return pending;
   }

   public static void dismissed() {
      pending = false;
      System.out.println("[NeoRaven] First-run setup completed");
   }
}
