package xyz.daikirai.gui.onyx.menu;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Spring;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;

public abstract class AndroidListScreen extends GuiScreen {
   protected static final float DESIGN_WIDTH = 640.0F;
   protected static final float DESIGN_HEIGHT = 360.0F;
   protected static final float PAD = 14.0F;
   protected static final int FILLED = 0;
   protected static final int TONAL = 1;
   protected static final int TEXT = 2;
   protected static final int DANGER = 3;
   protected final GuiScreen parent;
   protected final UI ui = new UI();
   private final Spring opening = new Spring(0.0F);
   private final Spring scrollSpring = new Spring(0.0F);
   private final Spring[] hover = new Spring[10];
   private final List<AndroidListScreen.Action> actions = new ArrayList<>();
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
   private float doneX;
   private float doneY;
   private float doneWidth;
   private float doneHeight;
   private float footerY;
   private String confirmTitle;
   private String confirmMessage;
   private String confirmLabel;
   private Runnable confirmAction;

   protected AndroidListScreen(GuiScreen parent) {
      this.parent = parent;

      for (int i = 0; i < this.hover.length; i++) {
         this.hover[i] = new Spring(0.0F);
      }
   }

   protected abstract String title();

   protected String doneLabel() {
      return "Done";
   }

   protected abstract String caption();

   protected abstract int rowCount();

   protected abstract float rowHeight();

   protected abstract void drawRow(int var1, float var2, float var3, float var4, float var5);

   protected abstract void activate(int var1);

   protected abstract void buildActions(List<AndroidListScreen.Action> var1);

   protected void onShown() {
   }

   protected int animatedRow() {
      return -1;
   }

   protected String emptyText() {
      return "";
   }

   protected void close() {
      this.field_146297_k.func_147108_a(this.parentOrTitle());
   }

   protected GuiScreen parentOrTitle() {
      GuiScreen target = this.parent;
      if (target == null || AndroidScreens.needsWorld(target) && this.field_146297_k.field_71441_e == null) {
         target = (GuiScreen)(this.field_146297_k.field_71441_e != null ? new GuiIngameMenu() : new GuiMainMenu());
      }

      return target;
   }

   public void func_73866_w_() {
      this.layout();
      this.busy = false;
      this.selected = -1;
      this.scrollTarget = 0.0F;
      this.lastFrame = 0L;
      this.lastClickRow = -1;
      this.opening.set(0.0F);
      this.opening.target(1.0F);
      this.onShown();
   }

   private void layout() {
      float fit = Math.max(0.05F, Math.min(this.field_146294_l / 640.0F, this.field_146295_m / 360.0F));
      this.scale = Math.min(Theme.screenScale(fit), 2.6F);
      this.ox = (this.field_146294_l / this.scale - 640.0F) / 2.0F;
      this.oy = (this.field_146295_m / this.scale - 360.0F) / 2.0F;
      this.doneWidth = 68.0F;
      this.doneHeight = 30.0F;
      this.doneX = 626.0F - this.doneWidth;
      this.doneY = 10.0F;
      this.cardX = 14.0F;
      this.cardY = 62.0F;
      this.cardWidth = 612.0F;
      this.footerY = 316.0F;
      this.cardHeight = this.footerY - 12.0F - this.cardY;
   }

   public void func_73863_a(int mouseX, int mouseY, float partialTicks) {
      long now = System.nanoTime();
      this.dt = this.lastFrame == 0L ? 16.0F : Math.min(100.0F, (float)(now - this.lastFrame) / 1000000.0F);
      this.lastFrame = now;
      this.opening.update(this.dt);
      this.scrollSpring.target(this.scrollTarget);
      this.scrollSpring.update(this.dt);
      this.mx = mouseX / this.scale - this.ox;
      this.my = mouseY / this.scale - this.oy;
      this.actions.clear();
      this.buildActions(this.actions);
      float enter = Material.clamp(this.opening.value(), 0.0F, 1.0F);
      this.ui.begin();
      MenuBackground.mouse(mouseX, mouseY, this.field_146294_l, this.field_146295_m);
      MenuBackground.draw(this.ui, this.field_146294_l, this.field_146295_m, true);
      this.ui.rect(0.0F, 0.0F, this.field_146294_l, this.field_146295_m, Material.withAlpha(AndroidWallpaper.page(), 0.94F));
      this.ui.push();
      this.ui.scale(this.scale, 0.0F, 0.0F);
      this.ui.translate(this.ox, this.oy);
      this.ui.translate(0.0F, (1.0F - enter) * 24.0F);
      this.ui.alphaPush(Material.clamp(enter * 1.4F, 0.0F, 1.0F));
      this.drawHeader();
      this.drawCard();
      this.drawFooter();
      this.ui.alphaPop();
      this.ui.pop();
      this.ui.end();
      if (this.confirmTitle != null) {
         this.drawConfirm();
      }
   }

   private void drawHeader() {
      int ink = AndroidWallpaper.ink();
      this.ui.textBaseline(Typeface.HEADLINE_LARGE, UiLanguage.text(this.title()), 14.0F, 30.0F, ink, 0);
      this.ui.textBaseline(Typeface.CAPTION, this.caption(), 14.0F, 48.0F, AndroidWallpaper.faintInk(), 0);
      boolean hovered = point(this.mx, this.my, this.doneX, this.doneY, this.doneWidth, this.doneHeight);
      this.ui
         .rounded(
            this.doneX,
            this.doneY,
            this.doneWidth,
            this.doneHeight,
            15.0F,
            hovered ? AndroidWallpaper.primaryContainer() : Material.mix(AndroidWallpaper.card(), AndroidWallpaper.primaryContainer(), 0.55F)
         );
      this.ui
         .text(
            Typeface.LABEL,
            UiLanguage.text(this.doneLabel()),
            this.doneX + this.doneWidth / 2.0F,
            this.doneY + this.doneHeight / 2.0F,
            AndroidWallpaper.onPrimaryContainer(),
            1
         );
   }

   private void drawCard() {
      this.ui.shadow(this.cardX, this.cardY, this.cardWidth, this.cardHeight, 24.0F, 2);
      this.ui.rounded(this.cardX, this.cardY, this.cardWidth, this.cardHeight, 24.0F, AndroidWallpaper.card());
      this.ui.scissorPush(this.cardX, this.cardY, this.cardWidth, this.cardHeight);
      float height = this.rowHeight();
      float y = this.cardY + 4.0F - this.scrollSpring.value();
      int animated = this.animatedRow();

      for (int i = 0; i < this.rowCount(); i++) {
         if (i != animated && y + height > this.cardY && y < this.cardY + this.cardHeight) {
            int style = i % this.hover.length;
            boolean rowHovered = this.rowHit(i, this.mx, this.my);
            this.hover[style].target(rowHovered ? 1.0F : 0.0F);
            this.hover[style].update(this.dt);
            if (i == this.selected) {
               this.ui.rounded(this.cardX + 4.0F, y + 2.0F, this.cardWidth - 8.0F, height - 4.0F, 18.0F, AndroidWallpaper.primaryContainer());
            } else if (this.hover[style].value() > 0.01F) {
               this.ui
                  .rounded(
                     this.cardX + 4.0F,
                     y + 2.0F,
                     this.cardWidth - 8.0F,
                     height - 4.0F,
                     18.0F,
                     Material.withAlpha(AndroidWallpaper.ink(), 0.045F * this.hover[style].value())
                  );
            }

            this.drawRow(i, this.cardX + 20.0F, y, this.cardWidth - 40.0F, height);
         }

         y += height;
      }

      this.ui.scissorPop();
      if (this.rowCount() == 0 && !this.emptyText().isEmpty()) {
         this.ui.icon("\ue5cc", this.cardX + this.cardWidth / 2.0F, this.cardY + this.cardHeight / 2.0F - 16.0F, 26.0F, AndroidWallpaper.outlineVariant());
         this.ui
            .text(
               Typeface.BODY,
               UiLanguage.text(this.emptyText()),
               this.cardX + this.cardWidth / 2.0F,
               this.cardY + this.cardHeight / 2.0F + 14.0F,
               AndroidWallpaper.faintInk(),
               1
            );
      }

      this.drawScrollbar();
   }

   private void drawScrollbar() {
      float content = this.rowCount() * this.rowHeight() + 8.0F;
      if (!(content <= this.cardHeight)) {
         float track = this.cardHeight - 24.0F;
         float thumb = Math.max(24.0F, track * this.cardHeight / content);
         float progress = Material.clamp(this.scrollSpring.value() / (content - this.cardHeight), 0.0F, 1.0F);
         this.ui
            .rounded(
               this.cardX + this.cardWidth - 7.0F,
               this.cardY + 12.0F + (track - thumb) * progress,
               3.0F,
               thumb,
               1.5F,
               Material.withAlpha(AndroidWallpaper.ink(), 0.18F)
            );
      }
   }

   private void drawFooter() {
      float right = 626.0F;

      for (int i = this.actions.size() - 1; i >= 0; i--) {
         AndroidListScreen.Action action = this.actions.get(i);
         float width = Math.max(64.0F, Typeface.LABEL.width(UiLanguage.text(action.label)) + 32.0F);
         float x = right - width;
         boolean hovered = action.enabled && point(this.mx, this.my, x, this.footerY, width, 30.0F);
         this.drawButton(action, x, this.footerY, width, 30.0F, hovered);
         right = x - 8.0F;
      }
   }

   private void drawButton(AndroidListScreen.Action action, float x, float y, float w, float h, boolean hovered) {
      int ink = AndroidWallpaper.ink();
      if (!action.enabled) {
         this.ui.alphaPush(0.38F);
      }

      switch (action.style) {
         case 0:
            this.ui.shadow(x, y, w, h, 15.0F, hovered ? 2 : 1);
            this.ui.rounded(x, y, w, h, 15.0F, hovered ? Material.mix(AndroidWallpaper.primary(), AndroidWallpaper.card(), 0.12F) : AndroidWallpaper.primary());
            this.ui.text(Typeface.LABEL, UiLanguage.text(action.label), x + w / 2.0F, y + h / 2.0F, AndroidWallpaper.onPrimary(), 1);
            break;
         case 1:
         default:
            this.ui.rounded(x, y, w, h, 15.0F, hovered ? Material.mix(AndroidWallpaper.primaryContainer(), ink, 0.06F) : AndroidWallpaper.primaryContainer());
            this.ui.text(Typeface.LABEL, UiLanguage.text(action.label), x + w / 2.0F, y + h / 2.0F, AndroidWallpaper.onPrimaryContainer(), 1);
            break;
         case 2:
            if (hovered) {
               this.ui.rounded(x, y, w, h, 15.0F, Material.withAlpha(AndroidWallpaper.primary(), 0.08F));
            }

            this.ui.text(Typeface.LABEL, UiLanguage.text(action.label), x + w / 2.0F, y + h / 2.0F, AndroidWallpaper.primary(), 1);
            break;
         case 3:
            this.ui
               .rounded(
                  x,
                  y,
                  w,
                  h,
                  15.0F,
                  hovered ? Material.mix(AndroidWallpaper.errorContainer(), AndroidWallpaper.errorInk(), 0.1F) : AndroidWallpaper.errorContainer()
               );
            this.ui.text(Typeface.LABEL, UiLanguage.text(action.label), x + w / 2.0F, y + h / 2.0F, AndroidWallpaper.onErrorContainer(), 1);
      }

      if (!action.enabled) {
         this.ui.alphaPop();
      }
   }

   protected void confirm(String title, String message, String label, Runnable action) {
      this.confirmTitle = UiLanguage.text(title);
      this.confirmMessage = message;
      this.confirmLabel = UiLanguage.text(label);
      this.confirmAction = action;
   }

   private float[] confirmBounds() {
      float w = 320.0F;
      float h = 156.0F;
      return new float[]{(640.0F - w) / 2.0F, (360.0F - h) / 2.0F, w, h};
   }

   private void drawConfirm() {
      this.ui.begin();
      this.ui.push();
      this.ui.scale(this.scale, 0.0F, 0.0F);
      this.ui.translate(this.ox, this.oy);
      this.ui.rect(-this.ox, -this.oy, 640.0F + this.ox * 2.0F, 360.0F + this.oy * 2.0F, -1728053248);
      float[] box = this.confirmBounds();
      this.ui.shadow(box[0], box[1], box[2], box[3], 28.0F, 4);
      this.ui.rounded(box[0], box[1], box[2], box[3], 28.0F, AndroidWallpaper.sheet());
      this.ui.textBaseline(Typeface.BODY_MEDIUM, this.confirmTitle, box[0] + 24.0F, box[1] + 40.0F, AndroidWallpaper.ink(), 0);
      List<String> lines = this.ui.wrap(Typeface.BODY, this.confirmMessage, box[2] - 48.0F, 2);

      for (int i = 0; i < lines.size(); i++) {
         this.ui.textBaseline(Typeface.BODY, lines.get(i), box[0] + 24.0F, box[1] + 64.0F + i * 18.0F, AndroidWallpaper.softInk(), 0);
      }

      float cancelW = 76.0F;
      float confirmW = 92.0F;
      float y = box[1] + box[3] - 30.0F - 20.0F;
      float x = box[0] + box[2] - 20.0F - confirmW;
      this.ui.rounded(x, y, confirmW, 30.0F, 15.0F, AndroidWallpaper.errorContainer());
      this.ui.text(Typeface.LABEL, this.confirmLabel, x + confirmW / 2.0F, y + 15.0F, AndroidWallpaper.onErrorContainer(), 1);
      this.ui.rounded(x - 8.0F - cancelW, y, cancelW, 30.0F, 15.0F, AndroidWallpaper.surfaceHigh());
      this.ui.text(Typeface.LABEL, UiLanguage.text("Cancel"), x - 8.0F - cancelW / 2.0F, y + 15.0F, AndroidWallpaper.ink(), 1);
      this.ui.pop();
      this.ui.end();
   }

   protected static boolean point(float x, float y, float rx, float ry, float rw, float rh) {
      return x >= rx && y >= ry && x < rx + rw && y < ry + rh;
   }

   protected float cardX() {
      return this.cardX;
   }

   protected float cardY() {
      return this.cardY;
   }

   protected float cardWidth() {
      return this.cardWidth;
   }

   protected float cardHeight() {
      return this.cardHeight;
   }

   protected float scroll() {
      return this.scrollSpring.value();
   }

   protected final float rowTop(int index) {
      return this.cardY + 4.0F - this.scroll() + index * this.rowHeight();
   }

   protected final void settleList(float scroll) {
      this.opening.set(1.0F);
      this.scrollTarget = Material.clamp(scroll, 0.0F, this.maxScroll());
      this.scrollSpring.set(this.scrollTarget);
   }

   protected final void showRow(int index) {
      this.ensureVisible(index);
      this.scrollSpring.set(this.scrollTarget);
   }

   private int rowAt(float x, float y) {
      if (!point(x, y, this.cardX, this.cardY, this.cardWidth, this.cardHeight)) {
         return -1;
      } else {
         float height = this.rowHeight();
         float top = this.cardY + 4.0F - this.scrollSpring.value();
         int index = (int)((y - top) / height);
         if (index >= 0 && index < this.rowCount()) {
            float rowTop = top + index * height;
            return y >= rowTop && y < rowTop + height ? index : -1;
         } else {
            return -1;
         }
      }
   }

   private boolean rowHit(int index, float x, float y) {
      return this.rowAt(x, y) == index;
   }

   private int actionAt(float x, float y) {
      if (this.confirmTitle != null) {
         return -1;
      }

      float right = 626.0F;

      for (int i = this.actions.size() - 1; i >= 0; i--) {
         AndroidListScreen.Action action = this.actions.get(i);
         float width = Math.max(64.0F, Typeface.LABEL.width(UiLanguage.text(action.label)) + 32.0F);
         float left = right - width;
         if (action.enabled && point(x, y, left, this.footerY, width, 30.0F)) {
            return i;
         }

         right = left - 8.0F;
      }

      return -1;
   }

   protected void func_73864_a(int mouseX, int mouseY, int button) {
      if (button == 0 && !this.busy) {
         float x = mouseX / this.scale - this.ox;
         float y = mouseY / this.scale - this.oy;
         if (this.confirmTitle != null) {
            float[] box = this.confirmBounds();
            float cancelW = 76.0F;
            float confirmW = 92.0F;
            float rowY = box[1] + box[3] - 50.0F;
            float confirmX = box[0] + box[2] - 20.0F - confirmW;
            if (point(x, y, confirmX, rowY, confirmW, 30.0F)) {
               Runnable action = this.confirmAction;
               this.dismissConfirm();
               if (action != null) {
                  this.click();
                  action.run();
               }
            } else {
               if (point(x, y, confirmX - 8.0F - cancelW, rowY, cancelW, 30.0F) || !point(x, y, box[0], box[1], box[2], box[3])) {
                  this.dismissConfirm();
               }
            }
         } else if (point(x, y, this.doneX, this.doneY, this.doneWidth, this.doneHeight)) {
            this.click();
            this.close();
         } else {
            int action = this.actionAt(x, y);
            if (action >= 0) {
               this.click();
               this.actions.get(action).run.run();
            } else {
               int row = this.rowAt(x, y);
               if (row >= 0) {
                  long now = System.currentTimeMillis();
                  boolean again = row == this.lastClickRow && now - this.lastClickAt < 420L;
                  this.lastClickRow = row;
                  this.lastClickAt = now;
                  this.selected = row;
                  this.click();
                  if (again) {
                     this.activate(row);
                  }
               }
            }
         }
      }
   }

   private void dismissConfirm() {
      this.confirmTitle = null;
      this.confirmMessage = null;
      this.confirmLabel = null;
      this.confirmAction = null;
   }

   public void func_146274_d() throws IOException {
      int wheel = Mouse.getEventDWheel();
      super.func_146274_d();
      if (wheel != 0 && !this.busy && this.confirmTitle == null) {
         this.scrollTarget = Math.max(0.0F, Math.min(this.maxScroll(), this.scrollTarget - wheel * 0.6F));
      }
   }

   private float maxScroll() {
      return Math.max(0.0F, this.rowCount() * this.rowHeight() + 8.0F - this.cardHeight);
   }

   protected void func_73869_a(char typedChar, int keyCode) {
      if (keyCode == 1) {
         if (this.confirmTitle != null) {
            this.dismissConfirm();
         } else {
            this.close();
         }
      } else if (this.confirmTitle == null) {
         if (keyCode == 28 && this.selected >= 0 && this.selected < this.rowCount()) {
            this.activate(this.selected);
         } else {
            if (keyCode == 208) {
               this.selected = Math.min(this.rowCount() - 1, Math.max(0, this.selected + 1));
               this.ensureVisible(this.selected);
            } else if (keyCode == 200) {
               this.selected = Math.max(0, this.selected - 1);
               this.ensureVisible(this.selected);
            }
         }
      }
   }

   private void ensureVisible(int index) {
      if (index >= 0) {
         float top = index * this.rowHeight();
         float bottom = top + this.rowHeight();
         if (top < this.scrollTarget) {
            this.scrollTarget = top;
         } else if (bottom > this.scrollTarget + this.cardHeight - 8.0F) {
            this.scrollTarget = bottom - this.cardHeight + 8.0F;
         }

         this.scrollTarget = Math.max(0.0F, Math.min(this.maxScroll(), this.scrollTarget));
      }
   }

   protected void click() {
      this.field_146297_k.func_147118_V().func_147682_a(PositionedSoundRecord.func_147674_a(new ResourceLocation("gui.button.press"), 1.0F));
   }

   protected static Minecraft minecraft() {
      return Minecraft.func_71410_x();
   }

   public float[] rowCenter(int index) {
      return new float[]{this.cardX + 60.0F, this.cardY + 4.0F - this.scrollSpring.value() + index * this.rowHeight() + this.rowHeight() / 2.0F};
   }

   public float[] actionCenter(String label) {
      float right = 626.0F;

      for (int i = this.actions.size() - 1; i >= 0; i--) {
         AndroidListScreen.Action action = this.actions.get(i);
         float width = Math.max(64.0F, Typeface.LABEL.width(UiLanguage.text(action.label)) + 32.0F);
         float left = right - width;
         if (action.label.equals(label)) {
            return new float[]{left + width / 2.0F, this.footerY + 15.0F};
         }

         right = left - 8.0F;
      }

      return null;
   }

   public int rowCountPublic() {
      return this.rowCount();
   }

   public int selectedRow() {
      return this.selected;
   }

   public boolean dialogOpen() {
      return this.confirmTitle != null;
   }

   public float[] confirmButtonCenter() {
      float[] box = this.confirmBounds();
      float confirmW = 92.0F;
      return new float[]{box[0] + box[2] - 20.0F - confirmW / 2.0F, box[1] + box[3] - 50.0F + 15.0F};
   }

   protected static final class Action {
      final String label;
      final int style;
      final Runnable run;
      final boolean enabled;

      Action(String label, int style, Runnable run) {
         this(label, style, run, true);
      }

      Action(String label, int style, Runnable run, boolean enabled) {
         this.label = label;
         this.style = style;
         this.run = run;
         this.enabled = enabled;
      }
   }
}
