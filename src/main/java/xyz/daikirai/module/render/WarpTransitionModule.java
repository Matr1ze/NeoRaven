package xyz.daikirai.module.render;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.gui.GuiDownloadTerrain;
import net.minecraft.client.gui.GuiGameOver;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.network.play.INetHandlerPlayClient;
import net.minecraft.network.play.server.S00PacketKeepAlive;
import net.minecraft.network.play.server.S07PacketRespawn;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.network.play.server.S40PacketDisconnect;
import net.minecraft.network.play.server.S46PacketSetCompressionLevel;
import net.minecraftforge.client.event.EntityViewRenderEvent;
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
 * <p>The teleport itself is never delayed: packets are held only until the next world frame, which
 * is captured (colour, depth, camera) as the departure world, then replayed at once. The inward
 * sweep plays over that frame, re-aimed every frame with the player's current view direction so the
 * camera can still turn. After black, the new world is revealed from the player's feet outward:
 * black beyond a glowing front, wireframe just behind it, the real scene further behind.</p>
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
    /** Width of the glowing wave front in blocks, as in onyx_warp.fsh. */
    private static final double BAND = 9.0;
    /** A far S08 this soon after throwing an ender pearl is the pearl landing, not a warp. */
    private static final double PEARL_WINDOW = 10.0;
    /** Nothing triggers this long after a death respawn (the respawn S07 and its S08). */
    private static final double RESPAWN_QUIET = 3.0;

    public final SliderSetting sweepTime  = slider("Sweep time",  5.0, 0.5, 8.0, 0.1, " s");
    public final SliderSetting expandTime = slider("Expand time", 5.0, 0.5, 8.0, 0.1, " s");

    /** Shader inputs written here on the render thread, consumed by WarpRenderer on the same thread. */
    public float radius, sceneMix = 1.0F, fade;
    /** Far edge of the active scan, blocks; the sky sits one band past it. */
    public float far;
    /** 1 = inward sweep over the captured departure frame; 0 = outward reveal of the new world. */
    public int mode;
    public double centerX, centerY, centerZ;

    private static final WeakReference<Object> NONE = new WeakReference<Object>(null);

    private final WarpRenderer renderer = new WarpRenderer();
    private volatile int phase = IDLE;
    private volatile long phaseStart;
    private long blackStart;
    private volatile long idleSince = System.nanoTime() - 10_000_000_000L;
    private volatile boolean releasePending;
    /** Weak, so a departed world is never kept alive by the transition. */
    private volatile WeakReference<Object> fromWorld = NONE, fromPlayer = NONE;
    /** Distance of the farthest terrain in the captured departure frame: where the sweep starts. */
    private volatile float sweepFar;
    /** Same-world warp: the sweep renders the live old world from a camera left at the departure point. */
    private volatile boolean liveSweep;
    private EntityOtherPlayerMP camera;
    private boolean wasInvisible;
    private volatile long pearlTime, quietUntil;
    private int pearlCount = -1;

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
        fromWorld = NONE;
        fromPlayer = NONE;
        restoreCamera();
        liveSweep = false;
        renderer.dispose();
    }

    /** Packets that must never wait: they keep the connection itself alive and consistent. */
    @SuppressWarnings("rawtypes")
    private static boolean passThrough(Packet packet) {
        return packet instanceof S00PacketKeepAlive
                || packet instanceof S40PacketDisconnect
                || packet instanceof S46PacketSetCompressionLevel;
    }

    @Override
    @SuppressWarnings("rawtypes")
    public boolean onReceivePacket(Packet packet, INetHandler handler) {
        // Only the client's own play connection; the integrated server shares this hook.
        if (!(handler instanceof INetHandlerPlayClient)) return true;
        synchronized (lock) {
            if (holding) {
                if (handler != heldHandler) {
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
            if ((System.nanoTime() - idleSince) * 1e-9 < COOLDOWN) return true;

            if (System.nanoTime() < quietUntil) return true;
            String reason = null;
            if (packet instanceof S07PacketRespawn) {
                if (mc.thePlayer.getHealth() <= 0.0F || mc.thePlayer.isDead || mc.currentScreen instanceof GuiGameOver) {
                    quietUntil = System.nanoTime() + (long) (RESPAWN_QUIET * 1e9);
                    return true; // death respawn, not a teleport
                }
                hasDest = false;
                reason = "S07 respawn";
            } else if (packet instanceof S08PacketPlayerPosLook) {
                S08PacketPlayerPosLook p = (S08PacketPlayerPosLook) packet;
                Set<S08PacketPlayerPosLook.EnumFlags> flags = p.func_179834_f();
                double x = p.getX() + (flags.contains(S08PacketPlayerPosLook.EnumFlags.X) ? mc.thePlayer.posX : 0.0);
                double y = p.getY() + (flags.contains(S08PacketPlayerPosLook.EnumFlags.Y) ? mc.thePlayer.posY : 0.0);
                double z = p.getZ() + (flags.contains(S08PacketPlayerPosLook.EnumFlags.Z) ? mc.thePlayer.posZ : 0.0);
                double dx = x - mc.thePlayer.posX;
                double dy = y - mc.thePlayer.posY;
                double dz = z - mc.thePlayer.posZ;
                double dist2 = dx * dx + dy * dy + dz * dz;
                if (dist2 > TELEPORT_THRESHOLD * TELEPORT_THRESHOLD) {
                    if (pearlTime != 0L && (System.nanoTime() - pearlTime) * 1e-9 < PEARL_WINDOW) {
                        pearlTime = 0L;
                        return true; // ender pearl landing
                    }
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
            fromWorld  = new WeakReference<Object>(mc.theWorld);
            fromPlayer = new WeakReference<Object>(mc.thePlayer);
            centerX = mc.thePlayer.posX;
            centerY = mc.thePlayer.posY;
            centerZ = mc.thePlayer.posZ;
            mode = 1;
            sweepFar = 0.0F;
            liveSweep = !(packet instanceof S07PacketRespawn);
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

    /** Back to idle; drops everything that could keep the old world or its frame in memory. */
    private void finish() {
        idleSince = System.nanoTime();
        phase = IDLE;
        fromWorld = NONE;
        fromPlayer = NONE;
        restoreCamera();
        liveSweep = false;
        renderer.releaseFrozen();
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
        if (mc.theWorld != fromWorld.get() || mc.thePlayer != fromPlayer.get()) return true;
        if (!hasDest) return false; // world change still pending
        double dx = mc.thePlayer.posX - destX;
        double dy = mc.thePlayer.posY - destY;
        double dz = mc.thePlayer.posZ - destZ;
        return dx * dx + dy * dy + dz * dz < 4.0;
    }

    /** Captures the departure frame, tracks the camera during the sweep, drives the reveal. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void world(RenderWorldLastEvent event) {
        if (mc.theWorld == null || mc.thePlayer == null) return;
        int current = phase;
        if (current == CAPTURE) {
            if (liveSweep) return; // the camera is set up on the next client tick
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
        if (current == SWEEP && liveSweep) {
            sweepLive();
            return;
        }
        // Cross-world: the old world is gone, so the captured frame stays as it was (view locked).
        if (current == SWEEP || current == BLACK) return;
        if (current != REVEAL) return;
        double t = elapsed();
        double expand = Math.max(0.2, expandTime.getInput());
        double reach = reach();
        // The front starts on the player's own block and eases out, so the first second stays close.
        double total = reach + 12.0 + BAND * 5.0;
        double u = Math.min(1.0, t / expand);
        radius   = (float) (total * u * u);
        far      = (float) reach;
        sceneMix = smooth(expand * 0.9, expand, t);
        fade     = 0.0F;
        mode     = 0;
        if (t >= expand) {
            finish();
            return;
        }
        renderer.render(this, false);
    }

    /** Replays held packets on the client thread, outside any rendering. */
    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        trackPearls();
        if (camera != null && (phase != SWEEP || mc.theWorld == null || camera.worldObj != mc.theWorld)) {
            restoreCamera();
            if (phase == SWEEP) { blackStart = System.nanoTime(); enter(BLACK); }
        }
        if (phase == CAPTURE && liveSweep) {
            startLive();
            releasePending = true; // the teleport is applied right away, the camera stays behind
        }
        if (phase == CAPTURE && elapsed() > CAPTURE_LIMIT) {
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
        if (current == SWEEP && liveSweep) return; // drawn in the world pass instead
        far  = sweepFar > 0.0F ? sweepFar : (float) reach();
        mode = 1;
        boolean revealNext = false;
        if (current == SWEEP) {
            double t = elapsed();
            double sweep = Math.max(0.2, sweepTime.getInput());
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

    /** Same-world warp: leave a camera at the departure point so the old world keeps rendering live. */
    private void startLive() {
        if (mc.thePlayer == null || mc.theWorld == null) {
            liveSweep = false;
            blackStart = System.nanoTime();
            enter(BLACK);
            return;
        }
        camera = new EntityOtherPlayerMP(mc.theWorld, mc.thePlayer.getGameProfile());
        camera.setLocationAndAngles(centerX, centerY, centerZ, mc.thePlayer.rotationYaw, mc.thePlayer.rotationPitch);
        camera.rotationYawHead = camera.prevRotationYawHead = mc.thePlayer.rotationYaw;
        camera.setInvisible(true);
        wasInvisible = mc.thePlayer.isInvisible();
        mc.thePlayer.setInvisible(true);
        mc.setRenderViewEntity(camera);
        renderer.releaseFrozen();
        sweepFar = 0.0F;
        enter(SWEEP);
    }

    /** Puts the view back on the real player. */
    private void restoreCamera() {
        EntityOtherPlayerMP cam = camera;
        camera = null;
        if (cam == null) return;
        if (mc.thePlayer != null) {
            mc.thePlayer.setInvisible(wasInvisible);
            if (mc.getRenderViewEntity() == cam) mc.setRenderViewEntity(mc.thePlayer);
        }
    }

    /** Inward sweep over the live departure world, seen from the camera left behind. */
    private void sweepLive() {
        if (camera == null) {
            blackStart = System.nanoTime();
            enter(BLACK);
            return;
        }
        double reach = reach();
        if (sweepFar <= 0.0F) {
            // Start on the farthest visible terrain, measured once from the first live frame.
            double measured = renderer.capture(this) ? renderer.farthest() : 0.0;
            renderer.releaseFrozen();
            sweepFar = (float) Math.max(16.0, Math.min(reach, measured > 0.0 ? measured + 3.0 : reach));
        }
        double t = elapsed();
        double sweep = Math.max(0.2, sweepTime.getInput());
        far      = sweepFar;
        mode     = 1;
        radius   = (float) (far * (1.0 - Math.min(1.0, t / sweep)));
        sceneMix = 1.0F;
        fade     = smooth(sweep * 0.92, sweep, t);
        if (t >= sweep) {
            radius = 0.0F;
            fade   = 1.0F;
            restoreCamera();
            blackStart = System.nanoTime();
            enter(BLACK);
        }
        renderer.render(this, false);
    }

    /** Keeps the left-behind camera turned the way the player looks. */
    @SubscribeEvent
    public void follow(TickEvent.RenderTickEvent event) {
        EntityOtherPlayerMP cam = camera;
        if (event.phase != TickEvent.Phase.START || cam == null || mc.thePlayer == null) return;
        cam.prevRotationYaw = mc.thePlayer.prevRotationYaw;
        cam.rotationYaw = mc.thePlayer.rotationYaw;
        cam.prevRotationPitch = mc.thePlayer.prevRotationPitch;
        cam.rotationPitch = mc.thePlayer.rotationPitch;
        cam.prevRotationYawHead = cam.rotationYawHead = mc.thePlayer.rotationYaw;
        cam.prevPosX = cam.lastTickPosX = cam.posX;
        cam.prevPosY = cam.lastTickPosY = cam.posY;
        cam.prevPosZ = cam.lastTickPosZ = cam.posZ;
    }

    /** Applies this frame's mouse movement to the camera exactly (the mouse moves the player). */
    @SubscribeEvent
    public void aim(EntityViewRenderEvent.CameraSetup event) {
        EntityOtherPlayerMP cam = camera;
        if (cam == null || event.entity != cam || mc.thePlayer == null) return;
        float pt = (float) event.renderPartialTicks;
        float playerYaw = mc.thePlayer.prevRotationYaw + (mc.thePlayer.rotationYaw - mc.thePlayer.prevRotationYaw) * pt;
        float playerPitch = mc.thePlayer.prevRotationPitch + (mc.thePlayer.rotationPitch - mc.thePlayer.prevRotationPitch) * pt;
        float camYaw = cam.prevRotationYaw + (cam.rotationYaw - cam.prevRotationYaw) * pt;
        float camPitch = cam.prevRotationPitch + (cam.rotationPitch - cam.prevRotationPitch) * pt;
        event.yaw += playerYaw - camYaw;
        event.pitch += playerPitch - camPitch;
    }

    /** Notes ender pearl throws so their landing S08 does not trigger a transition. */
    private void trackPearls() {
        if (mc.thePlayer == null) { pearlCount = -1; return; }
        int count = 0;
        for (ItemStack stack : mc.thePlayer.inventory.mainInventory) {
            if (stack != null && stack.getItem() == Items.ender_pearl) count += stack.stackSize;
        }
        if (pearlCount >= 0 && count < pearlCount && mc.currentScreen == null) pearlTime = System.nanoTime();
        pearlCount = count;
        ItemStack held = mc.thePlayer.getHeldItem();
        if (held != null && held.getItem() == Items.ender_pearl && mc.currentScreen == null
                && mc.gameSettings.keyBindUseItem.isKeyDown()) pearlTime = System.nanoTime();
    }

    /** Keep the first-person hand hidden until the new world has resolved. */
    @SubscribeEvent
    public void hand(RenderHandEvent event) {
        if (phase != IDLE && (phase != REVEAL || sceneMix < 0.85F)) event.setCanceled(true);
    }
}
