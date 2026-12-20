package xyz.daikirai.gui.onyx.menu;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import xyz.daikirai.account.AccountManager;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Spring;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.ClickGuiModule;

abstract class MenuScreen extends GuiScreen {
   final GuiScreen parent;
   final UI ui = new UI();
   final List<MenuButton> buttons = new ArrayList<>();
   final List<MenuScreen.MenuField> fields = new ArrayList<>();
   final float panelWidth;
   final float panelHeight;
   float scale = 1.0F;
   float ox;
   float oy;
   float mx;
   float my;
   float dt;
   String status = "";
   boolean error;
   boolean busy;
   private long last;
   private int generation;
   private final Map<String, Spring> buttonHovers = new HashMap<>();
   private final Spring opening = new Spring(0.0F);
   boolean lightBackdrop;
   private static boolean pendingLight;

   MenuScreen(GuiScreen parent, float w, float h) {
      this.parent = parent;
      this.panelWidth = w;
      this.panelHeight = h;
   }

   static void enterFrom(float screenX, float screenY, boolean light) {
      pendingLight = light;
   }

   static void enterFrom(float screenX, float screenY) {
      pendingLight = false;
   }

   void closeToParent() {
      GuiScreen target = this.parent;
      if (target == null || AndroidScreens.needsWorld(target) && this.field_146297_k.field_71441_e == null) {
         target = (GuiScreen)(this.field_146297_k.field_71441_e != null ? new GuiIngameMenu() : new GuiMainMenu());
      }

      this.field_146297_k.func_147108_a(target);
   }

   public void func_73866_w_() {
      Keyboard.enableRepeatEvents(true);
      this.position();
      if (this.fields.isEmpty()) {
         this.createFields();
      }

      if (pendingLight) {
         this.lightBackdrop = true;
         pendingLight = false;
      }

      this.last = 0L;
      this.opening.set(0.0F);
      this.opening.target(1.0F);
   }

   void createFields() {
   }

   private void position() {
      float fit = Math.min((this.field_146294_l - 24) / this.panelWidth, (this.field_146295_m - 24) / this.panelHeight);
      this.scale = Math.max(0.1F, Theme.screenScale(fit));
      this.ox = (this.field_146294_l / this.scale - this.panelWidth) / 2.0F;
      this.oy = (this.field_146295_m / this.scale - this.panelHeight) / 2.0F;
   }

   public final void func_73863_a(int x, int y, float ticks) {
      ClickGuiModule.sync();
      this.position();
      long now = System.nanoTime();
      this.dt = this.last == 0L ? 16.0F : Math.min(100.0F, (float)(now - this.last) / 1000000.0F);
      this.last = now;
      this.opening.update(this.dt);
      float enter = Material.clamp(this.opening.value(), 0.0F, 1.0F);
      this.mx = x / this.scale - this.ox;
      this.my = y / this.scale - this.oy;
      if (this.field_146297_k.field_71441_e == null) {
         this.ui.begin();
         if (this.lightBackdrop && MenuBackground.current() == MenuBackground.Style.CLOUDS) {
            AndroidWallpaper.draw(this.ui, this.field_146294_l, this.field_146295_m);
            this.ui.rect(0.0F, 0.0F, this.field_146294_l, this.field_146295_m, -1946157056);
         } else {
            MenuBackground.draw(this.ui, this.field_146294_l, this.field_146295_m, this.lightBackdrop);
            if (this.lightBackdrop) {
               this.ui.rect(0.0F, 0.0F, this.field_146294_l, this.field_146295_m, -1946157056);
            }
         }

         this.ui.end();
      } else {
         this.func_146276_q_();
      }

      if (Theme.frost()) {
         Blur.prepare();
      }

      this.ui.begin();
      this.ui.rect(0.0F, 0.0F, this.field_146294_l, this.field_146295_m, Theme.scrim(0.2F + 0.8F * enter));
      this.ui.push();
      this.ui.scale(this.scale, 0.0F, 0.0F);
      this.ui.translate(this.ox, this.oy);
      float rise = (1.0F - enter) * (this.panelHeight * 0.72F + 48.0F);
      this.ui.translate(0.0F, rise);
      Scheme s = Theme.scheme();
      this.ui.alphaPush(Material.clamp(enter * 1.5F, 0.0F, 1.0F));
      this.ui.shadow(0.0F, 0.0F, this.panelWidth, this.panelHeight, 28.0F, 3);
      float trail = 1.0F - enter;

      for (int i = 2; i >= 1; i--) {
         float peek = i * 15.0F * trail;
         float inset = i * 11.0F * trail;
         this.ui.alphaPush(Material.clamp((0.9F - (i - 1) * 0.28F) * trail, 0.0F, 1.0F));
         int surface = Material.mix(s.surfaceContainer, -1, 0.12F - (i - 1) * 0.05F);
         this.ui.roundedCorners(inset, -peek, this.panelWidth - inset * 2.0F, peek + 8.0F, 28.0F, 28.0F, 0.0F, 0.0F, surface);
         this.ui.outline(inset, -peek, this.panelWidth - inset * 2.0F, peek + 8.0F, 28.0F, 1.0F, Material.withAlpha(s.outlineVariant, 0.45F));
         this.ui.alphaPop();
      }

      this.ui.rounded(0.0F, 0.0F, this.panelWidth, this.panelHeight, 28.0F, s.surfaceContainer);
      if (Theme.frost()) {
         this.ui.frost(0.0F, 0.0F, this.panelWidth, this.panelHeight, 28.0F, s.surfaceContainer, 0.88F);
      }

      this.buttons.clear();
      this.button(this.panelWidth - 42.0F, 12.0F, 30.0F, 30.0F, "", "\ue5cd", 2, this::closeToParent);
      this.drawContent(s);
      if (!this.status.isEmpty()) {
         this.ui.scissorPush(18.0F, this.panelHeight - 32.0F, this.panelWidth - 36.0F, 22.0F);
         this.ui.text(Typeface.LABEL, UiLanguage.text(this.status), 18.0F, this.panelHeight - 21.0F, this.error ? s.error : s.onSurfaceVariant, 0);
         this.ui.scissorPop();
      }

      for (MenuButton b : this.buttons) {
         b.draw(this.ui, s, this.mx, this.my, this.dt);
      }

      for (MenuScreen.MenuField f : this.fields) {
         if (f.visible) {
            f.draw(this.ui, s);
         }
      }

      this.drawOverlay(s);
      this.ui.alphaPop();
      this.ui.pop();
      this.ui.end();

      for (MenuButton b : this.buttons) {
         if (b.icon != null && b.label.isEmpty() && b.hit(this.mx, this.my)) {
            String tip = "\ue5cd".equals(b.icon) ? "Close" : this.tooltip(b.icon);
            if (!tip.isEmpty()) {
               this.func_146283_a(Collections.singletonList(UiLanguage.text(tip)), x, y);
            }
         }
      }
   }

   String tooltip(String icon) {
      if ("\ue872".equals(icon)) {
         return "Delete";
      } else if ("\ue5d5".equals(icon)) {
         return "Refresh tokens";
      } else if ("\ue037".equals(icon)) {
         return "Log in";
      } else if ("\ue14d".equals(icon)) {
         return "Copy username";
      } else {
         return "\ue5c4".equals(icon) ? "Back" : "";
      }
   }

   abstract void drawContent(Scheme var1);

   void drawOverlay(Scheme scheme) {
   }

   void button(float x, float y, float w, float h, String label, String icon, int style, Runnable action) {
      MenuButton b = new MenuButton(x, y, w, h, label, icon, style, action);
      String id = x + ":" + y + ":" + label + ":" + icon;
      Spring hover = this.buttonHovers.get(id);
      if (hover == null) {
         hover = b.hover;
         this.buttonHovers.put(id, hover);
      }

      b.hover = hover;
      b.enabled = !this.busy || "\ue5cd".equals(icon);
      this.buttons.add(b);
   }

   void title(String text) {
      this.ui.text(Typeface.HEADLINE, UiLanguage.text(text), 20.0F, 27.0F, Theme.scheme().onSurface, 0);
   }

   void message(String text, boolean bad) {
      this.status = text;
      this.error = bad;
   }

   static String failure(Throwable e) {
      while (e.getCause() != null) {
         e = e.getCause();
      }

      return e.getMessage() == null ? "Operation failed" : e.getMessage();
   }

   <T> void task(Callable<T> work, Consumer<T> success) {
      if (!this.busy) {
         this.busy = true;
         int request = ++this.generation;
         AccountManager.WORKER.execute(() -> {
            T value = null;
            Throwable failed = null;

            try {
               value = work.call();
            } catch (Exception e) {
               failed = e;
            }

            T result = value;
            Throwable problem = failed;
            this.field_146297_k.func_152344_a(() -> {
               if (request == this.generation) {
                  this.busy = false;
                  if (problem != null) {
                     this.message(failure(problem), true);
                  } else {
                     try {
                        success.accept(result);
                     } catch (RuntimeException e) {
                        this.message(failure(e), true);
                     }
                  }
               }
            });
         });
      }
   }

   protected void func_73864_a(int x, int y, int b) throws IOException {
      this.mx = x / this.scale - this.ox;
      this.my = y / this.scale - this.oy;
      if (this.opening.settled()) {
         for (MenuScreen.MenuField f : this.fields) {
            f.click(this.mx, this.my, b);
         }

         if (b == 0) {
            if (!this.clickContent(this.mx, this.my)) {
               for (MenuButton button : new ArrayList<>(this.buttons)) {
                  if (button.enabled && button.hit(this.mx, this.my)) {
                     button.action.run();
                     return;
                  }
               }
            }
         }
      }
   }

   boolean clickContent(float x, float y) {
      return false;
   }

   protected void func_73869_a(char c, int key) throws IOException {
      if (key == 1) {
         this.closeToParent();
      } else if (key == 28 && !this.busy) {
         this.submit();
      } else {
         List<MenuScreen.MenuField> shown = new ArrayList<>();

         for (MenuScreen.MenuField f : this.fields) {
            if (f.visible) {
               shown.add(f);
            }
         }

         if (key == 15 && !shown.isEmpty()) {
            int active = -1;

            for (int i = 0; i < shown.size(); i++) {
               if (shown.get(i).input.func_146206_l()) {
                  active = i;
               }
            }

            int next = (active + (func_146272_n() ? shown.size() - 1 : 1)) % shown.size();

            for (int i = 0; i < shown.size(); i++) {
               shown.get(i).input.func_146195_b(i == next);
            }
         } else {
            if (!this.busy) {
               for (MenuScreen.MenuField f : shown) {
                  if (f.input.func_146206_l()) {
                     f.input.func_146201_a(c, key);
                     return;
                  }
               }
            }

            if (key == 28 && !this.busy) {
               this.submit();
            }
         }
      }
   }

   void submit() {
   }

   public void func_73876_c() {
      for (MenuScreen.MenuField f : this.fields) {
         f.input.func_146178_a();
      }
   }

   public void func_146274_d() throws IOException {
      super.func_146274_d();
      int wheel = Mouse.getEventDWheel();
      if (wheel != 0) {
         this.scroll(wheel > 0 ? -1 : 1);
      }
   }

   void scroll(int direction) {
   }

   public void func_146281_b() {
      this.generation++;
      this.busy = false;
      Keyboard.enableRepeatEvents(false);
   }

   public boolean func_73868_f() {
      return false;
   }

   final class MenuField {
      final GuiTextField input;
      final String label;
      final float x;
      final float y;
      final float w;
      final boolean secret;
      boolean visible = true;
      int first;

      MenuField(String label, float x, float y, float w, boolean secret, int max) {
         this.label = label;
         this.x = x;
         this.y = y;
         this.w = w;
         this.secret = secret;
         this.input = new GuiTextField(MenuScreen.this.fields.size(), MenuScreen.this.field_146289_q, 0, 0, (int)w, 30);
         this.input.func_146203_f(max);
         MenuScreen.this.fields.add(this);
      }

      String text() {
         return this.input.func_146179_b();
      }

      void text(String value) {
         this.input.func_146180_a(value);
      }

      void click(float px, float py, int button) {
         boolean inside = this.visible && px >= this.x && px < this.x + this.w && py >= this.y && py < this.y + 38.0F;
         this.input.func_146195_b(inside);
         if (inside && button == 0) {
            String value = this.display();
            int at = this.first;

            while (at < value.length() && MenuScreen.this.ui.width(Typeface.BODY, value.substring(this.first, at + 1)) < px - this.x - 12.0F) {
               at++;
            }

            this.input.func_146190_e(at);
         }
      }

      String display() {
         if (!this.secret) {
            return this.text();
         }

         char[] chars = new char[this.text().length()];
         Arrays.fill(chars, '*');
         return new String(chars);
      }

      void draw(UI ui, Scheme s) {
         ui.text(Typeface.LABEL, UiLanguage.text(this.label), this.x, this.y - 10.0F, s.onSurfaceVariant, 0);
         ui.rounded(this.x, this.y, this.w, 38.0F, 8.0F, s.surfaceContainerHighest);
         ui.outline(this.x, this.y, this.w, 38.0F, 8.0F, this.input.func_146206_l() ? 1.5F : 1.0F, this.input.func_146206_l() ? s.primary : s.outlineVariant);
         String value = this.display();
         int cursor = this.input.func_146198_h();
         this.first = Math.min(this.first, Math.min(cursor, value.length()));

         while (this.first < cursor && ui.width(Typeface.BODY, value.substring(this.first, cursor)) > this.w - 30.0F) {
            this.first++;
         }

         ui.scissorPush(this.x + 10.0F, this.y + 3.0F, this.w - 20.0F, 32.0F);
         int selection = this.input.func_146186_n();
         if (this.input.func_146206_l() && selection != cursor) {
            int a = Math.max(this.first, Math.min(cursor, selection));
            int b = Math.max(this.first, Math.max(cursor, selection));
            float left = ui.width(Typeface.BODY, value.substring(this.first, a));
            float right = ui.width(Typeface.BODY, value.substring(this.first, b));
            ui.rect(this.x + 12.0F + left, this.y + 10.0F, right - left, 18.0F, Material.withAlpha(s.primary, 0.3F));
         }

         ui.text(Typeface.BODY, value.substring(this.first), this.x + 12.0F, this.y + 19.0F, s.onSurface, 0);
         if (this.input.func_146206_l() && System.currentTimeMillis() / 500L % 2L == 0L) {
            float caret = ui.width(Typeface.BODY, value.substring(this.first, cursor));
            ui.rect(this.x + 12.0F + caret, this.y + 10.0F, 1.0F, 18.0F, s.primary);
         }

         ui.scissorPop();
      }
   }
}
