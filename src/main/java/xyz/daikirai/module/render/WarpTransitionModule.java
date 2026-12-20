package xyz.daikirai.module.render;

import java.lang.ref.WeakReference;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiDownloadTerrain;
import net.minecraft.client.gui.GuiGameOver;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S01PacketJoinGame;
import net.minecraft.network.play.server.S07PacketRespawn;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.network.play.server.S08PacketPlayerPosLook.EnumFlags;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import net.minecraftforge.fml.common.gameevent.TickEvent.RenderTickEvent;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.render.WarpRenderer;

public final class WarpTransitionModule extends VisualModule {
   private static final int IDLE = 0;
   private static final int SWEEP = 1;
   private static final int BLACK = 2;
   private static final int REVEAL = 3;
   private static final double TELEPORT_THRESHOLD = 8.0;
   private static final double BLACK_TIMEOUT = 3.0;
   private static final double COOLDOWN = 2.0;
   private static final double MIN_BLACK = 0.3;
   private static final double BAND = 9.0;
   private static final double PEARL_WINDOW = 10.0;
   private static final double RESPAWN_QUIET = 3.0;
   private static final double JOIN_GRACE = 3.0;
   public final SliderSetting sweepTime = this.slider("Sweep time", 0.25, 0.2, 8.0, 0.05, " s");
   public final SliderSetting expandTime = this.slider("Expand time", 0.25, 0.2, 8.0, 0.05, " s");
   public float radius;
   public float sceneMix = 1.0F;
   public float fade;
   public float far;
   public int mode;
   public double centerX;
   public double centerY;
   public double centerZ;
   private static final WeakReference<Object> NONE = new WeakReference<>(null);
   private final WarpRenderer renderer = new WarpRenderer();
   private int phase = 0;
   private long phaseStart;
   private long idleSince = System.nanoTime() - 10000000000L;
   private WeakReference<Object> fromWorld = NONE;
   private WeakReference<Object> fromPlayer = NONE;
   private float sweepFar;
   private boolean liveSweep;
   private long pearlTime;
   private long quietUntil;
   private int pearlCount = -1;
   private boolean fakeSweep;
   private WorldClient fakeWorld;
   private EntityPlayerSP fakePlayer;
   private float camYaw;
   private float camPitch;
   private boolean keeping;
   private final Set<Long> released = new HashSet<>();
   private boolean swapped;
   private boolean savedHideGui;
   private WorldClient savedWorld;
   private MovingObjectPosition savedMouseOver;
   private EntityPlayerSP pinned;
   private double pX;
   private double pY;
   private double pZ;
   private double pPrevX;
   private double pPrevY;
   private double pPrevZ;
   private double pLastX;
   private double pLastY;
   private double pLastZ;
   private float pYaw;
   private float pPitch;
   private float pPrevYaw;
   private float pPrevPitch;
   private EntityPlayerSP hiddenOld;
   private boolean hiddenOldWasInvisible;
   private static WarpTransitionModule instance;
   private boolean hasDest;
   private double destX;
   private double destY;
   private double destZ;
   private long joinGraceUntil;
   private boolean hasPosition;
   private boolean posLookSeen;

   private double terrainReach() {
      WorldClient w = mc.field_71441_e;
      if (w == null) {
         return 0.0;
      }

      int r = mc.field_71474_y.field_151451_c;
      int ccx = MathHelper.func_76128_c(this.centerX) >> 4;
      int ccz = MathHelper.func_76128_c(this.centerZ) >> 4;
      double best = 0.0;

      for (int cx = ccx - r; cx <= ccx + r; cx++) {
         for (int cz = ccz - r; cz <= ccz + r; cz++) {
            Chunk c = w.func_72863_F().func_73154_d(cx, cz);
            if (c != null && !c.func_76621_g()) {
               double fx = Math.max(Math.abs(cx * 16.0 - this.centerX), Math.abs(cx * 16.0 + 16.0 - this.centerX));
               double fz = Math.max(Math.abs(cz * 16.0 - this.centerZ), Math.abs(cz * 16.0 + 16.0 - this.centerZ));
               best = Math.max(best, Math.sqrt(fx * fx + fz * fz));
            }
         }
      }

      return best;
   }

   public WarpTransitionModule(int key) {
      super("Warp Transition", key);
      instance = this;
   }

   public static boolean keepsRenderer() {
      WarpTransitionModule m = instance;
      return m != null && m.isEnabled() && m.keeping;
   }

   public static void beforeLoadWorld(WorldClient next) {
      WarpTransitionModule m = instance;
      if (m != null) {
         if (next == null) {
            if (m.keeping) {
               m.endFake(null);
            }

            if (m.phase != 0) {
               m.finish();
            }

            m.pearlTime = m.quietUntil = 0L;
            m.pearlCount = -1;
         } else {
            m.joinGraceUntil = System.nanoTime() + 3000000000L;
            m.hasPosition = false;
            m.posLookSeen = false;
            m.idleSince = System.nanoTime();
         }
      }
   }

   public static boolean hidesLoadingScreen() {
      WarpTransitionModule m = instance;
      return m != null && m.isEnabled() && (m.phase == 1 || m.phase == 2);
   }

   @Override
   public void onEnable() {
      this.renderer.reset();
      this.phase = 0;
   }

   @Override
   public void onDisable() {
      this.endFake(mc.field_71441_e);
      this.finish();
      this.renderer.dispose();
   }

   public static void beforePlayPacket(Packet<?> packet) {
      WarpTransitionModule m = instance;
      if (m != null) {
         m.observe(packet);
      }
   }

   private void observe(Packet<?> packet) {
      long now = System.nanoTime();
      boolean spawnCorrection = false;
      if (packet instanceof S08PacketPlayerPosLook) {
         if (this.phase != 0) {
            this.posLookSeen = true;
         }

         spawnCorrection = !this.hasPosition || now < this.joinGraceUntil;
         this.hasPosition = true;
      } else if (packet instanceof S07PacketRespawn) {
         this.hasPosition = false;
      }

      if (this.isEnabled()
         && this.phase == 0
         && mc.field_71439_g != null
         && mc.field_71441_e != null
         && !(mc.field_71462_r instanceof GuiDownloadTerrain)
         && !((now - this.idleSince) * 1.0E-9 < 2.0)
         && now >= this.quietUntil) {
         if (packet instanceof S01PacketJoinGame) {
            this.startTransition(true, "S01 join game (server switch)");
         } else if (packet instanceof S07PacketRespawn) {
            if (!(mc.field_71439_g.func_110143_aJ() <= 0.0F) && !mc.field_71439_g.field_70128_L && !(mc.field_71462_r instanceof GuiGameOver)) {
               if (((S07PacketRespawn)packet).func_149082_c() != mc.field_71439_g.field_71093_bK) {
                  this.startTransition(true, "S07 respawn");
               }
            } else {
               this.quietUntil = now + 3000000000L;
            }
         } else if (packet instanceof S08PacketPlayerPosLook && !spawnCorrection) {
            S08PacketPlayerPosLook position = (S08PacketPlayerPosLook)packet;
            Set<EnumFlags> flags = position.func_179834_f();
            double x = position.func_148932_c() + (flags.contains(EnumFlags.X) ? mc.field_71439_g.field_70165_t : 0.0);
            double y = position.func_148928_d() + (flags.contains(EnumFlags.Y) ? mc.field_71439_g.field_70163_u : 0.0);
            double z = position.func_148933_e() + (flags.contains(EnumFlags.Z) ? mc.field_71439_g.field_70161_v : 0.0);
            double dist2 = mc.field_71439_g.func_70092_e(x, y, z);
            if (dist2 <= 64.0) {
               return;
            }

            if (this.pearlTime != 0L && (now - this.pearlTime) * 1.0E-9 < 10.0) {
               this.pearlTime = 0L;
               return;
            }

            this.destX = x;
            this.destY = y;
            this.destZ = z;
            this.startTransition(false, String.format("S08 %.1f blocks", Math.sqrt(dist2)));
         }
      }
   }

   private void startTransition(boolean crossWorld, String reason) {
      System.out.println("[NeoRaven] Warp Transition triggered by " + reason);
      this.hasDest = !crossWorld;
      this.posLookSeen = false;
      this.fromWorld = new WeakReference<>(mc.field_71441_e);
      this.fromPlayer = new WeakReference<>(mc.field_71439_g);
      this.center();
      this.camYaw = mc.field_71439_g.field_70177_z;
      this.camPitch = mc.field_71439_g.field_70125_A;
      this.sweepFar = 0.0F;
      this.liveSweep = !crossWorld;
      this.fakeSweep = crossWorld;
      if (crossWorld) {
         this.fakeWorld = mc.field_71441_e;
         this.fakePlayer = mc.field_71439_g;
         this.startFake();
      }

      this.enter(1);
   }

   private static float smooth(double a, double b, double x) {
      double t = Math.max(0.0, Math.min(1.0, (x - a) / Math.max(1.0E-6, b - a)));
      return (float)(t * t * (3.0 - 2.0 * t));
   }

   private void enter(int next) {
      this.phaseStart = System.nanoTime();
      this.phase = next;
   }

   private void finish() {
      this.idleSince = System.nanoTime();
      this.phase = 0;
      this.fromWorld = NONE;
      this.fromPlayer = NONE;
      this.liveSweep = false;
   }

   private double elapsed() {
      return (System.nanoTime() - this.phaseStart) * 1.0E-9;
   }

   private double reach() {
      return mc.field_71474_y.field_151451_c * 16.0 + 12.0;
   }

   private void center() {
      if (mc.field_71439_g != null) {
         this.centerX = mc.field_71439_g.field_70165_t;
         this.centerY = mc.field_71439_g.field_70163_u;
         this.centerZ = mc.field_71439_g.field_70161_v;
      }
   }

   private boolean terrainReady() {
      return !mc.field_71441_e.func_175726_f(new BlockPos(mc.field_71439_g)).func_76621_g();
   }

   private boolean arrived() {
      if (mc.field_71439_g == null || mc.field_71441_e == null) {
         return false;
      }

      if (mc.field_71462_r instanceof GuiDownloadTerrain) {
         return false;
      }

      boolean changed = mc.field_71441_e != this.fromWorld.get() || mc.field_71439_g != this.fromPlayer.get();
      if (!this.hasDest) {
         return changed && this.posLookSeen && this.terrainReady();
      }

      if (changed) {
         return this.terrainReady();
      }

      double dx = mc.field_71439_g.field_70165_t - this.destX;
      double dy = mc.field_71439_g.field_70163_u - this.destY;
      double dz = mc.field_71439_g.field_70161_v - this.destZ;
      return dx * dx + dy * dy + dz * dz < 4.0;
   }

   @SubscribeEvent(priority = EventPriority.LOWEST)
   public void world(RenderWorldLastEvent event) {
      if (mc.field_71441_e != null && mc.field_71439_g != null) {
         int current = this.phase;
         if (current == 1) {
            if (this.swapped) {
               this.sweepPinned();
            }
         } else if (current == 3) {
            double t = this.elapsed();
            double expand = Math.max(0.2, this.expandTime.getInput());
            double reach = this.reach();
            double total = reach + 12.0 + 45.0;
            double u = Math.min(1.0, t / expand);
            this.radius = (float)(total * u * u);
            this.far = (float)reach;
            this.sceneMix = smooth(expand * 0.9, expand, t);
            this.fade = 0.0F;
            this.mode = 0;
            if (t >= expand) {
               this.finish();
            } else {
               this.renderer.render(this);
            }
         }
      }
   }

   @SubscribeEvent
   public void tick(ClientTickEvent event) {
      if (event.phase == Phase.START) {
         this.trackPearls();
         if (this.phase != 0) {
            if (mc.func_147114_u() == null) {
               this.endFake(mc.field_71441_e);
               this.finish();
            } else {
               if (this.phase == 1
                  && (this.liveSweep && mc.field_71441_e != this.fromWorld.get() || this.elapsed() >= Math.max(0.2, this.sweepTime.getInput()) + 0.1)) {
                  this.endFake(mc.field_71441_e);
                  this.enter(2);
               }
            }
         }
      }
   }

   @SubscribeEvent(priority = EventPriority.LOWEST)
   public void overlay(RenderTickEvent event) {
      if (event.phase == Phase.END) {
         if (this.phase == 2) {
            double time = this.elapsed();
            if (time >= 3.0 && !this.arrived()) {
               this.finish();
            } else {
               this.renderer.black();
               if (time >= 0.3 && this.arrived()) {
                  this.center();
                  this.mode = 0;
                  this.radius = 0.0F;
                  this.sceneMix = 0.0F;
                  this.fade = 0.0F;
                  this.enter(3);
               }
            }
         }
      }
   }

   private void startFake() {
      WorldClient w = this.fakeWorld;

      for (Entity e : w.field_72996_f) {
         e.field_70169_q = e.field_70142_S = e.field_70165_t;
         e.field_70167_r = e.field_70137_T = e.field_70163_u;
         e.field_70166_s = e.field_70136_U = e.field_70161_v;
         e.field_70126_B = e.field_70177_z;
         e.field_70127_C = e.field_70125_A;
         if (e instanceof EntityLivingBase) {
            EntityLivingBase l = (EntityLivingBase)e;
            l.field_70760_ar = l.field_70761_aq;
            l.field_70758_at = l.field_70759_as;
            l.field_70722_aY = l.field_70721_aZ;
            l.field_70732_aI = l.field_70733_aJ;
         }
      }

      this.released.clear();
      this.keeping = true;
      System.out.println("[NeoRaven] Warp Transition: departure world kept with " + w.func_72863_F().func_73152_e() + " chunks");
   }

   private void sweepPinned() {
      double reach = this.reach();
      if (this.sweepFar <= 0.0F) {
         double measured = this.terrainReach();
         this.sweepFar = (float)Math.max(16.0, Math.min(reach, measured > 0.0 ? measured + 3.0 : reach));
      }

      double t = this.elapsed();
      double sweep = Math.max(0.2, this.sweepTime.getInput());
      this.far = this.sweepFar;
      this.mode = 1;
      this.radius = (float)(this.far * (1.0 - Math.min(1.0, t / sweep)));
      this.sceneMix = 1.0F;
      this.fade = smooth(sweep * 0.92, sweep, t);
      if (t >= sweep) {
         this.radius = 0.0F;
         this.fade = 1.0F;
         this.enter(2);
      }

      this.renderer.render(this);
   }

   private void releaseSwept() {
      WorldClient w = this.fakeWorld;
      if (w != null && w != mc.field_71441_e) {
         double limit = this.radius + 18.0 + 1.0;
         int r = mc.field_71474_y.field_151451_c + 2;
         int ccx = MathHelper.func_76128_c(this.centerX) >> 4;
         int ccz = MathHelper.func_76128_c(this.centerZ) >> 4;

         for (int cx = ccx - r; cx <= ccx + r; cx++) {
            for (int cz = ccz - r; cz <= ccz + r; cz++) {
               Long key = ChunkCoordIntPair.func_77272_a(cx, cz);
               if (!this.released.contains(key)) {
                  double nx = Math.max(cx * 16.0, Math.min(this.centerX, cx * 16.0 + 16.0));
                  double nz = Math.max(cz * 16.0, Math.min(this.centerZ, cz * 16.0 + 16.0));
                  double dx = this.centerX - nx;
                  double dz = this.centerZ - nz;
                  if (!(dx * dx + dz * dz <= limit * limit)) {
                     this.released.add(key);
                     Chunk chunk = w.func_72863_F().func_73154_d(cx, cz);
                     if (chunk != null && !chunk.func_76621_g()) {
                        w.func_73025_a(cx, cz, false);
                     }
                  }
               }
            }
         }
      }
   }

   private void endFake(WorldClient world) {
      boolean wasKeeping = this.keeping;
      this.keeping = false;
      this.fakeSweep = false;
      this.fakeWorld = null;
      this.fakePlayer = null;
      int freed = this.released.size();
      this.released.clear();
      if (wasKeeping) {
         mc.field_71438_f.func_72732_a(world);
         System.out.println("[NeoRaven] Warp Transition: departure world released (" + freed + " columns freed during the sweep)");
      }
   }

   @SubscribeEvent(priority = EventPriority.HIGHEST)
   public void swapIn(RenderTickEvent event) {
      if (event.phase == Phase.START && !this.swapped && this.phase == 1) {
         EntityPlayerSP pl = mc.field_71439_g;
         if (pl != null && mc.func_175606_aa() == pl) {
            WorldClient w = null;
            if (this.fakeSweep) {
               w = this.fakeWorld;
               if (!this.keeping || w == null) {
                  return;
               }
            } else if (!this.liveSweep) {
               return;
            }

            this.savedWorld = mc.field_71441_e;
            this.savedMouseOver = mc.field_71476_x;
            this.savedHideGui = mc.field_71474_y.field_74319_N;
            if (w != null) {
               mc.field_71441_e = w;
            }

            this.pinned = pl;
            this.pX = pl.field_70165_t;
            this.pY = pl.field_70163_u;
            this.pZ = pl.field_70161_v;
            this.pPrevX = pl.field_70169_q;
            this.pPrevY = pl.field_70167_r;
            this.pPrevZ = pl.field_70166_s;
            this.pLastX = pl.field_70142_S;
            this.pLastY = pl.field_70137_T;
            this.pLastZ = pl.field_70136_U;
            this.pYaw = pl.field_70177_z;
            this.pPitch = pl.field_70125_A;
            this.pPrevYaw = pl.field_70126_B;
            this.pPrevPitch = pl.field_70127_C;
            pl.field_70165_t = pl.field_70169_q = pl.field_70142_S = this.centerX;
            pl.field_70163_u = pl.field_70167_r = pl.field_70137_T = this.centerY;
            pl.field_70161_v = pl.field_70166_s = pl.field_70136_U = this.centerZ;
            pl.field_70177_z = pl.field_70126_B = this.camYaw;
            pl.field_70125_A = pl.field_70127_C = this.camPitch;
            EntityPlayerSP old = this.fakePlayer;
            if (w != null && old != null && old != pl) {
               this.hiddenOld = old;
               this.hiddenOldWasInvisible = old.func_82150_aj();
               old.func_82142_c(true);
            }

            mc.field_71476_x = null;
            mc.field_71474_y.field_74319_N = true;
            this.swapped = true;
         }
      }
   }

   @SubscribeEvent(priority = EventPriority.LOWEST)
   public void swapOut(RenderTickEvent event) {
      if (event.phase == Phase.END) {
         if (this.swapped) {
            this.swapped = false;
            EntityPlayerSP pl = this.pinned;
            this.pinned = null;
            if (pl != null) {
               float dYaw = pl.field_70177_z - this.camYaw;
               float dPitch = pl.field_70125_A - this.camPitch;
               this.camYaw = pl.field_70177_z;
               this.camPitch = pl.field_70125_A;
               pl.field_70165_t = this.pX;
               pl.field_70163_u = this.pY;
               pl.field_70161_v = this.pZ;
               pl.field_70169_q = this.pPrevX;
               pl.field_70167_r = this.pPrevY;
               pl.field_70166_s = this.pPrevZ;
               pl.field_70142_S = this.pLastX;
               pl.field_70137_T = this.pLastY;
               pl.field_70136_U = this.pLastZ;
               pl.field_70177_z = this.pYaw + dYaw;
               pl.field_70126_B = this.pPrevYaw + dYaw;
               pl.field_70125_A = MathHelper.func_76131_a(this.pPitch + dPitch, -90.0F, 90.0F);
               pl.field_70127_C = MathHelper.func_76131_a(this.pPrevPitch + dPitch, -90.0F, 90.0F);
            }

            if (this.hiddenOld != null) {
               this.hiddenOld.func_82142_c(this.hiddenOldWasInvisible);
               this.hiddenOld = null;
            }

            mc.field_71441_e = this.savedWorld;
            mc.field_71476_x = this.savedMouseOver;
            mc.field_71474_y.field_74319_N = this.savedHideGui;
            this.savedWorld = null;
            this.savedMouseOver = null;
         }

         if (this.keeping) {
            if (this.phase == 1) {
               this.releaseSwept();
            } else {
               this.endFake(mc.field_71441_e);
            }
         }
      }
   }

   private void trackPearls() {
      if (mc.field_71439_g == null) {
         this.pearlCount = -1;
      } else {
         int count = 0;

         for (ItemStack stack : mc.field_71439_g.field_71071_by.field_70462_a) {
            if (stack != null && stack.func_77973_b() == Items.field_151079_bi) {
               count += stack.field_77994_a;
            }
         }

         if (this.pearlCount >= 0 && count < this.pearlCount && mc.field_71462_r == null) {
            this.pearlTime = System.nanoTime();
         }

         this.pearlCount = count;
         ItemStack held = mc.field_71439_g.func_70694_bm();
         if (held != null && held.func_77973_b() == Items.field_151079_bi && mc.field_71462_r == null && mc.field_71474_y.field_74313_G.func_151470_d()) {
            this.pearlTime = System.nanoTime();
         }
      }
   }

   @SubscribeEvent
   public void hand(RenderHandEvent event) {
      if (this.phase != 0 && (this.phase != 3 || this.sceneMix < 0.85F)) {
         event.setCanceled(true);
      }
   }
}
