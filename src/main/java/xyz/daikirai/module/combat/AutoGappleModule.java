package xyz.daikirai.module.combat;

import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemAppleGold;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.network.handshake.client.C00Handshake;
import net.minecraft.network.login.client.C00PacketLoginStart;
import net.minecraft.network.login.client.C01PacketEncryptionResponse;
import net.minecraft.network.play.client.C01PacketChatMessage;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.client.C09PacketHeldItemChange;
import net.minecraft.network.play.client.C0DPacketCloseWindow;
import net.minecraft.network.play.client.C0EPacketClickWindow;
import net.minecraft.network.play.client.C16PacketClientStatus;
import net.minecraft.network.play.client.C03PacketPlayer.C05PacketPlayerLook;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.status.client.C00PacketServerQuery;
import net.minecraft.network.status.client.C01PacketPing;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.event.MotionEvent;
import xyz.daikirai.mixin.IEntityPlayerSP;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.PlayerUtils;

public class AutoGappleModule extends Module {
   public static final int MODE_MOONLIGHT = 0;
   public static final int MODE_SILENCE = 1;
   public static final int AFTER_EAT_RESTORE = 0;
   public static final int AFTER_EAT_FIXED = 1;
   public static final int MIN_PACKETS = 3;
   public static final int MAX_PACKETS = 40;
   public static final int DEFAULT_PACKETS = 32;
   private static final int KEEPALIVE_TICKS = 5;
   private static final int SMART_WAIT_LIMIT = 10;
   private static final int EAT_COOLDOWN = 34;
   public static AutoGappleModule instance;
   private static SliderSetting mode;
   private static SliderSetting delay;
   private static SliderSetting health;
   private static SliderSetting holdPackets;
   private static SliderSetting afterEat;
   private static SliderSetting afterEatSlot;
   private static ButtonSetting smartMode;
   private static ButtonSetting stopMove;
   private static ButtonSetting alwaysAttack;
   private static ButtonSetting autoClose;
   private static ButtonSetting lagInAir;
   private static ButtonSetting invalidC03;
   private static float progress;
   private static int heldMoves;
   private static boolean eating;
   private static boolean previewing;
   private final Deque<Packet<?>> held = new ArrayDeque<>();
   private long lastUse;
   private int slot = -1;
   private int restoreSlot = -1;
   private int eatSlot = -1;
   private boolean needSkip;
   private int smartWait;
   private int eatCooldown;
   private float lastYaw;
   private float lastPitch;

   public AutoGappleModule(int key) {
      super("AutoGapple", Category.combat, key);
      instance = this;
   }

   private static Minecraft mc() {
      return Minecraft.func_71410_x();
   }

   @Override
   public void link() {
      mode = (SliderSetting)ModuleManager.setting(this, "Mode");
      delay = (SliderSetting)ModuleManager.setting(this, "Delay");
      health = (SliderSetting)ModuleManager.setting(this, "Health");
      holdPackets = (SliderSetting)ModuleManager.setting(this, "Hold packets");
      afterEat = (SliderSetting)ModuleManager.setting(this, "After eat");
      afterEatSlot = (SliderSetting)ModuleManager.setting(this, "After eat: slot");
      smartMode = (ButtonSetting)ModuleManager.setting(this, "Smart mode");
      stopMove = (ButtonSetting)ModuleManager.setting(this, "Stop move when eating");
      alwaysAttack = (ButtonSetting)ModuleManager.setting(this, "Always attack");
      autoClose = (ButtonSetting)ModuleManager.setting(this, "Close when no golden apple");
      lagInAir = (ButtonSetting)ModuleManager.setting(this, "Lag when in air");
      invalidC03 = (ButtonSetting)ModuleManager.setting(this, "Send invalid C03");
   }

   public static boolean isEating() {
      return eating;
   }

   public static float progress() {
      return progress;
   }

   public static int moving() {
      return heldMoves;
   }

   public static int mode() {
      return mode == null ? 0 : (int)Math.round(mode.getInput());
   }

   public static boolean silenceMode() {
      return mode() == 1;
   }

   public static int targetPackets() {
      if (holdPackets == null) {
         return 32;
      }

      int value = (int)Math.round(holdPackets.getInput());
      return Math.max(3, Math.min(40, value));
   }

   public static boolean keepsAttacking() {
      return instance != null && instance.isEnabled() && eating && alwaysAttack != null && alwaysAttack.isToggled();
   }

   public static void preview(float value, int moves) {
      previewing = true;
      eating = true;
      heldMoves = Math.max(0, moves);
      progress = value < 0.0F ? 0.0F : Math.min(value, 1.0F);
   }

   public static void clearPreview() {
      previewing = false;
      eating = false;
      heldMoves = 0;
      progress = 0.0F;
   }

   @Override
   public String getInfo() {
      return eating ? Math.round(progress * 100.0F) + "%" : null;
   }

   @Override
   public void onEnable() {
      this.reset();
      this.lastUse = System.currentTimeMillis();
   }

   @Override
   public void onDisable() {
      this.eatCooldown = 0;
      this.restoreSlot();
      eating = false;
      this.release();
      this.reset();
   }

   private void reset() {
      this.held.clear();
      heldMoves = 0;
      progress = 0.0F;
      eating = false;
      previewing = false;
      this.needSkip = false;
      this.smartWait = 0;
      this.eatCooldown = 0;
      this.slot = -1;
      this.restoreSlot = -1;
      this.eatSlot = -1;
      this.lastYaw = 0.0F;
      this.lastPitch = 0.0F;
   }

   @SubscribeEvent
   public void onJoinWorld(EntityJoinWorldEvent e) {
      if (e.entity == mc().field_71439_g) {
         this.eatCooldown = 0;
         this.restoreSlot();
         eating = false;
         this.release();
         this.reset();
         this.lastUse = System.currentTimeMillis();
      }
   }

   @Override
   public void onPreMotion(MotionEvent e) {
      if (!previewing) {
         Minecraft mc = mc();
         if (mc.field_71439_g != null && mc.field_71439_g.func_70089_S()) {
            if (this.eatCooldown > 0) {
               this.eatCooldown--;
               if (this.eatCooldown == 0) {
                  this.restoreSlot();
               }
            }

            boolean ready = mc.field_71442_b != null && mc.field_71442_b.func_178889_l().func_77144_e() && (silenceMode() || this.passed(this.delayMs()));
            if (!ready) {
               this.stopEating(false);
            } else {
               this.slot = this.appleSlot();
               boolean wanted = this.slot != -1 && (silenceMode() || mc.field_71439_g.func_110143_aJ() < (float)health.getInput());
               if (!wanted) {
                  this.stopEating(false);
               } else {
                  eating = true;
                  if (heldMoves >= targetPackets() && this.eatCooldown == 0) {
                     if (!this.deferForTarget()) {
                        this.eat();
                     }
                  } else if (mc.field_71439_g.field_70173_aa % 5 == 0) {
                     this.releaseNonMotion();
                  }
               }
            }
         } else {
            this.stopEating(true);
         }
      }
   }

   private void stopEating(boolean force) {
      if (this.eatCooldown > 0 && !force) {
         eating = true;
      } else {
         this.eatCooldown = 0;
         if (force) {
            this.restoreSlot();
         }

         if (eating) {
            eating = false;
            this.release();
         } else {
            this.clearProgress();
         }
      }
   }

   @Override
   public void onPostPlayerInput() {
      Minecraft mc = mc();
      if (mc.field_71439_g != null && mc.field_71442_b != null && eating) {
         boolean lock = stopMove.isToggled();
         if (!lock) {
            if (invalidC03.isToggled()) {
               lock = lagInAir.isToggled();
            } else {
               lock = lagInAir.isToggled()
                  && !this.needSkip
                  && !mc.field_71439_g.field_70122_E
                  && ((IEntityPlayerSP)mc.field_71439_g).getPositionUpdateTicks() < 19;
            }
         }

         if (silenceMode()) {
            lock = true;
         }

         this.needSkip = false;
         if (lock) {
            mc.field_71439_g.field_71158_b.field_78900_b = 0.0F;
            mc.field_71439_g.field_71158_b.field_78902_a = 0.0F;
            mc.field_71439_g.func_70031_b(false);
         }
      } else {
         this.needSkip = false;
      }
   }

   @Override
   public boolean onSendPacket(Packet<?> packet) {
      if (previewing) {
         return true;
      }

      Minecraft mc = mc();
      if (mc.field_71439_g == null || mc.func_147114_u() == null || mc.field_71442_b == null || !mc.field_71442_b.func_178889_l().func_77144_e()) {
         return true;
      }

      if (!eating) {
         return true;
      }

      if (silenceMode() && mc.func_71356_B()) {
         if (packet instanceof C03PacketPlayer) {
            heldMoves++;
            this.updateProgress();
         }

         return true;
      } else {
         if (packet instanceof C00Handshake
            || packet instanceof C00PacketLoginStart
            || packet instanceof C00PacketServerQuery
            || packet instanceof C01PacketPing
            || packet instanceof C01PacketEncryptionResponse
            || packet instanceof C01PacketChatMessage) {
            return true;
         }

         if (packet instanceof C09PacketHeldItemChange
            || packet instanceof C0EPacketClickWindow
            || packet instanceof C16PacketClientStatus
            || packet instanceof C0DPacketCloseWindow) {
            return true;
         }

         if (silenceMode() && packet instanceof C08PacketPlayerBlockPlacement) {
            return true;
         }

         if (packet instanceof C03PacketPlayer) {
            C03PacketPlayer c03 = (C03PacketPlayer)packet;
            heldMoves++;
            if (c03.func_149463_k()) {
               this.lastYaw = c03.func_149462_g();
               this.lastPitch = c03.func_149470_h();
            }
         } else if (invalidC03.isToggled()) {
            return true;
         }

         this.held.addLast(packet);
         this.updateProgress();
         return false;
      }
   }

   @Override
   public boolean onReceivePacket(Packet packet, INetHandler handler) {
      if (packet instanceof S12PacketEntityVelocity
         && mc().field_71439_g != null
         && ((S12PacketEntityVelocity)packet).func_149412_c() == mc().field_71439_g.func_145782_y()) {
         this.needSkip = true;
      }

      return true;
   }

   private void eat() {
      Minecraft mc = mc();
      if (mc.field_71439_g != null && mc.func_147114_u() != null) {
         int current = mc.field_71439_g.field_71071_by.field_70461_c;
         this.eatSlot = this.slot;
         int after = this.afterEatTarget(current);
         if (this.slot != current) {
            this.restoreSlot = after;
            PlayerUtils.setSlot(this.slot, true);
         } else if (after != current) {
            this.restoreSlot = after;
         }

         PacketUtils.sendNoEvent(new C08PacketPlayerBlockPlacement(mc.field_71439_g.field_71071_by.func_70301_a(this.slot)));
         this.release();
         this.smartWait = 0;
         this.eatCooldown = 34;
         this.lastUse = System.currentTimeMillis();
      }
   }

   private int afterEatTarget(int current) {
      if (!afterEatFixed()) {
         return current;
      }

      int chosen = afterEatSlot == null ? 1 : (int)Math.round(afterEatSlot.getInput());
      return Math.max(0, Math.min(8, chosen - 1));
   }

   private void restoreSlot() {
      int target = this.restoreSlot;
      int apple = this.eatSlot;
      this.restoreSlot = -1;
      this.eatSlot = -1;
      if (target >= 0) {
         Minecraft mc = mc();
         if (mc.field_71439_g != null && mc.field_71442_b != null) {
            if (afterEatFixed() || apple < 0 || mc.field_71439_g.field_71071_by.field_70461_c == apple) {
               PlayerUtils.setSlot(target, true);
               ItemStack heldItem = mc.field_71439_g.func_70694_bm();
               if (heldItem != null && heldItem.func_77973_b() instanceof ItemSword) {
                  PacketUtils.sendNoEvent(new C08PacketPlayerBlockPlacement(heldItem));
               }

               this.lastUse = System.currentTimeMillis();
            }
         }
      }
   }

   private static boolean afterEatFixed() {
      return afterEat != null && (int)Math.round(afterEat.getInput()) == 1;
   }

   private boolean deferForTarget() {
      if (smartMode.isToggled() && !silenceMode()) {
         EntityLivingBase target = auraTarget();
         if (target != null && target.field_70737_aN != 0) {
            return ++this.smartWait < 10;
         }

         this.smartWait = 0;
         return false;
      } else {
         this.smartWait = 0;
         return false;
      }
   }

   private int appleSlot() {
      Minecraft mc = mc();
      if (mc.field_71439_g == null) {
         return -1;
      }

      for (int i = 0; i < 9; i++) {
         ItemStack stack = mc.field_71439_g.field_71071_by.func_70301_a(i);
         if (stack != null && stack.func_77973_b() instanceof ItemAppleGold) {
            return i;
         }
      }

      if (silenceMode() || autoClose.isToggled()) {
         this.disable();
      }

      return -1;
   }

   private static EntityLivingBase auraTarget() {
      if (KillAuraModule.target == null) {
         return null;
      } else {
         return KillAuraModule.target.entity instanceof EntityLivingBase ? (EntityLivingBase)KillAuraModule.target.entity : null;
      }
   }

   private void releaseNonMotion() {
      if (!this.held.isEmpty()) {
         Deque<Packet<?>> moves = new ArrayDeque<>();

         while (!this.held.isEmpty()) {
            Packet<?> packet = this.held.pollFirst();
            if (packet instanceof C03PacketPlayer) {
               moves.addLast(packet);
            } else {
               PacketUtils.sendNoEvent(packet);
            }
         }

         this.held.addAll(moves);
      }
   }

   private void release() {
      Minecraft mc = mc();
      if (mc.func_147114_u() != null && mc.field_71439_g != null) {
         int count = 0;

         while (!this.held.isEmpty()) {
            Packet<?> packet = this.held.pollFirst();
            if (!(packet instanceof C01PacketChatMessage)
               && !(packet instanceof C07PacketPlayerDigging)
               && !(packet instanceof C0DPacketCloseWindow)
               && !(packet instanceof C0EPacketClickWindow)) {
               if (invalidC03.isToggled()) {
                  if (packet instanceof C03PacketPlayer) {
                     if (count == 0) {
                        PacketUtils.sendNoEvent(new C05PacketPlayerLook(this.lastYaw, this.lastPitch, mc.field_71439_g.field_70122_E));
                     } else {
                        PacketUtils.sendNoEvent(new C03PacketPlayer(mc.field_71439_g.field_70122_E));
                     }

                     count++;
                  }
               } else {
                  PacketUtils.sendNoEvent(packet);
               }
            }
         }

         heldMoves = 0;
         progress = 0.0F;
      } else {
         this.held.clear();
         heldMoves = 0;
         progress = 0.0F;
      }
   }

   private void clearProgress() {
      heldMoves = 0;
      progress = 0.0F;
   }

   private void updateProgress() {
      float value = (float)heldMoves / Math.max(1, targetPackets());
      progress = value < 0.0F ? 0.0F : Math.min(value, 1.0F);
   }

   private boolean passed(long ms) {
      return System.currentTimeMillis() - this.lastUse >= ms;
   }

   private long delayMs() {
      return delay == null ? 50L : (long)delay.getInput();
   }
}
