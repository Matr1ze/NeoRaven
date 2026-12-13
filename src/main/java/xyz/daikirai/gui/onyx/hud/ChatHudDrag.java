package xyz.daikirai.gui.onyx.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Mouse;

/** Assigns each left-button press in chat to at most one HUD. */
public final class ChatHudDrag {
    private static GuiScreen screen;
    private static Object owner;
    private static boolean pressPending;
    private static int pressX, pressY;
    private static float offsetX, offsetY;

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public void onMouse(GuiScreenEvent.MouseInputEvent.Pre event) {
        if (Mouse.getEventButton() != 0 || event.gui != Minecraft.getMinecraft().currentScreen) return;
        clear();
        if (event.gui instanceof GuiChat && Mouse.getEventButtonState()) {
            screen = event.gui;
            pressX = Mouse.getEventX();
            pressY = Mouse.getEventY();
            pressPending = true;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public void onMouseAfterControls(GuiScreenEvent.MouseInputEvent.Pre event) {
        if (event.gui == screen && event.isCanceled() && Mouse.getEventButton() == 0 && owner == null) pressPending = false;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onGuiOpen(GuiOpenEvent event) {
        if (event.gui != screen) clear();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || screen == null) return;
        // If the press missed every HUD this frame, crossing one later cannot pick it up.
        pressPending = false;
        if (screen != Minecraft.getMinecraft().currentScreen || !Mouse.isButtonDown(0)) clear();
    }

    public static void update(Object widget, ScaledResolution resolution, float x, float y,
                              float width, float height, Move move) {
        update(widget, resolution.getScaledWidth(), resolution.getScaledHeight(), x, y, width, height, move);
    }

    public static void update(Object widget, float screenWidth, float screenHeight, float x, float y,
                              float width, float height, Move move) {
        Minecraft mc = Minecraft.getMinecraft();
        if (screen == null || screen != mc.currentScreen || !Mouse.isButtonDown(0)) return;
        if (owner == widget) {
            float mouseX = Mouse.getX() * screenWidth / mc.displayWidth;
            float mouseY = screenHeight - Mouse.getY() * screenHeight / mc.displayHeight - 1.0F;
            move.to(mouseX - offsetX, mouseY - offsetY);
        } else if (pressPending) {
            float startX = pressX * screenWidth / mc.displayWidth;
            float startY = screenHeight - pressY * screenHeight / mc.displayHeight - 1.0F;
            if (startX >= x && startX < x + width && startY >= y && startY < y + height
                    && claim(widget, mc.currentScreen)) {
                offsetX = startX - x;
                offsetY = startY - y;
            }
        }
    }

    /** Claims a press for a control with its own GUI event hit testing. */
    public static boolean claim(Object widget, GuiScreen currentScreen) {
        if (!pressPending || owner != null || screen != currentScreen) return false;
        owner = widget;
        pressPending = false;
        return true;
    }

    public static boolean owns(Object widget) {
        return owner == widget && screen == Minecraft.getMinecraft().currentScreen && Mouse.isButtonDown(0);
    }

    public static void release(Object widget) {
        if (owner == widget) owner = null;
    }

    private static void clear() {
        screen = null;
        owner = null;
        pressPending = false;
    }

    @FunctionalInterface
    public interface Move {
        void to(float x, float y);
    }
}
