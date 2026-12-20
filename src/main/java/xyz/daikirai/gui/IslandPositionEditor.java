package xyz.daikirai.gui;

import net.minecraft.client.gui.GuiScreen;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.hud.Island;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.render.WatermarkModule;

public final class IslandPositionEditor extends GuiScreen {
   private final UI ui = new UI();
   private boolean dragging;
   private float offsetX;
   private float offsetY;

   public boolean func_73868_f() {
      return false;
   }

   public void func_73863_a(int mouseX, int mouseY, float partialTicks) {
      func_73734_a(0, 0, this.field_146294_l, this.field_146295_m, 1996488704);
      WatermarkModule module = WatermarkModule.instance;
      if (module != null) {
         Island island = WatermarkModule.island();
         island.render(module, true);
         Scheme scheme = Theme.scheme();
         this.ui.begin();

         try {
            this.ui.text(Typeface.HEADLINE, UiLanguage.text("Watermark position"), this.field_146294_l / 2.0F, 26.0F, scheme.onSurface, 1);
            this.ui.text(Typeface.BODY, UiLanguage.text("Drag the island  ·  Esc when done"), this.field_146294_l / 2.0F, 46.0F, scheme.onSurfaceVariant, 1);
            float boxWidth = Math.max(160.0F, Typeface.BODY.width("Esc when done") + 40.0F);
            this.ui.rounded(this.field_146294_l / 2.0F - boxWidth / 2.0F, this.field_146295_m - 46.0F, boxWidth, 26.0F, 13.0F, scheme.surfaceContainerHigh);
            this.ui
               .text(
                  Typeface.BODY,
                  UiLanguage.text("Position") + " " + Math.round(module.positionX()) + "% / " + Math.round(module.positionY()) + "%",
                  this.field_146294_l / 2.0F,
                  this.field_146295_m - 33.0F,
                  scheme.onSurfaceVariant,
                  1
               );
         } finally {
            this.ui.end();
         }
      }
   }

   protected void func_73864_a(int mouseX, int mouseY, int button) {
      if (button == 0) {
         Island island = WatermarkModule.island();
         if (island.inside(mouseX, mouseY)) {
            this.dragging = true;
            this.offsetX = mouseX - island.left();
            this.offsetY = mouseY - island.top();
         }
      }
   }

   protected void func_146273_a(int mouseX, int mouseY, int button, long timeSinceLastClick) {
      if (this.dragging && button == 0 && WatermarkModule.instance != null) {
         WatermarkModule.island().dragTo(WatermarkModule.instance, mouseX - this.offsetX, mouseY - this.offsetY);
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
