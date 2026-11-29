package xyz.daikirai.gui.compose;

/** Retains Skiko's JNI owners through the end of each call on the Java 8 client. */
public final class Java8Reachability {
    private static volatile Object live;

    private Java8Reachability() {}

    public static void reachabilityFence(Object owner) {
        live = owner;
        live = null;
    }
}
