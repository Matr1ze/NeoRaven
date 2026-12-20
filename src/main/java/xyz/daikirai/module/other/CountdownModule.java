package xyz.daikirai.module.other;

import java.util.Locale;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import xyz.daikirai.gui.onyx.countdown.CountdownAlertScreen;
import xyz.daikirai.gui.onyx.countdown.CountdownPickerScreen;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;

public final class CountdownModule extends Module {
   public static final String NAME = "Countdown";
   private static final long NANOS_PER_SECOND = TimeUnit.SECONDS.toNanos(1L);
   private static final long ISLAND_EXPANSION = TimeUnit.SECONDS.toNanos(3L);
   private CountdownPickerScreen picker;
   private int lastDurationSeconds = 300;
   private long deadline;
   private long pausedNanos;
   private long islandExpandedUntil;
   private int displayedSeconds;
   private String remainingText;
   private String islandTime;

   public CountdownModule(int key) {
      super("Countdown", Category.client, key);
   }

   public static CountdownModule active() {
      Module module = ModuleManager.get("Countdown");
      if (module instanceof CountdownModule && module.isEnabled()) {
         CountdownModule countdown = (CountdownModule)module;
         return countdown.remainingText == null ? null : countdown;
      } else {
         return null;
      }
   }

   public boolean isPaused() {
      return this.pausedNanos > 0L;
   }

   public void togglePause() {
      if (this.remainingText != null) {
         long now = System.nanoTime();
         if (this.isPaused()) {
            this.deadline = now + this.pausedNanos;
            this.pausedNanos = 0L;
         } else {
            long remaining = this.deadline - now;
            if (remaining > 0L) {
               this.pausedNanos = remaining;
               this.updateRemaining(ceilSeconds(remaining));
            }
         }
      }
   }

   public String islandTime() {
      return this.islandTime;
   }

   public boolean isIslandExpanded() {
      return this.remainingText != null && (mc.field_71462_r instanceof GuiChat || this.islandExpandedUntil - System.nanoTime() > 0L);
   }

   @Override
   public boolean persistsEnabledState() {
      return false;
   }

   @Override
   public boolean supportsHoldBind() {
      return false;
   }

   @Override
   public void onEnable() {
      this.openPicker();
   }

   @Override
   public void toggle() {
      if (this.remainingText == null) {
         super.toggle();
      } else if (this.picker != null && mc.field_71462_r == this.picker) {
         this.picker.close();
      } else {
         this.openPicker();
      }
   }

   private void openPicker() {
      CountdownPickerScreen opened = new CountdownPickerScreen(this, mc.field_71462_r, this.lastDurationSeconds);
      this.picker = opened;
      mc.func_147108_a(opened);
      if (mc.field_71462_r != opened) {
         this.pickerClosed(opened);
      }
   }

   public boolean start(CountdownPickerScreen source, int seconds) {
      if (this.picker == source && seconds > 0 && seconds < 86400) {
         this.picker = null;
         this.lastDurationSeconds = seconds;
         long now = System.nanoTime();
         this.pausedNanos = 0L;
         this.deadline = now + TimeUnit.SECONDS.toNanos(seconds);
         this.islandExpandedUntil = now + ISLAND_EXPANSION;
         this.updateRemaining(seconds);
         return true;
      } else {
         return false;
      }
   }

   public void pickerClosed(CountdownPickerScreen source) {
      if (this.picker == source) {
         this.picker = null;
         if (this.remainingText == null) {
            this.disable();
         } else {
            this.islandExpandedUntil = System.nanoTime() + ISLAND_EXPANSION;
         }
      }
   }

   @Override
   public void onDisable() {
      this.pausedNanos = 0L;
      this.islandExpandedUntil = 0L;
      this.displayedSeconds = 0;
      this.remainingText = null;
      this.islandTime = null;
      CountdownPickerScreen openPicker = this.picker;
      this.picker = null;
      if (openPicker != null && mc.field_71462_r == openPicker) {
         openPicker.close();
      }
   }

   @SubscribeEvent
   public void tick(ClientTickEvent event) {
      if (event.phase == Phase.END && this.remainingText != null && !this.isPaused()) {
         long remaining = this.deadline - System.nanoTime();
         if (remaining > 0L) {
            int seconds = ceilSeconds(remaining);
            if (seconds != this.displayedSeconds) {
               this.updateRemaining(seconds);
            }
         } else {
            GuiScreen parent = mc.field_71462_r;
            if (this.picker != null && parent == this.picker) {
               parent = this.picker.parentScreen();
               this.picker = null;
            }

            this.disable();
            mc.func_147108_a(new CountdownAlertScreen(parent));
         }
      }
   }

   @Override
   public String getInfo() {
      return this.remainingText;
   }

   private void updateRemaining(int seconds) {
      this.displayedSeconds = seconds;
      this.remainingText = String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
      this.islandTime = seconds < 3600 ? this.remainingText.substring(3) : this.remainingText;
   }

   private static int ceilSeconds(long nanos) {
      return (int)((nanos + NANOS_PER_SECOND - 1L) / NANOS_PER_SECOND);
   }
}
