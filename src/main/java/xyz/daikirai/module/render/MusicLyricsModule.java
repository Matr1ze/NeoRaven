package xyz.daikirai.module.render;

import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import net.minecraftforge.fml.common.gameevent.TickEvent.RenderTickEvent;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.gui.onyx.hud.HudViewMotion;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.music.LyricHud;

public final class MusicLyricsModule extends VisualModule {
   public static final String NAME = "Music Lyrics";
   public static MusicLyricsModule instance;
   public final SliderSetting effect = this.mode("Lyric effect", 0, "Scroll", "Fade in", "Slide in", "Aurora");
   public final SliderSetting alignment = this.mode("Lyric alignment", 1, "Left", "Center", "Right", "Karaoke");
   public final SliderSetting width = this.slider("Width", 320.0, 120.0, 600.0, 5.0, "");
   public final SliderSetting height = this.slider("Height", 104.0, 50.0, 250.0, 1.0, "");
   public final SliderSetting positionX = this.slider("Position X", 50.0, 0.0, 100.0, 1.0, "%");
   public final SliderSetting positionY = this.slider("Position Y", 85.0, 0.0, 100.0, 1.0, "%");
   public final ButtonSetting singleLine = this.toggle("Single line", false);
   public final ButtonSetting translation = this.toggle("Show translation", true);
   public final ButtonSetting romanisation = this.toggle("Prefer romanization", false);
   public final ColorSetting glow = this.color("Lyric glow color", -7546881);
   public final ButtonSetting audioReactive = this.toggle("Audio reactive", true);
   private final LyricHud hud = new LyricHud();

   public MusicLyricsModule(int key) {
      super("Music Lyrics", key);
      instance = this;
   }

   @Override
   public void onDisable() {
      this.hud.reset();
   }

   @SubscribeEvent
   public void onRenderTick(RenderTickEvent event) {
      if (event.phase == Phase.END && Overlay.canRender()) {
         ClickGuiModule.sync();
         HudViewMotion.render(this::draw);
      }
   }

   public static void renderHud() {
      if (instance != null && instance.isEnabled()) {
         instance.draw();
      }
   }

   private void draw() {
      if (!mc.field_71474_y.field_74319_N && !mc.field_71474_y.field_74330_P) {
         this.hud.render(this);
      }
   }
}
