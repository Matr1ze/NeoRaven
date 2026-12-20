package xyz.daikirai.module.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import xyz.daikirai.gui.onyx.hud.AndroidClock;
import xyz.daikirai.gui.onyx.hud.ChatHudDrag;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.setting.ButtonSetting;
import xyz.daikirai.module.setting.SliderSetting;

public final class ClockModule extends VisualModule {
   private static final float MARGIN = 10.0F;
   private static final float EDGE = 20.0F;
   public static ClockModule instance;
   private final SliderSetting clockScale = this.slider("Scale", 1.0, 0.5, 2.5, 0.05, "x");
   private final SliderSetting positionX = this.slider("Position X", 50.0, 0.0, 100.0, 0.01, "%");
   private final SliderSetting positionY = this.slider("Position Y", 12.0, 0.0, 100.0, 0.01, "%");
   private final ButtonSetting shadow = this.toggle("Shadow", false);
   private final ButtonSetting showDate = this.toggle("Show date", false);
   private final ButtonSetting dateFollows = this.toggle("Date follows seconds", false);
   private final ButtonSetting chinese = this.toggle("Chinese date", true);
   private final UI ui = new UI();
   private final Anim visible = new Anim(0.0F);
   private long lastFrame;
   private float x;
   private float y;
   private float w;
   private float h;
   private final HudTransition transition = new HudTransition();

   public ClockModule(int key) {
      super("Clock", key);
      instance = this;
   }

   @Override
   public void onEnable() {
      this.visible.set(0.0F);
      this.lastFrame = 0L;
      ChatHudDrag.release(this);
   }

   public static void renderHud() {
      if (instance != null) {
         instance.transition.render(instance.isEnabled(), instance::draw);
      }
   }

   private void draw() {
      Minecraft mc = Minecraft.func_71410_x();
      long now = System.nanoTime();
      float delta = this.lastFrame == 0L ? 16.0F : Math.min(100.0F, (float)(now - this.lastFrame) / 1000000.0F);
      this.lastFrame = now;
      this.visible.to(1.0F, 180.0F, Ease.EMPHASIZED_DECELERATE);
      this.visible.update(delta);
      float fade = this.visible.value();
      if (!(fade <= 0.004F)) {
         float size = 128.0F * (float)this.clockScale.getInput();
         ScaledResolution resolution = new ScaledResolution(mc);
         float fit = Math.min(1.0F, Math.min((resolution.func_78326_a() - 20.0F) / size, (resolution.func_78328_b() - 20.0F) / size));
         float scale = Math.max(0.1F, fit) * (0.94F + 0.06F * fade);
         this.w = size * scale;
         this.h = this.w;
         float maxX = Math.max(0.0F, resolution.func_78326_a() - this.w - 20.0F);
         float maxY = Math.max(0.0F, resolution.func_78328_b() - this.h - 20.0F);
         this.x = 10.0F + maxX * (Material.clamp((float)this.positionX.getInput(), 0.0F, 100.0F) / 100.0F);
         this.y = 10.0F + maxY * (Material.clamp((float)this.positionY.getInput(), 0.0F, 100.0F) / 100.0F);
         ChatHudDrag.update(this, resolution, this.x, this.y, this.w, this.h, this::dragTo);
         ClickGuiModule.sync();
         GlStateManager.func_179094_E();
         mc.field_71460_t.func_78478_c();
         if (Theme.hudDispersion()) {
            Blur.prepare();
         }

         this.ui.begin();

         try {
            this.ui.alphaPush(fade);
            this.ui.translate(this.x + this.w / 2.0F, this.y + this.h / 2.0F + (1.0F - fade) * 6.0F);
            AndroidClock.Hands hands = AndroidClock.hands(this.chinese.isToggled());
            AndroidClock.drawHud(
               this.ui, size * scale, AndroidClock.Palette.scheme(this.shadow.isToggled()), hands, this.showDate.isToggled(), this.dateFollows.isToggled()
            );
            this.ui.alphaPop();
         } finally {
            this.ui.end();
            GlStateManager.func_179121_F();
            restoreHudState();
         }
      }
   }

   private void dragTo(float desiredX, float desiredY) {
      Minecraft mc = Minecraft.func_71410_x();
      ScaledResolution resolution = new ScaledResolution(mc);
      float maxX = Math.max(1.0F, resolution.func_78326_a() - this.w - 20.0F);
      float maxY = Math.max(1.0F, resolution.func_78328_b() - this.h - 20.0F);
      this.positionX.setValue(Material.clamp((desiredX - 10.0F) / maxX * 100.0F, 0.0F, 100.0F));
      this.positionY.setValue(Material.clamp((desiredY - 10.0F) / maxY * 100.0F, 0.0F, 100.0F));
   }

   public boolean inside(float mouseX, float mouseY) {
      return mouseX >= this.x && mouseX <= this.x + this.w && mouseY >= this.y && mouseY <= this.y + this.h;
   }

   public float left() {
      return this.x;
   }

   public float top() {
      return this.y;
   }

   public float width() {
      return this.w;
   }

   public float height() {
      return this.h;
   }

   private static void restoreHudState() {
      GlStateManager.func_179098_w();
      GlStateManager.func_179147_l();
      GlStateManager.func_179120_a(770, 771, 1, 0);
      GlStateManager.func_179097_i();
      GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
   }
}
