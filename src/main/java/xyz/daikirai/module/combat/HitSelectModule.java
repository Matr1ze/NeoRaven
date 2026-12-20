package xyz.daikirai.module.combat;

import java.util.HashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C09PacketHeldItemChange;
import net.minecraft.network.play.client.C02PacketUseEntity.Action;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S19PacketEntityStatus;
import net.minecraft.potion.Potion;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import xyz.daikirai.client.Chat;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.PlayerUtils;

public class HitSelectModule extends Module {
   public static HitSelectModule instance;
   public static SliderSetting pause;
   public static SliderSetting onlyInCombo;
   public static ButtonSetting disableOnLowHealth;
   public static ButtonSetting fakeSwing;
   public static ButtonSetting forceFirstHit;
   public static ButtonSetting onlyCriticalHits;
   public static ButtonSetting onlyWhileJumping;
   public static ButtonSetting resetComboOnSwap;
   public static ButtonSetting resetOnDamage;
   public static ButtonSetting manual;
   public static ButtonSetting autoClicker;
   public static ButtonSetting killAura;
   private static int combo;
   private static int lastTarget;
   private static int hurtLimit;
   private static long lastAttack;
   private static long damagedAt;
   private static final HashMap<Integer, Long> firstHits = new HashMap<>();

   public HitSelectModule(int key) {
      super("Hit Select", Category.combat, key);
      instance = this;
   }

   @Override
   public void link() {
      pause = (SliderSetting)ModuleManager.setting(this, "Pause");
      onlyInCombo = (SliderSetting)ModuleManager.setting(this, "Only in combo");
      disableOnLowHealth = (ButtonSetting)ModuleManager.setting(this, "Disable on low health");
      fakeSwing = (ButtonSetting)ModuleManager.setting(this, "Fake swing");
      forceFirstHit = (ButtonSetting)ModuleManager.setting(this, "Force first hit");
      onlyCriticalHits = (ButtonSetting)ModuleManager.setting(this, "Only critical hits");
      onlyWhileJumping = (ButtonSetting)ModuleManager.setting(this, "Only while jumping");
      resetComboOnSwap = (ButtonSetting)ModuleManager.setting(this, "Reset combo on swap");
      resetOnDamage = (ButtonSetting)ModuleManager.setting(this, "Reset on damage");
      manual = (ButtonSetting)ModuleManager.setting(this, "Manual");
      autoClicker = (ButtonSetting)ModuleManager.setting(this, "AutoClicker");
      killAura = (ButtonSetting)ModuleManager.setting(this, "KillAura");
   }

   public static boolean on() {
      return instance != null && instance.isEnabled();
   }

   @Override
   public boolean onSendPacket(Packet<?> packet) {
      if (packet instanceof C09PacketHeldItemChange) {
         onHeldItemChange();
      } else if (packet instanceof C02PacketUseEntity) {
         onUseEntity((C02PacketUseEntity)packet);
      }

      return true;
   }

   public static void onUseEntity(C02PacketUseEntity p) {
      Entity e;
      if (!onlyInCombo.isAtMin() && p.func_149565_c() == Action.ATTACK && (e = p.func_149564_a(Minecraft.func_71410_x().field_71441_e)) != null) {
         lastTarget = e.func_145782_y();
         lastAttack = System.currentTimeMillis();
      }
   }

   @SubscribeEvent
   public void onMouse(MouseEvent e) {
      Minecraft mc = Minecraft.func_71410_x();
      if (e.button == 0 && e.buttonstate) {
         if (autoClicker.enabled || !AutoClickerModule.clicking()) {
            if (manual.enabled) {
               if (Chat.inWorld() && mc.field_71476_x != null && mc.field_71476_x.field_72313_a == MovingObjectType.ENTITY) {
                  if (hold(mc.field_71476_x.field_72308_g)) {
                     e.setCanceled(true);
                  }
               }
            }
         }
      }
   }

   public static boolean holdForKillAura(Entity e) {
      return killAura.enabled && hold(e);
   }

   @Override
   public boolean onReceivePacket(Packet packet, INetHandler handler) {
      if (!(packet instanceof S19PacketEntityStatus)) {
         return true;
      }

      S19PacketEntityStatus p = (S19PacketEntityStatus)packet;
      Entity e;
      if (!onlyInCombo.isAtMin()
         && p.func_149160_c() == 2
         && Math.abs(System.currentTimeMillis() - lastAttack) < 750L
         && (e = p.func_149161_a(Minecraft.func_71410_x().field_71441_e)) != null
         && e.func_145782_y() == lastTarget) {
         combo++;
      }

      return true;
   }

   public static boolean hold(Entity entity) {
      Minecraft mc = Minecraft.func_71410_x();
      if (on() && entity instanceof EntityLivingBase) {
         if (disableOnLowHealth.enabled && !mc.field_71439_g.field_71075_bZ.field_75098_d && mc.field_71439_g.func_110143_aJ() <= 4.0F) {
            return false;
         }

         if (!onlyInCombo.isAtMin() && combo < (int)onlyInCombo.getInput()) {
            return false;
         }

         if (onlyWhileJumping.enabled && !GameSettings.func_100015_a(mc.field_71474_y.field_74314_A)) {
            return false;
         }

         if (damagedAt != 0L && Math.abs(System.currentTimeMillis() - damagedAt) < 170L) {
            return false;
         }

         boolean hold = shouldHold((EntityLivingBase)entity);
         if (hold && forceFirstHit.enabled) {
            long now = System.currentTimeMillis();
            Long t = firstHits.get(entity.func_145782_y());
            if (t == null || now - t > 10000L) {
               hold = false;
            }

            firstHits.put(entity.func_145782_y(), now);
         }

         if (hold && fakeSwing.enabled) {
            PlayerUtils.restartSwing();
         }

         return hold;
      } else {
         return false;
      }
   }

   @SubscribeEvent
   public void onJoin(EntityJoinWorldEvent e) {
      if (e.entity == Minecraft.func_71410_x().field_71439_g) {
         combo = 0;
         firstHits.clear();
      }
   }

   @Override
   public void onUpdate() {
      if (combo > 0 && Math.abs(System.currentTimeMillis() - lastAttack) > 1250L) {
         combo = 0;
      }
   }

   private static void onHeldItemChange() {
      if (resetComboOnSwap.enabled) {
         combo = 0;
      }
   }

   private static boolean shouldHold(EntityLivingBase e) {
      Minecraft mc = Minecraft.func_71410_x();
      return !pause.isAtMin() && e.field_70737_aN > hurtLimit
         ? true
         : onlyCriticalHits.enabled
            && !mc.field_71439_g.field_70122_E
            && mc.field_71439_g.field_70143_R == 0.0F
            && !mc.field_71439_g.func_70090_H()
            && mc.field_71439_g.field_70154_o == null
            && !mc.field_71439_g.func_70644_a(Potion.field_76440_q)
            && !mc.field_71439_g.func_70617_f_();
   }

   @Override
   public void onDisable() {
      combo = 0;
      damagedAt = 0L;
      firstHits.clear();
   }

   @Override
   public void onKnockback(S12PacketEntityVelocity packet, long now) {
      combo = 0;
      if (resetOnDamage.enabled) {
         if (KillAuraModule.target != null) {
            KillAuraModule.forceAttacks(2);
         } else {
            damagedAt = now;
         }
      }
   }

   @Override
   public void guiUpdate() {
      hurtLimit = 10 - (int)pause.getInput() / 50;
   }
}
