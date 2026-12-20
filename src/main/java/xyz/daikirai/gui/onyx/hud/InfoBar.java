package xyz.daikirai.gui.onyx.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.HudTransition;
import xyz.daikirai.gui.onyx.render.Typeface;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.render.WatermarkModule;

public final class InfoBar {
   private static final float MARGIN = 10.0F;
   private static final float HEIGHT = 22.0F;
   private static final float PADDING = 8.0F;
   private static final float HEAD = 12.0F;
   private static final float ICON = 13.0F;
   private static final float GAP = 10.0F;
   private static final float ICON_GAP = 4.0F;
   private static final float MAX_SERVER = 90.0F;
   private static final float FROST_COVERAGE = 0.58F;
   private static final String FPS_ICON = "\ue9e4";
   private static final String SERVER_ICON = "\ue875";
   private static final String PING_ICON = "\ue640";
   private final UI ui = new UI();
   private final Anim visible = new Anim(0.0F);
   private long lastFrame;
   private float lastX;
   private float lastY;
   private float lastWidth;
   private float lastHeight;
   private final HudTransition transition = new HudTransition();

   public void render(WatermarkModule module) {
      if (module != null) {
         this.transition.render(module.isEnabled() && module.infoPanel(), () -> this.drawHud(module));
      }
   }

   private void drawHud(WatermarkModule module) {
      float delta = this.tick();
      this.visible.to(1.0F, 200.0F, Ease.EMPHASIZED_DECELERATE);
      this.visible.update(delta);
      float fade = this.visible.value();
      if (!(fade <= 0.01F)) {
         Minecraft mc = Minecraft.func_71410_x();
         if (mc.field_71439_g != null && mc.field_71441_e != null && mc.func_110432_I() != null) {
            String name = mc.func_110432_I().func_111285_a();
            int fps = Minecraft.func_175610_ah();
            String server = mc.func_147104_D() == null ? "Singleplayer" : mc.func_147104_D().field_78845_b;
            int ping = 0;
            if (mc.func_147114_u() != null) {
               NetworkPlayerInfo info = mc.func_147114_u().func_175102_a(mc.field_71439_g.func_110124_au());
               if (info != null) {
                  ping = info.func_178853_c();
               }
            }

            String fpsText = fps + " fps";
            String pingText = ping + " ms";
            server = this.ui.truncate(Typeface.BODY_MEDIUM, server == null ? "Singleplayer" : server, 90.0F);
            float width = 26.0F + Typeface.BODY_MEDIUM.width(name);
            if (module.infoFps()) {
               width += 27.0F + Typeface.BODY_MEDIUM.width(fpsText);
            }

            if (module.infoServer()) {
               width += 27.0F + Typeface.BODY_MEDIUM.width(server);
            }

            if (module.infoPing()) {
               width += 27.0F + Typeface.BODY_MEDIUM.width(pingText);
            }

            width += 8.0F;
            this.lastX = 10.0F;
            this.lastY = 10.0F + (1.0F - fade) * 4.0F;
            this.lastWidth = width;
            this.lastHeight = 22.0F;
            Scheme scheme = Theme.scheme();
            boolean frosted = Theme.frost() && module.frosted();

            try {
               if (frosted && fade > 0.01F) {
                  Blur.prepare();
               }

               this.ui.begin();
               this.ui.alphaPush(fade);
               float radius = 11.0F;
               this.ui.shadow(this.lastX, this.lastY, width, 22.0F, radius, 2);
               int surface = scheme.surfaceContainerHigh;
               if (!this.ui.softHudBackdrop(this.lastX, this.lastY, width, 22.0F, radius, surface)
                  && (
                     !frosted
                        || !this.ui.hudRainGlass(this.lastX, this.lastY, width, 22.0F, radius, surface, 0.58F)
                           && !this.ui.hudDispersion(this.lastX, this.lastY, width, 22.0F, radius, surface)
                  )) {
                  int backing = Material.withAlpha(surface, frosted ? 0.9F : 0.97F);
                  this.ui.hudFrostOverBacking(this.lastX, this.lastY, width, 22.0F, radius, surface, backing, frosted, 0.58F);
               }

               float centerY = this.lastY + 11.0F;
               float cursor = this.lastX + 8.0F;
               ResourceLocation skin = mc.field_71439_g.func_110306_p();
               this.ui.imageNearest(skin, cursor, centerY - 6.0F, 12.0F, 12.0F, 0.125F, 0.125F, 0.25F, 0.25F, -1);
               cursor += 18.0F;
               this.ui.text(Typeface.BODY_MEDIUM, name, cursor, centerY, Theme.hudText(scheme.primary, scheme.onSurface), 0);
               cursor += Typeface.BODY_MEDIUM.width(name);
               if (module.infoFps()) {
                  cursor += 10.0F;
                  this.ui.icon("\ue9e4", cursor + 6.5F, centerY, 13.0F, Theme.hudText(scheme.primary, scheme.onSurfaceVariant));
                  cursor += 17.0F;
                  this.ui.text(Typeface.BODY_MEDIUM, fpsText, cursor, centerY, Theme.hudText(scheme.primary, scheme.onSurface), 0);
                  cursor += Typeface.BODY_MEDIUM.width(fpsText);
               }

               if (module.infoServer()) {
                  cursor += 10.0F;
                  this.ui.icon("\ue875", cursor + 6.5F, centerY, 13.0F, Theme.hudText(scheme.primary, scheme.onSurfaceVariant));
                  cursor += 17.0F;
                  this.ui.text(Typeface.BODY_MEDIUM, server, cursor, centerY, Theme.hudText(scheme.primary, scheme.onSurface), 0);
                  cursor += Typeface.BODY_MEDIUM.width(server);
               }

               if (module.infoPing()) {
                  cursor += 10.0F;
                  this.ui.icon("\ue640", cursor + 6.5F, centerY, 13.0F, Theme.hudText(scheme.primary, scheme.onSurfaceVariant));
                  cursor += 17.0F;
                  this.ui.text(Typeface.BODY_MEDIUM, pingText, cursor, centerY, Theme.hudText(scheme.primary, scheme.onSurface), 0);
               }

               this.ui.alphaPop();
            } finally {
               this.ui.end();
               restoreHudState();
            }
         }
      }
   }

   public boolean inside(float mouseX, float mouseY) {
      return mouseX >= this.lastX && mouseX < this.lastX + this.lastWidth && mouseY >= this.lastY && mouseY < this.lastY + this.lastHeight;
   }

   public float left() {
      return this.lastX;
   }

   public float top() {
      return this.lastY;
   }

   public float width() {
      return this.lastWidth;
   }

   public float height() {
      return this.lastHeight;
   }

   public void reset() {
      this.visible.set(0.0F);
      this.lastFrame = 0L;
   }

   private float tick() {
      long now = System.nanoTime();
      float delta = this.lastFrame == 0L ? 16.0F : Math.min((float)(now - this.lastFrame) / 1000000.0F, 100.0F);
      this.lastFrame = now;
      return delta;
   }

   private static void restoreHudState() {
      GlStateManager.func_179098_w();
      GlStateManager.func_179147_l();
      GlStateManager.func_179120_a(770, 771, 1, 0);
      GlStateManager.func_179097_i();
      GlStateManager.func_179131_c(1.0F, 1.0F, 1.0F, 1.0F);
   }
}
