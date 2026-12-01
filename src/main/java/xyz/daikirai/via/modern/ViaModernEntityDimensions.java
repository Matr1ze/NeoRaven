package xyz.daikirai.via.modern;

import com.viaversion.viabackwards.protocol.v26_3to26_2.Protocol26_3To26_2;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.entity.EntityTracker;
import com.viaversion.viaversion.api.minecraft.entities.EntityType;
import com.viaversion.viaversion.api.minecraft.entities.EntityTypes26_3;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.monster.EntitySkeleton;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.lang.ref.WeakReference;
import net.minecraft.world.World;

/** Dimensions verified against the exact official 26.3 EntityTypes registrations. */
public final class ViaModernEntityDimensions {
    /** Main-thread only; values deliberately do not retain their weak entity keys. */
    private static final Map<EntitySkeleton, Profile> SKELETONS = new WeakHashMap<EntitySkeleton, Profile>();
    private ViaModernEntityDimensions() { }

    /**
     * Read the original server type, before Via's replacement chain. A legacy
     * EntitySkeleton alone is not evidence of the actual server entity's shape.
     */
    public static int skeletonProfile(EntitySkeleton entity) {
        if (entity == null || entity.worldObj == null || !entity.worldObj.isRemote) return -1;
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.theWorld != entity.worldObj) return -1;
        Object identity = ViaHooks.nativeInteractionSessionIdentity(minecraft.thePlayer);
        if (!(identity instanceof UserConnection)) return -1;
        UserConnection connection = (UserConnection) identity;
        final World world = entity.worldObj;
        Profile cached = SKELETONS.get(entity);
        int entityId = entity.getEntityId();
        if (cached != null && cached.connection == connection && cached.entityId == entityId
                && cached.world.get() == world) return cached.value;
        final Profile pending = new Profile(connection, entityId, world);
        SKELETONS.put(entity, pending);
        // Via's entity tracker is an Int2ObjectOpenHashMap, owned by Netty. Never
        // read it from the render/tick thread, including during native spawning.
        try {
            connection.getChannel().eventLoop().execute(() -> {
                final int result = skeletonProfile(connection, entityId);
                minecraft.addScheduledTask(() -> {
                    if (SKELETONS.get(entity) != pending || entity.getEntityId() != entityId
                            || entity.worldObj != world || minecraft.theWorld != world
                            || world.getEntityByID(entityId) != entity
                            || ViaHooks.nativeInteractionSessionIdentity(minecraft.thePlayer) != connection) return;
                    pending.value = result;
                    synchronizeSkeleton(entity, result);
                });
            });
        } catch (RejectedExecutionException disconnected) {
            // A connection can close between the main-thread gate and dispatch.
        }
        return -1;
    }

    /** Netty event-loop only; the returned immutable profile crosses via the game task queue. */
    static int skeletonProfile(UserConnection connection, int entityId) {
        if (connection == null || !connection.getChannel().eventLoop().inEventLoop()
                || !ViaNativePlayerState.usesModernInteractionPackets(connection)) return -1;
        Protocol26_3To26_2 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol26_3To26_2.class);
        if (protocol == null) return -1;
        EntityTracker tracker = connection.getEntityTracker(protocol);
        return tracker == null ? -1 : skeletonProfile(tracker.entityType(entityId));
    }

    static int skeletonProfile(EntityType type) {
        if (type == EntityTypes26_3.WITHER_SKELETON) return 1;
        return type == EntityTypes26_3.SKELETON || type == EntityTypes26_3.STRAY
                || type == EntityTypes26_3.BOGGED || type == EntityTypes26_3.PARCHED ? 0 : -1;
    }

    public static float skeletonWidth(int profile) { return profile == 1 ? 0.7F : 0.6F; }
    public static float skeletonHeight(int profile) { return profile == 1 ? 2.4F : 1.99F; }

    /**
     * 1.8 setSize anchors a changed width at the old minimum corner. Recenter at
     * the existing server position as the modern dimensions do; never move it.
     */
    public static void synchronizeSkeleton(EntitySkeleton entity, int profile) {
        if (profile < 0) return;
        entity.width = skeletonWidth(profile);
        entity.height = skeletonHeight(profile);
        entity.setPosition(entity.posX, entity.posY, entity.posZ);
    }

    private static final class Profile {
        final UserConnection connection;
        final int entityId;
        final WeakReference<World> world;
        int value = -1;
        Profile(UserConnection connection, int entityId, World world) {
            this.connection = connection; this.entityId = entityId; this.world = new WeakReference<World>(world);
        }
    }
}
