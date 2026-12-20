package xyz.daikirai.module.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.client.C02PacketUseEntity.Action;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import net.minecraftforge.fml.common.gameevent.TickEvent.RenderTickEvent;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.BotCheck;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.render.DamageTagsModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.module.world.AntiBotModule;
import xyz.daikirai.util.ItemUtils;
import xyz.daikirai.util.KeyUtils;
import xyz.daikirai.util.MathUtils;
import xyz.daikirai.util.PacketQueue;
import xyz.daikirai.util.PlayerUtils;

public class AutoBlockModule extends Module {
   public static SliderSetting maxHurtTime;
   public static SliderSetting maxHoldDuration;
   public static SliderSetting randomHoldDuration;
   public static SliderSetting cooldown;
   public static SliderSetting range;
   public static SliderSetting lagChance;
   public static SliderSetting lagDuration;
   public static ButtonSetting disableBlockOutOfRange;
   public static ButtonSetting disableWhileChasing;
   public static ButtonSetting forceBlockAnimation;
   public static ButtonSetting ignoreMobs;
   public static ButtonSetting ignoreTeammates;
   public static ButtonSetting onlyWhileLeftClicking;
   public static ButtonSetting onlyWhileRightClicking;
   public static ButtonSetting onlyWhileTargeting;
   public static ButtonSetting flushOnAttack;
   public static ButtonSetting flushOnInteractItem;
   public static boolean fakeBlocking;
   private static int holdTicks;
   private static int cooldownTicks;
   private static boolean hadSword;
   private static boolean lagging;
   private static long lagUntil;
   private static boolean startLag;
   private static boolean flush;
   private static int lagAccumulator;
   private static double rangeValue;
   private static double rangeSq;

   public AutoBlockModule(int key) {
      super("AutoBlock", Category.combat, key);
   }

   private static Minecraft mc() {
      return Minecraft.func_71410_x();
   }

   @Override
   public void link() {
      maxHurtTime = (SliderSetting)ModuleManager.setting(this, "Max hurt time");
      maxHoldDuration = (SliderSetting)ModuleManager.setting(this, "Max hold duration");
      randomHoldDuration = (SliderSetting)ModuleManager.setting(this, "Random hold duration");
      cooldown = (SliderSetting)ModuleManager.setting(this, "Cooldown");
      range = (SliderSetting)ModuleManager.setting(this, "Range");
      disableBlockOutOfRange = (ButtonSetting)ModuleManager.setting(this, "Disable block out of range");
      disableWhileChasing = (ButtonSetting)ModuleManager.setting(this, "Disable while chasing");
      forceBlockAnimation = (ButtonSetting)ModuleManager.setting(this, "Force block animation");
      ignoreMobs = (ButtonSetting)ModuleManager.setting(this, "Ignore mobs");
      ignoreTeammates = (ButtonSetting)ModuleManager.setting(this, "Ignore teammates");
      onlyWhileLeftClicking = (ButtonSetting)ModuleManager.setting(this, "Only while left clicking");
      onlyWhileRightClicking = (ButtonSetting)ModuleManager.setting(this, "Only while right clicking");
      onlyWhileTargeting = (ButtonSetting)ModuleManager.setting(this, "Only while targeting");
      lagChance = (SliderSetting)ModuleManager.setting(this, "Lag chance");
      lagDuration = (SliderSetting)ModuleManager.setting(this, "Lag duration");
      flushOnAttack = (ButtonSetting)ModuleManager.setting(this, "Flush on attack");
      flushOnInteractItem = (ButtonSetting)ModuleManager.setting(this, "Flush on interact item");
   }

   @Override
   public boolean isFakeBlocking() {
      return fakeBlocking;
   }

   @Override
   public boolean onSendPacket(Packet<?> packet) {
      if (lagging) {
         if (packet instanceof C02PacketUseEntity) {
            if (flushOnAttack.isToggled() && ((C02PacketUseEntity)packet).func_149565_c() == Action.ATTACK) {
               flush = true;
            }
         } else if (packet instanceof C08PacketPlayerBlockPlacement
            && flushOnInteractItem.isToggled()
            && !ItemUtils.isSword(((C08PacketPlayerBlockPlacement)packet).func_149574_g())) {
            flush = true;
         }
      } else if (packet instanceof C08PacketPlayerBlockPlacement) {
         C08PacketPlayerBlockPlacement p = (C08PacketPlayerBlockPlacement)packet;
         if (p.func_149568_f() == 255 && ItemUtils.isSword(p.func_149574_g()) && rollLag()) {
            startLag = true;
         }
      }

      return true;
   }

   private static boolean hurtTimeOk() {
      int n = (int)Math.ceil((int)maxHurtTime.getInput() / 50.0);
      return mc().field_71439_g.field_70737_aN <= n;
   }

   @Override
   public void guiUpdate() {
      rangeValue = range.getInput();
      double d = rangeValue + 1.2;
      rangeSq = d * d;
   }

   @Override
   public void onPostMotion() {
      Minecraft mc = mc();
      if (flush) {
         flush = false;
         if (lagging) {
            stopLag();
         }
      }

      if (startLag) {
         startLag = false;
         if (!lagging) {
            lagging = true;
            PacketQueue.open();
         }

         lagUntil = System.currentTimeMillis() + (int)lagDuration.getInput();
      }

      boolean right = Mouse.isButtonDown(1);
      boolean sword = PlayerUtils.holdingSword();
      boolean manual = right && !onlyWhileRightClicking.isToggled();
      boolean keepHeld = right && (!onlyWhileRightClicking.isToggled() || !sword);
      boolean block;
      if (!forceBlockAnimation.isToggled()) {
         block = canBlock() && hurtTimeOk() && conditions();
         fakeBlocking = false;
      } else {
         fakeBlocking = canBlock() && conditions();
         block = fakeBlocking && hurtTimeOk();
      }

      if (cooldownTicks > 0) {
         cooldownTicks--;
      }

      if (holdTicks > 0) {
         holdTicks--;
         if (!block || holdTicks == 0) {
            holdTicks = 0;
            if (!keepHeld) {
               release();
            }
         }
      } else if (block && !manual && cooldownTicks == 0) {
         int n = (int)Math.ceil((int)maxHoldDuration.getInput() / 50.0);
         int n2 = 0;
         if (!randomHoldDuration.isAtMin()) {
            n2 = (int)Math.ceil((int)randomHoldDuration.getInput() / 50.0);
            n2 = Math.min(MathUtils.RANDOM.nextInt(n2 + 1), MathUtils.RANDOM.nextInt(n2 + 1));
         }

         holdTicks = n + n2;
         KeyUtils.press(mc.field_71474_y.field_74313_G);
      }

      if (onlyWhileRightClicking.isToggled() && right && !sword && hadSword) {
         KeyUtils.press(mc.field_71474_y.field_74313_G);
      }

      hadSword = sword;
   }

   @SubscribeEvent
   public void onRenderTick(RenderTickEvent e) {
      if (lagging && e.phase != Phase.START) {
         if (System.currentTimeMillis() >= lagUntil) {
            stopLag();
         }
      }
   }

   @Override
   public void onDisable() {
      hadSword = false;
      flush = false;
      startLag = false;
      fakeBlocking = false;
      if (lagging) {
         stopLag();
      }

      if (holdTicks > 0) {
         holdTicks = 0;
         KeyUtils.release(mc().field_71474_y.field_74313_G);
      }

      cooldownTicks = 0;
   }

   private static boolean conditions() {
      if (onlyWhileTargeting.isToggled() && !PlayerUtils.targetMatches(ignoreMobs.isToggled() ? 0 : 1)) {
         return false;
      } else if (onlyWhileLeftClicking.isToggled() && !PlayerUtils.isClicking()) {
         return false;
      } else {
         return onlyWhileRightClicking.isToggled() && !Mouse.isButtonDown(1) ? false : enemyInRange();
      }
   }

   @Override
   public void onKnockback(S12PacketEntityVelocity packet, long sinceLast) {
      if (holdTicks > 0) {
         holdTicks = 0;
         release();
      }
   }

   private static boolean canBlock() {
      return mc().field_71462_r == null && (KillAuraModule.target == null || !KillAuraModule.autoBlock.packet) && PlayerUtils.holdingSword();
   }

   private static boolean enemyInRange() {
      Minecraft mc = mc();
      if (range.getInput() == range.getMax()) {
         return true;
      }

      for (Entity entity : mc.field_71441_e.field_72996_f) {
         if (entity instanceof EntityLivingBase) {
            EntityLivingBase e = (EntityLivingBase)entity;
            if (e != mc.field_71439_g
               && e.field_70725_aQ == 0
               && !AntiBotModule.ignored(e)
               && !(mc.field_71439_g.func_70068_e(e) > rangeSq)
               && (
                  e instanceof EntityPlayer
                     ? !PlayerUtils.isFriend((EntityPlayer)e) && !BotCheck.isBot(e)
                     : !ignoreMobs.isToggled() && DamageTagsModule.isMob(e)
               )
               && (!disableWhileChasing.isToggled() || !PlayerUtils.awayFromPlayer(e))
               && PlayerUtils.rayHits(e, rangeValue)
               && (!ignoreTeammates.isToggled() || !Hypixel.sameTeam(e))) {
               return true;
            }
         }
      }

      return false;
   }

   @SubscribeEvent
   public void onMouse(MouseEvent e) {
      if (e.button == 1 && e.buttonstate && Chat.inWorld()) {
         if (disableBlockOutOfRange.isToggled() && canBlock() && !PlayerUtils.lookingAtInteractable() && !PlayerUtils.lookingAtBot()) {
            e.setCanceled(true);
         }
      }
   }

   private static void stopLag() {
      flush = false;
      lagging = false;
      PacketQueue.close();
   }

   private static void release() {
      KeyUtils.release(mc().field_71474_y.field_74313_G);
      if (!cooldown.isAtMin()) {
         cooldownTicks = (int)Math.ceil((int)cooldown.getInput() / 50.0);
      }
   }

   private static boolean rollLag() {
      if (!lagChance.isAtMin() && !mc().func_71356_B()) {
         if ((lagAccumulator = lagAccumulator + (int)lagChance.getInput()) >= 100) {
            lagAccumulator -= 100;
            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }
}
