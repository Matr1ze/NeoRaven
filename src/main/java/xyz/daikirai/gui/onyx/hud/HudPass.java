package xyz.daikirai.gui.onyx.hud;

import net.minecraft.client.Minecraft;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.HudModule;
import xyz.daikirai.module.player.AutoPlaceModule;
import xyz.daikirai.module.player.FastPlaceModule;
import xyz.daikirai.module.player.Scaffold2Module;
import xyz.daikirai.module.player.ScaffoldModule;
import xyz.daikirai.module.render.ArrayListModule;
import xyz.daikirai.module.render.BlockRateModule;
import xyz.daikirai.module.render.ClockModule;
import xyz.daikirai.module.render.CustomGuiModule;
import xyz.daikirai.module.render.HealthHeartsModule;
import xyz.daikirai.module.render.KeybindsModule;
import xyz.daikirai.module.render.LyricCardModule;
import xyz.daikirai.module.render.MusicLyricsModule;
import xyz.daikirai.module.render.NotificationsModule;
import xyz.daikirai.module.render.PotionHudModule;
import xyz.daikirai.module.render.RadarModule;
import xyz.daikirai.module.render.StrengthTimerModule;
import xyz.daikirai.module.render.TargetHudModule;
import xyz.daikirai.module.render.WatermarkModule;

public final class HudPass {
   private HudPass() {
   }

   public static void renderNotificationReturn(float partialTicks) {
      render(partialTicks);
      HudViewMotion.render(() -> WatermarkModule.renderHud(true, false));
   }

   public static void render(float partialTicks) {
      if (Minecraft.func_71410_x().field_71441_e != null) {
         ClickGuiModule.sync();
         HudViewMotion.render(() -> {
            ArrayListModule.renderHud();
            ClockModule.renderHud();
            BlockRateModule.renderHud();
            StrengthTimerModule.renderHud(partialTicks);
            RadarModule.renderHud();
            HudModule.renderHud();
            ScaffoldModule.renderCount();
            Scaffold2Module.renderCount();
            FastPlaceModule.renderCount();
            AutoPlaceModule.renderCount();
            CustomGuiModule.renderScoreboard();
            KeybindsModule.renderHud();
            PotionHudModule.renderHud();
            MusicLyricsModule.renderHud();
            LyricCardModule.renderHud();
            HealthHeartsModule.renderHud();
            NotificationsModule.renderHud();
            WatermarkModule.renderHud(false, true);
         });
         CustomGuiModule.renderHotbar();
         TargetHudModule.renderHud(partialTicks);
      }
   }
}
