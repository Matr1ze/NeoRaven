package xyz.daikirai.gui.onyx.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.util.ResourceLocation;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.render.WatermarkModule;

/** Top-left player or client identity with a shared set of live metrics. */
public final class InfoBar {

    private static final float MARGIN = 10.0F;
    private static final float HEIGHT = 22.0F;
    private static final float PADDING = 8.0F;
    private static final float HEAD = 12.0F;
    private static final float CLIENT_ICON = 14.0F;
    private static final float CLIENT_RADIUS = 6.0F;
    private static final float ICON = 13.0F;
    private static final float GAP = 10.0F;
    private static final float ICON_GAP = 4.0F;
    private static final float MAX_SERVER = 90.0F;
    /** Same frosted recipe as the keybind card: the surface tint covers 58% of the blurred scene. */
    private static final float FROST_COVERAGE = 0.58F;

    private static final String FPS_ICON = "\ue9e4";
    private static final String SERVER_ICON = "\ue875";
    private static final String PING_ICON = "\ue640";

    private final UI ui = new UI();
    private final Anim visible = new Anim(0.0F);
    private long lastFrame;
    private float lastX;
    private float lastY;
    private float lastWidth;
    private float lastHeight;

    private final HudTransition transition = new HudTransition();

    public void render(WatermarkModule module) {
        if (module != null) transition.render(module.isEnabled() && module.infoPanel(), () -> drawHud(module));
    }

    private void drawHud(WatermarkModule module) {
        float delta = tick();
        visible.to(1.0F, 200.0F, Ease.EMPHASIZED_DECELERATE);
        visible.update(delta);
        float fade = visible.value();
        if (fade <= 0.01F) {
            return;
        }

        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.theWorld == null || mc.getSession() == null) {
            return;
        }
        boolean client = module.clientInfoStyle();
        String name = client ? WatermarkModule.DEFAULT_ISLAND_TEXT : mc.getSession().getUsername();
        float identitySize = client ? CLIENT_ICON : HEAD;
        int fps = Minecraft.getDebugFPS();
        String server = mc.getCurrentServerData() == null ? "Singleplayer" : mc.getCurrentServerData().serverIP;
        int ping = 0;
        if (mc.getNetHandler() != null) {
            NetworkPlayerInfo info = mc.getNetHandler().getPlayerInfo(mc.thePlayer.getUniqueID());
            if (info != null) {
                ping = info.getResponseTime();
            }
        }
        String fpsText = fps + " fps";
        String pingText = ping + " ms";
        server = ui.truncate(Typeface.BODY_MEDIUM, server == null ? "Singleplayer" : server, MAX_SERVER);

        float width = PADDING + identitySize + 6.0F + Typeface.BODY_MEDIUM.width(name);
        if (module.infoFps()) {
            width += GAP + ICON + ICON_GAP + Typeface.BODY_MEDIUM.width(fpsText);
        }
        if (module.infoServer()) {
            width += GAP + ICON + ICON_GAP + Typeface.BODY_MEDIUM.width(server);
        }
        if (module.infoPing()) {
            width += GAP + ICON + ICON_GAP + Typeface.BODY_MEDIUM.width(pingText);
        }
        width += PADDING;

        this.lastX = MARGIN;
        this.lastY = MARGIN + (1.0F - fade) * 4.0F;
        this.lastWidth = width;
        this.lastHeight = HEIGHT;

        Scheme scheme = Theme.scheme();
        boolean frosted = Theme.frost() && module.frosted();
        try {
            if (frosted && fade > 0.01F) {
                Blur.prepare();
            }
            ui.begin();
            ui.alphaPush(fade);
            float radius = client ? CLIENT_RADIUS : HEIGHT / 2.0F;
            ui.shadow(lastX, lastY, width, HEIGHT, radius, 2);
            int surface = scheme.surfaceContainerHigh;
            if (!ui.softHudBackdrop(lastX, lastY, width, HEIGHT, radius, surface)
                    && !(frosted && (ui.hudRainGlass(lastX, lastY, width, HEIGHT, radius, surface, FROST_COVERAGE)
                    || ui.hudDispersion(lastX, lastY, width, HEIGHT, radius, surface)))) {
                int backing = Material.withAlpha(surface, frosted ? 0.90F : 0.97F);
                ui.hudFrostOverBacking(lastX, lastY, width, HEIGHT, radius, surface, backing, frosted, FROST_COVERAGE);
            }
            // Borderless surface, matching the rest of the ported HUD.

            float centerY = lastY + HEIGHT / 2.0F;
            float cursor = lastX + PADDING;

            if (client) {
                if (Island.prepareLogo()) {
                    ui.image(Island.logoResource(), cursor, centerY - CLIENT_ICON / 2.0F,
                            CLIENT_ICON, CLIENT_ICON, 0, 0, 1, 1, scheme.primary);
                } else {
                    ui.text(Typeface.BODY_MEDIUM, "N", cursor + CLIENT_ICON / 2.0F, centerY,
                            scheme.primary, UI.ALIGN_CENTER);
                }
            } else {
                ResourceLocation skin = mc.thePlayer.getLocationSkin();
                ui.imageNearest(skin, cursor, centerY - HEAD / 2.0F, HEAD, HEAD,
                        8.0F / 64.0F, 8.0F / 64.0F, 16.0F / 64.0F, 16.0F / 64.0F, 0xFFFFFFFF);
            }
            cursor += identitySize + 6.0F;

            ui.text(Typeface.BODY_MEDIUM, name, cursor, centerY,
                    Theme.hudText(scheme.primary, scheme.onSurface), UI.ALIGN_LEFT);
            cursor += Typeface.BODY_MEDIUM.width(name);

            if (module.infoFps()) {
                cursor += GAP;
                ui.icon(FPS_ICON, cursor + ICON / 2.0F, centerY, ICON,
                        Theme.hudText(scheme.primary, scheme.onSurfaceVariant));
                cursor += ICON + ICON_GAP;
                ui.text(Typeface.BODY_MEDIUM, fpsText, cursor, centerY,
                        Theme.hudText(scheme.primary, scheme.onSurface), UI.ALIGN_LEFT);
                cursor += Typeface.BODY_MEDIUM.width(fpsText);
            }
            if (module.infoServer()) {
                cursor += GAP;
                ui.icon(SERVER_ICON, cursor + ICON / 2.0F, centerY, ICON,
                        Theme.hudText(scheme.primary, scheme.onSurfaceVariant));
                cursor += ICON + ICON_GAP;
                ui.text(Typeface.BODY_MEDIUM, server, cursor, centerY,
                        Theme.hudText(scheme.primary, scheme.onSurface), UI.ALIGN_LEFT);
                cursor += Typeface.BODY_MEDIUM.width(server);
            }
            if (module.infoPing()) {
                cursor += GAP;
                ui.icon(PING_ICON, cursor + ICON / 2.0F, centerY, ICON,
                        Theme.hudText(scheme.primary, scheme.onSurfaceVariant));
                cursor += ICON + ICON_GAP;
                ui.text(Typeface.BODY_MEDIUM, pingText, cursor, centerY,
                        Theme.hudText(scheme.primary, scheme.onSurface), UI.ALIGN_LEFT);
            }
            ui.alphaPop();
        } finally {
            ui.end();
            restoreHudState();
        }
    }

    public boolean inside(float mouseX, float mouseY) {
        return mouseX >= lastX && mouseX < lastX + lastWidth && mouseY >= lastY && mouseY < lastY + lastHeight;
    }

    public float left() {
        return lastX;
    }

    public float top() {
        return lastY;
    }

    public float width() {
        return lastWidth;
    }

    public float height() {
        return lastHeight;
    }

    public void reset() {
        visible.set(0.0F);
        lastFrame = 0L;
    }

    private float tick() {
        long now = System.nanoTime();
        float delta = lastFrame == 0L ? 16.0F : Math.min((now - lastFrame) / 1000000.0F, 100.0F);
        lastFrame = now;
        return delta;
    }

    private static void restoreHudState() {
        net.minecraft.client.renderer.GlStateManager.enableTexture2D();
        net.minecraft.client.renderer.GlStateManager.enableBlend();
        net.minecraft.client.renderer.GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        net.minecraft.client.renderer.GlStateManager.disableDepth();
        net.minecraft.client.renderer.GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
