package xyz.daikirai.music;

import java.util.ArrayList;
import java.util.List;

public final class LyricLine {
   public final long timeMs;
   public long endMs;
   public final String text;
   public String translation = "";
   public String romanisation = "";
   public final List<LyricWord> words;
   final boolean sourceWordTimings;

   public LyricLine(long timeMs, long endMs, String text, List<LyricWord> words) {
      this.timeMs = timeMs;
      this.endMs = Math.max(endMs, timeMs + 400L);
      this.text = text == null ? "" : text;
      this.sourceWordTimings = words != null && !words.isEmpty();
      this.words = words == null ? new ArrayList<>() : words;
   }

   public static LyricLine plain(long timeMs, String text) {
      return new LyricLine(timeMs, timeMs + 400L, text, new ArrayList<>());
   }

   public float progress(long positionMs) {
      long duration = Math.max(1L, this.endMs - this.timeMs);
      if (positionMs <= this.timeMs) {
         return 0.0F;
      } else {
         return positionMs >= this.endMs ? 1.0F : (float)(positionMs - this.timeMs) / (float)duration;
      }
   }

   public int activeWord(long positionMs) {
      for (int i = 0; i < this.words.size(); i++) {
         LyricWord word = this.words.get(i);
         if (positionMs < word.endMs) {
            return positionMs < word.startMs ? -1 : i;
         }
      }

      return this.words.isEmpty() ? -1 : this.words.size() - 1;
   }

   public boolean hasWords() {
      return !this.words.isEmpty();
   }
}
