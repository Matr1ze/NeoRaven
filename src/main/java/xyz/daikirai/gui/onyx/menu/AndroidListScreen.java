package xyz.daikirai.gui.onyx.menu;

import static xyz.daikirai.client.UiLanguage.text;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.render.Spring;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;

import java.util.ArrayList;
import java.util.List;

/** Centered list with stable source indices for filtering, actions and connection transitions. */
public abstract class AndroidListScreen extends GuiScreen {

    private final M3Page page = new M3Page();
    private final List<Integer> visible = new ArrayList<>();
    private final Spring[] actionHover = new Spring[8];
    private int sourceSize = -1;

    protected final GuiScreen parent;
    protected final UI ui = new UI();
    private final MenuMotion motion;
    private final Spring opening = new Spring(0.0F);
    private final Spring scrollSpring = new Spring(0.0F);
    private final List<Spring> hover = new ArrayList<>();
    private final List<Spring> selection = new ArrayList<>();
    private final List<Action> actions = new ArrayList<Action>();

    protected float scale = 1.0F;
    protected float ox;
    protected float oy;
    protected float mx;
    protected float my;
    protected float dt;
    protected float scrollTarget;
    protected int selected = -1;
    protected boolean busy;

    private long lastFrame;
    private long lastClickAt;
    private int lastClickRow = -1;

    private float cardX;
    private float cardY;
    private float cardWidth;
    private float cardHeight;
    private String confirmTitle;
    private String confirmMessage;
    private String confirmLabel;
    private Runnable confirmAction;

    protected AndroidListScreen(GuiScreen parent) {
        this(parent, null);
    }

    AndroidListScreen(GuiScreen parent, MenuMotion.App app) {
        motion = app != null && minecraft().theWorld == null ? new MenuMotion(parent, app) : null;
        this.parent = parent;
        for (int i = 0; i < actionHover.length; i++) actionHover[i] = new Spring(0);
    }

    private static final float BUTTON_HEIGHT = 38, BUTTON_GAP = 6;
    private float panelTop, panelBottom, searchX;
    private boolean behindDialog;

    protected enum Tone { PRIMARY, NORMAL, DELETE }

    protected static final class Action {
        final String label, icon;
        final Tone tone;
        final Runnable run;
        final boolean enabled;
        float x, y, width;

        Action(Tone tone, String icon, String label, Runnable run, boolean enabled) {
            this.tone = tone;
            this.icon = icon;
            this.label = label;
            this.run = run;
            this.enabled = enabled;
        }

        boolean hit(float mx, float my) {
            return enabled && point(mx, my, x, y, width, BUTTON_HEIGHT);
        }
    }

    protected abstract String searchHint();
    protected abstract String searchText(int index);
    protected abstract String emptyIcon();

    protected abstract String title();

    /** Pickers can cancel a pending selection using the same header button. */
    protected String doneLabel() {
        return "Done";
    }

    /** Small line under the title, e.g. "4 worlds". */
    protected abstract String caption();

    protected abstract int rowCount();

    protected abstract float rowHeight();

    /** Draws one row's content; the base has already painted selection / hover. */
    protected abstract void drawRow(int index, float x, float y, float width, float height);

    /** Double click / Enter on a row. */
    protected abstract void activate(int index);

    /** Rebuilds the footer actions; called every frame before drawing. */
    protected abstract void buildActions(List<Action> actions);

    /** Called when the screen is shown, after the layout exists. */
    protected void onShown() {
    }

    /** Centred message when there is nothing to list. */
    protected String emptyText() {
        return "";
    }

    /**
     * Leaves this screen without ever landing on a screen that needs a world that is no longer
     * there.
     *
     * <p>The parent is whatever was showing when the list was opened. That can be the disconnect
     * screen, another list, or the pause menu - and after a disconnect the pause menu is a trap:
     * its "Save and Quit" dereferences {@code mc.theWorld}, which is already null, so the client
     * crashes when the button is pressed. Anything that is not a plain title screen is therefore
     * replaced by the title screen once the world is gone.</p>
     */
    protected void close() {
        if (motion == null) mc.displayGuiScreen(parentOrTitle());
        else motion.close(() -> mc.displayGuiScreen(parentOrTitle()));
    }

    /** The screen ESC / Done should return to. Never null, never world-dependent. */
    protected GuiScreen parentOrTitle() {
        GuiScreen target = parent;
        if (target == null || (AndroidScreens.needsWorld(target) && mc.theWorld == null)) {
            // In a world the pause menu is the safe way back; the title screen would strand the
            // client with a world still loaded.
            target = mc.theWorld != null
                    ? new net.minecraft.client.gui.GuiIngameMenu()
                    : new net.minecraft.client.gui.GuiMainMenu();
        }
        return target;
    }

    // ------------------------------------------------------------------ //
    // Lifecycle
    // ------------------------------------------------------------------ //

    @Override
    public void initGui() {
        boolean resume = behindDialog;
        behindDialog = false;
        int previous = selected;
        String key = resume && previous >= 0 && previous < rowCount() ? searchText(previous) : null;
        float previousScroll = scrollTarget;
        layout();
        busy = false;
        selected = -1;
        scrollTarget = 0.0F;
        lastFrame = 0L;
        lastClickRow = -1;
        opening.set(resume || motion != null ? 1 : 0);
        opening.target(1.0F);
        sourceSize = -1;
        Keyboard.enableRepeatEvents(true);
        onShown();
        if (resume && !busy) {
            // A reload may have reordered or removed the entry while the dialog was open.
            if (key != null && previous < rowCount() && key.equals(searchText(previous))) {
                selected = previous;
            } else if (key != null) {
                for (int i = 0; i < rowCount(); i++) {
                    if (key.equals(searchText(i))) {
                        selected = i;
                        previousScroll += (i - previous) * rowHeight();
                        break;
                    }
                }
            }
            scrollTarget = previousScroll;
        }
        filter(false);
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    private void layout() {
        page.layout(width, height);
        scale = page.scale;
        boolean picker = parent instanceof AndroidListScreen;
        cardWidth = Math.min(page.width - 56, picker ? 512 : 624);
        cardX = (page.width - cardWidth) / 2;
        panelTop = picker ? 54 : 12;
        panelBottom = page.height - panelTop;
        cardY = panelTop + 66;
        float searchWidth = picker ? 178 : 244;
        searchX = cardX + cardWidth - 90 - searchWidth;
        page.searchBounds(searchX, panelTop + 11, searchWidth);
        refreshActions();
    }

    /** Start one UI pass after the parent has finished its own GL transforms and clipping. */
    static void beginLayer(UI ui, GuiScreen parent, int w, int h, int x, int y, float ticks) {
        if (parent instanceof AndroidListScreen) {
            ((AndroidListScreen) parent).drawBehind(w, h, x, y, ticks);
            ui.begin();
            ui.rect(0, 0, w, h, 0x55000000);
        } else {
            ui.begin();
            M3Page.wallpaper(ui, x, y, w, h);
        }
    }

    /** Repaint the live list under a child screen without forwarding hover or input.
     * Resizing a dialog only reinitializes the child, so fit the parent here too. */
    final void drawBehind(int w, int h, int mouseX, int mouseY, float ticks) {
        rememberSelection();
        if (width != w || height != h) {
            width = w;
            height = h;
            layout();
            settleList(scrollTarget);
        }
        drawScreen(mouseX, mouseY, ticks);
    }

    final void rememberSelection() {
        behindDialog = true;
    }

    protected final void filter(boolean changed) {
        visible.clear();
        sourceSize = rowCount();
        String q = page.query();
        for (int i = 0; i < sourceSize; i++) {
            if (q.isEmpty() || searchText(i).toLowerCase(java.util.Locale.ROOT).contains(q)) visible.add(i);
        }
        if (!visible.contains(selected)) selected = -1;
        hover.clear();
        selection.clear();
        for (int index : visible) {
            hover.add(new Spring(0));
            selection.add(new Spring(index == selected ? 1 : 0));
        }
        lastClickRow = -1;
        if (changed) scrollTarget = 0;
        scrollTarget = Material.clamp(scrollTarget, 0, maxScroll());
        scrollSpring.set(scrollTarget);
        refreshActions();
    }

    private void refreshActions() {
        actions.clear();
        buildActions(actions);
        int count = actions.size();
        int firstRow = count > 4 ? 3 : count;
        float bottom = panelBottom - 14;
        float top = bottom - BUTTON_HEIGHT - (count > firstRow ? BUTTON_HEIGHT + BUTTON_GAP : 0);
        cardHeight = top - cardY - 14;
        for (int i = 0; i < count; i++) {
            boolean second = i >= firstRow;
            int columns = second ? count - firstRow : firstRow;
            float span = count == 1 ? 180 : cardWidth - 8;
            Action a = actions.get(i);
            a.width = (span - (columns - 1) * BUTTON_GAP) / columns;
            a.x = cardX + (cardWidth - span) / 2 + (second ? i - firstRow : i) * (a.width + BUTTON_GAP);
            a.y = second ? bottom - BUTTON_HEIGHT : top;
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.nanoTime();
        dt = lastFrame == 0L ? 16.0F : Math.min(100.0F, (now - lastFrame) / 1.0E6F);
        lastFrame = now;
        opening.update(dt);
        scrollSpring.target(scrollTarget);
        scrollSpring.update(dt);
        mx = mouseX / scale - ox;
        float enter = Material.clamp(opening.value(), 0, 1);
        my = mouseY / scale - oy - (1 - enter) * 16;
        if (behindDialog || confirmTitle != null || moving()) mx = my = -1;
        if (sourceSize != rowCount()) filter(false);
        else refreshActions();

        boolean overlay = parent instanceof AndroidListScreen;
        if (motion != null) motion.begin(ui, this, mouseX, mouseY, dt);
        else beginLayer(ui, parent, width, height, mouseX, mouseY, partialTicks);
        ui.push();
        ui.scale(scale, 0, 0);
        ui.translate(0, (1 - enter) * 16);
        ui.alphaPush(Material.clamp(enter * 1.5F, 0, 1));
        ui.shadow(cardX - 10, panelTop, cardWidth + 20, panelBottom - panelTop, 28, 4);
        int panel = MenuTheme.dark() ? 0xFF191921 : 0xFFF5F4FB;
        ui.rounded(cardX - 10, panelTop, cardWidth + 20, panelBottom - panelTop, 28,
                overlay ? panel : Material.withAlpha(panel, 0.94F));
        drawHeader();
        drawActions();
        drawCard();
        ui.alphaPop();
        ui.pop();
        if (motion != null) motion.end(ui, this);
        else ui.end();
        if (confirmTitle != null) drawConfirm();
    }

    private boolean doneHit(float x, float y) {
        return point(x, y, cardX + cardWidth - 80, panelTop + 14, 76, BUTTON_HEIGHT);
    }

    private void drawHeader() {
        float left = cardX + 12, cy = panelTop + 33;
        String count = caption();
        if (!page.query().isEmpty()) count = visible.size() + " / " + count;
        ui.text(Typeface.HEADLINE_LARGE, text(title()), left, cy - 8, AndroidWallpaper.ink(), UI.ALIGN_LEFT);
        ui.text(Typeface.LABEL, ui.truncate(Typeface.LABEL, count, searchX - left - 8),
                left, cy + 13, AndroidWallpaper.softInk(), UI.ALIGN_LEFT);
        page.search(ui, searchHint());
        float x = cardX + cardWidth - 80;
        ui.rounded(x, cy - 19, 76, BUTTON_HEIGHT, 19, AndroidWallpaper.primaryContainer());
        if (doneHit(mx, my)) ui.rounded(x, cy - 19, 76, BUTTON_HEIGHT, 19,
                Material.withAlpha(AndroidWallpaper.ink(), 0.08F));
        ui.text(Typeface.LABEL, text(doneLabel()), x + 38, cy, AndroidWallpaper.onPrimaryContainer(), UI.ALIGN_CENTER);
    }

    private void drawActions() {
        for (int i = 0; i < actions.size(); i++) {
            Action a = actions.get(i);
            Spring state = actionHover[i];
            state.target(a.hit(mx, my) ? 1 : 0).update(dt);
            boolean primary = a.enabled && a.tone == Tone.PRIMARY;
            boolean delete = a.enabled && a.tone == Tone.DELETE;
            int fill = primary ? AndroidWallpaper.primary() : delete ? AndroidWallpaper.errorContainer()
                    : AndroidWallpaper.surfaceHigh();
            int ink = primary ? AndroidWallpaper.onPrimary() : delete ? AndroidWallpaper.onErrorContainer()
                    : AndroidWallpaper.ink();
            float t = Material.clamp(state.value(), 0, 1);
            if (!a.enabled) ui.alphaPush(0.46F);
            ui.rounded(a.x, a.y, a.width, BUTTON_HEIGHT, 19 - 6 * t, fill);
            if (t > 0.001F) ui.rounded(a.x, a.y, a.width, BUTTON_HEIGHT, 19 - 6 * t,
                    Material.withAlpha(ink, 0.09F * t));
            String label = ui.truncate(Typeface.BODY_MEDIUM, text(a.label), a.width - 40);
            float x = a.x + (a.width - ui.width(Typeface.BODY_MEDIUM, label) - 24) / 2;
            float cy = a.y + BUTTON_HEIGHT / 2;
            ui.icon(a.icon, x + 9, cy, 18, ink);
            ui.text(Typeface.BODY_MEDIUM, label, x + 24, cy, ink, UI.ALIGN_LEFT);
            if (!a.enabled) ui.alphaPop();
        }
    }

    private void drawCard() {
        ui.scissorPush(cardX, cardY, cardWidth, cardHeight);
        float pitch = rowHeight();
        int first = Math.max(0, (int) (scroll() / pitch));
        for (int pos = first; pos < visible.size(); pos++) {
            float y = cardY - scroll() + pos * pitch;
            if (y >= cardY + cardHeight) break;
            int i = visible.get(pos);
            Spring state = hover.get(pos);
            Spring highlight = selection.get(pos);
            highlight.target(i == selected ? 1 : 0).update(dt);
            state.target(rowHit(i, mx, my) && confirmTitle == null ? 1 : 0).update(dt);
            M3Page.cell(ui, cardX + 4, y + 1, cardWidth - 8, pitch - M3Page.GAP,
                    pos == 0, pos == visible.size() - 1, highlight.value(), state.value());
            drawRow(i, cardX + 20, y, cardWidth - 40, pitch);
        }
        if (visible.isEmpty()) {
            float cx = cardX + cardWidth / 2, cy = cardY + cardHeight * 0.42F;
            boolean searching = !page.query().isEmpty();
            ui.rounded(cardX + 4, cardY, cardWidth - 8, cardHeight, 22, M3Page.surface());
            // A scalloped Material shape around the empty-state glyph.
            int fill = AndroidWallpaper.primaryContainer();
            for (int i = 0; i < 10; i++) {
                double angle = i * Math.PI / 5;
                ui.circle(cx + (float) Math.cos(angle) * 25, cy + (float) Math.sin(angle) * 25, 14, fill);
            }
            ui.circle(cx, cy, 25, fill);
            ui.icon(searching ? "\ue8b6" : emptyIcon(), cx, cy, 36, AndroidWallpaper.onPrimaryContainer());
            String label = text(searching ? "No matches" : emptyText());
            ui.text(Typeface.BODY_MEDIUM, ui.truncate(Typeface.BODY_MEDIUM, label, cardWidth - 32),
                    cx, cy + 64, AndroidWallpaper.ink(), UI.ALIGN_CENTER);
        }
        ui.scissorPop();
        drawScrollbar();
    }

    private void drawScrollbar() {
        float content = visible.size() * rowHeight();
        if (content <= cardHeight) {
            return;
        }
        float track = cardHeight - 24.0F;
        float thumb = Math.max(24.0F, track * cardHeight / content);
        float progress = Material.clamp(scrollSpring.value() / (content - cardHeight), 0.0F, 1.0F);
        ui.rounded(cardX + cardWidth + 4.0F, cardY + 12.0F + (track - thumb) * progress, 3.0F, thumb, 1.5F,
                Material.withAlpha(AndroidWallpaper.ink(), 0.18F));
    }

    protected void confirm(String title, String message, String label, Runnable action) {
        confirmTitle = text(title);
        confirmMessage = message;
        confirmLabel = text(label);
        confirmAction = action;
    }

    private float[] confirmBounds() {
        float w = 320.0F;
        float h = 156.0F;
        return new float[]{(page.width - w) / 2.0F, (page.height - h) / 2.0F, w, h};
    }

    private void drawConfirm() {
        ui.begin();
        ui.push();
        ui.scale(scale, 0.0F, 0.0F);
        ui.translate(ox, oy);
        ui.rect(-ox, -oy, page.width + ox * 2.0F, page.height + oy * 2.0F, 0x55000000);
        float[] box = confirmBounds();
        ui.shadow(box[0], box[1], box[2], box[3], 28.0F, 4);
        ui.rounded(box[0], box[1], box[2], box[3], 28.0F, AndroidWallpaper.sheet());
        ui.textBaseline(Typeface.BODY_MEDIUM, confirmTitle, box[0] + 24.0F, box[1] + 40.0F,
                AndroidWallpaper.ink(), UI.ALIGN_LEFT);
        java.util.List<String> lines = ui.wrap(Typeface.BODY, confirmMessage, box[2] - 48.0F, 2);
        for (int i = 0; i < lines.size(); i++) {
            ui.textBaseline(Typeface.BODY, lines.get(i), box[0] + 24.0F, box[1] + 64.0F + i * 18.0F,
                    AndroidWallpaper.softInk(), UI.ALIGN_LEFT);
        }
        float cancelW = 76.0F;
        float confirmW = 92.0F;
        float y = box[1] + box[3] - 30.0F - 20.0F;
        float x = box[0] + box[2] - 20.0F - confirmW;
        ui.rounded(x, y, confirmW, 30.0F, 15.0F, AndroidWallpaper.errorContainer());
        ui.text(Typeface.LABEL, confirmLabel, x + confirmW / 2.0F, y + 15.0F, AndroidWallpaper.onErrorContainer(), UI.ALIGN_CENTER);
        ui.rounded(x - 8.0F - cancelW, y, cancelW, 30.0F, 15.0F, AndroidWallpaper.surfaceHigh());
        ui.text(Typeface.LABEL, text("Cancel"), x - 8.0F - cancelW / 2.0F, y + 15.0F,
                AndroidWallpaper.ink(), UI.ALIGN_CENTER);
        ui.pop();
        ui.end();
    }

    // ------------------------------------------------------------------ //
    // Hit testing
    // ------------------------------------------------------------------ //

    protected static boolean point(float x, float y, float rx, float ry, float rw, float rh) {
        return x >= rx && y >= ry && x < rx + rw && y < ry + rh;
    }

    protected float cardWidth() {
        return cardWidth;
    }

    protected float scroll() {
        return scrollSpring.value();
    }

    private float rowTop(int index) {
        int position = sourceSize < 0 ? index : visible.indexOf(index);
        return cardY - scroll() + position * rowHeight();
    }

    private void settleList(float scroll) {
        if (motion != null) motion.settle();
        opening.set(1.0F);
        scrollTarget = Material.clamp(scroll, 0.0F, maxScroll());
        scrollSpring.set(scrollTarget);
    }

    /** Reveal a saved selection immediately while retaining the page entrance animation. */
    protected final void showRow(int index) {
        ensureVisible(index);
        scrollSpring.set(scrollTarget);
    }

    private int rowAt(float x, float y) {
        if (!point(x, y, cardX + 4, cardY, cardWidth - 8, cardHeight)) {
            return -1;
        }
        float height = rowHeight();
        float top = cardY - scrollSpring.value();
        int pos = (int) Math.floor((y - top) / height);
        if (pos < 0 || pos >= visible.size()) return -1;
        float offset = y - top - pos * height;
        return offset >= 1 && offset < height - 1 ? visible.get(pos) : -1;
    }

    private boolean rowHit(int index, float x, float y) {
        return rowAt(x, y) == index;
    }

    private boolean moving() {
        return motion != null && motion.moving();
    }

    private int actionAt(float x, float y) {
        if (confirmTitle != null) {
            return -1;
        }
        for (int i = 0; i < actions.size(); i++) {
            if (actions.get(i).hit(x, y)) return i;
        }
        return -1;
    }

    // ------------------------------------------------------------------ //
    // Input
    // ------------------------------------------------------------------ //

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        if (button != 0 || busy || moving()) {
            return;
        }
        float x = mouseX / scale - ox;
        float y = mouseY / scale - oy;

        if (confirmTitle != null) {
            float[] box = confirmBounds();
            float cancelW = 76.0F;
            float confirmW = 92.0F;
            float rowY = box[1] + box[3] - 50.0F;
            float confirmX = box[0] + box[2] - 20.0F - confirmW;
            if (point(x, y, confirmX, rowY, confirmW, 30.0F)) {
                Runnable action = confirmAction;
                dismissConfirm();
                if (action != null) {
                    click();
                    action.run();
                }
                return;
            }
            if (point(x, y, confirmX - 8.0F - cancelW, rowY, cancelW, 30.0F) || !point(x, y, box[0], box[1], box[2], box[3])) {
                dismissConfirm();
            }
            return;
        }

        y -= (1 - Material.clamp(opening.value(), 0, 1)) * 16;
        String before = page.query();
        if (page.click(x, y)) {
            if (!before.equals(page.query())) filter(true);
            return;
        }
        if (doneHit(x, y)) {
            click();
            close();
            return;
        }
        if (sourceSize != rowCount()) filter(false);
        else refreshActions();
        int action = actionAt(x, y);
        if (action >= 0) {
            click();
            actions.get(action).run.run();
            return;
        }
        int row = rowAt(x, y);
        if (row >= 0) {
            long now = System.currentTimeMillis();
            boolean again = row == lastClickRow && now - lastClickAt < 420L;
            lastClickRow = row;
            lastClickAt = now;
            selected = row;
            click();
            if (again) {
                activate(row);
            }
        }
    }

    private void dismissConfirm() {
        confirmTitle = null;
        confirmMessage = null;
        confirmLabel = null;
        confirmAction = null;
    }

    @Override
    public void handleMouseInput() throws java.io.IOException {
        int wheel = Mouse.getEventDWheel();
        super.handleMouseInput();
        if (wheel != 0 && !busy && !moving() && confirmTitle == null) {
            scrollTarget = Math.max(0.0F, Math.min(maxScroll(), scrollTarget - wheel * 0.6F));
        }
    }

    private float maxScroll() {
        return Math.max(0.0F, visible.size() * rowHeight() - cardHeight);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (confirmTitle != null) {
            if (keyCode == Keyboard.KEY_ESCAPE) dismissConfirm();
            return;
        }
        if (busy) return;
        if (moving()) {
            if (keyCode == Keyboard.KEY_ESCAPE) close();
            return;
        }
        String before = page.query();
        if (page.key(typedChar, keyCode)) {
            if (!before.equals(page.query())) filter(true);
            return;
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            close();
            return;
        }
        if (keyCode == Keyboard.KEY_RETURN && selected >= 0 && selected < rowCount()) {
            activate(selected);
            return;
        }
        if (!visible.isEmpty() && (keyCode == Keyboard.KEY_DOWN || keyCode == Keyboard.KEY_UP)) {
            int next = visible.indexOf(selected) + (keyCode == Keyboard.KEY_DOWN ? 1 : -1);
            selected = visible.get(Material.clamp(next, 0, visible.size() - 1));
            ensureVisible(selected);
        }
    }

    private void ensureVisible(int index) {
        int pos = visible.indexOf(index);
        if (pos < 0) return;
        float top = pos * rowHeight();
        float bottom = top + rowHeight();
        if (top < scrollTarget) {
            scrollTarget = top;
        } else if (bottom > scrollTarget + cardHeight) {
            scrollTarget = bottom - cardHeight;
        }
        scrollTarget = Math.max(0.0F, Math.min(maxScroll(), scrollTarget));
    }

    protected void click() {
        mc.getSoundHandler().playSound(PositionedSoundRecord.create(new ResourceLocation("gui.button.press"), 1.0F));
    }

    protected static Minecraft minecraft() {
        return Minecraft.getMinecraft();
    }

    // ------------------------------------------------------------------ //
    // Automation hooks
    // ------------------------------------------------------------------ //

    /** Design-space centre of a row, for automated UI checks. */
    public float[] rowCenter(int index) {
        return new float[]{cardX + 60.0F, rowTop(index) + rowHeight() / 2.0F};
    }

    public float[] actionCenter(String label) {
        for (int i = 0; i < actions.size(); i++) {
            Action a = actions.get(i);
            if (a.label.equals(label)) return new float[]{a.x + a.width / 2, a.y + BUTTON_HEIGHT / 2};
        }
        return null;
    }

    public int rowCountPublic() {
        return rowCount();
    }

    public int selectedRow() {
        return selected;
    }

    public boolean dialogOpen() {
        return confirmTitle != null;
    }

    public float[] confirmButtonCenter() {
        float[] box = confirmBounds();
        float confirmW = 92.0F;
        return new float[]{box[0] + box[2] - 20.0F - confirmW / 2.0F, box[1] + box[3] - 50.0F + 15.0F};
    }
}
