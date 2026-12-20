package xyz.daikirai.module.render;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import xyz.daikirai.client.ClientConfig;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.music.AudioEngine;
import xyz.daikirai.render.JellyAnimation;

public final class JellyModule extends Module {
   public static JellyModule instance;
   private static final String BUNDLED_SONG = "/assets/clickgui/sounds/jelly_music.mp3";
   private static final String SONG_NAME = "jelly_music.mp3";
   private static final double MODEL_FOOT_LINE = 1.5078125;
   private SliderSetting compression;
   private SliderSetting width;
   private SliderSetting rotationSpeed;
   private SliderSetting range;
   private SliderSetting volume;
   private ButtonSetting players;
   private ButtonSetting mobs;
   private ButtonSetting self;
   private ButtonSetting music;
   private AudioEngine audio;
   private File song;
   private boolean songLookupFailed;
   private long clock;
   private long musicAnchor;

   public JellyModule(int key) {
      super("Friendswine", Category.render, key);
      instance = this;
   }

   @Override
   public void link() {
      this.compression = this.slider("Compression");
      this.width = this.slider("Width");
      this.rotationSpeed = this.slider("Rotate speed");
      this.range = this.slider("Range");
      this.volume = this.slider("Volume");
      this.players = this.button("Players");
      this.mobs = this.button("Mobs");
      this.self = this.button("Self");
      this.music = this.button("Music");
   }

   private SliderSetting slider(String name) {
      return (SliderSetting)ModuleManager.setting(this, name);
   }

   private ButtonSetting button(String name) {
      return (ButtonSetting)ModuleManager.setting(this, name);
   }

   @Override
   public void onEnable() {
      this.clock = System.nanoTime();
      this.musicAnchor = 0L;
      this.song = null;
      this.songLookupFailed = false;
      if (this.music.isToggled()) {
         this.startMusic();
      }
   }

   @Override
   public void onDisable() {
      this.stopMusic();
      if (this.audio != null) {
         this.audio.dispose();
         this.audio = null;
      }
   }

   @Override
   public String getInfo() {
      return this.compression == null ? null : (int)Math.round(this.compression.getInput()) + "%";
   }

   @SubscribeEvent
   public void tick(ClientTickEvent event) {
      if (event.phase == Phase.END) {
         if (!this.music.isToggled()) {
            this.stopMusic();
         } else {
            this.startMusic();
            AudioEngine engine = this.audio;
            if (engine != null) {
               engine.setVolume((float)(this.volume.getInput() / 100.0));
            }
         }
      }
   }

   private void startMusic() {
      if (this.song == null && !this.songLookupFailed) {
         this.song = resolveSong();
         this.songLookupFailed = this.song == null;
      }

      if (this.song != null) {
         if (this.audio == null) {
            final AudioEngine engine = new AudioEngine();
            engine.setVolume((float)(this.volume.getInput() / 100.0));
            engine.setListener(new AudioEngine.Listener() {
               @Override
               public void onTrackEnded() {
                  File target = JellyModule.this.song;
                  if (target != null && JellyModule.this.isEnabled() && JellyModule.this.music.isToggled()) {
                     engine.play(target, 0L);
                  }
               }
            });
            this.audio = engine;
         }

         if (!this.audio.hasTrack()) {
            this.audio.play(this.song, 0L);
         }
      }
   }

   private void stopMusic() {
      AudioEngine engine = this.audio;
      if (engine != null) {
         engine.stop();
      }
   }

   private static File resolveSong() {
      File directory = new File(ClientConfig.DIR);
      if (!directory.isDirectory() && !directory.mkdirs()) {
         return null;
      }

      File target = new File(directory, "jelly_music.mp3");
      if (target.isFile() && target.length() > 4096L) {
         return target;
      }

      InputStream in = null;

      try {
         in = JellyModule.class.getResourceAsStream("/assets/clickgui/sounds/jelly_music.mp3");
         if (in == null) {
            return null;
         }

         Files.copy(in, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
      } catch (IOException e) {
         return null;
      } finally {
         if (in != null) {
            try {
               in.close();
            } catch (IOException var14) {
            }
         }
      }

      return target.isFile() && target.length() > 4096L ? target : null;
   }

   private boolean musicDriven() {
      AudioEngine engine = this.audio;
      return this.music.isToggled() && engine != null && engine.isPlaying() && !engine.isBuffering() && engine.error() == null && engine.positionMs() > 0L;
   }

   private double seconds() {
      long now = System.nanoTime();
      if (!this.musicDriven()) {
         this.musicAnchor = 0L;
         return (now - this.clock) / 1.0E9;
      }

      long audioMs = this.audio.positionMs();
      if (this.musicAnchor == 0L || Math.abs(audioMs / 1000.0 - (now - this.musicAnchor) / 1.0E9) > 1.0) {
         this.musicAnchor = now - audioMs * 1000000L;
      }

      return (now - this.musicAnchor) / 1.0E9;
   }

   public static double animationSeconds() {
      JellyModule module = instance;
      return module == null ? 0.0 : module.seconds();
   }

   public static boolean applies(EntityLivingBase entity) {
      JellyModule module = instance;
      if (module != null && module.isEnabled() && entity != null && !entity.field_70128_L && entity.func_70089_S()) {
         EntityPlayer player = mc.field_71439_g;
         if (player == null) {
            return false;
         }

         if (entity == player) {
            if (!module.self.isToggled()) {
               return false;
            }
         } else if (entity instanceof EntityPlayer) {
            if (!module.players.isToggled()) {
               return false;
            }
         } else if (!module.mobs.isToggled()) {
            return false;
         }

         double reach = module.range.getInput();
         return entity == player || entity.func_70068_e(player) <= reach * reach;
      } else {
         return false;
      }
   }

   public static void transform() {
      JellyModule module = instance;
      if (module != null) {
         double seconds = module.seconds();
         float squash = JellyAnimation.squash(seconds);
         double speed = module.rotationSpeed.getInput();
         if (speed > 0.0) {
            GlStateManager.func_179114_b(-JellyAnimation.angle(seconds * speed), 0.0F, 1.0F, 0.0F);
         }

         float height = JellyAnimation.heightScale(squash, module.compression.getInput());
         GlStateManager.func_179109_b(0.0F, (float)(1.5078125 * (1.0 - height)), 0.0F);
         GlStateManager.func_179152_a(JellyAnimation.widthScale(squash, module.width.getInput()), height, 1.0F);
      }
   }
}
