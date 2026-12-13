package xyz.daikirai.gui;

/**
 * Eases a visual position towards the latest input, independently of the frame rate.
 * The vanilla GUI integration follows Smajslo's Smooth Scrolling mod for modern Minecraft.
 */
public final class SmoothScroll {
    private static final double TIME_CONSTANT_NS = 45_000_000.0;
    private static final long IDLE_RESET_NS = 300_000_000L;
    private float position;
    private long lastFrame;

    public float position() {
        return position;
    }

    public float update(float target) {
        long now = System.nanoTime();
        long elapsed = now - lastFrame;
        if (lastFrame == 0 || elapsed >= IDLE_RESET_NS) {
            position = target;
        } else {
            float remaining = (float) Math.exp(-elapsed / TIME_CONSTANT_NS);
            position = target + (position - target) * remaining;
            if (Math.abs(position - target) < 0.01F) position = target;
        }
        lastFrame = now;
        return position;
    }

    public void snap(float position) {
        this.position = position;
        lastFrame = System.nanoTime();
    }
}
