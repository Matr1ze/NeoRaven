package xyz.daikirai.script;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class ScriptUtil implements Defaults {
   public static final Logger LOGGER = LogManager.getLogger();

   private ScriptUtil() {
   }

   public static String stripNamespace(String string) {
      return string.replaceFirst("minecraft:", "");
   }

   public static <T extends Enum<T>> T enumByName(Class<T> clazz, String string) {
      Enum<?>[] values = clazz.getEnumConstants();

      for (Enum<?> e : values) {
         if (e.name().equals(string)) {
            return (T)e;
         }
      }

      return null;
   }

   public static Vec3 lookVec(float f, float f2) {
      float var6;
      float f3 = MathHelper.func_76134_b((var6 = f * (float) (-Math.PI / 180.0)) - (float) Math.PI);
      float f4 = MathHelper.func_76126_a(var6 - (float) Math.PI);
      float var7;
      float f5 = -MathHelper.func_76134_b(var7 = f2 * (float) (-Math.PI / 180.0));
      float f6 = MathHelper.func_76126_a(var7);
      return new Vec3(f4 * f5, f6, f3 * f5);
   }

   public static boolean inGame() {
      return mc.field_71439_g != null && mc.field_71441_e != null;
   }

   public static void dedupe(ArrayList arrayList) {
      HashSet hashSet = new HashSet(arrayList);
      arrayList.clear();
      arrayList.addAll(hashSet);
   }

   public static int randomInt(int n, int n2) {
      return (int)(Math.random() * (n2 - n + 1)) + n;
   }

   public static double round(double d, int n) {
      if (n == 0) {
         return Math.round(d);
      }

      double d2 = Math.pow(10.0, n);
      return Math.round(d * d2) / d2;
   }

   public static double randomDouble(double d, double d2) {
      return d + (d2 - d) * Math.random();
   }

   public static String jsonString(JsonObject jsonObject, String string) {
      try {
         return jsonObject.get(string).getAsString();
      } catch (Exception exception) {
         return "";
      }
   }
}
