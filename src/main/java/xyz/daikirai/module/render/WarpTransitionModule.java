package xyz.daikirai.module.render;

import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.WarpRenderer;

/**
 * Teleport transition triggered by any server-forced position change.
 *
 * <p>When a qualifying S08PacketPlayerPosLook arrives the packet is held — processPacket is NOT
 * called — so the player's position stays at the departure point and the world continues to render
 * from exactly where the player was standing. A glowing ring sweeps inward from distant chunks to
 * the player's feet over the live 3D scene, then the screen goes black. Only then is the held S08
 * released so the client actually applies the new position and loads the new area. The arrival
 * phase plays the reverse: wireframe radiates outward from the player, then the real scene fades
 * in and the first-person hand reappears.</p>
 */
public final class WarpTransitionModule extends VisualModule {
    private static final int IDLE = 0, SWEEP = 1, BLACK = 2, REVEAL = 3;

    /** Minimum displacement (blocks) for an S08 to count as a teleport, not a rubber-band. */
    private static final double TELEPORT_THRESHOLD = 8.0;
    /** How long to stay black waiting for the client to finish moving to the new area. */
    private static final double BLACK_TIMEOUT = 0.8;
    /** Real scene fade-in duration at the end of the reveal. */
    private static final double FADE_IN = 0.6;

    public final SliderSetting sweepTime   = slider("Sweep time",   0.7, 0.2, 2.0, 0.1, " s");
    public final SliderSetting expandSpeed = slider("Expand speed",  70,  10, 200,  5, " m/s");
    public final SliderSetting maxRadius   = slider("Max radius",    64,  16, 160,  4, " m");

    /** Shader inputs written here on the render thread, consumed by WarpRenderer on the same thread. */
    public float radius, sceneMix = 1.0F, fade;
    /** Far edge of the active scan, blocks; the sky sits one band past it. */
    public float far;
    /** 1 = inward sweep over frozen departure scene; 0 = outward reveal of new world. */
    public int mode;
    public double centerX, centerY, centerZ;

    private final WarpRenderer renderer = new WarpRenderer();
    private volatile int phase = IDLE;
    private long phaseStart;
    private long blackStart;
    private Object fromWorld, fromPlayer;

    /**
     * The qualifying S08 packet is held here (set on the Netty thread, consumed on the render
     * thread). While non-null the player position has not been updated yet, so the world renders
     * from the departure point for free.
     */
    @SuppressWarnings("rawtypes")
    private volatile Packet heldPacket;
    private volatile INetHandler heldHandler;
    private volatile double destX, destY, destZ;

    public WarpTransitionModule(int key) { super("Warp Transition", key); }

    @Override public void onEnable() {
        renderer.reset();
        phase = IDLE;
        heldPacket = null;
        heldHandler = null;
    }

    @Override public void onDisable() {
        releaseHeld(); // never leave a packet stuck
        phase = IDLE;
        renderer.dispose();
    }

    /**
     * Called from Hooks.onReceive on the Netty thread for every incoming packet.
     * Returns false to signal that the caller should NOT call processPacket — we store it instead.
     */
    @Override
    @SuppressWarnings("rawtypes")
    public boolean onReceivePacket(Packet packet, INetHandler handler) {
        if (phase == IDLE && packet instanceof S08PacketPlayerPosLook && mc.thePlayer != null) {
            S08PacketPlayerPosLook p = (S08PacketPlayerPosLook) packet;
            double dx = p.getX() - mc.thePlayer.posX;
            double dy = p.getY() - mc.thePlayer.posY;
            double dz = p.getZ() - mc.thePlayer.posZ;
            if (dx*dx + dy*dy + dz*dz > TELEPORT_THRESHOLD * TELEPORT_THRESHOLD) {
                heldPacket  = packet;
                heldHandler = handler;
                destX = p.getX(); destY = p.getY(); destZ = p.getZ();
                // Snapshot departure state now; the render thread picks it up next frame.
                fromWorld   = mc.theWorld;
                fromPlayer  = mc.thePlayer;
                centerX     = mc.thePlayer.posX;
                centerY     = mc.thePlayer.posY;
                centerZ     = mc.thePlayer.posZ;
                mode = 1;
                phaseStart  = System.nanoTime();
                phase       = SWEEP;
                return false; // hold the packet
            }
        }
        return true;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private void releaseHeld() {
        Packet p = heldPacket;
        INetHandler h = heldHandler;
        heldPacket  = null;
        heldHandler = null;
        if (p != null) p.processPacket(h);
    }

    private static float smooth(double a, double b, double x) {
        double t = Math.max(0.0, Math.min(1.0, (x - a) / Math.max(1e-6, b - a)));
        return (float) (t * t * (3.0 - 2.0 * t));
    }

    private void enter(int next) {
        phaseStart = System.nanoTime();
        phase = next;
    }

    private void center() {
        if (mc.thePlayer == null) return;
        centerX = mc.thePlayer.posX;
        centerY = mc.thePlayer.posY;
        centerZ = mc.thePlayer.posZ;
    }

    private boolean arrived() {
        // Same-server warps keep the world/player objects, so judge by the position having
        // reached the held destination (the S08 was just released).
        if (mc.thePlayer == null) return false;
        if (mc.theWorld != fromWorld || mc.thePlayer != fromPlayer) return true;
        double dx = mc.thePlayer.posX - destX;
        double dy = mc.thePlayer.posY - destY;
        double dz = mc.thePlayer.posZ - destZ;
        return dx * dx + dy * dy + dz * dz < 4.0;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void render(RenderWorldLastEvent event) {
        if (mc.theWorld == null || mc.thePlayer == null) return;
        if (phase == IDLE) return;

        double t      = (System.nanoTime() - phaseStart) * 1e-9;
        double sweep  = sweepTime.getInput();
        double max    = maxRadius.getInput();
        double speed  = Math.max(1.0, expandSpeed.getInput());
        double reveal = max / speed;

        switch (phase) {
            case SWEEP: {
                // Use actual render distance as the sweep start so all visible terrain is covered.
                double viewDist = mc.gameSettings.renderDistanceChunks * 16.0;
                double sweepStart = viewDist + 12.0;
                // Scan ring runs from sweepStart → 0, distant chunks light and darken first.
                radius   = (float) (sweepStart * (1.0 - smooth(0.0, sweep, t)));
                far      = (float) sweepStart;
                sceneMix = 1.0F;
                fade     = smooth(sweep * 0.75, sweep, t);
                if (t >= sweep) {
                    fade = 1.0F;
                    releaseHeld();
                    fromWorld  = mc.theWorld;
                    fromPlayer = mc.thePlayer;
                    blackStart = System.nanoTime();
                    enter(BLACK);
                }
                break;
            }
            case BLACK: {
                radius   = 0.0F;
                sceneMix = 0.0F;
                fade     = 1.0F;
                double blackT = (System.nanoTime() - blackStart) * 1e-9;
                if (arrived() || blackT > BLACK_TIMEOUT) {
                    center();
                    mode = 0;
                    enter(REVEAL);
                }
                break;
            }
            default: { // REVEAL
                radius   = (float) Math.min(speed * t, max + 12.0);
                sceneMix = smooth(0.4 * reveal, reveal + FADE_IN, t);
                fade     = 0.0F;
                if (t >= reveal + FADE_IN + 0.05) phase = IDLE;
                break;
            }
        }

        if (phase != IDLE) renderer.render(this);
    }

    /** Keep the first-person hand hidden until the new world has resolved. */
    @SubscribeEvent
    public void hand(net.minecraftforge.client.event.RenderHandEvent event) {
        if (phase != IDLE && (phase != REVEAL || sceneMix < 0.85F)) event.setCanceled(true);
    }
}
