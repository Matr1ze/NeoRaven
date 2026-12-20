package xyz.daikirai.module.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C0BPacketEntityAction;
import net.minecraft.network.play.client.C0BPacketEntityAction.Action;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.client.Chat;
import xyz.daikirai.event.MotionEvent;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.SettingsModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PlayerUtils;

public class WTapModule extends Module {
   public static WTapModule instance;
   public static SliderSetting chance;
   public static SliderSetting delayBetweenReset;
   public static SliderSetting delayUntilReset;
   public static ButtonSetting disableWhileChasing;
   public static ButtonSetting playersOnly;
   public static ButtonSetting silent;
   private static boolean pending;
   public static boolean reset;
   private static long hitTime;
   private static long lastReset;

   public WTapModule(int key) {
      super("WTap", Category.combat, key);
      instance = this;
   }

   @Override
   public void link() {
      chance = (SliderSetting)ModuleManager.setting(this, "Chance");
      delayBetweenReset = (SliderSetting)ModuleManager.setting(this, "Delay between reset");
      delayUntilReset = (SliderSetting)ModuleManager.setting(this, "Delay until reset");
      disableWhileChasing = (ButtonSetting)ModuleManager.setting(this, "Disable while chasing");
      playersOnly = (ButtonSetting)ModuleManager.setting(this, "Players only");
      silent = (ButtonSetting)ModuleManager.setting(this, "Silent");
   }

   @Override
   public void onPreUpdate() {
      if (pending) {
         long now = System.currentTimeMillis();
         if (now - hitTime < delayUntilReset.getInput() - 20.0) {
            return;
         }

         pending = false;
         lastReset = now;
         reset = true;
      }
   }

   @SubscribeEvent
   public void onAttack(AttackEntityEvent e) {
      Minecraft mc = Minecraft.func_71410_x();
      if (!pending) {
         if (!JumpResetModule.pending) {
            if (Chat.inWorld() && e.entityPlayer == mc.field_71439_g && mc.field_71439_g.func_70051_ag()) {
               if (playersOnly.enabled) {
                  if (!(e.target instanceof EntityPlayer)) {
                     return;
                  }

                  if (((EntityPlayer)e.target).field_70737_aN > SettingsModule.hittableHurtTime.getInput()) {
                     return;
                  }
               } else if (!(e.target instanceof EntityLivingBase)) {
                  return;
               }

               EntityLivingBase target = (EntityLivingBase)e.target;
               if (target.field_70725_aQ == 0) {
                  if (!disableWhileChasing.enabled || !PlayerUtils.awayFromPlayer(target)) {
                     if (chance.getInput() == 100.0 || Math.random() < chance.getInput() / 100.0) {
                        long now = System.currentTimeMillis();
                        if (!(now - lastReset < delayBetweenReset.getInput() - 20.0)) {
                           hitTime = now;
                           pending = true;
                        }
                     }
                  }
               }
            }
         }
      }
   }

   @Override
   public void onDisable() {
      pending = false;
      reset = false;
   }

   @Override
   public void onPreMotion(MotionEvent e) {
      if (silent.enabled && reset) {
         reset = false;
         e.sprinting = false;
      }
   }

   @Override
   public boolean onSendPacket(Packet<?> packet) {
      if (packet instanceof C0BPacketEntityAction && ((C0BPacketEntityAction)packet).func_180764_b() == Action.START_SPRINTING) {
         lastReset = System.currentTimeMillis() - 50L;
      }

      return true;
   }
}
