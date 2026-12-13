package xyz.daikirai.gui.onyx.render;

import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import xyz.daikirai.gui.ClickGui;
import xyz.daikirai.gui.onyx.OnyxClickGui;
import xyz.daikirai.gui.samsara.SamsaraClickGui;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.render.WatermarkModule;
import xyz.daikirai.music.MusicScreen;

/** OpenMoon's foreground transition, selected when the island is off. */
public final class ClickGuiBlur {
    private static WeakReference<GuiScreen> screen = new WeakReference<>(null);
    private static long openedAt, closingAt, duration;
    private static float closingFrom;
    private static boolean selected, closeSelected;

    private ClickGuiBlur() {}

    public static void screenOpening(GuiScreen previous, GuiScreen next) {
        if (next instanceof OnyxClickGui || next instanceof SamsaraClickGui || next instanceof ClickGui
                || next instanceof MusicScreen) {
            if (next == screen.get() && previous != null && previous != next) {
                // Editors and dialogs return to their already open parent.
                openedAt = System.nanoTime() - duration;
                closingAt = 0L;
                closeSelected = false;
                return;
            }
            screen = new WeakReference<>(next);
            selected = islandOff();
            closeSelected = false;
            openedAt = System.nanoTime();
            duration = ClickGuiModule.transitionDuration() * 1_000_000L;
            closingAt = 0L;
        } else if (next == null && previous == screen.get()) {
            screen.clear();
        }
    }

    public static boolean enabled(GuiScreen gui) {
        return selected && gui != null && gui == screen.get();
    }

    public static boolean selectClose(GuiScreen gui) {
        if (gui == null || gui != screen.get()) return false;
        if (!closeSelected) {
            boolean blur = islandOff();
            if (blur && !selected) openedAt = System.nanoTime() - duration;
            selected = blur;
            closeSelected = true;
        }
        return selected;
    }

    /**
     * The blur transition is the fallback whenever the island is not on screen: the whole Watermark
     * module off, or just its island switch. Both leave nothing for a morph to grow out of.
     */
    private static boolean islandOff() {
        WatermarkModule watermark = WatermarkModule.instance;
        return watermark == null || !watermark.isEnabled() || !WatermarkModule.islandVisible();
    }

    /** True while the GUI must stay open so the last frames can be drawn. */
    public static boolean deferClose() {
        long now = System.nanoTime();
        if (closingAt == 0L) {
            closingFrom = progress(now);
            duration = ClickGuiModule.transitionDuration() * 1_000_000L;
            closingAt = now;
        }
        return progress(now) > 0.0F;
    }

    public static boolean finishClosing(GuiScreen gui) {
        if (!enabled(gui) || closingAt == 0L || progress(System.nanoTime()) > 0.0F) return false;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen != gui) return false;
        mc.displayGuiScreen(null);
        return true;
    }

    public static boolean interactive(GuiScreen gui) {
        return !enabled(gui) || closingAt == 0L && progress(System.nanoTime()) >= 1.0F;
    }

    public static float visibility(GuiScreen gui) {
        return enabled(gui) ? eased(progress(System.nanoTime())) : 1.0F;
    }

    static float scale(GuiScreen gui) {
        return zoom(visibility(gui));
    }

    static float zoom(float visibility) {
        return 1.0F + 0.15F * (1.0F - visibility);
    }

    public static void draw(GuiScreen gui, Runnable drawPanels) {
        float eased = visibility(gui);
        if (eased >= 1.0F) {
            drawPanels.run();
            return;
        }
        GuiOpenAnimation.drawBlurred(gui.width, gui.height, drawPanels, eased, zoom(eased));
    }

    private static float progress(long now) {
        if (duration == 0L) return closingAt == 0L ? 1.0F : 0.0F;
        return closingAt == 0L ? Math.min(1.0F, (now - openedAt) / (float) duration)
                : Math.max(0.0F, closingFrom - (now - closingAt) / (float) duration);
    }

    static float eased(float progress) {
        float remaining = 1.0F - progress;
        return 1.0F - remaining * remaining * remaining;
    }
}
