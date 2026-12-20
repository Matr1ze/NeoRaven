package xyz.daikirai.gui.onyx;

import java.io.IOException;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Mouse;
import xyz.daikirai.gui.VisualPreview;
import xyz.daikirai.gui.onyx.hud.HudPass;
import xyz.daikirai.gui.onyx.hud.Island;
import xyz.daikirai.gui.onyx.material.Material;
import xyz.daikirai.gui.onyx.material.Scheme;
import xyz.daikirai.gui.onyx.material.Theme;
import xyz.daikirai.gui.onyx.render.Anim;
import xyz.daikirai.gui.onyx.render.Blur;
import xyz.daikirai.gui.onyx.render.ClickGuiBlur;
import xyz.daikirai.gui.onyx.render.Ease;
import xyz.daikirai.gui.onyx.render.UI;
import xyz.daikirai.module.ClickGuiModule;
import xyz.daikirai.module.Module;
import xyz.daikirai.module.render.WatermarkModule;
import xyz.daikirai.music.MusicIsland;

public final class OnyxClickGui extends GuiScreen implements VisualPreview.Owner {
   public static OnyxClickGui instance;
   private final UI ui = new UI();
   private final Panel panel = new Panel();
   private final VisualPreview preview = new VisualPreview();
   private final Anim open = new Anim(0.0F);
   private final Anim scrim = new Anim(0.0F);
   private long lastFrame;
   private float delta = 16.0F;
   private float scale = 1.0F;
   private float mouseX;
   private float mouseY;
   private float screenMouseX;
   private float screenMouseY;
   private float themeScale = -1.0F;
   private int layoutWidth;
   private int layoutHeight;
   private boolean initialized;
   private boolean closing;
   private boolean closeCommitted;
   private boolean endpointMini;
   private float[] islandBounds;
   private float[] closingBounds;
   private float shellX;
   private float shellY;
   private float shellW;
   private float shellH;
   private float shellRadius;
   private float closingRadius;
   private float closingMorph;
   private float morph;

   public OnyxClickGui() {
      instance = this;
   }

   public Panel panel() {
      return this.panel;
   }

   @Override
   public Module previewModule() {
      return this.panel.detailOpen() ? this.panel.detail().module() : null;
   }

   public void func_73876_c() {
      ClickGuiModule.instance.updateScreenStyle(this);
   }

   public boolean func_73868_f() {
      return false;
   }

   public void func_73866_w_() {
      super.func_73866_w_();
      ClickGuiModule.sync();
      this.scale = this.fitScale();
      this.themeScale = Theme.scale();
      this.lastFrame = System.nanoTime();
      this.panel.mouseReleased(0);
      this.panel.layout(this.field_146294_l / this.scale, this.field_146295_m / this.scale);
      if (!this.initialized) {
         Island island = WatermarkModule.island();
         this.islandBounds = island.width() > 0.0F ? new float[]{island.left(), island.top(), island.width(), island.height()} : island.measure();
         this.endpointMini = !WatermarkModule.samsaraMode()
            && !WatermarkModule.countdownVisible()
            && MusicIsland.hasTrack()
            && this.islandBounds[3] / this.islandBounds[2] > 0.3F;
         this.closing = this.closeCommitted = false;
         this.open.set(0.0F);
         this.open.to(1.0F, 420.0F, Ease.LINEAR);
         this.scrim.set(0.0F);
         this.scrim.to(1.0F, 320.0F, Ease.STANDARD);
         this.initialized = true;
      } else {
         this.islandBounds = WatermarkModule.island().measure();
         if (this.closing) {
            float sx = (float)this.field_146294_l / Math.max(1, this.layoutWidth);
            float sy = (float)this.field_146295_m / Math.max(1, this.layoutHeight);
            this.closingBounds[0] = this.closingBounds[0] * sx;
            this.closingBounds[1] = this.closingBounds[1] * sy;
            this.closingBounds[2] = this.closingBounds[2] * sx;
            this.closingBounds[3] = this.closingBounds[3] * sy;
            this.closingRadius = this.closingRadius * Math.min(sx, sy);
         }
      }

      this.layoutWidth = this.field_146294_l;
      this.layoutHeight = this.field_146295_m;
      this.updateShell();
      Blur.request();
   }

   private float fitScale() {
      float fit = Math.min(this.field_146294_l * 0.62F / 640.0F, this.field_146295_m * 0.72F / 420.0F);
      return Math.max(0.1F, Math.min(Theme.scale(), fit));
   }

   private void tick() {
      long now = System.nanoTime();
      this.delta = Math.min((float)(now - this.lastFrame) / 1000000.0F, 100.0F);
      this.lastFrame = now;
      this.open.update(this.delta);
      this.scrim.update(this.delta);
      ClickGuiModule.sync();
      if (this.themeScale != Theme.scale()) {
         this.themeScale = Theme.scale();
         float fitted = this.fitScale();
         if (Math.abs(fitted - this.scale) > 0.001F) {
            this.scale = fitted;
            this.panel.layout(this.field_146294_l / this.scale, this.field_146295_m / this.scale);
         }
      }
   }

   private void setGuiMouse(float guiX, float guiY) {
      this.screenMouseX = guiX;
      this.screenMouseY = guiY;
      this.mouseX = guiX / this.scale;
      this.mouseY = guiY / this.scale;
   }

   private void updateMouse() {
      float guiX = (float)(Mouse.getX() * this.field_146294_l) / this.field_146297_k.field_71443_c;
      float guiY = this.field_146295_m - (float)(Mouse.getY() * this.field_146295_m) / this.field_146297_k.field_71440_d - 1.0F;
      this.setGuiMouse(guiX, guiY);
   }

   public void func_73863_a(int mouseX, int mouseY, float partialTicks) {
      if (!ClickGuiBlur.finishClosing(this)) {
         this.tick();
         if (this.closing && this.open.isDone()) {
            this.closeCommitted = true;
            if (!WatermarkModule.samsaraMode()) {
               if (this.endpointMini) {
                  MusicIsland.returned();
               }

               WatermarkModule.island().returnFromMusic(this.endpointMini);
            }

            this.field_146297_k.func_147108_a(null);
         } else {
            this.updateMouse();
            Scheme scheme = Theme.scheme();
            this.ui.begin();

            try {
               this.ui.surfaceAlpha(1.0F);
               this.drawBackdrop(scheme);
            } finally {
               this.ui.end();
            }

            boolean ready = this.interactive();
            this.panel.frame(this.delta, ready ? this.mouseX : -10000.0F, ready ? this.mouseY : -10000.0F);
            this.updateShell();
            HudPass.render(partialTicks);
            ClickGuiBlur.draw(this, () -> this.drawForeground(scheme, ready));
         }
      }
   }

   private void drawForeground(Scheme scheme, boolean ready) {
      this.ui.begin();

      try {
         this.ui.surfaceAlpha(Theme.panelOpacity());
         this.drawMorph(scheme);
         if (ready) {
            this.ui.push();
            this.ui.scale(this.scale, 0.0F, 0.0F);

            try {
               this.panel.drawPreview(this.ui, scheme, this.preview, this.delta);
            } finally {
               this.ui.pop();
            }
         }
      } finally {
         this.ui.surfaceAlpha(1.0F);
         this.ui.end();
      }
   }

   private boolean interactive() {
      return ClickGuiBlur.enabled(this) ? ClickGuiBlur.interactive(this) : !this.closing && this.open.isDone();
   }

   public boolean countdownHudReady() {
      return this.interactive();
   }

   public void resumeAfterOverlay() {
      if (!this.closing && this.layoutWidth > 0) {
         this.initialized = true;
      }
   }

   private float endpointRadius() {
      return this.endpointMini ? 24.0F * this.islandBounds[2] / MusicIsland.miniWidth() : this.islandBounds[3] / 2.0F;
   }

   private void updateShell() {
      if (ClickGuiBlur.enabled(this)) {
         this.morph = 1.0F;
         this.shellX = this.panel.x() * this.scale;
         this.shellY = this.panel.y() * this.scale;
         this.shellW = 640.0F * this.scale;
         this.shellH = 420.0F * this.scale;
         this.shellRadius = 22.0F * this.scale;
      } else {
         float progress = Material.clamp(this.open.progress(), 0.0F, 1.0F);
         float amount = this.closing ? 1.0F - Ease.STANDARD.get(progress) : Ease.EMPHASIZED.get(progress);
         this.morph = this.closing ? this.closingMorph * amount : amount;
         float targetX = this.closing ? this.closingBounds[0] : this.panel.x() * this.scale;
         float targetY = this.closing ? this.closingBounds[1] : this.panel.y() * this.scale;
         float targetW = this.closing ? this.closingBounds[2] : 640.0F * this.scale;
         float targetH = this.closing ? this.closingBounds[3] : 420.0F * this.scale;
         this.shellX = this.islandBounds[0] + (targetX - this.islandBounds[0]) * amount;
         this.shellY = this.islandBounds[1] + (targetY - this.islandBounds[1]) * amount;
         this.shellW = this.islandBounds[2] + (targetW - this.islandBounds[2]) * amount;
         this.shellH = this.islandBounds[3] + (targetH - this.islandBounds[3]) * amount;
         float smallRadius = this.endpointRadius();
         this.shellRadius = smallRadius + ((this.closing ? this.closingRadius : 22.0F * this.scale) - smallRadius) * amount;
      }
   }

   private void drawMorph(Scheme scheme) {
      int color = Material.mix(scheme.surfaceContainerHigh, scheme.surfaceContainer, this.morph);
      float opacity = Theme.panelOpacity();
      boolean frosted = (Theme.frost() || Theme.translucent()) && Theme.blur() > 0.001F && Blur.ready();
      this.ui.shadow(this.shellX, this.shellY, this.shellW, this.shellH, this.shellRadius, Math.round(3.0F + this.morph));
      if (!frosted || opacity >= 0.999F) {
         this.ui.rounded(this.shellX, this.shellY, this.shellW, this.shellH, this.shellRadius, color);
      }

      if (frosted) {
         float coverage = 0.58F + 0.35F * this.morph;
         if (Theme.translucent()) {
            coverage = Math.max(coverage, 0.34F);
         }

         int tint = Material.withAlpha(color, Material.alpha(color) / 255.0F * opacity);
         this.ui.frost(this.shellX, this.shellY, this.shellW, this.shellH, this.shellRadius, tint, coverage);
      }

      this.ui.outline(this.shellX, this.shellY, this.shellW, this.shellH, this.shellRadius, 0.6F, Material.withAlpha(scheme.outlineVariant, 0.7F * this.morph));
      this.drawIsland(scheme);
      float alpha = Material.clamp((this.morph - 0.15F) / 0.65F, 0.0F, 1.0F);
      if (!(alpha <= 0.003F)) {
         boolean clip = !this.interactive();
         if (clip) {
            float inset = this.shellRadius * (1.0F - this.morph) * 0.3F + 1.0F;
            this.ui
               .scissorPush(this.shellX + inset, this.shellY + inset, Math.max(0.0F, this.shellW - inset * 2.0F), Math.max(0.0F, this.shellH - inset * 2.0F));
         }

         this.ui.push();
         this.ui.translate(this.shellX, this.shellY - (1.0F - this.morph) * 8.0F);
         this.ui.scale(this.scale, 0.0F, 0.0F);
         this.ui.translate(-this.panel.x(), -this.panel.y());
         this.ui.alphaPush(alpha);
         this.panel.drawContents(this.ui);
         this.ui.alphaPop();
         this.ui.pop();
         if (clip) {
            this.ui.scissorPop();
         }
      }
   }

   private void drawIsland(Scheme scheme) {
      float alpha = 1.0F - Material.clamp(this.morph * 3.0F, 0.0F, 1.0F);
      if (!(alpha <= 0.003F)) {
         Island island = WatermarkModule.island();
         boolean mini = this.endpointMini && MusicIsland.hasTrack();
         float w = mini ? MusicIsland.miniWidth() : island.designWidth();
         float h = mini ? MusicIsland.miniHeight() : island.designHeight();
         if (!(w < 1.0F) && !(h < 1.0F)) {
            float factor = Math.min(Math.min(this.islandBounds[2] / w, this.islandBounds[3] / h), Math.min(this.shellW / w, this.shellH / h));
            this.ui.scissorPush(this.shellX - 1.5F, this.shellY - 1.5F, this.shellW + 3.0F, this.shellH + 3.0F);
            this.ui.push();
            this.ui.translate(this.shellX + (this.shellW - w * factor) / 2.0F, this.shellY + (this.shellH - h * factor) / 2.0F);
            this.ui.scale(factor, 0.0F, 0.0F);
            this.ui.alphaPush(alpha);
            if (mini) {
               MusicIsland.draw(this.ui, scheme, w, h, 1.0F);
            } else {
               island.snapshot(this.ui, scheme, WatermarkModule.instance == null || WatermarkModule.instance.logo());
            }

            this.ui.alphaPop();
            this.ui.pop();
            this.ui.scissorPop();
         }
      }
   }

   public boolean deferClose() {
      if (this.closeCommitted) {
         return false;
      }

      if (!this.closing) {
         if (!this.initialized) {
            return false;
         }

         this.updateShell();
         this.closingBounds = new float[]{this.shellX, this.shellY, this.shellW, this.shellH};
         this.closingRadius = this.shellRadius;
         this.closingMorph = this.morph;
         this.endpointMini = !WatermarkModule.samsaraMode() && !WatermarkModule.countdownVisible() && MusicIsland.miniVisible();
         Island island = WatermarkModule.island();
         if (!WatermarkModule.samsaraMode()) {
            island.returnFromMusic(this.endpointMini);
         }

         this.islandBounds = island.measure();
         this.closing = true;
         this.open.to(0.0F, 280.0F, Ease.LINEAR);
         this.scrim.to(0.0F, 220.0F, Ease.DECELERATE);
         this.panel.mouseReleased(0);
         this.panel.search().focus(false);
      }

      return true;
   }

   private void drawBackdrop(Scheme scheme) {
      if (this.field_146297_k.field_71441_e != null && this.field_146297_k.field_71439_g != null) {
         if (Theme.frost() || Theme.translucent()) {
            Blur.prepare(Theme.translucent() ? 4 : 2, Theme.translucent() ? 4 : 2);
         }

         float amount = ClickGuiBlur.enabled(this) ? ClickGuiBlur.visibility(this) : this.scrim.value();
         this.ui.rect(0.0F, 0.0F, this.field_146294_l, this.field_146295_m, Theme.scrim(amount));
      } else {
         this.ui.rect(0.0F, 0.0F, this.field_146294_l, this.field_146295_m, scheme.surface);
         this.ui.gradient(0.0F, 0.0F, this.field_146294_l, this.field_146295_m, scheme.surfaceContainerLow, scheme.surface);
      }
   }

   protected void func_73864_a(int mouseX, int mouseY, int button) throws IOException {
      if (this.interactive()) {
         this.setGuiMouse(mouseX, mouseY);
         this.panel.mouseClicked(this.mouseX, this.mouseY, button);
      }
   }

   protected void func_146286_b(int mouseX, int mouseY, int button) {
      this.setGuiMouse(mouseX, mouseY);
      this.panel.mouseReleased(button);
   }

   protected void func_146273_a(int mouseX, int mouseY, int button, long timeSinceLastClick) {
      if (this.interactive()) {
         this.setGuiMouse(mouseX, mouseY);
         this.panel.mouseDragged(this.mouseX, this.mouseY, button);
      }
   }

   public void func_146274_d() throws IOException {
      super.func_146274_d();
      int wheel = Mouse.getEventDWheel();
      if (wheel != 0 && this.interactive()) {
         float guiX = (float)(Mouse.getEventX() * this.field_146294_l) / this.field_146297_k.field_71443_c;
         float guiY = this.field_146295_m - (float)(Mouse.getEventY() * this.field_146295_m) / this.field_146297_k.field_71440_d - 1.0F;
         this.setGuiMouse(guiX, guiY);
         this.panel.wheel(this.mouseX, this.mouseY, wheel / 120.0);
      }
   }

   protected void func_73869_a(char typed, int key) throws IOException {
      if (this.interactive()) {
         if (!this.panel.key(typed, key)) {
            if (key == 1) {
               if (this.panel.search().focused()) {
                  this.panel.search().focus(false);
               } else {
                  this.field_146297_k.func_147108_a(null);
               }
            } else {
               if (ClickGuiModule.instance != null
                  && ClickGuiModule.instance.getKeycode() != 0
                  && key == ClickGuiModule.instance.getKeycode()
                  && !this.panel.search().focused()) {
                  this.field_146297_k.func_147108_a(null);
               }
            }
         }
      } else {
         if (!this.closing && (key == 1 || ClickGuiModule.instance != null && key != 0 && key == ClickGuiModule.instance.getKeycode())) {
            this.field_146297_k.func_147108_a(null);
         }
      }
   }

   public void func_146281_b() {
      this.preview.close();
      this.panel.mouseReleased(0);
      this.panel.detail().cancelInput();
      this.initialized = false;
      Blur.request();
      ClickGuiModule.sync();
   }
}
