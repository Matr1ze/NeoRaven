package xyz.daikirai.hook;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.client.renderer.entity.layers.LayerCape;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemStack;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.network.ThreadQuickExitException;
import net.minecraft.network.play.client.C01PacketChatMessage;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.client.C09PacketHeldItemChange;
import net.minecraft.network.play.client.C0APacketAnimation;
import net.minecraft.network.play.client.C0BPacketEntityAction;
import net.minecraft.network.play.client.C0DPacketCloseWindow;
import net.minecraft.network.play.client.C0EPacketClickWindow;
import net.minecraft.network.play.client.C16PacketClientStatus;
import net.minecraft.network.play.client.C03PacketPlayer.C04PacketPlayerPosition;
import net.minecraft.network.play.client.C03PacketPlayer.C05PacketPlayerLook;
import net.minecraft.network.play.client.C03PacketPlayer.C06PacketPlayerPosLook;
import net.minecraft.network.play.client.C0BPacketEntityAction.Action;
import net.minecraft.network.play.server.S02PacketChat;
import net.minecraft.network.play.server.S03PacketTimeUpdate;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S19PacketEntityStatus;
import net.minecraft.network.play.server.S1DPacketEntityEffect;
import net.minecraft.network.play.server.S23PacketBlockChange;
import net.minecraft.network.play.server.S27PacketExplosion;
import net.minecraft.network.play.server.S2FPacketSetSlot;
import net.minecraft.network.play.server.S30PacketWindowItems;
import net.minecraft.network.play.server.S40PacketDisconnect;
import net.minecraft.network.play.server.S45PacketTitle;
import net.minecraft.potion.Potion;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import net.minecraftforge.common.ForgeHooks;
import xyz.daikirai.client.Account;
import xyz.daikirai.client.CapeLayer;
import xyz.daikirai.client.ChatCommands;
import xyz.daikirai.client.FakePlayer;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.client.Irc;
import xyz.daikirai.event.MotionEvent;
import xyz.daikirai.gui.Console;
import xyz.daikirai.gui.onyx.hud.FloatingChest;
import xyz.daikirai.lua.LuaEvents;
import xyz.daikirai.mixin.IEntityPlayerSP;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.SettingsModule;
import xyz.daikirai.module.movement.TargetStrafeModule;
import xyz.daikirai.module.player.ChestAuraModule;
import xyz.daikirai.module.render.AntiDebuffModule;
import xyz.daikirai.module.render.AntiShuffleModule;
import xyz.daikirai.module.render.CameraModules;
import xyz.daikirai.module.render.FuriahHitEffectModule;
import xyz.daikirai.module.render.WeaponWispsModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.render.victory.VictoryPlayback;
import xyz.daikirai.script.ScriptEvents;
import xyz.daikirai.script.ScriptManager;
import xyz.daikirai.util.MoveUtils;
import xyz.daikirai.util.PacketQueue;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.PlayerUtils;
import xyz.daikirai.util.RenderUtils;
import xyz.daikirai.util.RotationManager;
import xyz.daikirai.util.SwapSlot;
import xyz.daikirai.via.modern.ViaHooks;
import xyz.daikirai.via.modern.ViaTerrainSupport;

public final class Hooks {
   private static final Minecraft mc = Minecraft.func_71410_x();
   public static boolean spoofingItemAsFist;
   public static boolean resetAnimationProgress;
   public static int stopSpoofTick;
   public static int extraSpoofTicks;
   public static boolean spoofingItem;
   public static int lastAttackTick = -1;
   public static int lastJumpTick = -1;
   public static Entity lastAttackTarget;
   public static int lastAttackTargetTick = -1;
   public static float lastAttackDistance;

   private Hooks() {
   }

   private static Module on(String name) {
      return ModuleManager.enabled(name);
   }

   private static Module any(String name) {
      return ModuleManager.get(name);
   }

   public static String renderString(String s) {
      if (s == null) {
         return null;
      }

      Module nameHider = any("Name Hider");
      if (mc.field_71439_g != null && nameHider != null && nameHider.isEnabled()) {
         String name = Console.nick.isEmpty() ? mc.field_71439_g.func_70005_c_() : Console.nick;
         if (s.length() >= name.length()) {
            s = s.replace(name, ChatCommands.nameHider);
         }
      }

      Module antiShuffle = AntiShuffleModule.instance;
      if (antiShuffle != null && antiShuffle.isEnabled()) {
         s = s.replace("§k", "");
      }

      return s;
   }

   public static void onUpdate() {
      preUpdate();
      float[] rotations = RotationManager.request(RotationManager.lastYaw, RotationManager.lastPitch);
      if (rotations == null) {
         RotationManager.rotating = false;
      } else {
         RotationManager.set(rotations);
         RotationManager.rotating = true;
      }
   }

   private static void preUpdate() {
      Hypixel.tick();
      PlayerUtils.onPlayerUpdate();
      if (on("Chat Commands") != null) {
         ChatCommands.tick();
      }

      String[] enabledOrder = new String[]{"AntiVoid", "Displace", "KillAura", "KillAura2", "Scaffold", "Scaffold2", "SafeWalk", "NoSlow"};

      for (String name : enabledOrder) {
         Module m;
         if ((m = on(name)) != null) {
            m.onPreUpdate();
         }
      }

      Module var7;
      if ((var7 = any("Hitbox")) != null) {
         var7.onPreUpdateAlways();
      }

      if ((var7 = any("AntiFireball")) != null) {
         var7.onPreUpdateAlways();
      }

      String[] enabledOrder2 = new String[]{
         "BedAura",
         "AutoRod",
         "AutoRodNew",
         "Bridge Assist",
         "Long Jump",
         "InvManager",
         "ChestAura",
         "ChestStealer",
         "WoolWars",
         "AutoClicker",
         "AutoRequeue",
         "AutoWho",
         "Lag Range",
         "Limbo",
         "AutoLadder",
         "Water Bucket",
         "WTap",
         "Stasis",
         "Sprint"
      };

      for (String name : enabledOrder2) {
         if ((var7 = on(name)) != null) {
            var7.onPreUpdate();
         }
      }

      if (ScriptManager.events != null) {
         ScriptEvents.preUpdate();
      }
   }

   public static boolean onUpdateWalkingPlayer(boolean lastReportedGround) {
      EntityPlayerSP p = mc.field_71439_g;
      IEntityPlayerSP acc = (IEntityPlayerSP)p;
      ViaHooks.onNativePlayerTick(p);

      try {
         float yaw;
         float pitch;
         if (RotationManager.rotating) {
            yaw = RotationManager.serverYaw;
            pitch = RotationManager.serverPitch;
         } else if (RotationManager.wasRotating) {
            yaw = RotationManager.serverYaw - RotationManager.serverYaw % 360.0F + p.field_70177_z % 360.0F;
            pitch = p.field_70125_A;
            p.field_71154_f = p.field_71163_h = yaw;
            p.field_70126_B = p.field_71163_h;
            p.field_70177_z = p.field_71163_h;
         } else {
            yaw = p.field_70177_z;
            pitch = p.field_70125_A;
         }

         MotionEvent e = new MotionEvent(
            p.field_70165_t, p.func_174813_aQ().field_72338_b, p.field_70161_v, yaw, pitch, p.field_70122_E, p.func_70051_ag(), p.func_70093_af()
         );
         preMotion(e);
         LuaEvents.motion(e, true);
         if (yaw != e.yaw || pitch != e.pitch) {
            yaw = e.yaw;
            RotationManager.serverYaw = e.yaw;
            pitch = e.pitch;
            RotationManager.serverPitch = e.pitch;
            RotationManager.rotating = true;
         }

         boolean sprint = e.sprinting;
         if (sprint != acc.getServerSprintState()) {
            if (sprint) {
               mc.func_147114_u().func_147297_a(new C0BPacketEntityAction(p, Action.START_SPRINTING));
            } else {
               mc.func_147114_u().func_147297_a(new C0BPacketEntityAction(p, Action.STOP_SPRINTING));
            }

            acc.setServerSprintState(sprint);
         }

         boolean sneak = e.sneaking;
         if (sneak != acc.getServerSneakState()) {
            if (sneak) {
               mc.func_147114_u().func_147297_a(new C0BPacketEntityAction(p, Action.START_SNEAKING));
            } else {
               mc.func_147114_u().func_147297_a(new C0BPacketEntityAction(p, Action.STOP_SNEAKING));
            }

            acc.setServerSneakState(sneak);
         }

         Module freecam = any("Freecam");
         if (mc.func_175606_aa() == p || freecam != null && freecam.isFreecamActive()) {
            float lastYaw = acc.getLastReportedYaw();
            float lastPitch = acc.getLastReportedPitch();
            if (RotationManager.rotating) {
               RotationManager.updateBody(yaw);
            }

            RotationManager.wasRotating = RotationManager.rotating;
            RotationManager.setLast(yaw, pitch, lastPitch);
            double dx = e.x - acc.getLastReportedPosX();
            double dy = e.y - acc.getLastReportedPosY();
            double dz = e.z - acc.getLastReportedPosZ();
            double dyaw = yaw - lastYaw;
            double dpitch = pitch - lastPitch;
            int ticks = acc.getPositionUpdateTicks();
            double movementThreshold = ViaHooks.nativePositionThreshold(9.0E-4);
            boolean moved = dx * dx + dy * dy + dz * dz > movementThreshold || ticks >= ViaHooks.nativeReminderTicks(20);
            boolean rotated = dyaw != 0.0 || dpitch != 0.0;
            if (p.field_70154_o == null) {
               if (moved && rotated) {
                  p.field_71174_a.func_147297_a(new C06PacketPlayerPosLook(e.x, e.y, e.z, yaw, pitch, e.onGround));
               } else if (moved) {
                  p.field_71174_a.func_147297_a(new C04PacketPlayerPosition(e.x, e.y, e.z, e.onGround));
               } else if (rotated) {
                  p.field_71174_a.func_147297_a(new C05PacketPlayerLook(yaw, pitch, e.onGround));
               } else {
                  p.field_71174_a.func_147297_a(new C03PacketPlayer(e.onGround));
               }
            } else {
               p.field_71174_a.func_147297_a(new C06PacketPlayerPosLook(p.field_70159_w, -999.0, p.field_70179_y, yaw, pitch, e.onGround));
               moved = false;
            }

            if (moved) {
               acc.setLastReportedPosX(e.x);
               acc.setLastReportedPosY(e.y);
               acc.setLastReportedPosZ(e.z);
               acc.setPositionUpdateTicks(0);
            } else {
               acc.setPositionUpdateTicks(ticks + 1);
            }

            if (rotated) {
               acc.setLastReportedYaw(yaw);
               acc.setLastReportedPitch(pitch);
            }

            postMotion();
            LuaEvents.motion(e, false);
            return e.onGround;
         }
      } catch (Exception var26) {
      }

      return lastReportedGround;
   }

   private static void preMotion(MotionEvent e) {
      PlayerUtils.onPreMotion(e);
      Module m;
      if ((m = on("WTap")) != null) {
         m.onPreMotion(e);
      }

      if ((m = on("BedAura")) != null) {
         m.onPreMotion(e);
      }

      if ((m = any("Tower")) != null) {
         m.onPreMotionAlways(e);
      }

      String[] order = new String[]{
         "AntiVoid",
         "KillAura2",
         "Scaffold",
         "NoSlow",
         "InvMove",
         "Bhop",
         "Long Jump",
         "Speed",
         "AutoPlace",
         "Freecam",
         "NoFall",
         "Speed Builders",
         "Bed Wars",
         "AntiCheat",
         "Duels Stats",
         "AutoGapple"
      };

      for (String name : order) {
         if ((m = on(name)) != null) {
            m.onPreMotion(e);
         }
      }

      if (ScriptManager.events != null) {
         ScriptEvents.preMotion(e);
      }

      if ((m = on("Sprint")) != null) {
         m.onPreMotion(e);
      }
   }

   private static void postMotion() {
      String[] order = new String[]{"AntiVoid", "Displace", "KillAura", "KillAura2", "NoSlow", "InvMove", "AutoBlock", "AutoBlock2", "ChestAura"};

      for (String name : order) {
         Module m;
         if ((m = on(name)) != null) {
            m.onPostMotion();
         }
      }

      if (ScriptManager.events != null) {
         ScriptEvents.postMotion();
      }
   }

   public static void onPlayerSlowdown() {
      Module noSlow = any("NoSlow");
      if (noSlow == null || !noSlow.onPlayerSlowdown()) {
         mc.field_71439_g.field_71158_b.field_78902_a *= 0.2F;
         mc.field_71439_g.field_71158_b.field_78900_b *= 0.2F;
      }
   }

   public static void onUpdateEntityActionState() {
      Module m;
      if ((m = on("Jump Reset")) != null) {
         m.onUpdateEntityActionState();
      }
   }

   public static void postPlayerInput() {
      Module m;
      if ((m = any("Scaffold")) != null) {
         m.onPostPlayerInputAlways();
      }

      if ((m = any("Tower")) != null) {
         m.onPostPlayerInputAlways();
      }

      String[] order = new String[]{
         "AntiVoid",
         "Freecam",
         "KillAura",
         "KillAura2",
         "Bhop",
         "NoSlow",
         "SafeWalk",
         "Long Jump",
         "Dolphin",
         "AntiAFK",
         "InvMove",
         "TargetStrafe",
         "Stasis",
         "AutoGapple",
         "Scaffold2",
         "Velocity2",
         "Bridge Assist"
      };

      for (String name : order) {
         if ((m = on(name)) != null) {
            m.onPostPlayerInput();
         }
      }

      if (ScriptManager.events != null) {
         ScriptEvents.postPlayerInput();
      }

      if (RotationManager.remapMovementInput() && PlayerUtils.isMoving()) {
         TargetStrafeModule orbit = TargetStrafeModule.activeOrbit();
         float speed = Math.max(Math.abs(mc.field_71439_g.field_71158_b.field_78900_b), Math.abs(mc.field_71439_g.field_71158_b.field_78902_a));
         if (orbit != null) {
            double relative = Math.toRadians(RotationManager.serverYaw - orbit.orbitDirection());
            mc.field_71439_g.field_71158_b.field_78900_b = speed * (float)Math.cos(relative);
            mc.field_71439_g.field_71158_b.field_78902_a = speed * (float)Math.sin(relative);
         } else {
            float target = MathHelper.func_76142_g(MoveUtils.moveYaw(mc.field_71439_g.field_70177_z));
            float bestForward = 0.0F;
            float bestStrafe = 0.0F;
            float best = -1.0F;

            for (float forward = -1.0F; forward <= 1.0F; forward++) {
               for (float strafe = -1.0F; strafe <= 1.0F; strafe++) {
                  if (forward != 0.0F || strafe != 0.0F) {
                     float yaw = MathHelper.func_76142_g(MoveUtils.moveYaw(RotationManager.serverYaw, forward, strafe));
                     float diff = Math.abs(MathHelper.func_76142_g(target - yaw));
                     if (best == -1.0F || diff < best) {
                        best = diff;
                        bestForward = forward;
                        bestStrafe = strafe;
                     }
                  }
               }
            }

            mc.field_71439_g.field_71158_b.field_78900_b = bestForward * speed;
            mc.field_71439_g.field_71158_b.field_78902_a = bestStrafe * speed;
         }
      }
   }

   public static boolean onJump(EntityLivingBase entity) {
      if (entity != mc.field_71439_g) {
         return false;
      }

      lastJumpTick = entity.field_70173_aa;
      mc.field_71439_g.field_70181_x = ViaHooks.nativeModernTerrainPhysics(entity) ? 0.42F * ViaTerrainSupport.jumpFactor(entity) : 0.42F;
      if (mc.field_71439_g.func_70644_a(Potion.field_76430_j)) {
         mc.field_71439_g.field_70181_x = mc.field_71439_g.field_70181_x + (mc.field_71439_g.func_70660_b(Potion.field_76430_j).func_76458_c() + 1) * 0.1F;
      }

      if (mc.field_71439_g.func_70051_ag()) {
         TargetStrafeModule orbit = TargetStrafeModule.activeOrbit();
         float f = (orbit == null ? RotationManager.movementYaw() : orbit.orbitDirection()) * (float) (Math.PI / 180.0);
         float f2 = 0.2F;
         mc.field_71439_g.field_70159_w = mc.field_71439_g.field_70159_w - MathHelper.func_76126_a(f) * f2;
         mc.field_71439_g.field_70179_y = mc.field_71439_g.field_70179_y + MathHelper.func_76134_b(f) * f2;
      }

      mc.field_71439_g.field_70160_al = true;
      ForgeHooks.onLivingJump(mc.field_71439_g);
      return true;
   }

   public static boolean stopOnEdge(Entity entity, boolean originalFlag) {
      if (entity != mc.field_71439_g) {
         return originalFlag;
      }

      if (!mc.field_71439_g.field_70122_E) {
         return originalFlag;
      }

      if (PlayerUtils.isAirBelow()) {
         Module tower = any("Tower");
         if (tower != null && !tower.allowsSafeWalk()) {
            return false;
         }

         Module scaffold = any("Scaffold");
         if (scaffold != null && scaffold.stopsOnEdge()) {
            return true;
         }

         Module safeWalk = on("SafeWalk");
         if (safeWalk != null && safeWalk.stopsOnEdge()) {
            return true;
         }
      }

      return originalFlag;
   }

   public static float getMovementYaw(Entity entity) {
      return entity == mc.field_71439_g ? RotationManager.movementYaw() : entity.field_70177_z;
   }

   public static boolean isBlocking(EntityPlayer player) {
      return player == mc.field_71439_g && fakeBlocking() && PlayerUtils.holdingSword()
         ? true
         : player.func_71039_bw() && player.func_71011_bu().func_77973_b().func_77661_b(player.func_71011_bu()) == EnumAction.BLOCK;
   }

   public static int getItemInUseCount(EntityPlayer player, int count) {
      return player == mc.field_71439_g && fakeBlocking() && PlayerUtils.holdingSword() ? 1 : count;
   }

   private static boolean fakeBlocking() {
      Module killAura = any("KillAura");
      Module killAura2 = any("KillAura2");
      Module autoBlock = any("AutoBlock");
      Module autoBlock2 = any("AutoBlock2");
      return killAura != null && killAura.isFakeBlocking()
         || killAura2 != null && killAura2.isFakeBlocking()
         || autoBlock != null && autoBlock.isFakeBlocking()
         || autoBlock2 != null && autoBlock2.isFakeBlocking();
   }

   public static void onAttackSlowdown(Entity target) {
      Module m;
      if ((m = on("Reduce")) != null) {
         m.onAttackSlowdown(target);
      } else if ((m = on("KeepSprint")) != null) {
         m.onAttackSlowdown(target);
      } else {
         mc.field_71439_g.field_70159_w *= 0.6;
         mc.field_71439_g.field_70179_y *= 0.6;
         mc.field_71439_g.func_70031_b(false);
      }
   }

   public static void getMouseOver() {
      if (mc.field_71439_g != null && mc.field_71441_e != null) {
         Module m;
         if ((m = on("GhostHand")) != null && m.overrideMouseOver()) {
            return;
         }

         if ((m = on("AimAssist")) != null && m.overrideMouseOver()) {
            return;
         }

         if ((m = on("Bridge Assist")) != null && m.overrideMouseOver()) {
            return;
         }

         Module autoClicker = any("AutoClicker");
         if (autoClicker != null && autoClicker.isClickingForReach() && (m = any("Reach")) != null && m.overrideMouseOver()) {
            return;
         }
      }

      if (mc.field_71460_t != null) {
         mc.field_71460_t.func_78473_a(1.0F);
      }
   }

   public static float getHurtCam() {
      return CameraModules.hurtCam();
   }

   public static boolean shouldCameraClip() {
      return CameraModules.shouldCameraClip();
   }

   public static float getRotationPitchHead(EntityLivingBase entity, float partialTicks) {
      if (entity == null) {
         return 0.0F;
      } else {
         return entity != mc.field_71439_g
            ? entity.field_70127_C + (entity.field_70125_A - entity.field_70127_C) * partialTicks
            : RotationManager.headPitch(entity, partialTicks);
      }
   }

   public static <E extends EntityLivingBase> void doRenderLayer(
      RendererLivingEntity<E> renderer, LayerRenderer<E> layer, E e, float f, float f2, float f3, float f4, float f5, float f6, float f7
   ) {
      if (e instanceof AbstractClientPlayer && layer instanceof LayerCape) {
         CapeLayer.render((RenderPlayer)renderer, (AbstractClientPlayer)e, f3);
      } else {
         layer.func_177141_a(e, f, f2, f3, f4, f5, f6, f7);
      }
   }

   public static void onAttackTarget(Entity target) {
      lastAttackTarget = target;
      lastAttackTargetTick = mc.field_71439_g == null ? -1 : mc.field_71439_g.field_70173_aa;
      lastAttackDistance = target != null && mc.field_71439_g != null ? mc.field_71439_g.func_70032_d(target) : 0.0F;
   }

   public static ItemStack getItemToRender(ItemStack itemStack) {
      Object object = spoofedItem();
      if (object != null) {
         resetAnimationProgress = true;
         spoofingItem = true;
         if (object.equals(0)) {
            itemStack = null;
            spoofingItemAsFist = true;
         } else {
            itemStack = (ItemStack)object;
         }
      } else {
         if (spoofingItem) {
            itemStack = mc.field_71439_g.func_70694_bm();
            stopSpoofTick = mc.field_71439_g.field_70173_aa;
            extraSpoofTicks = 5;
         }

         if (extraSpoofTicks > 0) {
            resetAnimationProgress = true;
            if (mc.field_71439_g.field_70173_aa != stopSpoofTick) {
               stopSpoofTick++;
               extraSpoofTicks--;
            }
         }

         spoofingItemAsFist = false;
         spoofingItem = false;
      }

      return itemStack;
   }

   private static Object spoofedItem() {
      Module autoSwap = any("AutoSwap");
      Module scaffold = any("Scaffold");
      if (autoSwap == null || !toggled(autoSwap, "Spoof item") || SwapSlot.Scaffold.slot == -1 || scaffold == null || !scaffold.isScaffolding()) {
         Module autoTool = any("AutoTool");
         if (autoTool != null && autoTool.spoofedSlot() != -1 && toggled(autoTool, "Spoof item")) {
            ItemStack itemStack = mc.field_71439_g.field_71071_by.func_70301_a(autoTool.spoofedSlot());
            return itemStack == null ? 0 : itemStack;
         } else {
            Module longJump = any("Long Jump");
            if (longJump != null && longJump.spoofedSlot() != -1) {
               ItemStack itemStack = mc.field_71439_g.field_71071_by.func_70301_a(longJump.spoofedSlot());
               return itemStack == null ? 0 : itemStack;
            } else {
               return null;
            }
         }
      } else {
         if (SwapSlot.Scaffold.slot == mc.field_71439_g.field_71071_by.field_70461_c) {
            return null;
         }

         ItemStack itemStack = SwapSlot.Scaffold.getItemStack();
         return itemStack == null ? 0 : itemStack;
      }
   }

   private static boolean toggled(Module m, String setting) {
      return ((ButtonSetting)ModuleManager.setting(m, setting)).isToggled();
   }

   public static float setAnimationProgress(float f) {
      if (resetAnimationProgress) {
         resetAnimationProgress = false;
         return 0.0F;
      } else {
         return f;
      }
   }

   public static void updateModelVisibilities(AbstractClientPlayer player, ModelPlayer model) {
      if (player == mc.field_71439_g && spoofingItemAsFist) {
         model.field_78120_m = 0;
      }
   }

   private static boolean serverbound(Packet<?> packet) {
      return packet != null && packet.getClass().getName().contains(".client.");
   }

   public static boolean onSend(Packet<?> packet) {
      if (!serverbound(packet)) {
         return true;
      }

      if (packet instanceof C02PacketUseEntity
         && mc.field_71441_e != null
         && ((C02PacketUseEntity)packet).func_149564_a(mc.field_71441_e) instanceof FakePlayer) {
         return false;
      }

      if (packet == PacketUtils.sendingNoEvent) {
         return packet == PacketUtils.sendingQueued ? true : finalSendCheck(packet);
      }

      PacketUtils.track(packet);
      if (!LuaEvents.send(packet)) {
         return false;
      }

      if (ScriptManager.events != null && PacketUtils.sendingSkipScripts != packet && !ScriptEvents.packetSent(packet)) {
         return false;
      }

      Module disabler = on("Disabler");
      if (disabler != null && !disabler.onSendPacket(packet)) {
         return false;
      }

      if (packet instanceof C01PacketChatMessage) {
         String s = ((C01PacketChatMessage)packet).func_149439_c();
         if (!s.isEmpty() && s.charAt(0) == '/' && !Hypixel.onHypixel() && !Account.isDev() && s.startsWith("/packetdebugger")) {
            return false;
         }

         if (ModuleManager.chatCommands.isEnabled() && ChatCommands.handle(s)) {
            return false;
         }

         if (PacketUtils.sending != packet && Irc.onChat(s)) {
            return false;
         }

         Module m;
         if ((m = on("Chat Bypass")) != null && !m.onSendPacket(packet)) {
            return false;
         }
      }

      Module m;
      if ((m = on("Freecam")) != null && !m.onSendPacket(packet)) {
         return false;
      }

      if ((m = on("KillAura")) != null && !m.onSendPacket(packet)) {
         return false;
      }

      if ((m = on("AutoGapple")) != null && !m.onSendPacket(packet)) {
         return false;
      }

      if (packet instanceof C03PacketPlayer) {
         if ((m = on("AutoPlace")) != null) {
            m.onSendPacket(packet);
         }

         if ((m = any("Stasis")) != null && !m.onSendPacketAlways(packet)) {
            return false;
         }
      } else if (packet instanceof C09PacketHeldItemChange) {
         if ((m = on("BedAura")) != null && !m.onSendPacket(packet)) {
            return false;
         }

         if ((m = on("AutoRod")) != null) {
            m.onSendPacket(packet);
         }

         if ((m = on("Hit Select")) != null) {
            m.onSendPacket(packet);
         }
      } else if (packet instanceof C07PacketPlayerDigging) {
         String[] cancelling = new String[]{"NoSlow", "BedAura", "AutoPlace"};

         for (String name : cancelling) {
            if ((m = on(name)) != null && !m.onSendPacket(packet)) {
               return false;
            }
         }

         if ((m = on("Freeze")) != null) {
            m.onSendPacket(packet);
         }
      } else if (packet instanceof C08PacketPlayerBlockPlacement) {
         String[] cancelling = new String[]{"NoSlow", "BedAura", "AutoPlace", "FastPlace"};

         for (String name : cancelling) {
            if ((m = on(name)) != null && !m.onSendPacket(packet)) {
               return false;
            }
         }

         if ((m = on("AntiKnockback")) != null) {
            m.onSendPacket(packet);
         }

         if ((m = on("AutoRod")) != null) {
            m.onSendPacket(packet);
         }

         PlayerUtils.onPlace((C08PacketPlayerBlockPlacement)packet);
      } else if (packet instanceof C02PacketUseEntity) {
         if ((m = on("Hit Select")) != null) {
            m.onSendPacket(packet);
         }

         if ((m = on("Freeze")) != null) {
            m.onSendPacket(packet);
         }

         lastAttackTick = mc.field_71439_g == null ? -1 : mc.field_71439_g.field_70173_aa;
      } else if (packet instanceof C0APacketAnimation) {
         if ((m = on("AutoPlace")) != null && !m.onSendPacket(packet)) {
            return false;
         }
      } else if (!(packet instanceof C16PacketClientStatus) && !(packet instanceof C0DPacketCloseWindow) && !(packet instanceof C0EPacketClickWindow)) {
         if (packet instanceof C0BPacketEntityAction && (m = on("WTap")) != null) {
            m.onSendPacket(packet);
         }
      } else {
         if (packet instanceof C0EPacketClickWindow && (m = on("InvManager")) != null) {
            m.onSendPacket(packet);
         }

         if ((m = on("InvMove")) != null && !m.onSendPacket(packet)) {
            return false;
         }
      }

      if ((m = on("AutoBlock")) != null) {
         m.onSendPacket(packet);
      }

      return !lagPassesOutbound(packet) ? false : finalSendCheck(packet);
   }

   public static boolean finalSendCheck(Packet<?> packet) {
      PacketUtils.trackPost(packet);
      boolean send = true;
      Module killAura;
      if (packet instanceof C09PacketHeldItemChange && (killAura = on("KillAura")) != null && !killAura.allowHeldItemPacket()) {
         send = false;
      }

      if (send && packet instanceof C02PacketUseEntity) {
         C02PacketUseEntity interaction = (C02PacketUseEntity)packet;
         WeaponWispsModule.attackPacket(interaction);
         FuriahHitEffectModule.attackPacket(interaction);
      }

      if (send && packet instanceof C08PacketPlayerBlockPlacement) {
         BlockPos pos = ((C08PacketPlayerBlockPlacement)packet).func_179724_a();
         ChestAuraModule.interacted(pos);
         FloatingChest.interacted(pos);
      }

      return send;
   }

   public static boolean lagPassesOutbound(Packet<?> packet) {
      Module m;
      if ((m = on("Lag Range")) != null && !m.onSendPacket(packet)) {
         return false;
      } else {
         return (m = on("Fake Lag")) != null && !m.onSendPacket(packet) ? false : !PacketQueue.active || PacketQueue.hold(packet);
      }
   }

   public static void onReceive(Packet packet, INetHandler handler) {
      if (packet instanceof S40PacketDisconnect) {
         VictoryPlayback.disconnected(handler);
      }

      PacketUtils.trackReceived(packet);
      if (packet instanceof S45PacketTitle || packet instanceof S02PacketChat) {
         Module victory = on("Victory Effect");
         if (victory != null) {
            victory.onReceivePacket(packet, handler);
         }
      }

      Module m;
      if ((m = any("Latency Alerts")) != null) {
         m.onPacketReceivedAlways();
      }

      if (ScriptManager.events == null || ScriptEvents.packetReceived(packet)) {
         if ((m = on("AntiCheat")) != null) {
            m.onReceivePacket(packet, handler);
         }

         if ((m = on("AntiVoid")) != null) {
            m.onReceivePacket(packet, handler);
         }

         String[] cancelling = new String[]{"Freeze", "AntiKnockback", "Backtrack"};

         for (String name : cancelling) {
            if ((m = on(name)) != null && !m.onReceivePacket(packet, handler)) {
               return;
            }
         }

         if (packet instanceof S08PacketPlayerPosLook && mc.field_71439_g != null) {
            PacketUtils.lastPosLook = System.currentTimeMillis();
         }

         if (packet instanceof S08PacketPlayerPosLook && (m = on("Flag Detector")) != null) {
            m.onReceivePacket(packet, handler);
         }

         if (packet instanceof S12PacketEntityVelocity && (m = on("Flag Detector")) != null) {
            m.onReceivePacket(packet, handler);
         }

         if (!(packet instanceof S08PacketPlayerPosLook) || (m = any("NoRotate")) == null || m.onReceivePacketAlways(packet, handler)) {
            if (packet instanceof S03PacketTimeUpdate) {
               if ((m = on("Weather")) != null && !m.onReceivePacket(packet, handler)) {
                  return;
               }
            } else if (packet instanceof S12PacketEntityVelocity) {
               S12PacketEntityVelocity p = (S12PacketEntityVelocity)packet;
               if (mc.field_71439_g != null && p.func_149412_c() == mc.field_71439_g.func_145782_y()) {
                  if ((m = any("Stasis")) != null) {
                     m.onVelocityAlways();
                  }

                  if ((m = on("Velocity2")) != null && !m.onReceivePacket(packet, handler)) {
                     return;
                  }

                  if ((m = on("AutoGapple")) != null) {
                     m.onReceivePacket(packet, handler);
                  }

                  if (cancelsKnockback()) {
                     return;
                  }

                  if ((m = on("BedAura")) != null && !m.onReceivePacket(packet, handler)) {
                     return;
                  }

                  if (blinkCancelsKnockback()) {
                     return;
                  }

                  if (PacketUtils.isKnockback(p)) {
                     long l = System.currentTimeMillis();
                     String[] order = new String[]{"AutoBlock", "Jump Reset", "Hit Select", "KillAura", "AutoClicker"};

                     for (String name : order) {
                        if ((m = on(name)) != null) {
                           m.onKnockback(p, l);
                        }
                     }

                     PacketUtils.lastVelocity = l;
                  }
               }
            } else if (packet instanceof S19PacketEntityStatus) {
               if ((m = on("Hit Select")) != null) {
                  m.onReceivePacket(packet, handler);
               }
            } else if (packet instanceof S1DPacketEntityEffect) {
               if (on("AntiDebuff") != null) {
                  S1DPacketEntityEffect p = (S1DPacketEntityEffect)packet;
                  if (mc.field_71439_g != null && p.func_149426_d() == mc.field_71439_g.func_145782_y() && AntiDebuffModule.onEffect(p)) {
                     return;
                  }
               }
            } else if (packet instanceof S23PacketBlockChange) {
               if ((m = on("Bed Wars")) != null) {
                  m.onReceivePacket(packet, handler);
               }
            } else if (packet instanceof S27PacketExplosion) {
               if ((m = on("Long Jump")) != null && !m.onReceivePacket(packet, handler)) {
                  return;
               }

               if ((m = on("BedAura")) != null && !m.onReceivePacket(packet, handler)) {
                  return;
               }

               if (cancelsKnockback()) {
                  return;
               }

               if (blinkCancelsKnockback()) {
                  return;
               }

               if ((m = on("Jump Reset")) != null) {
                  m.onReceivePacket(packet, handler);
               }
            } else if ((packet instanceof S2FPacketSetSlot || packet instanceof S30PacketWindowItems)
               && (m = on("KillAura")) != null
               && !m.onReceivePacket(packet, handler)) {
               return;
            }

            try {
               if (!LuaEvents.receive(packet, handler)) {
                  packet.func_148833_a(handler);
               }
            } catch (ThreadQuickExitException var12) {
            }
         }
      }
   }

   private static boolean cancelsKnockback() {
      Module scaffold = any("Scaffold");
      if (scaffold == null || !scaffold.isScaffolding()) {
         return false;
      }

      if (!toggled(scaffold, "Cancel knockback")) {
         return false;
      }

      Module tower = any("Tower");
      return tower != null && tower.isTowering() || PlayerUtils.isMoving();
   }

   private static boolean blinkCancelsKnockback() {
      Module blink = any("Blink");
      return blink != null && blink.isBlinking() && toggled(blink, "Cancel knockback");
   }

   public static boolean movementFixSetting() {
      return SettingsModule.movementFix != null && SettingsModule.movementFix.isToggled();
   }

   static void updateResolution() {
      RenderUtils.updateResolution();
   }
}
