package xyz.daikirai.gui;

import java.util.function.Consumer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.input.Keyboard;
import xyz.daikirai.client.ClientConfig;
import xyz.daikirai.client.Profiles;
import xyz.daikirai.gui.onyx.hud.Island;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.render.WatermarkModule;

public final class IslandTextEditor extends GuiScreen {
   private final GuiScreen parent;
   private final WatermarkModule module;
   private final Island island;
   private final String initialText;
   private final Consumer<String> save;
   private final UI ui = new UI();
   private final boolean previousRepeat = Keyboard.areRepeatEventsEnabled();
   private GuiTextField field;
   private float[] bounds;

   public IslandTextEditor(GuiScreen parent, WatermarkModule module) {
      this(parent, module.islandText(), value -> {
         String old = module.islandText();
         module.setIslandText(value);
         if (!old.equals(module.islandText())) {
            WatermarkModule.island().refreshIdleLabel();
            Profiles.markModified();
            if (Profiles.current != null) {
               Profiles.current.save();
            } else {
               ClientConfig.save();
            }
         }
      });
   }

   public IslandTextEditor(GuiScreen parent, String initialText, Consumer<String> save) {
      this.parent = parent;
      this.module = WatermarkModule.instance;
      this.island = WatermarkModule.island();
      this.initialText = initialText;
      this.save = save;
   }

   public void func_73866_w_() {
      Keyboard.enableRepeatEvents(true);
      String value = this.field == null ? this.initialText : this.field.func_146179_b();
      this.bounds = this.island.textEditorBounds();
      float inset = this.island.textEditorInset(this.bounds[3], this.module.logo());
      int fieldX = Math.round(this.bounds[0] + inset);
      int fieldY = Math.round(this.bounds[1] + (this.bounds[3] - this.field_146289_q.field_78288_b) / 2.0F);
      this.field = new GuiTextField(
         0, this.field_146289_q, fieldX, fieldY, Math.max(1, Math.round(this.bounds[2] - inset - 8.0F)), this.field_146289_q.field_78288_b
      );
      this.field.func_146203_f(64);
      this.field.func_146185_a(false);
      this.field.func_146205_d(false);
      this.field.func_146180_a(value);
      this.field.func_146195_b(true);
   }

   public void func_73863_a(int mouseX, int mouseY, float partialTicks) {
      ClickGuiModule.sync();
      if (Theme.frost() && this.module.frosted()) {
         Blur.prepare();
      }

      if (this.field_146297_k.field_71441_e == null) {
         this.func_146278_c(0);
      }

      Scheme scheme = Theme.scheme();
      this.ui.begin();

      try {
         this.island.drawTextEditor(this.ui, scheme, this.module, this.bounds);
      } finally {
         this.ui.end();
      }

      this.field.func_146193_g(scheme.onSurface);
      this.field.func_146194_f();
   }

   public void func_73876_c() {
      this.field.func_146178_a();
   }

   protected void func_73869_a(char typed, int key) {
      if (key != 28 && key != 156 && key != 1) {
         this.field.func_146201_a(typed, key);
      } else {
         this.confirm();
      }
   }

   protected void func_73864_a(int x, int y, int button) {
      if (!(x < this.bounds[0]) && !(x >= this.bounds[0] + this.bounds[2]) && !(y < this.bounds[1]) && !(y >= this.bounds[1] + this.bounds[3])) {
         this.field.func_146192_a(x, y, button);
      } else {
         this.confirm();
      }
   }

   private void confirm() {
      this.save.accept(this.field.func_146179_b());
      if (this.parent == ClickGui.instance) {
         ClickGuiModule.applyScale();
      }

      this.field_146297_k.func_147108_a(this.parent);
   }

   public void func_146281_b() {
      Keyboard.enableRepeatEvents(this.previousRepeat);
   }

   public boolean func_73868_f() {
      return false;
   }
}
