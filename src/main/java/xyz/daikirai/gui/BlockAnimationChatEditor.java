package xyz.daikirai.gui;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent.DrawScreenEvent.Post;
import net.minecraftforge.client.event.GuiScreenEvent.MouseInputEvent.Pre;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.input.Mouse;
import xyz.daikirai.client.UiLanguage;
import xyz.daikirai.gui.onyx.hud.ChatHudDrag;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.render.BlockAnimationModule;
import xyz.daikirai.module.setting.SliderSetting;

public final class BlockAnimationChatEditor {
   private static final float MARGIN = 14.0F;
   private static final float CHAT_MARGIN = 24.0F;
   private static final float HIT_RADIUS = 9.0F;
   private static final double SCALE_PER_SCROLL = 0.05;
   private final Minecraft mc = Minecraft.func_71410_x();
   private UI ui;
   private GuiScreen dragScreen;
   private float pressX;
   private float pressY;
   private double originalX;
   private double originalY;

   private static boolean inChat(Minecraft mc) {
      return mc.field_71462_r instanceof GuiChat
         && mc.field_71441_e != null
         && mc.field_71439_g != null
         && mc.field_71474_y.field_74320_O == 0
         && !mc.field_71439_g.func_175149_v();
   }

   public static boolean previewsSword(Minecraft mc, ItemStack stack) {
      return inChat(mc)
         && BlockAnimationModule.active() != null
         && stack != null
         && stack.func_77973_b() instanceof ItemSword
         && stack.func_77975_n() == EnumAction.BLOCK;
   }

   @SubscribeEvent
   public void onScreenChanged(GuiOpenEvent event) {
      if (event.gui != this.dragScreen) {
         this.dragScreen = null;
      }
   }

   @SubscribeEvent
   public void draw(Post event) {
      BlockAnimationModule module = this.editorModule(event.gui);
      if (module != null) {
         BlockAnimationChatEditor.Handle handle = new BlockAnimationChatEditor.Handle(event.gui, module);
         boolean active = ChatHudDrag.owns(this) || handle.contains(event.mouseX, event.mouseY);
         Scheme scheme = Theme.scheme();
         if (this.ui == null) {
            this.ui = new UI();
         }

         this.ui.begin();

         try {
            this.ui.circle(handle.x, handle.y, 6.5F, scheme.onSurface);
            this.ui.circle(handle.x, handle.y, 5.0F, active ? scheme.primary : scheme.primaryContainer);
            if (active) {
               String label = UiLanguage.text("Drag to move  ·  Scroll to resize") + String.format(Locale.ROOT, "  %.2f×", module.scale());
               float width = Typeface.LABEL.width(label) + 12.0F;
               float x = Math.max(3.0F, Math.min(handle.x - width / 2.0F, event.gui.field_146294_l - width - 3.0F));
               float y = Math.max(2.0F, handle.y - 27.0F);
               this.ui.rounded(x, y, width, 16.0F, 8.0F, scheme.surfaceContainerHigh);
               this.ui.text(Typeface.LABEL, label, x + width / 2.0F, y + 8.0F, scheme.onSurface, 1);
            }
         } finally {
            this.ui.end();
         }
      }
   }

   @SubscribeEvent
   public void mouse(Pre event) {
      float x = (float)(Mouse.getEventX() * event.gui.field_146294_l) / this.mc.field_71443_c;
      float y = event.gui.field_146295_m - (float)(Mouse.getEventY() * event.gui.field_146295_m) / this.mc.field_71440_d - 1.0F;
      if (this.mouseInput(event.gui, Mouse.getEventButton(), Mouse.getEventButtonState(), Mouse.isButtonDown(0), Mouse.getEventDWheel(), x, y)) {
         event.setCanceled(true);
      }
   }

   boolean mouseInput(GuiScreen screen, int button, boolean down, boolean leftDown, int wheel, float x, float y) {
      BlockAnimationModule module = this.editorModule(screen);
      if (module == null) {
         this.dragScreen = null;
         return false;
      }

      BlockAnimationChatEditor.Handle handle = new BlockAnimationChatEditor.Handle(screen, module);
      if (wheel != 0) {
         if (!handle.contains(x, y)) {
            return false;
         }

         module.itemScale.setValue(module.itemScale.getInput() + Math.copySign(0.05, wheel));
         return true;
      } else if (button == 0 && down) {
         this.dragScreen = null;
         if (handle.contains(x, y) && ChatHudDrag.claim(this, screen)) {
            this.dragScreen = screen;
            this.pressX = x;
            this.pressY = y;
            this.originalX = module.posX.getInput();
            this.originalY = module.posY.getInput();
            return true;
         } else {
            return false;
         }
      } else if (this.dragScreen != screen) {
         return false;
      } else if (button == 0 || button < 0 && !leftDown) {
         this.dragScreen = null;
         return button == 0;
      } else if (button < 0 && ChatHudDrag.owns(this)) {
         float dx = x - this.pressX;
         float dy = y - this.pressY;
         module.posX.setValue(this.originalX + dx / handle.travelX * range(module.posX));
         module.posY.setValue(this.originalY - dy / handle.travelY * range(module.posY));
         return true;
      } else {
         return false;
      }
   }

   private BlockAnimationModule editorModule(GuiScreen screen) {
      return screen == this.mc.field_71462_r && inChat(this.mc) ? BlockAnimationModule.active() : null;
   }

   private static double range(SliderSetting setting) {
      return setting.getMax() - setting.getMin();
   }

   private static float fraction(SliderSetting setting) {
      double fraction = (setting.getInput() - setting.getMin()) / range(setting);
      return (float)Math.max(0.0, Math.min(1.0, fraction));
   }

   private static final class Handle {
      final float travelX;
      final float travelY;
      final float x;
      final float y;

      Handle(GuiScreen screen, BlockAnimationModule module) {
         this.travelX = Math.max(1.0F, screen.field_146294_l - 28.0F);
         this.travelY = Math.max(1.0F, screen.field_146295_m - 14.0F - 24.0F);
         this.x = 14.0F + this.travelX * BlockAnimationChatEditor.fraction(module.posX);
         this.y = 14.0F + this.travelY * (1.0F - BlockAnimationChatEditor.fraction(module.posY));
      }

      boolean contains(float mouseX, float mouseY) {
         float dx = mouseX - this.x;
         float dy = mouseY - this.y;
         return dx * dx + dy * dy <= 81.0F;
      }
   }
}
