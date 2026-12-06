package xyz.daikirai.module.render;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.GuiDownloadTerrain;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.network.play.INetHandlerPlayClient;
import net.minecraft.network.play.server.S00PacketKeepAlive;
import net.minecraft.network.play.server.S07PacketRespawn;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.network.play.server.S40PacketDisconnect;
import net.minecraft.network.play.server.S46PacketSetCompressionLevel;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import xyz.daikirai.hook.Hooks;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.WarpRenderer;

/**
 * Teleport transition triggered by a world change (S07) or a far server-forced move (S08).
 *
 * <p>The teleport itself is never delayed. When a trigger packet arrives, incoming packets are held
 * only until the next world frame has been drawn; that frame (colour, depth and camera) is captured
 * as the departure world and the held packets are replayed in order on the next client tick, so the
 * player really moves at once. The inward sweep then plays over the captured departure frame, the
 * screen goes black, and once the new area is ready the wireframe reveal radiates outward over the
 * live new world, followed by the real scene and the hand.</p>
 */
public final class WarpTransitionModule extends VisualModule {
    private static final int IDLE = 0, CAPTURE = 1, SWEEP = 2, BLACK = 3, REVEAL = 4;

    /** Minimum displacement (blocks) for an S08 to count as a teleport, not a rubber-band. */
    private static final double TELEPORT_THRESHOLD = 8.0;
    /** Longest time to stay black waiting for the new world / position to be ready. */
    private static final double BLACK_TIMEOUT = 3.0;
    /** Quiet period after a transition during which nothing can trigger a new one. */
    private static final double COOLDOWN = 2.0;
    /** Longest packets wait for a world frame to capture before they are released without one. */
    private static final double CAPTURE_LIMIT = 0.25;
    /** Black is always shown at least this long between the sweep and the reveal. */
    private static final double MIN_BLACK = 0.3;

    public final SliderSetting sweepTime  = slider("Sweep time",  5.0, 0.5, 8.0, 0.1, " s");
    public final SliderSetting expandTime = slider("Expand time", 5.0, 0.5, 8.0, 0.1, " s");

    /** Shader inputs written here on the render thread, consumed by WarpRenderer on the same thread. */
    public float radius, sceneMix = 1.0F, fade;
    /** Far edge of the active scan, blocks; the sky sits one band past it. */
    public float far;
    /** 1 = inward sweep over the captured departure frame; 0 = outward reveal of the new world. */
    public int mode;
    public double centerX, centerY, centerZ;

    private final WarpRenderer renderer = new WarpRenderer();
    private volatile int phase = IDLE;
    private volatile long phaseStart;
    private long blackStart;
    private volatile long idleSince = System.nanoTime() - 10_000_000_000L;
    private volatile boolean releasePending;
    private volatile Object fromWorld, fromPlayer;
    /** Distance of the farthest terrain in the captured departure frame: where the sweep starts. */
    private volatile float sweepFar;

    /** Packets held between the trigger and the capture (about one frame). Guarded by lock. */
    private final Object lock = new Object();
    @SuppressWarnings("rawtypes")
    private final List<Packet> held = new ArrayList<Packet>();
    private boolean holding;
    private INetHandler heldHandler;
    private volatile boolean hasDest;
    private volatile double destX, destY, destZ;

    public WarpTransitionModule(int key) { super("Warp Transition", key); }

    @Override public void onEnable() {
        renderer.reset();
        synchronized (lock) {
            held.clear();
            holding = false;
            heldHandler = null;
        }
        releasePending = false;
        phase = IDLE;
    }

    @Override public void onDisable() {
        phase = IDLE;
        releasePending = false;
        release(); // never leave packets stuck
        renderer.dispose();
    }

    /** Packets that must never wait: they keep the connection itself alive and consistent. */
    @SuppressWarnings("rawtypes")
    private static boolean passThrough(Packet packet) {
        return packet instanceof S00PacketKeepAlive
                || packet instanceof S40PacketDisconnect
                || packet instanceof S46PacketSetCompressionLevel;
    }

    /**
     * Called first thing in Hooks.onReceive (Netty thread, or the client thread while replaying).
     * Returns false when the packet was taken into the short hold queue.
     */
    @Override
    @SuppressWarnings("rawtypes")
    public boolean onReceivePacket(Packet packet, INetHandler handler) {
        // Only the client's own play connection. In singleplayer the integrated server's
        // NetworkManager runs through the same hook with server-side handlers; those must never
        // touch the hold (they used to reset it and drop the held teleport).
        if (!(handler instanceof INetHandlerPlayClient)) return true;
        synchronized (lock) {
            if (holding) {
                if (handler != heldHandler) {
                    // A new connection: the one we were holding for is gone.
                    held.clear();
                    holding = false;
                    heldHandler = null;
                    releasePending = false;
                    phase = IDLE;
                    return true;
                }
                if (passThrough(packet)) return true;
                held.add(packet);
                return false;
            }
            if (phase != IDLE || mc.thePlayer == null || mc.theWorld == null) return true;
            // Servers often send follow-up S08s right after a warp; never chain transitions.
            if ((System.nanoTime() - idleSince) * 1e-9 < COOLDOWN) return true;

            String reason = null;
            if (packet instanceof S07PacketRespawn) {
                hasDest = false;
                reason = "S07 respawn";
            } else if (packet instanceof S08PacketPlayerPosLook) {
                S08PacketPlayerPosLook p = (S08PacketPlayerPosLook) packet;
                // Relative flags mean the packet carries an offset, not a position.
                Set<S08PacketPlayerPosLook.EnumFlags> flags = p.func_179834_f();
                double x = p.getX() + (flags.contains(S08PacketPlayerPosLook.EnumFlags.X) ? mc.thePlayer.posX : 0.0);
                double y = p.getY() + (flags.contains(S08PacketPlayerPosLook.EnumFlags.Y) ? mc.thePlayer.posY : 0.0);
                double z = p.getZ() + (flags.contains(S08PacketPlayerPosLook.EnumFlags.Z) ? mc.thePlayer.posZ : 0.0);
                double dx = x - mc.thePlayer.posX;
                double dy = y - mc.thePlayer.posY;
                double dz = z - mc.thePlayer.posZ;
                double dist2 = dx * dx + dy * dy + dz * dz;
                if (dist2 > TELEPORT_THRESHOLD * TELEPORT_THRESHOLD) {
                    hasDest = true;
                    destX = x; destY = y; destZ = z;
                    reason = String.format("S08 %.1f blocks", Math.sqrt(dist2));
                }
            }
            if (reason == null) return true;
            System.out.println("[NeoRaven] Warp Transition triggered by " + reason);

            holding = true;
            heldHandler = handler;
            held.add(packet);
            fromWorld  = mc.theWorld;
            fromPlayer = mc.thePlayer;
            centerX = mc.thePlayer.posX;
            centerY = mc.thePlayer.posY;
            centerZ = mc.thePlayer.posZ;
            mode = 1;
            sweepFar = 0.0F;
            phaseStart = System.nanoTime();
            phase = CAPTURE;
            return false;
        }
    }

    /** Replays every held packet in arrival order through the normal receive path. */
    @SuppressWarnings("rawtypes")
    private void release() {
        List<Packet> packets;
        INetHandler handler;
        synchronized (lock) {
            holding = false;
            packets = new ArrayList<Packet>(held);
            held.clear();
            handler = heldHandler;
            heldHandler = null;
        }
        for (Packet packet : packets) {
            try {
                Hooks.onReceive(packet, handler);
            } catch (RuntimeException error) {
                System.err.println("[NeoRaven] Warp Transition replay failed for "
                        + packet.getClass().getSimpleName() + ": " + error);
            }
        }
    }

    private static float smooth(double a, double b, double x) {
        double t = Math.max(0.0, Math.min(1.0, (x - a) / Math.max(1e-6, b - a)));
        return (float) (t * t * (3.0 - 2.0 * t));
    }

    private void enter(int next) {
        phaseStart = System.nanoTime();
        phase = next;
    }

    private double elapsed() {
        return (System.nanoTime() - phaseStart) * 1e-9;
    }

    private double reach() {
        return mc.gameSettings.renderDistanceChunks * 16.0 + 12.0;
    }

    private void center() {
        if (mc.thePlayer == null) return;
        centerX = mc.thePlayer.posX;
        centerY = mc.thePlayer.posY;
        centerZ = mc.thePlayer.posZ;
    }

    /** The new world / position has been applied and the terrain screen is gone. */
    private boolean arrived() {
        if (mc.thePlayer == null || mc.theWorld == null) return false;
        if (mc.currentScreen instanceof GuiDownloadTerrain) return false;
        if (mc.theWorld != fromWorld || mc.thePlayer != fromPlayer) return true;
        if (!hasDest) return false; // world change still pending
        double dx = mc.thePlayer.posX - destX;
        double dy = mc.thePlayer.posY - destY;
        double dz = mc.thePlayer.posZ - destZ;
        return dx * dx + dy * dy + dz * dz < 4.0;
    }

    /** Captures the departure frame, and drives the reveal over the live new world. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void world(RenderWorldLastEvent event) {
        if (mc.theWorld == null || mc.thePlayer == null) return;
        if (phase == CAPTURE) {
            // The old world exactly as this frame drew it. The sweep starts at its farthest terrain,
            // so the ring is on visible blocks from the first frame instead of crossing empty fog.
            boolean captured = renderer.capture(this);
            double measured = captured ? renderer.farthest() : 0.0;
            sweepFar = (float) Math.max(16.0, Math.min(reach(), measured > 0.0 ? measured + 3.0 : reach()));
            far = sweepFar;
            radius = far;
            sceneMix = 1.0F;
            fade = 0.0F;
            mode = 1;
            enter(SWEEP);
            releasePending = true; // the teleport is applied on the next tick
            return;
        }
        if (phase != REVEAL) return;
        double t = elapsed();
        double expand = Math.max(0.2, expandTime.getInput());
        double reach = reach();
        radius   = (float) Math.min(reach * (t / expand), reach);
        far      = (float) reach;
        sceneMix = smooth(expand * 0.45, expand, t);
        fade     = 0.0F;
        if (t >= expand) {
            idleSince = System.nanoTime();
            phase = IDLE;
            return;
        }
        renderer.render(this, false);
    }

    /** Replays held packets on the client thread, outside any rendering. */
    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        if (phase == CAPTURE && elapsed() > CAPTURE_LIMIT) {
            // No world frame to freeze (world not rendering): skip the sweep, go straight to black.
            System.out.println("[NeoRaven] Warp Transition: no frame captured, skipping the sweep");
            blackStart = System.nanoTime();
            enter(BLACK);
            releasePending = true;
        }
        if (releasePending) {
            releasePending = false;
            release();
        }
    }

    /** Sweep and black are drawn over the finished frame, so GUIs and the hand stay hidden. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void overlay(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        int current = phase;
        if (current != SWEEP && current != BLACK) return;
        far  = sweepFar > 0.0F ? sweepFar : (float) reach();
        mode = 1;
        boolean revealNext = false;
        if (current == SWEEP) {
            double t = elapsed();
            double sweep = Math.max(0.2, sweepTime.getInput());
            // Constant speed: the ring crosses visible terrain from the very first frame.
            radius   = (float) (far * (1.0 - Math.min(1.0, t / sweep)));
            sceneMix = 1.0F;
            fade     = smooth(sweep * 0.92, sweep, t);
            if (t >= sweep) {
                radius = 0.0F;
                fade   = 1.0F;
                blackStart = System.nanoTime();
                enter(BLACK);
            }
        } else {
            radius   = 0.0F;
            sceneMix = 0.0F;
            fade     = 1.0F;
            double blackT = (System.nanoTime() - blackStart) * 1e-9;
            // The sweep has fully finished: hold black briefly, then the new world's reveal starts.
            revealNext = !releasePending && blackT >= MIN_BLACK && (arrived() || blackT > BLACK_TIMEOUT);
        }
        renderer.render(this, true);
        if (revealNext) {
            center();
            mode = 0;
            radius = 0.0F;
            sceneMix = 0.0F;
            fade = 0.0F;
            enter(REVEAL);
        }
    }

    /** Keep the first-person hand hidden until the new world has resolved. */
    @SubscribeEvent
    public void hand(RenderHandEvent event) {
        if (phase != IDLE && (phase != REVEAL || sceneMix < 0.85F)) event.setCanceled(true);
    }
}
