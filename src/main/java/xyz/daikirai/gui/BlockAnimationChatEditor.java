package xyz.daikirai.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.hud.ChatHudDrag;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.render.BlockAnimationModule;
import xyz.daikirai.module.setting.SliderSetting;

import java.util.Locale;

/** Edits the first-person item transform over the normal chat screen. */
public final class BlockAnimationChatEditor {
    private static final float MARGIN = 14.0F;
    private static final float CHAT_MARGIN = 24.0F;
    private static final float HIT_RADIUS = 9.0F;
    private static final double SCALE_PER_SCROLL = 0.05D;

    private final Minecraft mc = Minecraft.getMinecraft();
    private UI ui;
    private GuiScreen dragScreen;
    private float pressX, pressY;
    private double originalX, originalY;

    private static boolean inChat(Minecraft mc) {
        return mc.currentScreen instanceof GuiChat && mc.theWorld != null && mc.thePlayer != null
                && mc.gameSettings.thirdPersonView == 0 && !mc.thePlayer.isSpectator();
    }

    public static boolean previewsSword(Minecraft mc, ItemStack stack) {
        return inChat(mc) && BlockAnimationModule.active() != null && stack != null
                && stack.getItem() instanceof ItemSword && stack.getItemUseAction() == EnumAction.BLOCK;
    }

    @SubscribeEvent
    public void onScreenChanged(GuiOpenEvent event) {
        if (event.gui != dragScreen) dragScreen = null;
    }

    @SubscribeEvent
    public void draw(GuiScreenEvent.DrawScreenEvent.Post event) {
        BlockAnimationModule module = editorModule(event.gui);
        if (module == null) return;

        Handle handle = new Handle(event.gui, module);
        boolean active = ChatHudDrag.owns(this) || handle.contains(event.mouseX, event.mouseY);
        Scheme scheme = Theme.scheme();
        if (ui == null) ui = new UI();
        ui.begin();
        try {
            ui.circle(handle.x, handle.y, 6.5F, scheme.onSurface);
            ui.circle(handle.x, handle.y, 5.0F, active ? scheme.primary : scheme.primaryContainer);

            if (active) {
                String label = UiLanguage.text("Drag to move  ·  Scroll to resize")
                        + String.format(Locale.ROOT, "  %.2f×", module.scale());
                float width = Typeface.LABEL.width(label) + 12.0F;
                float x = Math.max(3.0F, Math.min(handle.x - width / 2.0F, event.gui.width - width - 3.0F));
                float y = Math.max(2.0F, handle.y - 27.0F);
                ui.rounded(x, y, width, 16.0F, 8.0F, scheme.surfaceContainerHigh);
                ui.text(Typeface.LABEL, label, x + width / 2.0F, y + 8.0F, scheme.onSurface, UI.ALIGN_CENTER);
            }
        } finally {
            ui.end();
        }
    }

    @SubscribeEvent
    public void mouse(GuiScreenEvent.MouseInputEvent.Pre event) {
        float x = Mouse.getEventX() * event.gui.width / (float) mc.displayWidth;
        float y = event.gui.height - Mouse.getEventY() * event.gui.height / (float) mc.displayHeight - 1.0F;
        if (mouseInput(event.gui, Mouse.getEventButton(), Mouse.getEventButtonState(), Mouse.isButtonDown(0),
                Mouse.getEventDWheel(), x, y)) {
            event.setCanceled(true);
        }
    }

    boolean mouseInput(GuiScreen screen, int button, boolean down, boolean leftDown, int wheel, float x, float y) {
        BlockAnimationModule module = editorModule(screen);
        if (module == null) {
            dragScreen = null;
            return false;
        }
        Handle handle = new Handle(screen, module);
        if (wheel != 0) {
            if (!handle.contains(x, y)) return false;
            module.itemScale.setValue(module.itemScale.getInput() + Math.copySign(SCALE_PER_SCROLL, wheel));
            return true;
        }

        if (button == 0 && down) {
            dragScreen = null;
            if (!handle.contains(x, y) || !ChatHudDrag.claim(this, screen)) return false;
            dragScreen = screen;
            pressX = x;
            pressY = y;
            originalX = module.posX.getInput();
            originalY = module.posY.getInput();
            return true;
        }
        if (dragScreen != screen) return false;
        if (button == 0 || button < 0 && !leftDown) {
            dragScreen = null;
            return button == 0;
        }
        if (button >= 0 || !ChatHudDrag.owns(this)) return false;

        float dx = x - pressX;
        float dy = y - pressY;
        module.posX.setValue(originalX + dx / handle.travelX * range(module.posX));
        module.posY.setValue(originalY - dy / handle.travelY * range(module.posY));
        return true;
    }

    private BlockAnimationModule editorModule(GuiScreen screen) {
        return screen == mc.currentScreen && inChat(mc) ? BlockAnimationModule.active() : null;
    }

    private static double range(SliderSetting setting) {
        return setting.getMax() - setting.getMin();
    }

    private static float fraction(SliderSetting setting) {
        double fraction = (setting.getInput() - setting.getMin()) / range(setting);
        return (float) Math.max(0.0, Math.min(1.0, fraction));
    }

    private static final class Handle {
        final float travelX, travelY;
        final float x, y;

        Handle(GuiScreen screen, BlockAnimationModule module) {
            travelX = Math.max(1.0F, screen.width - 2 * MARGIN);
            travelY = Math.max(1.0F, screen.height - MARGIN - CHAT_MARGIN);
            x = MARGIN + travelX * fraction(module.posX);
            y = MARGIN + travelY * (1.0F - fraction(module.posY));
        }

        boolean contains(float mouseX, float mouseY) {
            float dx = mouseX - x;
            float dy = mouseY - y;
            return dx * dx + dy * dy <= HIT_RADIUS * HIT_RADIUS;
        }
    }
}
