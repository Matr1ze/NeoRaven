package xyz.daikirai.via.modern;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Slot;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.ResourceLocation;

public final class ViaSmithingScreen extends GuiContainer {
   private static final ResourceLocation TEXTURE = new ResourceLocation("textures/gui/container/inventory.png");
   private final String title;

   public ViaSmithingScreen(InventoryPlayer inventory, IChatComponent title) {
      super(new ViaSmithingContainer(inventory));
      this.title = title.func_150260_c();
      this.field_147000_g = 166;
   }

   protected void func_146976_a(float partialTicks, int mouseX, int mouseY) {
      func_73734_a(this.field_147003_i, this.field_147009_r, this.field_147003_i + this.field_146999_f, this.field_147009_r + this.field_147000_g, -13158601);
      func_73734_a(
         this.field_147003_i + 1,
         this.field_147009_r + 1,
         this.field_147003_i + this.field_146999_f - 1,
         this.field_147009_r + this.field_147000_g - 1,
         -986896
      );
      func_73734_a(
         this.field_147003_i + 3,
         this.field_147009_r + 3,
         this.field_147003_i + this.field_146999_f - 3,
         this.field_147009_r + this.field_147000_g - 3,
         -3750202
      );
      GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
      this.field_146297_k.func_110434_K().func_110577_a(TEXTURE);

      for (Object value : this.field_147002_h.field_75151_b) {
         Slot slot = (Slot)value;
         this.func_73729_b(this.field_147003_i + slot.field_75223_e - 1, this.field_147009_r + slot.field_75221_f - 1, 143, 35, 18, 18);
      }
   }

   protected void func_146979_b(int mouseX, int mouseY) {
      this.field_146289_q.func_78276_b(this.title, 8, 6, 4210752);
      this.field_146289_q.func_78276_b(I18n.func_135052_a("container.inventory", new Object[0]), 8, 72, 4210752);
      String[] labels = new String[]{"boop.smithing.template", "boop.smithing.base", "boop.smithing.addition", "boop.smithing.result"};

      for (int i = 0; i < labels.length; i++) {
         String label = I18n.func_135052_a(labels[i], new Object[0]);
         int center = (i == 3 ? 144 : 26 + i * 36) + 8;
         this.field_146289_q.func_78276_b(label, center - this.field_146289_q.func_78256_a(label) / 2, 23, 4210752);
      }
   }
}
