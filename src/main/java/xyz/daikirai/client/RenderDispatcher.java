package xyz.daikirai.client;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.client.event.RenderLivingEvent.Specials.Pre;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import net.minecraftforge.fml.common.gameevent.TickEvent.RenderTickEvent;
import xyz.daikirai.gui.Console;
import xyz.daikirai.gui.onyx.hud.HudViewMotion;
import xyz.daikirai.module.HudModule;
import xyz.daikirai.module.combat.KillAuraModule;
import xyz.daikirai.module.minigames.BridgeInfoModule;
import xyz.daikirai.module.minigames.MurderMysteryModule;
import xyz.daikirai.module.minigames.SkyWarsModule;
import xyz.daikirai.module.minigames.SpeedBuildersModule;
import xyz.daikirai.module.movement.FlyModule;
import xyz.daikirai.module.network.BlinkModule;
import xyz.daikirai.module.network.FreezeModule;
import xyz.daikirai.module.player.AutoPlaceModule;
import xyz.daikirai.module.player.FastPlaceModule;
import xyz.daikirai.module.player.Scaffold2Module;
import xyz.daikirai.module.player.ScaffoldModule;
import xyz.daikirai.module.render.BedESPModule;
import xyz.daikirai.module.render.BlockRateModule;
import xyz.daikirai.module.render.ClockModule;
import xyz.daikirai.module.render.FallViewModule;
import xyz.daikirai.module.render.IndicatorsModule;
import xyz.daikirai.module.render.NametagsModule;
import xyz.daikirai.module.render.PlayerESPModule;
import xyz.daikirai.module.render.RadarModule;
import xyz.daikirai.module.render.StrengthTimerModule;
import xyz.daikirai.music.WorldLyrics;
import xyz.daikirai.util.Render3D;
import xyz.daikirai.util.Strings;
import xyz.daikirai.util.Theme;

public final class RenderDispatcher {
   private static final Minecraft mc = Minecraft.func_71410_x();

   public static boolean playerEsp() {
      return PlayerESPModule.instance != null
         && PlayerESPModule.instance.isEnabled()
         && (!PlayerESPModule.disableInLobby.isToggled() || Hypixel.state != Hypixel.State.LOBBY);
   }

   public static boolean nametags() {
      return NametagsModule.instance != null
         && NametagsModule.instance.isEnabled()
         && (!NametagsModule.instance.disableInLobby() || Hypixel.state != Hypixel.State.LOBBY);
   }

   public static boolean visible(EntityLivingBase e, boolean showInvis) {
      return !showInvis && e.func_82150_aj() ? false : !BotCheck.aboveSpawn(e) && Render3D.isVisible(e) && !BotCheck.isBot(e);
   }

   @SubscribeEvent
   public void onRenderWorld(RenderWorldLastEvent e) {
      if (Chat.inWorld()) {
         float pt = e.partialTicks;
         boolean esp = playerEsp();
         boolean tags = nametags();
         boolean murder = MurderMysteryModule.inGame;
         boolean track = ChatCommands.tracking != null;
         boolean beds = BedESPModule.active;
         if (tags || beds) {
            Render3D.updateCameraPos();
         }

         if (beds) {
            BedESPModule.render(pt);
         }

         if (esp && PlayerESPModule.isShader()) {
            PlayerESPModule.renderShader(pt);
         }

         if (esp || tags || murder || track) {
            EntityPlayer self = null;

            for (EntityPlayer p : mc.field_71441_e.field_73010_i) {
               if (p == mc.field_71439_g) {
                  self = p;
               } else if (p.field_70725_aQ == 0) {
                  if (esp && visible(p, PlayerESPModule.showInvis.isToggled())) {
                     PlayerESPModule.render(p, pt);
                  }

                  if (murder) {
                     MurderMysteryModule.render(p, pt);
                  }

                  if (track && p.func_70005_c_().equals(ChatCommands.tracking)) {
                     Render3D.entityBox(p, 2, Theme.defaultTheme.getRGB(0.0), pt);
                     if (!esp && !murder) {
                        break;
                     }
                  }
               }
            }

            if (self != null && mc.field_71474_y.field_74320_O != 0 && !self.func_70608_bn() && esp && PlayerESPModule.renderSelf.isToggled()) {
               PlayerESPModule.render(self, pt);
            }
         }

         BotCheck.renderWatchdog(pt);
         ScaffoldModule.renderPlaced();
      }
   }

   @SubscribeEvent(priority = EventPriority.LOWEST)
   public void onRenderWorldLast(RenderWorldLastEvent e) {
      if (Chat.inWorld()) {
         WorldLyrics.render(e.partialTicks);
      }
   }

   @SubscribeEvent
   public void onSpecials(Pre<?> e) {
      if (!PlayerESPModule.shaderPass && (e.x != 0.0 || e.y != 0.0 || e.z != 0.0)) {
         if (nametags() && Chat.inWorld() && visible(e.entity, NametagsModule.instance != null && NametagsModule.instance.showInvis())) {
            e.setCanceled(true);
         }
      } else {
         e.setCanceled(true);
      }
   }

   @SubscribeEvent
   public void onRenderTick(RenderTickEvent e) {
      if (e.phase == Phase.START) {
         Irc.countFrame();
         Render3D.updateFrustum(e.renderTickTime);
      } else if (Chat.inWorld()) {
         KillAuraModule.onRenderTick();
         SpeedBuildersModule.render();
         boolean visible = Overlay.canRender();
         HudViewMotion.render(() -> {
            IndicatorsModule.renderHud(e.renderTickTime);
            if (visible) {
               HudModule.renderHud();
               ClockModule.renderHud();
               BlockRateModule.renderHud();
               StrengthTimerModule.renderHud(e.renderTickTime);
               RadarModule.renderHud();
               FlyModule.renderHud();
               BridgeInfoModule.renderHud();
               SkyWarsModule.renderTimer();
               ScaffoldModule.renderCount();
               Scaffold2Module.renderCount();
               FastPlaceModule.renderCount();
               AutoPlaceModule.renderCount();
               BlinkModule.updateDisplayState();
               FreezeModule.render();
               FallViewModule.render();
               if (Console.bps) {
                  mc.field_71466_p.func_175065_a(bps(mc.field_71439_g, 2) + "bps", 20.0F, 20.0F, -1, true);
               }
            }

            InfoHud.render(visible);
         });
      }
   }

   public static double bps(Entity e, int places) {
      double dx = e.field_70165_t - e.field_70169_q;
      double dz = e.field_70161_v - e.field_70166_s;
      double d = Math.sqrt(dx * dx + dz * dz) * 20.0;
      return Strings.round(d, places);
   }
}
