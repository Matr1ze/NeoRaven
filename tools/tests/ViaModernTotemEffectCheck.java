package xyz.daikirai.via.modern;

public final class ViaModernTotemEffectCheck {
    private static int assertions;

    public static void main(String[] args) {
        ViaModernTotemEffect.Activation activation = new ViaModernTotemEffect.Activation();
        require(!activation.active(), "Activation starts inactive");
        activation.begin(-1.0F, 1.0F);
        require(activation.active() && activation.ticks() == 40, "Status35 starts the forty-tick screen effect");
        require(activation.offsetX() == -1.0F && activation.offsetY() == 1.0F, "Screen drift uses the event's sampled offsets");
        for (int tick = 0; tick < 39; tick++) activation.tick();
        require(activation.active() && activation.ticks() == 1, "Effect remains through its final active tick");
        activation.tick();
        require(!activation.active() && activation.ticks() == 0, "Effect expires after exactly forty ticks");
        activation.begin(0.25F, -0.5F);
        activation.reset();
        require(!activation.active() && activation.offsetX() == 0.0F && activation.offsetY() == 0.0F,
                "Respawn clears the timer and stored screen offsets");

        require(!ViaModernTotemEffect.shouldActivateLocally(null, new Object()), "Missing event entity cannot activate local UI");
        Object local = new Object();
        require(ViaModernTotemEffect.shouldActivateLocally(local, local), "Only the local entity gets the center-screen animation");
        require(!ViaModernTotemEffect.shouldActivateLocally(new Object(), local), "Remote entities do not trigger local center-screen animation");

        require(close(ViaModernTotemEffect.animationProgress(0, 0.0F), 0.0F), "Animation begins at zero scale progress");
        require(Float.isFinite(ViaModernTotemEffect.animationProgress(20, 0.5F)), "Mid-animation progress is finite");
        float finalFrame = ViaModernTotemEffect.animationProgress(39, 0.0F);
        require(finalFrame > 0.9F && finalFrame < 1.0F, "Last visible frame approaches terminal progress");
        System.out.println("PASS ViaModernTotemEffectCheck (" + assertions + " assertions; timer, restart, reset, local-only screen effect, 26.3 animation curve)");
    }

    private static boolean close(float actual, float expected) { return Math.abs(actual - expected) < 0.0001F; }
    private static void require(boolean value, String message) { assertions++; if (!value) throw new AssertionError(message); }
}
