package xyz.daikirai.via.modern;

/** Per-player state; neither a static world cache nor an on-wire legacy metadata flag. */
public interface ViaModernSwimmingAccess {
    State boop$swimmingState();

    final class State {
        public Object world;
        public boolean managed, swimming, eyeInWater, underwater, slowInput;
        public int pose;
        public float nativeWidth, nativeHeight;
    }
}
