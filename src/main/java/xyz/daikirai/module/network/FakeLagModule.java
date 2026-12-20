package xyz.daikirai.module.network;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.client.C02PacketUseEntity.Action;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.client.Chat;
import xyz.daikirai.hook.Hooks;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.SettingsModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PacketQueue;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.Theme;

public class FakeLagModule extends Module {
   public static FakeLagModule instance;
   public static SliderSetting outboundDelay;
   public static SliderSetting pulse;
   public static ButtonSetting disableOnAttack;
   public static ButtonSetting showServerPosition;
   private static final Object lock = new Object();
   private static final ArrayDeque<FakeLagModule.Delayed> queue = new ArrayDeque<>();
   private static volatile long delay;
   private static volatile long passUntil;
   private static volatile long lastPulse;
   private static volatile boolean caughtUp;
   private static Timer timer;
   private static EntityOtherPlayerMP ghost;
   private static final AtomicReference<Vec3> serverPos = new AtomicReference<>();

   public FakeLagModule(int key) {
      super("Fake Lag", Category.network, key);
      instance = this;
   }

   @Override
   public void link() {
      outboundDelay = (SliderSetting)ModuleManager.setting(this, "Outbound delay");
      pulse = (SliderSetting)ModuleManager.setting(this, "Pulse");
      disableOnAttack = (ButtonSetting)ModuleManager.setting(this, "Disable on attack");
      showServerPosition = (ButtonSetting)ModuleManager.setting(this, "Show server position");
   }

   @Override
   public String getInfo() {
      return delay + "ms";
   }

   @Override
   public void onEnable() {
      delay = (int)outboundDelay.getInput();
      if (showServerPosition.enabled && Chat.inWorld()) {
         this.spawnGhost();
      } else {
         ghost = null;
      }

      timer = new Timer();
      timer.scheduleAtFixedRate(new TimerTask() {
         @Override
         public void run() {
            if (FakeLagModule.delay != (int)FakeLagModule.outboundDelay.getInput()) {
               FakeLagModule.instance.disable();
            } else {
               if (FakeLagModule.pulse.isNotDefault()) {
                  long l = System.currentTimeMillis();
                  if (FakeLagModule.lastPulse == 0L) {
                     FakeLagModule.lastPulse = l;
                  } else if (l - FakeLagModule.lastPulse > (int)FakeLagModule.pulse.getInput()) {
                     FakeLagModule.lastPulse = l;
                     FakeLagModule.release(true);
                     return;
                  }
               }

               FakeLagModule.release(false);
            }
         }
      }, 0L, 10L);
   }

   @Override
   public void onDisable() {
      ghost = null;
      caughtUp = false;
      passUntil = 0L;
      lastPulse = 0L;
      if (timer != null) {
         timer.cancel();
         timer.purge();
         timer = null;
      }

      release(true);
   }

   @Override
   public void onUpdate() {
      Minecraft mc = Minecraft.func_71410_x();
      if (ghost != null) {
         ghost.field_70142_S = ghost.field_70165_t;
         ghost.field_70137_T = ghost.field_70163_u;
         ghost.field_70136_U = ghost.field_70161_v;
         Vec3 v = serverPos.get();
         if (v != null) {
            ghost.func_70107_b(v.field_72450_a, v.field_72448_b, v.field_72449_c);
            caughtUp = Math.abs(ghost.field_70165_t - mc.field_71439_g.field_70165_t) < 0.05
               && Math.abs(ghost.field_70163_u - mc.field_71439_g.field_70163_u) < 0.05
               && Math.abs(ghost.field_70161_v - mc.field_71439_g.field_70161_v) < 0.05;
         }
      }
   }

   @Override
   public void guiButtonToggled(ButtonSetting b) {
      if (b == showServerPosition) {
         if (b.enabled && Chat.inWorld()) {
            this.spawnGhost();
         } else {
            ghost = null;
         }
      }
   }

   private void spawnGhost() {
      Minecraft mc = Minecraft.func_71410_x();
      caughtUp = true;
      ghost = new EntityOtherPlayerMP(mc.field_71441_e, mc.field_71439_g.func_146103_bH());
      ghost.func_145769_d(-170);
      ghost.func_82149_j(mc.field_71439_g);
      serverPos.set(new Vec3(ghost.field_70165_t, ghost.field_70163_u, ghost.field_70161_v));
   }

   public static void release(boolean all) {
      if (!Chat.inWorld()) {
         synchronized (lock) {
            queue.clear();
         }
      } else {
         ArrayList<FakeLagModule.Delayed> out = null;
         synchronized (lock) {
            if (queue.isEmpty()) {
               return;
            }

            FakeLagModule.Delayed d;
            if (all) {
               out = new ArrayList<>(queue.size());

               while (!queue.isEmpty()) {
                  out.add(queue.removeFirst());
               }
            } else {
               for (long l = System.currentTimeMillis(); !queue.isEmpty() && (d = queue.peekFirst()) != null && d.time <= l; out.add(queue.removeFirst())) {
                  if (out == null) {
                     out = new ArrayList<>();
                  }
               }
            }
         }

         if (out != null) {
            for (FakeLagModule.Delayed d : out) {
               send(d.packet);
            }
         }
      }
   }

   private static void send(Packet<?> p) {
      if (ghost != null && p instanceof C03PacketPlayer && ((C03PacketPlayer)p).func_149466_j()) {
         C03PacketPlayer c = (C03PacketPlayer)p;
         serverPos.set(new Vec3(c.func_149464_c(), c.func_149467_d(), c.func_149472_e()));
      }

      if (PacketQueue.active) {
         PacketQueue.hold(p);
      } else {
         PacketUtils.sendQueued(p);
      }
   }

   @Override
   public boolean onSendPacket(Packet<?> p) {
      Minecraft mc = Minecraft.func_71410_x();
      if (!Chat.inWorld() || mc.func_71356_B()) {
         return true;
      }

      if (!Hooks.finalSendCheck(p)) {
         return false;
      }

      long l = System.currentTimeMillis();
      if (passUntil != 0L) {
         if (l <= passUntil) {
            return true;
         }

         passUntil = 0L;
      }

      synchronized (lock) {
         queue.addLast(new FakeLagModule.Delayed(p, l + delay));
      }

      if (p instanceof C02PacketUseEntity && disableOnAttack.enabled && ((C02PacketUseEntity)p).func_149565_c() == Action.ATTACK) {
         instance.disable();
      }

      return false;
   }

   @SubscribeEvent
   public void onRenderWorld(RenderWorldLastEvent e) {
      Minecraft mc = Minecraft.func_71410_x();
      if (ghost != null && BlinkModule.ghost == null && LagRangeModule.ghost == null && Chat.inWorld() && !mc.func_71356_B()) {
         if (!SettingsModule.hideFirstPersonSelfEsp.enabled || mc.field_71474_y.field_74320_O != 0) {
            if (!caughtUp || PlayerUtils.isMoving()) {
               Render3D.entityBox(ghost, 2, Theme.defaultTheme.getRGB(0.0), e.partialTicks);
            }
         }
      }
   }

   private static final class Delayed {
      final Packet<?> packet;
      final long time;

      Delayed(Packet<?> packet, long time) {
         this.packet = packet;
         this.time = time;
      }
   }
}
