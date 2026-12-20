package xyz.daikirai.client;

import java.io.IOException;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import xyz.daikirai.util.ClickUtils;

public class KeystrokesGui extends GuiScreen {
   private static final String[] COLOR_NAMES = new String[]{"White", "Red", "Green", "Blue", "Yellow", "Purple", "Rainbow"};
   public static boolean open;
   private GuiButton modButton;
   private GuiButton colorButton;
   private GuiButton mouseButton;
   private GuiButton outlineButton;
   private boolean dragging = false;
   private int lastX;
   private int lastY;

   public void func_73866_w_() {
      this.modButton = new GuiButton(
         0, this.field_146294_l / 2 - 70, this.field_146295_m / 2 - 28, 140, 20, "Mod: " + (Keystrokes.enabled ? "Enabled" : "Disabled")
      );
      this.field_146292_n.add(this.modButton);
      this.colorButton = new GuiButton(1, this.field_146294_l / 2 - 70, this.field_146295_m / 2 - 6, 140, 20, "Text color: " + COLOR_NAMES[Keystrokes.color]);
      this.field_146292_n.add(this.colorButton);
      this.mouseButton = new GuiButton(
         2, this.field_146294_l / 2 - 70, this.field_146295_m / 2 + 16, 140, 20, "Show mouse buttons: " + (Keystrokes.showMouseButtons ? "On" : "Off")
      );
      this.field_146292_n.add(this.mouseButton);
      this.outlineButton = new GuiButton(
         3, this.field_146294_l / 2 - 70, this.field_146295_m / 2 + 38, 140, 20, "Outline: " + (Keystrokes.outline ? "On" : "Off")
      );
      this.field_146292_n.add(this.outlineButton);
   }

   public void func_73863_a(int mx, int my, float p) {
      Keystrokes.instance.render();
      super.func_73863_a(mx, my, p);
   }

   protected void func_146284_a(GuiButton b) {
      if (b == this.modButton) {
         Keystrokes.enabled = !Keystrokes.enabled;
         this.modButton.field_146126_j = "Mod: " + (Keystrokes.enabled ? "Enabled" : "Disabled");
      } else if (b == this.colorButton) {
         Keystrokes.color = Keystrokes.color == 6 ? 0 : Keystrokes.color + 1;
         this.colorButton.field_146126_j = "Text color: " + COLOR_NAMES[Keystrokes.color];
      } else if (b == this.mouseButton) {
         Keystrokes.showMouseButtons = !Keystrokes.showMouseButtons;
         this.mouseButton.field_146126_j = "Show mouse buttons: " + (Keystrokes.showMouseButtons ? "On" : "Off");
      } else if (b == this.outlineButton) {
         Keystrokes.outline = !Keystrokes.outline;
         this.outlineButton.field_146126_j = "Outline: " + (Keystrokes.outline ? "On" : "Off");
      }
   }

   protected void func_73864_a(int mx, int my, int button) throws IOException {
      super.func_73864_a(mx, my, button);
      if (button == 0) {
         ClickUtils.onLeftClick();
         int x1 = Keystrokes.x;
         int y1 = Keystrokes.y;
         int x2 = x1 + 74;
         int y2 = y1 + (Keystrokes.showMouseButtons ? 74 : 50);
         if (mx >= x1 && mx <= x2 && my >= y1 && my <= y2) {
            this.dragging = true;
            this.lastX = mx;
            this.lastY = my;
         }
      } else if (button == 1) {
         ClickUtils.onRightClick();
      }
   }

   protected void func_146286_b(int mx, int my, int state) {
      super.func_146286_b(mx, my, state);
      this.dragging = false;
   }

   protected void func_146273_a(int mx, int my, int button, long time) {
      super.func_146273_a(mx, my, button, time);
      if (this.dragging) {
         Keystrokes.x = Keystrokes.x + mx - this.lastX;
         Keystrokes.y = Keystrokes.y + my - this.lastY;
         this.lastX = mx;
         this.lastY = my;
      }
   }

   public void func_146281_b() {
      Keystrokes.save();
   }

   public boolean func_73868_f() {
      return false;
   }

   public static class Command extends CommandBase {
      public String func_71517_b() {
         return "keystrokesmod";
      }

      public String func_71518_a(ICommandSender sender) {
         return "/keystrokesmod";
      }

      public int func_82362_a() {
         return 0;
      }

      public void func_71515_b(ICommandSender sender, String[] args) {
         KeystrokesGui.open = true;
      }
   }
}
