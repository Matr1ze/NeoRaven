package xyz.daikirai.gui.onyx.menu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.I18n;
import xyz.daikirai.gui.onyx.LoadingOverlay;
import xyz.daikirai.gui.onyx.Text;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.UI;

import java.util.List;
import java.util.Objects;

/** The same card motion is sampled forward on join and backward when returning to the list. */
final class ServerCardTransition {

    private static final float DURATION_MS = 280.0F;
    private static final float ROW_CONTENT_INSET = 16.0F;

    final ServerData server;
    private final String address;
    private final int originalRow;
    private final float originalScroll;
    private final Anim playhead = new Anim(0.0F);
    private final ServerCardFrame frame = new ServerCardFrame();
    private boolean firstFrame = true;
    private boolean returningFromConnection;

    ServerCardTransition(ServerData server, int row, float scroll) {
        this.server = server;
        this.address = Text.strip(server.serverIP == null ? server.serverName : server.serverIP);
        this.originalRow = row;
        this.originalScroll = scroll;
        playhead.to(1.0F, DURATION_MS, Ease.LINEAR);
    }

    int findRow(List<ServerData> entries) {
        if (originalRow < entries.size() && matches(entries.get(originalRow))) {
            return originalRow;
        }
        for (int i = 0; i < entries.size(); i++) {
            if (matches(entries.get(i))) {
                return i;
            }
        }
        return -1;
    }

    private boolean matches(ServerData entry) {
        return Objects.equals(server.serverIP, entry.serverIP)
                && Objects.equals(server.serverName, entry.serverName);
    }

    float scrollFor(int row, float rowHeight) {
        return originalScroll + (row - originalRow) * rowHeight;
    }

    boolean opening() {
        return playhead.target() == 1.0F;
    }

    boolean finished() {
        return playhead.isDone();
    }

    void reverse() {
        playhead.to(0.0F, DURATION_MS * playhead.value(), Ease.LINEAR);
        firstFrame = true;
    }

    void returnFromConnection(Minecraft mc) {
        returningFromConnection = true;
        frame.capturePrevious(mc);
        reverse();
    }

    void releaseFrame() {
        frame.release();
    }

    void advance(float deltaMs) {
        if (firstFrame) {
            firstFrame = false;
            return;
        }
        playhead.update(Math.min(deltaMs, 65.0F));
    }

    void draw(AndroidMultiplayerScreen list, int row) {
        float t = playhead.value();
        float expand = Ease.STANDARD.get(t);
        float frameOpacity = Ease.STANDARD.get(t / 0.55F);

        float scale = list.scale;
        float rowY = list.rowTop(row);
        float visibleTop = Math.max(rowY + 2.0F, list.cardY());
        float visibleBottom = Math.min(rowY + list.rowHeight() - 2.0F, list.cardY() + list.cardHeight());
        float startLeft = (list.ox + list.cardX() + 4.0F) * scale;
        float startRight = (list.ox + list.cardX() + list.cardWidth() - 4.0F) * scale;
        float startTop = (list.oy + visibleTop) * scale;
        float startBottom = (list.oy + visibleBottom) * scale;
        float left = lerp(startLeft, 0.0F, expand);
        float top = lerp(startTop, 0.0F, expand);
        float width = lerp(startRight, list.width, expand) - left;
        float height = lerp(startBottom, list.height, expand) - top;
        float radius = 18.0F * scale * (1.0F - expand);

        String title = null;
        if (!returningFromConnection) {
            title = I18n.format("connect.connecting");
            frame.renderConnection(Minecraft.getMinecraft(), list.width, list.height, title, address);
        }

        UI ui = list.ui;
        ui.begin();
        try {
            ui.rect(0.0F, 0.0F, list.width, list.height, Theme.scrim(0.28F * expand));
            ui.rounded(left, top, width, height, radius, AndroidWallpaper.primaryContainer());
            if (frameOpacity < 1.0F) {
                float zoom = scale * lerp(1.0F, 1.13F, expand);
                ui.scissorPush(left, top, width, height);
                ui.push();
                ui.translate(left + ROW_CONTENT_INSET * zoom, top + (rowY - visibleTop) * zoom);
                ui.scale(zoom, 0.0F, 0.0F);
                list.drawRow(row, 0.0F, 0.0F, width / zoom - 2.0F * ROW_CONTENT_INSET, list.rowHeight());
                ui.pop();
                ui.scissorPop();
            }
            if (frameOpacity > 0.0F) {
                ui.alphaPush(frameOpacity);
                if (!frame.draw(ui, left, top, width, height, radius) && title != null) {
                    drawConnectionDirectly(list, left, top, width, height, title);
                }
                ui.alphaPop();
            }
            ui.outline(left, top, width, height, radius, 0.75F,
                    Material.withAlpha(AndroidWallpaper.primary(), 1.2F * expand * (1.0F - expand)));
        } finally {
            ui.end();
        }
    }

    /** When framebuffer rendering is disabled, paint the same screen in the card's coordinates. */
    private void drawConnectionDirectly(AndroidMultiplayerScreen list, float x, float y,
                                        float width, float height, String title) {
        UI ui = list.ui;
        float scale = Math.min(width / list.width, height / list.height);
        ui.scissorPush(x, y, width, height);
        ui.push();
        ui.translate(x + (width - list.width * scale) / 2.0F, y + (height - list.height * scale) / 2.0F);
        ui.scale(scale, 0.0F, 0.0F);
        LoadingOverlay.drawConnecting(ui, list.width, list.height, title, address, -1, -1);
        ui.pop();
        ui.scissorPop();
    }

    private static float lerp(float start, float end, float amount) {
        return start + (end - start) * amount;
    }
}
