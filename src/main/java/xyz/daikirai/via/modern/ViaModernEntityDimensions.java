package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v26_3to26_2.Protocol26_3To26_2;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.entity.EntityTracker;
import com.viaversion.viaversion.api.minecraft.entities.EntityType;
import com.viaversion.viaversion.api.minecraft.entities.EntityTypes26_3;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.RejectedExecutionException;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.world.World;

public final class ViaModernEntityDimensions {
   private static final Map<EntitySkeleton, ViaModernEntityDimensions.Profile> SKELETONS = new WeakHashMap<>();

   private ViaModernEntityDimensions() {
   }

   public static int skeletonProfile(EntitySkeleton entity) {
      if (entity != null && entity.field_70170_p != null && entity.field_70170_p.field_72995_K) {
         Minecraft minecraft = Minecraft.func_71410_x();
         if (minecraft.field_71441_e != entity.field_70170_p) {
            return -1;
         }

         Object identity = ViaHooks.nativeInteractionSessionIdentity(minecraft.field_71439_g);
         if (!(identity instanceof UserConnection)) {
            return -1;
         }

         UserConnection connection = (UserConnection)identity;
         World world = entity.field_70170_p;
         ViaModernEntityDimensions.Profile cached = SKELETONS.get(entity);
         int entityId = entity.func_145782_y();
         if (cached != null && cached.connection == connection && cached.entityId == entityId && cached.world.get() == world) {
            return cached.value;
         }

         ViaModernEntityDimensions.Profile pending = new ViaModernEntityDimensions.Profile(connection, entityId, world);
         SKELETONS.put(entity, pending);

         try {
            connection.getChannel()
               .eventLoop()
               .execute(
                  () -> {
                     int result = skeletonProfile(connection, entityId);
                     minecraft.func_152344_a(
                        () -> {
                           if (SKELETONS.get(entity) == pending
                              && entity.func_145782_y() == entityId
                              && entity.field_70170_p == world
                              && minecraft.field_71441_e == world
                              && world.func_73045_a(entityId) == entity
                              && ViaHooks.nativeInteractionSessionIdentity(minecraft.field_71439_g) == connection) {
                              pending.value = result;
                              synchronizeSkeleton(entity, result);
                           }
                        }
                     );
                  }
               );
         } catch (RejectedExecutionException var9) {
         }

         return -1;
      } else {
         return -1;
      }
   }

   static int skeletonProfile(UserConnection connection, int entityId) {
      if (connection != null && connection.getChannel().eventLoop().inEventLoop() && ViaNativePlayerState.usesModernInteractionPackets(connection)) {
         Protocol26_3To26_2 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol26_3To26_2.class);
         if (protocol == null) {
            return -1;
         }

         EntityTracker tracker = connection.getEntityTracker(protocol);
         return tracker == null ? -1 : skeletonProfile(tracker.entityType(entityId));
      } else {
         return -1;
      }
   }

   static int skeletonProfile(EntityType type) {
      if (type == EntityTypes26_3.WITHER_SKELETON) {
         return 1;
      } else {
         return type != EntityTypes26_3.SKELETON && type != EntityTypes26_3.STRAY && type != EntityTypes26_3.BOGGED && type != EntityTypes26_3.PARCHED ? -1 : 0;
      }
   }

   public static float skeletonWidth(int profile) {
      return profile == 1 ? 0.7F : 0.6F;
   }

   public static float skeletonHeight(int profile) {
      return profile == 1 ? 2.4F : 1.99F;
   }

   public static void synchronizeSkeleton(EntitySkeleton entity, int profile) {
      if (profile >= 0) {
         entity.field_70130_N = skeletonWidth(profile);
         entity.field_70131_O = skeletonHeight(profile);
         entity.func_70107_b(entity.field_70165_t, entity.field_70163_u, entity.field_70161_v);
      }
   }

   private static final class Profile {
      final UserConnection connection;
      final int entityId;
      final WeakReference<World> world;
      int value = -1;

      Profile(UserConnection connection, int entityId, World world) {
         this.connection = connection;
         this.entityId = entityId;
         this.world = new WeakReference<>(world);
      }
   }
}
