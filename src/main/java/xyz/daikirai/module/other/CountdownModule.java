package xyz.daikirai.module.other;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiChat;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import xyz.daikirai.gui.onyx.countdown.CountdownAlertScreen;
import xyz.daikirai.gui.onyx.countdown.CountdownPickerScreen;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;

import java.util.Locale;
import java.util.concurrent.TimeUnit;

public final class CountdownModule extends Module {
    public static final String NAME = "Countdown";
    private static final long NANOS_PER_SECOND = TimeUnit.SECONDS.toNanos(1);
    private static final long ISLAND_EXPANSION = TimeUnit.SECONDS.toNanos(3);
    private CountdownPickerScreen picker;
    private int lastDurationSeconds = 5 * 60;
    private long deadline;
    private long pausedNanos;
    private long islandExpandedUntil;
    private int displayedSeconds;
    private String remainingText;
    private String islandTime;

    public CountdownModule(int key) {
        super(NAME, Category.client, key);
    }

    public static CountdownModule active() {
        Module module = ModuleManager.get(NAME);
        if (!(module instanceof CountdownModule) || !module.isEnabled()) return null;
        CountdownModule countdown = (CountdownModule) module;
        return countdown.remainingText == null ? null : countdown;
    }

    public boolean isPaused() {
        return pausedNanos > 0;
    }

    public void togglePause() {
        if (remainingText == null) return;
        long now = System.nanoTime();
        if (isPaused()) {
            deadline = now + pausedNanos;
            pausedNanos = 0;
        } else {
            long remaining = deadline - now;
            if (remaining > 0) {
                pausedNanos = remaining;
                updateRemaining(ceilSeconds(remaining));
            }
        }
    }

    public String islandTime() {
        return islandTime;
    }

    public boolean isIslandExpanded() {
        return remainingText != null && (mc.currentScreen instanceof GuiChat
                || islandExpandedUntil - System.nanoTime() > 0);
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
        openPicker();
    }

    @Override
    public void toggle() {
        if (remainingText == null) {
            super.toggle();
        } else if (picker != null && mc.currentScreen == picker) {
            picker.close();
        } else {
            openPicker();
        }
    }

    private void openPicker() {
        CountdownPickerScreen opened = new CountdownPickerScreen(this, mc.currentScreen, lastDurationSeconds);
        picker = opened;
        mc.displayGuiScreen(opened);
        if (mc.currentScreen != opened) {
            pickerClosed(opened);
        }
    }

    public boolean start(CountdownPickerScreen source, int seconds) {
        if (picker != source || seconds <= 0 || seconds >= 24 * 60 * 60) {
            return false;
        }
        picker = null;
        lastDurationSeconds = seconds;
        long now = System.nanoTime();
        pausedNanos = 0;
        deadline = now + TimeUnit.SECONDS.toNanos(seconds);
        islandExpandedUntil = now + ISLAND_EXPANSION;
        updateRemaining(seconds);
        return true;
    }

    public void pickerClosed(CountdownPickerScreen source) {
        if (picker == source) {
            picker = null;
            if (remainingText == null) disable();
            else islandExpandedUntil = System.nanoTime() + ISLAND_EXPANSION;
        }
    }

    @Override
    public void onDisable() {
        pausedNanos = 0;
        islandExpandedUntil = 0;
        displayedSeconds = 0;
        remainingText = null;
        islandTime = null;
        CountdownPickerScreen openPicker = picker;
        picker = null;
        if (openPicker != null && mc.currentScreen == openPicker) {
            openPicker.close();
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || remainingText == null || isPaused()) {
            return;
        }
        long remaining = deadline - System.nanoTime();
        if (remaining > 0) {
            int seconds = ceilSeconds(remaining);
            if (seconds != displayedSeconds) {
                updateRemaining(seconds);
            }
            return;
        }
        GuiScreen parent = mc.currentScreen;
        if (picker != null && parent == picker) {
            parent = picker.parentScreen();
            picker = null;
        }
        disable();
        mc.displayGuiScreen(new CountdownAlertScreen(parent));
    }

    @Override
    public String getInfo() {
        return remainingText;
    }

    private void updateRemaining(int seconds) {
        displayedSeconds = seconds;
        remainingText = String.format(Locale.ROOT, "%02d:%02d:%02d",
                seconds / 3600, seconds / 60 % 60, seconds % 60);
        islandTime = seconds < 3600 ? remainingText.substring(3) : remainingText;
    }

    private static int ceilSeconds(long nanos) {
        return (int) ((nanos + NANOS_PER_SECOND - 1) / NANOS_PER_SECOND);
    }
}
