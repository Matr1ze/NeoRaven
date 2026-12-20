package xyz.daikirai.gui;

import java.io.IOException;
import java.util.Locale;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.hud.Scoreboard;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.render.CustomGuiModule;

public final class ScoreboardPositionEditor extends GuiScreen {
   private static final double SIZE_STEP = 0.05;
   private final UI ui = new UI();
   private boolean dragging;
   private float offsetX;
   private float offsetY;

   public boolean func_73868_f() {
      return false;
   }

   public void func_73863_a(int mouseX, int mouseY, float partialTicks) {
      func_73734_a(0, 0, this.field_146294_l, this.field_146295_m, 1996488704);
      CustomGuiModule module = CustomGuiModule.instance;
      if (module != null) {
         Scoreboard hud = CustomGuiModule.scoreboardHud();
         hud.render(module, true);
         Scheme scheme = Theme.scheme();
         this.ui.begin();

         try {
            this.ui.text(Typeface.HEADLINE, UiLanguage.text("Scoreboard position"), this.field_146294_l / 2.0F, 26.0F, scheme.onSurface, 1);
            this.ui
               .text(
                  Typeface.BODY,
                  UiLanguage.text("Drag to move  ·  Scroll to resize  ·  Esc when done"),
                  this.field_146294_l / 2.0F,
                  46.0F,
                  scheme.onSurfaceVariant,
                  1
               );
            String position = UiLanguage.text("Position")
               + " "
               + Math.round(module.scoreboardPositionX())
               + "% / "
               + Math.round(module.scoreboardPositionY())
               + "%"
               + "   ·   "
               + UiLanguage.text("Size")
               + " "
               + String.format(Locale.ROOT, "%.2fx", module.scoreboardScale());
            float boxWidth = Math.max(
               Typeface.BODY.width(position) + 40.0F, Typeface.BODY.width(UiLanguage.text("Drag to move  ·  Scroll to resize  ·  Esc when done")) + 40.0F
            );
            this.ui.rounded(this.field_146294_l / 2.0F - boxWidth / 2.0F, this.field_146295_m - 46.0F, boxWidth, 26.0F, 13.0F, scheme.surfaceContainerHigh);
            this.ui.text(Typeface.BODY, position, this.field_146294_l / 2.0F, this.field_146295_m - 33.0F, scheme.onSurfaceVariant, 1);
         } finally {
            this.ui.end();
         }
      }
   }

   public void func_146274_d() throws IOException {
      super.func_146274_d();
      int wheel = Mouse.getEventDWheel();
      if (wheel != 0 && CustomGuiModule.instance != null && CustomGuiModule.scoreboardScale != null) {
         double next = CustomGuiModule.scoreboardScale.getInput() + (wheel > 0 ? 0.05 : -0.05);
         CustomGuiModule.scoreboardScale.setValue(next);
      }
   }

   protected void func_73864_a(int mouseX, int mouseY, int button) {
      if (button == 0) {
         Scoreboard hud = CustomGuiModule.scoreboardHud();
         if (hud.inside(mouseX, mouseY)) {
            this.dragging = true;
            this.offsetX = mouseX - hud.left();
            this.offsetY = mouseY - hud.top();
         }
      }
   }

   protected void func_146273_a(int mouseX, int mouseY, int button, long timeSinceLastClick) {
      if (this.dragging && button == 0 && CustomGuiModule.instance != null) {
         CustomGuiModule.scoreboardHud().dragTo(CustomGuiModule.instance, mouseX - this.offsetX, mouseY - this.offsetY);
      }
   }

   protected void func_146286_b(int mouseX, int mouseY, int button) {
      if (button == 0) {
         this.dragging = false;
      }
   }

   protected void func_73869_a(char typed, int key) {
      if (key == 1 || key == 28) {
         this.field_146297_k.func_147108_a(null);
      }
   }
}
