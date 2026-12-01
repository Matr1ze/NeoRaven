package xyz.daikirai.via.modern;

/** The synchronous native swing call's purpose; never a queued-packet or timing heuristic. */
public final class ViaNativeInteractionSwing {
    private static final ThreadLocal<Object> INTERACTION_PLAYER = new ThreadLocal<Object>();

    private ViaNativeInteractionSwing() { }

    /** Returns the prior owner so a nested call can restore its caller in a finally block. */
    public static Object enter(Object player) {
        if (player == null) throw new IllegalArgumentException("Interaction player is required");
        Object previous = INTERACTION_PLAYER.get();
        INTERACTION_PLAYER.set(player);
        return previous;
    }

    public static void restore(Object previous) {
        if (previous == null) INTERACTION_PLAYER.remove();
        else INTERACTION_PLAYER.set(previous);
    }

    public static boolean clientOnly(Object player) {
        return player != null && INTERACTION_PLAYER.get() == player;
    }
}
