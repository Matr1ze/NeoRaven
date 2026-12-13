package xyz.daikirai.via.modern;

import java.lang.ref.WeakReference;

/** Pairs only the native sword air-use actually omitted by the compatibility controller. */
public final class ViaCosmeticSwordUseState {
    private WeakReference<Object> player;
    private WeakReference<Object> stack;
    private WeakReference<Object> session;

    public void begin(Object player, Object stack, Object session) {
        clear();
        if (player == null || stack == null || session == null) return;
        this.player = new WeakReference<Object>(player);
        this.stack = new WeakReference<Object>(stack);
        this.session = new WeakReference<Object>(session);
    }

    public boolean active(Object player, Object stack, Object session) {
        return player != null && stack != null && session != null && this.player != null
                && this.stack != null && this.session != null && this.player.get() == player
                && this.stack.get() == stack && this.session.get() == session;
    }

    public boolean finish(Object player, Object stack, Object session) {
        boolean paired = active(player, stack, session);
        clear();
        return paired;
    }

    public void clear() { player = stack = session = null; }
}
