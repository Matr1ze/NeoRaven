package xyz.daikirai.module.render;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.gui.GuiDownloadTerrain;
import net.minecraft.client.gui.GuiGameOver;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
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
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.chunk.Chunk;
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
    /** Same-world warps: longest time to stay black waiting for the position. Cross-world waits for the new world. */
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
    /** Cross-world warps: on = live fake world (free look, chunks freed as they go black); off = captured frame. */
    public final xyz.daikirai.module.setting.ButtonSetting fakeWorldMode = toggle("Fake world", true);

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

    /**
     * Cross-world fake world: the departure WorldClient and its player are kept, and the renderer stays
     * on them (with their already compiled meshes) while the client moves on to the new world. Strong
     * references only between the trigger and the end of the sweep.
     */
    private volatile boolean fakeSweep;
    private volatile WorldClient fakeWorld;
    private volatile EntityPlayerSP fakePlayer;
    /** Camera left at the departure point inside the fake world; it follows the real player's view. */
    private volatile EntityOtherPlayerMP fakeCam;
    private boolean fakeWasInvisible;
    /** Free-look baseline: the player's rotation the camera last took a mouse delta from. */
    private EntityPlayerSP lookPlayer;
    private float lookYaw, lookPitch;
    private volatile boolean lookRebase;

    /** Called after an S08 has been applied on the client thread: a server-set rotation is not a mouse turn. */
    public static void afterPosLook() {
        WarpTransitionModule m = instance;
        if (m != null && m.phase != IDLE) m.lookRebase = true;
    }

    /** Farthest loaded terrain around the departure point (horizontal, blocks), from chunk data only. */
    private double terrainReach() {
        WorldClient w = mc.theWorld;
        if (w == null) return 0.0;
        int r = mc.gameSettings.renderDistanceChunks;
        int ccx = MathHelper.floor_double(centerX) >> 4, ccz = MathHelper.floor_double(centerZ) >> 4;
        double best = 0.0;
        for (int cx = ccx - r; cx <= ccx + r; cx++) {
            for (int cz = ccz - r; cz <= ccz + r; cz++) {
                Chunk c = w.getChunkProvider().provideChunk(cx, cz);
                if (c == null || c.isEmpty()) continue;
                double fx = Math.max(Math.abs(cx * 16.0 - centerX), Math.abs(cx * 16.0 + 16.0 - centerX));
                double fz = Math.max(Math.abs(cz * 16.0 - centerZ), Math.abs(cz * 16.0 + 16.0 - centerZ));
                best = Math.max(best, Math.sqrt(fx * fx + fz * fz));
            }
        }
        return best;
    }
    /** The renderer is held on the fake world: Minecraft.loadWorld must not rebind it. */
    private volatile boolean keeping;
    /** Chunk columns of the fake world already released (fully black). */
    private final Set<Long> released = new HashSet<Long>();
    /** Real client state put aside while the fake world is drawn this frame. */
    private boolean swapped, savedHideGui;
    private WorldClient savedWorld;
    private EntityPlayerSP savedPlayer;
    private Entity savedView;
    private MovingObjectPosition savedMouseOver;

    private static volatile WarpTransitionModule instance;

    /** Packets held between the trigger and the capture (about one frame). Guarded by lock. */
    private final Object lock = new Object();
    @SuppressWarnings("rawtypes")
    private final List<Packet> held = new ArrayList<Packet>();
    private boolean holding;
    private INetHandler heldHandler;
    private volatile boolean hasDest;
    private volatile double destX, destY, destZ;

    public WarpTransitionModule(int key) {
        super("Warp Transition", key);
        instance = this;
    }

    /** Minecraft.loadWorld keeps the renderer on the departure world while this is true. */
    public static boolean keepsRenderer() {
        WarpTransitionModule m = instance;
        return m != null && m.keeping;
    }

    /** The transition covers the screen, so the terrain loading screen is not drawn. */
    /** Called at the head of Minecraft.loadWorld (client thread), before the renderer is rebound. */
    public static void beforeLoadWorld(WorldClient next) {
        WarpTransitionModule m = instance;
        if (m != null && next != null) m.onWorldSwitch(next);
    }

    private boolean earlySwitchReported;

    /**
     * Keeps the departure world as the fake world at the moment the client leaves it, so its compiled
     * chunk meshes stay. A second switch (servers that bounce through another dimension) keeps the first.
     */
    private void onWorldSwitch(WorldClient next) {
        int p = phase;
        if (!fakeSweep || (p != CAPTURE && p != SWEEP) || keeping) return;
        WorldClient old = mc.theWorld;
        if (old == null || old == next || mc.thePlayer == null) return;
        fakeWorld = old;
        fakePlayer = mc.thePlayer;
        keeping = true; // the loadWorld redirect now leaves the renderer on the departure world
        if (p == CAPTURE && !earlySwitchReported) {
            earlySwitchReported = true;
            System.out.println("[NeoRaven] Warp Transition: world switched before the held packets were replayed");
            new Throwable("[NeoRaven] Warp Transition early world switch").printStackTrace(System.out);
        }
    }

    public static boolean hidesLoadingScreen() {
        WarpTransitionModule m = instance;
        if (m == null) return false;
        int p = m.phase;
        return p == CAPTURE || p == SWEEP || p == BLACK;
    }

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
        endFake();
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
            // The new position has been applied (replayed or live) during a transition.
            if (phase != IDLE && packet instanceof S08PacketPlayerPosLook) posLookSeen = true;
            if (phase != IDLE || mc.thePlayer == null || mc.theWorld == null) return true;
            if ((System.nanoTime() - idleSince) * 1e-9 < COOLDOWN) return true;

            if (System.nanoTime() < quietUntil) return true;
            String reason = null;
            if (packet instanceof net.minecraft.network.play.server.S01PacketJoinGame) {
                // BungeeCord server switch (Hypixel /hub): JoinGame while already in a world.
                hasDest = false;
                reason = "S01 join game (server switch)";
            } else if (packet instanceof S07PacketRespawn) {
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
            posLookSeen = false;
            boolean crossWorld = packet instanceof S07PacketRespawn
                    || packet instanceof net.minecraft.network.play.server.S01PacketJoinGame;
            liveSweep = !crossWorld;
            fakeSweep = crossWorld && fakeWorldMode.isToggled();
            if (fakeSweep) {
                fakeWorld  = mc.theWorld;
                fakePlayer = mc.thePlayer;
            }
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

    /** Set once an S08 has been applied during the current transition. */
    private volatile boolean posLookSeen;

    /** The chunk under the player has arrived, so the reveal has terrain to show. */
    private boolean terrainReady() {
        return !mc.theWorld.getChunkFromBlockCoords(new net.minecraft.util.BlockPos(mc.thePlayer)).isEmpty();
    }

    /**
     * The new world / position is applied and its terrain is there. The terrain screen is no longer
     * opened during a warp, so cross-world arrival is: world switched, new position received, chunk loaded.
     */
    private boolean arrived() {
        if (mc.thePlayer == null || mc.theWorld == null) return false;
        if (mc.currentScreen instanceof GuiDownloadTerrain) return false;
        boolean changed = mc.theWorld != fromWorld.get() || mc.thePlayer != fromPlayer.get();
        if (!hasDest) return changed && posLookSeen && terrainReady(); // cross-world
        if (changed) return terrainReady();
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
            if (liveSweep || fakeSweep) return; // set up on the next client tick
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
        if (current == SWEEP && fakeSweep) {
            sweepFake();
            return;
        }
        if (current == SWEEP && liveSweep) {
            sweepLive();
            return;
        }
        // Captured-frame mode (fake world off) and black: drawn over the finished frame in overlay().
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
        // Never leave the renderer on a fake world once the sweep is over or the connection is gone.
        // Only once the renderer is actually held: the Netty thread sets fakeWorld a moment before
        // the phase leaves IDLE, and clearing it in that gap used to cancel every fake-world sweep.
        if (keeping && !swapped
                && (phase == IDLE || phase == REVEAL || mc.getNetHandler() == null)) {
            boolean lost = mc.getNetHandler() == null;
            endFake();
            if (lost && phase != IDLE) finish();
        }
        // Disconnected mid-transition: never leave a black screen over the menus.
        if (phase != IDLE && !keeping && mc.getNetHandler() == null) {
            System.out.println("[NeoRaven] Warp Transition: connection lost, transition ended");
            finish();
        }
        if (phase == CAPTURE && fakeSweep) {
            startFake();
            releasePending = true; // the client moves on at once, the renderer stays on the old world
        }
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
        if (current == SWEEP && (liveSweep || fakeSweep)) return; // drawn in the world pass instead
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
            // Cross-world stays black for as long as the new world is still loading in the background.
            revealNext = !releasePending && blackT >= MIN_BLACK
                    && (arrived() || (hasDest && blackT > BLACK_TIMEOUT));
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
        lookPlayer = null; // fresh free-look baseline for this camera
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
            double measured = terrainReach(); // CPU only: no GPU readback stall on the first frame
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
        EntityOtherPlayerMP cam = camera != null ? camera : fakeCam;
        if (event.phase != TickEvent.Phase.START || cam == null || mc.thePlayer == null) return;
        // Only the mouse turns the camera: add the player's rotation change since the last frame.
        // A server-set rotation (S08) or a new player object only moves the baseline, so it never jumps.
        EntityPlayerSP pl = mc.thePlayer;
        if (pl != lookPlayer || lookRebase) {
            lookPlayer = pl;
            lookRebase = false;
            lookYaw = pl.rotationYaw;
            lookPitch = pl.rotationPitch;
        }
        float dYaw = pl.rotationYaw - lookYaw, dPitch = pl.rotationPitch - lookPitch;
        lookYaw = pl.rotationYaw;
        lookPitch = pl.rotationPitch;
        cam.rotationYaw += dYaw;
        cam.rotationPitch = MathHelper.clamp_float(cam.rotationPitch + dPitch, -90.0F, 90.0F);
        cam.prevRotationYaw = cam.rotationYaw;
        cam.prevRotationPitch = cam.rotationPitch;
        cam.prevRotationYawHead = cam.rotationYawHead = cam.rotationYaw;
        cam.prevPosX = cam.lastTickPosX = cam.posX;
        cam.prevPosY = cam.lastTickPosY = cam.posY;
        cam.prevPosZ = cam.lastTickPosZ = cam.posZ;
    }

    /** Applies this frame's mouse movement to the camera exactly (the mouse moves the player). */
    @SubscribeEvent
    public void aim(EntityViewRenderEvent.CameraSetup event) {
        EntityOtherPlayerMP cam = camera != null ? camera : fakeCam;
        if (cam == null || event.entity != cam || mc.thePlayer == null) return;
        // This frame's mouse movement arrives after follow(); apply it now so the view does not lag.
        if (mc.thePlayer != lookPlayer) return;
        event.yaw += mc.thePlayer.rotationYaw - lookYaw;
        event.pitch += mc.thePlayer.rotationPitch - lookPitch;
    }

    /** Cross-world: keep the departure world as a fake world; the renderer stays on it during the sweep. */
    private void startFake() {
        WorldClient w = fakeWorld;
        EntityPlayerSP p = fakePlayer;
        // The world may already have switched: onWorldSwitch then kept the departure world and renderer.
        if (w == null || p == null || (mc.theWorld != w && !keeping)) {
            System.out.println("[NeoRaven] Warp Transition: fake world skipped (world=" + (w != null)
                    + ", player=" + (p != null) + ", sameWorld=" + (mc.theWorld == w) + ", kept=" + keeping + ")");
            fakeWorld = null;
            fakePlayer = null;
            fakeSweep = false;
            blackStart = System.nanoTime();
            enter(BLACK);
            return;
        }
        // The fake world is never ticked: pin every entity where it stands so interpolation cannot jitter.
        for (Entity e : w.loadedEntityList) {
            e.prevPosX = e.lastTickPosX = e.posX;
            e.prevPosY = e.lastTickPosY = e.posY;
            e.prevPosZ = e.lastTickPosZ = e.posZ;
            e.prevRotationYaw = e.rotationYaw;
            e.prevRotationPitch = e.rotationPitch;
            if (e instanceof EntityLivingBase) {
                EntityLivingBase l = (EntityLivingBase) e;
                l.prevRenderYawOffset = l.renderYawOffset;
                l.prevRotationYawHead = l.rotationYawHead;
                l.prevLimbSwingAmount = l.limbSwingAmount;
                l.prevSwingProgress = l.swingProgress;
            }
        }
        released.clear();
        keeping = true;
        // The player object may be moved into the new world (JoinGame reuses it), so the fake world
        // is seen through its own camera at the departure point; the old player is hidden meanwhile.
        EntityOtherPlayerMP cam = new EntityOtherPlayerMP(w, p.getGameProfile());
        cam.setLocationAndAngles(centerX, centerY, centerZ, p.rotationYaw, p.rotationPitch);
        cam.rotationYawHead = cam.prevRotationYawHead = p.rotationYaw;
        cam.setInvisible(true);
        fakeWasInvisible = p.isInvisible();
        p.setInvisible(true);
        fakeCam = cam;
        lookPlayer = null; // fresh free-look baseline for this camera
        sweepFar = 0.0F;
        enter(SWEEP);
        System.out.println("[NeoRaven] Warp Transition: fake world kept with "
                + w.getChunkProvider().getLoadedChunkCount() + " chunks");
    }

    /** Inward sweep over the fake world, drawn in its own world pass (the swap below is active). */
    private void sweepFake() {
        double reach = reach();
        if (sweepFar <= 0.0F) {
            double measured = terrainReach(); // CPU only: no GPU readback stall on the first frame
            sweepFar = (float) Math.max(16.0, Math.min(reach, measured > 0.0 ? measured + 3.0 : reach));
            System.out.println("[NeoRaven] Warp Transition: fake world sweep started from " + (int) sweepFar + " blocks");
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
            blackStart = System.nanoTime();
            enter(BLACK); // the renderer goes back to the real world at the end of this frame
        }
        renderer.render(this, false);
    }

    /**
     * Unloads every fake-world chunk column the sweep has fully blacked out. The shader turns cells
     * pure black two bands past the front; horizontal distance never exceeds the 3D distance it uses,
     * so a column whose nearest point is beyond that is black from top to bottom.
     */
    private void releaseSwept() {
        WorldClient w = fakeWorld;
        if (w == null) return;
        double limit = radius + BAND * 2.0 + 1.0;
        int r = mc.gameSettings.renderDistanceChunks + 2;
        int ccx = MathHelper.floor_double(centerX) >> 4, ccz = MathHelper.floor_double(centerZ) >> 4;
        for (int cx = ccx - r; cx <= ccx + r; cx++) {
            for (int cz = ccz - r; cz <= ccz + r; cz++) {
                Long key = ChunkCoordIntPair.chunkXZ2Int(cx, cz);
                if (released.contains(key)) continue;
                double nx = Math.max(cx * 16.0, Math.min(centerX, cx * 16.0 + 16.0));
                double nz = Math.max(cz * 16.0, Math.min(centerZ, cz * 16.0 + 16.0));
                double dx = centerX - nx, dz = centerZ - nz;
                if (dx * dx + dz * dz <= limit * limit) continue;
                released.add(key);
                Chunk chunk = w.getChunkProvider().provideChunk(cx, cz);
                if (chunk == null || chunk.isEmpty()) continue;
                w.doPreChunk(cx, cz, false); // drops the chunk and empties its meshes
            }
        }
    }

    /** Hands the renderer to the real world and lets the fake world go. Never call while swapped. */
    private void endFake() {
        boolean wasKeeping = keeping;
        keeping = false;
        fakeSweep = false;
        EntityPlayerSP fp = fakePlayer;
        if (fp != null && fakeCam != null) fp.setInvisible(fakeWasInvisible);
        fakeCam = null;
        fakeWorld = null;
        fakePlayer = null;
        int freed = released.size();
        released.clear();
        if (wasKeeping) {
            mc.renderGlobal.setWorldAndLoadRenderers(mc.theWorld);
            System.out.println("[NeoRaven] Warp Transition: fake world released (" + freed + " columns freed during the sweep)");
        }
    }

    /** Draws this frame from the fake world: world, player, view and mouse-over are swapped in. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void swapIn(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START || swapped) return;
        WorldClient w = fakeWorld;
        EntityPlayerSP p = fakePlayer;
        if (!keeping || phase != SWEEP || w == null || p == null || fakeCam == null) return;
        savedWorld = mc.theWorld;
        savedPlayer = mc.thePlayer;
        savedView = mc.getRenderViewEntity();
        savedMouseOver = mc.objectMouseOver;
        savedHideGui = mc.gameSettings.hideGUI;
        mc.theWorld = w;
        // The real player keeps taking the mouse; the departure camera copies its view (free look).
        mc.setRenderViewEntity(fakeCam);
        mc.objectMouseOver = null;
        mc.gameSettings.hideGUI = true;
        swapped = true;
    }

    /** Puts the real client state back, then releases blacked-out chunks or ends the fake world. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void swapOut(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (swapped) {
            swapped = false;
            mc.theWorld = savedWorld;
            mc.thePlayer = savedPlayer;
            mc.setRenderViewEntity(savedView);
            mc.objectMouseOver = savedMouseOver;
            mc.gameSettings.hideGUI = savedHideGui;
            savedWorld = null;
            savedPlayer = null;
            savedView = null;
            savedMouseOver = null;
        }
        if (keeping) {
            int p = phase;
            if (p == SWEEP) releaseSwept();
            else if (p != CAPTURE) endFake(); // never before the sweep has even started
        }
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
