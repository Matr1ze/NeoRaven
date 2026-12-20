package xyz.daikirai.via.modern;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

final class ViaRenderUpdateQueue {
   private final Map<Long, Integer> columns = new LinkedHashMap<>();

   void add(int x1, int y1, int z1, int x2, int y2, int z2) {
      y1 = Math.max(0, y1);
      y2 = Math.min(255, y2);
      if (x1 <= x2 && y1 <= y2 && z1 <= z2) {
         int mask = (1 << (y2 >> 4) + 1) - 1 & ~((1 << (y1 >> 4)) - 1);

         for (int x = x1 >> 4; x <= x2 >> 4; x++) {
            for (int z = z1 >> 4; z <= z2 >> 4; z++) {
               long key = (long)x << 32 | z & 4294967295L;
               Integer previous = this.columns.get(key);
               this.columns.put(key, (previous == null ? 0 : previous) | mask);
            }
         }
      }
   }

   List<int[]> drain(int maxRanges) {
      if (maxRanges <= 0 || this.columns.isEmpty()) {
         return new ArrayList<>(0);
      }

      List<int[]> result = new ArrayList<>(Math.min(this.columns.size(), maxRanges));
      Iterator<Entry<Long, Integer>> entries = this.columns.entrySet().iterator();

      while (entries.hasNext() && result.size() < maxRanges) {
         Entry<Long, Integer> entry = entries.next();
         int x = (int)(entry.getKey() >> 32);
         int z = (int)entry.getKey().longValue();
         int remaining = entry.getValue();
         int y = 0;

         while (y < 16 && result.size() < maxRanges) {
            if ((remaining & 1 << y) == 0) {
               y++;
               continue;
            }

            int start = y;

            while (y + 1 < 16 && (remaining & 1 << y + 1) != 0) {
               y++;
            }

            int end = y++;
            result.add(new int[]{x << 4, start << 4, z << 4, (x << 4) + 15, (end << 4) + 15, (z << 4) + 15});
            int width = end - start + 1;
            int consumed = (1 << width) - 1 << start;
            remaining &= ~consumed;
         }

         if (remaining == 0) {
            entries.remove();
            continue;
         }

         entry.setValue(remaining);
      }

      return result;
   }

   List<int[]> drain() {
      return this.drain(Integer.MAX_VALUE);
   }

   void clear() {
      this.columns.clear();
   }
}
