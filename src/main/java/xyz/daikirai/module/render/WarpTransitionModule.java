package xyz.daikirai.module.render;

import java.lang.ref.WeakReference;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.gui.GuiDownloadTerrain;
import net.minecraft.client.gui.GuiGameOver;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S01PacketJoinGame;
import net.minecraft.network.play.server.S07PacketRespawn;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.WarpRenderer;

/**
 * Teleport transition triggered by a world change (S01/S07) or a far server-forced move (S08).
 *
 * <p>Packets stay in the normal play handler's order. During the inward sweep every render frame
 * is drawn from the departure point: the real player is pinned
 * there for the frame only (and, after a world switch, the departure world is swapped in for the frame),
 * then everything is put back. No camera entity is created and the render view entity never changes.
 * After black, the new world is revealed from the player's feet outward.</p>
 */
public final class WarpTransitionModule extends VisualModule {
    private static final int IDLE = 0, SWEEP = 1, BLACK = 2, REVEAL = 3;

    /** Minimum displacement (blocks) for an S08 to count as a teleport, not a rubber-band. */
    private static final double TELEPORT_THRESHOLD = 8.0;
    /** Longest time to stay black if a server never sends a usable arrival. */
    private static final double BLACK_TIMEOUT = 3.0;
    /** Quiet period after a transition during which nothing can trigger a new one. */
    private static final double COOLDOWN = 2.0;
    /** Black is always shown at least this long between the sweep and the reveal. */
    private static final double MIN_BLACK = 0.3;
    /** Width of the glowing wave front in blocks, as in onyx_warp.fsh. */
    private static final double BAND = 9.0;
    /** A far S08 this soon after throwing an ender pearl is the pearl landing, not a warp. */
    private static final double PEARL_WINDOW = 10.0;
    /** Nothing triggers this long after a death respawn (the respawn S07 and its S08). */
    private static final double RESPAWN_QUIET = 3.0;
    /**
     * Nothing an S08 says triggers this soon after a world is loaded. The client is placed at a default
     * spawn by {@code handleJoinGame} and the first S08 then moves it to the real position, which reads as
     * a several-hundred-block teleport and played a full transition on every single join.
     */
    private static final double JOIN_GRACE = 3.0;

    public final SliderSetting sweepTime  = slider("Sweep time",  0.25, 0.2, 8.0, 0.05, " s");
    public final SliderSetting expandTime = slider("Expand time", 0.25, 0.2, 8.0, 0.05, " s");

    /** Shader inputs written here on the render thread, consumed by WarpRenderer on the same thread. */
    public float radius, sceneMix = 1.0F, fade;
    /** Far edge of the active scan, blocks; the sky sits one band past it. */
    public float far;
    /** 1 = inward sweep over the departure world; 0 = outward reveal of the new world. */
    public int mode;
    public double centerX, centerY, centerZ;

    private static final WeakReference<Object> NONE = new WeakReference<Object>(null);

    private final WarpRenderer renderer = new WarpRenderer();
    private int phase = IDLE;
    private long phaseStart;
    private long idleSince = System.nanoTime() - 10_000_000_000L;
    /** Weak, so a departed world is never kept alive by the transition. */
    private WeakReference<Object> fromWorld = NONE, fromPlayer = NONE;
    /** Distance of the farthest loaded terrain around the departure point: where the sweep starts. */
    private float sweepFar;
    /** Same-world warp: the sweep renders the live old world from the departure point. */
    private boolean liveSweep;
    private long pearlTime, quietUntil;
    private int pearlCount = -1;

    /**
     * Cross-world: the departure WorldClient is kept and the renderer stays on it (with its already
     * compiled meshes) while the client moves on to the new world. Strong references only between the
     * trigger and the end of the sweep.
     */
    private boolean fakeSweep;
    private WorldClient fakeWorld;
    private EntityPlayerSP fakePlayer;

    /** Direction the departure view looks along. Only mouse movement turns it; a server-set rotation never does. */
    private float camYaw, camPitch;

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
    /** The renderer is held on the departure world: Minecraft.loadWorld must not rebind it. */
    private boolean keeping;
    /** Chunk columns of the departure world already released (fully black). */
    private final Set<Long> released = new HashSet<Long>();

    /** Real client state put aside while this frame is drawn from the departure point. */
    private boolean swapped, savedHideGui;
    private WorldClient savedWorld;
    private MovingObjectPosition savedMouseOver;
    private EntityPlayerSP pinned;
    private double pX, pY, pZ, pPrevX, pPrevY, pPrevZ, pLastX, pLastY, pLastZ;
    private float pYaw, pPitch, pPrevYaw, pPrevPitch;
    /** The departure world's own player object, when it is not the current player: hidden for the frame. */
    private EntityPlayerSP hiddenOld;
    private boolean hiddenOldWasInvisible;

    private static WarpTransitionModule instance;
    private boolean hasDest;
    private double destX, destY, destZ;

    public WarpTransitionModule(int key) {
        super("Warp Transition", key);
        instance = this;
    }

    /** Minecraft.loadWorld keeps the renderer on the departure world while this is true. */
    public static boolean keepsRenderer() {
        WarpTransitionModule m = instance;
        return m != null && m.isEnabled() && m.keeping;
    }

    /** Called at the head of Minecraft.loadWorld (client thread), before the renderer is rebound. */
    public static void beforeLoadWorld(WorldClient next) {
        WarpTransitionModule m = instance;
        if (m == null) return;
        if (next == null) {
            if (m.keeping) m.endFake(null);
            if (m.phase != IDLE) m.finish();
            m.pearlTime = m.quietUntil = 0;
            m.pearlCount = -1;
            return;
        }
        // A fresh world always starts with a spawn correction, never with a warp. Re-arm the cooldown
        // too: idleSince is seeded ten seconds in the past so that the very first join has no guard.
        m.joinGraceUntil = System.nanoTime() + (long) (JOIN_GRACE * 1e9);
        m.hasPosition = false;
        m.posLookSeen = false;
        m.idleSince = System.nanoTime();
    }

    /** Until this passes, an S08 can only be the join spawn correction. */
    private long joinGraceUntil;
    /** Whether a position has been applied since the current world was loaded. */
    private boolean hasPosition;

    /** The transition covers the screen, so the terrain loading screen is not drawn. */
    public static boolean hidesLoadingScreen() {
        WarpTransitionModule m = instance;
        return m != null && m.isEnabled() && (m.phase == SWEEP || m.phase == BLACK);
    }

    @Override public void onEnable() {
        renderer.reset();
        phase = IDLE;
    }

    @Override public void onDisable() {
        endFake(mc.theWorld);
        finish();
        renderer.dispose();
    }

    /** Observes only the packets being applied by NetHandlerPlayClient, on the client thread. */
    public static void beforePlayPacket(Packet<?> packet) {
        WarpTransitionModule m = instance;
        if (m != null) m.observe(packet);
    }

    private void observe(Packet<?> packet) {
        long now = System.nanoTime();
        boolean spawnCorrection = false;
        if (packet instanceof S08PacketPlayerPosLook) {
            if (phase != IDLE) posLookSeen = true;
            spawnCorrection = !hasPosition || now < joinGraceUntil;
            hasPosition = true;
        } else if (packet instanceof S07PacketRespawn) {
            hasPosition = false;
        }
        if (!isEnabled() || phase != IDLE || mc.thePlayer == null || mc.theWorld == null
                || mc.currentScreen instanceof GuiDownloadTerrain
                || (now - idleSince) * 1e-9 < COOLDOWN || now < quietUntil) return;

        if (packet instanceof S01PacketJoinGame) {
            startTransition(true, "S01 join game (server switch)");
        } else if (packet instanceof S07PacketRespawn) {
            if (mc.thePlayer.getHealth() <= 0.0F || mc.thePlayer.isDead || mc.currentScreen instanceof GuiGameOver) {
                quietUntil = now + (long) (RESPAWN_QUIET * 1e9);
            } else if (((S07PacketRespawn) packet).getDimensionID() != mc.thePlayer.dimension) {
                startTransition(true, "S07 respawn");
            }
        } else if (packet instanceof S08PacketPlayerPosLook && !spawnCorrection) {
            S08PacketPlayerPosLook position = (S08PacketPlayerPosLook) packet;
            Set<S08PacketPlayerPosLook.EnumFlags> flags = position.func_179834_f();
            double x = position.getX() + (flags.contains(S08PacketPlayerPosLook.EnumFlags.X) ? mc.thePlayer.posX : 0.0);
            double y = position.getY() + (flags.contains(S08PacketPlayerPosLook.EnumFlags.Y) ? mc.thePlayer.posY : 0.0);
            double z = position.getZ() + (flags.contains(S08PacketPlayerPosLook.EnumFlags.Z) ? mc.thePlayer.posZ : 0.0);
            double dist2 = mc.thePlayer.getDistanceSq(x, y, z);
            if (dist2 <= TELEPORT_THRESHOLD * TELEPORT_THRESHOLD) return;
            if (pearlTime != 0L && (now - pearlTime) * 1e-9 < PEARL_WINDOW) {
                pearlTime = 0L;
                return;
            }
            destX = x;
            destY = y;
            destZ = z;
            startTransition(false, String.format("S08 %.1f blocks", Math.sqrt(dist2)));
        }
    }

    private void startTransition(boolean crossWorld, String reason) {
        System.out.println("[NeoRaven] Warp Transition triggered by " + reason);
        hasDest = !crossWorld;
        posLookSeen = false;
        fromWorld = new WeakReference<Object>(mc.theWorld);
        fromPlayer = new WeakReference<Object>(mc.thePlayer);
        center();
        camYaw = mc.thePlayer.rotationYaw;
        camPitch = mc.thePlayer.rotationPitch;
        sweepFar = 0.0F;
        liveSweep = !crossWorld;
        fakeSweep = crossWorld;
        if (crossWorld) {
            fakeWorld = mc.theWorld;
            fakePlayer = mc.thePlayer;
            startFake();
        }
        enter(SWEEP);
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
        liveSweep = false;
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
    private boolean posLookSeen;

    /** The chunk under the player has arrived, so the reveal has terrain to show. */
    private boolean terrainReady() {
        return !mc.theWorld.getChunkFromBlockCoords(new net.minecraft.util.BlockPos(mc.thePlayer)).isEmpty();
    }

    /**
     * The new world / position is applied and its terrain is there. The terrain screen is not opened
     * during a warp, so cross-world arrival is: world switched, new position received, chunk loaded.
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

    /** Drives the sweep (inside the departure-point frame) and the reveal. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void world(RenderWorldLastEvent event) {
        if (mc.theWorld == null || mc.thePlayer == null) return;
        int current = phase;
        if (current == SWEEP) {
            if (swapped) sweepPinned();
            return;
        }
        if (current != REVEAL) return;
        double t = elapsed();
        double expand = Math.max(0.2, expandTime.getInput());
        double reach = reach();
        // The front starts on the player's own block and eases out, so the first moments stay close.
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
        renderer.render(this);
    }

    /** Ends stale transitions when the connection or the departure view disappears. */
    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        trackPearls();
        if (phase == IDLE) return;
        if (mc.getNetHandler() == null) {
            endFake(mc.theWorld);
            finish();
            return;
        }
        if (phase == SWEEP && (liveSweep && mc.theWorld != fromWorld.get()
                || elapsed() >= Math.max(0.2, sweepTime.getInput()) + 0.1)) {
            // The world render may not run while the game is minimized or the camera is switched.
            endFake(mc.theWorld);
            enter(BLACK);
        }
    }

    /** Draws black over the finished frame until the new world can be revealed. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void overlay(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (phase != BLACK) return;
        double time = elapsed();
        if (time >= BLACK_TIMEOUT && !arrived()) {
            finish();
            return;
        }
        renderer.black();
        if (!hasDest && (mc.currentScreen == null || mc.currentScreen instanceof xyz.daikirai.gui.onyx.WorldTransferScreen)) {
            xyz.daikirai.gui.onyx.WorldTransferScreen.drawWarpStatus();
        }
        if (time >= MIN_BLACK && arrived()) {
            center();
            mode = 0;
            radius = 0.0F;
            sceneMix = 0.0F;
            fade = 0.0F;
            enter(REVEAL);
        }
    }

    /** Cross-world: keep the departure world; the renderer stays on it during the sweep. */
    private void startFake() {
        WorldClient w = fakeWorld;
        // The departure world is never ticked: pin every entity where it stands so interpolation cannot jitter.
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
        System.out.println("[NeoRaven] Warp Transition: departure world kept with "
                + w.getChunkProvider().getLoadedChunkCount() + " chunks");
    }

    /** Inward sweep over the departure world, inside a frame drawn from the departure point. */
    private void sweepPinned() {
        double reach = reach();
        if (sweepFar <= 0.0F) {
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
            enter(BLACK); // the real state is put back at the end of this frame
        }
        renderer.render(this);
    }

    /**
     * Unloads every departure-world chunk column the sweep has fully blacked out. The shader turns cells
     * pure black two bands past the front; horizontal distance never exceeds the 3D distance it uses,
     * so a column whose nearest point is beyond that is black from top to bottom.
     *
     * <p>Only ever the world the player has left. A column dropped here is gone from the client's
     * chunk provider for good - 1.8.9 has no chunk request packet, so nothing asks for it again until
     * the server re-sends it - and the next mesh rebuild compiles an empty one, which is what the
     * "world full of see-through blocks" reports were. Doing that to the world the player is standing
     * in is therefore never allowed, whatever state the fields are in.</p>
     */
    private void releaseSwept() {
        WorldClient w = fakeWorld;
        if (w == null || w == mc.theWorld) return;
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

    /** Hands the renderer to the real world and lets the departure world go. Never call while swapped. */
    private void endFake(WorldClient world) {
        boolean wasKeeping = keeping;
        keeping = false;
        fakeSweep = false;
        fakeWorld = null;
        fakePlayer = null;
        int freed = released.size();
        released.clear();
        if (wasKeeping) {
            mc.renderGlobal.setWorldAndLoadRenderers(world);
            System.out.println("[NeoRaven] Warp Transition: departure world released (" + freed + " columns freed during the sweep)");
        }
    }

    /**
     * Draws this frame from the departure point: the real player is pinned there with the free-look
     * rotation, and after a world switch the departure world is swapped in. All of it is undone in swapOut.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void swapIn(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START || swapped || phase != SWEEP) return;
        EntityPlayerSP pl = mc.thePlayer;
        if (pl == null || mc.getRenderViewEntity() != pl) return;
        WorldClient w = null;
        if (fakeSweep) {
            w = fakeWorld;
            if (!keeping || w == null) return;
        } else if (!liveSweep) {
            return;
        }
        savedWorld = mc.theWorld;
        savedMouseOver = mc.objectMouseOver;
        savedHideGui = mc.gameSettings.hideGUI;
        if (w != null) mc.theWorld = w;

        pinned = pl;
        pX = pl.posX; pY = pl.posY; pZ = pl.posZ;
        pPrevX = pl.prevPosX; pPrevY = pl.prevPosY; pPrevZ = pl.prevPosZ;
        pLastX = pl.lastTickPosX; pLastY = pl.lastTickPosY; pLastZ = pl.lastTickPosZ;
        pYaw = pl.rotationYaw; pPitch = pl.rotationPitch;
        pPrevYaw = pl.prevRotationYaw; pPrevPitch = pl.prevRotationPitch;
        pl.posX = pl.prevPosX = pl.lastTickPosX = centerX;
        pl.posY = pl.prevPosY = pl.lastTickPosY = centerY;
        pl.posZ = pl.prevPosZ = pl.lastTickPosZ = centerZ;
        pl.rotationYaw = pl.prevRotationYaw = camYaw;
        pl.rotationPitch = pl.prevRotationPitch = camPitch;

        // The departure world's own player, if the client made a new one, stands where the view is.
        EntityPlayerSP old = fakePlayer;
        if (w != null && old != null && old != pl) {
            hiddenOld = old;
            hiddenOldWasInvisible = old.isInvisible();
            old.setInvisible(true);
        }
        mc.objectMouseOver = null;
        mc.gameSettings.hideGUI = true;
        swapped = true;
    }

    /** Puts the real client state back (keeping this frame's mouse turn), then frees blacked-out chunks. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void swapOut(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (swapped) {
            swapped = false;
            EntityPlayerSP pl = pinned;
            pinned = null;
            if (pl != null) {
                // Whatever the mouse added this frame turns both the departure view and the real player.
                float dYaw = pl.rotationYaw - camYaw;
                float dPitch = pl.rotationPitch - camPitch;
                camYaw = pl.rotationYaw;
                camPitch = pl.rotationPitch;
                pl.posX = pX; pl.posY = pY; pl.posZ = pZ;
                pl.prevPosX = pPrevX; pl.prevPosY = pPrevY; pl.prevPosZ = pPrevZ;
                pl.lastTickPosX = pLastX; pl.lastTickPosY = pLastY; pl.lastTickPosZ = pLastZ;
                pl.rotationYaw = pYaw + dYaw;
                pl.prevRotationYaw = pPrevYaw + dYaw;
                pl.rotationPitch = MathHelper.clamp_float(pPitch + dPitch, -90.0F, 90.0F);
                pl.prevRotationPitch = MathHelper.clamp_float(pPrevPitch + dPitch, -90.0F, 90.0F);
            }
            if (hiddenOld != null) {
                hiddenOld.setInvisible(hiddenOldWasInvisible);
                hiddenOld = null;
            }
            mc.theWorld = savedWorld;
            mc.objectMouseOver = savedMouseOver;
            mc.gameSettings.hideGUI = savedHideGui;
            savedWorld = null;
            savedMouseOver = null;
        }
        if (keeping) {
            if (phase == SWEEP) releaseSwept();
            else endFake(mc.theWorld);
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
