package xyz.daikirai.gui.onyx.hud;

import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import xyz.daikirai.client.RenderDispatcher;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.M3ShapeMorphProgress;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.setting.ColorSetting;
import xyz.daikirai.module.setting.SliderSetting;
import xyz.daikirai.util.RenderUtils;

public final class ScaffoldBlockHud {
   private static final float WIDTH = 176.0F;
   private static final float HEIGHT = 76.0F;
   private static final float CORNER = 24.0F;
   private static final float MARGIN = 6.0F;
   private static final float HOTBAR_CLEARANCE = 44.0F;
   private static final float RING_X = 46.0F;
   private static final float RING_DEGREES_PER_MS = 0.015F;
   private static final float TEXT_X = 88.0F;
   private static final Typeface.Style TITLE = Typeface.custom(9.0F, 13.0F, 17.0F, true);
   private final UI ui = new UI();
   private final Anim sweep = new Anim(0.0F);
   private M3ShapeMorphProgress ring;
   private WeakReference<EntityPlayerSP> player = new WeakReference<>(null);
   private int capacity;
   private long lastFrame;
   private float ringRotation;
   private float left;
   private float top;

   public static String classicLabel(int blocks) {
      if (blocks <= 5) {
         return "§c" + blocks + "§f blocks";
      } else if (blocks <= 15) {
         return "§6" + blocks + "§f blocks";
      } else {
         return blocks <= 25 ? "§e" + blocks + "§f blocks" : blocks + " blocks";
      }
   }

   public static void drawClassic(Minecraft mc, String label, int alpha) {
      float x = RenderUtils.scaledWidth / 2.0F + 11.0F;
      float y = RenderUtils.scaledHeight / 2.0F - 3.0F;
      UI.drawHudLabelBackdrop(mc.field_71466_p, label, x, y, RenderUtils.clampAlpha(alpha));
      GlStateManager.func_179147_l();
      GlStateManager.func_179120_a(770, 771, 1, 0);
      mc.field_71466_p.func_175065_a(label, x, y, RenderUtils.withAlpha(-1, RenderUtils.clampAlpha(alpha)), true);
      GlStateManager.func_179084_k();
   }

   public void start(EntityPlayerSP player, int blocks) {
      this.player = new WeakReference<>(player);
      this.capacity = blocks;
      this.sweep.set(blocks > 0 ? 1.0F : 0.0F);
      this.lastFrame = 0L;
      this.ringRotation = 0.0F;
      ChatHudDrag.release(this);
   }

   public void render(
      Minecraft mc, int blocks, float requestedScale, float reveal, ColorSetting color, SliderSetting positionX, SliderSetting positionY, boolean visible
   ) {
      if (mc.field_71439_g != this.player.get()) {
         this.start(mc.field_71439_g, blocks);
      }

      this.capacity = Math.max(this.capacity, blocks);
      float remaining = this.capacity > 0 ? (float)blocks / this.capacity : 0.0F;
      long now = System.nanoTime();
      float delta = this.lastFrame == 0L ? 16.0F : Math.min((float)(now - this.lastFrame) / 1000000.0F, 160.0F);
      this.lastFrame = now;
      this.sweep.to(remaining, 170.0F, Ease.EMPHASIZED_DECELERATE);
      this.sweep.update(delta);
      this.ringRotation = (this.ringRotation + delta * 0.015F) % 360.0F;
      ScaledResolution screen = new ScaledResolution(mc);
      float centerY = screen.func_78328_b() / 2.0F;
      float bottom = screen.func_78328_b() - 44.0F;
      float scale = Math.min(requestedScale, Math.min((screen.func_78326_a() - 12.0F) / 176.0F, (bottom - centerY - 8.0F) / 76.0F));
      if (!(scale <= 0.0F)) {
         float width = 176.0F * scale;
         float height = 76.0F * scale;
         float travelX = Math.max(0.0F, screen.func_78326_a() - width - 12.0F);
         float travelY = Math.max(0.0F, bottom - height - 6.0F);
         this.left = place(positionX, travelX);
         this.top = positionY.getInput() < 0.0 ? Math.min(centerY + 22.0F, bottom - height) : place(positionY, travelY);
         if (visible) {
            ChatHudDrag.update(this, screen, this.left, this.top, width, height, (nextX, nextY) -> {
               if (travelX > 0.0F && Math.abs(nextX - this.left) > 0.01F) {
                  positionX.setValue((nextX - 6.0F) / travelX * 100.0F);
                  this.left = place(positionX, travelX);
               }

               if (travelY > 0.0F && Math.abs(nextY - this.top) > 0.01F) {
                  positionY.setValue(Math.max(0.0F, (nextY - 6.0F) / travelY * 100.0F));
                  this.top = place(positionY, travelY);
               }
            });
         }

         ClickGuiModule.sync();
         Scheme scheme = Theme.scheme();
         int primary = color.color();
         int secondary = Material.withAlpha(primary, 0.78F);
         if (this.ring == null) {
            this.ring = new M3ShapeMorphProgress();
         }

         GlStateManager.func_179094_E();

         try {
            mc.field_71460_t.func_78478_c();
            if (Theme.frost()) {
               Blur.prepare();
            }

            this.ui.begin();
            this.ui.push();
            this.ui.translate(this.left, this.top);
            this.ui.scale(scale, 0.0F, 0.0F);
            this.ui.shadow(0.0F, 0.0F, 176.0F, 76.0F, 24.0F, 3);
            this.ui.hudBackground(0.0F, 0.0F, 176.0F, 76.0F, 24.0F, scheme.surfaceContainerHigh, true, 0.64F);
            this.ui.push();

            try {
               this.ui.translate(46.0F, 38.0F);
               GlStateManager.func_179114_b(this.ringRotation, 0.0F, 0.0F, 1.0F);
               this.ring.drawSoftBurst(this.ui, 0.0F, 0.0F, 43.0F, primary, this.sweep.value(), reveal);
            } finally {
               this.ui.pop();
            }

            this.ui.text(TITLE, Integer.toString(blocks), 46.0F, 38.0F, primary, 1);
            this.ui.text(TITLE, "Blocks", 88.0F, 21.0F, primary, 0);
            this.ui.text(Typeface.BODY_MEDIUM, RenderDispatcher.bps(mc.field_71439_g, 1) + " BPS", 88.0F, 38.0F, secondary, 0);
            this.ui.text(Typeface.CAPTION, Math.round(remaining * 100.0F) + "% remaining", 88.0F, 57.0F, secondary, 0);
            this.ui.pop();
         } finally {
            this.ui.end();
            GlStateManager.func_179121_F();
            GlStateManager.func_179147_l();
            GlStateManager.func_179120_a(770, 771, 1, 0);
            GlStateManager.func_179097_i();
         }
      }
   }

   private static float place(SliderSetting position, float travel) {
      return 6.0F + travel * Material.clamp((float)position.getInput(), 0.0F, 100.0F) / 100.0F;
   }
}
