package xyz.daikirai.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.util.ResourceLocation;
import xyz.daikirai.module.ClickGuiModule;

public final class Sounds {
   private static final Minecraft mc = Minecraft.func_71410_x();
   private static String name = "note.pling";
   private static final float[] args = new float[2];
   private static boolean queued;
   private static boolean suppressed;

   private Sounds() {
   }

   public static void queue(String s, float volume, float pitch) {
      if (Chat.inWorld()) {
         name = s;
         args[0] = volume;
         args[1] = pitch;
         queued = true;
      }
   }

   public static void flush() {
      if (queued) {
         queued = false;
         play(name, args[0], args[1]);
      }
   }

   public static void play(String s, float volume, float pitch) {
      mc.func_147118_V()
         .func_147682_a(
            new PositionedSoundRecord(
               new ResourceLocation(s),
               volume,
               pitch,
               (float)mc.field_71439_g.field_70165_t,
               (float)mc.field_71439_g.field_70163_u,
               (float)mc.field_71439_g.field_70161_v
            )
         );
   }

   public static void playUi(String id, float pitch) {
      try {
         if (mc.func_147118_V() == null) {
            return;
         }

         mc.func_147118_V().func_147682_a(PositionedSoundRecord.func_147674_a(new ResourceLocation(id), pitch));
      } catch (Throwable var3) {
      }
   }

   public static void toggle(boolean enabled) {
      if (!suppressed && ClickGuiModule.toggleSound()) {
         if (!playStyle(ClickGuiModule.soundStyle(), enabled)) {
            playUi("note.pling", enabled ? 1.85F : 1.45F);
         }
      }
   }

   public static void preview() {
      if (!suppressed && ClickGuiModule.toggleSound()) {
         if (!playStyle(ClickGuiModule.soundStyle(), true)) {
            playUi("note.pling", 1.85F);
         }
      }
   }

   private static boolean playStyle(int style, boolean enabled) {
      if (style == 1) {
         playUi("random.click", enabled ? 0.6F : 0.5F);
         return true;
      } else {
         String suffix = enabled ? "_on" : "_off";
         String set = style == 2 ? "smooth" : (style == 3 ? "celestial" : (style == 4 ? "nursultan" : null));
         return set != null && playSample("clickgui:toggle_" + set + suffix) ? true : playSample("clickgui:toggle" + suffix);
      }
   }

   private static boolean playSample(String id) {
      try {
         if (mc.func_147118_V() == null) {
            return false;
         }

         ResourceLocation location = new ResourceLocation(id);
         if (mc.func_147118_V().func_147680_a(location) == null) {
            return false;
         }

         mc.func_147118_V().func_147682_a(PositionedSoundRecord.func_147674_a(location, 1.0F));
         return true;
      } catch (Throwable ignored) {
         return false;
      }
   }

   public static void suppress(boolean value) {
      suppressed = value;
   }

   public static float random(float min, float max) {
      return (float)(min + (max - min) * Math.random());
   }
}
