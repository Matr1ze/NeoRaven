package xyz.daikirai.gui.onyx.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.RenderDispatcher;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.M3ShapeMorphProgress;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.RenderUtils;

import java.lang.ref.WeakReference;

public final class ScaffoldBlockHud {
    private static final float WIDTH = 176.0F;
    private static final float HEIGHT = 76.0F;
    private static final float CORNER = 24.0F;
    private static final float MARGIN = 6.0F;
    private static final float HOTBAR_CLEARANCE = 44.0F;
    private static final float RING_X = 46.0F;
    private static final float RING_DEGREES_PER_MS = 360.0F / 24_000.0F;
    private static final float TEXT_X = 88.0F;
    private static final Typeface.Style TITLE = Typeface.custom(9.0F, 13.0F, 17.0F, true);

    private final UI ui = new UI();
    private final Anim sweep = new Anim(0.0F);
    private M3ShapeMorphProgress ring;
    private WeakReference<EntityPlayerSP> player = new WeakReference<>(null);
    private int capacity;
    private long lastFrame;
    private float ringRotation;
    private boolean dragging, mouseHeld;
    private float left, top, offsetX, offsetY;

    public static String classicLabel(int blocks) {
        if (blocks <= 5) return "§c" + blocks + "§f blocks";
        if (blocks <= 15) return "§6" + blocks + "§f blocks";
        if (blocks <= 25) return "§e" + blocks + "§f blocks";
        return blocks + " blocks";
    }

    public static void drawClassic(Minecraft mc, String label, int alpha) {
        float x = RenderUtils.scaledWidth / 2.0F + 11.0F;
        float y = RenderUtils.scaledHeight / 2.0F - 3.0F;
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        mc.fontRendererObj.drawString(label, x, y, RenderUtils.withAlpha(-1, RenderUtils.clampAlpha(alpha)), true);
        GlStateManager.disableBlend();
    }

    public void start(EntityPlayerSP player, int blocks) {
        this.player = new WeakReference<>(player);
        capacity = blocks;
        sweep.set(blocks > 0 ? 1.0F : 0.0F);
        lastFrame = 0L;
        ringRotation = 0.0F;
        dragging = false;
    }

    public void render(Minecraft mc, int blocks, float requestedScale, float reveal,
                       ColorSetting color, SliderSetting positionX, SliderSetting positionY, boolean visible) {
        if (mc.thePlayer != player.get()) start(mc.thePlayer, blocks);
        capacity = Math.max(capacity, blocks);
        float remaining = capacity > 0 ? blocks / (float) capacity : 0.0F;
        long now = System.nanoTime();
        float delta = lastFrame == 0L ? 16.0F : Math.min((now - lastFrame) / 1_000_000.0F, 160.0F);
        lastFrame = now;
        sweep.to(remaining, 170.0F, Ease.EMPHASIZED_DECELERATE);
        sweep.update(delta);
        ringRotation = (ringRotation + delta * RING_DEGREES_PER_MS) % 360.0F;

        ScaledResolution screen = new ScaledResolution(mc);
        float centerY = screen.getScaledHeight() / 2.0F;
        float bottom = screen.getScaledHeight() - HOTBAR_CLEARANCE;
        float scale = Math.min(requestedScale, Math.min((screen.getScaledWidth() - 2 * MARGIN) / WIDTH,
                (bottom - centerY - 8.0F) / HEIGHT));
        if (scale <= 0.0F) return;
        float width = WIDTH * scale;
        float height = HEIGHT * scale;
        float travelX = Math.max(0.0F, screen.getScaledWidth() - width - 2 * MARGIN);
        float travelY = Math.max(0.0F, bottom - height - MARGIN);
        left = place(positionX, travelX);
        top = positionY.getInput() < 0.0D ? Math.min(centerY + 22.0F, bottom - height) : place(positionY, travelY);
        handleDrag(mc, screen, width, height, travelX, travelY, positionX, positionY, visible);
        ClickGuiModule.sync();
        Scheme scheme = Theme.scheme();
        int primary = color.color();
        int secondary = Material.withAlpha(primary, 0.78F);
        if (ring == null) ring = new M3ShapeMorphProgress();

        GlStateManager.pushMatrix();
        try {
            mc.entityRenderer.setupOverlayRendering();
            if (Theme.frost()) Blur.prepare();
            ui.begin();
            ui.push();
            ui.translate(left, top);
            ui.scale(scale, 0.0F, 0.0F);
            ui.shadow(0, 0, WIDTH, HEIGHT, CORNER, 3);
            ui.hudBackground(0, 0, WIDTH, HEIGHT, CORNER, scheme.surfaceContainerHigh, true, 0.64F);
            ui.push();
            try {
                ui.translate(RING_X, HEIGHT / 2.0F);
                GlStateManager.rotate(ringRotation, 0.0F, 0.0F, 1.0F);
                ring.drawSoftBurst(ui, 0.0F, 0.0F, 43.0F, primary, sweep.value(), reveal);
            } finally {
                ui.pop();
            }
            ui.text(TITLE, Integer.toString(blocks), RING_X, HEIGHT / 2.0F, primary, UI.ALIGN_CENTER);
            ui.text(TITLE, "Blocks", TEXT_X, 21.0F, primary, UI.ALIGN_LEFT);
            ui.text(Typeface.BODY_MEDIUM, RenderDispatcher.bps(mc.thePlayer, 1) + " BPS",
                    TEXT_X, 38.0F, secondary, UI.ALIGN_LEFT);
            ui.text(Typeface.CAPTION, Math.round(remaining * 100.0F) + "% remaining",
                    TEXT_X, 57.0F, secondary, UI.ALIGN_LEFT);
            ui.pop();
        } finally {
            ui.end();
            GlStateManager.popMatrix();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            GlStateManager.disableDepth();
        }
    }

    private void handleDrag(Minecraft mc, ScaledResolution screen, float width, float height,
                            float travelX, float travelY, SliderSetting positionX, SliderSetting positionY,
                            boolean visible) {
        boolean down = Mouse.isButtonDown(0);
        boolean pressed = down && !mouseHeld;
        mouseHeld = down;
        if (!visible || !(mc.currentScreen instanceof GuiChat) || !down) {
            dragging = false;
            return;
        }

        float x = Mouse.getX() * screen.getScaledWidth() / (float) mc.displayWidth;
        float y = screen.getScaledHeight() - Mouse.getY() * screen.getScaledHeight() / (float) mc.displayHeight - 1.0F;
        if (pressed && x >= left && x < left + width && y >= top && y < top + height) {
            dragging = true;
            offsetX = x - left;
            offsetY = y - top;
        } else if (dragging) {
            float nextX = x - offsetX;
            float nextY = y - offsetY;
            if (travelX > 0.0F && Math.abs(nextX - left) > 0.01F) {
                positionX.setValue((nextX - MARGIN) / travelX * 100.0F);
                left = place(positionX, travelX);
            }
            if (travelY > 0.0F && Math.abs(nextY - top) > 0.01F) {
                positionY.setValue(Math.max(0.0F, (nextY - MARGIN) / travelY * 100.0F));
                top = place(positionY, travelY);
            }
        }
    }

    private static float place(SliderSetting position, float travel) {
        return MARGIN + travel * Material.clamp((float) position.getInput(), 0.0F, 100.0F) / 100.0F;
    }
}
