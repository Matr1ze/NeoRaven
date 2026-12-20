package xyz.daikirai.via.modern;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.Map.Entry;
import net.minecraft.util.BlockPos;

public final class ViaModernStairConnections {
   private static final String[] SHAPES = new String[]{"straight", "inner_left", "inner_right", "outer_left", "outer_right"};
   private static final ViaModernStairConnections.Stair[] STATES = load();

   private ViaModernStairConnections() {
   }

   private static ViaModernStairConnections.Stair[] load() {
      try (InputStream in = ViaModernStairConnections.class.getResourceAsStream("/assets/boop/via/blockstates-26.3.json")) {
         if (in == null) {
            throw new IOException("Missing source-state identities");
         }

         JsonArray rows = new JsonParser().parse(new InputStreamReader(in, "UTF-8")).getAsJsonArray();
         ViaModernStairConnections.Stair[] states = new ViaModernStairConnections.Stair[rows.size()];
         Map<String, int[]> groups = new HashMap<>();

         for (int id = 0; id < rows.size(); id++) {
            if (!rows.get(id).isJsonNull()) {
               JsonArray row = rows.get(id).getAsJsonArray();
               String name = row.get(0).getAsString();
               if (name.endsWith("_stairs")) {
                  JsonObject props = row.get(1).getAsJsonObject();
                  if (props.has("facing") && props.has("half") && props.has("shape")) {
                     int facing = facing(props.get("facing").getAsString());
                     int shape = -1;

                     for (int i = 0; i < SHAPES.length; i++) {
                        if (SHAPES[i].equals(props.get("shape").getAsString())) {
                           shape = i;
                        }
                     }

                     if (facing >= 0 && shape >= 0) {
                        SortedMap<String, String> properties = new TreeMap<>();

                        for (Entry<String, JsonElement> e : props.entrySet()) {
                           if (!e.getKey().equals("shape")) {
                              properties.put(e.getKey(), e.getValue().getAsString());
                           }
                        }

                        String key = name + properties.toString();
                        int[] variants = groups.get(key);
                        if (variants == null) {
                           variants = new int[SHAPES.length];
                           Arrays.fill(variants, -1);
                           groups.put(key, variants);
                        }

                        variants[shape] = id;
                        states[id] = new ViaModernStairConnections.Stair(facing, "top".equals(props.get("half").getAsString()), variants);
                     }
                  }
               }
            }
         }

         return states;
      } catch (Exception failure) {
         ViaClient.LOGGER.error("Modern stair connections unavailable; retaining received shapes", failure);
         return new ViaModernStairConnections.Stair[0];
      }
   }

   private static int facing(String value) {
      return "north".equals(value) ? 0 : ("east".equals(value) ? 1 : ("south".equals(value) ? 2 : ("west".equals(value) ? 3 : -1)));
   }

   private static ViaModernStairConnections.Stair stair(int id) {
      return id >= 0 && id < STATES.length ? STATES[id] : null;
   }

   public static int state(BlockPos pos) {
      return resolve(ViaModernWorldProtocol.state(pos), pos);
   }

   public static int resolve(int source, BlockPos pos) {
      return pos != null && stair(source) != null
         ? resolve(
            source,
            ViaModernWorldProtocol.state(pos.func_177978_c()),
            ViaModernWorldProtocol.state(pos.func_177974_f()),
            ViaModernWorldProtocol.state(pos.func_177968_d()),
            ViaModernWorldProtocol.state(pos.func_177976_e())
         )
         : source;
   }

   static int resolve(int source, int north, int east, int south, int west) {
      ViaModernStairConnections.Stair own = stair(source);
      if (own == null) {
         return source;
      }

      if (north >= 0 && east >= 0 && south >= 0 && west >= 0 && north < STATES.length && east < STATES.length && south < STATES.length && west < STATES.length) {
         int shape = 0;
         ViaModernStairConnections.Stair front = stair(neighbour(own.facing, north, east, south, west));
         if (sameHalf(own, front) && (front.facing & 1) != (own.facing & 1) && canTake(own, neighbour(front.facing + 2 & 3, north, east, south, west))) {
            shape = front.facing == (own.facing + 3 & 3) ? 3 : 4;
         } else {
            ViaModernStairConnections.Stair back = stair(neighbour(own.facing + 2 & 3, north, east, south, west));
            if (sameHalf(own, back) && (back.facing & 1) != (own.facing & 1) && canTake(own, neighbour(back.facing, north, east, south, west))) {
               shape = back.facing == (own.facing + 3 & 3) ? 1 : 2;
            }
         }

         int resolved = own.variants[shape];
         return resolved < 0 ? source : resolved;
      } else {
         return source;
      }
   }

   private static boolean sameHalf(ViaModernStairConnections.Stair own, ViaModernStairConnections.Stair other) {
      return other != null && own.top == other.top;
   }

   private static boolean canTake(ViaModernStairConnections.Stair own, int neighbour) {
      ViaModernStairConnections.Stair other = stair(neighbour);
      return !sameHalf(own, other) || own.facing != other.facing;
   }

   private static int neighbour(int facing, int north, int east, int south, int west) {
      return facing == 0 ? north : (facing == 1 ? east : (facing == 2 ? south : west));
   }

   private static final class Stair {
      final int facing;
      final boolean top;
      final int[] variants;

      Stair(int facing, boolean top, int[] variants) {
         this.facing = facing;
         this.top = top;
         this.variants = variants;
      }
   }
}
