package xyz.daikirai.via.modern;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map.Entry;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiSlot;

public final class GuiVersionPicker extends GuiScreen {
   private final GuiScreen parent;
   private GuiVersionPicker.VersionList list;
   private String status;

   public GuiVersionPicker(GuiScreen parent) {
      this.parent = parent;
   }

   public void func_73866_w_() {
      this.list = new GuiVersionPicker.VersionList();
      this.list.func_148130_a(true);
      this.field_146292_n.add(new GuiButton(0, this.field_146294_l / 2 - 100, this.field_146295_m - 28, 200, 20, "返回"));
      this.status = ViaUi.status();
   }

   public void func_146274_d() throws IOException {
      super.func_146274_d();
      this.list.func_178039_p();
   }

   protected void func_146284_a(GuiButton button) throws IOException {
      if (button.field_146127_k == 0) {
         this.field_146297_k.func_147108_a(this.parent);
      }
   }

   public void func_73863_a(int mouseX, int mouseY, float partialTicks) {
      this.func_146276_q_();
      this.list.func_148128_a(mouseX, mouseY, partialTicks);
      this.func_73732_a(this.field_146289_q, "跨版本 · 选择要连接的版本", this.field_146294_l / 2, 12, 16777215);
      String hint = this.status != null ? this.status : ViaUi.versionCount() + " 个版本可用 · 选“自动”按服务器实际版本决定";
      this.func_73732_a(this.field_146289_q, hint, this.field_146294_l / 2, 24, this.status != null ? 16733525 : 10526880);
      super.func_73863_a(mouseX, mouseY, partialTicks);
   }

   public boolean func_73868_f() {
      return false;
   }

   private final class VersionList extends GuiSlot {
      private final List<ViaUi.Choice> rows = new ArrayList<>();

      VersionList() {
         super(
            GuiVersionPicker.this.field_146297_k,
            GuiVersionPicker.this.field_146294_l,
            GuiVersionPicker.this.field_146295_m,
            38,
            GuiVersionPicker.this.field_146295_m - 40,
            22
         );
         this.rows.add(new ViaUi.Choice("auto", "自动", "按服务器状态ping里报的版本决定"));
         this.rows.add(new ViaUi.Choice("native", "1.8 原生", "不转换"));

         for (Entry<String, List<ViaUi.Choice>> group : ViaUi.versionGroups().entrySet()) {
            for (ViaUi.Choice choice : group.getValue()) {
               if (!"native".equals(choice.choice)) {
                  this.rows.add(choice);
               }
            }
         }
      }

      protected int func_148127_b() {
         return this.rows.size();
      }

      protected void func_148144_a(int index, boolean doubleClick, int mouseX, int mouseY) {
         if (index >= 0 && index < this.rows.size()) {
            ViaUi.setGlobal(this.rows.get(index).choice);
            this.field_148161_k.func_147108_a(GuiVersionPicker.this.parent);
         }
      }

      protected boolean func_148131_a(int index) {
         return index >= 0 && index < this.rows.size() && this.rows.get(index).choice.equals(ViaSettings.global());
      }

      protected void func_148123_a() {
         GuiVersionPicker.this.func_146276_q_();
      }

      protected void func_180791_a(int index, int x, int y, int height, int mouseX, int mouseY) {
         if (index >= 0 && index < this.rows.size()) {
            ViaUi.Choice choice = this.rows.get(index);
            int colour = this.func_148131_a(index) ? 5635925 : 16777215;
            GuiVersionPicker.this.func_73731_b(GuiVersionPicker.this.field_146289_q, choice.label, x + 4, y + 2, colour);
            GuiVersionPicker.this.func_73731_b(GuiVersionPicker.this.field_146289_q, choice.detail, x + 4, y + 12, 8421504);
         }
      }
   }
}
