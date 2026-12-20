package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.api.data.MappedLegacyBlockItem;
import com.viaversion.viabackwards.api.rewriters.LegacyBlockItemRewriter;
import com.viaversion.viarewind.protocol.v1_9to1_8.Protocol1_9To1_8;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.libs.fastutil.ints.Int2ObjectMap;
import com.viaversion.viaversion.util.IdAndData;
import java.lang.reflect.Field;
import java.util.ArrayList;

public final class ViaModernPathMapping {
   private static final ThreadLocal<UserConnection> DECODING = new ThreadLocal<>();
   private static final IdAndData PATH = new IdAndData(60, 0);

   private ViaModernPathMapping() {
   }

   static void install() throws ReflectiveOperationException {
      Protocol1_9To1_8 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol1_9To1_8.class);
      if (protocol == null) {
         throw new IllegalStateException("Missing Rewind path rewriter");
      }

      Field field = LegacyBlockItemRewriter.class.getDeclaredField("blockReplacements");
      field.setAccessible(true);
      Int2ObjectMap<MappedLegacyBlockItem> mappings = (Int2ObjectMap<MappedLegacyBlockItem>)field.get(protocol.getItemRewriter());
      int found = 0;

      for (Integer key : new ArrayList<>(mappings.keySet())) {
         if (key >>> 16 == 208) {
            MappedLegacyBlockItem old = mappings.get(key.intValue());
            if (!(old instanceof ViaModernPathMapping.PathReplacement)) {
               mappings.put(key.intValue(), new ViaModernPathMapping.PathReplacement(old));
            }

            found++;
         }
      }

      if (found == 0) {
         throw new IllegalStateException("Missing original grass-path replacement");
      }
   }

   static UserConnection beginDecode(UserConnection connection) {
      UserConnection previous = DECODING.get();
      if (connection == null) {
         DECODING.remove();
      } else {
         DECODING.set(connection);
      }

      return previous;
   }

   static void endDecode(UserConnection previous) {
      if (previous == null) {
         DECODING.remove();
      } else {
         DECODING.set(previous);
      }
   }

   private static final class PathReplacement extends MappedLegacyBlockItem {
      private final MappedLegacyBlockItem original;

      PathReplacement(MappedLegacyBlockItem original) {
         super(original.getId(), original.getData(), null, MappedLegacyBlockItem.Type.BLOCK);
         this.original = original;
         if (original.hasBlockEntityHandler()) {
            this.setBlockEntityHandler(original.getBlockEntityHandler());
         }
      }

      @Override
      public String getName() {
         return this.original.getName();
      }

      @Override
      public IdAndData getBlock() {
         return ViaNativePlayerState.usesModernTerrainPhysics(ViaModernPathMapping.DECODING.get()) ? ViaModernPathMapping.PATH : this.original.getBlock();
      }
   }
}
