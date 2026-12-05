package xyz.daikirai.gui.onyx.render;

import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.multiplayer.WorldClient;
import xyz.daikirai.module.ClickGuiModule;

/** Keeps a HUD's renderer available through its exit without keeping its module enabled. */
public final class HudTransition {
    private WeakReference<WorldClient> world = new WeakReference<>(null);
    private boolean shown;
    private float from, reveal;
    private long changedAt, duration;

    public float reveal() {
        return reveal;
    }

    public void render(boolean visible, Runnable draw) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null) return;
        if (world.get() != mc.theWorld) {
            world = new WeakReference<>(mc.theWorld);
            shown = false;
            from = 0.0F;
            duration = 0L;
        }

        long now = System.nanoTime();
        if (visible != shown) {
            from = progress(now);
            shown = visible;
            changedAt = now;
            duration = ClickGuiModule.transitionDuration() * 1_000_000L;
        }
        float progress = progress(now);
        reveal = ClickGuiBlur.eased(progress);
        if (progress >= 1.0F) {
            draw.run();
        } else if (progress > 0.0F) {
            ScaledResolution screen = new ScaledResolution(mc);
            GuiOpenAnimation.drawBlurred(screen.getScaledWidth(), screen.getScaledHeight(), draw, reveal, 1.0F);
        }
    }

    private float progress(long now) {
        if (duration == 0L) return shown ? 1.0F : 0.0F;
        float distance = (now - changedAt) / (float) duration;
        return shown ? Math.min(1.0F, from + distance) : Math.max(0.0F, from - distance);
    }
}
