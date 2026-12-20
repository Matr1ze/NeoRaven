package xyz.daikirai.module;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent.KeyInputEvent;
import org.lwjgl.input.Keyboard;
import xyz.daikirai.client.GameLog;
import xyz.daikirai.gui.onyx.GameLogScreen;
import xyz.daikirai.module.setting.SliderSetting;

public final class GameLogModule extends Module {
   public static final String NAME = "Game Console";
   private SliderSetting windowMode;
   private GameLogScreen screen;
   private float floatingX = 0.5F;
   private float floatingY = 0.45F;

   public GameLogModule(int key) {
      super("Game Console", Category.client, key);
   }

   @Override
   public void link() {
      this.windowMode = (SliderSetting)ModuleManager.setting(this, "Console window");
      GameLog.install();
      MinecraftForge.EVENT_BUS
         .register(
            new Object() {
               @SubscribeEvent
               public void onKey(KeyInputEvent event) {
                  int key = GameLogModule.this.getKeycode();
                  if (key > 0
                     && Keyboard.getEventKey() == key
                     && Keyboard.getEventKeyState()
                     && !Keyboard.isRepeatEvent()
                     && Module.mc.field_71462_r == null
                     && Module.mc.field_71441_e != null
                     && Module.mc.field_71439_g != null) {
                     GameLogModule.this.enable();
                  }
               }
            }
         );
   }

   @Override
   public boolean persistsEnabledState() {
      return false;
   }

   @Override
   public boolean supportsHoldBind() {
      return false;
   }

   @Override
   public boolean pollBind() {
      return this.getKeycode() < 0 && super.pollBind();
   }

   @Override
   public void onEnable() {
      GameLog.install();
      GameLogScreen opened = new GameLogScreen(this, mc.field_71462_r, this.windowMode.getInput() == 1.0);
      this.screen = opened;
      mc.func_147108_a(opened);
      if (mc.field_71462_r != opened) {
         this.screenClosed(opened);
      }
   }

   @Override
   public void onDisable() {
      if (this.screen != null && mc.field_71462_r == this.screen) {
         this.screen.dismiss();
      }
   }

   public void screenClosed(GameLogScreen closed) {
      if (this.screen == closed) {
         this.screen = null;
         this.disable();
      }
   }

   public float floatingX() {
      return this.floatingX;
   }

   public float floatingY() {
      return this.floatingY;
   }

   public void rememberPosition(float x, float y) {
      this.floatingX = x;
      this.floatingY = y;
   }
}
