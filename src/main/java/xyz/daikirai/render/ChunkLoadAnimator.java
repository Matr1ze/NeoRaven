package xyz.daikirai.render;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.util.BlockPos;
import xyz.daikirai.module.render.ChunkAnimationModule;

/** Render-thread state, shared by every terrain layer and both vanilla render backends. */
public final class ChunkLoadAnimator {
    private static final Map<RenderChunk, Entry> ENTRIES = new WeakHashMap<>();
    private static Object world;
    private ChunkLoadAnimator() { }
    public static void clear() { ENTRIES.clear(); world = null; }

    /** Preserve already presented terrain across toggles instead of moving the whole scene. */
    public static void stopAnimations() {
        for (Entry entry : ENTRIES.values()) entry.done = true;
    }

    /** Called when a render section is recycled, not when blocks or lighting are rebuilt. */
    public static void positioned(RenderChunk chunk) {
        ENTRIES.remove(chunk);
        ChunkAnimationModule m = ChunkAnimationModule.instance;
        Minecraft mc = Minecraft.getMinecraft();
        if (m != null && m.isEnabled() && mc.thePlayer != null) {
            ENTRIES.put(chunk, new Entry(chunk.getPosition(), mc.thePlayer.posX, mc.thePlayer.posZ));
        }
    }

    /** Runs after the normal camera-relative translation, inside the backend's matrix push/pop. */
    public static void render(RenderChunk chunk) {
        ChunkAnimationModule m = ChunkAnimationModule.instance;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.thePlayer == null) { clear(); return; }
        if (world != mc.theWorld) { ENTRIES.clear(); world = mc.theWorld; }
        BlockPos pos = chunk.getPosition();
        Entry e = ENTRIES.get(chunk);
        if (e == null || !e.pos.equals(pos)) {
            e = new Entry(pos, mc.thePlayer.posX, mc.thePlayer.posZ);
            ENTRIES.put(chunk, e);
        }
        // Track presented terrain even while disabled, so enabling cannot replay the scene.
        if (m == null || !m.isEnabled()) { e.done = true; return; }
        // Keep completed entries until reuse/unload: ordinary mesh rebuilds must not replay.
        if (e.done) return;
        if (e.start == 0) {
            e.start = System.nanoTime();
            e.mode = (int) m.effect.getInput();
            e.duration = m.duration.getInput() * 1000000.0;
            e.distance = m.distance.getInput();
            e.ease = (int) m.easing.getInput();
            double dx = pos.getX() + 8 - mc.thePlayer.posX;
            double dz = pos.getZ() + 8 - mc.thePlayer.posZ;
            if (m.skipNearby.isToggled() && dx * dx + dz * dz <= 4096) { e.done = true; return; }
            if (e.mode == 8) e.direction(mc.thePlayer.posX, mc.thePlayer.posZ);
            double length = Math.sqrt(dx * dx + dz * dz);
            e.flyX = length > 0.0001 ? dx / length : 0;
            e.flyZ = length > 0.0001 ? dz / length : 1;
        }
        double t = (System.nanoTime() - e.start) / e.duration;
        if (t >= 1) { e.done = true; return; }
        double remaining = 1 - ease(t, e.ease);
        switch (e.mode) {
            case 0: GlStateManager.translate(0, -e.distance * remaining, 0); break;
            case 1: GlStateManager.translate(0, e.distance * remaining, 0); break;
            case 2: GlStateManager.translate(e.flyX * e.distance * remaining, 0, e.flyZ * e.distance * remaining); break;
            case 3:
                // Animated Chunks scales X/Z about the section centre, leaving Y unchanged.
                double scale = Math.max(0.001, 1 - remaining);
                GlStateManager.translate(8, 8, 8);
                GlStateManager.scale(scale, 1, scale);
                GlStateManager.translate(-8, -8, -8);
                break;
            case 4: GlStateManager.translate(0, -pos.getY() * remaining, 0); break;
            case 5: GlStateManager.translate(0, (256 - pos.getY()) * remaining, 0); break;
            case 6:
                double offset = pos.getY() < mc.theWorld.provider.getHorizon() ? -pos.getY() : 256 - pos.getY();
                GlStateManager.translate(0, offset * remaining, 0); break;
            default: GlStateManager.translate(e.sideX * 200 * remaining, 0, e.sideZ * 200 * remaining); break;
        }
    }
    private static double ease(double t, int mode) {
        switch (mode) {
            case 1: return Math.sin(t * Math.PI / 2);
            case 2: return t * t;
            case 3: return Math.pow(2, -t) * (1 - t) * Math.sin(6 * Math.PI * t - Math.PI / 2) + 1;
            default: return t;
        }
    }
    private static final class Entry {
        final BlockPos pos;
        long start;
        boolean done;
        int mode, ease, sideX, sideZ;
        double duration, distance, flyX, flyZ;
        Entry(BlockPos pos, double x, double z) { this.pos = pos; direction(x, z); }
        void direction(double x, double z) {
            double dx = pos.getX() + 8 - x, dz = pos.getZ() + 8 - z;
            sideX = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? 1 : -1) : 0;
            sideZ = sideX == 0 ? (dz > 0 ? 1 : -1) : 0;
        }
    }
}
