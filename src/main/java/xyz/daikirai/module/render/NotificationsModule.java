package xyz.daikirai.module.render;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.block.BlockBed;
import net.minecraft.util.BlockPos;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import net.minecraftforge.fml.common.gameevent.TickEvent.RenderTickEvent;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.gui.NotificationsPositionEditor;
import xyz.daikirai.gui.onyx.Text;
import xyz.daikirai.gui.onyx.hud.HudViewMotion;
import xyz.daikirai.gui.onyx.hud.KeybindsHidden;
import xyz.daikirai.gui.onyx.hud.NotificationLevel;
import xyz.daikirai.gui.onyx.hud.Notifications;
import xyz.daikirai.gui.onyx.hud.NowPlaying;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.player.AutoSwapModule;
import xyz.daikirai.module.player.BedAuraModule;
import xyz.daikirai.module.player.Scaffold2Module;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.music.MusicManager;
import xyz.daikirai.music.Song;

public final class NotificationsModule extends Module {
   public static NotificationsModule instance;
   private static final Notifications HUD = new Notifications();
   private static Object listener;
   public static SliderSetting scale;
   public static SliderSetting positionX;
   public static SliderSetting positionY;
   public static SliderSetting hold;
   public static SliderSetting maxStack;
   public static SliderSetting lowBlocks;
   private static SliderSetting style;
   private ColorSetting waveColor;
   private ArrayList<Setting> classicSettings;
   public static ButtonSetting frostedGlass;
   public static ButtonSetting editPosition;
   public static ButtonSetting moduleToggles;
   public static ButtonSetting scaffoldBlocks;
   public static ButtonSetting bedBreaker;
   public static ButtonSetting nowPlaying;
   public static ButtonSetting progressBar;
   public static ButtonSetting subtitle;
   private final Map<Module, Boolean> states = new IdentityHashMap<>();
   private boolean primed;
   private boolean scaffoldLow;
   private boolean scaffoldEmpty;
   private BlockPos lastBed;
   private String lastSong = "";
   private Object world;

   public NotificationsModule(int key) {
      super("Notifications", Category.render, key);
      instance = this;
   }

   @Override
   public void link() {
      style = slider("Style");
      this.waveColor = (ColorSetting)ModuleManager.setting(this, "Wave color");
      scale = slider("Scale");
      positionX = slider("Position X");
      positionY = slider("Position Y");
      hold = slider("Hold");
      maxStack = slider("Max stack");
      lowBlocks = slider("Low blocks");
      frostedGlass = button("Frosted glass");
      editPosition = button("Edit position");
      moduleToggles = button("Module toggles");
      scaffoldBlocks = button("Scaffold blocks");
      bedBreaker = button("Bed breaker");
      nowPlaying = button("Now playing");
      progressBar = button("Progress bar");
      subtitle = button("Subtitle");
      this.classicSettings = new ArrayList<>(this.settings);
      this.classicSettings.remove(this.waveColor);
      if (listener == null) {
         listener = new Object() {
            @SubscribeEvent
            public void onTick(ClientTickEvent event) {
               if (event.phase == Phase.END && NotificationsModule.instance != null) {
                  WatermarkModule watermark = WatermarkModule.instance;
                  NowPlaying.setEnabled(NotificationsModule.needsMedia() || watermark != null && watermark.isEnabled() && watermark.nowPlaying());
                  if (NotificationsModule.instance.isEnabled()) {
                     NotificationsModule.instance.sampleEvents();
                  }
               }
            }

            @SubscribeEvent
            public void onRender(RenderTickEvent event) {
               if (event.phase == Phase.END && NotificationsModule.instance != null) {
                  if (!Overlay.canRender()) {
                     NotificationsModule.HUD.suspend();
                  } else {
                     ClickGuiModule.sync();
                     HudViewMotion.render(() -> NotificationsModule.HUD.render(NotificationsModule.instance, false));
                  }
               }
            }
         };
         MinecraftForge.EVENT_BUS.register(listener);
      }
   }

   private static SliderSetting slider(String name) {
      return (SliderSetting)ModuleManager.setting(instance, name);
   }

   private static ButtonSetting button(String name) {
      return (ButtonSetting)ModuleManager.setting(instance, name);
   }

   private static boolean on(ButtonSetting setting) {
      return setting != null && setting.isToggled();
   }

   public static Notifications hud() {
      return HUD;
   }

   public static boolean needsMedia() {
      return instance != null && instance.isEnabled() && on(nowPlaying) && mc.field_71441_e != null;
   }

   public boolean frosted() {
      return on(frostedGlass);
   }

   public boolean liquidWave() {
      return style != null && style.getInput() == 1.0;
   }

   public ColorSetting waveColor() {
      return this.waveColor;
   }

   @Override
   public ArrayList<Setting> getSettings() {
      return this.classicSettings != null && !this.liquidWave() ? this.classicSettings : this.settings;
   }

   @Override
   public ArrayList<Setting> persistedSettings() {
      return this.settings;
   }

   public boolean subtitles() {
      return on(subtitle);
   }

   public boolean progress() {
      return on(progressBar);
   }

   public float scale() {
      return scale == null ? 0.85F : (float)scale.getInput();
   }

   public float positionX() {
      return positionX == null ? 82.0F : (float)positionX.getInput();
   }

   public float positionY() {
      return positionY == null ? 8.0F : (float)positionY.getInput();
   }

   public float holdMs() {
      return hold == null ? 3000.0F : (float)hold.getInput() * 1000.0F;
   }

   public int maxStack() {
      return maxStack == null ? 5 : (int)maxStack.getInput();
   }

   public void setPosition(float x, float y) {
      if (positionX != null) {
         positionX.setValue(x);
      }

      if (positionY != null) {
         positionY.setValue(y);
      }
   }

   public static void post(String title, String message, NotificationLevel level) {
      post(title, message, level, null);
   }

   public static void post(String title, String message, NotificationLevel level, Integer accent) {
      mc.func_152344_a(() -> {
         if (instance != null && instance.isEnabled() && mc.field_71441_e != null && mc.field_71439_g != null) {
            HUD.post(title, message, level, accent, instance.holdMs(), instance.maxStack());
         }
      });
   }

   private static void postModule(Module source, String message, NotificationLevel level, Integer accent) {
      mc.func_152344_a(
         () -> {
            if (source != null
               && !KeybindsHidden.isHidden(source)
               && instance != null
               && instance.isEnabled()
               && mc.field_71441_e != null
               && mc.field_71439_g != null) {
               HUD.post(Text.strip(source.getName()), message, level, accent, instance.holdMs(), instance.maxStack());
            }
         }
      );
   }

   @Override
   public void guiButtonToggled(ButtonSetting setting) {
      if (setting == editPosition) {
         mc.func_147108_a(new NotificationsPositionEditor());
      }
   }

   public static void renderHud() {
      if (instance != null) {
         HUD.render(instance, false);
      }
   }

   @Override
   public void onEnable() {
      this.reset();
   }

   private void reset() {
      HUD.reset();
      this.states.clear();
      this.primed = false;
      this.scaffoldLow = this.scaffoldEmpty = false;
      this.lastBed = null;
      this.lastSong = "";
      this.world = null;
   }

   private void sampleEvents() {
      if (mc.field_71441_e != null && mc.field_71439_g != null) {
         if (this.world != mc.field_71441_e) {
            this.reset();
            this.world = mc.field_71441_e;
         }

         if (on(moduleToggles)) {
            for (Module module : ModuleManager.modules) {
               if (module != this && module != ModuleManager.gui && module != ModuleManager.commandLine && !module.noToggle && !module.isProfile()) {
                  boolean enabled = module.isEnabled();
                  Boolean previous = this.states.put(module, enabled);
                  if (this.primed && previous != null && previous != enabled) {
                     postModule(module, enabled ? "Enabled" : "Disabled", enabled ? NotificationLevel.SUCCESS : NotificationLevel.INFO, null);
                  }
               }
            }

            this.states.keySet().retainAll(ModuleManager.modules);
            this.primed = true;
         } else {
            this.states.clear();
            this.primed = false;
         }

         this.sampleScaffold();
         this.sampleBed();
         this.sampleMusic();
      } else {
         if (this.world != null) {
            this.reset();
         }
      }
   }

   private void sampleScaffold() {
      Module scaffold = ModuleManager.get("Scaffold");
      boolean second = Scaffold2Module.instance != null && Scaffold2Module.instance.isEnabled();
      if (on(scaffoldBlocks) && (second || scaffold != null && scaffold.isEnabled())) {
         int count = second ? Scaffold2Module.blockCount() : AutoSwapModule.countBlocks();
         boolean low = count <= (lowBlocks == null ? 32.0 : lowBlocks.getInput());
         if (low && (!this.scaffoldLow || count == 0 && !this.scaffoldEmpty)) {
            postModule(
               second ? Scaffold2Module.instance : scaffold,
               count <= 0 ? "Out of blocks" : count + " blocks left",
               count <= 0 ? NotificationLevel.ERROR : NotificationLevel.WARNING,
               null
            );
         }

         this.scaffoldLow = low;
         this.scaffoldEmpty = count <= 0;
      } else {
         this.scaffoldLow = this.scaffoldEmpty = false;
      }
   }

   private void sampleBed() {
      Module bed = ModuleManager.get("BedAura");
      if (on(bedBreaker) && bed != null && bed.isEnabled()) {
         BlockPos target = BedAuraModule.target;
         if (this.lastBed != null
            && !this.lastBed.equals(target)
            && mc.field_71441_e.func_175667_e(this.lastBed)
            && !(mc.field_71441_e.func_180495_p(this.lastBed).func_177230_c() instanceof BlockBed)) {
            postModule(bed, "Bed broken", NotificationLevel.SUCCESS, -9706485);
            this.lastBed = null;
         }

         if (target != null && mc.field_71441_e.func_180495_p(target).func_177230_c() instanceof BlockBed) {
            this.lastBed = target;
         } else if (target == null) {
            this.lastBed = null;
         }
      } else {
         this.lastBed = null;
      }
   }

   private void sampleMusic() {
      if (!on(nowPlaying)) {
         this.lastSong = "";
      } else {
         Song song = MusicManager.get().current();
         String title = song != null ? song.name : NowPlaying.title();
         String artist = song != null ? song.artist : NowPlaying.artist();
         String key = song != null ? "internal:" + song.id : title + "\n" + artist;
         if (title != null && !title.trim().isEmpty()) {
            if (!key.equals(this.lastSong)) {
               post(title, artist != null && !artist.isEmpty() ? artist : "Now playing", NotificationLevel.INFO);
            }

            this.lastSong = key;
         } else {
            this.lastSong = "";
         }
      }
   }
}
