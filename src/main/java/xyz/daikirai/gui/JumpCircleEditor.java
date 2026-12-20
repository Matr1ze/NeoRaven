package xyz.daikirai.gui;

import java.io.IOException;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.input.Keyboard;
import xyz.daikirai.client.Profiles;
import xyz.daikirai.module.render.JumpCirclesModule;

public final class JumpCircleEditor extends GuiScreen {
   private final GuiScreen parent;
   private final JumpCirclesModule module;
   private GuiTextField text;

   public JumpCircleEditor(GuiScreen parent, JumpCirclesModule module, boolean focusText) {
      this.parent = parent;
      this.module = module;
   }

   public void func_73866_w_() {
      String pending = this.text == null ? this.module.text() : this.text.func_146179_b();
      Keyboard.enableRepeatEvents(true);
      this.text = new GuiTextField(0, this.field_146289_q, this.field_146294_l / 2 - 100, this.field_146295_m / 2 - 10, 200, 20);
      this.text.func_146203_f(64);
      this.text.func_146180_a(pending);
      this.text.func_146195_b(true);
      this.field_146292_n.clear();
      this.field_146292_n.add(new GuiButton(0, this.field_146294_l / 2 - 100, this.field_146295_m / 2 + 30, 96, 20, "Save"));
      this.field_146292_n.add(new GuiButton(1, this.field_146294_l / 2 + 4, this.field_146295_m / 2 + 30, 96, 20, "Cancel"));
   }

   public void func_73863_a(int x, int y, float partialTicks) {
      this.func_146276_q_();
      this.func_73732_a(this.field_146289_q, "JumpCircles - Text", this.field_146294_l / 2, this.field_146295_m / 2 - 36, 16777215);
      this.text.func_146194_f();
      super.func_73863_a(x, y, partialTicks);
   }

   protected void func_146284_a(GuiButton button) {
      if (button.field_146127_k == 0) {
         this.module.setText(this.text.func_146179_b());
         Profiles.markModified();
      }

      this.field_146297_k.func_147108_a(this.parent);
   }

   protected void func_73869_a(char typed, int key) throws IOException {
      if (key == 1) {
         this.field_146297_k.func_147108_a(this.parent);
      } else if (key != 28 && key != 156) {
         this.text.func_146201_a(typed, key);
      } else {
         this.func_146284_a((GuiButton)this.field_146292_n.get(0));
      }
   }

   protected void func_73864_a(int x, int y, int button) throws IOException {
      super.func_73864_a(x, y, button);
      this.text.func_146192_a(x, y, button);
   }

   public void func_73876_c() {
      this.text.func_146178_a();
   }

   public void func_146281_b() {
      Keyboard.enableRepeatEvents(false);
   }

   public boolean func_73868_f() {
      return false;
   }
}
