package xyz.daikirai.lua;

import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import xyz.daikirai.client.Profiles;
import xyz.daikirai.module.setting.ButtonSetting;

public final class LuaTextSetting extends ButtonSetting {
   private String value;

   LuaTextSetting(String name, String value) {
      super(name);
      this.saved = true;
      this.setValue(value);
   }

   public String value() {
      return this.value;
   }

   public void setValue(String value) {
      this.value = value.length() <= 512 ? value : value.substring(0, 512);
   }

   void edit() {
      Minecraft mc = Minecraft.func_71410_x();
      mc.func_147108_a(new LuaTextSetting.Editor(mc.field_71462_r));
   }

   private final class Editor extends GuiScreen {
      private final GuiScreen parent;
      private GuiTextField field;

      Editor(GuiScreen parent) {
         this.parent = parent;
      }

      public void func_73866_w_() {
         String draft = this.field == null ? LuaTextSetting.this.value : this.field.func_146179_b();
         int x = this.field_146294_l / 2;
         int y = this.field_146295_m / 2;
         this.field = new GuiTextField(0, this.field_146289_q, x - 100, y - 18, 200, 20);
         this.field.func_146203_f(512);
         this.field.func_146180_a(draft);
         this.field.func_146195_b(true);
         this.field_146292_n.add(new GuiButton(1, x - 100, y + 12, 98, 20, "Save"));
         this.field_146292_n.add(new GuiButton(2, x + 2, y + 12, 98, 20, "Cancel"));
      }

      public void func_73876_c() {
         this.field.func_146178_a();
      }

      public void func_73863_a(int x, int y, float partialTicks) {
         this.func_146276_q_();
         this.func_73732_a(this.field_146289_q, LuaTextSetting.this.onyxLabel(), this.field_146294_l / 2, this.field_146295_m / 2 - 38, 16777215);
         this.field.func_146194_f();
         super.func_73863_a(x, y, partialTicks);
      }

      protected void func_73869_a(char character, int key) throws IOException {
         if (key == 28 || key == 156) {
            this.finish(true);
         } else if (key == 1) {
            this.finish(false);
         } else {
            this.field.func_146201_a(character, key);
         }
      }

      protected void func_73864_a(int x, int y, int button) throws IOException {
         this.field.func_146192_a(x, y, button);
         super.func_73864_a(x, y, button);
      }

      protected void func_146284_a(GuiButton button) {
         this.finish(button.field_146127_k == 1);
      }

      private void finish(boolean save) {
         if (save) {
            LuaTextSetting.this.setValue(this.field.func_146179_b());
            Profiles.markModified();
         }

         this.field_146297_k.func_147108_a(this.parent);
      }
   }
}
