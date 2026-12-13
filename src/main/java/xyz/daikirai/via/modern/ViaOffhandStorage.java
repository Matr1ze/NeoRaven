package xyz.daikirai.via.modern;

import com.viaversion.viaversion.api.connection.StorableObject;
import java.util.concurrent.ConcurrentLinkedQueue;

/** Immutable messages crossing from Via's event loop to the native Minecraft thread. */
public final class ViaOffhandStorage implements StorableObject {
    static final int LOCAL_ITEM = 0, REMOTE_ITEM = 1, USE_FLAGS = 2, SWING = 3, FINISH = 4, RESET = 5, REMOVE = 6, COOLDOWN = 7, ELYTRA_FLAGS = 8;
    private static final int LIMIT = 4096;
    private final ConcurrentLinkedQueue<Update> updates = new ConcurrentLinkedQueue<Update>();
    private int size;

    synchronized void offer(int kind, int entityId, byte[] item, int value) {
        // A full queue indicates the native thread is stalled. Preserve the newest server state.
        while (size >= LIMIT) { if (updates.poll() != null) --size; else { size = 0; break; } }
        updates.offer(new Update(kind, entityId, item, value));
        ++size;
    }
    synchronized Update poll() { Update update = updates.poll(); if (update != null) --size; return update; }
    static final class Update {
        final int kind, entityId, value;
        final byte[] item;
        Update(int kind, int entityId, byte[] item, int value) { this.kind=kind; this.entityId=entityId; this.item=item; this.value=value; }
    }
}
