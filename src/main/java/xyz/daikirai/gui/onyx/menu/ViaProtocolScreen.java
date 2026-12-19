package xyz.daikirai.gui.onyx.menu;

import static xyz.daikirai.client.UiLanguage.format;
import static xyz.daikirai.client.UiLanguage.text;

import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiScreen;
import xyz.daikirai.gui.onyx.Icons;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.via.ViaCompatibility;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Protocol selection uses the same list, theme and controls as the world and server screens. */
public final class ViaProtocolScreen extends AndroidListScreen {
    private final List<ProtocolVersion> versions = new ArrayList<ProtocolVersion>();
    private String error;

    public ViaProtocolScreen(GuiScreen parent) {
        super(parent);
    }

    @Override
    public void initGui() {
        // GuiScreen reinitializes on a window resize. Keep an unapplied choice across that resize.
        ProtocolVersion pending = selectedVersion();
        String pendingError = error;
        super.initGui();
        if (pending != null && versions.contains(pending)) {
            selected = versions.indexOf(pending);
        }
        error = pendingError;
        filter(false);
        showRow(selected);
    }

    @Override
    protected void onShown() {
        versions.clear();
        versions.addAll(ViaCompatibility.versions());
        selected = versions.indexOf(ViaCompatibility.target());
    }

    @Override
    protected String title() {
        return "Server protocol";
    }

    @Override
    protected String doneLabel() {
        return "Cancel";
    }

    @Override
    protected GuiScreen parentOrTitle() {
        // The vanilla/Onyx protocol button opens from this world-independent server list.
        if (parent instanceof GuiMultiplayer && mc.theWorld == null) return parent;
        return super.parentOrTitle();
    }

    @Override
    protected String caption() {
        String caption = error != null ? text(error)
                : text("Current") + ": " + ViaCompatibility.name(ViaCompatibility.target())
                + "  \u00b7  " + format("%d versions - pick one, then Apply", versions.size());
        return ui.truncate(Typeface.CAPTION, caption, cardWidth() - 16);
    }

    @Override protected String searchHint() { return "Search versions"; }
    @Override protected String emptyIcon() { return "\ue640"; }
    @Override protected String searchText(int index) { return rowName(index); }

    @Override
    public int rowCount() {
        return versions.size();
    }

    @Override
    protected float rowHeight() {
        return 48.0F;
    }

    @Override
    protected void drawRow(int index, float x, float y, float width, float height) {
        ProtocolVersion version = versions.get(index);
        boolean active = selected == index;
        boolean current = version.equalTo(ViaCompatibility.target());
        int ink = active ? AndroidWallpaper.onPrimaryContainer() : AndroidWallpaper.ink();
        int softInk = active ? Material.withAlpha(ink, 0.7F) : AndroidWallpaper.faintInk();
        float cy = y + height / 2.0F;

        ui.circle(x + 18.0F, cy, 16.0F,
                active ? Material.withAlpha(ink, 0.14F) : AndroidWallpaper.surfaceHigh());
        ui.icon(active ? Icons.CHECK : "\ue640", x + 18.0F, cy, 18.0F,
                active ? ink : AndroidWallpaper.onSurfaceVariant());
        ui.text(Typeface.BODY_MEDIUM, ViaCompatibility.name(version), x + 48.0F, y + 17.0F,
                ink, UI.ALIGN_LEFT);
        ui.text(Typeface.CAPTION, text(version.equalTo(ProtocolVersion.v1_8)
                        ? "Native - no translation" : "Connect using this version"),
                x + 48.0F, y + 33.0F, softInk, UI.ALIGN_LEFT);

        if (current) {
            String label = text("Current");
            float badgeWidth = Typeface.CAPTION.width(label) + 20.0F;
            float badgeX = x + width - badgeWidth;
            ui.rounded(badgeX, cy - 10.0F, badgeWidth, 20.0F, 10.0F,
                    active ? Material.withAlpha(ink, 0.12F) : AndroidWallpaper.primaryContainer());
            ui.text(Typeface.CAPTION, label, badgeX + badgeWidth / 2.0F, cy,
                    active ? ink : AndroidWallpaper.onPrimaryContainer(), UI.ALIGN_CENTER);
        }
    }

    @Override
    protected void buildActions(List<Action> actions) {
        actions.add(new Action(Tone.PRIMARY, Icons.CHECK, "Apply", this::apply, canApply()));
    }

    @Override
    protected void activate(int index) {
        if (index < 0 || index >= versions.size()) return;
        selected = index;
        apply();
    }

    private ProtocolVersion selectedVersion() {
        return selected >= 0 && selected < versions.size() ? versions.get(selected) : null;
    }

    private boolean canApply() {
        ProtocolVersion version = selectedVersion();
        return version != null && !version.equalTo(ViaCompatibility.target());
    }

    private void apply() {
        if (!canApply()) return;
        try {
            ViaCompatibility.select(selectedVersion());
            close();
        } catch (IOException failure) {
            error = "Couldn't save the protocol selection";
        }
    }

    public String selectedName() {
        ProtocolVersion version = selectedVersion();
        return version == null ? null : ViaCompatibility.name(version);
    }

    public String targetName() {
        return ViaCompatibility.name(ViaCompatibility.target());
    }

    public boolean canApplyPublic() {
        return canApply();
    }

    public String rowName(int index) {
        return index >= 0 && index < versions.size() ? ViaCompatibility.name(versions.get(index)) : null;
    }

    public float[] applyCenter() {
        return actionCenter("Apply");
    }

    public float scale() {
        return scale;
    }

    public float originX() {
        return ox;
    }

    public float originY() {
        return oy;
    }

    public void clickDesign(int screenX, int screenY) {
        mouseClicked(screenX, screenY, 0);
    }

    public void pressKey(int keyCode) {
        keyTyped('\0', keyCode);
    }
}
