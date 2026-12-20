package xyz.daikirai.module.render;

import net.minecraft.entity.Entity;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent.Phase;
import net.minecraftforge.fml.common.gameevent.TickEvent.RenderTickEvent;
import xyz.daikirai.client.Overlay;
import xyz.daikirai.gui.TargetHudPositionEditor;
import xyz.daikirai.gui.onyx.hud.TargetHud;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.module.Category;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.ModuleManager;
import xyz.daikirai.module.combat.KillAuraModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.Setting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.Render3D;

public final class TargetHudModule extends Module {
   public static TargetHudModule instance;
   public static final float DEFAULT_PARTICLE_AMOUNT = 1.2F;
   private static final TargetHud HUD = new TargetHud();
   private static Object listener;
   public static ButtonSetting editPosition;
   public static ButtonSetting frostedGlass;
   public static ButtonSetting showHealth;
   public static ButtonSetting showDistance;
   public static ButtonSetting showArmor;
   public static ButtonSetting renderEsp;
   public static ButtonSetting hitAnimation;
   public static ButtonSetting hitParticles;
   public static SliderSetting scale;
   public static SliderSetting positionX;
   public static SliderSetting positionY;
   public static SliderSetting linger;
   public static SliderSetting particleAmount;
   public static SliderSetting burstForce;
   public static ColorSetting particleTint;

   public TargetHudModule(int key) {
      super("TargetHUD", Category.render, key);
      instance = this;
   }

   @Override
   public void link() {
      scale = slider("Scale");
      positionX = slider("Position X");
      positionY = slider("Position Y");
      linger = slider("Linger");
      particleAmount = slider("Particle amount");
      burstForce = slider("Burst force");
      particleTint = color("Particle color");
      frostedGlass = button("Frosted glass");
      showHealth = button("Show health");
      showDistance = button("Show distance");
      showArmor = button("Show armor");
      renderEsp = button("Render ESP");
      hitAnimation = button("Hit animation");
      hitParticles = button("Hit particles");
      editPosition = button("Edit position");
      registerRenderer();
   }

   private static ButtonSetting button(String name) {
      Setting setting = ModuleManager.setting(instance, name);
      return setting instanceof ButtonSetting ? (ButtonSetting)setting : null;
   }

   private static SliderSetting slider(String name) {
      Setting setting = ModuleManager.setting(instance, name);
      return setting instanceof SliderSetting ? (SliderSetting)setting : null;
   }

   private static ColorSetting color(String name) {
      Setting setting = ModuleManager.setting(instance, name);
      return setting instanceof ColorSetting ? (ColorSetting)setting : null;
   }

   private static void registerRenderer() {
      if (listener == null) {
         listener = new Object() {
            @SubscribeEvent(priority = EventPriority.LOW)
            public void onRenderTick(RenderTickEvent event) {
               if (event.phase == Phase.END && TargetHudModule.instance != null) {
                  if (Overlay.canRender()) {
                     ClickGuiModule.sync();
                     TargetHudModule.HUD.render(TargetHudModule.instance, false, event.renderTickTime);
                  }
               }
            }
         };
         MinecraftForge.EVENT_BUS.register(listener);
      }
   }

   @SubscribeEvent
   public void onRenderWorld(RenderWorldLastEvent event) {
      if (renderEsp != null && renderEsp.isToggled() && mc.field_71439_g != null && mc.field_71441_e != null) {
         KillAuraModule.Target target = KillAuraModule.target;
         if (target != null && target.entity != null) {
            Entity entity = target.entity;
            if (entity != mc.field_71439_g) {
               Render3D.entityBox(entity, 2, Theme.scheme().primary, event.partialTicks);
            }
         }
      }
   }

   @Override
   public void guiButtonToggled(ButtonSetting button) {
      if (button == editPosition) {
         mc.func_147108_a(new TargetHudPositionEditor());
      }
   }

   @Override
   public void onEnable() {
      HUD.reset();
   }

   @Override
   public void onDisable() {
   }

   public static TargetHud hud() {
      return HUD;
   }

   public static void renderHud(float partialTicks) {
      if (instance != null) {
         HUD.render(instance, false, partialTicks);
      }
   }

   public boolean frosted() {
      return frostedGlass == null || frostedGlass.isToggled();
   }

   public boolean showHealth() {
      return showHealth == null || showHealth.isToggled();
   }

   public boolean showDistance() {
      return showDistance == null || showDistance.isToggled();
   }

   public boolean showArmor() {
      return showArmor == null || showArmor.isToggled();
   }

   public boolean hitAnimation() {
      return hitAnimation == null || hitAnimation.isToggled();
   }

   public boolean hitParticles() {
      return hitParticles == null || hitParticles.isToggled();
   }

   public float particleAmount() {
      return particleAmount == null ? 1.2F : (float)particleAmount.getInput();
   }

   public float burstForce() {
      return burstForce == null ? 1.0F : (float)burstForce.getInput();
   }

   public float scale() {
      return scale == null ? 1.0F : (float)scale.getInput();
   }

   public float positionX() {
      return positionX == null ? 50.0F : (float)positionX.getInput();
   }

   public float positionY() {
      return positionY == null ? 35.0F : (float)positionY.getInput();
   }

   public float linger() {
      return linger == null ? 0.3F : (float)linger.getInput();
   }

   public void setPosition(float percentX, float percentY) {
      if (positionX != null) {
         positionX.setValue(percentX);
      }

      if (positionY != null) {
         positionY.setValue(percentY);
      }
   }
}
