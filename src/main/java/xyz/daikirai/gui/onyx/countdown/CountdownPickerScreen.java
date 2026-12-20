package xyz.daikirai.gui.onyx.countdown;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.other.CountdownModule;

public final class CountdownPickerScreen extends GuiScreen {
   private static final int HOURS = 0;
   private static final int MINUTES = 1;
   private static final int SECONDS = 2;
   private static final String[] UNITS = new String[]{"Countdown hours", "Countdown minutes", "Countdown seconds"};
   private static final float CARD_WIDTH = 336.0F;
   private static final float TILE_TOP = 24.0F;
   private static final float TILE_WIDTH = 85.0F;
   private static final float TILE_HEIGHT = 120.0F;
   private static final float ACTION_HEIGHT = 48.0F;
   private static final float DIAL_X = 168.0F;
   private static final float DIAL_Y = 304.0F;
   private static final float DIAL_RADIUS = 128.0F;
   private static final float OUTER_RING = 101.0F;
   private static final float INNER_RING = 69.0F;
   private static final float HANDLE_RADIUS = 24.0F;
   private static final float HUB_DEAD_ZONE = 20.0F;
   private static final Typeface.Style DIAL_DIGITS = Typeface.googleDisplay(52.0F, 64.0F);
   private static final Typeface.Style INPUT_DIGITS = Typeface.googleDisplay(46.0F, 56.0F);
   private static final Typeface.Style DIAL_LABEL = Typeface.google(16.0F, 20.0F, false);
   private static final Typeface.Style INNER_LABEL = Typeface.google(14.0F, 18.0F, false);
   private static final Typeface.Style LABEL = Typeface.custom(9.0F, 12.0F, 16.0F, false);
   private static final Typeface.Style ACTION = Typeface.custom(9.0F, 14.0F, 18.0F, true);
   private final CountdownModule module;
   private final GuiScreen parent;
   private final UI ui = new UI();
   private final int[] values;
   private final GuiTextField[] inputs = new GuiTextField[UNITS.length];
   private final Anim handAngle = new Anim(0.0F);
   private final Anim handLength = new Anim(101.0F);
   private Scheme scheme;
   private int active = 1;
   private int invalidField = -1;
   private boolean typing;
   private boolean zeroDuration;
   private boolean dialPressed;
   private boolean dragging;
   private float downX;
   private float downY;
   private float scale;
   private float left;
   private float top;
   private long shownAt;
   private long lastFrame;

   public CountdownPickerScreen(CountdownModule module, GuiScreen parent, int duration) {
      this.module = module;
      this.parent = parent;
      this.values = new int[]{duration / 3600, duration / 60 % 60, duration % 60};
      this.moveHand(true);
   }

   public void func_73866_w_() {
      if (this.parent != null && (this.parent.field_146294_l != this.field_146294_l || this.parent.field_146295_m != this.field_146295_m)) {
         this.parent.func_146280_a(this.field_146297_k, this.field_146294_l, this.field_146295_m);
      }

      this.scheme = Theme.translucent() ? Scheme.of(Theme.accent(), Theme.tint(), Theme.dark()) : Theme.scheme();
      this.layout();
      this.shownAt = this.lastFrame = System.nanoTime();

      for (int i = 0; i < this.inputs.length; i++) {
         if (this.inputs[i] == null) {
            GuiTextField field = new GuiTextField(i, this.field_146289_q, 0, 0, 1, 1);
            field.func_146203_f(2);
            field.func_175205_a(text -> text.matches("[0-9]{0,2}"));
            this.inputs[i] = field;
         }
      }

      Keyboard.enableRepeatEvents(this.typing);
   }

   private void layout() {
      float fit = Math.min((this.field_146294_l - 16.0F) / 336.0F, (this.field_146295_m - 16.0F) / this.cardHeight());
      this.scale = Math.max(0.03F, Theme.screenScale(fit));
      this.left = (this.field_146294_l - 336.0F * this.scale) / 2.0F;
      this.top = (this.field_146295_m - this.cardHeight() * this.scale) / 2.0F;
   }

   private float cardHeight() {
      return this.typing ? 242.0F : 510.0F;
   }

   private float actionTop() {
      return this.cardHeight() - 20.0F - 48.0F;
   }

   private static float tileX(int field) {
      return 24.0F + field * 101.5F;
   }

   private static int limit(int field) {
      return field == 0 ? 23 : 59;
   }

   public boolean func_73868_f() {
      return false;
   }

   public void func_73863_a(int mouseX, int mouseY, float partialTicks) {
      if (this.parent != null) {
         this.parent.func_73863_a(-1000, -1000, partialTicks);
         if (this.field_146297_k.field_71462_r != this) {
            return;
         }
      }

      long now = System.nanoTime();
      float delta = (float)(now - this.lastFrame) / 1000000.0F;
      this.lastFrame = now;
      this.handAngle.update(delta);
      this.handLength.update(delta);
      float appear = Ease.EMPHASIZED_DECELERATE.get(Math.min(1.0F, (float)(now - this.shownAt) / 2.2E8F));
      float x = (mouseX - this.left) / this.scale;
      float y = (mouseY - this.top) / this.scale;
      this.ui.begin();

      try {
         this.ui.rect(0.0F, 0.0F, this.field_146294_l, this.field_146295_m, Material.withAlpha(-16777216, 0.3F * appear));
         this.ui.push();
         this.ui.translate(this.left, this.top);
         this.ui.scale(this.scale, 0.0F, 0.0F);
         this.ui.translate(0.0F, (1.0F - appear) * 6.0F);
         this.ui.scale(0.98F + appear * 0.02F, 168.0F, this.cardHeight() / 2.0F);
         this.ui.alphaPush(appear);
         this.ui.rounded(0.0F, 0.0F, 336.0F, this.cardHeight(), 28.0F, this.scheme.surfaceContainer);

         for (int i = 0; i < this.values.length; i++) {
            this.drawTile(i, x, y);
         }

         for (int i = 0; i < 2; i++) {
            float separatorX = tileX(i) + 85.0F + 8.25F;
            this.ui.circle(separatorX, 75.0F, 3.0F, this.scheme.onSurface);
            this.ui.circle(separatorX, 93.0F, 3.0F, this.scheme.onSurface);
         }

         if (this.zeroDuration) {
            this.ui.text(LABEL, UiLanguage.text("Countdown duration must be at least one second."), 168.0F, 160.0F, this.scheme.error, 1);
         }

         if (!this.typing) {
            this.drawDial();
         }

         this.drawActions(x, y, now);
         this.ui.alphaPop();
         this.ui.pop();
      } finally {
         this.ui.end();
      }
   }

   private void drawTile(int field, float mouseX, float mouseY) {
      float x = tileX(field);
      float center = x + 42.5F;
      float middle = 84.0F;
      boolean selected = this.active == field;
      boolean invalid = this.typing && (this.invalidField == field || this.inputs[field].func_146179_b().length() == 2 && this.inputValue(field) < 0);
      int fill = invalid ? this.scheme.errorContainer : this.scheme.surfaceContainerLowest;
      int ink = invalid ? this.scheme.onErrorContainer : (selected ? this.scheme.primary : this.scheme.onSurface);
      if (!this.typing && inside(mouseX, mouseY, x, 24.0F, 85.0F, 120.0F)) {
         fill = Material.mix(fill, ink, 0.08F);
      }

      this.ui.rounded(x, 24.0F, 85.0F, 120.0F, 16.0F, fill);
      if (selected || invalid) {
         this.ui.outline(x, 24.0F, 85.0F, 120.0F, 16.0F, 2.0F, invalid ? this.scheme.error : this.scheme.primary);
      }

      String text = this.typing ? this.inputs[field].func_146179_b() : padded(this.values[field]);
      Typeface.Style face = this.typing ? INPUT_DIGITS : DIAL_DIGITS;
      if (this.typing && selected) {
         this.drawCaret(this.inputs[field], text, center, middle, ink);
      }

      this.ui.text(face, text, center, middle, ink, 1);
      if (!this.zeroDuration) {
         String label = invalid ? UiLanguage.format("Enter 0–%d", limit(field)) : UiLanguage.text(UNITS[field]);
         this.ui.text(LABEL, label, center, 160.0F, invalid ? this.scheme.error : this.scheme.onSurfaceVariant, 1);
      }
   }

   private void drawCaret(GuiTextField field, String text, float center, float middle, int ink) {
      int cursor = field.func_146198_h();
      int selection = field.func_146186_n();
      float start = center - INPUT_DIGITS.width(text) / 2.0F;
      float caretX = start + INPUT_DIGITS.width(text.substring(0, cursor));
      if (cursor != selection) {
         float selectionX = start + INPUT_DIGITS.width(text.substring(0, selection));
         this.ui.rounded(Math.min(caretX, selectionX), middle - 25.0F, Math.abs(caretX - selectionX), 50.0F, 6.0F, Material.withAlpha(ink, 0.18F));
      } else if (System.nanoTime() / 500000000L % 2L == 0L) {
         this.ui.rect(caretX, middle - 21.0F, 1.5F, 42.0F, ink);
      }
   }

   private void drawDial() {
      this.ui.circle(168.0F, 304.0F, 128.0F, this.scheme.surfaceContainerLowest);
      float angle = this.handAngle.value();
      float length = this.handLength.value();
      float endX = ringX(angle, length);
      float endY = ringY(angle, length);
      this.ui.push();
      this.ui.translate(168.0F, 304.0F);
      GlStateManager.func_179114_b(angle, 0.0F, 0.0F, 1.0F);
      this.ui.rect(-1.0F, -length, 2.0F, length, this.scheme.primary);
      this.ui.pop();
      this.ui.circle(168.0F, 304.0F, 4.0F, this.scheme.primary);
      this.ui.circle(endX, endY, 24.0F, this.scheme.primary);

      for (int i = 0; i < 12; i++) {
         String text = this.active == 0 && i != 0 ? Integer.toString(i) : padded(this.active == 0 ? 0 : i * 5);
         this.dialLabel(text, i * 30, 101.0F, DIAL_LABEL, endX, endY);
         if (this.active == 0) {
            this.dialLabel(Integer.toString(i + 12), i * 30, 69.0F, INNER_LABEL, endX, endY);
         }
      }
   }

   private void dialLabel(String text, float angle, float radius, Typeface.Style style, float endX, float endY) {
      float x = ringX(angle, radius);
      float y = ringY(angle, radius);
      int ink = Math.hypot(x - endX, y - endY) < 19.0 ? this.scheme.onPrimary : this.scheme.onSurface;
      this.ui.text(style, text, x, y, ink, 1);
   }

   private static float ringX(float angle, float radius) {
      return 168.0F + (float)Math.sin(Math.toRadians(angle)) * radius;
   }

   private static float ringY(float angle, float radius) {
      return 304.0F - (float)Math.cos(Math.toRadians(angle)) * radius;
   }

   private void drawActions(float x, float y, long now) {
      float top = this.actionTop();
      float middle = top + 24.0F;
      boolean modeHover = inside(x, y, 12.0F, top, 48.0F, 48.0F);
      if (modeHover) {
         this.ui.circle(36.0F, middle, 24.0F, Material.withAlpha(this.scheme.onSurfaceVariant, 0.08F));
      }

      if (this.typing) {
         this.ui.outline(27.0F, middle - 9.0F, 18.0F, 18.0F, 9.0F, 1.6F, this.scheme.onSurfaceVariant);
         this.ui.rect(35.25F, middle - 5.0F, 1.5F, 6.0F, this.scheme.onSurfaceVariant);
         this.ui.rect(36.0F, middle, 4.0F, 1.5F, this.scheme.onSurfaceVariant);
      } else {
         this.ui.icon("\ue312", 36.0F, middle, 22.0F, this.scheme.onSurfaceVariant);
      }

      this.drawAction(UiLanguage.text("Cancel"), 171.0F, 61.0F, x, y);
      this.drawAction(UiLanguage.text("Start"), 240.0F, 72.0F, x, y);
      if (modeHover && now - this.shownAt > 220000000L) {
         String hint = UiLanguage.text(this.typing ? "Use clock dial" : "Use number input");
         this.ui.text(LABEL, hint, 66.0F, middle, this.scheme.onSurfaceVariant, 0);
      }
   }

   private void drawAction(String label, float x, float w, float mouseX, float mouseY) {
      float y = this.actionTop();
      if (inside(mouseX, mouseY, x, y, w, 48.0F)) {
         this.ui.rounded(x, y, w, 48.0F, 24.0F, Material.withAlpha(this.scheme.primary, 0.08F));
      }

      this.ui.text(ACTION, label, x + w / 2.0F, y + 24.0F, this.scheme.primary, 1);
   }

   protected void func_73864_a(int mouseX, int mouseY, int button) {
      if (button == 0) {
         float x = (mouseX - this.left) / this.scale;
         float y = (mouseY - this.top) / this.scale;
         if (!inside(x, y, 0.0F, 0.0F, 336.0F, this.cardHeight())) {
            this.close();
         } else {
            for (int i = 0; i < this.values.length; i++) {
               if (inside(x, y, tileX(i), 24.0F, 85.0F, 120.0F)) {
                  this.select(i);
                  return;
               }
            }

            float actions = this.actionTop();
            if (inside(x, y, 12.0F, actions, 48.0F, 48.0F)) {
               this.switchMode();
            } else if (inside(x, y, 171.0F, actions, 61.0F, 48.0F)) {
               this.close();
            } else if (inside(x, y, 240.0F, actions, 72.0F, 48.0F)) {
               this.start();
            } else if (!this.typing) {
               double radius = Math.hypot(x - 168.0F, y - 304.0F);
               if (radius >= 20.0 && radius <= 128.0) {
                  this.dialPressed = true;
                  this.downX = x;
                  this.downY = y;
               }
            }
         }
      }
   }

   protected void func_146273_a(int mouseX, int mouseY, int button, long timeSinceLastClick) {
      if (button == 0 && this.dialPressed) {
         float x = (mouseX - this.left) / this.scale;
         float y = (mouseY - this.top) / this.scale;
         if (this.dragging || Math.hypot(x - this.downX, y - this.downY) >= 5.0) {
            this.dragging = true;
            this.pickPoint(x, y, true);
         }
      }
   }

   protected void func_146286_b(int mouseX, int mouseY, int button) {
      if (button == 0 && this.dialPressed) {
         this.dialPressed = false;
         boolean picked = this.pickPoint((mouseX - this.left) / this.scale, (mouseY - this.top) / this.scale, this.dragging);
         this.dragging = false;
         if (picked && this.active != 2) {
            this.select(this.active + 1);
         }
      }
   }

   private boolean pickPoint(float x, float y, boolean precise) {
      float dx = x - 168.0F;
      float dy = y - 304.0F;
      double radius = Math.hypot(dx, dy);
      if (!(radius < 20.0) && (precise || !(radius > 128.0))) {
         double turns = (Math.atan2(dx, -dy) / (Math.PI * 2) + 1.0) % 1.0;
         if (this.active == 0) {
            int hour = (int)Math.round(turns * 12.0) % 12;
            this.values[0] = hour + (radius < 85.0 ? 12 : 0);
         } else {
            int step = precise ? 1 : 5;
            this.values[this.active] = (int)Math.round(turns * 60.0 / step) * step % 60;
         }

         this.zeroDuration = false;
         this.moveHand(precise);
         return true;
      } else {
         return false;
      }
   }

   private void select(int field) {
      this.active = field;
      if (this.typing) {
         for (GuiTextField input : this.inputs) {
            input.func_146195_b(false);
         }

         GuiTextField input = this.inputs[field];
         input.func_146195_b(true);
         input.func_146202_e();
         input.func_146199_i(0);
      } else {
         this.moveHand(false);
      }
   }

   private void moveHand(boolean immediate) {
      float angle = this.active == 0 ? this.values[this.active] % 12 * 30 : this.values[this.active] * 6;
      float length = this.active == 0 && this.values[this.active] >= 12 ? 69.0F : 101.0F;
      if (immediate) {
         this.handAngle.set(angle);
         this.handLength.set(length);
      } else {
         angle += 360 * Math.round((this.handAngle.value() - angle) / 360.0F);
         this.handAngle.to(angle, 240.0F, Ease.EMPHASIZED_DECELERATE);
         this.handLength.to(length, 240.0F, Ease.EMPHASIZED_DECELERATE);
      }
   }

   private void switchMode() {
      if (this.typing) {
         this.readFields();
         this.moveHand(true);
      } else {
         for (int i = 0; i < this.inputs.length; i++) {
            this.inputs[i].func_146180_a(padded(this.values[i]));
         }
      }

      this.typing = !this.typing;
      this.zeroDuration = false;
      this.invalidField = -1;
      Keyboard.enableRepeatEvents(this.typing);
      if (this.typing) {
         this.select(this.active);
      }

      this.layout();
   }

   protected void func_73869_a(char typedChar, int keyCode) {
      if (keyCode == 1) {
         this.close();
      } else if (keyCode == 28 || keyCode == 156) {
         this.start();
      } else if (keyCode == 15) {
         this.select((this.active + (func_146272_n() ? 2 : 1)) % this.values.length);
      } else if (this.typing) {
         GuiTextField input = this.inputs[this.active];
         if (typedChar >= '０' && typedChar <= '９') {
            typedChar = (char)('0' + typedChar - 65296);
         }

         String before = input.func_146179_b();
         input.func_146201_a(typedChar, keyCode);
         if (!before.equals(input.func_146179_b())) {
            this.zeroDuration = false;
            if (this.invalidField == this.active && this.inputValue(this.active) >= 0) {
               this.invalidField = -1;
            }

            if (typedChar >= '0' && typedChar <= '9' && input.func_146179_b().length() == 2 && this.inputValue(this.active) >= 0 && this.active != 2) {
               this.select(this.active + 1);
            }
         }
      } else if (keyCode == 203 || keyCode == 205 || keyCode == 208 || keyCode == 200) {
         int offset = keyCode != 200 && keyCode != 205 ? -1 : 1;
         this.values[this.active] = Material.clamp(this.values[this.active] + offset, 0, limit(this.active));
         this.zeroDuration = false;
         this.moveHand(false);
      }
   }

   private int inputValue(int field) {
      String text = this.inputs[field].func_146179_b();
      if (text.isEmpty()) {
         return -1;
      }

      int value = Integer.parseInt(text);
      return value <= limit(field) ? value : -1;
   }

   private int readFields() {
      int firstInvalid = -1;

      for (int i = 0; i < this.inputs.length; i++) {
         int value = this.inputValue(i);
         if (value >= 0) {
            this.values[i] = value;
         } else if (firstInvalid < 0) {
            firstInvalid = i;
         }
      }

      return firstInvalid;
   }

   private void start() {
      if (this.typing) {
         this.invalidField = this.readFields();
         if (this.invalidField >= 0) {
            this.select(this.invalidField);
            return;
         }
      }

      int seconds = this.values[0] * 3600 + this.values[1] * 60 + this.values[2];
      this.zeroDuration = seconds == 0;
      if (!this.zeroDuration && this.module.start(this, seconds)) {
         this.close();
      }
   }

   public void close() {
      this.field_146297_k.func_147108_a(this.parent);
   }

   public GuiScreen parentScreen() {
      return this.parent;
   }

   public void func_146281_b() {
      Keyboard.enableRepeatEvents(false);
      this.module.pickerClosed(this);
   }

   private static boolean inside(float x, float y, float left, float top, float width, float height) {
      return x >= left && x < left + width && y >= top && y < top + height;
   }

   private static String padded(int value) {
      return value < 10 ? "0" + value : Integer.toString(value);
   }
}
