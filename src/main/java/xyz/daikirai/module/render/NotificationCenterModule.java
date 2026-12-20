package xyz.daikirai.module.render;

import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.client.event.GuiScreenEvent.KeyboardInputEvent.Pre;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import xyz.daikirai.gui.onyx.NotificationCenterScreen;
import xyz.daikirai.gui.onyx.hud.NotificationHistory;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;

public final class NotificationCenterModule extends Module {
   public static NotificationCenterModule instance;
   public static ButtonSetting swipeToOpen;
   public static ButtonSetting openButton;
   public static SliderSetting guiScale;
   private static final NotificationCenterModule.Input INPUT = new NotificationCenterModule.Input();
   private static boolean installed;
   private boolean held;

   public NotificationCenterModule(int key) {
      super("Notification Center", Category.other, key);
      instance = this;
   }

   @Override
   public void link() {
      swipeToOpen = (ButtonSetting)ModuleManager.setting(this, "Swipe to open");
      openButton = (ButtonSetting)ModuleManager.setting(this, "Open");
      guiScale = (SliderSetting)ModuleManager.setting(this, "GUI Scale");
      if (!installed) {
         installed = true;
         MinecraftForge.EVENT_BUS.register(INPUT);
      }
   }

   public static float scale() {
      return guiScale == null ? 1.0F : (float)guiScale.getInput();
   }

   public static boolean gestureContext(GuiScreen screen) {
      return screen instanceof GuiChat || screen instanceof GuiIngameMenu;
   }

   public static void open() {
      if (mc.field_71441_e != null && mc.field_71439_g != null) {
         if (mc.field_71462_r instanceof NotificationCenterScreen) {
            ((NotificationCenterScreen)mc.field_71462_r).close();
         } else {
            mc.func_147108_a(new NotificationCenterScreen(mc.field_71462_r));
         }
      }
   }

   @Override
   public void onEnable() {
      this.disable();
      open();
   }

   @Override
   public void guiButtonToggled(ButtonSetting setting) {
      if (setting == openButton) {
         open();
      } else {
         super.guiButtonToggled(setting);
      }
   }

   @Override
   public boolean pollBind() {
      int key = this.getKeycode();
      boolean down = key != 0 && key != -1 && key >= -100 && key < 256 && (key < 0 ? Mouse.isButtonDown(key + 100) : Keyboard.isKeyDown(key));
      boolean pressed = down && !this.held;
      this.held = down;
      if (pressed && mc.field_71462_r == null) {
         open();
      }

      return pressed;
   }

   @Override
   public void releaseBind() {
      super.releaseBind();
      this.held = false;
   }

   public static boolean boundKey(int key) {
      return instance != null && key > 0 && key == instance.getKeycode();
   }

   public static boolean boundMouse(int button) {
      return instance != null && button >= 0 && instance.getKeycode() == button - 100;
   }

   public static void consumeBind() {
      if (instance != null) {
         instance.held = true;
      }
   }

   private static final class Input {
      private GuiScreen origin;
      private float startY;
      private Object world;

      private Input() {
      }

      @SubscribeEvent
      public void tick(ClientTickEvent event) {
         if (event.phase == Phase.START) {
            if (this.world != NotificationCenterModule.mc.field_71441_e) {
               if (this.world != null) {
                  NotificationHistory.clear();
               }

               this.world = NotificationCenterModule.mc.field_71441_e;
            }

            if (this.origin != NotificationCenterModule.mc.field_71462_r) {
               this.origin = null;
            }
         }
      }

      @SubscribeEvent(priority = EventPriority.HIGHEST)
      public void key(Pre event) {
         if (this.keyInput(event.gui, Keyboard.getEventKey(), Keyboard.getEventKeyState(), Keyboard.isRepeatEvent())) {
            event.setCanceled(true);
         }
      }

      boolean keyInput(GuiScreen screen, int key, boolean down, boolean repeat) {
         if (NotificationCenterModule.mc.field_71441_e != null
            && screen == NotificationCenterModule.mc.field_71462_r
            && NotificationCenterModule.gestureContext(screen)
            && down
            && !repeat
            && NotificationCenterModule.boundKey(key)) {
            NotificationCenterModule.consumeBind();
            NotificationCenterModule.open();
            return true;
         } else {
            return false;
         }
      }

      @SubscribeEvent(priority = EventPriority.HIGHEST)
      public void mouse(net.minecraftforge.client.event.GuiScreenEvent.MouseInputEvent.Pre event) {
         float y = event.gui.field_146295_m - (float)(Mouse.getEventY() * event.gui.field_146295_m) / NotificationCenterModule.mc.field_71440_d - 1.0F;
         if (this.mouseInput(event.gui, Mouse.getEventButton(), Mouse.getEventButtonState(), Mouse.isButtonDown(0), y)) {
            event.setCanceled(true);
         }
      }

      boolean mouseInput(GuiScreen screen, int button, boolean down, boolean leftDown, float y) {
         if (NotificationCenterModule.mc.field_71441_e == null
            || screen != NotificationCenterModule.mc.field_71462_r
            || !NotificationCenterModule.gestureContext(screen)) {
            this.origin = null;
            return false;
         }

         if (down && NotificationCenterModule.boundMouse(button)) {
            NotificationCenterModule.consumeBind();
            NotificationCenterModule.open();
            return true;
         }

         if (NotificationCenterModule.swipeToOpen != null && NotificationCenterModule.swipeToOpen.isToggled()) {
            if (button == 0 && down && y >= -1.0F && y <= Math.max(8.0F, screen.field_146295_m * 0.025F)) {
               this.origin = screen;
               this.startY = y;
               return true;
            }

            if (this.origin != screen) {
               return false;
            }

            if (button == 0 && !down) {
               this.origin = null;
               return true;
            }

            if (leftDown && y - this.startY >= 8.0F) {
               GuiScreen parent = this.origin;
               this.origin = null;
               NotificationCenterModule.mc.func_147108_a(new NotificationCenterScreen(parent, this.startY, y));
            }

            return true;
         } else {
            this.origin = null;
            return false;
         }
      }
   }
}
