package xyz.daikirai.gui.onyx.menu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;
import xyz.daikirai.client.FontPreference;
import xyz.daikirai.gui.onyx.Icons;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;

/**
 * First-launch font picker.
 *
 * <p>Two options, and the split they describe is fixed rather than configurable: Chinese is always
 * drawn with <b>MiSans</b>, Latin always with <b>Google Sans Flex</b>. The choice only decides which
 * of the two leads a run of text ({@link FontPreference.Face}). Because of that, every row on this
 * screen shows both faces at once — the English line in Google Sans, the Chinese line in MiSans —
 * so the preview is the actual mapping, not a mock-up.</p>
 *
 * <p>Opening this screen never changes anything: the selection only takes effect when "完成 / Done"
 * is pressed, so a first-launch user who clicks around and escapes keeps the shipped default. It is
 * reachable later from {@code .font}, which is why it takes a {@code parent} to return to.</p>
 *
 * <p>Layout is authored in the same 640x396 design space as {@link WelcomeScreen} and scaled to fit,
 * so the two screens can be swapped or stacked without either one re-flowing.</p>
 */
public final class FontSelectScreen extends GuiScreen {

    private static final float DESIGN_WIDTH = 640.0F;
    private static final float DESIGN_HEIGHT = 396.0F;

    private static final float MARGIN = 48.0F;
    private static final float TITLE_Y = 62.0F;
    private static final float SUBTITLE_Y = 90.0F;
    private static final float CARD_TOP = 122.0F;
    private static final float CARD_HEIGHT = 92.0F;
    private static final float CARD_GAP = 14.0F;
    private static final float CARD_WIDTH = DESIGN_WIDTH - MARGIN * 2.0F;
    private static final float BUTTON_Y = 356.0F;
    private static final float BUTTON_RIGHT = DESIGN_WIDTH - MARGIN;

    /** Screen labels follow the selected face; only the preview samples pin a font. */
    private static final Typeface.Style TITLE = Typeface.custom(24, 22.0F, 30.0F, false);
    /** Language-aware subtitle. */
    private static final Typeface.Style SUBTITLE = Typeface.custom(9, 11.0F, 16.0F, false);
    private static final Typeface.Style SUMMARY = Typeface.custom(9, 10.0F, 14.0F, false);
    private static final Typeface.Style PREVIEW_GOOGLE = Typeface.google(12.0F, 16.0F, false);
    private static final Typeface.Style PREVIEW_MISANS = Typeface.misans(12.0F, 16.0F);
    private static final Typeface.Style BUTTON_LABEL = Typeface.custom(9, 11.0F, 14.0F, true);

    private final GuiScreen parent;
    private final UI ui = new UI();
    private FontPreference.Face selected;
    private float scale = 1.0F;
    private float ox;
    private float oy;
    private float mx;
    private float my;
    private long shownAt;

    private int background;
    private int card;
    private int cardSelected;
    private int ink;
    private int softInk;
    private int primary;
    private int onPrimary;

    public FontSelectScreen(GuiScreen parent) {
        this.parent = parent;
        this.selected = FontPreference.current();
        buildPalette();
    }

    private void buildPalette() {
        Material.Hct hct = Material.Hct.fromInt(Theme.accent());
        double hue = hct.hue;
        double chroma = hct.chroma;
        background = Material.TonalPalette.of(hue, chroma * 0.12).tone(7.0) | 0xFF000000;
        card = Material.TonalPalette.of(hue, Math.min(chroma, 10.0)).tone(16.0) | 0xFF000000;
        cardSelected = Material.TonalPalette.of(hue, Math.min(chroma, 14.0)).tone(22.0) | 0xFF000000;
        ink = Material.TonalPalette.of(hue, Math.min(chroma, 8.0)).tone(93.0) | 0xFF000000;
        softInk = Material.TonalPalette.of(hue, Math.min(chroma, 10.0)).tone(70.0) | 0xFF000000;
        primary = Material.TonalPalette.of(hue, chroma).tone(78.0) | 0xFF000000;
        onPrimary = Material.TonalPalette.of(hue, chroma * 0.25).tone(14.0) | 0xFF000000;
    }

    @Override
    public void initGui() {
        this.scale = Math.max(0.1F, Theme.screenScale(
                Math.min((width - 16.0F) / DESIGN_WIDTH, (height - 16.0F) / DESIGN_HEIGHT)));
        this.ox = (width / scale - DESIGN_WIDTH) / 2.0F;
        this.oy = (height / scale - DESIGN_HEIGHT) / 2.0F;
        this.shownAt = System.currentTimeMillis();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.mx = mouseX / scale - ox;
        this.my = mouseY / scale - oy;
        float appear = Ease.EMPHASIZED.get(Material.clamp(
                (System.currentTimeMillis() - shownAt) / 420.0F, 0.0F, 1.0F));

        ui.begin();
        try {
            ui.rect(0.0F, 0.0F, width, height, background);
            ui.push();
            ui.scale(scale, 0.0F, 0.0F);
            ui.translate(ox, oy);
            ui.alphaPush(appear);
            ui.text(TITLE, xyz.daikirai.client.UiLanguage.isChinese() ? "选择字体" : "Choose a font", MARGIN, TITLE_Y, ink, UI.ALIGN_LEFT);
            ui.text(SUBTITLE, xyz.daikirai.client.UiLanguage.isChinese() ? "中文使用 MiSans，拉丁文字使用 Google Sans。选择主要字体。" : "Chinese uses MiSans, Latin uses Google Sans — pick which leads.",
                    MARGIN, SUBTITLE_Y, softInk, UI.ALIGN_LEFT);
            FontPreference.Face[] faces = FontPreference.Face.values();
            for (int i = 0; i < faces.length; i++) {
                drawOption(faces[i], i);
            }
            drawDone();
            ui.alphaPop();
            ui.pop();
        } finally {
            ui.end();
        }
    }

    /** One option card: title in its own Latin face, summary and preview under it. */
    private void drawOption(FontPreference.Face face, int index) {
        float y = CARD_TOP + index * (CARD_HEIGHT + CARD_GAP);
        boolean active = face == selected;
        boolean hover = cardHit(index);
        ui.rounded(MARGIN, y, CARD_WIDTH, CARD_HEIGHT, 16.0F,
                active ? cardSelected : hover ? Material.mix(card, ink, 0.06F) : card);
        if (active) {
            ui.outline(MARGIN, y, CARD_WIDTH, CARD_HEIGHT, 16.0F, 1.6F, primary);
        }

        // Latin title in the face this option would lead with; MiSans title only in the MiSans card.
        Typeface.Style latinTitle = face == FontPreference.Face.MISANS ? PREVIEW_MISANS : PREVIEW_GOOGLE;
        ui.text(latinTitle, face.latinTitle(), MARGIN + 20.0F, y + 26.0F,
                active ? ink : softInk, UI.ALIGN_LEFT);
        ui.text(SUMMARY, (xyz.daikirai.client.UiLanguage.isChinese() ? face.summary() : face == FontPreference.Face.MISANS ? "MiSans for all text" : "Google Sans for Latin, MiSans for Chinese"), MARGIN + 20.0F, y + 46.0F, softInk, UI.ALIGN_LEFT);

        // The preview is the rule itself: English sample in Google Sans, Chinese sample in MiSans.
        float previewY = y + 70.0F;
        float x = MARGIN + 20.0F;
        String english = "The quick brown fox 123";
        Typeface.Style englishStyle = face == FontPreference.Face.MISANS
                ? PREVIEW_MISANS : PREVIEW_GOOGLE;
        ui.text(englishStyle, english, x, previewY, ink, UI.ALIGN_LEFT);
        x += englishStyle.width(english) + 14.0F;
        ui.text(PREVIEW_MISANS, "中文示例", x, previewY, ink, UI.ALIGN_LEFT);

        if (active) {
            ui.icon(Icons.CHECK, MARGIN + CARD_WIDTH - 26.0F, y + 26.0F, 16.0F, primary);
        }
    }

    private void drawDone() {
        String label = xyz.daikirai.client.UiLanguage.isChinese() ? "完成" : "Done";
        float textWidth = BUTTON_LABEL.width(label);
        float w = Math.max(96.0F, textWidth + 36.0F);
        float h = 30.0F;
        float x = BUTTON_RIGHT - w;
        boolean hover = mouseOver(x, BUTTON_Y, w, h);
        ui.rounded(x, BUTTON_Y, w, h, h / 2.0F,
                hover ? Material.mix(primary, 0xFFFFFFFF, 0.12F) : primary);
        ui.text(BUTTON_LABEL, label, x + w / 2.0F, BUTTON_Y + h / 2.0F, onPrimary, UI.ALIGN_CENTER);
    }

    private boolean cardHit(int index) {
        float y = CARD_TOP + index * (CARD_HEIGHT + CARD_GAP);
        return mouseOver(MARGIN, y, CARD_WIDTH, CARD_HEIGHT);
    }

    private boolean mouseOver(float x, float y, float w, float h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private boolean doneHit() {
        String label = xyz.daikirai.client.UiLanguage.isChinese() ? "完成" : "Done";
        float w = Math.max(96.0F, BUTTON_LABEL.width(label) + 36.0F);
        return mouseOver(BUTTON_RIGHT - w, BUTTON_Y, w, 30.0F);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        if (button != 0) {
            return;
        }
        this.mx = mouseX / scale - ox;
        this.my = mouseY / scale - oy;
        FontPreference.Face[] faces = FontPreference.Face.values();
        for (int i = 0; i < faces.length; i++) {
            if (cardHit(i)) {
                if (selected != faces[i]) {
                    selected = faces[i];
                    click();
                }
                return;
            }
        }
        if (doneHit()) {
            click();
            apply();
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        // Escape and Enter both finish: Enter commits, Escape keeps the stored choice.
        if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
            apply();
            return;
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            close();
        }
    }

    /** Commits the selection: the whole UI re-resolves its faces on the next frame. */
    private void apply() {
        FontPreference.select(selected);
        close();
    }

    private void close() {
        Minecraft mc = Minecraft.getMinecraft();
        mc.displayGuiScreen(parent);
    }

    private void click() {
        mc.getSoundHandler().playSound(
                PositionedSoundRecord.create(new ResourceLocation("gui.button.press"), 1.0F));
    }
}
