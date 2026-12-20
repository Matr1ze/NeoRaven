package xyz.daikirai.module.combat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiGameOver;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.entity.projectile.EntityLargeFireball;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.client.C09PacketHeldItemChange;
import net.minecraft.network.play.client.C0APacketAnimation;
import net.minecraft.network.play.client.C07PacketPlayerDigging.Action;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S2FPacketSetSlot;
import net.minecraft.network.play.server.S30PacketWindowItems;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.client.Irc;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.movement.NoSlowModule;
import xyz.daikirai.module.player.AutoBlockinModule;
import xyz.daikirai.module.player.AutoLadderModule;
import xyz.daikirai.module.player.BedAuraModule;
import xyz.daikirai.module.player.ScaffoldModule;
import xyz.daikirai.module.render.DamageTagsModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.module.world.AntiBotModule;
import xyz.daikirai.util.BlockUtils;
import xyz.daikirai.util.ClickUtils;
import xyz.daikirai.util.ItemUtils;
import xyz.daikirai.util.KeyUtils;
import xyz.daikirai.util.MathUtils;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.RotationManager;
import xyz.daikirai.util.RotationUtils;
import xyz.daikirai.util.Strings;

public class KillAuraModule extends Module {
   public static KillAuraModule instance;
   public static SliderSetting aps;
   public static SliderSetting attackOnDamage;
   public static SliderSetting autoBlockSetting;
   public static SliderSetting autoBlockAps;
   public static SliderSetting autoBlockLag;
   public static SliderSetting fov;
   public static SliderSetting attackRangeSetting;
   public static SliderSetting swingRangeSetting;
   public static SliderSetting blockRangeSetting;
   public static SliderSetting rotationSetting;
   public static SliderSetting rotationSmoothing;
   public static SliderSetting sortSetting;
   public static SliderSetting switchDelay;
   public static SliderSetting targets;
   public static ButtonSetting aimInvis;
   public static ButtonSetting attackFireballs;
   public static ButtonSetting attackMobs;
   public static ButtonSetting attackPlayers;
   public static ButtonSetting disableInInventory;
   public static ButtonSetting disableWhileBlocking;
   public static ButtonSetting disableWhileMining;
   public static ButtonSetting disableSprintMidair;
   public static ButtonSetting hitThroughBlocks;
   public static ButtonSetting ignoreTeammates;
   public static ButtonSetting manualBlock;
   public static ButtonSetting prioritizeEnemies;
   public static ButtonSetting requireMouseDown;
   public static ButtonSetting silentSwingWhileBlocking;
   public static ButtonSetting weaponOnly;
   public static KillAuraModule.AutoBlock autoBlock = KillAuraModule.AutoBlock.Manual;
   public static KillAuraModule.Rotation rotation = KillAuraModule.Rotation.Silent;
   public static KillAuraModule.Sort sort = KillAuraModule.Sort.Distance;
   public static KillAuraModule.Target target;
   private static KillAuraModule.Target previousTarget;
   public static boolean fakeBlocking;
   public static boolean serverBlocking;
   public static boolean resyncSlot;
   public static boolean slowedThisTick;
   public static boolean disabled = true;
   public static int blockState = -1;
   public static double attackRange;
   public static double swingRange;
   public static double blockRange;
   public static double scanRangeSq;
   public static double currentAps;
   private static final KillAuraModule.Timer attackTimer = new KillAuraModule.Timer();
   private static long attackDelay;
   private static boolean attackQueued;
   private static int forcedAttacks;
   private static int noAttackTicks;
   private static int badSwapTicks;
   private static boolean inSwingRange;
   private static float[] rotations;
   private static float[] interactRotations;
   private static boolean skipSmoothing;
   private static boolean returning;
   private static float lastClientYaw;
   private static float lastClientPitch;
   private static Vec3 aimPoint;
   private static final HashMap<Integer, Vec3> aimPoints = new HashMap<>();
   private static final HashMap<UUID, Long> switchTimes = new HashMap<>();
   private static final List<Packet<?>> held = Collections.synchronizedList(new ArrayList<>());
   private static boolean lagging;
   private static int lagAccumulator;
   private static double dualAccumulator;
   private static int dualSwaps;
   private static boolean attackedThisTick;
   private static boolean attacking;
   private static boolean interacting;
   private static boolean releasing;
   private static boolean droppedDig;
   private static boolean passedRightClick;
   private static long damageBlockAt;
   private static int enabledTick;
   private static int unused107101;
   private static boolean unused107108;
   public static boolean bedAuraRotated;
   private static final Item[] FREE_SKIP = new Item[]{Items.field_151111_aL, Items.field_151144_bL, Items.field_151126_ay};

   public KillAuraModule(int key) {
      super("KillAura", Category.combat, key);
      instance = this;
      this.queueAfterDisable = true;
      this.lite = true;
   }

   private static Minecraft mc() {
      return Minecraft.func_71410_x();
   }

   @Override
   public void link() {
      aps = (SliderSetting)ModuleManager.setting(this, "APS");
      attackOnDamage = (SliderSetting)ModuleManager.setting(this, "Attack on damage");
      autoBlockSetting = (SliderSetting)ModuleManager.setting(this, "AutoBlock");
      autoBlockAps = (SliderSetting)ModuleManager.setting(this, "AutoBlock APS");
      autoBlockLag = (SliderSetting)ModuleManager.setting(this, "AutoBlock lag");
      fov = (SliderSetting)ModuleManager.setting(this, "FOV");
      attackRangeSetting = (SliderSetting)ModuleManager.setting(this, "Range (attack)");
      swingRangeSetting = (SliderSetting)ModuleManager.setting(this, "Range (swing)");
      blockRangeSetting = (SliderSetting)ModuleManager.setting(this, "Range (block)");
      rotationSetting = (SliderSetting)ModuleManager.setting(this, "Rotation mode");
      rotationSmoothing = (SliderSetting)ModuleManager.setting(this, "Rotation smoothing");
      sortSetting = (SliderSetting)ModuleManager.setting(this, "Sort mode");
      switchDelay = (SliderSetting)ModuleManager.setting(this, "Switch delay");
      targets = (SliderSetting)ModuleManager.setting(this, "Targets");
      aimInvis = (ButtonSetting)ModuleManager.setting(this, "Aim invis");
      attackFireballs = (ButtonSetting)ModuleManager.setting(this, "Attack fireballs");
      attackMobs = (ButtonSetting)ModuleManager.setting(this, "Attack mobs");
      attackPlayers = (ButtonSetting)ModuleManager.setting(this, "Attack players");

      for (ButtonSetting filter : new ButtonSetting[]{aimInvis, attackFireballs, attackMobs, attackPlayers}) {
         filter.describeInOnyx("Target filters", null, Setting.OnyxControl.CHIP);
      }

      disableInInventory = (ButtonSetting)ModuleManager.setting(this, "Disable in inventory");
      disableWhileBlocking = (ButtonSetting)ModuleManager.setting(this, "Disable while blocking");
      disableWhileMining = (ButtonSetting)ModuleManager.setting(this, "Disable while mining");
      disableSprintMidair = (ButtonSetting)ModuleManager.setting(this, "Disable sprint midair");
      hitThroughBlocks = (ButtonSetting)ModuleManager.setting(this, "Hit through blocks");
      ignoreTeammates = (ButtonSetting)ModuleManager.setting(this, "Ignore teammates");
      manualBlock = (ButtonSetting)ModuleManager.setting(this, "Manual block");
      prioritizeEnemies = (ButtonSetting)ModuleManager.setting(this, "Prioritize enemies");
      requireMouseDown = (ButtonSetting)ModuleManager.setting(this, "Require mouse down");
      silentSwingWhileBlocking = (ButtonSetting)ModuleManager.setting(this, "Silent swing while blocking");
      weaponOnly = (ButtonSetting)ModuleManager.setting(this, "Weapon only");
      this.guiUpdate();
   }

   @Override
   public Entity getTarget() {
      return target != null ? target.entity : null;
   }

   @Override
   public boolean isFakeBlocking() {
      return fakeBlocking;
   }

   @Override
   public boolean consumeSlotResync() {
      if (resyncSlot) {
         resyncSlot = false;
         return true;
      } else {
         return false;
      }
   }

   @Override
   public float[] getRotations(float yaw, float pitch) {
      return rotation == KillAuraModule.Rotation.None ? null : takeRotations();
   }

   public static boolean hasTarget() {
      return exists(target);
   }

   private static boolean exists(KillAuraModule.Target t) {
      return t != null && t.exists();
   }

   private static boolean smoothReturn() {
      Minecraft mc = mc();
      if (!rotationSmoothing.isAtMin()
         && (mc.field_71476_x == null || mc.field_71476_x.field_72313_a == MovingObjectType.MISS)
         && !ScaffoldModule.active
         && !AutoBlockinModule.active
         && AutoLadderModule.target == null
         && BedAuraModule.target == null) {
         ItemStack itemStack = mc.field_71439_g.func_70694_bm();
         Item item = itemStack == null ? null : itemStack.func_77973_b();
         if (item != null) {
            if (item == Items.field_151112_aM || item == Items.field_151031_f) {
               return false;
            }

            if (ItemUtils.isThrowable(itemStack)) {
               return false;
            }
         }

         float lastYaw = RotationManager.lastYaw;
         float lastPitch = RotationManager.lastPitch;
         float yaw = mc.field_71439_g.field_70177_z;
         float pitch = mc.field_71439_g.field_70125_A;
         float dYaw = Math.abs(MathHelper.func_76142_g(yaw - lastClientYaw));
         float dPitch = Math.abs(pitch - lastClientPitch);
         lastClientYaw = yaw;
         lastClientPitch = pitch;
         if (!(dYaw > 20.0F) && !(dPitch > 8.0F)) {
            rotations = new float[]{yaw, pitch};
            smooth(rotations, lastYaw, lastPitch, 1.5F);
            boolean still = Math.abs(MathHelper.func_76142_g(rotations[0] - mc.field_71439_g.field_70177_z)) > 3.0F
               || Math.abs(rotations[1] - mc.field_71439_g.field_70125_A) > 3.0F;
            rotations = RotationUtils.fixSensitivity(rotations[0], rotations[1], lastYaw, lastPitch);
            return still;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public static void onRenderTick() {
      Minecraft mc = mc();
      if (instance != null && instance.isEnabled() && currentAps > 0.0 && (attackTimer.passed(attackDelay) || previousTarget == null && target != null)) {
         boolean hold = false;
         if (target != null) {
            if (disableSprintMidair.isToggled() && !mc.field_71439_g.field_70122_E && mc.field_71439_g.func_70051_ag()) {
               hold = true;
            } else if (autoBlock == KillAuraModule.AutoBlock.Dual && blockAllowed()) {
               hold = true;
            }
         }

         if (!hold) {
            attackTimer.reset();
            setDelay(false);
            if (target != null) {
               attackQueued = true;
            }
         }
      }
   }

   private static void release(boolean all) {
      if (!held.isEmpty()) {
         synchronized (held) {
            for (Packet<?> packet : held) {
               if (packet instanceof C02PacketUseEntity) {
                  if (all) {
                     continue;
                  }

                  if (ModuleManager.enabled("Hit Select") != null) {
                     HitSelectModule.onUseEntity((C02PacketUseEntity)packet);
                  }
               } else if (all) {
                  if (packet instanceof C0APacketAnimation) {
                     continue;
                  }

                  if (packet instanceof C07PacketPlayerDigging && ((C07PacketPlayerDigging)packet).func_180762_c() == Action.START_DESTROY_BLOCK) {
                     droppedDig = true;
                     continue;
                  }
               }

               PacketUtils.sendThroughLag(packet);
            }
         }

         held.clear();
      }
   }

   private static void setDelay(boolean now) {
      attackDelay = now ? 0L : (long)(1000.0 / currentAps + MathUtils.randomInt(-4, 4));
   }

   @Override
   public void onPostPlayerInput() {
      if (autoBlock.packet && serverBlocking) {
         boolean slow = true;
         if (autoBlock == KillAuraModule.AutoBlock.Dual && blockState != -1 && dualAccumulator + currentAps >= 20.0) {
            slow = false;
         }

         if (slow) {
            NoSlowModule.slowdown();
         }
      }

      if (slowedThisTick) {
         slowedThisTick = false;
      }
   }

   private static void smooth(float[] rot, float lastYaw, float lastPitch, float extra) {
      float maxYaw = 7.0F;
      float maxPitch = 3.0F;
      float keep = (float)(1.0 - Math.min(9.9, rotationSmoothing.getInput() + extra) / 10.0);
      float dYaw = MathHelper.func_76142_g(rot[0] - lastYaw);
      float aYaw = Math.abs(dYaw);
      float dPitch = rot[1] - lastPitch;
      float aPitch = Math.abs(dPitch);
      if (aYaw > maxYaw) {
         dYaw = Math.signum(dYaw) * ((aYaw - maxYaw) * keep + maxYaw);
      }

      if (aPitch > maxPitch) {
         dPitch = Math.signum(dPitch) * ((aPitch - maxPitch) * keep + maxPitch);
      }

      rot[0] = lastYaw + dYaw;
      rot[1] = lastPitch + dPitch;
   }

   public static void setBlocking(boolean block, boolean packet) {
      Minecraft mc = mc();
      if (packet) {
         ItemStack itemStack;
         if ((block || autoBlock != KillAuraModule.AutoBlock.Interact_C && autoBlock != KillAuraModule.AutoBlock.Interact_D)
            && ((itemStack = mc.field_71439_g.field_71071_by.func_70301_a(PacketUtils.serverSlot)) == null || !(itemStack.func_77973_b() instanceof ItemSword))
            )
          {
            return;
         }
      } else if (block && !PlayerUtils.holdingSword()) {
         return;
      }

      if (packet) {
         if (block) {
            PacketUtils.send(new C08PacketPlayerBlockPlacement(mc.field_71439_g.func_70694_bm()));
         } else {
            releasing = true;
            PacketUtils.send(new C07PacketPlayerDigging(Action.RELEASE_USE_ITEM, BlockPos.field_177992_a, EnumFacing.DOWN));
            releasing = false;
         }

         fakeBlocking = block;
         serverBlocking = block;
      } else {
         KeyBinding.func_74510_a(mc.field_71474_y.field_74313_G.func_151463_i(), block);
      }
   }

   private static void releaseFlow(int state) {
      Minecraft mc = mc();
      boolean swap = false;
      boolean proceed = true;
      boolean unblock = false;
      if (state == 0 && autoBlock.lags) {
         if (autoBlock != KillAuraModule.AutoBlock.Interact_B && autoBlock != KillAuraModule.AutoBlock.Interact_C) {
            proceed = false;
         } else {
            swap = true;
         }
      }

      if ((autoBlock == KillAuraModule.AutoBlock.Interact_B || autoBlock == KillAuraModule.AutoBlock.Interact_C) && !PlayerUtils.holdingSword() && !swap) {
         unblock = true;
         swap = true;
      }

      boolean inScreen = disableInInventory.isToggled() && mc.field_71462_r != null;
      if (swap) {
         if (inScreen) {
            PlayerUtils.setSlot(PacketUtils.serverSlot, false);
         } else {
            PlayerUtils.sendSlot(mc.field_71439_g.field_71071_by.field_70461_c);
            if (unblock) {
               setBlocking(false, true);
            }
         }
      } else if (proceed) {
         if (autoBlock != KillAuraModule.AutoBlock.Interact_B && autoBlock != KillAuraModule.AutoBlock.Interact_C) {
            if (autoBlock == KillAuraModule.AutoBlock.Interact_D) {
               swapAway();
            } else if (autoBlock == KillAuraModule.AutoBlock.Dual) {
               int slot = PlayerUtils.currentSlot();
               if (slot == PacketUtils.serverSlot) {
                  PlayerUtils.setSlot((slot + 1) % 9, true);
                  PlayerUtils.setSlot(slot, false);
               } else {
                  PlayerUtils.sendSlot(slot);
               }
            }

            setBlocking(false, true);
         } else if (inScreen) {
            setBlocking(false, true);
         } else {
            PlayerUtils.sendSlot(freeSlot());
            if (autoBlock == KillAuraModule.AutoBlock.Interact_C) {
               setBlocking(false, true);
            }

            resyncSlot = true;
         }
      }

      slowedThisTick = true;
   }

   private static boolean dropSetSlot(S2FPacketSetSlot p) {
      Minecraft mc = mc();
      return target != null
         && Hypixel.skywars(2)
         && !Overlay.screenOpen()
         && mc.field_71439_g.field_71071_by.field_70461_c == p.func_149173_d() - 36
         && PlayerUtils.holdingSword();
   }

   public static void forceAttacks(int n) {
      if (forcedAttacks < n) {
         forcedAttacks = n;
      }
   }

   @Override
   public void afterDisable() {
      if (blockState != -1) {
         releaseFlow(blockState);
      }

      blockState = -1;
      slowedThisTick = false;
      fakeBlocking = false;
      serverBlocking = false;
      disabled = true;
   }

   private static double hurtTime(EntityLivingBase e) {
      return e.field_70737_aN;
   }

   @Override
   public void onEnable() {
      disabled = false;
      enabledTick = mc().field_71439_g.field_70173_aa;
   }

   @SubscribeEvent
   public void onJoin(EntityJoinWorldEvent e) {
      if (e.entity == mc().field_71439_g) {
         setTarget(null);
         held.clear();
      }
   }

   public static boolean stopBlocking(boolean blocking) {
      if (blockState != -1) {
         releaseFlow(blockState);
         blockState = -1;
         fakeBlocking = blocking;
         serverBlocking = blocking;
         return true;
      } else {
         return false;
      }
   }

   @Override
   public void onPostMotion() {
      Minecraft mc = mc();
      if (target != null) {
         if (inSwingRange && rotation == KillAuraModule.Rotation.Lock_view) {
            RotationUtils.setRotation(RotationManager.serverYaw, RotationManager.serverPitch);
         }

         if (blockAllowed() && !autoBlock.packet) {
            switch (autoBlock) {
               case Vanilla:
                  setBlocking(true, false);
                  break;
               case Damage:
                  if (System.currentTimeMillis() - damageBlockAt < 800L) {
                     setBlocking(true, false);
                  } else if (!rightDown()) {
                     setBlocking(false, false);
                  }
                  break;
               case Fake:
                  fakeBlocking = true;
            }
         }
      }

      if (autoBlock.packet
         && !passedRightClick
         && target == null
         && mc.field_71462_r == null
         && mc.field_71476_x != null
         && PlayerUtils.holdingSword()
         && rightDown()) {
         boolean pass = mc.field_71476_x.field_72308_g != null && BotCheck.isBot(mc.field_71476_x.field_72308_g);
         BlockPos pos;
         if (!pass && (pos = mc.field_71476_x.func_178782_a()) != null && BlockUtils.isInteractable(BlockUtils.getBlock(pos))) {
            pass = true;
         }

         if (pass) {
            int key = mc.field_71474_y.field_74313_G.func_151463_i();
            KeyBinding.func_74510_a(key, true);
            KeyBinding.func_74507_a(key);
            KeyBinding.func_74510_a(key, false);
            passedRightClick = true;
         }
      }

      attackedThisTick = false;
   }

   private static void updateRotations() {
      float lastYaw = RotationManager.lastYaw;
      float lastPitch = RotationManager.lastPitch;
      if (interactRotations == null) {
         rotations = aim();
         if (!rotationSmoothing.isAtMin()) {
            if (skipSmoothing) {
               skipSmoothing = false;
            } else {
               smooth(rotations, lastYaw, lastPitch, 0.0F);
            }
         }
      } else {
         rotations = interactRotations;
         interactRotations = null;
      }

      rotations = RotationUtils.fixSensitivity(rotations[0], rotations[1], lastYaw, lastPitch);
   }

   private static double yawDifference(EntityLivingBase e) {
      return RotationUtils.absYawDifference(e, false);
   }

   public static void setTarget(Entity entity) {
      if (entity == null) {
         switchTimes.clear();
         if (target == null) {
            if (autoBlock != KillAuraModule.AutoBlock.Manual && !Mouse.isButtonDown(1)) {
               setBlocking(false, false);
            }
         } else {
            if (autoBlock.packet && (!manualBlock.isToggled() || blockState != -1)) {
               releaseFlow(blockState);
            }

            fakeBlocking = false;
         }

         serverBlocking = false;
         inSwingRange = false;
         if (blockState != -1) {
            blockState = -1;
         }

         if (!hitThroughBlocks.isToggled()) {
            aimPoint = null;
            aimPoints.clear();
         }
      } else if (!hitThroughBlocks.isToggled()) {
         aimPoint = aimPoints.get(entity.func_145782_y());
      }

      previousTarget = target;
      if (target == null || target.entity != entity) {
         target = entity != null ? new KillAuraModule.Target(entity) : null;
      }
   }

   @Override
   public String getInfo() {
      return rotation == KillAuraModule.Rotation.None ? fov.getDisplay(false) : rotationSetting.getDisplay(false);
   }

   @Override
   public void onDisable() {
      if (autoBlock != KillAuraModule.AutoBlock.Manual && !rightDown() && mc().field_71439_g.func_71039_bw()) {
         setBlocking(false, false);
      }

      returning = false;
      attackedThisTick = false;
      droppedDig = false;
      skipSmoothing = false;
      unused107108 = false;
      bedAuraRotated = false;
      passedRightClick = false;
      inSwingRange = false;
      attackQueued = false;
      previousTarget = null;
      target = null;
      interactRotations = null;
      rotations = null;
      aimPoint = null;
      aimPoints.clear();
      switchTimes.clear();
      dualSwaps = 0;
      forcedAttacks = 0;
      unused107101 = 0;
      badSwapTicks = 0;
      noAttackTicks = 0;
      dualAccumulator = 0.0;
      damageBlockAt = 0L;
      attackDelay = 0L;
      release(true);
   }

   private static void updateAps() {
      double d = blockAllowed() ? autoBlockAps.getInput() : aps.getInput();
      if (target != null && autoBlock == KillAuraModule.AutoBlock.Dual) {
         if (blockState == -1) {
            dualAccumulator = 20.0 - d;
         }

         if ((dualAccumulator += d) >= 20.0) {
            dualAccumulator -= 20.0;
            attackQueued = true;
         }
      }

      if (currentAps != d) {
         setDelay(true);
         currentAps = d;
      }
   }

   @Override
   public boolean onSendPacket(Packet<?> packet) {
      Minecraft mc = mc();
      if (packet instanceof C09PacketHeldItemChange) {
         if (autoBlock.packet && !PlayerUtils.sendingSlot) {
            C09PacketHeldItemChange p = (C09PacketHeldItemChange)packet;
            if (ItemUtils.isSword(mc.field_71439_g.field_71071_by.func_70301_a(p.func_149614_c()))) {
               KeyBinding.func_74510_a(mc.field_71474_y.field_74313_G.func_151463_i(), false);
               badSwapTicks = 1;
            } else if (rightDown() && !ScaffoldModule.active) {
               ItemStack itemStack = mc.field_71439_g.field_71071_by.func_70301_a(PacketUtils.previousServerSlot);
               if (itemStack != null && itemStack.func_77973_b() instanceof ItemSword) {
                  KeyBinding.func_74510_a(mc.field_71474_y.field_74313_G.func_151463_i(), true);
               }
            }
         }
      } else if (packet instanceof C08PacketPlayerBlockPlacement) {
         if (badSwapTicks > 0) {
            PacketUtils.lastUse = 3;
            return false;
         }

         C08PacketPlayerBlockPlacement p = (C08PacketPlayerBlockPlacement)packet;
         if (ItemUtils.isSword(p.func_149574_g())) {
            if (p.func_149568_f() == 255) {
               if (target != null && autoBlock == KillAuraModule.AutoBlock.Manual && target.exists()) {
                  if (PacketUtils.sentAttack) {
                     return false;
                  }

                  Entity entity = target.entity;
                  boolean ok = true;
                  if (AntiKnockbackModule.disableAttackWhileDelay.isToggled() && AntiKnockbackModule.delayUntil.get() != 0L) {
                     ok = false;
                  } else if (HitSelectModule.holdForKillAura(entity)) {
                     ok = false;
                  } else if (!hitThroughBlocks.isToggled() && (aimPoint = RotationUtils.visiblePoint(entity)) == null) {
                     ok = false;
                  }

                  if (ok) {
                     float[] rot = aim();
                     MovingObjectPosition hit = BotCheck.rayTrace(
                        entity, attackRange, mc.field_71439_g.field_70165_t, mc.field_71439_g.field_70163_u, mc.field_71439_g.field_70161_v, rot[0], rot[1]
                     );
                     if (hit != null) {
                        attackedThisTick = true;
                        attacking = true;
                        PlayerUtils.attack(entity, false);
                        attacking = false;
                        Irc.onKillAuraHit();
                        Vec3 vec3 = new Vec3(
                           hit.field_72307_f.field_72450_a - entity.field_70165_t,
                           hit.field_72307_f.field_72448_b - entity.field_70163_u,
                           hit.field_72307_f.field_72449_c - entity.field_70161_v
                        );
                        interacting = true;
                        PacketUtils.send(new C02PacketUseEntity(entity, vec3));
                        PacketUtils.send(new C02PacketUseEntity(entity, net.minecraft.network.play.client.C02PacketUseEntity.Action.INTERACT));
                        interacting = false;
                        interactRotations = rot;
                     } else if (PlayerUtils.rayHits(entity, rot[0], rot[1], swingRange)) {
                        PlayerUtils.swing(false, false);
                        ClickUtils.onAttackClick();
                     }
                  }
               }
            } else {
               Block block = BlockUtils.getBlock(p.func_179724_a());
               if (!BlockUtils.isInteractable(block)) {
                  return false;
               }
            }
         }
      } else if (packet instanceof C07PacketPlayerDigging) {
         C07PacketPlayerDigging p = (C07PacketPlayerDigging)packet;
         if (p.func_180762_c() == Action.RELEASE_USE_ITEM) {
            if (!releasing && autoBlock.packet && PlayerUtils.holdingSword() && mc.field_71439_g.field_70173_aa != enabledTick) {
               PacketUtils.lastUse = 0;
               return false;
            }
         } else if (droppedDig && (p.func_180762_c() == Action.ABORT_DESTROY_BLOCK || p.func_180762_c() == Action.STOP_DESTROY_BLOCK)) {
            droppedDig = false;
            return false;
         }
      } else if (packet instanceof C02PacketUseEntity) {
         C02PacketUseEntity p = (C02PacketUseEntity)packet;
         if (target == null) {
            if (autoBlock.packet
               && !interacting
               && blockState == -1
               && badSwapTicks > 0
               && p.func_149565_c() != net.minecraft.network.play.client.C02PacketUseEntity.Action.ATTACK) {
               return false;
            }
         } else if (autoBlock.packet) {
            if (p.func_149565_c() == net.minecraft.network.play.client.C02PacketUseEntity.Action.ATTACK) {
               if (!attacking) {
                  return false;
               }
            } else if (!autoBlock.interacts) {
               badSwapTicks = 1;
               return false;
            }
         } else if (autoBlock == KillAuraModule.AutoBlock.Manual
            && !interacting
            && (
               p.func_149565_c() == net.minecraft.network.play.client.C02PacketUseEntity.Action.INTERACT_AT
                  || p.func_149565_c() == net.minecraft.network.play.client.C02PacketUseEntity.Action.INTERACT
            )) {
            return false;
         }
      }

      if (autoBlock.lags
         && !mc.func_71356_B()
         && (lagging || !held.isEmpty())
         && (blockState == -1 || !(packet instanceof C08PacketPlayerBlockPlacement) || packet == PacketUtils.sending)) {
         switch (blockState) {
            case -1:
               if (packet instanceof C03PacketPlayer) {
                  release(true);
                  lagging = false;
               } else if (!held.isEmpty()) {
                  held.add(packet);
                  return false;
               }

               return true;
            case 1:
               held.add(packet);
               if (packet instanceof C03PacketPlayer) {
                  release(false);
               }

               return false;
            default:
               held.add(packet);
               if (!lagging && packet instanceof C03PacketPlayer) {
                  release(true);
               }

               return false;
         }
      } else {
         return true;
      }
   }

   private static void swapAway() {
      PlayerUtils.sendSlot(freeSlot());
      PlayerUtils.sendSlot(PlayerUtils.currentSlot());
   }

   private static float[] aim() {
      return aimPoint != null ? RotationUtils.toVec(aimPoint) : RotationUtils.toEntityBox(target.entity);
   }

   @Override
   public boolean allowHeldItemPacket() {
      return !autoBlock.packet || PacketUtils.slotChangesPost <= 1 || PacketUtils.slotPost != PacketUtils.previousSlotPost;
   }

   @SubscribeEvent
   public void onClientTick(ClientTickEvent e) {
      Minecraft mc = mc();
      if (autoBlock.lags && blockState != -1 && (mc.field_71441_e == null || mc.field_71462_r instanceof GuiGameOver)) {
         blockState = -1;
         held.clear();
      }
   }

   private static void findTarget() {
      Minecraft mc = mc();
      if (!disableInInventory.isToggled() || !PacketUtils.sentCloseWindow && !Overlay.screenOpen()) {
         if (weaponOnly.isToggled() && !PlayerUtils.holdingWeapon()) {
            setTarget(null);
            fakeBlocking = false;
         } else if (requireMouseDown.isToggled()
            && (!Mouse.isButtonDown(0) || Overlay.ownScreen() || mc.field_71462_r instanceof GuiChat)
            && !AutoGappleModule.keepsAttacking()) {
            setTarget(null);
         } else if (disableWhileMining.isToggled()
            && Mouse.isButtonDown(0)
            && mc.field_71476_x != null
            && mc.field_71476_x.field_72313_a == MovingObjectType.BLOCK) {
            setTarget(null);
         } else if (!AutoBlockinModule.active && AutoLadderModule.target == null) {
            if (ScaffoldModule.active && ScaffoldModule.autoSwap.isToggled() && PacketUtils.slotPost != mc.field_71439_g.field_71071_by.field_70461_c) {
               setTarget(null);
            } else {
               boolean enemiesOnly = false;
               boolean fireballs = attackFireballs.isToggled() && Math.abs(System.currentTimeMillis() - PlayerUtils.lastFireball) > 700L;
               double nearest = -1.0;
               double nearestFireball = -1.0;
               EntityLivingBase nearestEntity = null;
               List<EntityLivingBase> list = new ArrayList<>();
               HashSet<UUID> seen = new HashSet<>();
               Entity fireball = null;

               for (Entity entity : mc.field_71441_e.field_72996_f) {
                  if (!(entity instanceof EntityLivingBase)) {
                     double d;
                     if (fireballs
                        && entity instanceof EntityLargeFireball
                        && !((d = mc.field_71439_g.func_70068_e(entity)) > scanRangeSq)
                        && (!fov.isNotDefault() || PlayerUtils.inFov((float)fov.getInput(), entity))
                        && PlayerUtils.rayHits(entity, swingRange)
                        && RotationUtils.canSee(entity)
                        && (nearestFireball == -1.0 || nearestFireball > d)) {
                        nearestFireball = d;
                        fireball = entity;
                     }
                  } else {
                     EntityLivingBase living = (EntityLivingBase)entity;
                     if (living != mc.field_71439_g
                        && living.field_70725_aQ == 0
                        && (aimInvis.isToggled() || !PlayerUtils.isInvisibleUnarmoured(living))
                        && !AntiBotModule.ignored(living)) {
                        boolean player = living instanceof EntityPlayer;
                        if ((player ? attackPlayers.isToggled() : attackMobs.isToggled() && DamageTagsModule.isMob(living) && !Hypixel.sameTeam(living))
                           && !seen.contains(living.func_110124_au())) {
                           double d = mc.field_71439_g.func_70068_e(living);
                           if (!(d > scanRangeSq) && (!fov.isNotDefault() || PlayerUtils.inFov((float)fov.getInput(), living))) {
                              if (player) {
                                 EntityPlayer p = (EntityPlayer)living;
                                 if (PlayerUtils.isFriend(p) || BotCheck.isBot(p) || ignoreTeammates.isToggled() && Hypixel.sameTeam(p)) {
                                    continue;
                                 }
                              }

                              if (!hitThroughBlocks.isToggled()) {
                                 Vec3 point = RotationUtils.visiblePoint(living);
                                 if (point == null) {
                                    continue;
                                 }

                                 aimPoints.put(living.func_145782_y(), point);
                              }

                              seen.add(living.func_110124_au());
                              if (player && prioritizeEnemies.isToggled()) {
                                 if (PlayerUtils.isEnemy((EntityPlayer)living)) {
                                    if (!enemiesOnly) {
                                       enemiesOnly = true;
                                       list.clear();
                                    }
                                 } else if (enemiesOnly) {
                                    continue;
                                 }
                              }

                              if (nearest == -1.0 || nearest > d) {
                                 nearest = d;
                                 nearestEntity = living;
                              }

                              list.add(living);
                           }
                        }
                     }
                  }
               }

               List<EntityLivingBase> inRange = null;
               boolean sameRange = swingRange == attackRange;
               Iterator<EntityLivingBase> it = list.iterator();

               while (it.hasNext()) {
                  EntityLivingBase e = it.next();
                  if (inRange == null) {
                     if (!PlayerUtils.rayHits(e, swingRange)) {
                        it.remove();
                     } else if (sameRange || PlayerUtils.rayHits(e, attackRange)) {
                        inRange = new ArrayList<>();
                        inRange.add(e);
                     }
                  } else if (PlayerUtils.rayHits(e, attackRange)) {
                     inRange.add(e);
                  }
               }

               if (inRange != null) {
                  list = inRange;
               }

               if (list.isEmpty()) {
                  if (fireballs && fireball != null) {
                     inSwingRange = true;
                     setTarget(fireball);
                  } else if (nearestEntity != null && blockRange > swingRange && PlayerUtils.rayHits(nearestEntity, blockRange)) {
                     inSwingRange = false;
                     setTarget(nearestEntity);
                  } else {
                     setTarget(null);
                  }
               } else {
                  Comparator<EntityLivingBase> comparator = null;
                  switch (sort) {
                     case Distance:
                        comparator = Comparator.comparingDouble(KillAuraModule::distanceSq);
                        break;
                     case Health:
                        comparator = Comparator.comparingDouble(EntityLivingBase::func_110143_aJ);
                        break;
                     case Hurt_time:
                        comparator = Comparator.comparingDouble(KillAuraModule::hurtTime);
                        break;
                     case Yaw:
                        comparator = Comparator.comparingDouble(KillAuraModule::yawDifference);
                  }

                  list.sort(comparator);
                  long delay = switchDelay.getInput() < 100.0 && noAttackTicks > 0 ? 100L : (long)switchDelay.getInput();
                  long now = System.currentTimeMillis();
                  long cycle = (long)Math.min(list.size(), targets.getInput()) * delay;
                  Entity chosen = null;

                  for (EntityLivingBase e : list) {
                     UUID uuid = e.func_110124_au();
                     Long l = switchTimes.get(uuid);
                     if (l != null) {
                        if (l > 0L) {
                           if (Math.abs(now - l) < delay) {
                              chosen = e;
                              break;
                           }

                           if (cycle != delay) {
                              switchTimes.put(uuid, -l);
                           } else {
                              switchTimes.remove(uuid);
                           }
                        } else if (Math.abs(now - -l) >= cycle) {
                           switchTimes.remove(uuid);
                        }
                     }
                  }

                  if (chosen == null) {
                     for (EntityLivingBase e : list) {
                        if (switchTimes.get(e.func_110124_au()) == null) {
                           switchTimes.put(e.func_110124_au(), now);
                           chosen = e;
                           break;
                        }
                     }

                     if (chosen == null && exists(previousTarget)) {
                        chosen = previousTarget.entity;
                     }
                  }

                  inSwingRange = true;
                  setTarget(chosen);
               }
            }
         } else {
            setTarget(null);
         }
      } else {
         setTarget(null);
         fakeBlocking = false;
      }
   }

   private static boolean slotFree(boolean attack) {
      return ScaffoldModule.pauseForKillAura() && BedAuraModule.allowsKillAura(attack);
   }

   private static boolean dropWindowItems(S30PacketWindowItems p) {
      Minecraft mc = mc();
      return target != null
         && Hypixel.skywars(2)
         && !Overlay.screenOpen()
         && p.func_148910_d().length == 45
         && PlayerUtils.holdingSword()
         && ItemUtils.sameItem(p.func_148910_d()[mc.field_71439_g.field_71071_by.field_70461_c + 36], mc.field_71439_g.func_70694_bm());
   }

   @Override
   public boolean onReceivePacket(Packet packet, INetHandler handler) {
      if (packet instanceof S2FPacketSetSlot) {
         return !dropSetSlot((S2FPacketSetSlot)packet);
      } else {
         return packet instanceof S30PacketWindowItems ? !dropWindowItems((S30PacketWindowItems)packet) : true;
      }
   }

   @Override
   public void onPreUpdate() {
      Minecraft mc = mc();
      if (interactRotations != null) {
         updateRotations();
      } else {
         findTarget();
         updateAps();
         boolean canAttack = true;
         if (noAttackTicks > 0) {
            noAttackTicks--;
         }

         if (badSwapTicks > 0) {
            badSwapTicks--;
         }

         if (!exists(target)) {
            canAttack = false;
         } else if (disableInInventory.isToggled() && (PacketUtils.sentCloseWindow || Overlay.screenOpen())) {
            canAttack = false;
         }

         if (target != null) {
            if (inSwingRange) {
               updateRotations();
               if (!rotationSmoothing.isAtMin()) {
                  lastClientYaw = mc.field_71439_g.field_70177_z;
                  lastClientPitch = mc.field_71439_g.field_70125_A;
                  returning = true;
               }
            }

            if (autoBlock.packet) {
               if (blockAllowed() && PlayerUtils.holdingSword()) {
                  if (blockState == 0) {
                     setBlocking(false, false);
                  }

                  label341:
                  switch (autoBlock) {
                     case Swap:
                        if (slotFree(false)) {
                           switch (blockState) {
                              case -1:
                              case 1:
                                 if (blockState == -1 || currentAps >= 10.0) {
                                    attackQueued = true;
                                 }

                                 rollLag();
                                 blockState = 0;
                                 swapAway();
                                 serverBlocking = false;
                                 if (!lagging) {
                                    fakeBlocking = false;
                                 }
                                 break label341;
                              case 0:
                                 setBlocking(true, true);
                                 blockState++;
                           }
                        } else {
                           if (BedAuraModule.allowKillAura.isToggled()) {
                              canAttack = false;
                           }

                           blockState = -1;
                        }
                        break;
                     case Dual:
                        boolean free = slotFree(false);
                        boolean noSecond = false;
                        if (free) {
                           int best = -1;
                           int second = -1;
                           double bestDamage = -1.0;
                           double secondDamage = -1.0;

                           for (int i = 0; i < InventoryPlayer.func_70451_h(); i++) {
                              ItemStack itemStack = mc.field_71439_g.field_71071_by.func_70301_a(i);
                              if (ItemUtils.isSword(itemStack)) {
                                 double damage = ItemUtils.attackDamage(itemStack);
                                 if (damage > bestDamage) {
                                    secondDamage = bestDamage;
                                    second = best;
                                    bestDamage = damage;
                                    best = i;
                                 } else if (damage > secondDamage) {
                                    secondDamage = damage;
                                    second = i;
                                 }
                              }
                           }

                           noSecond = second == -1;
                           if (noSecond) {
                              free = false;
                              if (PacketUtils.lastUse == 1) {
                                 setBlocking(false, true);
                                 setBlocking(false, false);
                              }
                           } else if (attackQueued) {
                              blockState = 1;
                              int slot = (dualSwaps++ & 1) == 0 ? best : second;
                              if (slot == PacketUtils.serverSlot) {
                                 slot = slot == best ? second : best;
                              }

                              PlayerUtils.sendSlot(slot);
                           } else {
                              blockState = 0;
                           }
                        }

                        if (!free) {
                           if (BedAuraModule.allowKillAura.isToggled()) {
                              canAttack = false;
                           }

                           blockState = noSecond ? -2 : -1;
                        }
                        break;
                     case Interact_A:
                     case Interact_B:
                     case Interact_C:
                     case Interact_D:
                        if (slotFree(false)) {
                           switch (blockState) {
                              case -1:
                              case 1:
                                 rollLag();
                                 if (blockState == 1 || PacketUtils.lastUse == 1) {
                                    if (autoBlock != KillAuraModule.AutoBlock.Interact_B && autoBlock != KillAuraModule.AutoBlock.Interact_C) {
                                       if (serverBlocking || PacketUtils.lastUse == 1) {
                                          if (autoBlock == KillAuraModule.AutoBlock.Interact_D) {
                                             swapAway();
                                          }

                                          setBlocking(false, true);
                                          if (lagging) {
                                             fakeBlocking = true;
                                          }
                                       }
                                    } else {
                                       PlayerUtils.sendSlot(freeSlot());
                                       if (autoBlock == KillAuraModule.AutoBlock.Interact_C) {
                                          setBlocking(false, true);
                                          if (lagging) {
                                             fakeBlocking = true;
                                          }
                                       } else {
                                          serverBlocking = false;
                                          if (!lagging) {
                                             fakeBlocking = false;
                                          }
                                       }
                                    }
                                 }

                                 blockState = 0;
                                 canAttack = false;
                                 break;
                              case 0:
                                 if (currentAps >= 10.0) {
                                    attackQueued = true;
                                 }

                                 if (attackQueued) {
                                    blockState++;
                                    if ((autoBlock == KillAuraModule.AutoBlock.Interact_B || autoBlock == KillAuraModule.AutoBlock.Interact_C)
                                       && PacketUtils.lastUse != -1) {
                                       PlayerUtils.sendSlot(mc.field_71439_g.field_71071_by.field_70461_c);
                                    }
                                 }
                           }
                        } else {
                           if (BedAuraModule.allowKillAura.isToggled()) {
                              canAttack = false;
                           }

                           blockState = -1;
                        }
                  }
               } else if (blockState != -1) {
                  releaseFlow(blockState);
                  blockState = -1;
                  fakeBlocking = false;
                  serverBlocking = false;
                  canAttack = false;
               }
            }
         }

         if (!inSwingRange && returning) {
            returning = smoothReturn();
         }

         if (!slotFree(true)) {
            canAttack = false;
         }

         boolean forced = false;
         if (forcedAttacks > 0) {
            forcedAttacks--;
            if (autoBlock != KillAuraModule.AutoBlock.Dual || blockState == -1 || blockState == -2) {
               forced = true;
               attackQueued = true;
            }
         }

         if (attackQueued && PacketUtils.noAttackPlaceOrDig()) {
            attackQueued = false;
            if (canAttack) {
               Entity entity = target.entity;
               boolean swinging = inSwingRange;
               boolean inReach = false;
               if (swinging) {
                  boolean sameRange = attackRange == swingRange;
                  inReach = sameRange && rotationSmoothing.isAtMin() || PlayerUtils.rayHits(entity, rotations[0], rotations[1], attackRange);
               }

               if (swinging) {
                  boolean attack = true;
                  boolean swing = true;
                  boolean silent = silentSwingWhileBlocking.isToggled() && PlayerUtils.isBlocking();
                  if (noAttackTicks > 0) {
                     attack = false;
                  } else if (!inReach) {
                     attack = false;
                  }

                  if (disableWhileBlocking.isToggled() && PlayerUtils.isBlocking()) {
                     swing = false;
                     attack = false;
                  } else if (AntiKnockbackModule.disableAttackWhileDelay.isToggled() && AntiKnockbackModule.delayUntil.get() != 0L) {
                     swing = false;
                     attack = false;
                  } else if (!forced && HitSelectModule.holdForKillAura(entity)) {
                     swing = false;
                     attack = false;
                  } else if (ModuleManager.enabled("Displace") != null && DisplaceModule.killAura.isToggled()) {
                     if (DisplaceModule.queued) {
                        attack = false;
                     } else if (DisplaceModule.lastAt > 0L && Math.abs(System.currentTimeMillis() - DisplaceModule.lastAt) < 60L) {
                        DisplaceModule.rearm();
                     } else if (!forced) {
                        if (DisplaceModule.holding) {
                           swing = false;
                           attack = false;
                        } else if (DisplaceModule.overrideAttacks.isToggled() && DisplaceModule.canDisplace(entity, false, false)) {
                           swing = false;
                           attack = false;
                        }
                     }
                  }

                  if (attack) {
                     attackedThisTick = true;
                     attacking = true;
                     PlayerUtils.attack(entity, silent);
                     attacking = false;
                     Irc.onKillAuraHit();
                  } else if (swing) {
                     PlayerUtils.swing(silent, false);
                     ClickUtils.onAttackClick();
                  } else {
                     setDelay(true);
                  }
               }

               if (blockAllowed() && blockState == 1 && autoBlock.interacts) {
                  boolean interact = true;
                  boolean block = true;
                  if (disableWhileBlocking.isToggled() && PlayerUtils.isBlocking()) {
                     interact = false;
                  }

                  if (inReach && interact) {
                     MovingObjectPosition hit = BotCheck.rayTrace(
                        entity,
                        attackRange + 0.3,
                        mc.field_71439_g.field_70165_t,
                        mc.field_71439_g.field_70163_u,
                        mc.field_71439_g.field_70161_v,
                        rotations[0],
                        rotations[1]
                     );
                     if (hit != null) {
                        Vec3 vec3 = new Vec3(
                           hit.field_72307_f.field_72450_a - entity.field_70165_t,
                           hit.field_72307_f.field_72448_b - entity.field_70163_u,
                           hit.field_72307_f.field_72449_c - entity.field_70161_v
                        );
                        PacketUtils.send(new C02PacketUseEntity(entity, vec3));
                        PacketUtils.send(new C02PacketUseEntity(entity, net.minecraft.network.play.client.C02PacketUseEntity.Action.INTERACT));
                     } else {
                        block = false;
                     }
                  }

                  if (!ItemUtils.isSword(mc.field_71439_g.field_71071_by.func_70301_a(PacketUtils.serverSlot))) {
                     block = false;
                  }

                  if (block) {
                     setBlocking(true, true);
                  }
               }
            }
         }
      }
   }

   private static boolean rightDown() {
      return Mouse.isButtonDown(1);
   }

   private static void rollLag() {
      if ((lagAccumulator = lagAccumulator + (int)autoBlockLag.getInput()) >= 100) {
         lagAccumulator -= 100;
         lagging = true;
      } else {
         lagging = false;
      }
   }

   @Override
   public void onKnockback(S12PacketEntityVelocity packet, long now) {
      if (!attackOnDamage.isAtMin() && now - PacketUtils.lastVelocity > 250L) {
         forceAttacks((int)attackOnDamage.getInput());
      }
   }

   private static double distanceSq(EntityLivingBase e) {
      return mc().field_71439_g.func_70068_e(e);
   }

   @SubscribeEvent
   public void onMouse(MouseEvent e) {
      Minecraft mc = mc();
      if (e.button == 0) {
         if (e.buttonstate && target != null) {
            if (mc.field_71476_x != null && mc.field_71476_x.field_72308_g != null) {
               e.setCanceled(true);
            } else if (autoBlock.packet && blockAllowed()) {
               e.setCanceled(true);
            }
         }
      } else if (e.button == 1) {
         if (!e.buttonstate) {
            passedRightClick = false;
         }

         if (autoBlock.packet) {
            if (PlayerUtils.holdingSword()) {
               int n;
               if (target != null
                  && manualBlock.isToggled()
                  && blockState == -1
                  && (n = KeyUtils.heldHotbarKey()) != -1
                  && !ItemUtils.isSword(mc.field_71439_g.field_71071_by.func_70301_a(n))) {
                  return;
               }

               if (target == null && mc.field_71476_x != null) {
                  if (mc.field_71476_x.field_72308_g != null && BotCheck.isBot(mc.field_71476_x.field_72308_g)) {
                     fakeBlocking = false;
                     return;
                  }

                  BlockPos pos = mc.field_71476_x.func_178782_a();
                  if (pos != null && BlockUtils.isInteractable(BlockUtils.getBlock(pos))) {
                     fakeBlocking = false;
                     return;
                  }
               }

               if (autoBlock == KillAuraModule.AutoBlock.Dual) {
                  if (e.buttonstate) {
                     if (target == null) {
                        fakeBlocking = true;
                     }
                  } else {
                     fakeBlocking = false;
                  }
               } else if (e.buttonstate) {
                  fakeBlocking = true;
               } else if (target == null) {
                  fakeBlocking = false;
               }

               e.setCanceled(true);
            }
         } else if (autoBlock == KillAuraModule.AutoBlock.Manual
            && e.buttonstate
            && target != null
            && !weaponOnly.isToggled()
            && !PlayerUtils.holdingSword()
            && mc.field_71476_x.field_72308_g == null) {
            e.setCanceled(true);
         }
      }
   }

   public static boolean blockAllowed() {
      return !manualBlock.isToggled() || rightDown();
   }

   @Override
   public void guiUpdate() {
      SliderSetting.order(attackRangeSetting, swingRangeSetting);
      SliderSetting.order(swingRangeSetting, blockRangeSetting);
      attackRange = attackRangeSetting.getInput();
      swingRange = swingRangeSetting.getInput();
      blockRange = blockRangeSetting.getInput();
      double d = Math.max(Math.max(attackRange, swingRange), blockRange) + 1.2;
      scanRangeSq = d * d;
      autoBlock = KillAuraModule.AutoBlock.values()[(int)autoBlockSetting.getInput()];
      rotation = KillAuraModule.Rotation.values()[(int)rotationSetting.getInput()];
      sort = KillAuraModule.Sort.values()[(int)sortSetting.getInput()];
   }

   private static int freeSlot() {
      int current = PlayerUtils.currentSlot();
      InventoryPlayer inventory = mc().field_71439_g.field_71071_by;

      for (int i = 0; i < 9; i++) {
         if (i != current && inventory.func_70301_a(i) == null) {
            return i;
         }
      }

      for (int i = 0; i < 9; i++) {
         if (i != current) {
            Item item = inventory.func_70301_a(i).func_77973_b();
            if (item != FREE_SKIP[0] && item != FREE_SKIP[1] && item != FREE_SKIP[2]) {
               return i;
            }
         }
      }

      return (current + 1) % 9;
   }

   private static float[] takeRotations() {
      float[] rot = rotations;
      rotations = null;
      if (DisplaceModule.queued) {
         DisplaceModule.queued = false;
         if (rot != null
            && target != null
            && !attackedThisTick
            && (!disableWhileBlocking.isToggled() || !PlayerUtils.isBlocking())
            && PlayerUtils.rayHits(target.entity, rot[0], rot[1], attackRange)) {
            rot[0] += DisplaceModule.offset();
            forcedAttacks++;
            skipSmoothing = true;
            DisplaceModule.startBlink();
         } else {
            DisplaceModule.clear();
         }
      }

      return rot;
   }

   @Override
   public void guiButtonToggled(ButtonSetting b) {
      if (b == hitThroughBlocks && hitThroughBlocks.isToggled()) {
         aimPoint = null;
         aimPoints.clear();
      }
   }

   public enum AutoBlock {
      Manual(false, false, false),
      Vanilla(false, false, false),
      Damage(false, false, false),
      Fake(false, false, false),
      Interact_A(true, true, true),
      Interact_B(true, true, true),
      Interact_C(true, true, true),
      Interact_D(true, true, true),
      Swap(false, true, true),
      Dual(true, true, false);

      public final boolean interacts;
      public final boolean packet;
      public final boolean lags;

      AutoBlock(boolean interacts, boolean packet, boolean lags) {
         this.interacts = interacts;
         this.packet = packet;
         this.lags = lags;
      }
   }

   public enum Rotation {
      Silent,
      Lock_view,
      None;
   }

   public enum Sort {
      Distance,
      Health,
      Hurt_time,
      Yaw;
   }

   public static class Target {
      public final Entity entity;
      public final boolean living;

      Target(Entity entity) {
         this.entity = entity;
         this.living = entity instanceof EntityLivingBase;
      }

      public float maxHealth() {
         return this.living ? ((EntityLivingBase)this.entity).func_110138_aP() : 20.0F;
      }

      public float health() {
         return this.living ? Strings.health((EntityLivingBase)this.entity) : 20.0F;
      }

      public boolean exists() {
         return this.entity != null && Minecraft.func_71410_x().field_71441_e.func_73045_a(this.entity.func_145782_y()) != null;
      }
   }

   private static class Timer {
      long last = 0L;

      private Timer() {
      }

      void reset() {
         this.last = System.currentTimeMillis();
      }

      boolean passed(long ms) {
         return System.currentTimeMillis() - this.last >= ms;
      }
   }
}
