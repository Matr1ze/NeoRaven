package xyz.daikirai.module.network;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.init.Blocks;
import net.minecraft.network.INetHandler;
import net.minecraft.network.Packet;
import net.minecraft.network.play.INetHandlerPlayClient;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C07PacketPlayerDigging.Action;
import net.minecraft.network.play.server.S02PacketChat;
import net.minecraft.network.play.server.S06PacketUpdateHealth;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S14PacketEntity;
import net.minecraft.network.play.server.S1DPacketEntityEffect;
import net.minecraft.network.play.server.S22PacketMultiBlockChange;
import net.minecraft.network.play.server.S23PacketBlockChange;
import net.minecraft.network.play.server.S29PacketSoundEffect;
import net.minecraft.network.play.server.S3BPacketScoreboardObjective;
import net.minecraft.network.play.server.S3CPacketUpdateScore;
import net.minecraft.network.play.server.S3DPacketDisplayScoreboard;
import net.minecraft.network.play.server.S3EPacketTeams;
import net.minecraft.network.play.server.S40PacketDisconnect;
import net.minecraft.potion.Potion;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.client.Chat;
import xyz.daikirai.client.Hypixel;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.hook.Hooks;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.combat.AntiKnockbackModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.BlockUtils;
import xyz.daikirai.util.MathUtils;
import xyz.daikirai.util.PacketUtils;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.RenderUtils;
import xyz.daikirai.util.Theme;

public class FreezeModule extends Module {
   public static FreezeModule instance;
   public static SliderSetting autoDisable;
   public static ButtonSetting activateOnHit;
   public static ButtonSetting disableOnBedBreak;
   public static ButtonSetting disableOnInteract;
   public static ButtonSetting showFreezeTicks;
   public static ButtonSetting showKnockbackDirection;
   public static ButtonSetting updateChatMessages;
   public static ButtonSetting updateBlockChanges;
   public static ButtonSetting updatePlayerHealth;
   public static ButtonSetting updatePlayerPositions;
   public static ButtonSetting updateScoreboard;
   public static ButtonSetting updateSoundEffects;
   private static final List<Packet<?>> held = new ArrayList<>();
   private static final Object LOCK = new Object();
   public static volatile boolean frozen;
   private static volatile boolean shown;
   private static long shownAt;
   private static long hiddenAt;
   private static volatile boolean disableNext;
   private static volatile Packet<?> processing;
   private static int ticks;
   private static String text;
   private static float halfWidth;
   private static boolean knockback;
   private static double knockbackX;
   private static double knockbackZ;
   private static final HudTransition COUNT_TRANSITION = new HudTransition();

   public FreezeModule(int key) {
      super("Freeze", Category.network, key);
      instance = this;
   }

   private static Minecraft mc() {
      return Minecraft.func_71410_x();
   }

   @Override
   public void link() {
      autoDisable = (SliderSetting)ModuleManager.setting(this, "Auto-disable");
      activateOnHit = (ButtonSetting)ModuleManager.setting(this, "Activate on hit");
      disableOnBedBreak = (ButtonSetting)ModuleManager.setting(this, "Disable on bed break");
      disableOnInteract = (ButtonSetting)ModuleManager.setting(this, "Disable on interact");
      showFreezeTicks = (ButtonSetting)ModuleManager.setting(this, "Show freeze ticks");
      showKnockbackDirection = (ButtonSetting)ModuleManager.setting(this, "Show knockback direction");
      updateChatMessages = (ButtonSetting)ModuleManager.setting(this, "Update chat messages");
      updateBlockChanges = (ButtonSetting)ModuleManager.setting(this, "Update block changes");
      updatePlayerHealth = (ButtonSetting)ModuleManager.setting(this, "Update player health");
      updatePlayerPositions = (ButtonSetting)ModuleManager.setting(this, "Update player positions");
      updateScoreboard = (ButtonSetting)ModuleManager.setting(this, "Update scoreboard");
      updateSoundEffects = (ButtonSetting)ModuleManager.setting(this, "Update sound effects");
   }

   private static void clearKnockback() {
      knockback = false;
      knockbackZ = 0.0;
      knockbackX = 0.0;
   }

   @Override
   public boolean onSendPacket(Packet<?> packet) {
      if (packet instanceof C02PacketUseEntity) {
         if (frozen && disableOnInteract.isToggled()) {
            disableNext = true;
         }
      } else if (packet instanceof C07PacketPlayerDigging) {
         C07PacketPlayerDigging p = (C07PacketPlayerDigging)packet;
         if (disableOnBedBreak.isToggled() && p.func_180762_c() == Action.STOP_DESTROY_BLOCK && BlockUtils.is(p.func_179715_a(), Blocks.field_150324_C)) {
            disableNext = true;
         }
      }

      return true;
   }

   @Override
   public void onUpdate() {
      if (frozen) {
         if (disableNext) {
            disableNext = false;
            this.disable();
            return;
         }

         if (autoDisable.isNotDefault() && ticks >= autoDisable.getInput() * 20.0) {
            this.disable();
            return;
         }

         ticks++;
         text = String.valueOf(autoDisable.isNotDefault() ? (int)(autoDisable.getInput() * 20.0) - ticks + 1 : ticks);
      } else {
         text = "idle";
      }

      halfWidth = mc().field_71466_p.func_78256_a(text) / 2.0F - 0.5F;
   }

   public static void render() {
      if (instance != null) {
         if (showKnockbackDirection.isToggled() && knockback) {
            renderArrow();
         }

         boolean enabled = instance.isEnabled() && showFreezeTicks.isToggled();
         boolean show = enabled && text != null && BlinkModule.text == null;
         COUNT_TRANSITION.render(show, () -> drawCount(enabled));
         if (!enabled && COUNT_TRANSITION.reveal() <= 0.0F) {
            text = null;
         }
      }
   }

   private static void drawCount(boolean enabled) {
      if (text != null) {
         Minecraft mc = mc();
         long now = System.currentTimeMillis();
         int a;
         if (!enabled) {
            a = 240;
         } else if (shown) {
            long age = now - shownAt;
            if (age < 125L) {
               a = (int)((float)age / 125.0F * 240.0F);
            } else {
               a = 240;
            }
         } else {
            long age = now - hiddenAt;
            if (age < 125L) {
               a = (int)(240.0F - (float)age / 125.0F * 240.0F);
            } else {
               a = 0;
               text = null;
            }
         }

         if (a > 0) {
            float x = RenderUtils.scaledWidth / 2.0F - halfWidth;
            float y = RenderUtils.scaledHeight / 2.0F + 9.0F;
            UI.drawHudLabelBackdrop(mc.field_71466_p, text, x, y, RenderUtils.clampAlpha(a));
            GlStateManager.func_179147_l();
            GlStateManager.func_179120_a(770, 771, 1, 0);
            mc.field_71466_p.func_175065_a(text, x, y, RenderUtils.withAlpha(Theme.defaultTheme.getRGB(0.0), RenderUtils.clampAlpha(a)), true);
            GlStateManager.func_179084_k();
         }
      }
   }

   @Override
   public boolean onReceivePacket(Packet packet, INetHandler handler) {
      Minecraft mc = mc();
      if (packet == processing || packet == PacketUtils.reprocessing) {
         return true;
      }

      if (handler instanceof INetHandlerPlayClient && Chat.inWorld() && !mc.func_71356_B() && !(packet instanceof S40PacketDisconnect)) {
         if (!frozen) {
            boolean hit = false;
            if (activateOnHit.isToggled()) {
               if (packet instanceof S12PacketEntityVelocity) {
                  S12PacketEntityVelocity p = (S12PacketEntityVelocity)packet;
                  if (p.func_149412_c() == mc.field_71439_g.func_145782_y() && p.func_149410_e() != -627) {
                     hit = true;
                  }
               } else if (packet instanceof S1DPacketEntityEffect) {
                  S1DPacketEntityEffect p = (S1DPacketEntityEffect)packet;
                  if (p.func_149426_d() == mc.field_71439_g.func_145782_y()
                     && p.func_149427_e() == Potion.field_76421_d.field_76415_H
                     && p.func_180755_e() == 20
                     && Hypixel.bedwars(2)) {
                     hit = true;
                  }
               }

               if (hit) {
                  setFrozen(true);
               }
            }

            if (!hit) {
               return true;
            }
         }

         S12PacketEntityVelocity v;
         if (packet instanceof S12PacketEntityVelocity && (v = (S12PacketEntityVelocity)packet).func_149412_c() == mc.field_71439_g.func_145782_y()) {
            if (Math.abs(v.func_149411_d()) < 400 && Math.abs(v.func_149409_f()) < 400) {
               clearKnockback();
            } else {
               knockbackX = v.func_149411_d() / 8000.0;
               knockbackZ = v.func_149409_f() / 8000.0;
               knockback = true;
            }
         }

         if (updateChatMessages.isToggled() && packet instanceof S02PacketChat) {
            return true;
         }

         if (!updateBlockChanges.isToggled() || !(packet instanceof S22PacketMultiBlockChange) && !(packet instanceof S23PacketBlockChange)) {
            if (updatePlayerHealth.isToggled() && packet instanceof S06PacketUpdateHealth) {
               return true;
            }

            if (updatePlayerPositions.isToggled() && packet instanceof S14PacketEntity) {
               return true;
            }

            if (!updateScoreboard.isToggled()
               || !(packet instanceof S3BPacketScoreboardObjective)
                  && !(packet instanceof S3CPacketUpdateScore)
                  && !(packet instanceof S3DPacketDisplayScoreboard)
                  && !(packet instanceof S3EPacketTeams)) {
               if (updateSoundEffects.isToggled() && packet instanceof S29PacketSoundEffect) {
                  return true;
               }

               synchronized (LOCK) {
                  if (!frozen) {
                     return true;
                  }

                  held.add(packet);
                  return false;
               }
            } else {
               return true;
            }
         } else {
            return true;
         }
      } else {
         synchronized (LOCK) {
            held.clear();
            frozen = false;
         }

         instance.disable();
         return true;
      }
   }

   private static void release() {
      ArrayList<Packet<?>> list = null;
      synchronized (LOCK) {
         if (!held.isEmpty()) {
            list = new ArrayList<>(held);
            held.clear();
         }
      }

      if (list != null) {
         for (Packet<?> packet : list) {
            try {
               processing = packet;
               PacketUtils.reprocessing = packet;
               Hooks.onReceive(packet, mc().func_147114_u().func_147298_b().func_150729_e());
            } catch (Throwable throwable) {
               Chat.print(MathUtils.timeDigits() + " &cfreeze e1 " + packet.getClass().getSimpleName() + " " + throwable.getClass().getSimpleName());
            } finally {
               processing = null;
               PacketUtils.reprocessing = null;
            }
         }
      }
   }

   private static void renderArrow() {
      Minecraft mc = mc();
      double d = Math.atan2(knockbackZ, knockbackX) - Math.toRadians(mc.field_71439_g.field_70177_z + 90.0F);
      float sin = (float)Math.sin(d);
      float cos = (float)(-Math.cos(d));
      float cx = RenderUtils.scaledWidth / 2.0F;
      float cy = RenderUtils.scaledHeight / 2.0F - 14.0F;
      float len = 7.0F;
      float head = 3.0F;
      float x1 = cx - sin * 2.5F;
      float y1 = cy - cos * 2.5F;
      float x2 = cx + sin * len;
      float y2 = cy + cos * len;
      float x3 = x2 - sin * head - cos * (head * 0.65F);
      float y3 = y2 - cos * head + sin * (head * 0.65F);
      float x4 = x2 - sin * head + cos * (head * 0.65F);
      float y4 = y2 - cos * head - sin * (head * 0.65F);
      GlStateManager.func_179094_E();
      GlStateManager.func_179147_l();
      GlStateManager.func_179120_a(770, 771, 1, 0);
      GlStateManager.func_179090_x();
      GlStateManager.func_179118_c();
      GL11.glEnable(2848);
      GL11.glLineWidth(3.5F);
      Render3D.color(-1342177280);
      GL11.glBegin(1);
      GL11.glVertex2f(x1, y1);
      GL11.glVertex2f(x2, y2);
      GL11.glVertex2f(x2, y2);
      GL11.glVertex2f(x3, y3);
      GL11.glVertex2f(x2, y2);
      GL11.glVertex2f(x4, y4);
      GL11.glEnd();
      GL11.glLineWidth(1.75F);
      Render3D.color(Theme.defaultTheme.getRGB(0.0));
      GL11.glBegin(1);
      GL11.glVertex2f(x1, y1);
      GL11.glVertex2f(x2, y2);
      GL11.glVertex2f(x2, y2);
      GL11.glVertex2f(x3, y3);
      GL11.glVertex2f(x2, y2);
      GL11.glVertex2f(x4, y4);
      GL11.glEnd();
      float s = 1.75F;
      GL11.glBegin(7);
      GL11.glVertex2f(cx - s, cy - s);
      GL11.glVertex2f(cx + s, cy - s);
      GL11.glVertex2f(cx + s, cy + s);
      GL11.glVertex2f(cx - s, cy + s);
      GL11.glEnd();
      GL11.glDisable(2848);
      GlStateManager.func_179141_d();
      GlStateManager.func_179098_w();
      GlStateManager.func_179084_k();
      GlStateManager.func_179121_F();
   }

   @Override
   public boolean canBeEnabled() {
      if (frozen) {
         return false;
      } else if (mc().func_71356_B()) {
         Chat.moduleMessage(this, "&cCan't enable in singleplayer.");
         return false;
      } else {
         return true;
      }
   }

   @Override
   public void onDisable() {
      release();
      clearKnockback();
      setShown(false);
   }

   private static void setShown(boolean b) {
      if (b) {
         if (!shown) {
            shown = true;
            shownAt = System.currentTimeMillis();
            if (!activateOnHit.isToggled()) {
               setFrozen(true);
            }
         }
      } else if (shown) {
         shown = false;
         hiddenAt = System.currentTimeMillis();
         setFrozen(false);
      }
   }

   private static void setFrozen(boolean b) {
      if (b) {
         if (!frozen) {
            if (AntiKnockbackModule.delayUntil.get() != 0L) {
               AntiKnockbackModule.reset();
            }

            if (BacktrackModule.holding) {
               BacktrackModule.flush();
            }

            synchronized (LOCK) {
               frozen = true;
               ticks = 0;
            }
         }
      } else if (frozen) {
         synchronized (LOCK) {
            frozen = false;
         }
      }
   }

   @Override
   public String getInfo() {
      return ticks > 0 ? String.valueOf(ticks) : "Idle";
   }

   @Override
   public void onEnable() {
      ticks = 0;
      setShown(true);
   }
}
