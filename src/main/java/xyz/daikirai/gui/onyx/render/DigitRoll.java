package xyz.daikirai.gui.onyx.render;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class DigitRoll {
   public static final long DURATION = 500L;
   public static final long CARRY_LAG = 133L;
   public static final double POSITION_SCALE = 0.22;
   private static final double[] OLD_ALPHA = new double[]{1.0, 0.87, 0.49, 0.19, 0.03, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0};
   private static final double[] NEW_ALPHA = new double[]{0.0, 0.01, 0.06, 0.27, 0.51, 0.71, 0.81, 0.9, 0.93, 0.95, 0.98, 1.0, 1.0, 1.0, 1.0, 1.0};
   private static final double[] BLUR = new double[]{0.16, 1.1, 4.0, 5.1, 3.6, 2.4, 1.55, 0.55, 0.16, 0.16, 0.16, 0.16, 0.16, 0.16, 0.16, 0.16};
   private static final double[] SCALE = new double[]{1.0, 1.0, 0.9, 0.9, 0.9, 0.9, 0.95, 0.95, 0.95, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0};
   private static final double[] OLD_Y = new double[]{0.0, 8.0, 38.0, 40.0, 42.0, 44.0, 46.0, 48.0, 50.0, 52.0, 54.0, 56.0, 58.0, 60.0, 62.0, 64.0};
   private static final double[] NEW_Y = new double[]{-40.0, -40.0, -38.0, -32.0, -22.0, -4.0, 9.0, 17.0, 17.5, 15.5, 12.0, 7.5, 4.0, 2.0, 0.5, 0.0};
   private final Map<Long, DigitRoll.Digit> digits = new LinkedHashMap<>();
   private final List<DigitRoll.Run> runs = new ArrayList<>();
   private String text = "";
   private String format = "";
   private long seen;
   private boolean initialized;

   public String text() {
      return this.text;
   }

   public List<DigitRoll.Run> runs() {
      return this.runs;
   }

   public Iterable<DigitRoll.Digit> digits() {
      return this.digits.values();
   }

   public DigitRoll.Digit digit(int run, int place) {
      return this.digits.get(key(run, place));
   }

   private static long key(int run, int place) {
      return (long)run << 32 | place;
   }

   private static boolean numeric(char c) {
      return c >= '0' && c <= '9';
   }

   public void clear() {
      this.initialized = false;
      this.digits.clear();
      this.runs.clear();
      this.text = this.format = "";
      this.seen = 0L;
   }

   public void update(String value, long now) {
      value = value == null ? "" : value;
      if (this.initialized && value.equals(this.text) && now - this.seen <= 1000L) {
         this.seen = now;
      } else {
         List<DigitRoll.Run> next = new ArrayList<>();
         StringBuilder shape = new StringBuilder();
         int i = 0;

         while (i < value.length()) {
            if (!numeric(value.charAt(i))) {
               shape.append(value.charAt(i++));
            } else {
               int start = i;

               while (i < value.length() && numeric(value.charAt(i))) {
                  i++;
               }

               next.add(new DigitRoll.Run(start, i));
               shape.append('#');
            }
         }

         boolean reset = !this.initialized || !shape.toString().equals(this.format) || now - this.seen > 1000L || now < this.seen;
         if (reset) {
            this.digits.clear();
         }

         for (int index = 0; index < next.size(); index++) {
            DigitRoll.Run run = next.get(index);
            DigitRoll.Run previous = reset ? null : this.runs.get(index);
            int length = run.end - run.start;
            int oldLength = previous == null ? 0 : previous.end - previous.start;
            char tens = length > 1 ? value.charAt(run.end - 2) : ' ';
            char oldTens = oldLength > 1 ? this.text.charAt(previous.end - 2) : ' ';

            for (int place = 0; place < Math.max(length, oldLength); place++) {
               char target = place < length ? value.charAt(run.end - 1 - place) : ' ';
               long key = key(index, place);
               DigitRoll.Digit digit = this.digits.get(key);
               if (digit == null) {
                  digit = new DigitRoll.Digit(index, place, reset ? target : ' ');
                  this.digits.put(key, digit);
               }

               if (target != digit.to) {
                  digit.from = now < digit.started ? digit.from : digit.to;
                  digit.to = target;
                  digit.started = now + (place == 0 && tens != oldTens ? 133L : 0L);
               }
            }
         }

         this.digits.values().removeIf(d -> d.to == ' ' && !d.active(now));
         this.text = value;
         this.format = shape.toString();
         this.runs.clear();
         this.runs.addAll(next);
         this.seen = now;
         this.initialized = true;
      }
   }

   public boolean active(long now) {
      for (DigitRoll.Digit digit : this.digits.values()) {
         if (digit.active(now)) {
            return true;
         }
      }

      return false;
   }

   public static DigitRoll.Frame frame(double progress) {
      if (progress < 0.0) {
         return new DigitRoll.Frame(1.0, 0.0, 0.0, 1.0, 0.0, 0.0);
      } else {
         return progress >= 1.0
            ? new DigitRoll.Frame(0.0, 1.0, 0.0, 1.0, 0.0, 0.0)
            : new DigitRoll.Frame(
               clamp(sample(OLD_ALPHA, progress), 0.0, 1.0),
               clamp(sample(NEW_ALPHA, progress), 0.0, 1.0),
               Math.max(0.0, sample(BLUR, progress)),
               clamp(sample(SCALE, progress), 0.4, 1.1),
               sample(OLD_Y, progress) * 0.22,
               sample(NEW_Y, progress) * 0.22
            );
      }
   }

   private static double clamp(double value, double low, double high) {
      return Math.max(low, Math.min(high, value));
   }

   private static double sample(double[] values, double progress) {
      int n = values.length;
      double f = clamp(progress, 0.0, 1.0) * (n - 1);
      int i = Math.min(n - 2, (int)Math.floor(f));
      double t = f - i;
      double a = values[Math.max(0, i - 1)];
      double b = values[i];
      double c = values[i + 1];
      double d = values[Math.min(n - 1, i + 2)];
      return 0.5 * (2.0 * b + (-a + c) * t + (2.0 * a - 5.0 * b + 4.0 * c - d) * t * t + (-a + 3.0 * b - 3.0 * c + d) * t * t * t);
   }

   public static final class Digit {
      public final int run;
      public final int place;
      public char from;
      public char to;
      public long started;

      Digit(int run, int place, char value) {
         this.run = run;
         this.place = place;
         this.from = this.to = value;
      }

      public boolean active(long now) {
         return this.from != this.to && now < this.started + 500L;
      }

      public DigitRoll.Frame at(long now) {
         return DigitRoll.frame((now - this.started) / 500.0);
      }
   }

   public static final class Frame {
      public final double oldAlpha;
      public final double newAlpha;
      public final double blur;
      public final double scale;
      public final double oldY;
      public final double newY;

      Frame(double oldAlpha, double newAlpha, double blur, double scale, double oldY, double newY) {
         this.oldAlpha = oldAlpha;
         this.newAlpha = newAlpha;
         this.blur = blur;
         this.scale = scale;
         this.oldY = oldY;
         this.newY = newY;
      }
   }

   public static final class Run {
      public final int start;
      public final int end;

      Run(int start, int end) {
         this.start = start;
         this.end = end;
      }
   }
}
