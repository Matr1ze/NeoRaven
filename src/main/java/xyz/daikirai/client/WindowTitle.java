package xyz.daikirai.client;

import java.util.Random;
import org.lwjgl.opengl.Display;

public final class WindowTitle {
   private static final String PREFIX = "Neo";
   private static final String BODY = "Raven b2.6";
   private static final String RARE_BODY = "Raven u8963";
   private static final float RARE_CHANCE = 0.1F;
   private static final long CHAR_MS = 120L;
   private static final long HOLD_MS = 2000L;
   private static final long DELETE_MS = 60L;
   private static final long REAPPLY_MS = 1000L;
   private static final String CURSOR = "_";
   private static final Random RANDOM = new Random();
   private static long cycleStart;
   private static long lastApplied;
   private static String body = "Raven b2.6";
   private static String applied = "";

   private WindowTitle() {
   }

   public static void tick() {
      if (Display.isCreated()) {
         long now = System.currentTimeMillis();
         if (cycleStart == 0L) {
            startCycle(now);
         }

         long elapsed = now - cycleStart;
         int typed = visibleAt(elapsed);
         if (elapsed >= cycleLength()) {
            startCycle(now);
            typed = 0;
         }

         String text = "Neo" + body.substring(0, typed) + "_";
         if (!text.equals(applied) || now - lastApplied >= 1000L) {
            applied = text;
            lastApplied = now;
            Display.setTitle(text);
         }
      }
   }

   private static int visibleAt(long elapsed) {
      int length = body.length();
      long typeEnd = length * 120L;
      if (elapsed < typeEnd) {
         return (int)(elapsed / 120L);
      }

      long holdEnd = typeEnd + 2000L;
      if (elapsed < holdEnd) {
         return length;
      }

      long deleted = (elapsed - holdEnd) / 60L;
      return (int)Math.max(0L, length - deleted);
   }

   private static long cycleLength() {
      return body.length() * 120L + 2000L + body.length() * 60L;
   }

   private static void startCycle(long now) {
      cycleStart = now;
      body = bodyFor(RANDOM.nextFloat());
   }

   static String bodyFor(float roll) {
      return roll < 0.1F ? "Raven u8963" : "Raven b2.6";
   }

   static String currentBody() {
      return body;
   }
}
