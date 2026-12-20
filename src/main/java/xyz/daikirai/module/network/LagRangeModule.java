package xyz.daikirai.module.network;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Timer;
import java.util.TimerTask;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemBucket;
import net.minecraft.item.ItemStack;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C01PacketChatMessage;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.client.C02PacketUseEntity.Action;
import net.minecraft.util.Vec3;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.hook.Hooks;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.SettingsModule;
import xyz.daikirai.module.combat.KillAuraModule;
import xyz.daikirai.module.player.BedAuraModule;
import xyz.daikirai.module.player.ScaffoldModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.module.world.AntiBotModule;
import xyz.daikirai.util.BlockUtils;
import xyz.daikirai.util.ItemUtils;
import xyz.daikirai.util.KeyUtils;
import xyz.daikirai.util.MathUtils;
import xyz.daikirai.util.PacketQueue;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.Theme;

public class LagRangeModule extends Module {
   public static LagRangeModule instance;
   public static SliderSetting delayClose;
   public static SliderSetting delayFar;
   public static SliderSetting maxLagTime;
   public static SliderSetting startRange;
   public static ButtonSetting blockSwordOnLag;
   public static ButtonSetting disableAdventure;
   public static ButtonSetting ignoreTeammates;
   public static ButtonSetting invisiblePlayers;
   public static ButtonSetting onlyEnemies;
   public static ButtonSetting randomLag;
   public static ButtonSetting showServerPosition;
   public static ButtonSetting weaponOnly;
   public static ButtonSetting holdingAnyBlock;
   public static ButtonSetting holdingConsumable;
   public static ButtonSetting holdingBow;
   public static ButtonSetting holdingBuckets;
   public static ButtonSetting holdingFireball;
   public static ButtonSetting holdingFishingRod;
   public static ButtonSetting holdingLadders;
   public static ButtonSetting onInteractItem;
   private static final ConcurrentSkipListMap<Long, List<Packet<?>>> delayed = new ConcurrentSkipListMap<>();
   public static EntityPlayer target;
   private static EntityPlayer pending;
   private static double pendingDistSq;
   public static EntityOtherPlayerMP ghost;
   private static final AtomicReference<Vec3> ghostPos = new AtomicReference<>();
   private static boolean caughtUp;
   private static long delay;
   private static long startedAt;
   private static long maxTime;
   private static int randomPause;
   private static boolean flushNext;
   private static int missing;
   private static int movingAway;
   private static double range;
   private static double rangeSq;
   private static double keepRangeSq;
   private static double randomRangeSq;
   private static Timer timer;

   public LagRangeModule(int key) {
      super("Lag Range", Category.network, key);
      instance = this;
      this.lite = true;
   }

   private static Minecraft mc() {
      return Minecraft.func_71410_x();
   }

   @Override
   public void link() {
      delayClose = (SliderSetting)ModuleManager.setting(this, "Packet delay (close)");
      delayFar = (SliderSetting)ModuleManager.setting(this, "Packet delay (far)");
      maxLagTime = (SliderSetting)ModuleManager.setting(this, "Max lag time");
      startRange = (SliderSetting)ModuleManager.setting(this, "Start range");
      blockSwordOnLag = (ButtonSetting)ModuleManager.setting(this, "Block sword on lag");
      disableAdventure = (ButtonSetting)ModuleManager.setting(this, "Disable adventure");
      ignoreTeammates = (ButtonSetting)ModuleManager.setting(this, "Ignore teammates");
      invisiblePlayers = (ButtonSetting)ModuleManager.setting(this, "Invisible players");
      onlyEnemies = (ButtonSetting)ModuleManager.setting(this, "Only enemies");
      randomLag = (ButtonSetting)ModuleManager.setting(this, "Random lag");
      showServerPosition = (ButtonSetting)ModuleManager.setting(this, "Show server position");
      weaponOnly = (ButtonSetting)ModuleManager.setting(this, "Weapon only");
      holdingAnyBlock = (ButtonSetting)ModuleManager.setting(this, "Holding any block");
      holdingConsumable = (ButtonSetting)ModuleManager.setting(this, "Holding consumable");
      holdingBow = (ButtonSetting)ModuleManager.setting(this, "Holding bow");
      holdingBuckets = (ButtonSetting)ModuleManager.setting(this, "Holding buckets");
      holdingFireball = (ButtonSetting)ModuleManager.setting(this, "Holding fireball");
      holdingFishingRod = (ButtonSetting)ModuleManager.setting(this, "Holding fishing rod");
      holdingLadders = (ButtonSetting)ModuleManager.setting(this, "Holding ladders");
      onInteractItem = (ButtonSetting)ModuleManager.setting(this, "On interact item");
   }

   @Override
   public Entity getTarget() {
      return target;
   }

   private static void stop() {
      ghost = null;
      pending = null;
      target = null;
      movingAway = 0;
      missing = 0;
      release(true);
      if (randomLag.isToggled()) {
         randomPause = MathUtils.randomRange(6000, 20000);
      }
   }

   private static void start(EntityPlayer player, double distSq) {
      if (player == null) {
         target = mc().field_71439_g;
         delay = (int)delayClose.getInput();
      } else {
         if (distSq > 42.25) {
            delay = delayFar.isAtMin() ? (int)delayClose.getInput() : (int)delayFar.getInput();
         } else {
            if (delayClose.isAtMin()) {
               return;
            }

            delay = (int)delayClose.getInput();
         }

         target = player;
      }

      delay = delay + MathUtils.randomRange(-12, 12);
      startedAt = System.currentTimeMillis();
      maxTime = (long)(maxLagTime.getInput() * 1000.0);
      int n = (int)(maxTime / 11L);
      maxTime = maxTime + MathUtils.randomRange(-n, n);
      if (showServerPosition.isToggled()) {
         makeGhost();
      }
   }

   private static void release(boolean all) {
      if (!delayed.isEmpty()) {
         if (!Chat.inWorld()) {
            delayed.clear();
            if (!all) {
               stop();
            }
         } else {
            if (all) {
               for (Entry<Long, List<Packet<?>>> entry : delayed.entrySet()) {
                  send(entry.getValue());
               }

               delayed.clear();
            } else {
               long now = System.currentTimeMillis();
               Iterator<Entry<Long, List<Packet<?>>>> it = delayed.entrySet().iterator();

               Entry<Long, List<Packet<?>>> entry;
               while (it.hasNext() && now >= (entry = it.next()).getKey()) {
                  send(entry.getValue());
                  it.remove();
               }
            }
         }
      }
   }

   @Override
   public boolean onSendPacket(Packet<?> packet) {
      Minecraft mc = mc();
      if (target == null) {
         return true;
      }

      if (!Hooks.finalSendCheck(packet)) {
         return false;
      }

      boolean flush = false;
      if (packet instanceof C01PacketChatMessage) {
         flushNext = true;
      } else if (packet instanceof C02PacketUseEntity) {
         C02PacketUseEntity p = (C02PacketUseEntity)packet;
         if (p.func_149565_c() == Action.ATTACK && (p.func_149564_a(mc.field_71441_e) != target || target.field_70737_aN <= 2)) {
            flushNext = true;
         }
      } else if (packet instanceof C07PacketPlayerDigging) {
         net.minecraft.network.play.client.C07PacketPlayerDigging.Action action = ((C07PacketPlayerDigging)packet).func_180762_c();
         if (action == net.minecraft.network.play.client.C07PacketPlayerDigging.Action.START_DESTROY_BLOCK
            || action == net.minecraft.network.play.client.C07PacketPlayerDigging.Action.STOP_DESTROY_BLOCK
            || action == net.minecraft.network.play.client.C07PacketPlayerDigging.Action.DROP_ITEM
            || action == net.minecraft.network.play.client.C07PacketPlayerDigging.Action.DROP_ALL_ITEMS) {
            flushNext = true;
         }
      } else if (packet instanceof C08PacketPlayerBlockPlacement) {
         C08PacketPlayerBlockPlacement p = (C08PacketPlayerBlockPlacement)packet;
         if (onInteractItem.isToggled() && !ItemUtils.isSword(p.func_149574_g())) {
            flushNext = true;
         }
      } else if (flushNext && packet instanceof C03PacketPlayer) {
         flushNext = false;
         flush = true;
      }

      long l = System.currentTimeMillis() + delay;
      List<Packet<?>> list = delayed.computeIfAbsent(l, k -> Collections.synchronizedList(new ArrayList<>()));
      list.add(packet);
      delayed.put(l, list);
      if (flush) {
         stop();
      }

      return false;
   }

   @SubscribeEvent
   public void onRenderWorld(RenderWorldLastEvent e) {
      Minecraft mc = mc();
      if (ghost != null && BlinkModule.ghost == null && Chat.inWorld()) {
         if (!SettingsModule.hideFirstPersonSelfEsp.isToggled() || mc.field_71474_y.field_74320_O != 0) {
            if (!caughtUp || PlayerUtils.isMoving()) {
               Render3D.entityBox(ghost, 2, Theme.defaultTheme.getRGB(0.0), e.partialTicks);
            }
         }
      }
   }

   private static boolean allowed(boolean lagging) {
      Minecraft mc = mc();
      if (!Chat.inWorld() || mc.func_71356_B()) {
         return false;
      }

      if (delayClose.isAtMin() && delayFar.isAtMin()) {
         return false;
      }

      if (ScaffoldModule.active) {
         return false;
      }

      if (!mc.field_71439_g.field_71075_bZ.field_75101_c && (!disableAdventure.isToggled() || !PlayerUtils.isAdventure())) {
         ItemStack itemStack = mc.field_71439_g.func_70694_bm();
         if (weaponOnly.isToggled() && !ItemUtils.isWeapon(itemStack)) {
            return false;
         }

         if (itemStack == null
            || (!holdingAnyBlock.isToggled() || !(itemStack.func_77973_b() instanceof ItemBlock))
               && (!holdingConsumable.isToggled() || !ItemUtils.isConsumable(itemStack))
               && (!holdingBuckets.isToggled() || !(itemStack.func_77973_b() instanceof ItemBucket))
               && (!holdingBow.isToggled() || itemStack.func_77973_b() != Items.field_151031_f)
               && (!holdingFireball.isToggled() || itemStack.func_77973_b() != Items.field_151059_bz)
               && (!holdingFishingRod.isToggled() || itemStack.func_77973_b() != Items.field_151112_aM)) {
            if (!lagging) {
               if (!mc.field_71439_g.field_70122_E && mc.field_71439_g.field_70737_aN > 0 && mc.field_71439_g.field_70181_x > 0.0) {
                  return false;
               }

               if (!PlayerUtils.isMoving()) {
                  return false;
               }

               if (PlayerUtils.direction().backward) {
                  return false;
               }
            }

            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   @Override
   public void guiButtonToggled(ButtonSetting b) {
      if (b == showServerPosition && !b.isToggled()) {
         ghost = null;
      }
   }

   @Override
   public void onDisable() {
      if (timer != null) {
         timer.cancel();
         timer.purge();
         timer = null;
      }

      stop();
      flushNext = false;
   }

   @Override
   public void onPreUpdate() {
      Minecraft mc = mc();
      if (ghost != null) {
         ghost.field_70142_S = ghost.field_70165_t;
         ghost.field_70137_T = ghost.field_70163_u;
         ghost.field_70136_U = ghost.field_70161_v;
         Vec3 pos = ghostPos.get();
         ghost.func_70107_b(pos.field_72450_a, pos.field_72448_b, pos.field_72449_c);
         caughtUp = Math.abs(ghost.field_70165_t - mc.field_71439_g.field_70165_t) < 0.05
            && Math.abs(ghost.field_70163_u - mc.field_71439_g.field_70163_u) < 0.05
            && Math.abs(ghost.field_70161_v - mc.field_71439_g.field_70161_v) < 0.05;
      }

      updateRanges();
      long now = System.currentTimeMillis();
      if (target != null) {
         if (now - startedAt > maxTime) {
            stop();
            return;
         }

         if (!allowed(true)) {
            stop();
            return;
         }

         if (randomLag.isToggled() && target == mc.field_71439_g) {
            if (!lookingAtNothing()) {
               stop();
               return;
            }

            boolean near = false;

            for (EntityPlayer p : mc.field_71441_e.field_73010_i) {
               if (p != mc.field_71439_g && p.field_70725_aQ == 0 && !PlayerUtils.isFriend(p) && (!ignoreTeammates.isToggled() || !Hypixel.sameTeam(p))) {
                  double d = mc.field_71439_g.func_70068_e(p);
                  if (d < randomRangeSq) {
                     near = true;
                     break;
                  }
               }
            }

            if (near) {
               stop();
            }

            return;
         }

         if (target != null && mc.field_71441_e.func_73045_a(target.func_145782_y()) != null) {
            missing = 0;
            double d = mc.field_71439_g.func_70068_e(target);
            if (d > keepRangeSq) {
               stop();
               return;
            }

            double[] m = PlayerUtils.motionTowards(target);
            boolean moving = m[0] >= 0.02;
            boolean away = moving && m[1] <= -0.15;
            movingAway = away ? ++movingAway : 0;
            if (movingAway >= 4) {
               stop();
            }
         } else if (++missing >= 3) {
            stop();
         }
      } else if (allowed(false)) {
         if (pending != null) {
            start(pending, pendingDistSq);
            pending = null;
            return;
         }

         double nearest = -1.0;

         for (EntityPlayer p : mc.field_71441_e.field_73010_i) {
            if (p != mc.field_71439_g
               && p.field_70725_aQ == 0
               && (invisiblePlayers.isToggled() || !p.func_82150_aj())
               && !AntiBotModule.ignored(p)
               && (!onlyEnemies.isToggled() || PlayerUtils.isEnemy(p))) {
               double d = mc.field_71439_g.func_70068_e(p);
               if (nearest == -1.0 || nearest > d) {
                  nearest = d;
               }

               if (!(d > rangeSq) && !PlayerUtils.isFriend(p) && !BotCheck.isBot(p) && (!ignoreTeammates.isToggled() || !Hypixel.sameTeam(p))) {
                  double[] m = PlayerUtils.motionTowards(p);
                  boolean moving = m[0] >= 0.02;
                  boolean towards = moving && m[1] >= 0.15;
                  if (towards) {
                     if (blockSwordOnLag.isToggled()
                        && !delayClose.isAtMin()
                        && d <= 42.25
                        && PlayerUtils.holdingSword()
                        && !PlayerUtils.isBlocking()
                        && !PlayerUtils.lookingAtInteractable()
                        && (KillAuraModule.disabled || !KillAuraModule.autoBlock.packet)
                        && BedAuraModule.target == null) {
                        KeyUtils.click(mc.field_71474_y.field_74313_G);
                        pending = p;
                        pendingDistSq = d;
                     } else {
                        start(p, d);
                     }

                     return;
                  }
               }
            }
         }

         if (target == null && randomLag.isToggled() && nearest > randomRangeSq && startedAt != 0L && now > startedAt + randomPause && lookingAtNothing()) {
            start(null, 0.0);
         }
      }
   }

   private static void makeGhost() {
      Minecraft mc = mc();
      caughtUp = true;
      ghost = new EntityOtherPlayerMP(mc.field_71441_e, mc.field_71439_g.func_146103_bH());
      ghost.func_145769_d(-170);
      ghost.func_82149_j(mc.field_71439_g);
      ghostPos.set(new Vec3(ghost.field_70165_t, ghost.field_70163_u, ghost.field_70161_v));
   }

   private static void send(List<Packet<?>> list) {
      synchronized (list) {
         for (Packet<?> packet : list) {
            C03PacketPlayer c03;
            if (ghost != null && packet instanceof C03PacketPlayer && (c03 = (C03PacketPlayer)packet).func_149466_j()) {
               ghostPos.set(new Vec3(c03.func_149464_c(), c03.func_149467_d(), c03.func_149472_e()));
            }

            Module fakeLag = ModuleManager.enabled("Fake Lag");
            if (fakeLag != null) {
               fakeLag.onSendPacket(packet);
            } else if (PacketQueue.active) {
               PacketQueue.hold(packet);
            } else {
               PacketUtils.sendQueued(packet);
            }
         }
      }
   }

   private static boolean lookingAtNothing() {
      Minecraft mc = mc();
      if (mc.field_71439_g.field_70125_A > 70.0F && PlayerUtils.holdingBlock()) {
         return false;
      } else if (mc.field_71476_x != null && mc.field_71476_x.field_72313_a == MovingObjectType.BLOCK) {
         Block block = BlockUtils.getBlock(mc.field_71476_x.func_178782_a());
         return !BlockUtils.isInteractable(block);
      } else {
         return true;
      }
   }

   private static void updateRanges() {
      range = startRange.getInput() + PlayerUtils.perSpeedLevel(1.0);
      rangeSq = Math.pow(range, 2.0);
      keepRangeSq = Math.pow(range + 1.0, 2.0);
      randomRangeSq = Math.pow(range + 5.0, 2.0);
   }

   @Override
   public void onEnable() {
      timer = new Timer();
      timer.scheduleAtFixedRate(new TimerTask() {
         @Override
         public void run() {
            if (LagRangeModule.target != null) {
               LagRangeModule.release(false);
            }
         }
      }, 0L, 5L);
   }

   @Override
   public String getInfo() {
      if (delayClose.isAtMin()) {
         return delayFar.isAtMin() ? null : delayFar.getDisplay(false);
      } else {
         return delayClose.getDisplay(false);
      }
   }
}
