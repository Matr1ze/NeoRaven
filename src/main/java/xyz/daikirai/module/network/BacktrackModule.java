package xyz.daikirai.module.network;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.TreeMap;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.network.play.INetHandlerPlayClient;
import net.minecraft.network.play.server.S02PacketChat;
import net.minecraft.network.play.server.S06PacketUpdateHealth;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S14PacketEntity;
import net.minecraft.network.play.server.S18PacketEntityTeleport;
import net.minecraft.network.play.server.S19PacketEntityStatus;
import net.minecraft.network.play.server.S22PacketMultiBlockChange;
import net.minecraft.network.play.server.S23PacketBlockChange;
import net.minecraft.network.play.server.S29PacketSoundEffect;
import net.minecraft.network.play.server.S2APacketParticles;
import net.minecraft.network.play.server.S3BPacketScoreboardObjective;
import net.minecraft.network.play.server.S3CPacketUpdateScore;
import net.minecraft.network.play.server.S3DPacketDisplayScoreboard;
import net.minecraft.network.play.server.S3EPacketTeams;
import net.minecraft.network.play.server.S40PacketDisconnect;
import net.minecraft.network.play.server.S14PacketEntity.S15PacketEntityRelMove;
import net.minecraft.network.play.server.S14PacketEntity.S16PacketEntityLook;
import net.minecraft.network.play.server.S14PacketEntity.S17PacketEntityLookMove;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.hook.Hooks;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.SettingsModule;
import xyz.daikirai.module.combat.AimAssistModule;
import xyz.daikirai.module.combat.AntiKnockbackModule;
import xyz.daikirai.module.combat.KillAuraModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.module.world.AntiBotModule;
import xyz.daikirai.util.MathUtils;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.RenderUtils;
import xyz.daikirai.util.RotationUtils;
import xyz.daikirai.util.Theme;

public class BacktrackModule extends Module {
   public static BacktrackModule instance;
   public static SliderSetting delay;
   public static SliderSetting distanceMin;
   public static SliderSetting distanceMax;
   public static SliderSetting cooldown;
   public static SliderSetting fov;
   public static ButtonSetting disableAdventure;
   public static ButtonSetting disableWhileChasing;
   public static ButtonSetting flushOnDamage;
   public static ButtonSetting ignoreTeammates;
   public static ButtonSetting showServerPosition;
   public static ButtonSetting onlyHittable;
   public static ButtonSetting onlyMovement;
   public static ButtonSetting weaponOnly;
   private static final TreeMap<Integer, List<Packet<?>>> held = new TreeMap<>();
   private static final Object LOCK = new Object();
   private static int tick;
   private static volatile int delayTicks;
   public static volatile boolean holding;
   private static volatile boolean ready;
   public static volatile EntityLivingBase target;
   private static volatile Vec3 serverPos;
   public static volatile EntityLivingBase ghost;
   private static volatile Packet<?> processing;
   private static volatile long lastFlush;
   private static double minRange;
   private static double maxRange;
   private static double maxRangeSq;
   private static double scanRangeSq;

   public BacktrackModule(int key) {
      super("Backtrack", Category.network, key);
      instance = this;
      this.lite = true;
   }

   private static Minecraft mc() {
      return Minecraft.func_71410_x();
   }

   @Override
   public void link() {
      delay = (SliderSetting)ModuleManager.setting(this, "Delay");
      distanceMin = (SliderSetting)ModuleManager.setting(this, "Distance (min)");
      distanceMax = (SliderSetting)ModuleManager.setting(this, "Distance (max)");
      cooldown = (SliderSetting)ModuleManager.setting(this, "Cooldown");
      fov = (SliderSetting)ModuleManager.setting(this, "FOV");
      disableAdventure = (ButtonSetting)ModuleManager.setting(this, "Disable adventure");
      disableWhileChasing = (ButtonSetting)ModuleManager.setting(this, "Disable while chasing");
      flushOnDamage = (ButtonSetting)ModuleManager.setting(this, "Flush on damage");
      ignoreTeammates = (ButtonSetting)ModuleManager.setting(this, "Ignore teammates");
      showServerPosition = (ButtonSetting)ModuleManager.setting(this, "Show server position");
      onlyHittable = (ButtonSetting)ModuleManager.setting(this, "Only hittable");
      onlyMovement = (ButtonSetting)ModuleManager.setting(this, "Only movement");
      weaponOnly = (ButtonSetting)ModuleManager.setting(this, "Weapon only");
      this.guiUpdate();
   }

   @Override
   public Entity getTarget() {
      return target;
   }

   private static boolean canStart() {
      return !FreezeModule.frozen && AntiKnockbackModule.delayUntil.get() == 0L
         ? !cooldown.isNotDefault() || Math.abs(System.currentTimeMillis() - lastFlush) > cooldown.getInput() * 1000.0 - 20.0
         : false;
   }

   private static void start() {
      delayTicks = Math.max(1, (int)delay.getInput() / 50);
      updateServerPos();
      holding = true;
      if (showServerPosition.isToggled()) {
         makeGhost(target);
      }
   }

   @Override
   public void onDisable() {
      flush();
   }

   @Override
   public String getInfo() {
      return delay.getDisplay(false);
   }

   private static boolean passesThrough(Packet<?> packet) {
      return packet instanceof S02PacketChat
         || packet instanceof S06PacketUpdateHealth
         || packet instanceof S16PacketEntityLook
         || packet instanceof S19PacketEntityStatus
         || packet instanceof S22PacketMultiBlockChange
         || packet instanceof S23PacketBlockChange
         || packet instanceof S29PacketSoundEffect
         || packet instanceof S2APacketParticles
         || packet instanceof S3BPacketScoreboardObjective
         || packet instanceof S3CPacketUpdateScore
         || packet instanceof S3DPacketDisplayScoreboard
         || packet instanceof S3EPacketTeams;
   }

   public static void flush() {
      ArrayList<Packet<?>> list = null;
      synchronized (LOCK) {
         if (!held.isEmpty()) {
            int n = held.size();

            for (List<Packet<?>> packets : held.values()) {
               if (!packets.isEmpty()) {
                  if (list == null) {
                     list = new ArrayList<>();
                  }

                  list.addAll(packets);
                  packets.clear();
               }
            }

            if (held.size() > n) {
               Chat.print(MathUtils.timeDigits() + " &cbacktrack e1 t=" + tick + " s1=" + n + " s2= " + held.size());
            }

            for (Entry<Integer, List<Packet<?>>> entry : held.entrySet()) {
               List<Packet<?>> packets = entry.getValue();
               if (!packets.isEmpty()) {
                  Packet<?> packet = packets.get(0);
                  Chat.print(
                     MathUtils.timeDigits()
                        + " &cbacktrack e2 t="
                        + tick
                        + " s="
                        + held.size()
                        + " p="
                        + packets.size()
                        + " f="
                        + packet.getClass().getSimpleName()
                  );
               }
            }

            held.clear();
         }

         reset();
      }

      if (list != null) {
         process(list);
      }
   }

   private static boolean valid(EntityLivingBase e) {
      return onlyHittable.isToggled() && e.field_70737_aN > SettingsModule.hittableHurtTime.getInput()
         ? false
         : !disableWhileChasing.isToggled() || !PlayerUtils.awayFromPlayer(e);
   }

   @Override
   public void guiUpdate() {
      SliderSetting.order(distanceMin, distanceMax);
      minRange = distanceMin.getInput();
      maxRange = distanceMax.getInput();
      double d = maxRange + 1.2;
      double d2 = maxRange + 2.5;
      maxRangeSq = d * d;
      scanRangeSq = d2 * d2;
   }

   private static void reset() {
      ready = false;
      holding = false;
      ghost = null;
      target = null;
      tick = 0;
      lastFlush = System.currentTimeMillis();
   }

   private static boolean targetValid() {
      Minecraft mc = mc();
      if (Chat.inWorld() && !mc.func_71356_B()) {
         if (target == null || mc.field_71441_e.func_73045_a(target.func_145782_y()) == null || target.field_70725_aQ != 0) {
            return false;
         } else if (mc.field_71462_r != null && !Overlay.ownScreen()) {
            return false;
         } else {
            return !mc.field_71439_g.field_71075_bZ.field_75101_c && (!disableAdventure.isToggled() || !PlayerUtils.isAdventure())
               ? !weaponOnly.isToggled() || PlayerUtils.holdingWeapon()
               : false;
         }
      } else {
         return false;
      }
   }

   private static void updateServerPos() {
      serverPos = new Vec3(target.field_70118_ct / 32.0, target.field_70117_cu / 32.0, target.field_70116_cv / 32.0);
   }

   @Override
   public boolean onReceivePacket(Packet packet, INetHandler handler) {
      Minecraft mc = mc();

      try {
         if (packet == processing || packet == PacketUtils.reprocessing) {
            return true;
         }

         if (handler instanceof INetHandlerPlayClient && Chat.inWorld()) {
            if (holding) {
               boolean flush = packet instanceof S08PacketPlayerPosLook || packet instanceof S40PacketDisconnect;
               if (!flush
                  && flushOnDamage.isToggled()
                  && packet instanceof S12PacketEntityVelocity
                  && ((S12PacketEntityVelocity)packet).func_149412_c() == mc.field_71439_g.func_145782_y()) {
                  flush = true;
               }

               if (flush) {
                  flush();
                  return true;
               }
            } else if (!ready) {
               return true;
            }

            Vec3 pos = serverPos;
            double x = pos.field_72450_a;
            double y = pos.field_72448_b;
            double z = pos.field_72449_c;
            boolean moves = false;
            boolean teleport = false;
            if (packet instanceof S15PacketEntityRelMove || packet instanceof S17PacketEntityLookMove) {
               S14PacketEntity p = (S14PacketEntity)packet;
               Entity entity = p.func_149065_a(mc.field_71441_e);
               if (entity != null && target != null && entity.func_145782_y() == target.func_145782_y()) {
                  moves = true;
                  x += p.func_149062_c() / 32.0;
                  y += p.func_149061_d() / 32.0;
                  z += p.func_149064_e() / 32.0;
               }
            } else if (packet instanceof S18PacketEntityTeleport) {
               S18PacketEntityTeleport p = (S18PacketEntityTeleport)packet;
               if (target != null && p.func_149451_c() == target.func_145782_y()) {
                  teleport = true;
                  moves = true;
                  x = p.func_149449_d() / 32.0;
                  y = p.func_149448_e() / 32.0;
                  z = p.func_149446_f() / 32.0;
               }
            }

            if (moves) {
               boolean flush = true;
               double distSq = mc.field_71439_g.func_70092_e(x, y, z);
               AxisAlignedBB box;
               AxisAlignedBB newBox;
               float[] rot;
               if (distSq <= maxRangeSq
                  && !PlayerUtils.rayHits(
                     target,
                     newBox = (box = target.func_174813_aQ()).func_72317_d(x - target.field_70165_t, y - target.field_70163_u, z - target.field_70161_v),
                     (rot = RotationUtils.toBox(target, newBox))[0],
                     rot[1],
                     minRange
                  )) {
                  boolean inRange = PlayerUtils.rayHits(target, newBox, rot[0], rot[1], maxRange);
                  if (inRange) {
                     AxisAlignedBB oldBox = box.func_72317_d(
                        pos.field_72450_a - target.field_70165_t, pos.field_72448_b - target.field_70163_u, pos.field_72449_c - target.field_70161_v
                     );
                     float[] oldRot = RotationUtils.toBox(target, oldBox);
                     double newDist = PlayerUtils.rayDistanceSq(target, newBox, rot[0], rot[1], maxRange);
                     double oldDist = PlayerUtils.rayDistanceSq(target, oldBox, oldRot[0], oldRot[1], maxRange + 2.0);
                     if (oldDist >= 0.0 && newDist > oldDist && (!teleport || newDist - oldDist < 64.0)) {
                        if (!holding && canStart()) {
                           start();
                        }

                        serverPos = new Vec3(x, y, z);
                        EntityLivingBase g = ghost;
                        if (g instanceof EntityOtherPlayerMP) {
                           g.func_180426_a(x, y, z, 0.0F, 0.0F, 3, teleport);
                        }

                        flush = false;
                     }
                  }
               }

               if (holding && flush) {
                  flush();
                  return true;
               }
            }

            if (!holding || (onlyMovement.isToggled() ? !moves : passesThrough(packet))) {
               return true;
            }

            hold(packet);
            return false;
         } else {
            if (holding) {
               synchronized (LOCK) {
                  held.clear();
                  reset();
               }
            }

            return true;
         }
      } catch (Throwable throwable) {
         Chat.print(MathUtils.timeDigits() + " &cbacktrack e3 " + throwable.getClass().getSimpleName());
         return true;
      }
   }

   private static void hold(Packet<?> packet) {
      synchronized (LOCK) {
         int n = tick + delayTicks;
         List<Packet<?>> list = held.computeIfAbsent(n, k -> new ArrayList<>());
         list.add(packet);
      }
   }

   private static void process(List<Packet<?>> list) {
      if (!list.isEmpty()) {
         for (Packet<?> packet : list) {
            try {
               processing = packet;
               PacketUtils.reprocessing = processing;
               Hooks.onReceive(packet, mc().func_147114_u().func_147298_b().func_150729_e());
            } catch (Throwable throwable) {
               Chat.print(MathUtils.timeDigits() + " &cbacktrack e4 " + packet.getClass().getSimpleName() + " " + throwable.getClass().getSimpleName());
            } finally {
               processing = null;
               PacketUtils.reprocessing = null;
            }
         }
      }
   }

   private static void releaseDue() {
      ArrayList<Packet<?>> list = null;
      synchronized (LOCK) {
         Entry<Integer, List<Packet<?>>> entry;
         if (!held.isEmpty()) {
            for (Iterator<Entry<Integer, List<Packet<?>>>> it = held.entrySet().iterator(); it.hasNext() && tick >= (entry = it.next()).getKey(); it.remove()) {
               List<Packet<?>> packets = entry.getValue();
               if (!packets.isEmpty()) {
                  if (list == null) {
                     list = new ArrayList<>();
                  }

                  list.addAll(packets);
                  packets.clear();
               }
            }
         }

         tick++;
      }

      if (list != null) {
         process(list);
      }
   }

   @Override
   public void guiButtonToggled(ButtonSetting b) {
      if (b == onlyMovement) {
         flush();
      } else if (b == showServerPosition) {
         if (!b.isToggled()) {
            ghost = null;
         } else if (holding) {
            makeGhost(target);
         }
      }
   }

   private static void renderGhost(EntityLivingBase e, float partialTicks) {
      RenderManager rm = mc().func_175598_ae();
      double lx = e.field_70142_S;
      double ly = e.field_70137_T;
      double lz = e.field_70136_U;
      double x = lx + (e.field_70165_t - lx) * partialTicks - rm.field_78730_l;
      double y = ly + (e.field_70163_u - ly) * partialTicks - rm.field_78731_m;
      double z = lz + (e.field_70161_v - lz) * partialTicks - rm.field_78728_n;
      AxisAlignedBB bb = e.func_174813_aQ().func_72314_b(0.1, 0.1, 0.1);
      AxisAlignedBB box = new AxisAlignedBB(
         bb.field_72340_a - e.field_70165_t + x,
         bb.field_72338_b - e.field_70163_u + y,
         bb.field_72339_c - e.field_70161_v + z,
         bb.field_72336_d - e.field_70165_t + x,
         bb.field_72337_e - e.field_70163_u + y,
         bb.field_72334_f - e.field_70161_v + z
      );
      GL11.glBlendFunc(770, 771);
      GL11.glEnable(3042);
      GL11.glDisable(3553);
      int n = Theme.defaultTheme.getRGB(0.0);
      float r = (n >> 16 & 0xFF) / 255.0F;
      float g = (n >> 8 & 0xFF) / 255.0F;
      float b = (n & 0xFF) / 255.0F;
      Render3D.filledBox(box, r, g, b, 0.37F);
      RenderUtils.resetColor();
      GL11.glEnable(3553);
      GL11.glDisable(3042);
   }

   private static EntityLivingBase findTarget() {
      Minecraft mc = mc();
      if (KillAuraModule.hasTarget() && KillAuraModule.target.living && valid((EntityLivingBase)KillAuraModule.target.entity)) {
         return (EntityLivingBase)KillAuraModule.target.entity;
      }

      if (AimAssistModule.target != null && valid(AimAssistModule.target)) {
         return AimAssistModule.target;
      }

      double half = fov.getInput() / 2.0;
      double best = 999.0;
      EntityPlayer found = null;

      for (EntityPlayer p : mc.field_71441_e.field_73010_i) {
         if (p != mc.field_71439_g && p.field_70725_aQ == 0 && valid(p) && !AntiBotModule.ignored(p)) {
            double d = mc.field_71439_g.func_70068_e(p);
            if (!(d > scanRangeSq)) {
               double yaw = RotationUtils.absYawDifference(p, false);
               if (!(yaw > half)
                  && !PlayerUtils.isFriend(p)
                  && !BotCheck.isBot(p)
                  && (!ignoreTeammates.isToggled() || !Hypixel.sameTeam(p))
                  && (best == 999.0 || yaw < best)) {
                  best = yaw;
                  found = p;
               }
            }
         }
      }

      return found;
   }

   private static void makeGhost(EntityLivingBase e) {
      Minecraft mc = mc();
      EntityOtherPlayerMP copy = new EntityOtherPlayerMP(mc.field_71441_e, mc.field_71439_g.func_146103_bH());
      copy.func_82149_j(e);
      Vec3 pos = serverPos;
      copy.func_70107_b(pos.field_72450_a, pos.field_72448_b, pos.field_72449_c);
      copy.func_180426_a(pos.field_72450_a, pos.field_72448_b, pos.field_72449_c, e.field_70177_z, e.field_70125_A, 0, false);
      ghost = copy;
   }

   @Override
   public void onUpdate() {
      EntityLivingBase e = findTarget();
      if (holding) {
         if (e != target || !targetValid()) {
            flush();
            return;
         }

         EntityLivingBase g = ghost;
         if (g instanceof EntityOtherPlayerMP) {
            g.field_70169_q = g.field_70142_S = g.field_70165_t;
            g.field_70167_r = g.field_70137_T = g.field_70163_u;
            g.field_70166_s = g.field_70136_U = g.field_70161_v;
            g.func_70636_d();
         }

         releaseDue();
      } else {
         if (e != null) {
            target = e;
            updateServerPos();
         }

         ready = target != null && targetValid();
      }
   }

   @SubscribeEvent
   public void onRenderWorld(RenderWorldLastEvent e) {
      if (Chat.inWorld()) {
         EntityLivingBase g = ghost;
         if (g != null) {
            renderGhost(g, e.partialTicks);
         }
      }
   }
}
